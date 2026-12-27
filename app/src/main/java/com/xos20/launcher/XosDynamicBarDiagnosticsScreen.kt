package com.xos20.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BarDiagnosticEvalResult(
    val id: String,
    val title: String,
    val detail: String,
    val ok: Boolean,
    val optional: Boolean = false
)

internal fun evaluateBarDiagnostics(
    overlayOk: Boolean,
    serviceRunning: Boolean,
    activeRoute: DynamicBarRoute,
    runtimeInfo: BarWindowRuntimeInfo,
    placement: BarPlacement,
    screenWPx: Int,
    screenHPx: Int,
    barWPx: Int,
    barHPx: Int,
    hasDataStoreBucket: Boolean
): List<BarDiagnosticEvalResult> {
    val sw = screenWPx.coerceAtLeast(320)
    val sh = screenHPx.coerceAtLeast(480)
    val originPort = BarPlacementGeometry.computeOriginPx(
        screenWPx = sw,
        screenHPx = sh,
        barWPx = barWPx.coerceAtLeast(90),
        barHPx = barHPx.coerceAtLeast(30),
        fx = placement.fx,
        fy = placement.fy,
        followCutout = placement.followCutout,
        cutoutCenterPx = runtimeInfo.cutoutCenterPx,
        cutoutBottomPx = runtimeInfo.cutoutBottomPx,
        isActiveOrExpanded = true
    )
    val originLand = BarPlacementGeometry.computeOriginPx(
        screenWPx = maxOf(sw, sh),
        screenHPx = minOf(sw, sh),
        barWPx = barWPx.coerceAtLeast(90),
        barHPx = barHPx.coerceAtLeast(30),
        fx = placement.fx,
        fy = placement.fy,
        followCutout = placement.followCutout,
        cutoutCenterPx = null,
        cutoutBottomPx = 0,
        isActiveOrExpanded = true
    )
    val boundsOk = placement.fx in 0f..1f &&
        placement.fy in 0f..1f &&
        originPort.leftPx >= 0 &&
        originPort.leftPx + barWPx <= sw &&
        originPort.topPx >= 0 &&
        originPort.topPx + barHPx <= sh
    val windowOk = runtimeInfo.attached || activeRoute == DynamicBarRoute.IN_LAUNCHER
    val touchRegionMatches = if (runtimeInfo.attached) {
        runtimeInfo.touchFlagsValid &&
            runtimeInfo.windowWidthPx > 0 &&
            runtimeInfo.windowHeightPx > 0 &&
            runtimeInfo.windowWidthPx == runtimeInfo.measuredBarWidthPx &&
            runtimeInfo.windowHeightPx == runtimeInfo.measuredBarHeightPx
    } else true
    val cutoutOk = runtimeInfo.cutoutRectValid &&
        (runtimeInfo.cutoutBottomPx <= 0 || originPort.topPx >= runtimeInfo.cutoutBottomPx)
    val recalcOk = originPort.leftPx in 0..(sw - barWPx).coerceAtLeast(0) &&
        originLand.leftPx in 0..(maxOf(sw, sh) - barWPx).coerceAtLeast(0) &&
        originLand.topPx in 0..(minOf(sw, sh) - barHPx).coerceAtLeast(0)

    return listOf(
        BarDiagnosticEvalResult(
            id = "overlay_perm",
            title = "1. Overlay Permission",
            detail = if (overlayOk) "Granted • System overlay window allowed over all apps"
            else "Missing • Route 3 In-Launcher Host active until granted",
            ok = overlayOk
        ),
        BarDiagnosticEvalResult(
            id = "fg_service",
            title = "2. Foreground Overlay Service",
            detail = when {
                serviceRunning -> "Running • Foreground special-use overlay service active"
                activeRoute == DynamicBarRoute.IN_LAUNCHER -> "Route 3 In-Launcher mode selected (no FGS needed)"
                !overlayOk -> "Waiting for Overlay permission"
                else -> "Stopped • Tap Fix to start foreground service"
            },
            ok = serviceRunning || activeRoute == DynamicBarRoute.IN_LAUNCHER
        ),
        BarDiagnosticEvalResult(
            id = "window_attached",
            title = "3. Window Attached",
            detail = when {
                runtimeInfo.attached -> "Attached (${runtimeInfo.route.name}) • ${runtimeInfo.windowWidthPx}×${runtimeInfo.windowHeightPx}px @ (${runtimeInfo.windowLeftPx}, ${runtimeInfo.windowTopPx})"
                activeRoute == DynamicBarRoute.IN_LAUNCHER -> "Route 3 In-Launcher Host ready"
                else -> "Detached • Tap Fix to attach & test window"
            },
            ok = windowOk
        ),
        BarDiagnosticEvalResult(
            id = "placement_bounds",
            title = "4. Placement Inside Bounds",
            detail = if (boundsOk) "In bounds • fx=${"%.2f".format(placement.fx)}, fy=${"%.2f".format(placement.fy)} -> (${originPort.leftPx}, ${originPort.topPx})px"
            else "Out of bounds • fx=${placement.fx}, fy=${placement.fy} exceeds ${sw}×${sh}px",
            ok = boundsOk
        ),
        BarDiagnosticEvalResult(
            id = "touch_region",
            title = "5. Touch Region == Bar Size",
            detail = if (touchRegionMatches) "Exact match • Touchable window equals measured bar (${runtimeInfo.measuredBarWidthPx}×${runtimeInfo.measuredBarHeightPx}px)"
            else "Mismatch • Window=${runtimeInfo.windowWidthPx}×${runtimeInfo.windowHeightPx} vs Bar=${runtimeInfo.measuredBarWidthPx}×${runtimeInfo.measuredBarHeightPx}",
            ok = touchRegionMatches
        ),
        BarDiagnosticEvalResult(
            id = "cutout_rect",
            title = "6. Cutout Rect Valid",
            detail = if (cutoutOk) {
                if (runtimeInfo.cutoutBottomPx > 0) "Valid • Top cutout bottom=${runtimeInfo.cutoutBottomPx}px, center=${runtimeInfo.cutoutCenterPx ?: "none"}"
                else "Valid • No obstructive top display cutout detected"
            } else "Invalid or overlapping cutout (bottom=${runtimeInfo.cutoutBottomPx}px)",
            ok = cutoutOk
        ),
        BarDiagnosticEvalResult(
            id = "datastore_persist",
            title = "7. DataStore Placement Persistence",
            detail = if (hasDataStoreBucket) "Persisted • Fractional bucket saved in Preferences DataStore"
            else "Using default profile • Tap Fix to persist current placement",
            ok = hasDataStoreBucket
        ),
        BarDiagnosticEvalResult(
            id = "rotation_recalc",
            title = "8. Rotation & Config Recalc",
            detail = if (recalcOk) "Verified • Portrait (${originPort.leftPx},${originPort.topPx}) & Landscape (${originLand.leftPx},${originLand.topPx}) valid (recalcs=${runtimeInfo.recalcCount})"
            else "Recalc clamping required across orientation change",
            ok = recalcOk
        )
    )
}

private data class DiagnosticCheckItem(
    val title: String,
    val detail: String,
    val ok: Boolean,
    val optional: Boolean = false,
    val actionLabel: String?,
    val onAction: () -> Unit
)

@Composable
fun DynamicBarDiagnosticsScreen(
    onEnterEditMode: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val diag by DynamicBarController.diagnostics.collectAsState()
    val barState by DynamicBarController.state.collectAsState()
    val serviceRunning by DynamicBarController.serviceRunning.collectAsState()
    val windowAttached by DynamicBarController.windowAttached.collectAsState()
    val runtimeInfo by DynamicBarController.barWindowRuntimeInfo.collectAsState()
    val notifEnabled by NotifStore.enabled.collectAsState()
    val prefsVer by DynamicBarPrefs.version.collectAsState()
    val placeVer by BarPlacementPrefs.version.collectAsState()

    var refreshTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var testTriggeredBanner by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick = System.currentTimeMillis()
                DynamicBarRouteLadder.syncOverlayService(ctx)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val overlayOk = remember(refreshTick) { DynamicBarRouteLadder.hasOverlayPermission(ctx) }
    val activeRoute = remember(refreshTick, prefsVer) { DynamicBarRouteLadder.activeRoute(ctx) }
    val bucket = remember(refreshTick) { BarPlacementPrefs.bucketKey(ctx) }
    val placement = remember(refreshTick, placeVer, bucket) { BarPlacementPrefs.load(ctx, bucket) }
    val hasPersistedBucket = remember(refreshTick, placeVer, bucket) { BarPlacementPrefs.hasPersistedBucket(ctx, bucket) }
    val dm = ctx.resources.displayMetrics
    val barWPx = if (runtimeInfo.measuredBarWidthPx > 0) runtimeInfo.measuredBarWidthPx else (placement.compactWidthDp * dm.density).toInt()
    val barHPx = if (runtimeInfo.measuredBarHeightPx > 0) runtimeInfo.measuredBarHeightPx else (44f * placement.compactScale * dm.density).toInt()

    val checks = remember(
        overlayOk, notifEnabled, serviceRunning, windowAttached, runtimeInfo,
        activeRoute, barState.cards.size, placement, hasPersistedBucket
    ) {
        val evals = evaluateBarDiagnostics(
            overlayOk = overlayOk,
            serviceRunning = serviceRunning,
            activeRoute = activeRoute,
            runtimeInfo = runtimeInfo,
            placement = placement,
            screenWPx = dm.widthPixels,
            screenHPx = dm.heightPixels,
            barWPx = barWPx,
            barHPx = barHPx,
            hasDataStoreBucket = hasPersistedBucket
        )
        evals.map { ev ->
            val (label, action) = when (ev.id) {
                "overlay_perm" -> (if (ev.ok) null else "Fix") to {
                    runCatching {
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    Unit
                }
                "fg_service" -> (if (ev.ok) "Sync" else "Fix") to {
                    DynamicBarPrefs.setOverlayMode(ctx, 0)
                    DynamicBarRouteLadder.syncOverlayService(ctx)
                    refreshTick = System.currentTimeMillis()
                }
                "window_attached" -> (if (ev.ok) "Test" else "Fix") to {
                    DynamicBarRouteLadder.syncOverlayService(ctx)
                    DynamicBarController.triggerDiagnosticTest(ctx)
                    testTriggeredBanner = true
                    refreshTick = System.currentTimeMillis()
                }
                "placement_bounds" -> (if (ev.ok) null else "Fix") to {
                    val fixed = placement.clamped(maxExpandedW = (dm.widthPixels / dm.density - 20f).coerceAtLeast(260f))
                    BarPlacementPrefs.save(ctx, fixed, bucket)
                    refreshTick = System.currentTimeMillis()
                }
                "touch_region" -> (if (ev.ok) null else "Fix") to {
                    DynamicBarRouteLadder.syncOverlayService(ctx)
                    refreshTick = System.currentTimeMillis()
                }
                "cutout_rect" -> (if (ev.ok) null else "Fix") to {
                    BarPlacementPrefs.save(ctx, placement.copy(followCutout = true).clamped(), bucket)
                    refreshTick = System.currentTimeMillis()
                }
                "datastore_persist" -> (if (ev.ok) null else "Fix") to {
                    BarPlacementPrefs.save(ctx, placement, bucket)
                    refreshTick = System.currentTimeMillis()
                }
                else -> (if (ev.ok) null else "Fix") to {
                    val clamped = placement.clamped()
                    BarPlacementPrefs.save(ctx, clamped, "port_COMPACT")
                    BarPlacementPrefs.save(ctx, clamped, "land_COMPACT")
                    BarPlacementPrefs.save(ctx, clamped, bucket)
                    refreshTick = System.currentTimeMillis()
                }
            }
            DiagnosticCheckItem(
                title = ev.title,
                detail = ev.detail,
                ok = ev.ok,
                optional = ev.optional,
                actionLabel = label,
                onAction = action
            )
        }
    }

    val lastEventText = remember(diag.lastEventTimestampMs, refreshTick) {
        if (diag.lastEventTimestampMs <= 0L) {
            "No events yet"
        } else {
            val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            val secAgo = ((System.currentTimeMillis() - diag.lastEventTimestampMs) / 1000L).coerceAtLeast(0L)
            "${fmt.format(Date(diag.lastEventTimestampMs))} (${secAgo}s ago)"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F18))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("dynamic_bar_diagnostics_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onBack)
                            .testTag("diagnostics_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                    }
                    Column {
                        Text("Dynamic Bar Diagnostics", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            when (activeRoute) {
                                DynamicBarRoute.SYSTEM_OVERLAY -> "Active Route: 1 • System Overlay"
                                DynamicBarRoute.ACCESSIBILITY_OVERLAY -> "Active Route: 2 • Accessibility Overlay"
                                DynamicBarRoute.IN_LAUNCHER -> "Active Route: 3 • In-Launcher Host"
                            },
                            color = Color(0xFF38BDF8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { refreshTick = System.currentTimeMillis() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Refresh, "Refresh diagnostics", tint = Color.White)
                }
            }

            // Test + Edit Layout action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0284C7))
                        .clickable {
                            DynamicBarController.triggerDiagnosticTest(ctx)
                            testTriggeredBanner = true
                            refreshTick = System.currentTimeMillis()
                        }
                        .testTag("diagnostics_test_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Test (Timer + Media)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color(0xFF38BDF8).copy(0.45f), RoundedCornerShape(16.dp))
                        .clickable { onEnterEditMode() }
                        .testTag("diagnostics_edit_bar_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.OpenWith, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(17.dp))
                        Text("Resize & Move", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (testTriggeredBanner) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF34D399).copy(alpha = 0.16f))
                        .border(1.dp, Color(0xFF34D399).copy(0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Sample Countdown + Media cards injected! Swipe bar or tap × to test.",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Live summary row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("LIVE SOURCES", color = Color(0xFF38BDF8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("${diag.sourceCardCounts.count { it.value > 0 }} / ${DynamicBarController.allSourceMetadata.size} active", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("LIVE CARDS", color = Color(0xFF38BDF8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("${barState.cards.size} (${barState.mode.name})", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("LAST EVENT", color = Color(0xFF38BDF8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(lastEventText, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("SYSTEM HEALTH & ROUTE LADDER", color = Color(0xFF38BDF8), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
                items(checks, key = { it.title }) { item ->
                    val statusColor = when {
                        item.ok -> Color(0xFF34D399)
                        item.optional -> Color(0xFFFBBF24)
                        else -> Color(0xFFF87171)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, statusColor.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(item.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(item.detail, color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp)
                        }
                        item.actionLabel?.let { label ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.22f))
                                    .border(1.dp, statusColor.copy(0.55f), CircleShape)
                                    .clickable(onClick = item.onAction)
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text("TASK SOURCES (${DynamicBarController.allSourceMetadata.size})", color = Color(0xFF38BDF8), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
                items(DynamicBarController.allSourceMetadata, key = { it.first }) { (key, label) ->
                    val cnt = diag.sourceCardCounts[key] ?: 0
                    val enabled = DynamicBarPrefs.isSourceEnabled(ctx, key, true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (!enabled) "Disabled in settings" else if (cnt > 0) "Publishing live" else "Listening",
                                color = Color.White.copy(alpha = 0.56f),
                                fontSize = 11.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (cnt > 0) Color(0xFF38BDF8).copy(0.24f) else Color.White.copy(0.08f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "$cnt card${if (cnt == 1) "" else "s"}",
                                color = if (cnt > 0) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.65f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
