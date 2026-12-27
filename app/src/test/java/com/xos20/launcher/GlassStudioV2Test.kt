package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.GlassLookSnapshot
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.LiquidGlassCodec
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import com.xos20.launcher.liquidglass.LiquidGlassSmartHelpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlassStudioV2Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        LiquidGlassManager.resetAll(context = context)
        LiquidGlassManager.undoStack.clear()
    }

    @Test
    fun tenSlots_haveIndependentConfigs_andDynamicBarRemainsSolidBlack() {
        assertEquals(10, GlassSlot.entries.size)
        val dynDefault = LiquidGlassManager.config(GlassSlot.DynamicBar)
        assertEquals(Color.Black, dynDefault.tint)
        assertEquals(0f, dynDefault.blurDp, 0.01f)
        assertTrue(dynDefault.dark)

        val jarvisDefault = LiquidGlassManager.config(GlassSlot.Jarvis)
        assertTrue(jarvisDefault.dark)
        assertEquals(Color(0xFF141418).copy(alpha = 0.44f), jarvisDefault.tint)
        assertEquals(Color.White, jarvisDefault.borderTint)

        val customDock = LiquidGlassPresets.iosOriginal.copy(blurDp = 21f, chroma = 0.29f)
        val draft = GlassSlot.entries.associateWith { slot ->
            if (slot == GlassSlot.Dock) customDock else LiquidGlassManager.config(slot)
        }
        val affected = LiquidGlassManager.applyStudioChanges(
            context = context,
            draftSlots = draft,
            selectedSlot = GlassSlot.Dock,
            applyToAll = false,
            presetIndex = LiquidGlassPresets.DEFAULT_PRESET_INDEX,
            perfProfile = 3
        )
        assertTrue(affected > 0)
        assertEquals(21f, LiquidGlassManager.config(GlassSlot.Dock).blurDp, 0.01f)
        assertEquals(0f, LiquidGlassManager.config(GlassSlot.DynamicBar).blurDp, 0.01f)
        assertEquals(Color.Black, LiquidGlassManager.config(GlassSlot.DynamicBar).tint)
    }

    @Test
    fun widgetDefaults_areSolidExceptAiSmartStackAndBattery() {
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("ai"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("custom_1"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("smart_stack"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("custom_6"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("battery"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("sys_0"))

        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("weather_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("cal_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("clock_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("music_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("note_0"))
    }

    @Test
    fun studioUndoStack_capsAt10StepsAndRestoresPreviousConfig() {
        for (i in 1..12) {
            val modified = LiquidGlassPresets.iosOriginal.copy(blurDp = i.toFloat())
            val draft = GlassSlot.entries.associateWith { slot ->
                if (slot == GlassSlot.Card) modified else LiquidGlassManager.config(slot)
            }
            LiquidGlassManager.applyStudioChanges(
                context = context,
                draftSlots = draft,
                selectedSlot = GlassSlot.Card,
                applyToAll = false,
                presetIndex = LiquidGlassPresets.DEFAULT_PRESET_INDEX,
                perfProfile = 3
            )
        }
        assertEquals(10, LiquidGlassManager.undoStack.size)
        assertTrue(LiquidGlassManager.canUndo)
        assertEquals(12f, LiquidGlassManager.config(GlassSlot.Card).blurDp, 0.01f)

        assertTrue(LiquidGlassManager.undo(context))
        assertEquals(11f, LiquidGlassManager.config(GlassSlot.Card).blurDp, 0.01f)
    }

    @Test
    fun jsonAndShareCode_roundTripPreservesAllSlotsAndFlags() {
        val slots = GlassSlot.entries.associateWith { slot ->
            when (slot) {
                GlassSlot.Pill -> LiquidGlassPresets.frostedGlass.copy(blurDp = 24f, cornerRadiusDp = 30f)
                else -> slot.defaultConfig(LiquidGlassPresets.iosOriginal)
            }
        }
        val json = LiquidGlassCodec.exportLookJson(
            slots = slots,
            presetIndex = 5,
            perfProfile = 2,
            thinWhiteRim = false,
            reduceTransparency = true,
            increaseContrast = true
        )
        val fromJson = LiquidGlassCodec.parseLookJson(json)
        assertNotNull(fromJson)
        assertEquals(24f, fromJson!!.slots[GlassSlot.Pill]!!.blurDp, 0.01f)
        assertEquals(30f, fromJson.slots[GlassSlot.Pill]!!.cornerRadiusDp, 0.01f)
        assertFalse(fromJson.thinWhiteRim)
        assertTrue(fromJson.reduceTransparency)
        assertTrue(fromJson.increaseContrast)

        val snapshot = GlassLookSnapshot(
            slots = slots,
            activeConfig = slots[GlassSlot.Card]!!,
            presetIndex = 5,
            perfProfile = 2,
            thinWhiteRim = false,
            reduceTransparency = true,
            increaseContrast = true
        )
        val shareCode = LiquidGlassCodec.exportLookCode(snapshot)
        assertTrue(shareCode.startsWith("XOSLG2:"))

        val fromCode = LiquidGlassCodec.parseLookCode(shareCode)
        assertNotNull(fromCode)
        assertEquals(24f, fromCode!!.slots[GlassSlot.Pill]!!.blurDp, 0.01f)
        assertTrue(fromCode.reduceTransparency)
        assertTrue(fromCode.increaseContrast)
    }

    @Test
    fun contrastCheckAndAutoFix_enforcesWcagAaContrast() {
        val lowContrastConfig = LiquidGlassPresets.iosOriginal.copy(
            tint = Color.Gray.copy(alpha = 0.05f),
            opacity = 0.35f,
            dark = false
        )
        val fixed = LiquidGlassSmartHelpers.autoFixForContrast(lowContrastConfig, backdropLuminance = 0.45f)
        val report = LiquidGlassSmartHelpers.evaluateContrast(GlassSlot.Card, fixed, backdropLuminance = 0.45f)
        assertTrue(report.contrastRatio >= 4.5f)
        assertTrue(report.passesAa)
    }

    @Test
    fun appearanceScheduleAndSmartHelpers_behaveDeterministically() {
        LiquidGlassManager.setAppearanceMode(
            context = context,
            mode = 0,
            scheduleEnabled = true,
            dayHour = 7,
            nightHour = 19,
            applySavedBucketLook = false
        )
        assertFalse(LiquidGlassManager.resolveEffectiveDarkMode(isSystemDark = true, hourOfDay = 12))
        assertTrue(LiquidGlassManager.resolveEffectiveDarkMode(isSystemDark = false, hourOfDay = 22))

        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(20, 90, 180))
        }
        val matched = LiquidGlassSmartHelpers.deriveFromWallpaper(bmp, LiquidGlassPresets.iosOriginal)
        assertTrue(matched.adaptive)
        assertTrue(matched.dark)

        val promptCfg = LiquidGlassSmartHelpers.parsePromptToConfig(
            "Frosted dark cyan minimal pill",
            LiquidGlassPresets.iosOriginal
        )
        assertTrue(promptCfg.dark)
        assertEquals(34f, promptCfg.cornerRadiusDp, 0.01f)
    }

    @Test
    fun exactDefaultLiquidGlassValues_andVoidEasyRoundTrip() {
        val def = LiquidGlassPresets.iosOriginal
        assertEquals(0.0f, def.blurDp, 0.001f)
        assertEquals(48.0f, def.strengthDp, 0.001f)
        assertEquals(8.5f, def.bevelDp, 0.001f)
        assertEquals(0.40f, def.chroma, 0.001f)
        assertEquals(2.20f, def.saturation, 0.001f)
        assertEquals(1.60f, def.contrast, 0.001f)
        assertEquals(1.09f, def.brightness, 0.001f)
        assertEquals(1.85f, def.intensity, 0.001f)
        assertEquals(0.11f, def.tint.alpha, 0.001f)
        assertEquals(1.0f, def.specAlpha, 0.001f)
        assertEquals(1.0f, def.opacity, 0.001f)
        assertEquals(1.0f, def.thicknessDp, 0.001f)
        assertEquals(Color.White, def.borderTint)
        assertTrue(def.adaptive)

        val easy = LiquidGlassPresets.extractVoidEasyProperties(def)
        assertEquals(20, easy.transparencyPct)
        assertEquals(0, easy.blurPct)
        assertTrue(easy.depthEnabled)

        val updated = LiquidGlassPresets.applyVoidEasyProperties(
            base = def,
            transparencyPct = 40,
            blurPct = 25,
            depthEnabled = false
        )
        val reExtracted = LiquidGlassPresets.extractVoidEasyProperties(updated)
        assertEquals(40, reExtracted.transparencyPct)
        assertEquals(25, reExtracted.blurPct)
        assertFalse(reExtracted.depthEnabled)
        assertEquals(0f, updated.strengthDp, 0.01f)
    }

    @Test
    fun depthSafetyAndWidgetyAiOfflineFallback_workDeterministically() {
        val bmp = Bitmap.createBitmap(2000, 1200, Bitmap.Config.ARGB_8888)
        val downscaled = XosDepthPipeline.safeSoftwareBitmap(bmp, maxLongEdge = 960)
        assertNotNull(downscaled)
        assertTrue(maxOf(downscaled!!.width, downscaled.height) <= 960)
        bmp.recycle()
        assertEquals(null, XosDepthPipeline.safeSoftwareBitmap(bmp, 960))
        assertTrue(XosDepthPipeline.computeWallpaperFingerprint(bmp, "home").endsWith("_empty"))

        val specA = WidgetyAiGenerator.generateOfflineSpec(
            prompt = "weather battery pulse focus",
            referenceBitmap = null,
            imageLabel = "",
            style = WidgetyAiStyle.GRADIENT_RIM,
            sizeW = 4,
            sizeH = 2
        )
        val specB = specA.copy(id = "custom_b", title = "Evening Calm", style = WidgetyAiStyle.MINIMAL)
        WidgetyAiStore.save(context, specA)
        WidgetyAiStore.save(context, specB)
        assertEquals(specA.title, WidgetyAiStore.get(context, specA.id)?.title)
        assertEquals("Evening Calm", WidgetyAiStore.get(context, specB.id)?.title)
        assertTrue(WidgetyAiStore.isWidgetyType(specA.typeId))
        assertTrue(WidgetyAiModule.WEATHER in specA.modules)
        assertTrue(WidgetyAiModule.BATTERY in specA.modules)
    }

    @Test
    fun voidControlCenterTiles_andHomeWallEffectPrefsWorkCorrectly() {
        assertEquals(12, VOID_CC_TILE_IDS.size)
        assertEquals(
            listOf("calc", "torch", "cast", "watch", "rec", "theme", "darkmode", "voice", "music", "hearing", "remote", "camera"),
            VOID_CC_TILE_IDS
        )
        val allIds = ALL_CC_TILES.map { it.id }.toSet()
        assertTrue(VOID_CC_TILE_IDS.all { it in allIds })

        val sp = context.getSharedPreferences("test_void_home_effects", Context.MODE_PRIVATE).apply { edit().clear().apply() }
        val cfg = Cfg(sp)
        assertFalse(cfg.homeWallBlur.v)
        assertFalse(cfg.homeWallRain.v)
        cfg.homeWallBlur.set(true)
        cfg.homeWallRain.set(true)
        assertTrue(Cfg(sp).homeWallBlur.v)
        assertTrue(Cfg(sp).homeWallRain.v)
    }
}
