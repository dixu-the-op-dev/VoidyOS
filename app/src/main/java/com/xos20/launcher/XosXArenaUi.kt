package com.xos20.launcher

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalMall
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import com.xos20.launcher.liquidglass.GlassRoot as EngineGlassRoot
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.LiquidGlassConfig
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import com.xos20.launcher.liquidglass.LocalGlassEnv
import com.xos20.launcher.liquidglass.LocalIsLightWallpaper
import com.xos20.launcher.liquidglass.LocalTextColorMode
import com.xos20.launcher.liquidglass.forDarkHud
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class XArenaSubScreen {
    HOME, CONTROL_PANEL, EDGE_MISTOUCH, ESPORTS
}

internal fun ps5PosterForGame(title: String, pkg: String): Int {
    val key = "$title $pkg".lowercase()
    return when {
        key.contains("asphalt") || key.contains("racing") || key.contains("forza") ||
            key.contains("rally") || key.contains("kart") ||
            Regex("\\b(drift|speed|gran)\\b").containsMatchIn(key) ->
            com.example.R.drawable.img_ps5_poster_racing
        key.contains("pubg") || key.contains("call of duty") ||
            key.contains("free fire") || key.contains("fortnite") ||
            key.contains("shooter") || key.contains("valorant") || key.contains("apex") ||
            key.contains("bgmi") || Regex("\\b(cod|fps)\\b").containsMatchIn(key) ->
            com.example.R.drawable.img_ps5_poster_fps
        key.contains("moba") || key.contains("wildrift") || key.contains("brawl") ||
            key.contains("league") || key.contains("legends") ||
            key.contains("chess") || key.contains("esport") || key.contains("clash") ||
            Regex("\\barena\\b").containsMatchIn(key) ->
            com.example.R.drawable.img_ps5_poster_esports
        else ->
            com.example.R.drawable.img_ps5_poster_rpg
    }
}

@Composable
fun XosXArenaHubScreen(
    xArenaEngine: XosXArenaEngine,
    installedApps: List<AppEntry>,
    onLaunchGame: (String) -> Unit,
    onOpenXBoost: () -> Unit,
    onExit: () -> Unit
) {
    var subScreen by remember { mutableStateOf(XArenaSubScreen.HOME) }
    var selectedGameIndex by remember { mutableIntStateOf(0) }
    var showAddGameDialog by remember { mutableStateOf(false) }
    var showDetectedGamesDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val radarResults by XosGameRadar.results.collectAsState()

    BackHandler {
        if (subScreen != XArenaSubScreen.HOME) {
            subScreen = XArenaSubScreen.HOME
        } else {
            onExit()
        }
    }

    val games = remember(installedApps, xArenaEngine.customGamePackages.size, radarResults) {
        installedApps.filter { xArenaEngine.isGame(it) }
    }
    val activePkg = games.getOrNull(selectedGameIndex.coerceIn(0, (games.size - 1).coerceAtLeast(0)))?.pkg
        ?: "default_arena_profile"
    val activeLabel = games.getOrNull(selectedGameIndex.coerceIn(0, (games.size - 1).coerceAtLeast(0)))?.label
        ?: "Global Arena Profile"

    CompositionLocalProvider(
        LocalIsLightWallpaper provides false,
        LocalTextColorMode provides 2,
        LocalGlassEnv provides null
    ) {
        AnimatedContent(
            targetState = subScreen,
            transitionSpec = {
                (fadeIn(Springs.figma()) + scaleIn(Springs.figma(), initialScale = 0.96f)) togetherWith
                    fadeOut(Springs.smooth())
            },
            label = "xarena_subscreen_transition"
        ) { currentScreen ->
            when (currentScreen) {
                XArenaSubScreen.ESPORTS -> {
                    XArenaEsportsScreen(
                        xArenaEngine = xArenaEngine,
                        installedApps = installedApps,
                        onLaunchGame = onLaunchGame,
                        onOpenXBoost = onOpenXBoost,
                        onExitEsports = { subScreen = XArenaSubScreen.HOME },
                        onOpenControlPanel = { subScreen = XArenaSubScreen.CONTROL_PANEL },
                        onOpenEdgeMistouch = { subScreen = XArenaSubScreen.EDGE_MISTOUCH }
                    )
                }
                XArenaSubScreen.CONTROL_PANEL -> {
                    XArenaControlPanelScreen(
                        pkg = activePkg,
                        gameTitle = activeLabel,
                        xArenaEngine = xArenaEngine,
                        onOpenEdgeMistouch = { subScreen = XArenaSubScreen.EDGE_MISTOUCH },
                        onRequestReset = { showResetConfirm = true },
                        onBack = { subScreen = XArenaSubScreen.HOME }
                    )
                }
                XArenaSubScreen.EDGE_MISTOUCH -> {
                    XArenaEdgeMistouchScreen(
                        pkg = activePkg,
                        gameTitle = activeLabel,
                        xArenaEngine = xArenaEngine,
                        onBack = { subScreen = XArenaSubScreen.CONTROL_PANEL }
                    )
                }
                XArenaSubScreen.HOME -> {
                    XArenaHomeScreen(
                        games = games,
                        selectedIndex = selectedGameIndex.coerceIn(0, (games.size - 1).coerceAtLeast(0)),
                        onSelectIndex = { selectedGameIndex = it },
                        activePkg = activePkg,
                        activeLabel = activeLabel,
                        xArenaEngine = xArenaEngine,
                        onLaunchGame = onLaunchGame,
                        onOpenXBoost = onOpenXBoost,
                        onOpenAddGame = { showAddGameDialog = true },
                        onOpenRadar = { showDetectedGamesDialog = true },
                        onOpenControlPanel = { subScreen = XArenaSubScreen.CONTROL_PANEL },
                        onOpenEsports = { subScreen = XArenaSubScreen.ESPORTS },
                        onExit = onExit
                    )
                }
            }
        }

        if (showAddGameDialog) {
            XArenaAddGameDialog(
                xArenaEngine = xArenaEngine,
                installedApps = installedApps,
                onDismiss = { showAddGameDialog = false }
            )
        }
        if (showDetectedGamesDialog) {
            DetectedGamesDialog(
                apps = installedApps,
                onDismiss = { showDetectedGamesDialog = false }
            )
        }

        if (showResetConfirm) {
            XosGlassModalDialog(
                onDismiss = { showResetConfirm = false },
                accentColor = Color(0xFF38BDF8)
            ) {
                Text("Restore XArena Defaults?", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Reset all tuning sliders, GPU/Touch preferences, and Esports toggles for $activeLabel back to balanced factory defaults.",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.5.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showResetConfirm = false }) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.72f))
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        xArenaEngine.restoreGameDefaults(activePkg)
                        showResetConfirm = false
                    }) {
                        Text("Restore", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun ps5TaglineForGame(title: String, pkg: String): String {
    val key = "$title $pkg".lowercase()
    return when {
        key.contains("asphalt") || key.contains("racing") || key.contains("forza") || key.contains("kart") ->
            "Full Throttle. Zero Compromise."
        key.contains("pubg") || key.contains("call of duty") || key.contains("free fire") || key.contains("bgmi") || key.contains("valorant") ->
            "Lock In. Outshoot Everyone."
        key.contains("moba") || key.contains("wildrift") || key.contains("brawl") || key.contains("legends") ->
            "Dominate Every Lane."
        else -> "Be Greater. Be Yourself."
    }
}

@Composable
private fun XArenaHomeScreen(
    games: List<AppEntry>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    activePkg: String,
    activeLabel: String,
    xArenaEngine: XosXArenaEngine,
    onLaunchGame: (String) -> Unit,
    onOpenXBoost: () -> Unit,
    onOpenAddGame: () -> Unit,
    onOpenRadar: () -> Unit = {},
    onOpenControlPanel: () -> Unit,
    onOpenEsports: () -> Unit,
    onExit: () -> Unit
) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { SidekickAiStore.ensureLoaded(ctx) }
    val gameCfg = remember(activePkg, xArenaEngine.configVersion) {
        xArenaEngine.getGameConfig(activePkg)
    }
    val radarProfile = remember(gameCfg.perfMode) {
        xArenaEngine.getRadarProfileForMode(gameCfg.perfMode)
    }

    var battery by remember { mutableStateOf(xArenaEngine.getLiveBatteryTelemetry()) }
    var mem by remember { mutableStateOf(xArenaEngine.getMemoryTelemetry()) }
    var net by remember { mutableStateOf(xArenaEngine.getLiveNetworkTelemetry()) }
    val disp = remember { xArenaEngine.getHardwareDisplayInfo() }
    val nowMs by rememberTick(15000)
    val clockText = remember(nowMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs)) }

    var showModeDropdown by remember { mutableStateOf(false) }
    var lobbyTab by remember { mutableIntStateOf(0) } // 0 = Game Lobby, 1 = Super Base

    LaunchedEffect(Unit) {
        while (true) {
            battery = xArenaEngine.getLiveBatteryTelemetry()
            mem = xArenaEngine.getMemoryTelemetry()
            net = xArenaEngine.getLiveNetworkTelemetry()
            delay(3000)
        }
    }
    val sessionDurationText = remember(battery, xArenaEngine.isSessionActive) {
        xArenaEngine.getFormattedSessionDuration()
    }
    val hasGames = games.isNotEmpty()
    val rawStudioGlass = LiquidGlassManager.activeConfig
    val studioGlass = remember(rawStudioGlass) { rawStudioGlass.forDarkHud() }
    val arenaQuality = LiquidGlassPerformance.quality(LiquidGlassManager.activePerfProfile)
    val redAccent = Color(0xFFFF243A)
    val redDeep = Color(0xFF7F0C1B)
    val activePosterRes = remember(activeLabel, activePkg) {
        ps5PosterForGame(activeLabel, activePkg)
    }

    EngineGlassRoot(
        blurred = null,
        blurScale = 1f,
        quality = arenaQuality,
        active = false,
        backdrop = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF06070B))
            ) {
                // Subtle selected game artwork bleed under the Redmagic carbon-hex reactor
                Crossfade(
                    targetState = activePosterRes,
                    animationSpec = tween(durationMillis = 360),
                    label = "rm_poster_bg"
                ) { posterRes ->
                    Image(
                        painter = painterResource(posterRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0.16f }
                    )
                }
                // Authentic Redmagic carbon-hex pattern + crimson turbine reactor backdrop
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val cy = h * 0.50f
                    val minDim = minOf(w, h)

                    // Hex carbon weave mesh
                    val hexR = 26f
                    val dx = hexR * 1.732f
                    val dy = hexR * 1.5f
                    val cols = (w / dx).toInt() + 2
                    val rows = (h / dy).toInt() + 2
                    val hexPath = Path()
                    val strokeColor = Color.White.copy(alpha = 0.032f)
                    for (r in 0..rows) {
                        val oy = r * dy
                        val xOff = if (r % 2 == 0) 0f else dx * 0.5f
                        for (c in 0..cols) {
                            val ox = c * dx + xOff
                            hexPath.reset()
                            for (k in 0..5) {
                                val ang = (PI / 3.0) * k - PI / 6.0
                                val px = ox + hexR * cos(ang).toFloat()
                                val py = oy + hexR * sin(ang).toFloat()
                                if (k == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                            }
                            hexPath.close()
                            drawPath(hexPath, color = strokeColor, style = Stroke(width = 1f))
                        }
                    }

                    // Diagonal cyber armor chevron bands
                    val armorCol = Color(0xFF14090D).copy(alpha = 0.72f)
                    drawLine(redAccent.copy(alpha = 0.18f), Offset(0f, h * 0.24f), Offset(w * 0.22f, cy), strokeWidth = 2.5f)
                    drawLine(redAccent.copy(alpha = 0.18f), Offset(0f, h * 0.76f), Offset(w * 0.22f, cy), strokeWidth = 2.5f)
                    drawLine(redAccent.copy(alpha = 0.18f), Offset(w, h * 0.24f), Offset(w * 0.78f, cy), strokeWidth = 2.5f)
                    drawLine(redAccent.copy(alpha = 0.18f), Offset(w, h * 0.76f), Offset(w * 0.78f, cy), strokeWidth = 2.5f)

                    // Center Redmagic Reactor Radial Glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to redAccent.copy(alpha = 0.48f),
                            0.38f to redDeep.copy(alpha = 0.36f),
                            0.72f to armorCol.copy(alpha = 0.15f),
                            1.0f to Color.Transparent,
                            center = Offset(cx, cy),
                            radius = minDim * 0.56f
                        ),
                        radius = minDim * 0.56f,
                        center = Offset(cx, cy)
                    )
                    // Outer concentric HUD arcs
                    drawCircle(
                        color = redAccent.copy(alpha = 0.40f),
                        radius = minDim * 0.34f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.2f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.10f),
                        radius = minDim * 0.38f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.2f)
                    )
                    drawArc(
                        color = redAccent.copy(alpha = 0.90f),
                        startAngle = -55f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(cx - minDim * 0.34f, cy - minDim * 0.34f),
                        size = Size(minDim * 0.68f, minDim * 0.68f),
                        style = Stroke(width = 5f)
                    )
                    drawArc(
                        color = redAccent.copy(alpha = 0.90f),
                        startAngle = 125f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(cx - minDim * 0.34f, cy - minDim * 0.34f),
                        size = Size(minDim * 0.68f, minDim * 0.68f),
                        style = Stroke(width = 5f)
                    )
                    drawCircle(
                        color = Color(0xFF0A0B10).copy(alpha = 0.92f),
                        radius = minDim * 0.14f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = redAccent.copy(alpha = 0.80f),
                        radius = minDim * 0.14f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f)
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. REDMAGIC Top Telemetry Bar (Wordmark • 2-Mode Dropdown • Telemetry • Radar • Sidekick • Settings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onExit() }
                            .testTag("xarena_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xAA11131A))
                                .border(1.dp, redAccent.copy(alpha = 0.50f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "RED ARENA",
                                color = Color.White,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.6.sp
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(redAccent)
                            )
                        }
                        Text(
                            text = "$clockText • ${disp.currentRefreshRate}Hz • ${battery.percent}% • ${"%.1f".format(battery.tempCelsius)}°C",
                            color = Color.White.copy(alpha = 0.64f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Preserved 2-mode dropdown: Standard Mode (Default XBoost) vs Esports Mode (Auto DND)
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (xArenaEngine.esportsModeActive) redDeep.copy(alpha = 0.72f) else Color(0xAA13161E))
                                .border(1.dp, if (xArenaEngine.esportsModeActive) redAccent else Color.White.copy(alpha = 0.24f), RoundedCornerShape(8.dp))
                                .clickable { showModeDropdown = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("xarena_mode_dropdown"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (xArenaEngine.esportsModeActive) "Esports" else "Standard",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(Icons.Rounded.KeyboardArrowDown, "Mode Dropdown", tint = redAccent, modifier = Modifier.size(14.dp))
                        }

                        XosGlassActionMenu(
                            expanded = showModeDropdown,
                            onDismiss = { showModeDropdown = false },
                            accentColor = redAccent,
                            items = listOf(
                                XosGlassMenuItem(
                                    label = "Standard Mode (Default XBoost)",
                                    icon = Icons.Rounded.Bolt,
                                    selected = !xArenaEngine.esportsModeActive
                                ) {
                                    xArenaEngine.setEsportsMode(false)
                                },
                                XosGlassMenuItem(
                                    label = "Esports Mode • Auto DND",
                                    icon = Icons.Rounded.SportsEsports,
                                    selected = xArenaEngine.esportsModeActive
                                ) {
                                    xArenaEngine.setEsportsMode(true)
                                    onOpenEsports()
                                }
                            )
                        )
                    }
                }

                // Right utility strip: Radar, Sidekick Avatar button, Control Panel, XBoost Cockpit
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenRadar,
                        modifier = Modifier.testTag("xarena_game_radar_btn")
                    ) {
                        Icon(Icons.Rounded.Radar, contentDescription = "Game Radar", tint = redAccent, modifier = Modifier.size(21.dp))
                    }
                    if (SidekickAiStore.showInArena) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    SidekickAiStore.showStudioDialog = true
                                }
                                .testTag("xarena_sidekick_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            SidekickAvatarPortrait(
                                avatar = SidekickAiStore.selectedAvatar,
                                size = 36.dp,
                                mood = SidekickAiStore.currentMood,
                                flippedToBack = SidekickAiStore.flippedToBack,
                                showRing = true
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenControlPanel,
                        modifier = Modifier.testTag("xarena_control_panel_btn")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Control Panel", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            SidekickAiStore.triggerMood(SidekickMood.BOOST)
                            onOpenXBoost()
                        },
                        modifier = Modifier.testTag("xarena_bottom_xboost_handle")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "XBoost Cockpit", tint = redAccent, modifier = Modifier.size(21.dp))
                    }
                }
            }

            // 2. Main Stage
            if (lobbyTab == 0) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    val isWide = maxWidth >= 560.dp
                    val selectedModeLabel = listOf("Eco", "Balance", "Rise").getOrElse(gameCfg.perfMode) { "Balance" }

                    if (isWide) {
                        // Landscape Redmagic Game Lobby (Image 4 layout): Left Game List | Center Reactor | Right Title + Start Game + Sidekick
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .width(196.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(games, key = { _, app -> app.id }) { idx, app ->
                                    val selected = idx == selectedIndex
                                    val poster = remember(app.label, app.pkg) { ps5PosterForGame(app.label, app.pkg) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) redDeep.copy(alpha = 0.65f) else Color(0x9912151E))
                                            .border(
                                                width = if (selected) 1.5.dp else 0.7.dp,
                                                color = if (selected) redAccent else Color.White.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable { onSelectIndex(idx) }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CachedAppIcon(
                                            packageName = app.pkg,
                                            label = app.label,
                                            size = 36.dp,
                                            shape = RoundedCornerShape(8.dp),
                                            fallbackContent = {
                                                Image(
                                                    painter = painterResource(poster),
                                                    contentDescription = app.label,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(app.label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (selected) "$selectedModeLabel • ${disp.maxSupportedRate}Hz" else "Tap to arm", color = if (selected) Color(0xFFFF8A98) else Color.White.copy(0.55f), fontSize = 9.5.sp, maxLines = 1)
                                        }
                                    }
                                }
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0x6612151E))
                                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(10.dp))
                                            .clickable { onOpenAddGame() }
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Add games", tint = Color.White, modifier = Modifier.size(18.dp))
                                        Text("Add games", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            // Center reactor emblem + interactive Sidekick floating above/beside
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (SidekickAiStore.showInArena) {
                                    Box(
                                        modifier = Modifier.clickable {
                                            vibrateShort(ctx)
                                            if (SidekickAiStore.selectedAvatar.hasBackView) SidekickAiStore.toggleFlip()
                                            else SidekickAiStore.triggerMood(SidekickMood.BOOST)
                                        }
                                    ) {
                                        SidekickAvatarPortrait(
                                            avatar = SidekickAiStore.selectedAvatar,
                                            size = 94.dp,
                                            mood = SidekickAiStore.currentMood,
                                            flippedToBack = SidekickAiStore.flippedToBack,
                                            showRing = true
                                        )
                                    }
                                    Text(
                                        text = SidekickAiStore.selectedAvatar.displayName.uppercase(),
                                        color = redAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 1.4.sp
                                    )
                                } else {
                                    Text(
                                        text = "VOID\nTURBINE",
                                        color = redAccent,
                                        fontSize = 14.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            // Right Redmagic Game Title + Start Game Crimson CTA + Mode Toggle
                            Column(
                                modifier = Modifier.width(210.dp),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (hasGames) activeLabel else "No Games Added",
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End
                                )
                                Text(
                                    text = "${mem.availGbFormatted} GB free • ${net.transport} • $sessionDurationText",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .width(142.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Brush.horizontalGradient(listOf(redAccent, Color(0xFFB30D24))))
                                            .border(1.dp, Color(0xFFFF8A98), RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (hasGames) {
                                                    SidekickAiStore.triggerMood(SidekickMood.BOOST)
                                                    xArenaEngine.startGamingSession(activePkg)
                                                    onLaunchGame(activePkg)
                                                    onOpenXBoost()
                                                } else {
                                                    onOpenAddGame()
                                                }
                                            }
                                            .testTag("xarena_play_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (hasGames) "Start Game" else "Add Game",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xAA171A24))
                                            .border(1.dp, redAccent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                            .clickable {
                                                val nextMode = (gameCfg.perfMode + 1) % 3
                                                xArenaEngine.updateGameConfig(gameCfg.copy(perfMode = nextMode))
                                                SidekickAiStore.triggerMood(if (nextMode == 2) SidekickMood.BOOST else SidekickMood.IDLE)
                                                vibrateShort(ctx)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(selectedModeLabel.take(3).uppercase(), color = redAccent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    } else {
                        // Portrait Redmagic Game Lobby (centered hex card carousel + Sidekick + Start Game CTA)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Top Sidekick Holographic Card (Redmagic 3D anime girl / Roblox flip avatar)
                            if (SidekickAiStore.showInArena) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Brush.horizontalGradient(listOf(Color(0xCC120C14), Color(0xBB0D1018))))
                                        .border(1.dp, redAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                                        .clickable { SidekickAiStore.showStudioDialog = true }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SidekickAvatarPortrait(
                                        avatar = SidekickAiStore.selectedAvatar,
                                        size = 64.dp,
                                        mood = SidekickAiStore.currentMood,
                                        flippedToBack = SidekickAiStore.flippedToBack,
                                        showRing = true
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "SIDEKICK AI • ${SidekickAiStore.selectedAvatar.displayName.uppercase()}",
                                            color = redAccent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace,
                                            letterSpacing = 1.sp
                                        )
                                        Text(
                                            text = SidekickAiStore.speechLine ?: SidekickAiStore.currentMood.lines.first(),
                                            color = Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (SidekickAiStore.selectedAvatar.hasBackView) "Tap to switch avatar or flip 3D view" else "Tap to switch between 3D anime & Roblox",
                                            color = Color.White.copy(alpha = 0.56f),
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                            }

                            // Horizontal Hex-Grid Game Lobby Cards (Image 1 Redmagic style)
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) {
                                itemsIndexed(games, key = { _, app -> app.id }) { idx, app ->
                                    val selected = idx == selectedIndex
                                    val poster = remember(app.label, app.pkg) { ps5PosterForGame(app.label, app.pkg) }
                                    Box(
                                        modifier = Modifier
                                            .width(if (selected) 236.dp else 172.dp)
                                            .height(142.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color(0xFF0E1018))
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) redAccent else Color.White.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .clickable { onSelectIndex(idx) }
                                    ) {
                                        Image(
                                            painter = painterResource(poster),
                                            contentDescription = app.label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (selected) 0.72f else 0.45f }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Black.copy(0.20f), Color(0xE006070B))
                                                    )
                                                )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xBB090A10))
                                                .border(0.8.dp, redAccent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (selected) "${disp.maxSupportedRate}Hz • $selectedModeLabel" else "${disp.currentRefreshRate}Hz",
                                                color = if (selected) Color(0xFFFF8A98) else Color.White.copy(0.8f),
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CachedAppIcon(
                                                packageName = app.pkg,
                                                label = app.label,
                                                size = if (selected) 42.dp else 34.dp,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                                            )
                                            Column {
                                                Text(app.label, color = Color.White, fontSize = if (selected) 16.sp else 13.5.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(ps5TaglineForGame(app.label, app.pkg), color = Color.White.copy(0.68f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                                item {
                                    Box(
                                        modifier = Modifier
                                            .width(120.dp)
                                            .height(142.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color(0xAA0E1018))
                                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                            .clickable { onOpenAddGame() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Add, "Add games", tint = Color.White, modifier = Modifier.size(22.dp))
                                            }
                                            Text("Add Game", color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }

                            // Selected Game Action Bar + Telemetry Strip
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xCC0D0F16))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (hasGames) activeLabel.uppercase() else "ARENA READY",
                                            color = Color.White,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "RAM ${mem.availGbFormatted} GB free • ${net.transport} • Session $sessionDurationText",
                                            color = Color.White.copy(alpha = 0.68f),
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(redDeep.copy(alpha = 0.65f))
                                            .border(1.dp, redAccent, RoundedCornerShape(8.dp))
                                            .clickable {
                                                val nextMode = (gameCfg.perfMode + 1) % 3
                                                xArenaEngine.updateGameConfig(gameCfg.copy(perfMode = nextMode))
                                                SidekickAiStore.triggerMood(if (nextMode == 2) SidekickMood.BOOST else SidekickMood.IDLE)
                                                vibrateShort(ctx)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(selectedModeLabel.uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Brush.horizontalGradient(listOf(redAccent, Color(0xFFB30D24))))
                                            .border(1.dp, Color(0xFFFF8A98), RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (hasGames) {
                                                    SidekickAiStore.triggerMood(SidekickMood.BOOST)
                                                    xArenaEngine.startGamingSession(activePkg)
                                                    onLaunchGame(activePkg)
                                                    onOpenXBoost()
                                                } else {
                                                    onOpenAddGame()
                                                }
                                            }
                                            .testTag("xarena_play_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                            Text(
                                                text = if (hasGames) "Start Game" else "Add Game",
                                                color = Color.White,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF161923))
                                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                            .clickable {
                                                xArenaEngine.setEsportsMode(true)
                                                onOpenEsports()
                                            }
                                            .padding(horizontal = 14.dp)
                                            .testTag("xarena_esports_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Esports", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Super Base Tab (Redmagic 2nd dock tab — Performance Matrix + Sidekick Avatar Stage)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xCC0E1118))
                            .border(1.dp, redAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SidekickAvatarPortrait(
                            avatar = SidekickAiStore.selectedAvatar,
                            size = 86.dp,
                            mood = SidekickAiStore.currentMood,
                            flippedToBack = SidekickAiStore.flippedToBack,
                            showRing = true
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("SUPER BASE • SIDEKICK AI", color = redAccent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                            Text(SidekickAiStore.selectedAvatar.displayName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(redAccent)
                                        .clickable { SidekickAiStore.showStudioDialog = true }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text("Switch Avatar", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                if (SidekickAiStore.selectedAvatar.hasBackView) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .clickable { SidekickAiStore.toggleFlip() }
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Text("Flip 3D", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    RadarAndModePane(
                        modifier = Modifier.fillMaxWidth(),
                        studioGlass = studioGlass,
                        gameCfg = gameCfg,
                        radarProfile = radarProfile,
                        onSelectMode = { mode ->
                            xArenaEngine.updateGameConfig(gameCfg.copy(perfMode = mode))
                            vibrateShort(ctx)
                        },
                        onOpenXBoost = onOpenXBoost
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroMiniChip("Esports Pro", gameCfg.esportsPro) {
                            xArenaEngine.updateGameConfig(gameCfg.copy(esportsPro = !gameCfg.esportsPro))
                            vibrateShort(ctx)
                        }
                        HeroMiniChip("Smart FPS", gameCfg.smartFps) {
                            xArenaEngine.updateGameConfig(gameCfg.copy(smartFps = !gameCfg.smartFps))
                            vibrateShort(ctx)
                        }
                        HeroMiniChip("Graphic Opt", gameCfg.graphicOpt) {
                            xArenaEngine.updateGameConfig(gameCfg.copy(graphicOpt = !gameCfg.graphicOpt))
                            vibrateShort(ctx)
                        }
                        HeroMiniChip("Net Boost", gameCfg.netBoost) {
                            xArenaEngine.updateGameConfig(gameCfg.copy(netBoost = !gameCfg.netBoost))
                            vibrateShort(ctx)
                        }
                    }
                }
            }

            // 3. Bottom Redmagic Angled Navigation Dock (Game Lobby | Super Base)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xDD07080D))
                    .border(width = 0.8.dp, color = redAccent.copy(alpha = 0.35f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF101219))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Game Lobby", "Super Base").forEachIndexed { idx, label ->
                        val active = lobbyTab == idx
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (active) Brush.horizontalGradient(listOf(redAccent, Color(0xFFB30D24)))
                                    else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                )
                                .clickable { lobbyTab = idx }
                                .padding(horizontal = 22.dp)
                                .testTag(if (idx == 0) "xarena_tab_lobby" else "xarena_tab_super_base"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniChip(text: String, active: Boolean, onClick: () -> Unit) {
    val darkGlass = remember(LiquidGlassManager.activeConfig) { LiquidGlassManager.activeConfig.forDarkHud() }
    Row(
        modifier = Modifier
            .springPress()
            .inAppLiquidGlass(RoundedCornerShape(12.dp), tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
            .border(
                width = if (active) 1.2.dp else 0.7.dp,
                color = if (active) Color(0xFF38BDF8).copy(0.85f) else Color.White.copy(0.18f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xFF38BDF8) else Color.White.copy(0.30f))
        )
        Text(text, color = if (active) Color.White else Color.White.copy(0.78f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RadarAndModePane(
    modifier: Modifier,
    studioGlass: com.xos20.launcher.liquidglass.LiquidGlassConfig,
    gameCfg: PerGameXArenaConfig,
    radarProfile: List<Pair<String, Float>>,
    onSelectMode: (Int) -> Unit,
    onOpenXBoost: () -> Unit
) {
    Column(
        modifier = modifier
            .inAppLiquidGlass(RoundedCornerShape(24.dp), tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("XARENA MATRIX", color = Color(0xFFA78BFA), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Qualitative Mode Profile • Live OS Telemetry", color = Color.White.copy(0.65f), fontSize = 10.sp)
                }
                Box(
                    modifier = Modifier
                        .springPress()
                        .inAppLiquidGlass(RoundedCornerShape(12.dp), tone = InAppGlassTone.Accent, accentColor = Color(0xFFA78BFA))
                        .border(1.dp, Color(0xFFA78BFA).copy(0.6f), RoundedCornerShape(12.dp))
                        .clickable { onOpenXBoost() }
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    Text("XBoost", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(8.dp))

            // 5-Axis Pentagon Radar Chart
            PentagonRadarChart(
                axes = radarProfile,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            )
        }

        // 3-Mode Studio Liquid Glass Segmented Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .inAppLiquidGlass(RoundedCornerShape(16.dp), tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val modes = listOf("Power Saving", "Equilibrium", "Performance")
            modes.forEachIndexed { idx, label ->
                val active = gameCfg.perfMode == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .springPress()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (active) Brush.horizontalGradient(
                                when (idx) {
                                    0 -> listOf(Color(0xFF059669).copy(0.85f), Color(0xFF10B981).copy(0.85f))
                                    2 -> listOf(Color(0xFFEF4444).copy(0.85f), Color(0xFF7C3AED).copy(0.85f))
                                    else -> listOf(Color(0xFF0284C7).copy(0.85f), Color(0xFF38BDF8).copy(0.85f))
                                }
                            ) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                        .border(
                            width = if (active) 1.dp else 0.dp,
                            color = if (active) Color.White.copy(0.45f) else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectMode(idx) }
                        .padding(vertical = 9.dp)
                        .testTag("xarena_mode_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (active) Color.White else Color.White.copy(0.68f),
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PentagonRadarChart(
    axes: List<Pair<String, Float>>,
    modifier: Modifier = Modifier
) {
    val ringPath = remember { Path() }
    val dataPath = remember { Path() }
    val v0 by animateFloatAsState(axes.getOrNull(0)?.second ?: 0.7f, Springs.figma(), label = "r0")
    val v1 by animateFloatAsState(axes.getOrNull(1)?.second ?: 0.7f, Springs.figma(), label = "r1")
    val v2 by animateFloatAsState(axes.getOrNull(2)?.second ?: 0.7f, Springs.figma(), label = "r2")
    val v3 by animateFloatAsState(axes.getOrNull(3)?.second ?: 0.7f, Springs.figma(), label = "r3")
    val v4 by animateFloatAsState(axes.getOrNull(4)?.second ?: 0.7f, Springs.figma(), label = "r4")
    val animatedVals = listOf(v0, v1, v2, v3, v4)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(22.dp)) {
            val count = axes.size.coerceAtLeast(3)
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = size.minDimension / 2f

            // Concentric pentagon rings
            listOf(0.35f, 0.65f, 1.0f).forEach { scale ->
                ringPath.reset()
                for (i in 0 until count) {
                    val angle = (-PI / 2.0) + (2.0 * PI * i / count)
                    val px = cx + (maxR * scale * cos(angle)).toFloat()
                    val py = cy + (maxR * scale * sin(angle)).toFloat()
                    if (i == 0) ringPath.moveTo(px, py) else ringPath.lineTo(px, py)
                }
                ringPath.close()
                drawPath(ringPath, color = Color.White.copy(alpha = 0.16f), style = Stroke(width = 1.dp.toPx()))
            }

            // Axis spokes
            for (i in 0 until count) {
                val angle = (-PI / 2.0) + (2.0 * PI * i / count)
                val px = cx + (maxR * cos(angle)).toFloat()
                val py = cy + (maxR * sin(angle)).toFloat()
                drawLine(Color.White.copy(alpha = 0.16f), Offset(cx, cy), Offset(px, py), strokeWidth = 1.dp.toPx())
            }

            // Filled data polygon with smooth spring morph
            dataPath.reset()
            for (i in 0 until count) {
                val angle = (-PI / 2.0) + (2.0 * PI * i / count)
                val value = animatedVals.getOrElse(i) { axes.getOrNull(i)?.second ?: 0.7f }
                val r = maxR * value.coerceIn(0.1f, 1f)
                val px = cx + (r * cos(angle)).toFloat()
                val py = cy + (r * sin(angle)).toFloat()
                if (i == 0) dataPath.moveTo(px, py) else dataPath.lineTo(px, py)
            }
            dataPath.close()
            drawPath(
                dataPath,
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF38BDF8).copy(0.55f), Color(0xFF8B5CF6).copy(0.28f)),
                    center = Offset(cx, cy),
                    radius = maxR
                )
            )
            drawPath(dataPath, color = Color(0xFF38BDF8), style = Stroke(width = 2.dp.toPx()))
        }

        // Axis Labels around perimeter
        if (axes.size >= 5) {
            Text(axes[0].first, color = Color.White.copy(0.85f), fontSize = 10.sp, modifier = Modifier.align(Alignment.TopCenter))
            Text(axes[1].first, color = Color.White.copy(0.85f), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp))
            Text(axes[2].first, color = Color.White.copy(0.85f), fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp))
            Text(axes[3].first, color = Color.White.copy(0.85f), fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomStart).padding(start = 18.dp))
            Text(axes[4].first, color = Color.White.copy(0.85f), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 2.dp))
        }
    }
}

@Composable
private fun XArenaControlPanelScreen(
    pkg: String,
    gameTitle: String,
    xArenaEngine: XosXArenaEngine,
    onOpenEdgeMistouch: () -> Unit,
    onRequestReset: () -> Unit,
    onBack: () -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    val cfg = remember(pkg, xArenaEngine.configVersion) { xArenaEngine.getGameConfig(pkg) }
    val disp = remember { xArenaEngine.getHardwareDisplayInfo() }
    val net = remember { xArenaEngine.getLiveNetworkTelemetry() }
    val darkGlass = remember(LiquidGlassManager.activeConfig) { LiquidGlassManager.activeConfig.forDarkHud() }
    val sections = listOf("Game Mode", "GPU Settings", "Touch Optimization", "Network", "Edge Mistouch")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060B18))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp).springPress()) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text("XArena Control Panel", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Per-game profile: $gameTitle", color = Color(0xFF38BDF8), fontSize = 11.sp)
                }
            }

            Box(
                modifier = Modifier
                    .springPress()
                    .inAppLiquidGlass(RoundedCornerShape(12.dp), tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
                    .border(1.dp, Color(0xFFEF4444).copy(0.55f), RoundedCornerShape(12.dp))
                    .clickable { onRequestReset() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.RestartAlt, null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(15.dp))
                    Text("Restore Defaults", color = Color(0xFFFCA5A5), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isLandscape = maxWidth >= 600.dp

            val detailPane: @Composable (Modifier) -> Unit = { m ->
                Column(
                    modifier = m
                        .inAppLiquidGlass(RoundedCornerShape(22.dp), tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedSection) {
                        0 -> {
                            Text("Performance Scheduling", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            listOf("Power Saving" to "Lower thermal envelope", "Equilibrium" to "Balanced frame pacing", "Performance" to "Maximum responsive scheduling").forEachIndexed { idx, (name, sub) ->
                                ControlChoiceCard(
                                    title = name,
                                    subtitle = sub,
                                    selected = cfg.perfMode == idx,
                                    onClick = { xArenaEngine.updateGameConfig(cfg.copy(perfMode = idx)) }
                                )
                            }
                            ControlSwitchRow("Esports Pro Tuning", "Prioritize foreground game window", cfg.esportsPro) {
                                xArenaEngine.updateGameConfig(cfg.copy(esportsPro = it))
                            }
                            ControlSwitchRow("Light Effects", "Glow highlights on XBoost & Esports panels", cfg.lightEffects) {
                                xArenaEngine.updateGameConfig(cfg.copy(lightEffects = it))
                            }
                        }
                        1 -> {
                            Text("GPU & Display Preferences", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Detected display: ${disp.currentRefreshRate}Hz current • ${disp.maxSupportedRate}Hz max. Note: Android OEM GPU driver knobs vary by hardware vendor.",
                                color = Color.White.copy(0.65f),
                                fontSize = 11.sp
                            )
                            listOf("Default Driver", "Balanced Filtering", "Max FPS Pacing").forEachIndexed { idx, label ->
                                ControlChoiceCard(
                                    title = label,
                                    subtitle = "Saved for $gameTitle",
                                    selected = cfg.gpuPref == idx,
                                    onClick = { xArenaEngine.updateGameConfig(cfg.copy(gpuPref = idx)) }
                                )
                            }
                            ControlSwitchRow("Smart Frame Rate", "Request highest supported display mode", cfg.smartFps) {
                                xArenaEngine.updateGameConfig(cfg.copy(smartFps = it))
                            }
                            ControlSwitchRow("Graphic Optimization", "Apply contrast & edge clarity boost", cfg.graphicOpt) {
                                xArenaEngine.updateGameConfig(cfg.copy(graphicOpt = it))
                            }
                        }
                        2 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Touch Sampling Rate", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Low", "High", "Ultra").forEachIndexed { idx, label ->
                                        val active = cfg.touchSamplingPref == idx
                                        Row(
                                            modifier = Modifier
                                                .springPress()
                                                .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
                                                .border(1.dp, if (active) Color(0xFF38BDF8) else Color.White.copy(0.18f), CircleShape)
                                                .clickable { xArenaEngine.updateGameConfig(cfg.copy(touchSamplingPref = idx)) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(Modifier.size(7.dp).clip(CircleShape).background(if (active) Color(0xFF38BDF8) else Color.White.copy(0.3f)))
                                            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                            Text("Control Adjustment", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            val presets = listOf(
                                Triple("Common", Icons.Rounded.SportsEsports, "Balanced response for most games."),
                                Triple("FPS", Icons.Rounded.CenterFocusStrong, "Fastest swipe for shooter aiming."),
                                Triple("MOBA", Icons.Rounded.TouchApp, "Responsive skill-shot taps."),
                                Triple("Custom", Icons.Rounded.Tune, "Custom sensitivity & responsiveness.")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                presets.forEachIndexed { idx, (label, icon, desc) ->
                                    val selected = cfg.touchProfile == idx
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .springPress()
                                            .inAppLiquidGlass(RoundedCornerShape(14.dp), tone = InAppGlassTone.Subtle, accentColor = Color(0xFF38BDF8))
                                            .border(1.dp, if (selected) Color(0xFF38BDF8) else Color.White.copy(0.16f), RoundedCornerShape(14.dp))
                                            .clickable { xArenaEngine.updateGameConfig(cfg.copy(touchProfile = idx)) }
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(icon, null, tint = if (selected) Color(0xFF38BDF8) else Color.White.copy(0.8f), modifier = Modifier.size(22.dp))
                                        Text(label, color = if (selected) Color(0xFF38BDF8) else Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                        Text(desc, color = Color.White.copy(0.62f), fontSize = 9.5.sp, maxLines = 3)
                                    }
                                }
                            }
                            Text("Touch Sensitivity: ${(cfg.touchSensitivity * 100).roundToInt()}%", color = Color.White, fontSize = 13.sp)
                            Slider(
                                value = cfg.touchSensitivity,
                                onValueChange = { xArenaEngine.updateGameConfig(cfg.copy(touchSensitivity = it)) },
                                valueRange = 0.25f..1f,
                                colors = SliderDefaults.colors(thumbColor = Color(0xFF38BDF8), activeTrackColor = Color(0xFF38BDF8))
                            )
                        }
                        3 -> {
                            Text("Network Enhancement", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Live link: ${net.transport} • Downlink ${net.linkDownMbps} Mbps / Uplink ${net.linkUpMbps} Mbps",
                                color = Color(0xFF10B981),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            ControlSwitchRow("Low-Latency Network Boost", "Monitor & prioritize active transport lane", cfg.netBoost) {
                                xArenaEngine.updateGameConfig(cfg.copy(netBoost = it, networkOptimization = it))
                            }
                        }
                        else -> {
                            Text("Edge Mistouch Prevention", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Current Level: ${listOf("Intelligent", "Strong", "Weak")[cfg.edgeMistouchLevel.coerceIn(0, 2)]}. Scope: Applied within XArena / Launcher surfaces.",
                                color = Color.White.copy(0.7f),
                                fontSize = 12.sp
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .springPress()
                                    .inAppLiquidGlass(RoundedCornerShape(14.dp), tone = InAppGlassTone.Subtle, accentColor = Color(0xFF38BDF8))
                                    .border(1.dp, Color(0xFF38BDF8).copy(0.6f), RoundedCornerShape(14.dp))
                                    .clickable { onOpenEdgeMistouch() }
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Configure Edge Dead-Zone Canvas", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        modifier = Modifier
                            .width(190.dp)
                            .fillMaxHeight()
                            .inAppLiquidGlass(RoundedCornerShape(20.dp), tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sections.forEachIndexed { idx, title ->
                            val sel = selectedSection == idx
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .springPress()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) Color(0xFF38BDF8).copy(0.24f) else Color.Transparent)
                                    .clickable { selectedSection = idx }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(title, color = if (sel) Color(0xFF38BDF8) else Color.White.copy(0.75f), fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                    detailPane(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sections.forEachIndexed { idx, title ->
                            val sel = selectedSection == idx
                            Box(
                                modifier = Modifier
                                    .springPress()
                                    .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
                                    .border(1.dp, if (sel) Color(0xFF38BDF8) else Color.White.copy(0.18f), CircleShape)
                                    .clickable { selectedSection = idx }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(title, color = if (sel) Color(0xFF38BDF8) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    detailPane(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun XArenaEdgeMistouchScreen(
    pkg: String,
    gameTitle: String,
    xArenaEngine: XosXArenaEngine,
    onBack: () -> Unit
) {
    val cfg = remember(pkg, xArenaEngine.configVersion) { xArenaEngine.getGameConfig(pkg) }
    val levels = listOf(
        "Intelligent" to "8dp adaptive palm guard along curved screen edges",
        "Strong" to "18dp wide corner & bezel dead-zone lock for intense grip",
        "Weak" to "4dp minimal bezel cushion for full edge reach"
    )
    val marginPxFactor = when (cfg.edgeMistouchLevel) {
        1 -> 0.085f
        2 -> 0.025f
        else -> 0.052f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060B18))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp).springPress()) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
            }
            Column {
                Text("Edge Mistouch Prevention", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Scope: Applied within XArena / Launcher surfaces ($gameTitle)", color = Color(0xFF38BDF8), fontSize = 10.5.sp)
            }
        }

        // Visual Phone Bezel Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .inAppLiquidGlass(RoundedCornerShape(22.dp), tone = InAppGlassTone.Neutral, accentColor = Color(0xFF38BDF8))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 12.dp.toPx()
                val phoneW = size.width - pad * 2
                val phoneH = size.height - pad * 2
                drawRoundRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(pad, pad),
                    size = Size(phoneW, phoneH),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
                )
                val deadZone = phoneW.coerceAtMost(phoneH) * marginPxFactor
                drawRoundRect(
                    color = Color(0xFFEF4444).copy(0.32f),
                    topLeft = Offset(pad, pad),
                    size = Size(phoneW, phoneH),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    style = Stroke(width = deadZone.coerceAtLeast(6f))
                )
                drawRoundRect(
                    color = Color(0xFF38BDF8),
                    topLeft = Offset(pad, pad),
                    size = Size(phoneW, phoneH),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Shield, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    "${levels.getOrNull(cfg.edgeMistouchLevel)?.first ?: "Intelligent"} Dead-Zone Guard",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("Red border shows ignored edge touch cushion", color = Color.White.copy(0.6f), fontSize = 11.sp)
            }
        }

        levels.forEachIndexed { idx, (name, desc) ->
            ControlChoiceCard(
                title = name,
                subtitle = desc,
                selected = cfg.edgeMistouchLevel == idx,
                onClick = { xArenaEngine.updateGameConfig(cfg.copy(edgeMistouchLevel = idx)) }
            )
        }
    }
}

@Composable
private fun ControlChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springPress()
            .inAppLiquidGlass(RoundedCornerShape(16.dp), tone = InAppGlassTone.Subtle, accentColor = Color(0xFF38BDF8))
            .border(1.dp, if (selected) Color(0xFF38BDF8) else Color.White.copy(0.14f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(0.65f), fontSize = 11.sp)
        }
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (selected) Color(0xFF38BDF8) else Color.White.copy(0.15f))
        )
    }
}

@Composable
private fun ControlSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .inAppLiquidGlass(RoundedCornerShape(16.dp), tone = InAppGlassTone.Subtle, accentColor = Color(0xFF38BDF8))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.White.copy(0.6f), fontSize = 10.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8))
        )
    }
}

@Composable
private fun XArenaAddGameDialog(
    xArenaEngine: XosXArenaEngine,
    installedApps: List<AppEntry>,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
                .inAppLiquidGlass(RoundedCornerShape(24.dp), tone = InAppGlassTone.Elevated, accentColor = Color(0xFF38BDF8))
                .border(1.dp, Color(0xFF38BDF8).copy(0.5f), RoundedCornerShape(24.dp))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Add Game to XArena", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp).springPress()) {
                    Icon(Icons.Rounded.Close, "Close", tint = Color.White)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Link any installed app to customize its per-game profile.", color = Color.White.copy(0.65f), fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(installedApps.filter { !isOwn(it.pkg) }) { app ->
                    val added = xArenaEngine.customGamePackages.contains(app.pkg) || xArenaEngine.isGame(app)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .springPress()
                            .inAppLiquidGlass(RoundedCornerShape(14.dp), tone = InAppGlassTone.Subtle, accentColor = Color(0xFF38BDF8))
                            .clickable {
                                if (xArenaEngine.customGamePackages.contains(app.pkg)) xArenaEngine.removeCustomGame(app.pkg)
                                else xArenaEngine.addCustomGame(app.pkg)
                            }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(app.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (added) Color(0xFF10B981) else Color(0xFF0284C7))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(if (added) "ADDED" else "ADD", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun vibrateShort(ctx: Context) {
    val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    vib?.vibrate(VibrationEffect.createOneShot(28, VibrationEffect.DEFAULT_AMPLITUDE))
}
