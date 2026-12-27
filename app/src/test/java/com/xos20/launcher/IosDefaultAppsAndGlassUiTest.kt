package com.xos20.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.iosapps.FitnessRingMath
import com.xos20.launcher.iosapps.MeasureMath
import com.xos20.launcher.iosapps.TorchSvgGeometry
import com.xos20.launcher.iosapps.TotpGenerator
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
class IosDefaultAppsAndGlassUiTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun liquidGlassPresets_containsExactlyIosAndPixel_andAtAGlanceFollowsPixel() {
        assertEquals(2, LiquidGlassPresets.all.size)
        assertEquals("iOS", LiquidGlassPresets.all[0].first)
        assertEquals("Pixel", LiquidGlassPresets.all[1].first)

        LiquidGlassManager.init(context)
        assertFalse(LiquidGlassPresets.isPixelPresetActive())

        applyStudioGlassConfig(context, LiquidGlassPresets.pixelExpressive, presetIndex = 1, perfProfile = 3)
        assertTrue(LiquidGlassPresets.isPixelPresetActive())

        applyStudioGlassConfig(context, LiquidGlassPresets.iosOriginal, presetIndex = 0, perfProfile = 3)
        assertFalse(LiquidGlassPresets.isPixelPresetActive())
    }

    @Test
    fun torchSvgGeometry_rendersRayBeamOnlyWhenOn() {
        val off = TorchSvgGeometry.specFor(isOn = false)
        assertFalse(off.isOn)
        assertEquals(0, off.rayCount)
        assertFalse(off.showsGlowHalo)

        val on = TorchSvgGeometry.specFor(isOn = true)
        assertTrue(on.isOn)
        assertEquals(3, on.rayCount)
        assertTrue(on.raySpreadDegrees > 40f)
        assertTrue(on.showsGlowHalo)
    }

    @Test
    fun allOriginalIosDefaultApps_areRegisteredAndMappedToUniqueScreensAndDrawerBuckets() {
        val requiredCls = listOf(
            "dialer", "messages", "safari", "camera", "gallery", "mail", "calendar",
            "reminders", "notes", "maps", "clock", "weather", "facetime", "music",
            "wallet", "health", "fitness", "appstore", "passwords", "files", "contacts",
            "calc", "recorder", "compass", "stocks", "podcasts", "books", "news",
            "tv", "homeapp", "shortcuts", "translate", "measure", "magnifier",
            "journal", "freeform", "findmy", "tips", "xarena", "settings"
        )
        val builtInCls = BUILTIN.map { it.cls }.toSet()
        requiredCls.forEach { cls ->
            assertTrue("Missing iOS built-in cls=$cls", cls in builtInCls)
        }
        assertEquals(BUILTIN.size, BUILTIN.map { builtInScreenFor(it.cls) }.toSet().size)

        val buckets = buildDrawerCategoryBuckets(BUILTIN)
        assertTrue("App Library must classify iOS default apps cleanly", buckets.size >= 6)
        assertEquals("Utilities", libCat(BUILTIN.first { it.cls == "measure" }))
        assertEquals("Social", libCat(BUILTIN.first { it.cls == "messages" }))
        assertEquals("Health & Fitness", libCat(BUILTIN.first { it.cls == "fitness" }))
        assertEquals("Productivity & Finance", libCat(BUILTIN.first { it.cls == "passwords" }))
    }

    @Test
    fun rfc6238TotpGenerator_matchesKnownStandardVector() {
        // RFC 6238 Test Vector: ASCII "12345678901234567890" -> Base32 "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ" at T=59s -> 287082
        val otp = TotpGenerator.generateTotp("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", epochSeconds = 59L)
        assertEquals("287082", otp)
    }

    @Test
    fun fitnessRingMath_andMeasureMath_computeAccurateValues() {
        val (m, e, s) = FitnessRingMath.progressFractions(300, 600, 30, 30, 6, 12)
        assertEquals(0.5f, m, 0.001f)
        assertEquals(1.0f, e, 0.001f)
        assertEquals(0.5f, s, 0.001f)

        assertEquals(0f, MeasureMath.computeTiltDegrees(0f, 0f, 9.81f), 0.1f)
        assertEquals(45f, MeasureMath.computeTiltDegrees(9.81f, 0f, 9.81f), 0.5f)
    }
}
