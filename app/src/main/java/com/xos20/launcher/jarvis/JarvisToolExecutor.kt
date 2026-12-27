package com.xos20.launcher.jarvis

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.max

data class ParsedToolResponse(
    val displayText: String,
    val toolCalls: List<JarvisToolCall>
)

class JarvisToolExecutor(
    private val context: Context,
    private val aiClient: JarvisAiClient
) {

    fun buildSystemPrompt(basePrompt: String, plugins: JarvisPluginConfig): String {
        val toolsDoc = buildString {
            appendLine(basePrompt)
            appendLine()
            appendLine("## On-Device Tool Calling Protocol")
            appendLine("When the user requests a device action covered by an ENABLED tool below, emit a ```jarvis_tool fenced JSON block (either `{\"tool\":\"...\",\"args\":{...}}` or a JSON array of objects) alongside a brief confirmation sentence:")
            if (plugins.appLauncher) {
                appendLine("- `open_app(app_name)`: Launch an installed Android app. Args: `{\"app_name\": \"Spotify\"}`.")
            }
            if (plugins.webBrowser) {
                appendLine("- `open_url(url)`: Open a general webpage URL. Args: `{\"url\": \"https://example.com\"}`.")
                appendLine("- `youtube_control(query_or_url, action, channel_hint)`: Search, resolve latest upload from a channel, or play/open YouTube videos cleanly.")
            }
            appendLine("- `call_contact(target, number_type)`: Place a direct phone call (`ACTION_CALL` with disambiguation if multiple numbers exist) or open Dialer fallback.")
            appendLine("- `send_whatsapp(recipient, message, country_code)`: Open/send a WhatsApp message to a contact or E.164 phone number.")
            appendLine("- `call_whatsapp(recipient, video)`: Place a WhatsApp voice/video call to a contact or phone number.")
            appendLine("- `system_action(type, value)`: Trigger device utilities. `type` is one of `alarm` (value `HH:mm`), `timer` (value seconds e.g. `300`), `dial` (phone number), or `settings` (value `wifi`, `bluetooth`, `display`, `sound`, `assistant`, `general`).")
            if (plugins.imageGen) {
                appendLine("- `generate_image(prompt, aspect_ratio)`: Generate an image (`1:1`, `16:9`, `9:16`, `4:3`, `3:4`) and display it inline.")
            }
            if (plugins.ffmpegVideo) {
                appendLine("- `run_ffmpeg(command, input_uri)`: Trigger the local FFmpeg Video Studio pipeline. Args: `{\"command\": \"ffmpeg -i input.mp4 -ss 00:05.0 -to 00:25.0 -c copy output.mp4\", \"input_uri\": \"\"}`.")
            }
            appendLine("Never invoke a tool that is omitted above (disabled by user settings).")
        }
        return toolsDoc.trim()
    }

    fun parseToolCalls(rawResponse: String): ParsedToolResponse {
        val calls = mutableListOf<JarvisToolCall>()
        val cleanedBuilder = StringBuilder(rawResponse)

        // 1. Parse explicit ```jarvis_tool or ```json blocks containing "tool"
        val fencedRegex = Regex("```(?:jarvis_tool|json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val matchesToStrip = mutableListOf<IntRange>()
        fencedRegex.findAll(rawResponse).forEach { match ->
            val candidate = match.groupValues[1].trim()
            val extracted = parseToolJsonCandidate(candidate)
            if (extracted.isNotEmpty()) {
                calls.addAll(extracted)
                matchesToStrip.add(match.range)
            }
        }
        matchesToStrip.sortedByDescending { it.first }.forEach { range ->
            cleanedBuilder.deleteRange(range.first, (range.last + 1).coerceAtMost(cleanedBuilder.length))
        }

        // 2. Fallback: look for bare JSON object containing "tool" if no fenced tool blocks matched
        var remaining = cleanedBuilder.toString().trim()
        if (calls.isEmpty()) {
            val bareRegex = Regex("\\{\\s*\"tool\"\\s*:[\\s\\S]*?\\}\\s*(?:\\}|\\s|$)")
            val foundRanges = mutableListOf<IntRange>()
            bareRegex.findAll(remaining).forEach { match ->
                val rawJson = match.value.trim()
                val extracted = parseToolJsonCandidate(rawJson)
                if (extracted.isNotEmpty()) {
                    calls.addAll(extracted)
                    foundRanges.add(match.range)
                }
            }
            if (foundRanges.isNotEmpty()) {
                val sb = StringBuilder(remaining)
                foundRanges.sortedByDescending { it.first }.forEach { r ->
                    sb.deleteRange(r.first, (r.last + 1).coerceAtMost(sb.length))
                }
                remaining = sb.toString().trim()
            }
        }

        val finalDisplay = remaining.ifBlank {
            if (calls.isNotEmpty()) "Executing ${calls.joinToString { it.tool }}..." else ""
        }
        return ParsedToolResponse(displayText = finalDisplay, toolCalls = calls)
    }

    private fun parseToolJsonCandidate(candidate: String): List<JarvisToolCall> {
        val trimmed = candidate.trim()
        val list = mutableListOf<JarvisToolCall>()
        if (trimmed.startsWith("[")) {
            runCatching {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    parseSingleToolObject(arr.optJSONObject(i))?.let { list.add(it) }
                }
            }
        } else if (trimmed.startsWith("{")) {
            runCatching {
                parseSingleToolObject(JSONObject(trimmed))?.let { list.add(it) }
            }
        }
        return list
    }

    private fun parseSingleToolObject(obj: JSONObject?): JarvisToolCall? {
        if (obj == null) return null
        val tool = obj.optString("tool").trim().lowercase(Locale.US)
        if (tool.isEmpty()) return null
        val argsMap = mutableMapOf<String, String>()
        val argsObj = obj.optJSONObject("args") ?: obj.optJSONObject("arguments") ?: obj.optJSONObject("parameters")
        if (argsObj != null) {
            val keys = argsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                argsMap[k] = argsObj.opt(k)?.toString().orEmpty()
            }
        } else {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k != "tool") argsMap[k] = obj.opt(k)?.toString().orEmpty()
            }
        }
        return JarvisToolCall(tool = tool, args = argsMap)
    }

    suspend fun executeTool(
        call: JarvisToolCall,
        settings: JarvisSettingsState,
        onOpenVideoStudio: (command: String, inputUri: String?) -> Unit
    ): JarvisToolExecution {
        val plugins = settings.plugins
        return when (call.tool) {
            "open_app" -> {
                if (!plugins.appLauncher) {
                    JarvisToolExecution("open_app", "App Launcher disabled", "Enable App Launcher in Settings & Plugins.", false)
                } else {
                    executeOpenApp(call.args["app_name"].orEmpty())
                }
            }

            "open_url" -> {
                if (!plugins.webBrowser) {
                    JarvisToolExecution("open_url", "Web Browser disabled", "Enable Web Browser in Settings & Plugins.", false)
                } else {
                    executeOpenUrl(call.args["url"].orEmpty())
                }
            }

            "system_action" -> {
                executeSystemAction(
                    type = call.args["type"].orEmpty(),
                    value = call.args["value"].orEmpty()
                )
            }

            "generate_image" -> {
                if (!plugins.imageGen) {
                    JarvisToolExecution("generate_image", "Image Generation disabled", "Enable Image Generation in Settings & Plugins.", false)
                } else {
                    val prompt = call.args["prompt"].orEmpty().ifBlank { "Futuristic cyberpunk city skyline at night" }
                    val ratio = call.args["aspect_ratio"].orEmpty().ifBlank { "1:1" }
                    val res = aiClient.generateImage(prompt, ratio, settings)
                    if (res.uriString.isNotBlank()) {
                        JarvisToolExecution(
                            tool = "generate_image",
                            summary = "Generated image",
                            details = "Saved to ${res.displayPath} (prompt: $prompt)",
                            success = true,
                            outputUri = res.uriString
                        )
                    } else {
                        JarvisToolExecution(
                            tool = "generate_image",
                            summary = "Image generation failed",
                            details = res.error ?: "Unable to generate image",
                            success = false
                        )
                    }
                }
            }

            "run_ffmpeg" -> {
                if (!plugins.ffmpegVideo) {
                    JarvisToolExecution("run_ffmpeg", "FFmpeg Video disabled", "Enable FFmpeg Video in Settings & Plugins.", false)
                } else {
                    val cmd = call.args["command"].orEmpty()
                        .ifBlank { "ffmpeg -i input_video.mp4 -ss 00:00.0 -to 00:30.0 -c copy output_trimmed.mp4" }
                    val inputUri = call.args["input_uri"]?.takeIf { it.isNotBlank() }
                    onOpenVideoStudio(cmd, inputUri)
                    JarvisToolExecution(
                        tool = "run_ffmpeg",
                        summary = "Opened FFmpeg Video Studio",
                        details = cmd,
                        success = true,
                        outputUri = inputUri
                    )
                }
            }

            else -> JarvisToolExecution(
                tool = call.tool,
                summary = "Unsupported tool '${call.tool}'",
                details = "No handler registered.",
                success = false
            )
        }
    }

    private fun executeOpenApp(rawName: String): JarvisToolExecution {
        val query = rawName.trim()
        if (query.isEmpty()) {
            return JarvisToolExecution("open_app", "Missing app name", "Specify which app to open.", false)
        }
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val candidates = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val best = candidates.maxByOrNull { ri ->
            val label = ri.loadLabel(pm)?.toString().orEmpty()
            val pkg = ri.activityInfo?.packageName.orEmpty()
            max(fuzzyScore(query, label), fuzzyScore(query, pkg.substringAfterLast('.')))
        }
        val bestLabel = best?.loadLabel(pm)?.toString().orEmpty()
        val bestPkg = best?.activityInfo?.packageName.orEmpty()
        val score = if (best != null) {
            max(fuzzyScore(query, bestLabel), fuzzyScore(query, bestPkg.substringAfterLast('.')))
        } else 0f

        if (best == null || score < 0.42f) {
            return JarvisToolExecution(
                tool = "open_app",
                summary = "App '$query' not found",
                details = "No installed launcher activity matched '$query'.",
                success = false
            )
        }

        val launchIntent = pm.getLaunchIntentForPackage(bestPkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return JarvisToolExecution(
            tool = "open_app",
            summary = "Cannot launch $bestLabel",
            details = "No launcher intent exported for $bestPkg.",
            success = false
        )

        return runCatching {
            context.startActivity(launchIntent)
            JarvisToolExecution(
                tool = "open_app",
                summary = "Opened $bestLabel",
                details = "Launched $bestLabel ($bestPkg)",
                success = true
            )
        }.getOrElse { err ->
            JarvisToolExecution(
                tool = "open_app",
                summary = "Launch failed for $bestLabel",
                details = err.localizedMessage ?: "Permission denied",
                success = false
            )
        }
    }

    private fun executeOpenUrl(rawUrl: String): JarvisToolExecution {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return JarvisToolExecution("open_url", "Empty URL", "Provide a URL or search query.", false)
        }
        val normalized = when {
            trimmed.startsWith("http://", true) ||
                trimmed.startsWith("https://", true) ||
                trimmed.startsWith("youtube://", true) ||
                trimmed.startsWith("spotify:", true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.youtube.com/results?search_query=${URLEncoder.encode(trimmed, "UTF-8")}"
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            JarvisToolExecution(
                tool = "open_url",
                summary = "Opened URL",
                details = normalized,
                success = true
            )
        }.getOrElse { err ->
            JarvisToolExecution(
                tool = "open_url",
                summary = "Could not open URL",
                details = "${err.localizedMessage} ($normalized)",
                success = false
            )
        }
    }

    fun executeSystemAction(type: String, value: String): JarvisToolExecution {
        val kind = type.trim().lowercase(Locale.US)
        val cleanVal = value.trim()
        return when (kind) {
            "alarm" -> {
                val (hour, minute) = parseHourMinute(cleanVal)
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis Alarm")
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startSystemIntent("system_action", "Alarm set for %02d:%02d".format(hour, minute), intent)
            }

            "timer" -> {
                val seconds = parseDurationSeconds(cleanVal)
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis Timer")
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startSystemIntent("system_action", "Timer set for ${seconds}s", intent)
            }

            "dial", "call", "phone" -> {
                val digits = cleanVal.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                if (digits.isEmpty()) {
                    JarvisToolExecution("system_action", "Invalid phone number", "No dialable digits found in '$cleanVal'.", false)
                } else {
                    val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
                    val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
                    val label = if (hasCallPerm) "Calling $digits" else "Opened Dialer ($digits — grant Phone permission for instant call)"
                    val intent = Intent(action, Uri.parse("tel:$digits")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startSystemIntent("system_action", label, intent)
                }
            }

            "settings", "setting" -> {
                val action = when (cleanVal.lowercase(Locale.US)) {
                    "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
                    "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS
                    "display", "brightness", "screen" -> Settings.ACTION_DISPLAY_SETTINGS
                    "sound", "volume", "audio" -> Settings.ACTION_SOUND_SETTINGS
                    "assistant", "voice" -> Settings.ACTION_VOICE_INPUT_SETTINGS
                    "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
                    else -> Settings.ACTION_SETTINGS
                }
                val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startSystemIntent("system_action", "Opened ${cleanVal.ifBlank { "System" }} settings", intent)
            }

            else -> {
                val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startSystemIntent("system_action", "Opened Settings ($kind)", intent)
            }
        }
    }

    private fun startSystemIntent(tool: String, summary: String, intent: Intent): JarvisToolExecution {
        return runCatching {
            context.startActivity(intent)
            JarvisToolExecution(tool, summary, intent.action ?: summary, true)
        }.getOrElse { err ->
            JarvisToolExecution(tool, "Action failed", err.localizedMessage ?: "No handler activity found", false)
        }
    }

    companion object {
        fun fuzzyScore(query: String, candidate: String): Float {
            val q = query.trim().lowercase(Locale.US)
            val c = candidate.trim().lowercase(Locale.US)
            if (q.isEmpty() || c.isEmpty()) return 0f
            if (q == c) return 1f
            if (c.startsWith(q)) return 0.92f
            if (c.contains(q)) return 0.85f
            if (q.contains(c) && c.length >= 3) return 0.78f
            val dist = levenshtein(q, c)
            val maxLen = max(q.length, c.length).coerceAtLeast(1)
            return (1f - dist.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
        }

        private fun levenshtein(a: String, b: String): Int {
            val dp = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                var prev = dp[0]
                dp[0] = i
                for (j in 1..b.length) {
                    val temp = dp[j]
                    dp[j] = if (a[i - 1] == b[j - 1]) prev
                    else 1 + minOf(prev, dp[j], dp[j - 1])
                    prev = temp
                }
            }
            return dp[b.length]
        }

        fun parseHourMinute(raw: String): Pair<Int, Int> {
            val match = Regex("(\\d{1,2})\\s*[:.]\\s*(\\d{2})").find(raw)
            if (match != null) {
                val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 8
                val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
                val pm = raw.contains("pm", ignoreCase = true)
                val adjustedH = if (pm && h < 12) h + 12 else h
                return adjustedH to m
            }
            val single = Regex("(\\d{1,2})").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
            return single to 0
        }

        fun parseDurationSeconds(raw: String): Int {
            val lower = raw.lowercase(Locale.US)
            val num = Regex("(\\d+)").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 60
            return when {
                lower.contains("hour") || lower.contains("hr") -> (num * 3600).coerceAtLeast(1)
                lower.contains("min") || lower.endsWith("m") -> (num * 60).coerceAtLeast(1)
                else -> num.coerceAtLeast(1)
            }
        }
    }
}
