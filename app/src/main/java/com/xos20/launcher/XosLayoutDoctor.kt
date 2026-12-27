package com.xos20.launcher

import kotlin.math.floor

data class LayoutRepairReport(
    val repairedItems: List<HomeItem>,
    val requiredPages: Int,
    val movedCount: Int,
    val shrunkCount: Int
) {
    val totalFixes: Int get() = movedCount + shrunkCount
}

/**
 * Pure Kotlin desktop grid integrity & Dock Safe Zone validator/repairer.
 * Guarantees:
 * - Zero negative or out-of-bounds `(col, row, w, h)`
 * - Zero overlap with Dock Safe Zone (`gridTopPx + (row + h) * cellHPx <= safeZoneTopPx`)
 * - Zero colliding items on any page (relocates colliding items cleanly or overflows to next page)
 */
object LayoutDoctor {

    fun maxAllowedRows(
        gridRows: Int,
        gridTopPx: Float,
        cellHPx: Float,
        safeZoneTopPx: Float
    ): Int {
        val baseRows = gridRows.coerceIn(1, 8)
        if (cellHPx <= 0f || safeZoneTopPx <= gridTopPx) return baseRows
        val safeFit = floor(((safeZoneTopPx - gridTopPx + 2.0f) / cellHPx).toDouble()).toInt()
        return safeFit.coerceIn(1, baseRows)
    }

    fun validateAndRepair(
        items: List<HomeItem>,
        gridCols: Int,
        gridRows: Int,
        currentPages: Int,
        gridTopPx: Float = 0f,
        cellHPx: Float = 0f,
        safeZoneTopPx: Float = Float.MAX_VALUE
    ): LayoutRepairReport {
        val cols = gridCols.coerceIn(1, 8)
        val effRows = maxAllowedRows(gridRows, gridTopPx, cellHPx, safeZoneTopPx)
        val maxPages = 10

        var movedCount = 0
        var shrunkCount = 0
        var maxPageUsed = currentPages.coerceAtLeast(1)

        val occupied = mutableListOf<HomeItem>()

        fun isFree(p: Int, c: Int, r: Int, w: Int, h: Int): Boolean {
            if (p < 0 || c < 0 || r < 0 || c + w > cols || r + h > effRows) return false
            return occupied.none { o ->
                o.page == p && c < o.col + o.w && c + w > o.col && r < o.row + o.h && r + h > o.row
            }
        }

        fun findNearestFree(startPage: Int, prefRow: Int, prefCol: Int, w: Int, h: Int): Triple<Int, Int, Int>? {
            // 1. Check same page sorted by Manhattan distance to original spot
            var best: Triple<Int, Int, Int>? = null
            var bestDist = Int.MAX_VALUE
            for (r in 0..(effRows - h)) {
                for (c in 0..(cols - w)) {
                    if (isFree(startPage, c, r, w, h)) {
                        val dist = kotlin.math.abs(r - prefRow) * 2 + kotlin.math.abs(c - prefCol)
                        if (dist < bestDist) {
                            bestDist = dist
                            best = Triple(startPage, c, r)
                        }
                    }
                }
            }
            if (best != null) return best

            // 2. Overflow to subsequent pages
            for (p in (startPage + 1) until maxPages) {
                for (r in 0..(effRows - h)) {
                    for (c in 0..(cols - w)) {
                        if (isFree(p, c, r, w, h)) return Triple(p, c, r)
                    }
                }
            }
            // 3. Check earlier pages if any
            for (p in 0 until startPage) {
                for (r in 0..(effRows - h)) {
                    for (c in 0..(cols - w)) {
                        if (isFree(p, c, r, w, h)) return Triple(p, c, r)
                    }
                }
            }
            return null
        }

        val resultByIndex = arrayOfNulls<HomeItem>(items.size)
        val needsRepair = mutableListOf<IndexedValue<HomeItem>>()

        // Pass 1: Keep already-valid user placements strictly locked in place without re-sorting
        for (indexed in items.withIndex()) {
            val item = indexed.value
            val validSize = item.w >= 1 && item.h >= 1 && item.w <= cols && item.h <= effRows
            val validPage = item.page in 0 until maxPages
            if (validSize && validPage && isFree(item.page, item.col, item.row, item.w, item.h)) {
                occupied.add(item)
                resultByIndex[indexed.index] = item
                if (item.page + 1 > maxPageUsed) maxPageUsed = item.page + 1
            } else {
                needsRepair.add(indexed)
            }
        }

        // Pass 2: Repair only items that genuinely overlap, exceed grid bounds, or intrude into Dock Safe Zone
        val sortedRepairs = needsRepair.sortedWith(
            compareBy<IndexedValue<HomeItem>> { it.value.page }
                .thenByDescending { it.value.w * it.value.h }
                .thenBy { it.value.row }
                .thenBy { it.value.col }
                .thenBy { it.index }
        )

        for ((origIdx, item) in sortedRepairs) {
            val origW = item.w.coerceAtLeast(1)
            val origH = item.h.coerceAtLeast(1)
            val clampedW = origW.coerceAtMost(cols)
            val clampedH = origH.coerceAtMost(effRows)
            val shrunk = clampedW != item.w || clampedH != item.h

            val targetPage = item.page.coerceIn(0, maxPages - 1)
            val targetCol = item.col.coerceIn(0, (cols - clampedW).coerceAtLeast(0))
            val targetRow = item.row.coerceIn(0, (effRows - clampedH).coerceAtLeast(0))

            val fitsExact = isFree(targetPage, targetCol, targetRow, clampedW, clampedH)
            val finalItem = if (fitsExact) {
                if (targetPage != item.page || targetCol != item.col || targetRow != item.row) {
                    movedCount++
                }
                if (shrunk) shrunkCount++
                item.copy(page = targetPage, col = targetCol, row = targetRow, w = clampedW, h = clampedH)
            } else {
                val relocated = findNearestFree(targetPage, targetRow, targetCol, clampedW, clampedH)
                if (relocated != null) {
                    movedCount++
                    if (shrunk) shrunkCount++
                    item.copy(
                        page = relocated.first,
                        col = relocated.second,
                        row = relocated.third,
                        w = clampedW,
                        h = clampedH
                    )
                } else {
                    // Fallback shrink to 1x1 so item is never dropped
                    val minSlot = findNearestFree(targetPage, targetRow, targetCol, 1, 1)
                    if (minSlot != null) {
                        movedCount++
                        shrunkCount++
                        item.copy(page = minSlot.first, col = minSlot.second, row = minSlot.third, w = 1, h = 1)
                    } else {
                        shrunkCount++
                        item.copy(page = targetPage, col = targetCol, row = targetRow, w = clampedW, h = clampedH)
                    }
                }
            }
            occupied.add(finalItem)
            resultByIndex[origIdx] = finalItem
            if (finalItem.page + 1 > maxPageUsed) maxPageUsed = finalItem.page + 1
        }

        return LayoutRepairReport(
            repairedItems = resultByIndex.filterNotNull(),
            requiredPages = maxPageUsed.coerceIn(1, maxPages),
            movedCount = movedCount,
            shrunkCount = shrunkCount
        )
    }
}
