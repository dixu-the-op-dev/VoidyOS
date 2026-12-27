package com.xos20.launcher

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DepthBundle(
    val cacheKey: String,
    val analysis: SegmentationAnalysisResult,
    val editedAlphaMask: FloatArray,
    val selectedSubjectIds: Set<Int>,
    val edgeRefinement: Float,
    val foregroundCutout: Bitmap,
    val reconstructedBackground: Bitmap,
    val hasManualEdits: Boolean,
    val qualityScore: DepthQualityScore = DepthQualityEvaluator.evaluate(
        alphaMask = editedAlphaMask,
        maskW = analysis.maskWidth,
        maskH = analysis.maskHeight,
        componentCount = analysis.subjects.size.coerceAtLeast(1)
    ),
    val maskStats: MaskStats? = null,
    val components: List<DepthMaskComponent> = emptyList()
)

data class DepthPipelineState(
    val stage: DepthProcessingStage = DepthProcessingStage.IDLE,
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val activeKey: String? = null
)

/**
 * Interactive brush-based alpha mask editor state with bounded compact ByteArray Undo/Redo stacks.
 * Zero dependency on Compose runtime so all painting, coordinate mapping, Undo/Redo, and
 * Reset-to-AI logic can be unit-tested deterministically.
 */
class MaskBrushEditSession(
    val maskWidth: Int,
    val maskHeight: Int,
    private val baseAiMask: FloatArray,
    initialMask: FloatArray
) {
    private val mask = initialMask.copyOf()
    private val undoStack = ArrayDeque<ByteArray>()
    private val redoStack = ArrayDeque<ByteArray>()
    private val maxHistory = 20

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val hasChangesFromAi: Boolean
        get() {
            for (i in mask.indices) {
                if (kotlin.math.abs(mask[i] - baseAiMask[i]) > 0.03f) return true
            }
            return false
        }

    fun snapshotFloatMask(): FloatArray = mask.copyOf()

    fun beginStroke() {
        if (undoStack.size >= maxHistory) undoStack.removeFirst()
        undoStack.addLast(toCompactBytes(mask))
        redoStack.clear()
    }

    fun paintPoint(normX: Float, normY: Float, radiusNorm: Float, addSubject: Boolean) {
        if (maskWidth <= 0 || maskHeight <= 0) return
        val cx = normX * (maskWidth - 1)
        val cy = normY * (maskHeight - 1)
        val radPx = max(1.5f, radiusNorm * max(maskWidth, maskHeight))
        val radSq = radPx * radPx

        val minX = (cx - radPx).toInt().coerceIn(0, maskWidth - 1)
        val maxX = ceil((cx + radPx).toDouble()).toInt().coerceIn(0, maskWidth - 1)
        val minY = (cy - radPx).toInt().coerceIn(0, maskHeight - 1)
        val maxY = ceil((cy + radPx).toDouble()).toInt().coerceIn(0, maskHeight - 1)

        for (y in minY..maxY) {
            val dy = y - cy
            val rowOff = y * maskWidth
            for (x in minX..maxX) {
                val dx = x - cx
                val dSq = dx * dx + dy * dy
                if (dSq <= radSq) {
                    val distFrac = kotlin.math.sqrt(dSq) / radPx
                    // Soft feathered brush edge (inner 65% full strength, outer 35% smooth falloff)
                    val brushStrength = if (distFrac <= 0.65f) {
                        1f
                    } else {
                        val t = ((distFrac - 0.65f) / 0.35f).coerceIn(0f, 1f)
                        1f - t * t * (3f - 2f * t)
                    }
                    val idx = rowOff + x
                    val cur = mask[idx]
                    mask[idx] = if (addSubject) {
                        max(cur, brushStrength).coerceIn(0f, 1f)
                    } else {
                        min(cur, 1f - brushStrength).coerceIn(0f, 1f)
                    }
                }
            }
        }
    }

    fun paintSegment(
        fromNormX: Float,
        fromNormY: Float,
        toNormX: Float,
        toNormY: Float,
        radiusNorm: Float,
        addSubject: Boolean
    ) {
        val dist = hypot((toNormX - fromNormX) * maskWidth, (toNormY - fromNormY) * maskHeight)
        val stepPx = max(1f, radiusNorm * max(maskWidth, maskHeight) * 0.35f)
        val steps = max(1, ceil((dist / stepPx).toDouble()).toInt().coerceAtMost(80))
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            paintPoint(
                normX = fromNormX + (toNormX - fromNormX) * t,
                normY = fromNormY + (toNormY - fromNormY) * t,
                radiusNorm = radiusNorm,
                addSubject = addSubject
            )
        }
    }

    fun undo(): Boolean {
        val prev = undoStack.removeLastOrNull() ?: return false
        if (redoStack.size >= maxHistory) redoStack.removeFirst()
        redoStack.addLast(toCompactBytes(mask))
        fromCompactBytes(prev, mask)
        return true
    }

    fun redo(): Boolean {
        val next = redoStack.removeLastOrNull() ?: return false
        if (undoStack.size >= maxHistory) undoStack.removeFirst()
        undoStack.addLast(toCompactBytes(mask))
        fromCompactBytes(next, mask)
        return true
    }

    fun resetToAiMask(): Boolean {
        beginStroke()
        System.arraycopy(baseAiMask, 0, mask, 0, min(mask.size, baseAiMask.size))
        return true
    }

    fun buildOverlayBitmap(tintColorArgb: Int = 0x8800E5FF.toInt()): Bitmap {
        val px = IntArray(maskWidth * maskHeight)
        val r = (tintColorArgb ushr 16) and 0xFF
        val g = (tintColorArgb ushr 8) and 0xFF
        val b = tintColorArgb and 0xFF
        val maxA = (tintColorArgb ushr 24) and 0xFF
        for (i in px.indices) {
            val a = (mask[i] * maxA).roundToInt().coerceIn(0, 255)
            px[i] = if (a > 6) (a shl 24) or (r shl 16) or (g shl 8) or b else 0
        }
        return Bitmap.createBitmap(px, maskWidth, maskHeight, Bitmap.Config.ARGB_8888)
    }

    private fun toCompactBytes(src: FloatArray): ByteArray =
        ByteArray(src.size) { i -> (src[i].coerceIn(0f, 1f) * 255f).roundToInt().toByte() }

    private fun fromCompactBytes(bytes: ByteArray, dst: FloatArray) {
        val n = min(bytes.size, dst.size)
        for (i in 0 until n) {
            dst[i] = (bytes[i].toInt() and 0xFF) / 255f
        }
    }
}

/**
 * Unified XOS Depth Pipeline Manager:
 * - Coordinates async segmentation with explicit stage callbacks and job cancellation on rapid changes
 * - Caches raw AI masks, user-refined masks, detected subjects, Layer A (inpainted bg), and Layer B (cutout)
 * - Prevents duplicate AI runs when only clock position, size, overlap, or intensity changes
 */
object XosDepthPipeline {

    private const val PIPELINE_VERSION = 9

    private val _state = MutableStateFlow(DepthPipelineState())
    val state: StateFlow<DepthPipelineState> = _state.asStateFlow()

    private val memoryCache = LinkedHashMap<String, DepthBundle>(4, 0.75f, true)
    private var activeJob: Job? = null
    private val pipelineHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            _state.value = DepthPipelineState(
                stage = DepthProcessingStage.FAILED,
                progress = 0f,
                errorMessage = throwable.message ?: "Depth processing stopped safely",
                activeKey = null
            )
        }
    }
    private val pipelineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + pipelineHandler)

    internal fun isLowRamDevice(ctx: Context?): Boolean {
        if (ctx == null) return false
        return try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val totalGb = mi.totalMem / (1024f * 1024f * 1024f)
            am.isLowRamDevice || totalGb in 0.1f..3.6f
        } catch (_: Throwable) {
            false
        }
    }

    internal fun maxWorkingLongEdge(ctx: Context?): Int = if (isLowRamDevice(ctx)) 960 else 1280

    internal fun safeSoftwareBitmap(source: Bitmap, maxLongEdge: Int = 1280): Bitmap? {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
        return try {
            val isHw = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                source.config == Bitmap.Config.HARDWARE
            val swBase = if (isHw) {
                source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            } else {
                source
            }
            val longEdge = max(swBase.width, swBase.height)
            if (longEdge > maxLongEdge && maxLongEdge >= 64) {
                val scale = maxLongEdge.toFloat() / longEdge.toFloat()
                val nw = max(1, (swBase.width * scale).toInt())
                val nh = max(1, (swBase.height * scale).toInt())
                val scaled = Bitmap.createScaledBitmap(swBase, nw, nh, true)
                if (swBase !== source && scaled !== swBase && !swBase.isRecycled) {
                    swBase.recycle()
                }
                scaled
            } else {
                swBase
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeFileSampled(path: String, maxLongEdge: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            val longEdge = max(bounds.outWidth, bounds.outHeight)
            while (longEdge / sample > maxLongEdge && sample < 16) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Throwable) {
            null
        }
    }

    fun computeWallpaperFingerprint(source: Bitmap, targetTag: String): String {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0 || source.isRecycled) return "${targetTag}_empty"
        val sampleBmp = safeSoftwareBitmap(source, maxLongEdge = 128) ?: return "${targetTag}_${w}x${h}_hw_v$PIPELINE_VERSION"
        return try {
            var hash = 17L
            hash = 31L * hash + w
            hash = 31L * hash + h
            val sw = sampleBmp.width
            val sh = sampleBmp.height
            val stepX = max(1, sw / 8)
            val stepY = max(1, sh / 8)
            for (y in stepY / 2 until sh step stepY) {
                for (x in stepX / 2 until sw step stepX) {
                    hash = 31L * hash + sampleBmp.getPixel(x, y).toLong()
                }
            }
            "${targetTag}_${w}x${h}_${java.lang.Long.toHexString(hash)}_v$PIPELINE_VERSION"
        } catch (_: Throwable) {
            "${targetTag}_${w}x${h}_fallback_v$PIPELINE_VERSION"
        } finally {
            if (sampleBmp !== source && !sampleBmp.isRecycled) {
                sampleBmp.recycle()
            }
        }
    }

    private fun cacheDirFor(ctx: Context, key: String): File =
        File(File(ctx.filesDir, "depth_cache"), key.replace(Regex("[^a-zA-Z0-9._-]"), "_"))

    fun getCachedBundle(ctx: Context, key: String): DepthBundle? {
        synchronized(memoryCache) {
            val mem = memoryCache[key]
            if (mem != null && !mem.foregroundCutout.isRecycled && !mem.reconstructedBackground.isRecycled) {
                return mem
            } else if (mem != null) {
                memoryCache.remove(key)
            }
        }
        return readBundleFromDisk(ctx, key)?.also { putInMemoryCache(key, it, ctx) }
    }

    private fun putInMemoryCache(key: String, bundle: DepthBundle, ctx: Context? = null) {
        val cap = if (isLowRamDevice(ctx)) 1 else 2
        synchronized(memoryCache) {
            while (memoryCache.size >= cap) {
                val oldestKey = memoryCache.keys.firstOrNull() ?: break
                if (oldestKey == key) break
                memoryCache.remove(oldestKey)
            }
            memoryCache[key] = bundle
        }
    }

    fun clearMemoryCache() {
        synchronized(memoryCache) {
            memoryCache.clear()
        }
    }

    fun clearCacheForTarget(ctx: Context, targetPrefix: String) {
        synchronized(memoryCache) {
            val iter = memoryCache.keys.iterator()
            while (iter.hasNext()) {
                if (iter.next().startsWith(targetPrefix)) iter.remove()
            }
        }
        runCatching {
            val root = File(ctx.filesDir, "depth_cache")
            root.listFiles()?.forEach { f ->
                if (f.name.startsWith(targetPrefix)) f.deleteRecursively()
            }
        }
    }

    fun cancelActive() {
        activeJob?.cancel()
        activeJob = null
    }

    fun launchAnalysis(
        @Suppress("UNUSED_PARAMETER") scope: CoroutineScope,
        ctx: Context,
        source: Bitmap,
        targetTag: String,
        edgeRefinement: Float = 0.55f,
        forceReanalyze: Boolean = false,
        onComplete: (DepthBundle?) -> Unit
    ): Job {
        activeJob?.cancel()
        val appCtx = ctx.applicationContext ?: ctx
        val job = pipelineScope.launch {
            try {
                val bundle = getOrComputeBundle(appCtx, source, targetTag, edgeRefinement, forceReanalyze)
                withContext(Dispatchers.Main) { onComplete(bundle) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _state.value = DepthPipelineState(
                    stage = DepthProcessingStage.FAILED,
                    progress = 0f,
                    errorMessage = if (t is OutOfMemoryError) "Low memory — Depth Effect paused safely" else (t.message ?: "Segmentation failed"),
                    activeKey = null
                )
                if (t is OutOfMemoryError) clearMemoryCache()
                withContext(Dispatchers.Main) { onComplete(null) }
            }
        }
        activeJob = job
        return job
    }

    suspend fun getOrComputeBundle(
        ctx: Context,
        source: Bitmap,
        targetTag: String,
        edgeRefinement: Float = 0.55f,
        forceReanalyze: Boolean = false,
        overlapAmount: Float = 0.55f,
        onStageProgress: (DepthProcessingStage, Float) -> Unit = { _, _ -> }
    ): DepthBundle = withContext(Dispatchers.Default) {
        val detailLevel = DepthDetailLevel.readPref(ctx)
        val key = computeWallpaperFingerprint(source, targetTag)

        if (!forceReanalyze) {
            getCachedBundle(ctx, key)?.let { cached ->
                if (kotlin.math.abs(cached.edgeRefinement - edgeRefinement) < 0.05f) {
                    XosRuntimeMetrics.depthQualityLabel = "${cached.qualityScore.grade} (${(cached.qualityScore.score * 100).roundToInt()}%)"
                    XosRuntimeMetrics.depthDetailTier = detailLevel.label
                    XosRuntimeMetrics.depthRoute = if (cached.analysis.usedMlKit) "ML Kit Subject Seg (${detailLevel.label})" else "Edge-Guided CV (${detailLevel.label})"
                    _state.value = DepthPipelineState(DepthProcessingStage.READY, 1f, null, key)
                    onStageProgress(DepthProcessingStage.READY, 1f)
                    return@withContext cached
                } else {
                    return@withContext rebuildLayersFromMask(
                        ctx = ctx,
                        source = source,
                        bundle = cached,
                        newAlphaMask = cached.editedAlphaMask,
                        selectedSubjectIds = cached.selectedSubjectIds,
                        edgeRefinement = edgeRefinement,
                        hasManualEdits = cached.hasManualEdits
                    )
                }
            }
        }

        _state.value = DepthPipelineState(DepthProcessingStage.ANALYZING_WALLPAPER, 0.12f, null, key)
        onStageProgress(DepthProcessingStage.ANALYZING_WALLPAPER, 0.12f)

        val maxEdge = maxWorkingLongEdge(ctx)
        val safeSource = safeSoftwareBitmap(source, maxEdge)
            ?: throw IllegalStateException("Wallpaper bitmap unavailable for depth processing")
        try {
            val (analysis, components, initialMask) = com.xos20.launcher.perf.xosTrace("xos.depth.v3.analyze") {
                val rawAnalysis = IntelligentSegmentation.analyzeWallpaper(
                    ctx = ctx,
                    source = safeSource,
                    overlapAmount = overlapAmount,
                    detailLevel = detailLevel,
                    onStage = { stage ->
                        val p = when (stage) {
                            DepthProcessingStage.ANALYZING_WALLPAPER -> 0.18f
                            DepthProcessingStage.DETECTING_SUBJECT -> 0.38f
                            DepthProcessingStage.GENERATING_MASK -> 0.58f
                            DepthProcessingStage.REFINING_EDGES -> 0.78f
                            else -> 0.85f
                        }
                        _state.value = DepthPipelineState(stage, p, null, key)
                        onStageProgress(stage, p)
                    }
                )
                val compRes = DepthV3Processor.extractComponents(
                    rawAnalysis.baseAiAlphaMask,
                    rawAnalysis.maskWidth,
                    rawAnalysis.maskHeight
                )
                val initMask = if (compRes.components.isNotEmpty()) compRes.filteredAlpha else rawAnalysis.baseAiAlphaMask.copyOf()
                Triple(rawAnalysis, compRes.components, initMask)
            }

            val defaultSelectedIds = components.filter { it.defaultSelected }.map { it.id }.toSet()

            _state.value = DepthPipelineState(DepthProcessingStage.PREPARING_LAYERS, 0.90f, null, key)
            onStageProgress(DepthProcessingStage.PREPARING_LAYERS, 0.90f)
            val layers = IntelligentSegmentation.buildLayerPair(
                source = safeSource,
                alphaMask = initialMask,
                maskW = analysis.maskWidth,
                maskH = analysis.maskHeight,
                edgeRefinement = edgeRefinement,
                inpaintBackground = true,
                maxWorkLongEdge = maxEdge
            )

            val quality = DepthQualityEvaluator.evaluate(
                alphaMask = initialMask,
                maskW = analysis.maskWidth,
                maskH = analysis.maskHeight,
                componentCount = components.size.coerceAtLeast(analysis.subjects.size).coerceAtLeast(1)
            )
            val winBounds = XosWindowMetrics.realWindowBoundsPx(ctx)
            val stats = MaskStats.fromFullFloatMask(
                mask = initialMask,
                maskW = analysis.maskWidth,
                maskH = analysis.maskHeight,
                windowW = winBounds.width.coerceAtLeast(safeSource.width),
                windowH = winBounds.height.coerceAtLeast(safeSource.height)
            )

            XosRuntimeMetrics.depthQualityLabel = "${quality.grade} (${(quality.score * 100).roundToInt()}%)"
            XosRuntimeMetrics.depthDetailTier = detailLevel.label
            XosRuntimeMetrics.depthRoute = if (analysis.usedMlKit) "Route 1: ML Kit + Guided v3 (${detailLevel.label})" else "Route 2: CV Edge + Guided v3 (${detailLevel.label})"

            val bundle = DepthBundle(
                cacheKey = key,
                analysis = analysis,
                editedAlphaMask = initialMask,
                selectedSubjectIds = defaultSelectedIds,
                edgeRefinement = edgeRefinement,
                foregroundCutout = layers.foregroundCutout,
                reconstructedBackground = layers.reconstructedBackground,
                hasManualEdits = false,
                qualityScore = quality,
                maskStats = stats,
                components = components
            )
            withContext(Dispatchers.IO) { saveBundleToDisk(ctx, bundle) }
            putInMemoryCache(key, bundle, ctx)
            _state.value = DepthPipelineState(DepthProcessingStage.READY, 1f, null, key)
            onStageProgress(DepthProcessingStage.READY, 1f)
            bundle
        } finally {
            if (safeSource !== source && !safeSource.isRecycled) {
                safeSource.recycle()
            }
        }
    }

    /**
     * Rebuilds Layer A + Layer B from an edited mask or subject selection WITHOUT re-running AI inference!
     */
    suspend fun rebuildLayersFromMask(
        ctx: Context,
        source: Bitmap,
        bundle: DepthBundle,
        newAlphaMask: FloatArray,
        selectedSubjectIds: Set<Int>,
        edgeRefinement: Float,
        hasManualEdits: Boolean
    ): DepthBundle = withContext(Dispatchers.Default) {
        _state.value = DepthPipelineState(DepthProcessingStage.PREPARING_LAYERS, 0.88f, null, bundle.cacheKey)
        val maxEdge = maxWorkingLongEdge(ctx)
        val safeSource = safeSoftwareBitmap(source, maxEdge) ?: return@withContext bundle
        try {
            val layers = IntelligentSegmentation.buildLayerPair(
                source = safeSource,
                alphaMask = newAlphaMask,
                maskW = bundle.analysis.maskWidth,
                maskH = bundle.analysis.maskHeight,
                edgeRefinement = edgeRefinement,
                inpaintBackground = true,
                maxWorkLongEdge = maxEdge
            )
            val quality = DepthQualityEvaluator.evaluate(
                alphaMask = newAlphaMask,
                maskW = bundle.analysis.maskWidth,
                maskH = bundle.analysis.maskHeight,
                componentCount = bundle.analysis.subjects.size.coerceAtLeast(1)
            )
            XosRuntimeMetrics.depthQualityLabel = "${quality.grade} (${(quality.score * 100).roundToInt()}%)"
            val winBounds = XosWindowMetrics.realWindowBoundsPx(ctx)
            val stats = MaskStats.fromFullFloatMask(
                mask = newAlphaMask,
                maskW = bundle.analysis.maskWidth,
                maskH = bundle.analysis.maskHeight,
                windowW = winBounds.width.coerceAtLeast(safeSource.width),
                windowH = winBounds.height.coerceAtLeast(safeSource.height)
            )
            val updated = bundle.copy(
                editedAlphaMask = newAlphaMask.copyOf(),
                selectedSubjectIds = selectedSubjectIds,
                edgeRefinement = edgeRefinement,
                foregroundCutout = layers.foregroundCutout,
                reconstructedBackground = layers.reconstructedBackground,
                hasManualEdits = hasManualEdits,
                qualityScore = quality,
                maskStats = stats,
                components = bundle.components.ifEmpty {
                    DepthV3Processor.extractComponents(
                        newAlphaMask,
                        bundle.analysis.maskWidth,
                        bundle.analysis.maskHeight
                    ).components
                }
            )
            withContext(Dispatchers.IO) { saveBundleToDisk(ctx, updated) }
            putInMemoryCache(updated.cacheKey, updated, ctx)
            _state.value = DepthPipelineState(DepthProcessingStage.READY, 1f, null, updated.cacheKey)
            updated
        } finally {
            if (safeSource !== source && !safeSource.isRecycled) {
                safeSource.recycle()
            }
        }
    }

    private fun saveBundleToDisk(ctx: Context, bundle: DepthBundle) {
        try {
            val dir = cacheDirFor(ctx, bundle.cacheKey)
            if (!dir.exists()) dir.mkdirs()

            File(dir, "fg_cutout.png").outputStream().use {
                bundle.foregroundCutout.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            File(dir, "bg_clean.png").outputStream().use {
                bundle.reconstructedBackground.compress(Bitmap.CompressFormat.JPEG, 92, it)
            }
            val a8 = DepthV3Processor.buildAlpha8Bitmap(
                bundle.editedAlphaMask,
                bundle.analysis.maskWidth,
                bundle.analysis.maskHeight
            )
            File(dir, "alpha_a8.png").outputStream().use {
                a8.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            if (!a8.isRecycled) a8.recycle()
            bundle.maskStats?.let { st ->
                File(dir, "mask_stats.bin").writeBytes(st.toByteArray())
            }

            DataOutputStream(File(dir, "masks.bin").outputStream().buffered()).use { dos ->
                dos.writeInt(bundle.analysis.maskWidth)
                dos.writeInt(bundle.analysis.maskHeight)
                dos.writeInt(bundle.analysis.baseAiAlphaMask.size)
                for (v in bundle.analysis.baseAiAlphaMask) {
                    dos.writeByte((v.coerceIn(0f, 1f) * 255f).roundToInt())
                }
                for (v in bundle.editedAlphaMask) {
                    dos.writeByte((v.coerceIn(0f, 1f) * 255f).roundToInt())
                }
                dos.writeInt(bundle.analysis.subjects.size)
                for (subj in bundle.analysis.subjects) {
                    dos.writeInt(subj.id)
                    dos.writeUTF(subj.label)
                    dos.writeInt(subj.alphaMask.size)
                    for (v in subj.alphaMask) {
                        dos.writeByte((v.coerceIn(0f, 1f) * 255f).roundToInt())
                    }
                }
            }

            val meta = JSONObject()
                .put("srcW", bundle.analysis.sourceWidth)
                .put("srcH", bundle.analysis.sourceHeight)
                .put("maskW", bundle.analysis.maskWidth)
                .put("maskH", bundle.analysis.maskHeight)
                .put("usedMlKit", bundle.analysis.usedMlKit)
                .put("edgeRefinement", bundle.edgeRefinement.toDouble())
                .put("hasManualEdits", bundle.hasManualEdits)
                .put("qualityScore", bundle.qualityScore.score.toDouble())
                .put("qualityGrade", bundle.qualityScore.grade)
                .put("selectedIds", JSONArray(bundle.selectedSubjectIds.toList()))
            File(dir, "meta.json").writeText(meta.toString())
        } catch (_: Throwable) {
            // Ignore tight-storage or OOM during disk cache persist; in-memory bundle stays valid
        }
    }

    private fun readBundleFromDisk(ctx: Context, key: String): DepthBundle? {
        return try {
        val dir = cacheDirFor(ctx, key)
        val fgFile = File(dir, "fg_cutout.png")
        val bgFile = File(dir, "bg_clean.png")
        val maskFile = File(dir, "masks.bin")
        val metaFile = File(dir, "meta.json")
        if (!fgFile.exists() || !bgFile.exists() || !maskFile.exists() || !metaFile.exists()) return null

        val maxEdge = maxWorkingLongEdge(ctx)
        val meta = JSONObject(metaFile.readText())
        val fg = decodeFileSampled(fgFile.path, maxEdge) ?: return null
        val bg = decodeFileSampled(bgFile.path, maxEdge) ?: run {
            if (!fg.isRecycled) fg.recycle()
            return null
        }

        val maskW: Int
        val maskH: Int
        val baseMask: FloatArray
        val editedMask: FloatArray
        val subjects = mutableListOf<DetectedSubject>()

        DataInputStream(maskFile.inputStream().buffered()).use { dis ->
            maskW = dis.readInt()
            maskH = dis.readInt()
            val n = dis.readInt()
            if (n <= 0 || n > 2_000_000) return null
            baseMask = FloatArray(n) { (dis.readUnsignedByte()) / 255f }
            editedMask = FloatArray(n) { (dis.readUnsignedByte()) / 255f }
            val subCount = dis.readInt().coerceIn(0, 16)
            for (i in 0 until subCount) {
                val id = dis.readInt()
                val label = dis.readUTF()
                val sn = dis.readInt().coerceIn(0, 2_000_000)
                val sArr = FloatArray(sn) { (dis.readUnsignedByte()) / 255f }
                XosDepthComposition.computeSubjectMetrics(id, label, sArr, maskW, maskH)?.let { subjects.add(it) }
            }
        }

        val selArr = meta.optJSONArray("selectedIds")
        val selectedIds = HashSet<Int>()
        if (selArr != null) {
            for (i in 0 until selArr.length()) selectedIds.add(selArr.getInt(i))
        }

        val statsFile = File(dir, "mask_stats.bin")
        val stats = if (statsFile.exists()) MaskStats.fromByteArray(statsFile.readBytes()) else null
        val comps = DepthV3Processor.extractComponents(baseMask, maskW, maskH).components
        val resolvedStats = stats ?: MaskStats.fromFullFloatMask(
            editedMask, maskW, maskH,
            meta.optInt("srcW", fg.width),
            meta.optInt("srcH", fg.height)
        )

        DepthBundle(
            cacheKey = key,
            analysis = SegmentationAnalysisResult(
                sourceWidth = meta.optInt("srcW", fg.width),
                sourceHeight = meta.optInt("srcH", fg.height),
                maskWidth = maskW,
                maskHeight = maskH,
                baseAiAlphaMask = baseMask,
                subjects = subjects,
                usedMlKit = meta.optBoolean("usedMlKit", false)
            ),
            editedAlphaMask = editedMask,
            selectedSubjectIds = selectedIds,
            edgeRefinement = meta.optDouble("edgeRefinement", 0.55).toFloat(),
            foregroundCutout = fg,
            reconstructedBackground = bg,
            hasManualEdits = meta.optBoolean("hasManualEdits", false),
            maskStats = resolvedStats,
            components = comps
        )
    } catch (_: Throwable) {
        null
    }
    }
}
