package com.xos20.launcher.jarvis

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.Visualizer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.math.sqrt

enum class JarvisVoiceState {
    IDLE,
    LISTENING,
    TRANSCRIBING,
    THINKING,
    SPEAKING
}

/**
 * In-process wake-word bus so the foreground launcher can summon Mora/Sidekick immediately
 * when the background wake service or in-app listener hears a wake phrase.
 */
object SidekickWakeEventBus {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    @Volatile
    var launcherInForeground: Boolean = false

    fun emit(transcript: String) {
        _events.tryEmit(transcript)
    }
}

/**
 * Wake-word matcher for Jarvis & Mora.
 * Triggers on "Hey Mora", "Hi Mora", "Mora", "Hey Jarvis", "Hi Jarvis", or any phrase containing "Mora" / "Jarvis".
 */
object JarvisWakeMatcher {
    private val WAKE_REGEX = Regex(
        """(?i)(?:^|[\s,;:.!?'"(\[])(?:(?:hey|hi|ok|okay|yo|hello)\s+)?(?:jarv[ie]s|mora)(?:$|[\s,;:.!?')\]])"""
    )
    private val WORD_WAKE_REGEX = Regex("""(?i)\b(?:jarvis|mora)\b""")
    private val WORD_MORA_REGEX = Regex("""(?i)\bmora\b""")

    fun matches(transcript: String): Boolean {
        val clean = transcript.trim()
        if (clean.isEmpty()) return false
        return WORD_WAKE_REGEX.containsMatchIn(clean) || WAKE_REGEX.containsMatchIn(clean)
    }

    fun isMoraWake(transcript: String): Boolean {
        val clean = transcript.trim()
        return clean.isNotEmpty() && WORD_MORA_REGEX.containsMatchIn(clean)
    }

    fun extractCommandAfterWakeWord(transcript: String): String {
        val clean = transcript.trim()
        if (!matches(clean)) return ""
        val match = WORD_WAKE_REGEX.find(clean) ?: WAKE_REGEX.find(clean) ?: return ""
        val after = clean.substring(match.range.last + 1).trimStart(' ', ',', ':', ';', '.', '!', '?')
        if (after.isNotBlank()) return after
        val before = clean.substring(0, match.range.first)
            .replace(Regex("""(?i)\b(?:hey|hi|ok|okay|yo|hello|please)\b"""), "")
            .trim(' ', ',', ':', ';', '.', '!', '?')
        return before
    }
}

class JarvisVoiceLoop(
    private val context: Context,
    private val scope: CoroutineScope,
    private val modelRepository: ModelRepository,
    private val groqClient: GroqClient = GroqClient(),
    private val aiClient: JarvisAiClient = JarvisAiClient(context)
) {
    private var audioJob: Job? = null
    private var geminiAudioJob: Job? = null
    private var ttsQueueChannel: Channel<Pair<String, Deferred<JarvisAiClient.TtsSynthesisResult>>>? = null
    private var activeAudioTrack: AudioTrack? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitializing = false
    private val pendingTtsQueue = ArrayDeque<String>()
    private val sentenceBuffer = StringBuilder()
    private val fullGeminiSpeechBuffer = StringBuilder()

    private val liveSpeechEngine = JarvisLiveSpeechEngine(context, scope, modelRepository, groqClient)
    private var entityCandidatesProvider: () -> List<EntityCandidate> = {
        EntitySnapper.collectCandidates(context)
    }

    @Volatile
    private var continuousMode = false

    @Volatile
    private var muted = false

    @Volatile
    var isCurrentlySpeaking = false
        private set

    var onRmsChanged: (Float) -> Unit = {}
    var onStateChanged: (JarvisVoiceState, String) -> Unit = { _, _ -> }
    var onVoiceError: (String) -> Unit = {}
    var onTranscriptWordsChanged: (List<TWord>) -> Unit = {}
    var onQuickTakeReady: (String) -> Unit = {}
    var onTranscriptFinal: (String) -> Unit = {}
    var onTranscriptAccurateFinal: (snapped: String, raw: String, quickTakeDraft: String?) -> Unit = { s, _, _ ->
        onTranscriptFinal(s)
    }

    private var cachedSettings: JarvisSettingsState = JarvisSettingsState()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastVisPostMs = 0L

    fun setEntityCandidatesProvider(provider: () -> List<EntityCandidate>) {
        entityCandidatesProvider = provider
    }

    fun activeLiveSpeechRoute(): String = liveSpeechEngine.activeLiveRouteLabel

    fun prepareOnDemand(settings: JarvisSettingsState = cachedSettings) {
        cachedSettings = settings
        if (!shouldUseGeminiCharonVoice()) {
            ensureTtsInitialized()
        }
    }

    private fun ensureTtsInitialized() {
        if (tts != null || ttsInitializing) return
        ttsInitializing = true
        runCatching {
            val engine = TextToSpeech(context.applicationContext) { status ->
                ttsInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    applyVoiceProfileToTts(cachedSettings)
                    while (pendingTtsQueue.isNotEmpty()) {
                        val next = pendingTtsQueue.removeFirst()
                        if (next.isNotBlank()) queueSpeak(next)
                    }
                } else {
                    pendingTtsQueue.clear()
                }
            }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isCurrentlySpeaking = true
                    onStateChanged(JarvisVoiceState.SPEAKING, "Speaking (${cachedSettings.voiceName})...")
                    mainHandler.post { onRmsChanged(0.45f) }
                }

                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    val cadence = 0.42f + ((start + end) % 5) * 0.11f
                    mainHandler.post { onRmsChanged(cadence.coerceIn(0.35f, 0.92f)) }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post { onRmsChanged(0.08f) }
                    if (sentenceBuffer.isEmpty()) {
                        finishSpeakingAndResumeIfContinuous()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isCurrentlySpeaking = false
                    mainHandler.post { onRmsChanged(0.08f) }
                }
            })
            tts = engine
        }.onFailure {
            ttsInitializing = false
            pendingTtsQueue.clear()
        }
    }

    private fun releaseTts() {
        pendingTtsQueue.clear()
        ttsReady = false
        ttsInitializing = false
        val engine = tts
        tts = null
        if (engine != null) {
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
        }
    }

    private fun finishSpeakingAndResumeIfContinuous() {
        isCurrentlySpeaking = false
        onStateChanged(JarvisVoiceState.IDLE, "Ready")
        if (continuousMode && !muted) {
            scope.launch(Dispatchers.Main) {
                delay(220L)
                if (continuousMode && !muted) startListeningCycle()
            }
        }
    }

    private fun applyVoiceProfileToTts(settings: JarvisSettingsState) {
        val engine = tts ?: return
        if (!ttsReady) return
        runCatching {
            engine.language = Locale.getDefault()
            val targetPitch = when {
                settings.voiceName.equals("Charon", ignoreCase = true) ->
                    settings.voicePitch.coerceIn(0.58f, 0.90f)
                settings.voiceName.equals("Fenrir", ignoreCase = true) ->
                    settings.voicePitch.coerceIn(0.75f, 1.02f)
                else -> settings.voicePitch.coerceIn(0.58f, 1.15f)
            }
            engine.setPitch(targetPitch)
            engine.setSpeechRate(settings.speechRate.coerceIn(0.75f, 1.5f))
            if (!settings.voiceName.equals("System", ignoreCase = true)) {
                selectMaleDeepVoice(engine)?.let { picked ->
                    engine.voice = picked
                }
            }
        }
    }

    private fun selectMaleDeepVoice(engine: TextToSpeech): Voice? {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (voices.isEmpty()) return null
        val locale = Locale.getDefault()
        val langVoices = voices.filter { v ->
            v.locale.language.equals(locale.language, ignoreCase = true)
        }.ifEmpty { voices.toList() }

        val maleHints = listOf(
            "male", "charon", "fenrir", "-iol", "-iom", "-rjs", "-tpd", "-tpc",
            "-gba", "-gbb", "-sfg", "-iob", "-aud", "-c", "-d", "-m"
        )
        val offlineLangVoices = langVoices.filter { !it.isNetworkConnectionRequired }
        val pool = offlineLangVoices.ifEmpty { langVoices }
        return pool.firstOrNull { v ->
            val n = v.name.lowercase(Locale.US)
            maleHints.any { hint -> n.contains(hint) } && !n.contains("female")
        } ?: pool.firstOrNull { !it.name.lowercase(Locale.US).contains("female") }
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        liveSpeechEngine.setMuted(isMuted)
        if (muted) stopListeningOnly()
    }

    fun setContinuous(enabled: Boolean) {
        continuousMode = enabled
    }

    fun beginConversation(settings: JarvisSettingsState) {
        if (muted) return
        if (isCurrentlySpeaking) {
            stopSpeaking()
        }
        startListeningCycle(settings)
    }

    fun updateSettings(settings: JarvisSettingsState) {
        cachedSettings = settings
        applyVoiceProfileToTts(settings)
    }

    @SuppressLint("MissingPermission")
    private fun startListeningCycle(settings: JarvisSettingsState = cachedSettings) {
        cachedSettings = settings
        if (muted) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onStateChanged(JarvisVoiceState.IDLE, "Microphone permission required")
            return
        }
        val candidates = runCatching { entityCandidatesProvider() }.getOrDefault(emptyList())
        liveSpeechEngine.startUtterance(
            settings = settings,
            entities = candidates,
            onRmsChanged = { rms -> onRmsChanged(rms) },
            onStateChanged = { st, msg -> onStateChanged(st, msg) },
            onWordsChanged = { words -> onTranscriptWordsChanged(words) },
            onQuickTakeReady = { draft -> onQuickTakeReady(draft) },
            onAccurateFinal = { snapped, raw, quickTakeDraft ->
                onTranscriptAccurateFinal(snapped, raw, quickTakeDraft)
            }
        )
    }

    @SuppressLint("MissingPermission")
    private fun startAudioRecordVadAndWhisper(apiKey: String, whisperModelId: String, sensitivity: Float) {
        audioJob?.cancel()
        audioJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                withContext(Dispatchers.Main) { startAndroidSpeechRecognizer() }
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
                withContext(Dispatchers.Main) { startAndroidSpeechRecognizer() }
                return@launch
            }

            val pcmOut = ByteArrayOutputStream()
            val buf = ShortArray(1024)
            val speechThresholdRms = (1400f * (1.25f - sensitivity)).coerceIn(350f, 1800f)
            var heardSpeech = false
            var silenceMs = 0L
            val startTime = System.currentTimeMillis()

            withContext(Dispatchers.Main) {
                onStateChanged(JarvisVoiceState.LISTENING, "Listening...")
            }

            try {
                recorder.startRecording()
                while (isActive && !muted) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read <= 0) break
                    var sumSq = 0.0
                    val byteBuf = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (i in 0 until read) {
                        val s = buf[i]
                        sumSq += (s * s).toDouble()
                        byteBuf.putShort(s)
                    }
                    val rms = sqrt(sumSq / read.coerceAtLeast(1)).toFloat()
                    val norm = (rms / 4500f).coerceIn(0.06f, 1f)
                    withContext(Dispatchers.Main) { onRmsChanged(norm) }

                    val chunkMs = (read * 1000L) / sampleRate
                    if (rms >= speechThresholdRms) {
                        heardSpeech = true
                        silenceMs = 0L
                    } else if (heardSpeech) {
                        silenceMs += chunkMs
                    }

                    pcmOut.write(byteBuf.array())

                    val elapsed = System.currentTimeMillis() - startTime
                    if (heardSpeech && silenceMs >= 850L) break
                    if (!heardSpeech && elapsed >= 6500L) break
                    if (elapsed >= 16000L) break
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }

            withContext(Dispatchers.Main) { onRmsChanged(0.08f) }

            val pcmBytes = pcmOut.toByteArray()
            if (!heardSpeech || pcmBytes.size < 3200 || muted) {
                withContext(Dispatchers.Main) {
                    onStateChanged(JarvisVoiceState.IDLE, if (muted) "Mic muted" else "How can I help?")
                }
                return@launch
            }

            withContext(Dispatchers.Main) {
                onStateChanged(JarvisVoiceState.TRANSCRIBING, "Transcribing with Whisper...")
            }
            val wavBytes = encodePcmToWav(pcmBytes, sampleRate, 1, 16)
            val tmpWav = File(context.cacheDir, "jarvis_stt_${System.currentTimeMillis()}.wav")
            val transcript = try {
                tmpWav.writeBytes(wavBytes)
                groqClient.transcribeAudioWav(apiKey, whisperModelId, tmpWav).takeIf { it.success }?.text
            } finally {
                runCatching { tmpWav.delete() }
            }
            withContext(Dispatchers.Main) {
                if (!transcript.isNullOrBlank()) {
                    onStateChanged(JarvisVoiceState.THINKING, transcript)
                    onTranscriptFinal(transcript)
                } else {
                    onStateChanged(JarvisVoiceState.IDLE, "Didn't catch that")
                }
            }
        }
    }

    private fun startAndroidSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStateChanged(JarvisVoiceState.IDLE, "Speech service unavailable")
            return
        }
        runCatching {
            speechRecognizer?.destroy()
            val rec = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = rec
            rec.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onStateChanged(JarvisVoiceState.LISTENING, "Listening...")
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    this@JarvisVoiceLoop.onRmsChanged(((rmsdB + 2f) / 12f).coerceIn(0.06f, 1f))
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    this@JarvisVoiceLoop.onRmsChanged(0.1f)
                    onStateChanged(JarvisVoiceState.THINKING, "Processing...")
                }

                override fun onError(error: Int) {
                    this@JarvisVoiceLoop.onRmsChanged(0.08f)
                    onStateChanged(JarvisVoiceState.IDLE, "How can I help?")
                }

                override fun onResults(results: Bundle?) {
                    val txt = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                    this@JarvisVoiceLoop.onRmsChanged(0.1f)
                    if (txt.isNotBlank()) {
                        onStateChanged(JarvisVoiceState.THINKING, txt)
                        onTranscriptFinal(txt)
                    } else {
                        onStateChanged(JarvisVoiceState.IDLE, "How can I help?")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val part = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                    if (part.isNotBlank()) onStateChanged(JarvisVoiceState.LISTENING, part)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            }
            rec.startListening(intent)
        }
    }

    internal fun shouldUseGeminiCharonVoice(): Boolean = isCharonVoiceRoute(cachedSettings.voiceName)

    fun startStreamingSpeech() {
        sentenceBuffer.clear()
        fullGeminiSpeechBuffer.clear()
        ttsQueueChannel?.close()
        ttsQueueChannel = null
        geminiAudioJob?.cancel()
        geminiAudioJob = null
        stopAudioTrack()
        runCatching { tts?.stop() }
        isCurrentlySpeaking = false
    }

    private fun ensureCharonPipelineStarted(): Channel<Pair<String, Deferred<JarvisAiClient.TtsSynthesisResult>>> {
        ttsQueueChannel?.let { existing ->
            if (geminiAudioJob?.isActive == true) return existing
        }
        val channel = Channel<Pair<String, Deferred<JarvisAiClient.TtsSynthesisResult>>>(capacity = 16)
        ttsQueueChannel = channel
        geminiAudioJob = scope.launch {
            var playedAny = false
            var errorReason: String? = null
            try {
                for ((preview, deferred) in channel) {
                    if (!isActive) break
                    val synth = deferred.await()
                    val audio = synth.audio
                    if (audio == null) {
                        errorReason = synth.errorMessage ?: "Google Charon voice unavailable"
                        break
                    }
                    val ok = playPcmWithAudioTrack(audio, preview)
                    if (!ok) {
                        errorReason = "Charon audio playback interrupted or unsupported format (${audio.mimeType})"
                        break
                    }
                    playedAny = true
                }
            } finally {
                ttsQueueChannel = null
            }
            if (playedAny && errorReason == null && isActive) {
                finishSpeakingAndResumeIfContinuous()
            } else {
                isCurrentlySpeaking = false
                withContext(Dispatchers.Main) {
                    onRmsChanged(0.08f)
                    if (errorReason != null) {
                        val surfaced = "Charon voice unavailable: $errorReason"
                        onStateChanged(JarvisVoiceState.IDLE, surfaced)
                        onVoiceError(surfaced)
                    } else {
                        onStateChanged(JarvisVoiceState.IDLE, "Ready")
                    }
                }
            }
        }
        return channel
    }

    private fun enqueueCharonSentence(rawSentence: String) {
        val clean = rawSentence.replace(Regex("```[\\s\\S]*?```"), "Code ready.").trim()
        if (clean.isBlank()) return
        val settingsSnapshot = cachedSettings.copy(
            voiceName = resolveEffectiveGeminiVoice(cachedSettings.voiceName)
        )
        val ch = ensureCharonPipelineStarted()
        val deferred = scope.async(Dispatchers.IO) {
            aiClient.synthesizeSpeechWithGeminiResult(clean, settingsSnapshot)
        }
        if (ch.trySend(clean to deferred).isFailure) {
            deferred.cancel()
            mainHandler.post {
                onVoiceError("Charon voice queue saturated or closed.")
            }
        }
    }

    fun appendSpeechToken(delta: String, enabled: Boolean) {
        if (!enabled) return
        val sanitized = delta.replace(Regex("[*_`#]"), "")
        if (shouldUseGeminiCharonVoice()) {
            fullGeminiSpeechBuffer.append(sanitized)
            val cur = fullGeminiSpeechBuffer.toString()
            val endIdx = cur.indexOfAny(charArrayOf('.', '!', '?', '\n'))
            if (endIdx >= 10) {
                val chunk = cur.substring(0, endIdx + 1).trim()
                fullGeminiSpeechBuffer.delete(0, endIdx + 1)
                if (chunk.length >= 4 && !chunk.contains("```")) {
                    enqueueCharonSentence(chunk)
                }
            } else if (cur.length >= 180) {
                val splitAt = cur.lastIndexOf(' ', 170)
                if (splitAt > 40) {
                    val chunk = cur.substring(0, splitAt).trim()
                    fullGeminiSpeechBuffer.delete(0, splitAt + 1)
                    enqueueCharonSentence(chunk)
                }
            }
            return
        }
        if (!ttsReady) return
        sentenceBuffer.append(sanitized)
        val cur = sentenceBuffer.toString()
        val endIdx = cur.indexOfAny(charArrayOf('.', '!', '?', '\n'))
        if (endIdx >= 0) {
            val chunk = cur.substring(0, endIdx + 1).trim()
            sentenceBuffer.delete(0, endIdx + 1)
            if (chunk.length >= 3 && !chunk.contains("```")) {
                queueSpeak(chunk)
            }
        }
    }

    fun flushSpeech(enabled: Boolean) {
        if (!enabled) {
            sentenceBuffer.clear()
            fullGeminiSpeechBuffer.clear()
            ttsQueueChannel?.close()
            ttsQueueChannel = null
            return
        }
        if (shouldUseGeminiCharonVoice()) {
            val rem = fullGeminiSpeechBuffer.toString()
                .replace(Regex("```[\\s\\S]*?```"), "Code ready.")
                .trim()
            fullGeminiSpeechBuffer.clear()
            sentenceBuffer.clear()
            if (rem.isNotBlank()) {
                enqueueCharonSentence(rem)
            }
            ttsQueueChannel?.close()
            return
        }

        if (!ttsReady) {
            sentenceBuffer.clear()
            fullGeminiSpeechBuffer.clear()
            return
        }
        val rem = sentenceBuffer.toString().replace(Regex("```[\\s\\S]*?```"), "Code ready.").trim()
        sentenceBuffer.clear()
        fullGeminiSpeechBuffer.clear()
        if (rem.isNotBlank()) queueSpeak(rem)
    }

    private suspend fun playPcmWithAudioTrack(
        audio: JarvisAiClient.GeminiSynthesizedAudio,
        spokenPreview: String
    ): Boolean = withContext(Dispatchers.IO) {
        val raw = audio.pcmOrEncodedBytes
        if (raw.isEmpty()) return@withContext false
        // Skip RIFF/WAVE header if returned as WAV, or stream raw L16 PCM
        val rawPcm = if (raw.size > 44 && raw[0] == 'R'.code.toByte() && raw[1] == 'I'.code.toByte()) {
            raw.copyOfRange(44, raw.size)
        } else if (audio.mimeType.contains("L16", ignoreCase = true) || audio.mimeType.contains("pcm", ignoreCase = true) || audio.mimeType.contains("wav", ignoreCase = true)) {
            raw
        } else {
            return@withContext false
        }
        val pcmBytes = if (
            audio.mimeType.contains("endianness=big", ignoreCase = true) ||
            audio.mimeType.contains("pcm_s16be", ignoreCase = true)
        ) {
            ByteArray(rawPcm.size).also { out ->
                var i = 0
                while (i + 1 < rawPcm.size) {
                    out[i] = rawPcm[i + 1]
                    out[i + 1] = rawPcm[i]
                    i += 2
                }
            }
        } else {
            rawPcm
        }
        if (pcmBytes.isEmpty()) return@withContext false

        val minBuf = AudioTrack.getMinBufferSize(
            audio.sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(audio.sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, pcmBytes.size.coerceAtMost(minBuf * 8)))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return@withContext false

        activeAudioTrack = track
        isCurrentlySpeaking = true
        val visualizer = runCatching {
            Visualizer(track.audioSessionId).apply {
                val range = Visualizer.getCaptureSizeRange()
                captureSize = range.getOrElse(0) { 128 }.coerceIn(128, 512)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {
                            if (waveform == null || waveform.isEmpty()) return
                            var sum = 0.0
                            for (b in waveform) {
                                val centered = (b.toInt() and 0xFF) - 128
                                sum += (centered * centered).toDouble()
                            }
                            val norm = (sqrt(sum / waveform.size) / 38f).toFloat().coerceIn(0.14f, 0.98f)
                            val now = System.currentTimeMillis()
                            if (now - lastVisPostMs >= 26L) {
                                lastVisPostMs = now
                                mainHandler.post { onRmsChanged(norm) }
                            }
                        }
                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) = Unit
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    false
                )
                enabled = true
            }
        }.getOrNull()

        withContext(Dispatchers.Main) {
            onStateChanged(JarvisVoiceState.SPEAKING, "${cachedSettings.voiceName}: ${spokenPreview.take(80)}")
        }
        return@withContext try {
            track.play()
            var offset = 0
            val chunkSize = minBuf
            while (offset < pcmBytes.size && isActive && isCurrentlySpeaking) {
                val len = minOf(chunkSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, len)
                if (written <= 0) break
                if (visualizer == null && written >= 2) {
                    var sumSq = 0.0
                    val sampleCount = written / 2
                    var idx = offset
                    val end = offset + sampleCount * 2
                    while (idx + 1 < end) {
                        val s = ((pcmBytes[idx + 1].toInt() shl 8) or (pcmBytes[idx].toInt() and 0xFF)).toShort()
                        sumSq += (s * s).toDouble()
                        idx += 2
                    }
                    val rms = sqrt(sumSq / sampleCount.coerceAtLeast(1)).toFloat()
                    val norm = (rms / 5200f).coerceIn(0.14f, 0.96f)
                    val now = System.currentTimeMillis()
                    if (now - lastVisPostMs >= 28L) {
                        lastVisPostMs = now
                        mainHandler.post { onRmsChanged(norm) }
                    }
                }
                offset += written
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching {
                visualizer?.enabled = false
                visualizer?.release()
            }
            mainHandler.post { onRmsChanged(0.08f) }
            runCatching { track.stop() }
            runCatching { track.release() }
            if (activeAudioTrack === track) activeAudioTrack = null
        }
    }

    private fun speakParagraphsViaTts(text: String) {
        if (!ttsReady) return
        applyVoiceProfileToTts(cachedSettings)
        val sentences = text.split(Regex("(?<=[.!?\\n])\\s+")).filter { it.isNotBlank() }
        if (sentences.isEmpty()) {
            queueSpeak(text)
        } else {
            sentences.forEach { queueSpeak(it) }
        }
    }

    internal fun queueSpeak(sentence: String) {
        if (sentence.isBlank()) return
        if (shouldUseGeminiCharonVoice()) {
            onVoiceError("Charon voice route is active; skipping local Android TTS.")
            return
        }
        ensureTtsInitialized()
        if (!ttsReady) {
            if (pendingTtsQueue.size < 8) pendingTtsQueue.addLast(sentence)
            return
        }
        applyVoiceProfileToTts(cachedSettings)
        isCurrentlySpeaking = true
        onStateChanged(JarvisVoiceState.SPEAKING, sentence.take(90))
        tts?.speak(sentence.take(420), TextToSpeech.QUEUE_ADD, null, "j_${UUID.randomUUID()}")
    }

    private fun stopAudioTrack() {
        val track = activeAudioTrack
        activeAudioTrack = null
        if (track != null) {
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    fun stopListeningOnly() {
        audioJob?.cancel()
        audioJob = null
        liveSpeechEngine.stop()
        runCatching { speechRecognizer?.stopListening() }
        onRmsChanged(0.08f)
    }

    fun stopSpeaking() {
        sentenceBuffer.clear()
        fullGeminiSpeechBuffer.clear()
        ttsQueueChannel?.close()
        ttsQueueChannel = null
        geminiAudioJob?.cancel()
        geminiAudioJob = null
        isCurrentlySpeaking = false
        stopAudioTrack()
        runCatching { tts?.stop() }
    }

    fun stopAll() {
        continuousMode = false
        pendingTtsQueue.clear()
        stopListeningOnly()
        stopSpeaking()
        onStateChanged(JarvisVoiceState.IDLE, "Stopped")
    }

    /**
     * Full on-demand teardown called when Jarvis overlay/activity closes.
     * Frees SpeechRecognizer, AudioTrack/AudioRecord, and TextToSpeech engine bindings.
     */
    fun deactivateAndReleaseTransientResources() {
        stopAll()
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        releaseTts()
        mainHandler.removeCallbacksAndMessages(null)
    }

    fun release() {
        deactivateAndReleaseTransientResources()
    }

    companion object {
        fun isCharonVoiceRoute(voiceName: String): Boolean {
            val clean = voiceName.trim()
            return !clean.equals("Friday", ignoreCase = true) &&
                !clean.equals("System", ignoreCase = true)
        }

        fun resolveEffectiveGeminiVoice(voiceName: String): String {
            return if (isCharonVoiceRoute(voiceName)) "Charon" else voiceName.trim()
        }

        fun encodePcmToWav(pcm: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val totalDataLen = pcm.size + 36
            val out = ByteArrayOutputStream(pcm.size + 44)
            fun writeStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
            fun writeInt(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF)
                out.write((v shr 24) and 0xFF)
            }
            fun writeShort(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
            }
            writeStr("RIFF")
            writeInt(totalDataLen)
            writeStr("WAVEfmt ")
            writeInt(16)
            writeShort(1)
            writeShort(channels)
            writeInt(sampleRate)
            writeInt(byteRate)
            writeShort(channels * bitsPerSample / 8)
            writeShort(bitsPerSample)
            writeStr("data")
            writeInt(pcm.size)
            out.write(pcm)
            return out.toByteArray()
        }
    }
}

/**
 * Wake-word foreground service: wakes Jarvis on "Hey Jarvis", "Hi Jarvis", or any phrase containing "Jarvis".
 * Uses Groq Whisper Ears when available and falls back seamlessly to continuous on-device SpeechRecognizer.
 */
class JarvisWakeWordService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var monitorJob: Job? = null
    private var wakeSpeechRecognizer: SpeechRecognizer? = null

    @Volatile
    private var lastTriggerAt = 0L

    override fun onCreate() {
        super.onCreate()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return
        }
        val notif = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(2042, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(2042, notif)
            }
        }
        startWakeWordLoop()
    }

    @SuppressLint("MissingPermission")
    private fun startWakeWordLoop() {
        val repo = ModelRepository(this)
        val client = GroqClient()
        val store = JarvisSecurityStore(this)
        val hasGroqEars = store.current.groqApiKey.isNotBlank() && repo.resolveBestModelForRole(GroqRole.EARS) != null

        if (!hasGroqEars) {
            startOnDeviceWakeSpeechRecognizer(store)
            return
        }

        monitorJob = serviceScope.launch {
            val sr = 16000
            val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(2048)
            val rec = runCatching {
                AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf * 2)
            }.getOrNull()

            if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { rec?.release() }
                mainHandler.post { startOnDeviceWakeSpeechRecognizer(store) }
                return@launch
            }
            val buf = ShortArray(1024)
            try {
                rec.startRecording()
                while (isActive && store.current.wakeWordEnabled) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n <= 0) {
                        delay(100)
                        continue
                    }
                    var sum = 0.0
                    for (i in 0 until n) sum += (buf[i] * buf[i]).toDouble()
                    val rms = sqrt(sum / n.coerceAtLeast(1))
                    if (rms > 1400.0 && System.currentTimeMillis() - lastTriggerAt > 4000L) {
                        val capture = ByteArrayOutputStream()
                        val bb = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until n) bb.putShort(buf[i])
                        capture.write(bb.array())
                        repeat(24) {
                            val r2 = rec.read(buf, 0, buf.size)
                            if (r2 > 0) {
                                val b2 = ByteBuffer.allocate(r2 * 2).order(ByteOrder.LITTLE_ENDIAN)
                                for (j in 0 until r2) b2.putShort(buf[j])
                                capture.write(b2.array())
                            }
                        }
                        val key = store.current.groqApiKey
                        val ears = repo.resolveBestModelForRole(GroqRole.EARS)
                        if (key.isNotBlank() && ears != null) {
                            val wav = JarvisVoiceLoop.encodePcmToWav(capture.toByteArray(), sr, 1, 16)
                            val tmpWakeWav = File(cacheDir, "jarvis_wake_${System.currentTimeMillis()}.wav")
                            val heard = try {
                                tmpWakeWav.writeBytes(wav)
                                client.transcribeAudioWav(key, ears.id, tmpWakeWav).text
                            } finally {
                                runCatching { tmpWakeWav.delete() }
                            }
                            if (JarvisWakeMatcher.matches(heard)) {
                                triggerWakeLaunch(heard)
                            }
                        } else {
                            mainHandler.post { startOnDeviceWakeSpeechRecognizer(store) }
                            break
                        }
                    } else {
                        delay(40)
                    }
                }
            } finally {
                runCatching { rec.stop() }
                runCatching { rec.release() }
            }
        }
    }

    private fun startOnDeviceWakeSpeechRecognizer(store: JarvisSecurityStore) {
        if (!store.current.wakeWordEnabled) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        mainHandler.post {
            if (!store.current.wakeWordEnabled) return@post
            runCatching {
                wakeSpeechRecognizer?.destroy()
                val rec = SpeechRecognizer.createSpeechRecognizer(this)
                wakeSpeechRecognizer = rec
                rec.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit

                    override fun onPartialResults(partialResults: Bundle?) {
                        val txt = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (JarvisWakeMatcher.matches(txt) && System.currentTimeMillis() - lastTriggerAt > 4000L) {
                            triggerWakeLaunch(txt)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val txt = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (JarvisWakeMatcher.matches(txt) && System.currentTimeMillis() - lastTriggerAt > 4000L) {
                            triggerWakeLaunch(txt)
                        }
                        if (store.current.wakeWordEnabled) {
                            mainHandler.postDelayed({ startOnDeviceWakeSpeechRecognizer(store) }, 450L)
                        }
                    }

                    override fun onError(error: Int) {
                        if (store.current.wakeWordEnabled) {
                            mainHandler.postDelayed({ startOnDeviceWakeSpeechRecognizer(store) }, 750L)
                        }
                    }
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                }
                rec.startListening(intent)
            }
        }
    }

    private fun triggerWakeLaunch(heardTranscript: String) {
        lastTriggerAt = System.currentTimeMillis()
        SidekickWakeEventBus.emit(heardTranscript)
        if (JarvisWakeMatcher.isMoraWake(heardTranscript) && SidekickWakeEventBus.launcherInForeground) {
            return
        }
        val trailingCommand = JarvisWakeMatcher.extractCommandAfterWakeWord(heardTranscript)
        val launch = Intent(this@JarvisWakeWordService, JarvisAssistantActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_WAKE_TRIGGERED, true)
            if (trailingCommand.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, trailingCommand)
            }
        }
        startActivity(launch)
    }

    private fun buildNotification(): Notification {
        val cid = "jarvis_wake_word_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm?.getNotificationChannel(cid) == null) {
                nm?.createNotificationChannel(
                    NotificationChannel(cid, "Mora & Jarvis Wake Word", NotificationManager.IMPORTANCE_MIN)
                )
            }
        }
        val pi = PendingIntent.getActivity(
            this,
            4042,
            Intent(this, JarvisAssistantActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, cid) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setContentTitle("Mora & J.A.R.V.I.S. Wake Word Active")
            .setContentText("Say \"Hey Mora\" or \"Hey Jarvis\" to summon")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post { runCatching { wakeSpeechRecognizer?.destroy() } }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_WAKE_TRIGGERED = "jarvis_wake_triggered"

        fun syncService(ctx: Context, enabled: Boolean) {
            val hasMic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val intent = Intent(ctx, JarvisWakeWordService::class.java)
            if (enabled && hasMic) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(intent)
                    else ctx.startService(intent)
                }
            } else {
                runCatching { ctx.stopService(intent) }
            }
        }
    }
}
