package com.xos20.launcher

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.sidekick.Mesh3d
import com.xos20.launcher.sidekick.MoraSkin
import com.xos20.launcher.sidekick.SidekickAnimCatalog
import com.xos20.launcher.sidekick.SidekickAnimCategory
import com.xos20.launcher.sidekick.SidekickMeshLibrary
import com.xos20.launcher.sidekick.SidekickPhysicsSolver
import com.xos20.launcher.sidekick.computeClampedPopupPosition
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoidyRegressionAndUpgradeTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        XosProcessState.resetForTest()
        PhotosWidgetConfigStore.resetForTest(context)
    }

    @Test
    fun processState_locksOnlyOnPowerOffAndBoot_neverOnScreenOnOrBack() {
        assertTrue(XosProcessState.shouldLockOnBroadcast(Intent.ACTION_SCREEN_OFF))
        assertTrue(XosProcessState.shouldLockOnBroadcast(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(XosProcessState.shouldLockOnBroadcast(Intent.ACTION_LOCKED_BOOT_COMPLETED))

        assertFalse(XosProcessState.shouldLockOnBroadcast(Intent.ACTION_SCREEN_ON))
        assertFalse(XosProcessState.shouldLockOnBroadcast(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertFalse(XosProcessState.shouldLockOnBroadcast(Intent.ACTION_USER_PRESENT))
        assertFalse(XosProcessState.shouldLockOnBroadcast(null))
        assertFalse(XosProcessState.shouldLockOnBroadcast(""))
    }

    @Test
    fun shakeGestureMath_requiresDoubleShakeWithinWindow_andRespectsCooldown() {
        val math = ShakeGestureMath(minDoubleShakeIntervalMs = 140L, maxDoubleShakeIntervalMs = 1100L, cooldownMs = 750L)

        // Single shake must NOT trigger
        assertFalse(math.feedImpulse(true, 1000L))
        // Bounce too fast (< 140ms) must NOT trigger
        assertFalse(math.feedImpulse(true, 1080L))
        // Valid second shake within 140..1100ms MUST trigger
        assertTrue(math.feedImpulse(true, 1300L))
        // Spam inside cooldown window must NOT trigger
        assertFalse(math.feedImpulse(true, 1500L))
        assertFalse(math.feedImpulse(true, 1900L))
        // After cooldown, a fresh double shake triggers again
        assertFalse(math.feedImpulse(true, 2200L))
        assertTrue(math.feedImpulse(true, 2500L))
        // Reset clears pending first shake
        assertFalse(math.feedImpulse(true, 4000L))
        math.reset()
        assertFalse(math.feedImpulse(true, 4300L))
    }

    @Test
    fun sidekickAnimCatalog_hasAtLeast100UniqueAnimationsAcrossAllCategories() {
        val all = SidekickAnimCatalog.all
        assertTrue("Expected >= 100 animations, got ${all.size}", all.size >= 100)
        assertEquals("Animation IDs must be unique", all.size, all.map { it.id }.toSet().size)

        SidekickAnimCategory.entries.forEach { cat ->
            val count = SidekickAnimCatalog.byCategory(cat).size
            assertTrue("Category $cat must be non-empty", count >= 8)
        }

        val sample = SidekickAnimCatalog.byId("cute_wave_hi")
        assertNotNull(sample)
        assertEquals("cute_wave_hi", sample.id)
        assertTrue(SidekickAnimCatalog.search("dance").isNotEmpty())
        assertTrue(SidekickAnimCatalog.search("wave", SidekickAnimCategory.CUTE).isNotEmpty())
    }

    @Test
    fun sidekickPhysicsSolver_isBoundedFiniteAndReactsToImpulse() {
        val solver = SidekickPhysicsSolver()
        solver.applyTouchImpulse(1.4f)
        var maxHairZ = 0f
        var maxChestY = 0f
        var maxBustZ = 0f
        var maxBustPitch = 0f
        var maxHipFollow = 0f
        repeat(40) { i ->
            val snap = solver.step(
                dtSec = 0.016f,
                bobY = if (i % 6 < 3) 0.05f else -0.02f,
                yawDeg = i * 4f,
                hipSwayDeg = if (i % 4 < 2) 5f else -5f,
                jiggleGain = 1.2f,
                baseSkirtFlare = 1.15f,
                armSweepVel = if (i % 5 < 2) 1.8f else -1.8f
            )
            assertTrue(snap.hairLeftX.isFinite() && abs(snap.hairLeftX) <= 30.01f)
            assertTrue(snap.hairLeftZ.isFinite() && abs(snap.hairLeftZ) <= 30.01f)
            assertTrue(snap.hairRightX.isFinite() && abs(snap.hairRightX) <= 30.01f)
            assertTrue(snap.hairRightZ.isFinite() && abs(snap.hairRightZ) <= 30.01f)
            assertTrue(snap.skirtSwayZ.isFinite() && abs(snap.skirtSwayZ) <= 20.01f)
            assertTrue(snap.skirtFlareBoost.isFinite())
            assertTrue(snap.chestBounceY.isFinite() && abs(snap.chestBounceY) <= 0.0561f)
            assertTrue(snap.bustZ.isFinite() && abs(snap.bustZ) <= 0.0361f)
            assertTrue(snap.bustPitchDeg.isFinite() && abs(snap.bustPitchDeg) <= 14.01f)
            assertTrue(snap.bustSpreadX.isFinite() && abs(snap.bustSpreadX) <= 0.0221f)
            assertTrue(snap.hipSwayFollowZ.isFinite() && abs(snap.hipSwayFollowZ) <= 8.01f)
            assertTrue(snap.hornFlutter.isFinite() && abs(snap.hornFlutter) <= 14.01f)
            maxHairZ = maxOf(maxHairZ, abs(snap.hairRightZ))
            maxChestY = maxOf(maxChestY, abs(snap.chestBounceY))
            maxBustZ = maxOf(maxBustZ, abs(snap.bustZ))
            maxBustPitch = maxOf(maxBustPitch, abs(snap.bustPitchDeg))
            maxHipFollow = maxOf(maxHipFollow, abs(snap.hipSwayFollowZ))
        }
        assertTrue("Hair should react to touch/motion impulse", maxHairZ > 1f)
        assertTrue("Bust Y should bounce on impulse", maxChestY > 0.002f)
        assertTrue("Bust Z should react to impulse/arm sweep", maxBustZ > 0.001f)
        assertTrue("Bust pitch should react to impulse/arm sweep", maxBustPitch > 0.5f)
        assertTrue("Hip follow-through should react to sway", maxHipFollow > 0.1f)
    }

    private fun assertSkinMeshValid(label: String, mesh: Mesh3d) {
        assertTrue("$label vertexCount must be > 0", mesh.vertexCount > 0)
        assertTrue("$label vertexCount (${mesh.vertexCount}) exceeds 32767", mesh.vertexCount <= 32767)
        assertTrue("$label indices must be multiple of 3", mesh.indices.size % 3 == 0)
    }

    @Test
    fun moraSkins_classicPinkAndSilverWuthering_bothBuildValidHighPolyMeshes() {
        MoraSkin.entries.forEach { skin ->
            val m = SidekickMeshLibrary.moraFor(skin)
            assertSkinMeshValid("${skin.id}.head", m.head)
            assertSkinMeshValid("${skin.id}.torso", m.torso)
            assertSkinMeshValid("${skin.id}.bust", m.bust)
            assertSkinMeshValid("${skin.id}.skirt", m.skirt)
            assertSkinMeshValid("${skin.id}.eyesOpen", m.eyesOpen)
            assertSkinMeshValid("${skin.id}.thighL", m.thighL)
            assertSkinMeshValid("${skin.id}.thighR", m.thighR)
            assertSkinMeshValid("${skin.id}.calfBootL", m.calfBootL)
            assertSkinMeshValid("${skin.id}.calfBootR", m.calfBootR)
            assertTrue(
                "${skin.id} should be high-poly (> 10000 tris), got ${m.totalTriangles}",
                m.totalTriangles > 10_000
            )
        }
    }

    @Test
    fun computeClampedPopupPosition_keepsOverlayInsideAllScreenEdges() {
        val cw = 1080f
        val ch = 2400f
        val pw = 680f
        val ph = 260f
        val margin = 24f
        val gap = 16f
        val topSafe = 110f

        // Left edge anchor
        val left = computeClampedPopupPosition(0f, 900f, 160f, 220f, pw, ph, cw, ch, margin, gap, topSafe)
        assertTrue(left.xPx >= margin.toInt())
        assertTrue(left.xPx + pw <= cw - margin + 1f)
        assertFalse(left.placedBelow)

        // Right edge anchor
        val right = computeClampedPopupPosition(920f, 900f, 160f, 220f, pw, ph, cw, ch, margin, gap, topSafe)
        assertTrue(right.xPx >= margin.toInt())
        assertTrue(right.xPx + pw <= cw - margin + 1f)
        assertFalse(right.placedBelow)

        // Top edge anchor must flip BELOW Mora
        val top = computeClampedPopupPosition(400f, 60f, 160f, 220f, pw, ph, cw, ch, margin, gap, topSafe)
        assertTrue(top.placedBelow)
        assertTrue(top.yPx >= topSafe.toInt())
        assertTrue(top.yPx + ph <= ch - margin + 1f)

        // Bottom edge anchor stays strictly inside bottom margin
        val bottom = computeClampedPopupPosition(400f, 2150f, 160f, 220f, pw, ph, cw, ch, margin, gap, topSafe)
        assertTrue(bottom.yPx >= topSafe.toInt())
        assertTrue(bottom.yPx + ph <= ch - margin + 1f)
    }

    @Test
    fun voidyUiSfx_synthesizesNonEmptyPcmForAllEffects() {
        VoidySfx.entries.forEach { sfx ->
            val pcm = VoidyUiSfx.synthesize(sfx)
            assertTrue("$sfx PCM must be non-empty", pcm.size > 100)
            assertTrue("$sfx PCM must contain audible waveform", pcm.any { it.toInt() != 0 })
        }
    }

    @Test
    fun photosWidgetConfigStore_persistsIntervalSecondsAndAdvancesOnlyBootOptedInWidgets() {
        PhotosWidgetConfigStore.save(
            context,
            PhotoWidgetConfig(
                instanceId = "photo_a",
                uris = listOf("content://img/1", "content://img/2", "content://img/3"),
                intervalSeconds = 15,
                changeOnBoot = true,
                currentIndex = 0,
                cropToFill = false
            )
        )
        PhotosWidgetConfigStore.save(
            context,
            PhotoWidgetConfig(
                instanceId = "photo_b",
                uris = listOf("content://img/10", "content://img/20"),
                intervalSeconds = 0,
                changeOnBoot = false,
                currentIndex = 0,
                cropToFill = true
            )
        )

        val loadedA = PhotosWidgetConfigStore.get(context, "photo_a")
        assertEquals(15, loadedA.intervalSeconds)
        assertTrue(loadedA.changeOnBoot)
        assertFalse(loadedA.cropToFill)
        assertEquals(3, loadedA.uris.size)

        val advancedCount = PhotosWidgetConfigStore.advanceAllForBoot(context)
        assertEquals(1, advancedCount)
        assertEquals(1, PhotosWidgetConfigStore.get(context, "photo_a").currentIndex)
        assertEquals(0, PhotosWidgetConfigStore.get(context, "photo_b").currentIndex)
    }

    @Test
    fun coreWidgetCatalog_containsExpandedVoidyUiElements() {
        val ids = XosCore28Catalog.entries.map { it.id }.toSet()
        assertTrue(ids.size >= 38)
        assertTrue(ids.contains("voidy_pulse"))
        assertTrue(ids.contains("solid_clock"))
        assertTrue(ids.contains("sys_3"))
        assertTrue(ids.contains("sys_4"))
        assertTrue(ids.contains("sys_5"))
        assertTrue(ids.contains("game_0"))
    }
}
