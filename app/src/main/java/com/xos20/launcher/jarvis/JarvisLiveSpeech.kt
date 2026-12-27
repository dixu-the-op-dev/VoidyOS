package com.xos20.launcher.jarvis

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class TWord(
    val text: String,
    val committed: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveTranscript(
    words: List<TWord>,
    isListening: Boolean = true,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    val inf = rememberInfiniteTransition(label = "caret_shimmer")
    val caretAlpha by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.98f,
        animationSpec = infiniteRepeatable(tween(720, easing = LinearEasing), RepeatMode.Reverse),
        label = "caret_alpha"
    )

    LaunchedEffect(words.size, words.lastOrNull()?.text) {
        if (scroll.maxValue > 0) {
            if (reducedMotion) scroll.scrollTo(scroll.maxValue)
            else scroll.animateScrollTo(scroll.maxValue, tween(220))
        }
    }

    Box(
        modifier = modifier
            .heightIn(min = 44.dp, max = 180.dp)
            .verticalScroll(scroll)
            .semantics {
                contentDescription = words.joinToString(" ") { it.text }.ifBlank { "Live speech transcript" }
            }
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            words.forEachIndexed { i, w ->
                key(i) {
                    val p = remember { Animatable(if (reducedMotion) 1f else 0f) }
                    LaunchedEffect(Unit) {
                        if (!reducedMotion) {
                            p.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 380f))
                        } else {
                            p.snapTo(1f)
                        }
                    }
                    val color by animateColorAsState(
                        targetValue = if (w.committed) Color(0xFFE6F0FF) else Color(0xFF8FA9D9),
                        animationSpec = tween(220),
                        label = "word_color"
                    )
                    AnimatedContent(
                        targetState = w.text,
                        transitionSpec = {
                            if (reducedMotion) fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                            else fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                        },
                        label = "word_morph"
                    ) { token ->
                        Text(
                            text = token,
                            color = color,
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.graphicsLayer {
                                alpha = p.value
                                translationY = if (reducedMotion) 0f else (1f - p.value) * 14.dp.toPx()
                                val s = if (reducedMotion) 1f else (0.92f + 0.08f * p.value)
                                scaleX = s
                                scaleY = s
                            }
                        )
                    }
                }
            }
            if (isListening) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(26.dp)
                        .graphicsLayer { alpha = caretAlpha }
                        .background(Color(0xFF8FC1FF), CircleShape)
                )
            }
        }
    }
}

@Composable
fun LiveWaveformBar(
    rmsNormalized: Float,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "wave_bar")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        val barCount = 28
        val step = size.width / barCount
        val amp = if (active) rmsNormalized.coerceIn(0.08f, 1f) else 0.08f
        val cy = size.height / 2f
        val barWidth = (step * 0.45f).coerceIn(2.dp.toPx(), 5.dp.toPx())
        for (i in 0 until barCount) {
            val env = 1f - abs((i - barCount / 2f) / (barCount / 2f)) * 0.55f
            val wave = 0.5f + 0.5f * sin(phase + i * 0.48f)
            val barH = (size.height * (0.16f + 0.80f * amp * env * (0.45f + 0.55f * wave)))
                .coerceIn(3.dp.toPx(), size.height)
            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(JarvisColors.GlowBlue.copy(alpha = 0.92f), JarvisColors.AccentPrimary.copy(alpha = 0.72f))
                ),
                topLeft = Offset(x, cy - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

fun recognizerIntent(read: ParcelFileDescriptor, lang: String): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        if (lang.isNotBlank()) putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, read)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
        }
    }

object AudioPcmNormalizer {
    fun trimSilenceAndNormalizePcm(
        pcm: ShortArray,
        sampleRate: Int = 16000,
        minEnergyThreshold: Float = 240f
    ): ShortArray {
        if (pcm.isEmpty()) return pcm
        val frameSamples = (sampleRate * 20) / 1000 // 20 ms frame
        var maxSample = 1
        for (s in pcm) {
            val a = abs(s.toInt())
            if (a > maxSample) maxSample = a
        }
        val adaptiveFloor = max(minEnergyThreshold, maxSample * 0.045f)

        var firstSpeechIdx = 0
        var lastSpeechIdx = pcm.lastIndex
        var foundStart = false
        var pos = 0
        while (pos < pcm.size) {
            val end = min(pcm.size, pos + frameSamples)
            var sumSq = 0.0
            for (i in pos until end) {
                val v = pcm[i].toDouble()
                sumSq += v * v
            }
            val rms = sqrt(sumSq / max(1, end - pos)).toFloat()
            if (rms >= adaptiveFloor) {
                if (!foundStart) {
                    firstSpeechIdx = max(0, pos - frameSamples * 6) // 120ms pre-roll
                    foundStart = true
                }
                lastSpeechIdx = min(pcm.lastIndex, end + frameSamples * 8) // 160ms tail
            }
            pos = end
        }
        val trimmed = if (foundStart && lastSpeechIdx >= firstSpeechIdx) {
            pcm.copyOfRange(firstSpeechIdx, lastSpeechIdx + 1)
        } else {
            pcm
        }
        var peak = 1
        for (s in trimmed) {
            val a = abs(s.toInt())
            if (a > peak) peak = a
        }
        val targetPeak = 25500f // ~0.78 full-scale
        val gain = (targetPeak / peak.toFloat()).coerceIn(1f, 6.0f)
        if (gain <= 1.05f) return trimmed
        return ShortArray(trimmed.size) { idx ->
            (trimmed[idx] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun shortsToLittleEndianBytes(samples: ShortArray): ByteArray {
        val bb = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) bb.putShort(s)
        return bb.array()
    }
}

data class EntityCandidate(
    val name: String,
    val type: String, // "contact", "app", "protocol"
    val extra: String = ""
)

data class SnapResult(
    val snapped: String,
    val raw: String,
    val replacements: List<Pair<String, String>> = emptyList()
)

object EntitySnapper {
    private val STOP_WORDS = setOf(
        "hey", "hi", "hello", "jarvis", "open", "launch", "start", "play", "search",
        "message", "send", "whatsapp", "youtube", "instagram", "chrome", "gmail",
        "settings", "call", "dial", "text", "tell", "say", "the", "a", "an", "to",
        "on", "in", "for", "of", "and", "or", "is", "are", "was", "my", "me", "please",
        "latest", "first", "video", "song", "track", "music", "wifi", "bluetooth",
        "flashlight", "torch", "brightness", "volume", "battery", "timer", "alarm"
    )

    fun jaroWinkler(s1Raw: String, s2Raw: String): Double {
        val s1 = s1Raw.lowercase(Locale.US).trim()
        val s2 = s2Raw.lowercase(Locale.US).trim()
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0

        val matchDistance = (max(s1.length, s2.length) / 2) - 1
        val s1Matches = BooleanArray(s1.length)
        val s2Matches = BooleanArray(s2.length)
        var matches = 0
        for (i in s1.indices) {
            val start = max(0, i - matchDistance)
            val end = min(i + matchDistance + 1, s2.length)
            for (j in start until end) {
                if (s2Matches[j]) continue
                if (s1[i] != s2[j]) continue
                s1Matches[i] = true
                s2Matches[j] = true
                matches++
                break
            }
        }
        if (matches == 0) return 0.0
        var transpositions = 0
        var k = 0
        for (i in s1.indices) {
            if (!s1Matches[i]) continue
            while (!s2Matches[k]) k++
            if (s1[i] != s2[k]) transpositions++
            k++
        }
        val jaro = (
            matches.toDouble() / s1.length +
                matches.toDouble() / s2.length +
                (matches - transpositions / 2.0) / matches
            ) / 3.0

        var prefix = 0
        val maxPrefix = min(4, min(s1.length, s2.length))
        for (i in 0 until maxPrefix) {
            if (s1[i] == s2[i]) prefix++ else break
        }
        return jaro + 0.1 * prefix * (1.0 - jaro)
    }

    fun phoneticKey(input: String): String {
        val clean = input.lowercase(Locale.US)
            .replace("ph", "f")
            .replace("gh", "g")
            .replace("kh", "k")
            .replace("bh", "b")
            .replace("dh", "d")
            .replace("th", "t")
            .replace("sh", "s")
            .replace("ee", "i")
            .replace("oo", "u")
            .replace(Regex("[^a-z0-9]"), "")
        if (clean.isEmpty()) return ""
        val first = clean[0]
        val rest = clean.drop(1).mapNotNull { ch ->
            when (ch) {
                'b', 'f', 'p', 'v', 'w' -> '1'
                'c', 'g', 'j', 'k', 'q', 's', 'x', 'z' -> '2'
                'd', 't' -> '3'
                'l' -> '4'
                'm', 'n' -> '5'
                'r' -> '6'
                else -> null
            }
        }
        val sb = StringBuilder().append(first)
        var prev = '\u0000'
        for (c in rest) {
            if (c != prev) {
                sb.append(c)
                prev = c
            }
        }
        return sb.toString().take(6)
    }

    fun snapUtterance(raw: String, candidates: List<EntityCandidate>): SnapResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || candidates.isEmpty()) return SnapResult(trimmed, trimmed)

        val rawTokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val outTokens = mutableListOf<String>()
        val replacements = mutableListOf<Pair<String, String>>()
        val candidateClean = candidates
            .filter { it.name.trim().length >= 3 }
            .distinctBy { it.name.lowercase(Locale.US) }

        var i = 0
        while (i < rawTokens.size) {
            val token = rawTokens[i]
            val cleanOne = token.trim(',', '.', '!', '?', ':', ';', '"', '\'')
            val trailingPunct = token.drop(cleanOne.length)

            var matched = false
            // Try 2-word window first (e.g., "Rahul Sharma", "Play Store")
            if (i + 1 < rawTokens.size) {
                val nextToken = rawTokens[i + 1]
                val cleanTwoNext = nextToken.trim(',', '.', '!', '?', ':', ';', '"', '\'')
                val punctTwo = nextToken.drop(cleanTwoNext.length)
                val phrase = "$cleanOne $cleanTwoNext"
                if (cleanOne.lowercase(Locale.US) !in STOP_WORDS && cleanTwoNext.lowercase(Locale.US) !in STOP_WORDS) {
                    val bestTwo = findBestEntityMatch(phrase, candidateClean)
                    if (bestTwo != null) {
                        outTokens.add(bestTwo.name + punctTwo)
                        if (!bestTwo.name.equals(phrase, ignoreCase = false)) {
                            replacements.add(phrase to bestTwo.name)
                        }
                        i += 2
                        matched = true
                    }
                }
            }
            if (!matched) {
                val lowOne = cleanOne.lowercase(Locale.US)
                if (cleanOne.length >= 3 && lowOne !in STOP_WORDS) {
                    val bestOne = findBestEntityMatch(cleanOne, candidateClean)
                    if (bestOne != null) {
                        outTokens.add(bestOne.name + trailingPunct)
                        if (!bestOne.name.equals(cleanOne, ignoreCase = false)) {
                            replacements.add(cleanOne to bestOne.name)
                        }
                        i += 1
                        continue
                    }
                }
                outTokens.add(token)
                i += 1
            }
        }
        return SnapResult(
            snapped = outTokens.joinToString(" "),
            raw = trimmed,
            replacements = replacements
        )
    }

    private fun findBestEntityMatch(query: String, candidates: List<EntityCandidate>): EntityCandidate? {
        val qLow = query.lowercase(Locale.US)
        val qPhon = phoneticKey(query)
        var bestCand: EntityCandidate? = null
        var bestScore = 0.0
        for (c in candidates) {
            val cName = c.name.trim()
            val cLow = cName.lowercase(Locale.US)
            if (cLow == qLow) return c
            // Compare against full name and first name if multi-word
            val parts = listOf(cName) + cName.split(' ').filter { it.length >= 3 }
            for (part in parts) {
                val jw = jaroWinkler(qLow, part.lowercase(Locale.US))
                val phonMatch = qPhon.isNotEmpty() && qPhon == phoneticKey(part)
                val effective = if (phonMatch) max(jw, jw + 0.08) else jw
                val qualifies = (jw >= 0.87) || (phonMatch && jw >= 0.78)
                if (qualifies && effective > bestScore) {
                    bestScore = effective
                    bestCand = c
                }
            }
        }
        return bestCand
    }

    fun collectCandidates(context: Context, routines: List<JarvisRoutineEntity> = emptyList()): List<EntityCandidate> {
        val out = mutableListOf<EntityCandidate>()
        // 1. Installed app labels
        runCatching {
            val la = context.getSystemService(LauncherApps::class.java)
            la?.getActivityList(null, Process.myUserHandle())?.forEach { act ->
                val lbl = act.label?.toString()?.trim().orEmpty()
                if (lbl.isNotBlank()) out.add(EntityCandidate(lbl, "app", act.componentName.packageName))
            }
        }
        // 2. Contact names when READ_CONTACTS granted
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            runCatching {
                context.contentResolver.query(
                    ContactsContract.Contacts.CONTENT_URI,
                    arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
                    null,
                    null,
                    "${ContactsContract.Contacts.TIMES_CONTACTED} DESC"
                )?.use { cursor ->
                    val idx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                    var count = 0
                    while (idx >= 0 && cursor.moveToNext() && count < 120) {
                        val name = cursor.getString(idx)?.trim().orEmpty()
                        if (name.length >= 2) {
                            out.add(EntityCandidate(name, "contact"))
                            count++
                        }
                    }
                }
            }
        }
        // 3. Routine / protocol names
        routines.forEach { r ->
            if (r.name.isNotBlank()) out.add(EntityCandidate(r.name, "protocol"))
        }
        return out.distinctBy { it.name.lowercase(Locale.US) }
    }

    fun buildWhisperPrompt(candidates: List<EntityCandidate>, recentVocab: List<String>): String {
        val contacts = candidates.filter { it.type == "contact" }.take(12).map { it.name }
        val apps = candidates.filter { it.type == "app" }.take(10).map { it.name }
        val protocols = candidates.filter { it.type == "protocol" }.take(4).map { it.name }
        val terms = (listOf("Jarvis") + contacts + protocols + apps + recentVocab).distinct()
        val joined = terms.joinToString(", ")
        return if (joined.length <= 220) joined else joined.take(220).substringBeforeLast(',')
    }
}

object SpeechTranscriptCommit {
    fun computeLocalAgreementWords(
        committedTokens: List<String>,
        previousHypothesis: List<String>,
        currentHypothesis: List<String>
    ): Pair<List<String>, List<TWord>> {
        if (currentHypothesis.isEmpty()) {
            return committedTokens to committedTokens.map { TWord(it, committed = true) }
        }
        // Longest common prefix between previous and current hypothesis
        val limit = min(previousHypothesis.size, currentHypothesis.size)
        var commonPrefix = 0
        while (commonPrefix < limit &&
            previousHypothesis[commonPrefix].equals(currentHypothesis[commonPrefix], ignoreCase = true)
        ) {
            commonPrefix++
        }
        val nextCommittedCount = max(committedTokens.size, commonPrefix).coerceAtMost(currentHypothesis.size)
        val newCommitted = currentHypothesis.take(nextCommittedCount)
        val tWords = currentHypothesis.mapIndexed { idx, w ->
            TWord(text = w, committed = idx < nextCommittedCount)
        }
        return newCommitted to tWords
    }
}

object VoskModelManager {
    private const val MODEL_EN_URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
    private const val MODEL_HI_URL = "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip"

    fun modelDir(context: Context, lang: String): File {
        val tag = if (lang.equals("hi", true)) "hi" else "en"
        return File(File(context.filesDir, "vosk_models"), tag)
    }

    fun isModelAvailable(context: Context, lang: String): Boolean {
        val dir = modelDir(context, lang)
        return dir.exists() && (dir.listFiles()?.isNotEmpty() == true)
    }

    fun isVoskRuntimePresent(): Boolean =
        runCatching { Class.forName("org.vosk.Recognizer") }.isSuccess

    suspend fun downloadSmallModel(context: Context, lang: String): Boolean = withContext(Dispatchers.IO) {
        val url = if (lang.equals("hi", true)) MODEL_HI_URL else MODEL_EN_URL
        val targetDir = modelDir(context, lang)
        targetDir.mkdirs()
        val tmpZip = File(context.cacheDir, "vosk_${lang}_${System.currentTimeMillis()}.zip")
        try {
            val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful || res.body == null) return@withContext false
                tmpZip.outputStream().use { out -> res.body!!.byteStream().copyTo(out) }
            }
            ZipInputStream(tmpZip.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val cleanName = entry.name.substringAfter('/')
                    if (cleanName.isNotEmpty()) {
                        val outFile = File(targetDir, cleanName)
                        if (entry.isDirectory) outFile.mkdirs()
                        else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            targetDir.listFiles()?.isNotEmpty() == true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { tmpZip.delete() }
        }
    }
}

class JarvisLiveSpeechEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val modelRepository: ModelRepository,
    private val groqClient: GroqClient
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var captureJob: Job? = null
    private var pipeRecognizer: SpeechRecognizer? = null

    @Volatile
    private var muted = false

    @Volatile
    var activeLiveRouteLabel: String = "Standby"
        private set

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (muted) stop()
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        mainHandler.post {
            runCatching { pipeRecognizer?.stopListening() }
            runCatching { pipeRecognizer?.destroy() }
            pipeRecognizer = null
        }
    }

    @SuppressLint("MissingPermission")
    fun startUtterance(
        settings: JarvisSettingsState,
        entities: List<EntityCandidate>,
        onRmsChanged: (Float) -> Unit,
        onStateChanged: (JarvisVoiceState, String) -> Unit,
        onWordsChanged: (List<TWord>) -> Unit,
        onQuickTakeReady: (draftText: String) -> Unit,
        onAccurateFinal: (snappedText: String, rawText: String, quickTakeDraft: String?) -> Unit
    ) {
        stop()
        if (muted) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onStateChanged(JarvisVoiceState.IDLE, "Microphone permission required")
            return
        }

        val sampleRate = 16000
        val speechLangTag = when (settings.speechLanguage.lowercase(Locale.US)) {
            "en" -> "en-US"
            "hi" -> "hi-IN"
            "hinglish" -> "en-IN"
            else -> Locale.getDefault().toLanguageTag()
        }
        val whisperLanguageParam: String? = when (settings.speechLanguage.lowercase(Locale.US)) {
            "en" -> "en"
            "hi" -> "hi"
            else -> null // Auto & Hinglish leave language unset per spec
        }
        val whisperPrompt = EntitySnapper.buildWhisperPrompt(entities, settings.recentSttVocab)
        val turboModel = modelRepository.resolveFastTurboSttModel()
        val accurateModel = modelRepository.resolveAccurateSttModel()
        val apiKey = settings.groqApiKey.trim()

        captureJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                withContext(Dispatchers.Main) {
                    onStateChanged(JarvisVoiceState.IDLE, "Audio hardware unavailable")
                }
                return@launch
            }

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                withContext(Dispatchers.Main) {
                    onStateChanged(JarvisVoiceState.IDLE, "Microphone initialization failed")
                }
                return@launch
            }

            // Attach acoustic preprocessing effects when available on device
            val sessionId = recorder.audioSessionId
            val noiseSuppressor = runCatching {
                if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(sessionId)?.apply { enabled = true } else null
            }.getOrNull()
            val echoCanceler = runCatching {
                if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(sessionId)?.apply { enabled = true } else null
            }.getOrNull()
            val gainControl = runCatching {
                if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(sessionId)?.apply { enabled = true } else null
            }.getOrNull()

            // Set up Live Consumer fan-out route
            var pipeReadFd: ParcelFileDescriptor? = null
            var pipeWriteStream: ParcelFileDescriptor.AutoCloseOutputStream? = null
            var voskRecognizerObj: Any? = null
            var voskAcceptMethod: java.lang.reflect.Method? = null
            var voskPartialMethod: java.lang.reflect.Method? = null
            var voskFinalMethod: java.lang.reflect.Method? = null

            var committedTokens = emptyList<String>()
            var previousHypothesis = emptyList<String>()
            var latestLiveText = ""
            var latestVoskPartial = ""
            var lastPostedPartialMs = 0L

            fun pushLiveHypothesis(rawPartial: String, forceCommitAll: Boolean = false) {
                val clean = rawPartial.trim()
                if (clean.isEmpty()) return
                latestLiveText = clean
                val tokens = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
                val (nextCommitted, words) = if (forceCommitAll) {
                    tokens to tokens.map { TWord(it, committed = true) }
                } else {
                    SpeechTranscriptCommit.computeLocalAgreementWords(committedTokens, previousHypothesis, tokens)
                }
                committedTokens = nextCommitted
                previousHypothesis = tokens
                mainHandler.post {
                    onWordsChanged(words)
                    onStateChanged(JarvisVoiceState.LISTENING, clean)
                }
            }

            // Route 1 (API 33+): single AudioRecord -> ParcelFileDescriptor pipe -> SpeechRecognizer
            val usingApi33Pipe = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                SpeechRecognizer.isRecognitionAvailable(context)
            ) {
                val pipe = runCatching { ParcelFileDescriptor.createPipe() }.getOrNull()
                if (pipe != null) {
                    pipeReadFd = pipe[0]
                    pipeWriteStream = ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])
                    val readFdForUi = pipeReadFd
                    activeLiveRouteLabel = if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                        "Route 1: On-Device Pipe"
                    } else {
                        "Route 1: System Audio Pipe"
                    }
                    withContext(Dispatchers.Main) {
                        runCatching {
                            val rec = if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                            } else {
                                SpeechRecognizer.createSpeechRecognizer(context)
                            }
                            pipeRecognizer = rec
                            rec.setRecognitionListener(object : RecognitionListener {
                                override fun onReadyForSpeech(params: Bundle?) = Unit
                                override fun onBeginningOfSpeech() = Unit
                                override fun onRmsChanged(rmsdB: Float) = Unit
                                override fun onBufferReceived(buffer: ByteArray?) = Unit
                                override fun onEndOfSpeech() = Unit
                                override fun onError(error: Int) = Unit
                                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                                override fun onPartialResults(partialResults: Bundle?) {
                                    val txt = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                        ?.firstOrNull().orEmpty()
                                    if (txt.isNotBlank()) pushLiveHypothesis(txt, forceCommitAll = false)
                                }
                                override fun onResults(results: Bundle?) {
                                    val txt = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                        ?.firstOrNull().orEmpty()
                                    if (txt.isNotBlank()) pushLiveHypothesis(txt, forceCommitAll = true)
                                }
                            })
                            rec.startListening(recognizerIntent(readFdForUi, speechLangTag))
                        }
                    }
                    true
                } else false
            } else false

            // Route 2 (older devices / fallback): Vosk streaming recognizer on the same PCM
            val usingVosk = if (!usingApi33Pipe && VoskModelManager.isVoskRuntimePresent()) {
                val voskLang = if (settings.speechLanguage.equals("hi", true)) "hi" else "en"
                if (VoskModelManager.isModelAvailable(context, voskLang)) {
                    runCatching {
                        val modelCls = Class.forName("org.vosk.Model")
                        val recCls = Class.forName("org.vosk.Recognizer")
                        val model = modelCls.getConstructor(String::class.java)
                            .newInstance(VoskModelManager.modelDir(context, voskLang).absolutePath)
                        voskRecognizerObj = recCls.getConstructor(modelCls, Float::class.javaPrimitiveType)
                            .newInstance(model, sampleRate.toFloat())
                        voskAcceptMethod = recCls.getMethod("acceptWaveForm", ByteArray::class.java, Int::class.javaPrimitiveType)
                        voskPartialMethod = recCls.getMethod("getPartialResult")
                        voskFinalMethod = recCls.getMethod("getFinalResult")
                        activeLiveRouteLabel = "Route 2: Vosk Offline ($voskLang)"
                        true
                    }.getOrDefault(false)
                } else false
            } else false

            // Route 3: Sliding-window Whisper Turbo (every 800ms over last 6 seconds)
            val useTurboWindow = !usingApi33Pipe && !usingVosk && apiKey.isNotBlank() && turboModel != null
            if (!usingApi33Pipe && !usingVosk) {
                activeLiveRouteLabel = if (useTurboWindow) "Route 3: Whisper Turbo Window" else "Route 3: VAD + Whisper"
            }

            // Ring buffer holding up to 16 seconds of 16kHz mono PCM shorts
            val maxSamples = sampleRate * 16
            val ringSamples = ShortArray(maxSamples)
            var totalCaptured = 0
            val readBuf = ShortArray(1024)
            val speechThresholdRms = (1350f * (1.25f - settings.vadSensitivity)).coerceIn(320f, 1750f)
            var heardSpeech = false
            var silenceMs = 0L
            val startTime = System.currentTimeMillis()
            var turboJob: Job? = null

            withContext(Dispatchers.Main) {
                onWordsChanged(emptyList())
                onStateChanged(JarvisVoiceState.LISTENING, "Listening...")
            }

            if (useTurboWindow && turboModel != null) {
                turboJob = scope.launch(Dispatchers.IO) {
                    delay(800L)
                    while (isActive && !muted) {
                        val count = min(totalCaptured, sampleRate * 6)
                        if (heardSpeech && count > sampleRate / 2) {
                            val startIdx = totalCaptured - count
                            val slice = ShortArray(count) { idx -> ringSamples[(startIdx + idx) % maxSamples] }
                            val wav = JarvisVoiceLoop.encodePcmToWav(
                                AudioPcmNormalizer.shortsToLittleEndianBytes(slice),
                                sampleRate,
                                1,
                                16
                            )
                            val tmpWin = File(context.cacheDir, "jarvis_win_${System.currentTimeMillis()}.wav")
                            val res = try {
                                tmpWin.writeBytes(wav)
                                groqClient.transcribeAudioVerbose(
                                    apiKey = apiKey,
                                    modelId = turboModel.id,
                                    wavFile = tmpWin,
                                    language = whisperLanguageParam,
                                    prompt = whisperPrompt
                                )
                            } finally {
                                runCatching { tmpWin.delete() }
                            }
                            if (res.success && res.text.isNotBlank()) {
                                pushLiveHypothesis(res.text, forceCommitAll = false)
                            }
                        }
                        delay(800L)
                    }
                }
            }

            try {
                recorder.startRecording()
                while (isActive && !muted) {
                    val read = recorder.read(readBuf, 0, readBuf.size)
                    if (read <= 0) break

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = readBuf[i]
                        sumSq += (s * s).toDouble()
                        ringSamples[(totalCaptured + i) % maxSamples] = s
                    }
                    totalCaptured += read

                    val pcmChunkBytes = AudioPcmNormalizer.shortsToLittleEndianBytes(
                        if (read == readBuf.size) readBuf else readBuf.copyOfRange(0, read)
                    )
                    // Fan out to Pipe (Route 1) or Vosk (Route 2)
                    pipeWriteStream?.let { out ->
                        runCatching { out.write(pcmChunkBytes) }
                    }
                    if (usingVosk && voskRecognizerObj != null && voskAcceptMethod != null) {
                        runCatching {
                            val isFull = voskAcceptMethod.invoke(voskRecognizerObj, pcmChunkBytes, pcmChunkBytes.size) as? Boolean ?: false
                            val jsonStr = (if (isFull) voskFinalMethod?.invoke(voskRecognizerObj) else voskPartialMethod?.invoke(voskRecognizerObj)) as? String
                            val textVal = jsonStr?.let {
                                runCatching {
                                    org.json.JSONObject(it).optString(if (isFull) "text" else "partial", "")
                                }.getOrDefault("")
                            }.orEmpty().trim()
                            if (textVal.isNotBlank() && textVal != latestVoskPartial) {
                                latestVoskPartial = textVal
                                pushLiveHypothesis(textVal, forceCommitAll = isFull)
                            }
                        }
                    }

                    val rms = sqrt(sumSq / read.coerceAtLeast(1)).toFloat()
                    val norm = (rms / 4400f).coerceIn(0.06f, 1f)
                    val now = System.currentTimeMillis()
                    if (now - lastPostedPartialMs >= 32L) {
                        lastPostedPartialMs = now
                        mainHandler.post { onRmsChanged(norm) }
                    }

                    val chunkMs = (read * 1000L) / sampleRate
                    if (rms >= speechThresholdRms) {
                        heardSpeech = true
                        silenceMs = 0L
                    } else if (heardSpeech) {
                        silenceMs += chunkMs
                    }

                    val elapsed = now - startTime
                    if (heardSpeech && silenceMs >= 700L) break
                    if (!heardSpeech && elapsed >= 6500L) break
                    if (elapsed >= 16000L) break
                }
            } finally {
                turboJob?.cancel()
                runCatching { pipeWriteStream?.close() }
                runCatching { pipeReadFd?.close() }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { noiseSuppressor?.release() }
                runCatching { echoCanceler?.release() }
                runCatching { gainControl?.release() }
                mainHandler.post {
                    onRmsChanged(0.08f)
                    runCatching { pipeRecognizer?.stopListening() }
                }
            }

            val capturedCount = min(totalCaptured, maxSamples)
            if (!heardSpeech || capturedCount < sampleRate / 5 || muted) {
                withContext(Dispatchers.Main) {
                    onStateChanged(JarvisVoiceState.IDLE, if (muted) "Mic muted" else "How can I help?")
                }
                return@launch
            }

            // Commit live hypothesis immediately & trigger Quick Take if available
            val quickTakeDraft = latestLiveText.takeIf { it.isNotBlank() }?.let { draft ->
                val snappedDraft = EntitySnapper.snapUtterance(draft, entities).snapped
                withContext(Dispatchers.Main) {
                    pushLiveHypothesis(snappedDraft, forceCommitAll = true)
                    onQuickTakeReady(snappedDraft)
                }
                snappedDraft
            }

            // Consumer B: Accurate pass (trim silence + normalize gain + Groq Whisper verbose_json + EntitySnapper)
            val accurateStart = totalCaptured - capturedCount
            val fullPcm = ShortArray(capturedCount) { idx -> ringSamples[(accurateStart + idx) % maxSamples] }
            val normalizedPcm = AudioPcmNormalizer.trimSilenceAndNormalizePcm(fullPcm, sampleRate)
            val accurateModelToUse = accurateModel ?: turboModel

            if (apiKey.isNotBlank() && accurateModelToUse != null && normalizedPcm.size >= sampleRate / 5) {
                withContext(Dispatchers.Main) {
                    onStateChanged(JarvisVoiceState.TRANSCRIBING, quickTakeDraft ?: "Refining transcript...")
                }
                val wavBytes = JarvisVoiceLoop.encodePcmToWav(
                    AudioPcmNormalizer.shortsToLittleEndianBytes(normalizedPcm),
                    sampleRate,
                    1,
                    16
                )
                val tmpWav = File(context.cacheDir, "jarvis_acc_${System.currentTimeMillis()}.wav")
                val verboseRes = try {
                    tmpWav.writeBytes(wavBytes)
                    groqClient.transcribeAudioVerbose(
                        apiKey = apiKey,
                        modelId = accurateModelToUse.id,
                        wavFile = tmpWav,
                        language = whisperLanguageParam,
                        prompt = whisperPrompt
                    )
                } finally {
                    runCatching { tmpWav.delete() }
                }

                val accurateRaw = if (verboseRes.success && verboseRes.text.isNotBlank()) {
                    verboseRes.text
                } else {
                    quickTakeDraft.orEmpty()
                }
                val snapped = EntitySnapper.snapUtterance(accurateRaw, entities)
                if (snapped.snapped.isNotBlank()) {
                    val finalWords = snapped.snapped.split(Regex("\\s+")).filter { it.isNotEmpty() }
                        .map { TWord(it, committed = true) }
                    withContext(Dispatchers.Main) {
                        onWordsChanged(finalWords)
                        onStateChanged(JarvisVoiceState.THINKING, snapped.snapped)
                        onAccurateFinal(snapped.snapped, snapped.raw, quickTakeDraft)
                    }
                    return@launch
                }
            } else if (!quickTakeDraft.isNullOrBlank()) {
                val snapped = EntitySnapper.snapUtterance(quickTakeDraft, entities)
                val finalWords = snapped.snapped.split(Regex("\\s+")).filter { it.isNotEmpty() }
                    .map { TWord(it, committed = true) }
                withContext(Dispatchers.Main) {
                    onWordsChanged(finalWords)
                    onStateChanged(JarvisVoiceState.THINKING, snapped.snapped)
                    onAccurateFinal(snapped.snapped, snapped.raw, quickTakeDraft)
                }
                return@launch
            }

            withContext(Dispatchers.Main) {
                onStateChanged(JarvisVoiceState.IDLE, "Didn't catch that")
            }
        }
    }
}
