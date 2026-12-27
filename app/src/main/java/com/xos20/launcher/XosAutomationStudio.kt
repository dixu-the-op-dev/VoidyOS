package com.xos20.launcher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.BatteryManager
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassRowBg
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.applyStudioGlassConfig
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

enum class AutomationTrigger(val id: String, val label: String) {
    BATTERY_LOW("battery_low", "Battery <= 20%"),
    CHARGING("charging", "Power Connected"),
    CHARGE_FULL("charge_full", "Battery Full (100%)"),
    EVENING_TIME("evening_time", "Night Hours (20:00–06:00)"),
    MORNING_TIME("morning_time", "Morning Hours (07:00–11:00)"),
    WIFI_CONNECTED("wifi_connected", "Wi-Fi Connected"),
    GAME_OPEN("game_open", "Game Opened"),
    THREE_FINGER_UP("three_finger_up", "Three-Finger Swipe Up")
}

enum class AutomationAction(val id: String, val label: String) {
    LITE_GLASS("lite_glass", "Switch Glass to Lite Profile"),
    ULTRA_GLASS("ultra_glass", "Switch Glass to Ultra Profile"),
    DARK_GLASS_PRESET("dark_glass", "Apply Dark Smoked Glass"),
    IOS_ORIGINAL_PRESET("ios_original", "Apply iOS Original Glass"),
    ROTATE_WALLPAPER("rotate_wall", "Cycle Preset Wallpaper"),
    ENABLE_ESPORTS("enable_esports", "Engage XArena Esports Mode"),
    PULSE_DYNAMIC_BAR("pulse_dynamic_bar", "Pulse Dynamic Bar Notification"),
    LAUNCH_JARVIS("launch_jarvis", "Launch Jarvis AI")
}

data class AutomationRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val trigger: AutomationTrigger,
    val action: AutomationAction,
    val enabled: Boolean = true,
    val lastTriggeredMs: Long = 0L
)

class AutomationRuleStore(private val sp: SharedPreferences) {
    val rules = mutableStateListOf<AutomationRule>().apply { addAll(load()) }

    private fun load(): List<AutomationRule> {
        val raw = sp.getString("rules_json", null)
        if (raw.isNullOrBlank()) {
            return listOf(
                AutomationRule(
                    id = "rule_battery_lite",
                    name = "Battery Saver Glass",
                    trigger = AutomationTrigger.BATTERY_LOW,
                    action = AutomationAction.LITE_GLASS,
                    enabled = true
                ),
                AutomationRule(
                    id = "rule_game_esports",
                    name = "Voidy Flow: Game → Esports + DND",
                    trigger = AutomationTrigger.GAME_OPEN,
                    action = AutomationAction.ENABLE_ESPORTS,
                    enabled = true
                ),
                AutomationRule(
                    id = "rule_charge_full_pulse",
                    name = "Voidy Flow: 100% Charge Pulse",
                    trigger = AutomationTrigger.CHARGE_FULL,
                    action = AutomationAction.PULSE_DYNAMIC_BAR,
                    enabled = true
                ),
                AutomationRule(
                    id = "rule_three_finger_jarvis",
                    name = "Voidy Flow: 3-Finger Up → Jarvis",
                    trigger = AutomationTrigger.THREE_FINGER_UP,
                    action = AutomationAction.LAUNCH_JARVIS,
                    enabled = true
                ),
                AutomationRule(
                    id = "rule_evening_dark",
                    name = "Night Smoked Glass",
                    trigger = AutomationTrigger.EVENING_TIME,
                    action = AutomationAction.DARK_GLASS_PRESET,
                    enabled = false
                )
            )
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val trig = AutomationTrigger.entries.firstOrNull { it.id == o.optString("trigger") }
                        ?: AutomationTrigger.BATTERY_LOW
                    val act = AutomationAction.entries.firstOrNull { it.id == o.optString("action") }
                        ?: AutomationAction.LITE_GLASS
                    add(
                        AutomationRule(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = o.optString("name", trig.label),
                            trigger = trig,
                            action = act,
                            enabled = o.optBoolean("enabled", true),
                            lastTriggeredMs = o.optLong("lastTriggeredMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun exportJson(): String = JSONArray().apply {
        rules.forEach { r ->
            put(
                JSONObject()
                    .put("id", r.id)
                    .put("name", r.name)
                    .put("trigger", r.trigger.id)
                    .put("action", r.action.id)
                    .put("enabled", r.enabled)
                    .put("lastTriggeredMs", r.lastTriggeredMs)
            )
        }
    }.toString()

    fun importJson(raw: String): Boolean = runCatching {
        val arr = JSONArray(raw)
        val parsed = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val trig = AutomationTrigger.entries.firstOrNull { it.id == o.optString("trigger") }
                    ?: continue
                val act = AutomationAction.entries.firstOrNull { it.id == o.optString("action") }
                    ?: continue
                add(
                    AutomationRule(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        name = o.optString("name", trig.label),
                        trigger = trig,
                        action = act,
                        enabled = o.optBoolean("enabled", true),
                        lastTriggeredMs = o.optLong("lastTriggeredMs", 0L)
                    )
                )
            }
        }
        rules.clear()
        rules.addAll(parsed)
        save()
        true
    }.getOrDefault(false)

    fun save() {
        sp.edit().putString("rules_json", exportJson()).apply()
    }

    fun addRule(name: String, trigger: AutomationTrigger, action: AutomationAction): AutomationRule {
        val rule = AutomationRule(
            name = name.ifBlank { "${trigger.label} → ${action.label}" },
            trigger = trigger,
            action = action,
            enabled = true
        )
        rules.add(0, rule)
        save()
        return rule
    }

    fun toggleRule(id: String) {
        val idx = rules.indexOfFirst { it.id == id }
        if (idx >= 0) {
            rules[idx] = rules[idx].copy(enabled = !rules[idx].enabled)
            save()
        }
    }

    fun deleteRule(id: String) {
        if (rules.removeAll { it.id == id }) save()
    }

    fun evaluateBatteryAndTime(
        ctx: Context,
        batteryPct: Int,
        isCharging: Boolean,
        wifiConnected: Boolean,
        cfg: Cfg,
        xArenaEngine: XosXArenaEngine? = null,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): List<String> {
        val fired = mutableListOf<String>()
        val now = System.currentTimeMillis()
        for (i in rules.indices) {
            val r = rules[i]
            if (!r.enabled) continue
            val matched = when (r.trigger) {
                AutomationTrigger.BATTERY_LOW -> batteryPct in 1..20 && !isCharging
                AutomationTrigger.CHARGING -> isCharging
                AutomationTrigger.CHARGE_FULL -> batteryPct >= 100 && isCharging
                AutomationTrigger.EVENING_TIME -> hourOfDay >= 20 || hourOfDay < 6
                AutomationTrigger.MORNING_TIME -> hourOfDay in 7..11
                AutomationTrigger.WIFI_CONNECTED -> wifiConnected
                AutomationTrigger.GAME_OPEN,
                AutomationTrigger.THREE_FINGER_UP -> false
            }
            if (matched) {
                executeAction(ctx, r.action, cfg, xArenaEngine)
                rules[i] = r.copy(lastTriggeredMs = now)
                fired.add(r.name)
            }
        }
        if (fired.isNotEmpty()) save()
        return fired
    }

    fun evaluateEvent(
        ctx: Context,
        trigger: AutomationTrigger,
        cfg: Cfg,
        xArenaEngine: XosXArenaEngine? = null,
        onLaunchJarvis: (() -> Unit)? = null
    ): List<String> {
        val fired = mutableListOf<String>()
        val now = System.currentTimeMillis()
        for (i in rules.indices) {
            val r = rules[i]
            if (!r.enabled || r.trigger != trigger) continue
            executeAction(ctx, r.action, cfg, xArenaEngine, onLaunchJarvis)
            rules[i] = r.copy(lastTriggeredMs = now)
            fired.add(r.name)
        }
        if (fired.isNotEmpty()) save()
        return fired
    }

    fun executeAction(
        ctx: Context,
        action: AutomationAction,
        cfg: Cfg,
        xArenaEngine: XosXArenaEngine? = null,
        onLaunchJarvis: (() -> Unit)? = null
    ) {
        val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        when (action) {
            AutomationAction.LITE_GLASS -> {
                cfg.perfProfile.set(2)
                LiquidGlassManager.updatePerfProfile(2, glassSp, ctx)
            }
            AutomationAction.ULTRA_GLASS -> {
                cfg.perfProfile.set(0)
                LiquidGlassManager.updatePerfProfile(0, glassSp, ctx)
            }
            AutomationAction.DARK_GLASS_PRESET -> {
                applyStudioGlassConfig(ctx, LiquidGlassPresets.darkGlass, 0, cfg.perfProfile.v)
            }
            AutomationAction.IOS_ORIGINAL_PRESET -> {
                val idx = LiquidGlassPresets.DEFAULT_PRESET_INDEX
                applyStudioGlassConfig(ctx, LiquidGlassPresets.all[idx].second, idx, cfg.perfProfile.v)
            }
            AutomationAction.ROTATE_WALLPAPER -> {
                XosWallpaperAutoRotateReceiver.rotateNextWallpaper(ctx)
            }
            AutomationAction.ENABLE_ESPORTS -> {
                xArenaEngine?.setEsportsMode(true)
            }
            AutomationAction.PULSE_DYNAMIC_BAR -> {
                DynamicBarController.postSystemTransient(
                    BarCard(
                        id = "voidy_flow_pulse_${System.currentTimeMillis()}",
                        sourceKey = "voidy_flows",
                        kind = BarKind.SYSTEM,
                        priority = 88,
                        title = "Battery Full • 100%",
                        subtitle = "Voidy Flow Pulse",
                        isLive = false,
                        isPassiveEvent = true,
                        accentColor = Color(0xFF7AD7F0)
                    ),
                    durationMs = 3500L
                )
            }
            AutomationAction.LAUNCH_JARVIS -> {
                if (onLaunchJarvis != null) {
                    onLaunchJarvis()
                } else {
                    DynamicBarLiveSignals.openJarvis()
                }
            }
        }
    }
}

class XosWallpaperAutoRotateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        rotateNextWallpaper(context)
        val cfg = Cfg(context.getSharedPreferences("xos20", 0))
        val hours = cfg.autoRotateWallHours.v
        if (hours > 0) {
            scheduleAutoRotate(context, hours)
        }
    }

    companion object {
        private val BUNDLED_WALLS = listOf(
            com.example.R.drawable.img_voidui_flagship_wp,
            com.example.R.drawable.wp_bugatti_bolide_default,
            com.example.R.drawable.img_bugatti_white_wp,
            com.example.R.drawable.wp_giyu_overlook,
            com.example.R.drawable.wp_tanjiro_clean,
            com.example.R.drawable.wp_mountain_sunset,
            com.example.R.drawable.wp_anime_forest,
            com.example.R.drawable.wp_aurora_nebula,
            com.example.R.drawable.wp_bronze_ribbon
        )

        fun rotateNextWallpaper(ctx: Context): Int {
            val sp = ctx.getSharedPreferences("xos_automation_wall", Context.MODE_PRIVATE)
            val nextIdx = (sp.getInt("wall_idx", 0) + 1) % BUNDLED_WALLS.size
            sp.edit().putInt("wall_idx", nextIdx).apply()
            val resId = BUNDLED_WALLS[nextIdx]
            WallpaperStore.saveResource(ctx, resId, WallpaperTarget.HOME)
            return resId
        }

        fun scheduleAutoRotate(ctx: Context, intervalHours: Int) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(ctx, XosWallpaperAutoRotateReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                ctx,
                4092,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
            if (intervalHours > 0) {
                val intervalMs = intervalHours.toLong() * 3600_000L
                am.setInexactRepeating(
                    AlarmManager.RTC,
                    System.currentTimeMillis() + intervalMs,
                    intervalMs,
                    pi
                )
            }
        }
    }
}

@Composable
fun AutomationStudioScreen(
    ui: Ui,
    xArenaEngine: XosXArenaEngine? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val store = remember { AutomationRuleStore(ctx.getSharedPreferences("xos_automation", Context.MODE_PRIVATE)) }
    var selectedTrigger by remember { mutableStateOf(AutomationTrigger.BATTERY_LOW) }
    var selectedAction by remember { mutableStateOf(AutomationAction.LITE_GLASS) }
    var lastRunSummary by remember { mutableStateOf<String?>(null) }
    var rotateHours by remember { mutableIntStateOf(ui.cfg.autoRotateWallHours.v) }

    val glass = LiquidGlassManager.activeConfig
    val isLight = isGlassSurfaceLight(ui.isLightWallpaper, glass)
    val ink = adaptiveGlassInk(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val subInk = adaptiveGlassSubInk(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val accent = adaptiveGlassAccent(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val rowBg = adaptiveGlassRowBg(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)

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
                            .testTag("automation_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ink, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("Automation & Routines", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Battery, time & wallpaper schedules", color = subInk, fontSize = 12.sp)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.5f), CircleShape)
                        .clickable {
                            val bm = ctx.getSystemService(BatteryManager::class.java)
                            val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 } ?: 50
                            val charging = bm?.isCharging == true
                            val fired = store.evaluateBatteryAndTime(ctx, pct, charging, Sys.wifi(ctx), ui.cfg, xArenaEngine)
                            lastRunSummary = if (fired.isEmpty()) "Evaluated: no matching triggers right now" else "Triggered: ${fired.joinToString(", ")}"
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("automation_evaluate_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(16.dp))
                    Text("Run Check", color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            lastRunSummary?.let { msg ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(msg, color = ink, fontSize = 12.5.sp)
                }
            }

            // Auto-Rotate Wallpaper Schedule Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .inAppLiquidGlass(RoundedCornerShape(22.dp), tone = InAppGlassTone.Neutral, darkSurface = !ui.isLightWallpaper)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Wallpaper, null, tint = accent, modifier = Modifier.size(18.dp))
                    Text("Wallpaper Auto-Rotation", color = ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Off" to 0, "1h" to 1, "6h" to 6, "24h" to 24).forEach { (lbl, hrs) ->
                        val sel = rotateHours == hrs
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) accent else rowBg)
                                .clickable {
                                    rotateHours = hrs
                                    ui.cfg.autoRotateWallHours.set(hrs)
                                    XosWallpaperAutoRotateReceiver.scheduleAutoRotate(ctx, hrs)
                                }
                                .padding(vertical = 8.dp)
                                .testTag("auto_rotate_${hrs}h"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (sel) Color.White else ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Rule Builder
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .inAppLiquidGlass(RoundedCornerShape(22.dp), tone = InAppGlassTone.Neutral, darkSurface = !ui.isLightWallpaper)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(18.dp))
                    Text("Create Trigger Rule", color = ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(rowBg)
                        .clickable {
                            val entries = AutomationTrigger.entries
                            selectedTrigger = entries[(entries.indexOf(selectedTrigger) + 1) % entries.size]
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("When", color = subInk, fontSize = 12.5.sp)
                    Text(selectedTrigger.label, color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(rowBg)
                        .clickable {
                            val entries = AutomationAction.entries
                            selectedAction = entries[(entries.indexOf(selectedAction) + 1) % entries.size]
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Then", color = subInk, fontSize = 12.5.sp)
                    Text(selectedAction.label, color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent)
                        .clickable {
                            store.addRule(
                                name = "${selectedTrigger.label} → ${selectedAction.label}",
                                trigger = selectedTrigger,
                                action = selectedAction
                            )
                        }
                        .testTag("automation_add_rule_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Add Automation Rule", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text("Active Rules (${store.rules.size})", color = subInk, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(store.rules, key = { it.id }) { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .inAppLiquidGlass(RoundedCornerShape(18.dp), tone = InAppGlassTone.Subtle, darkSurface = !ui.isLightWallpaper)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Bolt, null, tint = if (rule.enabled) accent else subInk, modifier = Modifier.size(15.dp))
                                Text(rule.name, color = ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            Text("${rule.trigger.label} • ${rule.action.label}", color = subInk, fontSize = 11.5.sp, maxLines = 1)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { store.toggleRule(rule.id) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent)
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { store.deleteRule(rule.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete rule", tint = subInk, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
