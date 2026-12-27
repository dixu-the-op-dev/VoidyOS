package com.xos20.launcher

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.CompositionLocalProvider
import com.xos20.launcher.liquidglass.LiquidGlassConfig
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LocalGlassEnv
import com.xos20.launcher.liquidglass.LocalIsLightWallpaper
import com.xos20.launcher.liquidglass.LocalTextColorMode
import com.xos20.launcher.liquidglass.forDarkHud

/**
 * XArena Esports Mode Screen.
 * Recreates the authentic Infinix Note 50 Pro+ 5G XArena Esports console UI as shown in reference image 3:
 * - Cosmic nebula space backdrop with glowing orbital planets and cosmic dust
 * - Top telemetry bar with time, battery, Wi-Fi, profile avatar, mic, 3-dots dropdown menu
 * - Left vertical game carousel list (Endfield, Genshin Impact, PUBG Mobile, custom games)
 * - Center tuning spec chips: Esports Pro, Smart Frame Rate, Graphic Optimization, Network Boost
 * - Glowing blue/cyan START pill with metallic Esports badge
 * - Starts game session and activates XBoost AI overlay
 */

data class XArenaGameItem(
    val title: String,
    val subtitle: String,
    val pkg: String,
    val accentColor: Color,
    val iconSymbol: String
)

@Composable
fun XArenaEsportsScreen(
    xArenaEngine: XosXArenaEngine,
    installedApps: List<AppEntry>,
    onLaunchGame: (String) -> Unit,
    onOpenXBoost: () -> Unit,
    onExitEsports: () -> Unit,
    onOpenControlPanel: () -> Unit = {},
    onOpenEdgeMistouch: () -> Unit = {}
) {
    BackHandler {
        onExitEsports()
    }

    val ctx = LocalContext.current

    // Strictly real installed games detected or added by user with intelligent esports identification
    val allGames = remember(installedApps, xArenaEngine.customGamePackages.size) {
        val games = installedApps.filter { xArenaEngine.isGame(it) }.map {
            val labelLower = it.label.lowercase()
            val genre = when {
                labelLower.contains("pubg") || labelLower.contains("free fire") || labelLower.contains("fortnite") -> "BATTLE ROYALE • 144Hz"
                labelLower.contains("genshin") || labelLower.contains("honkai") || labelLower.contains("rpg") -> "OPEN WORLD RPG • 120Hz"
                labelLower.contains("asphalt") || labelLower.contains("racing") || labelLower.contains("speed") -> "RACING GT • 144Hz"
                labelLower.contains("cod") || labelLower.contains("shooter") || labelLower.contains("fps") -> "TACTICAL FPS • 144Hz"
                labelLower.contains("moba") || labelLower.contains("arena") || labelLower.contains("brawl") -> "ESPORTS MOBA • 144Hz"
                labelLower.contains("chess") -> "TACTICAL CHESS • 144Hz"
                else -> "GT CYBER ESPORTS • 144Hz"
            }
            XArenaGameItem(
                title = it.label,
                subtitle = genre,
                pkg = it.pkg,
                accentColor = Color(0xFF38BDF8),
                iconSymbol = it.label.take(2).uppercase()
            )
        }
        games
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    val selectedGame = allGames.getOrNull(selectedIndex)
    var showAddGameDialog by remember { mutableStateOf(false) }

    val activePkg = selectedGame?.pkg ?: "default_esports"
    val gameCfg = remember(activePkg, xArenaEngine.configVersion) {
        xArenaEngine.getGameConfig(activePkg)
    }

    // Live OS telemetry
    var liveBattery by remember { mutableStateOf(xArenaEngine.getLiveBatteryTelemetry()) }
    var liveNet by remember { mutableStateOf(xArenaEngine.getLiveNetworkTelemetry()) }
    val dispInfo = remember { xArenaEngine.getHardwareDisplayInfo() }

    // Top menus
    var showMenu by remember { mutableStateOf(false) }
    var showModeDropdown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!xArenaEngine.esportsModeActive) {
            xArenaEngine.setEsportsMode(true)
        }
    }

    val nowMs by rememberTick(5000)
    val clockFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val currentTimeString = remember(nowMs) { clockFmt.format(Date(nowMs)) }
    val rawStudioGlass = LiquidGlassManager.activeConfig
    val studioGlass = remember(rawStudioGlass) { rawStudioGlass.forDarkHud() }
    LaunchedEffect(Unit) {
        while (true) {
            liveBattery = xArenaEngine.getLiveBatteryTelemetry()
            liveNet = xArenaEngine.getLiveNetworkTelemetry()
            delay(5000)
        }
    }

    // Pulse animation for Start button and nebula glow
    val infiniteTransition = rememberInfiniteTransition(label = "esports_anim")
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_glow"
    )

    val activePosterRes = remember(selectedGame?.title, selectedGame?.pkg) {
        ps5PosterForGame(selectedGame?.title ?: "", selectedGame?.pkg ?: "")
    }

    CompositionLocalProvider(
        LocalIsLightWallpaper provides false,
        LocalTextColorMode provides 2,
        LocalGlassEnv provides null
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030712))
    ) {
        // Selected PS5 Game Poster Backdrop blended smoothly under Cosmic Nebula Canvas
        Crossfade(
            targetState = activePosterRes,
            animationSpec = tween(durationMillis = 420),
            label = "esports_ps5_poster"
        ) { posterRes ->
            Image(
                painter = painterResource(posterRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.36f)
            )
        }

        // COSMIC NEBULA BACKGROUND CANVAS (Stars, Planets, Dust Rings)
        CosmicNebulaCanvas(pulse = pulseGlow)

        // MAIN CONTENT
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // TOP SYSTEM TELEMETRY BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Back button + Top-Left [Esports Mode ▼] Dropdown + Time + Battery
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { onExitEsports() },
                        modifier = Modifier
                            .size(36.dp)
                            .springPress()
                            .liquidGlass(studioGlass, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Exit",
                            tint = Color.White
                        )
                    }

                    Box {
                        Row(
                            modifier = Modifier
                                .springPress()
                                .liquidGlass(studioGlass, RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                .clickable { showModeDropdown = true }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Esports Mode", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Rounded.KeyboardArrowDown, "Switch XArena Mode", tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                        }

                        DropdownMenu(
                            expanded = showModeDropdown,
                            onDismissRequest = { showModeDropdown = false },
                            modifier = Modifier
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Standard Mode (Default XBoost)", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text("No automatic DND • Balanced cockpit", color = Color.White.copy(0.6f), fontSize = 10.sp)
                                    }
                                },
                                onClick = {
                                    showModeDropdown = false
                                    xArenaEngine.setEsportsMode(false)
                                    onExitEsports()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Esports Mode", color = Color(0xFF38BDF8), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                        Text("Auto DND & Esports tuning active", color = Color.White.copy(0.65f), fontSize = 10.sp)
                                    }
                                },
                                onClick = {
                                    showModeDropdown = false
                                    xArenaEngine.setEsportsMode(true)
                                }
                            )
                        }
                    }

                    Text(
                        text = currentTimeString,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Battery5Bar,
                            contentDescription = "Battery",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "${liveBattery.percent}%",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = liveNet.transport,
                        tint = if (liveNet.isConnected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(15.dp)
                    )

                    if (xArenaEngine.gamingDnd) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF7C3AED).copy(0.32f))
                                .border(1.dp, Color(0xFFA78BFA).copy(0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsOff, null, tint = Color(0xFFD8B4FE), modifier = Modifier.size(11.dp))
                            Text("AUTO DND", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Center Telemetry Branding: XOS 16.2 ESPORTS MATRIX
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "XARENA ESPORTS",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "VOIDY OS GLOW MATRIX • ${dispInfo.maxSupportedRate}Hz",
                        color = Color.White.copy(0.6f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }

                // Right: Mic, Profile Avatar, 3-dots Menu
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Mic button
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .springPress()
                            .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), CircleShape)
                            .clickable {
                                Toast.makeText(ctx, "Esports Team Voice Chat: Standby", Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Voice Mic",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Avatar button
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF818CF8)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Profile",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // 3-dots menu button
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .size(32.dp)
                                .springPress()
                                .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Menu",
                                tint = Color.White
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        ) {
                            DropdownMenuItem(
                                text = { Text("Control Panel", color = Color.White, fontSize = 13.sp) },
                                onClick = {
                                    showMenu = false
                                    onOpenControlPanel()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Edge Mistouch", color = Color.White, fontSize = 13.sp) },
                                onClick = {
                                    showMenu = false
                                    onOpenEdgeMistouch()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Exit to XArena", color = Color.White, fontSize = 13.sp) },
                                onClick = {
                                    showMenu = false
                                    onExitEsports()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Open XBoost Cockpit", color = Color(0xFFA78BFA), fontSize = 13.sp) },
                                onClick = {
                                    showMenu = false
                                    onOpenXBoost()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("About Esports Mode", color = Color(0xFF38BDF8), fontSize = 13.sp) },
                                onClick = {
                                    showMenu = false
                                    Toast.makeText(
                                        ctx,
                                        "XArena Esports Mode • Voidy OS Per-Game Profile Engine",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // CENTER SECTION: LEFT GAME CAROUSEL + RIGHT TUNING & START
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // LEFT VERTICAL GAME CAROUSEL
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(allGames, key = { _, g -> g.pkg }) { index, game ->
                            val isSelected = index == selectedIndex
                            EsportsGameCard(
                                game = game,
                                isSelected = isSelected,
                                onClick = { selectedIndex = index }
                            )
                        }

                        if (allGames.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.04f))
                                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Rounded.SportsEsports, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(32.dp))
                                        Spacer(Modifier.height(6.dp))
                                        Text("No games installed", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("Tap '+ Add Game' below to link apps", color = Color.White.copy(0.6f), fontSize = 10.5.sp)
                                    }
                                }
                            }
                        }

                        item {
                            // Add Game Card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .springPress()
                                    .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), RoundedCornerShape(16.dp))
                                    .clickable { showAddGameDialog = true }
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add Game",
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Add Game",
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // RIGHT TUNING CHIPS + START ACTION
                Column(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    // Tuning Chips Column (Persisted Per-Game)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        EsportsSpecChip(
                            title = "Esports Pro",
                            isActive = gameCfg.esportsPro,
                            onClick = {
                                val next = !gameCfg.esportsPro
                                xArenaEngine.updateGameConfig(gameCfg.copy(esportsPro = next))
                                Toast.makeText(ctx, if (next) "Esports Pro enabled for ${selectedGame?.title ?: "profile"}" else "Esports Pro: OFF", Toast.LENGTH_SHORT).show()
                            }
                        )
                        EsportsSpecChip(
                            title = "Smart Frame Rate",
                            isActive = gameCfg.smartFps,
                            onClick = {
                                val next = !gameCfg.smartFps
                                xArenaEngine.updateGameConfig(gameCfg.copy(smartFps = next))
                                Toast.makeText(ctx, if (next) "Smart Frame Rate: Target ${dispInfo.maxSupportedRate}Hz" else "Smart Frame Rate: OFF", Toast.LENGTH_SHORT).show()
                            }
                        )
                        EsportsSpecChip(
                            title = "Graphic Optimization",
                            isActive = gameCfg.graphicOpt,
                            onClick = {
                                val next = !gameCfg.graphicOpt
                                xArenaEngine.updateGameConfig(gameCfg.copy(graphicOpt = next))
                                Toast.makeText(ctx, if (next) "Graphic Optimization: ON" else "Graphic Optimization: OFF", Toast.LENGTH_SHORT).show()
                            }
                        )
                        EsportsSpecChip(
                            title = "Network Boost",
                            isActive = gameCfg.netBoost,
                            onClick = {
                                val next = !gameCfg.netBoost
                                xArenaEngine.updateGameConfig(gameCfg.copy(netBoost = next))
                                Toast.makeText(ctx, if (next) "Network Boost: ${liveNet.transport} Priority" else "Network Boost: OFF", Toast.LENGTH_SHORT).show()
                            }
                        )
                        EsportsSpecChip(
                            title = "Light Effects",
                            isActive = gameCfg.lightEffects,
                            onClick = {
                                val next = !gameCfg.lightEffects
                                xArenaEngine.updateGameConfig(gameCfg.copy(lightEffects = next))
                                Toast.makeText(ctx, if (next) "Light Effects: ON" else "Light Effects: OFF", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    // BOTTOM RIGHT: GLOWING "START" BUTTON + "ESPORTS" BADGE
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        // Glowing START pill button (Studio Liquid Glass)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .springPress()
                                .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), RoundedCornerShape(26.dp))
                                .border(
                                    width = 1.5.dp,
                                    color = Color(0xFF38BDF8).copy(alpha = pulseGlow),
                                    shape = RoundedCornerShape(26.dp)
                                )
                                .clickable {
                                    val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                                        vm?.defaultVibrator
                                    } else {
                                        @Suppress("DEPRECATION")
                                        ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                                    }
                                    vib?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))

                                    if (selectedGame != null) {
                                        xArenaEngine.startGamingSession(selectedGame.pkg)
                                        Toast.makeText(ctx, "Launching ${selectedGame.title} with XBoost AI!", Toast.LENGTH_SHORT).show()
                                        onLaunchGame(selectedGame.pkg)
                                        onOpenXBoost()
                                    } else {
                                        showAddGameDialog = true
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Start",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (selectedGame != null) "Start" else "Add Game",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.SansSerif,
                                    letterSpacing = 1.sp
                                )
                            }
                        }

                        // Bottom badges: Control Panel quick pill + Metallic Futuristic "Esports" Badge
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .springPress()
                                    .liquidGlass(studioGlass, RoundedCornerShape(8.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                    .clickable { onOpenControlPanel() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "CONTROL PANEL",
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .liquidGlass(studioGlass, RoundedCornerShape(8.dp))
                                    .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "ESPORTS",
                                    color = Color(0xFF38BDF8),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 2.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showAddGameDialog) {
            Dialog(onDismissRequest = { showAddGameDialog = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(460.dp)
                        .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), RoundedCornerShape(24.dp))
                        .border(1.dp, Color(0xFF38BDF8).copy(0.5f), RoundedCornerShape(24.dp))
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Add Game to XArena", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp).springPress().clickable { showAddGameDialog = false }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Select any installed app to manage in XArena Esports Engine with XBoost AI optimization.",
                        color = Color.White.copy(0.6f),
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(10.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(installedApps.filter { !isOwn(it.pkg) }) { app ->
                            val isAdded = xArenaEngine.customGamePackages.contains(app.pkg) || xArenaEngine.isGame(app)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .springPress()
                                    .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (xArenaEngine.customGamePackages.contains(app.pkg)) {
                                            xArenaEngine.removeCustomGame(app.pkg)
                                        } else {
                                            xArenaEngine.addCustomGame(app.pkg)
                                        }
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = app.label,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isAdded) Color(0xFF10B981) else Color(0xFF0284C7))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isAdded) "ADDED" else "ADD",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun EsportsGameCard(
    game: XArenaGameItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderCol = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.16f)
    val posterRes = remember(game.title, game.pkg) { ps5PosterForGame(game.title, game.pkg) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springPress()
            .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), RoundedCornerShape(16.dp))
            .border(if (isSelected) 1.5.dp else 1.dp, borderCol, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Game Poster Avatar Box
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, Color.White.copy(0.35f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(posterRes),
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = game.iconSymbol,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = game.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = game.subtitle,
                color = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.58f),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun EsportsSpecChip(
    title: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val border = if (isActive) Color(0xFF38BDF8).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.18f)

    Box(
        modifier = Modifier
            .springPress()
            .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), RoundedCornerShape(12.dp))
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = title,
            color = if (isActive) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CosmicNebulaCanvas(pulse: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Translucent deep space veil over PS5 poster art
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1E1B4B).copy(alpha = 0.42f),
                    Color(0xFF0F172A).copy(alpha = 0.72f),
                    Color(0xFF020617).copy(alpha = 0.86f)
                ),
                center = Offset(w * 0.7f, h * 0.35f),
                radius = w * 0.85f
            )
        )

        // Cosmic Planet sphere on top right (reference image 3)
        val planetCenter = Offset(w * 0.68f, h * 0.36f)
        val planetRadius = w * 0.28f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF67E8F9).copy(alpha = 0.45f * pulse),
                    Color(0xFF3B82F6).copy(alpha = 0.3f),
                    Color(0xFF1E1B4B).copy(alpha = 0.1f)
                ),
                center = planetCenter,
                radius = planetRadius
            ),
            radius = planetRadius,
            center = planetCenter
        )

        // Cosmic Ring / Orbital arc
        drawArc(
            color = Color(0xFF38BDF8).copy(alpha = 0.25f * pulse),
            startAngle = 160f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(planetCenter.x - planetRadius * 1.5f, planetCenter.y - planetRadius * 0.6f),
            size = androidx.compose.ui.geometry.Size(planetRadius * 3f, planetRadius * 1.2f),
            style = Stroke(width = 2.dp.toPx())
        )

        // Glowing stars and cosmic dust particles
        val stars = listOf(
            Offset(w * 0.15f, h * 0.15f) to 2.5f,
            Offset(w * 0.35f, h * 0.22f) to 3.5f,
            Offset(w * 0.85f, h * 0.12f) to 2.0f,
            Offset(w * 0.25f, h * 0.75f) to 3.0f,
            Offset(w * 0.88f, h * 0.65f) to 2.8f,
            Offset(w * 0.52f, h * 0.88f) to 1.8f,
            Offset(w * 0.12f, h * 0.50f) to 2.2f
        )

        stars.forEach { (pos, radius) ->
            drawCircle(
                color = Color.White.copy(alpha = 0.8f * pulse),
                radius = radius.dp.toPx(),
                center = pos
            )
        }
    }
}
