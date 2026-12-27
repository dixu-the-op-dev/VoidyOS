package com.xos20.launcher.jarvis

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.xos20.launcher.NotifStore
import com.xos20.launcher.XosDynamicBarAccessibilityService
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TokenBudgetReport(
    val estimatedTokens: Int,
    val maxContextTokens: Int,
    val budgetThresholdTokens: Int,
    val utilizationFraction: Float,
    val truncatedCount: Int
)

class JarvisContextManager(
    private val context: Context,
    private val repository: JarvisRepository,
    private val groqClient: GroqClient = GroqClient()
) {
    /**
     * Collects privacy-gated real device context snippets (no fabricated data).
     */
    @SuppressLint("MissingPermission")
    suspend fun buildLiveContextBlock(settings: JarvisSettingsState): String {
        val privacy = settings.contextPrivacy
        val sections = mutableListOf<String>()

        val nowStr = SimpleDateFormat("EEE, MMM d yyyy HH:mm", Locale.US).format(Date())
        sections += "Local time: $nowStr"

        // Persistent user facts from Room
        val memories = runCatching { repository.getMemoriesOnce() }.getOrDefault(emptyList())
        if (memories.isNotEmpty()) {
            val memLines = memories.take(15).joinToString("; ") { "${it.factKey}: ${it.factValue}" }
            sections += "Saved memories: $memLines"
        }

        if (privacy.shareMedia) {
            val activeNotifMedia = NotifStore.items.value.firstOrNull { it.transport }
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val musicActive = am?.isMusicActive == true
            if (activeNotifMedia != null) {
                sections += "Active media: ${activeNotifMedia.title} - ${activeNotifMedia.text}"
            } else if (musicActive) {
                sections += "Audio playback is currently active."
            }
        }

        if (privacy.shareNotifications && NotifStore.enabled.value) {
            val notifs = NotifStore.items.value.take(6)
            if (notifs.isNotEmpty()) {
                val summary = notifs.joinToString(" | ") { "${it.title}: ${it.text.take(60)}" }
                sections += "Recent notifications: $summary"
            }
        }

        if (privacy.shareScreen) {
            val screenText = XosDynamicBarAccessibilityService.captureScreenSummary()
            if (!screenText.isNullOrBlank()) {
                sections += "Foreground screen text:\n${screenText.take(800)}"
            }
        }

        if (privacy.shareClipboard) {
            val clipText = runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
            }.getOrNull()?.trim()
            if (!clipText.isNullOrBlank()) {
                sections += "Clipboard snippet: ${clipText.take(240)}"
            }
        }

        if (privacy.shareLocation) {
            val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasLoc) {
                val loc = runCatching {
                    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                        ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                }.getOrNull()
                if (loc != null) {
                    sections += "Coarse coordinates: ${"%.3f".format(loc.latitude)}, ${"%.3f".format(loc.longitude)}"
                }
            }
        }

        if (privacy.shareContacts) {
            val hasContacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            if (hasContacts) {
                val count = runCatching {
                    context.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(ContactsContract.CommonDataKinds.Phone._ID),
                        null, null, null
                    )?.use { it.count } ?: 0
                }.getOrDefault(0)
                if (count > 0) sections += "Contacts accessible ($count phone entries)."
            }
        }

        return sections.joinToString("\n")
    }

    /**
     * Builds an OpenAI-format messages JSONArray within 75% of the active model's context window.
     * Automatically summarizes overflow turns into thread.rollingSummary using the Groq Fast model if needed.
     */
    suspend fun buildOpenAiMessagesWithBudget(
        thread: JarvisThreadEntity?,
        history: List<JarvisMessageEntity>,
        userPrompt: String,
        settings: JarvisSettingsState,
        modelContextWindow: Int,
        apiKey: String,
        fastModelId: String?
    ): Pair<JSONArray, TokenBudgetReport> {
        val basePersona = buildTonyStarkPrompt(
            honorific = settings.userHonorific,
            conciseVoice = settings.conciseVoiceReplies,
            customAddendum = settings.systemPrompt
        )
        val liveCtx = buildLiveContextBlock(settings)
        var rolling = thread?.rollingSummary.orEmpty()

        val budgetLimit = (modelContextWindow.coerceAtLeast(4096) * 0.75f).toInt()
        val reservedOutput = 1200
        val usableInputTokens = (budgetLimit - reservedOutput).coerceAtLeast(1800)

        fun estimateTokens(text: String): Int = (text.length / 4) + 6

        val systemFull = buildString {
            appendLine(basePersona)
            appendLine()
            appendLine("## Live Device Context")
            appendLine(liveCtx)
            if (rolling.isNotBlank()) {
                appendLine()
                appendLine("## Earlier Conversation Summary")
                appendLine(rolling)
            }
        }.trim()

        var runningTokens = estimateTokens(systemFull) + estimateTokens(userPrompt)
        val kept = mutableListOf<JarvisMessageEntity>()
        val overflow = mutableListOf<JarvisMessageEntity>()

        for (msg in history.asReversed()) {
            if (msg.content.isBlank()) continue
            val t = estimateTokens(msg.content)
            if (runningTokens + t <= usableInputTokens && kept.size < 24) {
                kept.add(0, msg)
                runningTokens += t
            } else {
                overflow.add(0, msg)
            }
        }

        // Auto-summarize overflow turns if we have a thread + Groq Fast model + key
        if (overflow.size >= 4 && thread != null && apiKey.isNotBlank() && !fastModelId.isNullOrBlank()) {
            val newSummary = summarizeOverflowTurns(apiKey, fastModelId, rolling, overflow)
            if (!newSummary.isNullOrBlank()) {
                rolling = newSummary
                repository.updateRollingSummary(thread.id, newSummary)
            }
        }

        val finalSystem = buildString {
            appendLine(basePersona)
            appendLine()
            appendLine("## Live Device Context")
            appendLine(liveCtx)
            if (rolling.isNotBlank()) {
                appendLine()
                appendLine("## Earlier Conversation Summary")
                appendLine(rolling)
            }
        }.trim()

        val arr = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", finalSystem))
            kept.forEach { msg ->
                val role = if (msg.role == "assistant") "assistant" else "user"
                put(JSONObject().put("role", role).put("content", msg.content))
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val finalEst = (arr.toString().length / 4).coerceAtLeast(1)
        val report = TokenBudgetReport(
            estimatedTokens = finalEst,
            maxContextTokens = modelContextWindow.coerceAtLeast(4096),
            budgetThresholdTokens = budgetLimit,
            utilizationFraction = (finalEst.toFloat() / modelContextWindow.coerceAtLeast(4096).toFloat()).coerceIn(0f, 1f),
            truncatedCount = overflow.size
        )
        return arr to report
    }

    private suspend fun summarizeOverflowTurns(
        apiKey: String,
        fastModelId: String,
        previousSummary: String,
        overflow: List<JarvisMessageEntity>
    ): String? {
        val transcript = overflow.take(12).joinToString("\n") {
            "${it.role}: ${it.content.take(260)}"
        }
        val prompt = buildString {
            if (previousSummary.isNotBlank()) {
                appendLine("Existing summary: $previousSummary")
            }
            appendLine("Summarize these older messages into 2-3 tight factual sentences preserving user preferences and open tasks:")
            appendLine(transcript)
        }
        val msgs = JSONArray()
            .put(JSONObject().put("role", "system").put("content", "You compress conversation history concisely without inventing facts."))
            .put(JSONObject().put("role", "user").put("content", prompt))
        val sb = StringBuilder()
        var failed = false
        groqClient.streamChatCompletion(
            apiKey = apiKey,
            modelId = fastModelId,
            role = GroqRole.FAST,
            messages = msgs,
            tools = null,
            temperature = 0.2,
            maxTokens = 220
        ).collect { ev ->
            when (ev) {
                is GroqStreamEvent.Token -> sb.append(ev.delta)
                is GroqStreamEvent.Error -> failed = true
                else -> Unit
            }
        }
        return if (!failed && sb.isNotBlank()) sb.toString().trim() else null
    }
}
