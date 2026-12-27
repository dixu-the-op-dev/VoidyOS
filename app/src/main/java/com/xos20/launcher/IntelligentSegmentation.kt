package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.annotation.VisibleForTesting
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class SegmentationAnalysisResult(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val maskWidth: Int,
    val maskHeight: Int,
    val baseAiAlphaMask: FloatArray,
    val subjects: List<DetectedSubject>,
    val usedMlKit: Boolean,
    val qualityScore: DepthQualityScore = DepthQualityEvaluator.evaluate(
        baseAiAlphaMask,
        maskWidth,
        maskHeight,
        subjects.size.coerceAtLeast(1)
    )
)

data class DepthLayerPair(
    val foregroundCutout: Bitmap,
    val reconstructedBackground: Bitmap
)

/**
 * Intelligent Universal Subject Segmentation Engine v4 for XOS 2.0 / 16.2.
 *
 * Pipeline:
 * 1. Primary Neural Tier: Google ML Kit Subject Segmentation up to 1280px frame with
 *    Multi-Subject detection + Foreground confidence mask + high-res (up to 600px) joint
 *    edge-guided bilateral refinement preserving hair, fur, spoilers, mirrors, and antennas.
 * 2. Upgraded CV Fallback Tier (when ML Kit GMS is unavailable/offline or returns blank):
 *    High-res (up to 560px) Multi-Cue Perceptual + Local Texture Contrast + Wet-Reflection/Shadow
 *    Suppression + Geodesic Dijkstra + 2-Pass Mini-GrabCut Color Model + Enclosed Hole-Filling +
 *    Multi-Component Subject Extraction.
 * 3. Strict Layer A / Layer B Separation:
 *    - Layer B: Foreground color-decontaminated RGBA cutout (eliminates bright/dark halos).
 *    - Layer A: Boundary-inpainted reconstructed background preventing ghosting during 3D parallax.
 */
object IntelligentSegmentation {

    private val segmenter by lazy {
        runCatching {
            val subjectResultOpts = SubjectSegmenterOptions.SubjectResultOptions.Builder()
                .enableConfidenceMask()
                .build()
            val options = SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .enableForegroundConfidenceMask()
                .enableMultipleSubjects(subjectResultOpts)
                .build()
            SubjectSegmentation.getClient(options)
        }.getOrNull()
    }

    /**
     * Backward-compatible convenience API returning foreground cutout bitmap at [source] resolution.
     */
    suspend fun extractSubject(
        ctx: Context,
        source: Bitmap,
        overlapAmount: Float = 0.55f
    ): Bitmap {
        val analysis = analyzeWallpaper(ctx, source, overlapAmount)
        return buildLayerPair(
            source = source,
            alphaMask = analysis.baseAiAlphaMask,
            maskW = analysis.maskWidth,
            maskH = analysis.maskHeight,
            edgeRefinement = 0.55f,
            inpaintBackground = false
        ).foregroundCutout
    }

    /**
     * Full multi-stage analysis returning high-resolution AI alpha mask + individual subjects list.
     */
    suspend fun analyzeWallpaper(
        ctx: Context,
        source: Bitmap,
        overlapAmount: Float = 0.55f,
        detailLevel: DepthDetailLevel = DepthDetailLevel.readPref(ctx),
        onStage: (DepthProcessingStage) -> Unit = {}
    ): SegmentationAnalysisResult = withContext(Dispatchers.Default) {
        coroutineContext.ensureActive()
        onStage(DepthProcessingStage.ANALYZING_WALLPAPER)

        val maxMlEdge = if (XosDepthPipeline.isLowRamDevice(ctx)) 768 else 1024
        val safeSrc = XosDepthPipeline.safeSoftwareBitmap(source, maxMlEdge)
            ?: return@withContext SegmentationAnalysisResult(
                sourceWidth = source.width.coerceAtLeast(1),
                sourceHeight = source.height.coerceAtLeast(1),
                maskWidth = 32,
                maskHeight = 32,
                baseAiAlphaMask = FloatArray(32 * 32),
                subjects = emptyList(),
                usedMlKit = false
            )
        try {
            val mlKitAnalysis = try {
                segmenter?.let { seg ->
                    coroutineContext.ensureActive()
                    onStage(DepthProcessingStage.DETECTING_SUBJECT)
                    val image = InputImage.fromBitmap(safeSrc, 0)
                    val result = seg.process(image).await()
                    coroutineContext.ensureActive()
                    onStage(DepthProcessingStage.GENERATING_MASK)
                    buildMlKitAnalysis(safeSrc, safeSrc, result, detailLevel)
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }

            if (mlKitAnalysis != null && mlKitAnalysis.subjects.isNotEmpty()) {
                onStage(DepthProcessingStage.REFINING_EDGES)
                return@withContext mlKitAnalysis
            }

            coroutineContext.ensureActive()
            onStage(DepthProcessingStage.DETECTING_SUBJECT)
            analyzeFallback(safeSrc, overlapAmount, detailLevel, onStage)
        } finally {
            if (safeSrc !== source && !safeSrc.isRecycled) {
                safeSrc.recycle()
            }
        }
    }

    private fun buildMlKitAnalysis(
        source: Bitmap,
        mlInput: Bitmap,
        result: com.google.mlkit.vision.segmentation.subject.SubjectSegmentationResult,
        detailLevel: DepthDetailLevel = DepthDetailLevel.MEDIUM
    ): SegmentationAnalysisResult? {
        val fgMaskBuf = result.foregroundConfidenceMask
        val fgBmp = result.foregroundBitmap
        val rawW = mlInput.width.coerceAtLeast(1)
        val rawH = mlInput.height.coerceAtLeast(1)

        // Work at configured Detail tier resolution (480 / 768 / 1280)
        val maxWorkLong = detailLevel.maxWorkLongEdge
        val scale = if (max(rawW, rawH) > maxWorkLong) maxWorkLong.toFloat() / max(rawW, rawH) else 1f
        val workW = max(32, (rawW * scale).toInt())
        val workH = max(32, (rawH * scale).toInt())

        val rawAlpha: FloatArray = when {
            fgMaskBuf != null && fgMaskBuf.remaining() >= rawW * rawH -> {
                val arr = FloatArray(rawW * rawH)
                fgMaskBuf.rewind()
                fgMaskBuf.get(arr)
                val cleaned = FloatArray(arr.size)
                var fgCnt = 0
                for (i in arr.indices) {
                    val c = arr[i].coerceIn(0f, 1f)
                    // Soft knee centered around 0.50 confidence threshold
                    val v = when {
                        c <= 0.24f -> 0f
                        c >= 0.76f -> 1f
                        else -> {
                            val t = (c - 0.24f) / (0.76f - 0.24f)
                            t * t * (3f - 2f * t)
                        }
                    }
                    if (v >= 0.5f) fgCnt++
                    cleaned[i] = v
                }
                val cov = fgCnt.toFloat() / max(1, arr.size)
                if (cov < 0.01f || cov > 0.96f) return null
                resampleFloatGrid(cleaned, rawW, rawH, workW, workH)
            }
            fgBmp != null && !isBitmapBlank(fgBmp) -> {
                val scaledFg = Bitmap.createScaledBitmap(fgBmp, workW, workH, true)
                val px = IntArray(workW * workH)
                scaledFg.getPixels(px, 0, workW, 0, 0, workW, workH)
                if (!scaledFg.isRecycled) scaledFg.recycle()
                FloatArray(workW * workH) { ((px[it] ushr 24) and 0xFF) / 255f }
            }
            else -> return null
        }

        val guideBmp = if (mlInput.width == workW && mlInput.height == workH) {
            mlInput
        } else {
            Bitmap.createScaledBitmap(mlInput, workW, workH, true)
        }
        val guidePx = IntArray(workW * workH)
        guideBmp.getPixels(guidePx, 0, workW, 0, 0, workW, workH)
        if (guideBmp !== mlInput && !guideBmp.isRecycled) guideBmp.recycle()

        // Morph close + DepthV3Processor refinement (full-res guided filter / 2x tiled for Max, 1px erode, 1.5px feather)
        val binMask = BooleanArray(rawAlpha.size) { rawAlpha[it] >= 0.5f }
        val closedMask = erodeBool(dilateBool(binMask, workW, workH, 1), workW, workH, 1)
        val openedMask = dilateBool(erodeBool(closedMask, workW, workH, 1), workW, workH, 1)
        val morphAlpha = FloatArray(rawAlpha.size) { i ->
            when {
                openedMask[i] && rawAlpha[i] < 0.5f -> 0.85f
                !openedMask[i] && rawAlpha[i] >= 0.5f -> 0.15f
                else -> rawAlpha[i]
            }
        }
        val refinedRaw = DepthV3Processor.refineMask(
            guidePixels = guidePx,
            rawConfidence = morphAlpha,
            w = workW,
            h = workH,
            highQualityMaxTiles = (detailLevel == DepthDetailLevel.HIGH)
        )
        val compExtracted = DepthV3Processor.extractComponents(refinedRaw, workW, workH)
        val refinedCombined = if (compExtracted.components.isNotEmpty()) compExtracted.filteredAlpha else refinedRaw

        // Parse ML Kit individual subjects into workW x workH masks for Multi-Subject Selection
        val subjectsList = mutableListOf<DetectedSubject>()
        val rawSubjects = runCatching { result.subjects }.getOrNull().orEmpty()
        rawSubjects.forEachIndexed { idx, subj ->
            val subMaskBuf = runCatching { subj.confidenceMask }.getOrNull()
            val sx = subj.startX
            val sy = subj.startY
            val sw = subj.width
            val sh = subj.height
            if (subMaskBuf != null && sw > 0 && sh > 0 && subMaskBuf.remaining() >= sw * sh) {
                val subArr = FloatArray(sw * sh)
                subMaskBuf.rewind()
                subMaskBuf.get(subArr)
                val fullSub = FloatArray(rawW * rawH)
                for (yy in 0 until sh) {
                    val dy = sy + yy
                    if (dy !in 0 until rawH) continue
                    for (xx in 0 until sw) {
                        val dx = sx + xx
                        if (dx !in 0 until rawW) continue
                        val c = subArr[yy * sw + xx].coerceIn(0f, 1f)
                        fullSub[dy * rawW + dx] = when {
                            c <= 0.28f -> 0f
                            c >= 0.76f -> 1f
                            else -> {
                                val t = (c - 0.28f) / (0.76f - 0.28f)
                                t * t * (3f - 2f * t)
                            }
                        }
                    }
                }
                val workSub = resampleFloatGrid(fullSub, rawW, rawH, workW, workH)
                val refinedSub = jointBilateralRefine(guidePx, workSub, workW, workH, passes = 2, strength = 0.72f)
                XosDepthComposition.computeSubjectMetrics(
                    id = idx + 1,
                    label = "Subject ${idx + 1}",
                    alphaMask = refinedSub,
                    maskW = workW,
                    maskH = workH
                )?.let { subjectsList.add(it) }
            }
        }

        if (subjectsList.isEmpty()) {
            XosDepthComposition.computeSubjectMetrics(
                id = 1,
                label = "Primary Subject",
                alphaMask = refinedCombined,
                maskW = workW,
                maskH = workH
            )?.let { subjectsList.add(it) }
        }

        val sortedSubjects = subjectsList.sortedByDescending { it.areaFraction }
        return SegmentationAnalysisResult(
            sourceWidth = source.width,
            sourceHeight = source.height,
            maskWidth = workW,
            maskHeight = workH,
            baseAiAlphaMask = refinedCombined,
            subjects = sortedSubjects,
            usedMlKit = true,
            qualityScore = DepthQualityEvaluator.evaluate(
                alphaMask = refinedCombined,
                maskW = workW,
                maskH = workH,
                componentCount = sortedSubjects.size.coerceAtLeast(1)
            )
        )
    }

    /**
     * Combines masks for selected subject IDs cleanly. If [selectedIds] is empty, uses [baseAiAlphaMask].
     */
    fun combineSelectedSubjectMasks(
        analysis: SegmentationAnalysisResult,
        selectedIds: Set<Int>
    ): FloatArray {
        if (selectedIds.isEmpty() || analysis.subjects.isEmpty()) {
            return analysis.baseAiAlphaMask.copyOf()
        }
        val chosen = analysis.subjects.filter { it.id in selectedIds }
        if (chosen.isEmpty()) return analysis.baseAiAlphaMask.copyOf()
        val combined = FloatArray(analysis.maskWidth * analysis.maskHeight)
        for (subj in chosen) {
            if (subj.alphaMask.size == combined.size) {
                for (i in combined.indices) {
                    if (subj.alphaMask[i] > combined[i]) combined[i] = subj.alphaMask[i]
                }
            }
        }
        return combined
    }

    /**
     * Builds strictly synchronized Layer B (decontaminated foreground cutout) and Layer A
     * (perimeter-inpainted background removing the subject silhouette edge so 3D parallax tilt
     * never causes double-ghosting).
     */
    fun buildLayerPair(
        source: Bitmap,
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int,
        edgeRefinement: Float = 0.55f,
        inpaintBackground: Boolean = true,
        maxWorkLongEdge: Int = 1280
    ): DepthLayerPair {
        val workSrc = XosDepthPipeline.safeSoftwareBitmap(source, maxWorkLongEdge.coerceIn(480, 1440))
            ?: throw IllegalStateException("Depth layer source bitmap unavailable")
        try {
            val refinedMask = applyEdgeRefinementCurve(alphaMask, edgeRefinement)
            val fgBitmap = compositeAlphaWithDecontamination(workSrc, refinedMask, maskW, maskH)
            val bgBitmap = if (inpaintBackground) {
                reconstructBackgroundLayer(workSrc, refinedMask, maskW, maskH)
            } else {
                workSrc.copy(Bitmap.Config.ARGB_8888, false) ?: workSrc
            }
            return DepthLayerPair(foregroundCutout = fgBitmap, reconstructedBackground = bgBitmap)
        } finally {
            if (workSrc !== source && !workSrc.isRecycled) {
                workSrc.recycle()
            }
        }
    }

    private fun applyEdgeRefinementCurve(alphaMask: FloatArray, edgeRefinement: Float): FloatArray {
        val strength = edgeRefinement.coerceIn(0f, 1f)
        if (abs(strength - 0.5f) < 0.04f) return alphaMask
        // Lower refinement -> softer feather; higher refinement -> tighter, crisper cutoff
        val low = (0.04f + strength * 0.24f).coerceIn(0.02f, 0.35f)
        val high = (0.96f - strength * 0.20f).coerceIn(0.65f, 0.98f)
        val span = (high - low).coerceAtLeast(0.15f)
        return FloatArray(alphaMask.size) { i ->
            val a = alphaMask[i]
            when {
                a <= low -> 0f
                a >= high -> 1f
                else -> ((a - low) / span).coerceIn(0f, 1f)
            }
        }
    }

    private fun isBitmapBlank(bmp: Bitmap): Boolean {
        val sw = XosDepthPipeline.safeSoftwareBitmap(bmp, 128) ?: return true
        return try {
            val sampleSize = 16
            val stepX = max(1, sw.width / sampleSize)
            val stepY = max(1, sw.height / sampleSize)
            var opaqueCount = 0
            var transparentCount = 0
            for (y in 0 until sw.height step stepY) {
                for (x in 0 until sw.width step stepX) {
                    val a = sw.getPixel(x, y) ushr 24
                    if (a > 36) opaqueCount++ else transparentCount++
                }
            }
            opaqueCount < 4 || transparentCount < 4
        } catch (_: Throwable) {
            true
        } finally {
            if (sw !== bmp && !sw.isRecycled) sw.recycle()
        }
    }

    @VisibleForTesting
    internal fun extractCutoutFallbackForTest(source: Bitmap): Bitmap {
        val res = analyzeFallback(source, 0.55f, DepthDetailLevel.MEDIUM) {}
        return buildLayerPair(
            source = source,
            alphaMask = res.baseAiAlphaMask,
            maskW = res.maskWidth,
            maskH = res.maskHeight,
            edgeRefinement = 0.55f,
            inpaintBackground = false
        ).foregroundCutout
    }

    @VisibleForTesting
    internal fun analyzeFallbackForTest(source: Bitmap): SegmentationAnalysisResult =
        analyzeFallback(source, 0.55f, DepthDetailLevel.MEDIUM) {}

    private fun analyzeFallback(
        source: Bitmap,
        overlapAmount: Float,
        detailLevel: DepthDetailLevel = DepthDetailLevel.MEDIUM,
        onStage: (DepthProcessingStage) -> Unit
    ): SegmentationAnalysisResult {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)

        val maxLong = detailLevel.maxWorkLongEdge.coerceIn(480, 960)
        val longEdge = max(w, h)
        val scale = if (longEdge > maxLong) maxLong.toFloat() / longEdge else 1f
        val sw = (w * scale).toInt().coerceAtLeast(24)
        val sh = (h * scale).toInt().coerceAtLeast(24)
        val small = if (w == sw && h == sh) source else Bitmap.createScaledBitmap(source, sw, sh, true)
        val nPix = sw * sh
        val pixels = IntArray(nPix)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        if (small !== source && !small.isRecycled) small.recycle()

        val lArr = FloatArray(nPix)
        val aArr = FloatArray(nPix)
        val bArr = FloatArray(nPix)
        val chromaArr = FloatArray(nPix)
        for (i in 0 until nPix) {
            val p = pixels[i]
            val r = AndroidColor.red(p).toFloat()
            val g = AndroidColor.green(p).toFloat()
            val bl = AndroidColor.blue(p).toFloat()
            val l = 0.299f * r + 0.587f * g + 0.114f * bl
            val a = (r - g) * 0.866f
            val b = (0.5f * (r + g) - bl) * 0.816f
            lArr[i] = l
            aArr[i] = a
            bArr[i] = b
            chromaArr[i] = sqrt(a * a + b * b)
        }

        // Contour edge energy + local texture energy (boosts dark-on-dark fine structure visibility)
        val edgeEnergy = FloatArray(nPix)
        val textureEnergy = FloatArray(nPix)
        for (y in 1 until sh - 1) {
            val rowOff = y * sw
            for (x in 1 until sw - 1) {
                val idx = rowOff + x
                val gx = abs(lArr[idx + 1] - lArr[idx - 1]) +
                    0.55f * (abs(aArr[idx + 1] - aArr[idx - 1]) + abs(bArr[idx + 1] - bArr[idx - 1]))
                val gy = abs(lArr[idx + sw] - lArr[idx - sw]) +
                    0.55f * (abs(aArr[idx + sw] - aArr[idx - sw]) + abs(bArr[idx + sw] - bArr[idx - sw]))
                val e = ((gx + gy) / 80f).coerceIn(0f, 1.9f)
                edgeEnergy[idx] = e
            }
        }
        for (y in 2 until sh - 2) {
            val rowOff = y * sw
            for (x in 2 until sw - 2) {
                val idx = rowOff + x
                var sumE = 0f
                for (ky in -1..1) {
                    val kr = (y + ky) * sw
                    for (kx in -1..1) {
                        sumE += edgeEnergy[kr + x + kx]
                    }
                }
                textureEnergy[idx] = (sumE / 9f).coerceIn(0f, 1.2f)
            }
        }

        // 1. Border background palette extraction
        // Sample upper perimeter (top 10% for sky/cloud gradients), upper sides (top 45%), and bottom corners
        val borderBandX = max(2, sw / 18)
        val borderBandY = max(3, sh / 10)
        val maxClusters = 18
        val clusterL = FloatArray(maxClusters)
        val clusterA = FloatArray(maxClusters)
        val clusterB = FloatArray(maxClusters)
        val clusterCount = IntArray(maxClusters)
        var numClusters = 0
        var totalBorderSamples = 0
        var highBrightFlatSamples = 0
        var darkFlatSamples = 0
        var borderMinL = 255f
        var borderMaxL = 0f

        fun addBorderSample(idx: Int) {
            if (edgeEnergy[idx] > 0.48f) return
            totalBorderSamples++
            val pl = lArr[idx]
            val pa = aArr[idx]
            val pb = bArr[idx]
            if (pl < borderMinL) borderMinL = pl
            if (pl > borderMaxL) borderMaxL = pl
            if (pl > 205f && chromaArr[idx] < 24f) highBrightFlatSamples++
            if (pl < 58f && chromaArr[idx] < 22f) darkFlatSamples++

            var bestIdx = -1
            var bestDist = Float.MAX_VALUE
            for (c in 0 until numClusters) {
                val dl = pl - clusterL[c]
                val da = pa - clusterA[c]
                val db = pb - clusterB[c]
                val dist = sqrt(dl * dl * 0.65f + da * da + db * db)
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = c
                }
            }
            if (bestIdx >= 0 && bestDist < 18f) {
                val n = clusterCount[bestIdx].toFloat()
                clusterL[bestIdx] = (clusterL[bestIdx] * n + pl) / (n + 1f)
                clusterA[bestIdx] = (clusterA[bestIdx] * n + pa) / (n + 1f)
                clusterB[bestIdx] = (clusterB[bestIdx] * n + pb) / (n + 1f)
                clusterCount[bestIdx]++
            } else if (numClusters < maxClusters) {
                clusterL[numClusters] = pl
                clusterA[numClusters] = pa
                clusterB[numClusters] = pb
                clusterCount[numClusters] = 1
                numClusters++
            }
        }

        for (y in 0 until sh step 2) {
            for (x in 0 until sw step 2) {
                val onTop = y < borderBandY
                val onUpperLeft = x < borderBandX && y < (sh * 0.45f).toInt()
                val onUpperRight = x >= sw - borderBandX && y < (sh * 0.45f).toInt()
                val onCleanLowerSide = (x < max(2, sw / 36) || x >= sw - max(2, sw / 36)) &&
                    y in (sh * 0.45f).toInt() until (sh * 0.76f).toInt() &&
                    edgeEnergy[y * sw + x] < 0.22f
                val onBottomBand = y >= sh - max(2, sh / 16) && (x < sw / 5 || x >= sw * 4 / 5)
                if (onTop || onUpperLeft || onUpperRight || onCleanLowerSide || onBottomBand) {
                    addBorderSample(y * sw + x)
                }
            }
        }

        // Smooth top-down column continuity map: suppresses natural vertical sky/backdrop gradients
        // until a genuine edge boundary is hit.
        val skyContinuous = FloatArray(nPix)
        for (x in 0 until sw) {
            var cont = if (edgeEnergy[x] < 0.20f) 1f else 0f
            skyContinuous[x] = cont
            for (y in 1 until (sh * 0.62f).toInt()) {
                val cur = y * sw + x
                val prev = (y - 1) * sw + x
                val dl = abs(lArr[cur] - lArr[prev])
                val da = abs(aArr[cur] - aArr[prev])
                val db = abs(bArr[cur] - bArr[prev])
                val step = sqrt(dl * dl * 0.6f + da * da + db * db)
                cont = if (step < 8.5f && edgeEnergy[cur] < 0.22f) {
                    (cont * 0.985f).coerceAtLeast(0f)
                } else {
                    cont * 0.20f
                }
                skyContinuous[cur] = cont
            }
        }

        val minFreq = max(2, (totalBorderSamples * 0.018f).toInt())
        val validClusterCount = IntArray(maxClusters)
        var validClusters = 0
        for (c in 0 until numClusters) {
            if (clusterCount[c] >= minFreq || numClusters <= 2) {
                validClusterCount[validClusters++] = c
            }
        }
        val isLightStudioBackdrop = totalBorderSamples > 0 && (highBrightFlatSamples.toFloat() / totalBorderSamples) > 0.46f
        val isDarkMoodyBackdrop = totalBorderSamples > 0 && (darkFlatSamples.toFloat() / totalBorderSamples) > 0.42f
        val borderSpread = (borderMaxL - borderMinL).coerceAtLeast(0f)
        val isUltraUniformDark = isDarkMoodyBackdrop && borderSpread < 8f

        // 2. Color + texture novelty score relative to background clusters
        onStage(DepthProcessingStage.GENERATING_MASK)
        val novelty = FloatArray(nPix)
        for (y in 0 until sh) {
            val rowOff = y * sw
            for (x in 0 until sw) {
                val idx = rowOff + x
                val pl = lArr[idx]
                val pa = aArr[idx]
                val pb = bArr[idx]
                var minDist = Float.MAX_VALUE
                for (vc in 0 until validClusters) {
                    val c = validClusterCount[vc]
                    val dl = pl - clusterL[c]
                    val da = pa - clusterA[c]
                    val db = pb - clusterB[c]
                    val d = sqrt(dl * dl * 0.72f + da * da * 1.15f + db * db * 1.15f)
                    if (d < minDist) minDist = d
                }

                // Studio light floor shadow suppression (prevents floor drop shadows merging)
                val studioShadowDamp = if (isLightStudioBackdrop && chromaArr[idx] < 16f && pl in 150f..255f && y > sh * 0.55f) {
                    0.32f
                } else 1f

                // Wet asphalt / specular puddle suppression in bottom 30% when dark backdrop has shimmer/reflections
                val inBottomWetBand = isDarkMoodyBackdrop && y > sh * 0.695f && chromaArr[idx] < 24f
                val wetFloorDamp = if (inBottomWetBand && textureEnergy[idx] < 0.62f) 0.22f else 1f
                val skyGradientDamp = (1f - skyContinuous[idx] * 0.65f).coerceIn(0.32f, 1f)

                val baseThreshDist = if (isUltraUniformDark) 5f else 11f
                val contrastSens = if (isUltraUniformDark) 13f else if (isDarkMoodyBackdrop) 34f else 44f
                val colorScore = (((minDist - baseThreshDist) / contrastSens) * studioShadowDamp * wetFloorDamp * skyGradientDamp).coerceIn(0f, 1.5f)
                val inMidSubjectZone = y > sh * 0.28f && y < sh * 0.77f
                val darkTextureBoost = if (isDarkMoodyBackdrop && inMidSubjectZone && textureEnergy[idx] > 0.16f && (minDist > baseThreshDist + 4f || chromaArr[idx] > 18f)) {
                    textureEnergy[idx] * (if (isUltraUniformDark) 0.58f else 0.24f)
                } else 0f
                novelty[idx] = ((colorScore + max(0f, edgeEnergy[idx] - 0.08f) * 0.34f + darkTextureBoost) * wetFloorDamp).coerceIn(0f, 1.6f)
            }
        }

        // 3. Adaptive spatial foreground centroid from high-novelty pixels (weighted away from top ceiling & bottom puddles)
        var sumW = 0f
        var sumCx = 0f
        var sumCy = 0f
        for (y in 0 until sh) {
            val bandWeight = when {
                y < sh * 0.15f -> 0.35f
                y > sh * 0.80f -> 0.25f
                else -> 1.0f
            }
            for (x in 0 until sw) {
                val nov = novelty[y * sw + x]
                val wPix = if (nov > 0.45f) nov * bandWeight else 0f
                if (wPix > 0f) {
                    sumW += wPix
                    sumCx += x * wPix
                    sumCy += y * wPix
                }
            }
        }
        val subjCx = if (sumW > 12f) (sumCx / sumW).coerceIn(sw * 0.20f, sw * 0.80f) else sw * 0.5f
        val subjCy = if (sumW > 12f) (sumCy / sumW).coerceIn(sh * 0.22f, sh * 0.76f) else sh * 0.54f

        // 4. Min-Heap Dijkstra Geodesic Barrier seeded along exterior boundary
        val bgCost = FloatArray(nPix) { Float.MAX_VALUE }
        val settled = BooleanArray(nPix)
        val heapIdx = IntArray(nPix * 2)
        val heapDist = FloatArray(nPix * 2)
        var heapSize = 0

        fun heapPush(pixIdx: Int, cost: Float) {
            if (heapSize >= heapIdx.size) return
            var i = heapSize++
            while (i > 0) {
                val p = (i - 1) ushr 1
                if (heapDist[p] <= cost) break
                heapIdx[i] = heapIdx[p]
                heapDist[i] = heapDist[p]
                i = p
            }
            heapIdx[i] = pixIdx
            heapDist[i] = cost
        }

        fun heapPop(): Int {
            val top = heapIdx[0]
            val lastIdx = heapIdx[--heapSize]
            val lastDist = heapDist[heapSize]
            var i = 0
            while (true) {
                val left = (i shl 1) + 1
                if (left >= heapSize) break
                val right = left + 1
                val smallest = if (right < heapSize && heapDist[right] < heapDist[left]) right else left
                if (lastDist <= heapDist[smallest]) break
                heapIdx[i] = heapIdx[smallest]
                heapDist[i] = heapDist[smallest]
                i = smallest
            }
            if (heapSize > 0) {
                heapIdx[i] = lastIdx
                heapDist[i] = lastDist
            }
            return top
        }

        fun seed(x: Int, y: Int, initialCost: Float) {
            val idx = y * sw + x
            if (initialCost < bgCost[idx]) {
                bgCost[idx] = initialCost
                heapPush(idx, initialCost)
            }
        }

        for (x in 0 until sw) {
            seed(x, 0, 0f)
            seed(x, sh - 1, 0.01f)
        }
        for (y in 0 until sh) {
            seed(0, y, if (y in (sh * 0.46f).toInt()..(sh * 0.78f).toInt()) 0.06f else 0f)
            seed(sw - 1, y, if (y in (sh * 0.46f).toInt()..(sh * 0.78f).toInt()) 0.06f else 0f)
        }

        val dx4 = intArrayOf(1, -1, 0, 0)
        val dy4 = intArrayOf(0, 0, 1, -1)
        val jumpScale = if (isDarkMoodyBackdrop) 32f else 44f
        val maxGeoCost = 5.5f
        while (heapSize > 0) {
            val cIdx = heapPop()
            if (settled[cIdx]) continue
            settled[cIdx] = true
            val curCost = bgCost[cIdx]
            if (curCost > maxGeoCost) continue

            val cx = cIdx % sw
            val cy = cIdx / sw
            for (dir in 0..3) {
                val nx = cx + dx4[dir]
                val ny = cy + dy4[dir]
                if (nx in 0 until sw && ny in 0 until sh) {
                    val nIdx = ny * sw + nx
                    if (settled[nIdx]) continue
                    val dl = abs(lArr[nIdx] - lArr[cIdx])
                    val da = abs(aArr[nIdx] - aArr[cIdx])
                    val db = abs(bArr[nIdx] - bArr[cIdx])
                    val rawStepColor = sqrt(dl * dl * 0.55f + da * da + db * db)
                    val stepJump = max(0f, rawStepColor - 5.5f) / jumpScale
                    val edgeTerm = max(0f, edgeEnergy[nIdx] - 0.14f) * 0.48f
                    val novTerm = max(0f, novelty[nIdx] - 0.22f) * 0.045f
                    val floorPassFactor = if (isDarkMoodyBackdrop && ny > sh * 0.76f && chromaArr[nIdx] < 24f) 0.28f else 1f
                    val stepCost = 0.0008f + (stepJump * 0.85f + edgeTerm + novTerm) * floorPassFactor
                    val nextCost = curCost + stepCost
                    if (nextCost < bgCost[nIdx] && nextCost <= maxGeoCost) {
                        bgCost[nIdx] = nextCost
                        heapPush(nIdx, nextCost)
                    }
                }
            }
        }

        // 5. Pass 1 Soft Score -> Confident FG/BG trimap for 2-Pass Mini-GrabCut Color Refinement
        val scorePass1 = FloatArray(nPix)
        val thresh = 0.52f - overlapAmount * 0.11f
        for (y in 0 until sh) {
            for (x in 0 until sw) {
                val idx = y * sw + x
                if (x == 0 || x == sw - 1 || y == 0 || y == sh - 1) {
                    scorePass1[idx] = 0f
                    continue
                }
                val ndx = (x - subjCx) / (sw * 0.56f)
                val ndy = (y - subjCy) / (sh * 0.58f)
                val spatialBoost = (1.16f - sqrt(ndx * ndx + ndy * ndy)).coerceIn(0.42f, 1.24f)
                val geodesicFg = if (bgCost[idx] == Float.MAX_VALUE) 1.55f else (bgCost[idx] / 1.15f).coerceIn(0f, 1.55f)
                // Prevent isolated geodesic barriers (e.g. horizontal beams/arches) from promoting verified background-matching pixels
                val novGate = (novelty[idx] / 0.24f).coerceIn(0.10f, 1.0f)
                val gatedGeo = geodesicFg * novGate
                val wetScoreDamp = if (isDarkMoodyBackdrop && y > sh * 0.70f && chromaArr[idx] < 26f) 0.30f else 1f
                scorePass1[idx] = ((gatedGeo * 0.52f + novelty[idx] * 0.48f) * (0.78f + 0.28f * spatialBoost) * wetScoreDamp)
            }
        }

        // Confident FG palette (up to 12 centroids)
        val fgClusterL = FloatArray(12)
        val fgClusterA = FloatArray(12)
        val fgClusterB = FloatArray(12)
        val fgClusterN = IntArray(12)
        var numFgClusters = 0
        for (y in 2 until sh - 2 step 3) {
            for (x in 2 until sw - 2 step 3) {
                val idx = y * sw + x
                if (scorePass1[idx] > 0.76f) {
                    val pl = lArr[idx]; val pa = aArr[idx]; val pb = bArr[idx]
                    var best = -1; var bestD = Float.MAX_VALUE
                    for (c in 0 until numFgClusters) {
                        val d = sqrt((pl - fgClusterL[c]).let { it * it * 0.55f } + (pa - fgClusterA[c]).let { it * it } + (pb - fgClusterB[c]).let { it * it })
                        if (d < bestD) { bestD = d; best = c }
                    }
                    if (best >= 0 && bestD < 24f) {
                        val n = fgClusterN[best].toFloat()
                        fgClusterL[best] = (fgClusterL[best] * n + pl) / (n + 1f)
                        fgClusterA[best] = (fgClusterA[best] * n + pa) / (n + 1f)
                        fgClusterB[best] = (fgClusterB[best] * n + pb) / (n + 1f)
                        fgClusterN[best]++
                    } else if (numFgClusters < 12) {
                        fgClusterL[numFgClusters] = pl
                        fgClusterA[numFgClusters] = pa
                        fgClusterB[numFgClusters] = pb
                        fgClusterN[numFgClusters] = 1
                        numFgClusters++
                    }
                }
            }
        }

        // Refine ambiguous boundary pixels via FG-vs-BG color likelihood + geodesic score
        val fgBinary = BooleanArray(nPix)
        for (y in 0 until sh) {
            for (x in 0 until sw) {
                val idx = y * sw + x
                val s1 = scorePass1[idx]
                val wetLowSatBlock = isDarkMoodyBackdrop && y > sh * 0.78f && chromaArr[idx] < 24f && edgeEnergy[idx] < 0.55f
                fgBinary[idx] = when {
                    wetLowSatBlock && s1 < 0.70f -> false
                    s1 >= 0.74f -> true
                    bgCost[idx] != Float.MAX_VALUE && bgCost[idx] >= 1.25f && s1 >= 0.48f -> true
                    s1 <= 0.24f -> false
                    numFgClusters > 0 && validClusters > 0 -> {
                        val pl = lArr[idx]; val pa = aArr[idx]; val pb = bArr[idx]
                        var dFg = Float.MAX_VALUE
                        for (c in 0 until numFgClusters) {
                            val d = sqrt((pl - fgClusterL[c]).let { it * it * 0.6f } + (pa - fgClusterA[c]).let { it * it } + (pb - fgClusterB[c]).let { it * it })
                            if (d < dFg) dFg = d
                        }
                        var dBg = Float.MAX_VALUE
                        for (vc in 0 until validClusters) {
                            val c = validClusterCount[vc]
                            val d = sqrt((pl - clusterL[c]).let { it * it * 0.6f } + (pa - clusterA[c]).let { it * it } + (pb - clusterB[c]).let { it * it })
                            if (d < dBg) dBg = d
                        }
                        val colorProb = dBg / max(1f, dFg + dBg)
                        val refinedScore = s1 * 0.64f + colorProb * 0.42f
                        refinedScore >= thresh
                    }
                    else -> s1 >= thresh
                }
            }
        }

        // Suppress monochrome background picket/typography column bands in upper/mid frame
        // (>= 4 separated narrow neutral runs spanning >= 44% width) so wall lettering doesn't fuse onto lower subjects.
        val picketLimitY = (sh * 0.55f).toInt()
        val maxSingleRunW = (sw * 0.15f).toInt().coerceAtLeast(4)
        for (y in 0 until picketLimitY) {
            val rowOff = y * sw
            var x = 0
            val runStarts = IntArray(32)
            val runEnds = IntArray(32)
            var runCnt = 0
            while (x < sw && runCnt < 32) {
                while (x < sw && !fgBinary[rowOff + x]) x++
                if (x >= sw) break
                val rs = x
                while (x < sw && fgBinary[rowOff + x]) x++
                val re = x - 1
                runStarts[runCnt] = rs
                runEnds[runCnt] = re
                runCnt++
            }
            if (runCnt >= 4) {
                val totalSpan = runEnds[runCnt - 1] - runStarts[0]
                if (totalSpan >= (sw * 0.42f).toInt()) {
                    var narrowMonochromeCount = 0
                    for (r in 0 until runCnt) {
                        val rw = runEnds[r] - runStarts[r] + 1
                        if (rw <= maxSingleRunW) {
                            var sumChroma = 0f
                            for (rx in runStarts[r]..runEnds[r]) sumChroma += chromaArr[rowOff + rx]
                            if (sumChroma / rw < 20f) narrowMonochromeCount++
                        }
                    }
                    if (narrowMonochromeCount >= 4) {
                        for (r in 0 until runCnt) {
                            val rw = runEnds[r] - runStarts[r] + 1
                            if (rw <= maxSingleRunW) {
                                var sumChroma = 0f
                                for (rx in runStarts[r]..runEnds[r]) sumChroma += chromaArr[rowOff + rx]
                                if (sumChroma / rw < 20f) {
                                    for (rx in runStarts[r]..runEnds[r]) fgBinary[rowOff + rx] = false
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Connected Component Extraction & Multi-Subject Packaging
        onStage(DepthProcessingStage.REFINING_EDGES)
        val visited = BooleanArray(nPix)
        val compLabel = IntArray(nPix)
        val bfsQueue = IntArray(nPix)
        val compAreas = ArrayList<Int>(64).apply { add(0) }
        val keepComp = ArrayList<Boolean>(64).apply { add(false) }
        var currentLabel = 0

        for (i in fgBinary.indices) {
            if (fgBinary[i] && !visited[i]) {
                currentLabel++
                var qH = 0
                var qT = 0
                bfsQueue[qT++] = i
                visited[i] = true
                compLabel[i] = currentLabel
                var area = 0
                var minDistToCenter = Float.MAX_VALUE
                var topEdgeHits = 0
                var maxPy = 0

                while (qH < qT) {
                    val cur = bfsQueue[qH++]
                    area++
                    val px = cur % sw
                    val py = cur / sw
                    if (py <= 3) topEdgeHits++
                    if (py > maxPy) maxPy = py
                    val dc = abs(px - subjCx) / sw + abs(py - subjCy) / sh
                    if (dc < minDistToCenter) minDistToCenter = dc

                    for (dir in 0..3) {
                        val nx = px + dx4[dir]
                        val ny = py + dy4[dir]
                        if (nx in 0 until sw && ny in 0 until sh) {
                            val ni = ny * sw + nx
                            if (fgBinary[ni] && !visited[ni]) {
                                visited[ni] = true
                                compLabel[ni] = currentLabel
                                bfsQueue[qT++] = ni
                            }
                        }
                    }
                }
                compAreas.add(area)
                val isCeilingSkyBlob = topEdgeHits > max(8, sw / 8) && maxPy < sh * 0.45f
                val isSalient = area >= max(28, (nPix * 0.009f).toInt()) && minDistToCenter < 0.85f && !isCeilingSkyBlob
                keepComp.add(isSalient)
            }
        }

        val cleaned = BooleanArray(nPix) { i ->
            val lbl = compLabel[i]
            lbl > 0 && lbl < keepComp.size && keepComp[lbl]
        }

        // Fill enclosed interior holes (dark tires, windshields, eyes, windows surrounded by FG)
        val holeFilled = fillEnclosedInteriorHoles(cleaned, sw, sh)

        // Morph close + Depth v3 refinement (guided filter / 2x Max tiles + 1px erode + 1.5px feather)
        val closedMask = erodeBool(dilateBool(holeFilled, sw, sh, 1), sw, sh, 1)
        val tightMask = dilateBool(erodeBool(closedMask, sw, sh, 1), sw, sh, 1)
        val rawAlpha = FloatArray(nPix) { if (tightMask[it]) 1f else 0f }

        val refinedV3 = DepthV3Processor.refineMask(
            guidePixels = pixels,
            rawConfidence = rawAlpha,
            w = sw,
            h = sh,
            highQualityMaxTiles = (detailLevel == DepthDetailLevel.HIGH)
        )
        val extracted = DepthV3Processor.extractComponents(refinedV3, sw, sh)
        val refinedAlpha = if (extracted.components.isNotEmpty()) extracted.filteredAlpha else refinedV3

        // Build individual DetectedSubject entries for multi-subject support
        val detectedSubjects = mutableListOf<DetectedSubject>()
        val salientLabels = (1..currentLabel)
            .filter { it < keepComp.size && keepComp[it] }
            .sortedByDescending { compAreas[it] }
            .take(4)

        if (salientLabels.size > 1) {
            salientLabels.forEachIndexed { idx, lbl ->
                val subAlpha = FloatArray(nPix) { i -> if (compLabel[i] == lbl) refinedAlpha[i] else 0f }
                XosDepthComposition.computeSubjectMetrics(
                    id = idx + 1,
                    label = "Subject ${idx + 1}",
                    alphaMask = subAlpha,
                    maskW = sw,
                    maskH = sh
                )?.let { detectedSubjects.add(it) }
            }
        } else {
            XosDepthComposition.computeSubjectMetrics(
                id = 1,
                label = "Primary Subject",
                alphaMask = refinedAlpha,
                maskW = sw,
                maskH = sh
            )?.let { detectedSubjects.add(it) }
        }

        return SegmentationAnalysisResult(
            sourceWidth = w,
            sourceHeight = h,
            maskWidth = sw,
            maskHeight = sh,
            baseAiAlphaMask = refinedAlpha,
            subjects = detectedSubjects,
            usedMlKit = false,
            qualityScore = DepthQualityEvaluator.evaluate(
                alphaMask = refinedAlpha,
                maskW = sw,
                maskH = sh,
                componentCount = detectedSubjects.size.coerceAtLeast(1)
            )
        )
    }

    /**
     * Keeps the largest connected component plus any secondary component >= [minFraction] of the frame.
     */
    private fun keepMajorConnectedComponents(alpha: FloatArray, w: Int, h: Int, minFraction: Float): FloatArray {
        val n = alpha.size
        val visited = BooleanArray(n)
        val queue = IntArray(n)
        val compId = IntArray(n)
        val areas = ArrayList<Int>(16).apply { add(0) }
        val dx4 = intArrayOf(1, -1, 0, 0)
        val dy4 = intArrayOf(0, 0, 1, -1)
        var label = 0
        var maxArea = 0

        for (i in 0 until n) {
            if (alpha[i] >= 0.35f && !visited[i]) {
                label++
                var qH = 0; var qT = 0; var area = 0
                visited[i] = true
                queue[qT++] = i
                compId[i] = label
                while (qH < qT) {
                    val cur = queue[qH++]
                    area++
                    val cx = cur % w; val cy = cur / w
                    for (d in 0..3) {
                        val nx = cx + dx4[d]; val ny = cy + dy4[d]
                        if (nx in 0 until w && ny in 0 until h) {
                            val ni = ny * w + nx
                            if (!visited[ni] && alpha[ni] >= 0.35f) {
                                visited[ni] = true
                                compId[ni] = label
                                queue[qT++] = ni
                            }
                        }
                    }
                }
                areas.add(area)
                if (area > maxArea) maxArea = area
            }
        }
        if (label == 0) return alpha.copyOf()
        val minArea = max(24, (n * minFraction).toInt())
        return FloatArray(n) { i ->
            val lbl = compId[i]
            if (lbl > 0 && (areas[lbl] == maxArea || areas[lbl] >= minArea)) alpha[i] else 0f
        }
    }

    /**
     * O(1) separable box-guided edge refinement using guide image luminance so fine edges
     * (hair, clothing contours) align cleanly with pixel boundaries.
     */
    private fun guidedEdgeRefine(
        guidePixels: IntArray,
        maskIn: FloatArray,
        w: Int,
        h: Int,
        radius: Int = 2,
        eps: Float = 0.015f
    ): FloatArray {
        val n = w * h
        if (n == 0 || radius <= 0) return maskIn.copyOf()
        val guideI = FloatArray(n) { i ->
            val p = guidePixels[i]
            (0.299f * AndroidColor.red(p) + 0.587f * AndroidColor.green(p) + 0.114f * AndroidColor.blue(p)) / 255f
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

    private fun boxFilterFloat(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val tmp = FloatArray(w * h)
        val out = FloatArray(w * h)
        // Horizontal pass
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (dx in -r..r) sum += src[row + dx.coerceIn(0, w - 1)]
            val denom = (2 * r + 1).toFloat()
            for (x in 0 until w) {
                tmp[row + x] = sum / denom
                val add = src[row + (x + r + 1).coerceAtMost(w - 1)]
                val rem = src[row + (x - r).coerceAtLeast(0)]
                sum += add - rem
            }
        }
        // Vertical pass
        val denom = (2 * r + 1).toFloat()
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

    private fun featherMask(alpha: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        if (radius <= 0) return alpha
        val blurred = boxFilterFloat(alpha, w, h, radius)
        return FloatArray(alpha.size) { i ->
            val a = alpha[i]
            val b = blurred[i]
            if (a > 0.92f && b > 0.92f) 1f
            else if (a < 0.05f && b < 0.05f) 0f
            else (a * 0.65f + b * 0.35f).coerceIn(0f, 1f)
        }
    }

    /**
     * Flood-fills background from image edges through non-foreground pixels; any unreachable
     * background pockets (enclosed dark interior regions like windshields/eyes) become foreground.
     */
    private fun fillEnclosedInteriorHoles(mask: BooleanArray, w: Int, h: Int): BooleanArray {
        val out = mask.copyOf()
        val exterior = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        var qH = 0
        var qT = 0

        fun tryPush(x: Int, y: Int) {
            val idx = y * w + x
            if (!mask[idx] && !exterior[idx]) {
                exterior[idx] = true
                queue[qT++] = idx
            }
        }

        for (x in 0 until w) {
            tryPush(x, 0)
            tryPush(x, h - 1)
        }
        for (y in 0 until h) {
            tryPush(0, y)
            tryPush(w - 1, y)
        }

        val dx4 = intArrayOf(1, -1, 0, 0)
        val dy4 = intArrayOf(0, 0, 1, -1)
        while (qH < qT) {
            val cur = queue[qH++]
            val cx = cur % w
            val cy = cur / w
            for (d in 0..3) {
                val nx = cx + dx4[d]
                val ny = cy + dy4[d]
                if (nx in 0 until w && ny in 0 until h) {
                    val ni = ny * w + nx
                    if (!mask[ni] && !exterior[ni]) {
                        exterior[ni] = true
                        queue[qT++] = ni
                    }
                }
            }
        }

        for (i in out.indices) {
            if (!exterior[i]) out[i] = true
        }
        return out
    }

    /**
     * Joint Bilateral Edge-Aware Mask Refinement:
     * Snaps soft alpha boundaries onto actual RGB color transitions in [guidePixels],
     * eliminating staircase aliasing while keeping thin spoilers, fur, and hair intact.
     */
    internal fun jointBilateralRefine(
        guidePixels: IntArray,
        alphaIn: FloatArray,
        w: Int,
        h: Int,
        passes: Int,
        strength: Float = 0.65f
    ): FloatArray {
        var cur = alphaIn.copyOf()
        val next = FloatArray(cur.size)
        val sigmaColor = 18f + (1f - strength.coerceIn(0f, 1f)) * 18f
        val sigmaColorSq = 2f * sigmaColor * sigmaColor

        for (pass in 0 until passes) {
            val rad = if (pass == 0 && strength >= 0.72f) 2 else 1
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val idx = y * w + x
                    val c0 = cur[idx]
                    if (x in 1 until w - 1 && y in 1 until h - 1) {
                        val allSame = (cur[idx - 1] == c0 && cur[idx + 1] == c0 && cur[idx - w] == c0 && cur[idx + w] == c0)
                        if (allSame && (c0 == 0f || c0 == 1f)) {
                            next[idx] = c0
                            continue
                        }
                    }

                    val p0 = guidePixels[idx]
                    val r0 = AndroidColor.red(p0).toFloat()
                    val g0 = AndroidColor.green(p0).toFloat()
                    val b0 = AndroidColor.blue(p0).toFloat()

                    var sumW = 0f
                    var sumA = 0f
                    for (ky in -rad..rad) {
                        val ny = (y + ky).coerceIn(0, h - 1)
                        for (kx in -rad..rad) {
                            val nx = (x + kx).coerceIn(0, w - 1)
                            val nIdx = ny * w + nx
                            val p1 = guidePixels[nIdx]
                            val dr = AndroidColor.red(p1) - r0
                            val dg = AndroidColor.green(p1) - g0
                            val db = AndroidColor.blue(p1) - b0
                            val colorDistSq = dr * dr + dg * dg + db * db
                            val distSq = kx * kx + ky * ky
                            val spatialW = when {
                                distSq == 0 -> 2.4f
                                distSq == 1 -> 1.15f
                                distSq <= 2 -> 0.75f
                                else -> 0.42f
                            }
                            val wgt = spatialW * exp(-colorDistSq / sigmaColorSq)
                            sumW += wgt
                            sumA += wgt * cur[nIdx]
                        }
                    }
                    val smoothed = if (sumW > 0f) sumA / sumW else c0
                    next[idx] = when {
                        smoothed <= 0.14f -> 0f
                        smoothed >= 0.88f -> 1f
                        else -> ((smoothed - 0.14f) / (0.88f - 0.14f)).coerceIn(0f, 1f)
                    }
                }
            }
            System.arraycopy(next, 0, cur, 0, cur.size)
        }
        return cur
    }

    private fun suppressTinyAlphaIslands(alpha: FloatArray, w: Int, h: Int, minFraction: Float): FloatArray {
        val n = alpha.size
        val visited = BooleanArray(n)
        val queue = IntArray(n)
        val out = alpha.copyOf()
        val minArea = max(16, (n * minFraction).toInt())
        val dx4 = intArrayOf(1, -1, 0, 0)
        val dy4 = intArrayOf(0, 0, 1, -1)
        val members = IntArray(n)
        for (i in 0 until n) {
            if (out[i] >= 0.35f && !visited[i]) {
                var qH = 0
                var qT = 0
                var mCount = 0
                visited[i] = true
                queue[qT++] = i
                while (qH < qT) {
                    val cur = queue[qH++]
                    members[mCount++] = cur
                    val cx = cur % w
                    val cy = cur / w
                    for (d in 0..3) {
                        val nx = cx + dx4[d]
                        val ny = cy + dy4[d]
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
                    for (m in 0 until mCount) {
                        out[members[m]] = 0f
                    }
                }
            }
        }
        return out
    }

    internal fun resampleFloatGrid(src: FloatArray, srcW: Int, srcH: Int, dstW: Int, dstH: Int): FloatArray {
        if (srcW == dstW && srcH == dstH) return src.copyOf()
        val out = FloatArray(dstW * dstH)
        val sx = (srcW - 1).toFloat() / max(1, dstW - 1)
        val sy = (srcH - 1).toFloat() / max(1, dstH - 1)
        for (y in 0 until dstH) {
            val fy = (y * sy).coerceIn(0f, (srcH - 1).toFloat())
            val y0 = fy.toInt(); val y1 = min(srcH - 1, y0 + 1); val wy = fy - y0
            for (x in 0 until dstW) {
                val fx = (x * sx).coerceIn(0f, (srcW - 1).toFloat())
                val x0 = fx.toInt(); val x1 = min(srcW - 1, x0 + 1); val wx = fx - x0
                val a00 = src[y0 * srcW + x0]; val a10 = src[y0 * srcW + x1]
                val a01 = src[y1 * srcW + x0]; val a11 = src[y1 * srcW + x1]
                out[y * dstW + x] = (a00 * (1f - wx) + a10 * wx) * (1f - wy) + (a01 * (1f - wx) + a11 * wx) * wy
            }
        }
        return out
    }

    private fun dilateBool(src: BooleanArray, w: Int, h: Int, rad: Int): BooleanArray {
        val out = BooleanArray(src.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var hit = false
                loop@ for (ky in -rad..rad) {
                    val ny = y + ky
                    if (ny !in 0 until h) continue
                    for (kx in -rad..rad) {
                        val nx = x + kx
                        if (nx in 0 until w && src[ny * w + nx]) {
                            hit = true
                            break@loop
                        }
                    }
                }
                out[y * w + x] = hit
            }
        }
        return out
    }

    private fun erodeBool(src: BooleanArray, w: Int, h: Int, rad: Int): BooleanArray {
        val out = BooleanArray(src.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var allHit = true
                loop@ for (ky in -rad..rad) {
                    val ny = y + ky
                    if (ny !in 0 until h) {
                        allHit = false; break@loop
                    }
                    for (kx in -rad..rad) {
                        val nx = x + kx
                        if (nx !in 0 until w || !src[ny * w + nx]) {
                            allHit = false
                            break@loop
                        }
                    }
                }
                out[y * w + x] = allHit
            }
        }
        return out
    }

    /**
     * Reconstructs Layer A background cleanly using Multi-Scale Pull-Push Pyramid Inpainting
     * followed by 12-pass isotropic harmonic diffusion over masked foreground pixels.
     * Eliminates 45/90-degree Voronoi collision seams during 3D parallax displacement (±24px).
     */
    internal fun reconstructBackgroundLayer(
        source: Bitmap,
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int
    ): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val outPixels = IntArray(w * h)
        source.getPixels(outPixels, 0, w, 0, 0, w, h)

        val workAlpha = resampleFloatGrid(alphaMask, maskW, maskH, maskW, maskH)
        val nMask = maskW * maskH
        val coreFg = BooleanArray(nMask) { workAlpha[it] >= 0.26f }
        // Exclude a 1px halo margin around foreground contours so edge fringe never bleeds into Layer A
        val dilatedFg = dilateBool(coreFg, maskW, maskH, 1)
        var maskBool = BooleanArray(nMask) { dilatedFg[it] || workAlpha[it] >= 0.14f }
        var seedCount = 0
        for (i in 0 until nMask) {
            if (!maskBool[i]) seedCount++
        }
        if (seedCount == 0) {
            maskBool = coreFg
            for (i in 0 until nMask) {
                if (!maskBool[i]) seedCount++
            }
        }
        if (seedCount == 0 || seedCount == nMask) {
            return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
        }

        val smallPixels = IntArray(nMask)
        val smallSrc = if (w == maskW && h == maskH) source else Bitmap.createScaledBitmap(source, maskW, maskH, true)
        smallSrc.getPixels(smallPixels, 0, maskW, 0, 0, maskW, maskH)
        if (smallSrc !== source && !smallSrc.isRecycled) smallSrc.recycle()

        // Level 0 float buffers: unmasked background seeds keep exact pixels, masked start at weight 0
        val r0 = FloatArray(nMask)
        val g0 = FloatArray(nMask)
        val b0 = FloatArray(nMask)
        val w0 = FloatArray(nMask)
        for (i in 0 until nMask) {
            if (!maskBool[i]) {
                val c = smallPixels[i]
                r0[i] = ((c ushr 16) and 0xFF).toFloat()
                g0[i] = ((c ushr 8) and 0xFF).toFloat()
                b0[i] = (c and 0xFF).toFloat()
                w0[i] = 1f
            }
        }

        // Pull phase: build multi-scale 2x downsampled Gaussian-like weighted pyramid down to <= 3px
        class PyramidLevel(
            val pw: Int,
            val ph: Int,
            val r: FloatArray,
            val g: FloatArray,
            val b: FloatArray,
            val wt: FloatArray
        )
        val levels = ArrayList<PyramidLevel>(10)
        levels.add(PyramidLevel(maskW, maskH, r0, g0, b0, w0))
        while (true) {
            val prev = levels.last()
            if (prev.pw <= 2 && prev.ph <= 2) break
            val nw = ((prev.pw + 1) ushr 1).coerceAtLeast(1)
            val nh = ((prev.ph + 1) ushr 1).coerceAtLeast(1)
            val nr = FloatArray(nw * nh)
            val ng = FloatArray(nw * nh)
            val nb = FloatArray(nw * nh)
            val nwt = FloatArray(nw * nh)
            for (y in 0 until nh) {
                val sy0 = y * 2
                val sy1 = min(prev.ph - 1, sy0 + 1)
                for (x in 0 until nw) {
                    val sx0 = x * 2
                    val sx1 = min(prev.pw - 1, sx0 + 1)
                    var sr = 0f; var sg = 0f; var sb = 0f; var sw = 0f
                    val idxs = intArrayOf(
                        sy0 * prev.pw + sx0,
                        sy0 * prev.pw + sx1,
                        sy1 * prev.pw + sx0,
                        sy1 * prev.pw + sx1
                    )
                    for (k in 0..3) {
                        val si = idxs[k]
                        val weight = prev.wt[si]
                        if (weight > 0f) {
                            sr += prev.r[si] * weight
                            sg += prev.g[si] * weight
                            sb += prev.b[si] * weight
                            sw += weight
                        }
                    }
                    val di = y * nw + x
                    if (sw > 0f) {
                        val inv = 1f / sw
                        nr[di] = sr * inv
                        ng[di] = sg * inv
                        nb[di] = sb * inv
                        nwt[di] = (sw * 0.25f).coerceAtLeast(0.05f)
                    }
                }
            }
            levels.add(PyramidLevel(nw, nh, nr, ng, nb, nwt))
            if (nw == prev.pw && nh == prev.ph) break
        }

        // Seed coarsest level if any coarse texels still have 0 weight
        val top = levels.last()
        var avgR = 0f; var avgG = 0f; var avgB = 0f; var avgCnt = 0f
        for (i in top.wt.indices) {
            if (top.wt[i] > 0f) {
                avgR += top.r[i]; avgG += top.g[i]; avgB += top.b[i]; avgCnt += 1f
            }
        }
        if (avgCnt > 0f) {
            avgR /= avgCnt; avgG /= avgCnt; avgB /= avgCnt
            for (i in top.wt.indices) {
                if (top.wt[i] <= 0f) {
                    top.r[i] = avgR; top.g[i] = avgG; top.b[i] = avgB; top.wt[i] = 1f
                }
            }
        }

        // Push phase: bilinearly propagate coarse levels back down into masked fine pixels
        for (lvl in levels.size - 2 downTo 0) {
            val fine = levels[lvl]
            val coarse = levels[lvl + 1]
            val sxScale = (coarse.pw - 1).toFloat() / max(1, fine.pw - 1)
            val syScale = (coarse.ph - 1).toFloat() / max(1, fine.ph - 1)
            for (y in 0 until fine.ph) {
                val fy = (y * syScale).coerceIn(0f, (coarse.ph - 1).toFloat())
                val y0 = fy.toInt(); val y1 = min(coarse.ph - 1, y0 + 1); val wy = fy - y0
                val iwy = 1f - wy
                val rowOff = y * fine.pw
                val cRow0 = y0 * coarse.pw
                val cRow1 = y1 * coarse.pw
                for (x in 0 until fine.pw) {
                    val idx = rowOff + x
                    if (fine.wt[idx] > 0f) continue
                    val fx = (x * sxScale).coerceIn(0f, (coarse.pw - 1).toFloat())
                    val x0 = fx.toInt(); val x1 = min(coarse.pw - 1, x0 + 1); val wx = fx - x0
                    val iwx = 1f - wx
                    val w00 = iwx * iwy; val w10 = wx * iwy; val w01 = iwx * wy; val w11 = wx * wy
                    fine.r[idx] = coarse.r[cRow0 + x0] * w00 + coarse.r[cRow0 + x1] * w10 +
                        coarse.r[cRow1 + x0] * w01 + coarse.r[cRow1 + x1] * w11
                    fine.g[idx] = coarse.g[cRow0 + x0] * w00 + coarse.g[cRow0 + x1] * w10 +
                        coarse.g[cRow1 + x0] * w01 + coarse.g[cRow1 + x1] * w11
                    fine.b[idx] = coarse.b[cRow0 + x0] * w00 + coarse.b[cRow0 + x1] * w10 +
                        coarse.b[cRow1 + x0] * w01 + coarse.b[cRow1 + x1] * w11
                    fine.wt[idx] = 1f
                }
            }
        }

        // 12-pass isotropic 9-point Laplace harmonic diffusion on masked pixels only (Dirichlet boundary pinned)
        var curR = r0
        var curG = g0
        var curB = b0
        var nxtR = r0.copyOf()
        var nxtG = g0.copyOf()
        var nxtB = b0.copyOf()
        repeat(12) {
            for (y in 0 until maskH) {
                val ym = max(0, y - 1) * maskW
                val y0 = y * maskW
                val yp = min(maskH - 1, y + 1) * maskW
                for (x in 0 until maskW) {
                    val idx = y0 + x
                    if (!maskBool[idx]) continue
                    val xm = max(0, x - 1)
                    val xp = min(maskW - 1, x + 1)
                    // 4 * cardinal + 1 * diagonal (isotropic discrete Laplacian, sum = 20)
                    val iN = ym + x; val iS = yp + x; val iW = y0 + xm; val iE = y0 + xp
                    val iNW = ym + xm; val iNE = ym + xp; val iSW = yp + xm; val iSE = yp + xp
                    nxtR[idx] = (4f * (curR[iN] + curR[iS] + curR[iW] + curR[iE]) +
                        curR[iNW] + curR[iNE] + curR[iSW] + curR[iSE]) * 0.05f
                    nxtG[idx] = (4f * (curG[iN] + curG[iS] + curG[iW] + curG[iE]) +
                        curG[iNW] + curG[iNE] + curG[iSW] + curG[iSE]) * 0.05f
                    nxtB[idx] = (4f * (curB[iN] + curB[iS] + curB[iW] + curB[iE]) +
                        curB[iNW] + curB[iNE] + curB[iSW] + curB[iSE]) * 0.05f
                }
            }
            val tr = curR; curR = nxtR; nxtR = tr
            val tg = curG; curG = nxtG; nxtG = tg
            val tb = curB; curB = nxtB; nxtB = tb
        }

        val inpaintedSmall = IntArray(nMask)
        for (i in 0 until nMask) {
            val ir = (curR[i] + 0.5f).toInt().coerceIn(0, 255)
            val ig = (curG[i] + 0.5f).toInt().coerceIn(0, 255)
            val ib = (curB[i] + 0.5f).toInt().coerceIn(0, 255)
            inpaintedSmall[i] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
        }

        // Bilinear RGB upsampling + smooth boundary blend (zero nearest-neighbor stairsteps or Voronoi seams)
        val scaleX = (maskW - 1).toFloat() / max(1, w - 1)
        val scaleY = (maskH - 1).toFloat() / max(1, h - 1)
        for (y in 0 until h) {
            val fy = (y * scaleY).coerceIn(0f, (maskH - 1).toFloat())
            val y0 = fy.toInt(); val y1 = min(maskH - 1, y0 + 1); val wy = fy - y0
            val iwy = 1f - wy
            val rowOff = y * w
            val mRow0 = y0 * maskW
            val mRow1 = y1 * maskW
            for (x in 0 until w) {
                val fx = (x * scaleX).coerceIn(0f, (maskW - 1).toFloat())
                val x0 = fx.toInt(); val x1 = min(maskW - 1, x0 + 1); val wx = fx - x0
                val iwx = 1f - wx
                val w00 = iwx * iwy; val w10 = wx * iwy; val w01 = iwx * wy; val w11 = wx * wy
                val a = workAlpha[mRow0 + x0] * w00 + workAlpha[mRow0 + x1] * w10 +
                    workAlpha[mRow1 + x0] * w01 + workAlpha[mRow1 + x1] * w11
                if (a > 0.10f) {
                    val c00 = inpaintedSmall[mRow0 + x0]
                    val c10 = inpaintedSmall[mRow0 + x1]
                    val c01 = inpaintedSmall[mRow1 + x0]
                    val c11 = inpaintedSmall[mRow1 + x1]
                    val inpR = ((c00 ushr 16) and 0xFF) * w00 + ((c10 ushr 16) and 0xFF) * w10 +
                        ((c01 ushr 16) and 0xFF) * w01 + ((c11 ushr 16) and 0xFF) * w11
                    val inpG = ((c00 ushr 8) and 0xFF) * w00 + ((c10 ushr 8) and 0xFF) * w10 +
                        ((c01 ushr 8) and 0xFF) * w01 + ((c11 ushr 8) and 0xFF) * w11
                    val inpB = (c00 and 0xFF) * w00 + (c10 and 0xFF) * w10 +
                        (c01 and 0xFF) * w01 + (c11 and 0xFF) * w11

                    val orig = outPixels[rowOff + x]
                    val rawT = ((a - 0.10f) / 0.34f).coerceIn(0f, 1f)
                    val t = rawT * rawT * (3f - 2f * rawT)
                    val r = (((orig ushr 16) and 0xFF) * (1f - t) + inpR * t).toInt().coerceIn(0, 255)
                    val g = (((orig ushr 8) and 0xFF) * (1f - t) + inpG * t).toInt().coerceIn(0, 255)
                    val b = ((orig and 0xFF) * (1f - t) + inpB * t).toInt().coerceIn(0, 255)
                    outPixels[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Composites interpolated alpha onto [source] AND performs Foreground Color Decontamination
     * on partial-alpha border pixels: eliminates bright/dark edge halos against clock digits.
     */
    private fun compositeAlphaWithDecontamination(
        source: Bitmap,
        alphaMask: FloatArray,
        sw: Int,
        sh: Int
    ): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val srcPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val fullAlpha = if (sw == w && sh == h) alphaMask else resampleFloatGrid(alphaMask, sw, sh, w, h)
        val outPixels = DepthV3Processor.decontaminateArgbPixels(srcPixels, fullAlpha, w, h)
        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
