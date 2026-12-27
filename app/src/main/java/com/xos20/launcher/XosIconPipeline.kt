package com.xos20.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xos20.launcher.perf.InteractionGate
import com.xos20.launcher.perf.xosTrace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin helpers for icon tier selection, tonal plate generation,
 * non-empty pixel validation, and initials extraction (testable on JVM).
 */
object IconRenderContract {
    enum class IconSourceTier {
        CUSTOM,
        BUILTIN,
        ICON_PACK,
        ADAPTIVE_DRAWABLE,
        LEGACY_PLATE,
        INITIALS_TILE
    }

    fun initialsFor(label: String, pkg: String): String {
        val clean = label.trim()
        if (clean.isNotEmpty()) {
            val words = clean.split(Regex("[\\s._-]+")).filter { it.isNotEmpty() }
            if (words.size >= 2) {
                return "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
            }
            val letters = clean.filter { it.isLetterOrDigit() }
            if (letters.length >= 2) return letters.take(2).uppercase()
            if (letters.isNotEmpty()) return letters.take(1).uppercase()
        }
        val pkgLeaf = pkg.substringAfterLast('.').filter { it.isLetterOrDigit() }
        return if (pkgLeaf.length >= 2) pkgLeaf.take(2).uppercase()
        else if (pkgLeaf.isNotEmpty()) pkgLeaf.take(1).uppercase()
        else "X"
    }

    fun paletteColorsForKey(key: String): Pair<Int, Int> {
        val palettes = arrayOf(
            0xFF2563EB.toInt() to 0xFF06B6D4.toInt(),
            0xFF7C3AED.toInt() to 0xFFEC4899.toInt(),
            0xFF059669.toInt() to 0xFF14B8A6.toInt(),
            0xFFEA580C.toInt() to 0xFFF59E0B.toInt(),
            0xFF0284C7.toInt() to 0xFF38BDF8.toInt(),
            0xFF4F46E5.toInt() to 0xFF818CF8.toInt()
        )
        val idx = abs(key.hashCode()) % palettes.size
        return palettes[idx]
    }

    fun computeLegacyPlateColors(dominantColor: Int?, key: String): Pair<Int, Int> {
        if (dominantColor == null || dominantColor == 0) {
            return 0xFFF8FAFC.toInt() to 0xFFE2E8F0.toInt()
        }
        val r = (dominantColor ushr 16) and 0xFF
        val g = (dominantColor ushr 8) and 0xFF
        val b = dominantColor and 0xFF
        val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
        // Avoid dark grey plates: lift near-white icons to soft obsidian-blue,
        // otherwise keep bright clean frosted alabaster plate tinted subtly by dominant hue.
        return if (lum > 0.84f) {
            val top = (0xFF shl 24) or ((24 + r / 12) shl 16) or ((30 + g / 12) shl 8) or (46 + b / 10)
            val bot = (0xFF shl 24) or ((16 + r / 16) shl 16) or ((22 + g / 16) shl 8) or (34 + b / 14)
            top to bot
        } else {
            val topR = (232 + r / 12).coerceIn(220, 255)
            val topG = (236 + g / 12).coerceIn(224, 255)
            val topB = (242 + b / 10).coerceIn(230, 255)
            val botR = (212 + r / 10).coerceIn(200, 245)
            val botG = (218 + g / 10).coerceIn(206, 248)
            val botB = (228 + b / 9).coerceIn(214, 252)
            val top = (0xFF shl 24) or (topR shl 16) or (topG shl 8) or topB
            val bot = (0xFF shl 24) or (botR shl 16) or (botG shl 8) or botB
            top to bot
        }
    }

    fun hasVisiblePixels(argb: IntArray): Boolean {
        if (argb.isEmpty()) return false
        var nonEmpty = 0
        var firstColor = argb[0]
        var hasContrast = false
        for (px in argb) {
            val a = (px ushr 24) and 0xFF
            if (a > 16) {
                nonEmpty++
                if (px != firstColor) hasContrast = true
            }
        }
        return nonEmpty > max(4, argb.size / 64) && hasContrast
    }
}

object XosIconPipeline {
    // Byte-sized LruCache: 14 MB ceiling on <= 3.5 GB RAM devices, 24 MB on higher-RAM devices
    private const val LOW_RAM_CACHE_KB = 14 * 1024
    private const val CACHE_KB = 24 * 1024

    @Volatile
    private var currentMaxKb: Int = CACHE_KB

    val bitmapCache: LruCache<String, ImageBitmap> = object : LruCache<String, ImageBitmap>(CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val kb = (value.width * value.height * 4) / 1024
            return max(1, kb)
        }
    }

    fun recommendedCacheKbForRamGb(ramGb: Float): Int =
        if (ramGb in 0.1f..3.5f) LOW_RAM_CACHE_KB else CACHE_KB

    fun maxSizeKb(): Int = currentMaxKb

    fun configureForRam(ctx: Context) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?: return
        val mi = android.app.ActivityManager.MemoryInfo()
        runCatching { am.getMemoryInfo(mi) }
        val ramGb = if (mi.totalMem > 0L) mi.totalMem / (1024f * 1024f * 1024f) else 0f
        val target = recommendedCacheKbForRamGb(ramGb)
        if (target != currentMaxKb) {
            currentMaxKb = target
            bitmapCache.resize(target)
        }
    }

    fun trimMemory(level: Int) {
        when {
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE -> {
                bitmapCache.evictAll()
            }
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                bitmapCache.trimToSize(max(2048, bitmapCache.size() / 2))
            }
        }
    }

    private val prewarmScope = CoroutineScope(SupervisorJob() + InteractionGate.ioDispatcher)
    private var prewarmJob: Job? = null

    fun cacheKey(appId: String, style: Int, px: Int): String = "$appId|$style|$px"

    fun peek(appId: String, style: Int, px: Int): ImageBitmap? =
        bitmapCache.get(cacheKey(appId, style, px))

    fun put(appId: String, style: Int, px: Int, img: ImageBitmap) {
        bitmapCache.put(cacheKey(appId, style, px), img)
    }

    fun clear() {
        bitmapCache.evictAll()
    }

    fun prewarmBatch(
        apps: List<AppEntry>,
        style: Int,
        px: Int,
        builder: (AppEntry, Int, Int) -> ImageBitmap
    ) {
        if (apps.isEmpty() || px <= 0) return
        prewarmJob?.cancel()
        prewarmJob = prewarmScope.launch {
            val batchSize = 8
            for (i in apps.indices step batchSize) {
                InteractionGate.awaitIdle()
                val end = min(apps.size, i + batchSize)
                for (idx in i until end) {
                    val app = apps[idx]
                    val k = cacheKey(app.id, style, px)
                    if (bitmapCache.get(k) == null) {
                        xosTrace("XosIcon.prewarm") {
                            val bmp = runCatching { builder(app, style, px) }.getOrNull()
                            if (bmp != null) bitmapCache.put(k, bmp)
                        }
                    }
                }
            }
        }
    }

    fun renderAppIcon(
        ctx: Context,
        app: AppEntry,
        px: Int,
        packFilePath: String?,
        customBitmap: Bitmap?,
        builtinPainter: ((Canvas, String, Int) -> Unit)?
    ): Bitmap {
        val safePx = px.coerceIn(24, 512)
        val out = Bitmap.createBitmap(safePx, safePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
        val f = safePx.toFloat()
        var drew = false

        // 1. Custom icon
        if (customBitmap != null && !customBitmap.isRecycled) {
            canvas.drawBitmap(customBitmap, null, RectF(0f, 0f, f, f), paint)
            drew = true
        }

        // 2. Built-in XOS icon
        if (!drew && isOwn(app.pkg) && builtinPainter != null) {
            builtinPainter(canvas, app.cls, safePx)
            drew = hasNonTransparentContent(out)
        }

        // 3. Icon pack PNG
        if (!drew && !packFilePath.isNullOrBlank()) {
            val decoded = runCatching { BitmapFactory.decodeFile(packFilePath) }.getOrNull()
            if (decoded != null && !decoded.isRecycled) {
                canvas.drawBitmap(decoded, null, RectF(0f, 0f, f, f), paint)
                decoded.recycle()
                drew = hasNonTransparentContent(out)
            }
        }

        // 4. AdaptiveIconDrawable / 5. Legacy Drawable on adaptive plate
        if (!drew) {
            val drawable: Drawable? = runCatching {
                ctx.packageManager.getActivityIcon(ComponentName(app.pkg, app.cls))
            }.getOrNull() ?: runCatching {
                ctx.packageManager.getApplicationIcon(app.pkg)
            }.getOrNull()

            if (drawable != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
                    drawable.setBounds(0, 0, safePx, safePx)
                    drawable.draw(canvas)
                    drew = hasNonTransparentContent(out)
                } else {
                    val sample = rasterizeDrawableSample(drawable, 36)
                    val dominant = sample?.let { extractDominantColor(it) }
                    sample?.recycle()
                    val (topCol, botCol) = IconRenderContract.computeLegacyPlateColors(dominant, app.pkg)
                    paint.shader = LinearGradient(0f, 0f, 0f, f, topCol, botCol, Shader.TileMode.CLAMP)
                    canvas.drawRect(0f, 0f, f, f, paint)
                    paint.shader = null
                    val inset = (safePx * 0.14f).toInt()
                    drawable.setBounds(inset, inset, safePx - inset, safePx - inset)
                    drawable.draw(canvas)
                    drew = hasNonTransparentContent(out)
                }
            }
        }

        // 6. Last resort: clean gradient + initials tile (never blank/grey)
        if (!drew) {
            drawInitialsTile(canvas, safePx, app.label, app.pkg)
        }

        // Convert to immutable hardware-friendly config where supported on API 26+ when not mutating further
        return out
    }

    fun toPreferredImageBitmap(src: Bitmap): ImageBitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config != Bitmap.Config.HARDWARE) {
            val hw = runCatching { src.copy(Bitmap.Config.HARDWARE, false) }.getOrNull()
            if (hw != null) {
                src.recycle()
                return hw.asImageBitmap()
            }
        }
        return src.asImageBitmap()
    }

    fun drawInitialsTile(c: Canvas, px: Int, label: String, pkg: String) {
        val f = px.toFloat()
        val (topCol, botCol) = IconRenderContract.paletteColorsForKey(pkg.ifBlank { label })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, f, f, topCol, botCol, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, f, f, p)
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = f * 0.40f
            isFakeBoldText = true
        }
        val initials = IconRenderContract.initialsFor(label, pkg)
        val bounds = Rect()
        txtPaint.getTextBounds(initials, 0, initials.length, bounds)
        val y = f * 0.5f - bounds.exactCenterY()
        c.drawText(initials, f * 0.5f, y, txtPaint)
    }

    private fun rasterizeDrawableSample(d: Drawable, sz: Int): Bitmap? {
        if (d is BitmapDrawable && d.bitmap != null && !d.bitmap.isRecycled) {
            return runCatching { Bitmap.createScaledBitmap(d.bitmap, sz, sz, true) }.getOrNull()
        }
        val b = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        d.setBounds(0, 0, sz, sz)
        d.draw(c)
        return b
    }

    private fun extractDominantColor(bmp: Bitmap): Int? {
        var rSum = 0L; var gSum = 0L; var bSum = 0L; var count = 0
        for (y in 0 until bmp.height step 2) {
            for (x in 0 until bmp.width step 2) {
                val px = bmp.getPixel(x, y)
                if (((px ushr 24) and 0xFF) > 120) {
                    rSum += (px ushr 16) and 0xFF
                    gSum += (px ushr 8) and 0xFF
                    bSum += px and 0xFF
                    count++
                }
            }
        }
        if (count == 0) return null
        return Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
    }

    private fun hasNonTransparentContent(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        val stepX = max(1, w / 8)
        val stepY = max(1, h / 8)
        var opaque = 0
        for (y in 0 until h step stepY) {
            for (x in 0 until w step stepX) {
                if (((bmp.getPixel(x, y) ushr 24) and 0xFF) > 24) opaque++
            }
        }
        return opaque >= 4
    }
}
