package com.xos20.launcher

import android.graphics.Bitmap
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Normalized [0f..1f] axis-aligned bounding box in bitmap or viewport space.
 */
data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val area: Float get() = width * height
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun isEmpty(): Boolean = width <= 0.001f || height <= 0.001f

    fun intersectionArea(other: NormalizedRect): Float {
        val ix0 = max(left, other.left)
        val iy0 = max(top, other.top)
        val ix1 = min(right, other.right)
        val iy1 = min(bottom, other.bottom)
        if (ix1 <= ix0 || iy1 <= iy0) return 0f
        return (ix1 - ix0) * (iy1 - iy0)
    }

    fun toRectF(): RectF = RectF(left, top, right, bottom)
}

/**
 * Multi-subject entry returned by IntelligentSegmentation (ML Kit multi-subject or CV components).
 */
data class DetectedSubject(
    val id: Int,
    val label: String,
    val boundsNorm: NormalizedRect,
    val areaFraction: Float,
    val centroidNorm: Pair<Float, Float>,
    val uppermostY: Float,
    val leftmostX: Float,
    val rightmostX: Float,
    val maskWidth: Int,
    val maskHeight: Int,
    val alphaMask: FloatArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DetectedSubject) return false
        return id == other.id && label == other.label && boundsNorm == other.boundsNorm &&
            maskWidth == other.maskWidth && maskHeight == other.maskHeight
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + label.hashCode()
        result = 31 * result + boundsNorm.hashCode()
        return result
    }
}

enum class DepthProcessingStage(val stepIndex: Int, val label: String) {
    IDLE(0, "Ready"),
    ANALYZING_WALLPAPER(1, "Analyzing wallpaper"),
    DETECTING_SUBJECT(2, "Detecting subject"),
    GENERATING_MASK(3, "Generating mask"),
    REFINING_EDGES(4, "Refining edges"),
    PREPARING_LAYERS(5, "Preparing depth layers"),
    READY(6, "Depth Ready"),
    FAILED(-1, "Depth Failed")
}

enum class CompositionSuitability(val label: String) {
    OPTIMAL_OVERLAP("Optimal Depth Overlap"),
    NO_NATURAL_OVERLAP("Subject Below Clock"),
    EXCESSIVE_OCCLUSION("Clock Legibility Risk"),
    NO_SUBJECT_DETECTED("No Clear Subject")
}

data class DepthCompositionReport(
    val hasSubject: Boolean,
    val subjectBounds: NormalizedRect,
    val uppermostY: Float,
    val leftmostX: Float,
    val rightmostX: Float,
    val centroidX: Float,
    val centroidY: Float,
    val subjectAreaFraction: Float,
    val clockBounds: NormalizedRect,
    val clockOverlapFraction: Float,
    val upperHalfClockClearFraction: Float,
    val suitability: CompositionSuitability,
    val headline: String,
    val recommendation: String,
    val recommendedClockOffsetY: Float?,
    val recommendedClockScale: Float?,
    val recommendedCropScale: Float?,
    val recommendedCropOffsetY: Float?,
    val recommendedClockBehindSubject: Boolean
)

/**
 * Pure geometry, viewport-to-bitmap coordinate mapping, and clock-depth composition analyzer.
 * Keeps Lock Studio preview and full Lock Screen strictly 1:1 synchronized across crop, zoom,
 * pan, orientation, and screen dimensions.
 */
object XosDepthComposition {

    /**
     * Inverse maps a touch/pointer coordinate (vx, vy) inside a Composable Box of size (viewW, viewH)
     * rendered with ContentScale.Crop + centered graphicsLayer(cropScale, cropOffsetX, cropOffsetY)
     * back into normalized bitmap coordinates [0f..1f] x [0f..1f].
     */
    fun viewPointToBitmapNorm(
        vx: Float,
        vy: Float,
        viewW: Float,
        viewH: Float,
        bmpW: Int,
        bmpH: Int,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float
    ): Pair<Float, Float>? {
        if (viewW <= 1f || viewH <= 1f || bmpW <= 0 || bmpH <= 0) return null
        val safeScale = cropScale.coerceAtLeast(0.1f)
        val cx = viewW * 0.5f
        val cy = viewH * 0.5f

        // Undo centered graphicsLayer transform
        val ix = cx + (vx - cx - cropOffsetX) / safeScale
        val iy = cy + (vy - cy - cropOffsetY) / safeScale

        // Undo ContentScale.Crop centered scaling
        val baseScale = max(viewW / bmpW.toFloat(), viewH / bmpH.toFloat())
        val scaledW = bmpW * baseScale
        val scaledH = bmpH * baseScale
        val leftPad = (viewW - scaledW) * 0.5f
        val topPad = (viewH - scaledH) * 0.5f

        val bx = (ix - leftPad) / baseScale
        val by = (iy - topPad) / baseScale
        return (bx / bmpW.toFloat()) to (by / bmpH.toFloat())
    }

    /**
     * Maps normalized bitmap coordinates [0f..1f] into normalized viewport coordinates [0f..1f]
     * taking ContentScale.Crop, cropScale, and cropOffset into account.
     */
    fun bitmapNormToViewNorm(
        nx: Float,
        ny: Float,
        viewW: Float,
        viewH: Float,
        bmpW: Int,
        bmpH: Int,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float
    ): Pair<Float, Float> {
        if (viewW <= 1f || viewH <= 1f || bmpW <= 0 || bmpH <= 0) return nx to ny
        val cx = viewW * 0.5f
        val cy = viewH * 0.5f
        val baseScale = max(viewW / bmpW.toFloat(), viewH / bmpH.toFloat())
        val scaledW = bmpW * baseScale
        val scaledH = bmpH * baseScale
        val leftPad = (viewW - scaledW) * 0.5f
        val topPad = (viewH - scaledH) * 0.5f

        val ix = leftPad + (nx * bmpW) * baseScale
        val iy = topPad + (ny * bmpH) * baseScale

        val vx = cx + (ix - cx) * cropScale + cropOffsetX
        val vy = cy + (iy - cy) * cropScale + cropOffsetY
        return (vx / viewW) to (vy / viewH)
    }

    /**
     * Computes exact normalized bounding box of the lock screen clock for the active style,
     * scale, and user drag offset relative to full viewport dimensions (viewW x viewH).
     */
    fun estimateClockBoundsNorm(
        clockStyle: Int,
        clockScale: Float,
        clockOffsetX: Float,
        clockOffsetY: Float,
        viewW: Float,
        viewH: Float,
        referenceViewW: Float = 1080f,
        verticalStretch: Float = 1.0f
    ): NormalizedRect {
        val safeW = viewW.coerceAtLeast(320f)
        val safeH = viewH.coerceAtLeast(480f)
        val densityScale = safeW / referenceViewW.coerceAtLeast(320f)

        val baseWidthFrac = when (clockStyle) {
            0 -> 0.54f // Tall Stack
            1 -> 0.72f // Tall Inline
            4 -> 0.62f // Editorial
            5 -> 0.66f // Split Pill
            6 -> 0.78f // iOS 26 Giant Tall
            else -> 0.66f // iOS Classic / Slanted
        }
        val baseHeightFrac = when (clockStyle) {
            0 -> 0.24f // Tall Stack is taller vertically
            1 -> 0.16f
            4 -> 0.19f
            6 -> 0.25f // Oversized tall lock clock
            else -> 0.155f
        }

        val s = clockScale.coerceIn(0.55f, 1.75f)
        val stretch = verticalStretch.coerceIn(0.85f, 2.2f)
        val wFrac = (baseWidthFrac * s).coerceIn(0.18f, 0.94f)
        val hFrac = (baseHeightFrac * s * stretch).coerceIn(0.08f, 0.62f)

        // Top anchor (~10.5% down from screen top on typical 9:20 lock screen)
        val topBaseFrac = 0.105f
        val cxFrac = (0.5f + (clockOffsetX * densityScale) / safeW).coerceIn(wFrac * 0.5f, 1f - wFrac * 0.5f)
        val topFrac = (topBaseFrac + (clockOffsetY * densityScale) / safeH).coerceIn(0.03f, 1f - hFrac)

        return NormalizedRect(
            left = (cxFrac - wFrac * 0.5f).coerceIn(0f, 1f),
            top = topFrac.coerceIn(0f, 1f),
            right = (cxFrac + wFrac * 0.5f).coerceIn(0f, 1f),
            bottom = (topFrac + hFrac).coerceIn(0f, 1f)
        )
    }

    private fun sampleClockOverlap(
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int,
        srcW: Int,
        srcH: Int,
        clockBounds: NormalizedRect,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float,
        viewportW: Float,
        viewportH: Float
    ): Pair<Float, Float> {
        val sampleCols = 24
        val sampleRows = 16
        var clockHits = 0
        var upperHalfClear = 0
        var upperHalfSamples = 0

        for (ry in 0 until sampleRows) {
            val vny = clockBounds.top + ((ry + 0.5f) / sampleRows) * clockBounds.height
            val isUpperHalf = ry < sampleRows / 2
            for (rx in 0 until sampleCols) {
                val vnx = clockBounds.left + ((rx + 0.5f) / sampleCols) * clockBounds.width
                val mapped = viewPointToBitmapNorm(
                    vx = vnx * viewportW,
                    vy = vny * viewportH,
                    viewW = viewportW,
                    viewH = viewportH,
                    bmpW = srcW,
                    bmpH = srcH,
                    cropScale = cropScale,
                    cropOffsetX = cropOffsetX,
                    cropOffsetY = cropOffsetY
                )
                val isSubject = if (mapped != null && mapped.first in 0f..1f && mapped.second in 0f..1f) {
                    val mx = (mapped.first * (maskW - 1)).roundToInt().coerceIn(0, maskW - 1)
                    val my = (mapped.second * (maskH - 1)).roundToInt().coerceIn(0, maskH - 1)
                    alphaMask[my * maskW + mx] >= 0.45f
                } else false

                if (isSubject) clockHits++
                if (isUpperHalf) {
                    upperHalfSamples++
                    if (!isSubject) upperHalfClear++
                }
            }
        }

        val overlapFrac = clockHits.toFloat() / (sampleCols * sampleRows)
        val upperClearFrac = upperHalfClear.toFloat() / max(1, upperHalfSamples)
        return overlapFrac to upperClearFrac
    }

    /**
     * Analyzes an alpha mask grid [maskW x maskH] together with current crop and clock placement,
     * computing subject silhouette extents, exact per-pixel clock overlap fraction, and actionable
     * framing recommendations when the subject sits below the clock or obscures too much of it.
     */
    fun analyzeComposition(
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int,
        srcW: Int,
        srcH: Int,
        clockStyle: Int,
        clockScale: Float,
        clockOffsetX: Float,
        clockOffsetY: Float,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float,
        viewportW: Float = 1080f,
        viewportH: Float = 2400f,
        overlapThreshold: Float = 0.5f,
        clockVerticalStretch: Float = 1.0f
    ): DepthCompositionReport {
        val emptyClock = estimateClockBoundsNorm(
            clockStyle, clockScale, clockOffsetX, clockOffsetY, viewportW, viewportH,
            verticalStretch = clockVerticalStretch
        )
        if (alphaMask.isEmpty() || maskW <= 0 || maskH <= 0 || srcW <= 0 || srcH <= 0) {
            return DepthCompositionReport(
                hasSubject = false,
                subjectBounds = NormalizedRect(0f, 0f, 0f, 0f),
                uppermostY = 1f,
                leftmostX = 1f,
                rightmostX = 0f,
                centroidX = 0.5f,
                centroidY = 0.5f,
                subjectAreaFraction = 0f,
                clockBounds = emptyClock,
                clockOverlapFraction = 0f,
                upperHalfClockClearFraction = 1f,
                suitability = CompositionSuitability.NO_SUBJECT_DETECTED,
                headline = "No foreground subject isolated",
                recommendation = "Use Refine Mask brush or re-analyze wallpaper to paint the foreground subject manually.",
                recommendedClockOffsetY = null,
                recommendedClockScale = null,
                recommendedCropScale = null,
                recommendedCropOffsetY = null,
                recommendedClockBehindSubject = false
            )
        }

        // Compute bitmap-space bounding box & centroid first
        var minX = maskW
        var minY = maskH
        var maxX = -1
        var maxY = -1
        var fgCount = 0
        var sumX = 0.0
        var sumY = 0.0

        val activeAlphaThresh = 0.35f
        for (y in 0 until maskH) {
            val rowOff = y * maskW
            for (x in 0 until maskW) {
                if (alphaMask[rowOff + x] >= activeAlphaThresh) {
                    fgCount++
                    sumX += x
                    sumY += y
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val totalPix = (maskW * maskH).coerceAtLeast(1)
        val areaFrac = fgCount.toFloat() / totalPix
        if (fgCount < max(16, (totalPix * 0.008f).toInt()) || maxX < minX || maxY < minY) {
            return DepthCompositionReport(
                hasSubject = false,
                subjectBounds = NormalizedRect(0f, 0f, 0f, 0f),
                uppermostY = 1f,
                leftmostX = 1f,
                rightmostX = 0f,
                centroidX = 0.5f,
                centroidY = 0.5f,
                subjectAreaFraction = areaFrac,
                clockBounds = emptyClock,
                clockOverlapFraction = 0f,
                upperHalfClockClearFraction = 1f,
                suitability = CompositionSuitability.NO_SUBJECT_DETECTED,
                headline = "No prominent subject detected",
                recommendation = "Use Manual Brush to mark the foreground subject or adjust Edge Refinement.",
                recommendedClockOffsetY = null,
                recommendedClockScale = null,
                recommendedCropScale = null,
                recommendedCropOffsetY = null,
                recommendedClockBehindSubject = false
            )
        }

        val bmpLeft = minX.toFloat() / maskW
        val bmpTop = minY.toFloat() / maskH
        val bmpRight = (maxX + 1).toFloat() / maskW
        val bmpBottom = (maxY + 1).toFloat() / maskH
        val bmpCx = (sumX / fgCount).toFloat() / maskW
        val bmpCy = (sumY / fgCount).toFloat() / maskH

        // Find dense visual crown (15th percentile Y) so isolated thin antennas or top noise don't stall Auto-Frame
        var accFg = 0
        val targetCrownRank = (fgCount * 0.15f).toInt().coerceAtLeast(1)
        var denseCrownRow = minY
        for (y in minY..maxY) {
            val rowOff = y * maskW
            for (x in minX..maxX) {
                if (alphaMask[rowOff + x] >= activeAlphaThresh) accFg++
            }
            if (accFg >= targetCrownRank) {
                denseCrownRow = y
                break
            }
        }
        val bmpVisualCrown = max(bmpTop, denseCrownRow.toFloat() / maskH)

        // Project subject bounding box into viewport normalized space under crop/scale/pan
        val (vLeft, vTop) = bitmapNormToViewNorm(bmpLeft, bmpTop, viewportW, viewportH, srcW, srcH, cropScale, cropOffsetX, cropOffsetY)
        val (vRight, vBottom) = bitmapNormToViewNorm(bmpRight, bmpBottom, viewportW, viewportH, srcW, srcH, cropScale, cropOffsetX, cropOffsetY)
        val (vCx, vCy) = bitmapNormToViewNorm(bmpCx, bmpCy, viewportW, viewportH, srcW, srcH, cropScale, cropOffsetX, cropOffsetY)

        val subjectViewBounds = NormalizedRect(
            left = vLeft.coerceIn(0f, 1f),
            top = vTop.coerceIn(0f, 1f),
            right = vRight.coerceIn(0f, 1f),
            bottom = vBottom.coerceIn(0f, 1f)
        )

        val (overlapFrac, upperClearFrac) = sampleClockOverlap(
            alphaMask, maskW, maskH, srcW, srcH,
            emptyClock, cropScale, cropOffsetX, cropOffsetY, viewportW, viewportH
        )
        val minIdealOverlap = (0.04f + (1f - overlapThreshold) * 0.03f).coerceIn(0.03f, 0.09f)

        val suitability: CompositionSuitability
        val headline: String
        val recommendation: String
        var recClockY: Float? = null
        var recClockScale: Float? = null
        var recCropScale: Float? = null
        var recCropOffsetY: Float? = null
        var recBehind = true

        when {
            overlapFrac > 0.58f || upperClearFrac < 0.22f -> {
                suitability = CompositionSuitability.EXCESSIVE_OCCLUSION
                headline = "Subject covers ${(overlapFrac * 100).roundToInt()}% of clock"
                recommendation = "Raise clock slightly or switch Clock Ahead of Subject so digits remain effortlessly readable."
                val targetTopShiftPx = -min(70f, ((emptyClock.bottom - subjectViewBounds.top) * viewportH * 0.14f))
                recClockY = (clockOffsetY + targetTopShiftPx).coerceIn(-85f, 380f)
                recClockScale = min(clockScale, 1.05f)
                recBehind = upperClearFrac >= 0.32f
            }
            overlapFrac < minIdealOverlap -> {
                suitability = CompositionSuitability.NO_NATURAL_OVERLAP
                val subjTopPct = (subjectViewBounds.top * 100).roundToInt()
                headline = "Subject starts at ${subjTopPct}% height (below clock)"

                val targetScale = if (clockStyle == 0 || clockStyle == 6) max(clockScale, 1.12f) else max(clockScale, 1.18f)
                val densityScale = (viewportW / 1080f).coerceAtLeast(0.3f)

                data class Candidate(
                    val offsetY: Float,
                    val cropS: Float,
                    val cropOy: Float,
                    val overlap: Float,
                    val upperClear: Float,
                    val score: Float
                )

                val cropModes = buildList {
                    add(cropScale to cropOffsetY)
                    if (cropScale < 1.28f && subjectViewBounds.top > 0.38f) {
                        add(1.26f to (-viewportH * 0.06f).coerceIn(-240f, 240f))
                        add(1.34f to (-viewportH * 0.09f).coerceIn(-260f, 260f))
                    }
                }

                val candidates = mutableListOf<Candidate>()
                for ((cScale, cOy) in cropModes) {
                    for (step in 0..24) {
                        val candOffsetY = -40f + step * 32f
                        val candBounds = estimateClockBoundsNorm(
                            clockStyle, targetScale, clockOffsetX, candOffsetY,
                            viewportW, viewportH, verticalStretch = clockVerticalStretch
                        )
                        val (ov, uc) = sampleClockOverlap(
                            alphaMask, maskW, maskH, srcW, srcH,
                            candBounds, cScale, cropOffsetX, cOy, viewportW, viewportH
                        )
                        if (ov in minIdealOverlap..0.54f && uc >= 0.28f) {
                            // Favor sweet-spot 18-30% overlap, strong upper digit clarity, and minimal zoom disruption
                            val overlapErr = abs(ov - 0.22f)
                            val cropPenalty = if (cScale != cropScale) 0.06f else 0f
                            val score = overlapErr + (1f - uc) * 0.22f + cropPenalty
                            candidates.add(Candidate(candOffsetY, cScale, cOy, ov, uc, score))
                        }
                    }
                }

                val best = candidates.minByOrNull { it.score }
                if (best != null) {
                    recClockY = best.offsetY
                    recClockScale = targetScale
                    if (best.cropS != cropScale) {
                        recCropScale = best.cropS
                        recCropOffsetY = best.cropOy
                    }
                } else {
                    val targetCropScale = if (cropScale < 1.28f && subjectViewBounds.top > 0.40f) 1.24f else cropScale
                    val targetCropOy = if (cropScale < 1.28f && subjectViewBounds.top > 0.40f) (-viewportH * 0.06f).coerceIn(-240f, 240f) else cropOffsetY
                    val (_, projectedCrown) = bitmapNormToViewNorm(
                        bmpCx, bmpVisualCrown, viewportW, viewportH, srcW, srcH, targetCropScale, cropOffsetX, targetCropOy
                    )
                    val scaledClockHeight = (emptyClock.height * (targetScale / clockScale.coerceAtLeast(0.55f))).coerceIn(0.10f, 0.45f)
                    val desiredClockBottom = (projectedCrown.coerceIn(0.18f, 0.88f) + scaledClockHeight * 0.26f + 0.01f).coerceIn(0.28f, 0.80f)
                    val targetClockTop = (desiredClockBottom - scaledClockHeight).coerceIn(0.08f, 0.62f)
                    val deltaViewY = (targetClockTop - emptyClock.top) * viewportH
                    recClockY = (clockOffsetY + deltaViewY / densityScale).coerceIn(-60f, 720f)
                    recClockScale = targetScale
                    if (targetCropScale != cropScale) {
                        recCropScale = targetCropScale
                        recCropOffsetY = targetCropOy
                    }
                }

                recommendation = if (subjectViewBounds.top > 0.40f) {
                    "Auto-frame moves clock down & zooms slightly so the top silhouette overlaps the clock cleanly."
                } else {
                    "Shift clock or zoom slightly to overlap the subject's top edge."
                }
                recBehind = true
            }
            else -> {
                suitability = CompositionSuitability.OPTIMAL_OVERLAP
                headline = "Balanced Depth (${(overlapFrac * 100).roundToInt()}% overlap)"
                recommendation = "Subject tucks naturally over lower clock digits with clear top readability."
                recBehind = true
            }
        }

        return DepthCompositionReport(
            hasSubject = true,
            subjectBounds = subjectViewBounds,
            uppermostY = subjectViewBounds.top,
            leftmostX = subjectViewBounds.left,
            rightmostX = subjectViewBounds.right,
            centroidX = vCx.coerceIn(0f, 1f),
            centroidY = vCy.coerceIn(0f, 1f),
            subjectAreaFraction = areaFrac,
            clockBounds = emptyClock,
            clockOverlapFraction = overlapFrac,
            upperHalfClockClearFraction = upperClearFrac,
            suitability = suitability,
            headline = headline,
            recommendation = recommendation,
            recommendedClockOffsetY = recClockY,
            recommendedClockScale = recClockScale,
            recommendedCropScale = recCropScale,
            recommendedCropOffsetY = recCropOffsetY,
            recommendedClockBehindSubject = recBehind
        )
    }

    /**
     * Extracts individual subject bounding/centroid metadata from an alpha mask array.
     */
    fun computeSubjectMetrics(
        id: Int,
        label: String,
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int
    ): DetectedSubject? {
        if (alphaMask.size < maskW * maskH || maskW <= 0 || maskH <= 0) return null
        var minX = maskW
        var minY = maskH
        var maxX = -1
        var maxY = -1
        var count = 0
        var sumX = 0.0
        var sumY = 0.0

        for (y in 0 until maskH) {
            val rowOff = y * maskW
            for (x in 0 until maskW) {
                if (alphaMask[rowOff + x] >= 0.38f) {
                    count++
                    sumX += x
                    sumY += y
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        val total = max(1, maskW * maskH)
        if (count < max(16, (total * 0.006f).toInt()) || maxX < minX || maxY < minY) return null

        val l = minX.toFloat() / maskW
        val t = minY.toFloat() / maskH
        val r = (maxX + 1).toFloat() / maskW
        val b = (maxY + 1).toFloat() / maskH
        return DetectedSubject(
            id = id,
            label = label,
            boundsNorm = NormalizedRect(l, t, r, b),
            areaFraction = count.toFloat() / total,
            centroidNorm = ((sumX / count).toFloat() / maskW) to ((sumY / count).toFloat() / maskH),
            uppermostY = t,
            leftmostX = l,
            rightmostX = r,
            maskWidth = maskW,
            maskHeight = maskH,
            alphaMask = alphaMask
        )
    }

    /**
     * Downsamples foreground alpha channel from a cutout Bitmap into a lightweight FloatArray
     * for viewport occlusion sampling without allocating full-screen buffers.
     */
    fun extractAlphaMaskFromBitmap(
        cutoutBitmap: Bitmap,
        targetLongEdge: Int = 160
    ): Triple<FloatArray, Int, Int> {
        val w = cutoutBitmap.width.coerceAtLeast(1)
        val h = cutoutBitmap.height.coerceAtLeast(1)
        val longEdge = max(w, h)
        val scale = if (longEdge > targetLongEdge) targetLongEdge.toFloat() / longEdge else 1f
        val mw = (w * scale).toInt().coerceAtLeast(16)
        val mh = (h * scale).toInt().coerceAtLeast(16)
        val scaled = if (mw == w && mh == h) cutoutBitmap else Bitmap.createScaledBitmap(cutoutBitmap, mw, mh, true)
        val px = IntArray(mw * mh)
        scaled.getPixels(px, 0, mw, 0, 0, mw, mh)
        if (scaled !== cutoutBitmap && !scaled.isRecycled) scaled.recycle()
        val alpha = FloatArray(mw * mh) { i -> ((px[i] ushr 24) and 0xFF) / 255f }
        return Triple(alpha, mw, mh)
    }

    /**
     * Samples what fraction of a Home grid cell span [col, row, w, h] is obscured by the
     * foreground depth subject cutout. Allows edge grazing (<= 0.36) while catching heavy hiding.
     */
    fun sampleGridItemOcclusion(
        col: Int,
        row: Int,
        wSpan: Int,
        hSpan: Int,
        gridLeftPx: Float,
        gridTopPx: Float,
        cellWPx: Float,
        cellHPx: Float,
        viewportW: Float,
        viewportH: Float,
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int,
        srcW: Int,
        srcH: Int
    ): Float {
        if (alphaMask.isEmpty() || maskW <= 0 || maskH <= 0 || cellWPx <= 1f || cellHPx <= 1f) return 0f
        val left = gridLeftPx + col * cellWPx
        val top = gridTopPx + row * cellHPx
        val right = left + wSpan * cellWPx
        val bottom = top + hSpan * cellHPx

        val sampleCols = (wSpan * 4).coerceIn(4, 12)
        val sampleRows = (hSpan * 4).coerceIn(4, 12)
        var hits = 0
        var total = 0
        for (ry in 0 until sampleRows) {
            val vy = top + ((ry + 0.5f) / sampleRows) * (bottom - top)
            for (rx in 0 until sampleCols) {
                val vx = left + ((rx + 0.5f) / sampleCols) * (right - left)
                total++
                val mapped = viewPointToBitmapNorm(
                    vx = vx,
                    vy = vy,
                    viewW = viewportW,
                    viewH = viewportH,
                    bmpW = srcW,
                    bmpH = srcH,
                    cropScale = 1f,
                    cropOffsetX = 0f,
                    cropOffsetY = 0f
                ) ?: continue
                if (mapped.first in 0f..1f && mapped.second in 0f..1f) {
                    val mx = (mapped.first * (maskW - 1)).roundToInt().coerceIn(0, maskW - 1)
                    val my = (mapped.second * (maskH - 1)).roundToInt().coerceIn(0, maskH - 1)
                    if (alphaMask[my * maskW + mx] >= 0.42f) hits++
                }
            }
        }
        return if (total > 0) hits.toFloat() / total else 0f
    }

    data class HomeAutoArrangeResult(
        val items: List<HomeItem>,
        val relocatedCount: Int,
        val requiredPages: Int
    )

    /**
     * AI Auto-Arrange: ensures Home Screen apps, folders, search bar, and widgets are never buried
     * behind the depth-effect foreground layer so they disappear. Subtle artistic edge overlap
     * (<= [maxAllowedOcclusion], default 36%) is permitted; items exceeding that threshold are
     * relocated collision-free to the clearest available grid slot (same page first, then next page).
     */
    fun autoArrangeHomeItemsForDepth(
        items: List<HomeItem>,
        gridCols: Int,
        gridRows: Int,
        currentPages: Int,
        gridLeftPx: Float,
        gridTopPx: Float,
        cellWPx: Float,
        cellHPx: Float,
        viewportW: Float,
        viewportH: Float,
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int,
        srcW: Int,
        srcH: Int,
        maxAllowedOcclusion: Float = 0.36f
    ): HomeAutoArrangeResult {
        if (items.isEmpty() || alphaMask.isEmpty() || gridCols <= 0 || gridRows <= 0) {
            return HomeAutoArrangeResult(items, 0, currentPages.coerceAtLeast(1))
        }

        val maxPages = 8
        val working = items.toMutableList()
        var relocated = 0

        fun cellFree(page: Int, col: Int, row: Int, w: Int, h: Int, ignoreId: String): Boolean {
            if (col < 0 || row < 0 || col + w > gridCols || row + h > gridRows) return false
            return working.none { other ->
                other.id != ignoreId && other.page == page &&
                    col < other.col + other.w && other.col < col + w &&
                    row < other.row + other.h && other.row < row + h
            }
        }

        // Precompute single-cell occlusion grid once so multi-span slot searches stay O(1) per candidate
        val cellOcc = Array(gridRows) { r ->
            FloatArray(gridCols) { c ->
                sampleGridItemOcclusion(
                    col = c, row = r, wSpan = 1, hSpan = 1,
                    gridLeftPx = gridLeftPx, gridTopPx = gridTopPx,
                    cellWPx = cellWPx, cellHPx = cellHPx,
                    viewportW = viewportW, viewportH = viewportH,
                    alphaMask = alphaMask, maskW = maskW, maskH = maskH,
                    srcW = srcW, srcH = srcH
                )
            }
        }

        fun spanOcclusion(col: Int, row: Int, w: Int, h: Int): Float {
            var sum = 0f
            var cnt = 0
            for (rr in row until min(gridRows, row + h)) {
                for (cc in col until min(gridCols, col + w)) {
                    sum += cellOcc[rr][cc]
                    cnt++
                }
            }
            return if (cnt > 0) sum / cnt else 0f
        }

        // Process larger items (widgets/search bar) first, then folders, then 1x1 apps
        val processOrder = working.indices.sortedByDescending { working[it].w * working[it].h }
        for (ix in processOrder) {
            val item = working[ix]
            val clampedW = item.w.coerceIn(1, gridCols)
            val clampedH = item.h.coerceIn(1, gridRows)
            val curOcc = spanOcclusion(item.col, item.row, clampedW, clampedH)
            if (curOcc <= maxAllowedOcclusion) continue

            var bestPage = item.page
            var bestCol = item.col
            var bestRow = item.row
            var bestOcc = curOcc
            var found = false

            // 1) Try clearest free slot on same page first
            val maxC = (gridCols - clampedW).coerceAtLeast(0)
            val maxR = (gridRows - clampedH).coerceAtLeast(0)
            for (r in 0..maxR) {
                for (c in 0..maxC) {
                    if (!cellFree(item.page, c, r, clampedW, clampedH, item.id)) continue
                    val occ = spanOcclusion(c, r, clampedW, clampedH)
                    if (occ < bestOcc - 0.04f && (!found || occ < bestOcc)) {
                        bestOcc = occ
                        bestPage = item.page
                        bestCol = c
                        bestRow = r
                        found = true
                    }
                }
            }

            // 2) If same page still overly occluded, inspect other existing pages or allocate next page
            if (!found || bestOcc > maxAllowedOcclusion) {
                val searchPages = (0 until max(currentPages, working.maxOf { it.page + 1 }).coerceAtMost(maxPages))
                for (p in searchPages) {
                    if (p == item.page) continue
                    for (r in 0..maxR) {
                        for (c in 0..maxC) {
                            if (!cellFree(p, c, r, clampedW, clampedH, item.id)) continue
                            val occ = spanOcclusion(c, r, clampedW, clampedH)
                            if (occ < bestOcc - 0.04f && occ <= maxAllowedOcclusion) {
                                bestOcc = occ
                                bestPage = p
                                bestCol = c
                                bestRow = r
                                found = true
                            }
                        }
                    }
                }
            }

            if (found && (bestPage != item.page || bestCol != item.col || bestRow != item.row)) {
                working[ix] = item.copy(page = bestPage, col = bestCol, row = bestRow)
                relocated++
            }
        }

        val maxPage = working.maxOfOrNull { it.page + 1 } ?: 1
        return HomeAutoArrangeResult(
            items = working,
            relocatedCount = relocated,
            requiredPages = max(currentPages, maxPage).coerceAtLeast(1)
        )
    }
}
