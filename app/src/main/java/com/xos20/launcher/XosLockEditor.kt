package com.xos20.launcher

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint as AndroidPaint
import android.graphics.Canvas as AndroidCanvas
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import com.xos20.launcher.iosapps.IosAppPalette
import com.xos20.launcher.iosapps.IosLiquidGlassSlider
import com.xos20.launcher.iosapps.IosLiquidGlassSwitch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.LiquidDropletSegmentedControl
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Complete snapshot of XOS 16.2.0 Lock Screen Customisation preferences.
 * Allows live preview editing before explicit confirmation via "Apply".
 */
data class LockCustomSnapshot(
    val clockStyle: Int = 6,          // 0=Tall Stack, 1=Tall Inline, 2=Slanted, 3=iOS Classic, 4=Editorial, 5=Split Pill, 6=iOS 26 Oversized
    val clockFontIndex: Int = 14,     // 0..18 (XosClockFonts.all; 14=iOS Tall Soft Dosis, 15=Barlow Tall)
    val clockAppearance: Int = 7,     // 0=Solid, 1=Frosted Glass, 2=Blur-Tinted, 3=Neon Gradient, 4=Outline Glass, 5=Dual-Tone, 6=Chrome Bevel, 7=Liquid Glass
    val clockColorHex: Long = XosClockOptions.COLOR_AUTO_BW,
    val clockScale: Float = 1.0f,
    val clockVerticalStretch: Float = 1.48f,
    val clockOpacity: Float = 0.92f,
    val clockWeight: Int = 350,       // 100..900 variable weight
    val clockAlignment: Int = 1,      // 0=Left, 1=Center, 2=Right
    val clockDateStyle: Int = 0,      // 0=Wed Oct 8, 1=Wednesday, Oct 8, 2=8 Oct, 3=10/08
    val clockOffsetX: Float = 0f,
    val clockOffsetY: Float = 0f,
    val datePosition: Int = 0,        // 0=Above, 1=Below, 2=Inline, 3=Hidden
    val wallpaperStyle: Int = 0,      // 0=Original, 1=Anime Cel, 2=Doodle Ink, 3=Cyber Duotone
    val cropScale: Float = 1.0f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val clockBehindSubject: Boolean = true,
    val clockSecondaryColorHex: Long = 0xFF00E5FFL,
    val clockLetterSpacingDelta: Float = 0f,
    val clockOutlineWidth: Float = 3.4f,
    val clockShadowIntensity: Float = 1.0f,
    val clockUse24Hour: Boolean = false,
    val clockShowSeconds: Boolean = false,
    val clockItalic: Boolean = false,
    val clockShowDayPill: Boolean = false,
    val textColorMode: Int = 0,       // 0=Auto (B/W by BG), 1=Black, 2=White
    val showLockWidgets: Boolean = true,
    val depthEdgeRefinement: Float = 0.55f,
    val depthOverlapAmount: Float = 0.55f,
    val depthSubjectVisibility: Float = 1.0f,
    val depthIntensity: Float = 1.0f,
    val depthSelectedSubjectIds: String = ""
)

class LockCustomConfig(private val sp: SharedPreferences) {
    init {
        val schemaV = sp.getInt("lock_clock_schema_v", 0)
        // One-time upgrade to iOS 26 Oversized Liquid Glass default
        if (schemaV < 2 && !sp.contains("lock_clock_vstretch")) {
            sp.edit()
                .putInt("lock_clock_schema_v", 3)
                .putInt("lock_clock_style", 6)
                .putInt("lock_clock_font", 14)
                .putInt("lock_clock_appearance", 7)
                .putInt("lock_clock_weight", 350)
                .putFloat("lock_clock_vstretch", 1.48f)
                .putFloat("lock_clock_opacity", 0.92f)
                .apply()
        } else if (schemaV < 3) {
            val ed = sp.edit().putInt("lock_clock_schema_v", 3)
            if (sp.getInt("lock_clock_style", 6) == 6 && sp.getInt("lock_clock_appearance", 1) == 1) {
                ed.putInt("lock_clock_appearance", 7)
            }
            ed.apply()
        }
    }

    var clockStyle by mutableIntStateOf(sp.getInt("lock_clock_style", 6).coerceIn(0, XosClockOptions.layoutNames.lastIndex))
        private set
    var clockFontIndex by mutableIntStateOf(sp.getInt("lock_clock_font", 14).coerceIn(0, XosClockFonts.all.lastIndex))
        private set
    var clockAppearance by mutableIntStateOf(sp.getInt("lock_clock_appearance", 7).coerceIn(0, XosClockOptions.appearanceNames.lastIndex))
        private set
    var clockColorHex by mutableStateOf(sp.getLong("lock_clock_color", XosClockOptions.COLOR_AUTO_BW))
        private set
    var clockScale by mutableFloatStateOf(sp.getFloat("lock_clock_scale", 1.0f).coerceIn(0.55f, 1.75f))
        private set
    var clockVerticalStretch by mutableFloatStateOf(sp.getFloat("lock_clock_vstretch", 1.48f).coerceIn(0.85f, 2.15f))
        private set
    var clockOpacity by mutableFloatStateOf(sp.getFloat("lock_clock_opacity", 0.92f).coerceIn(0.25f, 1.0f))
        private set
    var clockWeight by mutableIntStateOf(sp.getInt("lock_clock_weight", 350).coerceIn(100, 900))
        private set
    var clockAlignment by mutableIntStateOf(sp.getInt("lock_clock_align", 1).coerceIn(0, 2))
        private set
    var clockDateStyle by mutableIntStateOf(sp.getInt("lock_clock_date_style", 0).coerceIn(0, 3))
        private set
    var clockOffsetX by mutableFloatStateOf(sp.getFloat("lock_clock_ox", 0f))
        private set
    var clockOffsetY by mutableFloatStateOf(sp.getFloat("lock_clock_oy", 0f))
        private set
    var datePosition by mutableIntStateOf(sp.getInt("lock_date_pos", 0).coerceIn(0, 3))
        private set
    var wallpaperStyle by mutableIntStateOf(sp.getInt("lock_wall_style", 0).coerceIn(0, 3))
        private set
    var cropScale by mutableFloatStateOf(sp.getFloat("lock_crop_scale", 1.0f).coerceIn(1.0f, 2.6f))
        private set
    var cropOffsetX by mutableFloatStateOf(sp.getFloat("lock_crop_ox", 0f))
        private set
    var cropOffsetY by mutableFloatStateOf(sp.getFloat("lock_crop_oy", 0f))
        private set
    var clockBehindSubject by mutableStateOf(sp.getBoolean("lock_behind_subject", true))
        private set
    var clockSecondaryColorHex by mutableStateOf(sp.getLong("lock_clock_color2", 0xFF00E5FFL))
        private set
    var clockLetterSpacingDelta by mutableFloatStateOf(sp.getFloat("lock_clock_tracking", 0f).coerceIn(-6f, 8f))
        private set
    var clockOutlineWidth by mutableFloatStateOf(sp.getFloat("lock_clock_outline", 3.4f).coerceIn(1.2f, 7.0f))
        private set
    var clockShadowIntensity by mutableFloatStateOf(sp.getFloat("lock_clock_shadow", 1.0f).coerceIn(0f, 1.6f))
        private set
    var clockUse24Hour by mutableStateOf(sp.getBoolean("lock_clock_24h", false))
        private set
    var clockShowSeconds by mutableStateOf(sp.getBoolean("lock_clock_secs", false))
        private set
    var clockItalic by mutableStateOf(sp.getBoolean("lock_clock_italic", false))
        private set
    var clockShowDayPill by mutableStateOf(sp.getBoolean("lock_clock_day_pill", false))
        private set
    var textColorMode by mutableIntStateOf(sp.getInt("lock_text_color_mode", 0).coerceIn(0, 2))
        private set
    var showLockWidgets by mutableStateOf(sp.getBoolean("lock_show_widgets", true))
        private set
    var depthEdgeRefinement by mutableFloatStateOf(sp.getFloat("lock_depth_edge_ref", 0.55f).coerceIn(0f, 1f))
        private set
    var depthOverlapAmount by mutableFloatStateOf(sp.getFloat("lock_depth_overlap", 0.55f).coerceIn(0f, 1f))
        private set
    var depthSubjectVisibility by mutableFloatStateOf(sp.getFloat("lock_depth_fg_vis", 1.0f).coerceIn(0f, 1f))
        private set
    var depthIntensity by mutableFloatStateOf(sp.getFloat("lock_depth_intensity", 1.0f).coerceIn(0f, 2f))
        private set
    var depthSelectedSubjectIds by mutableStateOf(sp.getString("lock_depth_subjects", "") ?: "")
        private set

    fun snapshot(): LockCustomSnapshot = LockCustomSnapshot(
        clockStyle = clockStyle,
        clockFontIndex = clockFontIndex,
        clockAppearance = clockAppearance,
        clockColorHex = clockColorHex,
        clockScale = clockScale,
        clockVerticalStretch = clockVerticalStretch,
        clockOpacity = clockOpacity,
        clockWeight = clockWeight,
        clockAlignment = clockAlignment,
        clockDateStyle = clockDateStyle,
        clockOffsetX = clockOffsetX,
        clockOffsetY = clockOffsetY,
        datePosition = datePosition,
        wallpaperStyle = wallpaperStyle,
        cropScale = cropScale,
        cropOffsetX = cropOffsetX,
        cropOffsetY = cropOffsetY,
        clockBehindSubject = clockBehindSubject,
        clockSecondaryColorHex = clockSecondaryColorHex,
        clockLetterSpacingDelta = clockLetterSpacingDelta,
        clockOutlineWidth = clockOutlineWidth,
        clockShadowIntensity = clockShadowIntensity,
        clockUse24Hour = clockUse24Hour,
        clockShowSeconds = clockShowSeconds,
        clockItalic = clockItalic,
        clockShowDayPill = clockShowDayPill,
        textColorMode = textColorMode,
        showLockWidgets = showLockWidgets,
        depthEdgeRefinement = depthEdgeRefinement,
        depthOverlapAmount = depthOverlapAmount,
        depthSubjectVisibility = depthSubjectVisibility,
        depthIntensity = depthIntensity,
        depthSelectedSubjectIds = depthSelectedSubjectIds
    )

    fun applySnapshot(s: LockCustomSnapshot) {
        clockStyle = s.clockStyle.coerceIn(0, XosClockOptions.layoutNames.lastIndex)
        clockFontIndex = s.clockFontIndex.coerceIn(0, XosClockFonts.all.lastIndex)
        clockAppearance = s.clockAppearance.coerceIn(0, XosClockOptions.appearanceNames.lastIndex)
        clockColorHex = s.clockColorHex
        clockScale = s.clockScale.coerceIn(0.55f, 1.75f)
        clockVerticalStretch = s.clockVerticalStretch.coerceIn(0.85f, 2.15f)
        clockOpacity = s.clockOpacity.coerceIn(0.25f, 1.0f)
        clockWeight = s.clockWeight.coerceIn(100, 900)
        clockAlignment = s.clockAlignment.coerceIn(0, 2)
        clockDateStyle = s.clockDateStyle.coerceIn(0, 3)
        clockOffsetX = s.clockOffsetX
        clockOffsetY = s.clockOffsetY
        datePosition = s.datePosition.coerceIn(0, 3)
        wallpaperStyle = s.wallpaperStyle.coerceIn(0, 3)
        cropScale = s.cropScale.coerceIn(1.0f, 2.6f)
        cropOffsetX = s.cropOffsetX
        cropOffsetY = s.cropOffsetY
        clockBehindSubject = s.clockBehindSubject
        clockSecondaryColorHex = s.clockSecondaryColorHex
        clockLetterSpacingDelta = s.clockLetterSpacingDelta.coerceIn(-6f, 8f)
        clockOutlineWidth = s.clockOutlineWidth.coerceIn(1.2f, 7.0f)
        clockShadowIntensity = s.clockShadowIntensity.coerceIn(0f, 1.6f)
        clockUse24Hour = s.clockUse24Hour
        clockShowSeconds = s.clockShowSeconds
        clockItalic = s.clockItalic
        clockShowDayPill = s.clockShowDayPill
        textColorMode = s.textColorMode.coerceIn(0, 2)
        showLockWidgets = s.showLockWidgets
        depthEdgeRefinement = s.depthEdgeRefinement.coerceIn(0f, 1f)
        depthOverlapAmount = s.depthOverlapAmount.coerceIn(0f, 1f)
        depthSubjectVisibility = s.depthSubjectVisibility.coerceIn(0f, 1f)
        depthIntensity = s.depthIntensity.coerceIn(0f, 2f)
        depthSelectedSubjectIds = s.depthSelectedSubjectIds

        sp.edit()
            .putInt("lock_clock_schema_v", 3)
            .putInt("lock_clock_style", clockStyle)
            .putInt("lock_clock_font", clockFontIndex)
            .putInt("lock_clock_appearance", clockAppearance)
            .putLong("lock_clock_color", clockColorHex)
            .putFloat("lock_clock_scale", clockScale)
            .putFloat("lock_clock_vstretch", clockVerticalStretch)
            .putFloat("lock_clock_opacity", clockOpacity)
            .putInt("lock_clock_weight", clockWeight)
            .putInt("lock_clock_align", clockAlignment)
            .putInt("lock_clock_date_style", clockDateStyle)
            .putFloat("lock_clock_ox", clockOffsetX)
            .putFloat("lock_clock_oy", clockOffsetY)
            .putInt("lock_date_pos", datePosition)
            .putInt("lock_wall_style", wallpaperStyle)
            .putFloat("lock_crop_scale", cropScale)
            .putFloat("lock_crop_ox", cropOffsetX)
            .putFloat("lock_crop_oy", cropOffsetY)
            .putBoolean("lock_behind_subject", clockBehindSubject)
            .putLong("lock_clock_color2", clockSecondaryColorHex)
            .putFloat("lock_clock_tracking", clockLetterSpacingDelta)
            .putFloat("lock_clock_outline", clockOutlineWidth)
            .putFloat("lock_clock_shadow", clockShadowIntensity)
            .putBoolean("lock_clock_24h", clockUse24Hour)
            .putBoolean("lock_clock_secs", clockShowSeconds)
            .putBoolean("lock_clock_italic", clockItalic)
            .putBoolean("lock_clock_day_pill", clockShowDayPill)
            .putInt("lock_text_color_mode", textColorMode)
            .putBoolean("lock_show_widgets", showLockWidgets)
            .putFloat("lock_depth_edge_ref", depthEdgeRefinement)
            .putFloat("lock_depth_overlap", depthOverlapAmount)
            .putFloat("lock_depth_fg_vis", depthSubjectVisibility)
            .putFloat("lock_depth_intensity", depthIntensity)
            .putString("lock_depth_subjects", depthSelectedSubjectIds)
            .apply()
    }
}

data class ExtractedWallpaperTheme(
    val swatches: List<Int>,
    val accentArgb: Int,
    val glassTintArgb: Int,
    val name: String
)

/**
 * Off-thread Wallpaper Palette Extractor & Artistic Stylizer.
 * Extracts real dominant/vibrant color buckets from any bitmap (never mocked),
 * derives a harmonious Liquid Glass tint & clock accent, and optionally queries Gemini for a theme title.
 */
object XosWallpaperThemeEngine {

    private val defaultPaletteArgb = listOf(
        0xFF0A84FF.toInt(),
        0xFF38BDF8.toInt(),
        0xFF6366F1.toInt(),
        0xFF10B981.toInt(),
        0xFFF59E0B.toInt()
    )

    private fun ensureFiveDistinctSwatches(seedSwatches: List<Int>): List<Int> {
        val result = ArrayList<Int>(5)
        val tmpHsv = FloatArray(3)
        fun isDistinctEnough(candidate: Int): Boolean {
            android.graphics.Color.colorToHSV(candidate, tmpHsv)
            return result.none { existing ->
                val exHsv = FloatArray(3)
                android.graphics.Color.colorToHSV(existing, exHsv)
                val hueDiff = minOf(
                    abs(tmpHsv[0] - exHsv[0]),
                    360f - abs(tmpHsv[0] - exHsv[0])
                )
                hueDiff < 20f && abs(tmpHsv[1] - exHsv[1]) < 0.18f && abs(tmpHsv[2] - exHsv[2]) < 0.16f
            }
        }
        seedSwatches.forEach { argb ->
            if (result.size < 5 && (result.isEmpty() || isDistinctEnough(argb))) {
                result.add(argb)
            }
        }
        val base = result.firstOrNull() ?: defaultPaletteArgb.first()
        val baseHsv = FloatArray(3).also { android.graphics.Color.colorToHSV(base, it) }
        val harmonicShifts = listOf(34f, 148f, 212f, 300f, 68f, 180f)
        for ((idx, shift) in harmonicShifts.withIndex()) {
            if (result.size >= 5) break
            val h = (baseHsv[0] + shift) % 360f
            val s = (baseHsv[1].coerceAtLeast(0.42f) + (idx % 2) * 0.12f).coerceIn(0.32f, 0.92f)
            val v = (0.72f + (idx % 3) * 0.10f).coerceIn(0.55f, 0.96f)
            val derived = android.graphics.Color.HSVToColor(255, floatArrayOf(h, s, v))
            if (isDistinctEnough(derived)) {
                result.add(derived)
            }
        }
        var fallbackIdx = 0
        while (result.size < 5 && fallbackIdx < defaultPaletteArgb.size) {
            val cand = defaultPaletteArgb[fallbackIdx++]
            if (cand !in result) result.add(cand)
        }
        return result.take(5)
    }

    suspend fun extractThemeFromBitmap(bmp: Bitmap, apiKey: String = ""): ExtractedWallpaperTheme =
        withContext(Dispatchers.Default) {
            val sampleW = 36
            val sampleH = 36
            val scaled = Bitmap.createScaledBitmap(bmp, sampleW, sampleH, true)
            val pixels = IntArray(sampleW * sampleH)
            scaled.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
            if (scaled !== bmp) scaled.recycle()

            // Quantize into 12-hue buckets + neutral bucket
            val bucketWeight = FloatArray(13)
            val bucketR = FloatArray(13)
            val bucketG = FloatArray(13)
            val bucketB = FloatArray(13)
            val hsv = FloatArray(3)

            for (px in pixels) {
                val a = android.graphics.Color.alpha(px)
                if (a < 128) continue
                val r = android.graphics.Color.red(px)
                val g = android.graphics.Color.green(px)
                val b = android.graphics.Color.blue(px)
                android.graphics.Color.RGBToHSV(r, g, b, hsv)
                val sat = hsv[1]
                val valB = hsv[2]
                // Favor balanced vibrant colors over clipped black/white
                val weight = (0.3f + sat * 1.8f) * (1f - abs(valB - 0.55f))
                val idx = if (sat < 0.14f) 12 else ((hsv[0] / 30f).toInt().coerceIn(0, 11))
                bucketWeight[idx] += weight
                bucketR[idx] += r * weight
                bucketG[idx] += g * weight
                bucketB[idx] += b * weight
            }

            val rankedIndices = (0..12)
                .filter { bucketWeight[it] > 0.01f }
                .sortedByDescending { bucketWeight[it] }

            val rawSwatches = rankedIndices.map { idx ->
                val w = bucketWeight[idx].coerceAtLeast(1f)
                val r = (bucketR[idx] / w).roundToInt().coerceIn(0, 255)
                val g = (bucketG[idx] / w).roundToInt().coerceIn(0, 255)
                val b = (bucketB[idx] / w).roundToInt().coerceIn(0, 255)
                android.graphics.Color.argb(255, r, g, b)
            }
            val swatches = ensureFiveDistinctSwatches(rawSwatches)

            // Pick a vibrant accent (brighten slightly so clock & highlights read clearly)
            val primaryColor = swatches.first()
            android.graphics.Color.colorToHSV(primaryColor, hsv)
            hsv[1] = hsv[1].coerceAtLeast(0.55f)
            hsv[2] = hsv[2].coerceAtLeast(0.86f)
            val accentArgb = android.graphics.Color.HSVToColor(255, hsv)
            val tunedSwatches = ensureFiveDistinctSwatches(listOf(accentArgb) + swatches.drop(1))

            // Build soft 14% translucent glass tint from dominant surface color
            val surfaceBase = tunedSwatches[2]
            val glassTintArgb = android.graphics.Color.argb(
                40,
                android.graphics.Color.red(surfaceBase),
                android.graphics.Color.green(surfaceBase),
                android.graphics.Color.blue(surfaceBase)
            )

            val localName = deriveMoodNameFromHue(hsv[0], hsv[1])
            val resolvedName = if (apiKey.isNotBlank()) {
                fetchGeminiThemeName(apiKey, accentArgb) ?: localName
            } else {
                localName
            }

            ExtractedWallpaperTheme(
                swatches = tunedSwatches,
                accentArgb = accentArgb,
                glassTintArgb = glassTintArgb,
                name = resolvedName
            )
        }

    private fun deriveMoodNameFromHue(hue: Float, sat: Float): String {
        if (sat < 0.2f) return "Monochrome Mist"
        return when {
            hue < 25f -> "Crimson Glow"
            hue < 55f -> "Solar Amber"
            hue < 95f -> "Verdant Pulse"
            hue < 165f -> "Cyber Emerald"
            hue < 215f -> "Azure Ice"
            hue < 260f -> "Cobalt Depth"
            hue < 310f -> "Nebula Violet"
            else -> "Sakura Dusk"
        }
    }

    private suspend fun fetchGeminiThemeName(apiKey: String, accentArgb: Int): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val hex = "#%06X".format(0xFFFFFF and accentArgb)
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
                val con = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2500
                    readTimeout = 2500
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                }
                val prompt = "Give a crisp 2-word aesthetic mobile theme name for accent color $hex. Reply with ONLY those 2 words."
                val payload = JSONObject().put(
                    "contents",
                    JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt))))
                )
                con.outputStream.use { it.write(payload.toString().toByteArray()) }
                if (con.responseCode in 200..299) {
                    val body = con.inputStream.bufferedReader().readText()
                    val text = JSONObject(body)
                        .getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                        .getString("text").trim().replace("\"", "")
                    if (text.length in 3..26) text else null
                } else null
            }.getOrNull()
        }

    var activeThemeAccentArgb by mutableIntStateOf(0)
        private set

    var activeThemeSecondaryArgb by mutableIntStateOf(0)
        private set

    var activeThemePaletteArgb by mutableStateOf(defaultPaletteArgb)
        private set

    var activeThemeName by mutableStateOf("")
        private set

    /** 0 = Wallpaper AI (Auto), 1 = Custom Image AI, 2 = Custom Manual Color */
    var activeThemeMode by mutableIntStateOf(0)
        private set

    fun activePaletteColors(): List<Color> =
        ensureFiveDistinctSwatches(activeThemePaletteArgb).map { Color(it) }

    fun loadSavedTheme(sp: SharedPreferences) {
        activeThemeAccentArgb = sp.getInt("ai_theme_accent_argb", 0)
        activeThemeSecondaryArgb = sp.getInt("ai_theme_secondary_argb", 0)
        val csv = sp.getString("ai_theme_palette_csv", null)
        val parsed = csv?.split(",")?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()
        activeThemePaletteArgb = if (parsed.size >= 5) {
            parsed.take(5)
        } else if (activeThemeAccentArgb != 0) {
            ensureFiveDistinctSwatches(
                listOfNotNull(
                    activeThemeAccentArgb.takeIf { it != 0 },
                    activeThemeSecondaryArgb.takeIf { it != 0 }
                )
            )
        } else {
            defaultPaletteArgb
        }
        activeThemeName = sp.getString("ai_theme_name", "") ?: ""
        activeThemeMode = sp.getInt("ai_theme_mode", 0).coerceIn(0, 2)
    }

    fun applyThemeToLiquidGlass(
        theme: ExtractedWallpaperTheme,
        sp: SharedPreferences,
        lockConfig: LockCustomConfig? = null,
        sourceMode: Int = 0,
        ctx: Context? = null
    ) {
        val fiveSwatches = ensureFiveDistinctSwatches(listOf(theme.accentArgb) + theme.swatches.drop(1))
        val secondaryArgb = fiveSwatches[1]
        val current = LiquidGlassManager.activeConfig
        val updated = current.copy(
            tint = Color(theme.glassTintArgb),
            rimAlpha = current.rimAlpha.coerceAtLeast(0.68f)
        )
        LiquidGlassManager.updateConfig(updated, LiquidGlassManager.activePresetIndex, sp)
        androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
            activeThemeAccentArgb = fiveSwatches[0]
            activeThemeSecondaryArgb = secondaryArgb
            activeThemePaletteArgb = fiveSwatches
            activeThemeName = theme.name
            activeThemeMode = sourceMode.coerceIn(0, 2)
        }
        sp.edit()
            .putInt("ai_theme_accent_argb", fiveSwatches[0])
            .putInt("ai_theme_secondary_argb", secondaryArgb)
            .putString("ai_theme_palette_csv", fiveSwatches.joinToString(","))
            .putString("ai_theme_name", theme.name)
            .putInt("ai_theme_mode", activeThemeMode)
            .apply()
        ctx?.let { XosThemeStore.updateWallpaperPalette(it, fiveSwatches) }
        lockConfig?.let {
            it.applySnapshot(it.snapshot().copy(clockColorHex = fiveSwatches[0].toLong() and 0xFFFFFFFFL))
        }
    }

    fun applyManualColorTheme(
        primaryArgb: Int,
        secondaryArgb: Int = primaryArgb,
        name: String = "Custom Color",
        sp: SharedPreferences,
        lockConfig: LockCustomConfig? = null,
        sourceMode: Int = 2,
        fullPaletteArgb: List<Int> = emptyList(),
        ctx: Context? = null
    ) {
        val seed = if (fullPaletteArgb.size >= 5) fullPaletteArgb else listOf(primaryArgb, secondaryArgb)
        val five = ensureFiveDistinctSwatches(seed)
        val tintSource = five[2]
        val tintArgb = android.graphics.Color.argb(
            40,
            android.graphics.Color.red(tintSource),
            android.graphics.Color.green(tintSource),
            android.graphics.Color.blue(tintSource)
        )
        val theme = ExtractedWallpaperTheme(
            swatches = five,
            accentArgb = five[0],
            glassTintArgb = tintArgb,
            name = name
        )
        applyThemeToLiquidGlass(theme, sp, lockConfig, sourceMode = sourceMode, ctx = ctx)
    }

    /**
     * Automatically extracts and applies Top 5 AI colors from the active wallpaper across
     * XosWallpaperThemeEngine, XosThemeStore, and Liquid Glass without manual user picking.
     */
    suspend fun autoSyncWithWallpaper(
        ctx: Context,
        bmp: Bitmap,
        apiKey: String = "",
        forceWallpaperSync: Boolean = true
    ): ExtractedWallpaperTheme {
        val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        loadSavedTheme(glassSp)
        val theme = extractThemeFromBitmap(bmp, apiKey)
        if (forceWallpaperSync || activeThemeMode == 0) {
            withContext(Dispatchers.Main) {
                applyThemeToLiquidGlass(theme, glassSp, lockConfig = null, sourceMode = 0, ctx = ctx)
            }
        }
        return theme
    }

    /**
     * Applies XOS 16 artistic wallpaper effects off the main thread while preserving exact dimensions.
     * 0 = Original, 1 = Anime Cel-Glow, 2 = Doodle Ink Sketch, 3 = Cyber Neon Duotone
     */
    suspend fun applyArtisticWallpaperStyle(src: Bitmap, styleId: Int): Bitmap =
        withContext(Dispatchers.Default) {
            if (styleId == 0) return@withContext src
            val w = src.width
            val h = src.height
            if (w <= 0 || h <= 0) return@withContext src

            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            when (styleId) {
                1 -> {
                    // Anime Cel-Glow: crisp saturation + gentle posterization + cool bloom
                    val canvas = AndroidCanvas(out)
                    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
                    val cm = ColorMatrix().apply { setSaturation(1.48f) }
                    paint.colorFilter = ColorMatrixColorFilter(cm)
                    canvas.drawBitmap(src, 0f, 0f, paint)
                    val px = IntArray(w * h)
                    out.getPixels(px, 0, w, 0, 0, w, h)
                    for (i in px.indices) {
                        val c = px[i]
                        val a = android.graphics.Color.alpha(c)
                        val r = ((android.graphics.Color.red(c) / 24) * 24 + 12).coerceIn(0, 255)
                        val g = ((android.graphics.Color.green(c) / 24) * 24 + 14).coerceIn(0, 255)
                        val b = ((android.graphics.Color.blue(c) / 24) * 24 + 22).coerceIn(0, 255)
                        px[i] = android.graphics.Color.argb(a, r, g, b)
                    }
                    out.setPixels(px, 0, w, 0, 0, w, h)
                }
                2 -> {
                    // Doodle Ink Sketch: luminance edge magnitude on textured warm slate paper
                    val px = IntArray(w * h)
                    src.getPixels(px, 0, w, 0, 0, w, h)
                    val lum = IntArray(w * h)
                    for (i in px.indices) {
                        val c = px[i]
                        lum[i] = (android.graphics.Color.red(c) * 3 + android.graphics.Color.green(c) * 6 + android.graphics.Color.blue(c)) / 10
                    }
                    val res = IntArray(w * h)
                    for (y in 0 until h) {
                        for (x in 0 until w) {
                            val idx = y * w + x
                            val right = lum[y * w + min(x + 1, w - 1)]
                            val down = lum[min(y + 1, h - 1) * w + x]
                            val edge = (abs(lum[idx] - right) + abs(lum[idx] - down)) * 3
                            val ink = (242 - edge).coerceIn(22, 245)
                            // Deep XOS charcoal ink with subtle sky tint
                            val r = (ink * 0.92f).toInt().coerceIn(0, 255)
                            val g = (ink * 0.96f).toInt().coerceIn(0, 255)
                            val b = ink.coerceIn(0, 255)
                            res[idx] = android.graphics.Color.argb(255, r, g, b)
                        }
                    }
                    out.setPixels(res, 0, w, 0, 0, w, h)
                }
                else -> {
                    // Cyber Neon Duotone: Cyan shadows -> Deep Indigo mid -> Electric Magenta highlights
                    val px = IntArray(w * h)
                    src.getPixels(px, 0, w, 0, 0, w, h)
                    for (i in px.indices) {
                        val c = px[i]
                        val l = (android.graphics.Color.red(c) * 0.299f + android.graphics.Color.green(c) * 0.587f + android.graphics.Color.blue(c) * 0.114f) / 255f
                        val r: Int
                        val g: Int
                        val b: Int
                        if (l < 0.5f) {
                            val t = l * 2f
                            r = (10 + 18 * t).roundToInt()
                            g = (18 + 185 * t).roundToInt()
                            b = (48 + 207 * t).roundToInt()
                        } else {
                            val t = (l - 0.5f) * 2f
                            r = (28 + 216 * t).roundToInt()
                            g = (203 - 92 * t).roundToInt()
                            b = (255 - 15 * t).roundToInt()
                        }
                        px[i] = android.graphics.Color.argb(255, r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
                    }
                    out.setPixels(px, 0, w, 0, 0, w, h)
                }
            }
            out
        }
}

/**
 * Styled Digital Lock Clock supporting multiple XOS 16.2.0 typography & glass materials.
 */
@Composable
fun StyledLockClock(
    snapshot: LockCustomSnapshot,
    modifier: Modifier = Modifier,
    timeMillis: Long = System.currentTimeMillis(),
    lightWallpaper: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    XosUnifiedDigitalClock(
        params = XosClockRenderParams(
            style = snapshot.clockStyle,
            fontIndex = snapshot.clockFontIndex,
            appearance = snapshot.clockAppearance,
            colorHex = snapshot.clockColorHex,
            secondaryColorHex = snapshot.clockSecondaryColorHex,
            scale = snapshot.clockScale,
            verticalStretch = snapshot.clockVerticalStretch,
            opacity = snapshot.clockOpacity,
            weight = snapshot.clockWeight,
            alignment = snapshot.clockAlignment,
            dateStyle = snapshot.clockDateStyle,
            use24Hour = snapshot.clockUse24Hour,
            showSeconds = snapshot.clockShowSeconds,
            datePosition = snapshot.datePosition,
            letterSpacingDelta = snapshot.clockLetterSpacingDelta,
            outlineWidthDp = snapshot.clockOutlineWidth,
            shadowIntensity = snapshot.clockShadowIntensity,
            italicEnabled = snapshot.clockItalic,
            showDayPill = snapshot.clockShowDayPill,
            lightWallpaper = lightWallpaper,
            textColorMode = snapshot.textColorMode
        ),
        modifier = modifier,
        timeMillis = timeMillis,
        onClick = onClick
    )
}

/**
 * Full XOS 16.2.0 Lock Screen Customisation Editor.
 * Interactive Preview + Apply workflow:
 * - Multiple large digital clock layouts, fonts, colors & glass/blur/neon appearances
 * - Date positioning (Above / Below / Inline / Hidden)
 * - Wallpaper selection (Gallery + Presets), live pan/zoom crop, artistic AI stylizer
 * - Portrait-subject depth toggle & clock-behind-subject composition
 * - Real on-device Wallpaper Palette -> Liquid Glass & AI Theme Generator
 */
@Composable
fun LockScreenEditorScreen(
    ctx: Context,
    cfg: Cfg,
    depthEngine: XosDepthEngine,
    initialWall: Bitmap?,
    initialCutout: Bitmap?,
    onWallApplied: () -> Unit = {},
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val lockSp = remember(ctx) { ctx.getSharedPreferences("xos_lock_prefs", Context.MODE_PRIVATE) }
    val glassSp = remember(ctx) { ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE) }
    val lockConfig = remember(lockSp) { LockCustomConfig(lockSp) }
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf(lockConfig.snapshot()) }
    var draftDepthEnabled by remember { mutableStateOf(cfg.depth.v) }
    var draftGlowEnabled by remember { mutableStateOf(depthEngine.characterGlowEnabled) }
    var draftParallaxEnabled by remember { mutableStateOf(depthEngine.parallaxEnabled) }

    var basePreviewWall by remember(initialWall) { mutableStateOf(initialWall) }
    var styledPreviewWall by remember(initialWall) { mutableStateOf(initialWall) }
    var previewCutout by remember(initialCutout) { mutableStateOf(initialCutout) }
    var depthBundle by remember { mutableStateOf<DepthBundle?>(null) }
    var wallDirty by remember { mutableStateOf(false) }
    var showMaskEditor by remember { mutableStateOf(false) }
    var showSubjectPicker by remember { mutableStateOf(false) }
    var detailLevel by remember { mutableStateOf(DepthDetailLevel.readPref(ctx)) }
    var fodConfig by remember { mutableStateOf(FodPrefs.load(ctx)) }
    var showFodPreview by remember { mutableStateOf(false) }
    var showFodStyleDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Clock, 1=Font&Glass, 2=Color&AI Theme, 3=Crop&Depth, 4=AI Art Style
    var showCustomizerSheet by remember { mutableStateOf(false) }
    var cleanPreviewMode by remember { mutableStateOf(false) }
    var aodPreview by remember { mutableStateOf(false) }
    var rotateHours by remember { mutableIntStateOf(cfg.autoRotateWallHours.v) }
    var isClockSelectedInEdit by remember { mutableStateOf(true) }
    var extractedTheme by remember { mutableStateOf<ExtractedWallpaperTheme?>(null) }
    var isExtractingTheme by remember { mutableStateOf(false) }
    var isStylizingWall by remember { mutableStateOf(false) }
    var applyThemeOnSave by remember { mutableStateOf(false) }
    var previewFrameSize by remember { mutableStateOf(IntSize(540, 1110)) }
    var previewWallBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val previewClockBlurred by produceState<ImageBitmap?>(null, styledPreviewWall) {
        value = withContext(Dispatchers.Default) {
            styledPreviewWall?.let { src -> WallpaperStore.blur(src, scale = 5, r = 6).asImageBitmap() }
        }
    }
    val realWinBounds = remember(ctx) { XosWindowMetrics.realWindowBoundsPx(ctx) }
    val deviceScreenWidthPx = realWinBounds.width.toFloat().coerceAtLeast(360f)
    val deviceScreenHeightPx = realWinBounds.height.toFloat().coerceAtLeast(640f)

    val pipelineState by XosDepthPipeline.state.collectAsState()
    val now by rememberTick(15000)

    LaunchedEffect(Unit) {
        XosClockFonts.preloadAll(ctx)
    }

    DisposableEffect(Unit) {
        onDispose { XosDepthPipeline.cancelActive() }
    }

    // Run or hit cache for Depth Analysis whenever styledPreviewWall or draftDepthEnabled changes
    LaunchedEffect(styledPreviewWall, draftDepthEnabled) {
        val bmp = styledPreviewWall
        if (!draftDepthEnabled || bmp == null) {
            return@LaunchedEffect
        }
        val targetTag = if (wallDirty) "lock_draft" else "lock"
        val res = runCatching {
            XosDepthPipeline.getOrComputeBundle(
                ctx = ctx,
                source = bmp,
                targetTag = targetTag,
                edgeRefinement = draft.depthEdgeRefinement,
                forceReanalyze = false,
                overlapAmount = draft.depthOverlapAmount
            )
        }.getOrNull()
        if (res != null) {
            depthBundle = res
            previewCutout = res.foregroundCutout
        }
    }

    val pickGalleryWall = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        ctx.contentResolver.openInputStream(uri)?.use { stream ->
                            val raw = BitmapFactory.decodeStream(stream)
                            if (raw != null) {
                                val cropTarget = XosWindowMetrics.computeWindowCropTarget(
                                    realWinBounds.width,
                                    realWinBounds.height,
                                    2048
                                )
                                XosWindowMetrics.cropBitmapToWindow(raw, cropTarget.width, cropTarget.height)
                            } else null
                        }
                    }.getOrNull()
                }
                if (loaded != null) {
                    basePreviewWall = loaded
                    styledPreviewWall = loaded
                    previewCutout = null
                    depthBundle = null
                    wallDirty = true
                    draft = draft.copy(
                        wallpaperStyle = 0,
                        cropScale = 1f,
                        cropOffsetX = 0f,
                        cropOffsetY = 0f,
                        depthSelectedSubjectIds = ""
                    )
                }
            }
        }
    }

    // Update styled preview when artistic style changes
    LaunchedEffect(draft.wallpaperStyle, basePreviewWall) {
        val src = basePreviewWall ?: return@LaunchedEffect
        if (draft.wallpaperStyle == 0) {
            styledPreviewWall = src
        } else {
            isStylizingWall = true
            styledPreviewWall = XosWallpaperThemeEngine.applyArtisticWallpaperStyle(src, draft.wallpaperStyle)
            wallDirty = true
            isStylizingWall = false
        }
    }

    val compositionReport = remember(
        depthBundle,
        draft.clockStyle,
        draft.clockScale,
        draft.clockVerticalStretch,
        draft.clockOffsetX,
        draft.clockOffsetY,
        draft.cropScale,
        draft.cropOffsetX,
        draft.cropOffsetY,
        draft.depthOverlapAmount,
        styledPreviewWall
    ) {
        val b = depthBundle
        val wall = styledPreviewWall
        if (b != null && wall != null) {
            XosDepthComposition.analyzeComposition(
                alphaMask = b.editedAlphaMask,
                maskW = b.analysis.maskWidth,
                maskH = b.analysis.maskHeight,
                srcW = wall.width,
                srcH = wall.height,
                clockStyle = draft.clockStyle,
                clockScale = draft.clockScale,
                clockOffsetX = draft.clockOffsetX,
                clockOffsetY = draft.clockOffsetY,
                cropScale = draft.cropScale,
                cropOffsetX = draft.cropOffsetX,
                cropOffsetY = draft.cropOffsetY,
                viewportW = deviceScreenWidthPx,
                viewportH = deviceScreenHeightPx,
                overlapThreshold = draft.depthOverlapAmount,
                clockVerticalStretch = draft.clockVerticalStretch
            )
        } else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val themeState by XosThemeStore.state.collectAsState()
        val studioAccent = themeState.activeAccent
        val studioBgTint = studioAccent.copy(alpha = 0.08f).compositeOver(Color(0xFF141416))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(studioBgTint)
                .onSizeChanged { previewFrameSize = it }
                .onGloballyPositioned { previewWallBoundsInRoot = it.boundsInRoot() }
                .then(
                    if (selectedTab == 3 && showCustomizerSheet && !cleanPreviewMode) {
                        val previewScaleRatio = (previewFrameSize.width.toFloat() / deviceScreenWidthPx).coerceIn(0.30f, 1.0f)
                        Modifier.pointerInput(previewScaleRatio) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (draft.cropScale * zoom).coerceIn(1.0f, 2.6f)
                                val invRatio = 1f / previewScaleRatio.coerceAtLeast(0.25f)
                                draft = draft.copy(
                                    cropScale = nextScale,
                                    cropOffsetX = (draft.cropOffsetX + pan.x * invRatio).coerceIn(-600f, 600f),
                                    cropOffsetY = (draft.cropOffsetY + pan.y * invRatio).coerceIn(-800f, 800f)
                                )
                            }
                        }
                    } else if (!cleanPreviewMode) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures { isClockSelectedInEdit = false }
                        }
                    } else Modifier
                )
        ) {
            val previewScaleRatio = (previewFrameSize.width.toFloat() / deviceScreenWidthPx).coerceIn(0.30f, 1.0f)
            val scaledCropOx = draft.cropOffsetX * previewScaleRatio
            val scaledCropOy = draft.cropOffsetY * previewScaleRatio
            val isLightPreviewWall = remember(styledPreviewWall) {
                WallpaperStore.analyzeZones(styledPreviewWall).clockLight
            }

            // Full-bleed Lock Wallpaper Canvas matching Void Launcher Screenshot 5
            styledPreviewWall?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Lock Wallpaper Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = draft.cropScale
                            scaleY = draft.cropScale
                            translationX = scaledCropOx
                            translationY = scaledCropOy
                        }
                )
            }

            if (!isLightPreviewWall) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(0.22f), Color.Transparent, Color.Black.copy(0.42f))
                            )
                        )
                )
            }

            val renderCutoutLayer: @Composable () -> Unit = {
                if (draftDepthEnabled && previewCutout != null && draft.depthSubjectVisibility > 0.02f) {
                    Image(
                        bitmap = previewCutout!!.asImageBitmap(),
                        contentDescription = "Subject Depth Layer",
                        contentScale = ContentScale.Crop,
                        alpha = draft.depthSubjectVisibility.coerceIn(0f, 1f),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = draft.cropScale
                                scaleY = draft.cropScale
                                translationX = scaledCropOx
                                translationY = scaledCropOy
                            }
                    )
                }
            }

            // Center Clock + Selection Border + Curved Corner Resize Arc + "+ ADD WIDGETS" Pill
            val clockHorizontalBoxAlign = when (draft.clockAlignment) {
                0 -> Alignment.TopStart
                2 -> Alignment.TopEnd
                else -> Alignment.TopCenter
            }
            val maxSafeStretchForPos = (2.15f - ((draft.clockOffsetY.coerceAtLeast(0f)) / 700f)).coerceIn(1.30f, 2.15f)
            val renderInteractiveClockAndWidgets: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .align(clockHorizontalBoxAlign)
                        .statusBarsPadding()
                        .padding(
                            top = 74.dp,
                            start = 18.dp,
                            end = 18.dp
                        )
                        .offset {
                            IntOffset(
                                (draft.clockOffsetX * previewScaleRatio).roundToInt(),
                                (draft.clockOffsetY * previewScaleRatio).roundToInt()
                            )
                        },
                    horizontalAlignment = when (draft.clockAlignment) {
                        0 -> Alignment.Start
                        2 -> Alignment.End
                        else -> Alignment.CenterHorizontally
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!cleanPreviewMode) {
                                    Modifier
                                        .clickable(
                                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                            indication = null
                                        ) { isClockSelectedInEdit = true }
                                        .pointerInput(previewScaleRatio) {
                                            val invRatio = 1f / previewScaleRatio.coerceAtLeast(0.25f)
                                            detectDragGestures(
                                                onDragStart = { isClockSelectedInEdit = true }
                                            ) { change, drag ->
                                                change.consume()
                                                draft = draft.copy(
                                                    clockOffsetX = (draft.clockOffsetX + drag.x * invRatio).coerceIn(-220f, 220f),
                                                    clockOffsetY = (draft.clockOffsetY + drag.y * invRatio).coerceIn(-60f, 480f)
                                                )
                                            }
                                        }
                                        .then(
                                            if (isClockSelectedInEdit) {
                                                Modifier
                                                    .border(
                                                        1.2.dp,
                                                        Color.White.copy(alpha = 0.72f),
                                                        RoundedCornerShape(24.dp)
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 14.dp)
                                            } else Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                                        )
                                } else Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                val effectiveScale = previewScaleRatio.coerceIn(0.65f, 1.0f)
                                scaleX = effectiveScale
                                scaleY = effectiveScale
                            }
                        ) {
                            StyledLockClock(
                                snapshot = draft.copy(datePosition = 3),
                                timeMillis = now,
                                lightWallpaper = isLightPreviewWall,
                                onClick = if (!cleanPreviewMode) {
                                    { isClockSelectedInEdit = true }
                                } else null
                            )
                        }

                        // Curved Bottom-Right Corner Resize Arc Handle matching Void Screenshot 5
                        if (!cleanPreviewMode && isClockSelectedInEdit) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 12.dp, y = 16.dp)
                                    .size(48.dp)
                                    .pointerInput(maxSafeStretchForPos) {
                                        detectVerticalDragGestures { change, dragAmount ->
                                            change.consume()
                                            val next = (draft.clockVerticalStretch + dragAmount * 0.0055f)
                                                .coerceIn(0.85f, maxSafeStretchForPos)
                                            draft = draft.copy(clockVerticalStretch = next)
                                        }
                                    }
                                    .testTag("lock_clock_stretch_handle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(28.dp)) {
                                    drawArc(
                                        color = Color.White,
                                        startAngle = 0f,
                                        sweepAngle = 90f,
                                        useCenter = false,
                                        style = Stroke(
                                            width = 5.5.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (!cleanPreviewMode) {
                        Spacer(Modifier.height(14.dp))
                        // "+ ADD WIDGETS" translucent outlined pill matching Screenshot 5
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .springPress()
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.16f))
                                .border(0.9.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                .clickable {
                                    val nextWidgets = !draft.showLockWidgets
                                    draft = draft.copy(showLockWidgets = nextWidgets)
                                    Toast.makeText(
                                        ctx,
                                        if (nextWidgets) "Lock Screen widgets enabled" else "Lock Screen widgets hidden",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .testTag("lock_add_widgets_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add Widgets",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (draft.showLockWidgets) "ADD WIDGETS" else "WIDGETS OFF · TAP TO ADD",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 1.4.sp
                                )
                            }
                        }
                    }
                }
            }

            val renderClockWithBackdrop: @Composable () -> Unit = {
                val cutoutIb = remember(previewCutout) { previewCutout?.asImageBitmap() }
                CompositionLocalProvider(
                    LocalClockBackdrop provides ClockBackdropState(
                        blurredBitmap = previewClockBlurred,
                        containerBoundsInRoot = previewWallBoundsInRoot,
                        cropScale = draft.cropScale,
                        cropOffsetX = scaledCropOx,
                        cropOffsetY = scaledCropOy
                    ),
                    LocalClockMask provides ClockMaskState(
                        maskBitmap = cutoutIb,
                        containerBoundsInRoot = previewWallBoundsInRoot,
                        cropScale = draft.cropScale,
                        cropOffsetX = scaledCropOx,
                        cropOffsetY = scaledCropOy,
                        behindSubject = draftDepthEnabled && draft.clockBehindSubject
                    )
                ) {
                    renderInteractiveClockAndWidgets()
                }
            }

            if (draftDepthEnabled && draft.clockBehindSubject && previewCutout != null) {
                renderClockWithBackdrop()
                renderCutoutLayer()
            } else {
                renderCutoutLayer()
                renderClockWithBackdrop()
            }

            if (aodPreview) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer { alpha = 0.78f }
                ) {
                    StyledLockClock(
                        snapshot = draft,
                        timeMillis = now,
                        lightWallpaper = false,
                        onClick = null
                    )
                }
            }

            if (isStylizingWall) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = IosAppPalette.SystemBlue, modifier = Modifier.size(30.dp))
                }
            }

            if (showFodPreview && styledPreviewWall != null) {
                FieldOfDepthOverlay(
                    visible = true,
                    wallpaper = styledPreviewWall,
                    cutout = previewCutout,
                    fodConfig = fodConfig,
                    isSegmenting = false,
                    note = null,
                    onFinished = { showFodPreview = false }
                )
            }

            // Top Studio Action Bar: Cancel | Mon Jun 23 (Date Pill) | Done
            val datePillText = remember(now) {
                SimpleDateFormat("EEE MMM d", Locale.getDefault()).format(Date(now))
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 82.dp, minHeight = 40.dp)
                        .springPress()
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.34f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                        .clickable { onDismiss() }
                        .padding(horizontal = 18.dp)
                        .testTag("lock_editor_cancel_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .springPress()
                        .clip(CircleShape)
                        .background(
                            if (cleanPreviewMode) IosAppPalette.SystemBlue.copy(0.32f)
                            else Color.Black.copy(alpha = 0.24f)
                        )
                        .border(0.8.dp, Color.White.copy(alpha = 0.42f), CircleShape)
                        .clickable { cleanPreviewMode = !cleanPreviewMode }
                        .padding(horizontal = 16.dp)
                        .testTag("lock_editor_date_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = datePillText,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 76.dp, minHeight = 40.dp)
                        .springPress()
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.34f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                        .clickable {
                            lockConfig.applySnapshot(draft)
                            cfg.depth.set(draftDepthEnabled)
                            depthEngine.updateCharacterGlowEnabled(draftGlowEnabled)
                            depthEngine.updateParallaxEnabled(draftParallaxEnabled)
                            depthEngine.updateParallaxIntensity(draft.depthIntensity)

                            if (wallDirty && styledPreviewWall != null) {
                                WallpaperStore.saveBitmap(ctx, styledPreviewWall!!, WallpaperTarget.LOCK)
                            }
                            val appliedWall = styledPreviewWall
                            val appliedBundle = depthBundle
                            if (draftDepthEnabled && appliedWall != null && appliedBundle != null) {
                                WallpaperStore.persistLockDepthBundle(ctx, appliedWall, appliedBundle)
                            }
                            if (applyThemeOnSave && extractedTheme != null) {
                                XosWallpaperThemeEngine.applyThemeToLiquidGlass(extractedTheme!!, glassSp, lockConfig, ctx = ctx)
                            }
                            onWallApplied()
                            Toast.makeText(ctx, "Lock Screen Studio changes applied", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                        .padding(horizontal = 18.dp)
                        .testTag("lock_editor_apply_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Done", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Bottom Minimal Floating Controls matching Void Screenshot 5 (hidden when expanded or Clean Preview)
            AnimatedVisibility(
                visible = !cleanPreviewMode && !showCustomizerSheet,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Wallpaper miniature square tile above gear icon
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .springPress()
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(0.9.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(13.dp))
                                .clickable {
                                    selectedTab = 3
                                    showCustomizerSheet = true
                                }
                                .testTag("lock_editor_wall_thumb_btn")
                        ) {
                            styledPreviewWall?.let { thumb ->
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = "Lock Wallpaper",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Gear circle button -> opens full Lock Studio options
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .springPress()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable { showCustomizerSheet = true }
                                .testTag("lock_editor_settings_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Customize Options",
                                tint = Color.White,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }

                    // Bottom-right Clock/Timer circle button -> opens Clock tab
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .springPress()
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.34f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .clickable {
                                selectedTab = 0
                                showCustomizerSheet = true
                            }
                            .testTag("lock_editor_clock_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Clock Customization",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }

            // Expandable Lock Studio Deck (all 5 tabs accessible from gear / timer buttons)
            AnimatedVisibility(
                visible = !cleanPreviewMode && showCustomizerSheet,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .inAppLiquidGlass(
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                            tone = InAppGlassTone.Elevated,
                            accentColor = studioAccent,
                            darkSurface = true
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lock Screen Studio",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable { showCustomizerSheet = false }
                                .testTag("lock_editor_sheet_close_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Close Customizer",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    // Category Selector Pills
                    val tabs = listOf(
                            Triple(0, "Clock", Icons.Rounded.Schedule),
                            Triple(1, "Font & Glass", Icons.Rounded.FormatSize),
                            Triple(2, "Color & AI Theme", Icons.Rounded.Palette),
                            Triple(3, "Crop & Depth", Icons.Rounded.Crop),
                            Triple(4, "Art Style", Icons.Rounded.Brush)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tabs.forEach { (idx, title, icon) ->
                                val active = selectedTab == idx
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) IosAppPalette.SystemBlue.copy(0.22f) else Color.White.copy(0.08f))
                                        .border(1.dp, if (active) IosAppPalette.SystemBlue else Color.White.copy(0.14f), CircleShape)
                                        .clickable {
                                            selectedTab = idx
                                            isClockSelectedInEdit = idx in listOf(0, 1, 2)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(icon, null, tint = if (active) IosAppPalette.SystemBlue else Color.White.copy(0.75f), modifier = Modifier.size(14.dp))
                                    Text(title, color = if (active) Color.White else Color.White.copy(0.75f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        // Active Tab Controls
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(225.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (selectedTab) {
                                0 -> {
                                    Text("Signature Lock Presets (iOS 26 / Pixel / XOS)", color = IosAppPalette.SystemBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        EditorOptionChip("iOS 26 Liquid Glass", draft.clockStyle == 6 && draft.clockFontIndex == 14 && draft.clockAppearance == 7) {
                                            draft = draft.copy(clockStyle = 6, clockFontIndex = 14, clockAppearance = 7, clockColorHex = XosClockOptions.COLOR_AUTO_BW, clockWeight = 350, clockVerticalStretch = 1.48f, clockOpacity = 0.94f, clockAlignment = 1, clockShowDayPill = false, datePosition = 0, clockItalic = false, clockUse24Hour = false)
                                        }
                                        EditorOptionChip("iOS 26 Frosted", draft.clockStyle == 6 && draft.clockFontIndex == 14 && draft.clockAppearance == 1) {
                                            draft = draft.copy(clockStyle = 6, clockFontIndex = 14, clockAppearance = 1, clockColorHex = XosClockOptions.COLOR_AUTO_BW, clockWeight = 350, clockVerticalStretch = 1.48f, clockOpacity = 0.92f, clockAlignment = 1, clockShowDayPill = false, datePosition = 0, clockItalic = false, clockUse24Hour = false)
                                        }
                                        EditorOptionChip("iOS 26 Barlow Tall", draft.clockStyle == 6 && draft.clockFontIndex == 15) {
                                            draft = draft.copy(clockStyle = 6, clockFontIndex = 15, clockAppearance = 7, clockColorHex = XosClockOptions.COLOR_AUTO_BW, clockWeight = 500, clockVerticalStretch = 1.42f, clockOpacity = 0.94f, clockAlignment = 1, clockShowDayPill = false, datePosition = 0, clockItalic = false, clockUse24Hour = false)
                                        }
                                        EditorOptionChip("iOS 18 Classic", draft.clockStyle == 3 && draft.clockFontIndex == 13) {
                                            draft = draft.copy(clockStyle = 3, clockFontIndex = 13, clockAppearance = 1, clockColorHex = XosClockOptions.COLOR_AUTO_BW, clockVerticalStretch = 1.0f, clockWeight = 700, clockShowDayPill = false, datePosition = 0, clockItalic = false, clockUse24Hour = false)
                                        }
                                        EditorOptionChip("OriginOS Flux", draft.clockStyle == 0 && draft.clockAppearance == 1) {
                                            draft = draft.copy(clockStyle = 0, clockFontIndex = 13, clockAppearance = 1, clockColorHex = XosClockOptions.COLOR_AUTO_BW, clockVerticalStretch = 1.0f, clockShowDayPill = true, datePosition = 0, clockItalic = false)
                                        }
                                        EditorOptionChip("Outline Stack (08/39)", draft.clockStyle == 0 && draft.clockAppearance == 4 && draft.clockFontIndex == 0) {
                                            draft = draft.copy(clockStyle = 0, clockFontIndex = 0, clockAppearance = 4, clockColorHex = XosClockOptions.COLOR_AUTO_BW, clockVerticalStretch = 1.0f, clockShowDayPill = true, datePosition = 0, clockItalic = false)
                                        }
                                        EditorOptionChip("Tall Crimson (08:39)", draft.clockStyle == 1 && draft.clockFontIndex == 1 && draft.clockAppearance == 0) {
                                            draft = draft.copy(clockStyle = 1, clockFontIndex = 1, clockAppearance = 0, clockColorHex = 0xFFD9381EL, clockVerticalStretch = 1.0f, clockShowDayPill = false, datePosition = 0, clockItalic = false)
                                        }
                                    }

                                    Text("Clock Layout", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        XosClockOptions.layoutNames.forEachIndexed { idx, name ->
                                            EditorOptionChip(name, draft.clockStyle == idx) {
                                                val nextStretch = if (idx == 6 && draft.clockVerticalStretch < 1.15f) 1.48f else draft.clockVerticalStretch
                                                draft = draft.copy(clockStyle = idx, clockVerticalStretch = nextStretch)
                                            }
                                        }
                                    }

                                    Text("Clock Alignment", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        XosClockOptions.alignmentNames.forEachIndexed { idx, alignName ->
                                            EditorOptionChip(alignName, draft.clockAlignment == idx) {
                                                draft = draft.copy(clockAlignment = idx)
                                            }
                                        }
                                    }

                                    Text("Date Position & Format Style", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        XosClockOptions.datePositionNames.forEachIndexed { idx, pos ->
                                            EditorOptionChip(pos, draft.datePosition == idx) {
                                                draft = draft.copy(datePosition = idx)
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        XosClockOptions.dateStyleNames.forEachIndexed { idx, fmt ->
                                            EditorOptionChip(fmt, draft.clockDateStyle == idx) {
                                                draft = draft.copy(clockDateStyle = idx)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        EditorOptionChip(if (draft.showLockWidgets) "Lock Widgets: ON" else "Lock Widgets: OFF", draft.showLockWidgets) {
                                            draft = draft.copy(showLockWidgets = !draft.showLockWidgets)
                                        }
                                        EditorOptionChip(if (draft.clockUse24Hour) "24-Hour" else "12-Hour", draft.clockUse24Hour) {
                                            draft = draft.copy(clockUse24Hour = !draft.clockUse24Hour)
                                        }
                                        EditorOptionChip(if (draft.clockShowSeconds) "Seconds: ON" else "Seconds: OFF", draft.clockShowSeconds) {
                                            draft = draft.copy(clockShowSeconds = !draft.clockShowSeconds)
                                        }
                                        EditorOptionChip(if (draft.clockShowDayPill) "Day Badge: ON" else "Day Badge: OFF", draft.clockShowDayPill) {
                                            draft = draft.copy(clockShowDayPill = !draft.clockShowDayPill)
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Clock Size (${(draft.clockScale * 100).roundToInt()}%)", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(120.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.clockScale,
                                            onValueChange = { draft = draft.copy(clockScale = it) },
                                            valueRange = 0.6f..1.6f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                1 -> {
                                    Text("Clock Typography (${XosClockFonts.all.size} XOS Fonts)", color = IosAppPalette.SystemBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    val liveClockSample = remember(now, draft.clockUse24Hour) {
                                        formatClockPreviewTime(now, draft.clockUse24Hour)
                                    }
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(XosClockFonts.all, key = { it.id }) { spec ->
                                            XosLiveClockFontCard(
                                                spec = spec,
                                                selected = draft.clockFontIndex == spec.id,
                                                formattedTime = liveClockSample,
                                                accentColor = IosAppPalette.SystemBlue,
                                                isLightSurface = false,
                                                italic = draft.clockItalic,
                                                testTag = "lock_font_card_${spec.id}",
                                                onClick = { draft = draft.copy(clockFontIndex = spec.id) }
                                            )
                                        }
                                    }

                                    Text("Material & Glass Appearance", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    val isGlassClock = draft.clockAppearance in listOf(1, 2, 4, 7)
                                    LiquidDropletSegmentedControl(
                                        options = listOf("Glass", "Solid"),
                                        selectedIndex = if (isGlassClock) 0 else 1,
                                        onSelect = { sel ->
                                            draft = draft.copy(clockAppearance = if (sel == 0) 7 else 0)
                                        },
                                        isLightSurface = false,
                                        accentColor = IosAppPalette.SystemBlue,
                                        height = 38.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTagPrefix = "lock_glass_solid"
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        XosClockOptions.appearanceNames.forEachIndexed { idx, mat ->
                                            EditorOptionChip(mat, draft.clockAppearance == idx) {
                                                draft = draft.copy(clockAppearance = idx)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        EditorOptionChip(if (draft.clockItalic) "Italic: ON" else "Italic: OFF", draft.clockItalic) {
                                            draft = draft.copy(clockItalic = !draft.clockItalic)
                                        }
                                        EditorOptionChip("Reset Type", false) {
                                            draft = draft.copy(
                                                clockLetterSpacingDelta = 0f,
                                                clockOutlineWidth = 3.4f,
                                                clockShadowIntensity = 1.0f,
                                                clockWeight = 350,
                                                clockOpacity = 0.92f,
                                                clockVerticalStretch = if (draft.clockStyle == 6) 1.48f else 1.0f,
                                                clockItalic = false
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Weight (${draft.clockWeight})", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(104.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.clockWeight.toFloat(),
                                            onValueChange = { draft = draft.copy(clockWeight = ((it / 50f).roundToInt() * 50).coerceIn(100, 900)) },
                                            valueRange = 100f..900f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Height (${(draft.clockVerticalStretch * 100).roundToInt()}%)", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(104.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.clockVerticalStretch,
                                            onValueChange = { draft = draft.copy(clockVerticalStretch = it.coerceIn(0.85f, 2.15f)) },
                                            valueRange = 0.85f..2.15f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Opacity (${(draft.clockOpacity * 100).roundToInt()}%)", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(104.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.clockOpacity,
                                            onValueChange = { draft = draft.copy(clockOpacity = it.coerceIn(0.25f, 1.0f)) },
                                            valueRange = 0.25f..1.0f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Spacing (${draft.clockLetterSpacingDelta.roundToInt()})", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(104.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.clockLetterSpacingDelta,
                                            onValueChange = { draft = draft.copy(clockLetterSpacingDelta = it) },
                                            valueRange = -6f..8f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Outline (${String.format("%.1f", draft.clockOutlineWidth)}dp)", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(104.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.clockOutlineWidth,
                                            onValueChange = { draft = draft.copy(clockOutlineWidth = it) },
                                            valueRange = 1.2f..7.0f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Shadow (${(draft.clockShadowIntensity * 100).roundToInt()}%)", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(104.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.clockShadowIntensity,
                                            onValueChange = { draft = draft.copy(clockShadowIntensity = it) },
                                            valueRange = 0f..1.6f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                2 -> {
                                    val previewLightForEditor = remember(styledPreviewWall) {
                                        WallpaperStore.analyzeZones(styledPreviewWall).clockLight
                                    }
                                    TextColorModeSelectorRow(
                                        selectedMode = draft.textColorMode,
                                        resolvedAutoIsLightBg = previewLightForEditor,
                                        accentColor = IosAppPalette.SystemBlue,
                                        textColor = Color.White,
                                        subTextColor = Color.White.copy(0.70f),
                                        rowBgColor = Color.White.copy(0.08f),
                                        testTagPrefix = "lock_text_color_mode",
                                        onSelect = { mode ->
                                            draft = draft.copy(textColorMode = mode, clockColorHex = XosClockOptions.COLOR_AUTO_BW)
                                        }
                                    )

                                    Text("Primary Clock Palette", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        XosClockOptions.colorSwatches.forEach { hex ->
                                            val sel = draft.clockColorHex == hex
                                            ClockColorSwatchItem(
                                                hex = hex,
                                                selected = sel,
                                                size = 32.dp,
                                                accentColor = IosAppPalette.SystemBlue,
                                                borderFallback = Color.White.copy(0.35f),
                                                onClick = { draft = draft.copy(clockColorHex = hex) }
                                            )
                                        }
                                    }

                                    Text("Secondary / Dual-Tone Minute Color", color = Color.White.copy(0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        XosClockOptions.colorSwatches.forEach { hex ->
                                            val sel = draft.clockSecondaryColorHex == hex
                                            ClockColorSwatchItem(
                                                hex = hex,
                                                selected = sel,
                                                size = 28.dp,
                                                accentColor = Color.White,
                                                borderFallback = Color.White.copy(0.30f),
                                                onClick = { draft = draft.copy(clockSecondaryColorHex = hex) }
                                            )
                                        }
                                    }

                                    // Real Wallpaper Palette -> AI Theme Generator
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Brush.horizontalGradient(listOf(Color(0xFF2C2C2E), Color(0xFF1C1C1E))))
                                            .border(1.dp, IosAppPalette.SystemBlue.copy(0.45f), RoundedCornerShape(16.dp))
                                            .clickable(enabled = !isExtractingTheme) {
                                                val bmp = styledPreviewWall ?: return@clickable
                                                isExtractingTheme = true
                                                scope.launch {
                                                    val theme = XosWallpaperThemeEngine.extractThemeFromBitmap(bmp, cfg.apiKey.v)
                                                    extractedTheme = theme
                                                    draft = draft.copy(clockColorHex = theme.accentArgb.toLong() and 0xFFFFFFFFL)
                                                    applyThemeOnSave = true
                                                    isExtractingTheme = false
                                                }
                                            }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Rounded.AutoAwesome, null, tint = IosAppPalette.SystemBlue, modifier = Modifier.size(20.dp))
                                            Column {
                                                Text(
                                                    extractedTheme?.let { "AI Theme: ${it.name}" } ?: "AI Theme from Wallpaper",
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    if (isExtractingTheme) "Analyzing wallpaper chroma..."
                                                    else "Extracts real colors for Clock + Liquid Glass",
                                                    color = Color.White.copy(0.68f),
                                                    fontSize = 10.5.sp
                                                )
                                            }
                                        }
                                        if (extractedTheme != null) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                extractedTheme!!.swatches.take(3).forEach { argb ->
                                                    Box(Modifier.size(16.dp).clip(CircleShape).background(Color(argb)))
                                                }
                                            }
                                        }
                                    }
                                }
                                3 -> {
                                    Text("Wallpaper Source (Pinch/Drag preview to crop)", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(IosAppPalette.SystemBlue)
                                                .clickable {
                                                    pickGalleryWall.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Rounded.AddPhotoAlternate, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Text("Gallery", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.White.copy(alpha = 0.12f))
                                                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                                .clickable { showLibraryDialog = true }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                                .testTag("lock_editor_library_btn"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Layers, null, tint = IosAppPalette.SystemBlue, modifier = Modifier.size(16.dp))
                                            Text("Library", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        listOf(
                                            "VoidUI Obsidian" to com.example.R.drawable.img_voidui_flagship_wp,
                                            "Bolide (Default)" to com.example.R.drawable.wp_bugatti_bolide_default,
                                            "Chiron White" to com.example.R.drawable.img_bugatti_white_wp,
                                            "Giyu" to com.example.R.drawable.wp_giyu_overlook,
                                            "Tanjiro" to com.example.R.drawable.wp_tanjiro_clean,
                                            "Forest" to com.example.R.drawable.wp_anime_forest,
                                            "Mountain" to com.example.R.drawable.wp_mountain_sunset,
                                            "Aurora" to com.example.R.drawable.wp_aurora_nebula
                                        ).forEach { (lbl, resId) ->
                                            EditorOptionChip(lbl, false) {
                                                scope.launch {
                                                    val decoded = withContext(Dispatchers.IO) {
                                                        BitmapFactory.decodeResource(ctx.resources, resId)?.let { raw ->
                                                            val cropTarget = XosWindowMetrics.computeWindowCropTarget(
                                                                realWinBounds.width,
                                                                realWinBounds.height,
                                                                2048
                                                            )
                                                            XosWindowMetrics.cropBitmapToWindow(raw, cropTarget.width, cropTarget.height)
                                                        }
                                                    }
                                                    if (decoded != null) {
                                                        basePreviewWall = decoded
                                                        styledPreviewWall = decoded
                                                        previewCutout = null
                                                        depthBundle = null
                                                        wallDirty = true
                                                        draft = draft.copy(
                                                            wallpaperStyle = 0,
                                                            cropScale = 1f,
                                                            cropOffsetX = 0f,
                                                            cropOffsetY = 0f,
                                                            depthSelectedSubjectIds = ""
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Detail resolution selector (Low / Medium / High) for hair & fine edges
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("Detail", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        DepthDetailLevel.entries.forEach { lvl ->
                                            EditorOptionChip(lvl.label, detailLevel == lvl) {
                                                detailLevel = lvl
                                                DepthDetailLevel.writePref(ctx, lvl)
                                                val bmp = styledPreviewWall ?: return@EditorOptionChip
                                                val tTag = if (wallDirty) "lock_draft" else "lock"
                                                XosDepthPipeline.launchAnalysis(
                                                    scope = scope,
                                                    ctx = ctx,
                                                    source = bmp,
                                                    targetTag = tTag,
                                                    edgeRefinement = draft.depthEdgeRefinement,
                                                    forceReanalyze = true
                                                ) { b ->
                                                    if (b != null) {
                                                        depthBundle = b
                                                        previewCutout = b.foregroundCutout
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Staged Depth Processing Status Bar + Quality Gate
                                    val isProcessingDepth = pipelineState.stage != DepthProcessingStage.IDLE &&
                                        pipelineState.stage != DepthProcessingStage.READY &&
                                        pipelineState.stage != DepthProcessingStage.FAILED
                                    val qualityScore = depthBundle?.qualityScore
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(0.06f))
                                            .border(
                                                1.dp,
                                                when (pipelineState.stage) {
                                                    DepthProcessingStage.FAILED -> IosAppPalette.SystemRed.copy(0.55f)
                                                    DepthProcessingStage.READY -> IosAppPalette.SystemBlue.copy(0.45f)
                                                    else -> Color.White.copy(0.14f)
                                                },
                                                RoundedCornerShape(14.dp)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = if (!draftDepthEnabled) "Depth Effect Disabled"
                                                else pipelineState.stage.label + (depthBundle?.let {
                                                    if (it.hasManualEdits) " • Manual Mask"
                                                    else if (it.analysis.usedMlKit) " • ML Kit AI"
                                                    else " • Multi-Cue AI"
                                                } ?: ""),
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (qualityScore != null && !isProcessingDepth) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    val qColor = when (qualityScore.grade) {
                                                        "Excellent" -> IosAppPalette.SystemGreen
                                                        "Good" -> IosAppPalette.SystemBlue
                                                        else -> IosAppPalette.SystemOrange
                                                    }
                                                    Text(
                                                        text = "Depth quality: ${qualityScore.grade}",
                                                        color = qColor,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.testTag("lock_depth_quality_label")
                                                    )
                                                    if (styledPreviewWall != null) {
                                                        Text(
                                                            text = if (qualityScore.grade == "Fair") "Fix edges" else "Brush",
                                                            color = IosAppPalette.SystemBlue,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(IosAppPalette.SystemBlue.copy(alpha = 0.16f))
                                                                .clickable { showMaskEditor = true }
                                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                                                .testTag("lock_depth_fix_edges_btn")
                                                        )
                                                    }
                                                }
                                            }
                                            if (isProcessingDepth) {
                                                Spacer(Modifier.height(4.dp))
                                                LinearProgressIndicator(
                                                    progress = { pipelineState.progress.coerceIn(0.05f, 1f) },
                                                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                                                    color = IosAppPalette.SystemBlue,
                                                    trackColor = Color.White.copy(0.12f)
                                                )
                                            } else if (pipelineState.stage == DepthProcessingStage.FAILED) {
                                                Text(pipelineState.errorMessage ?: "Tap Re-analyze to retry", color = Color(0xFFFF8A80), fontSize = 10.5.sp)
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        EditorOptionChip(if (pipelineState.stage == DepthProcessingStage.FAILED) "Retry" else "Re-analyze", false) {
                                            val bmp = styledPreviewWall ?: return@EditorOptionChip
                                            val tTag = if (wallDirty) "lock_draft" else "lock"
                                            XosDepthPipeline.launchAnalysis(
                                                scope = scope,
                                                ctx = ctx,
                                                source = bmp,
                                                targetTag = tTag,
                                                edgeRefinement = draft.depthEdgeRefinement,
                                                forceReanalyze = true
                                            ) { b ->
                                                if (b != null) {
                                                    depthBundle = b
                                                    previewCutout = b.foregroundCutout
                                                    draft = draft.copy(depthSelectedSubjectIds = "")
                                                }
                                            }
                                        }
                                    }

                                    // Smart Composition Advisor Card (Overlap / Subject Position check + 1-Tap Auto-Frame)
                                    compositionReport?.let { rep ->
                                        val isWarn = rep.suitability != CompositionSuitability.OPTIMAL_OVERLAP
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isWarn) IosAppPalette.SystemOrange.copy(0.14f) else IosAppPalette.SystemBlue.copy(0.14f))
                                                .border(1.dp, if (isWarn) IosAppPalette.SystemOrange.copy(0.45f) else IosAppPalette.SystemBlue.copy(0.38f), RoundedCornerShape(14.dp))
                                                .padding(11.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text(rep.headline, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                if (rep.recommendedClockOffsetY != null || rep.recommendedClockScale != null || rep.recommendedCropScale != null) {
                                                    EditorOptionChip("Auto-Frame", false) {
                                                        val nextOffsetY = rep.recommendedClockOffsetY ?: draft.clockOffsetY
                                                        val maxStretchForAuto = (2.15f - (nextOffsetY.coerceAtLeast(0f) / 700f)).coerceIn(1.30f, 2.15f)
                                                        draft = draft.copy(
                                                            clockOffsetY = nextOffsetY,
                                                            clockScale = rep.recommendedClockScale ?: draft.clockScale,
                                                            clockVerticalStretch = draft.clockVerticalStretch.coerceIn(0.85f, maxStretchForAuto),
                                                            cropScale = rep.recommendedCropScale ?: draft.cropScale,
                                                            cropOffsetY = rep.recommendedCropOffsetY ?: draft.cropOffsetY,
                                                            clockBehindSubject = rep.recommendedClockBehindSubject
                                                        )
                                                    }
                                                }
                                            }
                                            Text(rep.recommendation, color = Color.White.copy(0.75f), fontSize = 10.5.sp)
                                        }
                                    }

                                    // Multi-Subject Selector Chips (when multiple subjects detected)
                                    val detectedSubjects = depthBundle?.analysis?.subjects.orEmpty()
                                    if (detectedSubjects.size > 1) {
                                        Text("Detected Subjects (${detectedSubjects.size})", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        val currentIds = draft.depthSelectedSubjectIds.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            EditorOptionChip("All Subjects", currentIds.isEmpty()) {
                                                val b = depthBundle ?: return@EditorOptionChip
                                                draft = draft.copy(depthSelectedSubjectIds = "")
                                                scope.launch {
                                                    val rebuilt = XosDepthPipeline.rebuildLayersFromMask(
                                                        ctx, styledPreviewWall ?: return@launch, b,
                                                        b.analysis.baseAiAlphaMask, emptySet(), draft.depthEdgeRefinement, false
                                                    )
                                                    depthBundle = rebuilt
                                                    previewCutout = rebuilt.foregroundCutout
                                                }
                                            }
                                            detectedSubjects.forEach { subj ->
                                                val isSel = subj.id in currentIds
                                                EditorOptionChip("${subj.label} (${(subj.areaFraction * 100).roundToInt()}%)", isSel) {
                                                    val b = depthBundle ?: return@EditorOptionChip
                                                    val nextSet = if (isSel) currentIds - subj.id else currentIds + subj.id
                                                    val nextCsv = nextSet.sorted().joinToString(",")
                                                    draft = draft.copy(depthSelectedSubjectIds = nextCsv)
                                                    scope.launch {
                                                        val combined = IntelligentSegmentation.combineSelectedSubjectMasks(b.analysis, nextSet)
                                                        val rebuilt = XosDepthPipeline.rebuildLayersFromMask(
                                                            ctx, styledPreviewWall ?: return@launch, b,
                                                            combined, nextSet, draft.depthEdgeRefinement, false
                                                        )
                                                        depthBundle = rebuilt
                                                        previewCutout = rebuilt.foregroundCutout
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text("Depth Effect Active", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            Text("AI subject isolation layer", color = Color.White.copy(0.6f), fontSize = 10.5.sp)
                                        }
                                        IosLiquidGlassSwitch(
                                            checked = draftDepthEnabled,
                                            onCheckedChange = { enabled ->
                                                draftDepthEnabled = enabled
                                                if (enabled && styledPreviewWall != null && previewCutout != null) {
                                                    showFodPreview = true
                                                }
                                            }
                                        )
                                    }

                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text("Clock Behind Subject", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            Text("Tuck lock clock behind Layer B cutout", color = Color.White.copy(0.6f), fontSize = 10.5.sp)
                                        }
                                        IosLiquidGlassSwitch(
                                            checked = draft.clockBehindSubject,
                                            onCheckedChange = { draft = draft.copy(clockBehindSubject = it) }
                                        )
                                    }

                                    // Fine Tuning Sliders
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Subject Opacity (${(draft.depthSubjectVisibility * 100).roundToInt()}%)", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(126.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.depthSubjectVisibility,
                                            onValueChange = { draft = draft.copy(depthSubjectVisibility = it) },
                                            valueRange = 0.25f..1.0f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Edge Trim (${(draft.depthEdgeRefinement * 100).roundToInt()}%)", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(126.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.depthEdgeRefinement,
                                            onValueChange = { draft = draft.copy(depthEdgeRefinement = it) },
                                            onValueChangeFinished = {
                                                val b = depthBundle ?: return@IosLiquidGlassSlider
                                                val wBmp = styledPreviewWall ?: return@IosLiquidGlassSlider
                                                scope.launch {
                                                    val rebuilt = XosDepthPipeline.rebuildLayersFromMask(
                                                        ctx, wBmp, b, b.editedAlphaMask, b.selectedSubjectIds,
                                                        draft.depthEdgeRefinement, b.hasManualEdits
                                                    )
                                                    depthBundle = rebuilt
                                                    previewCutout = rebuilt.foregroundCutout
                                                }
                                            },
                                            valueRange = 0f..1f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("3D Parallax (${(draft.depthIntensity * 100).roundToInt()}%)", color = Color.White, fontSize = 11.5.sp, modifier = Modifier.width(126.dp))
                                        IosLiquidGlassSlider(
                                            value = draft.depthIntensity,
                                            onValueChange = { draft = draft.copy(depthIntensity = it) },
                                            valueRange = 0f..2f,
                                            accentColor = IosAppPalette.SystemBlue,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (styledPreviewWall != null) {
                                            EditorOptionChip("Play FoD", showFodPreview) {
                                                showFodPreview = true
                                            }
                                            EditorOptionChip("FoD Style", false) {
                                                showFodStyleDialog = true
                                            }
                                        }
                                        if (depthBundle != null && styledPreviewWall != null) {
                                            EditorOptionChip("Pick Subjects", showSubjectPicker) {
                                                showSubjectPicker = true
                                            }
                                            EditorOptionChip("Refine Mask (Brush)", depthBundle?.hasManualEdits == true) {
                                                showMaskEditor = true
                                            }
                                        }
                                        EditorOptionChip("Reset Crop", false) {
                                            draft = draft.copy(cropScale = 1f, cropOffsetX = 0f, cropOffsetY = 0f)
                                        }
                                        EditorOptionChip("Center Clock", false) {
                                            draft = draft.copy(clockOffsetX = 0f, clockOffsetY = 0f, clockScale = 1f)
                                        }
                                        EditorOptionChip(if (draftParallaxEnabled) "Parallax: ON" else "Parallax: OFF", draftParallaxEnabled) {
                                            draftParallaxEnabled = !draftParallaxEnabled
                                        }
                                    }
                                }
                                else -> {
                                    Text("XOS 16 Artistic Wallpaper Stylizer", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Text("Applies non-destructive pixel styles to your lock wallpaper:", color = Color.White.copy(0.6f), fontSize = 11.sp)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("Original", "Anime Cel-Glow", "Doodle Ink", "Cyber Duotone").forEachIndexed { idx, name ->
                                            EditorOptionChip(name, draft.wallpaperStyle == idx) {
                                                draft = draft.copy(wallpaperStyle = idx)
                                            }
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text("Depth Character Apply Glow", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            Text("Particle scan burst inside subject on apply", color = Color.White.copy(0.6f), fontSize = 10.5.sp)
                                        }
                                        IosLiquidGlassSwitch(
                                            checked = draftGlowEnabled,
                                            onCheckedChange = { draftGlowEnabled = it }
                                        )
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text("Always-On Display (AOD) Preview", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            Text("Dim lock wallpaper to inspect ambient clock visibility", color = Color.White.copy(0.6f), fontSize = 10.5.sp)
                                        }
                                        IosLiquidGlassSwitch(
                                            checked = aodPreview,
                                            onCheckedChange = { aodPreview = it },
                                            modifier = Modifier.testTag("lock_aod_preview_switch")
                                        )
                                    }
                                    Text("Wallpaper Auto-Rotate", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(0 to "Off", 1 to "1h", 6 to "6h", 24 to "24h").forEach { (hrs, lbl) ->
                                            EditorOptionChip(lbl, rotateHours == hrs) {
                                                rotateHours = hrs
                                                cfg.autoRotateWallHours.set(hrs)
                                                XosWallpaperAutoRotateReceiver.scheduleAutoRotate(ctx, hrs)
                                                Toast.makeText(
                                                    ctx,
                                                    if (hrs == 0) "Wallpaper auto-rotate disabled" else "Wallpaper rotates every $lbl",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

            if (showSubjectPicker && styledPreviewWall != null && depthBundle != null) {
                SubjectPickerDialog(
                    wallpaper = styledPreviewWall!!,
                    bundle = depthBundle!!,
                    edgeRefinement = draft.depthEdgeRefinement,
                    onFixEdges = {
                        showSubjectPicker = false
                        showMaskEditor = true
                    },
                    onApplySelection = { selIds, editedMask ->
                        showSubjectPicker = false
                        val wBmp = styledPreviewWall ?: return@SubjectPickerDialog
                        val curBundle = depthBundle ?: return@SubjectPickerDialog
                        draft = draft.copy(depthSelectedSubjectIds = selIds.sorted().joinToString(","))
                        scope.launch {
                            val rebuilt = XosDepthPipeline.rebuildLayersFromMask(
                                ctx = ctx,
                                source = wBmp,
                                bundle = curBundle,
                                newAlphaMask = editedMask,
                                selectedSubjectIds = selIds,
                                edgeRefinement = draft.depthEdgeRefinement,
                                hasManualEdits = true
                            )
                            depthBundle = rebuilt
                            previewCutout = rebuilt.foregroundCutout
                            Toast.makeText(ctx, "Subjects updated (${selIds.size} selected)", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { showSubjectPicker = false }
                )
            }

            if (showMaskEditor && styledPreviewWall != null && depthBundle != null) {
                DepthMaskRefinementDialog(
                    wallpaper = styledPreviewWall!!,
                    bundle = depthBundle!!,
                    clockSnapshot = draft,
                    isLightWallpaper = WallpaperStore.analyzeZones(styledPreviewWall).clockLight,
                    viewportRefWidthPx = deviceScreenWidthPx,
                    onApplyMask = { updatedMask ->
                        showMaskEditor = false
                        val wBmp = styledPreviewWall ?: return@DepthMaskRefinementDialog
                        val curBundle = depthBundle ?: return@DepthMaskRefinementDialog
                        scope.launch {
                            val rebuilt = XosDepthPipeline.rebuildLayersFromMask(
                                ctx = ctx,
                                source = wBmp,
                                bundle = curBundle,
                                newAlphaMask = updatedMask,
                                selectedSubjectIds = curBundle.selectedSubjectIds,
                                edgeRefinement = draft.depthEdgeRefinement,
                                hasManualEdits = true
                            )
                            depthBundle = rebuilt
                            previewCutout = rebuilt.foregroundCutout
                            Toast.makeText(ctx, "Manual subject mask updated", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { showMaskEditor = false }
                )
            }

            if (showFodStyleDialog) {
                FodCustomizeDialog(
                    initial = fodConfig,
                    onSave = { fodConfig = it },
                    onPlayPreview = {
                        fodConfig = it
                        showFodStyleDialog = false
                        showFodPreview = true
                    },
                    onDismiss = { showFodStyleDialog = false }
                )
            }

            if (showLibraryDialog) {
                Dialog(
                    onDismissRequest = { showLibraryDialog = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    WallpaperLibraryScreen(
                        initialTarget = WallpaperTarget.LOCK,
                        onAppliedWithFod = { wallBmp, cutBmp, _, _ ->
                            showLibraryDialog = false
                            basePreviewWall = wallBmp
                            styledPreviewWall = wallBmp
                            previewCutout = cutBmp
                            wallDirty = false
                            showFodPreview = true
                        },
                        onFixEdges = { _, _ ->
                            showLibraryDialog = false
                            showMaskEditor = true
                        },
                        onBack = { showLibraryDialog = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .springPress()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) IosAppPalette.SystemBlue.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.09f))
            .border(1.dp, if (selected) IosAppPalette.SystemBlue else Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(0.88f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
