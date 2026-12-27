package com.xos20.launcher.perf

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Immutable snapshot of an Android display mode for refresh-rate selection and unit testing.
 */
@Immutable
data class DisplayModeSpec(
    val modeId: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float
)

/**
 * Honest runtime status reporting the hardware-active display Hz vs. user target Hz.
 */
@Immutable
data class RefreshRateStatus(
    val activeHz: Float = 60f,
    val targetHz: Float = 144f,
    val maxSupportedHz: Float = 60f,
    val selectedChoice: Int = XosRefreshRateEngine.DEFAULT_CHOICE,
    val modeId: Int? = null,
    val surfaceFrameRateApplied: Boolean = false
)

/**
 * Real Android Refresh-Rate Engine targeting 144 Hz by default (with 120 FPS rendering target).
 * Always picks the highest supported hardware Display.Mode <= selected target Hz (never spoofs Hz).
 */
object XosRefreshRateEngine {
    const val DEFAULT_CHOICE: Int = 4 // 144 Hz default target
    const val PREF_KEY: String = "refreshRate"
    const val MIGRATION_KEY: String = "voidui_default_144hz_v1"

    var lastStatus by mutableStateOf(RefreshRateStatus())
        private set

    fun choiceLabel(choice: Int): String = when (choice) {
        0 -> "Auto"
        1 -> "60 Hz"
        2 -> "90 Hz"
        3 -> "120 Hz"
        4 -> "144 Hz"
        else -> "144 Hz"
    }

    fun choiceToTargetHz(choice: Int): Float = when (choice) {
        1 -> 60f
        2 -> 90f
        3 -> 120f
        4 -> 144f
        else -> 144f
    }

    /**
     * Pure selection function:
     * - Choice 0 (Auto): picks the highest supported refresh rate (largest resolution breaks ties).
     * - Explicit target (60/90/120/144): picks the highest supported mode <= targetHz + 0.5f tolerance.
     *   If every supported mode is strictly above targetHz, picks the lowest available mode.
     */
    fun selectBestDisplayMode(
        modes: List<DisplayModeSpec>,
        choice: Int
    ): DisplayModeSpec? {
        if (modes.isEmpty()) return null
        val areaComparator = compareBy<DisplayModeSpec>(
            { it.refreshRate },
            { it.width.toLong() * it.height.toLong() }
        )
        if (choice == 0) {
            return modes.maxWithOrNull(areaComparator)
        }
        val targetHz = choiceToTargetHz(choice)
        val eligible = modes.filter { it.refreshRate <= targetHz + 0.5f }
        if (eligible.isNotEmpty()) {
            return eligible.maxWithOrNull(areaComparator)
        }
        return modes.minWithOrNull(
            compareBy<DisplayModeSpec>(
                { abs(it.refreshRate - targetHz) },
                { it.refreshRate }
            )
        )
    }

    /**
     * Applies the chosen refresh rate to the Activity window via both
     * WindowManager.LayoutParams (preferredDisplayModeId + preferredRefreshRate)
     * and API 30+ Surface.setFrameRate when a valid Window Surface is available.
     */
    fun applyToWindow(activity: Activity, choice: Int): RefreshRateStatus {
        val safeChoice = choice.coerceIn(0, 4)
        val targetHz = choiceToTargetHz(safeChoice)
        val disp: Display? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager?.defaultDisplay
            }
        }.getOrNull()

        if (disp == null) {
            return lastStatus.copy(selectedChoice = safeChoice, targetHz = targetHz)
        }

        val supported = runCatching {
            disp.supportedModes.orEmpty().map {
                DisplayModeSpec(
                    modeId = it.modeId,
                    width = it.physicalWidth,
                    height = it.physicalHeight,
                    refreshRate = it.refreshRate
                )
            }
        }.getOrDefault(emptyList())

        val maxSupported = supported.maxOfOrNull { it.refreshRate } ?: disp.refreshRate
        val chosen = selectBestDisplayMode(supported, safeChoice)
        var effectiveHz = chosen?.refreshRate ?: disp.refreshRate.coerceAtLeast(60f)

        if (chosen != null) {
            runCatching {
                val lp: WindowManager.LayoutParams = activity.window.attributes
                lp.preferredDisplayModeId = chosen.modeId
                lp.preferredRefreshRate = if (safeChoice == 0) {
                    chosen.refreshRate
                } else {
                    targetHz.coerceAtMost(chosen.refreshRate)
                }
                activity.window.attributes = lp
            }
            effectiveHz = chosen.refreshRate
        }

        var surfaceApplied = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            surfaceApplied = applySurfaceFrameRateIfAvailable(activity, effectiveHz)
        }

        val activeDisplayHz = runCatching { disp.refreshRate }.getOrDefault(effectiveHz)
        val status = RefreshRateStatus(
            activeHz = if (activeDisplayHz > 0f) activeDisplayHz else effectiveHz,
            targetHz = if (safeChoice == 0) maxSupported else targetHz,
            maxSupportedHz = maxSupported,
            selectedChoice = safeChoice,
            modeId = chosen?.modeId,
            surfaceFrameRateApplied = surfaceApplied
        )
        lastStatus = status
        return status
    }

    private fun applySurfaceFrameRateIfAvailable(activity: Activity, hz: Float): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val decor = activity.window.decorView
            // Read the attached ViewRoot surface safely if present (guarded on OEM kernels)
            val viewRoot = decor.javaClass.getMethod("getViewRootImpl").invoke(decor) ?: return@runCatching false
            val surfaceField = runCatching { viewRoot.javaClass.getDeclaredField("mSurface") }.getOrNull()
                ?: return@runCatching false
            surfaceField.isAccessible = true
            val surface = surfaceField.get(viewRoot) as? Surface ?: return@runCatching false
            if (!surface.isValid) return@runCatching false
            surface.setFrameRate(hz, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
            true
        }.getOrDefault(false)
    }

    fun formatHz(hz: Float): String {
        val rounded = hz.roundToInt()
        return if (abs(hz - rounded) < 0.25f) "$rounded Hz" else "%.1f Hz".format(hz)
    }

    /**
     * Produces an honest status line comparing hardware-active Hz vs. selected target Hz.
     */
    fun describeStatus(activity: Activity?, choice: Int): String {
        val safeChoice = choice.coerceIn(0, 4)
        val liveDispHz = runCatching {
            if (activity != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display?.refreshRate
                else @Suppress("DEPRECATION") activity.windowManager?.defaultDisplay?.refreshRate
            } else null
        }.getOrNull()
        val activeHz = liveDispHz?.takeIf { it > 0f } ?: lastStatus.activeHz
        val targetText = if (safeChoice == 0) "Auto (max)" else choiceLabel(safeChoice)
        val maxPanel = lastStatus.maxSupportedHz.takeIf { it > 0f }
        return if (maxPanel != null && safeChoice != 0 && choiceToTargetHz(safeChoice) > maxPanel + 0.5f) {
            "Target: $targetText • Active: ${formatHz(activeHz)} (panel max ${formatHz(maxPanel)})"
        } else {
            "Target: $targetText • Active: ${formatHz(activeHz)}"
        }
    }
}

/**
 * Bounded off-main-thread cached downsampled blurred wallpaper backdrop.
 * Engineered specifically for 3 GB RAM devices:
 * - Caps cache at 6 MB on <= 3.5 GB RAM devices (12 MB on larger devices).
 * - Downsamples before blurring (fast O(n) separable box/stack blur, zero RenderScript).
 * - Reuses across Control Centre, folders, and glass overlays with zero per-frame blur cost.
 */
object WallpaperBlurCache {
    private const val LOW_RAM_CAP_KB = 6 * 1024
    private const val STANDARD_CAP_KB = 12 * 1024

    @Volatile
    private var maxCapKb: Int = STANDARD_CAP_KB

    @Volatile
    private var cache: LruCache<String, Bitmap> = buildCache(STANDARD_CAP_KB)

    private fun buildCache(limitKb: Int): LruCache<String, Bitmap> =
        object : LruCache<String, Bitmap>(limitKb.coerceAtLeast(1024)) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                if (value.isRecycled) return 1
                val kb = (value.allocationByteCount) / 1024
                return max(1, kb)
            }
        }

    fun recommendedCapKbForRamGb(ramGb: Float): Int =
        if (ramGb in 0.1f..3.5f) LOW_RAM_CAP_KB else STANDARD_CAP_KB

    fun configureForDevice(ctx: Context) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val mi = ActivityManager.MemoryInfo()
        runCatching { am.getMemoryInfo(mi) }
        val ramGb = if (mi.totalMem > 0L) mi.totalMem / (1024f * 1024f * 1024f) else 0f
        val targetCap = recommendedCapKbForRamGb(ramGb)
        if (targetCap != maxCapKb) {
            synchronized(this) {
                maxCapKb = targetCap
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    cache.resize(targetCap)
                } else {
                    cache = buildCache(targetCap)
                }
            }
        }
    }

    fun maxSizeKb(): Int = maxCapKb
    fun sizeKb(): Int = cache.size()
    fun entryCount(): Int = cache.evictionCount().let { cache.putCount() - it }.coerceAtLeast(0)

    fun peek(key: String): Bitmap? {
        val bmp = cache.get(key)
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun putForTest(key: String, bmp: Bitmap) {
        cache.put(key, bmp)
    }

    suspend fun getOrCreateAsync(
        ctx: Context,
        key: String,
        sourceProvider: () -> Bitmap?,
        maxSidePx: Int = 160,
        radius: Int = 18
    ): Bitmap? {
        peek(key)?.let { return it }
        return withContext(InteractionGate.ioDispatcher) {
            peek(key)?.let { return@withContext it }
            runCatching {
                configureForDevice(ctx)
                val src = sourceProvider() ?: return@runCatching null
                if (src.isRecycled || src.width <= 0 || src.height <= 0) return@runCatching null
                val out = buildDownsampledBlur(src, maxSidePx.coerceIn(64, 320), radius.coerceIn(2, 32), passes = 2)
                if (out != null && !out.isRecycled) {
                    cache.put(key, out)
                }
                out
            }.getOrNull()
        }
    }

    /**
     * Generates/reuses the exact OriginOS 6 dual-blur pair from the 756px reference:
     * - first: soft backdrop (radius 3, 3 passes)
     * - second: deeply frosted glass layer sampled per-tile by screen position (radius 9, 3 passes)
     */
    suspend fun getOrCreateDualBlurAsync(
        ctx: Context,
        keyBase: String,
        sourceProvider: () -> Bitmap?,
        maxSidePx: Int = 160
    ): Pair<Bitmap, Bitmap>? {
        val softKey = "${keyBase}_soft3"
        val frostKey = "${keyBase}_frost9"
        val cachedSoft = peek(softKey)
        val cachedFrost = peek(frostKey)
        if (cachedSoft != null && cachedFrost != null) return cachedSoft to cachedFrost

        return withContext(InteractionGate.ioDispatcher) {
            val s2 = peek(softKey)
            val f2 = peek(frostKey)
            if (s2 != null && f2 != null) return@withContext s2 to f2
            runCatching {
                configureForDevice(ctx)
                val src = sourceProvider() ?: return@runCatching null
                if (src.isRecycled || src.width <= 0 || src.height <= 0) return@runCatching null
                val soft = buildDownsampledBlur(src, maxSidePx.coerceIn(90, 200), radius = 3, passes = 3)
                    ?: return@runCatching null
                val frost = buildDownsampledBlur(src, maxSidePx.coerceIn(90, 200), radius = 9, passes = 3)
                    ?: return@runCatching null
                cache.put(softKey, soft)
                cache.put(frostKey, frost)
                soft to frost
            }.getOrNull()
        }
    }

    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
                level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> {
                cache.evictAll()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                cache.trimToSize(max(1024, cache.size() / 2))
            }
        }
    }

    fun clear() {
        cache.evictAll()
    }

    /**
     * Pure downsampled separable box blur (3 passes approximate Gaussian closely).
     * Allocates only flat IntArrays proportional to tiny downsampled dimensions (e.g., ~90x160).
     */
    fun buildDownsampledBlur(src: Bitmap, maxSidePx: Int, radius: Int, passes: Int = 2): Bitmap? {
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return null
        val scale = maxSidePx.toFloat() / max(w, h).toFloat()
        val dw = max(16, (w * scale).roundToInt())
        val dh = max(16, (h * scale).roundToInt())

        val small = try {
            Bitmap.createScaledBitmap(src, dw, dh, true)
        } catch (_: OutOfMemoryError) {
            return null
        }

        val work = if (small.isMutable && small.config == Bitmap.Config.ARGB_8888) {
            small
        } else {
            val copy = try {
                small.copy(Bitmap.Config.ARGB_8888, true)
            } catch (_: OutOfMemoryError) {
                if (small !== src) small.recycle()
                return null
            }
            if (small !== src) small.recycle()
            copy
        }

        val count = dw * dh
        val srcPixels = IntArray(count)
        val tmpPixels = IntArray(count)
        work.getPixels(srcPixels, 0, dw, 0, 0, dw, dh)

        val r = radius.coerceIn(1, min(dw, dh) / 2 - 1).coerceAtLeast(1)
        repeat(passes.coerceIn(1, 4)) {
            boxBlurHorizontal(srcPixels, tmpPixels, dw, dh, r)
            boxBlurVertical(tmpPixels, srcPixels, dw, dh, r)
        }

        work.setPixels(srcPixels, 0, dw, 0, 0, dw, dh)
        return work
    }

    private fun boxBlurHorizontal(input: IntArray, output: IntArray, w: Int, h: Int, r: Int) {
        val div = (r * 2 + 1)
        for (y in 0 until h) {
            val rowOff = y * w
            var aSum = 0; var rSum = 0; var gSum = 0; var bSum = 0
            for (i in -r..r) {
                val px = input[rowOff + i.coerceIn(0, w - 1)]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (x in 0 until w) {
                output[rowOff + x] =
                    ((aSum / div) shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val outIdx = rowOff + (x - r).coerceIn(0, w - 1)
                val inIdx = rowOff + (x + r + 1).coerceIn(0, w - 1)
                val pOut = input[outIdx]
                val pIn = input[inIdx]
                aSum += ((pIn ushr 24) and 0xFF) - ((pOut ushr 24) and 0xFF)
                rSum += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                gSum += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                bSum += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(input: IntArray, output: IntArray, w: Int, h: Int, r: Int) {
        val div = (r * 2 + 1)
        for (x in 0 until w) {
            var aSum = 0; var rSum = 0; var gSum = 0; var bSum = 0
            for (i in -r..r) {
                val px = input[i.coerceIn(0, h - 1) * w + x]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (y in 0 until h) {
                output[y * w + x] =
                    ((aSum / div) shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val outIdx = (y - r).coerceIn(0, h - 1) * w + x
                val inIdx = (y + r + 1).coerceIn(0, h - 1) * w + x
                val pOut = input[outIdx]
                val pIn = input[inIdx]
                aSum += ((pIn ushr 24) and 0xFF) - ((pOut ushr 24) and 0xFF)
                rSum += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                gSum += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                bSum += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }
}
