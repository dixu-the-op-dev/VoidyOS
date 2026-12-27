package com.xos20.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xos20.launcher.iosapps.IosLiquidGlassSlider
import com.xos20.launcher.liquidglass.LiquidDropletSegmentedControl
import kotlin.math.roundToInt

@Composable
fun DockSettingsDialog(
    cfg: Cfg,
    onOpenGlassStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(344.dp)
                .heightIn(max = 620.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(IosSettingsColors.Background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosSquircleBadge(Icons.Rounded.Dock, IosSettingsColors.SystemBlue)
                    Text(
                        "Dock Layout",
                        color = IosSettingsColors.LabelPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "Done",
                    color = IosSettingsColors.SystemBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onDismiss() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            IosGroupedSection(header = "Slot Capacity") {
                Box(Modifier.fillMaxWidth().padding(10.dp)) {
                    LiquidDropletSegmentedControl(
                        options = listOf("4 Apps (iPhone)", "5 Apps (Wide)"),
                        selectedIndex = if (cfg.dockSlots.v == 5) 1 else 0,
                        onSelect = { idx -> cfg.dockSlots.set(if (idx == 1) 5 else 4) },
                        isLightSurface = true,
                        accentColor = IosSettingsColors.SystemBlue,
                        height = 40.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            IosGroupedSection(header = "Scale & Search") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Icon Size", color = IosSettingsColors.LabelPrimary, fontSize = 15.sp)
                        Text("${cfg.dockIconSizeDp.v} dp", color = IosSettingsColors.LabelSecondary, fontSize = 15.sp)
                    }
                    IosLiquidGlassSlider(
                        value = cfg.dockIconSizeDp.v.toFloat(),
                        onValueChange = { cfg.dockIconSizeDp.set(it.roundToInt().coerceIn(58, 76)) },
                        valueRange = 58f..76f,
                        accentColor = IosSettingsColors.SystemBlue
                    )
                }
                IosInsetDivider(insetStart = 16.dp)
                Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    SettingsSwitchRow(
                        "Home Search Pill",
                        "Floating capsule above dock",
                        cfg.showHomeSearchPill.v
                    ) { cfg.showHomeSearchPill.set(it) }
                }
            }

            IosGroupedSection(header = "Material & Badges") {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Dock Material", color = IosSettingsColors.LabelSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    LiquidDropletSegmentedControl(
                        options = listOf("Liquid Glass", "Frosted Tint"),
                        selectedIndex = cfg.dockGlass.v.coerceIn(0, 1),
                        onSelect = { cfg.dockGlass.set(it) },
                        isLightSurface = true,
                        accentColor = IosSettingsColors.SystemBlue,
                        height = 38.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Badge Style", color = IosSettingsColors.LabelSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    LiquidDropletSegmentedControl(
                        options = listOf("iOS Red", "Frosted White"),
                        selectedIndex = cfg.dockBadgeStyle.v.coerceIn(0, 1),
                        onSelect = { cfg.dockBadgeStyle.set(it) },
                        isLightSurface = true,
                        accentColor = IosSettingsColors.SystemBlue,
                        height = 38.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            IosGroupedSection {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenGlassStudio()
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IosSquircleBadge(Icons.Rounded.AutoAwesome, IosSettingsColors.SystemIndigo)
                        Text("Edit Optics in Glass Studio", color = IosSettingsColors.LabelPrimary, fontSize = 15.sp)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = IosSettingsColors.Chevron, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun DynamicBarSettingsDialog(
    ctx: Context,
    installedApps: List<AppEntry>,
    onOpenCapabilityCenter: () -> Unit,
    onOpenDynamicBarDiagnostics: () -> Unit = {},
    onOpenDynamicBarStudio: () -> Unit = {},
    onEnterDynamicBarEdit: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val prefVer by DynamicBarPrefs.version.collectAsState()
    val enabled = remember(prefVer) { DynamicBarPrefs.isEnabled(ctx) }
    val cutoutReveal = remember(prefVer) { DynamicBarPrefs.cutoutRevealEnabled(ctx) }
    val idleDot = remember(prefVer) { DynamicBarPrefs.idleDotEnabled(ctx) }
    val overlayMode = remember(prefVer) { DynamicBarPrefs.overlayMode(ctx) }
    val activePeekSec = remember(prefVer) { DynamicBarPrefs.activePeekMs(ctx) / 1000f }
    val passivePeekSec = remember(prefVer) { DynamicBarPrefs.passivePeekMs(ctx) / 1000f }
    val deckCollapseSec = remember(prefVer) { DynamicBarPrefs.deckAutoCollapseMs(ctx) / 1000f }
    val excluded = remember(prefVer) { DynamicBarPrefs.excludedApps(ctx) }
    val activeRoute = remember(prefVer) { DynamicBarRouteLadder.activeRoute(ctx) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(348.dp)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(IosSettingsColors.Background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosSquircleBadge(Icons.Rounded.NotificationsActive, IosSettingsColors.SystemBlue)
                    Text("Dynamic Bar", color = IosSettingsColors.LabelPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Done",
                    color = IosSettingsColors.SystemBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onDismiss() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            IosGroupedSection(header = "Active Render Route") {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        when (activeRoute) {
                            DynamicBarRoute.SYSTEM_OVERLAY -> "Route 1: System WindowManager Overlay"
                            DynamicBarRoute.ACCESSIBILITY_OVERLAY -> "Route 2: Accessibility Cutout Overlay"
                            DynamicBarRoute.IN_LAUNCHER -> "Route 3: In-Launcher Host Stage"
                        },
                        color = IosSettingsColors.LabelPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!DynamicBarRouteLadder.hasOverlayPermission(ctx)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(IosSettingsColors.SystemBlue)
                                    .clickable {
                                        runCatching {
                                            ctx.startActivity(
                                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Overlay", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (!DynamicBarRouteLadder.isAccessibilityEnabled(ctx)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(IosSettingsColors.SystemIndigo)
                                    .clickable {
                                        runCatching {
                                            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Accessibility", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(IosSettingsColors.SystemBlue)
                                .clickable {
                                    onDismiss()
                                    onOpenDynamicBarStudio()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("dynamic_bar_open_studio")
                        ) {
                            Text("Full Studio", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(IosSettingsColors.Background)
                                .clickable {
                                    onDismiss()
                                    onOpenDynamicBarDiagnostics()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("dynamic_bar_open_diagnostics")
                        ) {
                            Text("Diagnostics", color = IosSettingsColors.SystemBlue, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(IosSettingsColors.Background)
                                .clickable {
                                    onDismiss()
                                    onEnterDynamicBarEdit()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("dynamic_bar_open_edit")
                        ) {
                            Text("Resize & Move", color = IosSettingsColors.SystemBlue, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(IosSettingsColors.Background)
                                .clickable {
                                    onDismiss()
                                    onOpenCapabilityCenter()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Audit Routes", color = IosSettingsColors.LabelPrimary, fontSize = 11.5.sp)
                        }
                    }
                }
            }

            val alwaysShow = remember(prefVer) { DynamicBarPrefs.alwaysShowEnabled(ctx) }
            IosGroupedSection(header = "Behavior") {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
                    SettingsSwitchRow("Enable Dynamic Bar", "Shows on live events", enabled) {
                        DynamicBarPrefs.setEnabled(ctx, it)
                        DynamicBarRouteLadder.syncOverlayService(ctx)
                    }
                }
                IosInsetDivider(16.dp)
                Box(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
                    SettingsSwitchRow("Always Show Dynamic Pill", "Keep capsule visible at cutout", alwaysShow) {
                        DynamicBarPrefs.setAlwaysShowEnabled(ctx, it)
                        DynamicBarRouteLadder.syncOverlayService(ctx)
                    }
                }
                IosInsetDivider(16.dp)
                Box(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
                    SettingsSwitchRow("Cutout Reveal Touch Strip", "Swipe or tap 48x28dp camera strip", cutoutReveal) {
                        DynamicBarPrefs.setCutoutRevealEnabled(ctx, it)
                    }
                }
                IosInsetDivider(16.dp)
                Box(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
                    SettingsSwitchRow("Idle 5dp Indicator Dot", "Dot when background tasks run", idleDot) {
                        DynamicBarPrefs.setIdleDotEnabled(ctx, it)
                    }
                }
                IosInsetDivider(16.dp)
                Box(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
                    SettingsSwitchRow("System-Wide Overlay", "Display over other apps", overlayMode == 0) {
                        DynamicBarPrefs.setOverlayMode(ctx, if (it) 0 else 1)
                        DynamicBarRouteLadder.syncOverlayService(ctx)
                    }
                }
            }

            IosGroupedSection(header = "Timing") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Active Peek", color = IosSettingsColors.LabelPrimary, fontSize = 14.sp)
                        Text("${String.format("%.1f", activePeekSec)}s", color = IosSettingsColors.LabelSecondary, fontSize = 14.sp)
                    }
                    IosLiquidGlassSlider(
                        value = activePeekSec,
                        onValueChange = { DynamicBarPrefs.setActivePeekMs(ctx, (it * 1000f).toLong()) },
                        valueRange = 1.5f..8f,
                        accentColor = IosSettingsColors.SystemBlue
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Passive Peek", color = IosSettingsColors.LabelPrimary, fontSize = 14.sp)
                        Text("${String.format("%.1f", passivePeekSec)}s", color = IosSettingsColors.LabelSecondary, fontSize = 14.sp)
                    }
                    IosLiquidGlassSlider(
                        value = passivePeekSec,
                        onValueChange = { DynamicBarPrefs.setPassivePeekMs(ctx, (it * 1000f).toLong()) },
                        valueRange = 1f..6f,
                        accentColor = IosSettingsColors.SystemBlue
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Deck Auto-Collapse", color = IosSettingsColors.LabelPrimary, fontSize = 14.sp)
                        Text("${String.format("%.1f", deckCollapseSec)}s", color = IosSettingsColors.LabelSecondary, fontSize = 14.sp)
                    }
                    IosLiquidGlassSlider(
                        value = deckCollapseSec,
                        onValueChange = { DynamicBarPrefs.setDeckAutoCollapseMs(ctx, (it * 1000f).toLong()) },
                        valueRange = 2f..10f,
                        accentColor = IosSettingsColors.SystemBlue
                    )
                }
            }

            IosGroupedSection(header = "Live Task Sources") {
                DynamicBarController.allSourceMetadata.forEachIndexed { idx, (srcKey, label) ->
                    val isOn = remember(prefVer, srcKey) { DynamicBarPrefs.isSourceEnabled(ctx, srcKey, true) }
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
                        SettingsSwitchRow(label, null, isOn) {
                            DynamicBarPrefs.setSourceEnabled(ctx, srcKey, it)
                        }
                    }
                    if (idx < DynamicBarController.allSourceMetadata.lastIndex) {
                        IosInsetDivider(16.dp)
                    }
                }
            }

            val exCandidates = installedApps.filter { !isOwn(it.pkg) }.take(10)
            if (exCandidates.isNotEmpty()) {
                IosGroupedSection(
                    header = "Excluded Apps (${excluded.size})",
                    footer = "Hide overlay & suppress bar events when excluded apps are open."
                ) {
                    exCandidates.forEachIndexed { idx, app ->
                        val isEx = app.pkg in excluded
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { DynamicBarPrefs.toggleExcludedApp(ctx, app.pkg) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                app.label,
                                color = IosSettingsColors.LabelPrimary,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                if (isEx) "Excluded" else "Active",
                                color = if (isEx) IosSettingsColors.SystemRed else IosSettingsColors.SystemGreen,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (idx < exCandidates.lastIndex) {
                            IosInsetDivider(16.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FeedsAndLocationsSettingsDialog(
    ctx: Context,
    onDismiss: () -> Unit
) {
    var tickersText by remember { mutableStateOf(XosWidgetsDataHub.getStockTickers(ctx).joinToString(", ")) }
    var endpointText by remember { mutableStateOf(XosWidgetsDataHub.getStocksEndpointTemplate(ctx)) }
    var apiKeyText by remember { mutableStateOf(XosWidgetsDataHub.getStocksApiKey(ctx)) }
    var rssList by remember { mutableStateOf(XosWidgetsDataHub.getRssFeeds(ctx)) }
    var newRssInput by remember { mutableStateOf("") }
    var weatherCity by remember { mutableStateOf(XosWidgetsDataHub.getSavedCity(ctx)) }
    var homeAddress by remember { mutableStateOf(XosWidgetsDataHub.getMapAddress(ctx, "home")) }
    var workAddress by remember { mutableStateOf(XosWidgetsDataHub.getMapAddress(ctx, "work")) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(348.dp)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(IosSettingsColors.Background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosSquircleBadge(Icons.Rounded.DynamicFeed, IosSettingsColors.SystemTeal)
                    Text("Widget Feeds", color = IosSettingsColors.LabelPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Icon(
                    Icons.Rounded.Close,
                    "Close",
                    tint = IosSettingsColors.LabelSecondary,
                    modifier = Modifier.size(22.dp).clickable { onDismiss() }
                )
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = IosSettingsColors.LabelPrimary,
                unfocusedTextColor = IosSettingsColors.LabelPrimary,
                focusedBorderColor = IosSettingsColors.SystemBlue,
                unfocusedBorderColor = IosSettingsColors.Separator,
                focusedLabelColor = IosSettingsColors.SystemBlue,
                unfocusedLabelColor = IosSettingsColors.LabelSecondary
            )

            IosGroupedSection(header = "Weather & Maps") {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weatherCity,
                        onValueChange = { weatherCity = it },
                        label = { Text("Fallback City (Weather)", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = homeAddress,
                        onValueChange = { homeAddress = it },
                        label = { Text("Home Address (Maps Widget)", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = workAddress,
                        onValueChange = { workAddress = it },
                        label = { Text("Work Address (Maps Widget)", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            IosGroupedSection(header = "Stocks Watchlist & API") {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tickersText,
                        onValueChange = { tickersText = it },
                        label = { Text("Tickers (comma separated)", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endpointText,
                        onValueChange = { endpointText = it },
                        label = { Text("Stocks Endpoint URL ({symbol}, {apikey})", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKeyText,
                        onValueChange = { apiKeyText = it },
                        label = { Text("Stocks API Key (Optional)", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            IosGroupedSection(header = "RSS News Feeds (${rssList.size})") {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rssList.forEachIndexed { idx, url ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(IosSettingsColors.Background)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                url,
                                color = IosSettingsColors.LabelPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Rounded.Delete,
                                "Remove feed",
                                tint = IosSettingsColors.SystemRed,
                                modifier = Modifier.size(18.dp).clickable {
                                    rssList = rssList.toMutableList().also { it.removeAt(idx) }
                                }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newRssInput,
                            onValueChange = { newRssInput = it },
                            placeholder = { Text("https://example.com/rss.xml", fontSize = 12.sp) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(IosSettingsColors.SystemBlue)
                                .clickable {
                                    val clean = newRssInput.trim()
                                    if (clean.startsWith("http")) {
                                        rssList = rssList + clean
                                        newRssInput = ""
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, "Add Feed", tint = Color.White)
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .springPress(pressedScale = 0.96f)
                        .clip(CircleShape)
                        .background(IosSettingsColors.SystemBlue)
                        .clickable {
                            XosWidgetsDataHub.setSavedCity(ctx, weatherCity)
                            XosWidgetsDataHub.setMapAddress(ctx, "home", homeAddress)
                            XosWidgetsDataHub.setMapAddress(ctx, "work", workAddress)
                            XosWidgetsDataHub.setStockTickers(
                                ctx,
                                tickersText.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }
                            )
                            XosWidgetsDataHub.setStocksEndpointTemplate(ctx, endpointText)
                            XosWidgetsDataHub.setStocksApiKey(ctx, apiKeyText)
                            XosWidgetsDataHub.setRssFeeds(ctx, rssList)
                            onDismiss()
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text("Save & Refresh", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = IosSettingsColors.LabelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Normal)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = IosSettingsColors.LabelSecondary, fontSize = 12.sp)
            }
        }
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

/**
 * Software Update page matching Void Launcher Screenshot 6.
 */
@Composable
fun SoftwareUpdateScreen(
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var showDevlog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F6FA))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("software_update_screen")
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .testTag("software_update_back_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Back",
                    tint = Color(0xFF007AFF),
                    modifier = Modifier.size(30.dp)
                )
            }

            Text(
                text = "Software update",
                color = Color(0xFF111827),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )

            Box {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable { menuOpen = true }
                        .testTag("software_update_menu_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = Color(0xFF007AFF),
                        modifier = Modifier.size(22.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Check for updates") },
                        onClick = {
                            menuOpen = false
                            Toast.makeText(ctx, "Voidy OS 26.3 Developer Beta 7 is up to date", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("View Devlog") },
                        onClick = {
                            menuOpen = false
                            showDevlog = true
                        }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Warm Bronze Wave Hero Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(336.dp)
                    .shadow(8.dp, RoundedCornerShape(24.dp), spotColor = Color.Black.copy(alpha = 0.08f))
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = com.example.R.drawable.img_glass_bronze_wave),
                    contentDescription = "OS Version Card",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(Modifier.height(10.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "26.3",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 86.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-2).sp,
                            lineHeight = 88.sp
                        )
                        Text(
                            text = "Developer Beta 7",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.3).sp
                        )
                    }
                    Text(
                        text = "Version up to date",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Grouped White Version Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(22.dp), spotColor = Color.Black.copy(alpha = 0.04f))
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Software version",
                        color = Color(0xFF111827),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Voidy OS 26.3  (build 26A307)",
                        color = Color(0xFF6B7280),
                        fontSize = 14.sp
                    )
                }
                HorizontalDivider(
                    color = Color(0xFFE5E7EB),
                    thickness = 0.7.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clickable { showDevlog = true }
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .testTag("software_update_devlog_btn"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Devlog",
                        color = Color(0xFF007AFF),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Devlog",
                        tint = Color(0xFF007AFF),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showDevlog) {
        Dialog(onDismissRequest = { showDevlog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Voidy OS 26.3 Developer Beta 7",
                        color = Color(0xFF111827),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showDevlog = false }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Close", color = Color(0xFF007AFF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color = Color(0xFFE5E7EB))
                Text(
                    text = "• True 3D optical Liquid Glass water-droplet refraction with Fresnel meniscus highlights & Studio parity\n" +
                        "• Apple iOS Focus Modes, StandBy Desk Clock, Control Center & Dynamic Island\n" +
                        "• Google Pixel Material 3 Expressive At a Glance pill & dynamic wallpaper palette\n" +
                        "• Infinix XOS 16 Smart Sidebar, XArena Game Turbo & 9 Charging Animations",
                    color = Color(0xFF374151),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
