package com.xos20.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DynamicBarFractionPlacementTest {

    @Test
    fun fractionalOriginStaysInsideBoundsAcrossPortraitLandscapeAndTablet() {
        val scenarios = listOf(
            // Portrait phone with center notch
            Triple(1080 to 2400, 680 to 120, 540 to 108),
            // Landscape phone (left cutout)
            Triple(2400 to 1080, 680 to 120, 120 to 0),
            // Tablet 16:10
            Triple(2560 to 1600, 820 to 140, null to 0)
        )
        for ((screen, bar, cutout) in scenarios) {
            for (fx in listOf(0f, 0.25f, 0.5f, 0.85f, 1.0f)) {
                for (fy in listOf(0f, 0.05f, 0.5f, 1.0f)) {
                    val res = BarPlacementGeometry.computeOriginPx(
                        screenWPx = screen.first,
                        screenHPx = screen.second,
                        barWPx = bar.first,
                        barHPx = bar.second,
                        fx = fx,
                        fy = fy,
                        followCutout = fx == 0.5f && cutout.first != null,
                        cutoutCenterPx = cutout.first,
                        cutoutBottomPx = cutout.second,
                        isActiveOrExpanded = true
                    )
                    assertTrue("leftPx=${res.leftPx} < 0", res.leftPx >= 0)
                    assertTrue("right edge ${res.leftPx + bar.first} > ${screen.first}", res.leftPx + bar.first <= screen.first)
                    assertTrue("topPx=${res.topPx} < 0", res.topPx >= 0)
                    assertTrue("bottom edge ${res.topPx + bar.second} > ${screen.second}", res.topPx + bar.second <= screen.second)
                    if (cutout.second > 0) {
                        assertTrue("Active bar must clear cutoutBottom=${cutout.second}", res.topPx >= cutout.second)
                    }
                }
            }
        }
    }

    @Test
    fun commitFromDragProducesAccurateFractionsAndRoundTripsThroughJson() {
        val screenW = 1080
        val screenH = 2400
        val barW = 640
        val barH = 120
        val committedLeft = 360
        val committedTop = 180

        val (fx, fy) = BarPlacementGeometry.fractionsFromCommit(
            leftPx = committedLeft,
            topPx = committedTop,
            barWPx = barW,
            barHPx = barH,
            screenWPx = screenW,
            screenHPx = screenH
        )
        assertTrue(fx in 0f..1f)
        assertTrue(fy in 0f..1f)

        val origin = BarPlacementGeometry.computeOriginPx(
            screenWPx = screenW,
            screenHPx = screenH,
            barWPx = barW,
            barHPx = barH,
            fx = fx,
            fy = fy,
            followCutout = false,
            cutoutCenterPx = null,
            cutoutBottomPx = 0,
            isActiveOrExpanded = false
        )
        assertEquals(committedLeft.toFloat(), origin.leftPx.toFloat(), 2f)
        assertEquals(committedTop.toFloat(), origin.topPx.toFloat(), 2f)

        val saved = BarPlacement(fx = fx, fy = fy, compactWidthDp = 252f, followCutout = false)
        val decoded = BarPlacement.fromJson(saved.toJson())!!
        assertEquals(fx, decoded.fx, 0.0001f)
        assertEquals(fy, decoded.fy, 0.0001f)
        assertEquals(252f, decoded.compactWidthDp, 0.01f)
    }

    @Test
    fun diagnosticsEvaluatorReportsAll8ChecksHealthyAndCatchesOutOfBounds() {
        val healthyPlacement = BarPlacement(fx = 0.5f, fy = 0.08f, followCutout = true)
        val healthyInfo = BarWindowRuntimeInfo(
            attached = true,
            route = DynamicBarRoute.SYSTEM_OVERLAY,
            windowLeftPx = 220,
            windowTopPx = 120,
            windowWidthPx = 640,
            windowHeightPx = 110,
            measuredBarWidthPx = 640,
            measuredBarHeightPx = 110,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            cutoutCenterPx = 540,
            cutoutBottomPx = 96,
            cutoutRectValid = true,
            touchFlagsValid = true,
            recalcCount = 2
        )
        val passReport = evaluateBarDiagnostics(
            overlayOk = true,
            serviceRunning = true,
            activeRoute = DynamicBarRoute.SYSTEM_OVERLAY,
            runtimeInfo = healthyInfo,
            placement = healthyPlacement,
            screenWPx = 1080,
            screenHPx = 2400,
            barWPx = 640,
            barHPx = 110,
            hasDataStoreBucket = true
        )
        assertEquals(8, passReport.size)
        assertTrue("All 8 healthy checks must pass", passReport.all { it.ok })

        val badReport = evaluateBarDiagnostics(
            overlayOk = false,
            serviceRunning = false,
            activeRoute = DynamicBarRoute.SYSTEM_OVERLAY,
            runtimeInfo = healthyInfo.copy(attached = false, touchFlagsValid = false, windowWidthPx = 1080),
            placement = BarPlacement(fx = 1.8f, fy = -0.3f),
            screenWPx = 1080,
            screenHPx = 2400,
            barWPx = 640,
            barHPx = 110,
            hasDataStoreBucket = false
        )
        assertEquals(8, badReport.size)
        assertFalse(badReport.first { it.id == "overlay_perm" }.ok)
        assertFalse(badReport.first { it.id == "placement_bounds" }.ok)
        assertFalse(badReport.first { it.id == "datastore_persist" }.ok)
    }
}
