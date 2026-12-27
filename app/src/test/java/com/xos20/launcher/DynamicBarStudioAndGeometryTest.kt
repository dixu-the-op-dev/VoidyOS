package com.xos20.launcher

import com.xos20.launcher.liquidglass.LiquidGlassPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM JUnit4 tests for Dynamic Bar Studio configuration, cutout geometry,
 * all 12 animation transition specs, reduced motion, and visibility suppression rules.
 */
class DynamicBarStudioAndGeometryTest {

    @Test
    fun horizontalAlignmentAndCutoutFollowing_clampWithinScreenBounds() {
        val placement = BarPlacement(yDp = 10f, xOffsetDp = 42f, followCutout = true)
        val width = 180f
        val screenW = 412f

        val leftOffset = computeDynamicBarHorizontalOffsetDp(
            screenWidthDp = screenW,
            placement = placement,
            style = DynamicBarStyleConfig(alignment = BarHorizontalAlign.LEFT),
            cutoutCenterOffsetDp = 8f,
            activeWidthDp = width
        )
        val rightOffset = computeDynamicBarHorizontalOffsetDp(
            screenWidthDp = screenW,
            placement = placement,
            style = DynamicBarStyleConfig(alignment = BarHorizontalAlign.RIGHT),
            cutoutCenterOffsetDp = 8f,
            activeWidthDp = width
        )
        val centerFollowOffset = computeDynamicBarHorizontalOffsetDp(
            screenWidthDp = screenW,
            placement = placement,
            style = DynamicBarStyleConfig(alignment = BarHorizontalAlign.CENTER),
            cutoutCenterOffsetDp = 8f,
            activeWidthDp = width
        )
        val centerManualOffset = computeDynamicBarHorizontalOffsetDp(
            screenWidthDp = screenW,
            placement = placement.copy(followCutout = false, xOffsetDp = 42f),
            style = DynamicBarStyleConfig(alignment = BarHorizontalAlign.CENTER),
            cutoutCenterOffsetDp = 8f,
            activeWidthDp = width
        )

        val expectedMax = (screenW - width) * 0.5f - 12f
        assertEquals(-expectedMax, leftOffset, 0.01f)
        assertEquals(expectedMax, rightOffset, 0.01f)
        assertEquals(8f, centerFollowOffset, 0.01f)
        assertEquals(42f, centerManualOffset, 0.01f)
    }

    @Test
    fun dynamicBarTransitions_coverAll12ChannelsAndRespectReducedMotion() {
        assertEquals(12, BarTransitionType.entries.size)

        val cfg = DynamicBarAnimationConfig()
        BarTransitionType.entries.forEach { type ->
            val spec = cfg.specFor(type)
            assertTrue(spec.enabled)
            val normalDuration = spec.effectiveDurationMs(baseMs = 300, reducedMotion = false)
            val reducedDuration = spec.effectiveDurationMs(baseMs = 300, reducedMotion = true)
            assertTrue("Expected positive normal duration for $type", normalDuration >= 70)
            assertEquals("Expected collapsed duration under reducedMotion for $type", 1, reducedDuration)
        }
    }

    @Test
    fun dynamicBarMaterialModes_produceDistinctOpticalConfigs() {
        val studioBase = LiquidGlassPresets.studioCarousel9[0].second
        val solid = DynamicBarStyleConfig(materialMode = BarMaterialMode.SOLID_BLACK)
            .toLiquidGlassConfig(studioBase, 24f)
        val frosted = DynamicBarStyleConfig(materialMode = BarMaterialMode.IOS_FROSTED, blurDp = 18f)
            .toLiquidGlassConfig(studioBase, 24f)
        val glossy = DynamicBarStyleConfig(materialMode = BarMaterialMode.IOS_GLOSSY, blurDp = 18f)
            .toLiquidGlassConfig(studioBase, 24f)
        val clear = DynamicBarStyleConfig(materialMode = BarMaterialMode.CRYSTAL_CLEAR, blurDp = 18f)
            .toLiquidGlassConfig(studioBase, 24f)
        val softFrost = DynamicBarStyleConfig(materialMode = BarMaterialMode.SOFT_FROST, blurDp = 20f)
            .toLiquidGlassConfig(studioBase, 24f)

        assertTrue(solid.dark)
        assertEquals(0f, solid.blurDp, 0.01f)
        assertFalse(frosted.dark)
        assertFalse(glossy.dark)
        assertFalse(clear.dark)

        assertTrue(clear.blurDp < glossy.blurDp)
        assertTrue(glossy.blurDp < frosted.blurDp)
        assertTrue(frosted.blurDp <= softFrost.blurDp)
        assertTrue(clear.strengthDp > softFrost.strengthDp)
        assertTrue(glossy.specAlpha >= frosted.specAlpha)
    }

    @Test
    fun visibilityRules_keepBarVisibleInStudioAndHideInDrawerEditAndDialogs() {
        // Always visible inside Dynamic Bar Studio even if not on Home Screen
        assertTrue(
            isLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = false,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = true,
                hasMenuOrDialogOrOverlay = true,
                isImeVisible = true,
                isBarStudioOpen = true
            )
        )
        // Still hidden on Lock Screen
        assertFalse(
            isLauncherDynamicBarAllowed(
                isDeviceLocked = true,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = false,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false,
                isBarStudioOpen = true
            )
        )
        // Hidden in App Drawer & Home Edit Mode outside Studio
        assertFalse(
            isLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = true,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false,
                isBarStudioOpen = false
            )
        )
        assertFalse(
            isLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = true,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false,
                isBarStudioOpen = false
            )
        )
    }
}
