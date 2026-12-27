package com.xos20.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Redmagic Game Space–inspired XBoost AI In-Game Cockpit Overlay.
 * Dual angled neon-crimson side blades in landscape (leaving the game center visible),
 * stacked obsidian-crimson sheet in portrait, pedestal CPU/GPU-Hz dials, 2x5 quick toggle grid,
 * floating app shortcuts, and live Sidekick AI avatar integration.
 */

enum class XBoostMode(val label: String, val desc: String) {
    LOW_POWER("Eco", "Conserve Battery & Thermals"),
    BALANCE("Balance", "Dynamic Clock & Stable FPS"),
    BOOST("Rise", "Maximum SoC Clock & Peak Mode")
}

enum class XBoostSideTab(val title: String) {
    ENHANCED_PLAY("Enhanced Play"),
    MESSAGE_IMMUNITY("Message Immunity"),
    PERFORMANCE_MODE("Performance mode"),
    FOLAX_ASSISTANT("Sidekick Assistant")
}

private val RmCrimson = Color(0xFFFF243A)
private val RmCrimsonGlow = Color(0xFFFF4D62)
private val RmCrimsonDark = Color(0xFF3A0A12)
private val RmObsidian = Color(0xE809090F)
private val RmPanel = Color(0xCC12121B)
private val RmTileOff = Color(0xFF1E1F2A)

@Composable
fun XosXBoostOverlay(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    xArenaEngine: XosXArenaEngine,
    installedApps: List<AppEntry> = emptyList(),
    onTriggerScreenshot: () -> Unit,
    onLaunchFloatingApp: (String) -> Unit
) {
    if (!isOpen) return

    val ctx = LocalContext.current
    LaunchedEffect(Unit) { SidekickAiStore.ensureLoaded(ctx) }

    val activePkg = xArenaEngine.activeGamePackage ?: "default_xboost"
    val gameCfg = remember(activePkg, xArenaEngine.configVersion) {
        xArenaEngine.getGameConfig(activePkg)
    }

    var selectedMode by remember(gameCfg.perfMode) {
        mutableStateOf(
            when (gameCfg.perfMode) {
                0 -> XBoostMode.LOW_POWER
                2 -> XBoostMode.BOOST
                else -> XBoostMode.BALANCE
            }
        )
    }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    // Real OS hardware telemetry
    val displayInfo = remember { xArenaEngine.getHardwareDisplayInfo() }
    var memTelemetry by remember { mutableStateOf(xArenaEngine.getMemoryTelemetry()) }
    var batteryTelemetry by remember { mutableStateOf(xArenaEngine.getLiveBatteryTelemetry()) }
    var netTelemetry by remember { mutableStateOf(xArenaEngine.getLiveNetworkTelemetry()) }
    val isScreenRecording by NotifStore.screenRecording.collectAsState()
    var isDndEnabled by remember { mutableStateOf(xArenaEngine.gamingDnd) }
    var isMemCleaned by remember { mutableStateOf(false) }
    var briLevel by remember {
        mutableFloatStateOf(
            runCatching { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }
                .getOrDefault(0.8f)
        )
    }
    var canDrawOverlay by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var clockText by remember {
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }

    val infiniteTransition = rememberInfiniteTransition(label = "redmagic_xboost_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    LaunchedEffect(Unit) {
        while (true) {
            memTelemetry = xArenaEngine.getMemoryTelemetry()
            batteryTelemetry = xArenaEngine.getLiveBatteryTelemetry()
            netTelemetry = xArenaEngine.getLiveNetworkTelemetry()
            canDrawOverlay = Settings.canDrawOverlays(ctx)
            clockText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(2000)
        }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2600L)
            statusBanner = null
        }
    }

    val cycleMode: () -> Unit = {
        val next = when (selectedMode) {
            XBoostMode.LOW_POWER -> XBoostMode.BALANCE
            XBoostMode.BALANCE -> XBoostMode.BOOST
            XBoostMode.BOOST -> XBoostMode.LOW_POWER
        }
        selectedMode = next
        val modeIndex = when (next) {
            XBoostMode.LOW_POWER -> 0
            XBoostMode.BALANCE -> 1
            XBoostMode.BOOST -> 2
        }
        xArenaEngine.updateGameConfig(gameCfg.copy(perfMode = modeIndex))
        vibrateTap(ctx)
        if (next == XBoostMode.BOOST) {
            SidekickAiStore.triggerMood(SidekickMood.BOOST)
        }
        statusBanner = "${next.label} mode • ${next.desc}"
    }

    val runRamFlush: () -> Unit = {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val beforeInfo = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        Runtime.getRuntime().gc()
        val afterInfo = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        memTelemetry = xArenaEngine.getMemoryTelemetry()
        isMemCleaned = true
        val deltaMb = ((afterInfo.availMem - beforeInfo.availMem) / (1024L * 1024L)).coerceAtLeast(0L)
        val msg = if (deltaMb > 0L) "Freed $deltaMb MB • ${memTelemetry.availGbFormatted} GB free"
        else "RAM compacted • ${memTelemetry.availGbFormatted} GB free"
        statusBanner = msg
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    val setBrightness: (Float) -> Unit = { value ->
        briLevel = value
        if (Settings.System.canWrite(ctx)) {
            Settings.System.putInt(
                ctx.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                (value * 255).toInt().coerceIn(1, 255)
            )
        } else {
            (ctx as? MainActivity)?.window?.let { w ->
                w.attributes = w.attributes.also { a -> a.screenBrightness = value.coerceIn(0.05f, 1f) }
            }
        }
    }

    val quickApps = remember(installedApps) {
        val candidates = installedApps.filter { it.pkg != OWN }.take(3)
        if (candidates.isNotEmpty()) candidates else listOf(
            AppEntry(OWN, "calc", "Calc", -1, 0),
            AppEntry(OWN, "notes", "Notes", -1, 0),
            AppEntry(OWN, "dialer", "Phone", -1, 0)
        )
    }

    val modeFraction = when (selectedMode) {
        XBoostMode.LOW_POWER -> 0.42f
        XBoostMode.BALANCE -> 0.68f
        XBoostMode.BOOST -> 0.96f
    }
    val cpuReadout = "${memTelemetry.percentUsed}%"
    val cpuSub = "${memTelemetry.availGbFormatted}G"
    val gpuReadout = "${displayInfo.currentRefreshRate}"
    val gpuSub = "Hz"

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.46f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
    ) {
        val isLandscape = maxWidth > maxHeight
        val hostMaxWidth = maxWidth

        if (isLandscape) {
            // TRUE REDMAGIC DUAL-WING LANDSCAPE COCKPIT
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // LEFT ANGLED CRIMSON BLADE WING
                RedmagicBladeWing(
                    isLeft = true,
                    pulse = pulse,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(hostMaxWidth.coerceAtMost(920.dp) * 0.36f)
                        .padding(vertical = 8.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* consume */ }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, end = 24.dp, top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top wing action strip: Home, Crosshair, Gamepad, Sidekick Studio
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WingTopIcon(Icons.Rounded.Home, "Home", false) { onDismiss() }
                            WingTopIcon(Icons.Rounded.CenterFocusStrong, "Crosshair", xArenaEngine.crosshairEnabled) {
                                xArenaEngine.toggleCrosshair()
                                statusBanner = if (xArenaEngine.crosshairEnabled) "Crosshair enabled" else "Crosshair hidden"
                            }
                            WingTopIcon(Icons.Rounded.Gamepad, "Mode", selectedMode == XBoostMode.BOOST, cycleMode)
                            WingTopIcon(Icons.Rounded.Settings, "Sidekick Settings", false) {
                                SidekickAiStore.showStudioDialog = true
                            }
                        }

                        // CPU Pedestal Dial + Rise/Balance/Eco button
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            RedmagicPedestalDial(
                                bigValue = cpuReadout,
                                unit = "RAM • $cpuSub",
                                footerLabel = "CPU",
                                progress = (memTelemetry.percentUsed / 100f).coerceIn(0.15f, 1f),
                                pulse = pulse
                            )
                            RedmagicCrimsonPill(
                                label = selectedMode.label,
                                active = selectedMode == XBoostMode.BOOST,
                                testTag = "xboost_rise_btn",
                                onClick = cycleMode
                            )
                        }

                        // Tactical Macro / Plugin cards (Crosshair, Eye Care, Light FX)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RedmagicMacroCard(
                                title = "Crosshair HUD",
                                subtitle = "Style ${xArenaEngine.crosshairStyle + 1}",
                                active = xArenaEngine.crosshairEnabled,
                                onClick = {
                                    if (xArenaEngine.crosshairEnabled) xArenaEngine.cycleCrosshairStyle()
                                    else xArenaEngine.toggleCrosshair()
                                }
                            )
                            RedmagicMacroCard(
                                title = "Eye Care Filter",
                                subtitle = if (xArenaEngine.eyeCareEnabled) "WARM ON" else "STANDARD",
                                active = xArenaEngine.eyeCareEnabled,
                                onClick = { xArenaEngine.toggleEyeCare() }
                            )
                        }

                        // Bottom Brightness + Signal Bar EQ
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.BrightnessMedium, "Brightness", tint = RmCrimsonGlow, modifier = Modifier.size(16.dp))
                            Slider(
                                value = briLevel,
                                onValueChange = setBrightness,
                                modifier = Modifier.weight(1f).height(24.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = RmCrimson,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }

                // RIGHT ANGLED CRIMSON BLADE WING
                RedmagicBladeWing(
                    isLeft = false,
                    pulse = pulse,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(hostMaxWidth.coerceAtMost(920.dp) * 0.38f)
                        .padding(vertical = 8.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* consume */ }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 24.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Floating Apps + Circular Sidekick Anime Avatar + Close
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                quickApps.take(2).forEachIndexed { idx, app ->
                                    val dotCols = listOf(Color(0xFF10B981), Color(0xFF38BDF8), Color(0xFFF59E0B))
                                    XBoostAppCircle(
                                        symbol = app.label.take(2).uppercase(),
                                        color = dotCols[idx % dotCols.size],
                                        onClick = {
                                            onLaunchFloatingApp(app.pkg)
                                            onDismiss()
                                        }
                                    )
                                }
                                // Circular Sidekick AI avatar button (opens Sidekick Studio!)
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, RmCrimson, CircleShape)
                                        .clickable { SidekickAiStore.showStudioDialog = true }
                                        .testTag("xboost_sidekick_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SidekickAvatarPortrait(
                                        avatar = SidekickAiStore.selectedAvatar,
                                        size = 32.dp,
                                        mood = SidekickAiStore.currentMood,
                                        flippedToBack = SidekickAiStore.flippedToBack,
                                        showRing = false,
                                        animate3d = false
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .clickable { onDismiss() }
                                    .testTag("xboost_close_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, "Close XBoost", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }

                        // GPU / Hz Pedestal Dial + Notification (DND) pill
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            RedmagicPedestalDial(
                                bigValue = gpuReadout,
                                unit = "${"%.0f".format(batteryTelemetry.tempCelsius)}°C",
                                footerLabel = gpuSub,
                                progress = modeFraction,
                                pulse = pulse
                            )
                            RedmagicCrimsonPill(
                                label = if (isDndEnabled) "DND ON" else "Notification",
                                active = isDndEnabled,
                                testTag = "xboost_dnd_btn",
                                onClick = {
                                    isDndEnabled = !isDndEnabled
                                    xArenaEngine.applyGamingDnd(isDndEnabled)
                                    statusBanner = if (isDndEnabled) "Gaming DND engaged" else "Notifications allowed"
                                }
                            )
                        }

                        // 2x5 Redmagic Crimson/Charcoal Icon Toggle Grid
                        RedmagicTileGrid(
                            displayInfo = displayInfo,
                            gameCfg = gameCfg,
                            xArenaEngine = xArenaEngine,
                            isDndEnabled = isDndEnabled,
                            isScreenRecording = isScreenRecording,
                            isMemCleaned = isMemCleaned,
                            briLevel = briLevel,
                            onToggleSmartFps = {
                                val next = !gameCfg.smartFps
                                xArenaEngine.updateGameConfig(gameCfg.copy(smartFps = next))
                                statusBanner = if (next) "Smart ${displayInfo.maxSupportedRate}Hz ON" else "Standard Hz"
                            },
                            onShowInfo = {
                                statusBanner = "RAM ${memTelemetry.percentUsed}% • ${netTelemetry.transport} ${netTelemetry.linkDownMbps}Mbps • ${batteryTelemetry.percent}%"
                            },
                            onToggleDnd = {
                                isDndEnabled = !isDndEnabled
                                xArenaEngine.applyGamingDnd(isDndEnabled)
                                statusBanner = if (isDndEnabled) "DND ON" else "DND OFF"
                            },
                            onToggleBriLock = { xArenaEngine.toggleBrightnessLock(briLevel) },
                            onToggleScreenRec = {
                                val active = NotifStore.toggleScreenRecording()
                                statusBanner = if (active) "Screen recording started" else "Screen recording stopped"
                            },
                            onOptimizeRam = runRamFlush,
                            onToggleCrosshair = { xArenaEngine.toggleCrosshair() },
                            onToggleEyeCare = { xArenaEngine.toggleEyeCare() },
                            onScreenshot = {
                                onDismiss()
                                onTriggerScreenshot()
                            },
                            onOpenSidekick = { SidekickAiStore.showStudioDialog = true },
                            columns = 5
                        )
                    }
                }

                // Floating center status toast badge (only when triggered)
                statusBanner?.let { msg ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xEE14070B))
                            .border(1.dp, RmCrimson.copy(alpha = 0.75f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(msg, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }

                // Bottom angular Redmagic Telemetry Dock Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE60B0B12))
                        .border(1.dp, RmCrimson.copy(alpha = 0.5f * pulse), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "VOID ARENA",
                        color = RmCrimsonGlow,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        "$clockText • ${batteryTelemetry.percent}% • ${netTelemetry.linkDownMbps} Mb/s",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                    if (!canDrawOverlay) {
                        Text(
                            "Grant Overlay",
                            color = Color(0xFFFBBF24),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        } else {
            // PORTRAIT STACKED REDMAGIC COCKPIT SHEET
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 14.dp, vertical = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xF514090E), Color(0xF50B0B12), Color(0xF508080D))
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.verticalGradient(
                            listOf(RmCrimson.copy(alpha = pulse), RmCrimsonDark, RmCrimson.copy(alpha = 0.55f))
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* consume */ }
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Brush.linearGradient(listOf(RmCrimson, Color(0xFF991B1B)))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text(
                                    "GAME SPACE",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.4.sp
                                )
                                Text(
                                    "$clockText • ${batteryTelemetry.percent}% • ${"%.1f".format(batteryTelemetry.tempCelsius)}°C",
                                    color = RmCrimsonGlow,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Sidekick AI Avatar Shortcut
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, RmCrimson, CircleShape)
                                    .clickable { SidekickAiStore.showStudioDialog = true }
                                    .testTag("xboost_sidekick_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                SidekickAvatarPortrait(
                                    avatar = SidekickAiStore.selectedAvatar,
                                    size = 34.dp,
                                    mood = SidekickAiStore.currentMood,
                                    flippedToBack = SidekickAiStore.flippedToBack,
                                    showRing = false,
                                    animate3d = false
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.09f))
                                    .clickable { onDismiss() }
                                    .testTag("xboost_close_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, "Close XBoost", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Dual Redmagic Pedestal Dials
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RedmagicPedestalDial(
                                bigValue = cpuReadout,
                                unit = "RAM • $cpuSub",
                                footerLabel = "CPU",
                                progress = (memTelemetry.percentUsed / 100f).coerceIn(0.15f, 1f),
                                pulse = pulse
                            )
                            RedmagicCrimsonPill(
                                label = selectedMode.label,
                                active = selectedMode == XBoostMode.BOOST,
                                testTag = "xboost_rise_btn",
                                onClick = cycleMode
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RedmagicPedestalDial(
                                bigValue = gpuReadout,
                                unit = "${"%.0f".format(batteryTelemetry.tempCelsius)}°C",
                                footerLabel = gpuSub,
                                progress = modeFraction,
                                pulse = pulse
                            )
                            RedmagicCrimsonPill(
                                label = if (isDndEnabled) "DND ON" else "Notification",
                                active = isDndEnabled,
                                testTag = "xboost_dnd_btn",
                                onClick = {
                                    isDndEnabled = !isDndEnabled
                                    xArenaEngine.applyGamingDnd(isDndEnabled)
                                    statusBanner = if (isDndEnabled) "Gaming DND engaged" else "Notifications allowed"
                                }
                            )
                        }
                    }

                    // 3-Mode Selector Strip [Eco | Balance | Rise]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0A0A11))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        XBoostMode.entries.forEach { mode ->
                            val isSel = selectedMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isSel) Brush.horizontalGradient(listOf(RmCrimson, Color(0xFFB91C1C)))
                                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    )
                                    .clickable {
                                        selectedMode = mode
                                        val idx = when (mode) {
                                            XBoostMode.LOW_POWER -> 0
                                            XBoostMode.BALANCE -> 1
                                            XBoostMode.BOOST -> 2
                                        }
                                        xArenaEngine.updateGameConfig(gameCfg.copy(perfMode = idx))
                                        vibrateTap(ctx)
                                        if (mode == XBoostMode.BOOST) SidekickAiStore.triggerMood(SidekickMood.BOOST)
                                        statusBanner = "${mode.label}: ${mode.desc}"
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    mode.label,
                                    color = if (isSel) Color.White else Color.White.copy(alpha = 0.55f),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    // 2x5 Quick Toggle Icon Grid
                    RedmagicTileGrid(
                        displayInfo = displayInfo,
                        gameCfg = gameCfg,
                        xArenaEngine = xArenaEngine,
                        isDndEnabled = isDndEnabled,
                        isScreenRecording = isScreenRecording,
                        isMemCleaned = isMemCleaned,
                        briLevel = briLevel,
                        onToggleSmartFps = {
                            val next = !gameCfg.smartFps
                            xArenaEngine.updateGameConfig(gameCfg.copy(smartFps = next))
                            statusBanner = if (next) "Smart ${displayInfo.maxSupportedRate}Hz ON" else "Standard Hz"
                        },
                        onShowInfo = {
                            statusBanner = "RAM ${memTelemetry.percentUsed}% • ${netTelemetry.transport} ${netTelemetry.linkDownMbps}Mbps"
                        },
                        onToggleDnd = {
                            isDndEnabled = !isDndEnabled
                            xArenaEngine.applyGamingDnd(isDndEnabled)
                        },
                        onToggleBriLock = { xArenaEngine.toggleBrightnessLock(briLevel) },
                        onToggleScreenRec = {
                            val active = NotifStore.toggleScreenRecording()
                            statusBanner = if (active) "Screen recording started" else "Screen recording stopped"
                        },
                        onOptimizeRam = runRamFlush,
                        onToggleCrosshair = { xArenaEngine.toggleCrosshair() },
                        onToggleEyeCare = { xArenaEngine.toggleEyeCare() },
                        onScreenshot = {
                            onDismiss()
                            onTriggerScreenshot()
                        },
                        onOpenSidekick = { SidekickAiStore.showStudioDialog = true },
                        columns = 5
                    )

                    // Quick Floating Apps Row + Light FX
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            quickApps.forEachIndexed { idx, app ->
                                val cols = listOf(Color(0xFF10B981), Color(0xFF38BDF8), Color(0xFFF59E0B))
                                XBoostAppCircle(
                                    symbol = app.label.take(2).uppercase(),
                                    color = cols[idx % cols.size],
                                    onClick = {
                                        onLaunchFloatingApp(app.pkg)
                                        onDismiss()
                                    }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .clickable {
                                        Toast.makeText(ctx, "Launch apps in floating window", Toast.LENGTH_SHORT).show()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, "Add floating app", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = statusBanner ?: "${netTelemetry.transport} ${netTelemetry.linkDownMbps} Mb/s",
                            color = if (statusBanner != null) RmCrimsonGlow else Color.White.copy(alpha = 0.72f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }

                    // Brightness Slider + Lock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.BrightnessMedium, "Brightness", tint = RmCrimsonGlow, modifier = Modifier.size(16.dp))
                        Slider(
                            value = briLevel,
                            onValueChange = setBrightness,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = RmCrimson,
                                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                            )
                        )
                        Text(
                            if (xArenaEngine.brightnessLocked) "LOCKED" else "BRI LOCK",
                            color = if (xArenaEngine.brightnessLocked) RmCrimsonGlow else Color.White.copy(alpha = 0.65f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { xArenaEngine.toggleBrightnessLock(briLevel) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    if (!canDrawOverlay) {
                        Text(
                            "Tap to grant Floating Overlay permission",
                            color = Color(0xFFFBBF24),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}

private fun vibrateTap(ctx: Context) {
    runCatching {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vib?.vibrate(VibrationEffect.createOneShot(26, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

@Composable
private fun RedmagicBladeWing(
    isLeft: Boolean,
    pulse: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val slant = 28.dp.toPx()
            val midY = h * 0.48f

            val bodyPath = Path().apply {
                if (isLeft) {
                    moveTo(0f, 0f)
                    lineTo(w - slant, 0f)
                    lineTo(w, midY)
                    lineTo(w - slant, h)
                    lineTo(0f, h)
                    close()
                } else {
                    moveTo(w, 0f)
                    lineTo(slant, 0f)
                    lineTo(0f, midY)
                    lineTo(slant, h)
                    lineTo(w, h)
                    close()
                }
            }
            drawPath(
                path = bodyPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xE813080C), RmObsidian, Color(0xEE08080E))
                )
            )

            // Glowing crimson angled blade rail
            val edgePath = Path().apply {
                if (isLeft) {
                    moveTo(w - slant, 0f)
                    lineTo(w, midY)
                    lineTo(w - slant, h)
                } else {
                    moveTo(slant, 0f)
                    lineTo(0f, midY)
                    lineTo(slant, h)
                }
            }
            drawPath(
                path = edgePath,
                color = RmCrimson.copy(alpha = 0.28f * pulse),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = edgePath,
                color = RmCrimsonGlow.copy(alpha = 0.92f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        content()
    }
}

@Composable
private fun RedmagicPedestalDial(
    bigValue: String,
    unit: String,
    footerLabel: String,
    progress: Float,
    pulse: Float
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = bigValue,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.5.sp
        )
        Text(
            text = unit,
            color = RmCrimsonGlow,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(106.dp)
                .height(42.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Glowing 3D perspective ellipse pedestal
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(RmCrimson.copy(alpha = 0.42f * pulse), Color.Transparent),
                        center = Offset(w / 2f, h * 0.62f),
                        radius = w * 0.55f
                    ),
                    topLeft = Offset(0f, h * 0.14f),
                    size = Size(w, h * 0.8f)
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.14f),
                    startAngle = 160f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(w * 0.08f, h * 0.18f),
                    size = Size(w * 0.84f, h * 0.58f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.horizontalGradient(listOf(RmCrimson, RmCrimsonGlow, Color(0xFFFF8593))),
                    startAngle = 160f,
                    sweepAngle = (220f * progress.coerceIn(0.08f, 1f)),
                    useCenter = false,
                    topLeft = Offset(w * 0.08f, h * 0.18f),
                    size = Size(w * 0.84f, h * 0.58f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawOval(
                    color = RmCrimson.copy(alpha = 0.72f),
                    topLeft = Offset(w * 0.22f, h * 0.30f),
                    size = Size(w * 0.56f, h * 0.32f),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
            Text(
                text = footerLabel,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun RedmagicCrimsonPill(
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (active) Brush.horizontalGradient(listOf(RmCrimson, Color(0xFFB91C1C)))
                else Brush.horizontalGradient(listOf(Color(0xFF281217), Color(0xFF1A1014)))
            )
            .border(
                width = 1.dp,
                color = if (active) RmCrimsonGlow else RmCrimson.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun RedmagicMacroCard(
    title: String,
    subtitle: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) RmCrimsonDark.copy(alpha = 0.85f) else RmPanel)
            .border(1.dp, if (active) RmCrimson else Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(
            subtitle,
            color = if (active) RmCrimsonGlow else Color.White.copy(alpha = 0.55f),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun WingTopIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(32.dp)
            .clip(CircleShape)
            .background(if (active) RmCrimson else Color.White.copy(alpha = 0.1f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun XBoostAppCircle(
    symbol: String,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
    }
}

private data class RmGridTile(
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun RedmagicTileGrid(
    displayInfo: DisplayHardwareInfo,
    gameCfg: PerGameXArenaConfig,
    xArenaEngine: XosXArenaEngine,
    isDndEnabled: Boolean,
    isScreenRecording: Boolean,
    isMemCleaned: Boolean,
    briLevel: Float,
    onToggleSmartFps: () -> Unit,
    onShowInfo: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleBriLock: () -> Unit,
    onToggleScreenRec: () -> Unit,
    onOptimizeRam: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onToggleEyeCare: () -> Unit,
    onScreenshot: () -> Unit,
    onOpenSidekick: () -> Unit,
    columns: Int
) {
    val tiles = listOf(
        RmGridTile("${displayInfo.currentRefreshRate}Hz", Icons.Rounded.Speed, gameCfg.smartFps, onToggleSmartFps),
        RmGridTile("Info", Icons.Rounded.Info, false, onShowInfo),
        RmGridTile("DND", if (isDndEnabled) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, isDndEnabled, onToggleDnd),
        RmGridTile("Bri", if (xArenaEngine.brightnessLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, xArenaEngine.brightnessLocked, onToggleBriLock),
        RmGridTile("Rec", Icons.Rounded.Videocam, isScreenRecording, onToggleScreenRec),
        RmGridTile("RAM", Icons.Rounded.CleaningServices, isMemCleaned, onOptimizeRam),
        RmGridTile("Aim", Icons.Rounded.CenterFocusStrong, xArenaEngine.crosshairEnabled, onToggleCrosshair),
        RmGridTile("Eye", Icons.Rounded.RemoveRedEye, xArenaEngine.eyeCareEnabled, onToggleEyeCare),
        RmGridTile("Shot", Icons.Rounded.PhotoCamera, false, onScreenshot),
        RmGridTile("AI", Icons.Rounded.AutoAwesome, SidekickAiStore.floatingEnabled, onOpenSidekick)
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        tiles.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { t ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (t.active) RmCrimson else RmTileOff)
                            .border(
                                width = 1.dp,
                                color = if (t.active) RmCrimsonGlow else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { t.onClick() }
                            .padding(vertical = 7.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(t.icon, t.label, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = t.label,
                            color = Color.White.copy(alpha = if (t.active) 1f else 0.78f),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Draggable Floating XBoost AI Orb + Crosshair Reticle HUD + Eye-Care filter overlay.
 * Preserved intact across XArena / gaming sessions.
 */
@Composable
fun XBoostFloatingOrbHost(
    xArenaEngine: XosXArenaEngine,
    onOpenCockpit: () -> Unit,
    onTriggerScreenshot: () -> Unit
) {
    if (xArenaEngine.eyeCareEnabled) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x28FF9800))
        )
    }

    if (xArenaEngine.crosshairEnabled) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(34.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val col = Color(0xFF00E5FF)
                when (xArenaEngine.crosshairStyle) {
                    0 -> {
                        drawCircle(col, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(Color.Black, radius = 4.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
                    }
                    1 -> {
                        val arm = 10.dp.toPx()
                        val gap = 3.dp.toPx()
                        drawLine(col, Offset(cx - arm, cy), Offset(cx - gap, cy), strokeWidth = 2.dp.toPx())
                        drawLine(col, Offset(cx + gap, cy), Offset(cx + arm, cy), strokeWidth = 2.dp.toPx())
                        drawLine(col, Offset(cx, cy - arm), Offset(cx, cy - gap), strokeWidth = 2.dp.toPx())
                        drawLine(col, Offset(cx, cy + gap), Offset(cx, cy + arm), strokeWidth = 2.dp.toPx())
                        drawCircle(col, radius = 1.8.dp.toPx(), center = Offset(cx, cy))
                    }
                    else -> {
                        drawCircle(col, radius = 11.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.8.dp.toPx()))
                        drawCircle(Color(0xFFF43F5E), radius = 2.4.dp.toPx(), center = Offset(cx, cy))
                    }
                }
            }
        }
    }

    if (!xArenaEngine.isSessionActive && !xArenaEngine.crosshairEnabled && !xArenaEngine.eyeCareEnabled) return

    var orbX by remember { mutableFloatStateOf(24f) }
    var orbY by remember { mutableFloatStateOf(320f) }
    var radialOpen by remember { mutableStateOf(false) }
    var mem by remember { mutableStateOf(xArenaEngine.getMemoryTelemetry()) }
    var bat by remember { mutableStateOf(xArenaEngine.getLiveBatteryTelemetry()) }

    LaunchedEffect(Unit) {
        while (true) {
            mem = xArenaEngine.getMemoryTelemetry()
            bat = xArenaEngine.getLiveBatteryTelemetry()
            delay(3000)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .offset { IntOffset(orbX.roundToInt(), orbY.roundToInt()) }
                .pointerInput(Unit) {
                    detectDragGestures { ch, drag ->
                        ch.consume()
                        orbX = (orbX + drag.x).coerceAtLeast(8f)
                        orbY = (orbY + drag.y).coerceAtLeast(60f)
                    }
                },
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xEE1F0B10), Color(0xEE0F0F17))))
                    .border(1.5.dp, RmCrimson, CircleShape)
                    .clickable { radialOpen = !radialOpen }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(RmCrimson, Color(0xFF991B1B)))),
                    contentAlignment = Alignment.Center
                ) {
                    Text("X", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    "${mem.percentUsed}% • ${"%.0f".format(bat.tempCelsius)}°",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            AnimatedVisibility(visible = radialOpen) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xF00B0B14))
                        .border(1.dp, RmCrimson.copy(0.65f), RoundedCornerShape(16.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OrbMenuAction("Open XBoost Cockpit", Icons.Rounded.Speed, RmCrimsonGlow) {
                        radialOpen = false
                        onOpenCockpit()
                    }
                    OrbMenuAction(
                        if (xArenaEngine.crosshairEnabled) "Crosshair: ON" else "Tactical Crosshair",
                        Icons.Rounded.CenterFocusStrong,
                        Color(0xFF38BDF8)
                    ) { xArenaEngine.toggleCrosshair() }
                    OrbMenuAction(
                        if (xArenaEngine.gamingDnd) "DND: ON" else "Message Immunity",
                        Icons.Rounded.NotificationsOff,
                        Color(0xFFA78BFA)
                    ) { xArenaEngine.toggleGamingDnd() }
                    OrbMenuAction(
                        if (xArenaEngine.eyeCareEnabled) "EyeCare: ON" else "EyeCare Filter",
                        Icons.Rounded.RemoveRedEye,
                        Color(0xFFFBBF24)
                    ) { xArenaEngine.toggleEyeCare() }
                    OrbMenuAction("Sidekick Studio", Icons.Rounded.Lightbulb, RmCrimsonGlow) {
                        radialOpen = false
                        SidekickAiStore.showStudioDialog = true
                    }
                    OrbMenuAction("Capture Screenshot", Icons.Rounded.PhotoCamera, Color(0xFF10B981)) {
                        radialOpen = false
                        onTriggerScreenshot()
                    }
                    OrbMenuAction("End Orb Session", Icons.Rounded.Close, Color(0xFFF43F5E)) {
                        radialOpen = false
                        xArenaEngine.endGamingSession()
                    }
                }
            }
        }
    }
}

@Composable
private fun OrbMenuAction(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(0.06f))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}
