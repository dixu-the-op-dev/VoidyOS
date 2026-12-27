package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.ImageToLiquidGlassEngine
import com.xos20.launcher.liquidglass.LiquidGlassCodec
import com.xos20.launcher.liquidglass.LiquidGlassConfig
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPresets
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
class XosUpgradeFeatureTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("xos20", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos20_home", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_automation", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_phone_recents", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_weather", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_alarms", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_world_clocks", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_voice_memos", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_notes", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_gallery", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("xos_contacts_card", Context.MODE_PRIVATE).edit().clear().apply()
        LiquidTransformEngine.reducedMotion = false
        LiquidTransformEngine.speedScale = 1.0f
        LiquidTransformEngine.clearAnchors()
    }

    @Test
    fun liquidGlassConfig_brightnessAndBorderBrightnessRoundTripViaCodec() {
        assertEquals(0, LiquidGlassPresets.DEFAULT_PRESET_INDEX)
        val cfg = LiquidGlassPresets.iosOriginal.copy(
            brightness = 1.32f,
            borderBrightness = 0.78f
        )
        val json = LiquidGlassCodec.configToJson(cfg)
        val parsed = LiquidGlassCodec.configFromJson(json, LiquidGlassPresets.iosOriginal)
        assertEquals(1.32f, parsed.brightness, 0.01f)
        assertEquals(0.78f, parsed.borderBrightness, 0.01f)

        val iosCfg = LiquidGlassPresets.iosOriginal
        assertTrue(iosCfg.blurDp <= 6f)
        assertTrue(iosCfg.chroma >= 0.12f)
        assertTrue(iosCfg.rimDp <= 1.15f)
        assertTrue(iosCfg.adaptive)
        assertFalse(iosCfg.dark)

        val lookJson = LiquidGlassCodec.exportLookJson(
            slots = mapOf(GlassSlot.Card to cfg, GlassSlot.Dock to cfg),
            presetIndex = LiquidGlassPresets.DEFAULT_PRESET_INDEX,
            perfProfile = 3,
            thinWhiteRim = true,
            reduceTransparency = false,
            increaseContrast = false
        )
        val restored = LiquidGlassCodec.parseLookJson(lookJson)
        assertNotNull(restored)
        assertEquals(1.32f, restored!!.slots[GlassSlot.Card]!!.brightness, 0.01f)
        assertEquals(0.78f, restored.slots[GlassSlot.Dock]!!.borderBrightness, 0.01f)
    }

    @Test
    fun liquidTransformEngine_computesAnchoredUnanchoredAndReducedMotionFrames() {
        val anchor = LiquidBounds(left = 40f, top = 80f, width = 120f, height = 120f)
        val startFrame = LiquidTransformEngine.computeMorphFrame(
            progress = 0f,
            source = anchor,
            viewportW = 1080f,
            viewportH = 2400f,
            kind = LiquidTransformKind.FOLDER,
            isReducedMotion = false
        )
        assertTrue(startFrame.scaleX < 0.3f)
        assertTrue(startFrame.translationX < 0f)
        assertTrue(startFrame.translationY < 0f)

        val endFrame = LiquidTransformEngine.computeMorphFrame(
            progress = 1f,
            source = anchor,
            viewportW = 1080f,
            viewportH = 2400f,
            kind = LiquidTransformKind.FOLDER,
            isReducedMotion = false
        )
        assertEquals(1f, endFrame.scaleX, 0.001f)
        assertEquals(0f, endFrame.translationX, 0.001f)
        assertEquals(1f, endFrame.alpha, 0.001f)

        val unanchored = LiquidTransformEngine.computeMorphFrame(
            progress = 0f,
            source = null,
            viewportW = 1080f,
            viewportH = 2400f,
            kind = LiquidTransformKind.NOTIFICATIONS,
            isReducedMotion = false
        )
        assertEquals(0.94f, unanchored.scaleX, 0.001f)
        assertTrue(unanchored.translationY < 0f)

        val reduced = LiquidTransformEngine.computeMorphFrame(
            progress = 0.4f,
            source = anchor,
            viewportW = 1080f,
            viewportH = 2400f,
            kind = LiquidTransformKind.APP_LAUNCH,
            isReducedMotion = true
        )
        assertEquals(1f, reduced.scaleX, 0.001f)
        assertEquals(0f, reduced.translationX, 0.001f)
        assertEquals(0.4f, reduced.alpha, 0.001f)
    }

    @Test
    fun computeXosSafeArea_handlesCenterLeftAndTallCutouts() {
        val centerCutout = computeXosSafeArea(
            statusTopDp = 32f,
            navBottomDp = 24f,
            safeLeftDp = 0f,
            safeRightDp = 0f,
            cutoutTopDp = 32f,
            cutoutLeftDp = 0f,
            cutoutRightDp = 0f,
            screenWidthDp = 412f,
            cutoutRectsLeftPx = listOf(Triple(180f, 232f, 38f)),
            cutoutBottomMaxDp = 38f
        )
        assertTrue(centerCutout.hasCenterCutout)
        assertFalse(centerCutout.hasLeftCutout)
        assertEquals(52f, centerCutout.cutoutWidthDp, 0.5f)
        assertEquals(32f, centerCutout.dynamicBarTopDp, 0.5f)
        assertEquals(66f, centerCutout.clockSafeTopDp, 0.5f)

        val leftTallCutout = computeXosSafeArea(
            statusTopDp = 28f,
            navBottomDp = 16f,
            safeLeftDp = 18f,
            safeRightDp = 0f,
            cutoutTopDp = 28f,
            cutoutLeftDp = 22f,
            cutoutRightDp = 0f,
            screenWidthDp = 412f,
            cutoutRectsLeftPx = listOf(Triple(16f, 52f, 44f)),
            cutoutBottomMaxDp = 44f
        )
        assertTrue(leftTallCutout.hasLeftCutout)
        assertEquals(22f, leftTallCutout.startDp, 0.5f)
        assertEquals(66f, leftTallCutout.clockSafeTopDp, 0.5f)
    }

    @Test
    fun widgetMaterials_preserveFourModesAndDefaultInvariants() {
        assertEquals(4, WidgetMaterial.entries.size)
        assertEquals(WidgetMaterial.SOLID, WidgetMaterial.fromId("solid"))
        assertEquals(WidgetMaterial.LIQUID_GLASS, WidgetMaterial.fromId("liquid_glass"))
        assertEquals(WidgetMaterial.TRANSLUCENT, WidgetMaterial.fromId("translucent"))
        assertEquals(WidgetMaterial.AUTOMATIC, WidgetMaterial.fromId("automatic"))

        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("ai"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("smart_stack"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("battery"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("weather"))

        val sp = context.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE)
        WidgetInstanceStore.setMaterial(sp, "w_inst_1", WidgetMaterial.AUTOMATIC)
        assertEquals(WidgetMaterial.AUTOMATIC, WidgetInstanceStore.resolveMaterial(sp, "w_inst_1", "weather"))
    }

    @Test
    fun homeState_pushUndoAndUndoRestoreRemovedAndMovedItems() {
        val homeSp = context.getSharedPreferences("xos20_home", Context.MODE_PRIVATE)
        val home = HomeState(homeSp)
        val itemA = HomeItem("h1", IT.APP, page = 0, col = 0, row = 0, data = "app_a")
        val itemB = HomeItem("h2", IT.APP, page = 0, col = 1, row = 0, data = "app_b")
        home.items.addAll(listOf(itemA, itemB))
        home.dock.add("app_dock_1")

        home.pushUndo()
        assertTrue(home.canUndoLayout)

        home.items.remove(itemB)
        home.items[0] = itemA.copy(col = 3, row = 2)
        home.dock.clear()

        assertTrue(home.undo())
        assertEquals(2, home.items.size)
        assertEquals(0, home.items.first { it.id == "h1" }.col)
        assertEquals("h2", home.items[1].id)
        assertEquals(listOf("app_dock_1"), home.dock.toList())
        assertFalse(home.canUndoLayout)
    }

    @Test
    fun automationRuleStore_persistsAndSwitchesGlassOnLowBattery() {
        val sp = context.getSharedPreferences("xos_automation", Context.MODE_PRIVATE)
        val cfg = Cfg(context.getSharedPreferences("xos20", Context.MODE_PRIVATE))
        cfg.perfProfile.set(0)
        val store = AutomationRuleStore(sp)
        assertTrue(store.rules.any { it.trigger == AutomationTrigger.BATTERY_LOW })

        val fired = store.evaluateBatteryAndTime(
            ctx = context,
            batteryPct = 15,
            isCharging = false,
            wifiConnected = true,
            cfg = cfg,
            hourOfDay = 14
        )
        assertTrue(fired.contains("Battery Saver Glass"))
        assertEquals(2, cfg.perfProfile.v)

        val raw = store.exportJson()
        val reStore = AutomationRuleStore(sp)
        reStore.rules.clear()
        assertTrue(reStore.importJson(raw))
        assertTrue(reStore.rules.any { it.trigger == AutomationTrigger.BATTERY_LOW })
    }

    @Test
    fun backupRestore_fullRoundTripRestoresHomeCfgGlassAndRejectsInvalidSchema() {
        val cfgSp = context.getSharedPreferences("xos20", Context.MODE_PRIVATE)
        val homeSp = context.getSharedPreferences("xos20_home", Context.MODE_PRIVATE)
        val cfg = Cfg(cfgSp)
        val home = HomeState(homeSp)

        cfg.homeIconSizeDp.set(78)
        cfg.reduceMotion.set(true)
        home.pages = 4
        home.items.add(HomeItem("b1", IT.APP, page = 1, col = 2, row = 3, data = "pkg.test"))

        val json = XosBackupRestore.exportAllJson(context, cfg, home)
        assertTrue(json.contains(XosBackupRestore.MAGIC_SCHEMA))

        // Mutate state before restore
        cfg.homeIconSizeDp.set(60)
        cfg.reduceMotion.set(false)
        home.pages = 1
        home.items.clear()

        val badSummary = XosBackupRestore.importAllJson(context, "{\"schema\":\"BAD\"}", cfg, home)
        assertFalse(badSummary.success)

        val okSummary = XosBackupRestore.importAllJson(context, json, cfg, home)
        assertTrue(okSummary.success)
        assertEquals(78, cfg.homeIconSizeDp.v)
        assertTrue(cfg.reduceMotion.v)
        assertEquals(4, home.pages)
        assertTrue(home.items.any { it.id == "b1" && it.data == "pkg.test" })
        assertTrue(LiquidTransformEngine.reducedMotion)
    }

    @Test
    fun accessibilitySettings_syncGlassManagerAndTransformEngine() {
        val cfg = Cfg(context.getSharedPreferences("xos20", Context.MODE_PRIVATE))
        cfg.reduceTransparency.set(true)
        cfg.highContrast.set(true)
        cfg.reduceMotion.set(true)

        LiquidGlassManager.updateAccessibility(
            context = context,
            reduceTransparencyEnabled = cfg.reduceTransparency.v,
            increaseContrastEnabled = cfg.highContrast.v
        )
        LiquidTransformEngine.reducedMotion = cfg.reduceMotion.v

        assertTrue(LiquidGlassManager.reduceTransparency)
        assertTrue(LiquidGlassManager.increaseContrast)
        assertTrue(LiquidTransformEngine.reducedMotion)
    }

    @Test
    fun phoneRecents_emptyByDefaultWithNoFakeContactsAndPersistsRealCalls() {
        val initial = loadPhoneRecents(context)
        assertTrue(initial.isEmpty())

        val calls = listOf(
            RecentCall("Test Line", "+15550199", RecentCall.CallType.OUTGOING, "10:05 AM", "01:12")
        )
        savePhoneRecents(context, calls)
        val reloaded = loadPhoneRecents(context)
        assertEquals(1, reloaded.size)
        assertEquals("Test Line", reloaded.first().name)
        assertEquals(RecentCall.CallType.OUTGOING, reloaded.first().type)
    }

    @Test
    fun imageToLiquidGlassEngine_replicatesBrightFrostedAndDarkGlassProfiles() {
        val fallback = ImageToLiquidGlassEngine.replicateFromBitmap(null)
        assertFalse(fallback.usedCloudVision)
        assertEquals(LiquidGlassPresets.iosOriginal, fallback.config)

        val brightBmp = Bitmap.createBitmap(72, 128, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(228, 234, 240))
        }
        val brightResult = ImageToLiquidGlassEngine.replicateFromBitmap(brightBmp)
        assertFalse(brightResult.config.dark)
        assertTrue(brightResult.config.brightness >= 1.0f)
        assertTrue(brightResult.config.blurDp >= 10f)
        assertTrue(brightResult.confidenceScore >= 0.6f)
        brightBmp.recycle()

        val darkBmp = Bitmap.createBitmap(72, 128, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(16, 20, 28))
        }
        val darkResult = ImageToLiquidGlassEngine.replicateFromBitmap(darkBmp)
        assertTrue(darkResult.config.dark)
        assertTrue(darkResult.detectedMode.isNotBlank())
        darkBmp.recycle()
    }

    @Test
    fun weatherRepository_formatsTempsGeneratesFallbackAndPersistsPrefs() {
        assertEquals("20°", XosWeatherRepository.formatTemp(20, useFahrenheit = false))
        assertEquals("68°", XosWeatherRepository.formatTemp(20, useFahrenheit = true))

        val tokyo = XosWeatherRepository.cityById("tokyo")
        val snap = XosWeatherRepository.fallbackSnapshot(tokyo)
        assertEquals("Tokyo", snap.city.name)
        assertTrue(snap.hourly.isNotEmpty())
        assertTrue(snap.daily.isNotEmpty())

        XosWeatherRepository.savePrefs(context, "london", useFahrenheit = true)
        val (cid, useF) = XosWeatherRepository.loadPrefs(context)
        assertEquals("london", cid)
        assertTrue(useF)
    }

    @Test
    fun clockAndAlarmStores_persistAndComputeWorldOffsets() {
        val alarms = listOf(XosAlarm("a1", "05:30", "Run", "Mon, Wed", true))
        XosAlarmStore.save(context, alarms)
        val loadedAlarms = XosAlarmStore.load(context)
        assertEquals(1, loadedAlarms.size)
        assertEquals("05:30", loadedAlarms.first().time)

        val tokyo = XosWorldClockEngine.cityById("tokyo")!!
        val (timeText, relText) = XosWorldClockEngine.formatCityClock(tokyo)
        assertTrue(timeText.isNotBlank())
        assertTrue(relText.contains("HRS"))

        XosWorldClockStore.saveIds(context, listOf("tokyo", "london"))
        assertEquals(listOf("tokyo", "london"), XosWorldClockStore.loadIds(context))
    }

    @Test
    fun notesVoiceGalleryAndMyCardStores_persistStateAccurately() {
        XosNotesStore.save(context, listOf(XosReminderItem("n1", "Finish UI", "Design", "High")))
        XosNotesStore.appendTranscript(context, "Arjun", "Confirmed 4 PM sync")
        val notes = XosNotesStore.load(context)
        assertEquals(2, notes.size)
        assertEquals("Calls", notes.first().category)
        assertTrue(notes.first().title.contains("Arjun"))

        val memos = listOf(XosVoiceMemo("m99", "Sprint Sync", "00:42", 42, "Today"))
        XosVoiceMemoStore.save(context, memos)
        val loadedMemos = XosVoiceMemoStore.load(context)
        assertEquals(1, loadedMemos.size)
        assertEquals("Sprint Sync", loadedMemos.first().title)

        val favs1 = XosGalleryStore.toggleFavorite(context, "wp_bolide")
        assertTrue("wp_bolide" in favs1)
        val favs2 = XosGalleryStore.toggleFavorite(context, "wp_bolide")
        assertFalse("wp_bolide" in favs2)

        val profile = XosMyCardProfile("Aarav Sharma", "+91 99999 11111", "aarav@xos.dev")
        assertEquals("AS", profile.initials())
        XosMyCardStore.save(context, profile)
        val loadedCard = XosMyCardStore.load(context)
        assertEquals("Aarav Sharma", loadedCard.name)
        assertEquals("AS", loadedCard.initials())
    }
}
