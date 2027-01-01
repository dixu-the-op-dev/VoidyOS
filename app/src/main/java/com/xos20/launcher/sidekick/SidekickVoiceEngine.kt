package com.xos20.launcher.sidekick

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xos20.launcher.SidekickAiStore
import com.xos20.launcher.SidekickAvatar
import com.xos20.launcher.SidekickMood
import com.xos20.launcher.SidekickPose
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

/**
 * Inline voice conversation & live mouth lip-sync engine for the active 3D Sidekick companion.
 * Keeps the selected character right on screen (never redirects to Jarvis).
 */
object SidekickVoiceEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    var isListening by mutableStateOf(false)
        private set
    var isSpeaking by mutableStateOf(false)
        private set
    var mouthOpen by mutableFloatStateOf(0f)
        private set
    var mouthViseme by mutableStateOf(MouthViseme.SMILE)
        private set
    var lastUserText by mutableStateOf<String?>(null)
        private set
    var lastReplyText by mutableStateOf<String?>(null)
        private set

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    private var lipSyncJob: Job? = null

    private fun ensureTts(ctx: Context, onReady: (() -> Unit)? = null) {
        if (tts != null && ttsReady) {
            onReady?.invoke()
            return
        }
        val appCtx = ctx.applicationContext
        if (tts != null) {
            onReady?.invoke()
            return
        }
        runCatching {
            tts = TextToSpeech(appCtx) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    runCatching {
                        tts?.language = Locale.getDefault()
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                mainHandler.post {
                                    isSpeaking = true
                                    startLipSyncLoop(lastReplyText.orEmpty())
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                mainHandler.post { stopLipSync() }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                mainHandler.post { stopLipSync() }
                            }
                        })
                    }
                    onReady?.invoke()
                }
            }
        }
    }

    /**
     * Makes the currently selected sidekick speak immediately with animated mouth lip-sync.
     */
    fun speak(ctx: Context, text: String, mood: SidekickMood = SidekickMood.VICTORY) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        lastReplyText = clean
        SidekickAiStore.triggerMood(mood, clean)
        // Start visual lip-sync right away even if TTS is still warming up or muted on emulator
        isSpeaking = true
        startLipSyncLoop(clean)

        val isMora = SidekickAiStore.selectedAvatar == SidekickAvatar.ANIME_3D_GIRL
        ensureTts(ctx) {
            runCatching {
                tts?.setPitch(if (isMora) 1.28f else 1.02f)
                tts?.setSpeechRate(if (isMora) 1.06f else 1.02f)
                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                }
                tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, params, "sidekick_${System.currentTimeMillis()}")
            }
        }
    }

    /**
     * Starts inline voice listening on the current companion — NEVER launches Jarvis.
     */
    fun startListening(ctx: Context) {
        stopLipSync()
        val appCtx = ctx.applicationContext
        if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
            val greet = fallbackReplyFor("hello")
            speak(appCtx, greet, SidekickMood.VICTORY)
            return
        }
        stopListening()
        isListening = true
        SidekickAiStore.triggerMood(SidekickMood.LISTENING, "Listening... talk to me!")

        runCatching {
            val sr = SpeechRecognizer.createSpeechRecognizer(appCtx)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                }
                override fun onError(error: Int) {
                    isListening = false
                    val name = SidekickAiStore.selectedAvatar.displayName
                    speak(appCtx, "Hey! I'm $name, right here with you. Try saying dance, wave, or ask the time!", SidekickMood.IDLE)
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!spoken.isNullOrBlank()) {
                        handleSpokenCommand(appCtx, spoken)
                    } else {
                        speak(appCtx, "Didn't catch that — tell me again!", SidekickMood.IDLE)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        lastUserText = partial
                        SidekickAiStore.triggerMood(SidekickMood.LISTENING, "\"$partial\"")
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            }
            sr.startListening(intent)
        }.onFailure {
            isListening = false
            speak(appCtx, fallbackReplyFor("hello"), SidekickMood.VICTORY)
        }
    }

    fun stopListening() {
        isListening = false
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    fun stopAll() {
        stopListening()
        stopLipSync()
        runCatching { tts?.stop() }
    }

    private fun startLipSyncLoop(sentence: String) {
        lipSyncJob?.cancel()
        val estMs = (sentence.length * 68L).coerceIn(1800L, 6500L)
        lipSyncJob = scope.launch {
            val start = System.currentTimeMillis()
            var step = 0
            while (System.currentTimeMillis() - start < estMs) {
                val t = (System.currentTimeMillis() - start) / 1000f
                val ch = sentence.getOrNull((step * 2) % sentence.length.coerceAtLeast(1))?.lowercaseChar() ?: 'a'
                mouthViseme = when (ch) {
                    'o', 'u', 'w' -> MouthViseme.ROUND_O
                    'e', 'i', 'y' -> MouthViseme.WIDE_EE
                    'm', 'b', 'p' -> MouthViseme.SMALL_M
                    ' ', '.', ',' -> MouthViseme.CLOSED
                    else -> MouthViseme.OPEN_AH
                }
                mouthOpen = if (mouthViseme == MouthViseme.CLOSED) {
                    0.06f
                } else {
                    (0.32f + 0.64f * abs(sin(t * 14f))).coerceIn(0.18f, 1f)
                }
                step++
                delay(75L)
            }
            stopLipSync()
        }
    }

    private fun stopLipSync() {
        lipSyncJob?.cancel()
        lipSyncJob = null
        isSpeaking = false
        mouthOpen = 0f
        mouthViseme = MouthViseme.SMILE
    }

    private fun handleSpokenCommand(ctx: Context, raw: String) {
        lastUserText = raw
        val q = raw.lowercase(Locale.getDefault())
        when {
            "dance" in q || "groove" in q -> {
                SidekickAiStore.triggerTempAnim(SidekickAnimClip.DANCE, 5500L)
                speak(ctx, "Watch these moves!", SidekickMood.VICTORY)
            }
            "wave" in q || "say hi" in q -> {
                SidekickAiStore.triggerTempAnim(SidekickAnimClip.WAVE, 4200L)
                speak(ctx, "Hiii! Nice to see you!", SidekickMood.VICTORY)
            }
            "spin" in q || "turn around" in q -> {
                SidekickAiStore.triggerTempAnim(SidekickAnimClip.SPIN, 4000L)
                speak(ctx, "Check out my 360 degree spin!", SidekickMood.VICTORY)
            }
            "jump" in q || "hop" in q -> {
                SidekickAiStore.triggerTempAnim(SidekickAnimClip.JUMP, 3200L)
                speak(ctx, "Boing! Up we go!", SidekickMood.VICTORY)
            }
            "sit" in q -> {
                SidekickAiStore.setPose(ctx, SidekickPose.SIT_DOCK)
                speak(ctx, "Taking a comfy seat on your dock!", SidekickMood.IDLE)
            }
            "walk" in q || "stroll" in q -> {
                SidekickAiStore.setPose(ctx, SidekickPose.WALK)
                speak(ctx, "Going for a walk across the dock!", SidekickMood.IDLE)
            }
            "run" in q || "chibi" in q -> {
                SidekickAiStore.setPose(ctx, SidekickPose.CHARGE_CHIBI)
                speak(ctx, "Turbo chibi sprint engaged!", SidekickMood.CHARGING)
            }
            "roblox" in q -> {
                SidekickAiStore.selectAvatar(ctx, SidekickAvatar.ROBLOX_AVATAR)
                speak(ctx, "Roblox 3D avatar reporting for duty!", SidekickMood.VICTORY)
            }
            "mora" in q || "anime" in q -> {
                SidekickAiStore.selectAvatar(ctx, SidekickAvatar.ANIME_3D_GIRL)
                speak(ctx, "Mora is back in full 3D!", SidekickMood.VICTORY)
            }
            "time" in q -> {
                val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                speak(ctx, "It's $now right now.", SidekickMood.IDLE)
            }
            "date" in q || "today" in q -> {
                val today = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
                speak(ctx, "Today is $today.", SidekickMood.IDLE)
            }
            "battery" in q -> {
                val pct = SidekickAiStore.batteryPercent
                val state = if (SidekickAiStore.isDeviceCharging) "and charging fast" else "remaining"
                speak(ctx, "Your battery is at $pct percent $state!", SidekickMood.CHARGING)
            }
            "joke" in q -> {
                speak(ctx, "Why do phones never feel lonely? Because they always have good reception!", SidekickMood.VICTORY)
            }
            else -> speak(ctx, fallbackReplyFor(q), SidekickMood.VICTORY)
        }
    }

    private fun fallbackReplyFor(q: String): String {
        val name = SidekickAiStore.selectedAvatar.displayName
        return when {
            "hello" in q || "hi" in q || "hey" in q -> "Hey! I'm $name! I'm right here on your screen. Ask me to dance, wave, sit, or check the time!"
            "love" in q || "cute" in q -> "Aww thank you! You just made my 3D pixels blush!"
            "name" in q || "who are you" in q -> "I'm $name, your live 3D companion on Voidy OS!"
            else -> "Got it! I heard \"$q\". Want me to dance, wave, or spin for you?"
        }
    }
}
