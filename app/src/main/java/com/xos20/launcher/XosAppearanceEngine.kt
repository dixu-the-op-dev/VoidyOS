package com.xos20.launcher

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized XOS 2.0 Appearance Engine.
 * Manages Liquid Glass presets, custom glass parameters, and adaptive performance options.
 */
enum class GlassPreset(val id: Int, val label: String, val subtitle: String) {
    LIQUID_GLASS(0, "Liquid Glass", "Refractive AGSL lens, fluid caustics & specular rim"),
    FROSTED_GLASS(1, "Frosted Glass", "Diffused matte blur & soft transluscent depth"),
    SOFT_GLASS(2, "Soft Glass", "Subtle translucency & lightweight blur"),
    GLOSSY_GLASS(3, "Glossy Glass", "High specular reflections & polished crystal look"),
    MINIMAL_SOLID(4, "Minimal / Solid", "Opaque sleek dark theme with zero GPU overhead")
}

class XosAppearanceEngine(
    private val sp: SharedPreferences,
    private val glassSp: SharedPreferences? = null
) {

    var preset by mutableIntStateOf(sp.getInt("app_preset", GlassPreset.LIQUID_GLASS.id))
        private set

    var blurIntensity by mutableFloatStateOf(sp.getFloat("app_blur_intensity", 16f))
        private set

    var transparency by mutableFloatStateOf(sp.getFloat("app_transparency", 0.22f))
        private set

    var highlightIntensity by mutableFloatStateOf(sp.getFloat("app_highlight", 0.74f))
        private set

    var cornerRadiusDp by mutableFloatStateOf(sp.getFloat("app_corner_radius", 26f))
        private set

    var shadowDepthDp by mutableFloatStateOf(sp.getFloat("app_shadow_depth", 8f))
        private set

    var reflectionIntensity by mutableFloatStateOf(sp.getFloat("app_reflection", 0.30f))
        private set

    var animationSpeedMultiplier by mutableFloatStateOf(sp.getFloat("app_anim_speed", 1.0f))
        private set

    var surfaceBrightness by mutableFloatStateOf(sp.getFloat("app_surface_bright", 1.0f))
        private set

    var adaptivePerformance by mutableStateOf(sp.getBoolean("app_adaptive_perf", true))
        private set

    var tintColorArgb by mutableIntStateOf(sp.getInt("app_tint_argb", 0x38FFFFFF.toInt()))
        private set

    fun setPreset(p: GlassPreset) {
        preset = p.id
        sp.edit().putInt("app_preset", p.id).apply()
        when (p) {
            GlassPreset.LIQUID_GLASS -> {
                updateBlurIntensity(16f, sync = false)
                updateTransparency(0.22f, sync = false)
                updateHighlightIntensity(0.74f, sync = false)
                updateReflectionIntensity(0.30f, sync = false)
                updateShadowDepth(8f, sync = false)
                updateTintColor(0x38FFFFFF, sync = false)
            }
            GlassPreset.FROSTED_GLASS -> {
                updateBlurIntensity(18f, sync = false)
                updateTransparency(0.14f, sync = false)
                updateHighlightIntensity(0.50f, sync = false)
                updateReflectionIntensity(0.22f, sync = false)
                updateShadowDepth(10f, sync = false)
                updateTintColor(0x24FFFFFF, sync = false)
            }
            GlassPreset.SOFT_GLASS -> {
                updateBlurIntensity(4f, sync = false)
                updateTransparency(0.05f, sync = false)
                updateHighlightIntensity(0.68f, sync = false)
                updateReflectionIntensity(0.32f, sync = false)
                updateShadowDepth(8f, sync = false)
                updateTintColor(0x0DFFFFFF, sync = false)
            }
            GlassPreset.GLOSSY_GLASS -> {
                updateBlurIntensity(5f, sync = false)
                updateTransparency(0.05f, sync = false)
                updateHighlightIntensity(0.75f, sync = false)
                updateReflectionIntensity(0.40f, sync = false)
                updateShadowDepth(10f, sync = false)
                updateTintColor(0x0DFFFFFF, sync = false)
            }
            GlassPreset.MINIMAL_SOLID -> {
                updateBlurIntensity(12f, sync = false)
                updateTransparency(0.21f, sync = false)
                updateHighlightIntensity(0.55f, sync = false)
                updateReflectionIntensity(0.28f, sync = false)
                updateShadowDepth(12f, sync = false)
                updateTintColor(0x35161C26, sync = false)
            }
        }
        syncToLiquidGlassManager()
    }

    fun syncToLiquidGlassManager() {
        val (studioIdx, base) = when (preset) {
            GlassPreset.LIQUID_GLASS.id -> 0 to com.xos20.launcher.liquidglass.LiquidGlassPresets.iosOriginal
            GlassPreset.FROSTED_GLASS.id -> 1 to com.xos20.launcher.liquidglass.LiquidGlassPresets.pixelExpressive
            GlassPreset.SOFT_GLASS.id -> 0 to com.xos20.launcher.liquidglass.LiquidGlassPresets.clearGlass
            GlassPreset.GLOSSY_GLASS.id -> 0 to com.xos20.launcher.liquidglass.LiquidGlassPresets.highLens
            GlassPreset.MINIMAL_SOLID.id -> 0 to com.xos20.launcher.liquidglass.LiquidGlassPresets.darkGlass
            else -> 0 to com.xos20.launcher.liquidglass.LiquidGlassPresets.iosOriginal
        }
        val targetTint = if (preset == GlassPreset.MINIMAL_SOLID.id) {
            base.tint.copy(alpha = transparency.coerceIn(0.15f, 0.85f))
        } else {
            Color(tintColorArgb).copy(alpha = transparency.coerceIn(0.03f, 0.45f))
        }
        com.xos20.launcher.liquidglass.LiquidGlassManager.updateConfig(
            config = base.copy(
                blurDp = blurIntensity,
                rimAlpha = highlightIntensity,
                specAlpha = reflectionIntensity,
                shadowDp = shadowDepthDp,
                brightness = surfaceBrightness,
                cornerRadiusDp = cornerRadiusDp,
                tint = targetTint,
                dark = (preset == GlassPreset.MINIMAL_SOLID.id)
            ),
            presetIndex = studioIdx,
            sp = glassSp,
            syncAllStandardSlots = true,
            forceSyncSlots = true
        )
    }

    fun updateBlurIntensity(v: Float, sync: Boolean = true) {
        val clamped = v.coerceIn(0f, 32f)
        blurIntensity = clamped
        sp.edit().putFloat("app_blur_intensity", clamped).apply()
        if (sync) syncToLiquidGlassManager()
    }

    fun updateTransparency(v: Float, sync: Boolean = true) {
        val clamped = v.coerceIn(0.05f, 0.95f)
        transparency = clamped
        sp.edit().putFloat("app_transparency", clamped).apply()
        if (sync) syncToLiquidGlassManager()
    }

    fun updateHighlightIntensity(v: Float, sync: Boolean = true) {
        val clamped = v.coerceIn(0f, 1f)
        highlightIntensity = clamped
        sp.edit().putFloat("app_highlight", clamped).apply()
        if (sync) syncToLiquidGlassManager()
    }

    fun updateCornerRadius(v: Float) {
        val clamped = v.coerceIn(8f, 36f)
        cornerRadiusDp = clamped
        sp.edit().putFloat("app_corner_radius", clamped).apply()
    }

    fun updateShadowDepth(v: Float, sync: Boolean = true) {
        val clamped = v.coerceIn(0f, 26f)
        shadowDepthDp = clamped
        sp.edit().putFloat("app_shadow_depth", clamped).apply()
        if (sync) syncToLiquidGlassManager()
    }

    fun updateReflectionIntensity(v: Float, sync: Boolean = true) {
        val clamped = v.coerceIn(0f, 1f)
        reflectionIntensity = clamped
        sp.edit().putFloat("app_reflection", clamped).apply()
        if (sync) syncToLiquidGlassManager()
    }

    fun updateAnimationSpeed(v: Float) {
        val clamped = v.coerceIn(0.5f, 2.0f)
        animationSpeedMultiplier = clamped
        sp.edit().putFloat("app_anim_speed", clamped).apply()
    }

    fun updateSurfaceBrightness(v: Float, sync: Boolean = true) {
        val clamped = v.coerceIn(0.6f, 1.4f)
        surfaceBrightness = clamped
        sp.edit().putFloat("app_surface_bright", clamped).apply()
        if (sync) syncToLiquidGlassManager()
    }

    fun updateAdaptivePerformance(enabled: Boolean) {
        adaptivePerformance = enabled
        sp.edit().putBoolean("app_adaptive_perf", enabled).apply()
    }

    fun updateTintColor(argb: Int, sync: Boolean = true) {
        tintColorArgb = argb
        sp.edit().putInt("app_tint_argb", argb).apply()
        if (sync) syncToLiquidGlassManager()
    }

    /**
     * Resolves the active GlassSpec based on user settings and hardware adaptation.
     */
    fun currentGlassSpec(isCard: Boolean = false): GlassSpec {
        val effectiveBlur = if (adaptivePerformance && preset == GlassPreset.LIQUID_GLASS.id) {
            blurIntensity.coerceAtMost(16f)
        } else {
            blurIntensity
        }

        val baseTint = Color(tintColorArgb).copy(alpha = transparency * surfaceBrightness)

        return GlassSpec(
            blurDp = effectiveBlur,
            bevelDp = (20f * highlightIntensity).coerceIn(4f, 32f),
            strengthDp = (32f * highlightIntensity).coerceIn(6f, 48f),
            chroma = if (preset == GlassPreset.LIQUID_GLASS.id) 0.16f * reflectionIntensity else 0f,
            saturation = 1.15f + 0.25f * surfaceBrightness,
            tint = baseTint,
            rimAlpha = highlightIntensity.coerceIn(0.1f, 0.95f),
            rimDp = (1.2f * highlightIntensity).coerceIn(0.6f, 2.0f),
            specAlpha = (0.45f * highlightIntensity).coerceIn(0.1f, 0.9f),
            innerShadow = 0.08f * shadowDepthDp / 14f,
            shadowDp = shadowDepthDp,
            shadowAlpha = (0.24f * shadowDepthDp / 14f).coerceIn(0.05f, 0.6f),
            fluid = if (preset == GlassPreset.LIQUID_GLASS.id) 0.05f * reflectionIntensity else 0f
        )
    }
}
