package com.xos20.launcher.sidekick

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.xos20.launcher.SidekickAiStore
import com.xos20.launcher.SidekickAvatar
import com.xos20.launcher.SidekickPose
import kotlinx.coroutines.delay

/**
 * Lightweight cross-app 3D companion overlay (`SYSTEM_ALERT_WINDOW`).
 * - Zero opaque background box; subtle ground contact shadow ellipse only.
 * - Automatically perches atop detected video player bottom edge, chat input bar, or bottom nav bar
 *   via local-only [SidekickUiAnchorEngine], with drag-to-place per-app manual offset fallback.
 * - Defaults to `Auto` animation cycling and pauses rendering immediately on `ACTION_SCREEN_OFF`.
 */
class SidekickOverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var wm: WindowManager? = null
    private var composeView: ComposeView? = null
    private var screenInteractive = true
    private var lp: WindowManager.LayoutParams? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenInteractive = true
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        startForegroundSafe()
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        attachOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!SidekickOverlayPrefs.isOverlayEnabled(this) || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        composeView?.let { v -> runCatching { wm?.removeView(v) } }
        composeView = null
        wm = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafe() {
        val channelId = "voidy_sidekick_overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm?.getNotificationChannel(channelId) == null) {
                nm?.createNotificationChannel(
                    NotificationChannel(
                        channelId,
                        "3D Companion Overlay",
                        NotificationManager.IMPORTANCE_MIN
                    ).apply { setShowBadge(false) }
                )
            }
        }
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Voidy 3D Companion active")
            .setContentText("Tap to manage in Voidy OS")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        runCatching { startForeground(4109, notif) }
    }

    private fun attachOverlay() {
        val manager = getSystemService(WINDOW_SERVICE) as? WindowManager ?: return
        wm = manager
        val dm = resources.displayMetrics
        val companionWPx = (132 * dm.density).toInt()
        val companionHPx = (168 * dm.density).toInt()
        val defaultX = (dm.widthPixels - companionWPx - (20 * dm.density).toInt()).coerceAtLeast(16)
        val defaultY = (dm.heightPixels * 0.56f).toInt().coerceAtLeast(120)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            companionWPx,
            companionHPx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = defaultX
            y = defaultY
        }
        lp = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@SidekickOverlayService)
            setViewTreeSavedStateRegistryOwner(this@SidekickOverlayService)
            setContent {
                val anchor by SidekickUiAnchorEngine.anchor.collectAsState()
                var curX by remember { mutableIntStateOf(params.x) }
                var curY by remember { mutableIntStateOf(params.y) }
                var isDragging by remember { mutableStateOf(false) }
                var autoClip by remember { mutableStateOf(SidekickAnimClip.WAVE) }
                var tapReactNonce by remember { mutableIntStateOf(0) }

                // Natural Auto animation cycle (varied clips, zero opaque container)
                LaunchedEffect(Unit) {
                    val autoCycle = listOf(
                        SidekickAnimClip.IDLE,
                        SidekickAnimClip.WAVE,
                        SidekickAnimClip.SIT_DOCK,
                        SidekickAnimClip.DANCE,
                        SidekickAnimClip.JUMP
                    )
                    var idx = 0
                    while (true) {
                        delay(6500L)
                        if (screenInteractive && !isDragging) {
                            idx = (idx + 1) % autoCycle.size
                            autoClip = autoCycle[idx]
                        }
                    }
                }

                // Follow local-only UI edge anchor unless user dragged a manual override for that app
                LaunchedEffect(anchor) {
                    val a = anchor ?: return@LaunchedEffect
                    if (isDragging) return@LaunchedEffect
                    val saved = SidekickOverlayPrefs.loadOffset(this@SidekickOverlayService, a.pkg)
                    val targetX = saved?.first ?: (a.anchorX - companionWPx / 2).coerceIn(0, (dm.widthPixels - companionWPx).coerceAtLeast(0))
                    val targetY = saved?.second ?: (a.anchorY - (companionHPx * 0.78f).toInt()).coerceIn(60, (dm.heightPixels - companionHPx).coerceAtLeast(60))
                    curX = targetX
                    curY = targetY
                    params.x = targetX
                    params.y = targetY
                    runCatching { manager.updateViewLayout(this@apply, params) }
                }

                val effectiveClip = when {
                    tapReactNonce > 0 && (tapReactNonce % 2 == 1) -> SidekickAnimClip.WAVE
                    anchor?.kind == SidekickAnchorKind.VIDEO_PLAYER_EDGE ||
                        anchor?.kind == SidekickAnchorKind.CHAT_INPUT_BAR -> SidekickAnimClip.SIT_DOCK
                    SidekickAiStore.selectedPose != SidekickPose.AUTO -> when (SidekickAiStore.selectedPose) {
                        SidekickPose.WALK -> SidekickAnimClip.WALK
                        SidekickPose.RUN -> SidekickAnimClip.RUN
                        SidekickPose.SIT_DOCK -> SidekickAnimClip.SIT_DOCK
                        SidekickPose.DANCE -> SidekickAnimClip.DANCE
                        SidekickPose.WAVE -> SidekickAnimClip.WAVE
                        SidekickPose.SPIN -> SidekickAnimClip.SPIN
                        SidekickPose.CHARGE_CHIBI -> SidekickAnimClip.CHARGE_CHIBI
                        else -> autoClip
                    }
                    else -> autoClip
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { tapReactNonce += 1 })
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { isDragging = true },
                                onDragEnd = {
                                    isDragging = false
                                    val pkg = anchor?.pkg ?: "global"
                                    SidekickOverlayPrefs.saveOffset(this@SidekickOverlayService, pkg, params.x, params.y)
                                },
                                onDragCancel = { isDragging = false }
                            ) { change, drag ->
                                change.consume()
                                params.x = (params.x + drag.x.toInt()).coerceIn(0, (dm.widthPixels - companionWPx).coerceAtLeast(0))
                                params.y = (params.y + drag.y.toInt()).coerceIn(0, (dm.heightPixels - companionHPx).coerceAtLeast(0))
                                curX = params.x
                                curY = params.y
                                runCatching { manager.updateViewLayout(this@apply, params) }
                            }
                        },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Subtle contact shadow ellipse (zero opaque box background)
                    Canvas(
                        modifier = Modifier
                            .width(86.dp)
                            .height(22.dp)
                    ) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.55f),
                                radius = (size.width * 0.52f).coerceAtLeast(1f)
                            ),
                            topLeft = Offset(0f, 0f),
                            size = Size(size.width, size.height)
                        )
                    }

                    val rigType = if (SidekickAiStore.selectedAvatar == SidekickAvatar.ANIME_3D_GIRL) {
                        RigCharacterType.MORA_ANIME_3D
                    } else {
                        RigCharacterType.ROBLOX_R15_3D
                    }
                    Sidekick3dRigCanvas(
                        character = rigType,
                        animClip = effectiveClip,
                        yawOverrideDeg = 0f,
                        isSpeaking = SidekickVoiceEngine.isSpeaking,
                        autoSpin = effectiveClip == SidekickAnimClip.SPIN,
                        showGroundShadow = true,
                        moraSkin = SidekickAiStore.moraSkin,
                        animDefId = SidekickAiStore.activeAnimDefId,
                        jiggleEnabled = SidekickAiStore.jiggleEnabled,
                        jigglePulseSeq = SidekickAiStore.jigglePulseSeq,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        composeView = view
        runCatching { manager.addView(view, params) }
    }

    companion object {
        fun syncService(ctx: Context) {
            val appCtx = ctx.applicationContext
            val intent = Intent(appCtx, SidekickOverlayService::class.java)
            if (SidekickOverlayPrefs.isOverlayEnabled(appCtx) && Settings.canDrawOverlays(appCtx)) {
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
    }
}
