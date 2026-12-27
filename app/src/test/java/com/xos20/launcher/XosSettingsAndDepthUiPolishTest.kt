package com.xos20.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class XosSettingsAndDepthUiPolishTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun popupGlassPalette_enforcesBoostedBlurAndReadabilityScrimAcrossPresets() {
        val presets = listOf(
            LiquidGlassPresets.transparentAdaptive,
            LiquidGlassPresets.clearGlass,
            LiquidGlassPresets.frostedGlass,
            LiquidGlassPresets.darkGlass
        )

        for (preset in presets) {
            for (lightWall in listOf(false, true)) {
                val normal = computePopupGlassPalette(
                    config = preset,
                    isLightWallpaper = lightWall,
                    reduceTransparency = false,
                    increaseContrast = false
                )
                assertTrue("Boosted blur must be >= 32f", normal.boostedBlurDp >= 32f)
                assertTrue("Normal scrim alpha must stay >= 0.80f", normal.scrimAlpha >= 0.80f)
                assertEquals(preset.dark, normal.isDarkSheet)

                val highContrast = computePopupGlassPalette(
                    config = preset,
                    isLightWallpaper = lightWall,
                    reduceTransparency = false,
                    increaseContrast = true
                )
                assertTrue("High contrast scrim must be >= 0.90f", highContrast.scrimAlpha >= 0.90f)

                val reducedTransparency = computePopupGlassPalette(
                    config = preset,
                    isLightWallpaper = lightWall,
                    reduceTransparency = true,
                    increaseContrast = false
                )
                assertTrue("Reduce transparency scrim must be >= 0.98f", reducedTransparency.scrimAlpha >= 0.98f)
            }
        }
    }

    @Test
    fun computeDepthApplyPhases_followsFourPhaseChoreographyAndSettlesCleanly() {
        val start = computeDepthApplyPhases(0f, pinchDepth = 1f)
        assertTrue("Background starts slightly zoomed in (>1.01f)", start.bgScale > 1.01f)
        assertEquals(0f, start.sweepAlpha, 0.001f)
        assertEquals(0f, start.contourAlpha, 0.001f)
        assertEquals(1f, start.subjectScale, 0.001f)
        assertEquals(0f, start.particleVisibility, 0.001f)
        assertEquals(0f, start.pillAlpha, 0.001f)

        val phase2 = computeDepthApplyPhases(0.45f, pinchDepth = 1f)
        assertTrue("Phase 2 sweep must be visible", phase2.sweepAlpha > 0.50f)
        assertTrue("Phase 2 particles must be visible", phase2.particleVisibility > 0.50f)

        val phase3 = computeDepthApplyPhases(0.62f, pinchDepth = 1f)
        assertTrue("Phase 3 contour glow peaks cleanly", phase3.contourAlpha in 0.60f..0.86f)
        assertTrue("Phase 3 lifts subject foreground (>1.02f)", phase3.subjectScale > 1.02f)

        val end = computeDepthApplyPhases(1f, pinchDepth = 1f)
        assertEquals(1f, end.bgScale, 0.0001f)
        assertEquals(0f, end.bgDimAlpha, 0.0001f)
        assertEquals(0f, end.scanLineAlpha, 0.0001f)
        assertEquals(0f, end.sweepAlpha, 0.0001f)
        assertEquals(0f, end.contourAlpha, 0.0001f)
        assertEquals(1f, end.subjectScale, 0.0001f)
        assertEquals(0f, end.particleVisibility, 0.0001f)
        assertEquals(0f, end.pillAlpha, 0.0001f)
    }

    @Test
    fun depthApplyParticlePool_seedsContourBiasedParticlesAndHandlesNullMask() {
        val mw = 64
        val mh = 64
        val mask = FloatArray(mw * mh)
        for (y in 18..46) {
            for (x in 18..46) {
                mask[y * mw + x] = 1f
            }
        }

        val pool = DepthApplyParticlePool(48)
        assertEquals(48, pool.capacity)
        pool.seedFromMask(mask, mw, mh)

        var edgeBiasedCount = 0
        for (i in 0 until pool.capacity) {
            val x = pool.xNorm[i]
            val y = pool.yNorm[i]
            assertTrue("xNorm finite and bounded", x.isFinite() && x in 0.03f..0.97f)
            assertTrue("yNorm finite and bounded", y.isFinite() && y in 0.05f..0.95f)
            assertTrue("driftDp in 12..24dp", pool.driftDp[i] in 12f..24f)
            assertTrue("radiusDp in 1.5..3.5dp", pool.radiusDp[i] in 1.5f..3.5f)
            assertTrue("baseAlpha in 0.30..0.95", pool.baseAlpha[i] in 0.30f..0.95f)
            val gx = x * mw
            val gy = y * mh
            val onEdge = (kotlin.math.abs(gx - 18f) <= 2.5f || kotlin.math.abs(gx - 46f) <= 2.5f ||
                kotlin.math.abs(gy - 18f) <= 2.5f || kotlin.math.abs(gy - 46f) <= 2.5f)
            if (onEdge) edgeBiasedCount++
        }
        assertTrue("Majority of particles seed along subject contour ($edgeBiasedCount/48)", edgeBiasedCount >= 32)

        val fallbackPool = DepthApplyParticlePool(48)
        fallbackPool.seedFromMask(null, 0, 0)
        for (i in 0 until fallbackPool.capacity) {
            assertTrue(fallbackPool.xNorm[i] in 0.1f..0.9f)
            assertTrue(fallbackPool.yNorm[i] in 0.1f..0.9f)
            assertTrue(fallbackPool.driftDp[i] in 12f..24f)
        }
    }

    @Test
    fun clockFontsAndPreviewTime_preloadAllAndFormatCleanly() {
        assertEquals(19, XosClockFonts.all.size)

        val cal = Calendar.getInstance(Locale.US).apply {
            set(Calendar.HOUR_OF_DAY, 17)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 0)
        }
        assertEquals("17:05", formatClockPreviewTime(cal.timeInMillis, use24Hour = true))
        assertEquals("5:05", formatClockPreviewTime(cal.timeInMillis, use24Hour = false))

        runBlocking {
            XosClockFonts.preloadAll(context)
        }
        assertTrue("Font preload should mark ready after preloading", XosClockFonts.isPreloaded())
    }
}
