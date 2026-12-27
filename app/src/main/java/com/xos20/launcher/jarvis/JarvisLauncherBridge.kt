package com.xos20.launcher.jarvis

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import com.example.R
import com.xos20.launcher.AppEntry
import com.xos20.launcher.AppRepo
import com.xos20.launcher.Cfg
import com.xos20.launcher.DepthMode
import com.xos20.launcher.DynamicBarPrefs
import com.xos20.launcher.HomeItem
import com.xos20.launcher.HomeState
import com.xos20.launcher.IT
import com.xos20.launcher.WallpaperStore
import com.xos20.launcher.WallpaperTarget
import com.xos20.launcher.XosDepthEngine
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.Locale
import kotlin.math.max

/**
 * Thread-safe bridge connecting Jarvis launcher tools to live XOS 2.0 state (Cfg, HomeState,
 * XosDepthEngine, AppRepo, LiquidGlassManager) while dispatching Compose state mutations on Main.
 */
object JarvisLauncherBridge {
    private var cfgRef: WeakReference<Cfg>? = null
    private var homeRef: WeakReference<HomeState>? = null
    private var depthRef: WeakReference<XosDepthEngine>? = null
    private var appRepoRef: WeakReference<AppRepo>? = null
    private var openWallpaperSheet: (() -> Unit)? = null
    private var openGlassStudio: (() -> Unit)? = null

    fun register(
        cfg: Cfg,
        home: HomeState,
        depthEngine: XosDepthEngine,
        appRepo: AppRepo,
        onOpenWallpaperSheet: () -> Unit = {},
        onOpenGlassStudio: () -> Unit = {}
    ) {
        cfgRef = WeakReference(cfg)
        homeRef = WeakReference(home)
        depthRef = WeakReference(depthEngine)
        appRepoRef = WeakReference(appRepo)
        openWallpaperSheet = onOpenWallpaperSheet
        openGlassStudio = onOpenGlassStudio
    }

    suspend fun setGlassPreset(
        context: Context,
        presetQuery: String?,
        slotQuery: String? = null
    ): Pair<JarvisToolExecution, ToolUndoHook?> = withContext(Dispatchers.Main.immediate) {
        LiquidGlassManager.init(context)
        val prevIdx = LiquidGlassManager.activePresetIndex
        val q = presetQuery.orEmpty().trim().lowercase(Locale.US)
        if (q == "studio" || q == "open") {
            openGlassStudio?.invoke()
            return@withContext JarvisToolExecution("set_glass", "Opened Liquid Glass Studio", "Launched interactive Liquid Glass Studio.", true) to null
        }

        val matchedIdx = when {
            q.isBlank() -> LiquidGlassPresets.DEFAULT_PRESET_INDEX
            q.contains("pixel") || q.contains("material") || q.contains("expressive") -> 1
            q.contains("ios") || q.contains("original") -> 0
            else -> LiquidGlassPresets.all.indexOfFirst { (name, _) ->
                name.lowercase(Locale.US).contains(q)
            }.takeIf { it >= 0 } ?: LiquidGlassPresets.DEFAULT_PRESET_INDEX
        }.coerceIn(0, LiquidGlassPresets.all.lastIndex)
        val (presetName, presetCfg) = LiquidGlassPresets.all[matchedIdx]

        val slot = slotQuery?.trim()?.takeIf { it.isNotBlank() }?.let { sq ->
            GlassSlot.entries.firstOrNull {
                it.name.equals(sq, true) || it.label.equals(sq, true)
            }
        }

        val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        if (slot != null) {
            LiquidGlassManager.updateSlotConfig(slot, slot.defaultConfig(presetCfg), sp)
        } else {
            LiquidGlassManager.updateConfig(
                config = presetCfg,
                presetIndex = matchedIdx,
                sp = sp,
                syncAllStandardSlots = true,
                forceSyncSlots = true
            )
        }

        val safePrevIdx = prevIdx.coerceIn(0, LiquidGlassPresets.all.lastIndex)
        val undo = ToolUndoHook("Restore ${LiquidGlassPresets.all[safePrevIdx].first}") {
            withContext(Dispatchers.Main.immediate) {
                val prevCfg = LiquidGlassPresets.all[safePrevIdx].second
                LiquidGlassManager.updateConfig(
                    config = prevCfg,
                    presetIndex = safePrevIdx,
                    sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE),
                    syncAllStandardSlots = true,
                    forceSyncSlots = true
                )
                "Restored glass preset to ${LiquidGlassPresets.all[safePrevIdx].first}"
            }
        }

        val targetDesc = slot?.let { "${it.label} slot" } ?: "all launcher glass slots"
        JarvisToolExecution(
            tool = "set_glass",
            summary = "Applied $presetName",
            details = "Updated $targetDesc to '$presetName'.",
            success = true,
            undoLabel = undo.label
        ) to undo
    }

    suspend fun setIconStyle(styleQuery: String): Pair<JarvisToolExecution, ToolUndoHook?> =
        withContext(Dispatchers.Main.immediate) {
            val cfg = cfgRef?.get()
                ?: return@withContext JarvisToolExecution("set_icon_style", "Launcher config unavailable", "Open launcher home first.", false) to null
            val prev = cfg.iconStyle.v
            val q = styleQuery.lowercase(Locale.US)
            val next = when {
                q.contains("clear") || q == "2" -> 2
                q.contains("tint") || q.contains("glass") || q == "1" -> 1
                else -> 0
            }
            val label = when (next) {
                1 -> "iOS Glass Tinted"
                2 -> "iOS Glass Clear"
                else -> "Voidy Glossy"
            }
            cfg.iconStyle.set(next)
            val undo = ToolUndoHook("Revert Icon Style") {
                withContext(Dispatchers.Main.immediate) {
                    cfg.iconStyle.set(prev)
                    "Reverted icon style."
                }
            }
            JarvisToolExecution("set_icon_style", "Icon style: $label", "Set icon appearance to $label.", true, undoLabel = undo.label) to undo
        }

    suspend fun changeWallpaper(context: Context, styleQuery: String, target: String = "both"): JarvisToolExecution =
        withContext(Dispatchers.Main.immediate) {
            val q = styleQuery.trim().lowercase(Locale.US)
            if (q.isBlank() || q == "pick" || q == "gallery") {
                openWallpaperSheet?.invoke()
                return@withContext JarvisToolExecution("change_wallpaper", "Opened Wallpaper Picker", "Select a photo or preset wallpaper.", true)
            }
            val wpTarget = when (target.lowercase(Locale.US)) {
                "home" -> WallpaperTarget.HOME
                "lock" -> WallpaperTarget.LOCK
                else -> WallpaperTarget.BOTH
            }
            val (resId, tag, label) = when {
                q.contains("white") -> Triple(R.drawable.img_bugatti_white_wp, "bugatti_white", "Bugatti White")
                q.contains("giyu") || q.contains("anime") -> Triple(R.drawable.wp_giyu_overlook, "giyu", "Giyu Depth")
                q.contains("tanjiro") -> Triple(R.drawable.wp_tanjiro_clean, "tanjiro", "Tanjiro Clean")
                q.contains("aurora") || q.contains("nebula") || q.contains("space") -> Triple(R.drawable.wp_aurora_nebula, "aurora", "Aurora Nebula")
                else -> Triple(R.drawable.wp_bugatti_bolide_default, "bugatti_bolide", "Bugatti Bolide")
            }
            val bmp = BitmapFactory.decodeResource(context.resources, resId)
                ?: return@withContext JarvisToolExecution("change_wallpaper", "Wallpaper resource missing", "Could not decode $label.", false)
            WallpaperStore.saveBitmap(context, bmp, wpTarget, tag)
            cfgRef?.get()?.let { it.wallVer.set(it.wallVer.v + 1) }
            JarvisToolExecution("change_wallpaper", "Wallpaper: $label", "Applied '$label' to ${wpTarget.name.lowercase(Locale.US)}.", true)
        }

    suspend fun addWidget(widgetQuery: String): Pair<JarvisToolExecution, ToolUndoHook?> =
        withContext(Dispatchers.Main.immediate) {
            val home = homeRef?.get()
                ?: return@withContext JarvisToolExecution("add_widget", "Home grid unavailable", "Open home screen first.", false) to null
            val q = widgetQuery.lowercase(Locale.US)
            val (type, w, h, label) = when {
                q.contains("weather") -> listOf("weather", 2, 2, "Weather 2x2")
                q.contains("clock") -> listOf("clock", 2, 2, "Clock 2x2")
                q.contains("battery") -> listOf("battery", 2, 2, "Battery 2x2")
                q.contains("music") || q.contains("media") -> listOf("music", 4, 2, "Music 4x2")
                q.contains("note") || q.contains("reminder") -> listOf("notes", 2, 2, "Notes 2x2")
                q.contains("calendar") -> listOf("calendar", 2, 2, "Calendar 2x2")
                q.contains("jarvis") || q.contains("ai") -> listOf("ai", 4, 2, "Jarvis Quick 4x2")
                else -> listOf("smart_stack", 4, 2, "Smart Stack 4x2")
            }
            val t = type as String
            val ok = home.addWidget(t, w as Int, h as Int, 0)
            if (!ok) {
                return@withContext JarvisToolExecution("add_widget", "No grid space left", "Could not fit $label widget.", false) to null
            }
            val addedId = home.items.lastOrNull { it.type == IT.WIDGET && it.data == t }?.id
            val undo = addedId?.let { id ->
                ToolUndoHook("Remove $label") {
                    withContext(Dispatchers.Main.immediate) {
                        home.removeFromHome(id)
                        "Removed $label widget."
                    }
                }
            }
            JarvisToolExecution("add_widget", "Added $label", "Placed widget on home grid.", true, undoLabel = undo?.label) to undo
        }

    suspend fun createFolder(title: String, appNames: List<String>): Pair<JarvisToolExecution, ToolUndoHook?> =
        withContext(Dispatchers.Main.immediate) {
            val home = homeRef?.get()
                ?: return@withContext JarvisToolExecution("create_folder", "Home grid unavailable", "Return to home screen first.", false) to null
            val allApps = appRepoRef?.get()?.apps?.value.orEmpty()
            val matchedKeys = appNames.mapNotNull { query ->
                val clean = query.trim().lowercase(Locale.US)
                if (clean.isEmpty()) return@mapNotNull null
                val app: AppEntry? = allApps.maxByOrNull { a ->
                    JarvisToolExecutor.fuzzyScore(clean, a.label)
                }?.takeIf { JarvisToolExecutor.fuzzyScore(clean, it.label) >= 0.45f }
                app?.let { if (it.pkg == "com.xos20.launcher" || it.pkg == com.xos20.launcher.OWN) it.id else it.pkg }
            }.distinct()

            val folderName = title.trim().ifBlank { "Jarvis Folder" }
            val spot = home.free(1, 1) ?: run {
                if (home.pages < 8) {
                    home.pages++
                    Triple(home.pages - 1, 0, 0)
                } else null
            } ?: return@withContext JarvisToolExecution("create_folder", "Home full", "No room on any home page.", false) to null

            val folderId = "f:${System.nanoTime()}"
            home.items.add(
                HomeItem(
                    id = folderId,
                    type = IT.FOLDER,
                    page = spot.first,
                    col = spot.second,
                    row = spot.third,
                    w = 1,
                    h = 1,
                    data = folderName,
                    kids = matchedKeys
                )
            )
            home.save()
            val undo = ToolUndoHook("Delete '$folderName'") {
                withContext(Dispatchers.Main.immediate) {
                    home.removeFromHome(folderId)
                    "Removed folder '$folderName'."
                }
            }
            JarvisToolExecution(
                "create_folder",
                "Created '$folderName'",
                "Folder created on page ${spot.first + 1} with ${matchedKeys.size} app(s).",
                true,
                undoLabel = undo.label
            ) to undo
        }

    suspend fun hideApp(appName: String, shouldHide: Boolean): Pair<JarvisToolExecution, ToolUndoHook?> =
        withContext(Dispatchers.Main.immediate) {
            val cfg = cfgRef?.get()
                ?: return@withContext JarvisToolExecution("hide_app", "Launcher config unavailable", "Open home screen first.", false) to null
            val allApps = appRepoRef?.get()?.apps?.value.orEmpty()
            val best = allApps.maxByOrNull { JarvisToolExecutor.fuzzyScore(appName, it.label) }
            val score = best?.let { JarvisToolExecutor.fuzzyScore(appName, it.label) } ?: 0f
            if (best == null || score < 0.45f) {
                return@withContext JarvisToolExecution("hide_app", "App '$appName' not found", "Could not find matching app.", false) to null
            }
            val key = cfg.keyFor(best)
            val currentlyHidden = cfg.isEntryHidden(best)
            if (currentlyHidden != shouldHide) {
                cfg.toggleHideApp(key)
            }
            val undo = ToolUndoHook(if (shouldHide) "Unhide ${best.label}" else "Hide ${best.label}") {
                withContext(Dispatchers.Main.immediate) {
                    if (cfg.isEntryHidden(best) != currentlyHidden) cfg.toggleHideApp(key)
                    "Restored visibility for ${best.label}."
                }
            }
            JarvisToolExecution(
                "hide_app",
                if (shouldHide) "Hid ${best.label}" else "Unhid ${best.label}",
                "Updated hidden apps list for ${best.label}.",
                true,
                undoLabel = undo.label
            ) to undo
        }

    fun setDynamicBarSettings(
        context: Context,
        enabled: Boolean? = null,
        alwaysShow: Boolean? = null,
        cutoutReveal: Boolean? = null
    ): JarvisToolExecution {
        enabled?.let { DynamicBarPrefs.setEnabled(context, it) }
        alwaysShow?.let { DynamicBarPrefs.setAlwaysShowEnabled(context, it) }
        cutoutReveal?.let { DynamicBarPrefs.setCutoutRevealEnabled(context, it) }
        return JarvisToolExecution(
            tool = "dynamic_bar_settings",
            summary = "Updated Dynamic Bar",
            details = "Enabled=${DynamicBarPrefs.isEnabled(context)}, AlwaysShow=${DynamicBarPrefs.alwaysShowEnabled(context)}, CutoutReveal=${DynamicBarPrefs.cutoutRevealEnabled(context)}",
            success = true
        )
    }

    suspend fun setDepthEffect(
        enabled: Boolean? = null,
        mode: String? = null,
        parallax: Boolean? = null
    ): JarvisToolExecution = withContext(Dispatchers.Main.immediate) {
        val cfg = cfgRef?.get()
        val engine = depthRef?.get()
        enabled?.let { cfg?.depth?.set(it) }
        parallax?.let { engine?.updateParallaxEnabled(it) }
        mode?.let { m ->
            val targetMode = when {
                m.contains("widget", true) || m.contains("app", true) || m.contains("full", true) -> DepthMode.FULL_UI
                m.contains("off", true) -> DepthMode.OFF
                else -> DepthMode.CLOCK_ONLY
            }
            engine?.updateDepthMode(targetMode)
            cfg?.depthMode?.set(if (targetMode == DepthMode.FULL_UI) 1 else 0)
        }
        JarvisToolExecution(
            tool = "depth_effect",
            summary = "Updated Depth Effect",
            details = "Depth=${cfg?.depth?.v ?: true}, Mode=${engine?.depthMode?.name ?: "CLOCK_ONLY"}, Parallax=${engine?.parallaxEnabled ?: true}",
            success = true
        )
    }

    fun getPerformanceReport(context: Context): JarvisToolExecution {
        val snap = LiquidGlassPerformance.snapshot()
        return JarvisToolExecution(
            tool = "performance_report",
            summary = "${snap.measuredFps} FPS • ${snap.quality.name}",
            details = "Render route: ${snap.activeRoute}\nMeasured FPS: ${snap.measuredFps} (${"%.1f".format(snap.avgFrameMs)} ms avg)\nActive glass lenses: ${snap.activeLensCount}/${snap.maxLensCap}",
            success = true
        )
    }

    fun findInstalledApps(query: String): List<AppEntry> {
        val all = appRepoRef?.get()?.apps?.value.orEmpty()
        if (query.isBlank()) return all
        return all.sortedByDescending { max(JarvisToolExecutor.fuzzyScore(query, it.label), JarvisToolExecutor.fuzzyScore(query, it.pkg)) }
    }
}
