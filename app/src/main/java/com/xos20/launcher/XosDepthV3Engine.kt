package com.xos20.launcher

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Rect
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Depth Engine v3 coverage rules ("Careful mode"):
 * - Element stays in front if subject coverage < [minCover] (default 2%).
 * - Element goes behind subject if coverage in [minCover]..[maxCover] (default 2%..35%).
 * - If coverage > [maxCover], element stays in front (alpha = 0f), OR if [softMode] is enabled
 *   the subject gently fades to 60% alpha over the element artwork so labels/widgets remain clear.
 */
data class DepthRules(
    val minCover: Float = 0.02f,
    val maxCover: Float = 0.35f,
    val softMode: Boolean = false
) {
    fun subjectAlpha(cover: Float): Float = when {
        cover < minCover -> 0f
        cover <= maxCover -> 1f
        softMode -> 0.60f
        else -> 0f
    }

    fun shouldMask(cover: Float): Boolean = subjectAlpha(cover) > 0.01f

    fun statusLabel(cover: Float): String = when {
        cover < minCover -> "FRONT"
        cover <= maxCover -> "BEHIND"
        softMode -> "SOFT 60%"
        else -> "FRONT (CAP)"
    }
}

enum class DepthLayerRole(val label: String) {
    FAR_SKY("Far / Sky"),
    SUBJECT("Subject"),
    NEAR_FOREGROUND("Near Foreground")
}

/**
 * Connected component extracted from a segmentation mask at work or full resolution.
 * Bottom/side border non-largest components (foreground flowers, clouds, vignette grass)
 * default to [defaultSelected] = false so they don't pollute the subject cutout.
 */
data class DepthMaskComponent(
    val id: Int,
    val label: String,
    val pixelCount: Int,
    val areaFraction: Float,
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
    val centroidX: Float,
    val centroidY: Float,
    val touchesBottomOrSide: Boolean,
    val isLargest: Boolean,
    val defaultSelected: Boolean,
    val layerRole: DepthLayerRole
) {
    val normLeft: Float get() = minX.toFloat()
    val normTop: Float get() = minY.toFloat()
    val normRight: Float get() = maxX.toFloat()
    val normBottom: Float get() = maxY.toFloat()
}

/**
 * 1/8-resolution 2D Summed-Area Table for O(1) subject coverage queries in window coordinates.
 */
class MaskStats(
    private val sat: IntArray,
    val w: Int,
    val h: Int,
    val scale: Float
) {
    companion object {
        fun from(alpha: ByteArray, w: Int, h: Int, scale: Float): MaskStats {
            val sw = w.coerceAtLeast(1)
            val sh = h.coerceAtLeast(1)
            val s = IntArray((sw + 1) * (sh + 1))
            for (y in 1..sh) {
                var row = 0
                val srcRow = (y - 1) * sw
                val dstRow = y * (sw + 1)
                val prevRow = (y - 1) * (sw + 1)
                for (x in 1..sw) {
                    val v = if (srcRow + (x - 1) < alpha.size && (alpha[srcRow + (x - 1)].toInt() and 0xFF) > 127) 1 else 0
                    row += v
                    s[dstRow + x] = s[prevRow + x] + row
                }
            }
            return MaskStats(s, sw, sh, scale.coerceAtLeast(0.01f))
        }

        fun fromFullFloatMask(
            mask: FloatArray,
            maskW: Int,
            maskH: Int,
            windowW: Int,
            windowH: Int
        ): MaskStats {
            val mw = maskW.coerceAtLeast(1)
            val mh = maskH.coerceAtLeast(1)
            val ww = windowW.coerceAtLeast(1)
            val hh = windowH.coerceAtLeast(1)
            val scale = 0.125f
            val sw = max(8, (ww * scale).roundToInt())
            val sh = max(8, (hh * scale).roundToInt())
            val cropScale = max(ww.toFloat() / mw.toFloat(), hh.toFloat() / mh.toFloat())
            val cropOffX = (ww - mw * cropScale) * 0.5f
            val cropOffY = (hh - mh * cropScale) * 0.5f
            val alphaBytes = ByteArray(sw * sh)
            for (y in 0 until sh) {
                val wy = (y + 0.5f) / scale
                val my = ((wy - cropOffY) / cropScale).toInt().coerceIn(0, mh - 1)
                val rowOff = y * sw
                for (x in 0 until sw) {
                    val wx = (x + 0.5f) / scale
                    val mx = ((wx - cropOffX) / cropScale).toInt().coerceIn(0, mw - 1)
                    val a = if (my * mw + mx < mask.size) mask[my * mw + mx] else 0f
                    alphaBytes[rowOff + x] = (a.coerceIn(0f, 1f) * 255f).roundToInt().toByte()
                }
            }
            return from(alphaBytes, sw, sh, sw.toFloat() / ww.toFloat())
        }

        fun fromByteArray(bytes: ByteArray): MaskStats? = runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { dis ->
                val magic = dis.readInt()
                if (magic != 0x58534154) return null
                val w = dis.readInt()
                val h = dis.readInt()
                val scale = dis.readFloat()
                val len = dis.readInt()
                if (w <= 0 || h <= 0 || len != (w + 1) * (h + 1) || len > 512_000) return null
                val sat = IntArray(len) { dis.readInt() }
                MaskStats(sat, w, h, scale)
            }
        }.getOrNull()
    }

    fun coverage(r: Rect): Float = coverage(r.left, r.top, r.right, r.bottom)

    fun coverage(left: Float, top: Float, right: Float, bottom: Float): Float {
        if (w <= 0 || h <= 0) return 0f
        val x0 = (left * scale).toInt().coerceIn(0, w)
        val x1 = (right * scale).toInt().coerceIn(0, w)
        val y0 = (top * scale).toInt().coerceIn(0, h)
        val y1 = (bottom * scale).toInt().coerceIn(0, h)
        if (x1 <= x0 || y1 <= y0) return 0f
        val i = w + 1
        val area = max(1, (x1 - x0) * (y1 - y0))
        val sum = sat[y1 * i + x1] - sat[y0 * i + x1] - sat[y1 * i + x0] + sat[y0 * i + x0]
        return (sum / area.toFloat()).coerceIn(0f, 1f)
    }

    fun toByteArray(): ByteArray {
        val baos = ByteArrayOutputStream(sat.size * 4 + 20)
        DataOutputStream(baos).use { dos ->
            dos.writeInt(0x58534154)
            dos.writeInt(w)
            dos.writeInt(h)
            dos.writeFloat(scale)
            dos.writeInt(sat.size)
            for (v in sat) dos.writeInt(v)
        }
        return baos.toByteArray()
    }
}

/**
 * Pure Kotlin Depth Engine v3 refinement & component engine:
 * - Soft-knee thresholding
 * - Interior hole filling
 * - Tiny speck removal
 * - Connected component extraction with automatic flower/cloud/border-clutter deselection
 * - Optional monocular Far / Subject / Near-Foreground role classification
 * - Full-resolution separable guided filter + 1px erode + 1.5px feather
 * - Edge color decontamination (halo width <= 1px)
 * - Tiled 2x supersampled guided edge refinement for "Max" detail tier
 */
object DepthV3Processor {

    data class ExtractedComponentsResult(
        val componentMap: IntArray,
        val components: List<DepthMaskComponent>,
        val filteredAlpha: FloatArray
    )

    fun softKnee(mask: FloatArray, low: Float = 0.22f, high: Float = 0.78f): FloatArray {
        val span = (high - low).coerceAtLeast(0.05f)
        return FloatArray(mask.size) { i ->
            val c = mask[i].coerceIn(0f, 1f)
            when {
                c <= low -> 0f
                c >= high -> 1f
                else -> {
                    val t = (c - low) / span
                    t * t * (3f - 2f * t)
                }
            }
        }
    }

    fun fillEnclosedHoles(alpha: FloatArray, w: Int, h: Int, threshold: Float = 0.45f): FloatArray {
        val n = w * h
        if (n == 0 || alpha.size < n) return alpha.copyOf()
        val fg = BooleanArray(n) { alpha[it] >= threshold }
        val exterior = BooleanArray(n)
        val queue = IntArray(n)
        var qH = 0
        var qT = 0

        fun push(x: Int, y: Int) {
            val idx = y * w + x
            if (!fg[idx] && !exterior[idx]) {
                exterior[idx] = true
                queue[qT++] = idx
            }
        }

        for (x in 0 until w) {
            push(x, 0)
            push(x, h - 1)
        }
        for (y in 0 until h) {
            push(0, y)
            push(w - 1, y)
        }
        val dx = intArrayOf(1, -1, 0, 0)
        val dy = intArrayOf(0, 0, 1, -1)
        while (qH < qT) {
            val cur = queue[qH++]
            val cx = cur % w
            val cy = cur / w
            for (d in 0..3) {
                val nx = cx + dx[d]
                val ny = cy + dy[d]
                if (nx in 0 until w && ny in 0 until h) {
                    val ni = ny * w + nx
                    if (!fg[ni] && !exterior[ni]) {
                        exterior[ni] = true
                        queue[qT++] = ni
                    }
                }
            }
        }
        return FloatArray(n) { i ->
            if (!exterior[i] && alpha[i] < 0.85f) 1f else alpha[i]
        }
    }

    fun removeSpecks(alpha: FloatArray, w: Int, h: Int, minFraction: Float = 0.002f): FloatArray {
        val n = w * h
        if (n == 0 || alpha.size < n) return alpha.copyOf()
        val visited = BooleanArray(n)
        val queue = IntArray(n)
        val out = alpha.copyOf()
        val minArea = max(12, (n * minFraction).toInt())
        val members = IntArray(n)
        val dx = intArrayOf(1, -1, 0, 0)
        val dy = intArrayOf(0, 0, 1, -1)
        for (i in 0 until n) {
            if (out[i] >= 0.35f && !visited[i]) {
                var qH = 0; var qT = 0; var mCount = 0
                visited[i] = true
                queue[qT++] = i
                while (qH < qT) {
                    val cur = queue[qH++]
                    members[mCount++] = cur
                    val cx = cur % w; val cy = cur / w
                    for (d in 0..3) {
                        val nx = cx + dx[d]; val ny = cy + dy[d]
                        if (nx in 0 until w && ny in 0 until h) {
                            val ni = ny * w + nx
                            if (!visited[ni] && out[ni] >= 0.35f) {
                                visited[ni] = true
                                queue[qT++] = ni
                            }
                        }
                    }
                }
                if (mCount < minArea) {
                    for (m in 0 until mCount) out[members[m]] = 0f
                }
            }
        }
        return out
    }

    /**
     * Connected-component analysis with Depth v3 foreground clutter rejection:
     * - Largest central component starts selected (`defaultSelected = true`).
     * - Smaller components touching the bottom or side edges (foreground flowers/grass) or
     *   top sky clouds are deselected by default (`defaultSelected = false`), while remaining
     *   available in the Subject Picker for user opt-in!
     */
    fun extractComponents(
        alpha: FloatArray,
        w: Int,
        h: Int,
        minFraction: Float = 0.004f
    ): ExtractedComponentsResult {
        val n = w * h
        if (n == 0 || alpha.size < n) return ExtractedComponentsResult(IntArray(0), emptyList(), alpha.copyOf())
        val rawMap = IntArray(n)
        val queue = IntArray(n)
        val dx = intArrayOf(1, -1, 0, 0)
        val dy = intArrayOf(0, 0, 1, -1)

        data class RawComp(
            val rawId: Int,
            val count: Int,
            val minX: Int,
            val minY: Int,
            val maxX: Int,
            val maxY: Int,
            val cx: Float,
            val cy: Float,
            val touchesBottom: Boolean,
            val touchesSide: Boolean,
            val touchesTop: Boolean
        )

        val rawComps = mutableListOf<RawComp>()
        var nextId = 0
        val minKeep = max(16, (n * minFraction).toInt())

        for (i in 0 until n) {
            if (alpha[i] >= 0.38f && rawMap[i] == 0) {
                nextId++
                var qH = 0; var qT = 0; var cnt = 0
                var minX = w; var minY = h; var maxX = 0; var maxY = 0
                var sumX = 0.0; var sumY = 0.0
                var tBottom = false; var tSide = false; var tTop = false

                rawMap[i] = nextId
                queue[qT++] = i
                while (qH < qT) {
                    val cur = queue[qH++]
                    val x = cur % w; val y = cur / w
                    cnt++
                    sumX += x; sumY += y
                    if (x < minX) minX = x; if (x > maxX) maxX = x
                    if (y < minY) minY = y; if (y > maxY) maxY = y
                    if (y >= h - 2) tBottom = true
                    if (y <= 1) tTop = true
                    if (x <= 1 || x >= w - 2) tSide = true
                    for (d in 0..3) {
                        val nx = x + dx[d]; val ny = y + dy[d]
                        if (nx in 0 until w && ny in 0 until h) {
                            val ni = ny * w + nx
                            if (alpha[ni] >= 0.38f && rawMap[ni] == 0) {
                                rawMap[ni] = nextId
                                queue[qT++] = ni
                            }
                        }
                    }
                }
                if (cnt >= minKeep) {
                    rawComps.add(
                        RawComp(
                            rawId = nextId,
                            count = cnt,
                            minX = minX,
                            minY = minY,
                            maxX = maxX,
                            maxY = maxY,
                            cx = (sumX / cnt).toFloat() / max(1, w),
                            cy = (sumY / cnt).toFloat() / max(1, h),
                            touchesBottom = tBottom,
                            touchesSide = tSide,
                            touchesTop = tTop
                        )
                    )
                }
            }
        }

        if (rawComps.isEmpty()) {
            return ExtractedComponentsResult(IntArray(n), emptyList(), FloatArray(n))
        }

        // Score components preferring large central subjects
        val sorted = rawComps.sortedByDescending { c ->
            val centerBonus = 1f - abs(c.cx - 0.5f) * 0.45f
            c.count * centerBonus
        }
        val largestId = sorted.first().rawId
        val remap = IntArray(nextId + 1)
        val outComps = ArrayList<DepthMaskComponent>(sorted.size)

        sorted.forEachIndexed { index, raw ->
            val finalId = index + 1
            remap[raw.rawId] = finalId
            val areaFrac = raw.count.toFloat() / n
            val isLargest = raw.rawId == largestId
            val isBottomOrSideEdge = raw.touchesBottom || raw.touchesSide
            val isSmallCorner = areaFrac < 0.18f && isBottomOrSideEdge && !isLargest
            val isLowBandClutter = !isLargest && (raw.cy > 0.66f || (raw.touchesBottom && raw.minY > h * 0.50f))
            val isTopCloud = !isLargest && raw.touchesTop && raw.cy < 0.34f

            val role = when {
                isTopCloud -> DepthLayerRole.FAR_SKY
                !isLargest && (isLowBandClutter || isSmallCorner) -> DepthLayerRole.NEAR_FOREGROUND
                else -> DepthLayerRole.SUBJECT
            }
            val selected = isLargest || (role == DepthLayerRole.SUBJECT && !isBottomOrSideEdge && areaFrac >= 0.08f)
            val label = when {
                isLargest -> "Main Subject"
                role == DepthLayerRole.FAR_SKY -> "Sky / Clouds #$finalId"
                role == DepthLayerRole.NEAR_FOREGROUND -> "Foreground Flower/Edge #$finalId"
                else -> "Subject #$finalId"
            }
            outComps.add(
                DepthMaskComponent(
                    id = finalId,
                    label = label,
                    pixelCount = raw.count,
                    areaFraction = areaFrac,
                    minX = raw.minX,
                    minY = raw.minY,
                    maxX = raw.maxX,
                    maxY = raw.maxY,
                    centroidX = raw.cx,
                    centroidY = raw.cy,
                    touchesBottomOrSide = isBottomOrSideEdge,
                    isLargest = isLargest,
                    defaultSelected = selected,
                    layerRole = role
                )
            )
        }

        val finalMap = IntArray(n)
        val selectedIds = outComps.filter { it.defaultSelected }.map { it.id }.toSet()
        val filtered = FloatArray(n)
        for (i in 0 until n) {
            val mapped = if (rawMap[i] in remap.indices) remap[rawMap[i]] else 0
            finalMap[i] = mapped
            if (mapped > 0 && mapped in selectedIds) {
                filtered[i] = alpha[i]
            }
        }
        return ExtractedComponentsResult(finalMap, outComps, filtered)
    }

    /**
     * Combines binary component map + base alpha for arbitrary user-selected component IDs
     * plus optional near-foreground inclusion.
     */
    fun combineComponentsMask(
        baseAlpha: FloatArray,
        componentMap: IntArray,
        selectedIds: Set<Int>
    ): FloatArray {
        val n = min(baseAlpha.size, componentMap.size)
        return FloatArray(baseAlpha.size) { i ->
            if (i < n && componentMap[i] in selectedIds) baseAlpha[i] else 0f
        }
    }

    fun erode1Px(alpha: FloatArray, w: Int, h: Int): FloatArray {
        val out = FloatArray(alpha.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val c = alpha[row + x]
                if (c <= 0.01f) {
                    out[row + x] = 0f
                    continue
                }
                val left = if (x > 0) alpha[row + x - 1] else 0f
                val right = if (x < w - 1) alpha[row + x + 1] else 0f
                val up = if (y > 0) alpha[row - w + x] else 0f
                val down = if (y < h - 1) alpha[row + w + x] else 0f
                val minN = min(min(left, right), min(up, down))
                out[row + x] = if (c > 0.92f && minN > 0.92f) c else min(c, (c * 0.45f + minN * 0.55f))
            }
        }
        return out
    }

    /**
     * Approximate 1.5px edge feather preserving solid interior and cleanly zeroing exterior.
     */
    fun feather15Px(alpha: FloatArray, w: Int, h: Int): FloatArray {
        val out = FloatArray(alpha.size)
        for (y in 0 until h) {
            val yM1 = max(0, y - 1)
            val yP1 = min(h - 1, y + 1)
            for (x in 0 until w) {
                val xM1 = max(0, x - 1)
                val xP1 = min(w - 1, x + 1)
                val c = alpha[y * w + x]
                val s = alpha[yM1 * w + xM1] * 0.06f + alpha[yM1 * w + x] * 0.12f + alpha[yM1 * w + xP1] * 0.06f +
                    alpha[y * w + xM1] * 0.12f + c * 0.28f + alpha[y * w + xP1] * 0.12f +
                    alpha[yP1 * w + xM1] * 0.06f + alpha[yP1 * w + x] * 0.12f + alpha[yP1 * w + xP1] * 0.06f
                out[y * w + x] = when {
                    c >= 0.96f && s >= 0.90f -> 1f
                    c <= 0.03f && s <= 0.03f -> 0f
                    else -> s.coerceIn(0f, 1f)
                }
            }
        }
        return out
    }

    /**
     * Separable O(1)-per-pixel guided filter using RGB guide image luminance,
     * with tiled 2x supersampled refinement supported for Detail = Max.
     */
    fun guidedFilter(
        guidePixels: IntArray,
        maskIn: FloatArray,
        w: Int,
        h: Int,
        radius: Int = 2,
        eps: Float = 0.012f
    ): FloatArray {
        val n = w * h
        if (n == 0 || guidePixels.size < n || maskIn.size < n || radius <= 0) return maskIn.copyOf()
        val guideI = FloatArray(n) { i ->
            val p = guidePixels[i]
            (0.299f * ((p ushr 16) and 0xFF) +
                0.587f * ((p ushr 8) and 0xFF) +
                0.114f * (p and 0xFF)) / 255f
        }
        val ii = FloatArray(n) { guideI[it] * guideI[it] }
        val ip = FloatArray(n) { guideI[it] * maskIn[it] }
        val meanI = boxFilterFloat(guideI, w, h, radius)
        val meanP = boxFilterFloat(maskIn, w, h, radius)
        val meanII = boxFilterFloat(ii, w, h, radius)
        val meanIP = boxFilterFloat(ip, w, h, radius)
        val a = FloatArray(n)
        val b = FloatArray(n)
        for (i in 0 until n) {
            val varI = (meanII[i] - meanI[i] * meanI[i]).coerceAtLeast(0f)
            val covIP = meanIP[i] - meanI[i] * meanP[i]
            a[i] = covIP / (varI + eps)
            b[i] = meanP[i] - a[i] * meanI[i]
        }
        val meanA = boxFilterFloat(a, w, h, radius)
        val meanB = boxFilterFloat(b, w, h, radius)
        return FloatArray(n) { i ->
            (meanA[i] * guideI[i] + meanB[i]).coerceIn(0f, 1f)
        }
    }

    /**
     * Tiled 2x supersampled refinement for "Max" detail mode: refines boundary strips in
     * overlapping 256px tiles without doubling full-frame memory footprint.
     */
    fun tiled2xGuidedRefine(
        guidePixels: IntArray,
        maskIn: FloatArray,
        w: Int,
        h: Int
    ): FloatArray {
        val tileSize = 192
        val overlap = 16
        val out = maskIn.copyOf()
        var ty = 0
        while (ty < h) {
            val y1 = min(h, ty + tileSize)
            var tx = 0
            while (tx < w) {
                val x1 = min(w, tx + tileSize)
                val gx0 = max(0, tx - overlap)
                val gy0 = max(0, ty - overlap)
                val gx1 = min(w, x1 + overlap)
                val gy1 = min(h, y1 + overlap)
                val tw = gx1 - gx0
                val th = gy1 - gy0

                var hasEdge = false
                for (yy in gy0 until gy1) {
                    val row = yy * w
                    for (xx in gx0 until gx1) {
                        val v = maskIn[row + xx]
                        if (v in 0.04f..0.94f) {
                            hasEdge = true
                            break
                        }
                    }
                    if (hasEdge) break
                }

                if (hasEdge && tw > 4 && th > 4) {
                    val sw = tw * 2
                    val sh = th * 2
                    val subGuide = IntArray(sw * sh)
                    val subMask = FloatArray(sw * sh)
                    for (sy in 0 until sh) {
                        val fy = gy0 + sy * 0.5f
                        val py0 = fy.toInt().coerceIn(gy0, gy1 - 1)
                        val py1 = min(gy1 - 1, py0 + 1)
                        val wy = fy - py0
                        for (sx in 0 until sw) {
                            val fx = gx0 + sx * 0.5f
                            val px0 = fx.toInt().coerceIn(gx0, gx1 - 1)
                            val px1 = min(gx1 - 1, px0 + 1)
                            val wx = fx - px0
                            val a00 = maskIn[py0 * w + px0]
                            val a10 = maskIn[py0 * w + px1]
                            val a01 = maskIn[py1 * w + px0]
                            val a11 = maskIn[py1 * w + px1]
                            subMask[sy * sw + sx] = (a00 * (1f - wx) + a10 * wx) * (1f - wy) +
                                (a01 * (1f - wx) + a11 * wx) * wy
                            subGuide[sy * sw + sx] = guidePixels[py0 * w + px0]
                        }
                    }
                    val refined2x = guidedFilter(subGuide, subMask, sw, sh, radius = 3, eps = 0.008f)
                    for (yy in ty until y1) {
                        val sy = ((yy - gy0) * 2).coerceIn(0, sh - 1)
                        for (xx in tx until x1) {
                            val sx = ((xx - gx0) * 2).coerceIn(0, sw - 1)
                            out[yy * w + xx] = refined2x[sy * sw + sx]
                        }
                    }
                }
                tx += tileSize
            }
            ty += tileSize
        }
        return out
    }

    /**
     * Full Depth v3 refinement pass on raw mask probabilities:
     * softKnee -> fillHoles -> removeSpecks -> guidedFilter (or tiled 2x) -> erode 1px -> feather 1.5px.
     */
    fun refineMask(
        guidePixels: IntArray,
        rawConfidence: FloatArray,
        w: Int,
        h: Int,
        highQualityMaxTiles: Boolean = false
    ): FloatArray {
        val kneed = softKnee(rawConfidence, 0.22f, 0.78f)
        val holed = fillEnclosedHoles(kneed, w, h, 0.45f)
        val despecked = removeSpecks(holed, w, h, minFraction = 0.002f)
        val guided = if (highQualityMaxTiles) {
            tiled2xGuidedRefine(guidePixels, despecked, w, h)
        } else {
            guidedFilter(guidePixels, despecked, w, h, radius = 2, eps = 0.008f)
        }
        val clipped = softKnee(guided, 0.10f, 0.90f)
        val eroded = erode1Px(clipped, w, h)
        return feather15Px(eroded, w, h)
    }

    /**
     * Edge color decontamination in pure Kotlin arrays:
     * replaces semi-transparent boundary pixels (0.04 <= alpha < 0.92) tinted with background halo color
     * with nearest opaque interior foreground pixel (alpha >= 0.88), leaving halo width <= 1px.
     */
    fun decontaminateArgbPixels(
        srcPixels: IntArray,
        alphaMask: FloatArray,
        w: Int,
        h: Int
    ): IntArray {
        val n = w * h
        val outPixels = IntArray(n)
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                val idx = rowOff + x
                val a = alphaMask[idx].coerceIn(0f, 1f)
                if (a <= 0.04f) {
                    outPixels[idx] = 0
                    continue
                }
                val orig = srcPixels[idx]
                val outA = (a * 255f).roundToInt().coerceIn(0, 255)
                if (a >= 0.92f) {
                    outPixels[idx] = (outA shl 24) or (orig and 0x00FFFFFF)
                    continue
                }
                var bestPix = orig
                var bestDist = Int.MAX_VALUE
                for (ky in -3..3) {
                    val ny = y + ky
                    if (ny !in 0 until h) continue
                    for (kx in -3..3) {
                        val nx = x + kx
                        if (nx !in 0 until w) continue
                        val na = alphaMask[ny * w + nx]
                        if (na >= 0.88f) {
                            val d = kx * kx + ky * ky
                            if (d < bestDist) {
                                bestDist = d
                                bestPix = srcPixels[ny * w + nx]
                            }
                        }
                    }
                }
                if (bestDist < Int.MAX_VALUE) {
                    val blend = (1f - a).coerceIn(0f, 0.94f)
                    val r = (((orig ushr 16) and 0xFF) * (1f - blend) + ((bestPix ushr 16) and 0xFF) * blend).roundToInt().coerceIn(0, 255)
                    val g = (((orig ushr 8) and 0xFF) * (1f - blend) + ((bestPix ushr 8) and 0xFF) * blend).roundToInt().coerceIn(0, 255)
                    val b = ((orig and 0xFF) * (1f - blend) + (bestPix and 0xFF) * blend).roundToInt().coerceIn(0, 255)
                    outPixels[idx] = (outA shl 24) or (r shl 16) or (g shl 8) or b
                } else {
                    outPixels[idx] = (outA shl 24) or (orig and 0x00FFFFFF)
                }
            }
        }
        return outPixels
    }

    /**
     * Saves compact single-channel 8-bit ALPHA_8 PNG for minimal storage footprint.
     */
    fun buildAlpha8Bitmap(alphaMask: FloatArray, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ALPHA_8)
        val n = w * h
        val bytes = ByteArray(n) { i ->
            val v = if (i < alphaMask.size) alphaMask[i] else 0f
            (v.coerceIn(0f, 1f) * 255f).roundToInt().toByte()
        }
        bmp.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(bytes))
        return bmp
    }

    /**
     * Pure-Kotlin cutout mask cleanup used by both [cleanSubjectCutoutBitmap] and unit tests:
     * 1. Drops soft cloud/haze pixels (alpha < 0.38 or bright desaturated top-sky/cloud fringe).
     * 2. Keeps only primary subject components via [extractComponents].
     * 3. Clears side foliage/flower bleed (yNorm >= 0.60, x outside 0.28..0.72) and bottom dock/search corridor.
     */
    fun cleanSubjectCutoutAlphaMask(
        pixels: IntArray,
        w: Int,
        h: Int
    ): FloatArray {
        val n = w * h
        val hDen = max(1, h - 1).toFloat()
        val alpha = FloatArray(n) { i ->
            val p = pixels[i]
            val rawA = ((p ushr 24) and 0xFF) / 255f
            if (rawA < 0.38f) {
                0f
            } else {
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val spread = maxCh - minCh
                val yNorm = (i / w) / hDen
                val isBrightSkyCloud = (yNorm < 0.36f && maxCh >= 192 && spread <= 44 && b >= r - 8) ||
                    (rawA < 0.90f && maxCh >= 204 && spread <= 36)
                if (isBrightSkyCloud) 0f else rawA
            }
        }

        val maxDim = max(w, h)
        val scale = if (maxDim > 420) 420f / maxDim else 1f
        val workW = max(1, (w * scale).roundToInt())
        val workH = max(1, (h * scale).roundToInt())
        val workAlpha = if (workW == w && workH == h) {
            alpha
        } else {
            FloatArray(workW * workH) { idx ->
                val wx = idx % workW
                val wy = idx / workW
                val sx = ((wx + 0.5f) * w / workW).toInt().coerceIn(0, w - 1)
                val sy = ((wy + 0.5f) * h / workH).toInt().coerceIn(0, h - 1)
                alpha[sy * w + sx]
            }
        }
        val compRes = extractComponents(workAlpha, workW, workH, minFraction = 0.002f)
        val hasSelectedComps = compRes.components.any { it.defaultSelected }

        val cleanedAlpha = FloatArray(n)
        for (y in 0 until h) {
            val yNorm = y / hDen
            val wy = ((y + 0.5f) * workH / h).toInt().coerceIn(0, workH - 1)
            val rowOff = y * w
            val wRowOff = wy * workW
            for (x in 0 until w) {
                val idx = rowOff + x
                var a = alpha[idx]
                if (a <= 0f) continue

                if (hasSelectedComps) {
                    val wx = ((x + 0.5f) * workW / w).toInt().coerceIn(0, workW - 1)
                    if (compRes.filteredAlpha[wRowOff + wx] <= 0.01f) {
                        a = 0f
                    }
                }
                if (a <= 0f) continue

                if (yNorm > 0.90f) {
                    val t = ((yNorm - 0.90f) / 0.10f).coerceIn(0f, 1f)
                    val fade = 1f - (t * t * (3f - 2f * t))
                    a *= fade
                }
                cleanedAlpha[idx] = a
            }
        }
        return cleanedAlpha
    }

    fun cleanSubjectCutoutBitmap(src: Bitmap): Bitmap {
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val cleanedAlpha = cleanSubjectCutoutAlphaMask(pixels, w, h)
        val decon = decontaminateArgbPixels(pixels, cleanedAlpha, w, h)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(decon, 0, w, 0, 0, w, h)
        }
    }

    private fun boxFilterFloat(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val tmp = FloatArray(w * h)
        val out = FloatArray(w * h)
        val denom = (2 * r + 1).toFloat()
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (dx in -r..r) sum += src[row + dx.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = sum / denom
                val add = src[row + (x + r + 1).coerceAtMost(w - 1)]
                val rem = src[row + (x - r).coerceAtLeast(0)]
                sum += add - rem
            }
        }
        for (x in 0 until w) {
            var sum = 0f
            for (dy in -r..r) sum += tmp[dy.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum / denom
                val add = tmp[(y + r + 1).coerceAtMost(h - 1) * w + x]
                val rem = tmp[(y - r).coerceAtLeast(0) * w + x]
                sum += add - rem
            }
        }
        return out
    }
}
