package com.xos20.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.jarvis.JarvisOrbMath
import com.xos20.launcher.jarvis.JarvisOrbMotionState
import com.xos20.launcher.jarvis.JarvisStepChip
import com.xos20.launcher.jarvis.JarvisVoiceState
import com.xos20.launcher.jarvis.resolveOrbMotionState
import com.xos20.launcher.liquidglass.GlassQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisOrbSfxDeXTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("xos_sfx", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_dex_test", Context.MODE_PRIVATE).edit().clear().apply()
    }

    @Test
    fun jarvisOrbMath_adaptiveCountsAndFibonacciSphere_areDeterministicAndUnitRadius() {
        assertEquals(
            JarvisOrbMath.ULTRA_PARTICLES,
            JarvisOrbMath.adaptiveParticleCount(perfProfile = 3, adaptiveLevel = GlassQuality.High)
        )
        assertEquals(
            JarvisOrbMath.BALANCED_PARTICLES,
            JarvisOrbMath.adaptiveParticleCount(perfProfile = 2, adaptiveLevel = GlassQuality.High)
        )
        assertEquals(
            JarvisOrbMath.BALANCED_PARTICLES,
            JarvisOrbMath.adaptiveParticleCount(perfProfile = 3, adaptiveLevel = GlassQuality.Balanced)
        )
        assertEquals(
            JarvisOrbMath.LITE_PARTICLES,
            JarvisOrbMath.adaptiveParticleCount(perfProfile = 1, adaptiveLevel = GlassQuality.High)
        )
        assertEquals(
            JarvisOrbMath.LITE_PARTICLES,
            JarvisOrbMath.adaptiveParticleCount(perfProfile = 3, adaptiveLevel = GlassQuality.Low)
        )

        val count = 900
        val pts = JarvisOrbMath.fibonacciSphere(count)
        assertEquals(count * 3, pts.size)
        for (i in 0 until count) {
            val x = pts[i * 3]
            val y = pts[i * 3 + 1]
            val z = pts[i * 3 + 2]
            assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
            val r = sqrt(x * x + y * y + z * z)
            assertEquals(1f, r, 0.002f)
        }
    }

    @Test
    fun jarvisOrbMath_textMorphAndZeroAllocBucketProjection_preserveTotalPointCount() {
        val count = 900
        val sphere = JarvisOrbMath.fibonacciSphere(count)
        val textTargets = JarvisOrbMath.rasterizeTextTargets("J.A.R.V.I.S", count)
        assertEquals(count * 3, textTargets.size)
        var nonZeroCoords = 0
        for (i in 0 until count) {
            val tx = textTargets[i * 3]
            val ty = textTargets[i * 3 + 1]
            val tz = textTargets[i * 3 + 2]
            assertTrue(tx.isFinite() && ty.isFinite() && tz.isFinite())
            assertTrue(abs(tx) <= 1.3f)
            assertTrue(abs(ty) <= 0.4f)
            if (abs(tx) > 0.01f || abs(ty) > 0.01f) nonZeroCoords++
        }
        assertTrue(nonZeroCoords > count / 2)

        val farBuf = FloatArray(count * 2)
        val midBuf = FloatArray(count * 2)
        val nearBuf = FloatArray(count * 2)
        val outCounts = IntArray(3)

        JarvisOrbMath.projectParticles(
            unitPoints = sphere,
            textTargets = textTargets,
            count = count,
            centerX = 200f,
            centerY = 200f,
            radiusPx = 120f,
            yawRad = 0.7f,
            pitchRad = 0.25f,
            timeSec = 2.4f,
            rms = 0.65f,
            morphToText = 0.45f,
            scatterProgress = 0.1f,
            shimmerInward = 0.2f,
            errorShakeX = 0f,
            farBuf = farBuf,
            midBuf = midBuf,
            nearBuf = nearBuf,
            outCounts = outCounts
        )

        assertEquals(count * 2, outCounts[0] + outCounts[1] + outCounts[2])
        assertTrue(outCounts[0] > 0)
        assertTrue(outCounts[1] > 0)
        assertTrue(outCounts[2] > 0)
    }

    @Test
    fun resolveOrbMotionState_mapsAllVoiceAndExecutionStatesWithPriority() {
        assertEquals(
            JarvisOrbMotionState.IDLE,
            resolveOrbMotionState(JarvisVoiceState.IDLE)
        )
        assertEquals(
            JarvisOrbMotionState.LISTENING,
            resolveOrbMotionState(JarvisVoiceState.LISTENING)
        )
        assertEquals(
            JarvisOrbMotionState.THINKING,
            resolveOrbMotionState(JarvisVoiceState.TRANSCRIBING)
        )
        assertEquals(
            JarvisOrbMotionState.THINKING,
            resolveOrbMotionState(JarvisVoiceState.THINKING)
        )
        assertEquals(
            JarvisOrbMotionState.SPEAKING,
            resolveOrbMotionState(JarvisVoiceState.SPEAKING)
        )
        assertEquals(
            JarvisOrbMotionState.ACTING,
            resolveOrbMotionState(
                voiceState = JarvisVoiceState.THINKING,
                activeSteps = listOf(JarvisStepChip(id = "s1", label = "Opening Files", status = "running"))
            )
        )
        assertEquals(
            JarvisOrbMotionState.ERROR,
            resolveOrbMotionState(
                voiceState = JarvisVoiceState.SPEAKING,
                activeSteps = listOf(JarvisStepChip(id = "s1", label = "Opening Files", status = "running")),
                hasError = true
            )
        )
    }

    @Test
    fun xosSfxEngine_synthesizesAll12EventsAndPersistsPreferences() {
        assertEquals(13, XosSfxEvent.entries.size)
        for (event in XosSfxEvent.entries) {
            val pcm = XosSfxEngine.synthesizeWaveform(event)
            assertTrue("Waveform for $event should be non-empty", pcm.isNotEmpty())
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("Waveform for $event should have non-zero amplitude", peak > 500)
        }

        XosSfxEngine.setEnabled(context, false)
        XosSfxEngine.setVolume(context, 0.35f)
        assertFalse(XosSfxEngine.enabledState)
        assertEquals(0.35f, XosSfxEngine.volumeState, 0.001f)

        val sp = context.getSharedPreferences("xos_sfx", Context.MODE_PRIVATE)
        assertFalse(sp.getBoolean("sfx_enabled", true))
        assertEquals(0.35f, sp.getFloat("sfx_volume", 0f), 0.001f)

        XosSfxEngine.setEnabled(context, true)
        XosSfxEngine.setVolume(context, 0.55f)
    }

    @Test
    fun dexWindowManager_uiScaleAndCompleteFullscreenPersistAndEmitSfx() {
        val sp = context.getSharedPreferences("xos_dex_test", Context.MODE_PRIVATE)
        val emitted = mutableListOf<XosSfxEvent>()
        val mgr = DeXWindowManager(sp).apply {
            onSfxEvent = { emitted.add(it) }
            setViewport(1280f, 720f)
        }

        // Default DeX UI scale is 0.78f, clamped to [0.65f, 1.0f]
        assertEquals(0.78f, mgr.dexUiScale, 0.001f)
        mgr.setUiScale(0.85f)
        assertEquals(0.85f, mgr.dexUiScale, 0.001f)
        mgr.setUiScale(0.20f)
        assertEquals(0.65f, mgr.dexUiScale, 0.001f)
        mgr.setUiScale(0.85f)

        val notes = AppEntry(pkg = "com.xos20.launcher", cls = "notes", label = "Notes", category = 0, installed = 1L)
        val files = AppEntry(pkg = "com.xos20.launcher", cls = "files", label = "Files", category = 0, installed = 2L)
        val win1 = mgr.openAppWindow(notes)
        val win2 = mgr.openAppWindow(files)
        assertTrue(emitted.contains(XosSfxEvent.DEX_WINDOW_OPEN))

        // Enter complete fullscreen on win1
        mgr.toggleCompleteFullscreen(win1.id)
        assertTrue(mgr.windows.first { it.id == win1.id }.isCompleteFullscreen)
        assertFalse(mgr.windows.first { it.id == win2.id }.isCompleteFullscreen)
        assertEquals(XosSfxEvent.DEX_FULLSCREEN, emitted.last())

        // Toggling complete fullscreen on win2 in same workspace clears win1's fullscreen flag
        mgr.toggleCompleteFullscreen(win2.id)
        assertFalse(mgr.windows.first { it.id == win1.id }.isCompleteFullscreen)
        assertTrue(mgr.windows.first { it.id == win2.id }.isCompleteFullscreen)

        // Verify persistence across cold reload of DeXWindowManager
        val reloaded = DeXWindowManager(sp)
        assertEquals(0.85f, reloaded.dexUiScale, 0.001f)
        val reloadedWin2 = reloaded.windows.firstOrNull { it.cls == "files" }
        assertNotNull(reloadedWin2)
        assertTrue(reloadedWin2!!.isCompleteFullscreen)

        // Exit complete fullscreen cleanly
        emitted.clear()
        mgr.exitCompleteFullscreen()
        assertFalse(mgr.windows.any { it.isCompleteFullscreen })
        assertEquals(XosSfxEvent.DEX_WINDOW_SNAP, emitted.last())
    }
}
