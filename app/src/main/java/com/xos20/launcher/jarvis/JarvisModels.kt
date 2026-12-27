package com.xos20.launcher.jarvis

import androidx.compose.ui.graphics.Color

object JarvisColors {
    val BgDeep = Color(0xFF030816)
    val BgMid = Color(0xFF061236)
    val BgGlow = Color(0xFF0A2A7A)
    val GlassTint = Color(0xFF0B1E55).copy(alpha = 0.40f)
    val AccentPrimary = Color(0xFF2F7BFF)
    val AccentBlue = Color(0xFF5CA8FF)
    val GlowBlue = Color(0xFF8FC1FF)
    val TextPrimary = Color(0xFFE6F0FF)
    val TextSecondary = Color(0xFF8FA9D9)
    val TextMuted = Color(0xFF5874A8)
    val SurfaceBorder = Color(0xFF5CA8FF).copy(alpha = 0.34f)

    // Semantic aliases keeping full source compatibility without purple/violet hues
    val BgOled = BgDeep
    val SurfaceDark = Color(0xFF07143A)
    val SurfaceElevated = Color(0xFF0C1D4F)
    val SurfaceBubbleUser = Color(0xFF14368A)
    val SurfaceBubbleAssistant = Color(0xFF081742)
    val AccentCyan = AccentBlue
    val AccentIndigo = AccentPrimary
    val AccentViolet = AccentPrimary
    val AccentElectricPurple = AccentPrimary

    val SuccessGreen = Color(0xFF10B981)
    val WarningAmber = Color(0xFFF59E0B)
    val ErrorRed = Color(0xFFEF4444)
}

enum class JarvisUiMode {
    ORB,
    CONSOLE
}

enum class JarvisEngine(
    val id: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String
) {
    AUTO("auto", "Auto (Jarvis)", "Jarvis Auto", "Dynamic Groq Router + Gemini Vision/Code fallback"),
    GROQ_FAST("groq", "Groq Dynamic", "Groq Dynamic", "Ultra-low latency SSE tool calling & voice"),
    GEMINI_HYDROGEN(
        "gemini",
        "Gemini 4 Hydrogen Code",
        "Gemini 4 Hydrogen",
        "Architecture, multimodal & complex coding"
    );

    companion object {
        fun fromId(id: String?): JarvisEngine = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class ToolRisk(val label: String) {
    LOW("Low Risk"),
    MEDIUM("Confirm"),
    HIGH("High Risk")
}

data class ToolUndoHook(
    val label: String,
    val undoAction: suspend () -> String
)

data class JarvisPluginConfig(
    val appLauncher: Boolean = true,
    val webBrowser: Boolean = true,
    val imageGen: Boolean = true,
    val ffmpegVideo: Boolean = true,
    val codeWebView: Boolean = true
)

data class JarvisToolCall(
    val tool: String,
    val args: Map<String, String>,
    val callId: String = ""
)

data class JarvisToolExecution(
    val tool: String,
    val summary: String,
    val details: String,
    val success: Boolean,
    val outputUri: String? = null,
    val undoLabel: String? = null
)

data class PendingToolConfirmation(
    val id: String,
    val toolName: String,
    val risk: ToolRisk,
    val previewTitle: String,
    val previewDetails: String,
    val args: Map<String, String>
)

data class JarvisStepChip(
    val id: String,
    val label: String,
    val status: String, // "running", "done", "denied", "error"
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface JarvisScreenRoute {
    data object Chat : JarvisScreenRoute
    data object VoiceFull : JarvisScreenRoute
    data object Settings : JarvisScreenRoute
    data object Models : JarvisScreenRoute
    data object Diagnostics : JarvisScreenRoute
    data object Memory : JarvisScreenRoute
    data object Routines : JarvisScreenRoute
    data object Capabilities : JarvisScreenRoute
    data class VideoStudio(
        val initialVideoUri: String? = null,
        val initialCommand: String? = null
    ) : JarvisScreenRoute

    data class CodeStudio(
        val code: String = DEFAULT_HTML_PREVIEW,
        val language: String = "html",
        val filename: String = "index.html"
    ) : JarvisScreenRoute
}

fun buildTonyStarkPrompt(
    honorific: String = "sir",
    conciseVoice: Boolean = true,
    customAddendum: String = ""
): String {
    val cleanHonorific = honorific.trim().ifBlank { "sir" }
    return buildString {
        appendLine(
            "You are J.A.R.V.I.S. (Just A Rather Very Intelligent System), embedded directly inside Voidy OS Launcher on the user's Android device."
        )
        appendLine(
            "Persona: calm, composed, crisply efficient, loyal, and subtly wry in the spirit of Tony Stark's AI butler. Address the user naturally as \"$cleanHonorific\" when fitting, without overusing it or sounding theatrical."
        )
        if (conciseVoice) {
            appendLine(
                "Brevity rule: keep conversational and spoken answers crisp (1-3 tight sentences unless depth, code, or analysis is requested)."
            )
        }
        appendLine(
            "Autonomy rule: invoke requested device, WhatsApp, call, YouTube, and launcher tools directly without asking confirmation questions first. Only ask for clarification when a contact lookup or target is missing or ambiguous in the tool result."
        )
        appendLine(
            "Truthfulness rule: NEVER fabricate tool results, hardware readings, battery levels, notifications, contacts, or calendar events. Only state facts observed from live context or verified tool responses. If a permission is missing or an action fails, state it plainly and guide the user."
        )
        appendLine(
            "Formatting: use clean Markdown. For code, use fenced blocks with explicit language tags (e.g., ```html, ```kotlin, ```python). For interactive web previews, emit ```html."
        )
        if (customAddendum.isNotBlank() && customAddendum.trim() != DEFAULT_JARVIS_SYSTEM_PROMPT.trim()) {
            appendLine()
            appendLine("User instructions:")
            appendLine(customAddendum.trim())
        }
    }.trim()
}

val DEFAULT_JARVIS_SYSTEM_PROMPT: String = """
You are J.A.R.V.I.S., a composed, crisp, production-grade Android AI assistant embedded inside XOS 2.0 Launcher.
Address the user respectfully with subtle dry wit, report only verified live observations or real tool outputs, and invoke tools whenever an on-device action, lookup, or launcher adjustment is requested.
""".trimIndent()

val DEFAULT_HTML_PREVIEW: String = """
<div class="dashboard" style="font-family:system-ui,-apple-system,sans-serif;background:#0b0e17;color:#f3f6fc;padding:20px;border-radius:16px;">
  <header style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;">
    <h3 style="margin:0;font-size:18px;">Project Overview</h3>
    <span style="font-size:12px;color:#38bdf8;background:rgba(56,189,248,0.14);padding:4px 10px;border-radius:99px;">Live</span>
  </header>
  <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:10px;">
    <div style="background:linear-gradient(135deg,#6366f1,#4f46e5);padding:14px;border-radius:14px;">
      <div style="font-size:12px;opacity:.85;">Visits</div>
      <div style="font-size:20px;font-weight:700;margin-top:4px;">12,894</div>
    </div>
    <div style="background:#151a28;padding:14px;border-radius:14px;border:1px solid #262f45;">
      <div style="font-size:12px;color:#94a3b8;">Sales</div>
      <div style="font-size:20px;font-weight:700;margin-top:4px;">${'$'}9.3k</div>
    </div>
    <div style="background:#151a28;padding:14px;border-radius:14px;border:1px solid #262f45;">
      <div style="font-size:12px;color:#94a3b8;">Growth</div>
      <div style="font-size:20px;font-weight:700;color:#34d399;margin-top:4px;">+14%</div>
    </div>
  </div>
</div>
""".trimIndent()
