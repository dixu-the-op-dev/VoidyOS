package com.xos20.launcher

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Procedural zero-asset UI sound effects for Voidy OS setup, gestures, and Mora companion interactions.
 * Synthesizes soft Liquid Glass chimes & ticks on a daemon thread and honors silent/vibrate ringer modes.
 */
enum class VoidySfx {
    TICK,
    POP,
    SWIPE,
    WHOOSH,
    CHIME,
    SUCCESS
}

object VoidyUiSfx {
    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "VoidyUiSfx").apply { isDaemon = true }
    }
    @Volatile var enabled: Boolean = true

    fun play(ctx: Context?, sfx: VoidySfx) {
        if (!enabled || ctx == null) return
        val appCtx = ctx.applicationContext ?: return
        runCatching {
            val am = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        }
        executor.execute {
            runCatching {
                val pcm = synthesize(sfx)
                val minBytes = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(pcm.size * 2)
                val track = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (pcm.size * 1000L / SAMPLE_RATE) + 45L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            }
        }
    }

    internal fun synthesize(sfx: VoidySfx): ShortArray {
        return when (sfx) {
            VoidySfx.TICK -> renderTone(durationMs = 34, freqStart = 1280.0, freqEnd = 920.0, amp = 0.22, decay = 95.0)
            VoidySfx.POP -> renderTone(durationMs = 72, freqStart = 520.0, freqEnd = 960.0, amp = 0.28, decay = 42.0)
            VoidySfx.SWIPE -> renderTone(durationMs = 88, freqStart = 320.0, freqEnd = 740.0, amp = 0.20, decay = 30.0)
            VoidySfx.WHOOSH -> renderDualTone(durationMs = 175, f1a = 240.0, f1b = 620.0, f2a = 480.0, f2b = 980.0, amp = 0.19, decay = 18.0)
            VoidySfx.CHIME -> renderChord(durationMs = 260, freqs = doubleArrayOf(659.25, 987.77, 1318.51), amp = 0.22, decay = 11.0)
            VoidySfx.SUCCESS -> renderArpeggio(notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5), noteMs = 68, amp = 0.23)
        }
    }

    private fun renderTone(durationMs: Int, freqStart: Double, freqEnd: Double, amp: Double, decay: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / count
            val f = freqStart + (freqEnd - freqStart) * u
            phase += 2.0 * PI * f / SAMPLE_RATE
            val env = exp(-t * decay) * sin(minOf(1.0, u * 16.0) * PI * 0.5)
            out[i] = (sin(phase) * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun renderDualTone(durationMs: Int, f1a: Double, f1b: Double, f2a: Double, f2b: Double, amp: Double, decay: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / count
            p1 += 2.0 * PI * (f1a + (f1b - f1a) * u) / SAMPLE_RATE
            p2 += 2.0 * PI * (f2a + (f2b - f2a) * u) / SAMPLE_RATE
            val env = exp(-t * decay) * sin(u * PI)
            val s = (sin(p1) * 0.65 + sin(p2) * 0.35) * env * amp
            out[i] = (s * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun renderChord(durationMs: Int, freqs: DoubleArray, amp: Double, decay: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / count
            val env = exp(-t * decay) * sin(minOf(1.0, u * 18.0) * PI * 0.5)
            var sum = 0.0
            for (k in freqs.indices) {
                sum += sin(2.0 * PI * freqs[k] * t)
            }
            val s = (sum / freqs.size) * env * amp
            out[i] = (s * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun renderArpeggio(notes: DoubleArray, noteMs: Int, amp: Double): ShortArray {
        val step = (SAMPLE_RATE * noteMs / 1000.0).toInt().coerceAtLeast(1)
        val tail = (SAMPLE_RATE * 0.16).toInt()
        val total = step * notes.size + tail
        val out = ShortArray(total)
        for (n in notes.indices) {
            val start = n * step
            val len = (total - start).coerceAtMost(step + tail)
            val freq = notes[n]
            for (i in 0 until len) {
                val t = i.toDouble() / SAMPLE_RATE
                val attack = minOf(1.0, t / 0.006)
                val env = attack * exp(-t * 12.5)
                val v = sin(2.0 * PI * freq * t) * env * amp * Short.MAX_VALUE
                val acc = out[start + i].toInt() + v.toInt()
                out[start + i] = acc.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }
}
