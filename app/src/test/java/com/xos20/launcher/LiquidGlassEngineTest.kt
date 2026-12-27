package com.xos20.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import com.xos20.launcher.liquidglass.StudioApplyScope
import com.xos20.launcher.liquidglass.computeSingleColorGlassVeil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiquidGlassEngineTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        LiquidGlassManager.resetAll(context = context)
        LiquidGlassManager.undoStack.clear()
    }

    @Test
    fun primaryStudioPresets_haveDistinctOpticalSignatures() {
        assertEquals(2, LiquidGlassPresets.studioCarousel9.size)
        val ios = LiquidGlassPresets.studioCarousel9[0].second
        val pixel = LiquidGlassPresets.studioCarousel9[1].second

        assertFalse(ios.dark)
        assertFalse(pixel.dark)

        // iOS uses crisper refraction/specular rim; Pixel Expressive uses heavier frost diffusion & lavender veil
        assertTrue(ios.blurDp < pixel.blurDp)
        assertTrue(ios.specAlpha > pixel.specAlpha)
        assertTrue(ios.chroma > pixel.chroma)
        assertTrue(ios.strengthDp > pixel.strengthDp)
        assertTrue(pixel.tint.alpha > ios.tint.alpha)
    }

    @Test
    fun carouselResolution_matchesSelectedPreset() {
        LiquidGlassPresets.studioCarousel9.forEachIndexed { idx, (_, cfg) ->
            assertEquals(idx, LiquidGlassPresets.resolveCarouselIndexForConfig(cfg))
        }
    }

    @Test
    fun applyStudioScopeEverything_propagatesAllStandardSlotsAndPersistsAcrossRestart() {
        val chosen = LiquidGlassPresets.studioCarousel9[1].second.copy(blurDp = 3.5f, strengthDp = 31f)
        val draft = GlassSlot.entries.associateWith { slot ->
            slot.defaultConfig(chosen)
        }

        val count = LiquidGlassManager.applyStudioScope(
            context = context,
            draftSlots = draft,
            selectedSlot = GlassSlot.Card,
            scope = StudioApplyScope.Everything,
            presetIndex = LiquidGlassPresets.resolveAllIndexForCarousel(1),
            perfProfile = 0
        )

        assertTrue(count > 10)
        assertEquals(3.5f, LiquidGlassManager.config(GlassSlot.Dock).blurDp, 0.01f)
        assertEquals(31f, LiquidGlassManager.config(GlassSlot.Pill).strengthDp, 0.01f)
        assertEquals(3.5f, LiquidGlassManager.config(GlassSlot.Widget).blurDp, 0.01f)

        // Simulate cold start re-reading from SharedPreferences
        LiquidGlassManager.init(context)
        assertEquals(3.5f, LiquidGlassManager.config(GlassSlot.Dock).blurDp, 0.01f)
        assertEquals(31f, LiquidGlassManager.config(GlassSlot.Pill).strengthDp, 0.01f)
        assertEquals(3.5f, LiquidGlassManager.config(GlassSlot.Widget).blurDp, 0.01f)
        assertEquals(0, LiquidGlassManager.activePerfProfile)
    }

    @Test
    fun computeSingleColorGlassVeil_liftsNonDarkGlassOnDarkWallpaperWithoutCharcoalMuddiness() {
        val (topLight, _) = computeSingleColorGlassVeil(
            luminance = 0.12f,
            uniformity = 0.30f,
            darkGlass = false,
            opacity = 1.0f
        )
        // Non-dark glass on dark backdrop adds crystalline white lift (never dark blue/charcoal)
        assertTrue(topLight.red > 0.9f && topLight.green > 0.9f && topLight.blue > 0.9f)
        assertTrue(topLight.alpha > 0.05f)

        val (topDark, _) = computeSingleColorGlassVeil(
            luminance = 0.12f,
            uniformity = 0.30f,
            darkGlass = true,
            opacity = 1.0f
        )
        assertTrue(topDark.red < 0.3f && topDark.blue < 0.35f)
    }
}
