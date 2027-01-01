package com.xos20.launcher

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Shared, async, RAM-capped app icon cache backed by `LruCache<String, ImageBitmap>`
 * and `PackageManager.getApplicationIcon` on `Dispatchers.IO`.
 * Ensures zero missing/blank icons across Dynamic Bar, Notification Panel, and XArena/Gaming Space
 * while protecting 3 GB RAM devices from bitmap bloat.
 */
object AppIconCache {
    private const val LOW_RAM_LIMIT_KB = 6 * 1024
    private const val STD_LIMIT_KB = 12 * 1024
    private const val DEFAULT_PX = 128

    private val cache = object : LruCache<String, ImageBitmap>(STD_LIMIT_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val kb = (value.width * value.height * 4) / 1024
            return max(1, kb)
        }
    }

    @Volatile
    private var maxKb = STD_LIMIT_KB

    fun configureForDevice(ctx: Context) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val mi = ActivityManager.MemoryInfo()
        runCatching { am.getMemoryInfo(mi) }
        val ramGb = if (mi.totalMem > 0L) mi.totalMem / (1024f * 1024f * 1024f) else 0f
        val target = if (ramGb in 0.1f..3.5f) LOW_RAM_LIMIT_KB else STD_LIMIT_KB
        if (target != maxKb) {
            maxKb = target
            cache.resize(target)
        }
    }

    fun getCached(packageName: String, sizePx: Int = DEFAULT_PX): ImageBitmap? {
        if (packageName.isBlank()) return null
        return cache.get(cacheKey(packageName, sizePx)) ?: cache.get(cacheKey(packageName, DEFAULT_PX))
    }

    suspend fun load(
        ctx: Context,
        packageName: String,
        sizePx: Int = DEFAULT_PX
    ): ImageBitmap? {
        if (packageName.isBlank()) return null
        val targetPx = sizePx.coerceIn(48, 192)
        val key = cacheKey(packageName, targetPx)
        cache.get(key)?.let { return it }

        val appCtx = ctx.applicationContext
        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            val loaded = runCatching {
                val pm = appCtx.packageManager
                val drawable = pm.getApplicationIcon(packageName)
                renderDrawableToBitmap(drawable, targetPx)
            }.getOrNull() ?: runCatching {
                val pm = appCtx.packageManager
                val info = pm.getApplicationInfo(packageName, 0)
                renderDrawableToBitmap(info.loadIcon(pm), targetPx)
            }.getOrNull()

            if (loaded != null) {
                val img = loaded.asImageBitmap()
                cache.put(key, img)
                img
            } else {
                null
            }
        }
    }

    fun putForTest(packageName: String, image: ImageBitmap, sizePx: Int = DEFAULT_PX) {
        if (packageName.isNotBlank()) {
            cache.put(cacheKey(packageName, sizePx), image)
        }
    }

    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> cache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> cache.trimToSize(max(1024, cache.size() / 2))
        }
    }

    fun clear() {
        cache.evictAll()
    }

    fun currentSizeKb(): Int = cache.size()

    private fun cacheKey(pkg: String, px: Int): String = "$pkg@$px"

    private fun renderDrawableToBitmap(drawable: Drawable, targetPx: Int): Bitmap? {
        if (drawable is BitmapDrawable) {
            val src = drawable.bitmap
            if (src != null && !src.isRecycled && src.width > 0 && src.height > 0) {
                return if (src.width <= targetPx && src.height <= targetPx) {
                    src
                } else {
                    Bitmap.createScaledBitmap(src, targetPx, targetPx, true)
                }
            }
        }
        val bmp = try {
            Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
        } catch (_: OutOfMemoryError) {
            return null
        }
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, targetPx, targetPx)
        drawable.draw(canvas)
        return bmp
    }
}

/**
 * Composable helper that loads and caches a real Android launcher icon asynchronously
 * via [AppIconCache], rendering a crisp rounded tile fallback if unavailable.
 */
@Composable
fun CachedAppIcon(
    packageName: String,
    label: String = packageName,
    size: Dp = 28.dp,
    shape: Shape = RoundedCornerShape((size.value * 0.26f).dp),
    modifier: Modifier = Modifier,
    fallbackContent: (@Composable () -> Unit)? = null
) {
    val ctx = LocalContext.current
    var bitmap by remember(packageName) { mutableStateOf(AppIconCache.getCached(packageName)) }

    LaunchedEffect(packageName) {
        if (bitmap == null && packageName.isNotBlank()) {
            bitmap = AppIconCache.load(ctx, packageName)
        }
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = label.ifBlank { packageName },
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else if (fallbackContent != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape),
            contentAlignment = Alignment.Center
        ) {
            fallbackContent()
        }
    } else {
        val (c1, c2) = remember(packageName) { IconRenderContract.paletteColorsForKey(packageName) }
        val initials = remember(label, packageName) { IconRenderContract.initialsFor(label, packageName) }
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Brush.linearGradient(listOf(Color(c1), Color(c2))))
                .border(0.6.dp, Color.White.copy(alpha = 0.26f), shape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = Color.White,
                fontSize = (size.value * 0.36f).coerceIn(8f, 18f).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
