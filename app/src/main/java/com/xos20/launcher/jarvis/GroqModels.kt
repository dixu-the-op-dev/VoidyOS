package com.xos20.launcher.jarvis

import org.json.JSONObject

enum class ModelKind(val label: String) {
    CHAT("Chat & Reasoning"),
    STT("Speech-to-Text (Ears)"),
    TTS("Text-to-Speech (Voice)"),
    GUARD("Safety & Guard"),
    OTHER("Other")
}

enum class GroqRole(val id: String, val label: String, val subtitle: String) {
    BRAIN("brain", "Brain", "Primary reasoning & multi-step tool calling"),
    FAST("fast", "Fast", "Ultra-low latency voice & quick queries"),
    VISION("vision", "Vision", "Screen captures & attached image analysis"),
    REASONING("reasoning", "Reasoning", "Deep analytical & multi-step planning"),
    EARS("ears", "Ears", "Whisper speech-to-text transcription"),
    VOICE("voice", "Voice", "Groq TTS or Android on-device voice")
}

data class GroqModel(
    val id: String,
    val ownedBy: String = "",
    val contextWindow: Int = 8192,
    val active: Boolean = true,
    val created: Long = 0L,
    val kind: ModelKind = ModelKind.CHAT,
    val supportsVision: Boolean = false,
    val supportsReasoning: Boolean = false,
    val supportsTools: Boolean = true
) {
    val contextBadge: String
        get() = when {
            contextWindow >= 1_000_000 -> "${contextWindow / 1_000_000}M"
            contextWindow >= 1000 -> "${contextWindow / 1000}k"
            else -> "$contextWindow"
        }
}

data class OpenAiToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String
)

data class RateLimitSnapshot(
    val limitRequests: String = "",
    val remainingRequests: String = "",
    val limitTokens: String = "",
    val remainingTokens: String = "",
    val resetRequests: String = "",
    val resetTokens: String = "",
    val retryAfterSeconds: Int = 0,
    val capturedAtMs: Long = 0L
)

data class RequestLogEntry(
    val timestampMs: Long,
    val modelId: String,
    val role: String,
    val latencyMs: Long,
    val promptTokens: Int,
    val completionTokens: Int,
    val statusCode: Int,
    val success: Boolean,
    val note: String = ""
)

data class HttpErrorSnapshot(
    val statusCode: Int = 0,
    val message: String = "",
    val modelId: String = "",
    val timestampMs: Long = 0L
)

data class GroqDiagnosticsSnapshot(
    val baseUrl: String = GroqClient.BASE_URL,
    val keyConfigured: Boolean = false,
    val keyValid: Boolean = true,
    val lastModelsFetchMs: Long = 0L,
    val activeModelCount: Int = 0,
    val activeRoleModels: Map<GroqRole, String> = emptyMap(),
    val lastHttpError: HttpErrorSnapshot? = null,
    val lastRateLimits: RateLimitSnapshot? = null,
    val recentRequests: List<RequestLogEntry> = emptyList(),
    val rawModelsJson: String = ""
)

sealed interface GroqStreamEvent {
    data class Token(val delta: String) : GroqStreamEvent
    data class ToolCalls(val calls: List<OpenAiToolCall>) : GroqStreamEvent
    data class Usage(val promptTokens: Int, val completionTokens: Int, val totalTokens: Int) : GroqStreamEvent
    data class RateLimit(val snapshot: RateLimitSnapshot) : GroqStreamEvent
    data object Completed : GroqStreamEvent
    data class Error(
        val statusCode: Int,
        val message: String,
        val retryAfterSeconds: Int = 0,
        val isToolUnsupported: Boolean = false,
        val isModelUnavailable: Boolean = false
    ) : GroqStreamEvent
}

data class CapturedChatRequest(
    val modelId: String,
    val role: GroqRole,
    val endpointUrl: String,
    val payloadJson: String,
    val estimatedTokens: Int,
    val timestampMs: Long = System.currentTimeMillis()
) {
    fun prettyJson(): String = runCatching {
        JSONObject(payloadJson).toString(2)
    }.getOrDefault(payloadJson)
}
