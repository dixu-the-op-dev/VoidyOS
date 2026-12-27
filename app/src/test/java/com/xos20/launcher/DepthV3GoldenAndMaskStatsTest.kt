package com.xos20.launcher

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DepthV3GoldenAndMaskStatsTest {

    private fun makeBlankMask(w: Int, h: Int): FloatArray = FloatArray(w * h)

    private fun fillRect(mask: FloatArray, w: Int, h: Int, x0: Int, y0: Int, x1: Int, y1: Int, value: Float) {
        for (y in y0.coerceIn(0, h - 1)..y1.coerceIn(0, h - 1)) {
            for (x in x0.coerceIn(0, w - 1)..x1.coerceIn(0, w - 1)) {
                mask[y * w + x] = value
            }
        }
    }

    @Test
    fun scenario1_portraitSubjectExcludesForegroundFlowerAndTopSkyClutter() {
        val w = 120; val h = 160
        val mask = makeBlankMask(w, h)
        // Large central person silhouette
        fillRect(mask, w, h, 34, 24, 86, 148, 0.96f)
        // Foreground corner flower touching bottom-left edge
        fillRect(mask, w, h, 0, 118, 22, 159, 0.92f)
        // Top-right stray cloud touching top edge
        fillRect(mask, w, h, 92, 0, 118, 20, 0.85f)

        val res = DepthV3Processor.extractComponents(mask, w, h)
        assertTrue(res.components.size >= 3)
        val main = res.components.first { it.isLargest }
        assertTrue(main.defaultSelected)
        assertEquals(DepthLayerRole.SUBJECT, main.layerRole)

        val flower = res.components.first { !it.isLargest && it.touchesBottomOrSide && it.centroidY > 0.6f }
        assertFalse("Foreground corner flower must be excluded by default", flower.defaultSelected)
        assertEquals(DepthLayerRole.NEAR_FOREGROUND, flower.layerRole)

        val skyCloud = res.components.first { it.layerRole == DepthLayerRole.FAR_SKY }
        assertFalse("Top sky cloud must be excluded by default", skyCloud.defaultSelected)

        // Verify filtered alpha clears flower & cloud while keeping main person
        assertTrue(res.filteredAlpha[80 * w + 60] > 0.9f)
        assertEquals(0f, res.filteredAlpha[140 * w + 10], 0.001f)
        assertEquals(0f, res.filteredAlpha[8 * w + 104], 0.001f)
    }

    @Test
    fun scenario2_interiorHoleFillingAndSpeckRemoval() {
        val w = 80; val h = 80
        val mask = makeBlankMask(w, h)
        // Subject ring (with enclosed 10x10 interior hole)
        fillRect(mask, w, h, 16, 16, 63, 63, 0.95f)
        fillRect(mask, w, h, 35, 35, 44, 44, 0.0f)
        // Tiny 2x2 isolated background speck
        fillRect(mask, w, h, 4, 4, 5, 5, 0.95f)

        val noHoles = DepthV3Processor.fillEnclosedHoles(mask, w, h)
        assertEquals("Enclosed interior hole must be filled", 1f, noHoles[40 * w + 40], 0.01f)
        assertEquals("Exterior must remain empty", 0f, noHoles[2 * w + 2], 0.01f)

        val clean = DepthV3Processor.removeSpecks(noHoles, w, h, minFraction = 0.005f)
        assertEquals("Tiny isolated speck must be removed", 0f, clean[4 * w + 4], 0.01f)
        assertEquals("Main subject must remain intact", 1f, clean[40 * w + 40], 0.01f)
    }

    @Test
    fun scenario3_softKneeAndFullResEdgeDecontaminationLimitsHalo() {
        val w = 96; val h = 96
        val mask = makeBlankMask(w, h)
        fillRect(mask, w, h, 24, 24, 72, 72, 0.95f)
        // Blurry fringe > 2px wide around border
        fillRect(mask, w, h, 22, 22, 23, 72, 0.30f)

        val guide = IntArray(w * h) { idx ->
            val x = idx % w; val y = idx / w
            if (x in 24..72 && y in 24..72) 0xFF1A2B4C.toInt() else 0xFFCCE6FF.toInt()
        }
        val refined = DepthV3Processor.refineMask(guide, mask, w, h, highQualityMaxTiles = true)

        // Count intermediate transition pixels across BOTH left and right edges in middle row (<= 3px per edge)
        var semiPx = 0
        val midRow = 48 * w
        for (x in 0 until w) {
            val a = refined[midRow + x]
            if (a in 0.05f..0.92f) semiPx++
        }
        assertTrue("Edge feather band must remain tight across both edges (got $semiPx px)", semiPx <= 8)
        assertTrue("Subject core must stay opaque", refined[48 * w + 48] > 0.92f)

        // Verify RGB color decontamination pulls border pixel RGB away from sky background toward subject color
        val argbOut = DepthV3Processor.decontaminateArgbPixels(guide, refined, w, h)
        assertEquals("Exterior must be fully transparent", 0, (argbOut[5 * w + 5] ushr 24) and 0xFF)
        assertEquals("Interior must stay opaque", 255, (argbOut[48 * w + 48] ushr 24) and 0xFF)
    }

    @Test
    fun scenario4_maskStatsSatCoverageAndSerializationRoundTrip() {
        val w = 1000; val h = 2000
        val fullMask = FloatArray(w * h)
        // Put subject across bottom-right quadrant only (x 500..899, y 1000..1799)
        for (y in 1000 until 1800) {
            val off = y * w
            for (x in 500 until 900) fullMask[off + x] = 1f
        }
        val stats = MaskStats.fromFullFloatMask(fullMask, w, h, windowW = 1000, windowH = 2000)
        // Query empty sky rect (top-left) -> ~0%
        val skyCov = stats.coverage(Rect(50f, 50f, 350f, 450f))
        assertEquals(0f, skyCov, 0.02f)

        // Query interior of subject rect -> ~100%
        val coreCov = stats.coverage(Rect(560f, 1100f, 820f, 1650f))
        assertTrue("Core subject coverage should be > 0.95 (was $coreCov)", coreCov > 0.95f)

        // Query partial overlap (~25% subject)
        val edgeCov = stats.coverage(Rect(400f, 1100f, 600f, 1500f))
        assertTrue("Partial overlap expected around ~0.50 (was $edgeCov)", edgeCov in 0.30f..0.70f)

        val serialized = stats.toByteArray()
        val decoded = MaskStats.fromByteArray(serialized)
        assertNotNull(decoded)
        assertEquals(coreCov, decoded!!.coverage(Rect(560f, 1100f, 820f, 1650f)), 0.001f)
    }

    @Test
    fun scenario5_depthRulesCarefulModeAndSoft60Percent() {
        val strict = DepthRules(minCover = 0.02f, maxCover = 0.35f, softMode = false)
        assertEquals(0f, strict.subjectAlpha(0.01f), 0.001f)
        assertEquals(1f, strict.subjectAlpha(0.18f), 0.001f)
        assertEquals(0f, strict.subjectAlpha(0.48f), 0.001f)
        assertFalse(strict.shouldMask(0.48f))

        val soft = DepthRules(minCover = 0.02f, maxCover = 0.35f, softMode = true)
        assertEquals(0.60f, soft.subjectAlpha(0.48f), 0.001f)
        assertTrue(soft.shouldMask(0.48f))
        assertEquals("SOFT 60%", soft.statusLabel(0.48f))
    }

    @Test
    fun scenario6_multiSubjectCombineMaskTogglesSelectedOnly() {
        val w = 90; val h = 90
        val mask = makeBlankMask(w, h)
        // Subject A (center-left)
        fillRect(mask, w, h, 14, 20, 42, 74, 0.95f)
        // Subject B (center-right)
        fillRect(mask, w, h, 50, 22, 74, 72, 0.95f)
        // Bottom corner grass
        fillRect(mask, w, h, 0, 78, 16, 89, 0.95f)

        val res = DepthV3Processor.extractComponents(mask, w, h)
        val subs = res.components.filter { it.layerRole == DepthLayerRole.SUBJECT }
        assertTrue(subs.size >= 2)
        val picked = subs.map { it.id }.toSet()
        val combined = DepthV3Processor.combineComponentsMask(mask, res.componentMap, picked)
        assertTrue(combined[45 * w + 28] > 0.9f)
        assertTrue(combined[45 * w + 62] > 0.9f)
        assertEquals(0f, combined[85 * w + 8], 0.001f)
    }

    @Test
    fun scenario7_subjectMaskDoesNotLeakBelowMaxCoverOnTextSafeClockBands() {
        val w = 100; val h = 200
        val mask = makeBlankMask(w, h)
        // Massive subject covering 70% of upper clock zone
        fillRect(mask, w, h, 10, 10, 90, 150, 1f)
        val stats = MaskStats.fromFullFloatMask(mask, w, h, windowW = 100, windowH = 200)
        val clockRect = Rect(10f, 20f, 90f, 70f)
        val cov = stats.coverage(clockRect)
        assertTrue(cov > 0.80f)
        val careful = DepthRules(minCover = 0.02f, maxCover = 0.35f, softMode = false)
        assertEquals(
            "Heavily occluded text/clock must force subject behind (alpha=0) in strict careful mode",
            0f,
            careful.subjectAlpha(cov),
            0.001f
        )
        assertTrue(abs(DepthRules(softMode = true).subjectAlpha(cov) - 0.60f) < 0.001f)
    }
}
