package com.xos20.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.xos20.launcher.liquidglass.LiquidGlassConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

enum class BarHorizontalAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class BarMaterialMode(val label: String) {
    SOLID_BLACK("Solid Black"),
    IOS_FROSTED("iOS Frosted"),
    IOS_GLOSSY("iOS Glossy"),
    CRYSTAL_CLEAR("Crystal Clear"),
    SOFT_FROST("Soft Frost"),
    STUDIO_SYNC("Glass Studio Sync")
}

enum class BarActivityIndicatorStyle(val label: String) {
    WAVEFORM("Waveform"),
    RING("Pulse Ring"),
    DOT("Status Dot"),
    PILL_COUNT("Task Badge"),
    NONE("Hidden")
}

@Immutable
data class DynamicBarStyleConfig(
    val alignment: BarHorizontalAlign = BarHorizontalAlign.CENTER,
    val backgroundAlpha: Float = 0.94f,
    val materialMode: BarMaterialMode = BarMaterialMode.SOLID_BLACK,
    val blurDp: Float = 16f,
    val tintArgb: Long = 0xFF0A0F1AL,
    val borderWidthDp: Float = 0.9f,
    val borderColorArgb: Long = 0xFFFFFFFFL,
    val outerRimAlpha: Float = 0.48f,
    val highlightAlpha: Float = 0.34f,
    val shadowDp: Float = 12f,
    val iconSizeDp: Float = 26f,
    val textSizeSp: Float = 12.5f,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val indicatorStyle: BarActivityIndicatorStyle = BarActivityIndicatorStyle.WAVEFORM
) {
    fun clamped(): DynamicBarStyleConfig = copy(
        backgroundAlpha = backgroundAlpha.coerceIn(0.10f, 1.0f),
        blurDp = blurDp.coerceIn(0f, 32f),
        borderWidthDp = borderWidthDp.coerceIn(0f, 3.0f),
        outerRimAlpha = outerRimAlpha.coerceIn(0f, 1.0f),
        highlightAlpha = highlightAlpha.coerceIn(0f, 1.0f),
        shadowDp = shadowDp.coerceIn(0f, 28f),
        iconSizeDp = iconSizeDp.coerceIn(18f, 36f),
        textSizeSp = textSizeSp.coerceIn(10f, 17f)
    )

    fun toLiquidGlassConfig(
        studioBarConfig: LiquidGlassConfig,
        cornerRadiusDp: Float
    ): LiquidGlassConfig {
        if (materialMode == BarMaterialMode.STUDIO_SYNC) {
            return studioBarConfig.copy(
                cornerRadiusDp = cornerRadiusDp,
                rimDp = borderWidthDp,
                rimAlpha = outerRimAlpha,
                specAlpha = highlightAlpha,
                shadowDp = shadowDp
            )
        }
        val baseTint = Color(tintArgb.toInt())
        val baseBorder = Color(borderColorArgb.toInt())
        val isCustomDark = materialMode == BarMaterialMode.SOLID_BLACK
        return when (materialMode) {
            BarMaterialMode.SOLID_BLACK -> LiquidGlassConfig(
                blurDp = 0f,
                bevelDp = 2f,
                strengthDp = 0f,
                chroma = 0f,
                saturation = 1.0f,
                tint = baseTint.copy(alpha = backgroundAlpha.coerceIn(0.75f, 1f)),
                rimAlpha = outerRimAlpha,
                rimDp = borderWidthDp,
                specAlpha = highlightAlpha * 0.45f,
                innerShadow = 0f,
                shadowDp = shadowDp,
                shadowAlpha = 0.42f,
                fluid = 0f,
                bottomShade = 0f,
                adaptive = false,
                dark = true,
                cornerRadiusDp = cornerRadiusDp,
                borderTint = baseBorder
            )
            BarMaterialMode.IOS_FROSTED -> LiquidGlassConfig(
                blurDp = blurDp.coerceAtLeast(10f),
                bevelDp = 10f,
                strengthDp = 14f,
                chroma = 0.04f,
                saturation = 1.24f,
                tint = baseTint.copy(alpha = (backgroundAlpha * 0.36f).coerceIn(0.12f, 0.56f)),
                rimAlpha = outerRimAlpha.coerceAtLeast(0.45f),
                rimDp = borderWidthDp.coerceAtLeast(0.5f),
                specAlpha = highlightAlpha.coerceAtLeast(0.24f),
                innerShadow = 0.02f,
                shadowDp = shadowDp,
                shadowAlpha = 0.16f,
                fluid = 0.02f,
                bottomShade = 0.01f,
                adaptive = true,
                dark = false,
                cornerRadiusDp = cornerRadiusDp,
                borderTint = baseBorder
            )
            BarMaterialMode.IOS_GLOSSY -> LiquidGlassConfig(
                blurDp = (blurDp * 0.35f).coerceIn(2f, 10f),
                bevelDp = 12f,
                strengthDp = 24f,
                chroma = 0.12f,
                saturation = 1.32f,
                tint = baseTint.copy(alpha = (backgroundAlpha * 0.24f).coerceIn(0.06f, 0.42f)),
                rimAlpha = outerRimAlpha.coerceAtLeast(0.68f),
                rimDp = borderWidthDp.coerceAtLeast(0.75f),
                specAlpha = highlightAlpha.coerceAtLeast(0.55f),
                innerShadow = 0.01f,
                shadowDp = shadowDp,
                shadowAlpha = 0.14f,
                fluid = 0.03f,
                bottomShade = 0.01f,
                adaptive = true,
                dark = false,
                cornerRadiusDp = cornerRadiusDp,
                borderTint = baseBorder
            )
            BarMaterialMode.CRYSTAL_CLEAR -> LiquidGlassConfig(
                blurDp = (blurDp * 0.15f).coerceIn(0.5f, 5f),
                bevelDp = 10f,
                strengthDp = 28f,
                chroma = 0.16f,
                saturation = 1.18f,
                tint = Color.White.copy(alpha = (backgroundAlpha * 0.12f).coerceIn(0.03f, 0.24f)),
                rimAlpha = outerRimAlpha.coerceAtLeast(0.60f),
                rimDp = borderWidthDp.coerceAtLeast(0.6f),
                specAlpha = highlightAlpha.coerceAtLeast(0.36f),
                innerShadow = 0.01f,
                shadowDp = shadowDp * 0.65f,
                shadowAlpha = 0.08f,
                fluid = 0.02f,
                bottomShade = 0.01f,
                adaptive = true,
                dark = false,
                cornerRadiusDp = cornerRadiusDp,
                borderTint = baseBorder
            )
            BarMaterialMode.SOFT_FROST -> LiquidGlassConfig(
                blurDp = blurDp.coerceAtLeast(18f),
                bevelDp = 8f,
                strengthDp = 8f,
                chroma = 0f,
                saturation = 1.12f,
                tint = baseTint.copy(alpha = (backgroundAlpha * 0.44f).coerceIn(0.18f, 0.65f)),
                rimAlpha = outerRimAlpha,
                rimDp = borderWidthDp,
                specAlpha = highlightAlpha * 0.65f,
                innerShadow = 0.01f,
                shadowDp = shadowDp,
                shadowAlpha = 0.15f,
                fluid = 0.01f,
                bottomShade = 0.01f,
                adaptive = true,
                dark = isCustomDark,
                cornerRadiusDp = cornerRadiusDp,
                borderTint = baseBorder
            )
            BarMaterialMode.STUDIO_SYNC -> studioBarConfig
        }
    }
}

enum class BarTransitionType(
    val title: String,
    val description: String,
    val defaultCurve: BarAnimCurve,
    val defaultSpeed: Float = 1.0f,
    val defaultIntensity: Float = 1.0f
) {
    OPENING("Opening", "Capsule reveal and expand-into-view motion", BarAnimCurve.SPRING_BOUNCY),
    CLOSING("Closing", "Collapse back to idle cutout capsule", BarAnimCurve.SPRING_SNAPPY),
    NOTIFICATION_ARRIVAL("Notification Arrival", "Incoming alert pop & surface pulse", BarAnimCurve.SPRING_BOUNCY, 1.05f, 1.1f),
    DISMISSAL("Dismissal", "Swipe-away and cancel exit motion", BarAnimCurve.SPRING_SNAPPY, 1.15f, 1.0f),
    PERSISTENT_ACTIVATION("Persistent Activation", "Ongoing task mount & accent ring highlight", BarAnimCurve.SPRING_GENTLE),
    COMPLETION("Completion", "Success glow pulse when a task finishes", BarAnimCurve.SPRING_BOUNCY, 1.0f, 1.15f),
    ICON_TRANSITION("Icon Transition", "App icon, orb & album art crossfade", BarAnimCurve.SMOOTH_EASE, 1.1f, 0.95f),
    TEXT_TRANSITION("Text Transition", "Title and subtitle glide on track/task updates", BarAnimCurve.SMOOTH_EASE, 1.1f, 0.9f),
    PROGRESS("Progress", "Smooth progress bar, timer & scrub interpolation", BarAnimCurve.SMOOTH_EASE, 1.0f, 1.0f),
    ACTIVITY_SWITCH("Activity Switch", "Multi-card deck & split-task swap transition", BarAnimCurve.SPRING_SNAPPY),
    POSITION_MOVEMENT("Position Movement", "Cutout-to-clear vertical and alignment shifts", BarAnimCurve.SPRING_SNAPPY),
    MATERIAL_TRANSITION("Material Transition", "Blur, glass tint, border & highlight shifts", BarAnimCurve.SMOOTH_EASE, 0.95f, 1.0f)
}

enum class BarAnimCurve(val label: String) {
    SPRING_SNAPPY("Snappy Spring"),
    SPRING_BOUNCY("Bouncy Spring"),
    SPRING_GENTLE("Gentle Spring"),
    SMOOTH_EASE("Smooth Ease"),
    LINEAR("Linear")
}

@Immutable
data class BarTransitionSpec(
    val enabled: Boolean = true,
    val speedMultiplier: Float = 1.0f,
    val intensity: Float = 1.0f,
    val curve: BarAnimCurve = BarAnimCurve.SPRING_SNAPPY,
    val respectReducedMotion: Boolean = true
) {
    fun clamped(): BarTransitionSpec = copy(
        speedMultiplier = speedMultiplier.coerceIn(0.4f, 2.2f),
        intensity = intensity.coerceIn(0.2f, 1.8f)
    )

    fun effectiveDurationMs(baseMs: Int, reducedMotion: Boolean): Int {
        if (!enabled || (respectReducedMotion && reducedMotion)) return 1
        return (baseMs / speedMultiplier.coerceIn(0.4f, 2.2f)).roundToInt().coerceIn(70, 1200)
    }

    private fun resolveEasing(): Easing = when (curve) {
        BarAnimCurve.LINEAR -> LinearEasing
        BarAnimCurve.SMOOTH_EASE -> FastOutSlowInEasing
        else -> CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    }

    private fun resolveSpringDamping(): Float = when (curve) {
        BarAnimCurve.SPRING_BOUNCY -> (0.72f - 0.14f * intensity.coerceIn(0.2f, 1.8f)).coerceIn(0.42f, 0.85f)
        BarAnimCurve.SPRING_SNAPPY -> 0.84f
        BarAnimCurve.SPRING_GENTLE -> 0.92f
        else -> Spring.DampingRatioNoBouncy
    }

    private fun resolveSpringStiffness(): Float {
        val base = when (curve) {
            BarAnimCurve.SPRING_BOUNCY -> 420f
            BarAnimCurve.SPRING_SNAPPY -> 560f
            BarAnimCurve.SPRING_GENTLE -> 280f
            else -> 400f
        }
        return (base * speedMultiplier.coerceIn(0.4f, 2.2f)).coerceIn(140f, 1400f)
    }

    fun floatSpec(baseMs: Int = 280, reducedMotion: Boolean = false): FiniteAnimationSpec<Float> {
        if (!enabled || (respectReducedMotion && reducedMotion)) return tween(durationMillis = 1, easing = LinearEasing)
        return when (curve) {
            BarAnimCurve.SMOOTH_EASE, BarAnimCurve.LINEAR ->
                tween(durationMillis = effectiveDurationMs(baseMs, reducedMotion), easing = resolveEasing())
            else ->
                spring(dampingRatio = resolveSpringDamping(), stiffness = resolveSpringStiffness())
        }
    }

    fun colorSpec(baseMs: Int = 260, reducedMotion: Boolean = false): FiniteAnimationSpec<Color> {
        if (!enabled || (respectReducedMotion && reducedMotion)) return tween(durationMillis = 1, easing = LinearEasing)
        return tween(durationMillis = effectiveDurationMs(baseMs, reducedMotion), easing = resolveEasing())
    }

    fun intOffsetSpec(baseMs: Int = 300, reducedMotion: Boolean = false): FiniteAnimationSpec<IntOffset> {
        if (!enabled || (respectReducedMotion && reducedMotion)) return tween(durationMillis = 1, easing = LinearEasing)
        return when (curve) {
            BarAnimCurve.SMOOTH_EASE, BarAnimCurve.LINEAR ->
                tween(durationMillis = effectiveDurationMs(baseMs, reducedMotion), easing = resolveEasing())
            else ->
                spring(dampingRatio = resolveSpringDamping(), stiffness = resolveSpringStiffness())
        }
    }

    fun intSizeSpec(baseMs: Int = 300, reducedMotion: Boolean = false): FiniteAnimationSpec<IntSize> {
        if (!enabled || (respectReducedMotion && reducedMotion)) return tween(durationMillis = 1, easing = LinearEasing)
        return when (curve) {
            BarAnimCurve.SMOOTH_EASE, BarAnimCurve.LINEAR ->
                tween(durationMillis = effectiveDurationMs(baseMs, reducedMotion), easing = resolveEasing())
            else ->
                spring(dampingRatio = resolveSpringDamping(), stiffness = resolveSpringStiffness())
        }
    }
}

@Immutable
data class DynamicBarAnimationConfig(
    val specs: Map<BarTransitionType, BarTransitionSpec> = BarTransitionType.entries.associateWith {
        BarTransitionSpec(
            enabled = true,
            speedMultiplier = it.defaultSpeed,
            intensity = it.defaultIntensity,
            curve = it.defaultCurve,
            respectReducedMotion = true
        )
    }
) {
    fun specFor(type: BarTransitionType): BarTransitionSpec =
        specs[type] ?: BarTransitionSpec(curve = type.defaultCurve)
}

enum class BarActivityPresentation(val label: String) {
    COMPACT_PILL("Compact Pill"),
    COMPACT_MINIMAL("Minimal Badge"),
    EXPANDED_CARD("Expanded Card")
}

enum class BarGestureAction(val label: String) {
    EXPAND_CARD("Expand Card"),
    OPEN_APP("Open Source App"),
    PRIMARY_ACTION("Run Primary Action"),
    CYCLE_NEXT("Next Activity"),
    TOGGLE_PIN("Pin / Unpin"),
    DISMISS("Collapse / Dismiss"),
    OPEN_STUDIO("Open Bar Studio"),
    NONE("Do Nothing")
}

@Immutable
data class DynamicBarActivityRule(
    val visible: Boolean = true,
    val presentation: BarActivityPresentation = BarActivityPresentation.COMPACT_PILL,
    val tapAction: BarGestureAction = BarGestureAction.EXPAND_CARD,
    val longPressAction: BarGestureAction = BarGestureAction.OPEN_STUDIO,
    val swipeAction: BarGestureAction = BarGestureAction.DISMISS
)

object BarStylePrefs {
    private const val PREFS = "xos_dynamic_bar_style"
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): DynamicBarStyleConfig {
        val p = sp(ctx)
        val align = BarHorizontalAlign.entries.getOrNull(p.getInt("align", BarHorizontalAlign.CENTER.ordinal))
            ?: BarHorizontalAlign.CENTER
        val mode = BarMaterialMode.entries.getOrNull(p.getInt("material_mode", BarMaterialMode.SOLID_BLACK.ordinal))
            ?: BarMaterialMode.SOLID_BLACK
        val indicator = BarActivityIndicatorStyle.entries.getOrNull(p.getInt("indicator", BarActivityIndicatorStyle.WAVEFORM.ordinal))
            ?: BarActivityIndicatorStyle.WAVEFORM
        return DynamicBarStyleConfig(
            alignment = align,
            backgroundAlpha = p.getFloat("bg_alpha", 0.94f),
            materialMode = mode,
            blurDp = p.getFloat("blur_dp", 16f),
            tintArgb = p.getLong("tint_argb", 0xFF0A0F1AL),
            borderWidthDp = p.getFloat("border_w", 0.9f),
            borderColorArgb = p.getLong("border_argb", 0xFFFFFFFFL),
            outerRimAlpha = p.getFloat("rim_alpha", 0.48f),
            highlightAlpha = p.getFloat("highlight_alpha", 0.34f),
            shadowDp = p.getFloat("shadow_dp", 12f),
            iconSizeDp = p.getFloat("icon_dp", 26f),
            textSizeSp = p.getFloat("text_sp", 12.5f),
            textColorArgb = p.getLong("text_argb", 0xFFFFFFFFL),
            indicatorStyle = indicator
        ).clamped()
    }

    fun save(ctx: Context, cfg: DynamicBarStyleConfig) {
        val c = cfg.clamped()
        sp(ctx).edit()
            .putInt("align", c.alignment.ordinal)
            .putFloat("bg_alpha", c.backgroundAlpha)
            .putInt("material_mode", c.materialMode.ordinal)
            .putFloat("blur_dp", c.blurDp)
            .putLong("tint_argb", c.tintArgb)
            .putFloat("border_w", c.borderWidthDp)
            .putLong("border_argb", c.borderColorArgb)
            .putFloat("rim_alpha", c.outerRimAlpha)
            .putFloat("highlight_alpha", c.highlightAlpha)
            .putFloat("shadow_dp", c.shadowDp)
            .putFloat("icon_dp", c.iconSizeDp)
            .putFloat("text_sp", c.textSizeSp)
            .putLong("text_argb", c.textColorArgb)
            .putInt("indicator", c.indicatorStyle.ordinal)
            .apply()
        _version.value++
    }

    fun reset(ctx: Context): DynamicBarStyleConfig {
        val def = DynamicBarStyleConfig()
        save(ctx, def)
        return def
    }
}

object BarAnimationPrefs {
    private const val PREFS = "xos_dynamic_bar_animations"
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadAll(ctx: Context): DynamicBarAnimationConfig {
        val p = sp(ctx)
        val map = BarTransitionType.entries.associateWith { type ->
            val key = type.name
            val curveIdx = p.getInt("${key}_curve", type.defaultCurve.ordinal)
            BarTransitionSpec(
                enabled = p.getBoolean("${key}_on", true),
                speedMultiplier = p.getFloat("${key}_spd", type.defaultSpeed),
                intensity = p.getFloat("${key}_int", type.defaultIntensity),
                curve = BarAnimCurve.entries.getOrNull(curveIdx) ?: type.defaultCurve,
                respectReducedMotion = p.getBoolean("${key}_red", true)
            ).clamped()
        }
        return DynamicBarAnimationConfig(map)
    }

    fun saveSpec(ctx: Context, type: BarTransitionType, spec: BarTransitionSpec) {
        val s = spec.clamped()
        val key = type.name
        sp(ctx).edit()
            .putBoolean("${key}_on", s.enabled)
            .putFloat("${key}_spd", s.speedMultiplier)
            .putFloat("${key}_int", s.intensity)
            .putInt("${key}_curve", s.curve.ordinal)
            .putBoolean("${key}_red", s.respectReducedMotion)
            .apply()
        _version.value++
    }

    fun resetAll(ctx: Context): DynamicBarAnimationConfig {
        sp(ctx).edit().clear().apply()
        _version.value++
        return DynamicBarAnimationConfig()
    }
}

object BarActivityRulePrefs {
    private const val PREFS = "xos_dynamic_bar_activity_rules"
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun defaultRule(kind: BarKind): DynamicBarActivityRule = when (kind) {
        BarKind.CALL -> DynamicBarActivityRule(
            visible = true,
            presentation = BarActivityPresentation.COMPACT_PILL,
            tapAction = BarGestureAction.EXPAND_CARD,
            longPressAction = BarGestureAction.OPEN_APP,
            swipeAction = BarGestureAction.DISMISS
        )
        BarKind.ALERT -> DynamicBarActivityRule(
            visible = true,
            presentation = BarActivityPresentation.COMPACT_PILL,
            tapAction = BarGestureAction.OPEN_APP,
            longPressAction = BarGestureAction.EXPAND_CARD,
            swipeAction = BarGestureAction.DISMISS
        )
        else -> DynamicBarActivityRule()
    }

    fun loadAll(ctx: Context): Map<BarKind, DynamicBarActivityRule> {
        val p = sp(ctx)
        return BarKind.entries.associateWith { kind ->
            val k = kind.name
            val def = defaultRule(kind)
            DynamicBarActivityRule(
                visible = p.getBoolean("${k}_vis", def.visible),
                presentation = BarActivityPresentation.entries.getOrNull(p.getInt("${k}_pres", def.presentation.ordinal))
                    ?: def.presentation,
                tapAction = BarGestureAction.entries.getOrNull(p.getInt("${k}_tap", def.tapAction.ordinal))
                    ?: def.tapAction,
                longPressAction = BarGestureAction.entries.getOrNull(p.getInt("${k}_lp", def.longPressAction.ordinal))
                    ?: def.longPressAction,
                swipeAction = BarGestureAction.entries.getOrNull(p.getInt("${k}_sw", def.swipeAction.ordinal))
                    ?: def.swipeAction
            )
        }
    }

    fun saveRule(ctx: Context, kind: BarKind, rule: DynamicBarActivityRule) {
        val k = kind.name
        sp(ctx).edit()
            .putBoolean("${k}_vis", rule.visible)
            .putInt("${k}_pres", rule.presentation.ordinal)
            .putInt("${k}_tap", rule.tapAction.ordinal)
            .putInt("${k}_lp", rule.longPressAction.ordinal)
            .putInt("${k}_sw", rule.swipeAction.ordinal)
            .apply()
        _version.value++
    }

    fun resetAll(ctx: Context): Map<BarKind, DynamicBarActivityRule> {
        sp(ctx).edit().clear().apply()
        _version.value++
        return BarKind.entries.associateWith { defaultRule(it) }
    }
}
