package com.xos20.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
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
class HomeStateStabilityTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("test_home_stability", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun reconcile_neverWipesItemsWhenScanIsEmptyOrBuiltinOnly() {
        val sp = context.getSharedPreferences("test_home_stability", Context.MODE_PRIVATE)
        val home = HomeState(sp)
        val appA = AppEntry("com.example.whatsapp", "Main", "WhatsApp", -1, 0L)
        val appB = AppEntry("com.example.youtube", "Main", "YouTube", -1, 0L)
        home.items.add(HomeItem("a1", IT.APP, 0, 1, 2, 1, 1, appA.id))
        home.items.add(HomeItem("f1", IT.FOLDER, 0, 2, 2, 1, 1, "Social", listOf(appA.id, appB.id)))
        home.dock.add(appA.id)
        home.save()

        // Empty list must never wipe user layout
        home.reconcile(emptyList(), context, pruneMissing = true)
        assertEquals(2, home.items.size)
        assertEquals(1, home.dock.size)

        // Built-in-only initial list (before async package scan finishes) must never wipe user apps/folders/dock
        home.reconcile(BUILTIN, context, pruneMissing = true)
        assertEquals(2, home.items.size)
        assertEquals(2, home.items[1].kids.size)
        assertEquals(1, home.dock.size)

        // pruneMissing = false must also preserve everything
        home.reconcile(BUILTIN + appA, context, pruneMissing = false)
        assertEquals(2, home.items.size)
        assertEquals(2, home.items[1].kids.size)
    }

    @Test
    fun reconcile_prunesOnlyUninstalledAppsAndPreservesValidCoordinatesAndBuiltins() {
        val sp = context.getSharedPreferences("test_home_stability", Context.MODE_PRIVATE)
        val home = HomeState(sp)
        val keepApp = AppEntry("com.example.keep", "Main", "Keep", -1, 0L)
        val removedApp = AppEntry("com.example.gone", "Main", "Gone", -1, 0L)
        val builtinSettings = BUILTIN.first { it.cls == "settings" }

        home.items.add(HomeItem("a_keep", IT.APP, 1, 3, 4, 1, 1, keepApp.id))
        home.items.add(HomeItem("a_gone", IT.APP, 0, 0, 1, 1, 1, removedApp.id))
        home.items.add(HomeItem("a_builtin", IT.APP, 0, 2, 3, 1, 1, builtinSettings.id))
        home.dock.addAll(listOf(keepApp.id, removedApp.id))
        home.save()

        // Real scan finished with keepApp + another app, minus removedApp
        home.reconcile(listOf(keepApp), context, pruneMissing = true)

        assertFalse(home.items.any { it.id == "a_gone" })
        assertTrue(home.items.any { it.id == "a_builtin" })
        val kept = home.items.first { it.id == "a_keep" }
        assertEquals(1, kept.page)
        assertEquals(3, kept.col)
        assertEquals(4, kept.row)
        assertEquals(listOf(keepApp.id), home.dock.toList())
    }

    @Test
    fun layoutDoctor_locksValidItemsAndToleratesFloatRoundingAtBottomRow() {
        val items = listOf(
            HomeItem("icon_bottom", IT.APP, 0, 2, 5, 1, 1, "app_bottom"),
            // Overlapping 2x2 widget added after valid icon must NOT move the valid icon
            HomeItem("widget_overlap", IT.WIDGET, 0, 1, 4, 2, 2, "weather")
        )
        // Simulate floating-point rounding slightly shy of exact 6*cellH
        val gridTop = 200f
        val cellH = 180f
        val safeZoneTop = gridTop + 6f * cellH - 0.8f

        val report = LayoutDoctor.validateAndRepair(
            items = items,
            gridCols = 4,
            gridRows = 6,
            currentPages = 1,
            gridTopPx = gridTop,
            cellHPx = cellH,
            safeZoneTopPx = safeZoneTop
        )

        val bottomIcon = report.repairedItems.first { it.id == "icon_bottom" }
        assertEquals(0, bottomIcon.page)
        assertEquals(2, bottomIcon.col)
        assertEquals(5, bottomIcon.row)
    }
}
