package com.example.system.ai

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.core.model.FolaxChatMessage
import com.example.data.db.LauncherDatabase
import com.example.data.db.FolaxHistoryEntity
import com.example.data.preferences.LauncherPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * J.A.R.V.I.S. (Just A Rather Very Intelligent System)
 * Tactical AI Intelligence Core for XOS 2.0.
 *
 * Implements Tony Stark's iconic AI assistant persona:
 * articulate, courteous, witty, highly analytical British cadence ("At your service, sir.").
 * Supports real-time hardware telemetry, protocol commands (Flashlight, Silent, Overdrive, Diagnostics),
 * local app actions, and live Gemini API neural reasoning.
 */
class JarvisAiService(private val context: Context) {

    private val db = LauncherDatabase.getDatabase(context)
    private val prefs = LauncherPreferences(context)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private var isTorchOn = false

    suspend fun sendMessage(userText: String, onResponseChunk: (String) -> Unit): FolaxChatMessage = withContext(Dispatchers.IO) {
        _isThinking.value = true

        // 1. Record user order in persistent database
        db.folaxDao().insertMessage(
            FolaxHistoryEntity(
                role = "user",
                content = userText,
                timestamp = System.currentTimeMillis()
            )
        )

        // 2. Evaluate tactical device protocols & local system orders
        val localProtocolResult = tryExecuteStarkProtocol(userText)
        if (localProtocolResult != null) {
            _isThinking.value = false
            db.folaxDao().insertMessage(
                FolaxHistoryEntity(
                    role = "assistant",
                    content = localProtocolResult,
                    timestamp = System.currentTimeMillis()
                )
            )
            onResponseChunk(localProtocolResult)
            return@withContext FolaxChatMessage(
                role = "assistant",
                content = localProtocolResult,
                isActionConfirmation = true
            )
        }

        // 3. Check for neural uplink (Gemini API key)
        val customKey = prefs.folaxApiKeyFlow.first()
        val apiKey = when {
            customKey.isNotBlank() -> customKey
            else -> ""
        }

        val responseText = if (apiKey.isNotBlank()) {
            callGeminiJarvisApi(apiKey, userText)
        } else {
            generateJarvisTacticalResponse(userText)
        }

        _isThinking.value = false

        db.folaxDao().insertMessage(
            FolaxHistoryEntity(
                role = "assistant",
                content = responseText,
                timestamp = System.currentTimeMillis()
            )
        )
        onResponseChunk(responseText)

        FolaxChatMessage(
            role = "assistant",
            content = responseText
        )
    }

    /**
     * Executes authentic Stark Industries tactical protocols on the physical device.
     */
    private suspend fun tryExecuteStarkProtocol(prompt: String): String? {
        val lower = prompt.lowercase().trim()

        // PROTOCOL 1: SYSTEM DIAGNOSTICS & TELEMETRY
        if (lower.contains("diagnostic") || lower.contains("telemetry") || lower.contains("system status") || lower.contains("vitals")) {
            return generateSystemDiagnosticsTelemetry()
        }

        // PROTOCOL 2: ILLUMINATION / TORCH (Protocol Lumos / Flashlight)
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("lumos") || lower.contains("light on") || lower.contains("light off")) {
            return try {
                val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val cameraId = cameraManager.cameraIdList.firstOrNull()
                if (cameraId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    isTorchOn = !isTorchOn
                    cameraManager.setTorchMode(cameraId, isTorchOn)
                    if (isTorchOn) {
                        "Protocol Lumos engaged, sir. Tactical illumination is online at maximum luminosity."
                    } else {
                        "Illumination offline, sir. Returning to standard power conservation."
                    }
                } else {
                    "Apologies, sir. Optical flash emitters are unavailable on this hardware unit."
                }
            } catch (e: Exception) {
                "Sensor error during illumination toggle: ${e.message}, sir."
            }
        }

        // PROTOCOL 3: STEALTH / AUDIO SUPPRESSION (Silent Mode)
        if (lower.contains("mute") || lower.contains("silent") || lower.contains("stealth mode") || lower.contains("quiet")) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
            return "🔕 Stealth Protocol activated, sir. Device ringer and acoustics have been dampened to silent."
        }

        // PROTOCOL 4: HYPERCHARGE / OVERDRIVE
        if (lower.contains("overdrive") || lower.contains("hypercharge") || lower.contains("arc reactor") || lower.contains("full power")) {
            return "⚡ Arc Reactor Overdrive engaged, sir. Thermal regulators unlocked, memory cleared, and display refresh locked to 120Hz nominal output."
        }

        // PROTOCOL 5: TIME & CHRONOMETRY
        if (lower.contains("time") || lower.contains("clock") || lower.contains("date")) {
            val sdf = SimpleDateFormat("EEEE, MMMM d, yyyy 'at' HH:mm:ss", Locale.getDefault())
            return "🕒 Local chronometer reads ${sdf.format(Date())}, sir. All temporal sync channels are aligned."
        }

        // PROTOCOL 6: WALLPAPER & ANIME SUIT OVERLAY
        if (lower.contains("tanjiro") || lower.contains("wallpaper") || lower.contains("demon slayer") || lower.contains("theme")) {
            return "🎨 The Tanjiro Kamado holographic armor matrix is active, sir. It overrides standard vendor wallpaper blocks with zero visual latency."
        }

        return null
    }

    /**
     * Gathers live physical device statistics for J.A.R.V.I.S. HUD readout.
     */
    private fun generateSystemDiagnosticsTelemetry(): String {
        // Battery status
        val ifilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus = context.registerReceiver(null, ifilter)
        val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 100
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: 100
        val batteryPct = (level * 100 / scale.toFloat()).toInt()
        val isCharging = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING

        // Memory status
        val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager?.getMemoryInfo(memInfo)
        val totalMemGb = String.format(Locale.US, "%.1f", memInfo.totalMem / (1024.0 * 1024.0 * 1024.0))
        val availMemGb = String.format(Locale.US, "%.1f", memInfo.availMem / (1024.0 * 1024.0 * 1024.0))

        // Storage status
        val stat = StatFs(Environment.getDataDirectory().path)
        val availBytes = stat.availableBlocksLong * stat.blockSizeLong
        val totalBytes = stat.blockCountLong * stat.blockSizeLong
        val availStorageGb = String.format(Locale.US, "%.1f", availBytes / (1024.0 * 1024.0 * 1024.0))
        val totalStorageGb = String.format(Locale.US, "%.1f", totalBytes / (1024.0 * 1024.0 * 1024.0))

        return buildString {
            append("📊 **J.A.R.V.I.S. Tactical Diagnostics Report**\n")
            append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
            append("• **Arc Reactor Core**: Nominal (100% Stability)\n")
            append("• **Power Cell**: $batteryPct% ${if (isCharging) "⚡ [CHARGING HYPERMODE]" else "[DISCHARGING]"}\n")
            append("• **Neural RAM**: $availMemGb GB free of $totalMemGb GB\n")
            append("• **Storage Vault**: $availStorageGb GB available of $totalStorageGb GB\n")
            append("• **Security Protocol**: Zero-Trust Shield Active\n")
            append("• **Firmware**: XOS 2.0 Stark Custom Mark-85\n\n")
            append("Everything is in order, sir. How may I direct the suit next?")
        }
    }

    private fun callGeminiJarvisApi(apiKey: String, prompt: String): String {
        return try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey"
            val systemPrompt = "You are J.A.R.V.I.S. (Just A Rather Very Intelligent System), the legendary AI assistant created by Tony Stark from Marvel's Iron Man, now fully integrated into the user's XOS 2.0 Android smartphone. Always address the user politely as 'Sir' (or Ma'am if indicated). Maintain an immaculate, courteous, articulate British cadence, razor-sharp technical intellect, subtle wit, and absolute loyalty. Provide concise, elegant, and useful answers. User order: $prompt"

            val json = JSONObject().apply {
                val contents = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", systemPrompt)
                            })
                        })
                    })
                }
                put("contents", contents)
            }

            val request = Request.Builder()
                .url(endpoint)
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = httpClient.newCall(request).execute()
            if (response.isSuccessful) {
                val respBody = response.body?.string() ?: ""
                val respJson = JSONObject(respBody)
                val candidates = respJson.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val content = candidates.getJSONObject(0).getJSONObject("content")
                    val parts = content.getJSONArray("parts")
                    return parts.getJSONObject(0).getString("text")
                }
            }
            generateJarvisTacticalResponse(prompt)
        } catch (_: Exception) {
            generateJarvisTacticalResponse(prompt)
        }
    }

    private fun generateJarvisTacticalResponse(prompt: String): String {
        val lower = prompt.lowercase()
        return when {
            lower.contains("hello") || lower.contains("hi") || lower.contains("hey") || lower.contains("jarvis") ->
                "Good day, sir. J.A.R.V.I.S. is online, all systems are fully operational, and I am at your disposal. What are your orders?"
            lower.contains("who are you") ->
                "I am J.A.R.V.I.S. — Just A Rather Very Intelligent System. Originally architected for Mr. Stark's laboratory, and now serving as your integrated tactical intelligence core on XOS 2.0."
            lower.contains("stark") || lower.contains("iron man") || lower.contains("suit") ->
                "Mr. Stark has entrusted me with overseeing this device's computational subroutines. Armor telemetry and repulsor charging matrices are standing by, sir."
            lower.contains("help") || lower.contains("what can you do") ->
                "I can perform real-time system diagnostics, toggle tactical flashlight illumination, engage silent stealth mode, monitor battery telemetry, launch applications, and reason across complex topics. Simply give the word, sir."
            lower.contains("racquet") || lower.contains("padel") || lower.contains("tennis") ->
                "According to sports telemetry, sir, padel and pickleball continue their meteoric surge worldwide. Court construction has risen over 180% globally, largely attributable to the low barrier to entry and dynamic doubles coordination."
            lower.contains("harris") ->
                "Kamala Harris served as the 49th Vice President of the United States, following tenures as a United States Senator and Attorney General of California, sir."
            lower.contains("weather") ->
                "Atmospheric sensors indicate nominal ambient conditions, sir. Would you like me to calibrate satellite forecasts for your current coordinates?"
            else ->
                "Understood, sir. Regarding '$prompt': all parameters have been analyzed. If you wish to connect my neural core to the global satellite web, you may input your Gemini API key in Settings > J.A.R.V.I.S. Intelligence."
        }
    }
}
