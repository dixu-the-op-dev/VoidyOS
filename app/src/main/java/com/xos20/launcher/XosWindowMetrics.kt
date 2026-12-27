package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Single authoritative window metrics & crop-parity helper for XOS 2.0.
 *
 * Uses [WindowManager.getCurrentWindowMetrics] (bounds including system bars) on Android 11+
 * and Display.getRealSize on older versions, so wallpapers, subject masks, cutouts, depth clocks,
 * and Compose previews share one exact coordinate space across all devices.
 */
object XosWindowMetrics {

    fun realWindowBoundsPx(ctx: Context): IntSize {
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        if (wm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val b = runCatching { wm.currentWindowMetrics.bounds }.getOrNull()
                if (b != null && b.width() > 0 && b.height() > 0) {
                    return IntSize(b.width(), b.height())
                }
            }
            @Suppress("DEPRECATION")
            val pt = Point()
            @Suppress("DEPRECATION")
            val ok = runCatching { wm.defaultDisplay?.getRealSize(pt); true }.getOrDefault(false)
            if (ok && pt.x > 0 && pt.y > 0) {
                return IntSize(pt.x, pt.y)
            }
        }
        val dm = ctx.resources.displayMetrics
        return IntSize(
            dm.widthPixels.coerceAtLeast(360),
            dm.heightPixels.coerceAtLeast(640)
        )
    }

    /**
     * Computes exact aspect-locked target dimensions capped at [maxLongSide] pixels (up to 2048px)
     * matching the real window aspect ratio.
     */
    fun computeWindowCropTarget(
        windowW: Int,
        windowH: Int,
        maxLongSide: Int = 2048
    ): IntSize {
        val w = windowW.coerceAtLeast(240)
        val h = windowH.coerceAtLeast(320)
        val longSide = max(w, h)
        if (longSide <= maxLongSide) return IntSize(w, h)
        val scale = maxLongSide.toFloat() / longSide.toFloat()
        return IntSize(
            (w * scale).roundToInt().coerceAtLeast(240),
            (h * scale).roundToInt().coerceAtLeast(320)
        )
    }

    /**
     * Exact center-crop matching Jetpack Compose [androidx.compose.ui.layout.ContentScale.Crop].
     * Produces a bitmap whose aspect ratio and framing equal [targetW] x [targetH] identically.
     */
    fun cropBitmapToWindow(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val w = targetW.coerceAtLeast(1)
        val h = targetH.coerceAtLeast(1)
        if (src.width == w && src.height == h) return src
        val scale = max(w.toFloat() / src.width.coerceAtLeast(1), h.toFloat() / src.height.coerceAtLeast(1))
        val scaledW = max(w, (src.width * scale).roundToInt())
        val scaledH = max(h, (src.height * scale).roundToInt())
        val scaled = if (src.width == scaledW && src.height == scaledH) {
            src
        } else {
            Bitmap.createScaledBitmap(src, scaledW, scaledH, true)
        }
        if (scaled.width == w && scaled.height == h) return scaled
        val left = ((scaled.width - w) / 2).coerceIn(0, max(0, scaled.width - w))
        val top = ((scaled.height - h) / 2).coerceIn(0, max(0, scaled.height - h))
        val cropped = Bitmap.createBitmap(scaled, left, top, min(w, scaled.width), min(h, scaled.height))
        if (scaled !== src && !scaled.isRecycled) scaled.recycle()
        return cropped
    }
}

/**
 * Live device-parity telemetry observed by clock renderers, wallpaper loaders,
 * depth segmentation, and Diagnostics Hub.
 */
object XosRuntimeMetrics {
    var clockFontName by mutableStateOf("iOS Tall Soft")
    var clockFontResName by mutableStateOf("font/dosis")
    var clockWeight by mutableIntStateOf(350)

    var homeWallWidthPx by mutableIntStateOf(0)
    var homeWallHeightPx by mutableIntStateOf(0)
    var lockWallWidthPx by mutableIntStateOf(0)
    var lockWallHeightPx by mutableIntStateOf(0)

    var homeMaskWidthPx by mutableIntStateOf(0)
    var homeMaskHeightPx by mutableIntStateOf(0)
    var lockMaskWidthPx by mutableIntStateOf(0)
    var lockMaskHeightPx by mutableIntStateOf(0)

    var depthQualityLabel by mutableStateOf("Not analyzed")
    var depthDetailTier by mutableStateOf("Medium")
    var depthRoute by mutableStateOf("ML Kit + Guided Refine")
    var speechRoute by mutableStateOf("AudioRecord -> SpeechRecognizer / Whisper")

    fun recordClockFont(ctx: Context, spec: ClockFontSpec, weight: Int) {
        clockFontName = spec.name
        clockWeight = weight
        clockFontResName = runCatching { ctx.resources.getResourceEntryName(spec.resId) }
            .map { "res/font/$it.ttf" }
            .getOrDefault("res/font/${spec.resId}")
    }

    fun recordHomeWall(bmp: Bitmap) {
        homeWallWidthPx = bmp.width
        homeWallHeightPx = bmp.height
    }

    fun recordLockWall(bmp: Bitmap) {
        lockWallWidthPx = bmp.width
        lockWallHeightPx = bmp.height
    }

    fun recordHomeMask(w: Int, h: Int) {
        homeMaskWidthPx = w
        homeMaskHeightPx = h
    }

    fun recordLockMask(w: Int, h: Int) {
        lockMaskWidthPx = w
        lockMaskHeightPx = h
    }

    fun syncFromDisk(ctx: Context) {
        if (homeWallWidthPx == 0) {
            val f = File(ctx.filesDir, "home_wallpaper.jpg")
            if (f.exists()) {
                val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(f.path, opts)
                if (opts.outWidth > 0) {
                    homeWallWidthPx = opts.outWidth
                    homeWallHeightPx = opts.outHeight
                }
            }
        }
        if (lockWallWidthPx == 0) {
            val f = File(ctx.filesDir, "lock_wallpaper.jpg")
            if (f.exists()) {
                val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(f.path, opts)
                if (opts.outWidth > 0) {
                    lockWallWidthPx = opts.outWidth
                    lockWallHeightPx = opts.outHeight
                }
            }
        }
        if (homeMaskWidthPx == 0) {
            val f = File(ctx.filesDir, "home_cutout.png")
            if (f.exists()) {
                val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(f.path, opts)
                if (opts.outWidth > 0) {
                    homeMaskWidthPx = opts.outWidth
                    homeMaskHeightPx = opts.outHeight
                }
            }
        }
        if (lockMaskWidthPx == 0) {
            val f = File(ctx.filesDir, "lock_cutout.png")
            if (f.exists()) {
                val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(f.path, opts)
                if (opts.outWidth > 0) {
                    lockMaskWidthPx = opts.outWidth
                    lockMaskHeightPx = opts.outHeight
                }
            }
        }
    }
}
