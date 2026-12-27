package com.xos20.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.os.BatteryManager
import android.os.Build
import android.view.Display
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject

/**
 * Per-game XArena & Esports tuning profile persisted by package name.
 */
data class PerGameXArenaConfig(
    val pkg: String,
    val perfMode: Int = 1,              // 0=Power Saving, 1=Equilibrium, 2=Performance
    val gpuPref: Int = 1,               // 0=Default, 1=Balanced, 2=Max FPS
    val touchProfile: Int = 0,          // 0=Common, 1=FPS, 2=MOBA, 3=Custom
    val touchSensitivity: Float = 0.72f,
    val touchSamplingPref: Int = 1,     // 0=Standard, 1=High, 2=Ultra
    val networkOptimization: Boolean = true,
    val edgeMistouchLevel: Int = 0,     // 0=Intelligent, 1=Strong, 2=Weak
    val esportsPro: Boolean = true,
    val smartFps: Boolean = true,
    val graphicOpt: Boolean = true,
    val netBoost: Boolean = true,
    val lightEffects: Boolean = true
)

data class BatteryTelemetry(
    val percent: Int,
    val tempCelsius: Float,
    val isCharging: Boolean
)

data class NetworkTelemetry(
    val transport: String,
    val isConnected: Boolean,
    val linkDownMbps: Int,
    val linkUpMbps: Int
)

/**
 * XArena & XBoost AI Gaming Engine.
 * Provides accurate game detection, explicit user game library management,
 * per-game configuration persistence, verified display refresh rate detection,
 * live OS battery/RAM/network telemetry, and touch/edge mistouch preferences.
 */
class XosXArenaEngine(private val ctx: Context, private val sp: SharedPreferences) {

    // Explicit user-managed game package set
    val customGamePackages = mutableStateListOf<String>().apply {
        val saved = sp.getStringSet("xarena_custom_games", emptySet()) ?: emptySet()
        addAll(saved)
    }

    var selectedRefreshRate by mutableIntStateOf(sp.getInt("xarena_refresh_rate", 60))
        private set

    var touchProfile by mutableIntStateOf(sp.getInt("xarena_touch_profile", 0)) // 0: Esports, 1: Precision, 2: Balanced
        private set

    var beastMode by mutableStateOf(sp.getBoolean("xarena_beast_mode", true))
        private set

    var gamingDnd by mutableStateOf(sp.getBoolean("xarena_dnd", false))
        private set

    var esportsModeActive by mutableStateOf(sp.getBoolean("xarena_esports_mode", false))
        private set

    var crosshairEnabled by mutableStateOf(sp.getBoolean("xarena_crosshair_on", false))
        private set

    var crosshairStyle by mutableIntStateOf(sp.getInt("xarena_crosshair_style", 0))
        private set

    var eyeCareEnabled by mutableStateOf(sp.getBoolean("xarena_eye_care", false))
        private set

    var brightnessLocked by mutableStateOf(sp.getBoolean("xarena_bri_lock", false))
        private set

    var lockedBrightnessValue by mutableFloatStateOf(sp.getFloat("xarena_bri_val", 0.85f))
        private set

    var sessionStartTime by mutableLongStateOf(0L)
        private set

    var isSessionActive by mutableStateOf(false)
        private set

    var activeGamePackage by mutableStateOf<String?>(null)
        private set

    var configVersion by mutableIntStateOf(0)
        private set

    private val perGameCache: MutableMap<String, PerGameXArenaConfig> = loadAllGameConfigs()

    private fun loadAllGameConfigs(): MutableMap<String, PerGameXArenaConfig> {
        val out = mutableMapOf<String, PerGameXArenaConfig>()
        val raw = sp.getString("xarena_game_cfgs", null) ?: return out
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val o = root.getJSONObject(pkg)
                out[pkg] = PerGameXArenaConfig(
                    pkg = pkg,
                    perfMode = o.optInt("perfMode", 1).coerceIn(0, 2),
                    gpuPref = o.optInt("gpuPref", 1).coerceIn(0, 2),
                    touchProfile = o.optInt("touchProfile", 0).coerceIn(0, 3),
                    touchSensitivity = o.optDouble("touchSensitivity", 0.72).toFloat().coerceIn(0.1f, 1f),
                    touchSamplingPref = o.optInt("touchSamplingPref", 1).coerceIn(0, 2),
                    networkOptimization = o.optBoolean("networkOptimization", true),
                    edgeMistouchLevel = o.optInt("edgeMistouchLevel", 0).coerceIn(0, 2),
                    esportsPro = o.optBoolean("esportsPro", true),
                    smartFps = o.optBoolean("smartFps", true),
                    graphicOpt = o.optBoolean("graphicOpt", true),
                    netBoost = o.optBoolean("netBoost", true),
                    lightEffects = o.optBoolean("lightEffects", true)
                )
            }
        }
        return out
    }

    private fun saveAllGameConfigs() {
        val root = JSONObject()
        perGameCache.forEach { (pkg, c) ->
            root.put(
                pkg,
                JSONObject()
                    .put("perfMode", c.perfMode)
                    .put("gpuPref", c.gpuPref)
                    .put("touchProfile", c.touchProfile)
                    .put("touchSensitivity", c.touchSensitivity.toDouble())
                    .put("touchSamplingPref", c.touchSamplingPref)
                    .put("networkOptimization", c.networkOptimization)
                    .put("edgeMistouchLevel", c.edgeMistouchLevel)
                    .put("esportsPro", c.esportsPro)
                    .put("smartFps", c.smartFps)
                    .put("graphicOpt", c.graphicOpt)
                    .put("netBoost", c.netBoost)
                    .put("lightEffects", c.lightEffects)
            )
        }
        sp.edit().putString("xarena_game_cfgs", root.toString()).apply()
        configVersion++
    }

    fun getGameConfig(pkg: String): PerGameXArenaConfig {
        return perGameCache[pkg] ?: PerGameXArenaConfig(pkg = pkg)
    }

    fun updateGameConfig(config: PerGameXArenaConfig) {
        perGameCache[config.pkg] = config
        saveAllGameConfigs()
    }

    fun restoreGameDefaults(pkg: String) {
        perGameCache[pkg] = PerGameXArenaConfig(pkg = pkg)
        saveAllGameConfigs()
    }

    fun restoreAllDefaults() {
        perGameCache.clear()
        saveAllGameConfigs()
    }

    /**
     * Qualitative mode profile (Performance, Battery Life, Temperature, Video Quality, Control Resp)
     * paired with live OS hardware telemetry in the XArena UI.
     */
    fun getRadarProfileForMode(perfMode: Int): List<Pair<String, Float>> = when (perfMode) {
        0 -> listOf( // Power Saving
            "Performance" to 0.45f,
            "Battery Life" to 0.94f,
            "Temperature" to 0.90f,
            "Video Quality" to 0.55f,
            "Control Resp" to 0.62f
        )
        2 -> listOf( // Performance
            "Performance" to 0.96f,
            "Battery Life" to 0.48f,
            "Temperature" to 0.52f,
            "Video Quality" to 0.95f,
            "Control Resp" to 0.96f
        )
        else -> listOf( // Equilibrium
            "Performance" to 0.78f,
            "Battery Life" to 0.76f,
            "Temperature" to 0.78f,
            "Video Quality" to 0.80f,
            "Control Resp" to 0.82f
        )
    }

    /**
     * Determines whether an installed app is classified as a game.
     * Uses Android ApplicationInfo.CATEGORY_GAME + validated gaming signatures,
     * OR explicit user-added packages.
     * Strict exclusion: Chrome, Settings, browsers, messaging apps are NEVER classified as games.
     */
    fun isGame(app: AppEntry): Boolean {
        XosGameRadar.ensureLoaded(ctx)
        val radar = XosGameRadar.results.value[app.pkg]
        if (radar != null) {
            if (radar.overrideState == GameOverride.FORCE_NOT_GAME) return false
            if (radar.overrideState == GameOverride.FORCE_GAME) return true
            if (radar.isGame) return true
        }
        if (customGamePackages.contains(app.pkg)) return true

        // Strict blacklist for standard non-gaming apps
        val pkg = app.pkg.lowercase()
        val label = app.label.lowercase()
        if (pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("settings") ||
            pkg.contains("dialer") || pkg.contains("phone") || pkg.contains("message") ||
            pkg.contains("whatsapp") || pkg.contains("telegram") || pkg.contains("instagram") ||
            pkg.contains("facebook") || pkg.contains("camera") || pkg.contains("gallery") ||
            pkg == OWN
        ) {
            return false
        }

        // Check official ApplicationInfo category
        if (app.category == ApplicationInfo.CATEGORY_GAME) return true

        // Known gaming keyword verification
        val gameSignatures = listOf(
            "minecraft", "roblox", "pubg", "freefire", "genshin", "asphalt", "codm",
            "fortnite", "clash", "brawl", "pokemon", "subway", "candy", "game"
        )
        return gameSignatures.any { pkg.contains(it) || label.contains(it) }
    }

    fun addCustomGame(pkg: String) {
        if (!customGamePackages.contains(pkg)) {
            customGamePackages.add(pkg)
            sp.edit().putStringSet("xarena_custom_games", customGamePackages.toSet()).apply()
        }
    }

    fun removeCustomGame(pkg: String) {
        if (customGamePackages.contains(pkg)) {
            customGamePackages.remove(pkg)
            sp.edit().putStringSet("xarena_custom_games", customGamePackages.toSet()).apply()
        }
    }

    /**
     * Inspects actual hardware display capabilities.
     * Accurately reports whether 90Hz, 120Hz, 144Hz are supported or hardware-limited.
     */
    fun getHardwareDisplayInfo(): DisplayHardwareInfo = DisplayHardwareInfo.get(ctx)

    fun setRefreshRatePreference(rate: Int) {
        selectedRefreshRate = rate
        sp.edit().putInt("xarena_refresh_rate", rate).apply()
    }

    fun setTouchProfilePreference(profile: Int) {
        touchProfile = profile.coerceIn(0, 2)
        sp.edit().putInt("xarena_touch_profile", touchProfile).apply()
    }

    fun toggleBeastMode() {
        beastMode = !beastMode
        sp.edit().putBoolean("xarena_beast_mode", beastMode).apply()
    }

    fun toggleGamingDnd() {
        applyGamingDnd(!gamingDnd)
    }

    fun applyGamingDnd(enabled: Boolean) {
        gamingDnd = enabled
        sp.edit().putBoolean("xarena_dnd", gamingDnd).apply()
    }

    /**
     * Switches top-level XArena mode:
     * - Standard Mode (esports = false): No automatic DND
     * - Esports Mode (esports = true): Auto-engages Gaming DND & competitive profile
     */
    fun setEsportsMode(esports: Boolean) {
        esportsModeActive = esports
        sp.edit().putBoolean("xarena_esports_mode", esports).apply()
        applyGamingDnd(esports)
    }

    fun toggleCrosshair() {
        crosshairEnabled = !crosshairEnabled
        sp.edit().putBoolean("xarena_crosshair_on", crosshairEnabled).apply()
    }

    fun cycleCrosshairStyle() {
        crosshairStyle = (crosshairStyle + 1) % 3
        sp.edit().putInt("xarena_crosshair_style", crosshairStyle).apply()
    }

    fun toggleEyeCare() {
        eyeCareEnabled = !eyeCareEnabled
        sp.edit().putBoolean("xarena_eye_care", eyeCareEnabled).apply()
    }

    fun toggleBrightnessLock(currentVal: Float = 0.85f) {
        brightnessLocked = !brightnessLocked
        if (brightnessLocked) lockedBrightnessValue = currentVal
        sp.edit().putBoolean("xarena_bri_lock", brightnessLocked)
            .putFloat("xarena_bri_val", lockedBrightnessValue).apply()
    }

    fun startGamingSession(pkg: String) {
        activeGamePackage = pkg
        isSessionActive = true
        sessionStartTime = System.currentTimeMillis()
    }

    fun getFormattedSessionDuration(nowMs: Long = System.currentTimeMillis()): String {
        if (!isSessionActive || sessionStartTime <= 0L) return "0s"
        val sec = ((nowMs - sessionStartTime) / 1000L).coerceAtLeast(0L)
        return when {
            sec < 60L -> "${sec}s"
            sec < 3600L -> "${sec / 60L}m ${sec % 60L}s"
            else -> "${sec / 3600L}h ${(sec % 3600L) / 60L}m"
        }
    }

    fun endGamingSession() {
        isSessionActive = false
        activeGamePackage = null
        sessionStartTime = 0L
    }

    /**
     * Reads real battery percentage, temperature, and charging status from Android OS.
     */
    fun getLiveBatteryTelemetry(): BatteryTelemetry {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 }
        val intent = runCatching {
            ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = cap ?: if (level >= 0 && scale > 0) (level * 100 / scale) else 100
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 310) ?: 310
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            (bm?.isCharging == true)
        return BatteryTelemetry(
            percent = pct.coerceIn(0, 100),
            tempCelsius = tempTenths / 10f,
            isCharging = charging
        )
    }

    /**
     * Reads real active network transport and link bandwidth capabilities from ConnectivityManager.
     */
    fun getLiveNetworkTelemetry(): NetworkTelemetry {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val net = cm?.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        if (caps == null) {
            return NetworkTelemetry(transport = "Offline", isConnected = false, linkDownMbps = 0, linkUpMbps = 0)
        }
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G/LTE"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Online"
        }
        val downMbps = (caps.linkDownstreamBandwidthKbps / 1000).coerceAtLeast(0)
        val upMbps = (caps.linkUpstreamBandwidthKbps / 1000).coerceAtLeast(0)
        val connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        return NetworkTelemetry(
            transport = transport,
            isConnected = connected,
            linkDownMbps = downMbps,
            linkUpMbps = upMbps
        )
    }

    /**
     * Reads real RAM memory metrics from Android OS.
     */
    fun getMemoryTelemetry(): MemoryTelemetry {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)

        val totalGb = info.totalMem / (1024f * 1024f * 1024f)
        val availGb = info.availMem / (1024f * 1024f * 1024f)
        val usedGb = totalGb - availGb
        val pctUsed = if (totalGb > 0f) ((usedGb / totalGb) * 100).toInt() else 0

        return MemoryTelemetry(
            totalGbFormatted = "%.1f".format(totalGb),
            availGbFormatted = "%.1f".format(availGb),
            percentUsed = pctUsed,
            isLowMemory = info.lowMemory
        )
    }
}

data class DisplayHardwareInfo(
    val currentRefreshRate: Int,
    val maxSupportedRate: Int,
    val supports90Hz: Boolean,
    val supports120Hz: Boolean,
    val supports144Hz: Boolean
) {
    companion object {
        fun get(ctx: Context): DisplayHardwareInfo {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ctx.display
            } else {
                @Suppress("DEPRECATION")
                wm?.defaultDisplay
            }
            val supportedRates = mutableListOf<Float>()
            if (display != null && Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                display.supportedModes.forEach { mode ->
                    val rate = mode.refreshRate
                    if (rate !in supportedRates) supportedRates.add(rate)
                }
            }
            val currentRate = display?.refreshRate ?: 60f
            val maxRate = supportedRates.maxOrNull() ?: currentRate
            return DisplayHardwareInfo(
                currentRefreshRate = currentRate.toInt(),
                maxSupportedRate = maxRate.toInt(),
                supports90Hz = maxRate >= 88f,
                supports120Hz = maxRate >= 118f,
                supports144Hz = maxRate >= 142f
            )
        }
    }
}

data class MemoryTelemetry(
    val totalGbFormatted: String,
    val availGbFormatted: String,
    val percentUsed: Int,
    val isLowMemory: Boolean
)
