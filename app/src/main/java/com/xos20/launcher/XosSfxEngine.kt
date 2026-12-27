package com.xos20.launcher

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

enum class XosSfxEvent {
    WAKE_CHIME,
    LISTEN_PING,
    THINKING_PULSE,
    TOOL_SATELLITE,
    SPEAK_READY,
    SUCCESS,
    ERROR,
    DISMISS,
    DEX_WINDOW_OPEN,
    DEX_WINDOW_SNAP,
    DEX_FULLSCREEN,
    DEX_WINDOW_CLOSE,
    FOD_REVEAL
}

/**
 * Zero-asset procedural HUD & desktop sound effects synthesizer.
 * Synthesizes crisp PCM16 mono buffers off the main thread and plays via AudioTrack MODE_STATIC.
 */
object XosSfxEngine {
    const val SAMPLE_RATE = 22050
    private const val PREFS_NAME = "xos_sfx"
    private const val KEY_ENABLED = "sfx_enabled"
    private const val KEY_VOLUME = "sfx_volume"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cache = ConcurrentHashMap<XosSfxEvent, ShortArray>()
    private val lastPlayMs = ConcurrentHashMap<XosSfxEvent, Long>()

    @Volatile
    private var initialized = false

    var enabledState by mutableStateOf(true)
        private set

    var volumeState by mutableFloatStateOf(0.55f)
        private set

    fun initOnce(context: Context) {
        if (initialized) return
        val sp = runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }.getOrNull()
        if (sp != null) {
            enabledState = sp.getBoolean(KEY_ENABLED, true)
            volumeState = sp.getFloat(KEY_VOLUME, 0.55f).coerceIn(0f, 1f)
        }
        initialized = true
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        initOnce(context)
        enabledState = enabled
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply()
        }
    }

    fun setVolume(context: Context, volume: Float) {
        initOnce(context)
        val clamped = volume.coerceIn(0f, 1f)
        volumeState = clamped
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putFloat(KEY_VOLUME, clamped).apply()
        }
    }

    fun play(event: XosSfxEvent, context: Context? = null) {
        if (context != null) initOnce(context)
        if (!enabledState || volumeState <= 0.01f) return
        val now = System.currentTimeMillis()
        val prev = lastPlayMs[event] ?: 0L
        if (now - prev < 55L) return
        lastPlayMs[event] = now

        val gain = volumeState
        scope.launch {
            val pcm = cache.getOrPut(event) { synthesizeWaveform(event) }
            playPcmStatic(pcm, gain)
        }
    }

    private suspend fun playPcmStatic(pcm: ShortArray, gain: Float) {
        if (pcm.isEmpty()) return
        val byteSize = pcm.size * 2
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return

        try {
            val wrote = track.write(pcm, 0, pcm.size)
            if (wrote > 0) {
                runCatching { track.setVolume(gain.coerceIn(0f, 1f)) }
                runCatching { track.play() }
                val durMs = ((pcm.size.toFloat() / SAMPLE_RATE) * 1000f).toLong() + 45L
                delay(durMs)
            }
        } catch (_: Throwable) {
            // Safe no-op in headless/restricted audio environments
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    /**
     * Pure deterministic PCM16 waveform synthesizer (tested cleanly in JVM unit tests).
     */
    fun synthesizeWaveform(event: XosSfxEvent): ShortArray {
        val durationSec = when (event) {
            XosSfxEvent.WAKE_CHIME -> 0.34f
            XosSfxEvent.LISTEN_PING -> 0.11f
            XosSfxEvent.THINKING_PULSE -> 0.12f
            XosSfxEvent.TOOL_SATELLITE -> 0.085f
            XosSfxEvent.SPEAK_READY -> 0.16f
            XosSfxEvent.SUCCESS -> 0.24f
            XosSfxEvent.ERROR -> 0.22f
            XosSfxEvent.DISMISS -> 0.20f
            XosSfxEvent.DEX_WINDOW_OPEN -> 0.13f
            XosSfxEvent.DEX_WINDOW_SNAP -> 0.09f
            XosSfxEvent.DEX_FULLSCREEN -> 0.19f
            XosSfxEvent.DEX_WINDOW_CLOSE -> 0.11f
            XosSfxEvent.FOD_REVEAL -> 0.42f
        }
        val n = (SAMPLE_RATE * durationSec).roundToInt().coerceAtLeast(1)
        val out = ShortArray(n)
        var phaseA = 0.0
        var phaseB = 0.0
        var phaseC = 0.0

        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val u = i.toFloat() / (n - 1).coerceAtLeast(1)
            val attack = (t / 0.008f).coerceIn(0f, 1f)
            val decay = exp(-u * 4.2f)
            val env = attack * decay

            var sample = 0.0
            when (event) {
                XosSfxEvent.WAKE_CHIME -> {
                    val f1 = 392.0 + u * 268.0
                    val f2 = 587.33 + u * 196.0
                    val f3 = 1174.66
                    phaseA += 2.0 * PI * f1 / SAMPLE_RATE
                    phaseB += 2.0 * PI * f2 / SAMPLE_RATE
                    phaseC += 2.0 * PI * f3 / SAMPLE_RATE
                    val stage2 = if (u > 0.28f) ((u - 0.28f) / 0.72f).coerceIn(0f, 1f) else 0f
                    sample = (sin(phaseA) * 0.45 + sin(phaseB) * (0.38 * stage2 + 0.15) + sin(phaseC) * 0.16 * stage2) * env
                }
                XosSfxEvent.LISTEN_PING -> {
                    val f = 560.0 + u * 360.0
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    phaseB += 2.0 * PI * (f * 2.0) / SAMPLE_RATE
                    sample = (sin(phaseA) * 0.70 + sin(phaseB) * 0.22) * env
                }
                XosSfxEvent.THINKING_PULSE -> {
                    val pulseEnv = if (u < 0.45f) sin((u / 0.45f) * PI).toFloat() else if (u > 0.55f) sin(((u - 0.55f) / 0.45f) * PI).toFloat() * 0.8f else 0f
                    val f = if (u < 0.5f) 260.0 else 330.0
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    sample = sin(phaseA) * 0.58 * pulseEnv * attack
                }
                XosSfxEvent.TOOL_SATELLITE -> {
                    val f = 920.0 + u * 340.0
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    phaseB += 2.0 * PI * (f * 1.5) / SAMPLE_RATE
                    sample = (sin(phaseA) * 0.65 + sin(phaseB) * 0.25) * env
                }
                XosSfxEvent.SPEAK_READY -> {
                    val f = if (u < 0.46f) 440.0 else 587.33
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    sample = sin(phaseA) * 0.62 * env
                }
                XosSfxEvent.SUCCESS -> {
                    val f1 = 523.25
                    val f2 = 659.25
                    val f3 = 783.99
                    phaseA += 2.0 * PI * f1 / SAMPLE_RATE
                    phaseB += 2.0 * PI * f2 / SAMPLE_RATE
                    phaseC += 2.0 * PI * f3 / SAMPLE_RATE
                    val g2 = ((u - 0.16f) * 3f).coerceIn(0f, 1f)
                    val g3 = ((u - 0.34f) * 3f).coerceIn(0f, 1f)
                    sample = (sin(phaseA) * 0.40 + sin(phaseB) * 0.35 * g2 + sin(phaseC) * 0.35 * g3) * env
                }
                XosSfxEvent.ERROR -> {
                    val f = 250.0 - u * 110.0
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    phaseB += 2.0 * PI * (f * 1.414) / SAMPLE_RATE
                    sample = (sin(phaseA) * 0.65 + sin(phaseB) * 0.30) * env
                }
                XosSfxEvent.DISMISS -> {
                    val f = 660.0 - u * 420.0
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    phaseB += 2.0 * PI * (f * 0.5) / SAMPLE_RATE
                    sample = (sin(phaseA) * 0.55 + sin(phaseB) * 0.30) * env
                }
                XosSfxEvent.DEX_WINDOW_OPEN -> {
                    val f = 360.0 + u * 240.0
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    phaseB += 2.0 * PI * (f * 2.0) / SAMPLE_RATE
                    sample = (sin(phaseA) * 0.62 + sin(phaseB) * 0.22) * env
                }
                XosSfxEvent.DEX_WINDOW_SNAP -> {
                    val f = 760.0 + u * 360.0
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    sample = sin(phaseA) * 0.68 * exp(-u * 6.5f) * attack
                }
                XosSfxEvent.DEX_FULLSCREEN -> {
                    val f1 = 330.0 + u * 440.0
                    val f2 = 660.0 + u * 220.0
                    phaseA += 2.0 * PI * f1 / SAMPLE_RATE
                    phaseB += 2.0 * PI * f2 / SAMPLE_RATE
                    sample = (sin(phaseA) * 0.52 + sin(phaseB) * 0.28) * env
                }
                XosSfxEvent.DEX_WINDOW_CLOSE -> {
                    val f = 520.0 - u * 270.0
                    phaseA += 2.0 * PI * f / SAMPLE_RATE
                    sample = sin(phaseA) * 0.58 * exp(-u * 5.0f) * attack
                }
                XosSfxEvent.FOD_REVEAL -> {
                    val f1 = 528.0 + u * 264.0
                    val f2 = 792.0 + u * 396.0
                    val f3 = 1056.0 + u * 180.0
                    phaseA += 2.0 * PI * f1 / SAMPLE_RATE
                    phaseB += 2.0 * PI * f2 / SAMPLE_RATE
                    phaseC += 2.0 * PI * f3 / SAMPLE_RATE
                    val swell = sin(u * PI).toFloat()
                    sample = (sin(phaseA) * 0.42 + sin(phaseB) * 0.30 + sin(phaseC) * 0.16) * swell * exp(-u * 1.9f) * attack
                }
            }
            val clamped = (sample * 18000.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = clamped.toShort()
        }
        return out
    }
}
