package com.xos20.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassRowBg
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import java.io.File

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.xos20.launcher.perf.BugSweepReport
import com.xos20.launcher.perf.LagGuard
import com.xos20.launcher.perf.LagLevel
import com.xos20.launcher.perf.PerfSnapshot
import com.xos20.launcher.perf.XosBugSweep
import com.xos20.launcher.perf.XosFrameMetricsTracker

object XosDepthDebugState {
    var overlayEnabled by mutableStateOf(false)
    var lastComponentCount by mutableStateOf(0)
    var lastSelectedComponents by mutableStateOf<List<Int>>(emptyList())
    var lastComponentBoxes by mutableStateOf<List<String>>(emptyList())
    var lastElementCoverages by mutableStateOf<List<String>>(emptyList())
    var lastQualityScore by mutableStateOf("Unverified")
    var lastMaskPreview by mutableStateOf<Bitmap?>(null)
}

data class DiagnosticsSnapshot(
    val totalStorageGb: Float,
    val freeStorageGb: Float,
    val appCacheBytes: Long,
    val ramAvailMb: Long,
    val ramTotalMb: Long,
    val batteryPct: Int,
    val batteryTempC: Float,
    val batteryVoltageMv: Int,
    val batteryHealthLabel: String,
    val targetHz: Float,
    val measuredFps: Int,
    val avgFrameMs: Float,
    val jankFrames: Int,
    val frameSamples: Int,
    val renderRoute: String,
    val glassQualityLevel: String,
    val lagGuardLevel: LagLevel,
    val perf: PerfSnapshot,
    val baselineSummary: String,
    val bugSweep: BugSweepReport,
    val barPlacementSummary: String,
    val windowWidthPx: Int,
    val windowHeightPx: Int,
    val densityDpi: Int,
    val systemFontScale: Float,
    val clockFontLabel: String,
    val homeWallSizeLabel: String,
    val lockWallSizeLabel: String,
    val homeMaskSizeLabel: String,
    val lockMaskSizeLabel: String,
    val depthQualityLabel: String,
    val depthDetailTier: String,
    val depthRoute: String,
    val speechRoute: String
)

object XosDiagnosticsReader {
    fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var sum = 0L
        dir.listFiles()?.forEach { sum += dirSize(it) }
        return sum
    }

    fun clearDirContents(dir: File?) {
        dir?.listFiles()?.forEach { it.deleteRecursively() }
    }

    fun collect(ctx: Context): DiagnosticsSnapshot {
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalStorage = (stat?.totalBytes ?: 0L) / (1024f * 1024f * 1024f)
        val freeStorage = (stat?.availableBytes ?: 0L) / (1024f * 1024f * 1024f)
        val cacheBytes = dirSize(ctx.cacheDir) + dirSize(ctx.codeCacheDir)

        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(mi) }
        val ramAvail = mi.availMem / (1024L * 1024L)
        val ramTotal = mi.totalMem / (1024L * 1024L)

        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batIntent = runCatching { ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 }
            ?: batIntent?.let {
                val lvl = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (lvl >= 0 && sc > 0) (lvl * 100 / sc) else 100
            } ?: 100
        val tempC = (batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300) / 10f
        val voltMv = batIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3900) ?: 3900
        val healthCode = batIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val healthLabel = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            else -> "Nominal"
        }

        XosRuntimeMetrics.syncFromDisk(ctx)
        val winBounds = XosWindowMetrics.realWindowBoundsPx(ctx)
        val dm = ctx.resources.displayMetrics
        val sysFontScale = ctx.resources.configuration.fontScale
        val perf = LiquidGlassPerformance.snapshot()
        val framePerf = XosFrameMetricsTracker.snapshot()
        val bar = BarPlacementPrefs.load(ctx)
        val barSummary = "preset=${bar.presetName}, followCutout=${bar.followCutout}, " +
            "xOff=${"%.1f".format(bar.xOffsetDp)}dp, y=${"%.1f".format(bar.yDp)}dp, " +
            "compact=${bar.compactWidthDp.toInt()}dp×${"%.2f".format(bar.compactScale)} r=${bar.compactRadiusDp.toInt()}dp, " +
            "expanded=${bar.expandedWidthDp.toInt()}dp×${"%.2f".format(bar.expandedScale)}"

        return DiagnosticsSnapshot(
            totalStorageGb = totalStorage,
            freeStorageGb = freeStorage,
            appCacheBytes = cacheBytes,
            ramAvailMb = ramAvail,
            ramTotalMb = ramTotal,
            batteryPct = cap.coerceIn(0, 100),
            batteryTempC = tempC,
            batteryVoltageMv = voltMv,
            batteryHealthLabel = healthLabel,
            targetHz = LiquidGlassPerformance.targetRefreshHz,
            measuredFps = perf.measuredFps,
            avgFrameMs = perf.avgFrameMs,
            jankFrames = LiquidGlassPerformance.jankFrames,
            frameSamples = LiquidGlassPerformance.frameSamples,
            renderRoute = perf.activeRoute,
            glassQualityLevel = LiquidGlassPerformance.quality(LiquidGlassManager.activePerfProfile).name,
            lagGuardLevel = LagGuard.level,
            perf = framePerf,
            baselineSummary = XosFrameMetricsTracker.readBaselineText(ctx),
            bugSweep = XosBugSweep.auditReport(ctx),
            barPlacementSummary = barSummary,
            windowWidthPx = winBounds.width,
            windowHeightPx = winBounds.height,
            densityDpi = dm.densityDpi,
            systemFontScale = sysFontScale,
            clockFontLabel = "${XosRuntimeMetrics.clockFontName} (${XosRuntimeMetrics.clockFontResName}, w=${XosRuntimeMetrics.clockWeight})",
            homeWallSizeLabel = if (XosRuntimeMetrics.homeWallWidthPx > 0) "${XosRuntimeMetrics.homeWallWidthPx}x${XosRuntimeMetrics.homeWallHeightPx}px" else "Default",
            lockWallSizeLabel = if (XosRuntimeMetrics.lockWallWidthPx > 0) "${XosRuntimeMetrics.lockWallWidthPx}x${XosRuntimeMetrics.lockWallHeightPx}px" else "Shared/Default",
            homeMaskSizeLabel = if (XosRuntimeMetrics.homeMaskWidthPx > 0) "${XosRuntimeMetrics.homeMaskWidthPx}x${XosRuntimeMetrics.homeMaskHeightPx}px" else "None",
            lockMaskSizeLabel = if (XosRuntimeMetrics.lockMaskWidthPx > 0) "${XosRuntimeMetrics.lockMaskWidthPx}x${XosRuntimeMetrics.lockMaskHeightPx}px" else "None",
            depthQualityLabel = XosRuntimeMetrics.depthQualityLabel,
            depthDetailTier = XosRuntimeMetrics.depthDetailTier,
            depthRoute = XosRuntimeMetrics.depthRoute,
            speechRoute = XosRuntimeMetrics.speechRoute
        )
    }

    fun formatReport(snap: DiagnosticsSnapshot, densityValue: Float, composeFontScale: Float): String = buildString {
        appendLine("Voidy OS Device Parity & Diagnostics Report")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / SDK ${Build.VERSION.SDK_INT})")
        appendLine("Window (px, real WindowMetrics): ${snap.windowWidthPx}x${snap.windowHeightPx}")
        appendLine("Density: ${"%.2f".format(densityValue)} (${snap.densityDpi} dpi) | System fontScale: ${"%.2f".format(snap.systemFontScale)} (Compose: ${"%.2f".format(composeFontScale)}, Clock locked: 1.00)")
        appendLine("Clock Font: ${snap.clockFontLabel}")
        appendLine("Wallpaper Sizes: Home=${snap.homeWallSizeLabel} | Lock=${snap.lockWallSizeLabel}")
        appendLine("Mask Sizes: Home=${snap.homeMaskSizeLabel} | Lock=${snap.lockMaskSizeLabel}")
        appendLine("Depth Engine: ${snap.depthRoute} | Detail=${snap.depthDetailTier} | Quality=${snap.depthQualityLabel}")
        appendLine("Speech Route: ${snap.speechRoute}")
        appendLine("Glass Render Route: ${snap.renderRoute} | Quality=${snap.glassQualityLevel} | LagGuard=${snap.lagGuardLevel}")
        appendLine("FrameMetrics: p50=${"%.2f".format(snap.perf.p50Ms)}ms p95=${"%.2f".format(snap.perf.p95Ms)}ms p99=${"%.2f".format(snap.perf.p99Ms)}ms | jank=${snap.perf.jankFrames}/${snap.perf.totalFrames} | idleFPS=${snap.perf.idleFps} | cold=${snap.perf.coldStartMs}ms | RSS=${snap.perf.rssMb}MB")
        appendLine("Baseline: ${snap.baselineSummary}")
        appendLine("Dynamic Bar: ${snap.barPlacementSummary}")
        appendLine("BugSweep: strict=${snap.bugSweep.strictModeActive}, leaks=${snap.bugSweep.leakSuspects}, anr=${snap.bugSweep.anrCount}, crashes20=${snap.bugSweep.crashesInLast20}/${snap.bugSweep.sessionsTracked}")
        appendLine("RAM: ${snap.ramAvailMb}/${snap.ramTotalMb} MB | Storage Free: ${"%.1f".format(snap.freeStorageGb)}/${"%.1f".format(snap.totalStorageGb)} GB")
    }
}

@Composable
fun DiagnosticsHubScreen(
    ui: Ui,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val tick by rememberTick(2000)
    var refreshKey by remember { mutableLongStateOf(0L) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    val snap = remember(tick, refreshKey) { XosDiagnosticsReader.collect(ctx) }

    val glass = LiquidGlassManager.activeConfig
    val isLight = isGlassSurfaceLight(ui.isLightWallpaper, glass)
    val ink = adaptiveGlassInk(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val subInk = adaptiveGlassSubInk(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val accent = adaptiveGlassAccent(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val rowBg = adaptiveGlassRowBg(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)

    @Composable
    fun metricCard(icon: ImageVector, title: String, headline: String, subtitle: String, progress: Float? = null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(Glass.Default, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
                    Text(title, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(headline, color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = accent,
                    trackColor = rowBg
                )
            }
            Text(subtitle, color = subInk, fontSize = 12.sp)
        }
    }

    PanelSurface(scrim = if (glass.dark) 0.42f else 0.18f, lightFrosted = isLight && !glass.dark, preserveTextColorMode = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(rowBg)
                            .clickable { onBack() }
                            .testTag("diagnostics_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ink, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("Storage & Diagnostics", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE}", color = subInk, fontSize = 12.sp)
                    }
                }
            }

            statusNotice?.let {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.16f)).padding(10.dp)) {
                    Text(it, color = ink, fontSize = 12.5.sp)
                }
            }

            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val storageFrac = if (snap.totalStorageGb > 0f) (snap.totalStorageGb - snap.freeStorageGb) / snap.totalStorageGb else 0f
                val cacheMb = "%.2f".format(snap.appCacheBytes / (1024f * 1024f))
                metricCard(
                    Icons.Rounded.Storage,
                    "Internal Storage",
                    "${"%.1f".format(snap.freeStorageGb)} GB free",
                    "Total ${"%.1f".format(snap.totalStorageGb)} GB • Launcher cache: $cacheMb MB",
                    storageFrac
                )

                val ramFrac = if (snap.ramTotalMb > 0L) (snap.ramTotalMb - snap.ramAvailMb).toFloat() / snap.ramTotalMb.toFloat() else 0f
                metricCard(
                    Icons.Rounded.Memory,
                    "System Memory (RAM)",
                    "${snap.ramAvailMb} MB free",
                    "${snap.ramTotalMb} MB total physical memory",
                    ramFrac
                )

                metricCard(
                    Icons.Rounded.BatteryFull,
                    "Battery Telemetry",
                    "${snap.batteryPct}% (${snap.batteryHealthLabel})",
                    "Temp: ${"%.1f".format(snap.batteryTempC)}°C • Voltage: ${snap.batteryVoltageMv} mV",
                    snap.batteryPct / 100f
                )

                metricCard(
                    Icons.Rounded.Speed,
                    "Liquid Glass & LagGuard (${snap.lagGuardLevel.name})",
                    "${snap.measuredFps} FPS / ${snap.targetHz.toInt()} Hz",
                    "Quality: ${snap.glassQualityLevel} • Route: ${snap.renderRoute}\n" +
                        "Live: p50=${"%.2f".format(snap.perf.p50Ms)}ms p95=${"%.2f".format(snap.perf.p95Ms)}ms p99=${"%.2f".format(snap.perf.p99Ms)}ms • idleFPS=${snap.perf.idleFps} • cold=${snap.perf.coldStartMs}ms • RSS=${snap.perf.rssMb}MB\n" +
                        "Baseline: ${snap.baselineSummary}"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(Glass.Default, RoundedCornerShape(22.dp))
                        .padding(14.dp)
                        .testTag("diagnostics_device_parity_card"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.PhonelinkSetup, null, tint = accent, modifier = Modifier.size(18.dp))
                            Text("Device Parity & Render Matrix", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f))
                                .clickable {
                                    val report = XosDiagnosticsReader.formatReport(snap, density.density, density.fontScale)
                                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Voidy OS Diagnostics", report))
                                    statusNotice = "Diagnostics report copied to clipboard"
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("diagnostics_copy_report_btn")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Report", tint = accent, modifier = Modifier.size(13.dp))
                                Text("Copy Report", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text("Clock Font: ${snap.clockFontLabel}", color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("Density: ${"%.2f".format(density.density)} (${snap.densityDpi} dpi) • fontScale: ${"%.2f".format(snap.systemFontScale)} (Clock locked 1.00)", color = subInk, fontSize = 11.5.sp)
                    Text("Window (px): ${snap.windowWidthPx}×${snap.windowHeightPx} • Render: ${snap.renderRoute}", color = subInk, fontSize = 11.5.sp)
                    Text("Wallpaper (px): Home ${snap.homeWallSizeLabel} • Lock ${snap.lockWallSizeLabel}", color = subInk, fontSize = 11.5.sp)
                    Text("Mask (px): Home ${snap.homeMaskSizeLabel} • Lock ${snap.lockMaskSizeLabel}", color = subInk, fontSize = 11.5.sp)
                    Text("Depth: ${snap.depthRoute} • Detail=${snap.depthDetailTier} • Quality=${snap.depthQualityLabel}", color = subInk, fontSize = 11.5.sp)
                    Text("Dynamic Bar: ${snap.barPlacementSummary}", color = subInk, fontSize = 11.5.sp)
                    Text("Speech: ${snap.speechRoute}", color = subInk, fontSize = 11.5.sp)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(Glass.Default, RoundedCornerShape(22.dp))
                        .padding(14.dp)
                        .testTag("diagnostics_bug_sweep_card"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.BugReport, null, tint = accent, modifier = Modifier.size(18.dp))
                        Text("Bug Sweep & Health Monitor", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "StrictMode=${if (snap.bugSweep.strictModeActive) "Active (Debug)" else "Release"} • " +
                            "Retained Refs=${snap.bugSweep.leakSuspects} • ANR Stalls=${snap.bugSweep.anrCount} • " +
                            "Crashes (last ${snap.bugSweep.sessionsTracked} sessions)=${snap.bugSweep.crashesInLast20}",
                        color = subInk,
                        fontSize = 11.5.sp
                    )
                    if (snap.bugSweep.notes.isNotEmpty()) {
                        snap.bugSweep.notes.forEach { n ->
                            Text("• $n", color = Color(0xFFF59E0B), fontSize = 11.sp)
                        }
                    } else {
                        Text("Clean: zero fatal crashes or ANR stalls logged.", color = Color(0xFF10B981), fontSize = 11.5.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(Glass.Default, RoundedCornerShape(22.dp))
                        .padding(14.dp)
                        .testTag("diagnostics_depth_debug_card"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Layers, null, tint = accent, modifier = Modifier.size(18.dp))
                            Text("Depth Debug Overlay", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (XosDepthDebugState.overlayEnabled) accent else rowBg)
                                .clickable {
                                    XosDepthDebugState.overlayEnabled = !XosDepthDebugState.overlayEnabled
                                    statusNotice = if (XosDepthDebugState.overlayEnabled) "Depth Debug Overlay active on Home" else "Depth Debug Overlay hidden"
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("diagnostics_depth_debug_toggle")
                        ) {
                            Text(
                                if (XosDepthDebugState.overlayEnabled) "ON (Home)" else "Enable Overlay",
                                color = if (XosDepthDebugState.overlayEnabled) Color.White else ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        "Components: ${XosDepthDebugState.lastComponentCount} (selected=${XosDepthDebugState.lastSelectedComponents.joinToString()}) • Quality=${XosDepthDebugState.lastQualityScore}",
                        color = subInk,
                        fontSize = 11.5.sp
                    )
                    XosDepthDebugState.lastMaskPreview?.let { previewBmp ->
                        if (!previewBmp.isRecycled) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = "Depth Mask Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            )
                        }
                    }
                    if (XosDepthDebugState.lastComponentBoxes.isNotEmpty()) {
                        Text(
                            "Boxes: " + XosDepthDebugState.lastComponentBoxes.take(4).joinToString(" | "),
                            color = subInk,
                            fontSize = 11.sp
                        )
                    }
                    if (XosDepthDebugState.lastElementCoverages.isNotEmpty()) {
                        XosDepthDebugState.lastElementCoverages.take(6).forEach { line ->
                            Text("• $line", color = subInk, fontSize = 11.sp)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(Glass.Default, RoundedCornerShape(22.dp))
                        .padding(14.dp)
                        .testTag("voidy_core_tier_card"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeTier = SmartGlassTier.fromProfile(ui.cfg.perfProfile.v)
                    val ramGb = remember(refreshKey) { VoidyCore.resolvePhysicalRamGb(ctx) }
                    val recommendedTier = remember(refreshKey) { VoidyCore.autoTierForRam(ctx) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Voidy Core • Smart Glass Tier", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(activeTier.label, color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "${activeTier.summary} • Recommended: ${recommendedTier.label}" +
                            if (ramGb in 0.1f..3.5f) " (<= 3 GB RAM detected)" else "",
                        color = subInk,
                        fontSize = 11.5.sp
                    )
                    val hzLine = remember(refreshKey, com.xos20.launcher.perf.XosRefreshRateEngine.lastStatus) {
                        com.xos20.launcher.perf.XosRefreshRateEngine.describeStatus(ui.act, ui.cfg.refreshRate.v)
                    }
                    val blurKb = com.xos20.launcher.perf.WallpaperBlurCache.sizeKb()
                    val blurCapKb = com.xos20.launcher.perf.WallpaperBlurCache.maxSizeKb()
                    val iconCapMb = XosIconPipeline.maxSizeKb() / 1024
                    Text(
                        "$hzLine • Blur cache: ${blurKb}/${blurCapKb} KB • Icon cap: ${iconCapMb} MB",
                        color = subInk,
                        fontSize = 11.sp,
                        modifier = Modifier.testTag("diagnostics_refresh_rate_status")
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmartGlassTier.entries.forEach { tier ->
                            val sel = tier == activeTier
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) accent else rowBg)
                                    .clickable {
                                        VoidyCore.applyTier(ctx, ui.cfg, tier)
                                        refreshKey++
                                        statusNotice = "Voidy Core set to ${tier.label}"
                                    }
                                    .testTag("voidy_core_tier_${tier.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    tier.label,
                                    color = if (sel) Color.White else ink,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accent)
                            .clickable {
                                val report = VoidyCore.forceFlush(ctx, ui.icons)
                                refreshKey++
                                val freedMb = "%.2f".format(report.freedCacheBytes / (1024f * 1024f))
                                statusNotice = "Force Flush complete ($freedMb MB cache freed • ${report.availRamMbAfter} MB RAM free)"
                            }
                            .testTag("voidy_core_force_flush_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.CleaningServices, null, tint = Color.White, modifier = Modifier.size(17.dp))
                            Text("Force Flush", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(rowBg)
                            .clickable {
                                val chosen = VoidyCore.autoApplyRecommendedTier(ctx, ui.cfg)
                                refreshKey++
                                statusNotice = "Voidy Core auto-tuned: ${chosen.label}"
                            }
                            .testTag("diagnostics_optimize_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Auto-Tune Glass", color = ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
