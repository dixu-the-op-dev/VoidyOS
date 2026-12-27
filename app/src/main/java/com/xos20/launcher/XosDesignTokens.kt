package com.xos20.launcher

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.view.RoundedCorner
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.liquidGlass
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Part 7: Unified Design Tokens & Visual Aesthetics Pack.
 */
object XosRadius {
    val r8: Dp = 8.dp
    val r12: Dp = 12.dp
    val r16: Dp = 16.dp
    val r22: Dp = 22.dp
    val r28: Dp = 28.dp
    val r36: Dp = 36.dp
    val full: Dp = 9999.dp
}

object XosSpacing {
    val s4: Dp = 4.dp
    val s8: Dp = 8.dp
    val s12: Dp = 12.dp
    val s16: Dp = 16.dp
    val s24: Dp = 24.dp
    val s32: Dp = 32.dp
}

object XosElevation {
    val e1: Dp = 2.dp
    val e2: Dp = 8.dp
    val e3: Dp = 20.dp
}

object XosIconTokens {
    val sm: Dp = 16.dp
    val md: Dp = 20.dp
    val lg: Dp = 24.dp
    val hero: Dp = 32.dp
}

object XosFontFamilies {
    val display: FontFamily by lazy { FontFamily(Font(R.font.outfit, FontWeight.SemiBold)) }
    val body: FontFamily by lazy { FontFamily(Font(R.font.inter, FontWeight.Normal)) }
    val mono: FontFamily by lazy { FontFamily(Font(R.font.jetbrains_mono, FontWeight.Medium)) }
}

object XosTypography {
    val display = TextStyle(
        fontFamily = XosFontFamilies.display,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp
    )
    val title = TextStyle(
        fontFamily = XosFontFamilies.display,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    )
    val body = TextStyle(
        fontFamily = XosFontFamilies.body,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 20.sp
    )
    val label = TextStyle(
        fontFamily = XosFontFamilies.body,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 16.sp
    )
    val caption = TextStyle(
        fontFamily = XosFontFamilies.body,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
}

enum class GlassHierarchyLayer(val slot: GlassSlot, val elevation: Dp) {
    BACKGROUND(GlassSlot.Widget, 0.dp),
    CONTENT(GlassSlot.Card, XosElevation.e1),
    FLOATING_BAR(GlassSlot.Dock, XosElevation.e2),
    PANEL(GlassSlot.Panel, XosElevation.e3),
    OVERLAY(GlassSlot.Pill, XosElevation.e3)
}

enum class XosThemeAppearance { AUTO, LIGHT, DARK }

private val DEFAULT_XOS_PALETTE = listOf(
    0xFF0A84FF.toInt(),
    0xFF38BDF8.toInt(),
    0xFF6366F1.toInt(),
    0xFF10B981.toInt(),
    0xFFF59E0B.toInt()
)

enum class VoidOsStyle(
    val label: String,
    val subtitle: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val neutralRimHex: Long,
    val positiveHex: Long,
    val surfaceHex: Long,
    val blurDp: Float,
    val bevelDp: Float,
    val strengthDp: Float,
    val chroma: Float,
    val tintAlpha: Float,
    val speedScale: Float
) {
    BALANCED(
        label = "Balanced",
        subtitle = "Unified iOS • HyperOS • ColorOS • XOS fusion",
        primaryHex = 0xFF38BDF8,
        secondaryHex = 0xFF0A84FF,
        neutralRimHex = 0xFF94A3B8,
        positiveHex = 0xFF10B981,
        surfaceHex = 0xFF0B0E14,
        blurDp = 0.0f,
        bevelDp = 8.5f,
        strengthDp = 48.0f,
        chroma = 0.40f,
        tintAlpha = 0.11f,
        speedScale = 1.0f
    ),
    IOS(
        label = "iOS",
        subtitle = "Super Liquid Glass optical refraction & squircles",
        primaryHex = 0xFF007AFF,
        secondaryHex = 0xFF5AC8FA,
        neutralRimHex = 0xFFE5E7EB,
        positiveHex = 0xFF34C759,
        surfaceHex = 0xFF000000,
        blurDp = 2.5f,
        bevelDp = 24f,
        strengthDp = 34f,
        chroma = 0.18f,
        tintAlpha = 0.05f,
        speedScale = 1.05f
    ),
    HYPER_OS(
        label = "HyperOS",
        subtitle = "Clean frosted depth tiles & electric cobalt accents",
        primaryHex = 0xFF2563EB,
        secondaryHex = 0xFF60A5FA,
        neutralRimHex = 0xFFCBD5E1,
        positiveHex = 0xFF0EA5E9,
        surfaceHex = 0xFF0B0F17,
        blurDp = 6.0f,
        bevelDp = 22f,
        strengthDp = 28f,
        chroma = 0.16f,
        tintAlpha = 0.085f,
        speedScale = 0.92f
    ),
    COLOR_OS(
        label = "ColorOS",
        subtitle = "Aquamorphic fluid cards & deep obsidian contrast",
        primaryHex = 0xFF00B894,
        secondaryHex = 0xFF34D399,
        neutralRimHex = 0xFFA7F3D0,
        positiveHex = 0xFF0EA5E9,
        surfaceHex = 0xFF0A0D10,
        blurDp = 4.5f,
        bevelDp = 24f,
        strengthDp = 30f,
        chroma = 0.17f,
        tintAlpha = 0.07f,
        speedScale = 0.95f
    ),
    XOS(
        label = "XOS",
        subtitle = "Crisp tactical contrast & flagship amber highlights",
        primaryHex = 0xFFFF6D00,
        secondaryHex = 0xFFFB923C,
        neutralRimHex = 0xFF94A3B8,
        positiveHex = 0xFFFACC15,
        surfaceHex = 0xFF0D1117,
        blurDp = 3.2f,
        bevelDp = 22f,
        strengthDp = 28f,
        chroma = 0.16f,
        tintAlpha = 0.065f,
        speedScale = 0.86f
    );

    val primaryColor: Color get() = Color(primaryHex)
    val secondaryColor: Color get() = Color(secondaryHex)
    val neutralRimColor: Color get() = Color(neutralRimHex)
    val positiveColor: Color get() = Color(positiveHex)
    val surfaceColor: Color get() = Color(surfaceHex)
    val paletteArgb: List<Int>
        get() = listOf(
            primaryHex.toInt(),
            secondaryHex.toInt(),
            neutralRimHex.toInt(),
            positiveHex.toInt(),
            surfaceHex.toInt()
        )
}

object VoidOsStyleStore {
    private const val PREF = "xos_design_tokens"
    private const val K_OS_STYLE = "void_os_style"

    var current by mutableStateOf(VoidOsStyle.BALANCED)
        private set

    private val _state = MutableStateFlow(VoidOsStyle.BALANCED)
    val state: StateFlow<VoidOsStyle> = _state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(ctx: Context): VoidOsStyle {
        if (!loaded) {
            val sp = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            val raw = sp.getString(K_OS_STYLE, VoidOsStyle.BALANCED.name)
            val parsed = runCatching { VoidOsStyle.valueOf(raw ?: VoidOsStyle.BALANCED.name) }
                .getOrDefault(VoidOsStyle.BALANCED)
            current = parsed
            _state.value = parsed
            loaded = true
        }
        return current
    }

    fun apply(ctx: Context, style: VoidOsStyle) {
        current = style
        _state.value = style
        loaded = true
        ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(K_OS_STYLE, style.name)
            .apply()
        XosThemeStore.applyOsStylePalette(ctx, style)
        com.xos20.launcher.liquidglass.VoidyGlassConfig.applyOsStyle(ctx, style)
    }

    fun cycleNext(ctx: Context): VoidOsStyle {
        val all = VoidOsStyle.entries
        val next = all[(load(ctx).ordinal + 1) % all.size]
        apply(ctx, next)
        return next
    }
}

data class XosThemeState(
    val appearance: XosThemeAppearance = XosThemeAppearance.AUTO,
    val highContrast: Boolean = false,
    val useDynamicAccent: Boolean = true,
    val wallpaperAccentArgb: Int = 0xFF38BDF8.toInt(),
    val manualAccentArgb: Int = 0xFF38BDF8.toInt(),
    val paletteArgb: List<Int> = DEFAULT_XOS_PALETTE
) {
    val activeAccent: Color
        get() = Color(if (useDynamicAccent) wallpaperAccentArgb else manualAccentArgb)

    val activePalette: List<Color>
        get() = paletteArgb.take(5).let { list ->
            if (list.size == 5) list.map { Color(it) }
            else (list + DEFAULT_XOS_PALETTE).take(5).map { Color(it) }
        }
}

object XosThemeStore {
    private const val PREF = "xos_design_tokens"
    private const val K_APPEARANCE = "appearance"
    private const val K_HIGH_CONTRAST = "high_contrast"
    private const val K_DYNAMIC_ACCENT = "dynamic_accent"
    private const val K_WALL_ACCENT = "wall_accent"
    private const val K_MANUAL_ACCENT = "manual_accent"
    private const val K_PALETTE_CSV = "wall_palette_csv"

    private val _state = MutableStateFlow(XosThemeState())
    val state: StateFlow<XosThemeState> = _state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(ctx: Context): XosThemeState {
        if (!loaded) {
            val sp = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            val appStr = sp.getString(K_APPEARANCE, XosThemeAppearance.AUTO.name)
            val appearance = runCatching { XosThemeAppearance.valueOf(appStr ?: "AUTO") }
                .getOrDefault(XosThemeAppearance.AUTO)
            val csv = sp.getString(K_PALETTE_CSV, null)
            val parsedPalette = csv?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size >= 5 }
                ?: DEFAULT_XOS_PALETTE
            _state.value = XosThemeState(
                appearance = appearance,
                highContrast = sp.getBoolean(K_HIGH_CONTRAST, false),
                useDynamicAccent = sp.getBoolean(K_DYNAMIC_ACCENT, true),
                wallpaperAccentArgb = sp.getInt(K_WALL_ACCENT, 0xFF38BDF8.toInt()),
                manualAccentArgb = sp.getInt(K_MANUAL_ACCENT, 0xFF38BDF8.toInt()),
                paletteArgb = parsedPalette.take(5)
            )
            loaded = true
        }
        return _state.value
    }

    fun update(ctx: Context, transform: (XosThemeState) -> XosThemeState) {
        val next = transform(load(ctx))
        _state.value = next
        ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(K_APPEARANCE, next.appearance.name)
            .putBoolean(K_HIGH_CONTRAST, next.highContrast)
            .putBoolean(K_DYNAMIC_ACCENT, next.useDynamicAccent)
            .putInt(K_WALL_ACCENT, next.wallpaperAccentArgb)
            .putInt(K_MANUAL_ACCENT, next.manualAccentArgb)
            .putString(K_PALETTE_CSV, next.paletteArgb.take(5).joinToString(","))
            .apply()
    }

    fun applyOsStylePalette(ctx: Context, style: VoidOsStyle) {
        val palette = style.paletteArgb
        update(ctx) {
            it.copy(
                useDynamicAccent = true,
                wallpaperAccentArgb = palette[0],
                manualAccentArgb = palette[0],
                paletteArgb = palette
            )
        }
    }

    fun updateWallpaperPalette(ctx: Context, palette: List<Int>) {
        if (palette.isEmpty()) return
        val normalized = (palette + DEFAULT_XOS_PALETTE).take(5)
        update(ctx) {
            it.copy(
                wallpaperAccentArgb = normalized.first(),
                paletteArgb = normalized
            )
        }
    }

    fun updateWallpaperAccent(ctx: Context, bitmap: Bitmap?) {
        if (bitmap == null) return
        val accent = extractAccentFromBitmap(bitmap)
        update(ctx) { it.copy(wallpaperAccentArgb = accent.toArgb()) }
    }

    fun extractAccentFromBitmap(bitmap: Bitmap): Color {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return Color(0xFF38BDF8)
        val stepX = max(1, bitmap.width / 16)
        val stepY = max(1, bitmap.height / 16)
        var bestSat = -1f
        var bestR = 56
        var bestG = 189
        var bestB = 248
        val hsv = FloatArray(3)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val px = bitmap.getPixel(x, y)
                android.graphics.Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val valB = hsv[2]
                // Prefer vivid mid-bright wallpaper accents suitable for Dark & Light glass
                val score = sat * (1f - kotlin.math.abs(valB - 0.65f))
                if (valB in 0.25f..0.95f && score > bestSat) {
                    bestSat = score
                    bestR = android.graphics.Color.red(px)
                    bestG = android.graphics.Color.green(px)
                    bestB = android.graphics.Color.blue(px)
                }
                x += stepX
            }
            y += stepY
        }
        return Color(bestR, bestG, bestB)
    }
}

/**
 * Optional off-by-default UI Sound Design (soft taps, charge chime, Jarvis wake sound).
 */
object XosUiSoundDesign {
    private const val PREF = "xos_design_tokens"
    private const val K_UI_SFX = "ui_sfx_enabled"
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    var enabled by mutableStateOf(false)
        private set

    @Volatile
    private var loaded = false

    fun load(ctx: Context): Boolean {
        if (!loaded) {
            enabled = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getBoolean(K_UI_SFX, false)
            loaded = true
        }
        return enabled
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        enabled = on
        loaded = true
        ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putBoolean(K_UI_SFX, on).apply()
    }

    fun playSoftTap(ctx: Context) {
        if (!load(ctx)) return
        scope.launch { playShortTone(freqHz = 760.0, durationSec = 0.035f, gain = 0.28f) }
    }

    fun playChargeChime(ctx: Context) {
        if (!load(ctx)) return
        scope.launch { playShortTone(freqHz = 587.33, durationSec = 0.14f, gain = 0.42f, harmonic = 1.5) }
    }

    fun playJarvisWake(ctx: Context) {
        if (!load(ctx)) return
        XosSfxEngine.play(XosSfxEvent.WAKE_CHIME, ctx)
    }

    private suspend fun playShortTone(freqHz: Double, durationSec: Float, gain: Float, harmonic: Double = 2.0) {
        val count = (SAMPLE_RATE * durationSec).roundToInt().coerceAtLeast(1)
        val pcm = ShortArray(count)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until count) {
            val u = i.toFloat() / (count - 1).coerceAtLeast(1)
            val env = sin(u * PI).toFloat() * exp(-u * 4.5f)
            p1 += 2.0 * PI * freqHz / SAMPLE_RATE
            p2 += 2.0 * PI * (freqHz * harmonic) / SAMPLE_RATE
            val v = (sin(p1) * 0.72 + sin(p2) * 0.28) * env
            pcm[i] = (v * 16000.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return
        try {
            if (track.write(pcm, 0, pcm.size) > 0) {
                runCatching { track.setVolume(gain) }
                runCatching { track.play() }
                delay((durationSec * 1000f).toLong() + 30L)
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}

/**
 * Part 8: Window Size Classes, Foldable & Rounded Display Insets, and Layout Adaptation.
 */
enum class XosWindowWidthClass { COMPACT, MEDIUM, EXPANDED }

enum class XosNavMode { GESTURE, THREE_BUTTON }

data class XosDisplayAdaptivity(
    val widthDp: Float,
    val heightDp: Float,
    val widthClass: XosWindowWidthClass,
    val isLandscape: Boolean,
    val isSmallPhone: Boolean,
    val isTablet: Boolean,
    val useTwoPaneLayout: Boolean,
    val drawerColumns: Int,
    val homeColumns: Int,
    val topRoundedCornerDp: Float,
    val bottomRoundedCornerDp: Float,
    val cutoutTopDp: Float,
    val cutoutStartDp: Float,
    val cutoutEndDp: Float,
    val navMode: XosNavMode,
    val fontScale: Float
)

object XosAdaptability {
    fun classifyWidth(widthDp: Float): XosWindowWidthClass = when {
        widthDp < 600f -> XosWindowWidthClass.COMPACT
        widthDp < 840f -> XosWindowWidthClass.MEDIUM
        else -> XosWindowWidthClass.EXPANDED
    }

    fun compute(
        widthDp: Float,
        heightDp: Float,
        fontScale: Float = 1f,
        topCornerDp: Float = 24f,
        bottomCornerDp: Float = 28f,
        cutoutTopDp: Float = 0f,
        cutoutStartDp: Float = 0f,
        cutoutEndDp: Float = 0f,
        navBarBottomDp: Float = 20f
    ): XosDisplayAdaptivity {
        val widthClass = classifyWidth(widthDp)
        val isLandscape = widthDp > heightDp
        val isTablet = widthClass == XosWindowWidthClass.EXPANDED
        val isSmallPhone = min(widthDp, heightDp) < 360f
        val drawerCols = when (widthClass) {
            XosWindowWidthClass.COMPACT -> if (isLandscape) 6 else 4
            XosWindowWidthClass.MEDIUM -> 5
            XosWindowWidthClass.EXPANDED -> 7
        }
        val homeCols = when (widthClass) {
            XosWindowWidthClass.COMPACT -> 4
            XosWindowWidthClass.MEDIUM -> 5
            XosWindowWidthClass.EXPANDED -> 6
        }
        val navMode = if (navBarBottomDp >= 38f) XosNavMode.THREE_BUTTON else XosNavMode.GESTURE
        return XosDisplayAdaptivity(
            widthDp = widthDp,
            heightDp = heightDp,
            widthClass = widthClass,
            isLandscape = isLandscape,
            isSmallPhone = isSmallPhone,
            isTablet = isTablet,
            useTwoPaneLayout = widthClass != XosWindowWidthClass.COMPACT,
            drawerColumns = drawerCols,
            homeColumns = homeCols,
            topRoundedCornerDp = topCornerDp.coerceIn(0f, 56f),
            bottomRoundedCornerDp = bottomCornerDp.coerceIn(0f, 56f),
            cutoutTopDp = cutoutTopDp.coerceAtLeast(0f),
            cutoutStartDp = cutoutStartDp.coerceAtLeast(0f),
            cutoutEndDp = cutoutEndDp.coerceAtLeast(0f),
            navMode = navMode,
            fontScale = fontScale.coerceIn(0.85f, 2.5f)
        )
    }

    fun readCurrent(ctx: Context): XosDisplayAdaptivity {
        val cfg = ctx.resources.configuration
        val dm = ctx.resources.displayMetrics
        val density = dm.density.coerceAtLeast(1f)
        val widthDp = cfg.screenWidthDp.toFloat().takeIf { it > 0f } ?: (dm.widthPixels / density)
        val heightDp = cfg.screenHeightDp.toFloat().takeIf { it > 0f } ?: (dm.heightPixels / density)

        var topCornerDp = 24f
        var bottomCornerDp = 28f
        var cutoutTopDp = 0f
        var cutoutStartDp = 0f
        var cutoutEndDp = 0f
        var navBottomDp = 20f

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val metrics = runCatching { wm?.currentWindowMetrics }.getOrNull()
            val wi = metrics?.windowInsets
            val cutout = wi?.displayCutout
            if (cutout != null) {
                cutoutTopDp = cutout.safeInsetTop / density
                cutoutStartDp = cutout.safeInsetLeft / density
                cutoutEndDp = cutout.safeInsetRight / density
            }
            val navInsets = wi?.getInsets(WindowInsets.Type.navigationBars())
            if (navInsets != null) {
                navBottomDp = navInsets.bottom / density
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wi != null) {
                val tl = wi.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
                val tr = wi.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
                val bl = wi.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
                val br = wi.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
                if (tl > 0 || tr > 0) topCornerDp = max(tl, tr) / density
                if (bl > 0 || br > 0) bottomCornerDp = max(bl, br) / density
            }
        }
        return compute(
            widthDp = widthDp,
            heightDp = heightDp,
            fontScale = cfg.fontScale,
            topCornerDp = topCornerDp,
            bottomCornerDp = bottomCornerDp,
            cutoutTopDp = cutoutTopDp,
            cutoutStartDp = cutoutStartDp,
            cutoutEndDp = cutoutEndDp,
            navBarBottomDp = navBottomDp
        )
    }
}

@Composable
fun rememberXosAdaptivity(): XosDisplayAdaptivity {
    val ctx = LocalContext.current
    val cfg = LocalConfiguration.current
    return remember(cfg.screenWidthDp, cfg.screenHeightDp, cfg.orientation, cfg.fontScale, cfg.layoutDirection) {
        XosAdaptability.readCurrent(ctx)
    }
}

/**
 * Reusable Part 7 Visual Components: Empty State, Skeleton Shimmer (M4), Glass Toast (M8), Glass Dialog (L9).
 */
@Composable
fun XosEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = XosThemeStore.state.value.activeAccent,
    ink: Color = Color.White
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(XosSpacing.s24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(XosSpacing.s12)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(XosIconTokens.hero))
        }
        Text(
            text = title,
            style = XosTypography.title,
            color = ink,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = XosTypography.body,
            color = ink.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp)
        )
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            shape = CircleShape,
            modifier = Modifier.heightIn(min = 48.dp).testTag("empty_state_action")
        ) {
            Text(actionLabel, color = Color(0xFF06121E), style = XosTypography.label)
        }
    }
}

@Composable
fun XosSkeletonShimmer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = XosRadius.r16
) {
    val reduce = MotionPrefs.reduce || !MotionPrefs.isEnabled("M4")
    val progress = if (reduce) 0.5f else {
        val inf = rememberInfiniteTransition(label = "m4_shimmer")
        val p by inf.animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
            label = "sweep"
        )
        p
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.18f),
                        Color.White.copy(alpha = 0.06f)
                    ),
                    start = Offset(progress * 400f - 120f, 0f),
                    end = Offset(progress * 400f + 120f, 160f)
                )
            )
    )
}

@Composable
fun XosGlassToast(
    visible: Boolean,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = XosThemeStore.state.value.activeAccent
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(MotionCatalog.byId("M8").spec()) { -it } + fadeIn(tween(160)),
        exit = slideOutVertically(MotionCatalog.byId("M8").spec()) { -it } + fadeOut(tween(140)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .liquidGlass(GlassTheme.config(GlassSlot.Pill), CircleShape)
                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = XosSpacing.s16, vertical = XosSpacing.s12)
                .testTag("xos_glass_toast"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(XosSpacing.s8)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(XosIconTokens.md))
            Text(
                text = text,
                style = XosTypography.label,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun XosGlassDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = modifier
                .widthIn(min = 280.dp, max = 420.dp)
                .clip(RoundedCornerShape(XosRadius.r28))
                .liquidGlass(GlassTheme.config(GlassSlot.Panel), RoundedCornerShape(XosRadius.r28))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(XosRadius.r28))
                .padding(XosSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(XosSpacing.s12),
            content = content
        )
    }
}
