package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class XosDepthFeatureTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "depth_cache").deleteRecursively()
        File(context.filesDir, "wall_home.png").delete()
        File(context.filesDir, "wall_lock.png").delete()
        XosDepthPipeline.clearCacheForTarget(context, "test")
        XosDepthPipeline.clearCacheForTarget(context, "lock")
        XosDepthPipeline.clearCacheForTarget(context, "home")
    }

    private fun maskCoverageInRect(
        alphaMask: FloatArray,
        w: Int,
        h: Int,
        x0Frac: Float,
        y0Frac: Float,
        x1Frac: Float,
        y1Frac: Float,
        thresh: Float = 0.45f
    ): Float {
        val x0 = (x0Frac * w).toInt().coerceIn(0, w - 1)
        val x1 = (x1Frac * w).toInt().coerceIn(x0 + 1, w)
        val y0 = (y0Frac * h).toInt().coerceIn(0, h - 1)
        val y1 = (y1Frac * h).toInt().coerceIn(y0 + 1, h)
        var fg = 0
        var total = 0
        for (y in y0 until y1) {
            val row = y * w
            for (x in x0 until x1) {
                total++
                if (alphaMask[row + x] >= thresh) fg++
            }
        }
        return if (total > 0) fg.toFloat() / total else 0f
    }

    @Test
    fun defaultWallpaper_loadsBugattiBolideWhenCustomFilesAbsent() {
        val home = WallpaperStore.loadHome(context, 540, 1200)
        val lock = WallpaperStore.loadLock(context, 540, 1200)
        assertNotNull(home)
        assertNotNull(lock)
        assertEquals(540, home.width)
        assertEquals(1200, home.height)
        assertEquals(540, lock.width)
        assertEquals(1200, lock.height)
        // Top sky corner of Bolide wallpaper should be dark stormy sky (luminance < 70)
        val topPix = lock.getPixel(270, 60)
        val lum = (Color.red(topPix) + Color.green(topPix) + Color.blue(topPix)) / 3
        assertTrue("Expected dark storm sky at top of default Bolide wallpaper, got lum=$lum", lum < 75)
    }

    @Test
    fun bugattiBolideDefault_segmentationAndAutoFrameCompositionWorkEndToEnd() = runBlocking {
        val bolide = BitmapFactory.decodeResource(context.resources, com.example.R.drawable.wp_bugatti_bolide_default)
        assertNotNull(bolide)

        val analysis = IntelligentSegmentation.analyzeWallpaper(context, bolide)
        assertTrue(analysis.maskWidth >= 200)
        assertTrue(analysis.maskHeight >= 300)

        // Core car body region sits around x=[0.18..0.85], y=[0.52..0.67]
        val carCoreCov = maskCoverageInRect(
            analysis.baseAiAlphaMask,
            analysis.maskWidth,
            analysis.maskHeight,
            0.22f, 0.53f, 0.82f, 0.66f
        )
        // Top storm sky region y=[0.02..0.18] should be clean background
        val topSkyCov = maskCoverageInRect(
            analysis.baseAiAlphaMask,
            analysis.maskWidth,
            analysis.maskHeight,
            0.05f, 0.02f, 0.95f, 0.18f
        )
        // Lower wet asphalt puddles y=[0.84..0.98] should not overwhelm foreground mask
        val bottomWetCov = maskCoverageInRect(
            analysis.baseAiAlphaMask,
            analysis.maskWidth,
            analysis.maskHeight,
            0.05f, 0.84f, 0.95f, 0.98f
        )

        assertTrue("Expected car core coverage > 0.40, got $carCoreCov", carCoreCov > 0.40f)
        assertTrue("Expected top sky false positive < 0.08, got $topSkyCov", topSkyCov < 0.08f)
        assertTrue("Expected wet asphalt reflection < 0.30, got $bottomWetCov", bottomWetCov < 0.30f)

        // Check Composition Analyzer: default top clock should detect NO_NATURAL_OVERLAP because car sits in lower half
        val initialReport = XosDepthComposition.analyzeComposition(
            alphaMask = analysis.baseAiAlphaMask,
            maskW = analysis.maskWidth,
            maskH = analysis.maskHeight,
            srcW = bolide.width,
            srcH = bolide.height,
            clockStyle = 3,
            clockScale = 1.0f,
            clockOffsetX = 0f,
            clockOffsetY = 0f,
            cropScale = 1.0f,
            cropOffsetX = 0f,
            cropOffsetY = 0f
        )
        assertTrue(initialReport.hasSubject)
        assertEquals(CompositionSuitability.NO_NATURAL_OVERLAP, initialReport.suitability)
        assertNotNull(initialReport.recommendedClockOffsetY)

        // Applying Auto-Frame suggestion must yield OPTIMAL_OVERLAP cleanly
        val autoReport = XosDepthComposition.analyzeComposition(
            alphaMask = analysis.baseAiAlphaMask,
            maskW = analysis.maskWidth,
            maskH = analysis.maskHeight,
            srcW = bolide.width,
            srcH = bolide.height,
            clockStyle = 3,
            clockScale = initialReport.recommendedClockScale ?: 1.0f,
            clockOffsetX = 0f,
            clockOffsetY = initialReport.recommendedClockOffsetY ?: 0f,
            cropScale = initialReport.recommendedCropScale ?: 1.0f,
            cropOffsetX = 0f,
            cropOffsetY = initialReport.recommendedCropOffsetY ?: 0f
        )
        assertEquals(
            "Expected OPTIMAL_OVERLAP after Auto-Frame, got ${autoReport.suitability} (overlap=${autoReport.clockOverlapFraction})",
            CompositionSuitability.OPTIMAL_OVERLAP,
            autoReport.suitability
        )
        assertTrue(autoReport.upperHalfClockClearFraction >= 0.25f)
    }

    private class PixelCanvas(val w: Int, val h: Int) {
        val pixels = IntArray(w * h)

        fun fillAll(color: Int) {
            pixels.fill(color)
        }

        fun fillRect(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
            val l = x0.coerceIn(0, w)
            val t = y0.coerceIn(0, h)
            val r = x1.coerceIn(l, w)
            val b = y1.coerceIn(t, h)
            for (y in t until b) {
                val off = y * w
                for (x in l until r) {
                    pixels[off + x] = color
                }
            }
        }

        fun fillCircle(cx: Float, cy: Float, radius: Float, color: Int) {
            val r2 = radius * radius
            val l = (cx - radius).toInt().coerceIn(0, w - 1)
            val r = (cx + radius).toInt().coerceIn(0, w - 1)
            val t = (cy - radius).toInt().coerceIn(0, h - 1)
            val b = (cy + radius).toInt().coerceIn(0, h - 1)
            for (y in t..b) {
                val dy = y - cy
                val off = y * w
                for (x in l..r) {
                    val dx = x - cx
                    if (dx * dx + dy * dy <= r2) pixels[off + x] = color
                }
            }
        }

        fun blendRect(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
            val a = ((color ushr 24) and 0xFF) / 255f
            val sr = Color.red(color); val sg = Color.green(color); val sb = Color.blue(color)
            val l = x0.coerceIn(0, w); val t = y0.coerceIn(0, h)
            val r = x1.coerceIn(l, w); val b = y1.coerceIn(t, h)
            for (y in t until b) {
                val off = y * w
                for (x in l until r) {
                    val dst = pixels[off + x]
                    val dr = (Color.red(dst) * (1f - a) + sr * a).toInt().coerceIn(0, 255)
                    val dg = (Color.green(dst) * (1f - a) + sg * a).toInt().coerceIn(0, 255)
                    val db = (Color.blue(dst) * (1f - a) + sb * a).toInt().coerceIn(0, 255)
                    pixels[off + x] = Color.rgb(dr, dg, db)
                }
            }
        }

        fun toBitmap(): Bitmap {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.setPixels(pixels, 0, w, 0, 0, w, h)
            return bmp
        }
    }

    @Test
    fun segmentation_sportsCarWithWetReflectionAndSpoilerPreserved() = runBlocking {
        val w = 360
        val h = 640
        val c = PixelCanvas(w, h).apply {
            fillAll(Color.rgb(18, 22, 28))
            fillRect(0, (h * 0.72f).toInt(), w, h, Color.rgb(34, 42, 52))
            // Vivid silver-red car with raised rear spoiler & wheels in center
            fillRect(56, 320, 304, 430, Color.rgb(215, 220, 228))
            fillRect(108, 274, 248, 340, Color.rgb(215, 220, 228))
            // Rear spoiler wing
            fillRect(60, 286, 114, 298, Color.rgb(220, 45, 55))
            fillRect(78, 296, 90, 324, Color.rgb(200, 40, 50))
            // Subtle wet reflection below car at bottom edge (should NOT become opaque foreground)
            blendRect(85, 520, 275, 620, Color.argb(65, 160, 175, 190))
        }
        val bmp = c.toBitmap()

        val res = IntelligentSegmentation.analyzeWallpaper(context, bmp)
        val carCov = maskCoverageInRect(res.baseAiAlphaMask, res.maskWidth, res.maskHeight, 0.25f, 0.50f, 0.78f, 0.65f)
        val skyCov = maskCoverageInRect(res.baseAiAlphaMask, res.maskWidth, res.maskHeight, 0.05f, 0.03f, 0.95f, 0.28f)
        val reflCov = maskCoverageInRect(res.baseAiAlphaMask, res.maskWidth, res.maskHeight, 0.25f, 0.85f, 0.75f, 0.98f)

        assertTrue("Car body coverage expected > 0.60, got $carCov", carCov > 0.60f)
        assertTrue("Upper wall should remain background (< 0.05), got $skyCov", skyCov < 0.05f)
        assertTrue("Bottom wet reflection should be damped (< 0.40), got $reflCov", reflCov < 0.40f)
    }

    @Test
    fun segmentation_portraitAnimeAnimalBuildingAndDarkOnDark() = runBlocking {
        // 1. Portrait / Anime character over lush forest bokeh
        val portrait = PixelCanvas(320, 560).apply {
            fillAll(Color.rgb(16, 130, 108))
            fillCircle(160f, 185f, 48f, Color.rgb(95, 24, 34))
            fillCircle(160f, 192f, 36f, Color.rgb(245, 206, 182))
            fillRect(94, 232, 226, 480, Color.rgb(30, 38, 46))
        }.toBitmap()
        val resPortrait = IntelligentSegmentation.analyzeWallpaper(context, portrait)
        assertTrue(
            maskCoverageInRect(resPortrait.baseAiAlphaMask, resPortrait.maskWidth, resPortrait.maskHeight, 0.36f, 0.30f, 0.64f, 0.76f) > 0.65f
        )
        assertTrue(
            maskCoverageInRect(resPortrait.baseAiAlphaMask, resPortrait.maskWidth, resPortrait.maskHeight, 0.02f, 0.02f, 0.98f, 0.16f) < 0.05f
        )

        // 2. Animal with ears/fur over meadow
        val animal = PixelCanvas(320, 560).apply {
            fillAll(Color.rgb(65, 145, 70))
            fillCircle(160f, 250f, 52f, Color.rgb(230, 130, 45))
            fillRect(108, 290, 212, 465, Color.rgb(230, 130, 45))
            // Pointed fox/cat ears
            fillRect(118, 175, 138, 225, Color.rgb(230, 130, 45))
            fillRect(182, 175, 202, 225, Color.rgb(230, 130, 45))
        }.toBitmap()
        val resAnimal = IntelligentSegmentation.analyzeWallpaper(context, animal)
        assertTrue(
            maskCoverageInRect(resAnimal.baseAiAlphaMask, resAnimal.maskWidth, resAnimal.maskHeight, 0.40f, 0.40f, 0.60f, 0.75f) > 0.65f
        )

        // 3. Architectural skyscraper tower against gradient sky
        val building = PixelCanvas(320, 560).apply {
            fillAll(Color.rgb(180, 212, 242))
            fillRect(104, 150, 216, 540, Color.rgb(38, 48, 66))
            fillRect(156, 95, 164, 155, Color.rgb(38, 48, 66))
        }.toBitmap()
        val resBldg = IntelligentSegmentation.analyzeWallpaper(context, building)
        assertTrue(
            maskCoverageInRect(resBldg.baseAiAlphaMask, resBldg.maskWidth, resBldg.maskHeight, 0.36f, 0.30f, 0.64f, 0.90f) > 0.65f
        )

        // 4. Dark-on-Dark subject separation using high-frequency structural texture contrast
        val darkOnDark = PixelCanvas(320, 560).apply {
            fillAll(Color.rgb(14, 15, 19))
            fillRect(80, 190, 240, 430, Color.rgb(30, 33, 40))
            for (y in 210..410 step 18) {
                fillRect(92, y, 228, y + 5, Color.rgb(75, 86, 102))
            }
        }.toBitmap()
        val resDark = IntelligentSegmentation.analyzeWallpaper(context, darkOnDark)
        val darkCenter = maskCoverageInRect(resDark.baseAiAlphaMask, resDark.maskWidth, resDark.maskHeight, 0.30f, 0.40f, 0.70f, 0.72f)
        val darkBorder = maskCoverageInRect(resDark.baseAiAlphaMask, resDark.maskWidth, resDark.maskHeight, 0.02f, 0.02f, 0.98f, 0.16f)
        assertTrue("Dark-on-dark textured subject core expected > 0.45, got $darkCenter", darkCenter > 0.45f)
        assertTrue("Dark-on-dark top edge expected < 0.08, got $darkBorder", darkBorder < 0.08f)
    }

    @Test
    fun segmentation_multiSubjectExtractsDistinctSubjects() = runBlocking {
        val w = 400
        val h = 400
        val bmp = PixelCanvas(w, h).apply {
            fillAll(Color.rgb(22, 34, 58))
            fillRect(45, 120, 145, 290, Color.rgb(240, 95, 75))
            fillRect(255, 120, 355, 290, Color.rgb(245, 205, 65))
        }.toBitmap()

        val res = IntelligentSegmentation.analyzeWallpaper(context, bmp)
        assertTrue("Expected at least 2 detected subjects, got ${res.subjects.size}", res.subjects.size >= 2)
    }

    @Test
    fun backgroundReconstructionAndForegroundDecontamination_preventParallaxGhosting() {
        val w = 120
        val h = 120
        val src = PixelCanvas(w, h).apply {
            fillAll(Color.rgb(20, 40, 210))
            fillRect(36, 36, 84, 84, Color.rgb(240, 30, 30))
        }.toBitmap()

        val mask = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (x in 36 until 84 && y in 36 until 84) 1f else 0f
        }

        val pair = IntelligentSegmentation.buildLayerPair(
            source = src,
            alphaMask = mask,
            maskW = w,
            maskH = h,
            edgeRefinement = 0.55f,
            inpaintBackground = true
        )

        // Corner of Layer B cutout must be fully transparent
        assertEquals(0, (pair.foregroundCutout.getPixel(5, 5) ushr 24) and 0xFF)
        // Center of Layer B cutout must be opaque
        assertTrue(((pair.foregroundCutout.getPixel(60, 60) ushr 24) and 0xFF) > 220)

        // Layer A perimeter where subject edge used to be (e.g., x=42, y=60) must be filled with blue background, NOT red!
        val bgEdgePixel = pair.reconstructedBackground.getPixel(42, 60)
        val r = Color.red(bgEdgePixel)
        val b = Color.blue(bgEdgePixel)
        assertTrue("Expected Layer A perimeter to be inpainted blue (b=$b > r=$r)", b > r + 40)
    }

    @Test
    fun depthComposition_coordinateInverseMappingRoundTripsUnderCropAndPan() {
        val viewW = 1080f
        val viewH = 2400f
        val bmpW = 1920
        val bmpH = 1080
        val cropScale = 1.42f
        val cropOx = -64f
        val cropOy = 48f

        val samples = listOf(0.25f to 0.30f, 0.50f to 0.50f, 0.72f to 0.68f, 0.35f to 0.80f)
        samples.forEach { (nx, ny) ->
            val (vnx, vny) = XosDepthComposition.bitmapNormToViewNorm(
                nx, ny, viewW, viewH, bmpW, bmpH, cropScale, cropOx, cropOy
            )
            val roundTrip = XosDepthComposition.viewPointToBitmapNorm(
                vnx * viewW, vny * viewH, viewW, viewH, bmpW, bmpH, cropScale, cropOx, cropOy
            )
            assertNotNull(roundTrip)
            assertTrue(abs(roundTrip!!.first - nx) < 0.004f)
            assertTrue(abs(roundTrip.second - ny) < 0.004f)
        }
    }

    @Test
    fun maskBrushEditSession_supportsAddEraseUndoRedoAndReset() {
        val w = 40
        val h = 40
        val base = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (x in 15..25 && y in 15..25) 1f else 0f
        }
        val session = MaskBrushEditSession(w, h, base, base)
        assertFalse(session.hasChangesFromAi)
        assertFalse(session.canUndo)

        // Stroke 1: Paint Add at top-left corner (0.1, 0.1)
        session.beginStroke()
        session.paintSegment(0.10f, 0.10f, 0.15f, 0.10f, radiusNorm = 0.08f, addSubject = true)
        assertTrue(session.hasChangesFromAi)
        assertTrue(session.canUndo)
        assertTrue(session.snapshotFloatMask()[4 * w + 4] > 0.7f)

        // Stroke 2: Paint Erase in middle (0.5, 0.5)
        session.beginStroke()
        session.paintPoint(0.5f, 0.5f, radiusNorm = 0.08f, addSubject = false)
        assertTrue(session.snapshotFloatMask()[20 * w + 20] < 0.2f)

        // Undo restores center opacity while keeping corner stroke
        assertTrue(session.undo())
        assertTrue(session.canRedo)
        assertTrue(session.snapshotFloatMask()[20 * w + 20] > 0.8f)

        // Redo reapplies erase
        assertTrue(session.redo())
        assertTrue(session.snapshotFloatMask()[20 * w + 20] < 0.2f)

        // Reset to AI mask restores original mask cleanly
        assertTrue(session.resetToAiMask())
        assertFalse(session.hasChangesFromAi)
    }

    @Test
    fun depthPipeline_diskAndMemoryCachingAndLockCustomConfigPersistence() = runBlocking {
        val bmp = PixelCanvas(240, 420).apply {
            fillAll(Color.rgb(24, 32, 48))
            fillCircle(120f, 220f, 64f, Color.rgb(235, 195, 50))
        }.toBitmap()

        val bundle1 = XosDepthPipeline.getOrComputeBundle(context, bmp, "test_wall", edgeRefinement = 0.6f)
        assertTrue(bundle1.analysis.subjects.isNotEmpty())
        assertFalse(bundle1.hasManualEdits)

        // Check disk persistence exists under depth_cache/
        val cacheRoot = File(context.filesDir, "depth_cache")
        assertTrue(cacheRoot.exists() && (cacheRoot.listFiles()?.isNotEmpty() == true))

        // Rebuild layers from modified mask without losing baseAiAlphaMask
        val modifiedMask = bundle1.editedAlphaMask.copyOf()
        modifiedMask[0] = 1f
        val rebuilt = XosDepthPipeline.rebuildLayersFromMask(
            ctx = context,
            source = bmp,
            bundle = bundle1,
            newAlphaMask = modifiedMask,
            selectedSubjectIds = setOf(bundle1.analysis.subjects.first().id),
            edgeRefinement = 0.75f,
            hasManualEdits = true
        )
        assertTrue(rebuilt.hasManualEdits)
        assertEquals(0.75f, rebuilt.edgeRefinement, 0.01f)
        assertEquals(bundle1.analysis.baseAiAlphaMask.size, rebuilt.analysis.baseAiAlphaMask.size)

        // Verify LockCustomConfig persistence of all new depth parameters
        val sp = context.getSharedPreferences("test_lock_depth_prefs", Context.MODE_PRIVATE)
        sp.edit().clear().commit()
        val cfg = LockCustomConfig(sp)
        val snap = cfg.snapshot().copy(
            depthEdgeRefinement = 0.82f,
            depthOverlapAmount = 0.64f,
            depthSubjectVisibility = 0.88f,
            depthIntensity = 1.35f,
            depthSelectedSubjectIds = "1,2",
            clockBehindSubject = true
        )
        cfg.applySnapshot(snap)

        val reloaded = LockCustomConfig(sp)
        assertEquals(0.82f, reloaded.depthEdgeRefinement, 0.01f)
        assertEquals(0.64f, reloaded.depthOverlapAmount, 0.01f)
        assertEquals(0.88f, reloaded.depthSubjectVisibility, 0.01f)
        assertEquals(1.35f, reloaded.depthIntensity, 0.01f)
        assertEquals("1,2", reloaded.depthSelectedSubjectIds)
        assertTrue(reloaded.clockBehindSubject)
    }

    @Test
    fun oversizedClock_defaultsBoundsAndIndependentPersistence() {
        // 1. Fresh LockCustomConfig uses iOS 26 Oversized Liquid Glass defaults
        val lockSp = context.getSharedPreferences("test_oversized_lock_prefs", Context.MODE_PRIVATE)
        lockSp.edit().clear().commit()
        val lockCfg = LockCustomConfig(lockSp)
        assertEquals(6, lockCfg.clockStyle)
        assertEquals(14, lockCfg.clockFontIndex)
        assertEquals("Liquid Glass", XosClockOptions.appearanceNames.getOrNull(7))
        assertEquals(7, lockCfg.clockAppearance)
        assertEquals(1.48f, lockCfg.clockVerticalStretch, 0.01f)
        assertEquals(350, lockCfg.clockWeight)
        assertEquals(0.92f, lockCfg.clockOpacity, 0.01f)
        assertEquals(1, lockCfg.clockAlignment)

        // Schema v2 -> v3 upgrades untouched default Oversized Frosted (1) -> Liquid Glass (7),
        // while preserving user-customized Frosted/other layouts
        val v2DefaultSp = context.getSharedPreferences("test_v2_default_lock_prefs", Context.MODE_PRIVATE)
        v2DefaultSp.edit().clear()
            .putInt("lock_clock_schema_v", 2)
            .putInt("lock_clock_style", 6)
            .putInt("lock_clock_appearance", 1)
            .putFloat("lock_clock_vstretch", 1.48f)
            .commit()
        assertEquals(7, LockCustomConfig(v2DefaultSp).clockAppearance)

        val v2CustomSp = context.getSharedPreferences("test_v2_custom_lock_prefs", Context.MODE_PRIVATE)
        v2CustomSp.edit().clear()
            .putInt("lock_clock_schema_v", 2)
            .putInt("lock_clock_style", 0)
            .putInt("lock_clock_appearance", 1)
            .putFloat("lock_clock_vstretch", 1.0f)
            .commit()
        assertEquals(1, LockCustomConfig(v2CustomSp).clockAppearance)

        // 2. Customizing Lock Screen clock persists independently from Home Screen Cfg (and preserves index 7 & 1)
        val homeSp = context.getSharedPreferences("test_oversized_home_prefs", Context.MODE_PRIVATE)
        homeSp.edit().clear().commit()
        val homeCfg = Cfg(homeSp)
        assertEquals(7, homeCfg.clockAppearance.v)

        lockCfg.applySnapshot(
            lockCfg.snapshot().copy(
                clockStyle = 6,
                clockFontIndex = 15,
                clockAppearance = 1,
                clockWeight = 750,
                clockVerticalStretch = 1.85f,
                clockOpacity = 0.78f,
                clockAlignment = 0,
                clockDateStyle = 2
            )
        )
        val reloadedFrosted = LockCustomConfig(lockSp)
        assertEquals(1, reloadedFrosted.clockAppearance)
        reloadedFrosted.applySnapshot(reloadedFrosted.snapshot().copy(clockAppearance = 7))
        val reloadedLock = LockCustomConfig(lockSp)
        assertEquals(15, reloadedLock.clockFontIndex)
        assertEquals(7, reloadedLock.clockAppearance)
        assertEquals(750, reloadedLock.clockWeight)
        assertEquals(1.85f, reloadedLock.clockVerticalStretch, 0.01f)
        assertEquals(0.78f, reloadedLock.clockOpacity, 0.01f)
        assertEquals(0, reloadedLock.clockAlignment)
        assertEquals(2, reloadedLock.clockDateStyle)

        // Home Cfg remains completely untouched by Lock Screen changes
        assertEquals(14, homeCfg.clockFontIndex.v)
        assertEquals(7, homeCfg.clockAppearance.v)
        assertEquals(350, homeCfg.clockWeight.v)
        assertEquals(1.48f, homeCfg.clockVerticalStretch.v, 0.01f)

        // 3. estimateClockBoundsNorm scales height proportionally with verticalStretch while keeping width constant
        val baseRect = XosDepthComposition.estimateClockBoundsNorm(
            clockStyle = 6,
            clockScale = 1.0f,
            clockOffsetX = 0f,
            clockOffsetY = 0f,
            viewW = 1080f,
            viewH = 2400f,
            verticalStretch = 1.0f
        )
        val stretchedRect = XosDepthComposition.estimateClockBoundsNorm(
            clockStyle = 6,
            clockScale = 1.0f,
            clockOffsetX = 0f,
            clockOffsetY = 0f,
            viewW = 1080f,
            viewH = 2400f,
            verticalStretch = 1.75f
        )
        assertEquals(baseRect.left, stretchedRect.left, 0.001f)
        assertEquals(baseRect.right, stretchedRect.right, 0.001f)
        assertEquals(baseRect.top, stretchedRect.top, 0.001f)
        assertTrue(stretchedRect.height > baseRect.height * 1.45f)
        assertTrue(stretchedRect.bottom <= 0.90f)

        // 4. Native clock_22 Home Screen widget exists in catalog and persists custom clock attributes
        val widgetTpl = WidgetCatalog.find("clock_22")
        assertNotNull(widgetTpl)
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("clock_22"))

        val widgetSp = context.getSharedPreferences("test_clock_widget_prefs", Context.MODE_PRIVATE)
        widgetSp.edit().clear().commit()
        WidgetInstanceStore.save(
            widgetSp,
            WidgetInstanceConfig(
                instanceId = "w_clock_22_1",
                use24Hour = false,
                clockFontIndex = 16,
                clockAppearance = 7,
                clockWeight = 600,
                clockVerticalStretch = 1.68f,
                clockOpacity = 0.86f,
                clockAlignment = 2,
                clockDateStyle = 1,
                clockShowDate = false
            )
        )
        val restoredWidget = WidgetInstanceStore.get(widgetSp, "w_clock_22_1")
        assertEquals(16, restoredWidget.clockFontIndex)
        assertEquals(7, restoredWidget.clockAppearance)
        assertEquals(600, restoredWidget.clockWeight)
        assertEquals(1.68f, restoredWidget.clockVerticalStretch, 0.01f)
        assertEquals(0.86f, restoredWidget.clockOpacity, 0.01f)
        assertEquals(2, restoredWidget.clockAlignment)
        assertEquals(1, restoredWidget.clockDateStyle)
        assertFalse(restoredWidget.clockShowDate)
        assertFalse(restoredWidget.use24Hour)
    }

    @Test
    fun backgroundReconstruction_fillsLargeInteriorCompletelyWithoutSawtoothArtifacts() = runBlocking {
        // Large subject spanning >50 mask cells across center over dark navy background:
        // BFS wavefront reconstruction must fill 100% of interior with zero leftover red holes or blocky trenches.
        val w = 240
        val h = 360
        val src = PixelCanvas(w, h).apply {
            fillAll(Color.rgb(12, 24, 56))
            fillRect(30, 120, 210, 260, Color.rgb(225, 45, 45))
        }.toBitmap()
        val mask = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (x in 30 until 210 && y in 120 until 260) 1f else 0f
        }
        val bg = IntelligentSegmentation.reconstructBackgroundLayer(src, mask, w, h)
        for (y in 135..245 step 20) {
            for (x in 45..195 step 20) {
                val px = bg.getPixel(x, y)
                val r = Color.red(px)
                val b = Color.blue(px)
                assertTrue("Expected deep center ($x,$y) filled with navy bg (b=$b > r=$r)", b > r + 20)
            }
        }

        // Also confirm Bugatti Bolide background typography band y=[0.36..0.46] does not dominate foreground mask
        val bolide = BitmapFactory.decodeResource(context.resources, com.example.R.drawable.wp_bugatti_bolide_default)
        assertNotNull(bolide)
        val analysis = IntelligentSegmentation.analyzeWallpaper(context, bolide)
        val textBandCov = maskCoverageInRect(
            analysis.baseAiAlphaMask,
            analysis.maskWidth,
            analysis.maskHeight,
            0.14f, 0.36f, 0.86f, 0.46f
        )
        assertTrue("Expected upper BUGATTI text band foreground leakage < 0.30, got $textBandCov", textBandCov < 0.30f)
    }

    @Test
    fun backgroundReconstruction_gradientRemainsContinuousWithoutVoronoiSeams() = runBlocking {
        // Two-tone vertical gradient (dark charcoal top -> cool slate bottom) behind a central subject:
        // Harmonic pyramid reconstruction must interpolate smoothly without sharp step seams.
        val w = 160
        val h = 240
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val luma = (16 + (y * 120) / (h - 1)).coerceIn(0, 255)
            val col = Color.rgb(luma, luma, (luma + 10).coerceAtMost(255))
            for (x in 0 until w) {
                px[y * w + x] = col
            }
        }
        val bmp = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        val mask = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (x in 30 until 130 && y in 60 until 180) 1f else 0f
        }
        val bg = IntelligentSegmentation.reconstructBackgroundLayer(bmp, mask, w, h)
        var maxAdjJump = 0
        for (y in 70..170 step 2) {
            for (x in 40 until 120) {
                val g0 = Color.green(bg.getPixel(x, y))
                val g1 = Color.green(bg.getPixel(x + 1, y))
                val diff = kotlin.math.abs(g1 - g0)
                if (diff > maxAdjJump) maxAdjJump = diff
            }
        }
        assertTrue("Expected smooth harmonic gradient with zero Voronoi jump seams (maxAdjJump=$maxAdjJump)", maxAdjJump <= 6)
    }
}

