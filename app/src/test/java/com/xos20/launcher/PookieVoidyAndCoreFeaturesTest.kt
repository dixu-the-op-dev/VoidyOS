package com.xos20.launcher

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.VoidyGlassConfig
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
class PookieVoidyAndCoreFeaturesTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("xos20_cfg", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_theme_tokens", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_automation_studio", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE).edit().clear().commit()
        WallpaperStore.homeFile(context).delete()
        WallpaperStore.lockFile(context).delete()
        LiquidGlassManager.resetAll(context = context)
    }

    @Test
    fun freshLaunch_activatesVoidUiBalancedDefault_andMigratesLegacyBetaWithoutWipingLayout() {
        val sp = context.getSharedPreferences("xos20_cfg", Context.MODE_PRIVATE)
        val glassSp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        val cfg = Cfg(sp)

        ensureVoidUiDefaultsAndMigrate(context, cfg)

        assertTrue(sp.getBoolean("voidui_neutral_v1_migrated", false))
        assertTrue(sp.getBoolean("voidui_default_nontinted_icons_v1", false))
        assertEquals(0, cfg.iconStyle.v)
        assertEquals(VoidOsStyle.BALANCED, VoidOsStyleStore.current)
        assertEquals(VoidOsStyle.BALANCED.paletteArgb[0], XosThemeStore.state.value.wallpaperAccentArgb)

        // Simulate a legacy user with beta Pookie prefs + saved wallVer/icon layout
        sp.edit().clear()
            .putInt("wallVer", 7)
            .putInt("iconStyle", 1)
            .putBoolean("pookie_first_launch_done", true)
            .putBoolean("pookieIconCharms", true)
            .commit()
        glassSp.edit().putBoolean("pookie_contour_glow", true).commit()
        val legacyCfg = Cfg(sp)

        ensureVoidUiDefaultsAndMigrate(context, legacyCfg)

        assertTrue(sp.getBoolean("voidui_neutral_v1_migrated", false))
        assertTrue(sp.getBoolean("voidui_default_nontinted_icons_v1", false))
        assertEquals(0, legacyCfg.iconStyle.v)
        assertEquals(7, sp.getInt("wallVer", -1))
        assertFalse(sp.contains("pookie_first_launch_done"))
        assertFalse(sp.contains("pookieIconCharms"))
        assertFalse(glassSp.contains("pookie_contour_glow"))
        assertEquals(VoidOsStyle.BALANCED, VoidOsStyleStore.current)
    }

    @Test
    fun voidOsStyles_applyDistinctAccentsAndOptics_andKeepDynamicBarObsidianBlack() {
        VoidOsStyle.entries.forEach { style ->
            VoidOsStyleStore.apply(context, style)
            assertEquals(style, VoidOsStyleStore.current)
            assertEquals(style.paletteArgb[0], XosThemeStore.state.value.wallpaperAccentArgb)
            assertEquals(style.blurDp, LiquidGlassManager.config(GlassSlot.Dock).blurDp, 0.05f)
            assertEquals(0f, LiquidGlassManager.config(GlassSlot.DynamicBar).blurDp, 0.01f)
            assertEquals(Color.Black, LiquidGlassManager.config(GlassSlot.DynamicBar).tint)
        }
        VoidOsStyleStore.apply(context, VoidOsStyle.BALANCED)
    }

    @Test
    fun allWidgetsDefaultToSolid_andPerWidgetLiquidGlassOptInPersists() {
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("voidy_pulse"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("sys_appwidget_42"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("ai"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("smart_stack"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("battery"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("weather_0"))
        assertNotNull(WidgetCatalog.find("voidy_pulse"))

        val wSp = context.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE)
        WidgetInstanceStore.setMaterial(wSp, "w:voidy_pulse", WidgetMaterial.LIQUID_GLASS)
        assertEquals(
            WidgetMaterial.LIQUID_GLASS,
            WidgetInstanceStore.resolveMaterial(wSp, "w:voidy_pulse", "voidy_pulse")
        )
        assertEquals(
            WidgetMaterial.SOLID,
            WidgetInstanceStore.resolveMaterial(wSp, "w:unmodified_pulse", "voidy_pulse")
        )
    }

    @Test
    fun voidyCore_applyTierAndForceFlush_updateProfileAndClearCaches() {
        val cfg = Cfg(context.getSharedPreferences("xos20_cfg", Context.MODE_PRIVATE))
        VoidyCore.applyTier(context, cfg, SmartGlassTier.LITE)
        assertEquals(SmartGlassTier.LITE.profileIndex, cfg.perfProfile.v)
        assertEquals(SmartGlassTier.LITE.profileIndex, LiquidGlassManager.activePerfProfile)

        val report = VoidyCore.forceFlush(context, icons = null)
        assertTrue(report.iconCacheCleared)
        assertTrue(report.wallpaperBlurCleared)
        assertTrue(report.availRamMbAfter >= 0L)
    }

    @Test
    fun voidyFlows_defaultRulesEvaluateTriggersAndPersist() {
        val sp = context.getSharedPreferences("xos_automation_studio", Context.MODE_PRIVATE)
        val store = AutomationRuleStore(sp)
        val cfg = Cfg(context.getSharedPreferences("xos20_cfg", Context.MODE_PRIVATE))
        var jarvisLaunched = false

        val gameFired = store.evaluateEvent(context, AutomationTrigger.GAME_OPEN, cfg)
        assertTrue(gameFired.any { it.contains("Esports", ignoreCase = true) })

        val threeFingerFired = store.evaluateEvent(
            context,
            AutomationTrigger.THREE_FINGER_UP,
            cfg,
            onLaunchJarvis = { jarvisLaunched = true }
        )
        assertTrue(threeFingerFired.any { it.contains("Jarvis", ignoreCase = true) })
        assertTrue(jarvisLaunched)

        val chargeFullFired = store.evaluateBatteryAndTime(
            ctx = context,
            batteryPct = 100,
            isCharging = true,
            wifiConnected = false,
            cfg = cfg,
            hourOfDay = 14
        )
        assertTrue(chargeFullFired.any { it.contains("100%", ignoreCase = true) })

        val restored = AutomationRuleStore(sp)
        assertEquals(store.rules.size, restored.rules.size)
    }

    @Test
    fun appWidgetHost_typeEncodingAndHomeRemovalWorkSafely() {
        val encoded = XosAppWidgetHost.formatType(99)
        assertEquals("sys_appwidget_99", encoded)
        assertTrue(XosAppWidgetHost.isHostedType(encoded))
        assertEquals(99, XosAppWidgetHost.parseWidgetId(encoded))
        assertFalse(XosAppWidgetHost.isHostedType("clock_0"))
        assertNull(XosAppWidgetHost.parseWidgetId("sys_appwidget_-1"))

        val homeSp = context.getSharedPreferences("xos20_home", Context.MODE_PRIVATE)
        val home = HomeState(homeSp)
        val item = HomeItem("w:aw_99", IT.WIDGET, page = 0, col = 0, row = 0, w = 2, h = 2, data = encoded)
        home.items.add(item)
        home.removeFromHome(item.id)
        assertTrue(home.items.none { it.id == "w:aw_99" })
    }

    @Test
    fun voidUiControlPanel_hasFourButtonsPerRowAndSuperLiquidGlassOptics() {
        assertEquals(12, VOIDUI_CC_TILE_IDS.size)
        assertTrue(VOIDUI_CC_TILE_IDS.chunked(4).all { it.size == 4 })
        val allIds = ALL_CC_TILES.map { it.id }.toSet()
        assertTrue(VOIDUI_CC_TILE_IDS.all { it in allIds })

        VoidyGlassConfig.applyFlagshipClear(context)
        val dockCfg = LiquidGlassManager.config(GlassSlot.Dock)
        assertEquals(0.0f, dockCfg.blurDp, 0.01f)
        assertEquals(48.0f, dockCfg.strengthDp, 0.01f)
        assertEquals(8.5f, dockCfg.bevelDp, 0.01f)
        assertEquals(0.40f, dockCfg.chroma, 0.01f)
        assertEquals(48.0f, com.xos20.launcher.liquidglass.LiquidGlassPresets.voiduiClear.strengthDp, 0.01f)
        assertEquals(0.40f, com.xos20.launcher.liquidglass.LiquidGlassPresets.voiduiClear.chroma, 0.01f)
        assertTrue(com.xos20.launcher.liquidglass.LiquidGlassPresets.voiduiFrosted.strengthDp >= 28f)
        assertTrue(com.xos20.launcher.liquidglass.LiquidGlassPresets.voiduiFrosted.chroma >= 0.16f)
    }
}
