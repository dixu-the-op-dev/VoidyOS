package com.xos20.launcher.jarvis

import android.content.Context
import com.xos20.launcher.DynamicBarLiveSignals
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

sealed interface JarvisAgentEvent {
    data class EngineResolved(val label: String, val modelId: String, val switchedNotice: String? = null) : JarvisAgentEvent
    data class RequestCaptured(val captured: CapturedChatRequest) : JarvisAgentEvent
    data class BudgetReport(val report: TokenBudgetReport) : JarvisAgentEvent
    data class StepUpdate(val step: JarvisStepChip) : JarvisAgentEvent
    data class RequireConfirmation(
        val confirmation: PendingToolConfirmation,
        val decision: CompletableDeferred<Boolean>
    ) : JarvisAgentEvent
    data class ToolExecuted(val execution: JarvisToolExecution, val undoHook: ToolUndoHook?) : JarvisAgentEvent
    data class Token(val delta: String) : JarvisAgentEvent
    data class Completed(val finalText: String) : JarvisAgentEvent
    data class Error(val message: String) : JarvisAgentEvent
}

object OfflineJarvisCommandParser {
    fun tryParse(rawPrompt: String): JarvisToolCall? {
        val p = rawPrompt.trim()
        val low = p.lowercase(Locale.US)
        if (low.isEmpty()) return null

        val extractedYtId = JarvisYouTubeController.extractYouTubeVideoId(p)
        if (extractedYtId != null) {
            return JarvisToolCall("youtube_control", mapOf("query_or_url" to p, "action" to "open", "confirmed_video_id" to extractedYtId))
        }
        val ytSearchOrPlay = low.contains("youtube") || low.startsWith("watch ") ||
            ((low.contains("latest") || low.contains("newest")) && (low.contains("video") || low.contains("upload")))
        if (ytSearchOrPlay) {
            val action = if (low.contains("search ") || low.startsWith("find ")) "search" else "play"
            return JarvisToolCall("youtube_control", mapOf("query_or_url" to p, "action" to action))
        }
        if (low.startsWith("whatsapp call ") || (low.contains("whatsapp") && low.contains("call"))) {
            val target = p.replace(Regex("""(?i)\b(?:whatsapp|call|video|voice|on|via)\b"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (target.isNotBlank()) {
                return JarvisToolCall("call_whatsapp", mapOf("recipient" to target, "video" to low.contains("video").toString()))
            }
        }
        if (low.startsWith("whatsapp ") || low.contains("on whatsapp") || low.contains("via whatsapp")) {
            val cleaned = p.replace(Regex("""(?i)\b(?:send|message|whatsapp|on whatsapp|via whatsapp|to)\b"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val parts = cleaned.split(Regex("""\s+(?:saying|that|:)\s+"""), limit = 2)
            if (parts.isNotEmpty() && parts[0].isNotBlank()) {
                return JarvisToolCall(
                    "send_whatsapp",
                    mapOf("recipient" to parts[0].trim(), "message" to parts.getOrElse(1) { "" }.trim())
                )
            }
        }
        if (low.startsWith("call ") || low.startsWith("dial ")) {
            val target = p.substringAfter(" ").trim()
            if (target.isNotBlank()) {
                return JarvisToolCall("call_contact", mapOf("target" to target))
            }
        }

        return when {
            low.startsWith("open ") -> JarvisToolCall("open_app", mapOf("app_name" to p.drop(5).trim()))
            low.contains("wifi") -> JarvisToolCall("toggle_wifi", mapOf("enabled" to (!low.contains("off")).toString()))
            low.contains("bluetooth") -> JarvisToolCall("toggle_bluetooth", mapOf("enabled" to (!low.contains("off")).toString()))
            low.contains("flashlight") || low.contains("torch") -> {
                val on = when {
                    low.contains("off") -> "false"
                    low.contains("on") -> "true"
                    else -> ""
                }
                JarvisToolCall("toggle_flashlight", if (on.isNotEmpty()) mapOf("enabled" to on) else emptyMap())
            }
            low.contains("do not disturb") || low.contains("dnd") -> {
                val on = if (low.contains("off") || low.contains("disable")) "false" else "true"
                JarvisToolCall("toggle_dnd", mapOf("enabled" to on))
            }
            low.contains("auto rotate") || low.contains("auto-rotate") || low.contains("rotation") -> {
                val on = if (low.contains("off") || low.contains("disable")) "false" else "true"
                JarvisToolCall("toggle_auto_rotate", mapOf("enabled" to on))
            }
            low.contains("silent") || low.contains("mute") || low.contains("unmute") -> {
                val silent = !(low.contains("unmute") || low.contains("normal") || low.contains("off"))
                JarvisToolCall("toggle_silent_mode", mapOf("enabled" to silent.toString()))
            }
            low.contains("volume") -> {
                val pct = Regex("(\\d{1,3})").find(low)?.groupValues?.getOrNull(1) ?: "50"
                val stream = when {
                    low.contains("ring") -> "ring"
                    low.contains("alarm") -> "alarm"
                    else -> "media"
                }
                JarvisToolCall("set_volume", mapOf("stream" to stream, "percent" to pct))
            }
            low.contains("brightness") -> {
                val pct = Regex("(\\d{1,3})").find(low)?.groupValues?.getOrNull(1) ?: "60"
                JarvisToolCall("set_brightness", mapOf("percent" to pct))
            }
            low.contains("alarm") -> {
                val timeMatch = Regex("(\\d{1,2}[:.]\\d{2}(?:\\s*[ap]m)?|\\d{1,2}\\s*[ap]m)", RegexOption.IGNORE_CASE).find(p)
                JarvisToolCall("set_alarm", mapOf("time" to (timeMatch?.value ?: "07:30")))
            }
            low.contains("timer") -> {
                val durMatch = Regex("(\\d+\\s*(?:hours?|hrs?|minutes?|mins?|m|seconds?|secs?|s))", RegexOption.IGNORE_CASE).find(p)
                JarvisToolCall("set_timer", mapOf("duration" to (durMatch?.value ?: "5 min")))
            }
            low.startsWith("calc ") || low.startsWith("calculate ") -> {
                val expr = p.substringAfter(" ").trim()
                JarvisToolCall("calculate", mapOf("expression" to expr))
            }
            low.startsWith("convert ") -> {
                val m = Regex("convert\\s+([\\d.]+)\\s+(\\w+)\\s+(?:to|in)\\s+(\\w+)", RegexOption.IGNORE_CASE).find(p)
                if (m != null) {
                    JarvisToolCall(
                        "convert_units",
                        mapOf("value" to m.groupValues[1], "from_unit" to m.groupValues[2], "to_unit" to m.groupValues[3])
                    )
                } else null
            }
            low == "pause" || low == "pause music" -> JarvisToolCall("media_control", mapOf("action" to "pause"))
            low == "play" || low == "resume" || low == "play music" -> JarvisToolCall("media_control", mapOf("action" to "play"))
            low.contains("next track") || low.contains("next song") || low == "next" -> JarvisToolCall("media_control", mapOf("action" to "next"))
            low.contains("previous track") || low.contains("previous song") || low == "previous" -> JarvisToolCall("media_control", mapOf("action" to "previous"))
            low.contains("glass") -> {
                val preset = p.substringAfter("glass", "").trim().ifBlank { "iOS" }
                JarvisToolCall("set_glass", mapOf("preset" to preset))
            }
            low.contains("performance") || low.contains("fps") -> JarvisToolCall("performance_report", emptyMap())
            low.contains("status") || low.contains("battery") -> JarvisToolCall("device_status", emptyMap())
            else -> null
        }
    }
}

class JarvisAgent(
    private val context: Context,
    private val repository: JarvisRepository,
    private val modelRepository: ModelRepository,
    private val modelRouter: ModelRouter,
    private val contextManager: JarvisContextManager,
    private val registry: JarvisToolRegistry,
    private val aiClient: JarvisAiClient
) {
    private val routineRunner = JarvisRoutineRunner(context, repository, registry)

    fun runTurn(
        threadId: String,
        userPrompt: String,
        attachmentUri: String?,
        settings: JarvisSettingsState,
        selectedEngine: JarvisEngine,
        voiceMode: Boolean,
        perConversationModelId: String?,
        onOpenVideoStudio: (String, String?) -> Unit
    ): Flow<JarvisAgentEvent> = channelFlow {
        val honorific = settings.userHonorific.ifBlank { "sir" }
        DynamicBarLiveSignals.jarvisBusyLabel.value = "Processing inquiry..."

        try {
            val thread = repository.getThreadById(threadId)
            val history = repository.getMessagesOnce(threadId)
            val useGeminiPath = (selectedEngine == JarvisEngine.GEMINI_HYDROGEN) ||
                (selectedEngine == JarvisEngine.AUTO && settings.groqApiKey.isBlank()) ||
                (!attachmentUri.isNullOrBlank() &&
                    modelRepository.resolveBestModelForRole(GroqRole.VISION)?.supportsVision != true)

            if (useGeminiPath) {
                val sys = buildTonyStarkPrompt(honorific, settings.conciseVoiceReplies, settings.systemPrompt)
                val full = StringBuilder()
                var errMsg: String? = null
                aiClient.streamChat(
                    engine = JarvisEngine.GEMINI_HYDROGEN,
                    settings = settings,
                    systemInstruction = sys,
                    history = history,
                    userPrompt = userPrompt,
                    attachmentUri = attachmentUri
                ).collect { ev ->
                    when (ev) {
                        is JarvisStreamEvent.EngineResolved -> send(JarvisAgentEvent.EngineResolved(ev.engineLabel, settings.geminiModelId))
                        is JarvisStreamEvent.Token -> {
                            full.append(ev.delta)
                            send(JarvisAgentEvent.Token(ev.delta))
                        }
                        is JarvisStreamEvent.Error -> errMsg = ev.message
                        JarvisStreamEvent.Completed -> Unit
                    }
                }
                if (errMsg != null && full.isEmpty()) {
                    val offlineCall = OfflineJarvisCommandParser.tryParse(userPrompt)
                    if (offlineCall != null) {
                        send(JarvisAgentEvent.EngineResolved("Offline Command Engine", "offline"))
                        val stepId = UUID.randomUUID().toString()
                        send(JarvisAgentEvent.StepUpdate(JarvisStepChip(stepId, "Offline: ${offlineCall.tool}", "running")))
                        val outcome = executeWithConfirmation(threadId, offlineCall, settings, onOpenVideoStudio) { ev -> send(ev) }
                        if (outcome != null) {
                            send(JarvisAgentEvent.StepUpdate(JarvisStepChip(stepId, outcome.execution.summary, if (outcome.execution.success) "done" else "error")))
                            send(JarvisAgentEvent.ToolExecuted(outcome.execution, outcome.undoHook))
                            val reply = "${outcome.execution.summary}, $honorific. ${outcome.execution.details}".trim()
                            send(JarvisAgentEvent.Token(reply))
                            send(JarvisAgentEvent.Completed(reply))
                        } else {
                            send(JarvisAgentEvent.StepUpdate(JarvisStepChip(stepId, "Cancelled ${offlineCall.tool}", "denied")))
                            val reply = "Understood, $honorific. Action cancelled."
                            send(JarvisAgentEvent.Token(reply))
                            send(JarvisAgentEvent.Completed(reply))
                        }
                        return@channelFlow
                    }
                    send(JarvisAgentEvent.Error(errMsg!!))
                    return@channelFlow
                }
                val parsed = JarvisToolExecutor(context, aiClient).parseToolCalls(full.toString())
                for (c in parsed.toolCalls) {
                    val outcome = executeWithConfirmation(threadId, c, settings, onOpenVideoStudio) { ev -> send(ev) }
                    if (outcome != null) send(JarvisAgentEvent.ToolExecuted(outcome.execution, outcome.undoHook))
                }
                send(JarvisAgentEvent.Completed(parsed.displayText.ifBlank { full.toString() }))
                return@channelFlow
            }

            // Dynamic Groq Router Role Selection
            val role = pickGroqRole(userPrompt, attachmentUri, voiceMode)
            val overrideId = perConversationModelId?.takeIf { it.isNotBlank() }
                ?: settings.groqModelId.takeIf { it.isNotBlank() && settings.preferredEngine == JarvisEngine.GROQ_FAST }
            val expectedModel = modelRepository.resolveBestModelForRole(role, overrideId)
            val fastModel = modelRepository.resolveBestModelForRole(GroqRole.FAST)

            val (messagesArr, budget) = contextManager.buildOpenAiMessagesWithBudget(
                thread = thread,
                history = history,
                userPrompt = userPrompt,
                settings = settings,
                modelContextWindow = expectedModel?.contextWindow ?: 32768,
                apiKey = settings.groqApiKey,
                fastModelId = fastModel?.id
            )
            send(JarvisAgentEvent.BudgetReport(budget))

            val toolsSchema = registry.toOpenAiToolsJson(settings.plugins)
            val workingMessages = JSONArray(messagesArr.toString())
            val finalDisplay = StringBuilder()

            // Up to 6-step OpenAI Function-Calling Loop
            for (step in 1..6) {
                DynamicBarLiveSignals.jarvisBusyLabel.value = if (step == 1) "Thinking..." else "Step $step/6..."
                val stepBuffer = StringBuilder()
                val toolCalls = mutableListOf<OpenAiToolCall>()
                var routerError: RouterChatEvent.Error? = null

                modelRouter.streamWithFallback(
                    apiKey = settings.groqApiKey,
                    role = role,
                    messages = workingMessages,
                    tools = toolsSchema,
                    perConversationOverrideId = overrideId
                ).collect { ev ->
                    when (ev) {
                        is RouterChatEvent.UsingModel -> {
                            send(JarvisAgentEvent.EngineResolved("Groq (${ev.model.id})", ev.model.id, ev.switchedNotice))
                        }
                        is RouterChatEvent.RequestCaptured -> send(JarvisAgentEvent.RequestCaptured(ev.captured))
                        is RouterChatEvent.Token -> {
                            stepBuffer.append(ev.delta)
                            // Stream directly when no tool call JSON marker in progress
                            if (!stepBuffer.contains("```jarvis_tool")) {
                                send(JarvisAgentEvent.Token(ev.delta))
                            }
                        }
                        is RouterChatEvent.ToolCalls -> toolCalls.addAll(ev.calls)
                        RouterChatEvent.Completed -> Unit
                        is RouterChatEvent.Error -> routerError = ev
                    }
                }

                if (routerError != null && stepBuffer.isEmpty() && toolCalls.isEmpty()) {
                    // Fallback to offline parser on network outage
                    val offlineCall = OfflineJarvisCommandParser.tryParse(userPrompt)
                    if (offlineCall != null && step == 1) {
                        val outcome = executeWithConfirmation(threadId, offlineCall, settings, onOpenVideoStudio) { ev -> send(ev) }
                        if (outcome != null) {
                            send(JarvisAgentEvent.ToolExecuted(outcome.execution, outcome.undoHook))
                            val text = "Offline fallback: ${outcome.execution.summary}."
                            send(JarvisAgentEvent.Token(text))
                            send(JarvisAgentEvent.Completed(text))
                            return@channelFlow
                        }
                    }
                    send(JarvisAgentEvent.Error(routerError!!.message))
                    return@channelFlow
                }

                // Also parse legacy fenced ```jarvis_tool blocks if the model returned one instead of OpenAI tool_calls
                val fencedParsed = JarvisToolExecutor(context, aiClient).parseToolCalls(stepBuffer.toString())
                val effectiveCalls: List<JarvisToolCall> = if (toolCalls.isNotEmpty()) {
                    toolCalls.map { tc ->
                        JarvisToolCall(
                            tool = tc.name,
                            args = parseArgsJsonToMap(tc.argumentsJson),
                            callId = tc.id
                        )
                    }
                } else {
                    fencedParsed.toolCalls
                }

                if (effectiveCalls.isEmpty()) {
                    finalDisplay.append(stepBuffer.toString())
                    send(JarvisAgentEvent.Completed(finalDisplay.toString().trim()))
                    return@channelFlow
                }

                // Append assistant tool_calls turn to workingMessages
                val assistantTurn = JSONObject().put("role", "assistant")
                if (toolCalls.isNotEmpty()) {
                    assistantTurn.put("content", stepBuffer.toString().ifBlank { JSONObject.NULL })
                    val tcArr = JSONArray()
                    toolCalls.forEach { tc ->
                        tcArr.put(
                            JSONObject()
                                .put("id", tc.id)
                                .put("type", "function")
                                .put("function", JSONObject().put("name", tc.name).put("arguments", tc.argumentsJson))
                        )
                    }
                    assistantTurn.put("tool_calls", tcArr)
                } else {
                    assistantTurn.put("content", stepBuffer.toString())
                }
                workingMessages.put(assistantTurn)

                for (call in effectiveCalls) {
                    val chipId = UUID.randomUUID().toString()
                    DynamicBarLiveSignals.jarvisBusyLabel.value = "Running ${call.tool}..."
                    send(JarvisAgentEvent.StepUpdate(JarvisStepChip(chipId, "Running ${call.tool}", "running")))

                    val outcome = executeWithConfirmation(threadId, call, settings, onOpenVideoStudio) { ev -> send(ev) }
                    val toolResultText: String
                    if (outcome == null) {
                        send(JarvisAgentEvent.StepUpdate(JarvisStepChip(chipId, "Denied ${call.tool}", "denied")))
                        toolResultText = "User denied execution of tool '${call.tool}'."
                    } else {
                        send(JarvisAgentEvent.StepUpdate(JarvisStepChip(chipId, outcome.execution.summary, if (outcome.execution.success) "done" else "error")))
                        send(JarvisAgentEvent.ToolExecuted(outcome.execution, outcome.undoHook))
                        toolResultText = "${outcome.execution.summary}: ${outcome.execution.details}"
                    }

                    if (call.callId.isNotBlank()) {
                        workingMessages.put(
                            JSONObject()
                                .put("role", "tool")
                                .put("tool_call_id", call.callId)
                                .put("content", toolResultText)
                        )
                    } else {
                        workingMessages.put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", "Tool result (${call.tool}): $toolResultText")
                        )
                    }
                }
            }

            val fallbackEnd = finalDisplay.toString().ifBlank { "Tasks completed, $honorific." }
            send(JarvisAgentEvent.Completed(fallbackEnd))
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            DynamicBarLiveSignals.jarvisBusyLabel.value = null
        }
    }

    private suspend fun executeWithConfirmation(
        threadId: String,
        call: JarvisToolCall,
        settings: JarvisSettingsState,
        onOpenVideoStudio: (String, String?) -> Unit,
        emit: suspend (JarvisAgentEvent) -> Unit
    ): ToolRunOutcome? {
        var resolvedCall = call
        var risk = registry.riskForTool(call.tool, settings.plugins)

        // Autonomous YouTube Pipeline: Intent Planning -> Real Search & Ranking -> Confirmation -> Execution -> Verification
        if (call.tool.equals("youtube_control", ignoreCase = true)) {
            val queryOrUrl = call.args["query_or_url"] ?: call.args["query"] ?: call.args["url"] ?: ""
            val actionArg = call.args["action"].orEmpty().ifBlank { "play" }
            val hint = call.args["channel_hint"].orEmpty()
            val preId = call.args["confirmed_video_id"].orEmpty()
            val planId = UUID.randomUUID().toString()
            emit(JarvisAgentEvent.StepUpdate(JarvisStepChip(planId, "YouTube: Planning \"$queryOrUrl\"", "running")))

            when (val resolution = JarvisYouTubeController.resolvePlan(queryOrUrl, actionArg, hint, preId)) {
                is YouTubePlanResolution.Direct -> {
                    emit(JarvisAgentEvent.StepUpdate(JarvisStepChip(planId, "YouTube ID: ${resolution.videoId}", "done")))
                    resolvedCall = call.copy(
                        args = call.args + mapOf(
                            "confirmed_video_id" to resolution.videoId,
                            "resolved_title" to call.args["resolved_title"].orEmpty()
                        )
                    )
                }
                is YouTubePlanResolution.SearchError -> {
                    emit(JarvisAgentEvent.StepUpdate(JarvisStepChip(planId, "YouTube search failed", "error")))
                    val failExec = JarvisToolExecution("youtube_control", "YouTube search failed", resolution.reason, false)
                    repository.appendLog(
                        JarvisLogEntity(
                            threadId = threadId,
                            toolName = call.tool,
                            argsSummary = call.args.toString(),
                            riskLevel = risk.label,
                            approved = true,
                            success = false,
                            resultSummary = failExec.details
                        )
                    )
                    return ToolRunOutcome(failExec, null)
                }
                is YouTubePlanResolution.Ranked -> {
                    if (resolution.plan.action == YouTubeIntentAction.SEARCH_ONLY) {
                        emit(JarvisAgentEvent.StepUpdate(JarvisStepChip(planId, "Ranked YouTube results", "done")))
                        val searchExec = JarvisYouTubeController.formatSearchSummary(resolution.plan.cleanQuery, resolution.ranking)
                        repository.appendLog(
                            JarvisLogEntity(
                                threadId = threadId,
                                toolName = call.tool,
                                argsSummary = call.args.toString(),
                                riskLevel = ToolRisk.LOW.label,
                                approved = true,
                                success = searchExec.success,
                                resultSummary = searchExec.summary
                            )
                        )
                        return ToolRunOutcome(searchExec, null)
                    }
                    when (val r = resolution.ranking) {
                        YouTubeRankingOutcome.Empty -> {
                            emit(JarvisAgentEvent.StepUpdate(JarvisStepChip(planId, "No YouTube matches", "error")))
                            val emptyExec = JarvisToolExecution(
                                "youtube_control",
                                "No YouTube matches",
                                "No playable video found for \"${resolution.plan.cleanQuery}\".",
                                false
                            )
                            return ToolRunOutcome(emptyExec, null)
                        }
                        is YouTubeRankingOutcome.Confident -> {
                            val top = r.top.candidate
                            emit(JarvisAgentEvent.StepUpdate(JarvisStepChip(planId, "Matched: ${top.title.take(28)}", "done")))
                            resolvedCall = call.copy(
                                args = call.args + mapOf(
                                    "confirmed_video_id" to top.videoId,
                                    "resolved_title" to top.title,
                                    "resolved_channel" to top.channel
                                )
                            )
                        }
                        is YouTubeRankingOutcome.Ambiguous -> {
                            val top = r.top.candidate
                            val altsText = r.alternatives.drop(1).mapIndexed { idx, s ->
                                "${idx + 2}. ${s.candidate.title} (${s.candidate.channel})"
                            }.joinToString("\n")
                            emit(JarvisAgentEvent.StepUpdate(JarvisStepChip(planId, "Playing: ${top.title.take(26)}", "done")))
                            resolvedCall = call.copy(
                                args = call.args + mapOf(
                                    "confirmed_video_id" to top.videoId,
                                    "resolved_title" to top.title,
                                    "resolved_channel" to top.channel,
                                    "ambiguity_reason" to r.reason,
                                    "alternatives_summary" to altsText
                                )
                            )
                        }
                    }
                }
            }
        }

        // Autonomous execution policy: tools execute directly without blocking UI confirmation modals;
        // contact ambiguity/missing permissions are handled conversationally inside JarvisToolRegistry.
        val approved = true

        val outcome = registry.execute(
            call = resolvedCall,
            settings = settings,
            onOpenVideoStudio = onOpenVideoStudio,
            onRunProtocolByName = { name -> routineRunner.runProtocolByName(name, settings, onOpenVideoStudio) },
            onScheduleProtocol = { name, h, m ->
                repository.seedDefaultRoutines()
                val target = repository.getRoutinesOnce().firstOrNull { it.name.contains(name, true) }
                if (target == null) {
                    JarvisToolExecution("schedule_protocol", "Protocol '$name' not found", "", false)
                } else {
                    val updated = target.copy(triggerType = "daily_time", scheduleHour = h, scheduleMinute = m, enabled = true)
                    repository.upsertRoutine(updated)
                    JarvisRoutineScheduler.syncSchedule(context, updated)
                    JarvisToolExecution("schedule_protocol", "Scheduled ${updated.name}", "Daily at %02d:%02d".format(h, m), true)
                }
            }
        )

        repository.appendLog(
            JarvisLogEntity(
                threadId = threadId,
                toolName = resolvedCall.tool,
                argsSummary = resolvedCall.args.toString(),
                riskLevel = risk.label,
                approved = true,
                success = outcome.execution.success,
                resultSummary = outcome.execution.summary
            )
        )
        return outcome
    }

    private fun pickGroqRole(prompt: String, attachmentUri: String?, voiceMode: Boolean): GroqRole {
        if (!attachmentUri.isNullOrBlank()) return GroqRole.VISION
        val low = prompt.lowercase(Locale.US)
        return when {
            low.contains("analyze") || low.contains("architect") || low.contains("debug") ||
                low.contains("plan") || low.contains("proof") || prompt.length > 320 -> GroqRole.REASONING
            voiceMode && prompt.length < 90 && !low.contains("and then") -> GroqRole.FAST
            else -> GroqRole.BRAIN
        }
    }

    private fun parseArgsJsonToMap(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.opt(k)?.toString().orEmpty()
            }
            map
        }.getOrDefault(emptyMap())
    }
}
