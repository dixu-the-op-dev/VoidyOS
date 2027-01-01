package com.xos20.launcher

import android.app.Activity
import android.app.ActivityManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.AudioManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONObject
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LocalIsLightWallpaper
import com.xos20.launcher.liquidglass.LocalTextColorMode
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import com.xos20.launcher.liquidglass.resolveAutoBlackWhiteInk
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * XOS 2.0 Comprehensive Widget System.
 * Fixes critical bug: Each widget has a unique type identifier, dedicated content provider,
 * and individual data bindings. Includes 200+ distinct widget templates and the special
 * Solid Square Clock with 60 second perimeter indicator lines.
 */

enum class WidgetCategory(val label: String, val icon: ImageVector) {
    CLOCK_TIME("Clock & Time", Icons.Rounded.AccessTime),
    CALENDAR_PRODUCTIVITY("Calendar & Tasks", Icons.Rounded.CalendarMonth),
    WEATHER("Weather", Icons.Rounded.Cloud),
    SYSTEM_DEVICE("System & Device", Icons.Rounded.Speed),
    MUSIC_MEDIA("Music & Media", Icons.Rounded.MusicNote),
    COMMUNICATION("Communication", Icons.Rounded.Call),
    NOTES_REMINDERS("Notes & Lists", Icons.Rounded.NoteAlt),
    PHOTO_GALLERY("Photo & Gallery", Icons.Rounded.Photo),
    GAMING("Gaming & XArena", Icons.Rounded.Gamepad),
    CUSTOM_SMART("Custom & Smart", Icons.Rounded.Widgets)
}

data class WidgetTemplate(
    val id: String,
    val name: String,
    val category: WidgetCategory,
    val defaultW: Int,
    val defaultH: Int,
    val description: String,
    val supportedSizes: List<Pair<Int, Int>> = listOf(2 to 2, 4 to 1, 4 to 2, 4 to 4)
)

enum class WidgetMaterial(val id: String, val label: String) {
    SOLID("solid", "Solid"),
    LIQUID_GLASS("liquid_glass", "Liquid Glass"),
    TRANSLUCENT("translucent", "Translucent"),
    AUTOMATIC("automatic", "Automatic");

    companion object {
        fun fromId(id: String?): WidgetMaterial? = entries.firstOrNull { it.id == id }
    }
}

data class WidgetInstanceConfig(
    val instanceId: String,
    val customTitle: String = "",
    val noteText: String = "",
    val timeZoneId: String = "",
    val use24Hour: Boolean = true,
    val accentHex: Long = 0L,
    val material: WidgetMaterial? = null,
    val showVoiceIcon: Boolean = true,
    val showLensIcon: Boolean = true,
    val clockFontIndex: Int = 14,
    val clockAppearance: Int = 7,
    val clockWeight: Int = 350,
    val clockVerticalStretch: Float = 1.38f,
    val clockOpacity: Float = 0.92f,
    val clockAlignment: Int = 1,
    val clockDateStyle: Int = 0,
    val clockShowDate: Boolean = true,
    val solidColorArgb: Long = 0L,
    val gradientEndArgb: Long = 0L,
    val useGradient: Boolean = true,
    val cornerRadiusDp: Float = -1f,
    val shadowDp: Float = -1f
)

data class WidgetAppearanceSpec(
    val material: WidgetMaterial = WidgetMaterial.SOLID,
    val solidColorArgb: Long = 0L,
    val gradientEndArgb: Long = 0L,
    val useGradient: Boolean = true,
    val cornerRadiusDp: Float = -1f,
    val shadowDp: Float = -1f
)

val LocalWidgetAppearance = androidx.compose.runtime.compositionLocalOf<WidgetAppearanceSpec?> { null }

object WidgetInstanceStore {
    var version by mutableIntStateOf(0)
        private set

    fun get(sp: SharedPreferences, instanceId: String): WidgetInstanceConfig {
        val raw = sp.getString("cfg_map", null) ?: return WidgetInstanceConfig(instanceId)
        return runCatching {
            val root = JSONObject(raw)
            val o = root.optJSONObject(instanceId) ?: return WidgetInstanceConfig(instanceId)
            val material = WidgetMaterial.fromId(o.optString("material", "").takeIf { it.isNotBlank() })
            WidgetInstanceConfig(
                instanceId = instanceId,
                customTitle = o.optString("customTitle", ""),
                noteText = o.optString("noteText", ""),
                timeZoneId = o.optString("timeZoneId", ""),
                use24Hour = o.optBoolean("use24Hour", true),
                accentHex = o.optLong("accentHex", 0L),
                material = material,
                showVoiceIcon = o.optBoolean("showVoiceIcon", true),
                showLensIcon = o.optBoolean("showLensIcon", true),
                clockFontIndex = o.optInt("clockFontIndex", 14).coerceIn(0, XosClockFonts.all.lastIndex),
                clockAppearance = o.optInt("clockAppearance", 1).coerceIn(0, XosClockOptions.appearanceNames.lastIndex),
                clockWeight = o.optInt("clockWeight", 350).coerceIn(100, 900),
                clockVerticalStretch = o.optDouble("clockVerticalStretch", 1.38).toFloat().coerceIn(0.85f, 2.05f),
                clockOpacity = o.optDouble("clockOpacity", 0.92).toFloat().coerceIn(0.25f, 1.0f),
                clockAlignment = o.optInt("clockAlignment", 1).coerceIn(0, 2),
                clockDateStyle = o.optInt("clockDateStyle", 0).coerceIn(0, 3),
                clockShowDate = o.optBoolean("clockShowDate", true),
                solidColorArgb = o.optLong("solidColorArgb", 0L),
                gradientEndArgb = o.optLong("gradientEndArgb", 0L),
                useGradient = o.optBoolean("useGradient", true),
                cornerRadiusDp = o.optDouble("cornerRadiusDp", -1.0).toFloat(),
                shadowDp = o.optDouble("shadowDp", -1.0).toFloat()
            )
        }.getOrDefault(WidgetInstanceConfig(instanceId))
    }

    fun get(ctx: Context, instanceId: String): WidgetInstanceConfig =
        get(ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE), instanceId)

    fun save(sp: SharedPreferences, config: WidgetInstanceConfig) {
        val root = runCatching { JSONObject(sp.getString("cfg_map", "{}") ?: "{}") }.getOrDefault(JSONObject())
        val obj = JSONObject()
            .put("customTitle", config.customTitle)
            .put("noteText", config.noteText)
            .put("timeZoneId", config.timeZoneId)
            .put("use24Hour", config.use24Hour)
            .put("accentHex", config.accentHex)
            .put("showVoiceIcon", config.showVoiceIcon)
            .put("showLensIcon", config.showLensIcon)
            .put("clockFontIndex", config.clockFontIndex.coerceIn(0, XosClockFonts.all.lastIndex))
            .put("clockAppearance", config.clockAppearance.coerceIn(0, XosClockOptions.appearanceNames.lastIndex))
            .put("clockWeight", config.clockWeight.coerceIn(100, 900))
            .put("clockVerticalStretch", config.clockVerticalStretch.toDouble().coerceIn(0.85, 2.05))
            .put("clockOpacity", config.clockOpacity.toDouble().coerceIn(0.25, 1.0))
            .put("clockAlignment", config.clockAlignment.coerceIn(0, 2))
            .put("clockDateStyle", config.clockDateStyle.coerceIn(0, 3))
            .put("clockShowDate", config.clockShowDate)
            .put("solidColorArgb", config.solidColorArgb)
            .put("gradientEndArgb", config.gradientEndArgb)
            .put("useGradient", config.useGradient)
            .put("cornerRadiusDp", config.cornerRadiusDp.toDouble())
            .put("shadowDp", config.shadowDp.toDouble())
        if (config.material != null) {
            obj.put("material", config.material.id)
        }
        root.put(config.instanceId, obj)
        sp.edit().putString("cfg_map", root.toString()).apply()
        version++
    }

    fun setMaterial(sp: SharedPreferences, instanceId: String, material: WidgetMaterial) {
        val current = get(sp, instanceId)
        save(sp, current.copy(material = material))
    }

    fun setMaterial(ctx: Context, instanceId: String, material: WidgetMaterial) =
        setMaterial(ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE), instanceId, material)

    fun getKindMaterial(sp: SharedPreferences, templateId: String): WidgetMaterial? {
        val raw = sp.getString("kind_material_map", null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            WidgetMaterial.fromId(root.optString(templateId, "").takeIf { it.isNotBlank() })
        }.getOrNull()
    }

    fun setKindMaterial(sp: SharedPreferences, templateId: String, material: WidgetMaterial?) {
        val root = runCatching { JSONObject(sp.getString("kind_material_map", "{}") ?: "{}") }.getOrDefault(JSONObject())
        if (material == null) {
            root.remove(templateId)
        } else {
            root.put(templateId, material.id)
        }
        sp.edit().putString("kind_material_map", root.toString()).apply()
        version++
    }

    fun setKindMaterial(ctx: Context, templateId: String, material: WidgetMaterial?) =
        setKindMaterial(ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE), templateId, material)

    fun getKindAppearance(sp: SharedPreferences, templateId: String): WidgetAppearanceSpec? {
        val raw = sp.getString("kind_appearance_map", null) ?: return null
        return runCatching {
            val o = JSONObject(raw).optJSONObject(templateId) ?: return null
            val mat = WidgetMaterial.fromId(o.optString("material", "").takeIf { it.isNotBlank() })
                ?: getKindMaterial(sp, templateId)
                ?: WidgetCatalog.defaultMaterialFor(templateId)
            WidgetAppearanceSpec(
                material = mat,
                solidColorArgb = o.optLong("solidColorArgb", 0L),
                gradientEndArgb = o.optLong("gradientEndArgb", 0L),
                useGradient = o.optBoolean("useGradient", true),
                cornerRadiusDp = o.optDouble("cornerRadiusDp", -1.0).toFloat(),
                shadowDp = o.optDouble("shadowDp", -1.0).toFloat()
            )
        }.getOrNull()
    }

    fun getKindAppearance(ctx: Context, templateId: String): WidgetAppearanceSpec? =
        getKindAppearance(ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE), templateId)

    fun setKindAppearance(sp: SharedPreferences, templateId: String, spec: WidgetAppearanceSpec?) {
        val root = runCatching { JSONObject(sp.getString("kind_appearance_map", "{}") ?: "{}") }.getOrDefault(JSONObject())
        if (spec == null) {
            root.remove(templateId)
            setKindMaterial(sp, templateId, null)
        } else {
            root.put(
                templateId,
                JSONObject()
                    .put("material", spec.material.id)
                    .put("solidColorArgb", spec.solidColorArgb)
                    .put("gradientEndArgb", spec.gradientEndArgb)
                    .put("useGradient", spec.useGradient)
                    .put("cornerRadiusDp", spec.cornerRadiusDp.toDouble())
                    .put("shadowDp", spec.shadowDp.toDouble())
            )
            setKindMaterial(sp, templateId, spec.material)
        }
        sp.edit().putString("kind_appearance_map", root.toString()).apply()
        version++
    }

    fun setKindAppearance(ctx: Context, templateId: String, spec: WidgetAppearanceSpec?) =
        setKindAppearance(ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE), templateId, spec)

    fun resolveMaterial(sp: SharedPreferences, instanceId: String, templateId: String): WidgetMaterial =
        get(sp, instanceId).material
            ?: getKindMaterial(sp, templateId)
            ?: WidgetCatalog.defaultMaterialFor(templateId)

    fun resolveMaterial(ctx: Context, instanceId: String, templateId: String): WidgetMaterial =
        resolveMaterial(ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE), instanceId, templateId)

    fun resolveAppearance(sp: SharedPreferences, instanceId: String, templateId: String): WidgetAppearanceSpec {
        val inst = get(sp, instanceId)
        val kind = getKindAppearance(sp, templateId)
        val mat = inst.material ?: kind?.material ?: WidgetCatalog.defaultMaterialFor(templateId)
        return WidgetAppearanceSpec(
            material = mat,
            solidColorArgb = if (inst.solidColorArgb != 0L) inst.solidColorArgb else (kind?.solidColorArgb ?: 0L),
            gradientEndArgb = if (inst.gradientEndArgb != 0L) inst.gradientEndArgb else (kind?.gradientEndArgb ?: 0L),
            useGradient = if (inst.solidColorArgb != 0L || inst.gradientEndArgb != 0L) inst.useGradient else (kind?.useGradient ?: true),
            cornerRadiusDp = if (inst.cornerRadiusDp >= 0f) inst.cornerRadiusDp else (kind?.cornerRadiusDp ?: -1f),
            shadowDp = if (inst.shadowDp >= 0f) inst.shadowDp else (kind?.shadowDp ?: -1f)
        )
    }

    fun resolveAppearance(ctx: Context, instanceId: String, templateId: String): WidgetAppearanceSpec =
        resolveAppearance(ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE), instanceId, templateId)

    fun remove(sp: SharedPreferences, instanceId: String) {
        val root = runCatching { JSONObject(sp.getString("cfg_map", "{}") ?: "{}") }.getOrDefault(JSONObject())
        root.remove(instanceId)
        sp.edit().putString("cfg_map", root.toString()).apply()
        version++
    }

    fun listSavedInstances(ctx: Context): List<WidgetInstanceConfig> {
        val sp = ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE)
        val raw = sp.getString("cfg_map", null) ?: return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            buildList {
                while (keys.hasNext()) {
                    val k = keys.next()
                    add(get(sp, k))
                }
            }
        }.getOrDefault(emptyList())
    }
}

object WidgetCatalog {

    val templates: List<WidgetTemplate> by lazy {
        val list = mutableListOf<WidgetTemplate>()

        // 1. CLOCK & TIME (22 widgets)
        val clocks = listOf(
            "Solid Square Perimeter Clock" to (2 to 2),
            "Digital Glass Clock" to (2 to 2),
            "Analog Minimal Clock" to (2 to 2),
            "Large Typography Clock" to (4 to 2),
            "World Clock London & Tokyo" to (4 to 2),
            "Dual Time Zone Clock" to (2 to 2),
            "Flip Clock Classic" to (2 to 2),
            "Gradient Neon Clock" to (2 to 2),
            "Transparent Glass Clock" to (2 to 2),
            "Date and Time Capsule" to (4 to 1),
            "Calendar Clock Combo" to (2 to 2),
            "Alarm Summary Widget" to (2 to 1),
            "Precision Stopwatch" to (2 to 2),
            "Countdown Timer" to (2 to 2),
            "Clock with Weather Info" to (4 to 2),
            "Depth Layer Clock" to (2 to 2),
            "Binary Matrix Clock" to (2 to 2),
            "Retro Nixie Tube Clock" to (4 to 1),
            "Solar Dial Daylight Clock" to (2 to 2),
            "Multi-City GMT Clock" to (4 to 2),
            "Zenith Minimalist Time" to (2 to 1),
            "Chrono Racing Tachymeter" to (2 to 2),
            "iOS 26 Oversized Clock" to (4 to 2)
        )
        clocks.forEachIndexed { i, (name, size) ->
            val supported = if (i == 22) listOf(2 to 2, 4 to 2, 4 to 3, 4 to 4) else listOf(2 to 2, 4 to 1, 4 to 2)
            val desc = if (i == 22) "Tall liquid-glass iOS 26 oversized numerals with vertical stretch" else "Real-time precision time telemetry"
            list.add(WidgetTemplate("clock_$i", name, WidgetCategory.CLOCK_TIME, size.first, size.second, desc, supported))
        }

        // 2. CALENDAR & PRODUCTIVITY (22 widgets)
        val calendars = listOf(
            "Monthly Calendar Grid" to (2 to 2),
            "Weekly Schedule Planner" to (4 to 2),
            "Daily Agenda Preview" to (2 to 2),
            "Upcoming Events Stream" to (4 to 1),
            "Today's Schedule Focus" to (2 to 2),
            "Next Meeting Countdown" to (2 to 1),
            "Task Checklist Board" to (2 to 2),
            "Priority Tasks Matrix" to (4 to 2),
            "Daily Habit Tracker" to (2 to 2),
            "Pomodoro Focus Session" to (2 to 2),
            "Study Session Timer" to (2 to 2),
            "Reminder Summary Capsule" to (4 to 1),
            "Birthday Countdown" to (2 to 1),
            "Anniversary Tracker" to (2 to 1),
            "Goal Progress Bar" to (4 to 1),
            "Project Deadline Ring" to (2 to 2),
            "Sprint Milestone Card" to (4 to 2),
            "Routine Sequence Checklist" to (2 to 2),
            "Time Blocking Slot" to (4 to 1),
            "Work Shift Scheduler" to (2 to 2),
            "Weekly Goal Check-In" to (4 to 2),
            "Productivity Score Gauge" to (2 to 2)
        )
        calendars.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("cal_$i", name, WidgetCategory.CALENDAR_PRODUCTIVITY, size.first, size.second, "Productivity and schedule sync"))
        }

        // 3. WEATHER (18 widgets)
        val weatherList = listOf(
            "Dynamic Weather Card" to (2 to 2),
            "Hourly Forecast Strip" to (4 to 1),
            "Weekly 7-Day Forecast" to (4 to 2),
            "Temperature & Condition" to (2 to 1),
            "Feels Like & Humidity" to (2 to 1),
            "Rain Probability Gauge" to (2 to 2),
            "Wind Speed & Direction" to (2 to 1),
            "UV Index & Sun Protection" to (2 to 1),
            "Sunrise & Sunset Solar Curve" to (4 to 1),
            "Air Quality Index (AQI)" to (2 to 2),
            "Severe Weather Alerts" to (4 to 1),
            "Moon Phase & Lunar Cycle" to (2 to 2),
            "Weather Clock Super Combo" to (4 to 2),
            "Barometric Atmospheric Pressure" to (2 to 1),
            "Dew Point & Visibility" to (2 to 1),
            "Live Cloud Satellite Doppler" to (4 to 2),
            "Pollen & Allergy Forecast" to (2 to 1),
            "Global Weather Multi-City" to (4 to 2)
        )
        weatherList.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("weather_$i", name, WidgetCategory.WEATHER, size.first, size.second, "Live meteorological metrics"))
        }

        // 4. SYSTEM & DEVICE (22 widgets)
        val systemList = listOf(
            "Super Charge Battery Ring" to (2 to 2),
            "Battery Percentage Bar" to (4 to 1),
            "Battery Health & Cycles" to (2 to 1),
            "Internal Storage Free Space" to (2 to 2),
            "RAM Usage & Cleaner" to (2 to 2),
            "CPU Real-Time Load" to (2 to 2),
            "Device Specs & SoC Telemetry" to (4 to 2),
            "Wi-Fi Network Speed" to (2 to 1),
            "Cellular Signal & 5G Band" to (2 to 1),
            "Data Usage Limit Monitor" to (4 to 1),
            "Bluetooth Connected Devices" to (2 to 2),
            "Screen On Time Dashboard" to (2 to 2),
            "Display Refresh Rate (Hz)" to (2 to 1),
            "Thermal Sensor Monitor" to (2 to 1),
            "Brightness Slider Capsule" to (4 to 1),
            "Volume Control Capsule" to (4 to 1),
            "Flashlight Quick Toggle" to (2 to 1),
            "Performance Turbo Summary" to (4 to 2),
            "Storage Breakdown Categories" to (4 to 2),
            "Active Background Processes" to (2 to 2),
            "Network Ping Latency Tester" to (2 to 1),
            "Power Saving Mode Switch" to (2 to 1)
        )
        systemList.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("sys_$i", name, WidgetCategory.SYSTEM_DEVICE, size.first, size.second, "Device hardware and telemetry indicators"))
        }
        list.add(
            WidgetTemplate(
                id = "sys_22",
                name = "One-Tap Lock Screen",
                category = WidgetCategory.SYSTEM_DEVICE,
                defaultW = 1,
                defaultH = 1,
                description = "Lock device immediately via Voidy OS Security",
                supportedSizes = listOf(1 to 1, 2 to 1)
            )
        )
        list.add(
            WidgetTemplate(
                id = "voidy_pulse",
                name = "Voidy Pulse",
                category = WidgetCategory.SYSTEM_DEVICE,
                defaultW = 4,
                defaultH = 1,
                description = "Glanceable Voidy Core RAM, battery, focus & Jarvis status pill",
                supportedSizes = listOf(4 to 1, 2 to 1, 4 to 2)
            )
        )

        // 5. MUSIC & MEDIA (18 widgets)
        val musicList = listOf(
            "Hi-Fi Now Playing Card" to (4 to 2),
            "Compact Music Controls" to (4 to 1),
            "Vinyl Rotating Album Art" to (2 to 2),
            "Playback Track Progress" to (4 to 1),
            "Recently Played Tracks" to (4 to 2),
            "Favorite Playlist Launcher" to (2 to 2),
            "Audio Output Device Switcher" to (2 to 1),
            "Media Volume Level" to (2 to 1),
            "Podcast Episode Player" to (4 to 2),
            "Audio Equalizer Presets" to (2 to 2),
            "Music Waveform Visualizer" to (4 to 1),
            "Shazam Song Identifier" to (2 to 1),
            "Bass Booster Quick Toggle" to (2 to 1),
            "Queue Next Song Preview" to (4 to 1),
            "Dolby Atmos Surround Switch" to (2 to 1),
            "Audiobook Chapter Progress" to (2 to 2),
            "Radio FM Tuner Shortcut" to (2 to 1),
            "Hi-Res Audio DAC Monitor" to (2 to 1)
        )
        musicList.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("music_$i", name, WidgetCategory.MUSIC_MEDIA, size.first, size.second, "Audio and media controls"))
        }

        // 6. COMMUNICATION (18 widgets)
        val commList = listOf(
            "Favorite Contacts Avatars" to (4 to 1),
            "One-Touch Speed Dial" to (2 to 2),
            "Recent Call Logs" to (4 to 2),
            "Missed Call Notification" to (2 to 1),
            "Instant Message Sender" to (4 to 1),
            "Direct Dialer Keypad" to (2 to 2),
            "Emergency SOS Contact" to (2 to 1),
            "Communication Central Hub" to (4 to 2),
            "Unread Message Counter" to (2 to 1),
            "WhatsApp Quick Chat" to (2 to 1),
            "Telegram Pinned Group" to (2 to 2),
            "Email Inbox Highlights" to (4 to 2),
            "Voice Message Quick Recorder" to (2 to 1),
            "Contact Calling Card" to (2 to 2),
            "Dual-SIM Balance Checker" to (2 to 1),
            "Caller ID Verification Shield" to (2 to 1),
            "Conference Call Joiner" to (4 to 1),
            "SMS Conversation Bubble" to (4 to 2)
        )
        commList.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("comm_$i", name, WidgetCategory.COMMUNICATION, size.first, size.second, "Calling and messaging shortcuts"))
        }

        // 7. NOTES & REMINDERS (18 widgets)
        val notesList = listOf(
            "Liquid Glass Sticky Note" to (2 to 2),
            "Quick Notes List" to (4 to 2),
            "Daily Grocery Shopping List" to (2 to 2),
            "Quick Capture Scratchpad" to (4 to 1),
            "Pinned Critical Note" to (2 to 2),
            "Voice Note Dictation" to (2 to 1),
            "Daily Goal Checklist" to (2 to 2),
            "Meeting Minutes Summary" to (4 to 2),
            "Code Snippet Viewer" to (4 to 2),
            "Ideas & Inspiration Board" to (4 to 2),
            "Expense & Budget Tally" to (2 to 2),
            "Password Hint Safe" to (2 to 1),
            "Book Reading Progress" to (2 to 2),
            "Travel Itinerary Highlights" to (4 to 2),
            "Workout Reps Counter" to (2 to 1),
            "Gratitude Daily Journal" to (4 to 1),
            "Recipe Ingredients List" to (2 to 2),
            "Mind Map Idea Seed" to (2 to 2)
        )
        notesList.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("note_$i", name, WidgetCategory.NOTES_REMINDERS, size.first, size.second, "Personal notes and checklists"))
        }

        // 8. PHOTO & GALLERY (20 widgets)
        val photoList = listOf(
            "Liquid Glass Photo Frame" to (2 to 2),
            "Rotating Memory Gallery" to (4 to 2),
            "Favorite Memories Album" to (2 to 2),
            "Recent Camera Shots" to (4 to 2),
            "On This Day Flashback" to (2 to 2),
            "Camera Quick Shutter" to (2 to 1),
            "Screenshot Library Feed" to (4 to 2),
            "Portrait Bokeh Frame" to (2 to 2),
            "Wallpaper Snippet Widget" to (2 to 2),
            "Collage of Two Shots" to (4 to 1),
            "Photo Countdown Anniversary" to (2 to 2),
            "Live GIF Animator Frame" to (2 to 2),
            "Nature Scenic Slide" to (4 to 2),
            "Pet Moments Album" to (2 to 2),
            "Minimal Polaroid Frame" to (2 to 2),
            "Cinema Wide Carousel" to (4 to 2),
            "Sunset Colors Showcase" to (2 to 2),
            "Anime Collector Shelf" to (4 to 2),
            "Travel Postcard Stamp" to (2 to 1),
            "AI Auto-Curated Cover" to (2 to 2)
        )
        photoList.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("photo_$i", name, WidgetCategory.PHOTO_GALLERY, size.first, size.second, "Gallery photos and visual frames"))
        }

        // 9. GAMING (18 widgets)
        val gamingList = listOf(
            "XArena Esports Launcher" to (4 to 1),
            "XBoost AI Live Cockpit" to (2 to 2),
            "Live Game FPS Meter" to (2 to 1),
            "Gaming Session Timer" to (2 to 1),
            "Gamer Profile & Badges" to (2 to 2),
            "Battery Drain in Games" to (2 to 1),
            "Game Performance Summary" to (4 to 2),
            "Installed Games Shelf" to (4 to 2),
            "Recent Game Quick Resume" to (2 to 2),
            "Gaming DND Immunity Toggle" to (2 to 1),
            "Dual Wi-Fi Ping Lane" to (2 to 1),
            "GPU Overclock Beast Switch" to (2 to 1),
            "Touch Response Tuner" to (2 to 1),
            "Screen Recording in 1080p" to (2 to 1),
            "Discord Voice Lobby" to (4 to 1),
            "Tournament Match Schedule" to (4 to 2),
            "Esports Team Roster" to (4 to 2),
            "Bypass Charging Quick Toggle" to (2 to 1)
        )
        gamingList.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("game_$i", name, WidgetCategory.GAMING, size.first, size.second, "Esports telemetry and gaming shortcuts"))
        }

        // 10. CUSTOMIZATION & SMART WIDGETS (25 widgets)
        val customList = listOf(
            "Glass Search Capsule" to (4 to 1),
            "AI App Suggestions" to (4 to 1),
            "Smart Information Card" to (4 to 2),
            "Quote of the Day Inspiration" to (4 to 1),
            "Wallpaper Color Palette" to (4 to 1),
            "Daily Motivation Card" to (2 to 2),
            "Smart Stack Multi-Widget" to (2 to 2),
            "System Shortcuts Matrix" to (4 to 2),
            "Liquid Glass Weather Card" to (2 to 2),
            "Liquid Glass Battery Ring" to (2 to 2),
            "Liquid Glass Calendar Pill" to (4 to 1),
            "Digital Dashboard Telemetry" to (4 to 2),
            "Custom Text Billboard" to (4 to 1),
            "Step Tracker Fitness Ring" to (2 to 2),
            "Water Intake Reminder" to (2 to 1),
            "Sleep Cycle Sleep Score" to (2 to 2),
            "Crypto Bitcoin Tracker" to (2 to 1),
            "Currency Exchange Converter" to (2 to 1),
            "Stock Market Index" to (4 to 1),
            "QR Code Scanner Launcher" to (2 to 1),
            "Compass Heading & Altitude" to (2 to 2),
            "Barometer & Weather Trends" to (2 to 1),
            "Audio Noise Decibel Meter" to (2 to 1),
            "Speedometer GPS Kmh" to (2 to 2),
            "World Daylight Solar Map" to (4 to 2)
        )
        customList.forEachIndexed { i, (name, size) ->
            list.add(WidgetTemplate("custom_$i", name, WidgetCategory.CUSTOM_SMART, size.first, size.second, "Customizable and smart home screen utilities"))
        }

        list
    }

    /**
     * All newly added widgets default to SOLID unless overridden per-kind or per-instance.
     */
    fun defaultMaterialFor(type: String): WidgetMaterial = WidgetMaterial.SOLID

    val byId: Map<String, WidgetTemplate> by lazy { templates.associateBy { it.id } }

    fun find(id: String): WidgetTemplate? {
        return byId[id]
    }
}

@Composable
fun rememberWidgetMaterial(
    ctx: Context?,
    instanceId: String,
    templateId: String
): WidgetMaterial {
    val storeVer = WidgetInstanceStore.version
    return remember(ctx, instanceId, templateId, storeVer) {
        if (ctx != null && instanceId.isNotBlank()) {
            WidgetInstanceStore.resolveMaterial(ctx, instanceId, templateId)
        } else {
            WidgetCatalog.defaultMaterialFor(templateId)
        }
    }
}

@Composable
fun rememberWidgetConfig(
    ctx: Context?,
    instanceId: String
): WidgetInstanceConfig {
    val storeVer = WidgetInstanceStore.version
    return remember(ctx, instanceId, storeVer) {
        if (ctx != null && instanceId.isNotBlank()) {
            val sp = ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE)
            WidgetInstanceStore.get(sp, instanceId)
        } else {
            WidgetInstanceConfig(instanceId = instanceId)
        }
    }
}

/**
 * Per-widget material surface:
 * - SOLID: Default opaque widget surface, unaffected by Liquid Glass Studio changes.
 * - LIQUID_GLASS: Consumes active LiquidGlassManager configuration reactively.
 */
@Composable
fun Modifier.widgetMaterialSurface(
    material: WidgetMaterial,
    cornerRadius: Dp = 24.dp,
    rimAccent: Color = Color.White.copy(alpha = 0.24f),
    solidTop: Color = Color(0xFF1A2233),
    solidBottom: Color = Color(0xFF101622),
    shapeOverride: androidx.compose.foundation.shape.CornerBasedShape? = null
): Modifier {
    val customSpec = LocalWidgetAppearance.current
    val palette = VoidLauncherThemeStore.activePalette
    val globalSurface = VoidLauncherThemeStore.surfaceMode
    val resolvedRadius = if (customSpec != null && customSpec.cornerRadiusDp >= 0f) customSpec.cornerRadiusDp.dp else cornerRadius
    val resolvedShadow = if (customSpec != null && customSpec.shadowDp >= 0f) customSpec.shadowDp.dp else 8.dp
    val shape = shapeOverride ?: RoundedCornerShape(resolvedRadius)
    val effectiveMaterial = customSpec?.material ?: material
    val resolvedRim = if (rimAccent == Color.White.copy(alpha = 0.24f)) palette.rim.copy(alpha = 0.36f) else rimAccent

    // Honor Minimal floating surface mode globally when user picked Minimal in Void Setup Studio
    if (customSpec?.material == null && globalSurface == VoidWidgetSurfaceMode.MINIMAL) {
        return this
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(
                width = 0.85.dp,
                color = palette.rim.copy(alpha = 0.22f),
                shape = shape
            )
    }

    return when (effectiveMaterial) {
        WidgetMaterial.LIQUID_GLASS -> {
            val baseGlass = com.xos20.launcher.liquidglass.GlassTheme.config(com.xos20.launcher.liquidglass.GlassSlot.Widget)
            val adjustedGlass = if (customSpec != null && (customSpec.cornerRadiusDp >= 0f || customSpec.shadowDp >= 0f)) {
                baseGlass.copy(
                    cornerRadiusDp = if (customSpec.cornerRadiusDp >= 0f) customSpec.cornerRadiusDp else baseGlass.cornerRadiusDp,
                    shadowDp = if (customSpec.shadowDp >= 0f) customSpec.shadowDp else baseGlass.shadowDp
                )
            } else baseGlass
            this.liquidGlass(adjustedGlass, shape)
        }
        WidgetMaterial.TRANSLUCENT -> {
            val isLightBg = LocalIsLightWallpaper.current
            val base = com.xos20.launcher.liquidglass.Glass.XosFrosted
            val translucentCfg = base.copy(
                blurDp = 8f,
                chroma = 0.04f,
                fluid = 0.01f,
                tint = Color.White.copy(alpha = if (isLightBg) 0.24f else 0.14f),
                rimAlpha = 0.42f,
                specAlpha = 0.18f,
                cornerRadiusDp = if (customSpec != null && customSpec.cornerRadiusDp >= 0f) customSpec.cornerRadiusDp else base.cornerRadiusDp,
                shadowDp = if (customSpec != null && customSpec.shadowDp >= 0f) customSpec.shadowDp else 6f
            )
            this.liquidGlass(translucentCfg, shape)
        }
        WidgetMaterial.AUTOMATIC -> {
            val isLightBg = LocalIsLightWallpaper.current
            val baseGlass = com.xos20.launcher.liquidglass.GlassTheme.config(com.xos20.launcher.liquidglass.GlassSlot.Widget)
            val autoCfg = baseGlass.copy(
                cornerRadiusDp = if (customSpec != null && customSpec.cornerRadiusDp >= 0f) customSpec.cornerRadiusDp else baseGlass.cornerRadiusDp,
                shadowDp = if (customSpec != null && customSpec.shadowDp >= 0f) customSpec.shadowDp else baseGlass.shadowDp
            )
            this.liquidGlass(autoCfg, shape)
        }
        WidgetMaterial.SOLID -> {
            val defaultTop = if (solidTop == Color(0xFF1A2233)) palette.solidTop else solidTop
            val defaultBot = if (solidBottom == Color(0xFF101622)) palette.solidBottom else solidBottom
            val topCol = if (customSpec != null && customSpec.solidColorArgb != 0L) {
                Color(customSpec.solidColorArgb.toInt())
            } else defaultTop
            val botCol = when {
                customSpec != null && !customSpec.useGradient -> topCol
                customSpec != null && customSpec.gradientEndArgb != 0L -> Color(customSpec.gradientEndArgb.toInt())
                customSpec != null && customSpec.solidColorArgb != 0L -> topCol.copy(
                    red = (topCol.red * 0.72f).coerceIn(0f, 1f),
                    green = (topCol.green * 0.72f).coerceIn(0f, 1f),
                    blue = (topCol.blue * 0.78f).coerceIn(0f, 1f)
                )
                else -> defaultBot
            }
            this
                .shadow(
                    elevation = resolvedShadow,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.24f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topCol, botCol)))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        0f to resolvedRim.copy(alpha = 0.56f),
                        0.5f to Color.White.copy(alpha = 0.14f),
                        1f to Color.White.copy(alpha = 0.22f)
                    ),
                    shape = shape
                )
        }
    }
}

/**
 * Reactive Liquid Glass surface modifier for non-widget glass overlays and panels.
 */
@Composable
fun Modifier.liquidGlassCard(
    cornerRadius: Dp = 24.dp,
    rimAccent: Color = Color.White.copy(alpha = 0.78f),
    frosted: Boolean = false
): Modifier = this.liquidGlass(
    com.xos20.launcher.liquidglass.GlassTheme.config(com.xos20.launcher.liquidglass.GlassSlot.Card),
    RoundedCornerShape(cornerRadius)
)

@Composable
fun rememberWidgetInk(material: WidgetMaterial): Color {
    val effective = LocalWidgetAppearance.current?.material ?: material
    return when (effective) {
        WidgetMaterial.LIQUID_GLASS -> resolveAutoBlackWhiteInk(
            isLightBg = isGlassSurfaceLight(
                LocalIsLightWallpaper.current,
                com.xos20.launcher.liquidglass.GlassTheme.config(com.xos20.launcher.liquidglass.GlassSlot.Widget)
            ),
            mode = LocalTextColorMode.current
        )
        WidgetMaterial.TRANSLUCENT -> resolveAutoBlackWhiteInk(
            isLightBg = LocalIsLightWallpaper.current,
            mode = LocalTextColorMode.current
        )
        WidgetMaterial.AUTOMATIC -> {
            val baseGlass = com.xos20.launcher.liquidglass.GlassTheme.config(com.xos20.launcher.liquidglass.GlassSlot.Widget)
            resolveAutoBlackWhiteInk(
                isLightBg = isGlassSurfaceLight(LocalIsLightWallpaper.current, baseGlass),
                mode = LocalTextColorMode.current
            )
        }
        WidgetMaterial.SOLID -> Color.White
    }
}

/**
 * Solid Square Clock Widget with 60 Perimeter Edge Indicator Lines.
 * Defaults to Solid material; can individually switch to Liquid Glass.
 */
@Composable
fun SolidSquarePerimeterClock(
    modifier: Modifier = Modifier,
    material: WidgetMaterial = WidgetMaterial.SOLID
) {
    var currentTime by remember { mutableStateOf(Calendar.getInstance()) }
    val ink = rememberWidgetInk(material)
    val isDarkInk = ink != Color.White
    val palette = VoidLauncherThemeStore.activePalette
    val activeSecColor = if (isDarkInk) palette.accentOnLight else palette.accent

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = Calendar.getInstance()
            val millisToNextSecond = 1000 - (currentTime.get(Calendar.MILLISECOND))
            delay(millisToNextSecond.toLong().coerceAtLeast(50L))
        }
    }

    val hours = currentTime.get(Calendar.HOUR_OF_DAY)
    val minutes = currentTime.get(Calendar.MINUTE)
    val seconds = currentTime.get(Calendar.SECOND)

    Box(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 26.dp, rimAccent = activeSecColor)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        // Canvas drawing the 60 perimeter edge indicator lines
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            val lineLength = 7.dp.toPx()
            val strokeWidth = 1.6.dp.toPx()

            // 60 seconds distributed around the 4 edges: 15 per edge
            // Top: 0..14, Right: 15..29, Bottom: 30..44, Left: 45..59
            for (i in 0 until 60) {
                val isActive = i == seconds
                val lineColor = if (isActive) activeSecColor else ink.copy(alpha = if (isDarkInk) 0.25f else 0.22f)
                val activeStroke = if (isActive) strokeWidth * 1.8f else strokeWidth

                var start = Offset.Zero
                var end = Offset.Zero

                when (i) {
                    in 0..14 -> { // Top edge (left to right)
                        val frac = i / 14f
                        val x = w * frac
                        start = Offset(x, 0f)
                        end = Offset(x, lineLength)
                    }
                    in 15..29 -> { // Right edge (top to bottom)
                        val frac = (i - 15) / 14f
                        val y = h * frac
                        start = Offset(w, y)
                        end = Offset(w - lineLength, y)
                    }
                    in 30..44 -> { // Bottom edge (right to left)
                        val frac = (i - 30) / 14f
                        val x = w * (1f - frac)
                        start = Offset(x, h)
                        end = Offset(x, h - lineLength)
                    }
                    else -> { // Left edge (bottom to top)
                        val frac = (i - 45) / 14f
                        val y = h * (1f - frac)
                        start = Offset(0f, y)
                        end = Offset(lineLength, y)
                    }
                }

                drawLine(
                    color = lineColor,
                    start = start,
                    end = end,
                    strokeWidth = activeStroke,
                    cap = StrokeCap.Round
                )
            }
        }

        // Center Digital Clock Content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = String.format("%02d:%02d", hours, minutes),
                color = ink,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = String.format("%02d", seconds),
                    color = activeSecColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = " SEC",
                    color = ink.copy(0.65f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Universal Dynamic Widget Renderer.
 * Maps EVERY widget template ID to a distinct, template-specific interactive implementation
 * via WidgetCatalog.byId and XosWidgetRenderers.kt!
 */
@Composable
fun UniversalWidgetRenderer(
    type: String,
    modifier: Modifier = Modifier,
    ui: Ui,
    instanceId: String = type
) {
    val ctx = ui.act
    val template = remember(type) { WidgetCatalog.byId[type] }
    val idx = remember(type) { type.substringAfter("_").toIntOrNull() ?: 0 }
    val storeVer = WidgetInstanceStore.version
    val appearance = remember(ctx, instanceId, type, storeVer) {
        WidgetInstanceStore.resolveAppearance(ctx, instanceId, type)
    }
    val material = appearance.material
    val ink = rememberWidgetInk(material)

    CompositionLocalProvider(
        LocalContentColor provides ink,
        LocalWidgetAppearance provides appearance
    ) {
        when {
            WidgetyAiStore.isWidgetyType(type) -> {
                val aiVer = WidgetyAiStore.version
                val aiSpec = remember(ctx, type, aiVer) {
                    WidgetyAiStore.get(ctx, WidgetyAiStore.parseId(type)) ?: WidgetyAiSpec()
                }
                WidgetyAiLiveCard(spec = aiSpec, modifier = modifier.fillMaxSize(), material = material)
            }
            type == "voidy_pulse" ->
                VoidyPulsePillWidget(ui = ui, modifier = modifier, material = material)
            XosAppWidgetHost.isHostedType(type) -> {
                val appWidgetId = XosAppWidgetHost.parseWidgetId(type)
                if (appWidgetId != null) {
                    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
                        HostedAndroidAppWidgetView(
                            appWidgetId = appWidgetId,
                            widthDp = maxWidth,
                            heightDp = maxHeight,
                            material = material
                        )
                    }
                }
            }
            type == "custom_6" || type == "smart_stack" ->
                SmartStackWidget(ui = ui, instanceId = instanceId, material = material, modifier = modifier)
            type == "light" ->
                LightWidget(instanceId = instanceId, templateId = type, lightWallpaper = ui.wallZones.gridLight)
            type == "ai" || type == "custom_1" ->
                AiSuggestionsWidget(ui, instanceId = instanceId, templateId = type)
            type == "weather" || type == "weather_0" ->
                RealWeatherWidget(ui = ui, instanceId = instanceId, material = material, modifier = modifier)
            type == "calendar" || type == "cal_0" ->
                RealCalendarWidget(ui = ui, material = material, modifier = modifier)
            type == "battery" || type == "sys_0" ->
                RealBatteriesWidget(ui = ui, material = material, modifier = modifier)
            type == "photo" || type == "photo_0" ->
                RealPhotosWidget(ui = ui, material = material, modifier = modifier, instanceId = instanceId)
            type == "note_1" ->
                RealRemindersWidget(ui = ui, material = material, modifier = modifier)
            type == "custom_24" ->
                RealMapsWidget(ui = ui, material = material, modifier = modifier)
            type == "custom_18" ->
                RealStocksWidget(ui = ui, material = material, modifier = modifier)
            type == "custom_13" ->
                RealFitnessWidget(ui = ui, material = material, modifier = modifier)
            type == "sys_11" ->
                RealScreenTimeWidget(ui = ui, material = material, modifier = modifier)
            type == "custom_7" ->
                RealShortcutsWidget(ui = ui, material = material, modifier = modifier)
            type == "custom_2" ->
                RealNewsWidget(ui = ui, material = material, modifier = modifier)
            type == "comm_0" ->
                RealContactsWidget(ui = ui, material = material, modifier = modifier)
            type == "custom_20" ->
                RealCompassWidget(ui = ui, material = material, modifier = modifier)
            type in setOf("sys_15", "sys_18", "custom_11", "music_4", "comm_3", "custom_15", "custom_14", "custom_5", "custom_3") ->
                RealTipsAndMiscWidget(kindId = type, ui = ui, material = material, modifier = modifier)
            type == "clock_0" || type == "solid_clock" ->
                SolidSquarePerimeterClock(modifier, material)
            type == "clock" || type.startsWith("clock_") ->
                RenderClockVariant(idx, template, modifier, ctx, instanceId, material)
            type.startsWith("cal_") ->
                RenderCalendarVariant(idx, template, modifier, material)
            type.startsWith("weather_") ->
                RenderWeatherVariant(idx, template, modifier, material)
            type.startsWith("sys_") ->
                RenderSystemVariant(ctx, idx, template, modifier, ui, instanceId, material)
            type == "music" || type.startsWith("music_") ->
                RenderMusicVariant(idx, template, modifier, ui, material)
            type == "comm" || type.startsWith("comm_") ->
                RenderCommunicationVariant(idx, template, modifier, ui, material)
            type == "notes" || type.startsWith("note_") ->
                RenderNoteVariant(idx, template, modifier, ui, instanceId, material)
            type.startsWith("photo_") ->
                RenderPhotoVariant(idx, template, modifier, ui, material, instanceId = instanceId)
            type == "game" || type.startsWith("game_") ->
                RenderGamingVariant(idx, template, modifier, ui, material)
            else ->
                RenderSmartVariant(idx, template, modifier, ui, instanceId, material)
        }
    }
}

/**
 * Bottom Liquid Glass Widget Gallery Sheet.
 * Supports 2x2, 4x2, and 4x4 size filters, the 28 Core Real-Data Widgets showcase,
 * live miniature previews, and the full 200+ template catalog.
 */
@Composable
fun FullWidgetCatalogDialog(
    onAddWidget: (type: String, w: Int, h: Int) -> Unit,
    onDismiss: () -> Unit,
    ui: Ui? = null
) {
    val ctx = LocalContext.current
    var selectedCat by remember { mutableStateOf<WidgetCategory?>(null) } // null = Featured Real-Data Core Widgets
    var showAndroidWidgets by remember { mutableStateOf(false) }
    var showWidgetyAi by remember { mutableStateOf(false) }
    var sizeFilter by remember { mutableStateOf<Pair<Int, Int>?>(null) } // null = All, or (2,2), (4,2), (4,4)
    var searchQuery by remember { mutableStateOf("") }
    var pendingSystemWidgetId by remember { mutableStateOf(-1) }
    var pendingSystemSpan by remember { mutableStateOf(2 to 2) }
    val allTemplates = remember { WidgetCatalog.templates }
    val coreSpecs = remember { XosCore28Catalog.entries }
    val androidProviders = remember(ctx) { XosAppWidgetHost.loadInstalledProviders(ctx) }
    val pm = remember(ctx) { ctx.packageManager }

    val configureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = pendingSystemWidgetId
        val span = pendingSystemSpan
        pendingSystemWidgetId = -1
        if (id > 0) {
            if (result.resultCode == Activity.RESULT_OK) {
                onAddWidget(XosAppWidgetHost.formatType(id), span.first, span.second)
                onDismiss()
            } else {
                XosAppWidgetHost.deleteWidgetId(ctx, id)
            }
        }
    }

    val bindLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingSystemWidgetId)
            ?.takeIf { it > 0 } ?: pendingSystemWidgetId
        val span = pendingSystemSpan
        if (result.resultCode == Activity.RESULT_OK && id > 0) {
            val info = runCatching { AppWidgetManager.getInstance(ctx)?.getAppWidgetInfo(id) }.getOrNull()
            val cfgIntent = XosAppWidgetHost.buildConfigureIntent(info, id)
            if (cfgIntent != null) {
                pendingSystemWidgetId = id
                runCatching { configureLauncher.launch(cfgIntent) }.onFailure {
                    pendingSystemWidgetId = -1
                    onAddWidget(XosAppWidgetHost.formatType(id), span.first, span.second)
                    onDismiss()
                }
            } else {
                pendingSystemWidgetId = -1
                onAddWidget(XosAppWidgetHost.formatType(id), span.first, span.second)
                onDismiss()
            }
        } else {
            if (id > 0) XosAppWidgetHost.deleteWidgetId(ctx, id)
            pendingSystemWidgetId = -1
        }
    }

    val startAndroidWidgetBind: (AppWidgetProviderInfo) -> Unit = { info ->
        val span = sizeFilter ?: XosAppWidgetHost.recommendedCellSpan(ctx, info)
        when (val outcome = XosAppWidgetHost.tryAllocateAndBind(ctx, info.provider)) {
            is AppWidgetBindOutcome.Bound -> {
                val cfgIntent = XosAppWidgetHost.buildConfigureIntent(outcome.info ?: info, outcome.appWidgetId)
                if (cfgIntent != null) {
                    pendingSystemWidgetId = outcome.appWidgetId
                    pendingSystemSpan = span
                    runCatching { configureLauncher.launch(cfgIntent) }.onFailure {
                        pendingSystemWidgetId = -1
                        onAddWidget(XosAppWidgetHost.formatType(outcome.appWidgetId), span.first, span.second)
                        onDismiss()
                    }
                } else {
                    onAddWidget(XosAppWidgetHost.formatType(outcome.appWidgetId), span.first, span.second)
                    onDismiss()
                }
            }
            is AppWidgetBindOutcome.NeedsPermission -> {
                pendingSystemWidgetId = outcome.appWidgetId
                pendingSystemSpan = span
                runCatching { bindLauncher.launch(outcome.bindIntent) }.onFailure {
                    XosAppWidgetHost.deleteWidgetId(ctx, outcome.appWidgetId)
                    pendingSystemWidgetId = -1
                    Toast.makeText(ctx, "System widget binding unavailable on this device", Toast.LENGTH_SHORT).show()
                }
            }
            AppWidgetBindOutcome.Unavailable -> {
                Toast.makeText(ctx, "Could not bind widget", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val sizeOptions = remember {
        listOf<Pair<String, Pair<Int, Int>?>>(
            "All Sizes" to null,
            "2x2 Small" to (2 to 2),
            "4x2 Medium" to (4 to 2),
            "4x4 Large" to (4 to 4)
        )
    }

    val filteredCore = remember(searchQuery, sizeFilter) {
        coreSpecs.filter { spec ->
            val matchQuery = searchQuery.isBlank() ||
                spec.title.contains(searchQuery, true) ||
                spec.subtitle.contains(searchQuery, true)
            val matchSize = sizeFilter == null || sizeFilter in spec.supportedSizes
            matchQuery && matchSize
        }
    }

    val filteredCatalog = remember(selectedCat, searchQuery, sizeFilter) {
        allTemplates.filter { tmpl ->
            val matchCat = if (searchQuery.isNotBlank()) true else (selectedCat != null && tmpl.category == selectedCat)
            val matchQuery = searchQuery.isBlank() ||
                tmpl.name.contains(searchQuery, true) ||
                tmpl.description.contains(searchQuery, true)
            val matchSize = sizeFilter == null || sizeFilter in tmpl.supportedSizes
            matchCat && matchQuery && matchSize
        }
    }

    val filteredAndroid = remember(androidProviders, searchQuery) {
        androidProviders.filter { info ->
            val label = runCatching { info.loadLabel(pm) }.getOrNull().orEmpty()
            searchQuery.isBlank() ||
                label.contains(searchQuery, true) ||
                info.provider.packageName.contains(searchQuery, true)
        }
    }

    val panelGlass = GlassTheme.config(GlassSlot.Panel)
    val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(620.dp)
                    .liquidGlass(panelGlass, sheetShape)
                    .background(Color(0xD60C121D), sheetShape)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {}
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                // Sheet Handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f))
                )
                Spacer(Modifier.height(10.dp))

                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Widget Gallery", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${coreSpecs.size} Real-Data iOS & Pixel Widgets • ${allTemplates.size} Templates",
                            color = Color(0xFF38BDF8),
                            fontSize = 11.5.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search 28 Core & 200+ widgets...", color = Color.White.copy(0.45f), fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color.White.copy(0.65f), modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = Color.White.copy(0.18f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )

                Spacer(Modifier.height(10.dp))

                // Size Filter Chips (All / 2x2 / 4x2 / 4x4)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(sizeOptions) { (lbl, sizeVal) ->
                        val active = sizeFilter == sizeVal
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) Color(0xFF0EA5E9) else Color.White.copy(0.09f))
                                .border(0.8.dp, if (active) Color(0xFF38BDF8) else Color.White.copy(0.16f), CircleShape)
                                .clickable { sizeFilter = sizeVal }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(lbl, color = Color.White, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Category Tabs (starts with Featured 28 Real-Data)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        val isCore = selectedCat == null && !showAndroidWidgets && searchQuery.isEmpty()
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCore) Color(0xFF2979FF) else Color.White.copy(0.08f))
                                .clickable {
                                    searchQuery = ""
                                    showAndroidWidgets = false
                                    selectedCat = null
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Widgets, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Text("Featured (${coreSpecs.size})", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF0A84FF))))
                                .clickable { showWidgetyAi = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("widgets_open_widgety_ai"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.Widgets, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Text("Widgety AI", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        val isSys = showAndroidWidgets && searchQuery.isEmpty()
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSys) Color(0xFF0EA5E9) else Color.White.copy(0.08f))
                                .clickable {
                                    searchQuery = ""
                                    showAndroidWidgets = true
                                    selectedCat = null
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Widgets, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
                            Text("Android System (${androidProviders.size})", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    items(WidgetCategory.values()) { cat ->
                        val isSel = cat == selectedCat && !showAndroidWidgets && searchQuery.isEmpty()
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) Color(0xFF2979FF) else Color.White.copy(0.08f))
                                .clickable {
                                    searchQuery = ""
                                    showAndroidWidgets = false
                                    selectedCat = cat
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(cat.icon, null, tint = if (isSel) Color.White else Color.White.copy(0.75f), modifier = Modifier.size(15.dp))
                            Text(cat.label, color = if (isSel) Color.White else Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Gallery Content
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showAndroidWidgets || searchQuery.isNotBlank()) {
                        items(filteredAndroid, key = { "aw_${it.provider.flattenToShortString()}" }) { info ->
                            val label = remember(info) {
                                runCatching { info.loadLabel(pm) }.getOrNull().orEmpty().ifBlank { info.provider.shortClassName }
                            }
                            val span = sizeFilter ?: XosAppWidgetHost.recommendedCellSpan(ctx, info)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(0.06f))
                                    .border(1.dp, Color(0xFFB89BFF).copy(0.32f), RoundedCornerShape(16.dp))
                                    .clickable { startAndroidWidgetBind(info) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFB89BFF).copy(0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Widgets, null, tint = Color(0xFFB89BFF), modifier = Modifier.size(22.dp))
                                    }
                                    Column {
                                        Text(label, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${span.first}x${span.second} • ${info.provider.packageName}", color = Color.White.copy(0.58f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFF7C3AED))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Bind", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if ((!showAndroidWidgets && selectedCat == null) || searchQuery.isNotBlank()) {
                        items(filteredCore, key = { "core_${it.id}" }) { spec ->
                            val targetW = sizeFilter?.first ?: spec.defaultW
                            val targetH = sizeFilter?.second ?: spec.defaultH
                            val isGlassDefault = WidgetCatalog.defaultMaterialFor(spec.id) == WidgetMaterial.LIQUID_GLASS
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(0.06f))
                                    .border(1.dp, spec.accent.copy(0.28f), RoundedCornerShape(18.dp))
                                    .clickable {
                                        onAddWidget(spec.id, targetW, targetH)
                                        onDismiss()
                                    }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(spec.accent.copy(0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(spec.icon, null, tint = spec.accent, modifier = Modifier.size(20.dp))
                                        }
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(spec.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                                Text(
                                                    if (isGlassDefault) "Glass" else "Solid",
                                                    color = if (isGlassDefault) Color(0xFF38BDF8) else Color.White.copy(0.65f),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(0.08f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text("${targetW}x${targetH} • ${spec.subtitle}", color = Color.White.copy(0.62f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF2979FF))
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Add", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (ui != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(106.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                    ) {
                                        UniversalWidgetRenderer(spec.id, Modifier.fillMaxSize(), ui, "gallery_${spec.id}")
                                    }
                                }
                            }
                        }
                    }

                    if (selectedCat != null || searchQuery.isNotBlank()) {
                        items(filteredCatalog, key = { "tpl_${it.id}" }) { template ->
                            val targetW = sizeFilter?.first ?: template.defaultW
                            val targetH = sizeFilter?.second ?: template.defaultH
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White.copy(0.06f))
                                    .border(1.dp, Color.White.copy(0.14f), RoundedCornerShape(20.dp))
                                    .clickable {
                                        onAddWidget(template.id, targetW, targetH)
                                        onDismiss()
                                    }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFF00E5FF).copy(0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(template.category.icon, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                                        }
                                        Column {
                                            Text(template.name, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${targetW}x${targetH} • ${template.description}", color = Color.White.copy(0.58f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF2979FF))
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Add", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(98.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                ) {
                                    if (ui != null) {
                                        UniversalWidgetRenderer(template.id, Modifier.fillMaxSize(), ui, "gallery_tpl_${template.id}")
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Brush.linearGradient(listOf(Color(0x3300E5FF), Color(0x331E293B))))
                                                .border(0.8.dp, Color.White.copy(0.18f), RoundedCornerShape(16.dp))
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(template.category.icon, template.name, tint = Color(0xFF38BDF8), modifier = Modifier.size(30.dp))
                                            Column {
                                                Text(template.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                Text(template.description, color = Color.White.copy(0.68f), fontSize = 11.5.sp, maxLines = 2)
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
    }
    if (showWidgetyAi) {
        WidgetyAiDialog(
            onAddWidget = { type, w, h ->
                onAddWidget(type, w, h)
                onDismiss()
            },
            onDismiss = { showWidgetyAi = false }
        )
    }
}
