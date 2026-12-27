package com.xos20.launcher

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.forDarkHud
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipFile

enum class GameConfidence(val label: String) {
    NONE("Not Game"),
    MEDIUM("Medium"),
    HIGH("High"),
    MANUAL("Manual")
}

enum class GameOverride {
    AUTO,
    FORCE_GAME,
    FORCE_NOT_GAME
}

data class GameRadarResult(
    val pkg: String,
    val label: String,
    val isGame: Boolean,
    val confidence: GameConfidence,
    val strongSignals: List<String>,
    val weakSignals: List<String>,
    val overrideState: GameOverride = GameOverride.AUTO,
    val lastUpdateTime: Long = 0L,
    val autoModeEnabled: Boolean = true
)

object GameRadarSignals {
    val DEFAULT_KNOWN_PREFIXES: List<String> = listOf(
        "com.mojang.minecraft",
        "com.tencent.ig",
        "com.pubg.",
        "com.dts.freefire",
        "com.miHoYo.",
        "com.HoYoverse.",
        "com.activision.callofduty",
        "com.supercell.",
        "com.roblox.",
        "com.gameloft.",
        "com.epicgames.",
        "com.riotgames.",
        "com.innersloth.",
        "com.kiloo.",
        "com.king.",
        "com.ea.",
        "com.bandainamcoent.",
        "com.square_enix.",
        "com.kurogame.",
        "com.gryphline.",
        "com.devsisters.",
        "com.nianticlabs.",
        "com.netease.",
        "com.proximabeta.",
        "com.mobile.legends",
        "com.garena.",
        "com.kabam.",
        "com.zynga.",
        "com.rockstargames.",
        "com.nintendo.",
        "com.blizzard.",
        "com.valvesoftware.",
        "com.playrix.",
        "com.outfit7.",
        "com.rovio.",
        "com.fingersoft.",
        "com.miniclip.",
        "com.halfbrick.",
        "com.imangi.",
        "com.firsttouchgames.",
        "com.ketchapp.",
        "com.zeptolab."
    )

    val STRONG_ENGINE_LIBS: Set<String> = setOf(
        "libunity.so",
        "libil2cpp.so",
        "libUE4.so",
        "libUnreal.so",
        "libgodot_android.so",
        "libgdx.so"
    )

    val STRONG_ACTIVITY_MARKERS: List<String> = listOf(
        "UnityPlayerActivity",
        "GameActivity",
        "com.google.android.gms.games",
        "UE4Activity",
        "UnrealActivity",
        "Cocos2dxActivity",
        "GodotApp"
    )

    val STRONG_META_KEYS: List<String> = listOf(
        "isGame",
        "android.game_mode_config",
        "android:isGame",
        "com.google.android.gms.games.APP_ID"
    )

    val STRICT_NON_GAME_KEYWORDS: List<String> = listOf(
        "android.settings",
        "com.android.chrome",
        "com.android.dialer",
        "com.android.messaging",
        "com.whatsapp",
        "org.telegram",
        "com.instagram.android",
        "com.facebook.katana",
        "com.google.android.apps.photos",
        "com.google.android.gm",
        "com.google.android.youtube"
    )

    /**
     * Core scoring rule:
     * >= 2 strong signals OR (>= 1 strong + >= 2 weak) => Game.
     */
    fun scoreSignals(
        strong: List<String>,
        weak: List<String>,
        overrideState: GameOverride = GameOverride.AUTO
    ): Pair<Boolean, GameConfidence> {
        return when (overrideState) {
            GameOverride.FORCE_GAME -> true to GameConfidence.MANUAL
            GameOverride.FORCE_NOT_GAME -> false to GameConfidence.NONE
            GameOverride.AUTO -> {
                val s = strong.size
                val w = weak.size
                when {
                    s >= 2 -> true to GameConfidence.HIGH
                    s >= 1 && w >= 2 -> true to GameConfidence.MEDIUM
                    else -> false to GameConfidence.NONE
                }
            }
        }
    }

    fun parseKnownPrefixesJson(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        runCatching {
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) out.add(v)
                }
            } else if (trimmed.startsWith("{")) {
                val obj = JSONObject(trimmed)
                val arr = obj.optJSONArray("prefixes") ?: obj.optJSONArray("packages") ?: obj.optJSONArray("games")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotEmpty()) out.add(v)
                    }
                }
            }
        }
        return out.toList()
    }
}

/**
 * Multi-signal Game Radar with cached incremental scanning keyed by package lastUpdateTime.
 */
object XosGameRadar {
    private const val PREFS = "xos_game_radar"
    private const val KEY_CACHE = "scan_cache_json"
    private const val KEY_OVERRIDES = "overrides_json"
    private const val KEY_PER_GAME_AUTO = "per_game_auto_json"
    private const val KEY_CUSTOM_PREFIXES = "known_prefixes_json"
    private const val KEY_JSON_URL = "known_prefixes_url"
    private const val KEY_GLOBAL_AUTO = "global_auto_game_mode"
    private const val KEY_SHOW_HUD = "show_hud_in_game_mode"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _results = MutableStateFlow<Map<String, GameRadarResult>>(emptyMap())
    val results: StateFlow<Map<String, GameRadarResult>> = _results.asStateFlow()

    private val _detectedGames = MutableStateFlow<List<GameRadarResult>>(emptyList())
    val detectedGames: StateFlow<List<GameRadarResult>> = _detectedGames.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _globalAutoGameMode = MutableStateFlow(true)
    val globalAutoGameMode: StateFlow<Boolean> = _globalAutoGameMode.asStateFlow()

    private val _showHudInAutoMode = MutableStateFlow(true)
    val showHudInAutoMode: StateFlow<Boolean> = _showHudInAutoMode.asStateFlow()

    @Volatile
    private var initialized = false

    private fun sp(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ensureLoaded(ctx: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = sp(ctx)
            _globalAutoGameMode.value = prefs.getBoolean(KEY_GLOBAL_AUTO, true)
            _showHudInAutoMode.value = prefs.getBoolean(KEY_SHOW_HUD, true)
            val cached = loadCache(prefs)
            if (cached.isNotEmpty()) {
                _results.value = cached
                publishDetected(cached)
            }
            initialized = true
        }
    }

    fun getKnownPrefixes(ctx: Context): List<String> {
        val raw = sp(ctx).getString(KEY_CUSTOM_PREFIXES, null)
        if (raw.isNullOrBlank()) return GameRadarSignals.DEFAULT_KNOWN_PREFIXES
        val parsed = GameRadarSignals.parseKnownPrefixesJson(raw)
        return if (parsed.isEmpty()) GameRadarSignals.DEFAULT_KNOWN_PREFIXES else parsed
    }

    fun saveKnownPrefixes(ctx: Context, prefixes: List<String>) {
        val arr = JSONArray()
        prefixes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { arr.put(it) }
        sp(ctx).edit().putString(KEY_CUSTOM_PREFIXES, arr.toString()).apply()
    }

    fun getKnownPrefixesUrl(ctx: Context): String =
        sp(ctx).getString(KEY_JSON_URL, "").orEmpty()

    suspend fun updateKnownPrefixesFromUrl(ctx: Context, urlString: String): Result<Int> = withContext(Dispatchers.IO) {
        val cleanUrl = urlString.trim()
        if (cleanUrl.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty URL"))
        runCatching {
            sp(ctx).edit().putString(KEY_JSON_URL, cleanUrl).apply()
            val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val parsed = GameRadarSignals.parseKnownPrefixesJson(body)
            if (parsed.isEmpty()) error("No package prefixes in JSON")
            val merged = (GameRadarSignals.DEFAULT_KNOWN_PREFIXES + parsed).distinct()
            saveKnownPrefixes(ctx, merged)
            merged.size
        }
    }

    fun setGlobalAutoGameMode(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_GLOBAL_AUTO, enabled).apply()
        _globalAutoGameMode.value = enabled
        if (!enabled) {
            GameModeController.stopGameMode(ctx)
        }
    }

    fun setShowHudInAutoMode(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_SHOW_HUD, enabled).apply()
        _showHudInAutoMode.value = enabled
    }

    fun isGame(pkg: String): Boolean = _results.value[pkg]?.isGame == true

    fun isGame(app: AppEntry, legacyFallback: Boolean = false): Boolean {
        val res = _results.value[app.pkg]
        if (res != null) return res.isGame
        if (app.category == ApplicationInfo.CATEGORY_GAME) return true
        return legacyFallback
    }

    fun getOverride(ctx: Context, pkg: String): GameOverride {
        val raw = sp(ctx).getString(KEY_OVERRIDES, null) ?: return GameOverride.AUTO
        return runCatching {
            val obj = JSONObject(raw)
            val name = obj.optString(pkg, GameOverride.AUTO.name)
            GameOverride.valueOf(name)
        }.getOrDefault(GameOverride.AUTO)
    }

    fun setOverride(ctx: Context, pkg: String, label: String, overrideState: GameOverride) {
        ensureLoaded(ctx)
        val prefs = sp(ctx)
        val obj = runCatching { JSONObject(prefs.getString(KEY_OVERRIDES, "{}") ?: "{}") }.getOrDefault(JSONObject())
        if (overrideState == GameOverride.AUTO) obj.remove(pkg) else obj.put(pkg, overrideState.name)
        prefs.edit().putString(KEY_OVERRIDES, obj.toString()).apply()

        val cur = _results.value.toMutableMap()
        val existing = cur[pkg]
        val strong = existing?.strongSignals ?: emptyList()
        val weak = existing?.weakSignals ?: emptyList()
        val (isG, conf) = GameRadarSignals.scoreSignals(strong, weak, overrideState)
        val updated = GameRadarResult(
            pkg = pkg,
            label = existing?.label ?: label,
            isGame = isG,
            confidence = conf,
            strongSignals = strong,
            weakSignals = weak,
            overrideState = overrideState,
            lastUpdateTime = existing?.lastUpdateTime ?: 0L,
            autoModeEnabled = isPerGameAutoModeEnabled(ctx, pkg)
        )
        cur[pkg] = updated
        saveCache(prefs, cur)
        _results.value = cur
        publishDetected(cur)
    }

    fun isPerGameAutoModeEnabled(ctx: Context, pkg: String): Boolean {
        val raw = sp(ctx).getString(KEY_PER_GAME_AUTO, null) ?: return true
        return runCatching { JSONObject(raw).optBoolean(pkg, true) }.getOrDefault(true)
    }

    fun setPerGameAutoMode(ctx: Context, pkg: String, enabled: Boolean) {
        ensureLoaded(ctx)
        val prefs = sp(ctx)
        val obj = runCatching { JSONObject(prefs.getString(KEY_PER_GAME_AUTO, "{}") ?: "{}") }.getOrDefault(JSONObject())
        obj.put(pkg, enabled)
        prefs.edit().putString(KEY_PER_GAME_AUTO, obj.toString()).apply()

        val cur = _results.value.toMutableMap()
        cur[pkg]?.let {
            cur[pkg] = it.copy(autoModeEnabled = enabled)
            _results.value = cur
            publishDetected(cur)
        }
    }

    fun scheduleScan(ctx: Context, apps: List<AppEntry>, forceRescan: Boolean = false) {
        ensureLoaded(ctx)
        scope.launch {
            scanInstalledApps(ctx, apps, forceRescan)
        }
    }

    suspend fun scanInstalledApps(
        ctx: Context,
        apps: List<AppEntry>,
        forceRescan: Boolean = false
    ): List<GameRadarResult> = withContext(Dispatchers.IO) {
        ensureLoaded(ctx)
        _scanning.value = true
        try {
            val prefs = sp(ctx)
            val pm = ctx.packageManager
            val prefixes = getKnownPrefixes(ctx)
            val existing = _results.value.toMutableMap()
            val usageStats = queryForegroundSessions(ctx)

            val seen = HashSet<String>()
            apps.filter { !isOwn(it.pkg) && !it.pkg.startsWith("com.xos20.builtin") }.forEach { app ->
                seen.add(app.pkg)
                val pkgInfo = getPackageInfoSafe(pm, app.pkg)
                val lastUpd = pkgInfo?.lastUpdateTime ?: 0L
                val overrideState = getOverride(ctx, app.pkg)
                val perAuto = isPerGameAutoModeEnabled(ctx, app.pkg)
                val cached = existing[app.pkg]

                if (!forceRescan && cached != null && cached.lastUpdateTime == lastUpd && lastUpd > 0L) {
                    val (isG, conf) = GameRadarSignals.scoreSignals(cached.strongSignals, cached.weakSignals, overrideState)
                    existing[app.pkg] = cached.copy(
                        label = app.label,
                        isGame = isG,
                        confidence = conf,
                        overrideState = overrideState,
                        autoModeEnabled = perAuto
                    )
                } else {
                    val res = evaluatePackage(
                        ctx = ctx,
                        pm = pm,
                        app = app,
                        pkgInfo = pkgInfo,
                        prefixes = prefixes,
                        usageMs = usageStats[app.pkg] ?: 0L,
                        overrideState = overrideState,
                        perAuto = perAuto
                    )
                    existing[app.pkg] = res
                }
            }

            // Drop uninstalled entries
            existing.keys.retainAll { it in seen }
            saveCache(prefs, existing)
            _results.value = existing
            publishDetected(existing)
            _detectedGames.value
        } finally {
            _scanning.value = false
        }
    }

    private fun evaluatePackage(
        ctx: Context,
        pm: PackageManager,
        app: AppEntry,
        pkgInfo: PackageInfo?,
        prefixes: List<String>,
        usageMs: Long,
        overrideState: GameOverride,
        perAuto: Boolean
    ): GameRadarResult {
        val ai = pkgInfo?.applicationInfo
        val pkgLower = app.pkg.lowercase()
        val labelLower = app.label.lowercase()

        if (overrideState == GameOverride.AUTO && GameRadarSignals.STRICT_NON_GAME_KEYWORDS.any { pkgLower.contains(it) }) {
            return GameRadarResult(
                pkg = app.pkg,
                label = app.label,
                isGame = false,
                confidence = GameConfidence.NONE,
                strongSignals = emptyList(),
                weakSignals = emptyList(),
                overrideState = overrideState,
                lastUpdateTime = pkgInfo?.lastUpdateTime ?: 0L,
                autoModeEnabled = perAuto
            )
        }

        val strong = mutableListOf<String>()
        val weak = mutableListOf<String>()

        // Strong 1: ApplicationInfo.CATEGORY_GAME or FLAG_IS_GAME
        @Suppress("DEPRECATION")
        val flagIsGame = ai != null && (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        if (app.category == ApplicationInfo.CATEGORY_GAME || ai?.category == ApplicationInfo.CATEGORY_GAME || flagIsGame) {
            strong.add("CATEGORY_GAME")
        }

        // Strong 2: Native game-engine libs in nativeLibraryDir or APK
        if (hasGameEngineNativeLibs(ai)) {
            strong.add("Engine Native Libs")
        }

        // Strong 3: Engine activity class names
        val activities = pkgInfo?.activities.orEmpty()
        if (activities.any { act -> GameRadarSignals.STRONG_ACTIVITY_MARKERS.any { m -> act.name.contains(m, ignoreCase = true) } }) {
            strong.add("Engine Activity")
        }

        // Strong 4: Manifest meta-data
        val meta = ai?.metaData
        if (meta != null && GameRadarSignals.STRONG_META_KEYS.any { k -> meta.containsKey(k) }) {
            strong.add("Manifest Meta-Data")
        }

        // Strong 5: Known-games prefix list (bundled + user-editable)
        if (prefixes.any { p -> app.pkg.startsWith(p, ignoreCase = true) }) {
            strong.add("Known Game Prefix")
        }

        // Weak 1: GLES 3.x or Vulkan feature
        val configs = pkgInfo?.reqFeatures.orEmpty()
        val hasGles3 = configs.any { it.reqGlEsVersion >= 0x00030000 }
        val hasVulkan = configs.any { it.name?.contains("vulkan", ignoreCase = true) == true }
        if (hasGles3 || hasVulkan) {
            weak.add("GLES3/Vulkan")
        }

        // Weak 2: Landscape-only orientation
        val hasLandscape = activities.any { act ->
            act.screenOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
                act.screenOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE ||
                act.screenOrientation == ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE ||
                act.screenOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        }
        if (hasLandscape) {
            weak.add("Landscape-Only")
        }

        // Weak 3: Gamepad feature
        if (configs.any { it.name == "android.hardware.gamepad" }) {
            weak.add("Gamepad")
        }

        // Weak 4: Large APK/OBB payload >= 80 MB
        if (computePayloadBytes(ctx, app.pkg, ai) >= 80L * 1024L * 1024L) {
            weak.add("Large Payload")
        }

        // Weak 5: Play Store installer + game genre markers
        val installer = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(app.pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(app.pkg)
            }
        }.getOrNull().orEmpty()
        val genreWords = listOf("game", "craft", "arena", "clash", "battle", "racing", "quest", "royale", "rpg", "legends", "simulator")
        if ((installer == "com.android.vending" || installer.isEmpty()) &&
            genreWords.any { w -> pkgLower.contains(w) || labelLower.contains(w) }
        ) {
            weak.add("Genre Keyword")
        }

        // Weak 6: Long continuous foreground usage (>= 20m total)
        if (usageMs >= 20L * 60_000L && (hasLandscape || hasGles3)) {
            weak.add("Long Sessions")
        }

        val (isGame, conf) = GameRadarSignals.scoreSignals(strong, weak, overrideState)
        return GameRadarResult(
            pkg = app.pkg,
            label = app.label,
            isGame = isGame,
            confidence = conf,
            strongSignals = strong,
            weakSignals = weak,
            overrideState = overrideState,
            lastUpdateTime = pkgInfo?.lastUpdateTime ?: 0L,
            autoModeEnabled = perAuto
        )
    }

    private fun hasGameEngineNativeLibs(ai: ApplicationInfo?): Boolean {
        if (ai == null) return false
        val nativeDir = ai.nativeLibraryDir?.let { File(it) }
        if (nativeDir != null && nativeDir.exists()) {
            val files = nativeDir.listFiles().orEmpty()
            if (files.any { f ->
                    val n = f.name
                    n in GameRadarSignals.STRONG_ENGINE_LIBS || n.startsWith("libcocos")
                }
            ) {
                return true
            }
        }
        val apkPath = ai.publicSourceDir ?: return false
        return runCatching {
            ZipFile(apkPath).use { zip ->
                var hasLibMain = false
                var hasUnityData = false
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val name = entries.nextElement().name
                    if (name.startsWith("lib/")) {
                        val fileName = name.substringAfterLast('/')
                        if (fileName in GameRadarSignals.STRONG_ENGINE_LIBS || fileName.startsWith("libcocos")) {
                            return@use true
                        }
                        if (fileName == "libmain.so") hasLibMain = true
                    } else if (name.startsWith("assets/bin/Data/")) {
                        hasUnityData = true
                    }
                    if (hasLibMain && hasUnityData) return@use true
                }
                false
            }
        }.getOrDefault(false)
    }

    private fun computePayloadBytes(ctx: Context, pkg: String, ai: ApplicationInfo?): Long {
        var total = 0L
        ai?.publicSourceDir?.let { total += File(it).length() }
        ai?.splitPublicSourceDirs?.forEach { total += File(it).length() }
        runCatching {
            val obbDir = File(Environment.getExternalStorageDirectory(), "Android/obb/$pkg")
            if (obbDir.exists()) {
                obbDir.listFiles()?.forEach { total += it.length() }
            }
            ctx.obbDirs?.forEach { root ->
                val pDir = File(root.parentFile, pkg)
                if (pDir.exists()) pDir.listFiles()?.forEach { total += it.length() }
            }
        }
        return total
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoSafe(pm: PackageManager, pkg: String): PackageInfo? = runCatching {
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_META_DATA or PackageManager.GET_CONFIGURATIONS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageInfo(pkg, flags)
        }
    }.getOrNull()

    private fun queryForegroundSessions(ctx: Context): Map<String, Long> {
        if (!hasUsageStatsPermission(ctx)) return emptyMap()
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
        val now = System.currentTimeMillis()
        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, now - 7L * 86_400_000L, now)
        }.getOrNull().orEmpty()
        return stats.associate { it.packageName to it.totalTimeInForeground }
    }

    fun hasUsageStatsPermission(ctx: Context): Boolean {
        val aom = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            aom.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            aom.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun publishDetected(map: Map<String, GameRadarResult>) {
        _detectedGames.value = map.values
            .filter { it.isGame }
            .sortedWith(compareByDescending<GameRadarResult> { it.confidence.ordinal }.thenBy { it.label.lowercase() })
    }

    private fun loadCache(prefs: SharedPreferences): Map<String, GameRadarResult> {
        val raw = prefs.getString(KEY_CACHE, null) ?: return emptyMap()
        val out = LinkedHashMap<String, GameRadarResult>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pkg = o.getString("pkg")
                val strong = o.optJSONArray("strong").toStringList()
                val weak = o.optJSONArray("weak").toStringList()
                val ov = runCatching { GameOverride.valueOf(o.optString("ov", GameOverride.AUTO.name)) }
                    .getOrDefault(GameOverride.AUTO)
                val (isG, conf) = GameRadarSignals.scoreSignals(strong, weak, ov)
                out[pkg] = GameRadarResult(
                    pkg = pkg,
                    label = o.optString("label", pkg),
                    isGame = isG,
                    confidence = conf,
                    strongSignals = strong,
                    weakSignals = weak,
                    overrideState = ov,
                    lastUpdateTime = o.optLong("upd", 0L),
                    autoModeEnabled = o.optBoolean("autoMode", true)
                )
            }
        }
        return out
    }

    private fun saveCache(prefs: SharedPreferences, map: Map<String, GameRadarResult>) {
        val arr = JSONArray()
        map.values.forEach { r ->
            arr.put(
                JSONObject()
                    .put("pkg", r.pkg)
                    .put("label", r.label)
                    .put("strong", JSONArray(r.strongSignals))
                    .put("weak", JSONArray(r.weakSignals))
                    .put("ov", r.overrideState.name)
                    .put("upd", r.lastUpdateTime)
                    .put("autoMode", r.autoModeEnabled)
            )
        }
        prefs.edit().putString(KEY_CACHE, arr.toString()).apply()
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { optString(it) }.filter { it.isNotBlank() }
    }
}

/**
 * Event-driven Automatic Game Mode controller (no polling):
 * - Route 1: Accessibility TYPE_WINDOW_STATE_CHANGED
 * - Route 2: Launcher launches
 * - Route 3: UsageStats events on resume
 * Saves exact prior OS state and restores everything when exiting the game.
 */
object GameModeController {
    private data class SystemSnapshot(
        val pkg: String,
        val label: String,
        val hadPolicyAccess: Boolean,
        val priorInterruptionFilter: Int,
        val priorPolicy: NotificationManager.Policy?,
        val hadWriteSettings: Boolean,
        val priorBrightnessMode: Int,
        val priorBrightness: Int,
        val priorAccelRotation: Int,
        val priorUserRotation: Int,
        val usedPowerAccess: Boolean
    )

    private val _activeGamePkg = MutableStateFlow<String?>(null)
    val activeGamePkg: StateFlow<String?> = _activeGamePkg.asStateFlow()

    private val _activeGameLabel = MutableStateFlow<String?>(null)
    val activeGameLabel: StateFlow<String?> = _activeGameLabel.asStateFlow()

    private val _activeRoute = MutableStateFlow("Idle")
    val activeRoute: StateFlow<String> = _activeRoute.asStateFlow()

    private val _bannerUntilMs = MutableStateFlow(0L)
    val bannerUntilMs: StateFlow<Long> = _bannerUntilMs.asStateFlow()

    @Volatile
    private var snapshot: SystemSnapshot? = null
    @Volatile
    private var xArenaRef: XosXArenaEngine? = null

    fun attachArenaEngine(engine: XosXArenaEngine) {
        xArenaRef = engine
    }

    fun isDynamicBarSuppressedFor(pkg: String): Boolean {
        val active = _activeGamePkg.value ?: return false
        if (pkg != active) return false
        // Allow the 3-second "Game Mode: <name>" card window, then suppress Dynamic Bar completely during gameplay
        return System.currentTimeMillis() >= _bannerUntilMs.value
    }

    fun onLauncherAppLaunched(ctx: Context, app: AppEntry) {
        XosGameRadar.ensureLoaded(ctx)
        if (XosGameRadar.isGame(app)) {
            enterGameMode(ctx, app.pkg, app.label, "Route 2: Launcher Launch")
            AutomationRuleStore(ctx.getSharedPreferences("xos_automation", Context.MODE_PRIVATE))
                .evaluateEvent(
                    ctx = ctx,
                    trigger = AutomationTrigger.GAME_OPEN,
                    cfg = Cfg(ctx.getSharedPreferences("xos20", 0)),
                    xArenaEngine = xArenaRef
                )
        }
    }

    fun onForegroundPackageEvent(ctx: Context, pkg: String, routeLabel: String) {
        if (pkg.isBlank()) return
        XosGameRadar.ensureLoaded(ctx)
        val active = _activeGamePkg.value
        if (pkg == active) return

        val radarEntry = XosGameRadar.results.value[pkg]
        if (radarEntry != null && radarEntry.isGame && radarEntry.autoModeEnabled && XosGameRadar.globalAutoGameMode.value) {
            enterGameMode(ctx, pkg, radarEntry.label, routeLabel)
        } else if (active != null && pkg != active) {
            // Left the game to another app or launcher
            if (!isSystemTransientPackage(pkg)) {
                stopGameMode(ctx)
            }
        }
    }

    fun checkUsageStatsOnResume(ctx: Context) {
        if (!XosGameRadar.hasUsageStatsPermission(ctx)) return
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val now = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(now - 60_000L, now) }.getOrNull() ?: return
        var lastPkg = ""
        val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED || ev.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                lastPkg = ev.packageName.orEmpty()
            }
        }
        if (lastPkg.isNotBlank()) {
            onForegroundPackageEvent(ctx, lastPkg, "Route 3: UsageStats Resume")
        }
    }

    private fun isSystemTransientPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" || pkg.contains("permissioncontroller")
    }

    @Synchronized
    fun enterGameMode(ctx: Context, pkg: String, label: String, routeLabel: String) {
        if (!XosGameRadar.globalAutoGameMode.value) return
        val radar = XosGameRadar.results.value[pkg]
        if (radar != null && !radar.autoModeEnabled) return
        if (snapshot?.pkg == pkg) return
        if (snapshot != null) stopGameMode(ctx)

        val appCtx = ctx.applicationContext
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val hasPolicyAccess = nm?.isNotificationPolicyAccessGranted == true
        val priorFilter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        val priorPolicy = if (hasPolicyAccess) runCatching { nm?.notificationPolicy }.getOrNull() else null

        val canWrite = Settings.System.canWrite(appCtx)
        val cr = appCtx.contentResolver
        val priorBriMode = runCatching { Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE) }.getOrDefault(0)
        val priorBri = runCatching { Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(140)
        val priorAccelRot = runCatching { Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION) }.getOrDefault(1)
        val priorUserRot = runCatching { Settings.System.getInt(cr, Settings.System.USER_ROTATION) }.getOrDefault(0)

        // Apply DND allowing calls + silencing heads-up notifications
        if (hasPolicyAccess && nm != null) {
            runCatching {
                val callsAllowedPolicy = NotificationManager.Policy(
                    NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                        NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS,
                    NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                    NotificationManager.Policy.PRIORITY_SENDERS_STARRED
                )
                nm.notificationPolicy = callsAllowedPolicy
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
        }

        // Lock brightness and rotation if permitted
        if (canWrite) {
            runCatching {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                val targetBri = ((xArenaRef?.lockedBrightnessValue ?: 0.85f) * 255).toInt().coerceIn(80, 255)
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, targetBri)
                Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, 0)
            }
        }

        // Background cleanup
        cleanupBackgroundProcesses(appCtx, pkg)

        // Power Access system performance game mode (when Shizuku/ADB shell available)
        val usedPower = tryPowerAccessGameMode(pkg, enable = true)

        snapshot = SystemSnapshot(
            pkg = pkg,
            label = label,
            hadPolicyAccess = hasPolicyAccess,
            priorInterruptionFilter = priorFilter,
            priorPolicy = priorPolicy,
            hadWriteSettings = canWrite,
            priorBrightnessMode = priorBriMode,
            priorBrightness = priorBri,
            priorAccelRotation = priorAccelRot,
            priorUserRotation = priorUserRot,
            usedPowerAccess = usedPower
        )
        _activeGamePkg.value = pkg
        _activeGameLabel.value = label
        _activeRoute.value = routeLabel
        _bannerUntilMs.value = System.currentTimeMillis() + 3100L

        xArenaRef?.let { engine ->
            engine.startGamingSession(pkg)
            engine.applyGamingDnd(true)
        }

        // Show 3s Dynamic Bar card with Stop cross button
        DynamicBarController.postSystemTransient(
            BarCard(
                id = "game_mode_$pkg",
                sourceKey = "system",
                kind = BarKind.SYSTEM,
                priority = 96,
                title = "Game Mode: $label",
                subtitle = if (usedPower) "$routeLabel • Performance Lock" else "$routeLabel • DND + Boost",
                appPkg = pkg,
                isLive = true,
                isPassiveEvent = false,
                accentColor = Color(0xFF00E5FF),
                onCancel = { stopGameMode(appCtx) }
            ),
            durationMs = 3000L
        )
    }

    @Synchronized
    fun stopGameMode(ctx: Context) {
        val snap = snapshot ?: return
        snapshot = null
        val appCtx = ctx.applicationContext

        if (snap.hadPolicyAccess) {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            runCatching {
                snap.priorPolicy?.let { nm?.notificationPolicy = it }
                nm?.setInterruptionFilter(snap.priorInterruptionFilter)
            }
        }
        if (snap.hadWriteSettings) {
            val cr = appCtx.contentResolver
            runCatching {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, snap.priorBrightnessMode)
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, snap.priorBrightness)
                Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, snap.priorAccelRotation)
                Settings.System.putInt(cr, Settings.System.USER_ROTATION, snap.priorUserRotation)
            }
        }
        if (snap.usedPowerAccess) {
            tryPowerAccessGameMode(snap.pkg, enable = false)
        }

        _activeGamePkg.value = null
        _activeGameLabel.value = null
        _activeRoute.value = "Idle"
        _bannerUntilMs.value = 0L

        if (DynamicBarLiveSignals.systemTransientCard.value?.id?.startsWith("game_mode_") == true) {
            DynamicBarLiveSignals.systemTransientCard.value = null
        }

        xArenaRef?.let { engine ->
            engine.endGamingSession()
            if (!engine.esportsModeActive) {
                engine.applyGamingDnd(false)
            }
        }
    }

    private fun cleanupBackgroundProcesses(ctx: Context, keepPkg: String) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        runCatching {
            val pm = ctx.packageManager
            val installed = pm.getInstalledApplications(0)
            installed.forEach { info ->
                val p = info.packageName
                if (p != ctx.packageName && p != keepPkg && (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0) {
                    am.killBackgroundProcesses(p)
                }
            }
        }
    }

    private fun tryPowerAccessGameMode(pkg: String, enable: Boolean): Boolean {
        val cmd = if (enable) "cmd game mode performance $pkg" else "cmd game mode standard $pkg"
        return runCatching {
            val shizukuCls = Class.forName("rikka.shizuku.Shizuku")
            val pingMethod = shizukuCls.getMethod("pingBinder")
            val alive = pingMethod.invoke(null) as? Boolean ?: false
            if (!alive) return false
            val checkPerm = shizukuCls.getMethod("checkSelfPermission")
            val granted = (checkPerm.invoke(null) as? Int) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
            val newProcess = shizukuCls.getMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            val proc = newProcess.invoke(null, arrayOf("sh", "-c", cmd), null, null) as java.lang.Process
            proc.waitFor() == 0
        }.getOrDefault(false)
    }
}

@Composable
fun DetectedGamesDialog(
    apps: List<AppEntry>,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val detected by XosGameRadar.detectedGames.collectAsState()
    val allResults by XosGameRadar.results.collectAsState()
    val scanning by XosGameRadar.scanning.collectAsState()
    val globalAuto by XosGameRadar.globalAutoGameMode.collectAsState()
    val showHud by XosGameRadar.showHudInAutoMode.collectAsState()
    val activePkg by GameModeController.activeGamePkg.collectAsState()
    val activeRoute by GameModeController.activeRoute.collectAsState()

    var showPrefixEditor by remember { mutableStateOf(false) }
    var prefixInput by remember { mutableStateOf(XosGameRadar.getKnownPrefixes(ctx).joinToString(", ")) }
    var jsonUrl by remember { mutableStateOf(XosGameRadar.getKnownPrefixesUrl(ctx)) }
    var urlStatus by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .liquidGlass(LiquidGlassManager.activeConfig.forDarkHud(), RoundedCornerShape(24.dp))
                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .padding(18.dp)
                .testTag("detected_games_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Radar, contentDescription = "Game Radar", tint = Color(0xFF38BDF8))
                    Column {
                        Text("Game Radar", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (activePkg != null) "Active: $activePkg ($activeRoute)" else "${detected.size} games detected",
                            color = Color(0xFF38BDF8),
                            fontSize = 11.sp
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = { XosGameRadar.scheduleScan(ctx, apps, forceRescan = true) },
                        modifier = Modifier.size(34.dp).testTag("game_radar_rescan_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan games", tint = Color.White)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).testTag("game_radar_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Automatic Game Mode", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Auto DND, brightness/rotation lock & cleanup on launch", color = Color.White.copy(0.65f), fontSize = 11.sp)
                }
                Switch(
                    checked = globalAuto,
                    onCheckedChange = { XosGameRadar.setGlobalAutoGameMode(ctx, it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8)),
                    modifier = Modifier.testTag("game_radar_global_auto_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Show XArena HUD in Game Mode", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("Show floating ping, battery & temp monitor", color = Color.White.copy(0.65f), fontSize = 11.sp)
                }
                Switch(
                    checked = showHud,
                    onCheckedChange = { XosGameRadar.setShowHudInAutoMode(ctx, it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (scanning) "Scanning packages..." else "Detected Games",
                    color = Color.White.copy(0.85f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { showPrefixEditor = !showPrefixEditor }) {
                    Text(if (showPrefixEditor) "Hide Prefix List" else "Known Prefixes / JSON URL", color = Color(0xFF38BDF8), fontSize = 11.5.sp)
                }
            }

            if (showPrefixEditor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = prefixInput,
                        onValueChange = { prefixInput = it },
                        label = { Text("Package prefixes (comma separated)", fontSize = 11.sp) },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = jsonUrl,
                        onValueChange = { jsonUrl = it },
                        label = { Text("JSON URL for updates (optional)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val list = prefixInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                XosGameRadar.saveKnownPrefixes(ctx, list)
                                XosGameRadar.scheduleScan(ctx, apps, forceRescan = true)
                                urlStatus = "Saved ${list.size} prefixes & rescanning."
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                        ) {
                            Text("Save", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    urlStatus = "Fetching..."
                                    val res = XosGameRadar.updateKnownPrefixesFromUrl(ctx, jsonUrl)
                                    res.onSuccess { count ->
                                        prefixInput = XosGameRadar.getKnownPrefixes(ctx).joinToString(", ")
                                        XosGameRadar.scheduleScan(ctx, apps, forceRescan = true)
                                        urlStatus = "Loaded $count prefixes."
                                    }.onFailure { err ->
                                        urlStatus = "Failed: ${err.message}"
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B))
                        ) {
                            Text("Fetch JSON", fontSize = 12.sp)
                        }
                    }
                    urlStatus?.let { Text(it, color = Color(0xFF38BDF8), fontSize = 11.sp) }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val sorted = allResults.values.sortedWith(
                    compareByDescending<GameRadarResult> { it.isGame }
                        .thenByDescending { it.confidence.ordinal }
                        .thenBy { it.label.lowercase() }
                )
                items(sorted, key = { it.pkg }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = if (item.isGame) 0.10f else 0.04f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (item.isGame) Color(0xFF38BDF8).copy(0.22f) else Color.White.copy(0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.SportsEsports,
                                contentDescription = item.label,
                                tint = if (item.isGame) Color(0xFF38BDF8) else Color.White.copy(0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = item.label,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.isGame) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                when (item.confidence) {
                                                    GameConfidence.HIGH -> Color(0xFF10B981).copy(0.28f)
                                                    GameConfidence.MEDIUM -> Color(0xFFF59E0B).copy(0.28f)
                                                    GameConfidence.MANUAL -> Color(0xFF38BDF8).copy(0.28f)
                                                    GameConfidence.NONE -> Color.Transparent
                                                }
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = item.confidence.label,
                                            color = Color.White,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            val sigText = (item.strongSignals + item.weakSignals).joinToString(" • ").ifBlank { item.pkg }
                            Text(
                                text = sigText,
                                color = Color.White.copy(0.6f),
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.isGame) {
                            Switch(
                                checked = item.autoModeEnabled,
                                onCheckedChange = { XosGameRadar.setPerGameAutoMode(ctx, item.pkg, it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF10B981))
                            )
                        }
                        Text(
                            text = if (item.isGame) "Not Game" else "Mark Game",
                            color = if (item.isGame) Color(0xFFFCA5A5) else Color(0xFF38BDF8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val nextOv = if (item.isGame) GameOverride.FORCE_NOT_GAME else GameOverride.FORCE_GAME
                                    XosGameRadar.setOverride(ctx, item.pkg, item.label, nextOv)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("game_radar_toggle_${item.pkg}")
                        )
                    }
                }
            }
        }
    }
}
