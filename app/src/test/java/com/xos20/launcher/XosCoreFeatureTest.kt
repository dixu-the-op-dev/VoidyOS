package com.xos20.launcher

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.analyzeBitmapRegionStats
import com.xos20.launcher.liquidglass.applyStudioGlassConfig
import com.xos20.launcher.liquidglass.computeSingleColorGlassVeil
import com.xos20.launcher.liquidglass.forDarkHud
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import com.xos20.launcher.liquidglass.resolveAutoBlackWhiteInk
import kotlinx.coroutines.runBlocking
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
class XosCoreFeatureTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        NotifStore.clear()
        if (NotifStore.screenRecording.value) {
            NotifStore.toggleScreenRecording()
        }
    }

    @Test
    fun builtInScreenFor_mapsAllBuiltInsToDistinctScreens() {
        val screens = BUILTIN.map { builtInScreenFor(it.cls) }
        assertTrue(BUILTIN.size >= 38)
        assertEquals(BUILTIN.size, screens.toSet().size)
        assertEquals(Screen.Calc, builtInScreenFor("calc"))
        assertEquals(Screen.Contacts, builtInScreenFor("contacts"))
        assertEquals(Screen.Weather, builtInScreenFor("weather"))
        assertEquals(Screen.Recorder, builtInScreenFor("recorder"))
        assertEquals(Screen.Gallery, builtInScreenFor("gallery"))
        assertEquals(Screen.GameHub, builtInScreenFor("xarena"))
        assertEquals(Screen.Settings, builtInScreenFor("settings"))
        assertEquals(Screen.Messages, builtInScreenFor("messages"))
        assertEquals(Screen.Safari, builtInScreenFor("safari"))
        assertEquals(Screen.Camera, builtInScreenFor("camera"))
        assertEquals(Screen.Reminders, builtInScreenFor("reminders"))
        assertEquals(Screen.Passwords, builtInScreenFor("passwords"))
    }

    @Test
    fun suggestFolderName_computesSmartFolderNamesAndFallback() {
        val game1 = AppEntry("com.pubg.krmobile", "Main", "PUBG", ApplicationInfo.CATEGORY_GAME, 0L)
        val game2 = AppEntry("com.riotgames.league.wildrift", "Main", "Wild Rift", ApplicationInfo.CATEGORY_GAME, 0L)
        val social = AppEntry("com.whatsapp", "Main", "WhatsApp", ApplicationInfo.CATEGORY_SOCIAL, 0L)
        val calc = AppEntry(OWN, "calc", "Calculator", -1, 0L)
        val clock = AppEntry(OWN, "clock", "Clock", -1, 0L)
        val unknown = AppEntry("com.custom.unknown", "Main", "CustomApp", -1, 0L)

        val appMap = listOf(game1, game2, social, calc, clock, unknown).associateBy { it.id }

        assertEquals("Games", suggestFolderName(appMap, listOf(game1.id, game2.id, social.id)))
        assertEquals("Tools", suggestFolderName(appMap, listOf(calc.id, clock.id)))
        assertEquals("Folder", suggestFolderName(appMap, listOf(unknown.id)))
    }

    @Test
    fun notifStore_clearDismissAndScreenRecordingToggleWork() {
        val n1 = NotifItem("k1", "com.msg", "Alice", "Hello", 100L, false, null)
        val n2 = NotifItem("k2", "com.music", "Song", "Artist", 200L, true, null)
        NotifStore.items.value = listOf(n1, n2)

        NotifStore.dismiss("k1")
        assertEquals(1, NotifStore.items.value.size)
        assertEquals("k2", NotifStore.items.value.first().key)

        NotifStore.clear()
        assertTrue(NotifStore.items.value.isEmpty())

        assertFalse(NotifStore.screenRecording.value)
        assertTrue(NotifStore.toggleScreenRecording())
        assertTrue(NotifStore.screenRecording.value)
        assertFalse(NotifStore.toggleScreenRecording())
        assertFalse(NotifStore.screenRecording.value)
    }

    @Test
    fun evaluateCalculatorExpression_respectsPrecedenceParenthesesAndDivisionSafety() {
        assertEquals(28.0, evaluateCalculatorExpression("12+8*2")!!, 0.0001)
        assertEquals(40.0, evaluateCalculatorExpression("(12+8)*2")!!, 0.0001)
        assertEquals(15.5, evaluateCalculatorExpression("31/2")!!, 0.0001)
        assertEquals(-5.0, evaluateCalculatorExpression("-10+5")!!, 0.0001)
        assertNull(evaluateCalculatorExpression("10/0"))
        assertNull(evaluateCalculatorExpression("5+*2"))
    }

    @Test
    fun liquidGlassSync_persistsAcrossRestartAndUpdatesSharedGlassTokens() {
        val glassPrefs = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        glassPrefs.edit().clear().commit()
        val appearancePrefs = context.getSharedPreferences("xos_appearance_test", Context.MODE_PRIVATE)
        appearancePrefs.edit().clear().commit()

        val customConfig = LiquidGlassPresets.highLens.copy(
            blurDp = 21f,
            strengthDp = 25f,
            rimAlpha = 0.82f,
            tint = Color.White.copy(alpha = 0.08f)
        )
        LiquidGlassManager.updateConfig(customConfig, presetIndex = 1, sp = glassPrefs)

        assertEquals(21f, Glass.Default.blurDp, 0.01f)
        assertEquals(21f, Glass.XosLight.blurDp, 0.01f)
        assertEquals(0.82f, Glass.XosLight.rimAlpha, 0.01f)

        // Reset in-memory config, then re-initialize from SharedPreferences to verify restart persistence
        LiquidGlassManager.updateConfig(LiquidGlassPresets.frostedGlass, presetIndex = 0, sp = null)
        LiquidGlassManager.init(context)
        assertEquals(1, LiquidGlassManager.activePresetIndex)
        assertEquals(21f, LiquidGlassManager.activeConfig.blurDp, 0.01f)
        assertEquals(25f, LiquidGlassManager.activeConfig.strengthDp, 0.01f)

        // Verify XosAppearanceEngine slider changes propagate directly to LiquidGlassManager
        val engine = XosAppearanceEngine(appearancePrefs)
        engine.updateBlurIntensity(14f)
        assertEquals(14f, LiquidGlassManager.activeConfig.blurDp, 0.01f)
        assertEquals(14f, Glass.Default.blurDp, 0.01f)
    }

    @Test
    fun cfg_clockCustomizationAndHiddenAppsPersistCleanly() {
        val sp = context.getSharedPreferences("xos_cfg_test", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val cfg = Cfg(sp)
        assertEquals(0f, cfg.clockOffsetX.v, 0.01f)
        assertEquals(0f, cfg.clockOffsetY.v, 0.01f)
        assertEquals(1f, cfg.clockScale.v, 0.01f)

        cfg.clockOffsetX.set(42.5f)
        cfg.clockOffsetY.set(-18f)
        cfg.clockScale.set(1.35f)

        val notesApp = BUILTIN.first { it.cls == "notes" }
        val calcApp = BUILTIN.first { it.cls == "calc" }
        val thirdParty = AppEntry("com.example.chat", "MainActivity", "Chat", ApplicationInfo.CATEGORY_SOCIAL, 100L)

        // Hide built-in notes (keyed by full id so other built-ins under OWN stay visible) and third-party chat
        cfg.toggleHideApp(cfg.keyFor(notesApp))
        cfg.toggleHideApp(cfg.keyFor(thirdParty))

        val reloaded = Cfg(sp)
        assertEquals(42.5f, reloaded.clockOffsetX.v, 0.01f)
        assertEquals(-18f, reloaded.clockOffsetY.v, 0.01f)
        assertEquals(1.35f, reloaded.clockScale.v, 0.01f)
        assertTrue(reloaded.isEntryHidden(notesApp))
        assertFalse(reloaded.isEntryHidden(calcApp))
        assertTrue(reloaded.isEntryHidden(thirdParty))

        // Toggling again unhides cleanly
        reloaded.toggleHideApp(reloaded.keyFor(notesApp))
        assertFalse(reloaded.isEntryHidden(notesApp))
    }

    @Test
    fun homeState_removeAndBatchSelectionFolderGroupingWork() {
        val sp = context.getSharedPreferences("xos_home_test", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val st = HomeState(sp)
        val a1 = AppEntry("com.app.one", "Main", "One", ApplicationInfo.CATEGORY_GAME, 0L)
        val a2 = AppEntry("com.app.two", "Main", "Two", ApplicationInfo.CATEGORY_GAME, 0L)
        val a3 = AppEntry("com.app.three", "Main", "Three", ApplicationInfo.CATEGORY_SOCIAL, 0L)
        val appMap = listOf(a1, a2, a3).associateBy { it.id }

        val i1 = HomeItem("item_1", IT.APP, 0, 0, 0, 1, 1, a1.id)
        val i2 = HomeItem("item_2", IT.APP, 0, 1, 0, 1, 1, a2.id)
        val i3 = HomeItem("item_3", IT.APP, 0, 2, 0, 1, 1, a3.id)
        st.items.addAll(listOf(i1, i2, i3))
        st.dock.addAll(listOf(a1.id, a3.id))
        st.save()

        // Selection + grouping first two into smart folder
        st.selecting = true
        st.toggleSelection(i1.id)
        st.toggleSelection(i2.id)
        assertEquals(2, st.selectedIds.size)
        assertTrue(st.groupSelectedIntoFolder(appMap))
        assertFalse(st.selecting)
        assertTrue(st.selectedIds.isEmpty())

        val folder = st.items.firstOrNull { it.type == IT.FOLDER }
        assertEquals("Games", folder?.data)
        assertEquals(listOf(a1.id, a2.id), folder?.kids)
        assertEquals(2, st.items.size) // folder + i3

        // Single delete from Home & Dock
        st.removeFromHome(i3.id)
        assertFalse(st.items.any { it.id == i3.id })
        st.removeDockApp(a3.id)
        assertEquals(listOf(a1.id), st.dock.toList())
    }

    @Test
    fun homeState_folderAndWidgetResize_supportsDragTargetCycleAutoShiftAndPersistence() {
        val sp = context.getSharedPreferences("xos_resize_test", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val st = HomeState(sp)
        st.gridCols = 4

        // Folder placed at right edge (col = 3, row = 0, span 1x1)
        val folder = HomeItem(
            id = "folder_edge",
            type = IT.FOLDER,
            page = 0,
            col = 3,
            row = 0,
            w = 1,
            h = 1,
            data = "Tools",
            kids = mutableListOf("app1", "app2", "app3", "app4")
        )
        // Widget at (col = 0, row = 3, span 2x2)
        val widget = HomeItem(
            id = "widget_clock",
            type = IT.WIDGET,
            page = 0,
            col = 0,
            row = 3,
            w = 2,
            h = 2,
            data = "clock_3"
        )
        st.items.addAll(listOf(folder, widget))
        st.save()

        // Resizing 1x1 folder at rightmost col=3 to 2x2 auto-shifts col left to 2 so it fits cleanly
        assertTrue(st.resizeItemTo(folder, 2, 2))
        val resizedFolder = st.items.first { it.id == "folder_edge" }
        assertEquals(2, resizedFolder.w)
        assertEquals(2, resizedFolder.h)
        assertEquals(2, resizedFolder.col)

        // Expand further to 3x3 -> auto-shifts col to 1
        assertTrue(st.resizeItemTo(resizedFolder, 3, 3))
        val bigFolder = st.items.first { it.id == "folder_edge" }
        assertEquals(3, bigFolder.w)
        assertEquals(3, bigFolder.h)
        assertEquals(1, bigFolder.col)

        // Put blocker at (col = 0, row = 0) and shrink folder back to 1x1 at (1,0), verify overlapping resize fails
        st.items[st.items.indexOfFirst { it.id == "folder_edge" }] = bigFolder.copy(col = 1, row = 0, w = 1, h = 1)
        val blocker = HomeItem("blocker", IT.APP, 0, col = 2, row = 0, w = 1, h = 1, data = "com.blk")
        st.items.add(blocker)
        assertFalse(st.resizeItemTo(st.items.first { it.id == "folder_edge" }, 2, 1))

        // Cycle widget size: 2x2 -> 4x1 -> 4x2
        st.cycleSize(widget)
        val cycledWidget1 = st.items.first { it.id == "widget_clock" }
        assertEquals(4, cycledWidget1.w)
        assertEquals(1, cycledWidget1.h)

        st.cycleSize(cycledWidget1)
        val cycledWidget2 = st.items.first { it.id == "widget_clock" }
        assertEquals(4, cycledWidget2.w)
        assertEquals(2, cycledWidget2.h)

        // Reload from SharedPreferences and confirm resized spans survived
        val reloaded = HomeState(sp)
        val persistedWidget = reloaded.items.first { it.id == "widget_clock" }
        assertEquals(4, persistedWidget.w)
        assertEquals(2, persistedWidget.h)
    }

    @Test
    fun intelligentSegmentation_fallbackIsolatesCenterSubjectOnComplexBackground() {
        val w = 200
        val h = 200
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val t = y.toFloat() / (h - 1)
            val bgColor = if (t < 0.65f) {
                val f = t / 0.65f
                val r = (0x1D + (0x38 - 0x1D) * f).toInt()
                val g = (0x4E + (0xBD - 0x4E) * f).toInt()
                val b = (0xD8 + (0xF8 - 0xD8) * f).toInt()
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            } else {
                val f = (t - 0.65f) / 0.35f
                val r = (0x38 + (0x0F - 0x38) * f).toInt()
                val g = (0xBD + (0x17 - 0xBD) * f).toInt()
                val b = (0xF8 + (0x2A - 0xF8) * f).toInt()
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            for (x in 0 until w) {
                val dxHead = x - 100
                val dyHead = y - 52
                val inHead = dxHead * dxHead + dyHead * dyHead <= 22 * 22
                val inBody = x in 68..132 && y in 68..176
                pixels[y * w + x] = when {
                    inHead -> 0xFFFDE047.toInt()
                    inBody -> 0xFFDC2626.toInt()
                    else -> bgColor
                }
            }
        }
        val src = android.graphics.Bitmap.createBitmap(pixels, w, h, android.graphics.Bitmap.Config.ARGB_8888)

        val cutout = IntelligentSegmentation.extractCutoutFallbackForTest(src)
        assertEquals(w, cutout.width)
        assertEquals(h, cutout.height)

        val centerAlpha = android.graphics.Color.alpha(cutout.getPixel(100, 110))
        val headAlpha = android.graphics.Color.alpha(cutout.getPixel(100, 52))
        val topLeftBgAlpha = android.graphics.Color.alpha(cutout.getPixel(10, 10))
        val topRightBgAlpha = android.graphics.Color.alpha(cutout.getPixel(188, 12))

        assertTrue("Center subject should stay opaque, got alpha=$centerAlpha", centerAlpha > 200)
        assertTrue("Subject head should stay opaque, got alpha=$headAlpha", headAlpha > 200)
        assertEquals("Top-left sky corner must be transparent", 0, topLeftBgAlpha)
        assertEquals("Top-right sky corner must be transparent", 0, topRightBgAlpha)
    }

    @Test
    fun widgetCatalog_hasOver200UniqueTemplatesAcrossAll10Categories() {
        assertTrue("Expected 200+ widget templates", WidgetCatalog.templates.size >= 200)
        assertEquals(WidgetCatalog.templates.size, WidgetCatalog.byId.size)
        assertEquals(10, WidgetCategory.entries.size)
    }

    @Test
    fun dexWindowManager_multiWindowLifecycleSnapWorkspacesAndPersistence() {
        val dexSp = context.getSharedPreferences("xos_dex_test", Context.MODE_PRIVATE)
        dexSp.edit().clear().commit()
        val cfgSp = context.getSharedPreferences("xos_cfg_dex_test", Context.MODE_PRIVATE)
        cfgSp.edit().clear().commit()

        val cfg = Cfg(cfgSp)
        val filesApp = BUILTIN.first { it.cls == "files" }
        val notesApp = BUILTIN.first { it.cls == "notes" }
        val calcApp = BUILTIN.first { it.cls == "calc" }

        val dex = DeXWindowManager(dexSp)
        dex.setViewport(1280f, 720f)
        dex.seedDefaultShortcuts(BUILTIN)
        assertTrue(dex.shortcuts.isNotEmpty())

        // Open two windows on workspace 0
        val w1 = dex.openAppWindow(filesApp)
        val w2 = dex.openAppWindow(notesApp)
        assertEquals(2, dex.workspaceWindows(0).size)
        assertEquals(w2.id, dex.focusedWindowId)
        assertTrue(w2.zIndex > w1.zIndex)

        // Refocus first window -> rises to top
        dex.focusWindow(w1.id)
        assertEquals(w1.id, dex.focusedWindowId)
        val w1Focused = dex.windows.first { it.id == w1.id }
        val w2Current = dex.windows.first { it.id == w2.id }
        assertTrue(w1Focused.zIndex > w2Current.zIndex)

        // Move & resize bottom-right corner
        val beforeW = w1Focused.wDp
        val beforeH = w1Focused.hDp
        dex.moveWindow(w1.id, 35f, 20f)
        dex.resizeWindow(w1.id, ResizeEdge.BOTTOM_RIGHT, 90f, 70f)
        val w1Resized = dex.windows.first { it.id == w1.id }
        assertEquals(beforeW + 90f, w1Resized.wDp, 0.1f)
        assertEquals(beforeH + 70f, w1Resized.hDp, 0.1f)

        // Clamps to minimum window dimensions on large negative resize
        dex.resizeWindow(w1.id, ResizeEdge.BOTTOM_RIGHT, -1000f, -1000f)
        val w1Clamped = dex.windows.first { it.id == w1.id }
        assertTrue(w1Clamped.wDp >= 300f)
        assertTrue(w1Clamped.hDp >= 220f)

        // Snap left half -> maximize -> restore to original floating bounds
        val preSnapW = w1Clamped.wDp
        dex.snapWindow(w1.id, SnapZone.LEFT_HALF)
        val w1Half = dex.windows.first { it.id == w1.id }
        assertEquals(SnapZone.LEFT_HALF, w1Half.snapZone)
        assertTrue(w1Half.wDp > 580f)

        dex.snapWindow(w1.id, SnapZone.MAXIMIZED)
        val w1Max = dex.windows.first { it.id == w1.id }
        assertEquals(SnapZone.MAXIMIZED, w1Max.snapZone)
        assertTrue(w1Max.wDp > 1200f)

        dex.snapWindow(w1.id, SnapZone.NONE)
        val w1Restored = dex.windows.first { it.id == w1.id }
        assertEquals(SnapZone.NONE, w1Restored.snapZone)
        assertEquals(preSnapW, w1Restored.wDp, 0.1f)

        // Minimize w1 -> focus hands off to non-minimized w2
        dex.minimizeWindow(w1.id)
        assertTrue(dex.windows.first { it.id == w1.id }.isMinimized)
        assertEquals(w2.id, dex.focusedWindowId)

        // Switch to workspace 1 and open Calculator -> isolated workspace lists
        dex.switchWorkspace(1)
        assertEquals(1, dex.activeWorkspace)
        dex.openAppWindow(calcApp)
        assertEquals(2, dex.workspaceWindows(0).size)
        assertEquals(1, dex.workspaceWindows(1).size)

        // Mode & taskbar style settings persist alongside DeX windows
        cfg.launcherMode.set(3)
        cfg.dexBarStyle.set(1)
        val reloadedCfg = Cfg(cfgSp)
        assertEquals(3, reloadedCfg.launcherMode.v)
        assertEquals(1, reloadedCfg.dexBarStyle.v)

        val reloadedDex = DeXWindowManager(dexSp)
        assertEquals(1, reloadedDex.activeWorkspace)
        assertEquals(3, reloadedDex.windows.size)
        assertEquals(2, reloadedDex.workspaceWindows(0).size)
        assertEquals(1, reloadedDex.workspaceWindows(1).size)

        // Close window cleanly
        reloadedDex.closeWindow(w2.id)
        assertEquals(1, reloadedDex.workspaceWindows(0).size)
    }

    @Test
    fun adaptiveShell_sizeClassAndGridGeometryScaleCorrectly() {
        assertEquals(XosSizeClass.COMPACT, resolveXosSizeClass(411.dp))
        assertEquals(XosSizeClass.MEDIUM, resolveXosSizeClass(680.dp))
        assertEquals(XosSizeClass.EXPANDED, resolveXosSizeClass(1024.dp))

        val density = androidx.compose.ui.unit.Density(2f)
        val (compactGeo, compactCols) = computeAdaptiveGeo(820, 1800, density, XosSizeClass.COMPACT, false)
        val (mediumGeo, mediumCols) = computeAdaptiveGeo(1400, 2000, density, XosSizeClass.MEDIUM, true)
        val (expandedGeo, expandedCols) = computeAdaptiveGeo(2400, 1600, density, XosSizeClass.EXPANDED, true)

        assertEquals(4, compactCols)
        assertEquals(5, mediumCols)
        assertEquals(6, expandedCols)
        assertTrue(compactGeo.cw > 0f && compactGeo.ch > 0f)
        assertTrue(mediumGeo.cw > 0f && mediumGeo.ch > 0f)
        assertTrue(expandedGeo.cw > 0f && expandedGeo.ch > 0f)
    }

    @Test
    fun lockCustomConfig_andWallpaperThemeEngine_persistAndTransformCleanly() {
        val lockSp = context.getSharedPreferences("xos_lock_editor_test", Context.MODE_PRIVATE)
        lockSp.edit().clear().commit()

        val snap = LockCustomSnapshot(
            clockStyle = 3,
            clockFontIndex = 2,
            clockAppearance = 1,
            clockColorHex = 0xFF38BDF8L,
            clockScale = 1.25f,
            datePosition = 1,
            wallpaperStyle = 2,
            cropScale = 1.4f,
            cropOffsetX = 12f,
            cropOffsetY = -8f,
            clockBehindSubject = true
        )
        val cfg = LockCustomConfig(lockSp)
        cfg.applySnapshot(snap)
        val reloaded = LockCustomConfig(lockSp).snapshot()
        assertEquals(snap, reloaded)

        // Generate colorful test bitmap and test theme extraction + artistic filtering
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(20, 140, 220))
        }
        val (theme, styled) = kotlinx.coroutines.runBlocking {
            val t = XosWallpaperThemeEngine.extractThemeFromBitmap(bmp)
            val s = XosWallpaperThemeEngine.applyArtisticWallpaperStyle(bmp, styleId = 2)
            t to s
        }
        assertTrue(theme.name.isNotBlank())
        assertEquals(64, styled.width)
        assertEquals(64, styled.height)
    }

    @Test
    fun xArenaEngine_perGameIsolationEsportsAutoDndAndTelemetryWork() {
        val arenaSp = context.getSharedPreferences("xos_xarena_unit_test", Context.MODE_PRIVATE)
        arenaSp.edit().clear().commit()

        val engine = XosXArenaEngine(context, arenaSp)
        assertFalse(engine.esportsModeActive)
        assertFalse(engine.gamingDnd)

        // Switching to Esports Mode auto-enables DND; Standard Mode turns Auto-DND off
        engine.setEsportsMode(true)
        assertTrue(engine.esportsModeActive)
        assertTrue(engine.gamingDnd)

        engine.setEsportsMode(false)
        assertFalse(engine.esportsModeActive)
        assertFalse(engine.gamingDnd)

        // Per-game isolation
        val cfgA = engine.getGameConfig("com.game.alpha").copy(perfMode = 2, touchProfile = 1, esportsPro = false)
        val cfgB = engine.getGameConfig("com.game.beta").copy(perfMode = 0, touchProfile = 2, lightEffects = false)
        engine.updateGameConfig(cfgA)
        engine.updateGameConfig(cfgB)

        val reloaded = XosXArenaEngine(context, arenaSp)
        assertEquals(2, reloaded.getGameConfig("com.game.alpha").perfMode)
        assertEquals(1, reloaded.getGameConfig("com.game.alpha").touchProfile)
        assertFalse(reloaded.getGameConfig("com.game.alpha").esportsPro)
        assertEquals(0, reloaded.getGameConfig("com.game.beta").perfMode)
        assertEquals(2, reloaded.getGameConfig("com.game.beta").touchProfile)
        assertFalse(reloaded.getGameConfig("com.game.beta").lightEffects)

        reloaded.restoreGameDefaults("com.game.alpha")
        assertEquals(1, reloaded.getGameConfig("com.game.alpha").perfMode)
        assertTrue(reloaded.getGameConfig("com.game.alpha").esportsPro)

        // Crosshair + EyeCare + Radar profiles + Live Telemetry
        reloaded.toggleCrosshair()
        reloaded.cycleCrosshairStyle()
        reloaded.toggleEyeCare()
        assertTrue(reloaded.crosshairEnabled)
        assertEquals(1, reloaded.crosshairStyle)
        assertTrue(reloaded.eyeCareEnabled)

        assertEquals(5, reloaded.getRadarProfileForMode(0).size)
        assertEquals(5, reloaded.getRadarProfileForMode(1).size)
        assertEquals(5, reloaded.getRadarProfileForMode(2).size)

        val bat = reloaded.getLiveBatteryTelemetry()
        assertTrue(bat.percent in 0..100)
        assertNotNull(reloaded.getLiveNetworkTelemetry().transport)
    }

    @Test
    fun widgetCatalogSys22_widgetInstanceStoreAndAppResizingWork() {
        val lockTemplate = WidgetCatalog.find("sys_22")
        assertNotNull(lockTemplate)
        assertEquals(1, lockTemplate?.defaultW)
        assertEquals(1, lockTemplate?.defaultH)
        assertEquals(WidgetCatalog.templates.size, WidgetCatalog.byId.size)

        val wSp = context.getSharedPreferences("xos_widget_instance_test", Context.MODE_PRIVATE)
        wSp.edit().clear().commit()
        val cfg = WidgetInstanceConfig(
            instanceId = "w_1",
            customTitle = "Tokyo Time",
            noteText = "Standup at 10am",
            timeZoneId = "Asia/Tokyo",
            use24Hour = true,
            accentHex = 0xFF38BDF8L
        )
        WidgetInstanceStore.save(wSp, cfg)
        assertEquals(cfg, WidgetInstanceStore.get(wSp, "w_1"))
        WidgetInstanceStore.remove(wSp, "w_1")
        assertEquals("", WidgetInstanceStore.get(wSp, "w_1").customTitle)

        // HomeState resize checks for 1x1 One-Tap Lock widget and 2x2 App Icon
        val hSp = context.getSharedPreferences("xos_home_resize2_test", Context.MODE_PRIVATE)
        hSp.edit().clear().commit()
        val st = HomeState(hSp)
        st.gridCols = 4
        val appItem = HomeItem("app_r", IT.APP, 0, col = 0, row = 0, w = 1, h = 1, data = "com.example.mail")
        val lockWidget = HomeItem("lock_w", IT.WIDGET, 0, col = 2, row = 0, w = 1, h = 1, data = "sys_22")
        st.items.addAll(listOf(appItem, lockWidget))

        assertTrue(st.resizeItemTo(appItem, 2, 1))
        assertEquals(2, st.items.first { it.id == "app_r" }.w)
        assertTrue(st.resizeItemTo(st.items.first { it.id == "app_r" }, 2, 2))
        assertEquals(2, st.items.first { it.id == "app_r" }.h)

        st.cycleSize(lockWidget)
        assertEquals(2, st.items.first { it.id == "lock_w" }.w)
        assertEquals(1, st.items.first { it.id == "lock_w" }.h)
        st.cycleSize(st.items.first { it.id == "lock_w" })
        assertEquals(1, st.items.first { it.id == "lock_w" }.w)
    }

    @Test
    fun notifStorePinning_installTracker_andPortraitDeXWindowSizingWork() {
        val n1 = NotifItem("p1", "com.chat", "Bob", "Hey", 10L, false, null)
        NotifStore.items.value = listOf(n1)
        assertFalse("p1" in NotifStore.pinnedKeys.value)
        NotifStore.togglePin("p1")
        assertTrue("p1" in NotifStore.pinnedKeys.value)
        NotifStore.togglePin("p1")
        assertFalse("p1" in NotifStore.pinnedKeys.value)
        NotifStore.togglePin("p1")
        NotifStore.clear()
        assertTrue(NotifStore.pinnedKeys.value.isEmpty())

        val tracker = PackageInstallTracker(context)
        tracker.setSessionProgressForTest("com.downloading.app", 0.65f)
        assertEquals(0.65f, tracker.progress.value["com.downloading.app"]!!, 0.01f)
        tracker.setSessionProgressForTest("com.downloading.app", null)
        assertFalse("com.downloading.app" in tracker.progress.value)

        // Phone-only Portrait DeX viewport sizing
        val pSp = context.getSharedPreferences("xos_portrait_dex_test", Context.MODE_PRIVATE)
        pSp.edit().clear().commit()
        val dex = DeXWindowManager(pSp)
        dex.setViewport(392f, 780f)
        val win = dex.openAppWindow(BUILTIN.first { it.cls == "calc" })
        assertTrue("Portrait DeX window width (${win.wDp}) must fit within 392dp screen", win.wDp <= 376f && win.wDp >= 280f)
        assertTrue("Portrait DeX window x (${win.xDp}) + w (${win.wDp}) must not clip", win.xDp + win.wDp <= 392f)
    }

    @Test
    fun xosLiquidGlassTokens_andDrawerCategoryTabsWork() {
        LiquidGlassManager.updateConfig(LiquidGlassPresets.transparentAdaptive, presetIndex = 0, sp = null)
        assertEquals(LiquidGlassManager.activeConfig, Glass.Default)
        assertEquals(LiquidGlassManager.activeConfig, Glass.IosClear)
        assertEquals(LiquidGlassManager.activeConfig, Glass.IosDock)
        assertEquals(LiquidGlassManager.activeConfig, Glass.Pill)
        assertEquals(LiquidGlassManager.activeConfig, Glass.XosFrosted)
        assertEquals(LiquidGlassManager.activeConfig, Glass.XosDrawerSearch)

        val customDark = LiquidGlassPresets.darkGlass.copy(blurDp = 22f, opacity = 0.88f)
        LiquidGlassManager.updateConfig(customDark, presetIndex = 6, sp = null)
        assertEquals(customDark, Glass.IosDock)
        assertEquals(customDark, Glass.XosDrawerSearch)
        assertEquals(customDark, Glass.XosFrosted)
        assertFalse(Glass.XosLight.dark)

        val whatsapp = AppEntry("com.whatsapp", "Main", "WhatsApp", ApplicationInfo.CATEGORY_SOCIAL, 0L)
        val youtube = AppEntry("com.google.android.youtube", "Main", "YouTube", ApplicationInfo.CATEGORY_VIDEO, 0L)
        val calc = BUILTIN.first { it.cls == "calc" }

        assertTrue(drawerTab(whatsapp, "All"))
        assertTrue(drawerTab(whatsapp, "Communication"))
        assertTrue(drawerTab(youtube, "Entertainment"))
        assertTrue(drawerTab(calc, "Tools"))
        assertFalse(drawerTab(youtube, "Communication"))
    }

    @Test
    fun studioApplyCommitsAndPersistsAllParameters_whileUnappliedDraftsStayIsolated() {
        val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val initialConfig = LiquidGlassPresets.transparentAdaptive
        LiquidGlassManager.updateConfig(initialConfig, presetIndex = 0, sp = sp, perfProfile = 3)

        // Creating a draft config in Studio preview without tapping Apply must not alter activeConfig
        val unappliedDraft = LiquidGlassPresets.frostedGlass.copy(
            blurDp = 29f,
            opacity = 0.72f,
            strengthDp = 15f,
            rimAlpha = 0.91f,
            specAlpha = 0.62f,
            shadowDp = 19f,
            adaptive = false
        )
        assertEquals(initialConfig, LiquidGlassManager.activeConfig)
        assertEquals(initialConfig, Glass.IosDock)

        // Applying Studio configuration updates activeConfig immediately and persists across restart init()
        applyStudioGlassConfig(
            context = context,
            config = unappliedDraft,
            presetIndex = 1,
            perfProfile = 1
        )

        assertEquals(unappliedDraft, LiquidGlassManager.activeConfig)
        assertEquals(unappliedDraft, LiquidGlassManager.currentConfig.value)
        assertEquals(unappliedDraft, Glass.IosDock)
        assertEquals(unappliedDraft, Glass.XosFrosted)
        assertEquals(unappliedDraft, Glass.Pill)
        assertEquals(1, LiquidGlassManager.activePresetIndex)
        assertEquals(1, LiquidGlassManager.activePerfProfile)
        assertFalse(LiquidGlassPerformance.adaptiveEnabled)

        // Overwrite in-memory state, then reload from SharedPreferences to verify restart persistence
        LiquidGlassManager.updateConfig(LiquidGlassPresets.clearGlass, presetIndex = 0, sp = null, perfProfile = 3)
        LiquidGlassManager.init(context)

        val restored = LiquidGlassManager.activeConfig
        assertEquals(1, LiquidGlassManager.activePresetIndex)
        assertEquals(1, LiquidGlassManager.activePerfProfile)
        assertEquals(29f, restored.blurDp, 0.01f)
        assertEquals(0.72f, restored.opacity, 0.01f)
        assertEquals(15f, restored.strengthDp, 0.01f)
        assertEquals(0.91f, restored.rimAlpha, 0.01f)
        assertEquals(0.62f, restored.specAlpha, 0.01f)
        assertEquals(19f, restored.shadowDp, 0.01f)
        assertFalse(restored.adaptive)
    }

    @Test
    fun widgetMaterialDefaultsAndPerInstanceIsolationWork() {
        val sp = context.getSharedPreferences("xos_widget_instances_test", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        // Default material policy: all widgets default to SOLID unless explicitly overridden
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("clock_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("clock_1"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("clock_8"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("clock_22"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("sys_22"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("weather_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("note_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("photo_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("custom_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("game_0"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("light"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("voidy_pulse"))

        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("ai"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("custom_1"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("smart_stack"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("custom_6"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("battery"))
        assertEquals(WidgetMaterial.SOLID, WidgetCatalog.defaultMaterialFor("sys_0"))

        // Kind-level override & per-instance isolation
        WidgetInstanceStore.setKindMaterial(sp, "weather_0", WidgetMaterial.LIQUID_GLASS)
        assertEquals(WidgetMaterial.LIQUID_GLASS, WidgetInstanceStore.resolveMaterial(sp, "w_weather_unmodified", "weather_0"))
        WidgetInstanceStore.setMaterial(sp, "w_weather_solid_override", WidgetMaterial.SOLID)
        assertEquals(WidgetMaterial.SOLID, WidgetInstanceStore.resolveMaterial(sp, "w_weather_solid_override", "weather_0"))

        // Two instances of the same template can have independent persisted materials
        WidgetInstanceStore.setMaterial(sp, "w_solid_stay", WidgetMaterial.SOLID)
        WidgetInstanceStore.setMaterial(sp, "w_converted_glass", WidgetMaterial.LIQUID_GLASS)
        WidgetInstanceStore.setMaterial(sp, "w_glass_to_solid", WidgetMaterial.SOLID)

        assertEquals(WidgetMaterial.SOLID, WidgetInstanceStore.get(sp, "w_solid_stay").material)
        assertEquals(WidgetMaterial.LIQUID_GLASS, WidgetInstanceStore.get(sp, "w_converted_glass").material)
        assertEquals(WidgetMaterial.SOLID, WidgetInstanceStore.get(sp, "w_glass_to_solid").material)

        // Changing Studio configuration updates active glass config, never converting SOLID widgets
        val newStudioGlass = LiquidGlassPresets.ultraLens.copy(blurDp = 11f, opacity = 0.85f)
        applyStudioGlassConfig(context, newStudioGlass, presetIndex = 2, perfProfile = 0)

        assertEquals(newStudioGlass, LiquidGlassManager.activeConfig)
        assertEquals(WidgetMaterial.SOLID, WidgetInstanceStore.get(sp, "w_solid_stay").material)
        assertEquals(WidgetMaterial.SOLID, WidgetInstanceStore.get(sp, "w_glass_to_solid").material)
        assertEquals(WidgetMaterial.LIQUID_GLASS, WidgetInstanceStore.get(sp, "w_converted_glass").material)
        assertEquals(
            WidgetMaterial.SOLID,
            WidgetCatalog.defaultMaterialFor("clock_0")
        )
    }

    @Test
    fun wallpaperStore_isLightWallpaper_detectsWhiteVsDarkAndNull() {
        val whiteBmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
        }
        val darkBmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(12, 18, 36))
        }
        assertTrue(WallpaperStore.isLightWallpaper(whiteBmp))
        assertFalse(WallpaperStore.isLightWallpaper(darkBmp))
        assertFalse(WallpaperStore.isLightWallpaper(null))
    }

    @Test
    fun searchWidgetConfig_persistenceMaterialIsolationAndResizeWork() {
        val wSp = context.getSharedPreferences("xos_search_widget_test", Context.MODE_PRIVATE)
        wSp.edit().clear().commit()

        val searchId = "search_bar_main"
        val customSearch = WidgetInstanceConfig(
            instanceId = searchId,
            customTitle = "Search XOS",
            accentHex = 0xFF38BDF8L,
            material = WidgetMaterial.SOLID,
            showVoiceIcon = false,
            showLensIcon = true
        )
        WidgetInstanceStore.save(wSp, customSearch)
        val loaded = WidgetInstanceStore.get(wSp, searchId)
        assertEquals("Search XOS", loaded.customTitle)
        assertFalse(loaded.showVoiceIcon)
        assertTrue(loaded.showLensIcon)
        assertEquals(WidgetMaterial.SOLID, loaded.material)

        // Updating Studio Glass must never mutate a SOLID search bar's material selection
        applyStudioGlassConfig(context, LiquidGlassPresets.ultraLens.copy(blurDp = 19f), presetIndex = 2, perfProfile = 0)
        assertEquals(WidgetMaterial.SOLID, WidgetInstanceStore.get(wSp, searchId).material)

        // Switching Search widget to Liquid Glass persists cleanly
        WidgetInstanceStore.setMaterial(wSp, searchId, WidgetMaterial.LIQUID_GLASS)
        assertEquals(WidgetMaterial.LIQUID_GLASS, WidgetInstanceStore.get(wSp, searchId).material)

        // Search widget cycleSize toggles 4x1 -> 3x1 -> 4x1
        val hSp = context.getSharedPreferences("xos_search_resize_test", Context.MODE_PRIVATE)
        hSp.edit().clear().commit()
        val st = HomeState(hSp)
        st.gridCols = 4
        val searchItem = HomeItem(searchId, IT.SEARCH, page = 0, col = 0, row = 2, w = 4, h = 1, data = "search")
        st.items.add(searchItem)
        st.cycleSize(searchItem)
        assertEquals(3, st.items.first { it.id == searchId }.w)
        assertEquals(1, st.items.first { it.id == searchId }.h)
        st.cycleSize(st.items.first { it.id == searchId })
        assertEquals(4, st.items.first { it.id == searchId }.w)
    }

    @Test
    fun homeStateLoad_normalizesLegacyXosPackageIdsToOwn() {
        val sp = context.getSharedPreferences("xos_legacy_norm_test", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val legacyJson = """
            [
              {"id":"a:com.xos20.launcher/settings:1","t":"APP","p":0,"c":0,"r":0,"w":1,"h":1,"d":"com.xos20.launcher/settings","k":[]},
              {"id":"f:1","t":"FOLDER","p":0,"c":1,"r":0,"w":1,"h":1,"d":"Tools","k":["com.xos20.launcher/calc","com.example.other/Main"]}
            ]
        """.trimIndent()
        val legacyDock = """["com.xos20.launcher/camera","com.whatsapp/Main"]"""
        sp.edit().putString("items", legacyJson).putString("dock", legacyDock).putInt("pages", 2).commit()

        val st = HomeState(sp)
        assertTrue(st.load())
        assertEquals(2, st.items.size)
        assertEquals("$OWN/settings", st.items[0].data)
        assertEquals("a:$OWN/settings:1", st.items[0].id)
        assertEquals(listOf("$OWN/calc", "com.example.other/Main"), st.items[1].kids)
        assertEquals(listOf("$OWN/camera", "com.whatsapp/Main"), st.dock.toList())
    }

    @Test
    fun adaptiveGeo_customColsOverridesDefaultSizeClassColumns() {
        val density = androidx.compose.ui.unit.Density(2f)
        val (_, cols4) = computeAdaptiveGeo(820, 1800, density, XosSizeClass.COMPACT, false, customCols = 4)
        val (_, cols5) = computeAdaptiveGeo(820, 1800, density, XosSizeClass.COMPACT, false, customCols = 5)
        assertEquals(4, cols4)
        assertEquals(5, cols5)
    }

    @Test
    fun xArenaPs5PosterMapping_mapsGenresCorrectly() {
        assertEquals(com.example.R.drawable.img_ps5_poster_racing, ps5PosterForGame("Asphalt 9", "com.gameloft.racing"))
        assertEquals(com.example.R.drawable.img_ps5_poster_fps, ps5PosterForGame("PUBG Mobile", "com.tencent.ig"))
        assertEquals(com.example.R.drawable.img_ps5_poster_esports, ps5PosterForGame("Wild Rift MOBA", "com.riotgames.wildrift"))
        assertEquals(com.example.R.drawable.img_ps5_poster_rpg, ps5PosterForGame("Genshin Impact", "com.miHoYo.GenshinImpact"))
    }

    @Test
    fun studioAndLockDefaults_matchCalibratedXosPresets() {
        val preset = LiquidGlassPresets.transparentAdaptive
        assertEquals(16f, preset.blurDp, 0.01f)
        assertEquals(12f, preset.strengthDp, 0.01f)
        assertTrue(preset.adaptive)
        assertFalse(preset.dark)

        val lockSp = context.getSharedPreferences("xos_lock_default_check", Context.MODE_PRIVATE)
        lockSp.edit().clear().commit()
        val defaultSnap = LockCustomSnapshot()
        val freshLockCfg = LockCustomConfig(lockSp)
        assertEquals(6, defaultSnap.clockStyle)
        assertEquals(14, defaultSnap.clockFontIndex)
        assertEquals(7, defaultSnap.clockAppearance)
        assertEquals(XosClockOptions.COLOR_AUTO_BW, defaultSnap.clockColorHex)
        assertFalse(defaultSnap.clockUse24Hour)
        assertTrue(defaultSnap.showLockWidgets)
        assertEquals(6, freshLockCfg.clockStyle)
        assertEquals(14, freshLockCfg.clockFontIndex)
        assertEquals(7, freshLockCfg.clockAppearance)
        assertTrue(freshLockCfg.showLockWidgets)
    }

    @Test
    fun clockTypographyAndOptions_includeReferenceStylesAnd14Fonts() {
        assertEquals(19, XosClockFonts.all.size)
        assertEquals(7, XosClockOptions.layoutNames.size)
        assertEquals(8, XosClockOptions.appearanceNames.size)
        assertEquals("XOS Tall Slab", XosClockFonts.get(0).name)
        assertEquals("XOS Tall Stretch", XosClockFonts.get(1).name)
        assertEquals("iOS SF Rounded", XosClockFonts.get(12).name)
        assertEquals("iOS SF Display", XosClockFonts.get(13).name)
        assertEquals("iOS Tall Soft", XosClockFonts.get(14).name)
        assertEquals("iOS Classic", XosClockOptions.layoutNames[3])
        assertEquals("iOS 26 Oversized", XosClockOptions.layoutNames[6])
        assertEquals("Liquid Glass", XosClockOptions.appearanceNames[7])
        assertNotNull(XosClockFonts.get(0).fontFamily)
        assertNotNull(XosClockFonts.get(1).fontFamily)
        assertNotNull(XosClockFonts.get(12).fontFamily)
        assertNotNull(XosClockFonts.get(13).fontFamily)
        assertNotNull(XosClockFonts.get(14).fontFamily)
        assertEquals(XosClockFonts.get(0), XosClockFonts.get(-5))
        assertEquals(XosClockFonts.get(18), XosClockFonts.get(99))
    }

    @Test
    fun lockCustomConfig_persistsAllExpandedClockFieldsCleanly() {
        val lockSp = context.getSharedPreferences("xos_lock_expanded_test", Context.MODE_PRIVATE)
        lockSp.edit().clear().commit()

        val lockCfg = LockCustomConfig(lockSp)
        val edited = LockCustomSnapshot(
            clockStyle = 1,
            clockFontIndex = 1,
            clockAppearance = 0,
            clockColorHex = 0xFFD9381EL,
            clockSecondaryColorHex = 0xFF0284C7L,
            clockLetterSpacingDelta = 0.04f,
            clockOutlineWidth = 4.2f,
            clockShadowIntensity = 0.75f,
            clockUse24Hour = false,
            clockShowSeconds = true,
            clockItalic = true,
            clockShowDayPill = false,
            datePosition = 2
        )
        lockCfg.applySnapshot(edited)

        val reloaded = LockCustomConfig(lockSp).snapshot()
        assertEquals(1, reloaded.clockStyle)
        assertEquals(1, reloaded.clockFontIndex)
        assertEquals(0, reloaded.clockAppearance)
        assertEquals(0xFFD9381EL, reloaded.clockColorHex)
        assertEquals(0xFF0284C7L, reloaded.clockSecondaryColorHex)
        assertEquals(0.04f, reloaded.clockLetterSpacingDelta, 0.001f)
        assertEquals(4.2f, reloaded.clockOutlineWidth, 0.01f)
        assertEquals(0.75f, reloaded.clockShadowIntensity, 0.01f)
        assertFalse(reloaded.clockUse24Hour)
        assertTrue(reloaded.clockShowSeconds)
        assertTrue(reloaded.clockItalic)
        assertFalse(reloaded.clockShowDayPill)
        assertEquals(2, reloaded.datePosition)
    }

    @Test
    fun liquidGlassAdaptiveContrast_switchesToDarkInkOnLightWallpaperAndStaysWhiteOnDark() {
        val lightPreset = LiquidGlassPresets.transparentAdaptive
        assertTrue(isGlassSurfaceLight(lightWallpaper = true, config = lightPreset))
        assertEquals(Color(0xFF0F172A), adaptiveGlassInk(lightWallpaper = true, config = lightPreset))
        assertEquals(Color(0xFF475569), adaptiveGlassSubInk(lightWallpaper = true, config = lightPreset))
        assertEquals(Color(0xFF0284C7), adaptiveGlassAccent(lightWallpaper = true, config = lightPreset))

        // On dark wallpaper or explicit dark frosted glass preset, ink switches to crisp white
        assertFalse(isGlassSurfaceLight(lightWallpaper = false, config = lightPreset))
        assertEquals(Color.White, adaptiveGlassInk(lightWallpaper = false, config = lightPreset))

        val darkPreset = LiquidGlassPresets.frostedGlass.copy(dark = true)
        assertFalse(isGlassSurfaceLight(lightWallpaper = true, config = darkPreset))
        assertEquals(Color.White, adaptiveGlassInk(lightWallpaper = true, config = darkPreset))
        assertEquals(Color(0xFF00E5FF), adaptiveGlassAccent(lightWallpaper = true, config = darkPreset))
    }

    @Test
    fun cfg_persistsExpandedHomeClockAndPersonalizationSettings() {
        val sp = context.getSharedPreferences("xos_cfg_personalize_test", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val cfg = Cfg(sp)
        cfg.clockStyle.set(2)
        cfg.clockFontIndex.set(8)
        cfg.clockAppearance.set(4)
        cfg.clockColorHex.set(0xFF1D4ED8L)
        cfg.clockSecondaryColorHex.set(0xFFF59E0BL)
        cfg.clockDatePos.set(3)
        cfg.clockUse24Hour.set(false)
        cfg.clockShowSeconds.set(true)
        cfg.clockItalic.set(true)
        cfg.clockShowDayPill.set(false)
        cfg.clockLetterSpacing.set(-0.02f)
        cfg.clockOutlineWidth.set(3.8f)
        cfg.clockShadowIntensity.set(0.65f)
        cfg.iconCornerRadius.set(26)
        cfg.badgeColorMode.set(3)

        val reloaded = Cfg(sp)
        assertEquals(2, reloaded.clockStyle.v)
        assertEquals(8, reloaded.clockFontIndex.v)
        assertEquals(4, reloaded.clockAppearance.v)
        assertEquals(0xFF1D4ED8L, reloaded.clockColorHex.v)
        assertEquals(0xFFF59E0BL, reloaded.clockSecondaryColorHex.v)
        assertEquals(3, reloaded.clockDatePos.v)
        assertFalse(reloaded.clockUse24Hour.v)
        assertTrue(reloaded.clockShowSeconds.v)
        assertTrue(reloaded.clockItalic.v)
        assertFalse(reloaded.clockShowDayPill.v)
        assertEquals(-0.02f, reloaded.clockLetterSpacing.v, 0.001f)
        assertEquals(3.8f, reloaded.clockOutlineWidth.v, 0.01f)
        assertEquals(0.65f, reloaded.clockShadowIntensity.v, 0.01f)
        assertEquals(26, reloaded.iconCornerRadius.v)
        assertEquals(3, reloaded.badgeColorMode.v)
        assertEquals(Color(0xFF0284C7), badgeColorForMode(1))
        assertEquals(Color(0xFF10B981), badgeColorForMode(2))
        assertEquals(Color(0xFFF59E0B), badgeColorForMode(reloaded.badgeColorMode.v))
    }

    @Test
    fun intelligentSegmentation_whiteStudioWallpaperWithNeutralFloorIsolatesSubjectCleanly() {
        val w = 220
        val h = 220
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = (x - 110) / 56f
                val dy = (y - 118) / 34f
                val inSubjectBody = dx * dx + dy * dy <= 1f
                val inRoof = (x in 76..144) && (y in 76..102)
                val inFloorShadow = (y in 152..172) && (x in 52..168)
                pixels[y * w + x] = when {
                    inRoof -> 0xFF0F172A.toInt()       // Dark cabin
                    inSubjectBody -> 0xFF1D4ED8.toInt() // Bugatti Cobalt Blue body
                    inFloorShadow -> 0xFFD6DBE2.toInt() // Neutral studio floor shadow on white backdrop
                    else -> 0xFFF8FAFC.toInt()          // White studio background
                }
            }
        }
        val src = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        val cutout = IntelligentSegmentation.extractCutoutFallbackForTest(src)

        val bodyAlpha = android.graphics.Color.alpha(cutout.getPixel(110, 118))
        val roofAlpha = android.graphics.Color.alpha(cutout.getPixel(110, 88))
        val topCornerAlpha = android.graphics.Color.alpha(cutout.getPixel(12, 12))
        val bottomCornerAlpha = android.graphics.Color.alpha(cutout.getPixel(12, 206))

        assertTrue("Subject body should remain opaque, got $bodyAlpha", bodyAlpha > 200)
        assertTrue("Subject roof should remain opaque, got $roofAlpha", roofAlpha > 200)
        assertEquals("White studio top corner must be transparent", 0, topCornerAlpha)
        assertEquals("White studio bottom corner must be transparent", 0, bottomCornerAlpha)
    }

    @Test
    fun depthEngine_defaultsToBatteryOptimalStaticDepthAndPersistsParticleToggle() {
        val sp = context.getSharedPreferences("xos_depth_perf_test", Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val engine = XosDepthEngine(sp)
        assertEquals(LiveWallpaperType.STATIC_DEPTH, engine.liveWallpaperType)

        engine.updateLiveWallpaperType(LiveWallpaperType.PARTICLE_SHADER)
        assertEquals(LiveWallpaperType.PARTICLE_SHADER, engine.liveWallpaperType)

        val reloaded = XosDepthEngine(sp)
        assertEquals(LiveWallpaperType.PARTICLE_SHADER, reloaded.liveWallpaperType)

        reloaded.updateLiveWallpaperType(LiveWallpaperType.STATIC_DEPTH)
        assertEquals(LiveWallpaperType.STATIC_DEPTH, XosDepthEngine(sp).liveWallpaperType)
    }

    @Test
    fun textColorSelector_autoBlackWhiteByBackgroundAndPersistenceWork() {
        // Mode 0 = Auto (Black on light BG, White on dark BG)
        assertEquals(Color(0xFF0A0D14), resolveAutoBlackWhiteInk(isLightBg = true, mode = 0))
        assertEquals(Color.White, resolveAutoBlackWhiteInk(isLightBg = false, mode = 0))

        // Mode 1 = Forced Black regardless of BG
        assertEquals(Color(0xFF0A0D14), resolveAutoBlackWhiteInk(isLightBg = true, mode = 1))
        assertEquals(Color(0xFF0A0D14), resolveAutoBlackWhiteInk(isLightBg = false, mode = 1))

        // Mode 2 = Forced White regardless of BG
        assertEquals(Color.White, resolveAutoBlackWhiteInk(isLightBg = true, mode = 2))
        assertEquals(Color.White, resolveAutoBlackWhiteInk(isLightBg = false, mode = 2))

        // Persistence on Cfg and LockCustomConfig
        val homeSp = context.getSharedPreferences("xos_text_color_mode_home_test", Context.MODE_PRIVATE)
        homeSp.edit().clear().commit()
        val cfg = Cfg(homeSp)
        assertEquals(0, cfg.textColorMode.v)
        assertEquals(XosClockOptions.COLOR_AUTO_BW, cfg.clockColorHex.v)
        cfg.textColorMode.set(1)
        assertEquals(1, Cfg(homeSp).textColorMode.v)

        val lockSp = context.getSharedPreferences("xos_text_color_mode_lock_test", Context.MODE_PRIVATE)
        lockSp.edit().clear().commit()
        val lockCfg = LockCustomConfig(lockSp)
        assertEquals(0, lockCfg.textColorMode)
        lockCfg.applySnapshot(lockCfg.snapshot().copy(textColorMode = 2))
        assertEquals(2, LockCustomConfig(lockSp).textColorMode)
    }

    @Test
    fun liquidGlass_singleColorBackdropSeparationAndZoneLuminanceWork() {
        val pureWhite = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
        }
        val pureBlack = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLACK)
        }
        val textured = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        for (y in 0 until 48) {
            for (x in 0 until 48) {
                val c = if (((x / 6) + (y / 6)) % 2 == 0) android.graphics.Color.RED else android.graphics.Color.BLUE
                textured.setPixel(x, y, c)
            }
        }

        val whiteStats = analyzeBitmapRegionStats(pureWhite, 0, 0, 48, 48)
        val blackStats = analyzeBitmapRegionStats(pureBlack, 0, 0, 48, 48)
        val texStats = analyzeBitmapRegionStats(textured, 0, 0, 48, 48)

        assertTrue("Pure white luminance must be > 0.95", whiteStats.luminance > 0.95f)
        assertTrue("Pure white uniformity must be > 0.95", whiteStats.uniformity > 0.95f)
        assertTrue("Pure black luminance must be < 0.05", blackStats.luminance < 0.05f)
        assertTrue("Pure black uniformity must be > 0.95", blackStats.uniformity > 0.95f)
        assertTrue("Richly textured image uniformity must be < 0.3", texStats.uniformity < 0.3f)

        val (whiteTop, whiteBot) = computeSingleColorGlassVeil(
            luminance = whiteStats.luminance,
            uniformity = whiteStats.uniformity,
            darkGlass = false,
            opacity = 0.85f
        )
        assertTrue("Pure white BG must receive non-trivial optical separation tint", whiteBot.alpha >= 0.35f)
        assertTrue("Pure white BG glass tint should shift cool-slate below white", whiteTop.red < 0.92f)

        val (blackTop, _) = computeSingleColorGlassVeil(
            luminance = blackStats.luminance,
            uniformity = blackStats.uniformity,
            darkGlass = false,
            opacity = 0.85f
        )
        assertTrue("Pure black BG must receive luminous optical separation mist", blackTop.alpha >= 0.30f)

        // Split wallpaper (white top half, dark bottom half) -> topBarLight=true, dockLight=false
        val splitBmp = Bitmap.createBitmap(48, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            val c = if (y < 32) android.graphics.Color.WHITE else android.graphics.Color.rgb(10, 14, 24)
            for (x in 0 until 48) splitBmp.setPixel(x, y, c)
        }
        val zones = WallpaperStore.analyzeZones(splitBmp)
        assertTrue("Top status bar over white half should be light", zones.topBarLight)
        assertTrue("Clock area over white half should be light", zones.clockLight)
        assertFalse("Bottom dock over dark half should be dark", zones.dockLight)
    }

    @Test
    fun iosLockScreen_showLockWidgetsAndIosFontTogglesPersistCleanly() {
        val lockSp = context.getSharedPreferences("xos_ios_lock_widgets_test", Context.MODE_PRIVATE)
        lockSp.edit().clear().commit()

        val lockCfg = LockCustomConfig(lockSp)
        assertTrue(lockCfg.showLockWidgets)
        assertEquals("iOS Tall Soft", XosClockFonts.get(lockCfg.clockFontIndex).name)

        lockCfg.applySnapshot(
            lockCfg.snapshot().copy(
                clockFontIndex = 12, // iOS SF Rounded
                clockAppearance = 0,
                showLockWidgets = false
            )
        )
        val reloaded = LockCustomConfig(lockSp)
        assertEquals(12, reloaded.clockFontIndex)
        assertEquals("iOS SF Rounded", XosClockFonts.get(reloaded.clockFontIndex).name)
        assertEquals(0, reloaded.clockAppearance)
        assertFalse(reloaded.showLockWidgets)
    }

    @Test
    fun darkHudGlass_blurCacheAndPerfProfile_preserveContrastAndState() {
        // Light Studio preset (white tint) must adapt to dark obsidian glass for XArena/HUD surfaces
        val lightPreset = LiquidGlassPresets.transparentAdaptive
        val darkHud = lightPreset.forDarkHud()
        assertTrue(darkHud.dark)
        assertFalse(darkHud.adaptive)
        assertEquals(lightPreset.blurDp, darkHud.blurDp, 0.01f)
        assertEquals(lightPreset.strengthDp, darkHud.strengthDp, 0.01f)
        assertTrue("Dark HUD tint must stay dark so white HUD text is legible", darkHud.tint.red < 0.25f && darkHud.tint.green < 0.25f)

        // WallpaperStore.blur caches output per source + scale + radius
        val sample = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(30, 80, 140))
        }
        val b1 = WallpaperStore.blur(sample, scale = 8, r = 4)
        val b2 = WallpaperStore.blur(sample, scale = 8, r = 4)
        val b3 = WallpaperStore.blur(sample, scale = 10, r = 3)
        assertTrue("Repeated blur call with identical params should hit cache", b1 === b2)
        assertFalse("Distinct scale/radius should produce separate blurred bitmap", b1 === b3)

        // updatePerfProfile + Cfg personalization persistence
        val glassSp = context.getSharedPreferences("xos_perf_prof_test", Context.MODE_PRIVATE)
        glassSp.edit().clear().commit()
        LiquidGlassManager.updatePerfProfile(1, glassSp)
        assertEquals(1, LiquidGlassManager.activePerfProfile)
        assertFalse(LiquidGlassPerformance.adaptiveEnabled)
        LiquidGlassManager.updatePerfProfile(3, glassSp)
        assertEquals(3, LiquidGlassManager.activePerfProfile)
        assertTrue(LiquidGlassPerformance.adaptiveEnabled)

        val cfgSp = context.getSharedPreferences("xos_cfg_perf_test", Context.MODE_PRIVATE)
        cfgSp.edit().clear().commit()
        val cfg = Cfg(cfgSp)
        cfg.animSpeed.set(0)
        cfg.perfProfile.set(2)
        cfg.showHomeDepthClock.set(false)
        val reloaded = Cfg(cfgSp)
        assertEquals(0, reloaded.animSpeed.v)
        assertEquals(2, reloaded.perfProfile.v)
        assertFalse(reloaded.showHomeDepthClock.v)
    }

    @Test
    fun smartChargingPalette_contrastAndThemePersistence_work() {
        val glassSp = context.getSharedPreferences("xos_charging_theme_test", Context.MODE_PRIVATE)
        glassSp.edit().clear().commit()

        val theme = ExtractedWallpaperTheme(
            swatches = listOf(0xFF7C3AED.toInt(), 0xFFF43F5E.toInt()),
            accentArgb = 0xFF7C3AED.toInt(),
            glassTintArgb = 0x267C3AED,
            name = "Nebula Violet"
        )
        XosWallpaperThemeEngine.applyThemeToLiquidGlass(theme, glassSp)
        assertEquals(0xFF7C3AED.toInt(), XosWallpaperThemeEngine.activeThemeAccentArgb)
        assertEquals(0xFFF43F5E.toInt(), XosWallpaperThemeEngine.activeThemeSecondaryArgb)

        // Reset in-memory state and reload from SharedPreferences
        XosWallpaperThemeEngine.loadSavedTheme(glassSp)
        assertEquals(0xFF7C3AED.toInt(), XosWallpaperThemeEngine.activeThemeAccentArgb)

        // On pure white / light wallpaper, Smart AI charging must NEVER use white text or invisible white ring accent
        val lightSmart = resolveChargingVisualPalette(
            chargingMode = XosChargingMode.SMART,
            lightBackground = true,
            themeAccent = Color.White, // worst-case white input
            themeSecondary = Color(0xFFF43F5E)
        )
        assertEquals(Color(0xFF0F172A), lightSmart.textInk)
        assertTrue("Smart ring primary must not be near-white on light BG", lightSmart.primary.red < 0.7f || lightSmart.primary.green < 0.7f)
        assertTrue("Dust particle secondary must preserve themed hue with strong contrast", lightSmart.secondary.green < 0.65f)
        assertTrue("Badge text must stay readable against light background", lightSmart.badgeText != Color.White)

        // On dark wallpaper, text stays crisp White while using vivid AI theme ring
        val darkSmart = resolveChargingVisualPalette(
            chargingMode = XosChargingMode.SMART,
            lightBackground = false,
            themeAccent = Color(XosWallpaperThemeEngine.activeThemeAccentArgb),
            themeSecondary = Color(XosWallpaperThemeEngine.activeThemeSecondaryArgb)
        )
        assertEquals(Color.White, darkSmart.textInk)
        assertEquals(Color.White, darkSmart.sparkCore)
    }

    @Test
    fun panelController_swipeSideTransitionsAndSettingsDeXModeWork() {
        val panel = PanelController()
        assertEquals(PanelSide.Notifications, panel.side)

        panel.begin(PanelSide.ControlCenter)
        assertEquals(PanelSide.ControlCenter, panel.side)

        // Swiping back to Notifications via PanelSide enum ordinal sync
        panel.switchSide(PanelSide.entries[0])
        assertEquals(PanelSide.Notifications, panel.side)

        panel.switchSide(PanelSide.entries[1])
        assertEquals(PanelSide.ControlCenter, panel.side)

        // DeX mode switching lives in Settings via Cfg.launcherMode (0=Auto, 1=Mobile, 2=Tablet, 3=DeX)
        val cfgSp = context.getSharedPreferences("xos_dex_settings_test", Context.MODE_PRIVATE)
        cfgSp.edit().clear().commit()
        val cfg = Cfg(cfgSp)
        assertEquals(0, cfg.launcherMode.v)
        cfg.launcherMode.set(3)
        cfg.dexBarStyle.set(1)

        val reloaded = Cfg(cfgSp)
        assertEquals(3, reloaded.launcherMode.v)
        assertEquals(1, reloaded.dexBarStyle.v)
    }

    @Test
    fun xosAdaptiveDefaultGlass_andLockPinUnlockMode_workAsExpected() {
        val glassSp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        glassSp.edit().clear().commit()

        LiquidGlassManager.init(context)
        assertEquals(LiquidGlassPresets.DEFAULT_PRESET_INDEX, LiquidGlassManager.activePresetIndex)
        assertEquals("iOS", LiquidGlassPresets.all[LiquidGlassManager.activePresetIndex].first)
        assertFalse("Factory default iOS must never force dark glass", LiquidGlassManager.activeConfig.dark)
        assertTrue("Factory default iOS must enable adaptive backdrop separation", LiquidGlassManager.activeConfig.adaptive)

        // Selecting Dark Glass explicitly enables dark mode; switching back clears it
        applyStudioGlassConfig(context, LiquidGlassPresets.darkGlass, presetIndex = 1, perfProfile = 3)
        assertTrue(LiquidGlassManager.activeConfig.dark)
        applyStudioGlassConfig(context, LiquidGlassPresets.xosAdaptive, presetIndex = LiquidGlassPresets.DEFAULT_PRESET_INDEX, perfProfile = 3)
        assertFalse(LiquidGlassManager.activeConfig.dark)

        // Dynamic Bar must stay solid black with zero gradient/blur/specular/fluid optics
        assertEquals(Color.Black, Glass.DynamicBar.tint)
        assertEquals(0f, Glass.DynamicBar.blurDp, 0.01f)
        assertEquals(0f, Glass.DynamicBar.specAlpha, 0.01f)
        assertEquals(0f, Glass.DynamicBar.fluid, 0.01f)
        assertTrue(Glass.DynamicBar.dark)

        // Lock PIN unlock mode defaults to enabled (with default PIN 1234) and persists Swipe Only toggle
        val cfgSp = context.getSharedPreferences("xos_lock_pin_mode_test", Context.MODE_PRIVATE)
        cfgSp.edit().clear().commit()
        val cfg = Cfg(cfgSp)
        assertTrue("PIN unlock mode should default ON so swipe-up opens iOS PIN input", cfg.lockPinEnabled.v)
        cfg.lockPinEnabled.set(false)
        assertFalse(Cfg(cfgSp).lockPinEnabled.v)

        val secSp = context.getSharedPreferences("xos_sec_pin_verify_test", Context.MODE_PRIVATE)
        secSp.edit().clear().commit()
        val sec = XosLockSecurityManager(secSp)
        assertTrue(sec.hasPinSet())
        assertTrue(sec.verifyPin("1234"))
    }

    @Test
    fun controlCentreRedesign_thinWhiteRim_andThreeModeColorThemeWork() = runBlocking {
        val glassSp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        glassSp.edit().clear().commit()

        // 1. Thin White Rim defaults ON and persists toggling OFF/ON across LiquidGlassManager.init
        LiquidGlassManager.init(context)
        assertTrue("Thin white rim light should default ON", LiquidGlassManager.thinWhiteRimEnabled)
        LiquidGlassManager.updateThinWhiteRim(false, glassSp)
        assertFalse(LiquidGlassManager.thinWhiteRimEnabled)
        LiquidGlassManager.init(context)
        assertFalse("Thin white rim OFF preference must persist", LiquidGlassManager.thinWhiteRimEnabled)
        LiquidGlassManager.updateThinWhiteRim(true, glassSp)
        assertTrue(LiquidGlassManager.thinWhiteRimEnabled)

        // 2. 3-Mode Color Chooser persists Wallpaper AI (0), Image AI (1), and Manual Color (2)
        val lockSp = context.getSharedPreferences("xos_lock_prefs_3mode_test", Context.MODE_PRIVATE)
        lockSp.edit().clear().commit()
        val lockCfg = LockCustomConfig(lockSp)

        val customArt = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(255, 64, 128))
        }
        val songPalette = XosWallpaperThemeEngine.extractThemeFromBitmap(customArt)
        assertTrue("Song thumbnail AI extraction must produce color swatches", songPalette.swatches.isNotEmpty())

        XosWallpaperThemeEngine.applyManualColorTheme(
            primaryArgb = 0xFF00E5FF.toInt(),
            secondaryArgb = 0xFFA855F7.toInt(),
            name = "Manual Cyan-Violet",
            sp = glassSp,
            lockConfig = lockCfg,
            sourceMode = 2
        )
        assertEquals(2, XosWallpaperThemeEngine.activeThemeMode)
        assertEquals(0xFF00E5FF.toInt(), XosWallpaperThemeEngine.activeThemeAccentArgb)
        assertEquals(0xFFA855F7.toInt(), XosWallpaperThemeEngine.activeThemeSecondaryArgb)

        // Reset active state & reload from SharedPreferences
        XosWallpaperThemeEngine.loadSavedTheme(glassSp)
        assertEquals(2, XosWallpaperThemeEngine.activeThemeMode)
        assertEquals("Manual Cyan-Violet", XosWallpaperThemeEngine.activeThemeName)

        // 3. Control Centre Redmi-style tiles & vivid active icon colors (including Jarvis tile)
        assertEquals(15, DEFAULT_ACTIVE_CC_IDS.size)
        assertTrue("jarvis" in DEFAULT_ACTIVE_CC_IDS)
        val allIds = ALL_CC_TILES.map { it.id }.toSet()
        assertTrue("All default active Control Centre tiles must exist in ALL_CC_TILES", DEFAULT_ACTIVE_CC_IDS.all { it in allIds })
        assertEquals(Color(0xFF0A84FF), ccTileActiveColor("bt"))
        assertEquals(Color(0xFFF59E0B), ccTileActiveColor("battery"))
    }
}


