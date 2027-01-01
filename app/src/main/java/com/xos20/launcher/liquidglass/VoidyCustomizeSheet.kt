package com.xos20.launcher.liquidglass

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PhotoSizeSelectSmall
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The 5 live optical Liquid Glass modes shown in the Customize bottom sheet,
 * matching the XOS 17 reference mockup (`Default`, `Dark`, `Clear`, `Bubble`, `Tinted`).
 */
enum class VoidyGlassMode(val label: String, val index: Int) {
    DEFAULT("Default", 0),
    DARK("Dark", 1),
    CLEAR("Clear", 2),
    BUBBLE("Bubble", 3),
    TINTED("Tinted", 4);

    companion object {
        fun fromIndex(idx: Int): VoidyGlassMode = entries.firstOrNull { it.index == idx } ?: DEFAULT
    }
}

enum class VoidyDarkSubMode(val label: String, val index: Int) {
    ALWAYS("Always", 0),
    AUTO("Auto", 1);

    companion object {
        fun fromIndex(idx: Int): VoidyDarkSubMode = entries.firstOrNull { it.index == idx } ?: AUTO
    }
}

enum class VoidyClearSubMode(val label: String, val index: Int) {
    LIGHT("Light", 0),
    DARK("Dark", 1),
    AUTO("Auto", 2);

    companion object {
        fun fromIndex(idx: Int): VoidyClearSubMode = entries.firstOrNull { it.index == idx } ?: AUTO
    }
}

/**
 * Single reactive source of truth for Voidy OS Optical Liquid Glass customization.
 * Defaults match the exact flagship XOS 17 optical parameters:
 * `0.0 dp` center blur, `8.5 dp` bevel meniscus, `48.0 dp` strength, `1.85` intensity,
 * `1.00` thickness, `0.40` chroma, `2.20` saturation, `1.60` contrast, `1.09` brightness,
 * `White 11%` tint, `adaptive = true`, `shine = 1.00`, `opacity = 1.00`, `cornerRadiusDp = 24f`.
 */
data class VoidyCustomizeState(
    val mode: VoidyGlassMode = VoidyGlassMode.CLEAR,
    val darkSubMode: VoidyDarkSubMode = VoidyDarkSubMode.AUTO,
    val clearSubMode: VoidyClearSubMode = VoidyClearSubMode.AUTO,
    val tintColorArgb: Int = Color(0xFF38BDF8).toArgb(),
    val largeIcons: Boolean = false,
    val sunBrightMode: Boolean = false,
    val blurDp: Float = 0.0f,
    val bevelDp: Float = 8.5f,
    val strengthDp: Float = 48.0f,
    val intensity: Float = 1.85f,
    val thicknessDp: Float = 1.00f,
    val chroma: Float = 0.40f,
    val saturation: Float = 2.20f,
    val contrast: Float = 1.60f,
    val brightness: Float = 1.09f,
    val tintAlpha: Float = 0.11f,
    val adaptive: Boolean = true,
    val shine: Float = 1.00f,
    val opacity: Float = 1.00f,
    val cornerRadiusDp: Float = 24f
) {
    /** Converts the active Voidy 5-mode glass state into a renderable [LiquidGlassConfig]. */
    fun toLiquidGlassConfig(isSystemDark: Boolean): LiquidGlassConfig {
        val useDark = when (mode) {
            VoidyGlassMode.DARK -> darkSubMode == VoidyDarkSubMode.ALWAYS || isSystemDark
            VoidyGlassMode.CLEAR, VoidyGlassMode.BUBBLE -> when (clearSubMode) {
                VoidyClearSubMode.LIGHT -> false
                VoidyClearSubMode.DARK -> true
                VoidyClearSubMode.AUTO -> isSystemDark
            }
            VoidyGlassMode.DEFAULT -> false
            VoidyGlassMode.TINTED -> isSystemDark
        }
        val sunBoost = if (sunBrightMode) 0.08f else 0f
        return when (mode) {
            VoidyGlassMode.DEFAULT -> LiquidGlassPresets.iosOriginal.copy(
                blurDp = 0.0f,
                bevelDp = bevelDp,
                strengthDp = strengthDp * 0.72f,
                chroma = chroma * 0.55f,
                saturation = 1.35f,
                contrast = 1.08f,
                brightness = (1.03f + sunBoost).coerceIn(0.6f, 1.5f),
                tint = Color.White.copy(alpha = 0.06f),
                rimAlpha = 0.78f,
                specAlpha = (0.72f * shine).coerceIn(0f, 1f),
                opacity = opacity,
                adaptive = adaptive,
                dark = false,
                intensity = 1.25f,
                thicknessDp = thicknessDp,
                cornerRadiusDp = cornerRadiusDp
            )
            VoidyGlassMode.DARK -> LiquidGlassPresets.iosOriginal.copy(
                blurDp = if (useDark) 2.5f else 0.0f,
                bevelDp = bevelDp,
                strengthDp = strengthDp * 0.85f,
                chroma = if (useDark) chroma * 0.45f else chroma * 0.65f,
                saturation = if (useDark) 1.40f else 1.75f,
                contrast = if (useDark) 1.22f else 1.35f,
                brightness = if (useDark) 0.90f else (1.05f + sunBoost).coerceIn(0.6f, 1.5f),
                tint = if (useDark) Color(0xFF0E131D).copy(alpha = 0.46f) else Color.White.copy(alpha = 0.09f),
                rimAlpha = if (useDark) 0.70f else 0.88f,
                specAlpha = (0.78f * shine).coerceIn(0f, 1f),
                opacity = opacity,
                adaptive = true,
                dark = useDark,
                intensity = intensity,
                thicknessDp = thicknessDp,
                cornerRadiusDp = cornerRadiusDp
            )
            VoidyGlassMode.CLEAR -> LiquidGlassPresets.iosOriginal.copy(
                blurDp = 0.0f, // Strictly zero interior blur for crystal-clear refraction
                bevelDp = bevelDp,
                strengthDp = strengthDp,
                chroma = chroma,
                saturation = saturation,
                contrast = contrast,
                brightness = (brightness + sunBoost).coerceIn(0.6f, 1.5f),
                tint = if (useDark) Color(0xFF101826).copy(alpha = 0.22f) else Color.White.copy(alpha = tintAlpha),
                rimAlpha = 0.94f,
                rimDp = 1.15f,
                specAlpha = (shine).coerceIn(0f, 1f),
                opacity = opacity,
                adaptive = adaptive,
                dark = useDark,
                intensity = intensity,
                thicknessDp = thicknessDp,
                cornerRadiusDp = cornerRadiusDp
            )
            VoidyGlassMode.BUBBLE -> LiquidGlassPresets.iosOriginal.copy(
                blurDp = 0.0f, // Strictly zero interior blur for soap-bubble meniscus dome
                bevelDp = 11.0f,
                strengthDp = 48.0f,
                chroma = 0.52f, // Crisp rainbow soap-bubble meniscus dispersion
                saturation = 2.35f,
                contrast = 1.48f,
                brightness = (1.12f + sunBoost).coerceIn(0.6f, 1.5f),
                tint = if (useDark) Color(0xFF162033).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.07f),
                rimAlpha = 0.98f,
                rimDp = 1.35f,
                specAlpha = 1.0f,
                opacity = opacity,
                adaptive = true,
                dark = useDark,
                intensity = 1.85f,
                thicknessDp = 1.25f,
                cornerRadiusDp = cornerRadiusDp
            )
            VoidyGlassMode.TINTED -> {
                val baseTint = Color(tintColorArgb)
                LiquidGlassPresets.iosOriginal.copy(
                    blurDp = 1.8f,
                    bevelDp = bevelDp,
                    strengthDp = strengthDp * 0.85f,
                    chroma = 0.18f,
                    saturation = 1.85f,
                    contrast = 1.32f,
                    brightness = (1.04f + sunBoost).coerceIn(0.6f, 1.5f),
                    tint = baseTint.copy(alpha = 0.24f),
                    rimAlpha = 0.86f,
                    specAlpha = (0.85f * shine).coerceIn(0f, 1f),
                    opacity = opacity,
                    adaptive = true,
                    dark = useDark,
                    intensity = 1.55f,
                    thicknessDp = thicknessDp,
                    borderTint = baseTint.copy(alpha = 0.9f),
                    cornerRadiusDp = cornerRadiusDp
                )
            }
        }
    }

    /** Maps the 5-mode Voidy selection to the legacy iconStyle int (0 default, 1 tinted, 2 clear). */
    fun toLegacyIconStyle(): Int = when (mode) {
        VoidyGlassMode.DEFAULT -> 0
        VoidyGlassMode.DARK -> 1
        VoidyGlassMode.TINTED -> 1
        VoidyGlassMode.CLEAR, VoidyGlassMode.BUBBLE -> 2
    }
}

/**
 * Shared reactive store persisting [VoidyGlassConfig] and syncing live into [LiquidGlassManager].
 */
object VoidyGlassStore {
    private const val PREFS_NAME = "voidy_glass_customize"
    private const val KEY_MODE = "mode"
    private const val KEY_DARK_SUB = "dark_sub"
    private const val KEY_CLEAR_SUB = "clear_sub"
    private const val KEY_TINT_ARGB = "tint_argb"
    private const val KEY_LARGE_ICONS = "large_icons"
    private const val KEY_SUN_BRIGHT = "sun_bright"

    val presetTints: List<Int> = listOf(
        Color(0xFF38BDF8).toArgb(),
        Color(0xFF818CF8).toArgb(),
        Color(0xFFF472B6).toArgb(),
        Color(0xFF34D399).toArgb(),
        Color(0xFFFBBF24).toArgb(),
        Color(0xFF94A3B8).toArgb()
    )

    private val _config = MutableStateFlow(VoidyCustomizeState())
    val config: StateFlow<VoidyCustomizeState> = _config.asStateFlow()

    @Volatile
    private var loaded = false

    fun preload(ctx: Context): VoidyCustomizeState {
        val sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val restored = VoidyCustomizeState(
            mode = VoidyGlassMode.fromIndex(sp.getInt(KEY_MODE, VoidyGlassMode.CLEAR.index)),
            darkSubMode = VoidyDarkSubMode.fromIndex(sp.getInt(KEY_DARK_SUB, VoidyDarkSubMode.AUTO.index)),
            clearSubMode = VoidyClearSubMode.fromIndex(sp.getInt(KEY_CLEAR_SUB, VoidyClearSubMode.AUTO.index)),
            tintColorArgb = sp.getInt(KEY_TINT_ARGB, presetTints.first()),
            largeIcons = sp.getBoolean(KEY_LARGE_ICONS, false),
            sunBrightMode = sp.getBoolean(KEY_SUN_BRIGHT, false)
        )
        _config.value = restored
        loaded = true
        return restored
    }

    fun ensureLoaded(ctx: Context) {
        if (!loaded) preload(ctx)
    }

    fun setMode(
        ctx: Context?,
        mode: VoidyGlassMode,
        isSystemDark: Boolean = false
    ) {
        _config.update { it.copy(mode = mode) }
        persistAndSync(ctx, isSystemDark)
    }

    fun setDarkSubMode(ctx: Context?, sub: VoidyDarkSubMode, isSystemDark: Boolean = false) {
        _config.update { it.copy(darkSubMode = sub) }
        persistAndSync(ctx, isSystemDark)
    }

    fun setClearSubMode(ctx: Context?, sub: VoidyClearSubMode, isSystemDark: Boolean = false) {
        _config.update { it.copy(clearSubMode = sub) }
        persistAndSync(ctx, isSystemDark)
    }

    fun setTintColor(ctx: Context?, argb: Int, isSystemDark: Boolean = false) {
        _config.update { it.copy(tintColorArgb = argb, mode = VoidyGlassMode.TINTED) }
        persistAndSync(ctx, isSystemDark)
    }

    fun toggleLargeIcons(ctx: Context?, isSystemDark: Boolean = false) {
        _config.update { it.copy(largeIcons = !it.largeIcons) }
        persistAndSync(ctx, isSystemDark)
    }

    fun toggleSunBright(ctx: Context?, isSystemDark: Boolean = false) {
        _config.update { it.copy(sunBrightMode = !it.sunBrightMode) }
        persistAndSync(ctx, isSystemDark)
    }

    fun resetForTest() {
        _config.value = VoidyCustomizeState()
        loaded = false
    }

    private fun persistAndSync(ctx: Context?, isSystemDark: Boolean) {
        val current = _config.value
        val lgConfig = current.toLiquidGlassConfig(isSystemDark)
        val glassSp = ctx?.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        LiquidGlassManager.updateConfig(
            config = lgConfig,
            presetIndex = 0,
            sp = glassSp,
            syncAllStandardSlots = true,
            forceSyncSlots = true
        )
        ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putInt(KEY_MODE, current.mode.index)
            ?.putInt(KEY_DARK_SUB, current.darkSubMode.index)
            ?.putInt(KEY_CLEAR_SUB, current.clearSubMode.index)
            ?.putInt(KEY_TINT_ARGB, current.tintColorArgb)
            ?.putBoolean(KEY_LARGE_ICONS, current.largeIcons)
            ?.putBoolean(KEY_SUN_BRIGHT, current.sunBrightMode)
            ?.apply()
    }
}

/**
 * Exact 5-mode `Customize` curved optical Liquid Glass bottom sheet matching the XOS 17
 * video and `1798619027641.png` reference mockup:
 * - Sun brightness toggle (left), `Customize` title (center), icon-size/badge toggle (right)
 * - 5 live optical tiles: `Default`, `Dark`, `Clear`, `Bubble`, `Tinted`
 * - Contextual sub-mode pill (`Always / Auto`, `Light / Dark / Auto`, or tint swatches)
 */
@Composable
fun VoidyCustomizeBottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onLegacyIconStyleChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val isSystemDark = isSystemInDarkTheme()
    val state by VoidyGlassStore.config.collectAsState()

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            val sheetShape = RoundedCornerShape(34.dp)
            val sheetCfg = remember(state, isSystemDark) {
                state.toLiquidGlassConfig(isSystemDark).copy(
                    blurDp = if (state.mode == VoidyGlassMode.CLEAR || state.mode == VoidyGlassMode.BUBBLE) 0f else 1.5f,
                    chroma = 0.48f,
                    rimAlpha = 0.96f,
                    specAlpha = 1.0f,
                    cornerRadiusDp = 34f
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clip(sheetShape)
                    .liquidGlass(sheetCfg, sheetShape)
                    .clickable(enabled = false) {}
                    .testTag("voidy_customize_sheet")
            ) {
                // Double white specular rim arc + subtle RGB chromatic meniscus highlight along top edge
                Canvas(modifier = Modifier.matchParentSize()) {
                    val strokeW = 1.4.dp.toPx()
                    val r = 34.dp.toPx()
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            0.0f to Color(0xFFFFFFFF).copy(alpha = 0.92f),
                            0.18f to Color(0xFF7DD3FC).copy(alpha = 0.38f),
                            0.45f to Color.Transparent,
                            0.72f to Color(0xFFFDE68A).copy(alpha = 0.24f),
                            1.0f to Color(0xFFFFFFFF).copy(alpha = 0.72f)
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                        style = Stroke(width = strokeW)
                    )
                    // Subtle bottom-right opposing caustic arc
                    drawArc(
                        brush = Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.65f))
                        ),
                        startAngle = 12f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = Offset(size.width - r * 2.0f, size.height - r * 2.0f),
                        size = Size(r * 2.0f - 1f, r * 2.0f - 1f),
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header: Sun toggle (left) | Customize (center) | Size toggle + close (right)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                VoidyGlassStore.toggleSunBright(ctx, isSystemDark)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("customize_sun_toggle")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (state.sunBrightMode) Color.White.copy(alpha = 0.30f)
                                        else Color.White.copy(alpha = 0.12f)
                                    )
                                    .border(0.75.dp, Color.White.copy(alpha = 0.48f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.sunBrightMode) Icons.Rounded.WbSunny else Icons.Rounded.LightMode,
                                    contentDescription = "Toggle glass brightness",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Text(
                            text = "Customize",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    VoidyGlassStore.toggleLargeIcons(ctx, isSystemDark)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("customize_size_toggle")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.largeIcons) Color.White.copy(alpha = 0.30f)
                                            else Color.White.copy(alpha = 0.12f)
                                        )
                                        .border(0.75.dp, Color.White.copy(alpha = 0.48f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (state.largeIcons) Icons.Rounded.PhotoSizeSelectLarge else Icons.Rounded.PhotoSizeSelectSmall,
                                        contentDescription = "Toggle icon size and labels",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 5 Live Optical Glass Mode Preview Tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoidyGlassMode.entries.forEach { mode ->
                            val selected = state.mode == mode
                            CustomizeModeTile(
                                mode = mode,
                                selected = selected,
                                tintColor = Color(state.tintColorArgb),
                                onClick = {
                                    VoidyGlassStore.setMode(ctx, mode, isSystemDark)
                                    onLegacyIconStyleChanged(VoidyGlassStore.config.value.toLegacyIconStyle())
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("customize_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Contextual Sub-mode Pill Row
                    when (state.mode) {
                        VoidyGlassMode.DARK -> {
                            SubModeSegmentedPill(
                                options = VoidyDarkSubMode.entries.map { it.label },
                                selectedIndex = state.darkSubMode.index,
                                onSelect = { idx ->
                                    VoidyGlassStore.setDarkSubMode(
                                        ctx,
                                        VoidyDarkSubMode.fromIndex(idx),
                                        isSystemDark
                                    )
                                },
                                testTagPrefix = "customize_dark_sub"
                            )
                        }
                        VoidyGlassMode.CLEAR, VoidyGlassMode.BUBBLE -> {
                            SubModeSegmentedPill(
                                options = VoidyClearSubMode.entries.map { it.label },
                                selectedIndex = state.clearSubMode.index,
                                onSelect = { idx ->
                                    VoidyGlassStore.setClearSubMode(
                                        ctx,
                                        VoidyClearSubMode.fromIndex(idx),
                                        isSystemDark
                                    )
                                },
                                testTagPrefix = "customize_clear_sub"
                            )
                        }
                        VoidyGlassMode.TINTED -> {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(50))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VoidyGlassStore.presetTints.forEachIndexed { idx, argb ->
                                    val isSel = state.tintColorArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb).copy(alpha = 0.90f))
                                            .border(
                                                width = if (isSel) 2.dp else 0.8.dp,
                                                color = if (isSel) Color.White else Color.White.copy(alpha = 0.45f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                VoidyGlassStore.setTintColor(ctx, argb, isSystemDark)
                                                onLegacyIconStyleChanged(1)
                                            }
                                            .testTag("customize_tint_$idx")
                                    )
                                }
                            }
                        }
                        VoidyGlassMode.DEFAULT -> {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.36f), RoundedCornerShape(50))
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Original Icons • Adaptive Glass",
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizeModeTile(
    mode: VoidyGlassMode,
    selected: Boolean,
    tintColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tileShape = RoundedCornerShape(16.dp)
    val tileBg = when (mode) {
        VoidyGlassMode.DEFAULT -> Brush.verticalGradient(listOf(Color(0xFF4FB0F9), Color(0xFF1F7FE5)))
        VoidyGlassMode.DARK -> Brush.verticalGradient(listOf(Color(0xFF282D35), Color(0xFF14181E)))
        VoidyGlassMode.CLEAR -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f)))
        VoidyGlassMode.BUBBLE -> Brush.linearGradient(
            listOf(
                Color(0xFFBAE6FD).copy(alpha = 0.32f),
                Color.White.copy(alpha = 0.10f),
                Color(0xFFFCE7F3).copy(alpha = 0.26f)
            )
        )
        VoidyGlassMode.TINTED -> Brush.verticalGradient(
            listOf(tintColor.copy(alpha = 0.42f), tintColor.copy(alpha = 0.18f))
        )
    }
    val borderBrush = if (selected) {
        Brush.linearGradient(
            listOf(Color.White, Color(0xFF7DD3FC), Color.White)
        )
    } else {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.18f))
        )
    }

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(tileShape)
                .background(tileBg)
                .border(if (selected) 2.dp else 0.9.dp, borderBrush, tileShape),
            contentAlignment = Alignment.Center
        ) {
            when (mode) {
                VoidyGlassMode.DEFAULT -> {
                    Box(Modifier.size(16.dp).offset(x = 7.dp, y = (-6).dp).clip(CircleShape).background(Color(0xFFFACC15)))
                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
                VoidyGlassMode.DARK -> {
                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color(0xFFD1D5DB), modifier = Modifier.size(28.dp))
                }
                VoidyGlassMode.CLEAR -> {
                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(28.dp))
                }
                VoidyGlassMode.BUBBLE -> {
                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color(0xFFE0F2FE), modifier = Modifier.size(28.dp))
                    // Crisp soap-bubble corner gleam
                    Canvas(Modifier.fillMaxSize()) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.92f),
                            startAngle = 200f,
                            sweepAngle = 55f,
                            useCenter = false,
                            topLeft = Offset(5.dp.toPx(), 5.dp.toPx()),
                            size = Size(16.dp.toPx(), 16.dp.toPx()),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                VoidyGlassMode.TINTED -> {
                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color.White.copy(alpha = 0.94f), modifier = Modifier.size(28.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = mode.label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SubModeSegmentedPill(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    testTagPrefix: String
) {
    val pillShape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(pillShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.85.dp, Color.White.copy(alpha = 0.45f), pillShape)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(pillShape)
                    .background(if (active) Color.White.copy(alpha = 0.28f) else Color.Transparent)
                    .border(
                        width = if (active) 0.75.dp else 0.dp,
                        color = if (active) Color.White.copy(alpha = 0.55f) else Color.Transparent,
                        shape = pillShape
                    )
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("${testTagPrefix}_$idx"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (active) Color.White else Color.White.copy(alpha = 0.76f),
                    fontSize = 12.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}
