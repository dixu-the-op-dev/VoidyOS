package com.xos20.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SidekickAndRedmagicArenaTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("xos_sidekick_ai", Context.MODE_PRIVATE).edit().clear().commit()
        SidekickAiStore.ensureLoaded(context)
        SidekickAiStore.selectAvatar(context, SidekickAvatar.ANIME_3D_GIRL)
        SidekickAiStore.setFloatingEnabled(context, false)
        SidekickAiStore.setShowInArena(context, true)
    }

    @Test
    fun sidekickCatalogContainsAnime3dAndRobloxFrontBack() {
        val ids = SidekickAvatar.entries.map { it.id }
        assertEquals(listOf("anime_3d_girl", "roblox_avatar", "cyber_orb"), ids)

        assertNotNull(SidekickAvatar.ANIME_3D_GIRL.frontDrawableRes)
        assertNull(SidekickAvatar.ANIME_3D_GIRL.backDrawableRes)
        assertFalse(SidekickAvatar.ANIME_3D_GIRL.hasBackView)

        assertNotNull(SidekickAvatar.ROBLOX_AVATAR.frontDrawableRes)
        assertNotNull(SidekickAvatar.ROBLOX_AVATAR.backDrawableRes)
        assertTrue(SidekickAvatar.ROBLOX_AVATAR.hasBackView)

        assertEquals(SidekickAvatar.ROBLOX_AVATAR, SidekickAvatar.fromId("roblox_avatar"))
        assertEquals(SidekickAvatar.ANIME_3D_GIRL, SidekickAvatar.fromId("unknown_id"))
    }

    @Test
    fun sidekickStorePersistsSelectionAndFlipsRobloxOnly() {
        SidekickAiStore.selectAvatar(context, SidekickAvatar.ANIME_3D_GIRL)
        SidekickAiStore.toggleFlip()
        assertFalse(SidekickAiStore.flippedToBack)

        SidekickAiStore.selectAvatar(context, SidekickAvatar.ROBLOX_AVATAR)
        assertFalse(SidekickAiStore.flippedToBack)
        SidekickAiStore.toggleFlip()
        assertTrue(SidekickAiStore.flippedToBack)
        SidekickAiStore.toggleFlip()
        assertFalse(SidekickAiStore.flippedToBack)

        val stored = context.getSharedPreferences("xos_sidekick_ai", Context.MODE_PRIVATE)
            .getString("selected_avatar", null)
        assertEquals("roblox_avatar", stored)
    }

    @Test
    fun sidekickMoodLinesAndXBoostModesMatchRedmagicSpec() {
        SidekickMood.entries.forEach { mood ->
            assertTrue("Mood ${mood.name} should have voice lines", mood.lines.isNotEmpty())
        }
        SidekickAiStore.triggerMood(SidekickMood.BOOST)
        assertEquals(SidekickMood.BOOST, SidekickAiStore.currentMood)
        assertNotNull(SidekickAiStore.speechLine)

        assertEquals("Eco", XBoostMode.LOW_POWER.label)
        assertEquals("Balance", XBoostMode.BALANCE.label)
        assertEquals("Rise", XBoostMode.BOOST.label)
    }

    @Test
    fun moraDefaultsAndRobloxThreeAngleSpinWork() {
        assertEquals("Mora", SidekickAvatar.ANIME_3D_GIRL.displayName)
        assertNotNull(SidekickAvatar.ANIME_3D_GIRL.fullBodyDrawableRes)
        assertNotNull(SidekickAvatar.ANIME_3D_GIRL.happyDrawableRes)
        assertNotNull(SidekickAvatar.ANIME_3D_GIRL.portraitDrawableRes)

        assertTrue(SidekickAvatar.ROBLOX_AVATAR.hasMultiAngle)
        SidekickAiStore.selectAvatar(context, SidekickAvatar.ROBLOX_AVATAR)
        assertEquals(0, SidekickAiStore.robloxSpinIndex)
        SidekickAiStore.cycleRobloxSpin()
        assertEquals(1, SidekickAiStore.robloxSpinIndex)
        SidekickAiStore.cycleRobloxSpin()
        assertEquals(2, SidekickAiStore.robloxSpinIndex)
        assertTrue(SidekickAiStore.flippedToBack)
        SidekickAiStore.cycleRobloxSpin()
        assertEquals(0, SidekickAiStore.robloxSpinIndex)
        assertFalse(SidekickAiStore.flippedToBack)
    }

    @Test
    fun triggerModesPersistAndWakeMatcherDetectsMoraAndJarvis() {
        SidekickAiStore.setTriggerMode(context, SidekickTriggerMode.ALWAYS)
        assertTrue(SidekickAiStore.isCompanionVisible)

        SidekickAiStore.setTriggerMode(context, SidekickTriggerMode.HOLD_SEARCH)
        assertFalse(SidekickAiStore.isCompanionVisible)
        SidekickAiStore.summonFromHoldSearch()
        assertTrue(SidekickAiStore.isCompanionVisible)
        SidekickAiStore.dismissSummoned()
        assertFalse(SidekickAiStore.isCompanionVisible)

        SidekickAiStore.setTriggerMode(context, SidekickTriggerMode.WAKE_WORD)
        assertEquals(
            "wake_word",
            context.getSharedPreferences("xos_sidekick_ai", Context.MODE_PRIVATE)
                .getString("trigger_mode", null)
        )
        SidekickAiStore.summonFromWakeWord("Hey Mora open camera")
        assertTrue(SidekickAiStore.isCompanionVisible)

        assertTrue(com.xos20.launcher.jarvis.JarvisWakeMatcher.matches("Hey Mora"))
        assertTrue(com.xos20.launcher.jarvis.JarvisWakeMatcher.matches("mora open spotify"))
        assertTrue(com.xos20.launcher.jarvis.JarvisWakeMatcher.isMoraWake("Hi Mora"))
        assertFalse(com.xos20.launcher.jarvis.JarvisWakeMatcher.isMoraWake("Hey Jarvis"))
        assertEquals(
            "open camera",
            com.xos20.launcher.jarvis.JarvisWakeMatcher.extractCommandAfterWakeWord("Hey Mora, open camera")
        )
        assertTrue(com.xos20.launcher.jarvis.JarvisWakeMatcher.matches("Hey Jarvis"))
        assertFalse(com.xos20.launcher.jarvis.JarvisWakeMatcher.matches("hello world"))
    }

    @Test
    fun mora3dMultiPoseAssetsAndChibiChargingStateWork() {
        val mora = SidekickAvatar.ANIME_3D_GIRL
        assertTrue(mora.has3dPoses)
        assertNotNull(mora.fullBodyDrawableRes)
        assertNotNull(mora.walkDrawableRes)
        assertNotNull(mora.sitDrawableRes)
        assertNotNull(mora.chibiChargeFrameA)
        assertNotNull(mora.chibiChargeFrameB)

        SidekickAiStore.selectAvatar(context, mora)
        SidekickAiStore.setPose(context, SidekickPose.SIT_DOCK)
        assertEquals(SidekickPose.SIT_DOCK, SidekickAiStore.selectedPose)
        assertEquals(
            "sit_dock",
            context.getSharedPreferences("xos_sidekick_ai", Context.MODE_PRIVATE)
                .getString("forced_pose", null)
        )

        SidekickAiStore.cyclePose(context)
        assertEquals(SidekickPose.CHARGE_CHIBI, SidekickAiStore.selectedPose)
        assertEquals(SidekickMood.CHARGING, SidekickAiStore.currentMood)
        SidekickAiStore.setPose(context, SidekickPose.AUTO)
        assertEquals(SidekickPose.AUTO, SidekickAiStore.selectedPose)
    }
}
