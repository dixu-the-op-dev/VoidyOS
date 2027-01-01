package com.xos20.launcher

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.lang.ref.WeakReference
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.xos20.launcher.jarvis.JarvisAssistantActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

object DynamicBarRouteLadder {
    private const val CHANNEL_ID = "xos_dynamic_bar_channel"

    fun hasOverlayPermission(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    fun isBatteryOptimizationIgnored(ctx: Context): Boolean {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(ctx.packageName) }.getOrDefault(false)
    }

    fun isAccessibilityEnabled(ctx: Context): Boolean {
        val am = ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
        val list = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return list.any {
            it.resolveInfo?.serviceInfo?.packageName == ctx.packageName &&
                it.resolveInfo?.serviceInfo?.name == XosDynamicBarAccessibilityService::class.java.name
        }
    }

    fun activeRoute(ctx: Context): DynamicBarRoute = when {
        DynamicBarPrefs.overlayMode(ctx) == 1 -> DynamicBarRoute.IN_LAUNCHER
        hasOverlayPermission(ctx) -> DynamicBarRoute.SYSTEM_OVERLAY
        isAccessibilityEnabled(ctx) -> DynamicBarRoute.ACCESSIBILITY_OVERLAY
        else -> DynamicBarRoute.IN_LAUNCHER
    }

    fun syncOverlayService(ctx: Context) {
        val appCtx = ctx.applicationContext
        DynamicBarController.ensureStarted(appCtx)
        val shouldRun = DynamicBarPrefs.isEnabled(appCtx) &&
            DynamicBarPrefs.overlayMode(appCtx) == 0 &&
            hasOverlayPermission(appCtx)
        val intent = Intent(appCtx, XosDynamicBarOverlayService::class.java)
        if (shouldRun) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
            }
        } else {
            runCatching { appCtx.stopService(intent) }
        }
    }

    internal fun readScreenAndCutoutMetrics(
        ctx: Context,
        wm: WindowManager
    ): Triple<Pair<Int, Int>, Int?, Int> {
        val dm = ctx.resources.displayMetrics
        var screenWPx = dm.widthPixels.coerceAtLeast(320)
        var screenHPx = dm.heightPixels.coerceAtLeast(480)
        var cutoutCenterPx: Int? = null
        var cutoutBottomPx = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.currentWindowMetrics
            screenWPx = metrics.bounds.width().coerceAtLeast(320)
            screenHPx = metrics.bounds.height().coerceAtLeast(480)
            val cutout = metrics.windowInsets.displayCutout
            val topRect = cutout?.boundingRectTop
            if (topRect != null && !topRect.isEmpty) {
                cutoutCenterPx = (topRect.left + topRect.right) / 2
                cutoutBottomPx = topRect.bottom
            }
        }
        return Triple(screenWPx to screenHPx, cutoutCenterPx, cutoutBottomPx)
    }

    internal fun readCutoutCenterYPx(
        ctx: Context,
        wm: WindowManager
    ): Int? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = wm.currentWindowMetrics.windowInsets.displayCutout
            val topRect = cutout?.boundingRectTop
            if (topRect != null && !topRect.isEmpty) {
                return (topRect.top + topRect.bottom) / 2
            }
            val firstTop = cutout?.boundingRects?.firstOrNull { !it.isEmpty && it.top < 240 }
            if (firstTop != null) {
                return (firstTop.top + firstTop.bottom) / 2
            }
        }
        return null
    }

    internal fun measureTargetBarSizePx(
        ctx: Context,
        placement: BarPlacement,
        barState: DynamicBarState,
        lifecycleState: DynamicBarLifecycleState
    ): Pair<Int, Int> {
        val d = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val maxScreenWDp = ((ctx.resources.displayMetrics.widthPixels / d) - 16f).coerceAtLeast(220f)
        val (wDp, hDp) = when {
            barState.mode == DynamicBarMode.HIDDEN || barState.cards.isEmpty() -> {
                val w = (placement.compactWidthDp * 0.54f).coerceIn(90f, minOf(220f, maxScreenWDp))
                val h = 30f * placement.compactScale.coerceIn(0.8f, 1.35f)
                w to h
            }
            barState.mode == DynamicBarMode.EXPANDED -> {
                val w = placement.expandedWidthDp.coerceIn(220f, minOf(440f, maxScreenWDp))
                val h = 216f * placement.expandedScale.coerceIn(0.85f, 1.3f)
                w to h
            }
            barState.mode == DynamicBarMode.DECK -> {
                val layers = minOf(3, barState.cards.size).coerceAtLeast(1)
                val w = placement.expandedWidthDp.coerceIn(240f, minOf(440f, maxScreenWDp))
                val h = 84f * placement.expandedScale.coerceIn(0.85f, 1.3f) + 8f + (layers - 1) * 7f
                w to h
            }
            else -> {
                val active = barState.activeCard
                val w = if (active?.presentation == BarActivityPresentation.COMPACT_MINIMAL) {
                    (placement.compactWidthDp * 0.68f).coerceIn(110f, minOf(220f, maxScreenWDp))
                } else {
                    placement.compactWidthDp.coerceIn(90f, minOf(340f, maxScreenWDp))
                }
                val h = 44f * placement.compactScale.coerceIn(0.8f, 1.4f)
                w to h
            }
        }
        val padPx = (8f * d).roundToInt()
        val isActiveOrExpanded = lifecycleState == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION ||
            lifecycleState == DynamicBarLifecycleState.PERSISTENT_ACTIVITY ||
            lifecycleState == DynamicBarLifecycleState.EXPANDED
        val extraW = if (isActiveOrExpanded) padPx else (4f * d).roundToInt()
        return ((wDp * d).roundToInt() + extraW) to ((hDp * d).roundToInt() + (8f * d).roundToInt())
    }

    internal fun computeWindowOffsetsPx(
        ctx: Context,
        wm: WindowManager,
        placement: BarPlacement,
        lifecycleState: DynamicBarLifecycleState = DynamicBarLifecycleState.IDLE,
        @Suppress("UNUSED_PARAMETER")
        style: DynamicBarStyleConfig = BarStylePrefs.load(ctx)
    ): Pair<Int, Int> {
        val (dims, cutoutCenterPx, cutoutBottomPx) = readScreenAndCutoutMetrics(ctx, wm)
        val cutoutCenterYPx = readCutoutCenterYPx(ctx, wm)
        val (barWPx, barHPx) = measureTargetBarSizePx(ctx, placement, DynamicBarController.state.value, lifecycleState)
        val isActiveOrExpanded = lifecycleState == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION ||
            lifecycleState == DynamicBarLifecycleState.PERSISTENT_ACTIVITY ||
            lifecycleState == DynamicBarLifecycleState.EXPANDED
        val res = BarPlacementGeometry.computeOriginPx(
            screenWPx = dims.first,
            screenHPx = dims.second,
            barWPx = barWPx,
            barHPx = barHPx,
            fx = placement.fx,
            fy = placement.fy,
            followCutout = placement.followCutout,
            cutoutCenterPx = cutoutCenterPx,
            cutoutBottomPx = cutoutBottomPx,
            isActiveOrExpanded = isActiveOrExpanded,
            cutoutCenterYPx = cutoutCenterYPx,
            isExpandedCard = lifecycleState == DynamicBarLifecycleState.EXPANDED
        )
        return res.leftPx to res.topPx
    }

    internal fun launchGlobalPanel(ctx: Context, side: String) {
        val i = Intent(ctx, MainActivity::class.java).apply {
            action = ACTION_OPEN_PANEL
            putExtra(EXTRA_PANEL_SIDE, side)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        runCatching { ctx.startActivity(i) }
    }

    const val ACTION_OPEN_PANEL = "com.xos20.launcher.ACTION_OPEN_PANEL"
    const val EXTRA_PANEL_SIDE = "extra_panel_side"

    internal fun ensureServiceChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "VoidUI Dynamic Bar Overlay",
                        NotificationManager.IMPORTANCE_MIN
                    ).apply { setShowBadge(false) }
                )
            }
        }
    }

    internal fun buildServiceNotification(ctx: Context): Notification {
        ensureServiceChannel(ctx)
        val launchIntent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(ctx, 2001, launchIntent, PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(ctx, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(ctx)
        }
        return b.setContentTitle("Dynamic Bar Ready")
            .setContentText("Active only during live events & reveal gestures")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }
}

/**
 * Fractional overlay window manager for Dynamic Bar:
 * - Tight `(wPx, hPx)` window bounds matching the bar with `Gravity.TOP or Gravity.START`
 * - `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` + `fitInsetsTypes = 0`
 * - Never sets `FLAG_NOT_TOUCHABLE`
 * - GPU `translationX/Y/scale` during drag/pinch, committing once on release via `commitFromDrag(...)`
 */
internal class BarWindow(
    private val ctx: Context,
    private val wm: WindowManager,
    val root: View,
    private val windowType: Int,
    private val route: DynamicBarRoute
) {
    val lp: WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        windowType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    var attached: Boolean = false
        private set
    private var recalcCount = 0

    fun attach(
        placement: BarPlacement,
        wPx: Int,
        hPx: Int,
        cutoutCenterPx: Int?,
        cutoutBottomPx: Int,
        isActiveOrExpanded: Boolean
    ): Boolean {
        if (attached) return true
        val (dims, cPx, cBot) = DynamicBarRouteLadder.readScreenAndCutoutMetrics(ctx, wm)
        val cutoutCenterYPx = DynamicBarRouteLadder.readCutoutCenterYPx(ctx, wm)
        val effCutoutCenter = cutoutCenterPx ?: cPx
        val effCutoutBottom = if (cutoutBottomPx > 0) cutoutBottomPx else cBot
        val origin = BarPlacementGeometry.computeOriginPx(
            screenWPx = dims.first,
            screenHPx = dims.second,
            barWPx = wPx,
            barHPx = hPx,
            fx = placement.fx,
            fy = placement.fy,
            followCutout = placement.followCutout,
            cutoutCenterPx = effCutoutCenter,
            cutoutBottomPx = effCutoutBottom,
            isActiveOrExpanded = isActiveOrExpanded,
            cutoutCenterYPx = cutoutCenterYPx,
            isExpandedCard = DynamicBarController.lifecycleState.value == DynamicBarLifecycleState.EXPANDED
        )
        lp.width = wPx.coerceAtLeast(1)
        lp.height = hPx.coerceAtLeast(1)
        lp.x = origin.leftPx
        lp.y = origin.topPx
        val ok = runCatching {
            wm.addView(root, lp)
            attached = true
            publishRuntimeInfo(dims.first, dims.second, wPx, hPx, effCutoutCenter, effCutoutBottom)
            true
        }.getOrDefault(false)
        return ok
    }

    fun place(
        placement: BarPlacement,
        wPx: Int,
        hPx: Int,
        cutoutCenterPx: Int?,
        cutoutBottomPx: Int,
        isActiveOrExpanded: Boolean
    ) {
        if (!attached) return
        val (dims, cPx, cBot) = DynamicBarRouteLadder.readScreenAndCutoutMetrics(ctx, wm)
        val cutoutCenterYPx = DynamicBarRouteLadder.readCutoutCenterYPx(ctx, wm)
        val effCutoutCenter = cutoutCenterPx ?: cPx
        val effCutoutBottom = if (cutoutBottomPx > 0) cutoutBottomPx else cBot
        val origin = BarPlacementGeometry.computeOriginPx(
            screenWPx = dims.first,
            screenHPx = dims.second,
            barWPx = wPx,
            barHPx = hPx,
            fx = placement.fx,
            fy = placement.fy,
            followCutout = placement.followCutout,
            cutoutCenterPx = effCutoutCenter,
            cutoutBottomPx = effCutoutBottom,
            isActiveOrExpanded = isActiveOrExpanded,
            cutoutCenterYPx = cutoutCenterYPx,
            isExpandedCard = DynamicBarController.lifecycleState.value == DynamicBarLifecycleState.EXPANDED
        )
        val tw = wPx.coerceAtLeast(1)
        val th = hPx.coerceAtLeast(1)
        recalcCount++
        if (lp.width != tw || lp.height != th || lp.x != origin.leftPx || lp.y != origin.topPx) {
            lp.width = tw
            lp.height = th
            lp.x = origin.leftPx
            lp.y = origin.topPx
            runCatching { wm.updateViewLayout(root, lp) }
        }
        publishRuntimeInfo(dims.first, dims.second, tw, th, effCutoutCenter, effCutoutBottom)
    }

    fun commitFromDrag(
        leftPx: Int,
        topPx: Int,
        wPx: Int,
        hPx: Int,
        base: BarPlacement,
        cutoutCenterPx: Int?,
        cutoutBottomPx: Int,
        isActiveOrExpanded: Boolean
    ): BarPlacement {
        val (dims, cPx, cBot) = DynamicBarRouteLadder.readScreenAndCutoutMetrics(ctx, wm)
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val (newFx, newFy) = BarPlacementGeometry.fractionsFromCommit(
            leftPx = leftPx,
            topPx = topPx,
            barWPx = wPx,
            barHPx = hPx,
            screenWPx = dims.first,
            screenHPx = dims.second
        )
        val effCutoutCenter = cutoutCenterPx ?: cPx
        val snapCutout = effCutoutCenter != null && abs((leftPx + wPx / 2) - effCutoutCenter) <= (12f * density)
        val centerOffsetDp = ((leftPx + wPx * 0.5f) - dims.first * 0.5f) / density
        val newYDp = (topPx / density).coerceIn(0f, 160f)
        val updated = base.copy(
            fx = newFx,
            fy = newFy,
            xOffsetDp = centerOffsetDp,
            yDp = newYDp,
            followCutout = snapCutout
        ).clamped(maxExpandedW = (dims.first / density - 20f).coerceAtLeast(260f))
        BarPlacementPrefs.save(ctx, updated)
        place(updated, wPx, hPx, effCutoutCenter, if (cutoutBottomPx > 0) cutoutBottomPx else cBot, isActiveOrExpanded)
        root.animate()
            .translationX(0f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180L)
            .start()
        return updated
    }

    fun detach() {
        if (!attached) return
        attached = false
        runCatching { wm.removeView(root) }
        DynamicBarController.barWindowRuntimeInfo.value = BarWindowRuntimeInfo(
            attached = false,
            route = route,
            recalcCount = recalcCount
        )
    }

    private fun publishRuntimeInfo(
        screenWPx: Int,
        screenHPx: Int,
        barWPx: Int,
        barHPx: Int,
        cutoutCenterPx: Int?,
        cutoutBottomPx: Int
    ) {
        val touchValid = (lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0 &&
            lp.width == barWPx &&
            lp.height == barHPx
        val cutoutValid = cutoutBottomPx >= 0 && (cutoutCenterPx == null || cutoutCenterPx in 0..screenWPx)
        DynamicBarController.windowAttached.value = true
        DynamicBarController.attachedWindowRoute.value = route
        DynamicBarController.barWindowRuntimeInfo.value = BarWindowRuntimeInfo(
            attached = true,
            route = route,
            windowLeftPx = lp.x,
            windowTopPx = lp.y,
            windowWidthPx = lp.width,
            windowHeightPx = lp.height,
            measuredBarWidthPx = barWPx,
            measuredBarHeightPx = barHPx,
            screenWidthPx = screenWPx,
            screenHeightPx = screenHPx,
            cutoutCenterPx = cutoutCenterPx,
            cutoutBottomPx = cutoutBottomPx,
            cutoutRectValid = cutoutValid,
            touchFlagsValid = touchValid,
            recalcCount = recalcCount
        )
    }
}

/**
 * Route 1: System-wide TYPE_APPLICATION_OVERLAY Dynamic Bar host.
 * Zero idle footprint: attaches active card window ONLY while visible, and strips all overlays when idle.
 */
class XosDynamicBarOverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wm: WindowManager? = null
    private var displayManager: DisplayManager? = null
    private var barWindow: BarWindow? = null
    private var measuredChildW = 0
    private var measuredChildH = 0
    private var globalEdgeView: ComposeView? = null
    private var collectorJob: Job? = null
    private var isForegrounded = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            recreateOrUpdateOverlayLayout()
        }
    }

    override fun onCreate() {
        super.onCreate()
        BarPlacementPrefs.preloadSync(this)
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        runCatching { displayManager?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper())) }
        DynamicBarController.ensureStarted(this)

        runCatching {
            val notif = DynamicBarRouteLadder.buildServiceNotification(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(2002, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(2002, notif)
            }
            isForegrounded = true
            DynamicBarController.serviceRunning.value = true
        }
        runCatching { CrossAppTorchController.start(this) }

        collectorJob = serviceScope.launch {
            combine(
                DynamicBarController.state,
                DynamicBarController.lifecycleState,
                DynamicBarPrefs.version,
                BarStylePrefs.version,
                BarPlacementPrefs.version,
                DynamicBarLiveSignals.foregroundPackage,
                DynamicBarController.launcherIsForeground
            ) { values ->
                values
            }.collect { values ->
                val st = values[0] as DynamicBarState
                val fgPkg = values[5] as String
                val launcherFg = values[6] as Boolean
                val enabled = DynamicBarPrefs.isEnabled(this@XosDynamicBarOverlayService)
                val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                val locked = km?.isKeyguardLocked == true
                val inLauncher = launcherFg || fgPkg == packageName || fgPkg.isBlank() || DynamicBarController.studioPreviewActive.value
                val excluded = fgPkg.isNotBlank() && (
                    fgPkg in DynamicBarPrefs.excludedApps(this@XosDynamicBarOverlayService) ||
                        GameModeController.isDynamicBarSuppressedFor(fgPkg)
                    )
                val alwaysShow = DynamicBarPrefs.alwaysShowEnabled(this@XosDynamicBarOverlayService)
                val hasActiveCard = st.cards.isNotEmpty() && st.mode != DynamicBarMode.HIDDEN
                val canOverlay = Settings.canDrawOverlays(this@XosDynamicBarOverlayService)
                val shouldShowWindow = enabled &&
                    !locked &&
                    !excluded &&
                    !inLauncher &&
                    !st.imeVisible &&
                    (hasActiveCard || alwaysShow) &&
                    canOverlay

                if (shouldShowWindow) {
                    ensureOverlayAttached()
                    recreateOrUpdateOverlayLayout()
                } else {
                    detachOverlay()
                }

                val showGlobalHelpers = !locked && !inLauncher && !st.imeVisible && canOverlay &&
                    (DynamicBarPrefs.globalEdgeSwipeEnabled(this@XosDynamicBarOverlayService) ||
                        DynamicBarPrefs.floatingJarvisOrbEnabled(this@XosDynamicBarOverlayService))
                if (showGlobalHelpers) {
                    ensureGlobalTriggersAttached()
                } else {
                    detachGlobalTriggers()
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        recreateOrUpdateOverlayLayout()
        if (globalEdgeView != null) {
            detachGlobalTriggers()
            ensureGlobalTriggersAttached()
        }
    }

    private fun recreateOrUpdateOverlayLayout() {
        val manager = wm ?: return
        val win = barWindow ?: return
        val placement = BarPlacementPrefs.load(this)
        val life = DynamicBarController.lifecycleState.value
        val (targetW, targetH) = DynamicBarRouteLadder.measureTargetBarSizePx(
            this,
            placement,
            DynamicBarController.state.value,
            life
        )
        val wPx = if (measuredChildW > 0) measuredChildW else targetW
        val hPx = if (measuredChildH > 0) measuredChildH else targetH
        val (_, cutoutCenterPx, cutoutBottomPx) = DynamicBarRouteLadder.readScreenAndCutoutMetrics(this, manager)
        val isActiveOrExpanded = life == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION ||
            life == DynamicBarLifecycleState.PERSISTENT_ACTIVITY ||
            life == DynamicBarLifecycleState.EXPANDED
        win.place(placement, wPx, hPx, cutoutCenterPx, cutoutBottomPx, isActiveOrExpanded)
    }

    private fun ensureOverlayAttached() {
        val manager = wm ?: return
        if (barWindow?.attached == true) return
        val placement = BarPlacementPrefs.load(this)
        val life = DynamicBarController.lifecycleState.value
        val (wPx, hPx) = DynamicBarRouteLadder.measureTargetBarSizePx(
            this,
            placement,
            DynamicBarController.state.value,
            life
        )
        val (_, cutoutCenterPx, cutoutBottomPx) = DynamicBarRouteLadder.readScreenAndCutoutMetrics(this, manager)
        val isActiveOrExpanded = life == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION ||
            life == DynamicBarLifecycleState.PERSISTENT_ACTIVITY ||
            life == DynamicBarLifecycleState.EXPANDED
        var currentPlacement = placement
        lateinit var windowHolder: BarWindow

        val cv = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@XosDynamicBarOverlayService)
            setViewTreeSavedStateRegistryOwner(this@XosDynamicBarOverlayService)
            setContent {
                val barState by DynamicBarController.state.collectAsState()
                val prefsVer by DynamicBarPrefs.version.collectAsState()
                val placeVer by BarPlacementPrefs.version.collectAsState()
                val styleVer by BarStylePrefs.version.collectAsState()
                val animVer by BarAnimationPrefs.version.collectAsState()
                val ruleVer by BarActivityRulePrefs.version.collectAsState()
                val isEditing by BarEditController.isEditing.collectAsState()
                val alwaysShow = remember(prefsVer) {
                    DynamicBarPrefs.alwaysShowEnabled(this@XosDynamicBarOverlayService)
                }
                val livePlacement = remember(placeVer) {
                    BarPlacementPrefs.load(this@XosDynamicBarOverlayService).also { currentPlacement = it }
                }
                val liveStyle = remember(styleVer) { BarStylePrefs.load(this@XosDynamicBarOverlayService) }
                val liveAnim = remember(animVer) { BarAnimationPrefs.loadAll(this@XosDynamicBarOverlayService) }
                val liveRules = remember(ruleVer) { BarActivityRulePrefs.loadAll(this@XosDynamicBarOverlayService) }
                var gpuDx by remember { mutableStateOf(0f) }
                var gpuDy by remember { mutableStateOf(0f) }
                var gpuScale by remember { mutableStateOf(1f) }

                val dragMod = if (isEditing) {
                    Modifier.pointerInput(livePlacement, barState.mode) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            gpuDx = 0f
                            gpuDy = 0f
                            gpuScale = 1f
                            var moved = false
                            do {
                                val event = awaitPointerEvent()
                                val pan = event.calculatePan()
                                val zoom = event.calculateZoom()
                                if (pan.x != 0f || pan.y != 0f || zoom != 1f) {
                                    moved = true
                                    gpuDx += pan.x
                                    gpuDy += pan.y
                                    gpuScale = (gpuScale * zoom).coerceIn(0.8f, 1.4f)
                                    translationX = gpuDx
                                    translationY = gpuDy
                                    scaleX = gpuScale
                                    scaleY = gpuScale
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                            if (moved) {
                                val cLife = DynamicBarController.lifecycleState.value
                                val activeExp = cLife == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION ||
                                    cLife == DynamicBarLifecycleState.PERSISTENT_ACTIVITY ||
                                    cLife == DynamicBarLifecycleState.EXPANDED
                                val wNow = if (measuredChildW > 0) measuredChildW else windowHolder.lp.width.coerceAtLeast(wPx)
                                val hNow = if (measuredChildH > 0) measuredChildH else windowHolder.lp.height.coerceAtLeast(hPx)
                                windowHolder.commitFromDrag(
                                    leftPx = (windowHolder.lp.x + gpuDx).roundToInt(),
                                    topPx = (windowHolder.lp.y + gpuDy).roundToInt(),
                                    wPx = wNow,
                                    hPx = hNow,
                                    base = currentPlacement,
                                    cutoutCenterPx = cutoutCenterPx,
                                    cutoutBottomPx = cutoutBottomPx,
                                    isActiveOrExpanded = activeExp
                                )
                                gpuDx = 0f
                                gpuDy = 0f
                                gpuScale = 1f
                            }
                        }
                    }
                } else {
                    Modifier
                }

                Box(
                    modifier = dragMod
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .onSizeChanged { sz ->
                            if (sz.width > 0 && sz.height > 0 && (sz.width != measuredChildW || sz.height != measuredChildH)) {
                                measuredChildW = sz.width
                                measuredChildH = sz.height
                                recreateOrUpdateOverlayLayout()
                            }
                        }
                ) {
                    if (barState.mode != DynamicBarMode.HIDDEN && barState.cards.isNotEmpty()) {
                        DynamicBarStage(
                            state = barState,
                            placement = livePlacement,
                            style = liveStyle,
                            animConfig = liveAnim,
                            rules = liveRules
                        )
                    } else if (alwaysShow && !barState.imeVisible) {
                        DynamicBarIdlePill(
                            state = barState,
                            placement = livePlacement,
                            style = liveStyle,
                            animConfig = liveAnim
                        )
                    }
                }
            }
        }
        windowHolder = BarWindow(
            ctx = this,
            wm = manager,
            root = cv,
            windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            route = DynamicBarRoute.SYSTEM_OVERLAY
        )
        if (windowHolder.attach(placement, wPx, hPx, cutoutCenterPx, cutoutBottomPx, isActiveOrExpanded)) {
            barWindow = windowHolder
        }
    }

    private fun detachOverlay() {
        measuredChildW = 0
        measuredChildH = 0
        barWindow?.detach()
        barWindow = null
        DynamicBarController.windowAttached.value = false
    }

    private fun ensureGlobalTriggersAttached() {
        val manager = wm ?: return
        if (globalEdgeView != null) return
        val edgeEnabled = DynamicBarPrefs.globalEdgeSwipeEnabled(this)
        val orbEnabled = DynamicBarPrefs.floatingJarvisOrbEnabled(this)
        if (!edgeEnabled && !orbEnabled) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (40f * resources.displayMetrics.density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 0
        }

        val cv = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@XosDynamicBarOverlayService)
            setViewTreeSavedStateRegistryOwner(this@XosDynamicBarOverlayService)
            setContent {
                val prefsVer by DynamicBarPrefs.version.collectAsState()
                val allowEdge = remember(prefsVer) { DynamicBarPrefs.globalEdgeSwipeEnabled(this@XosDynamicBarOverlayService) }
                val allowOrb = remember(prefsVer) { DynamicBarPrefs.floatingJarvisOrbEnabled(this@XosDynamicBarOverlayService) }
                Box(modifier = Modifier.size(width = 360.dp, height = 38.dp)) {
                    if (allowEdge) {
                        var leftDrag = 0f
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .size(width = 110.dp, height = 22.dp)
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = { leftDrag = 0f },
                                        onDragEnd = {
                                            if (leftDrag > 18f) {
                                                DynamicBarRouteLadder.launchGlobalPanel(this@XosDynamicBarOverlayService, "notif")
                                            }
                                        }
                                    ) { _, dragAmount -> leftDrag += dragAmount }
                                }
                        )
                        var rightDrag = 0f
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(width = 110.dp, height = 22.dp)
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = { rightDrag = 0f },
                                        onDragEnd = {
                                            if (rightDrag > 18f) {
                                                DynamicBarRouteLadder.launchGlobalPanel(this@XosDynamicBarOverlayService, "cc")
                                            }
                                        }
                                    ) { _, dragAmount -> rightDrag += dragAmount }
                                }
                        )
                    }
                    if (allowOrb) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 6.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xBB0B1E55))
                                .border(0.8.dp, Color(0xFF5CA8FF), CircleShape)
                                .pointerInput(Unit) {
                                    detectTapGestures(onTap = {
                                        runCatching {
                                            startActivity(
                                                Intent(this@XosDynamicBarOverlayService, JarvisAssistantActivity::class.java)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    })
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, "Launch Jarvis", tint = Color(0xFFE6F0FF), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        runCatching {
            manager.addView(cv, params)
            globalEdgeView = cv
        }
    }

    private fun detachGlobalTriggers() {
        val cv = globalEdgeView ?: return
        globalEdgeView = null
        runCatching { wm?.removeView(cv) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { displayManager?.unregisterDisplayListener(displayListener) }
        collectorJob?.cancel()
        detachOverlay()
        detachGlobalTriggers()
        runCatching { CrossAppTorchController.stop() }
        DynamicBarController.serviceRunning.value = false
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        if (isForegrounded) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        }
        super.onDestroy()
    }
}

/**
 * Route 2: Accessibility Service route for foreground package exclusion tracking,
 * system IME detection, and TYPE_ACCESSIBILITY_OVERLAY fallback when Draw Overlays is disabled.
 */
class XosDynamicBarAccessibilityService : AccessibilityService(), LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wm: WindowManager? = null
    private var a11yBarWindow: BarWindow? = null
    private var measuredChildW = 0
    private var measuredChildH = 0
    private var collectorJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        BarPlacementPrefs.preloadSync(this)
        instanceRef = WeakReference(this)
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        DynamicBarController.ensureStarted(this)

        collectorJob = serviceScope.launch {
            combine(
                DynamicBarController.state,
                DynamicBarController.lifecycleState,
                DynamicBarPrefs.version,
                BarStylePrefs.version,
                BarPlacementPrefs.version,
                DynamicBarLiveSignals.foregroundPackage,
                DynamicBarController.launcherIsForeground
            ) { values -> values }
                .collect { values ->
                    val st = values[0] as DynamicBarState
                    val fgPkg = values[5] as String
                    val launcherFg = values[6] as Boolean
                    val enabled = DynamicBarPrefs.isEnabled(this@XosDynamicBarAccessibilityService)
                    val useA11yFallback = DynamicBarPrefs.overlayMode(this@XosDynamicBarAccessibilityService) == 0 &&
                        !Settings.canDrawOverlays(this@XosDynamicBarAccessibilityService) &&
                        !DynamicBarController.serviceRunning.value
                    val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                    val locked = km?.isKeyguardLocked == true
                    val inLauncher = launcherFg || fgPkg == packageName || fgPkg.isBlank() || DynamicBarController.studioPreviewActive.value
                    val excluded = fgPkg.isNotBlank() && (
                        fgPkg in DynamicBarPrefs.excludedApps(this@XosDynamicBarAccessibilityService) ||
                            GameModeController.isDynamicBarSuppressedFor(fgPkg)
                        )
                    val alwaysShow = DynamicBarPrefs.alwaysShowEnabled(this@XosDynamicBarAccessibilityService)
                    val hasActiveCard = st.cards.isNotEmpty() && st.mode != DynamicBarMode.HIDDEN
                    val showFallback = enabled && useA11yFallback && !locked && !excluded && !inLauncher && !st.imeVisible && (hasActiveCard || alwaysShow)
                    if (showFallback) {
                        attachA11yOverlay()
                        updateA11yLayout()
                    } else {
                        detachA11yOverlay()
                    }
                }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateA11yLayout()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            DynamicBarLiveSignals.foregroundPackage.value = pkg
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                GameModeController.onForegroundPackageEvent(this, pkg, "Route 1: Accessibility")
            }
        }
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            val imeUp = runCatching {
                windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            }.getOrDefault(false)
            DynamicBarController.setImeVisible(imeUp)
        }
        if (pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b") {
            tryFulfillPendingWhatsAppSend(this, pkg)
        }
        if (pkg.isNotBlank() && com.xos20.launcher.sidekick.SidekickOverlayPrefs.isOverlayEnabled(this)) {
            val dm = resources.displayMetrics
            runCatching {
                com.xos20.launcher.sidekick.SidekickUiAnchorEngine.inspectRootWindow(
                    root = rootInActiveWindow,
                    pkg = pkg,
                    screenW = dm.widthPixels,
                    screenH = dm.heightPixels
                )
            }
        }
    }

    override fun onInterrupt() {}

    private fun updateA11yLayout() {
        val manager = wm ?: return
        val win = a11yBarWindow ?: return
        val placement = BarPlacementPrefs.load(this)
        val life = DynamicBarController.lifecycleState.value
        val (targetW, targetH) = DynamicBarRouteLadder.measureTargetBarSizePx(
            this,
            placement,
            DynamicBarController.state.value,
            life
        )
        val wPx = if (measuredChildW > 0) measuredChildW else targetW
        val hPx = if (measuredChildH > 0) measuredChildH else targetH
        val (_, cutoutCenterPx, cutoutBottomPx) = DynamicBarRouteLadder.readScreenAndCutoutMetrics(this, manager)
        val isActiveOrExpanded = life == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION ||
            life == DynamicBarLifecycleState.PERSISTENT_ACTIVITY ||
            life == DynamicBarLifecycleState.EXPANDED
        win.place(placement, wPx, hPx, cutoutCenterPx, cutoutBottomPx, isActiveOrExpanded)
    }

    private fun attachA11yOverlay() {
        val manager = wm ?: return
        if (a11yBarWindow?.attached == true) return
        val placement = BarPlacementPrefs.load(this)
        val life = DynamicBarController.lifecycleState.value
        val (wPx, hPx) = DynamicBarRouteLadder.measureTargetBarSizePx(
            this,
            placement,
            DynamicBarController.state.value,
            life
        )
        val (_, cutoutCenterPx, cutoutBottomPx) = DynamicBarRouteLadder.readScreenAndCutoutMetrics(this, manager)
        val isActiveOrExpanded = life == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION ||
            life == DynamicBarLifecycleState.PERSISTENT_ACTIVITY ||
            life == DynamicBarLifecycleState.EXPANDED

        val cv = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@XosDynamicBarAccessibilityService)
            setViewTreeSavedStateRegistryOwner(this@XosDynamicBarAccessibilityService)
            setContent {
                val barState by DynamicBarController.state.collectAsState()
                val prefsVer by DynamicBarPrefs.version.collectAsState()
                val placeVer by BarPlacementPrefs.version.collectAsState()
                val styleVer by BarStylePrefs.version.collectAsState()
                val animVer by BarAnimationPrefs.version.collectAsState()
                val ruleVer by BarActivityRulePrefs.version.collectAsState()
                val alwaysShow = remember(prefsVer) {
                    DynamicBarPrefs.alwaysShowEnabled(this@XosDynamicBarAccessibilityService)
                }
                val livePlacement = remember(placeVer) { BarPlacementPrefs.load(this@XosDynamicBarAccessibilityService) }
                val liveStyle = remember(styleVer) { BarStylePrefs.load(this@XosDynamicBarAccessibilityService) }
                val liveAnim = remember(animVer) { BarAnimationPrefs.loadAll(this@XosDynamicBarAccessibilityService) }
                val liveRules = remember(ruleVer) { BarActivityRulePrefs.loadAll(this@XosDynamicBarAccessibilityService) }
                Box(
                    Modifier
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .onSizeChanged { sz ->
                            if (sz.width > 0 && sz.height > 0 && (sz.width != measuredChildW || sz.height != measuredChildH)) {
                                measuredChildW = sz.width
                                measuredChildH = sz.height
                                updateA11yLayout()
                            }
                        }
                ) {
                    if (barState.mode != DynamicBarMode.HIDDEN && barState.cards.isNotEmpty()) {
                        DynamicBarStage(
                            state = barState,
                            placement = livePlacement,
                            style = liveStyle,
                            animConfig = liveAnim,
                            rules = liveRules
                        )
                    } else if (alwaysShow && !barState.imeVisible) {
                        DynamicBarIdlePill(
                            state = barState,
                            placement = livePlacement,
                            style = liveStyle,
                            animConfig = liveAnim
                        )
                    }
                }
            }
        }
        val win = BarWindow(
            ctx = this,
            wm = manager,
            root = cv,
            windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            route = DynamicBarRoute.ACCESSIBILITY_OVERLAY
        )
        if (win.attach(placement, wPx, hPx, cutoutCenterPx, cutoutBottomPx, isActiveOrExpanded)) {
            a11yBarWindow = win
        }
    }

    private fun detachA11yOverlay() {
        measuredChildW = 0
        measuredChildH = 0
        a11yBarWindow?.detach()
        a11yBarWindow = null
        if (!DynamicBarController.serviceRunning.value) {
            DynamicBarController.windowAttached.value = false
        }
    }

    override fun onDestroy() {
        instanceRef?.clear()
        instanceRef = null
        collectorJob?.cancel()
        detachA11yOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<XosDynamicBarAccessibilityService>? = null

        private data class PendingWhatsAppSend(
            val expectedText: String,
            val expiresAtMs: Long,
            @Volatile var clicked: Boolean = false,
            @Volatile var detail: String = "Waiting for WhatsApp composer..."
        )

        @Volatile
        private var pendingWhatsAppSend: PendingWhatsAppSend? = null

        fun isServiceActive(): Boolean = instanceRef?.get() != null

        fun scheduleWhatsAppAutoSend(expectedText: String, timeoutMs: Long = 8_000L): Boolean {
            if (instanceRef?.get() == null) return false
            pendingWhatsAppSend = PendingWhatsAppSend(
                expectedText = expectedText.trim(),
                expiresAtMs = System.currentTimeMillis() + timeoutMs.coerceIn(2_000L, 15_000L)
            )
            return true
        }

        fun consumeWhatsAppSendResult(): Pair<Boolean, String> {
            val req = pendingWhatsAppSend ?: return false to "No pending WhatsApp send request."
            if (req.clicked) {
                pendingWhatsAppSend = null
                return true to req.detail
            }
            if (System.currentTimeMillis() > req.expiresAtMs) {
                pendingWhatsAppSend = null
            }
            return false to req.detail
        }

        fun hasWhatsAppSendClicked(): Boolean = pendingWhatsAppSend?.clicked == true

        private fun tryFulfillPendingWhatsAppSend(svc: XosDynamicBarAccessibilityService, pkg: String) {
            val req = pendingWhatsAppSend ?: return
            if (req.clicked) return
            if (System.currentTimeMillis() > req.expiresAtMs) {
                pendingWhatsAppSend = null
                return
            }
            val root = runCatching { svc.rootInActiveWindow }.getOrNull() ?: return
            val candidateSendIds = listOf(
                "$pkg:id/send",
                "com.whatsapp:id/send",
                "com.whatsapp.w4b:id/send"
            )
            val entryIds = listOf(
                "$pkg:id/entry",
                "com.whatsapp:id/entry",
                "com.whatsapp.w4b:id/entry"
            )
            val composerText = entryIds.firstNotNullOfOrNull { id ->
                runCatching { root.findAccessibilityNodeInfosByViewId(id) }.getOrNull()
                    ?.firstOrNull()?.text?.toString()?.trim()
            }.orEmpty()
            if (req.expectedText.isNotBlank() && composerText.isNotBlank() &&
                !composerText.contains(req.expectedText.take(24), ignoreCase = true)
            ) {
                return
            }

            var sendNode: AccessibilityNodeInfo? = null
            for (viewId in candidateSendIds) {
                val found = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull()
                    ?.firstOrNull { it.isEnabled && it.isClickable }
                if (found != null) {
                    sendNode = found
                    break
                }
            }
            if (sendNode == null) {
                fun walkForSend(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
                    if (node == null || depth > 14) return null
                    val desc = node.contentDescription?.toString()?.trim().orEmpty()
                    val text = node.text?.toString()?.trim().orEmpty()
                    if (node.isClickable && node.isEnabled &&
                        (desc.equals("Send", ignoreCase = true) || text.equals("Send", ignoreCase = true))
                    ) {
                        return node
                    }
                    for (i in 0 until node.childCount) {
                        val hit = walkForSend(node.getChild(i), depth + 1)
                        if (hit != null) return hit
                    }
                    return null
                }
                sendNode = walkForSend(root, 0)
            }

            if (sendNode != null) {
                val clicked = runCatching { sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK) }.getOrDefault(false)
                if (clicked) {
                    req.clicked = true
                    req.detail = "Tapped Send button via VoidUI Accessibility Service."
                }
            }
        }

        fun captureScreenSummary(maxChars: Int = 1200): String? {
            val svc = instanceRef?.get() ?: return null
            val root = runCatching { svc.rootInActiveWindow }.getOrNull() ?: return null
            val sb = StringBuilder()
            fun walk(node: AccessibilityNodeInfo?, depth: Int) {
                if (node == null || depth > 14 || sb.length >= maxChars) return
                val t = node.text?.toString()?.trim()
                val cd = node.contentDescription?.toString()?.trim()
                val piece = when {
                    !t.isNullOrBlank() -> t
                    !cd.isNullOrBlank() && node.isClickable -> cd
                    else -> null
                }
                if (!piece.isNullOrBlank()) {
                    if (sb.isNotEmpty()) sb.append(" • ")
                    sb.append(piece.take(120))
                }
                for (i in 0 until node.childCount) {
                    if (sb.length >= maxChars) break
                    walk(node.getChild(i), depth + 1)
                }
            }
            runCatching { walk(root, 0) }
            return sb.toString().trim().take(maxChars).ifBlank { null }
        }

        fun performScreenshot(): Boolean {
            val svc = instanceRef?.get() ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { svc.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }.getOrDefault(false)
            } else false
        }

        fun performLockScreen(): Boolean {
            val svc = instanceRef?.get() ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { svc.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }.getOrDefault(false)
            } else false
        }
    }
}
