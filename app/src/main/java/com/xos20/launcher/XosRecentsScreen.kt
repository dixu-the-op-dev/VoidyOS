package com.xos20.launcher

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassRowBg
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import kotlin.math.roundToInt

/**
 * XOS 2.0 Recents / Multitasking Screen.
 * Features UsageStatsManager ranking (with launch-hit fallback), pinned task locks,
 * search filtering, split-screen launch, swipe-to-dismiss, and Liquid Transform motion.
 */
@Composable
fun XosRecentsScreen(
    ui: Ui,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val pinsSp = remember { ctx.getSharedPreferences("xos_recents_pins", Context.MODE_PRIVATE) }
    var pinnedIds by remember {
        mutableStateOf(pinsSp.getStringSet("pinned_ids", emptySet())?.toSet() ?: emptySet())
    }
    var searchQuery by remember { mutableStateOf("") }

    val usageMap = remember(ctx) {
        if (!XosPrivacyAudit.hasUsageStats(ctx)) emptyMap()
        else runCatching {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val now = System.currentTimeMillis()
            usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 86_400_000L, now)
                ?.associate { it.packageName to it.lastTimeUsed }
                ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    val recentApps = remember(usageMap, pinnedIds) {
        val list = ui.apps.values
            .sortedWith(
                compareByDescending<AppEntry> { it.id in pinnedIds }
                    .thenByDescending { usageMap[it.pkg] ?: 0L }
                    .thenByDescending { ui.cfg.hits(it.id) }
            )
            .take(18)
        mutableStateListOf<AppEntry>().apply { addAll(list) }
    }

    val shownApps = remember(recentApps.toList(), searchQuery) {
        if (searchQuery.isBlank()) recentApps.toList()
        else recentApps.filter { it.label.contains(searchQuery.trim(), ignoreCase = true) }
    }

    val am = remember { ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }
    val memInfo = remember {
        ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
    }
    val availGb = remember(memInfo) { "%.1f".format(memInfo.availMem / (1024f * 1024f * 1024f)) }
    val totalGb = remember(memInfo) { "%.1f".format(memInfo.totalMem / (1024f * 1024f * 1024f)) }

    val studioGlass = LiquidGlassManager.activeConfig
    val isLightGlass = isGlassSurfaceLight(ui.isLightWallpaper, studioGlass)
    val ink = adaptiveGlassInk(ui.isLightWallpaper, studioGlass, ui.cfg.textColorMode.v)
    val subInk = adaptiveGlassSubInk(ui.isLightWallpaper, studioGlass, ui.cfg.textColorMode.v)
    val accentInk = adaptiveGlassAccent(ui.isLightWallpaper, studioGlass, ui.cfg.textColorMode.v)
    val chipBg = adaptiveGlassRowBg(ui.isLightWallpaper, studioGlass, ui.cfg.textColorMode.v)

    fun togglePin(id: String) {
        val next = pinnedIds.toMutableSet()
        if (!next.add(id)) next.remove(id)
        pinnedIds = next
        pinsSp.edit().putStringSet("pinned_ids", next).apply()
    }

    fun launchSplitScreen(app: AppEntry) {
        val launchIntent = ctx.packageManager.getLaunchIntentForPackage(app.pkg)
        if (launchIntent == null) {
            Toast.makeText(ctx, "Split screen requires a launchable external app", Toast.LENGTH_SHORT).show()
            return
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            ctx.startActivity(launchIntent)
            onClose()
        }.onFailure {
            Toast.makeText(ctx, "Multi-window split unavailable on this display", Toast.LENGTH_SHORT).show()
        }
    }

    PanelSurface(
        scrim = if (studioGlass.dark) 0.40f else 0.14f,
        lightFrosted = isLightGlass && !studioGlass.dark,
        preserveTextColorMode = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .liquidMorphContainer(visible = true, kind = LiquidTransformKind.RECENTS)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Task Manager",
                        color = ink,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "$availGb GB / $totalGb GB RAM Available" +
                            if (usageMap.isNotEmpty()) " • Live Usage" else "",
                        color = accentInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .clickable { onClose() }
                        .testTag("recents_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close Recents",
                        tint = ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Search Filter Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(chipBg)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = subInk, modifier = Modifier.size(18.dp))
                Box(Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Filter running apps...", color = subInk, fontSize = 13.5.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ink, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(accentInk),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recents_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear filter",
                        tint = subInk,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (shownApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (searchQuery.isBlank()) "No Recent Tasks" else "No matching tasks",
                        color = subInk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                val listState = rememberLazyListState()
                LazyRow(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(shownApps, key = { _, item -> item.id }) { _, app ->
                        val isPinned = app.id in pinnedIds
                        RecentAppCard(
                            app = app,
                            ui = ui,
                            ink = ink,
                            accentInk = accentInk,
                            chipBg = chipBg,
                            isPinned = isPinned,
                            onResume = {
                                ui.launch(app)
                                if (!isOwn(app.pkg)) onClose()
                            },
                            onTogglePin = { togglePin(app.id) },
                            onSplitLaunch = { launchSplitScreen(app) },
                            onDismiss = {
                                if (isPinned) {
                                    Toast.makeText(ctx, "${app.label} is pinned", Toast.LENGTH_SHORT).show()
                                } else {
                                    recentApps.removeAll { it.id == app.id }
                                    if (recentApps.isEmpty()) onClose()
                                }
                            }
                        )
                    }
                }
            }

            // Bottom Clear All Button preserving pinned tasks
            Box(
                modifier = Modifier
                    .padding(bottom = 14.dp)
                    .liquidGlass(studioGlass, RoundedCornerShape(32.dp))
                    .clickable {
                        recentApps.removeAll { it.id !in pinnedIds }
                        if (recentApps.isEmpty()) {
                            onClose()
                        } else {
                            Toast.makeText(ctx, "Kept ${recentApps.size} pinned task(s)", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 34.dp, vertical = 14.dp)
                    .testTag("recents_clear_all_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.CleaningServices,
                        contentDescription = "Clear All",
                        tint = ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "Clear All Tasks",
                        color = ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun RecentAppCard(
    app: AppEntry,
    ui: Ui,
    ink: Color,
    accentInk: Color,
    chipBg: Color,
    isPinned: Boolean,
    onResume: () -> Unit,
    onTogglePin: () -> Unit,
    onSplitLaunch: () -> Unit,
    onDismiss: () -> Unit
) {
    var offsetY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetY by animateFloatAsState(
        targetValue = offsetY,
        animationSpec = MotionCatalog.byId("R1").spec(),
        label = "offsetY"
    )
    val genieAssigned = MotionPrefs.assignedId(MotionAssignSlot.RECENTS_CLOSE) == "L10" &&
        MotionPrefs.isEnabled("L10") &&
        !MotionPrefs.reduce
    val dismissFrac = (-animatedOffsetY / 260f).coerceIn(0f, 1f)
    val studioGlass = LiquidGlassManager.activeConfig
    val lockTint = if (ink == Color.White) Color(0xFFFFD54F) else Color(0xFFB45309)

    Column(
        modifier = Modifier
            .width(220.dp)
            .height(380.dp)
            .offset { IntOffset(0, animatedOffsetY.roundToInt()) }
            .graphicsLayer {
                val r1Active = MotionPrefs.isEnabled("R1") && !MotionPrefs.reduce
                if (r1Active && MotionPrefs.getVariant(MotionCatalog.R1) == "Depth Tilt") {
                    rotationX = (dismissFrac * 8f).coerceIn(0f, 12f)
                }
                if (genieAssigned && dismissFrac > 0.02f) {
                    val s = 1f - dismissFrac * 0.48f
                    scaleX = s
                    scaleY = 1f - dismissFrac * 0.25f
                    alpha = (1f - dismissFrac * 0.85f).coerceIn(0.15f, 1f)
                } else {
                    alpha = (1f - dismissFrac * 0.6f).coerceIn(0.4f, 1f)
                }
            }
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    offsetY = (offsetY + delta).coerceAtMost(0f)
                },
                onDragStopped = {
                    if (offsetY < -180f) {
                        onDismiss()
                    } else {
                        offsetY = 0f
                    }
                }
            )
            .clickable { onResume() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val isLocked = ui.cfg.isAppLocked(app.pkg) || ui.cfg.isAppLocked(app.id)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppGlyph(app, ui, size = 26.dp)
            Text(
                app.label,
                color = ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (isLocked) {
                Icon(Icons.Rounded.Lock, contentDescription = "App Locked", tint = lockTint, modifier = Modifier.size(15.dp))
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isPinned) accentInk.copy(alpha = 0.22f) else chipBg)
                    .clickable { onTogglePin() }
                    .padding(5.dp)
            ) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = if (isPinned) "Unpin Task" else "Pin Task",
                    tint = if (isPinned) accentInk else ink.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp)
                )
            }
            if (!isOwn(app.pkg)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(chipBg)
                        .clickable { onSplitLaunch() }
                        .padding(5.dp)
                ) {
                    Icon(
                        Icons.Rounded.Splitscreen,
                        contentDescription = "Split Screen",
                        tint = ink.copy(alpha = 0.8f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .then(
                    if (isPinned) Modifier.border(1.4.dp, accentInk.copy(alpha = 0.65f), RoundedCornerShape(26.dp))
                    else Modifier
                )
                .liquidGlass(studioGlass, RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppGlyph(app, ui, size = 72.dp)
                Text(
                    app.label,
                    color = ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                if (isPinned) {
                    Text(
                        "Pinned",
                        color = accentInk,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (isLocked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .background(chipBg, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = lockTint, modifier = Modifier.size(14.dp))
                        Text("PIN Protected", color = lockTint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

