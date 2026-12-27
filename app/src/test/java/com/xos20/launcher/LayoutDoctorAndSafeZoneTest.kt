package com.xos20.launcher

import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutDoctorAndSafeZoneTest {

    @Test
    fun dockSafeZoneClearanceVerifiedAcrossThreeScreenHeights() {
        val density = Density(3f) // xxhdpi
        val heightsDp = listOf(640, 800, 960)
        val widthPx = (412 * density.density).toInt()

        for (hDp in heightsDp) {
            val hPx = (hDp * density.density).toInt()
            for (rows in listOf(5, 6)) {
                val (geo, cols) = computeAdaptiveGeo(
                    wPx = widthPx,
                    hPx = hPx,
                    density = density,
                    sizeClass = XosSizeClass.COMPACT,
                    useTabletRail = false,
                    topInsetPx = 28f * density.density,
                    bottomInsetPx = 24f * density.density,
                    gridRows = rows,
                    showSearchPill = true
                )
                val safeTopPx = computeDockSafeZoneTopPx(
                    wPx = widthPx,
                    hPx = hPx,
                    density = density,
                    sizeClass = XosSizeClass.COMPACT,
                    showSearchPill = true,
                    bottomInsetPx = 24f * density.density
                )
                val gridBottomPx = geo.top + rows * geo.ch
                assertEquals(4, cols)
                assertTrue(
                    "Height=${hDp}dp rows=$rows: gridBottom=$gridBottomPx must not cross DockSafeZone=$safeTopPx",
                    gridBottomPx <= safeTopPx + 1.5f
                )
            }
        }
    }

    @Test
    fun layoutDoctorRepairsOverlapsOutOfBoundsAndDockSafeZoneViolations() {
        val density = Density(3f)
        val wPx = (412 * 3f).toInt()
        val hPx = (640 * 3f).toInt()
        val (geo, cols) = computeAdaptiveGeo(
            wPx = wPx,
            hPx = hPx,
            density = density,
            sizeClass = XosSizeClass.COMPACT,
            useTabletRail = false,
            gridRows = 5
        )
        val safeTopPx = computeDockSafeZoneTopPx(
            wPx = wPx,
            hPx = hPx,
            density = density,
            sizeClass = XosSizeClass.COMPACT
        )

        val brokenItems = listOf(
            // Overlapping 2x2 widget and 1x1 app at (0,0)
            HomeItem("w1", IT.WIDGET, 0, 0, 0, 2, 2, "weather"),
            HomeItem("a1", IT.APP, 0, 0, 0, 1, 1, "app1"),
            // Item placed past right grid edge (col=5 on 4-col grid)
            HomeItem("a2", IT.APP, 0, 5, 1, 1, 1, "app2"),
            // Oversized 4x6 widget that violates row bounds + Dock Safe Zone
            HomeItem("w2", IT.WIDGET, 0, 0, 2, 4, 6, "clock_22")
        )

        val report = LayoutDoctor.validateAndRepair(
            items = brokenItems,
            gridCols = cols,
            gridRows = 5,
            currentPages = 1,
            gridTopPx = geo.top,
            cellHPx = geo.ch,
            safeZoneTopPx = safeTopPx
        )

        assertEquals(brokenItems.size, report.repairedItems.size)
        assertTrue("Broken items must yield repairs", report.totalFixes > 0)

        val maxRow = LayoutDoctor.maxAllowedRows(5, geo.top, geo.ch, safeTopPx)
        // Assert every repaired item fits strictly in bounds and clears Dock Safe Zone
        for (it in report.repairedItems) {
            assertTrue(it.col >= 0 && it.col + it.w <= cols)
            assertTrue(it.row >= 0 && it.row + it.h <= maxRow)
            assertTrue(geo.top + (it.row + it.h) * geo.ch <= safeTopPx + 1.5f)
        }

        // Assert zero pairwise overlaps on any page
        val repaired = report.repairedItems
        for (i in repaired.indices) {
            for (j in i + 1 until repaired.size) {
                val a = repaired[i]
                val b = repaired[j]
                if (a.page == b.page) {
                    val overlaps = a.col < b.col + b.w && a.col + a.w > b.col && a.row < b.row + b.h && a.row + a.h > b.row
                    assertFalse("Items ${a.id} and ${b.id} must not overlap after repair", overlaps)
                }
            }
        }
    }
}
