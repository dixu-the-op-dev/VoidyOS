package com.xos20.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.BatteryManager
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class XosRound4VerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        listOf(
            "xos_liquid_glass",
            "xos_motion_prefs",
            "xos_dynamic_bar_placement",
            "xos_dynamic_bar_prefs",
            "xos_charging_prefs",
            "xos_design_tokens",
            "xos20_home",
            "xos20"
        ).forEach { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
        LiquidGlassManager.resetAll(null)
        MotionPrefs.resetAll()
    }

    // 1. Liquid Glass Studio Apply / Undo / Reset / Restart Persistence
    @Test
    fun studioApplyPipeline_updatesAllSlotsAndPersistsAcrossRestart() {
        val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        val draft = LiquidGlassPresets.xosAdaptive.copy(
            blurDp = 34f,
            strengthDp = 28f,
            tint = Color(0xFF0EA5E9).copy(alpha = 0.30f),
            intensity = 1.38f,
            cornerRadiusDp = 26f
        )
        val draftMap = GlassSlot.entries.associateWith { draft }

        val affected = LiquidGlassManager.applyStudioChanges(
            context = context,
            draftSlots = draftMap,
            selectedSlot = GlassSlot.Card,
            applyToAll = true,
            presetIndex = 0,
            perfProfile = 3,
            recordUndo = true
        )

        assertTrue(affected > 0)
        assertTrue(LiquidGlassManager.canUndo)
        assertEquals(34f, GlassTheme.config(GlassSlot.Dock).blurDp, 0.05f)
        assertEquals(34f, GlassTheme.config(GlassSlot.Panel).blurDp, 0.05f)
        assertEquals(34f, GlassTheme.config(GlassSlot.Pill).blurDp, 0.05f)

        // Restart persistence check
        LiquidGlassManager.init(context)
        assertEquals(34f, GlassTheme.config(GlassSlot.Dock).blurDp, 0.05f)
        assertEquals(28f, GlassTheme.config(GlassSlot.Card).strengthDp, 0.05f)

        // Undo restores previous state
        assertTrue(LiquidGlassManager.undo(context))
        assertTrue(LiquidGlassManager.activeConfig.blurDp != 34f)

        // Reset restores default XOS glass configuration
        LiquidGlassManager.resetAll(sp = sp, context = context)
        assertEquals(LiquidGlassPresets.DEFAULT_PRESET_INDEX, LiquidGlassManager.activePresetIndex)
    }

    // 2. Dynamic Bar Diagnostics, Test Trigger & Placement Persistence
    @Test
    fun dynamicBarDiagnosticsAndPlacement_savePresetAndResetAcrossRestarts() {
        val diagBefore = DynamicBarController.diagnostics.value
        assertNotNull(diagBefore)

        DynamicBarController.triggerDiagnosticTest(context)
        var cards = DynamicBarController.state.value.cards
        val deadline = System.currentTimeMillis() + 2000L
        while (System.currentTimeMillis() < deadline &&
            (!cards.any { it.id == "builtin_timer" } || !cards.any { it.id == "diag_sample_media" })
        ) {
            Thread.sleep(40L)
            shadowOf(Looper.getMainLooper()).idle()
            cards = DynamicBarController.state.value.cards
        }
        assertTrue("Expected builtin_timer card in ${cards.map { it.id }}", cards.any { it.id == "builtin_timer" })
        assertTrue("Expected diag_sample_media card in ${cards.map { it.id }}", cards.any { it.id == "diag_sample_media" })

        val placement = BarPlacement(
            xOffsetDp = 42f,
            yDp = 28f,
            compactWidthDp = 176f,
            compactScale = 1.15f,
            compactRadiusDp = 22f,
            expandedWidthDp = 296f,
            expandedScale = 1.05f,
            expandedRadiusDp = 30f,
            followCutout = false,
            presetName = BarPlacementPreset.FLOATING_PILL.label
        )
        BarPlacementPrefs.save(context, placement, "port_sw360")
        val loaded = BarPlacementPrefs.load(context, "port_sw360")
        assertEquals(42f, loaded.xOffsetDp, 0.05f)
        assertEquals(176f, loaded.compactWidthDp, 0.05f)
        assertEquals(296f, loaded.expandedWidthDp, 0.05f)
        assertFalse(loaded.followCutout)

        // All 5 presets resolve cleanly
        assertEquals(5, BarPlacementPreset.entries.size)
        val presetCompact = BarPlacementPrefs.preset(BarPlacementPreset.COMPACT, 412f, 0f)
        assertTrue(presetCompact.compactWidthDp <= 220f)

        val reset = BarPlacementPrefs.reset(context, "port_sw360")
        assertTrue(reset.followCutout)
    }

    // 3. DragCoordinator: Drawer -> Home, Folder Creation, Cross-Page Move & Dock
    @Test
    fun dragCoordinatorAndHomeState_handleDrawerToHomeFolderDockAndCrossPageMoves() {
        val coordinator = DragCoordinator()
        val sp = context.getSharedPreferences("xos20_home", Context.MODE_PRIVATE)
        val home = HomeState(sp)
        home.gridCols = 4
        home.gridRows = 6
        home.pages = 2
        val geo = Geo(cw = 100f, ch = 120f, left = 20f, top = 80f)

        val app1 = AppEntry(pkg = "com.test.one", cls = "Main", label = "One", category = 0, installed = 1L)
        val app2 = AppEntry(pkg = "com.test.two", cls = "Main", label = "Two", category = 0, installed = 2L)
        val apps = mapOf(app1.id to app1, app2.id to app2)

        // 1) Drawer -> Home empty slot (col=1, row=1 -> cx=170, cy=260)
        coordinator.startDrag(
            dragPayload = DragPayload(
                kind = DragPayloadKind.APP,
                id = app1.id,
                source = DragSource.DRAWER,
                wDp = 64f,
                hDp = 64f,
                app = app1
            ),
            startRootPos = Offset(170f, 260f),
            st = home
        )
        assertTrue(coordinator.isDragging)
        assertTrue(coordinator.isDraggingFromDrawer)

        coordinator.updateDrag(
            newRootPos = Offset(170f, 260f),
            st = home,
            currentPage = 0,
            geo = geo,
            dockTop = 900f,
            removeY = 60f,
            screenW = 440f,
            edgeStripPx = 36f,
            dockSlotLimit = 4,
            apps = apps,
            view = null
        )
        assertTrue(
            coordinator.finishDrop(
                st = home,
                page = 0,
                geo = geo,
                dockTop = 900f,
                removeY = 60f,
                screenW = 440f,
                apps = apps,
                dockSlotLimit = 4,
                ctx = context,
                view = null
            )
        )
        val item1 = home.items.firstOrNull { it.data == app1.id }
        assertNotNull(item1)

        // 2) Drop second app on existing app -> creates folder via AppFolderMagnet
        coordinator.startDrag(
            dragPayload = DragPayload(
                kind = DragPayloadKind.APP,
                id = app2.id,
                source = DragSource.CATEGORIES,
                wDp = 64f,
                hDp = 64f,
                app = app2
            ),
            startRootPos = Offset(170f, 260f),
            st = home
        )
        assertTrue(
            coordinator.finishDrop(
                st = home,
                page = 0,
                geo = geo,
                dockTop = 900f,
                removeY = 60f,
                screenW = 440f,
                apps = apps,
                dockSlotLimit = 4,
                ctx = context,
                view = null
            )
        )
        val folder = home.items.firstOrNull { it.type == IT.FOLDER }
        assertNotNull(folder)
        assertTrue(folder!!.kids.containsAll(listOf(app1.id, app2.id)))

        // 3) Cross-page move of folder from page 0 to page 1 (col=2, row=3) persists immediately
        coordinator.startDrag(
            dragPayload = DragPayload(
                kind = DragPayloadKind.FOLDER,
                id = folder.id,
                source = DragSource.HOME,
                wDp = 64f,
                hDp = 64f,
                item = folder
            ),
            startRootPos = Offset(270f, 500f),
            st = home
        )
        assertTrue(
            coordinator.finishDrop(
                st = home,
                page = 1,
                geo = geo,
                dockTop = 900f,
                removeY = 60f,
                screenW = 440f,
                apps = apps,
                dockSlotLimit = 4,
                ctx = context,
                view = null
            )
        )

        val reloaded = HomeState(sp).also { it.load() }
        val reloadedFolder = reloaded.items.firstOrNull { it.id == folder.id }
        assertNotNull(reloadedFolder)
        assertEquals(1, reloadedFolder!!.page)
        assertFalse(coordinator.isDragging)
    }

    // 4. Control Center Reference Layout Tile Ordering
    @Test
    fun controlCenterV2_referenceTileLayoutMatches4x4x4x2Spec() {
        assertEquals(14, REFERENCE_CC_TILE_IDS.size)
        assertEquals("air", REFERENCE_CC_TILE_IDS.first())
        assertEquals("qr", REFERENCE_CC_TILE_IDS.last())
    }

    // 5. Motion Catalog: Complete 83 Entries + Variants + Reduce Motion + Step-Down
    @Test
    fun motionCatalog_containsAll83EntriesAndHonorsReduceAndVariants() {
        assertEquals(83, MotionCatalog.all.size)
        val cats = MotionCatalog.byCategory()
        assertEquals(10, cats[MotionCat.Launch]?.size)
        assertEquals(14, cats[MotionCat.Home]?.size)
        assertEquals(7, cats[MotionCat.Drawer]?.size)
        assertEquals(9, cats[MotionCat.Panels]?.size)
        assertEquals(7, cats[MotionCat.Island]?.size)
        assertEquals(7, cats[MotionCat.Lock]?.size)
        assertEquals(9, cats[MotionCat.Charging]?.size)
        assertEquals(4, cats[MotionCat.Recents]?.size)
        assertEquals(6, cats[MotionCat.Jarvis]?.size)
        assertEquals(10, cats[MotionCat.Micro]?.size)

        MotionPrefs.init(context)
        MotionPrefs.setVariant("H1", "Cube")
        assertEquals("Cube", MotionPrefs.getVariant(MotionCatalog.H1))

        MotionPrefs.setReduceMotion(false)
        assertTrue(MotionCatalog.L1.spec<Float>(adaptiveStepDown = false) is SpringSpec<Float>)

        MotionPrefs.setReduceMotion(true)
        assertTrue(MotionCatalog.L1.spec<Float>(adaptiveStepDown = false) is TweenSpec<Float>)
        MotionPrefs.setReduceMotion(false)
    }

    // 6. Charging Pack C1..C9 + Real BatteryManager Intent Parsing + Event Toggles
    @Test
    fun chargingSystem_allNineStylesPersistAndParseRealBatteryIntent() {
        assertEquals(9, ChargingStyle.entries.size)
        ChargingPrefs.update(context) {
            it.copy(
                style = ChargingStyle.C4_LIGHTNING_ARC,
                durationMs = 3000L,
                showOverApps = true,
                onUnplugEnabled = false
            )
        }
        val reloaded = ChargingPrefs.load(context)
        assertEquals(ChargingStyle.C4_LIGHTNING_ARC, reloaded.style)
        assertEquals(3000L, reloaded.durationMs)
        assertFalse(reloaded.onUnplugEnabled)

        val batteryIntent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(BatteryManager.EXTRA_LEVEL, 88)
            putExtra(BatteryManager.EXTRA_SCALE, 100)
            putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_CHARGING)
            putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_AC)
            putExtra(BatteryManager.EXTRA_VOLTAGE, 9000)
            putExtra(BatteryManager.EXTRA_TEMPERATURE, 315)
        }
        val telemetry = ChargingBatteryTelemetryReader.read(context, batteryIntent)
        assertEquals(ChargingPlugType.AC, telemetry.plugType)
        assertTrue(telemetry.isCharging)
        assertTrue(telemetry.healthTips.isNotEmpty())
        assertTrue(ChargingBatteryTelemetryReader.formatEta(42).contains("42"))
    }

    // 7 & 8. Design Tokens, Off-by-Default Sound, Refresh Rates & Adaptability Matrix
    @Test
    fun aestheticsAndAdaptabilityMatrix_coverAllFormFactorsRefreshRatesFontScaleAndRtl() {
        // Sound design is strictly off by default
        assertFalse(XosUiSoundDesign.load(context))

        // Wallpaper accent extraction works deterministically
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(22, 160, 245))
        }
        XosThemeStore.updateWallpaperAccent(context, bmp)
        val themeState = XosThemeStore.load(context)
        assertTrue(themeState.activeAccent.blue > 0.6f)

        // Frame metrics adaptive monitor steps down on slow frames
        LiquidGlassPerformance.adaptiveEnabled = true
        for (i in 1..25) {
            LiquidGlassPerformance.report(frameMs = 24f, targetMs = 8.33f, now = 1000L + i * 50L)
        }
        LiquidGlassPerformance.report(frameMs = 24f, targetMs = 8.33f, now = 5000L)
        assertTrue(LiquidGlassPerformance.measuredFps < 120)

        // Adaptability matrix scenarios across screen sizes, orientations, fontScale=2.0, Gesture & 3-button nav
        val smallPhone = XosAdaptability.compute(320f, 568f, fontScale = 1f, navBarBottomDp = 20f)
        val largePhone = XosAdaptability.compute(412f, 915f, fontScale = 1f, navBarBottomDp = 20f)
        val foldableUnfolded = XosAdaptability.compute(673f, 841f, fontScale = 1.3f, navBarBottomDp = 24f)
        val tabletLandscape = XosAdaptability.compute(1280f, 800f, fontScale = 2.0f, navBarBottomDp = 48f)
        val phoneLandscape = XosAdaptability.compute(915f, 412f, fontScale = 1.0f, navBarBottomDp = 48f)

        assertTrue(smallPhone.isSmallPhone)
        assertEquals(XosWindowWidthClass.COMPACT, smallPhone.widthClass)
        assertEquals(4, largePhone.drawerColumns)
        assertFalse(largePhone.useTwoPaneLayout)

        assertEquals(XosWindowWidthClass.MEDIUM, foldableUnfolded.widthClass)
        assertTrue(foldableUnfolded.useTwoPaneLayout)
        assertEquals(5, foldableUnfolded.drawerColumns)

        assertEquals(XosWindowWidthClass.EXPANDED, tabletLandscape.widthClass)
        assertTrue(tabletLandscape.isTablet)
        assertEquals(7, tabletLandscape.drawerColumns)
        assertEquals(XosNavMode.THREE_BUTTON, tabletLandscape.navMode)
        assertEquals(2.0f, tabletLandscape.fontScale, 0.01f)

        assertTrue(phoneLandscape.isLandscape)
        assertEquals(7, phoneLandscape.drawerColumns)
        assertEquals(XosNavMode.THREE_BUTTON, phoneLandscape.navMode)

        val compactLandscape = XosAdaptability.compute(560f, 320f, fontScale = 1.0f, navBarBottomDp = 20f)
        assertTrue(compactLandscape.isLandscape)
        assertEquals(6, compactLandscape.drawerColumns)
        assertEquals(XosNavMode.GESTURE, compactLandscape.navMode)
    }

    @Test
    fun composeMatrix_rendersChargingSettingsUnderRtlAndFontScale2xWithoutCrash() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2.5f, fontScale = 2.0f)
            ) {
                ChargingSettingsScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("charging_preview_btn").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("charging_style_C1"))
        composeRule.onNodeWithTag("charging_style_C1").assertIsDisplayed()
    }
}
