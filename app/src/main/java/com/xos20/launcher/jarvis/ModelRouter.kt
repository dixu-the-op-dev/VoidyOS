package com.xos20.launcher.jarvis

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

sealed interface RouterChatEvent {
    data class UsingModel(val model: GroqModel, val switchedNotice: String? = null) : RouterChatEvent
    data class RequestCaptured(val captured: CapturedChatRequest) : RouterChatEvent
    data class Token(val delta: String) : RouterChatEvent
    data class ToolCalls(val calls: List<OpenAiToolCall>) : RouterChatEvent
    data object Completed : RouterChatEvent
    data class Error(val statusCode: Int, val message: String, val isInvalidKey: Boolean = false) : RouterChatEvent
}

data class ModelTestResult(
    val modelId: String,
    val success: Boolean,
    val latencyMs: Long,
    val responsePreview: String,
    val error: String = ""
)

class ModelRouter(
    private val modelRepository: ModelRepository,
    private val groqClient: GroqClient = GroqClient()
) {
    private val cooldownUntilMs = ConcurrentHashMap<String, Long>()
    private val recentLogs = ArrayDeque<RequestLogEntry>(24)

    private val _diagnostics = MutableStateFlow(buildDiagnosticsSnapshot("", null, null))
    val diagnostics: StateFlow<GroqDiagnosticsSnapshot> = _diagnostics.asStateFlow()

    private var lastError: HttpErrorSnapshot? = null
    private var lastRateLimits: RateLimitSnapshot? = null

    fun snapshotDiagnostics(apiKey: String): GroqDiagnosticsSnapshot {
        val snap = buildDiagnosticsSnapshot(apiKey, lastError, lastRateLimits)
        _diagnostics.value = snap
        return snap
    }

    private fun buildDiagnosticsSnapshot(
        apiKey: String,
        err: HttpErrorSnapshot?,
        rl: RateLimitSnapshot?
    ): GroqDiagnosticsSnapshot {
        val repoState = modelRepository.current
        return GroqDiagnosticsSnapshot(
            baseUrl = GroqClient.BASE_URL,
            keyConfigured = apiKey.isNotBlank(),
            keyValid = repoState.keyValid,
            lastModelsFetchMs = repoState.lastFetchMs,
            activeModelCount = repoState.models.size,
            activeRoleModels = modelRepository.activeRoleSummary(),
            lastHttpError = err,
            lastRateLimits = rl,
            recentRequests = synchronized(recentLogs) { recentLogs.toList().reversed() },
            rawModelsJson = repoState.rawJson
        )
    }

    private fun pushLog(entry: RequestLogEntry, apiKey: String) {
        synchronized(recentLogs) {
            if (recentLogs.size >= 20) recentLogs.removeFirst()
            recentLogs.addLast(entry)
        }
        snapshotDiagnostics(apiKey)
    }

    fun streamWithFallback(
        apiKey: String,
        role: GroqRole,
        messages: JSONArray,
        tools: JSONArray?,
        perConversationOverrideId: String? = null,
        temperature: Double = 0.65,
        maxTokens: Int = 2048
    ): Flow<RouterChatEvent> = channelFlow {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            send(RouterChatEvent.Error(401, "No Groq API key configured.", isInvalidKey = true))
            return@channelFlow
        }

        // Refresh models if cache is empty or > 12h old
        modelRepository.refreshIfStale(cleanKey)

        val now = System.currentTimeMillis()
        val initialCandidates = modelRepository.orderedCandidatesForRole(role, perConversationOverrideId)
            .filter { (cooldownUntilMs[it.id] ?: 0L) <= now }
            .ifEmpty { modelRepository.orderedCandidatesForRole(role, perConversationOverrideId) }

        if (initialCandidates.isEmpty()) {
            val errMsg = modelRepository.current.lastFetchError
                ?: "No active Groq models discovered yet. Tap Refresh in Models."
            send(RouterChatEvent.Error(404, errMsg, isInvalidKey = !modelRepository.current.keyValid))
            return@channelFlow
        }

        var attemptIdx = 0
        var switchedFrom: String? = null
        val candidates = initialCandidates.toMutableList()
        var completed = false

        while (attemptIdx < candidates.size && !completed) {
            val candidate = candidates[attemptIdx]
            val passTools = if (tools != null && candidate.supportsTools && candidate.id !in modelRepository.current.noToolsIds) {
                tools
            } else {
                null
            }
            val notice = if (switchedFrom != null) "Switched to ${candidate.id}" else null
            send(RouterChatEvent.UsingModel(candidate, notice))

            val startedAt = System.currentTimeMillis()
            var emittedTokens = false
            var gotToolCalls = false
            var promptTok = 0
            var completionTok = 0
            var retrySameWithoutTools = false
            var moveNextReason: String? = null
            var fatalInvalidKey: String? = null

            groqClient.streamChatCompletion(
                apiKey = cleanKey,
                modelId = candidate.id,
                role = role,
                messages = messages,
                tools = passTools,
                temperature = temperature,
                maxTokens = maxTokens,
                onRequestBuilt = { cap -> trySend(RouterChatEvent.RequestCaptured(cap)) }
            ).collect { ev ->
                when (ev) {
                    is GroqStreamEvent.Token -> {
                        emittedTokens = true
                        send(RouterChatEvent.Token(ev.delta))
                    }
                    is GroqStreamEvent.ToolCalls -> {
                        gotToolCalls = true
                        send(RouterChatEvent.ToolCalls(ev.calls))
                    }
                    is GroqStreamEvent.Usage -> {
                        promptTok = ev.promptTokens
                        completionTok = ev.completionTokens
                    }
                    is GroqStreamEvent.RateLimit -> {
                        lastRateLimits = ev.snapshot
                    }
                    GroqStreamEvent.Completed -> {
                        val elapsed = System.currentTimeMillis() - startedAt
                        modelRepository.recordLatency(candidate.id, elapsed)
                        modelRepository.markKeyValid(true)
                        pushLog(
                            RequestLogEntry(
                                timestampMs = System.currentTimeMillis(),
                                modelId = candidate.id,
                                role = role.label,
                                latencyMs = elapsed,
                                promptTokens = promptTok,
                                completionTokens = completionTok,
                                statusCode = 200,
                                success = true
                            ),
                            cleanKey
                        )
                        completed = true
                        send(RouterChatEvent.Completed)
                    }
                    is GroqStreamEvent.Error -> {
                        val elapsed = System.currentTimeMillis() - startedAt
                        lastError = HttpErrorSnapshot(
                            statusCode = ev.statusCode,
                            message = ev.message,
                            modelId = candidate.id,
                            timestampMs = System.currentTimeMillis()
                        )
                        pushLog(
                            RequestLogEntry(
                                timestampMs = System.currentTimeMillis(),
                                modelId = candidate.id,
                                role = role.label,
                                latencyMs = elapsed,
                                promptTokens = promptTok,
                                completionTokens = completionTok,
                                statusCode = ev.statusCode,
                                success = false,
                                note = ev.message.take(90)
                            ),
                            cleanKey
                        )

                        when {
                            ev.statusCode == 401 -> {
                                modelRepository.markKeyValid(false)
                                fatalInvalidKey = ev.message.ifBlank { "Invalid Groq API key (401)." }
                            }
                            ev.isToolUnsupported && passTools != null -> {
                                modelRepository.markNoTools(candidate.id)
                                retrySameWithoutTools = true
                            }
                            ev.isModelUnavailable -> {
                                modelRepository.removeUnavailableModel(candidate.id)
                                moveNextReason = "Model unavailable (${ev.statusCode})"
                            }
                            ev.statusCode == 429 -> {
                                val waitSec = ev.retryAfterSeconds.coerceIn(5, 120)
                                cooldownUntilMs[candidate.id] = System.currentTimeMillis() + waitSec * 1000L
                                moveNextReason = "Rate limit 429 (${waitSec}s cooldown)"
                            }
                            else -> {
                                moveNextReason = "HTTP ${ev.statusCode}: ${ev.message}"
                            }
                        }
                    }
                }
            }

            if (fatalInvalidKey != null) {
                send(RouterChatEvent.Error(401, fatalInvalidKey!!, isInvalidKey = true))
                return@channelFlow
            }

            if (completed) break

            if (retrySameWithoutTools && !emittedTokens && !gotToolCalls) {
                // Retry once on same model without OpenAI tools schema, or advance if it fails again
                var secondAttemptOk = false
                val start2 = System.currentTimeMillis()
                groqClient.streamChatCompletion(
                    apiKey = cleanKey,
                    modelId = candidate.id,
                    role = role,
                    messages = messages,
                    tools = null,
                    temperature = temperature,
                    maxTokens = maxTokens
                ).collect { ev2 ->
                    when (ev2) {
                        is GroqStreamEvent.Token -> send(RouterChatEvent.Token(ev2.delta))
                        is GroqStreamEvent.RateLimit -> lastRateLimits = ev2.snapshot
                        GroqStreamEvent.Completed -> {
                            val elapsed = System.currentTimeMillis() - start2
                            modelRepository.recordLatency(candidate.id, elapsed)
                            pushLog(
                                RequestLogEntry(System.currentTimeMillis(), candidate.id, role.label, elapsed, 0, 0, 200, true, "No-tools retry"),
                                cleanKey
                            )
                            secondAttemptOk = true
                            completed = true
                            send(RouterChatEvent.Completed)
                        }
                        is GroqStreamEvent.Error -> Unit
                        is GroqStreamEvent.ToolCalls -> send(RouterChatEvent.ToolCalls(ev2.calls))
                        is GroqStreamEvent.Usage -> Unit
                    }
                }
                if (secondAttemptOk) break
            }

            if (emittedTokens && !gotToolCalls) {
                // Partial tokens already streamed to user; terminate gracefully
                completed = true
                send(RouterChatEvent.Completed)
                break
            }

            switchedFrom = candidate.id
            attemptIdx++
            if (attemptIdx >= candidates.size) {
                val msg = lastError?.let { "All models failed. Last (${it.modelId}): ${it.message}" }
                    ?: (moveNextReason ?: "All candidate Groq models failed.")
                send(RouterChatEvent.Error(lastError?.statusCode ?: 500, msg, isInvalidKey = false))
            }
        }
    }

    suspend fun testModel(apiKey: String, modelId: String): ModelTestResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ModelTestResult(modelId, false, 0L, "", "Groq API key is missing")
        }
        val start = System.currentTimeMillis()
        val msgs = JSONArray().put(JSONObject().put("role", "user").put("content", "Reply with OK"))
        val sb = StringBuilder()
        var errMsg = ""
        var code = 200
        groqClient.streamChatCompletion(
            apiKey = cleanKey,
            modelId = modelId,
            role = GroqRole.FAST,
            messages = msgs,
            tools = null,
            temperature = 0.0,
            maxTokens = 16
        ).collect { ev ->
            when (ev) {
                is GroqStreamEvent.Token -> sb.append(ev.delta)
                is GroqStreamEvent.RateLimit -> lastRateLimits = ev.snapshot
                is GroqStreamEvent.Error -> {
                    errMsg = ev.message
                    code = ev.statusCode
                    lastError = HttpErrorSnapshot(ev.statusCode, ev.message, modelId, System.currentTimeMillis())
                }
                else -> Unit
            }
        }
        val elapsed = System.currentTimeMillis() - start
        val ok = errMsg.isEmpty() && sb.isNotBlank()
        if (ok) modelRepository.recordLatency(modelId, elapsed)
        pushLog(
            RequestLogEntry(
                timestampMs = System.currentTimeMillis(),
                modelId = modelId,
                role = "Test",
                latencyMs = elapsed,
                promptTokens = 6,
                completionTokens = 2,
                statusCode = if (ok) 200 else code,
                success = ok,
                note = if (ok) "Test OK" else errMsg
            ),
            cleanKey
        )
        ModelTestResult(
            modelId = modelId,
            success = ok,
            latencyMs = elapsed,
            responsePreview = sb.toString().trim(),
            error = errMsg
        )
    }
}
