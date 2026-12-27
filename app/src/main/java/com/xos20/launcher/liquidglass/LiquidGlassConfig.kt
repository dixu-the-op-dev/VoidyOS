package com.xos20.launcher.liquidglass

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Physical description of one glass surface. Every field maps to one rendered layer:
 *  backdrop blur -> refraction (rim lens) -> dispersion -> saturation/contrast -> tint -> specular -> rim light -> inner shade -> shadow
 */
data class LiquidGlassConfig(
    val blurDp: Float,              // backdrop blur radius
    val bevelDp: Float,             // width of the refractive rim band
    val strengthDp: Float,          // inward displacement of the backdrop at the rim (refraction)
    val chroma: Float,              // rim dispersion 0..1
    val saturation: Float,          // backdrop saturation multiplier
    val tint: Color,                // material tint
    val rimAlpha: Float,            // rim light strength
    val rimDp: Float,               // rim light width
    val specAlpha: Float,           // directional specular bloom strength
    val innerShadow: Float,         // edge shading that gives the glass thickness
    val shadowDp: Float,            // outer elevation shadow
    val shadowAlpha: Float,
    val fluid: Float = 0.04f,       // drifting caustic fill inside the glass (0 = off)
    val opacity: Float = 1f,        // master strength of tint, rim and specular
    val contrast: Float = 1f,       // contrast applied to the backdrop seen through the glass
    val bottomShade: Float = 0.03f, // subtle darkening along the bottom edge
    val adaptive: Boolean = false,  // adapt tint/contrast to the luminance of the backdrop region
    val dark: Boolean = false,      // dark material (affects suggested content colour)
    val intensity: Float = 1.0f,    // unified optical strength multiplier (0.25..1.85)
    val cornerRadiusDp: Float = -1f,// -1f keeps natural component corner radius; >= 0 overrides it
    val thicknessDp: Float = 1.0f,  // perceived optical glass thickness multiplier (0.25..3.0)
    val borderTint: Color = Color.White, // border / rim highlight tint
    val lightAngleDeg: Float = 315f,// directional light angle in degrees (315 = top-left)
    val causticSpeed: Float = 1.0f, // speed multiplier for drifting fluid caustics
    val brightness: Float = 1.0f,   // backdrop/surface optical brightness multiplier (0.6..1.5)
    val borderBrightness: Float = 1.0f // rim & specular border brightness multiplier (0.4..1.6)
)

object LiquidGlassPresets {
    // 1. Transparent Glass + Adaptive
    val transparentAdaptive = LiquidGlassConfig(
        blurDp = 16f,
        bevelDp = 14f,
        strengthDp = 12f,
        chroma = 0.06f,
        saturation = 1.24f,
        tint = Color.White.copy(0.22f),
        rimAlpha = 0.74f,
        rimDp = 1.0f,
        specAlpha = 0.30f,
        innerShadow = 0.01f,
        shadowDp = 8f,
        shadowAlpha = 0.08f,
        fluid = 0.02f,
        bottomShade = 0.01f,
        adaptive = true,
        dark = false
    )

    // 2. Transparent Glass — fixed transparency
    val transparentFixed = LiquidGlassConfig(
        blurDp = 4f,
        bevelDp = 16f,
        strengthDp = 18f,
        chroma = 0.10f,
        saturation = 1.20f,
        tint = Color.White.copy(0.035f),
        rimAlpha = 0.60f,
        rimDp = 1.0f,
        specAlpha = 0.28f,
        innerShadow = 0.02f,
        shadowDp = 6f,
        shadowAlpha = 0.07f,
        fluid = 0.02f,
        adaptive = false,
        dark = false
    )

    // 3. Adaptive Transparent Glass
    val adaptiveTransparent = transparentAdaptive.copy(blurDp = 8f, strengthDp = 24f)

    // 4. High Lens — Refined Optical Glass with translucent refraction & crystalline sheen
    val highLens = LiquidGlassConfig(
        blurDp = 5f,
        bevelDp = 20f,
        strengthDp = 20f,
        chroma = 0.14f,
        saturation = 1.28f,
        tint = Color.White.copy(0.05f),
        rimAlpha = 0.75f,
        rimDp = 1.2f,
        specAlpha = 0.40f,
        innerShadow = 0.02f,
        shadowDp = 10f,
        shadowAlpha = 0.10f,
        fluid = 0.03f,
        adaptive = true
    )

    // 5. Ultra Lens — Intense Optical Glass Refraction with deep dispersion
    val ultraLens = LiquidGlassConfig(
        blurDp = 4f,
        bevelDp = 24f,
        strengthDp = 26f,
        chroma = 0.18f,
        saturation = 1.35f,
        tint = Color.White.copy(0.06f),
        rimAlpha = 0.85f,
        rimDp = 1.4f,
        specAlpha = 0.48f,
        innerShadow = 0.025f,
        shadowDp = 12f,
        shadowAlpha = 0.12f,
        fluid = 0.04f,
        adaptive = true
    )

    // 6. Optical Lens — Classic balanced lens
    val opticalLens = highLens.copy(bevelDp = 22f, strengthDp = 22f)

    // 7. Crystal Clear — ultra-transparent water-lens with minimal tint and sharp edge dispersion
    val clearGlass = LiquidGlassConfig(
        blurDp = 1.6f,
        bevelDp = 24f,
        strengthDp = 32f,
        chroma = 0.19f,
        saturation = 1.36f,
        tint = Color.White.copy(0.028f),
        rimAlpha = 0.92f,
        rimDp = 1.20f,
        specAlpha = 0.62f,
        innerShadow = 0.002f,
        shadowDp = 6f,
        shadowAlpha = 0.07f,
        fluid = 0.025f,
        contrast = 1.05f,
        bottomShade = 0f,
        adaptive = true,
        dark = false,
        brightness = 1.16f
    )

    // 8. Soft Frost — velvety diffused frost with gentle satin opacity
    val frostedGlass = LiquidGlassConfig(
        blurDp = 28f,
        bevelDp = 11f,
        strengthDp = 7f,
        chroma = 0f,
        saturation = 1.12f,
        tint = Color.White.copy(0.34f),
        rimAlpha = 0.56f,
        rimDp = 0.90f,
        specAlpha = 0.16f,
        innerShadow = 0.003f,
        shadowDp = 8f,
        shadowAlpha = 0.08f,
        fluid = 0.01f,
        contrast = 1.0f,
        bottomShade = 0f,
        adaptive = true,
        dark = false,
        brightness = 1.18f
    )

    // 9. Dark Glass
    val darkGlass = LiquidGlassConfig(
        blurDp = 14f,
        bevelDp = 16f,
        strengthDp = 18f,
        chroma = 0.08f,
        saturation = 1.15f,
        tint = Color(0x45121824),
        rimAlpha = 0.62f,
        rimDp = 1.0f,
        specAlpha = 0.30f,
        innerShadow = 0.04f,
        shadowDp = 12f,
        shadowAlpha = 0.20f,
        fluid = 0.03f,
        dark = true
    )

    // 10. Light Glass
    val lightGlass = LiquidGlassConfig(
        blurDp = 16f,
        bevelDp = 14f,
        strengthDp = 15f,
        chroma = 0.05f,
        saturation = 1.18f,
        tint = Color.White.copy(0.30f),
        rimAlpha = 0.68f,
        rimDp = 1.0f,
        specAlpha = 0.26f,
        innerShadow = 0.01f,
        shadowDp = 10f,
        shadowAlpha = 0.10f,
        fluid = 0.02f,
        bottomShade = 0.005f,
        brightness = 1.12f
    )

    // Pixel Expressive — Material 3 Expressive frosted glass + Pixel At-a-Glance home mode
    val pixelExpressive = LiquidGlassConfig(
        blurDp = 26f,
        bevelDp = 11f,
        strengthDp = 9f,
        chroma = 0.015f,
        saturation = 1.10f,
        tint = Color(0xFFF3F0FF).copy(0.30f),
        rimAlpha = 0.62f,
        rimDp = 0.95f,
        specAlpha = 0.18f,
        innerShadow = 0.006f,
        shadowDp = 8f,
        shadowAlpha = 0.09f,
        fluid = 0.008f,
        contrast = 1.01f,
        bottomShade = 0.003f,
        adaptive = true,
        dark = false,
        brightness = 1.02f,
        borderTint = Color(0xFFE9E5FF)
    )

    // 11. iOS Original (Default) — exact flagship Liquid Glass optics
    val iosOriginal = LiquidGlassConfig(
        blurDp = 0.0f,
        bevelDp = 8.5f,
        strengthDp = 48.0f,
        chroma = 0.40f,
        saturation = 2.20f,
        tint = Color.White.copy(alpha = 0.11f),
        rimAlpha = 0.90f,
        rimDp = 1.0f,
        specAlpha = 1.0f,
        innerShadow = 0.055f,
        shadowDp = 12f,
        shadowAlpha = 0.14f,
        fluid = 0.01f,
        opacity = 1.00f,
        contrast = 1.60f,
        bottomShade = 0.015f,
        adaptive = true,
        dark = false,
        intensity = 1.85f,
        cornerRadiusDp = -1f, // Auto corner radius (displays 24 dp)
        thicknessDp = 1.00f,
        borderTint = Color.White,
        brightness = 1.09f
    )

    val voiduiClear = iosOriginal

    val voiduiFrosted = LiquidGlassConfig(
        blurDp = 6.2f,
        bevelDp = 22f,
        strengthDp = 28f,
        chroma = 0.16f,
        saturation = 1.18f,
        tint = Color(0xFFE2E8F0).copy(0.085f),
        rimAlpha = 0.88f,
        rimDp = 1.0f,
        specAlpha = 0.44f,
        innerShadow = 0.06f,
        shadowDp = 12f,
        shadowAlpha = 0.14f,
        fluid = 0.01f,
        contrast = 1.02f,
        bottomShade = 0.018f,
        adaptive = true,
        dark = false,
        brightness = 1.02f,
        borderTint = Color(0xFFF1F5F9)
    )

    val xosAdaptive: LiquidGlassConfig get() = iosOriginal

    data class VoidEasyProperties(
        val transparencyPct: Int,
        val blurPct: Int,
        val depthEnabled: Boolean
    )

    fun extractVoidEasyProperties(config: LiquidGlassConfig): VoidEasyProperties = VoidEasyProperties(
        transparencyPct = ((config.tint.alpha / 0.55f) * 100f).roundToInt().coerceIn(0, 100),
        blurPct = ((config.blurDp / 32f) * 100f).roundToInt().coerceIn(0, 100),
        depthEnabled = config.strengthDp > 1f || config.chroma > 0.005f
    )

    fun applyVoidEasyProperties(
        base: LiquidGlassConfig,
        transparencyPct: Int,
        blurPct: Int,
        depthEnabled: Boolean
    ): LiquidGlassConfig {
        val alpha = (transparencyPct.coerceIn(0, 100) / 100f * 0.55f).coerceIn(0f, 0.55f)
        val blur = (blurPct.coerceIn(0, 100) / 100f * 32f).coerceIn(0f, 32f)
        return base.copy(
            tint = base.tint.copy(alpha = alpha),
            blurDp = blur,
            strengthDp = if (depthEnabled) max(base.strengthDp, 28f) else 0f,
            bevelDp = if (depthEnabled) max(base.bevelDp, 22f) else 4f,
            chroma = if (depthEnabled) max(base.chroma, 0.16f) else 0f,
            rimAlpha = if (depthEnabled) max(base.rimAlpha, 0.84f) else 0.64f,
            specAlpha = if (depthEnabled) max(base.specAlpha, 0.36f) else 0.18f,
            innerShadow = if (depthEnabled) max(base.innerShadow, 0.075f) else 0f,
            shadowDp = if (depthEnabled) max(base.shadowDp, 12f) else 3f,
            shadowAlpha = if (depthEnabled) max(base.shadowAlpha, 0.14f) else 0.06f
        )
    }

    const val DEFAULT_PRESET_INDEX = 0

    val minimalGlass = LiquidGlassConfig(
        blurDp = 6f,
        bevelDp = 6f,
        strengthDp = 6f,
        chroma = 0.01f,
        saturation = 1.08f,
        tint = Color.White.copy(0.08f),
        rimAlpha = 0.44f,
        rimDp = 0.75f,
        specAlpha = 0.14f,
        innerShadow = 0.002f,
        shadowDp = 4f,
        shadowAlpha = 0.05f,
        fluid = 0f,
        contrast = 1.01f,
        bottomShade = 0f,
        adaptive = false,
        dark = false,
        brightness = 1.08f
    )

    // iOS Glossy — crisp high-clarity transparency with strong specular reflections & lens depth
    val iosGlossy = LiquidGlassConfig(
        blurDp = 4.2f,
        bevelDp = 22f,
        strengthDp = 27f,
        chroma = 0.15f,
        saturation = 1.38f,
        tint = Color.White.copy(0.05f),
        rimAlpha = 0.96f,
        rimDp = 1.30f,
        specAlpha = 0.74f,
        innerShadow = 0.003f,
        shadowDp = 10f,
        shadowAlpha = 0.11f,
        fluid = 0.03f,
        contrast = 1.07f,
        bottomShade = 0.002f,
        adaptive = true,
        dark = false,
        brightness = 1.18f
    )

    val studioCarousel9: List<Pair<String, LiquidGlassConfig>> = listOf(
        "iOS" to iosOriginal,
        "Pixel" to pixelExpressive
    )

    val all: List<Pair<String, LiquidGlassConfig>> = listOf(
        "iOS" to iosOriginal,
        "Pixel" to pixelExpressive
    )

    /**
     * Scales optical Liquid Glass intensity cleanly across a 0..1 bar while keeping proportions balanced.
     */
    fun applyGlassIntensity(base: LiquidGlassConfig, normalized: Float): LiquidGlassConfig {
        val n = normalized.coerceIn(0.05f, 1.0f)
        val scale = 0.25f + n * 1.60f
        return base.copy(
            intensity = scale.coerceIn(0.25f, 1.85f),
            blurDp = (base.blurDp * (0.45f + n * 0.55f)).coerceIn(0f, 40f),
            strengthDp = (base.strengthDp * (0.35f + n * 0.65f)).coerceIn(0f, 48f),
            bevelDp = (base.bevelDp * (0.50f + n * 0.50f)).coerceIn(0f, 40f),
            rimAlpha = (0.36f + n * 0.54f).coerceIn(0.28f, 0.98f),
            specAlpha = (base.specAlpha * (0.35f + n * 0.65f)).coerceIn(0.08f, 1.0f),
            opacity = (0.58f + n * 0.42f).coerceIn(0.45f, 1.0f)
        )
    }

    fun isPixelPresetActive(): Boolean = LiquidGlassManager.activePresetIndex == 1

    fun resolveCarouselIndexForConfig(config: LiquidGlassConfig): Int {
        val iosDiff = kotlin.math.abs(iosOriginal.blurDp - config.blurDp) +
            kotlin.math.abs(iosOriginal.tint.alpha - config.tint.alpha) * 40f
        val pixelDiff = kotlin.math.abs(pixelExpressive.blurDp - config.blurDp) +
            kotlin.math.abs(pixelExpressive.tint.alpha - config.tint.alpha) * 40f +
            kotlin.math.abs(pixelExpressive.tint.blue - config.tint.blue) * 10f
        return if (pixelDiff < iosDiff) 1 else 0
    }

    fun resolveAllIndexForCarousel(carouselIndex: Int): Int {
        return carouselIndex.coerceIn(0, all.lastIndex)
    }
}

enum class StudioApplyScope(val label: String, val slots: List<GlassSlot>) {
    Everything("Everything", GlassSlot.entries),
    Dock("Dock", listOf(GlassSlot.Dock)),
    Widgets("Widgets", listOf(GlassSlot.Widget)),
    Cards("Cards", listOf(GlassSlot.Card, GlassSlot.IconPlates)),
    Panels("Panels", listOf(GlassSlot.Panel, GlassSlot.Pill, GlassSlot.Keys)),
    Bars("Bars", listOf(GlassSlot.Bar, GlassSlot.DynamicBar))
}

enum class GlassSlot(val label: String) {
    Dock("Dock"),
    Widget("Widgets"),
    Card("Cards"),
    Pill("Pills"),
    Panel("Panels"),
    Bar("Bars"),
    DynamicBar("Dynamic Bar"),
    Keys("Keys"),
    IconPlates("Icon Plates"),
    Jarvis("Jarvis");

    fun defaultConfig(master: LiquidGlassConfig = LiquidGlassPresets.xosAdaptive): LiquidGlassConfig = when (this) {
        DynamicBar -> LiquidGlassConfig(
            blurDp = 0f,
            bevelDp = 0f,
            strengthDp = 0f,
            chroma = 0f,
            saturation = 1.0f,
            tint = Color.Black,
            rimAlpha = 0.14f,
            rimDp = 0.75f,
            specAlpha = 0f,
            innerShadow = 0f,
            shadowDp = 16f,
            shadowAlpha = 0.50f,
            fluid = 0f,
            opacity = 1f,
            contrast = 1.0f,
            bottomShade = 0f,
            adaptive = false,
            dark = true,
            intensity = 1.0f
        )
        Jarvis -> LiquidGlassConfig(
            blurDp = max(master.blurDp, 18f),
            bevelDp = max(master.bevelDp, 15f),
            strengthDp = max(master.strengthDp, 15f),
            chroma = max(master.chroma, 0.04f),
            saturation = max(master.saturation, 1.20f),
            tint = Color(0xFF141418).copy(alpha = 0.44f),
            rimAlpha = max(master.rimAlpha, 0.72f),
            rimDp = 1.0f,
            specAlpha = max(master.specAlpha, 0.32f),
            innerShadow = 0.02f,
            shadowDp = 12f,
            shadowAlpha = 0.22f,
            fluid = 0.015f,
            opacity = 1f,
            contrast = 1.04f,
            bottomShade = 0.02f,
            adaptive = false,
            dark = true,
            borderTint = Color.White,
            brightness = 1.04f,
            borderBrightness = 1.08f
        )
        Keys -> master.copy(
            blurDp = max(master.blurDp, 4.0f),
            rimAlpha = max(master.rimAlpha, 0.88f),
            thicknessDp = 1.15f
        )
        IconPlates -> master.copy(
            blurDp = master.blurDp,
            shadowDp = min(master.shadowDp, 6f)
        )
        else -> master
    }
}

/**
 * Central State & Live Synchronisation Hub for Liquid Glass across XOS 2.0.
 * Manages DataStore + SharedPreferences hybrid persistence, all 9 slots, Light/Dark looks,
 * Day/Night schedule, accessibility overrides, 10-step undo history, and custom presets.
 */
object LiquidGlassManager {
    private const val PREFS_NAME = "xos_liquid_glass"
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _currentConfig = MutableStateFlow(LiquidGlassPresets.xosAdaptive)
    val currentConfig: StateFlow<LiquidGlassConfig> = _currentConfig.asStateFlow()

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    /** Compose snapshot-observable tick so GlassTheme.config / Glass.* delegates recompose immediately. */
    var versionState by mutableIntStateOf(0)
        private set

    private fun bumpVersion() {
        _version.value++
        versionState++
    }

    var activeConfig by mutableStateOf(LiquidGlassPresets.xosAdaptive)
        private set

    var activePresetIndex by mutableIntStateOf(LiquidGlassPresets.DEFAULT_PRESET_INDEX)
        private set

    var activePerfProfile by mutableIntStateOf(3)
        private set

    var thinWhiteRimEnabled by mutableStateOf(true)
        private set

    var reduceTransparency by mutableStateOf(false)
        private set

    var increaseContrast by mutableStateOf(false)
        private set

    /** 0 = Auto/System, 1 = Light Look, 2 = Dark Look */
    var activeAppearanceMode by mutableIntStateOf(0)
        private set

    var dayNightScheduleEnabled by mutableStateOf(false)
        private set

    var dayStartHour by mutableIntStateOf(7)
        private set

    var nightStartHour by mutableIntStateOf(19)
        private set

    val slotConfigs = mutableStateMapOf<GlassSlot, LiquidGlassConfig>().apply {
        GlassSlot.entries.forEach { slot -> put(slot, slot.defaultConfig(LiquidGlassPresets.xosAdaptive)) }
    }

    val lightSlotConfigs = mutableStateMapOf<GlassSlot, LiquidGlassConfig>().apply {
        GlassSlot.entries.forEach { slot -> put(slot, slot.defaultConfig(LiquidGlassPresets.xosAdaptive)) }
    }

    val darkSlotConfigs = mutableStateMapOf<GlassSlot, LiquidGlassConfig>().apply {
        GlassSlot.entries.forEach { slot -> put(slot, slot.defaultConfig(LiquidGlassPresets.darkGlass)) }
    }

    val previousAppliedSlots = mutableStateMapOf<GlassSlot, LiquidGlassConfig>().apply {
        GlassSlot.entries.forEach { slot -> put(slot, slot.defaultConfig(LiquidGlassPresets.xosAdaptive)) }
    }

    val customPresets = mutableStateListOf<CustomGlassPreset>()
    val undoStack = mutableStateListOf<GlassLookSnapshot>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()

    @Volatile
    private var initialized = false

    fun config(slot: GlassSlot): LiquidGlassConfig {
        val _ver = _version.value // establish observation if read in Flow/State context
        val _snap = versionState    // establish Compose snapshot observation
        return slotConfigs[slot] ?: slot.defaultConfig(activeConfig)
    }

    fun initOnce(context: Context) {
        if (!initialized) {
            init(context)
        }
    }

    private fun readConfig(sp: SharedPreferences, prefix: String, base: LiquidGlassConfig): LiquidGlassConfig {
        val resolvedTint = if (sp.contains("${prefix}tint_argb")) {
            Color(sp.getInt("${prefix}tint_argb", base.tint.toArgb()))
        } else {
            base.tint
        }
        val resolvedBorderTint = if (sp.contains("${prefix}border_tint_argb")) {
            Color(sp.getInt("${prefix}border_tint_argb", base.borderTint.toArgb()))
        } else {
            base.borderTint
        }
        return base.copy(
            blurDp = sp.getFloat("${prefix}blur", base.blurDp),
            bevelDp = sp.getFloat("${prefix}bevel_dp", base.bevelDp),
            strengthDp = sp.getFloat("${prefix}refraction", base.strengthDp),
            chroma = sp.getFloat("${prefix}chroma", base.chroma),
            saturation = sp.getFloat("${prefix}saturation", base.saturation),
            tint = resolvedTint,
            rimAlpha = sp.getFloat("${prefix}rim_alpha", base.rimAlpha),
            rimDp = sp.getFloat("${prefix}rim_dp", base.rimDp),
            specAlpha = sp.getFloat("${prefix}spec_alpha", base.specAlpha),
            innerShadow = sp.getFloat("${prefix}inner_shadow", base.innerShadow),
            shadowDp = sp.getFloat("${prefix}shadow_dp", base.shadowDp),
            shadowAlpha = sp.getFloat("${prefix}shadow_alpha", base.shadowAlpha),
            fluid = sp.getFloat("${prefix}fluid", base.fluid),
            opacity = sp.getFloat("${prefix}opacity", base.opacity),
            contrast = sp.getFloat("${prefix}contrast", base.contrast),
            bottomShade = sp.getFloat("${prefix}bottom_shade", base.bottomShade),
            adaptive = sp.getBoolean("${prefix}adaptive", base.adaptive),
            dark = sp.getBoolean("${prefix}dark", base.dark),
            intensity = sp.getFloat("${prefix}intensity", base.intensity).coerceIn(0.25f, 1.85f),
            cornerRadiusDp = sp.getFloat("${prefix}corner_dp", base.cornerRadiusDp),
            thicknessDp = sp.getFloat("${prefix}thickness_dp", base.thicknessDp).coerceIn(0.25f, 3.0f),
            borderTint = resolvedBorderTint,
            lightAngleDeg = sp.getFloat("${prefix}light_angle", base.lightAngleDeg),
            causticSpeed = sp.getFloat("${prefix}caustic_speed", base.causticSpeed).coerceIn(0.1f, 3.0f),
            brightness = sp.getFloat("${prefix}brightness", base.brightness).coerceIn(0.6f, 1.5f),
            borderBrightness = sp.getFloat("${prefix}border_brightness", base.borderBrightness).coerceIn(0.4f, 1.6f)
        )
    }

    private fun writeConfig(editor: SharedPreferences.Editor, prefix: String, config: LiquidGlassConfig) {
        editor.putFloat("${prefix}blur", config.blurDp)
        editor.putFloat("${prefix}bevel_dp", config.bevelDp)
        editor.putFloat("${prefix}refraction", config.strengthDp)
        editor.putFloat("${prefix}chroma", config.chroma)
        editor.putFloat("${prefix}saturation", config.saturation)
        editor.putInt("${prefix}tint_argb", config.tint.toArgb())
        editor.putFloat("${prefix}rim_alpha", config.rimAlpha)
        editor.putFloat("${prefix}rim_dp", config.rimDp)
        editor.putFloat("${prefix}spec_alpha", config.specAlpha)
        editor.putFloat("${prefix}inner_shadow", config.innerShadow)
        editor.putFloat("${prefix}shadow_dp", config.shadowDp)
        editor.putFloat("${prefix}shadow_alpha", config.shadowAlpha)
        editor.putFloat("${prefix}fluid", config.fluid)
        editor.putFloat("${prefix}opacity", config.opacity)
        editor.putFloat("${prefix}contrast", config.contrast)
        editor.putFloat("${prefix}bottom_shade", config.bottomShade)
        editor.putBoolean("${prefix}adaptive", config.adaptive)
        editor.putBoolean("${prefix}dark", config.dark)
        editor.putFloat("${prefix}intensity", config.intensity)
        editor.putFloat("${prefix}corner_dp", config.cornerRadiusDp)
        editor.putFloat("${prefix}thickness_dp", config.thicknessDp)
        editor.putInt("${prefix}border_tint_argb", config.borderTint.toArgb())
        editor.putFloat("${prefix}light_angle", config.lightAngleDeg)
        editor.putFloat("${prefix}caustic_speed", config.causticSpeed)
        editor.putFloat("${prefix}brightness", config.brightness)
        editor.putFloat("${prefix}border_brightness", config.borderBrightness)
    }

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val idx = sp.getInt("preset_idx", LiquidGlassPresets.DEFAULT_PRESET_INDEX)
            .coerceIn(0, LiquidGlassPresets.all.lastIndex)
        activePresetIndex = idx
        val base = LiquidGlassPresets.all[idx].second
        val loadedProfile = sp.getInt("perf_profile", 3).coerceIn(0, 3)
        activePerfProfile = loadedProfile
        thinWhiteRimEnabled = sp.getBoolean("thin_white_rim", true)
        if (sp.contains("pookie_contour_glow")) {
            sp.edit().remove("pookie_contour_glow").apply()
        }
        reduceTransparency = sp.getBoolean("reduce_transparency", false)
        increaseContrast = sp.getBoolean("increase_contrast", false)
        activeAppearanceMode = sp.getInt("appearance_mode", 0).coerceIn(0, 2)
        dayNightScheduleEnabled = sp.getBoolean("schedule_enabled", false)
        dayStartHour = sp.getInt("day_start_hour", 7).coerceIn(0, 23)
        nightStartHour = sp.getInt("night_start_hour", 19).coerceIn(0, 23)
        LiquidGlassPerformance.adaptiveEnabled = (loadedProfile == 3)

        val loaded = readConfig(sp, "", base)
        activeConfig = loaded
        _currentConfig.value = loaded

        GlassSlot.entries.forEach { slot ->
            val slotPrefix = "slot_${slot.name}_"
            val slotDefault = slot.defaultConfig(loaded)
            val resolved = readConfig(sp, slotPrefix, slotDefault)
            slotConfigs[slot] = resolved
            previousAppliedSlots[slot] = resolved
        }

        // Load Light & Dark saved looks and custom presets from SP
        sp.getString("light_look_json", null)?.let { raw ->
            runCatching {
                val obj = org.json.JSONObject(raw)
                lightSlotConfigs.putAll(LiquidGlassCodec.slotMapFromJson(obj, LiquidGlassPresets.lightGlass))
            }
        }
        sp.getString("dark_look_json", null)?.let { raw ->
            runCatching {
                val obj = org.json.JSONObject(raw)
                darkSlotConfigs.putAll(LiquidGlassCodec.slotMapFromJson(obj, LiquidGlassPresets.darkGlass))
            }
        }
        val loadedPresets = LiquidGlassCodec.customPresetsFromJson(sp.getString("custom_presets_json", null))
        customPresets.clear()
        customPresets.addAll(loadedPresets)

        initialized = true
        bumpVersion()

        // Asynchronous DataStore reconciliation (non-blocking for Frame 0)
        val appCtx = context.applicationContext
        ioScope.launch {
            val prefs = LiquidGlassSmartHelpers.readFromDataStore(appCtx)
            if (prefs == null || prefs[GlassDataStoreKeys.LOOK_JSON] == null) {
                persistAsyncToDataStore(appCtx)
            }
        }
    }

    private fun persistAsyncToDataStore(context: Context) {
        val slotsCopy = slotConfigs.toMap()
        val lightCopy = lightSlotConfigs.toMap()
        val darkCopy = darkSlotConfigs.toMap()
        val presetsCopy = customPresets.toList()
        val presetIdx = activePresetIndex
        val perf = activePerfProfile
        val rim = thinWhiteRimEnabled
        val rt = reduceTransparency
        val ic = increaseContrast
        val appMode = activeAppearanceMode
        val schedOn = dayNightScheduleEnabled
        val dH = dayStartHour
        val nH = nightStartHour
        val appCtx = context.applicationContext
        ioScope.launch {
            LiquidGlassSmartHelpers.syncToDataStore(
                context = appCtx,
                slots = slotsCopy,
                presetIndex = presetIdx,
                perfProfile = perf,
                thinWhiteRim = rim,
                reduceTransparency = rt,
                increaseContrast = ic,
                appearanceMode = appMode,
                scheduleEnabled = schedOn,
                dayStartHour = dH,
                nightStartHour = nH,
                lightLook = lightCopy,
                darkLook = darkCopy,
                customPresets = presetsCopy
            )
        }
    }

    fun captureSnapshot(label: String = "Previous"): GlassLookSnapshot = GlassLookSnapshot(
        slots = slotConfigs.toMap(),
        activeConfig = activeConfig,
        presetIndex = activePresetIndex,
        perfProfile = activePerfProfile,
        thinWhiteRim = thinWhiteRimEnabled,
        reduceTransparency = reduceTransparency,
        increaseContrast = increaseContrast,
        label = label
    )

    private fun pushUndoSnapshot(snapshot: GlassLookSnapshot) {
        if (undoStack.isNotEmpty() && undoStack.first().slots == snapshot.slots &&
            undoStack.first().reduceTransparency == snapshot.reduceTransparency &&
            undoStack.first().increaseContrast == snapshot.increaseContrast
        ) {
            return
        }
        undoStack.add(0, snapshot)
        while (undoStack.size > 10) {
            undoStack.removeAt(undoStack.lastIndex)
        }
    }

    fun restoreSnapshot(snapshot: GlassLookSnapshot, context: Context? = null, sp: SharedPreferences? = null) {
        val resolvedSp = sp ?: context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        GlassSlot.entries.forEach { slot ->
            previousAppliedSlots[slot] = slotConfigs[slot] ?: slot.defaultConfig(activeConfig)
            val target = snapshot.slots[slot] ?: slot.defaultConfig(snapshot.activeConfig)
            slotConfigs[slot] = target
        }
        activeConfig = snapshot.activeConfig
        activePresetIndex = snapshot.presetIndex.coerceIn(0, LiquidGlassPresets.all.lastIndex)
        activePerfProfile = snapshot.perfProfile.coerceIn(0, 3)
        LiquidGlassPerformance.adaptiveEnabled = (activePerfProfile == 3)
        thinWhiteRimEnabled = snapshot.thinWhiteRim
        reduceTransparency = snapshot.reduceTransparency
        increaseContrast = snapshot.increaseContrast
        _currentConfig.value = activeConfig
        bumpVersion()

        resolvedSp?.edit()?.apply {
            putInt("preset_idx", activePresetIndex)
            putInt("perf_profile", activePerfProfile)
            putBoolean("thin_white_rim", thinWhiteRimEnabled)
            putBoolean("reduce_transparency", reduceTransparency)
            putBoolean("increase_contrast", increaseContrast)
            writeConfig(this, "", activeConfig)
            GlassSlot.entries.forEach { slot ->
                writeConfig(this, "slot_${slot.name}_", slotConfigs[slot] ?: slot.defaultConfig(activeConfig))
            }
            apply()
        }
        context?.let { persistAsyncToDataStore(it) }
    }

    fun undo(context: Context? = null): Boolean {
        if (undoStack.isEmpty()) return false
        val prev = undoStack.removeAt(0)
        restoreSnapshot(prev, context = context)
        return true
    }

    /**
     * Applies draft changes across either a single slot or all standard slots, records undo,
     * syncs Light/Dark profile bucket when explicit mode is active, and returns affected surface count.
     */
    fun applyStudioChanges(
        context: Context,
        draftSlots: Map<GlassSlot, LiquidGlassConfig>,
        selectedSlot: GlassSlot,
        applyToAll: Boolean,
        presetIndex: Int,
        perfProfile: Int,
        recordUndo: Boolean = true
    ): Int {
        if (recordUndo) {
            pushUndoSnapshot(captureSnapshot(if (applyToAll) "Before Apply All" else "Before ${selectedSlot.label}"))
        }
        GlassSlot.entries.forEach { slot ->
            previousAppliedSlots[slot] = slotConfigs[slot] ?: slot.defaultConfig(activeConfig)
        }
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val masterDraft = draftSlots[selectedSlot] ?: LiquidGlassPresets.xosAdaptive
        val clampedIdx = presetIndex.coerceIn(0, LiquidGlassPresets.all.lastIndex)
        val clampedProf = perfProfile.coerceIn(0, 3)

        activePresetIndex = clampedIdx
        activePerfProfile = clampedProf
        LiquidGlassPerformance.adaptiveEnabled = (clampedProf == 3)

        val ed = sp.edit()
        ed.putInt("preset_idx", clampedIdx)
        ed.putInt("perf_profile", clampedProf)

        var affectedSurfaces = 0
        if (applyToAll) {
            activeConfig = masterDraft
            _currentConfig.value = masterDraft
            writeConfig(ed, "", masterDraft)
            GlassSlot.entries.forEach { slot ->
                val resolved = when {
                    slot == GlassSlot.Jarvis && selectedSlot != GlassSlot.Jarvis && !masterDraft.dark ->
                        slot.defaultConfig(masterDraft)
                    slot == GlassSlot.DynamicBar && selectedSlot != GlassSlot.DynamicBar ->
                        draftSlots[slot] ?: masterDraft
                    else -> draftSlots[slot] ?: masterDraft
                }
                slotConfigs[slot] = resolved
                writeConfig(ed, "slot_${slot.name}_", resolved)
                affectedSurfaces += estimatedSurfaceCountForSlot(slot)
            }
        } else {
            val targetCfg = draftSlots[selectedSlot] ?: masterDraft
            slotConfigs[selectedSlot] = targetCfg
            writeConfig(ed, "slot_${selectedSlot.name}_", targetCfg)
            if (selectedSlot == GlassSlot.Card) {
                activeConfig = targetCfg
                _currentConfig.value = targetCfg
                writeConfig(ed, "", targetCfg)
            }
            affectedSurfaces = estimatedSurfaceCountForSlot(selectedSlot)
        }

        // Persist into current Light/Dark bucket if user selected Light (1) or Dark (2)
        if (activeAppearanceMode == 1) {
            lightSlotConfigs.clear()
            lightSlotConfigs.putAll(slotConfigs)
            ed.putString("light_look_json", LiquidGlassCodec.slotMapToJson(lightSlotConfigs).toString())
        } else if (activeAppearanceMode == 2) {
            darkSlotConfigs.clear()
            darkSlotConfigs.putAll(slotConfigs)
            ed.putString("dark_look_json", LiquidGlassCodec.slotMapToJson(darkSlotConfigs).toString())
        }

        ed.apply()
        initialized = true
        bumpVersion()
        persistAsyncToDataStore(context)
        return affectedSurfaces
    }

    fun applyStudioScope(
        context: Context,
        draftSlots: Map<GlassSlot, LiquidGlassConfig>,
        selectedSlot: GlassSlot,
        scope: StudioApplyScope,
        presetIndex: Int,
        perfProfile: Int,
        recordUndo: Boolean = true
    ): Int {
        if (scope == StudioApplyScope.Everything) {
            return applyStudioChanges(
                context = context,
                draftSlots = draftSlots,
                selectedSlot = selectedSlot,
                applyToAll = true,
                presetIndex = presetIndex,
                perfProfile = perfProfile,
                recordUndo = recordUndo
            )
        }
        if (recordUndo) {
            pushUndoSnapshot(captureSnapshot("Before Apply ${scope.label}"))
        }
        GlassSlot.entries.forEach { slot ->
            previousAppliedSlots[slot] = slotConfigs[slot] ?: slot.defaultConfig(activeConfig)
        }
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val masterDraft = draftSlots[selectedSlot] ?: LiquidGlassPresets.xosAdaptive
        val clampedIdx = presetIndex.coerceIn(0, LiquidGlassPresets.all.lastIndex)
        val clampedProf = perfProfile.coerceIn(0, 3)

        activePresetIndex = clampedIdx
        activePerfProfile = clampedProf
        LiquidGlassPerformance.adaptiveEnabled = (clampedProf == 3)

        val ed = sp.edit()
        ed.putInt("preset_idx", clampedIdx)
        ed.putInt("perf_profile", clampedProf)

        var affectedSurfaces = 0
        scope.slots.forEach { slot ->
            val resolved = draftSlots[slot] ?: masterDraft
            slotConfigs[slot] = resolved
            writeConfig(ed, "slot_${slot.name}_", resolved)
            if (slot == GlassSlot.Card) {
                activeConfig = resolved
                _currentConfig.value = resolved
                writeConfig(ed, "", resolved)
            }
            affectedSurfaces += estimatedSurfaceCountForSlot(slot)
        }

        if (activeAppearanceMode == 1) {
            lightSlotConfigs.clear()
            lightSlotConfigs.putAll(slotConfigs)
            ed.putString("light_look_json", LiquidGlassCodec.slotMapToJson(lightSlotConfigs).toString())
        } else if (activeAppearanceMode == 2) {
            darkSlotConfigs.clear()
            darkSlotConfigs.putAll(slotConfigs)
            ed.putString("dark_look_json", LiquidGlassCodec.slotMapToJson(darkSlotConfigs).toString())
        }

        ed.apply()
        initialized = true
        bumpVersion()
        persistAsyncToDataStore(context)
        return affectedSurfaces
    }

    fun estimatedSurfaceCountForSlot(slot: GlassSlot): Int = when (slot) {
        GlassSlot.Dock -> 2
        GlassSlot.Widget -> 6
        GlassSlot.Card -> 5
        GlassSlot.Pill -> 4
        GlassSlot.Panel -> 5
        GlassSlot.Bar -> 3
        GlassSlot.DynamicBar -> 2
        GlassSlot.Keys -> 4
        GlassSlot.IconPlates -> 12
        GlassSlot.Jarvis -> 4
    }

    fun updateConfig(
        config: LiquidGlassConfig,
        presetIndex: Int = activePresetIndex,
        sp: SharedPreferences? = null,
        perfProfile: Int? = null,
        syncAllStandardSlots: Boolean = true,
        forceSyncSlots: Boolean = false
    ) {
        val clampedIdx = presetIndex.coerceIn(0, LiquidGlassPresets.all.lastIndex)
        activeConfig = config
        activePresetIndex = clampedIdx
        _currentConfig.value = config
        if (perfProfile != null) {
            val clampedProf = perfProfile.coerceIn(0, 3)
            activePerfProfile = clampedProf
            LiquidGlassPerformance.adaptiveEnabled = (clampedProf == 3)
        }
        if (syncAllStandardSlots) {
            val ed = sp?.edit()
            listOf(
                GlassSlot.Dock,
                GlassSlot.Widget,
                GlassSlot.Card,
                GlassSlot.Pill,
                GlassSlot.Panel,
                GlassSlot.Bar,
                GlassSlot.Keys,
                GlassSlot.IconPlates
            ).forEach { slot ->
                val hasCustomSlot = sp?.contains("slot_${slot.name}_blur") == true
                if (forceSyncSlots || !hasCustomSlot) {
                    val derived = slot.defaultConfig(config)
                    slotConfigs[slot] = derived
                    if (ed != null) writeConfig(ed, "slot_${slot.name}_", derived)
                }
            }
            ed?.apply()
        }
        initialized = true
        sp?.edit()?.apply {
            putInt("preset_idx", clampedIdx)
            writeConfig(this, "", config)
            if (perfProfile != null) {
                putInt("perf_profile", perfProfile.coerceIn(0, 3))
            }
            apply()
        }
        _version.value++
        versionState++
    }

    fun updateSlotConfig(
        slot: GlassSlot,
        config: LiquidGlassConfig,
        sp: SharedPreferences? = null
    ) {
        slotConfigs[slot] = config
        if (slot == GlassSlot.Card) {
            activeConfig = config
            _currentConfig.value = config
        }
        initialized = true
        sp?.edit()?.apply {
            writeConfig(this, "slot_${slot.name}_", config)
            if (slot == GlassSlot.Card) {
                writeConfig(this, "", config)
            }
            apply()
        }
        bumpVersion()
    }

    fun resetSlot(slot: GlassSlot, sp: SharedPreferences? = null, context: Context? = null) {
        val resolvedSp = sp ?: context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val def = slot.defaultConfig(LiquidGlassPresets.xosAdaptive)
        slotConfigs[slot] = def
        resolvedSp?.edit()?.apply {
            val prefix = "slot_${slot.name}_"
            listOf(
                "blur", "bevel_dp", "refraction", "chroma", "saturation", "tint_argb",
                "rim_alpha", "rim_dp", "spec_alpha", "inner_shadow", "shadow_dp",
                "shadow_alpha", "fluid", "opacity", "contrast", "bottom_shade", "adaptive", "dark", "intensity",
                "corner_dp", "thickness_dp", "border_tint_argb", "light_angle", "caustic_speed",
                "brightness", "border_brightness"
            ).forEach { remove("$prefix$it") }
            apply()
        }
        bumpVersion()
        context?.let { persistAsyncToDataStore(it) }
    }

    fun resetAll(sp: SharedPreferences? = null, context: Context? = null) {
        val resolvedSp = sp ?: context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val def = LiquidGlassPresets.xosAdaptive
        activeConfig = def
        activePresetIndex = LiquidGlassPresets.DEFAULT_PRESET_INDEX
        activePerfProfile = 3
        thinWhiteRimEnabled = true
        reduceTransparency = false
        increaseContrast = false
        LiquidGlassPerformance.adaptiveEnabled = true
        _currentConfig.value = def
        GlassSlot.entries.forEach { slot ->
            slotConfigs[slot] = slot.defaultConfig(def)
        }
        resolvedSp?.edit()?.clear()?.apply()
        updateConfig(def, LiquidGlassPresets.DEFAULT_PRESET_INDEX, resolvedSp, 3, syncAllStandardSlots = false)
        bumpVersion()
        context?.let { persistAsyncToDataStore(it) }
    }

    fun updatePerfProfile(profile: Int, sp: SharedPreferences? = null, context: Context? = null) {
        val resolvedSp = sp ?: context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val clamped = profile.coerceIn(0, 3)
        activePerfProfile = clamped
        LiquidGlassPerformance.adaptiveEnabled = (clamped == 3)
        resolvedSp?.edit()?.putInt("perf_profile", clamped)?.apply()
        _version.value++
        versionState++
        context?.let { persistAsyncToDataStore(it) }
    }

    fun updateThinWhiteRim(enabled: Boolean, sp: SharedPreferences? = null, context: Context? = null) {
        val resolvedSp = sp ?: context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        thinWhiteRimEnabled = enabled
        resolvedSp?.edit()?.putBoolean("thin_white_rim", enabled)?.apply()
        bumpVersion()
        context?.let { persistAsyncToDataStore(it) }
    }

    fun updateAccessibility(
        context: Context,
        reduceTransparencyEnabled: Boolean = reduceTransparency,
        increaseContrastEnabled: Boolean = increaseContrast
    ) {
        reduceTransparency = reduceTransparencyEnabled
        increaseContrast = increaseContrastEnabled
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putBoolean("reduce_transparency", reduceTransparency)
            .putBoolean("increase_contrast", increaseContrast)
            .apply()
        bumpVersion()
        persistAsyncToDataStore(context)
    }

    fun resolveEffectiveDarkMode(
        isSystemDark: Boolean,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): Boolean = when {
        dayNightScheduleEnabled -> hourOfDay >= nightStartHour || hourOfDay < dayStartHour
        activeAppearanceMode == 1 -> false
        activeAppearanceMode == 2 -> true
        else -> isSystemDark
    }

    fun setAppearanceMode(
        context: Context,
        mode: Int,
        scheduleEnabled: Boolean = dayNightScheduleEnabled,
        dayHour: Int = dayStartHour,
        nightHour: Int = nightStartHour,
        applySavedBucketLook: Boolean = true
    ) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        activeAppearanceMode = mode.coerceIn(0, 2)
        dayNightScheduleEnabled = scheduleEnabled
        dayStartHour = dayHour.coerceIn(0, 23)
        nightStartHour = nightHour.coerceIn(0, 23)
        sp.edit()
            .putInt("appearance_mode", activeAppearanceMode)
            .putBoolean("schedule_enabled", dayNightScheduleEnabled)
            .putInt("day_start_hour", dayStartHour)
            .putInt("night_start_hour", nightStartHour)
            .apply()

        if (applySavedBucketLook) {
            val targetMap = when (activeAppearanceMode) {
                1 -> lightSlotConfigs.toMap()
                2 -> darkSlotConfigs.toMap()
                else -> null
            }
            if (targetMap != null) {
                pushUndoSnapshot(captureSnapshot("Before Mode Switch"))
                val snap = captureSnapshot("Mode Look").copy(
                    slots = targetMap,
                    activeConfig = targetMap[GlassSlot.Card] ?: activeConfig
                )
                restoreSnapshot(snap, context = context, sp = sp)
                return
            }
        }
        bumpVersion()
        persistAsyncToDataStore(context)
    }

    fun saveCustomPreset(context: Context, name: String, config: LiquidGlassConfig): CustomGlassPreset {
        val cleanName = name.trim().ifBlank { "Custom ${customPresets.size + 1}" }
        val preset = CustomGlassPreset(name = cleanName, config = config)
        customPresets.add(0, preset)
        persistCustomPresets(context)
        return preset
    }

    fun duplicateCustomPreset(context: Context, id: String): CustomGlassPreset? {
        val src = customPresets.firstOrNull { it.id == id } ?: return null
        val copy = src.copy(
            id = java.util.UUID.randomUUID().toString(),
            name = "${src.name} Copy",
            createdAtMs = System.currentTimeMillis()
        )
        customPresets.add(0, copy)
        persistCustomPresets(context)
        return copy
    }

    fun renameCustomPreset(context: Context, id: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        val idx = customPresets.indexOfFirst { it.id == id }
        if (idx >= 0) {
            customPresets[idx] = customPresets[idx].copy(name = clean)
            persistCustomPresets(context)
        }
    }

    fun deleteCustomPreset(context: Context, id: String) {
        if (customPresets.removeAll { it.id == id }) {
            persistCustomPresets(context)
        }
    }

    private fun persistCustomPresets(context: Context) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit().putString("custom_presets_json", LiquidGlassCodec.customPresetsToJson(customPresets)).apply()
        bumpVersion()
        persistAsyncToDataStore(context)
    }
}

/**
 * Slotted Glass Theme API: single source of truth for all 9 glass slots.
 */
object GlassTheme {
    val version: StateFlow<Int> get() = LiquidGlassManager.version
    val snapshotVersion: Int get() = LiquidGlassManager.versionState
    fun config(slot: GlassSlot): LiquidGlassConfig = LiquidGlassManager.config(slot)
}

/**
 * Adapts a user-customized Studio LiquidGlassConfig for dark HUD/game surfaces.
 */
fun LiquidGlassConfig.forDarkHud(): LiquidGlassConfig {
    val tintLum = 0.2126f * tint.red + 0.7152f * tint.green + 0.0722f * tint.blue
    val safeTint = if (!dark && tintLum > 0.45f && tint.alpha > 0.08f) {
        Color(0xFF1C1C1E).copy(alpha = (tint.alpha * 1.15f + 0.28f).coerceIn(0.30f, 0.64f))
    } else if (!dark) {
        Color(0xFF1C1C1E).copy(alpha = (tint.alpha + 0.26f).coerceIn(0.28f, 0.56f))
    } else {
        tint
    }
    return copy(
        tint = safeTint,
        dark = true,
        adaptive = false
    )
}

/** Compatibility names used by the launcher UI. Routes through GlassTheme slots. */
typealias GlassSpec = LiquidGlassConfig

object Glass {
    val Default: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Card)
    val IosClear: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Widget)
    val IosDock: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Dock)
    val Pill: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Pill)
    val XosFrosted: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Panel)
    val XosDrawerSearch: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Pill)
    val Bar: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Bar)
    val DynamicBar: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.DynamicBar)
    val Keys: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Keys)
    val IconPlates: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.IconPlates)
    val Jarvis: LiquidGlassConfig get() = GlassTheme.config(GlassSlot.Jarvis)
    val XosLight: LiquidGlassConfig
        get() {
            val a = GlassTheme.config(GlassSlot.Panel)
            return a.copy(
                tint = Color.White.copy(alpha = (a.tint.alpha + 0.28f).coerceIn(0.20f, 0.68f)),
                dark = false
            )
        }
}

/**
 * Single shared reactive VoidyGlassConfig facade backed directly by LiquidGlassManager so Studio
 * previews and live Home/Dock/Folders/Control Center/DeX surfaces match 1:1.
 */
object VoidyGlassConfig {
    val state: StateFlow<LiquidGlassConfig> get() = LiquidGlassManager.currentConfig
    val version: StateFlow<Int> get() = LiquidGlassManager.version

    fun applyFlagshipClear(context: Context) {
        val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        LiquidGlassManager.updateConfig(
            config = LiquidGlassPresets.voiduiClear,
            presetIndex = 0,
            sp = sp,
            syncAllStandardSlots = true,
            forceSyncSlots = true
        )
    }

    fun applyFlagshipFrosted(context: Context) {
        val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        LiquidGlassManager.updateConfig(
            config = LiquidGlassPresets.voiduiFrosted,
            presetIndex = 0,
            sp = sp,
            syncAllStandardSlots = true,
            forceSyncSlots = true
        )
    }

    fun applyOsStyle(context: Context, style: com.xos20.launcher.VoidOsStyle) {
        val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        LiquidGlassManager.updateConfig(
            config = LiquidGlassPresets.voiduiClear.copy(
                blurDp = style.blurDp,
                bevelDp = style.bevelDp,
                strengthDp = style.strengthDp,
                chroma = style.chroma,
                tint = Color.White.copy(alpha = style.tintAlpha),
                borderTint = Color.White
            ),
            presetIndex = 0,
            sp = sp,
            syncAllStandardSlots = true,
            forceSyncSlots = true
        )
    }
}

/** Render tier actually used by the engine. */
enum class GlassQuality { High, Balanced, Low }
/** User-facing profiles. */
enum class PerformanceProfile { Ultra, Balanced, Lite, Adaptive }

data class GlassPerfSnapshot(
    val activeRoute: String,
    val quality: GlassQuality,
    val activeLensCount: Int,
    val maxLensCap: Int,
    val measuredFps: Int,
    val avgFrameMs: Float
)

/**
 * Maps a profile to a render tier, tracks active lens count & rolling FPS, and supports device optimization.
 */
object LiquidGlassPerformance {
    private val adaptive = mutableStateOf(GlassQuality.High)
    @Volatile var adaptiveEnabled = true
    val adaptiveLevel: GlassQuality get() = adaptive.value
    private const val MAX_LENS = 24
    private var lens = 0
    private var bad = 0
    private var count = 0
    private var winStart = 0L
    private var lastChange = 0L
    private var stableSince = 0L
    var avgFrameMs by mutableFloatStateOf(8.3f)
        private set
    var measuredFps by mutableIntStateOf(120)
        private set
    var targetRefreshHz by mutableFloatStateOf(120f)
        private set
    var jankFrames by mutableIntStateOf(0)
        private set
    var frameSamples by mutableIntStateOf(0)
        private set

    private var activeFrameListener: android.view.Window.OnFrameMetricsAvailableListener? = null
    private var frameHandlerThread: android.os.HandlerThread? = null

    fun updateTargetRefreshHz(hz: Float) {
        targetRefreshHz = hz.coerceIn(60f, 144f)
    }

    fun attachWindowMonitor(activity: android.app.Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        detachWindowMonitor(activity)
        val refreshRate = runCatching {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay?.refreshRate ?: 60f
        }.getOrDefault(60f).coerceIn(60f, 144f)
        targetRefreshHz = refreshRate
        val targetMs = 1000f / refreshRate
        val thread = android.os.HandlerThread("XosFrameMetrics").apply { start() }
        frameHandlerThread = thread
        val handler = android.os.Handler(thread.looper)
        val listener = android.view.Window.OnFrameMetricsAvailableListener { _, frameMetrics, dropCount ->
            val totalNs = frameMetrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION)
            if (totalNs > 0L) {
                val frameMs = (totalNs / 1_000_000f).coerceIn(0.5f, 250f)
                frameSamples++
                if (frameMs > targetMs * 1.35f || dropCount > 0) {
                    jankFrames++
                }
                report(frameMs, targetMs, android.os.SystemClock.uptimeMillis())
            }
        }
        activeFrameListener = listener
        runCatching { activity.window.addOnFrameMetricsAvailableListener(listener, handler) }
    }

    fun detachWindowMonitor(activity: android.app.Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            activeFrameListener?.let { listener ->
                runCatching { activity.window.removeOnFrameMetricsAvailableListener(listener) }
            }
        }
        activeFrameListener = null
        frameHandlerThread?.quitSafely()
        frameHandlerThread = null
    }

    fun quality(profile: Int): GlassQuality = when (profile.coerceIn(0, 3)) {
        0 -> GlassQuality.High
        1 -> GlassQuality.Balanced
        2 -> GlassQuality.Low
        else -> adaptive.value
    }

    fun activeRouteLabel(quality: GlassQuality): String = when {
        Build.VERSION.SDK_INT >= 33 && quality == GlassQuality.High -> "AGSL Lens + RenderEffect"
        Build.VERSION.SDK_INT >= 31 && quality != GlassQuality.Low -> "RenderEffect Blur"
        else -> "Lightweight Gradient Approximation"
    }

    fun snapshot(profile: Int = LiquidGlassManager.activePerfProfile): GlassPerfSnapshot {
        val q = quality(profile)
        return GlassPerfSnapshot(
            activeRoute = activeRouteLabel(q),
            quality = q,
            activeLensCount = lens,
            maxLensCap = MAX_LENS,
            measuredFps = measuredFps,
            avgFrameMs = avgFrameMs
        )
    }

    fun optimizeForDevice(context: Context): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }
        val totalGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val isLowRam = am?.isLowRamDevice == true || totalGb in 0.1f..3.5f
        val targetProfile = when {
            Build.VERSION.SDK_INT < 31 || isLowRam -> 2 // Lite
            Build.VERSION.SDK_INT >= 33 && measuredFps >= 90 && totalGb >= 6f -> 0 // Ultra
            measuredFps < 55 -> 1 // Balanced
            else -> 3 // Adaptive
        }
        LiquidGlassManager.updatePerfProfile(targetProfile, context = context)
        return targetProfile
    }

    fun acquireLens(): Boolean { if (lens >= MAX_LENS) return false; lens++; return true }
    fun releaseLens() { if (lens > 0) lens-- }

    fun report(frameMs: Float, targetMs: Float, now: Long) {
        if (frameMs in 0.5f..250f) {
            avgFrameMs = avgFrameMs * 0.85f + frameMs * 0.15f
            measuredFps = (1000f / max(1f, avgFrameMs)).roundToInt().coerceIn(15, 144)
        }
        if (!adaptiveEnabled) return
        count++
        if (frameMs > targetMs * 1.6f) bad++
        if (now - winStart < 1000) return
        val ratio = bad / max(1f, count.toFloat()); val enough = count > 20; val q = adaptive.value
        if (enough && ratio > 0.25f && now - lastChange > 2500 && q != GlassQuality.Low) {
            adaptive.value = GlassQuality.values()[q.ordinal + 1]; lastChange = now; stableSince = now
        } else if (enough && ratio < 0.03f && now - stableSince > 8000 && now - lastChange > 8000 && q != GlassQuality.High) {
            adaptive.value = GlassQuality.values()[q.ordinal - 1]; lastChange = now; stableSince = now
        } else if (ratio >= 0.03f) stableSince = now
        count = 0; bad = 0; winStart = now
    }
}
