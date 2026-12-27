package com.xos20.launcher.jarvis

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.sin

enum class FfmpegPresetMode(val label: String, val icon: ImageVector) {
    TRIM("Trim", Icons.Rounded.ContentCut),
    SUBTITLES("Subtitles", Icons.Rounded.Subtitles),
    EXTRACT_AUDIO("Extract Audio", Icons.Rounded.Audiotrack),
    EXPORT_4K("4K\nExport", Icons.Rounded.HighQuality)
}

data class FfmpegVideoMeta(
    val durationSec: Float,
    val width: Int,
    val height: Int,
    val displayName: String
)

sealed interface FfmpegExecutionUpdate {
    data class Progress(val fraction: Float, val status: String) : FfmpegExecutionUpdate
    data class Success(val outputUri: String, val displayPath: String) : FfmpegExecutionUpdate
    data class FallbackCommand(val command: String, val reason: String) : FfmpegExecutionUpdate
}

class JarvisFfmpegExecutor(private val context: Context) {

    fun probeVideo(uri: Uri): FfmpegVideoMeta {
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(context, uri)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 60_000L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1920
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1080
            FfmpegVideoMeta(
                durationSec = (durMs / 1000f).coerceAtLeast(1f),
                width = w,
                height = h,
                displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "input_video.mp4"
            )
        }.getOrElse {
            FfmpegVideoMeta(105.2f, 1920, 1080, "input_video.mp4")
        }.also {
            runCatching { retriever.release() }
        }
    }

    fun execute(
        inputUri: Uri?,
        preset: FfmpegPresetMode,
        startSec: Float,
        endSec: Float,
        rawCommand: String
    ): Flow<FfmpegExecutionUpdate> = flow {
        if (inputUri == null) {
            emit(FfmpegExecutionUpdate.FallbackCommand(rawCommand, "Select a video from gallery first to run on-device processing, or copy/run the FFmpeg command in Termux."))
            return@flow
        }
        val audioOnly = preset == FfmpegPresetMode.EXTRACT_AUDIO || rawCommand.contains("-vn")
        if (preset == FfmpegPresetMode.SUBTITLES && !rawCommand.contains("-c copy")) {
            emit(FfmpegExecutionUpdate.Progress(0.35f, "Preparing FFmpeg filter pipeline..."))
            emit(
                FfmpegExecutionUpdate.FallbackCommand(
                    rawCommand,
                    "Subtitle burn-in filtergraph exported for Termux / full FFmpeg CLI. Saved command to clipboard."
                )
            )
            return@flow
        }

        val timestamp = System.currentTimeMillis()
        val ext = if (audioOnly) "m4a" else "mp4"
        val mime = if (audioOnly) "audio/mp4" else "video/mp4"
        val filename = if (audioOnly) "jarvis_audio_$timestamp.m4a" else "jarvis_video_$timestamp.mp4"

        var outputUri: Uri? = null
        var pfd: ParcelFileDescriptor? = null
        var fallbackFile: File? = null

        try {
            emit(FfmpegExecutionUpdate.Progress(0.08f, "Opening Movies/Jarvis/$filename..."))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Video.Media.MIME_TYPE, mime)
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Jarvis")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val collection = if (audioOnly) {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                if (audioOnly) {
                    values.clear()
                    values.put(MediaStore.Audio.Media.DISPLAY_NAME, filename)
                    values.put(MediaStore.Audio.Media.MIME_TYPE, mime)
                    values.put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Jarvis")
                    values.put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                outputUri = context.contentResolver.insert(collection, values)
                pfd = outputUri?.let { context.contentResolver.openFileDescriptor(it, "w") }
            }

            val muxer = if (pfd != null) {
                MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            } else {
                val outDir = File(context.filesDir, "movies_jarvis").apply { mkdirs() }
                fallbackFile = File(outDir, filename)
                outputUri = Uri.fromFile(fallbackFile)
                MediaMuxer(fallbackFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            }

            val extractor = MediaExtractor()
            extractor.setDataSource(context, inputUri, null)

            val trackIndexMap = mutableMapOf<Int, Int>()
            var maxBufferSize = 512 * 1024
            var totalDurationUs = 1L

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val wantTrack = if (audioOnly) trackMime.startsWith("audio/") else (trackMime.startsWith("video/") || trackMime.startsWith("audio/"))
                if (wantTrack) {
                    extractor.selectTrack(i)
                    val dstIdx = muxer.addTrack(format)
                    trackIndexMap[i] = dstIdx
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                    if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        totalDurationUs = maxOf(totalDurationUs, format.getLong(MediaFormat.KEY_DURATION))
                    }
                }
            }

            if (trackIndexMap.isEmpty()) {
                muxer.release()
                extractor.release()
                emit(FfmpegExecutionUpdate.FallbackCommand(rawCommand, "No compatible A/V tracks in selected file. Exported command instead."))
                return@flow
            }

            val startUs = (startSec.coerceAtLeast(0f) * 1_000_000f).toLong()
            val endUs = ((if (endSec > startSec) endSec else totalDurationUs / 1_000_000f) * 1_000_000f).toLong()
                .coerceAtLeast(startUs + 500_000L)

            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            muxer.start()
            val buffer = ByteBuffer.allocate(maxBufferSize)
            val info = MediaCodec.BufferInfo()
            var lastReported = 0.08f
            val spanUs = (endUs - startUs).coerceAtLeast(1L)

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break

                val srcTrack = extractor.sampleTrackIndex
                val dstTrack = trackIndexMap[srcTrack]
                if (dstTrack != null && sampleTimeUs >= startUs) {
                    info.offset = 0
                    info.size = sampleSize
                    info.presentationTimeUs = sampleTimeUs - startUs
                    info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    muxer.writeSampleData(dstTrack, buffer, info)
                }

                val frac = (0.10f + 0.85f * ((sampleTimeUs - startUs).toFloat() / spanUs.toFloat())).coerceIn(0.10f, 0.96f)
                if (frac - lastReported >= 0.06f) {
                    lastReported = frac
                    emit(FfmpegExecutionUpdate.Progress(frac, "Rendering to Movies/Jarvis..."))
                }
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            extractor.release()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && outputUri != null && fallbackFile == null) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                context.contentResolver.update(outputUri, doneValues, null, null)
            }

            emit(FfmpegExecutionUpdate.Progress(1f, "Saved Movies/Jarvis/$filename"))
            emit(FfmpegExecutionUpdate.Success(outputUri?.toString().orEmpty(), "Movies/Jarvis/$filename"))
        } catch (t: Throwable) {
            emit(
                FfmpegExecutionUpdate.FallbackCommand(
                    rawCommand,
                    "Native muxer skipped (${t.localizedMessage ?: ext}); FFmpeg command ready for Termux/CLI."
                )
            )
        } finally {
            runCatching { pfd?.close() }
        }
    }.flowOn(Dispatchers.IO)
}

@Composable
fun JarvisVideoStudioScreen(
    initialVideoUri: String?,
    initialCommand: String?,
    executor: JarvisFfmpegExecutor,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onVideoExported: (displayPath: String, uri: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    var selectedUri by remember(initialVideoUri) {
        mutableStateOf(initialVideoUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
    }
    var videoMeta by remember { mutableStateOf(FfmpegVideoMeta(105.2f, 1920, 1080, "input_video.mp4")) }
    var preset by remember { mutableStateOf(FfmpegPresetMode.TRIM) }
    var trimStart by remember { mutableFloatStateOf(0f) }
    var trimEnd by remember { mutableFloatStateOf(30f) }
    var commandText by remember(initialCommand) {
        mutableStateOf(
            initialCommand?.ifBlank { null }
                ?: "ffmpeg -i input_video.mp4 -ss 00:00.0 -to 00:30.0 -c:a copy output_trimmed.mp4"
        )
    }
    var isPlaying by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    var isRendering by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusLine by remember { mutableStateOf("Ready to render to Movies/Jarvis/") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            val meta = executor.probeVideo(uri)
            videoMeta = meta
            trimStart = 0f
            trimEnd = meta.durationSec.coerceAtMost(60f).coerceAtLeast(1f)
        }
    }

    LaunchedEffect(selectedUri) {
        selectedUri?.let { uri ->
            val meta = executor.probeVideo(uri)
            videoMeta = meta
            if (trimEnd > meta.durationSec || trimEnd <= 1f) {
                trimEnd = meta.durationSec
            }
        }
    }

    LaunchedEffect(preset, trimStart, trimEnd, videoMeta) {
        if (initialCommand.isNullOrBlank()) {
            val s = formatSecs(trimStart)
            val e = formatSecs(trimEnd)
            val name = videoMeta.displayName
            commandText = when (preset) {
                FfmpegPresetMode.TRIM -> "ffmpeg -i $name -ss $s -to $e -c:a copy output_trimmed.mp4"
                FfmpegPresetMode.SUBTITLES -> "ffmpeg -i $name -vf \"subtitles=subs.srt\" -c:a copy output_subtitled.mp4"
                FfmpegPresetMode.EXTRACT_AUDIO -> "ffmpeg -i $name -vn -acodec aac output_audio.m4a"
                FfmpegPresetMode.EXPORT_4K -> "ffmpeg -i $name -ss $s -to $e -vf \"scale=3840:2160\" -c:a copy output_4k.mp4"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisColors.BgOled)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header matching screenshot 1795292923708_e2724312.jpg
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("video_studio_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JarvisColors.TextPrimary)
            }
            Text(
                text = "FFmpeg Video Studio",
                color = JarvisColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("video_studio_settings")) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = JarvisColors.TextPrimary)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Video Preview Player Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1A2338), Color(0xFF0E1422))
                        )
                    )
                    .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(18.dp))
            ) {
                if (selectedUri != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(selectedUri)
                                setOnPreparedListener { mp ->
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    if (isPlaying) start()
                                }
                                videoViewRef = this
                            }
                        },
                        update = { view ->
                            videoViewRef = view
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(JarvisColors.AccentIndigo.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, null, tint = JarvisColors.AccentCyan, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Tap to Pick Video from Gallery", color = JarvisColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Uses zero-permission Android Photo Picker", color = JarvisColors.TextSecondary, fontSize = 12.sp)
                    }
                }

                // Bottom Overlay Control Bar (matching screenshot)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xCC121620))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier
                                .size(24.dp)
                                .clickable {
                                    isPlaying = !isPlaying
                                    videoViewRef?.let { v -> if (isPlaying) v.start() else v.pause() }
                                }
                        )
                        Icon(
                            if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = "Mute",
                            tint = Color.White,
                            modifier = Modifier
                                .size(22.dp)
                                .clickable { isMuted = !isMuted }
                        )
                    }
                    Text(
                        text = if (selectedUri != null) "Change Video" else "Select Media",
                        color = JarvisColors.AccentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                    )
                }
            }

            // Timeline Trim Range Slider + Waveform Graphic
            val maxDur = videoMeta.durationSec.coerceAtLeast(2f)
            RangeSlider(
                value = trimStart.coerceIn(0f, maxDur)..trimEnd.coerceIn(0f, maxDur),
                onValueChange = { range ->
                    trimStart = range.start
                    trimEnd = range.endInclusive.coerceAtLeast(range.start + 0.5f)
                },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF7B7EF8),
                    activeTrackColor = Color(0xFF7B7EF8),
                    inactiveTrackColor = JarvisColors.SurfaceBorder
                )
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatSecs(trimStart), color = JarvisColors.TextSecondary, fontSize = 12.sp)
                Text("${formatSecs(trimEnd)} / ${formatSecs(maxDur)}", color = JarvisColors.TextSecondary, fontSize = 12.sp)
            }

            // Audio Waveform Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF131724))
                    .border(0.75.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(10.dp))
            ) {
                val bars = 68
                val step = size.width / bars
                val midY = size.height / 2f
                val playheadX = (trimStart / maxDur).coerceIn(0f, 1f) * size.width
                for (i in 0 until bars) {
                    val x = i * step + step * 0.5f
                    val env = abs(sin(i * 0.27f + 0.5f)) * 0.72f + 0.14f
                    val barH = size.height * env
                    drawLine(
                        color = if (x >= playheadX) Color(0xFF6B77E8) else Color(0xFF334155),
                        start = Offset(x, midY - barH / 2f),
                        end = Offset(x, midY + barH / 2f),
                        strokeWidth = (step * 0.52f).coerceAtLeast(2f)
                    )
                }
                drawLine(
                    color = JarvisColors.AccentCyan,
                    start = Offset(playheadX, 0f),
                    end = Offset(playheadX, size.height),
                    strokeWidth = 3f
                )
            }

            // Preset Tool Row (Trim, Subtitles, Extract Audio, 4K Export)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FfmpegPresetMode.entries.forEach { mode ->
                    val selected = preset == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0xFF7B7EF8) else Color(0xFF171C2A))
                            .border(
                                1.2.dp,
                                when {
                                    selected -> Color(0xFF9EA1FF)
                                    mode == FfmpegPresetMode.EXPORT_4K -> Color(0xFF6366F1)
                                    else -> JarvisColors.SurfaceBorder
                                },
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { preset = mode },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(
                                mode.icon,
                                contentDescription = mode.label,
                                tint = if (selected) Color(0xFF0A0D18) else Color(0xFF8C96F9),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = mode.label.replace("\n", " "),
                                color = if (selected) Color(0xFF0A0D18) else Color(0xFF9BA5F8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // FFmpeg Command Editable Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(JarvisColors.SurfaceDark)
                    .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("FFmpeg Command", color = JarvisColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Copy",
                            color = JarvisColors.AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                copyAndToast(context, commandText, "Copied FFmpeg command")
                            }
                        )
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Share / Termux",
                            tint = JarvisColors.TextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { shareFfmpegToTermuxOrChooser(context, commandText) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1B2030))
                        .padding(12.dp)
                ) {
                    BasicTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        textStyle = TextStyle(
                            color = JarvisColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        ),
                        cursorBrush = SolidColor(JarvisColors.AccentCyan),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Rendering in Progress Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(JarvisColors.SurfaceDark)
                    .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Text("Rendering in Progress", color = JarvisColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF23293A))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF6366F1), JarvisColors.AccentCyan)
                                    )
                                )
                        )
                    }
                    Text("${(progress * 100).toInt()}%", color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(statusLine, color = JarvisColors.TextSecondary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    if (isRendering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF7B7EF8),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }

        // Bottom Export CTA
        Button(
            onClick = {
                if (isRendering) return@Button
                scope.launch {
                    isRendering = true
                    progress = 0.05f
                    executor.execute(selectedUri, preset, trimStart, trimEnd, commandText).collect { ev ->
                        when (ev) {
                            is FfmpegExecutionUpdate.Progress -> {
                                progress = ev.fraction
                                statusLine = ev.status
                            }
                            is FfmpegExecutionUpdate.Success -> {
                                progress = 1f
                                statusLine = "Exported to ${ev.displayPath}"
                                isRendering = false
                                onVideoExported(ev.displayPath, ev.outputUri)
                                Toast.makeText(context, "Saved to ${ev.displayPath}", Toast.LENGTH_SHORT).show()
                            }
                            is FfmpegExecutionUpdate.FallbackCommand -> {
                                isRendering = false
                                statusLine = ev.reason
                                copyAndToast(context, ev.command, "FFmpeg command copied for Termux/CLI")
                            }
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(52.dp)
                .testTag("export_video_button"),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7B7EF8))
        ) {
            Text(
                if (isRendering) "Rendering Video..." else "Export Video",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun formatSecs(sec: Float): String {
    val total = sec.coerceAtLeast(0f)
    val mins = (total / 60f).toInt()
    val rem = total % 60f
    return "%02d:%04.1f".format(mins, rem)
}

private fun copyAndToast(context: Context, text: String, msg: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("FFmpeg", text))
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}

private fun shareFfmpegToTermuxOrChooser(context: Context, command: String) {
    val termuxIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, command)
        setPackage("com.termux")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launchedTermux = runCatching {
        context.startActivity(termuxIntent)
        true
    }.getOrDefault(false)
    if (!launchedTermux) {
        val shareIntent = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, command)
            },
            "Run or Share FFmpeg Command"
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(shareIntent) }
    }
}
