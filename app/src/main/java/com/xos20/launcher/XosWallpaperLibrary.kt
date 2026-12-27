package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.jarvis.JarvisDatabase
import com.xos20.launcher.jarvis.WallpaperEntryEntity
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassRowBg
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Perceptual & cryptographic wallpaper identification so duplicates and re-encodes
 * are recognized immediately without re-running subject segmentation.
 */
object WallpaperId {
    fun contentHash(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun dHash(src: Bitmap): Long {
        val s = Bitmap.createScaledBitmap(src, 9, 8, true)
        var h = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                fun g(px: Int) = (AndroidColor.red(px) * 299 + AndroidColor.green(px) * 587 + AndroidColor.blue(px) * 114) / 1000
                if (g(s.getPixel(x, y)) > g(s.getPixel(x + 1, y))) h = h or (1L shl bit)
                bit++
            }
        }
        if (s !== src && !s.isRecycled) s.recycle()
        return h
    }

    fun sameImage(a: Long, b: Long): Boolean = java.lang.Long.bitCount(a xor b) <= 5
}

enum class DepthDetailLevel(val id: Int, val label: String, val maxWorkLongEdge: Int, val refinePasses: Int) {
    LOW(0, "Standard", 1024, 1),
    MEDIUM(1, "High", 1600, 2),
    HIGH(2, "Max", 2048, 3);

    companion object {
        fun fromId(id: Int): DepthDetailLevel = entries.firstOrNull { it.id == id } ?: MEDIUM

        fun readPref(ctx: Context): DepthDetailLevel {
            val sp = ctx.getSharedPreferences("xos_depth", Context.MODE_PRIVATE)
            return fromId(sp.getInt("depth_detail_tier", MEDIUM.id))
        }

        fun writePref(ctx: Context, level: DepthDetailLevel) {
            ctx.getSharedPreferences("xos_depth", Context.MODE_PRIVATE)
                .edit().putInt("depth_detail_tier", level.id).apply()
            XosRuntimeMetrics.depthDetailTier = level.label
        }
    }
}

data class DepthQualityScore(
    val score: Float,
    val areaRatio: Float,
    val edgeSharpness: Float,
    val componentCount: Int,
    val grade: String
)

object DepthQualityEvaluator {
    fun evaluate(
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int,
        componentCount: Int = 1
    ): DepthQualityScore {
        if (alphaMask.isEmpty() || maskW <= 2 || maskH <= 2) {
            return DepthQualityScore(0f, 0f, 0f, 0, "Fair")
        }
        var fg = 0
        var boundaryPixels = 0
        var crispBoundaryPixels = 0
        for (y in 1 until maskH - 1) {
            val row = y * maskW
            for (x in 1 until maskW - 1) {
                val a = alphaMask[row + x]
                if (a >= 0.5f) fg++
                val gx = abs(alphaMask[row + x + 1] - alphaMask[row + x - 1])
                val gy = abs(alphaMask[row + x + maskW] - alphaMask[row + x - maskW])
                val grad = max(gx, gy)
                if (grad > 0.14f) {
                    boundaryPixels++
                    if (grad > 0.42f) crispBoundaryPixels++
                }
            }
        }
        val total = (maskW * maskH).coerceAtLeast(1)
        val areaRatio = fg.toFloat() / total
        val areaScore = when {
            areaRatio < 0.03f || areaRatio > 0.88f -> 0.28f
            areaRatio in 0.08f..0.72f -> 1.0f
            else -> 0.72f
        }
        val edgeSharpness = if (boundaryPixels > 0) crispBoundaryPixels.toFloat() / boundaryPixels else 0f
        val compScore = when {
            componentCount <= 0 -> 0.25f
            componentCount in 1..3 -> 1.0f
            componentCount <= 6 -> 0.72f
            else -> 0.45f
        }
        val finalScore = (areaScore * 0.42f + edgeSharpness.coerceIn(0f, 1f) * 0.40f + compScore * 0.18f).coerceIn(0f, 1f)
        val grade = when {
            finalScore >= 0.76f && areaRatio in 0.05f..0.82f -> "Excellent"
            finalScore >= 0.52f && areaRatio in 0.03f..0.88f -> "Good"
            else -> "Fair"
        }
        return DepthQualityScore(
            score = finalScore,
            areaRatio = areaRatio,
            edgeSharpness = edgeSharpness,
            componentCount = componentCount,
            grade = grade
        )
    }
}

sealed interface WallpaperImportResult {
    data class AlreadyApplied(val message: String = "This image is already applied as your wallpaper.") : WallpaperImportResult
    data class ReusedFromLibrary(
        val entry: WallpaperEntryEntity,
        val bitmap: Bitmap,
        val cutout: Bitmap?,
        val bgClean: Bitmap?,
        val note: String = "Loaded from your library"
    ) : WallpaperImportResult
    data class NewSegmented(
        val entry: WallpaperEntryEntity,
        val bitmap: Bitmap,
        val cutout: Bitmap?,
        val bgClean: Bitmap?,
        val quality: DepthQualityScore
    ) : WallpaperImportResult
    data class Failed(val message: String) : WallpaperImportResult
}

object XosWallpaperLibraryRepo {

    private fun libraryRoot(ctx: Context): File =
        File(ctx.filesDir, "wallpaper_library").apply { if (!exists()) mkdirs() }

    private fun entryDir(ctx: Context, id: String): File =
        File(libraryRoot(ctx), id).apply { if (!exists()) mkdirs() }

    private fun activeMetaFile(ctx: Context, target: WallpaperTarget): File =
        when (target) {
            WallpaperTarget.LOCK -> File(ctx.filesDir, "lock_wall_identity.txt")
            else -> File(ctx.filesDir, "home_wall_identity.txt")
        }

    fun recordActiveIdentity(ctx: Context, target: WallpaperTarget, contentHash: String, dHash: Long) {
        val payload = "$contentHash|$dHash"
        if (target == WallpaperTarget.HOME || target == WallpaperTarget.BOTH) {
            runCatching { File(ctx.filesDir, "home_wall_identity.txt").writeText(payload) }
        }
        if (target == WallpaperTarget.LOCK || target == WallpaperTarget.BOTH) {
            runCatching { File(ctx.filesDir, "lock_wall_identity.txt").writeText(payload) }
        }
    }

    private fun readActiveIdentity(ctx: Context, target: WallpaperTarget): Pair<String, Long>? {
        val targets = when (target) {
            WallpaperTarget.BOTH -> listOf(WallpaperTarget.HOME, WallpaperTarget.LOCK)
            else -> listOf(target)
        }
        for (t in targets) {
            val f = activeMetaFile(ctx, t)
            if (f.exists()) {
                val parts = f.readText().trim().split("|")
                if (parts.size == 2) {
                    val dh = parts[1].toLongOrNull()
                    if (dh != null) return parts[0] to dh
                }
            }
            val wallFile = if (t == WallpaperTarget.LOCK) WallpaperStore.lockFile(ctx) else WallpaperStore.homeFile(ctx)
            if (wallFile.exists()) {
                val bytes = runCatching { wallFile.readBytes() }.getOrNull()
                val bmp = runCatching { BitmapFactory.decodeFile(wallFile.path) }.getOrNull()
                if (bytes != null && bmp != null) {
                    val ch = WallpaperId.contentHash(bytes)
                    val dh = WallpaperId.dHash(bmp)
                    if (!bmp.isRecycled) bmp.recycle()
                    recordActiveIdentity(ctx, t, ch, dh)
                    return ch to dh
                }
            }
        }
        return null
    }

    private fun isSameAsActive(ctx: Context, target: WallpaperTarget, contentHash: String, dHash: Long): Boolean {
        val targets = if (target == WallpaperTarget.BOTH) listOf(WallpaperTarget.HOME, WallpaperTarget.LOCK) else listOf(target)
        return targets.all { t ->
            val active = readActiveIdentity(ctx, t) ?: return@all false
            active.first == contentHash || WallpaperId.sameImage(active.second, dHash)
        }
    }

    private fun decodeAtMaxLongSide(bytes: ByteArray, maxLongSide: Int = 2048): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        val rawLong = max(opts.outWidth, opts.outHeight)
        if (rawLong <= 0) return null
        var sample = 1
        while (rawLong / (sample * 2) >= maxLongSide) {
            sample *= 2
        }
        return BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }

    fun observeAll(ctx: Context) = JarvisDatabase.getInstance(ctx).wallpaperLibraryDao().observeAll()

    suspend fun importUri(
        ctx: Context,
        uri: Uri,
        target: WallpaperTarget,
        runSegmentation: Boolean = true,
        onStage: (DepthProcessingStage, Float) -> Unit = { _, _ -> }
    ): WallpaperImportResult = withContext(Dispatchers.IO) {
        val rawBytes = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return@withContext WallpaperImportResult.Failed("Unable to read selected image.")
        importRawBytes(ctx, rawBytes, target, presetTag = "custom", runSegmentation = runSegmentation, onStage = onStage)
    }

    suspend fun importResource(
        ctx: Context,
        resId: Int,
        target: WallpaperTarget,
        runSegmentation: Boolean = true,
        onStage: (DepthProcessingStage, Float) -> Unit = { _, _ -> }
    ): WallpaperImportResult = withContext(Dispatchers.IO) {
        val bmp = BitmapFactory.decodeResource(ctx.resources, resId)
            ?: return@withContext WallpaperImportResult.Failed("Preset resource not found.")
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        val tag = if (resId == com.example.R.drawable.wp_giyu_overlook) "giyu" else "preset_$resId"
        importRawBytes(ctx, baos.toByteArray(), target, presetTag = tag, runSegmentation = runSegmentation, onStage = onStage)
    }

    suspend fun importRawBytes(
        ctx: Context,
        rawBytes: ByteArray,
        target: WallpaperTarget,
        presetTag: String = "custom",
        runSegmentation: Boolean = true,
        onStage: (DepthProcessingStage, Float) -> Unit = { _, _ -> }
    ): WallpaperImportResult = withContext(Dispatchers.IO) {
        val hash = WallpaperId.contentHash(rawBytes)
        val decoded = decodeAtMaxLongSide(rawBytes, 2048)
            ?: return@withContext WallpaperImportResult.Failed("Unsupported or corrupted image.")

        val winBounds = XosWindowMetrics.realWindowBoundsPx(ctx)
        val cropSize = XosWindowMetrics.computeWindowCropTarget(winBounds.width, winBounds.height, 2048)
        val cropped = XosWindowMetrics.cropBitmapToWindow(decoded, cropSize.width, cropSize.height)
        if (decoded !== cropped && !decoded.isRecycled) decoded.recycle()

        val dHash = WallpaperId.dHash(cropped)

        // 1. Same image already applied
        if (isSameAsActive(ctx, target, hash, dHash)) {
            return@withContext WallpaperImportResult.AlreadyApplied()
        }

        val dao = JarvisDatabase.getInstance(ctx).wallpaperLibraryDao()

        // 2. Previously uploaded image in library -> reuse cutout & mask without segmenting
        val matched = dao.findByContentHash(hash)
            ?: dao.getAllOnce().firstOrNull { WallpaperId.sameImage(it.dHash, dHash) }
        if (matched != null) {
            val wallFile = File(matched.path)
            val cutFile = File(matched.cutoutPath)
            val bgFile = File(matched.bgCleanPath)
            val maskFile = File(matched.maskPath)
            val storedWall = if (wallFile.exists()) BitmapFactory.decodeFile(wallFile.path) else null
            if (storedWall != null) {
                val reusedWall = if (storedWall.width == cropSize.width && storedWall.height == cropSize.height) {
                    storedWall
                } else {
                    XosWindowMetrics.cropBitmapToWindow(storedWall, cropSize.width, cropSize.height)
                }
                val cut = if (cutFile.exists()) BitmapFactory.decodeFile(cutFile.path) else null
                val bg = if (bgFile.exists()) BitmapFactory.decodeFile(bgFile.path) else null
                val maskBmp = if (maskFile.exists()) BitmapFactory.decodeFile(maskFile.path) else null
                dao.touchLastUsed(matched.id)
                applyStoredAssets(ctx, reusedWall, cut, bg, maskBmp, target, presetTag, matched.contentHash, matched.dHash, matched.qualityLabel)
                return@withContext WallpaperImportResult.ReusedFromLibrary(
                    entry = matched.copy(lastUsed = System.currentTimeMillis()),
                    bitmap = reusedWall,
                    cutout = cut,
                    bgClean = bg
                )
            }
        }

        // 3. New wallpaper -> save window-cropped image, run segmentation at full detail, store assets & Room row
        val id = UUID.randomUUID().toString()
        val dir = entryDir(ctx, id)
        val wallFile = File(dir, "wall.jpg")
        val cutFile = File(dir, "cutout.png")
        val maskFile = File(dir, "mask.png")
        val bgFile = File(dir, "bg_clean.jpg")
        val thumbFile = File(dir, "thumb.jpg")

        wallFile.outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 94, it) }
        val thumbH = max(120, (240f * cropped.height / max(1, cropped.width)).roundToInt())
        val thumb = Bitmap.createScaledBitmap(cropped, 240, thumbH, true)
        thumbFile.outputStream().use { thumb.compress(Bitmap.CompressFormat.JPEG, 86, it) }
        if (!thumb.isRecycled) thumb.recycle()

        var cutout: Bitmap? = null
        var bgClean: Bitmap? = null
        var quality = DepthQualityScore(0f, 0f, 0f, 0, "Good")

        if (runSegmentation) {
            onStage(DepthProcessingStage.ANALYZING_WALLPAPER, 0.15f)
            val bundle = withContext(Dispatchers.Default) {
                XosDepthPipeline.getOrComputeBundle(
                    ctx = ctx,
                    source = cropped,
                    targetTag = if (target == WallpaperTarget.LOCK) "lock" else "home",
                    forceReanalyze = true,
                    onStageProgress = onStage
                )
            }
            cutout = bundle.foregroundCutout
            bgClean = bundle.reconstructedBackground
            quality = bundle.qualityScore
            cutFile.outputStream().use { cutout.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bgFile.outputStream().use { bgClean.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            val a8Mask = DepthV3Processor.buildAlpha8Bitmap(
                alphaMask = bundle.editedAlphaMask,
                w = bundle.analysis.maskWidth,
                h = bundle.analysis.maskHeight
            )
            maskFile.outputStream().use { a8Mask.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bundle.maskStats?.let { stats ->
                File(dir, "mask_stats.bin").writeBytes(stats.toByteArray())
            }
            val fullResMask = buildFullResAlphaMaskBitmap(
                alphaMask = bundle.editedAlphaMask,
                maskW = bundle.analysis.maskWidth,
                maskH = bundle.analysis.maskHeight,
                dstW = cropped.width,
                dstH = cropped.height
            )
            applyStoredAssets(
                ctx = ctx,
                wall = cropped,
                cutout = cutout,
                bgClean = bgClean,
                maskBmp = a8Mask,
                target = target,
                presetTag = presetTag,
                contentHash = hash,
                dHash = dHash,
                qualityLabel = "${quality.grade} (${(quality.score * 100).roundToInt()}%)"
            )
            if (!a8Mask.isRecycled) a8Mask.recycle()
            if (!fullResMask.isRecycled) fullResMask.recycle()
        } else {
            applyStoredAssets(ctx, cropped, null, null, null, target, presetTag, hash, dHash, "Not analyzed")
        }

        val entry = WallpaperEntryEntity(
            id = id,
            contentHash = hash,
            dHash = dHash,
            path = wallFile.path,
            cutoutPath = cutFile.path,
            maskPath = maskFile.path,
            bgCleanPath = bgFile.path,
            thumbnailPath = thumbFile.path,
            width = cropped.width,
            height = cropped.height,
            qualityScore = quality.score,
            qualityLabel = quality.grade
        )
        dao.upsert(entry)
        WallpaperImportResult.NewSegmented(entry, cropped, cutout, bgClean, quality)
    }

    suspend fun applyExistingEntry(
        ctx: Context,
        entry: WallpaperEntryEntity,
        target: WallpaperTarget
    ): WallpaperImportResult = withContext(Dispatchers.IO) {
        val wallFile = File(entry.path)
        if (!wallFile.exists()) return@withContext WallpaperImportResult.Failed("Wallpaper file missing.")
        val wall = BitmapFactory.decodeFile(wallFile.path)
            ?: return@withContext WallpaperImportResult.Failed("Unable to decode wallpaper.")
        val winBounds = XosWindowMetrics.realWindowBoundsPx(ctx)
        val cropSize = XosWindowMetrics.computeWindowCropTarget(winBounds.width, winBounds.height, 2048)
        val matchedWall = if (wall.width == cropSize.width && wall.height == cropSize.height) {
            wall
        } else {
            XosWindowMetrics.cropBitmapToWindow(wall, cropSize.width, cropSize.height)
        }
        val cut = File(entry.cutoutPath).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        val bg = File(entry.bgCleanPath).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        val mask = File(entry.maskPath).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        JarvisDatabase.getInstance(ctx).wallpaperLibraryDao().touchLastUsed(entry.id)
        applyStoredAssets(ctx, matchedWall, cut, bg, mask, target, "library", entry.contentHash, entry.dHash, entry.qualityLabel)
        WallpaperImportResult.ReusedFromLibrary(
            entry = entry.copy(lastUsed = System.currentTimeMillis()),
            bitmap = matchedWall,
            cutout = cut,
            bgClean = bg
        )
    }

    suspend fun deleteEntry(ctx: Context, entry: WallpaperEntryEntity) = withContext(Dispatchers.IO) {
        JarvisDatabase.getInstance(ctx).wallpaperLibraryDao().deleteById(entry.id)
        runCatching { File(entry.path).parentFile?.deleteRecursively() }
    }

    fun buildFullResAlphaMaskBitmap(
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int,
        dstW: Int,
        dstH: Int
    ): Bitmap {
        val w = dstW.coerceAtLeast(1)
        val h = dstH.coerceAtLeast(1)
        val px = IntArray(w * h)
        val sx = (maskW - 1).toFloat() / max(1, w - 1)
        val sy = (maskH - 1).toFloat() / max(1, h - 1)
        for (y in 0 until h) {
            val fy = (y * sy).coerceIn(0f, (maskH - 1).toFloat())
            val y0 = fy.toInt(); val y1 = min(maskH - 1, y0 + 1); val wy = fy - y0
            val rowOff = y * w
            for (x in 0 until w) {
                val fx = (x * sx).coerceIn(0f, (maskW - 1).toFloat())
                val x0 = fx.toInt(); val x1 = min(maskW - 1, x0 + 1); val wx = fx - x0
                val a00 = alphaMask[y0 * maskW + x0]
                val a10 = alphaMask[y0 * maskW + x1]
                val a01 = alphaMask[y1 * maskW + x0]
                val a11 = alphaMask[y1 * maskW + x1]
                val a = ((a00 * (1f - wx) + a10 * wx) * (1f - wy) + (a01 * (1f - wx) + a11 * wx) * wy)
                val v = (a * 255f).roundToInt().coerceIn(0, 255)
                px[rowOff + x] = (v shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyStoredAssets(
        ctx: Context,
        wall: Bitmap,
        cutout: Bitmap?,
        bgClean: Bitmap?,
        maskBmp: Bitmap?,
        target: WallpaperTarget,
        presetTag: String,
        contentHash: String,
        dHash: Long,
        qualityLabel: String
    ) {
        WallpaperStore.saveBitmap(ctx, wall, target, presetTag = presetTag, clearCutouts = (cutout == null))
        recordActiveIdentity(ctx, target, contentHash, dHash)
        XosRuntimeMetrics.depthQualityLabel = qualityLabel
        if (cutout != null) {
            val bg = bgClean ?: wall
            if (target == WallpaperTarget.HOME || target == WallpaperTarget.BOTH) {
                File(ctx.filesDir, "home_cutout.png").outputStream().use { cutout.compress(Bitmap.CompressFormat.PNG, 100, it) }
                File(ctx.filesDir, "home_bg_clean.jpg").outputStream().use { bg.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                maskBmp?.let { m ->
                    File(ctx.filesDir, "home_mask.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                XosRuntimeMetrics.recordHomeMask(cutout.width, cutout.height)
            }
            if (target == WallpaperTarget.LOCK || target == WallpaperTarget.BOTH) {
                File(ctx.filesDir, "lock_cutout.png").outputStream().use { cutout.compress(Bitmap.CompressFormat.PNG, 100, it) }
                File(ctx.filesDir, "lock_bg_clean.jpg").outputStream().use { bg.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                maskBmp?.let { m ->
                    File(ctx.filesDir, "lock_mask.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                XosRuntimeMetrics.recordLockMask(cutout.width, cutout.height)
            }
        }
    }
}

@Composable
fun WallpaperLibraryScreen(
    ui: Ui? = null,
    initialTarget: WallpaperTarget = WallpaperTarget.BOTH,
    onAppliedWithFod: (Bitmap, Bitmap?, Boolean, String?) -> Unit,
    onFixEdges: (WallpaperEntryEntity, WallpaperTarget) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries by remember(ctx) { XosWallpaperLibraryRepo.observeAll(ctx) }.collectAsState(initial = emptyList())
    var selectedTarget by remember(initialTarget) { mutableStateOf(initialTarget) }
    var busyLabel by remember { mutableStateOf<String?>(null) }

    val glass = LiquidGlassManager.activeConfig
    val isLightWall = ui?.isLightWallpaper ?: false
    val textColorMode = ui?.cfg?.textColorMode?.v ?: 0
    val isLight = isGlassSurfaceLight(isLightWall, glass)
    val ink = adaptiveGlassInk(isLightWall, glass, textColorMode)
    val subInk = adaptiveGlassSubInk(isLightWall, glass, textColorMode)
    val accent = adaptiveGlassAccent(isLightWall, glass, textColorMode)
    val rowBg = adaptiveGlassRowBg(isLightWall, glass, textColorMode)

    val pickGallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                busyLabel = "Preparing wallpaper..."
                when (val res = XosWallpaperLibraryRepo.importUri(ctx, uri, selectedTarget, runSegmentation = true) { st, p ->
                    busyLabel = "${st.label} ${(p * 100).roundToInt()}%"
                }) {
                    is WallpaperImportResult.AlreadyApplied -> Toast.makeText(ctx, res.message, Toast.LENGTH_SHORT).show()
                    is WallpaperImportResult.ReusedFromLibrary -> {
                        onAppliedWithFod(res.bitmap, res.cutout, true, res.note)
                        onBack()
                    }
                    is WallpaperImportResult.NewSegmented -> {
                        onAppliedWithFod(res.bitmap, res.cutout, false, "Depth quality: ${res.quality.grade}")
                        onBack()
                    }
                    is WallpaperImportResult.Failed -> Toast.makeText(ctx, res.message, Toast.LENGTH_SHORT).show()
                }
                busyLabel = null
            }
        }
    }

    PanelSurface(scrim = if (glass.dark) 0.44f else 0.18f, lightFrosted = isLight && !glass.dark, preserveTextColorMode = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(rowBg)
                            .clickable { onBack() }
                            .testTag("wallpaper_library_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ink, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("Wallpaper Library", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("${entries.size} saved • Instant cutout reuse", color = subInk, fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent)
                        .clickable {
                            pickGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("wallpaper_library_import_btn")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Import wallpaper", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Add", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Target selector pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(Glass.Pill, CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(WallpaperTarget.HOME to "Home", WallpaperTarget.LOCK to "Lock", WallpaperTarget.BOTH to "Home & Lock").forEach { (tgt, lbl) ->
                    val sel = selectedTarget == tgt
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (sel) accent else Color.Transparent)
                            .clickable { selectedTarget = tgt }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = if (sel) Color.White else ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            busyLabel?.let { label ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(Glass.Default, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                    Text(label, color = ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .liquidGlass(Glass.Default, RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = accent, modifier = Modifier.size(38.dp))
                        Text("Your Wallpaper Library is empty", color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Upload a photo or apply a preset to cache its depth mask and replay Field of Depth anytime.", color = subInk, fontSize = 12.5.sp)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(148.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        val thumb by produceState<Bitmap?>(null, entry.thumbnailPath, entry.path) {
                            value = withContext(Dispatchers.IO) {
                                val tf = File(entry.thumbnailPath)
                                if (tf.exists()) BitmapFactory.decodeFile(tf.path)
                                else BitmapFactory.decodeFile(entry.path)
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(Glass.Default, RoundedCornerShape(20.dp))
                                .clickable {
                                    scope.launch {
                                        when (val res = XosWallpaperLibraryRepo.applyExistingEntry(ctx, entry, selectedTarget)) {
                                            is WallpaperImportResult.ReusedFromLibrary -> {
                                                onAppliedWithFod(res.bitmap, res.cutout, true, res.note)
                                                onBack()
                                            }
                                            is WallpaperImportResult.Failed -> Toast.makeText(ctx, res.message, Toast.LENGTH_SHORT).show()
                                            else -> Unit
                                        }
                                    }
                                }
                                .padding(8.dp)
                                .testTag("wallpaper_library_item_${entry.id}"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(9f / 16f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(rowBg)
                            ) {
                                thumb?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Wallpaper ${entry.qualityLabel}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                val badgeColor = when (entry.qualityLabel) {
                                    "Excellent" -> Color(0xFF10B981)
                                    "Good" -> Color(0xFF38BDF8)
                                    else -> Color(0xFFF59E0B)
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.62f))
                                        .border(0.8.dp, badgeColor.copy(alpha = 0.7f), CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(entry.qualityLabel, color = badgeColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.56f))
                                        .clickable {
                                            scope.launch { XosWallpaperLibraryRepo.deleteEntry(ctx, entry) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete wallpaper", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${entry.width}×${entry.height}", color = subInk, fontSize = 10.5.sp)
                                if (entry.qualityLabel == "Fair") {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFFF59E0B).copy(alpha = 0.22f))
                                            .clickable { onFixEdges(entry, selectedTarget) }
                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Fix edges", tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                        Text("Fix edges", color = Color(0xFFF59E0B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
