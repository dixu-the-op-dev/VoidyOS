package com.xos20.launcher

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import com.xos20.launcher.liquidglass.applyStudioGlassConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoidyOsFeaturesAndGlassTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        LiquidGlassManager.resetAll(context = context)
        VoidyFocusStore.setMode(context, VoidyFocusMode.OFF)
    }

    @Test
    fun iosOriginalPreset_hasTrue3dDepthAndDisablingDepthZerosOptics() {
        val ios = LiquidGlassPresets.iosOriginal
        assertTrue(ios.strengthDp >= 25f)
        assertTrue(ios.chroma >= 0.14f)
        assertTrue(ios.innerShadow > 0.05f)
        assertTrue(ios.shadowDp >= 10f)
        assertTrue(ios.bevelDp >= 18f)

        val flat = LiquidGlassPresets.applyVoidEasyProperties(
            base = ios,
            transparencyPct = 20,
            blurPct = 10,
            depthEnabled = false
        )
        assertEquals(0f, flat.strengthDp, 0.01f)
        assertEquals(0f, flat.chroma, 0.01f)
        assertEquals(0f, flat.innerShadow, 0.01f)
    }

    @Test
    fun applyStudioGlassConfig_syncsAllLauncherSlotsExceptDynamicBar() {
        val custom = LiquidGlassPresets.applyVoidEasyProperties(
            base = LiquidGlassPresets.iosOriginal,
            transparencyPct = 35,
            blurPct = 18,
            depthEnabled = true
        )
        applyStudioGlassConfig(
            context = context,
            config = custom,
            presetIndex = 0,
            perfProfile = 0
        )

        val expectedSlots = listOf(
            GlassSlot.Card,
            GlassSlot.Dock,
            GlassSlot.Widget,
            GlassSlot.Pill,
            GlassSlot.Panel,
            GlassSlot.Bar,
            GlassSlot.Keys,
            GlassSlot.IconPlates
        )
        expectedSlots.forEach { slot ->
            val slotCfg = LiquidGlassManager.config(slot)
            assertEquals(custom.blurDp, slotCfg.blurDp, 0.25f)
            assertEquals(custom.strengthDp, slotCfg.strengthDp, 0.25f)
            assertEquals(custom.chroma, slotCfg.chroma, 0.02f)
            assertEquals(custom.innerShadow, slotCfg.innerShadow, 0.02f)
        }

        val dynBar = LiquidGlassManager.config(GlassSlot.DynamicBar)
        assertEquals(Color.Black, dynBar.tint)
        assertEquals(0f, dynBar.blurDp, 0.01f)
    }

    @Test
    fun voidyFocusStore_cyclesAndPersistsAcrossModes() {
        assertEquals(VoidyFocusMode.OFF, VoidyFocusStore.mode.value)
        val first = VoidyFocusStore.cycleNext(context)
        assertEquals(VoidyFocusMode.PERSONAL, first)
        assertEquals(VoidyFocusMode.PERSONAL, VoidyFocusStore.mode.value)

        VoidyFocusStore.setMode(context, VoidyFocusMode.GAMING)
        assertEquals(VoidyFocusMode.GAMING, VoidyFocusStore.mode.value)
        assertFalse(VoidyFocusStore.mode.value == VoidyFocusMode.OFF)
    }

    @Test
    fun voidyOsFeatureCatalog_coversAppleIosPixelM3eAndXos16WithUniqueIds() {
        val all = VoidyOsFeatureCatalog.all
        assertTrue(all.size >= 30)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.any { it.ecosystem == VoidyEcosystem.APPLE_IOS })
        assertTrue(all.any { it.ecosystem == VoidyEcosystem.PIXEL_M3E })
        assertTrue(all.any { it.ecosystem == VoidyEcosystem.XOS_16 })
        assertTrue(all.any { it.action is VoidyFeatureAction.OpenStandBy })
        assertTrue(all.any { it.action is VoidyFeatureAction.CycleFocus })
    }
}
