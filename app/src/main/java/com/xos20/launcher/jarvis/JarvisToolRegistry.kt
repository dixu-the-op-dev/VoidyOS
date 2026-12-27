package com.xos20.launcher.jarvis

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.xos20.launcher.Sys
import com.xos20.launcher.XosDynamicBarAccessibilityService
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

data class JarvisRegisteredTool(
    val name: String,
    val description: String,
    val risk: ToolRisk,
    val parametersSchema: JSONObject
)

data class ToolRunOutcome(
    val execution: JarvisToolExecution,
    val undoHook: ToolUndoHook? = null
)

class JarvisToolRegistry(
    private val context: Context,
    private val aiClient: JarvisAiClient,
    private val repository: JarvisRepository
) {
    private var torchIsOn: Boolean = false

    fun registeredTools(plugins: JarvisPluginConfig): List<JarvisRegisteredTool> = buildList {
        if (plugins.appLauncher) {
            add(
                tool(
                    "open_app",
                    "Launch an installed Android app or built-in Voidy OS app by name.",
                    ToolRisk.LOW,
                    obj("app_name" to strProp("App label or package name, e.g. Spotify"))
                )
            )
            add(
                tool(
                    "open_app_info",
                    "Open Android App Info settings page for an installed app.",
                    ToolRisk.LOW,
                    obj("app_name" to strProp("App name"))
                )
            )
            add(
                tool(
                    "uninstall_app",
                    "Prompt user to uninstall an app (requires user confirmation).",
                    ToolRisk.HIGH,
                    obj("app_name" to strProp("App name to uninstall"))
                )
            )
        }
        if (plugins.webBrowser) {
            add(tool("open_url", "Open a website URL or deep link in browser (use youtube_control for YouTube playback/search).", ToolRisk.LOW, obj("url" to strProp("HTTP/HTTPS URL"))))
            add(
                tool(
                    "youtube_control",
                    "Search YouTube, parse YouTube URLs/IDs, rank candidates, and play/open videos safely with verification.",
                    ToolRisk.MEDIUM,
                    obj(
                        "query_or_url" to strProp("YouTube URL, video ID, or search query"),
                        "action" to strProp("'play', 'search', or 'open'"),
                        "channel_hint" to strProp("Optional creator/channel name"),
                        "confirmed_video_id" to strProp("Optional pre-resolved 11-char video ID")
                    )
                )
            )
            add(tool("web_search", "Search live web snippets (DuckDuckGo & Wikipedia) without leaving Jarvis.", ToolRisk.LOW, obj("query" to strProp("Search query"))))
            add(tool("fetch_url", "Download and summarize readable text from a webpage URL.", ToolRisk.LOW, obj("url" to strProp("HTTP/HTTPS URL"))))
        }
        add(tool("get_weather", "Get live temperature, condition, wind and humidity for a city.", ToolRisk.LOW, obj("city" to strProp("City name or 'auto'"))))
        add(tool("calculate", "Evaluate an arithmetic or scientific math expression.", ToolRisk.LOW, obj("expression" to strProp("Math expression e.g. (128*4)+sqrt(81)"))))
        add(
            tool(
                "convert_units",
                "Convert between length, mass, temperature, and digital storage units.",
                ToolRisk.LOW,
                obj("value" to numProp("Numeric value"), "from_unit" to strProp("Source unit"), "to_unit" to strProp("Target unit"))
            )
        )
        add(tool("define_word", "Look up dictionary definitions and phonetics for an English word.", ToolRisk.LOW, obj("word" to strProp("English word"))))
        add(tool("world_time", "Get current local or world timezone date and time.", ToolRisk.LOW, obj("zone" to strProp("City or IANA zone, e.g. Tokyo"))))
        add(tool("device_status", "Read live battery percentage, temperature, RAM, storage, and radio states.", ToolRisk.LOW, obj()))

        // Device Controls
        add(tool("toggle_wifi", "Open Wi-Fi quick toggle panel or settings.", ToolRisk.MEDIUM, obj("enabled" to boolProp("Target state"))))
        add(tool("toggle_bluetooth", "Open Bluetooth settings/panel or toggle state.", ToolRisk.MEDIUM, obj("enabled" to boolProp("Target state"))))
        add(tool("toggle_flashlight", "Turn camera flashlight torch ON or OFF.", ToolRisk.MEDIUM, obj("enabled" to boolProp("true for ON, false for OFF"))))
        add(tool("toggle_dnd", "Enable or disable Do Not Disturb mode.", ToolRisk.MEDIUM, obj("enabled" to boolProp("true for DND ON"))))
        add(tool("toggle_auto_rotate", "Toggle screen auto-rotation.", ToolRisk.MEDIUM, obj("enabled" to boolProp("true for auto-rotate"))))
        add(tool("toggle_silent_mode", "Toggle silent/vibrate vs normal ringer mode.", ToolRisk.MEDIUM, obj("enabled" to boolProp("true for silent/vibrate"))))
        add(tool("set_volume", "Adjust media, ring, or alarm audio volume percentage (0-100).", ToolRisk.MEDIUM, obj("stream" to strProp("media, ring, alarm, or notification"), "percent" to numProp("0 to 100"))))
        add(tool("set_brightness", "Adjust screen brightness percentage (5-100).", ToolRisk.MEDIUM, obj("percent" to numProp("5 to 100"))))
        add(tool("lock_screen", "Lock the device screen via Accessibility Service.", ToolRisk.HIGH, obj()))

        // Communication (HIGH risk gated!)
        add(
            tool(
                "call_contact",
                "Place a phone call to a contact or phone number (disambiguates if multiple numbers exist).",
                ToolRisk.HIGH,
                obj(
                    "target" to strProp("Contact name or phone number"),
                    "number_type" to strProp("Optional phone label e.g. mobile, work, home")
                )
            )
        )
        add(
            tool(
                "send_whatsapp",
                "Send or draft a WhatsApp message to a contact or E.164 phone number.",
                ToolRisk.HIGH,
                obj(
                    "recipient" to strProp("Contact name or phone number"),
                    "message" to strProp("WhatsApp message body"),
                    "country_code" to strProp("Optional calling code e.g. +91 or +1")
                )
            )
        )
        add(
            tool(
                "call_whatsapp",
                "Initiate a WhatsApp voice or video call to a contact or phone number.",
                ToolRisk.HIGH,
                obj(
                    "recipient" to strProp("Contact name or phone number"),
                    "video" to boolProp("true for WhatsApp video call, false for voice call")
                )
            )
        )
        add(tool("send_sms", "Open SMS composer addressed to a contact/number with body text.", ToolRisk.HIGH, obj("recipient" to strProp("Contact name or phone number"), "message" to strProp("SMS message text"))))

        // Productivity & Notes
        add(tool("set_alarm", "Set an alarm at HH:mm (24h or am/pm).", ToolRisk.LOW, obj("time" to strProp("Time e.g. 07:30 or 7:45 pm"), "label" to strProp("Alarm label"))))
        add(tool("set_timer", "Start a countdown timer for duration e.g. '5 min' or '90s'.", ToolRisk.LOW, obj("duration" to strProp("Duration e.g. 5 min"), "label" to strProp("Timer label"))))
        add(tool("add_calendar_event", "Open Calendar pre-filled with a new event.", ToolRisk.MEDIUM, obj("title" to strProp("Event title"), "description" to strProp("Notes"))))
        add(tool("create_note", "Save a note or reminder directly into Voidy Notes.", ToolRisk.LOW, obj("title" to strProp("Note or reminder text"), "category" to strProp("General, Work, Urgent, Ideas"))))
        add(tool("list_notes", "List saved Voidy Notes & Reminders.", ToolRisk.LOW, obj()))

        // Media & Navigation
        add(tool("media_control", "Control active media playback: play, pause, toggle, next, or previous.", ToolRisk.LOW, obj("action" to strProp("play, pause, toggle, next, previous"))))
        add(tool("navigate_to", "Start map directions to a destination address or place.", ToolRisk.LOW, obj("destination" to strProp("Place or address"))))

        // Screen Intelligence & Files
        add(tool("read_screen", "Read visible text on screen via Accessibility Service.", ToolRisk.LOW, obj()))
        add(tool("take_screenshot", "Capture a device screenshot via Accessibility Service.", ToolRisk.MEDIUM, obj()))
        add(tool("read_clipboard", "Read current clipboard text.", ToolRisk.LOW, obj()))
        add(tool("write_clipboard", "Copy text onto system clipboard.", ToolRisk.LOW, obj("text" to strProp("Text to copy"))))
        add(tool("search_files", "Search recent files or documents via MediaStore.", ToolRisk.LOW, obj("query" to strProp("Filename keyword"))))

        // Launcher Control
        add(tool("set_glass", "Change Voidy OS Liquid Glass preset or slot (e.g. 'IOS Original', 'Frosted Glass', or 'studio').", ToolRisk.MEDIUM, obj("preset" to strProp("Preset name or 'studio'"), "slot" to strProp("Optional slot e.g. Dock, Cards"))))
        add(tool("change_wallpaper", "Apply a built-in wallpaper ('bugatti', 'white', 'giyu', 'aurora') or open picker ('pick').", ToolRisk.MEDIUM, obj("style" to strProp("Wallpaper preset or 'pick'"), "target" to strProp("home, lock, or both"))))
        add(tool("set_icon_style", "Change app icon style: 'Voidy Glossy', 'iOS Tinted', or 'iOS Clear'.", ToolRisk.MEDIUM, obj("style" to strProp("glossy, tinted, or clear"))))
        add(tool("add_widget", "Place a Voidy OS widget on home screen (weather, clock, battery, music, notes, jarvis).", ToolRisk.MEDIUM, obj("widget" to strProp("Widget type"))))
        add(tool("create_folder", "Create a home screen app folder with apps.", ToolRisk.MEDIUM, obj("title" to strProp("Folder name"), "apps" to strProp("Comma-separated app names"))))
        add(tool("hide_app", "Hide or unhide an app in Voidy OS app drawer.", ToolRisk.MEDIUM, obj("app_name" to strProp("App name"), "hide" to boolProp("true to hide, false to unhide"))))
        add(tool("dynamic_bar_settings", "Toggle Voidy OS Dynamic Island options.", ToolRisk.MEDIUM, obj("enabled" to boolProp("Enable Dynamic Island"), "always_show" to boolProp("Always show capsule"))))
        add(tool("depth_effect", "Configure Wallpaper Depth Effect & Parallax.", ToolRisk.MEDIUM, obj("enabled" to boolProp("Enable depth"), "mode" to strProp("clock_only, widgets_apps, or off"), "parallax" to boolProp("Enable parallax"))))
        add(tool("performance_report", "Inspect live FPS, frame time, and Liquid Glass GPU tier.", ToolRisk.LOW, obj()))

        // Memory & Routines
        add(tool("remember_fact", "Persist a personal preference or fact to long-term Jarvis memory.", ToolRisk.LOW, obj("key" to strProp("Fact key"), "value" to strProp("Fact value"), "category" to strProp("Category"))))
        add(tool("recall_memories", "Search or list saved Jarvis memories.", ToolRisk.LOW, obj("query" to strProp("Optional keyword"))))
        add(tool("run_protocol", "Execute a saved Stark protocol/routine such as Goodnight, Morning Brief, Focus, or Gaming.", ToolRisk.MEDIUM, obj("name" to strProp("Protocol name"))))
        add(tool("schedule_protocol", "Schedule a daily routine protocol at a specific hour and minute.", ToolRisk.MEDIUM, obj("name" to strProp("Protocol name"), "hour" to numProp("0-23"), "minute" to numProp("0-59"))))

        // Creative Bridges
        if (plugins.imageGen) {
            add(tool("generate_image", "Generate an image with Gemini/Imagen and display inline.", ToolRisk.LOW, obj("prompt" to strProp("Visual description"), "aspect_ratio" to strProp("1:1, 16:9, 9:16"))))
        }
        if (plugins.ffmpegVideo) {
            add(tool("run_ffmpeg", "Open FFmpeg Video Studio with an FFmpeg command.", ToolRisk.LOW, obj("command" to strProp("FFmpeg command"), "input_uri" to strProp("Optional input URI"))))
        }
        // Legacy compatibility tool name
        add(tool("system_action", "Legacy alarm/timer/dial/settings action.", ToolRisk.LOW, obj("type" to strProp("alarm, timer, dial, settings"), "value" to strProp("Value"))))
    }

    fun toOpenAiToolsJson(plugins: JarvisPluginConfig): JSONArray {
        val arr = JSONArray()
        registeredTools(plugins).forEach { t ->
            arr.put(
                JSONObject()
                    .put("type", "function")
                    .put(
                        "function",
                        JSONObject()
                            .put("name", t.name)
                            .put("description", t.description)
                            .put("parameters", t.parametersSchema)
                    )
            )
        }
        return arr
    }

    fun riskForTool(toolName: String, plugins: JarvisPluginConfig): ToolRisk {
        return registeredTools(plugins).firstOrNull { it.name.equals(toolName, true) }?.risk
            ?: when (toolName.lowercase(Locale.US)) {
                "call_contact", "send_sms", "send_whatsapp", "call_whatsapp", "uninstall_app", "lock_screen" -> ToolRisk.HIGH
                "toggle_wifi", "toggle_bluetooth", "toggle_flashlight", "toggle_dnd",
                "toggle_auto_rotate", "toggle_silent_mode", "set_volume", "set_brightness",
                "set_glass", "change_wallpaper", "set_icon_style", "add_widget",
                "create_folder", "hide_app", "run_protocol", "schedule_protocol",
                "youtube_control" -> ToolRisk.MEDIUM
                else -> ToolRisk.LOW
            }
    }

    fun confirmationPreview(call: JarvisToolCall): Pair<String, String> {
        val argsText = if (call.args.isEmpty()) "(no parameters)" else call.args.entries.joinToString(", ") { "${it.key}=${it.value}" }
        return when (call.tool) {
            "call_contact" -> "Place Phone Call" to "Call ${call.args["target"].orEmpty()}"
            "send_whatsapp" -> "WhatsApp Message" to "To: ${call.args["recipient"].orEmpty()}\nMessage: ${call.args["message"].orEmpty()}"
            "call_whatsapp" -> {
                val video = call.args["video"]?.toBooleanStrictOrNull() == true
                (if (video) "WhatsApp Video Call" else "WhatsApp Voice Call") to "Recipient: ${call.args["recipient"].orEmpty()}"
            }
            "send_sms" -> "Compose SMS Message" to "To: ${call.args["recipient"].orEmpty()}\nMessage: ${call.args["message"].orEmpty()}"
            "uninstall_app" -> "Uninstall Application" to "App: ${call.args["app_name"].orEmpty()}"
            "lock_screen" -> "Lock Screen" to "Lock the device display immediately."
            "youtube_control" -> {
                val vid = call.args["confirmed_video_id"].orEmpty().trim()
                val title = call.args["resolved_title"].orEmpty().trim()
                val channel = call.args["resolved_channel"].orEmpty().trim()
                val alts = call.args["alternatives_summary"].orEmpty().trim()
                val ambiguity = call.args["ambiguity_reason"].orEmpty().trim()
                val head = if (ambiguity.isNotEmpty()) "Confirm Top YouTube Match" else "Play YouTube Video"
                val body = buildString {
                    if (title.isNotEmpty()) {
                        append("\"$title\"")
                        if (channel.isNotEmpty()) append(" — $channel")
                        if (vid.isNotEmpty()) append(" [$vid]")
                    } else {
                        append("Target: ${call.args["query_or_url"].orEmpty()}")
                    }
                    if (ambiguity.isNotEmpty()) append("\nNote: $ambiguity")
                    if (alts.isNotEmpty()) append("\nOther matches:\n$alts")
                }
                head to body
            }
            else -> "Confirm ${call.tool.replace('_', ' ')}" to argsText
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun execute(
        call: JarvisToolCall,
        settings: JarvisSettingsState,
        onOpenVideoStudio: (command: String, inputUri: String?) -> Unit,
        onRunProtocolByName: (suspend (String) -> JarvisToolExecution)? = null,
        onScheduleProtocol: (suspend (String, Int, Int) -> JarvisToolExecution)? = null
    ): ToolRunOutcome {
        val legacyExecutor = JarvisToolExecutor(context, aiClient)
        return when (call.tool.lowercase(Locale.US)) {
            "open_app", "open_url", "system_action", "generate_image", "run_ffmpeg" -> {
                val exec = legacyExecutor.executeTool(call, settings, onOpenVideoStudio)
                ToolRunOutcome(exec, null)
            }
            "youtube_control" -> ToolRunOutcome(executeYouTubeControl(call, settings))
            "open_app_info" -> ToolRunOutcome(openAppInfo(call.args["app_name"].orEmpty()))
            "uninstall_app" -> ToolRunOutcome(uninstallApp(call.args["app_name"].orEmpty()))
            "web_search" -> ToolRunOutcome(JarvisInfoTools.webSearch(call.args["query"].orEmpty()))
            "fetch_url" -> ToolRunOutcome(JarvisInfoTools.fetchUrl(call.args["url"].orEmpty()))
            "get_weather" -> ToolRunOutcome(JarvisInfoTools.getWeather(call.args["city"].orEmpty()))
            "calculate" -> ToolRunOutcome(JarvisInfoTools.calculate(call.args["expression"].orEmpty()))
            "convert_units" -> {
                val v = call.args["value"]?.toDoubleOrNull() ?: 1.0
                ToolRunOutcome(JarvisInfoTools.convertUnits(v, call.args["from_unit"].orEmpty(), call.args["to_unit"].orEmpty()))
            }
            "define_word" -> ToolRunOutcome(JarvisInfoTools.defineWord(call.args["word"].orEmpty()))
            "world_time" -> ToolRunOutcome(JarvisInfoTools.worldTime(call.args["zone"].orEmpty()))
            "device_status" -> ToolRunOutcome(JarvisInfoTools.deviceStatus(context))

            "toggle_wifi" -> ToolRunOutcome(openWifiPanel())
            "toggle_bluetooth" -> ToolRunOutcome(openBluetoothPanel())
            "toggle_flashlight" -> toggleFlashlight(call.args["enabled"]?.toBooleanStrictOrNull())
            "toggle_dnd" -> toggleDnd(call.args["enabled"]?.toBooleanStrictOrNull())
            "toggle_auto_rotate" -> toggleAutoRotate(call.args["enabled"]?.toBooleanStrictOrNull())
            "toggle_silent_mode" -> toggleSilentMode(call.args["enabled"]?.toBooleanStrictOrNull())
            "set_volume" -> setVolume(call.args["stream"].orEmpty(), call.args["percent"]?.toFloatOrNull()?.roundToInt() ?: 50)
            "set_brightness" -> setBrightness(call.args["percent"]?.toFloatOrNull()?.roundToInt() ?: 60)
            "lock_screen" -> ToolRunOutcome(performLockScreen())

            "call_contact" -> ToolRunOutcome(
                callContact(call.args["target"].orEmpty(), call.args["number_type"])
            )
            "send_whatsapp" -> ToolRunOutcome(
                sendWhatsapp(
                    recipient = call.args["recipient"].orEmpty(),
                    message = call.args["message"].orEmpty(),
                    countryCodeHint = call.args["country_code"]
                )
            )
            "call_whatsapp" -> ToolRunOutcome(
                callWhatsapp(
                    recipient = call.args["recipient"].orEmpty(),
                    isVideo = call.args["video"]?.toBooleanStrictOrNull() == true
                )
            )
            "send_sms" -> ToolRunOutcome(composeSms(call.args["recipient"].orEmpty(), call.args["message"].orEmpty()))

            "set_alarm" -> ToolRunOutcome(
                legacyExecutor.executeSystemAction("alarm", call.args["time"].orEmpty().ifBlank { "07:30" })
            )
            "set_timer" -> ToolRunOutcome(
                legacyExecutor.executeSystemAction("timer", call.args["duration"].orEmpty().ifBlank { "5 min" })
            )
            "add_calendar_event" -> ToolRunOutcome(addCalendarEvent(call.args["title"].orEmpty(), call.args["description"].orEmpty()))
            "create_note" -> ToolRunOutcome(createXosNote(call.args["title"].orEmpty(), call.args["category"].orEmpty()))
            "list_notes" -> ToolRunOutcome(listXosNotes())

            "media_control" -> ToolRunOutcome(controlMedia(call.args["action"].orEmpty()))
            "navigate_to" -> ToolRunOutcome(navigateTo(call.args["destination"].orEmpty()))

            "read_screen" -> ToolRunOutcome(readScreen())
            "take_screenshot" -> ToolRunOutcome(takeScreenshot())
            "read_clipboard" -> ToolRunOutcome(readClipboard())
            "write_clipboard" -> ToolRunOutcome(writeClipboard(call.args["text"].orEmpty()))
            "search_files" -> ToolRunOutcome(searchFiles(call.args["query"].orEmpty()))

            "set_glass" -> {
                val (ex, undo) = JarvisLauncherBridge.setGlassPreset(context, call.args["preset"], call.args["slot"])
                ToolRunOutcome(ex, undo)
            }
            "change_wallpaper" -> ToolRunOutcome(
                JarvisLauncherBridge.changeWallpaper(context, call.args["style"].orEmpty(), call.args["target"].orEmpty())
            )
            "set_icon_style" -> {
                val (ex, undo) = JarvisLauncherBridge.setIconStyle(call.args["style"].orEmpty())
                ToolRunOutcome(ex, undo)
            }
            "add_widget" -> {
                val (ex, undo) = JarvisLauncherBridge.addWidget(call.args["widget"].orEmpty())
                ToolRunOutcome(ex, undo)
            }
            "create_folder" -> {
                val apps = call.args["apps"].orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val (ex, undo) = JarvisLauncherBridge.createFolder(call.args["title"].orEmpty(), apps)
                ToolRunOutcome(ex, undo)
            }
            "hide_app" -> {
                val (ex, undo) = JarvisLauncherBridge.hideApp(call.args["app_name"].orEmpty(), call.args["hide"]?.toBooleanStrictOrNull() ?: true)
                ToolRunOutcome(ex, undo)
            }
            "dynamic_bar_settings" -> ToolRunOutcome(
                JarvisLauncherBridge.setDynamicBarSettings(
                    context = context,
                    enabled = call.args["enabled"]?.toBooleanStrictOrNull(),
                    alwaysShow = call.args["always_show"]?.toBooleanStrictOrNull(),
                    cutoutReveal = call.args["cutout_reveal"]?.toBooleanStrictOrNull()
                )
            )
            "depth_effect" -> ToolRunOutcome(
                JarvisLauncherBridge.setDepthEffect(
                    enabled = call.args["enabled"]?.toBooleanStrictOrNull(),
                    mode = call.args["mode"],
                    parallax = call.args["parallax"]?.toBooleanStrictOrNull()
                )
            )
            "performance_report" -> ToolRunOutcome(JarvisLauncherBridge.getPerformanceReport(context))

            "remember_fact" -> {
                val key = call.args["key"].orEmpty().ifBlank { "fact" }
                val value = call.args["value"].orEmpty()
                if (value.isBlank()) {
                    ToolRunOutcome(JarvisToolExecution("remember_fact", "Missing value", "Provide a value to remember.", false))
                } else {
                    val saved = repository.rememberFact(key, value, call.args["category"].orEmpty().ifBlank { "general" })
                    ToolRunOutcome(JarvisToolExecution("remember_fact", "Remembered '${saved.factKey}'", saved.factValue, true))
                }
            }
            "recall_memories" -> {
                val q = call.args["query"].orEmpty().trim()
                val list = if (q.isBlank()) repository.getMemoriesOnce() else repository.searchMemories(q)
                val summary = if (list.isEmpty()) "No matching memories found." else list.take(8).joinToString("\n") { "• ${it.factKey}: ${it.factValue}" }
                ToolRunOutcome(JarvisToolExecution("recall_memories", "${list.size} memory item(s)", summary, true))
            }
            "run_protocol" -> {
                val name = call.args["name"].orEmpty()
                val res = onRunProtocolByName?.invoke(name)
                    ?: JarvisToolExecution("run_protocol", "Protocol runner unavailable", "Open Routines screen to run '$name'.", false)
                ToolRunOutcome(res)
            }
            "schedule_protocol" -> {
                val name = call.args["name"].orEmpty()
                val h = call.args["hour"]?.toFloatOrNull()?.roundToInt()?.coerceIn(0, 23) ?: 7
                val m = call.args["minute"]?.toFloatOrNull()?.roundToInt()?.coerceIn(0, 59) ?: 30
                val res = onScheduleProtocol?.invoke(name, h, m)
                    ?: JarvisToolExecution("schedule_protocol", "Scheduler unavailable", "", false)
                ToolRunOutcome(res)
            }

            else -> ToolRunOutcome(JarvisToolExecution(call.tool, "Unknown tool '${call.tool}'", "Not registered.", false))
        }
    }

    // --- Concrete Android System / Intent Implementations ---

    private fun openAppInfo(appName: String): JarvisToolExecution {
        val pkg = resolvePackage(appName) ?: return JarvisToolExecution("open_app_info", "App not found", "Could not find '$appName'.", false)
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            JarvisToolExecution("open_app_info", "Opened App Info", pkg, true)
        }.getOrElse { JarvisToolExecution("open_app_info", "Failed", it.localizedMessage ?: "Error", false) }
    }

    private fun uninstallApp(appName: String): JarvisToolExecution {
        val pkg = resolvePackage(appName) ?: return JarvisToolExecution("uninstall_app", "App not found", "Could not find '$appName'.", false)
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            JarvisToolExecution("uninstall_app", "Prompted uninstall", pkg, true)
        }.getOrElse { JarvisToolExecution("uninstall_app", "Uninstall intent failed", it.localizedMessage ?: "Error", false) }
    }

    private fun resolvePackage(appName: String): String? {
        val q = appName.trim()
        if (q.isEmpty()) return null
        val pm = context.packageManager
        val list = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL)
        return list.maxByOrNull { ri ->
            val label = ri.loadLabel(pm)?.toString().orEmpty()
            JarvisToolExecutor.fuzzyScore(q, label)
        }?.takeIf {
            JarvisToolExecutor.fuzzyScore(q, it.loadLabel(pm)?.toString().orEmpty()) >= 0.45f
        }?.activityInfo?.packageName
    }

    private fun openWifiPanel(): JarvisToolExecution {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
        return runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            JarvisToolExecution("toggle_wifi", "Opened Wi-Fi Panel", "Wi-Fi currently ${if (Sys.wifi(context)) "ON" else "OFF"}.", true)
        }.getOrElse {
            Sys.open(context, Settings.ACTION_WIFI_SETTINGS)
            JarvisToolExecution("toggle_wifi", "Opened Wi-Fi Settings", "Current state: ${Sys.wifi(context)}", true)
        }
    }

    private fun openBluetoothPanel(): JarvisToolExecution {
        return runCatching {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            JarvisToolExecution("toggle_bluetooth", "Opened Bluetooth Settings", "Bluetooth currently ${if (Sys.bt(context)) "ON" else "OFF"}.", true)
        }.getOrElse { JarvisToolExecution("toggle_bluetooth", "Bluetooth unavailable", it.localizedMessage ?: "Error", false) }
    }

    private fun toggleFlashlight(target: Boolean?): ToolRunOutcome {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ToolRunOutcome(JarvisToolExecution("toggle_flashlight", "CameraManager unavailable", "", false))
        val prev = torchIsOn
        val next = target ?: !prev
        return runCatching {
            val camId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull()
            if (camId == null) {
                return ToolRunOutcome(JarvisToolExecution("toggle_flashlight", "No flash hardware", "No camera flash detected.", false))
            }
            cm.setTorchMode(camId, next)
            torchIsOn = next
            val undo = ToolUndoHook(if (next) "Turn Flashlight Off" else "Turn Flashlight On") {
                runCatching { cm.setTorchMode(camId, prev); torchIsOn = prev }
                "Flashlight ${if (prev) "ON" else "OFF"}."
            }
            ToolRunOutcome(
                JarvisToolExecution("toggle_flashlight", "Flashlight ${if (next) "ON" else "OFF"}", "Torch set on camera $camId.", true, undoLabel = undo.label),
                undo
            )
        }.getOrElse { err ->
            ToolRunOutcome(JarvisToolExecution("toggle_flashlight", "Torch failed", err.localizedMessage ?: "Permission/hardware error", false))
        }
    }

    private fun toggleDnd(target: Boolean?): ToolRunOutcome {
        val nm = context.getSystemService(NotificationManager::class.java)
            ?: return ToolRunOutcome(JarvisToolExecution("toggle_dnd", "NotificationManager unavailable", "", false))
        if (!nm.isNotificationPolicyAccessGranted) {
            Sys.open(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            return ToolRunOutcome(JarvisToolExecution("toggle_dnd", "DND Policy Access Needed", "Opened Notification Policy Access settings.", false))
        }
        val prevFilter = nm.currentInterruptionFilter
        val nextOn = target ?: (prevFilter == NotificationManager.INTERRUPTION_FILTER_ALL)
        val nextFilter = if (nextOn) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL
        nm.setInterruptionFilter(nextFilter)
        val undo = ToolUndoHook("Revert DND") {
            runCatching { if (nm.isNotificationPolicyAccessGranted) nm.setInterruptionFilter(prevFilter) }
            "Restored DND state."
        }
        return ToolRunOutcome(
            JarvisToolExecution("toggle_dnd", "Do Not Disturb ${if (nextOn) "ON" else "OFF"}", "Updated system interruption filter.", true, undoLabel = undo.label),
            undo
        )
    }

    private fun toggleAutoRotate(target: Boolean?): ToolRunOutcome {
        if (!Settings.System.canWrite(context)) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return ToolRunOutcome(JarvisToolExecution("toggle_auto_rotate", "Modify System Settings Needed", "Opened Write Settings permission screen.", false))
        }
        val prev = Sys.rotation(context)
        val next = target ?: !prev
        Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (next) 1 else 0)
        val undo = ToolUndoHook("Revert Auto-Rotate") {
            if (Settings.System.canWrite(context)) {
                Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (prev) 1 else 0)
            }
            "Restored Auto-Rotate."
        }
        return ToolRunOutcome(JarvisToolExecution("toggle_auto_rotate", "Auto-Rotate ${if (next) "ON" else "OFF"}", "Updated system rotation.", true, undoLabel = undo.label), undo)
    }

    private fun toggleSilentMode(target: Boolean?): ToolRunOutcome {
        val am = context.getSystemService(AudioManager::class.java)
            ?: return ToolRunOutcome(JarvisToolExecution("toggle_silent_mode", "AudioManager unavailable", "", false))
        val prevMode = am.ringerMode
        val nextSilent = target ?: (prevMode == AudioManager.RINGER_MODE_NORMAL)
        val nextMode = if (nextSilent) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
        return runCatching {
            am.ringerMode = nextMode
            val undo = ToolUndoHook("Revert Ringer Mode") {
                runCatching { am.ringerMode = prevMode }
                "Restored ringer mode."
            }
            ToolRunOutcome(JarvisToolExecution("toggle_silent_mode", if (nextSilent) "Silent/Vibrate ON" else "Ringer Normal", "Audio ringer updated.", true, undoLabel = undo.label), undo)
        }.getOrElse {
            ToolRunOutcome(JarvisToolExecution("toggle_silent_mode", "DND Permission Required", "Grant Notification Policy Access to toggle silent mode.", false))
        }
    }

    private fun setVolume(streamName: String, percent: Int): ToolRunOutcome {
        val am = context.getSystemService(AudioManager::class.java)
            ?: return ToolRunOutcome(JarvisToolExecution("set_volume", "AudioManager unavailable", "", false))
        val clamped = percent.coerceIn(0, 100)
        val stream = when (streamName.lowercase(Locale.US)) {
            "ring", "ringer" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            "notif", "notification" -> AudioManager.STREAM_NOTIFICATION
            else -> AudioManager.STREAM_MUSIC
        }
        val prevIdx = am.getStreamVolume(stream)
        val maxVol = am.getStreamMaxVolume(stream).coerceAtLeast(1)
        val targetIdx = ((clamped / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
        return runCatching {
            am.setStreamVolume(stream, targetIdx, AudioManager.FLAG_SHOW_UI)
            val undo = ToolUndoHook("Restore Volume") {
                runCatching { am.setStreamVolume(stream, prevIdx, 0) }
                "Restored volume to $prevIdx/$maxVol."
            }
            ToolRunOutcome(JarvisToolExecution("set_volume", "Volume ${clamped}%", "Set ${streamName.ifBlank { "media" }} stream to $targetIdx/$maxVol.", true, undoLabel = undo.label), undo)
        }.getOrElse { err ->
            ToolRunOutcome(JarvisToolExecution("set_volume", "Volume change failed", err.localizedMessage ?: "Policy restricted", false))
        }
    }

    private fun setBrightness(percent: Int): ToolRunOutcome {
        val clamped = percent.coerceIn(5, 100)
        if (!Settings.System.canWrite(context)) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return ToolRunOutcome(JarvisToolExecution("set_brightness", "Modify System Settings Needed", "Opened Write Settings permission screen.", false))
        }
        val prev = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        val next = ((clamped / 100f) * 255f).roundToInt().coerceIn(10, 255)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, next)
        val undo = ToolUndoHook("Restore Brightness") {
            if (Settings.System.canWrite(context)) {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, prev)
            }
            "Restored screen brightness."
        }
        return ToolRunOutcome(JarvisToolExecution("set_brightness", "Brightness $clamped%", "System brightness set to $next/255.", true, undoLabel = undo.label), undo)
    }

    private fun performLockScreen(): JarvisToolExecution {
        val ok = XosDynamicBarAccessibilityService.performLockScreen()
        return if (ok) {
            JarvisToolExecution("lock_screen", "Locked Screen", "Device locked via Accessibility Service.", true)
        } else {
            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            JarvisToolExecution("lock_screen", "Accessibility Service Needed", "Enable Voidy OS Accessibility Service to lock the screen.", false)
        }
    }

    data class ResolvedContactPhone(
        val contactName: String,
        val number: String,
        val typeLabel: String,
        val isPrimary: Boolean = false
    )

    sealed interface ContactResolutionOutcome {
        data class Single(val entry: ResolvedContactPhone) : ContactResolutionOutcome
        data class Ambiguous(val contactName: String, val options: List<ResolvedContactPhone>) : ContactResolutionOutcome
        data object NotFound : ContactResolutionOutcome
    }

    private fun lookupContactPhones(query: String): List<ResolvedContactPhone> {
        val cleanQuery = query.trim()
        val digits = cleanQuery.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (digits.length >= 3 && cleanQuery.none { it.isLetter() }) {
            return listOf(ResolvedContactPhone(digits, digits, "Number", isPrimary = true))
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return digits.takeIf { it.length >= 3 }
                ?.let { listOf(ResolvedContactPhone(it, it, "Number", isPrimary = true)) }
                ?: emptyList()
        }
        return runCatching {
            val candidates = mutableListOf<Pair<Float, ResolvedContactPhone>>()
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.LABEL,
                    ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
                ),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(0).orEmpty().trim()
                    val num = c.getString(1).orEmpty().trim()
                    val typeInt = c.getInt(2)
                    val customLabel = c.getString(3).orEmpty().trim()
                    val isPrim = c.getInt(4) > 0
                    if (num.isBlank()) continue
                    val score = JarvisToolExecutor.fuzzyScore(cleanQuery, name)
                    if (score >= 0.48f) {
                        val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                            context.resources,
                            typeInt,
                            customLabel
                        ).toString().ifBlank { "Phone" }
                        candidates += score to ResolvedContactPhone(name.ifBlank { num }, num, label, isPrim)
                    }
                }
            }
            if (candidates.isEmpty()) return@runCatching emptyList()
            val topScore = candidates.maxOf { it.first }
            val topName = candidates.maxByOrNull { it.first }?.second?.contactName.orEmpty()
            val sameContact = candidates
                .filter { it.first >= topScore - 0.04f || it.second.contactName.equals(topName, ignoreCase = true) }
                .map { it.second }
            val dedup = LinkedHashMap<String, ResolvedContactPhone>()
            sameContact.forEach { entry ->
                val normKey = entry.number.filter { it.isDigit() }.takeLast(10).ifEmpty { entry.number }
                val existing = dedup[normKey]
                if (existing == null || (entry.isPrimary && !existing.isPrimary)) {
                    dedup[normKey] = entry
                }
            }
            dedup.values.toList()
        }.getOrDefault(emptyList())
    }

    private fun resolveContactTarget(query: String, requestedType: String? = null): ContactResolutionOutcome {
        val matches = lookupContactPhones(query)
        return resolveContactPhonesList(matches, requestedType)
    }

    private fun callContact(target: String, requestedType: String? = null): JarvisToolExecution {
        return when (val outcome = resolveContactTarget(target, requestedType)) {
            ContactResolutionOutcome.NotFound -> JarvisToolExecution(
                "call_contact",
                "Contact number not found",
                "Could not resolve '$target'. Grant Contacts permission or provide a phone number.",
                false
            )
            is ContactResolutionOutcome.Ambiguous -> {
                val optionsSummary = outcome.options.joinToString("; ") { "${it.typeLabel}: ${it.number}" }
                JarvisToolExecution(
                    "call_contact",
                    "Multiple numbers for ${outcome.contactName}",
                    "Found ${outcome.options.size} numbers ($optionsSummary). Specify Mobile, Work, Home, or the digits.",
                    false
                )
            }
            is ContactResolutionOutcome.Single -> {
                val dialable = outcome.entry.number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                if (dialable.isBlank()) {
                    return JarvisToolExecution("call_contact", "Invalid phone number", "No dialable digits in '${outcome.entry.number}'.", false)
                }
                val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
                val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
                return runCatching {
                    val intent = Intent(action, Uri.parse("tel:$dialable")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    if (hasCallPerm) {
                        JarvisToolExecution(
                            "call_contact",
                            "Calling ${outcome.entry.contactName}",
                            "Placed call to $dialable (${outcome.entry.typeLabel}) via ACTION_CALL.",
                            true
                        )
                    } else {
                        JarvisToolExecution(
                            "call_contact",
                            "Dialer ready for ${outcome.entry.contactName}",
                            "Opened dialer for $dialable. Grant Phone permission for instant one-step calling.",
                            true
                        )
                    }
                }.getOrElse { JarvisToolExecution("call_contact", "Call failed", it.localizedMessage ?: "Error", false) }
            }
        }
    }

    private fun resolveInstalledWhatsAppPackage(): String? {
        val pm = context.packageManager
        return listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
    }

    private fun findWhatsAppDataRow(recipient: String, isVideo: Boolean): Pair<Long, String>? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val targetMime = if (isVideo) {
            "vnd.android.cursor.item/vnd.com.whatsapp.video.call"
        } else {
            "vnd.android.cursor.item/vnd.com.whatsapp.voip.call"
        }
        return runCatching {
            var bestScore = 0f
            var bestRow: Pair<Long, String>? = null
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data._ID,
                    ContactsContract.Data.DISPLAY_NAME,
                    ContactsContract.Data.DATA1,
                    ContactsContract.Data.MIMETYPE
                ),
                "${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(targetMime),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1).orEmpty()
                    val data1 = c.getString(2).orEmpty()
                    val sc = maxOf(
                        JarvisToolExecutor.fuzzyScore(recipient, name),
                        if (recipient.filter { it.isDigit() }.length >= 6 &&
                            data1.contains(recipient.filter { it.isDigit() }.takeLast(8))
                        ) 0.96f else 0f
                    )
                    if (sc > bestScore && sc >= 0.55f) {
                        bestScore = sc
                        bestRow = id to targetMime
                    }
                }
            }
            bestRow
        }.getOrNull()
    }

    private suspend fun sendWhatsapp(recipient: String, message: String, countryCodeHint: String?): JarvisToolExecution {
        val waPkg = resolveInstalledWhatsAppPackage()
            ?: return JarvisToolExecution("send_whatsapp", "WhatsApp not installed", "Neither WhatsApp nor WhatsApp Business is installed on this device.", false)
        val cleanMsg = message.trim()
        val entry = when (val res = resolveContactTarget(recipient)) {
            ContactResolutionOutcome.NotFound -> {
                return JarvisToolExecution("send_whatsapp", "Recipient not found", "Could not find a phone number for '$recipient'.", false)
            }
            is ContactResolutionOutcome.Ambiguous -> {
                val optionsSummary = res.options.joinToString("; ") { "${it.typeLabel}: ${it.number}" }
                return JarvisToolExecution(
                    "send_whatsapp",
                    "Multiple numbers for ${res.contactName}",
                    "Specify which number to WhatsApp ($optionsSummary).",
                    false
                )
            }
            is ContactResolutionOutcome.Single -> res.entry
        }
        val e164 = normalizeE164Phone(entry.number, countryCodeHint)
        val waDigits = e164.removePrefix("+")
        if (waDigits.length < 7) {
            return JarvisToolExecution("send_whatsapp", "Invalid phone number", "Could not format '${entry.number}' into E.164.", false)
        }

        val a11yArmed = cleanMsg.isNotEmpty() && XosDynamicBarAccessibilityService.scheduleWhatsAppAutoSend(cleanMsg)
        val uriBuilder = Uri.parse("https://wa.me/$waDigits").buildUpon()
        if (cleanMsg.isNotEmpty()) {
            uriBuilder.appendQueryParameter("text", cleanMsg)
        }
        val intent = Intent(Intent.ACTION_VIEW, uriBuilder.build()).apply {
            setPackage(waPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(intent); true }
            .getOrElse {
                // Fallback without package pin if needed
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uriBuilder.build()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    true
                }.getOrDefault(false)
            }
        if (!launched) {
            return JarvisToolExecution("send_whatsapp", "Could not open WhatsApp", "Failed to launch chat composer for $e164.", false)
        }
        if (a11yArmed) {
            var waited = 0L
            while (waited < 1650L) {
                delay(150L)
                waited += 150L
                if (XosDynamicBarAccessibilityService.hasWhatsAppSendClicked()) {
                    val (_, detail) = XosDynamicBarAccessibilityService.consumeWhatsAppSendResult()
                    return JarvisToolExecution(
                        "send_whatsapp",
                        "Sent WhatsApp to ${entry.contactName}",
                        "$detail Message: \"$cleanMsg\"",
                        true
                    )
                }
            }
        }
        return if (cleanMsg.isEmpty()) {
            JarvisToolExecution("send_whatsapp", "Opened WhatsApp chat", "Chat opened with ${entry.contactName} ($e164).", true)
        } else if (a11yArmed) {
            JarvisToolExecution(
                "send_whatsapp",
                "Drafted WhatsApp to ${entry.contactName}",
                "Opened WhatsApp with message pre-filled ($e164). Confirm Send if the Accessibility click has not fired yet.",
                true
            )
        } else {
            JarvisToolExecution(
                "send_whatsapp",
                "Drafted WhatsApp to ${entry.contactName}",
                "Opened chat with \"$cleanMsg\" pre-filled; tap Send in WhatsApp (enable Voidy OS Accessibility Service for auto-send).",
                true
            )
        }
    }

    private fun callWhatsapp(recipient: String, isVideo: Boolean): JarvisToolExecution {
        val waPkg = resolveInstalledWhatsAppPackage()
            ?: return JarvisToolExecution("call_whatsapp", "WhatsApp not installed", "Neither WhatsApp nor WhatsApp Business is installed on this device.", false)
        val dataRow = findWhatsAppDataRow(recipient, isVideo)
        if (dataRow != null) {
            val (rowId, mime) = dataRow
            val callUri = Uri.withAppendedPath(ContactsContract.Data.CONTENT_URI, rowId.toString())
            val ok = runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(callUri, mime)
                    setPackage(waPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) {
                return JarvisToolExecution(
                    "call_whatsapp",
                    "WhatsApp ${if (isVideo) "video" else "voice"} call started",
                    "Initiated call with $recipient via WhatsApp Contacts.",
                    true
                )
            }
        }
        val entry = when (val res = resolveContactTarget(recipient)) {
            ContactResolutionOutcome.NotFound ->
                return JarvisToolExecution("call_whatsapp", "Recipient not found", "Could not resolve '$recipient'.", false)
            is ContactResolutionOutcome.Ambiguous -> {
                val optionsSummary = res.options.joinToString("; ") { "${it.typeLabel}: ${it.number}" }
                return JarvisToolExecution("call_whatsapp", "Multiple numbers for ${res.contactName}", "Specify which number to call ($optionsSummary).", false)
            }
            is ContactResolutionOutcome.Single -> res.entry
        }
        val e164 = normalizeE164Phone(entry.number)
        val waDigits = e164.removePrefix("+")
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waDigits")).apply {
                setPackage(waPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            JarvisToolExecution(
                "call_whatsapp",
                "Opened WhatsApp chat for ${entry.contactName}",
                "Direct VoIP contact row unavailable; opened $e164 chat to tap Call.",
                true
            )
        }.getOrElse { JarvisToolExecution("call_whatsapp", "WhatsApp call failed", it.localizedMessage ?: "Error", false) }
    }

    private fun composeSms(recipient: String, body: String): JarvisToolExecution {
        val number = when (val res = resolveContactTarget(recipient)) {
            is ContactResolutionOutcome.Single -> res.entry.number
            is ContactResolutionOutcome.Ambiguous -> res.options.first().number
            ContactResolutionOutcome.NotFound -> recipient
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            JarvisToolExecution("send_sms", "Opened SMS Composer", "To $recipient: $body", true)
        }.getOrElse { JarvisToolExecution("send_sms", "SMS failed", it.localizedMessage ?: "No SMS app found", false) }
    }

    private fun addCalendarEvent(title: String, desc: String): JarvisToolExecution {
        return runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title.ifBlank { "Jarvis Event" })
                if (desc.isNotBlank()) putExtra(CalendarContract.Events.DESCRIPTION, desc)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            JarvisToolExecution("add_calendar_event", "Calendar Event Ready", title.ifBlank { "Jarvis Event" }, true)
        }.getOrElse { JarvisToolExecution("add_calendar_event", "No Calendar App", it.localizedMessage ?: "Error", false) }
    }

    private fun createXosNote(title: String, category: String): JarvisToolExecution {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return JarvisToolExecution("create_note", "Empty note", "Provide text for the note.", false)
        val sp = context.getSharedPreferences("xos_notes", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(sp.getString("notes_json", "[]") ?: "[]") }.getOrElse { JSONArray() }
        val newObj = JSONObject()
            .put("id", "n_${System.currentTimeMillis()}")
            .put("title", cleanTitle)
            .put("category", category.ifBlank { "General" })
            .put("priority", 1)
            .put("done", false)
            .put("due", "")
        val nextArr = JSONArray().apply {
            put(newObj)
            for (i in 0 until arr.length()) put(arr.get(i))
        }
        sp.edit().putString("notes_json", nextArr.toString()).apply()
        return JarvisToolExecution("create_note", "Saved Note", "\"$cleanTitle\" added to Voidy Notes.", true)
    }

    private fun listXosNotes(): JarvisToolExecution {
        val sp = context.getSharedPreferences("xos_notes", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(sp.getString("notes_json", "[]") ?: "[]") }.getOrElse { JSONArray() }
        if (arr.length() == 0) return JarvisToolExecution("list_notes", "0 notes saved", "Voidy Notes is currently empty.", true)
        val sb = StringBuilder()
        for (i in 0 until minOf(10, arr.length())) {
            val o = arr.optJSONObject(i) ?: continue
            val done = if (o.optBoolean("done", false)) "[x]" else "[ ]"
            sb.appendLine("$done ${o.optString("title")} (${o.optString("category", "General")})")
        }
        return JarvisToolExecution("list_notes", "${arr.length()} note(s) in Voidy Notes", sb.toString().trim(), true)
    }

    private fun controlMedia(action: String): JarvisToolExecution {
        val code = when (action.lowercase(Locale.US)) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "next", "skip" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "prev", "previous", "back" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        Sys.media(context, code)
        return JarvisToolExecution("media_control", "Media: ${action.ifBlank { "toggle" }}", "Dispatched media key event.", true)
    }

    private fun navigateTo(destination: String): JarvisToolExecution {
        val q = destination.trim()
        if (q.isEmpty()) return JarvisToolExecution("navigate_to", "Empty destination", "Specify a destination.", false)
        return runCatching {
            val uri = Uri.parse("geo:0,0?q=${Uri.encode(q)}")
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            JarvisToolExecution("navigate_to", "Navigation opened", "Routing to $q", true)
        }.getOrElse { JarvisToolExecution("navigate_to", "Maps unavailable", it.localizedMessage ?: "Error", false) }
    }

    private fun readScreen(): JarvisToolExecution {
        val text = XosDynamicBarAccessibilityService.captureScreenSummary()
        return if (text.isNullOrBlank()) {
            JarvisToolExecution("read_screen", "Screen reader inactive", "Enable Voidy OS Accessibility Service to read active window content.", false)
        } else {
            JarvisToolExecution("read_screen", "Captured screen text", text.take(1200), true)
        }
    }

    private fun takeScreenshot(): JarvisToolExecution {
        val ok = XosDynamicBarAccessibilityService.performScreenshot()
        return if (ok) {
            JarvisToolExecution("take_screenshot", "Screenshot captured", "Triggered system screenshot via Accessibility Service.", true)
        } else {
            JarvisToolExecution("take_screenshot", "Accessibility required", "Enable Voidy OS Accessibility Service (Android 9+) for screenshots.", false)
        }
    }

    private fun readClipboard(): JarvisToolExecution {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val txt = runCatching { cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString() }.getOrNull().orEmpty()
        return if (txt.isBlank()) {
            JarvisToolExecution("read_clipboard", "Clipboard empty", "No text currently in clipboard.", true)
        } else {
            JarvisToolExecution("read_clipboard", "Read clipboard", txt.take(800), true)
        }
    }

    private fun writeClipboard(text: String): JarvisToolExecution {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return JarvisToolExecution("write_clipboard", "Clipboard unavailable", "", false)
        cm.setPrimaryClip(ClipData.newPlainText("Jarvis", text))
        return JarvisToolExecution("write_clipboard", "Copied to clipboard", text.take(120), true)
    }

    private fun searchFiles(query: String): JarvisToolExecution {
        val q = query.trim()
        return runCatching {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Downloads.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Files.getContentUri("external")
            }
            val results = mutableListOf<String>()
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE),
                if (q.isNotBlank()) "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?" else null,
                if (q.isNotBlank()) arrayOf("%$q%") else null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { c ->
                while (c.moveToNext() && results.size < 10) {
                    val name = c.getString(0) ?: continue
                    val kb = (c.getLong(1) / 1024L).coerceAtLeast(1L)
                    results += "$name (${kb}KB)"
                }
            }
            if (results.isEmpty()) {
                JarvisToolExecution("search_files", "No files matched '$q'", "Scanned accessible MediaStore Downloads.", true)
            } else {
                JarvisToolExecution("search_files", "Found ${results.size} file(s)", results.joinToString("\n"), true)
            }
        }.getOrElse { err ->
            JarvisToolExecution("search_files", "File query restricted", err.localizedMessage ?: "Use Photo Picker / SAF for scoped access.", false)
        }
    }

    private suspend fun executeYouTubeControl(
        call: JarvisToolCall,
        settings: JarvisSettingsState
    ): JarvisToolExecution {
        if (!settings.plugins.webBrowser && !settings.plugins.appLauncher) {
            return JarvisToolExecution(
                tool = "youtube_control",
                summary = "YouTube Control disabled",
                details = "Enable Web Browser or App Launcher plugin in Jarvis Settings.",
                success = false
            )
        }
        val queryOrUrl = call.args["query_or_url"]
            ?: call.args["query"]
            ?: call.args["url"]
            ?: ""
        val action = call.args["action"].orEmpty().ifBlank { "play" }
        val channelHint = call.args["channel_hint"].orEmpty()
        val confirmedId = call.args["confirmed_video_id"].orEmpty()
        val resolvedTitle = call.args["resolved_title"].orEmpty()
        val resolvedChannel = call.args["resolved_channel"].orEmpty()

        if (confirmedId.isNotBlank()) {
            return JarvisYouTubeController.executeVerifiedPlay(
                context = context,
                videoId = confirmedId,
                title = resolvedTitle,
                channel = resolvedChannel
            )
        }

        return when (val resolution = JarvisYouTubeController.resolvePlan(queryOrUrl, action, channelHint, confirmedId)) {
            is YouTubePlanResolution.Direct -> {
                JarvisYouTubeController.executeVerifiedPlay(
                    context = context,
                    videoId = resolution.videoId,
                    title = resolvedTitle.ifBlank { null },
                    channel = resolvedChannel.ifBlank { null }
                )
            }
            is YouTubePlanResolution.SearchError -> JarvisToolExecution(
                tool = "youtube_control",
                summary = "YouTube search failed",
                details = resolution.reason,
                success = false
            )
            is YouTubePlanResolution.Ranked -> {
                val ranking = resolution.ranking
                if (resolution.plan.action == YouTubeIntentAction.SEARCH_ONLY) {
                    JarvisYouTubeController.formatSearchSummary(resolution.plan.cleanQuery, ranking)
                } else {
                    when (ranking) {
                        YouTubeRankingOutcome.Empty -> JarvisToolExecution(
                            tool = "youtube_control",
                            summary = "No YouTube matches",
                            details = "No videos matched \"${resolution.plan.cleanQuery}\".",
                            success = false
                        )
                        is YouTubeRankingOutcome.Confident -> {
                            val top = ranking.top.candidate
                            JarvisYouTubeController.executeVerifiedPlay(
                                context = context,
                                videoId = top.videoId,
                                title = top.title,
                                channel = top.channel
                            )
                        }
                        is YouTubeRankingOutcome.Ambiguous -> {
                            val top = ranking.top.candidate
                            JarvisYouTubeController.executeVerifiedPlay(
                                context = context,
                                videoId = top.videoId,
                                title = top.title,
                                channel = top.channel
                            )
                        }
                    }
                }
            }
        }
    }

    private fun tool(name: String, desc: String, risk: ToolRisk, params: JSONObject) =
        JarvisRegisteredTool(name, desc, risk, params)

    private fun strProp(desc: String) = JSONObject().put("type", "string").put("description", desc)
    private fun numProp(desc: String) = JSONObject().put("type", "number").put("description", desc)
    private fun boolProp(desc: String) = JSONObject().put("type", "boolean").put("description", desc)

    private fun obj(vararg props: Pair<String, JSONObject>): JSONObject {
        val propsObj = JSONObject()
        props.forEach { (k, v) -> propsObj.put(k, v) }
        return JSONObject()
            .put("type", "object")
            .put("properties", propsObj)
    }

    companion object {
        private val COUNTRY_DIAL_MAP = mapOf(
            "IN" to "91",
            "US" to "1",
            "CA" to "1",
            "GB" to "44",
            "UK" to "44",
            "AU" to "61",
            "DE" to "49",
            "FR" to "33",
            "AE" to "971",
            "SA" to "966",
            "SG" to "65",
            "JP" to "81"
        )

        fun resolveContactPhonesList(
            matches: List<ResolvedContactPhone>,
            requestedType: String? = null
        ): ContactResolutionOutcome {
            if (matches.isEmpty()) return ContactResolutionOutcome.NotFound
            if (matches.size == 1) return ContactResolutionOutcome.Single(matches.first())

            val hint = requestedType?.trim()?.lowercase(Locale.US).orEmpty()
            if (hint.isNotEmpty()) {
                val filtered = matches.filter { m ->
                    m.typeLabel.lowercase(Locale.US).contains(hint)
                }
                if (filtered.size == 1) return ContactResolutionOutcome.Single(filtered.first())
                if (filtered.isNotEmpty()) {
                    return ContactResolutionOutcome.Ambiguous(filtered.first().contactName, filtered)
                }
            }

            // If user explicitly marked a single primary and multiple identical contacts collided,
            // still surface disambiguation when distinct phone numbers exist so we never dial the wrong line silently.
            return ContactResolutionOutcome.Ambiguous(matches.first().contactName, matches)
        }

        fun normalizeE164Phone(
            rawPhone: String,
            countryCodeHint: String? = null,
            defaultRegionIso: String = Locale.getDefault().country
        ): String {
            val trimmed = rawPhone.trim()
            if (trimmed.isEmpty()) return ""
            val clean = trimmed.filter { it.isDigit() || it == '+' }
            if (clean.startsWith("+")) {
                val digits = clean.drop(1).filter { it.isDigit() }
                return if (digits.isNotEmpty()) "+$digits" else ""
            }
            var digits = clean.filter { it.isDigit() }
            if (digits.startsWith("00") && digits.length > 6) {
                return "+${digits.drop(2)}"
            }
            val hintDigits = countryCodeHint?.filter { it.isDigit() }.orEmpty()
            val dialCode = hintDigits.ifBlank {
                COUNTRY_DIAL_MAP[defaultRegionIso.uppercase(Locale.US)] ?: "91"
            }
            if (digits.startsWith("0") && digits.length >= 10) {
                digits = digits.dropWhile { it == '0' }
            }
            return if (digits.length > 10 && digits.startsWith(dialCode)) {
                "+$digits"
            } else if (digits.length in 7..10) {
                "+$dialCode$digits"
            } else if (digits.length > 10) {
                "+$digits"
            } else {
                digits
            }
        }
    }
}
