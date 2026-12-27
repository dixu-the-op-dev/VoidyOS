package com.xos20.launcher

import com.xos20.launcher.perf.InteractionGate
import com.xos20.launcher.perf.LagGuard
import com.xos20.launcher.perf.LagLevel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LagGuardAndGateTest {

    @Before
    fun setUp() {
        LagGuard.resetForTest()
        InteractionGate.resetForTest()
    }

    @After
    fun tearDown() {
        LagGuard.resetForTest()
        InteractionGate.resetForTest()
    }

    @Test
    fun lagGuardStepsDownUnderSustainedJankAndRecoversAfterQuietWindow() {
        val targetNs = 16_666_667L // 60Hz
        val jankFrameNs = 35_000_000L // > 1.6 * targetNs
        val smoothFrameNs = 8_000_000L
        var now = 10_000L

        assertEquals(LagLevel.Full, LagGuard.level)

        // Drive 5 step-downs: Full -> NoCaustics -> NoLens -> Light -> Static -> Solid
        val expectedSteps = listOf(
            LagLevel.NoCaustics,
            LagLevel.NoLens,
            LagLevel.Light,
            LagLevel.Static,
            LagLevel.Solid
        )
        for (expected in expectedSteps) {
            // Advance 3s in 1-second evaluation windows with >=20 bad frames
            repeat(22) { i ->
                LagGuard.onFrame(jankFrameNs, targetNs, now + i * 20L)
            }
            now += 2600L
            LagGuard.onFrame(jankFrameNs, targetNs, now)
            assertEquals("Expected step down to $expected", expected, LagGuard.level)
        }

        // Now feed smooth frames over >= 8.5s -> recover one step
        now += 1100L
        repeat(24) { i -> LagGuard.onFrame(smoothFrameNs, targetNs, now + i * 20L) }
        now += 1100L
        LagGuard.onFrame(smoothFrameNs, targetNs, now)
        now += 8200L
        repeat(24) { i -> LagGuard.onFrame(smoothFrameNs, targetNs, now + i * 20L) }
        now += 1100L
        LagGuard.onFrame(smoothFrameNs, targetNs, now)
        assertEquals(LagLevel.Static, LagGuard.level)
    }

    @Test
    fun lagGuardRespectsPowerSaveFloor() {
        LagGuard.updateDeviceHealth(thermal = 0, powerSave = true)
        assertTrue(
            "Power save must floor quality at NoLens or lower (got ${LagGuard.level})",
            LagGuard.level.ordinal >= LagLevel.NoLens.ordinal
        )
    }

    @Test
    fun interactionGateTracksNestedTagsAndCausticsWindow() {
        assertFalse(InteractionGate.isInteracting.value)
        InteractionGate.begin("pager_swipe")
        InteractionGate.begin("app_drawer")
        assertTrue(InteractionGate.isInteracting.value)
        assertTrue(InteractionGate.isInCausticsWindow())

        InteractionGate.end("pager_swipe")
        assertTrue("Still interacting until all tags end", InteractionGate.isInteracting.value)

        InteractionGate.end("app_drawer")
        assertFalse(InteractionGate.isInteracting.value)
    }
}
