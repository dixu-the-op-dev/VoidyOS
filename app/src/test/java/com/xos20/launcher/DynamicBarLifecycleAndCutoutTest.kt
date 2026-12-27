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
class DynamicBarLifecycleAndCutoutTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Torch.turnOff(context)
    }

    @Test
    fun lifecycleState_resolvesAllTransitionsAccurately() {
        val emptyState = DynamicBarState(cards = emptyList(), mode = DynamicBarMode.HIDDEN)
        assertEquals(
            DynamicBarLifecycleState.IDLE,
            DynamicBarController.resolveLifecycleState(emptyState, wasVisible = false, dismissedAction = false)
        )
        assertEquals(
            DynamicBarLifecycleState.RETURNING_TO_IDLE,
            DynamicBarController.resolveLifecycleState(emptyState, wasVisible = true, dismissedAction = false)
        )
        assertEquals(
            DynamicBarLifecycleState.DISMISSED,
            DynamicBarController.resolveLifecycleState(emptyState, wasVisible = true, dismissedAction = true)
        )

        val passiveCard = BarCard(
            id = "notif_1",
            sourceKey = "notifications",
            kind = BarKind.ALERT,
            priority = 20,
            title = "Message",
            subtitle = "Hey there",
            isLive = false,
            isPassiveEvent = true,
            isPersistentActivity = false
        )
        assertEquals(
            DynamicBarLifecycleState.TEMPORARY_NOTIFICATION,
            DynamicBarController.resolveLifecycleState(
                DynamicBarState(cards = listOf(passiveCard), mode = DynamicBarMode.PEEK),
                wasVisible = false,
                dismissedAction = false
            )
        )

        val persistentCard = BarCard(
            id = "torch_on",
            sourceKey = "torch",
            kind = BarKind.SYSTEM,
            priority = 78,
            title = "Flashlight On",
            subtitle = "Tap to turn off",
            isLive = true,
            isPassiveEvent = false,
            isPersistentActivity = true
        )
        assertEquals(
            DynamicBarLifecycleState.PERSISTENT_ACTIVITY,
            DynamicBarController.resolveLifecycleState(
                DynamicBarState(cards = listOf(persistentCard), mode = DynamicBarMode.PEEK),
                wasVisible = false,
                dismissedAction = false
            )
        )
        assertEquals(
            DynamicBarLifecycleState.EXPANDED,
            DynamicBarController.resolveLifecycleState(
                DynamicBarState(cards = listOf(persistentCard), mode = DynamicBarMode.EXPANDED),
                wasVisible = true,
                dismissedAction = false
            )
        )
    }

    @Test
    fun cutoutPositioning_alignsIdleAndClearsCutoutBottomWhenActive() {
        val safeArea = computeXosSafeArea(
            statusTopDp = 34f,
            navBottomDp = 24f,
            safeLeftDp = 0f,
            safeRightDp = 0f,
            cutoutTopDp = 12f,
            cutoutLeftDp = 0f,
            cutoutRightDp = 0f,
            screenWidthDp = 412f,
            cutoutRectsLeftPx = listOf(Triple(190f, 222f, 38f)),
            cutoutBottomMaxDp = 38f
        )
        val placement = BarPlacement(yDp = 10f)

        val idleTop = computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.IDLE)
        val returningTop = computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.RETURNING_TO_IDLE)
        assertEquals(12f, idleTop, 0.01f)
        assertEquals(12f, returningTop, 0.01f)

        val tempTop = computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.TEMPORARY_NOTIFICATION)
        val persistentTop = computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.PERSISTENT_ACTIVITY)
        val expandedTop = computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.EXPANDED)

        // Must clear below cutoutBottomEdgeDp (38f) + 8f = 46f
        assertTrue(tempTop >= safeArea.cutoutBottomEdgeDp + 8f)
        assertEquals(46f, tempTop, 0.01f)
        assertEquals(46f, persistentTop, 0.01f)
        assertEquals(46f, expandedTop, 0.01f)
    }

    @Test
    fun launcherVisibilityRules_allowOnlyHomePanelEditorAndHideEverywhereElse() {
        // Allowed: Home Screen idle
        assertTrue(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false
            )
        )
        // Allowed: CC / Notification panel open or Bar Editor open
        assertTrue(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = true,
                isHomeScreen = true,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false
            )
        )
        assertTrue(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = true,
                isPanelVisible = false,
                isHomeScreen = false,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false
            )
        )

        // Strictly hidden: App Drawer, Home Edit Mode, Lock Screen, Menus/Dialogs, IME, Settings/Built-in screen
        assertFalse(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = false,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false
            )
        )
        assertFalse(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = true,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false
            )
        )
        assertFalse(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = true,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false
            )
        )
        assertFalse(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = true,
                isImeVisible = false
            )
        )
        assertFalse(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = true,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false
            )
        )
        assertFalse(
            DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = true
            )
        )
    }

    @Test
    fun torchStateFlow_syncsOnAndTurnOffCleanly() {
        assertFalse(Torch.on)
        assertFalse(Torch.stateFlow.value)

        Torch.turnOff(context)
        assertFalse(Torch.on)
        assertFalse(Torch.stateFlow.value)
    }
}
