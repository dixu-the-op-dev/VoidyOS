package com.xos20.launcher

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.perf.DisplayModeSpec
import com.xos20.launcher.perf.WallpaperBlurCache
import com.xos20.launcher.perf.XosRefreshRateEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RefreshRateAndPerfOptimizationTest {

    @Test
    fun defaultRefreshRateIs144HzAndMigratesOnce() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val sp = ctx.getSharedPreferences("test_refresh_rate_pref", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val cfg = Cfg(sp)
        assertEquals(XosRefreshRateEngine.DEFAULT_CHOICE, cfg.refreshRate.v)
        assertEquals(4, cfg.refreshRate.v)
        assertEquals("144 Hz", XosRefreshRateEngine.choiceLabel(cfg.refreshRate.v))

        // Simulate a legacy install stuck on 0 (Auto) before migration flag is set
        cfg.refreshRate.set(0)
        assertEquals(0, cfg.refreshRate.v)
        ensureVoidUiDefaultsAndMigrate(ctx, cfg)
        assertEquals(4, cfg.refreshRate.v)
        assertTrue(sp.getBoolean(XosRefreshRateEngine.MIGRATION_KEY, false))

        // After migration, user choice of 90 Hz (2) must be preserved
        cfg.refreshRate.set(2)
        ensureVoidUiDefaultsAndMigrate(ctx, cfg)
        assertEquals(2, cfg.refreshRate.v)
    }

    @Test
    fun selectBestDisplayModePicksHighestSupportedAtOrBelowTarget() {
        val panel144 = listOf(
            DisplayModeSpec(1, 1080, 2400, 60f),
            DisplayModeSpec(2, 1080, 2400, 90f),
            DisplayModeSpec(3, 1080, 2400, 120f),
            DisplayModeSpec(4, 1080, 2400, 144f)
        )
        assertEquals(4, XosRefreshRateEngine.selectBestDisplayMode(panel144, 4)?.modeId)
        assertEquals(3, XosRefreshRateEngine.selectBestDisplayMode(panel144, 3)?.modeId)
        assertEquals(2, XosRefreshRateEngine.selectBestDisplayMode(panel144, 2)?.modeId)
        assertEquals(1, XosRefreshRateEngine.selectBestDisplayMode(panel144, 1)?.modeId)
        assertEquals(4, XosRefreshRateEngine.selectBestDisplayMode(panel144, 0)?.modeId)

        val panel120 = panel144.dropLast(1)
        assertEquals(120f, XosRefreshRateEngine.selectBestDisplayMode(panel120, 4)?.refreshRate)

        val panel90 = panel144.take(2)
        assertEquals(90f, XosRefreshRateEngine.selectBestDisplayMode(panel90, 4)?.refreshRate)

        val panel60 = listOf(DisplayModeSpec(10, 720, 1600, 60f))
        assertEquals(60f, XosRefreshRateEngine.selectBestDisplayMode(panel60, 4)?.refreshRate)

        // When every supported mode is above the requested target, fall back to lowest available
        val panelHighOnly = listOf(
            DisplayModeSpec(20, 1080, 2400, 90f),
            DisplayModeSpec(21, 1080, 2400, 120f)
        )
        assertEquals(90f, XosRefreshRateEngine.selectBestDisplayMode(panelHighOnly, 1)?.refreshRate)

        // Tie-breaker picks larger resolution at same refresh rate
        val tied = listOf(
            DisplayModeSpec(30, 720, 1600, 120f),
            DisplayModeSpec(31, 1080, 2400, 120f)
        )
        assertEquals(31, XosRefreshRateEngine.selectBestDisplayMode(tied, 3)?.modeId)

        assertNull(XosRefreshRateEngine.selectBestDisplayMode(emptyList(), 4))
    }

    @Test
    fun wallpaperBlurCacheIsRamAdaptiveAndEvictsOnTrim() {
        assertTrue(
            WallpaperBlurCache.recommendedCapKbForRamGb(3.0f) <
                WallpaperBlurCache.recommendedCapKbForRamGb(8.0f)
        )
        assertEquals(6 * 1024, WallpaperBlurCache.recommendedCapKbForRamGb(3.0f))
        assertEquals(12 * 1024, WallpaperBlurCache.recommendedCapKbForRamGb(8.0f))

        WallpaperBlurCache.clear()
        val src = Bitmap.createBitmap(180, 320, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(64, 128, 96))
        }
        val blurred = WallpaperBlurCache.buildDownsampledBlur(src, maxSidePx = 120, radius = 8)
        assertNotNull(blurred)
        assertTrue(blurred!!.width <= 120 && blurred.height <= 120)

        WallpaperBlurCache.putForTest("test_key", blurred)
        assertSame(blurred, WallpaperBlurCache.peek("test_key"))

        WallpaperBlurCache.trimMemory(ComponentCallbacks2.TRIM_MEMORY_MODERATE)
        assertNull(WallpaperBlurCache.peek("test_key"))
        src.recycle()
    }

    @Test
    fun iconPipelineScalesCacheCeilingFor3GbRamAndTrimsSafely() {
        assertEquals(14 * 1024, XosIconPipeline.recommendedCacheKbForRamGb(2.9f))
        assertEquals(14 * 1024, XosIconPipeline.recommendedCacheKbForRamGb(3.5f))
        assertEquals(24 * 1024, XosIconPipeline.recommendedCacheKbForRamGb(6.0f))
        XosIconPipeline.trimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        assertEquals(0, XosIconPipeline.bitmapCache.size())
    }

    @Test
    fun originOs6TilesAndDualBlurWorkCorrectly() {
        assertEquals(12, DEFAULT_ORIGIN_CC_TILES.size)
        assertEquals(12, DEFAULT_ORIGIN_CC_TILES.map { it.id }.toSet().size)
        assertEquals(3, DEFAULT_ORIGIN_CC_TILES.chunked(4).size)
        assertTrue(DEFAULT_ORIGIN_CC_TILES.all { it.id.isNotBlank() && it.label.isNotBlank() })

        // Verify 3-pass soft (r=3) & frost (r=9) downsampled box blur succeed cleanly
        val src = Bitmap.createBitmap(90, 160, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(65, 96, 50))
        }
        val soft = WallpaperBlurCache.buildDownsampledBlur(src, maxSidePx = 160, radius = 3, passes = 3)
        val frost = WallpaperBlurCache.buildDownsampledBlur(src, maxSidePx = 160, radius = 9, passes = 3)
        assertNotNull(soft)
        assertNotNull(frost)
        assertEquals(90, soft!!.width)
        assertEquals(160, soft.height)
        assertEquals(90, frost!!.width)
        assertEquals(160, frost.height)
        src.recycle()
        soft.recycle()
        frost.recycle()
    }
}
