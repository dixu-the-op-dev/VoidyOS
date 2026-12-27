package com.xos20.launcher.jarvis

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class GroqModelsFetchResult(
    val success: Boolean,
    val statusCode: Int,
    val models: List<GroqModel> = emptyList(),
    val rawJson: String = "",
    val errorMessage: String = ""
)

data class GroqTranscriptionResult(
    val success: Boolean,
    val statusCode: Int,
    val text: String = "",
    val errorMessage: String = "",
    val latencyMs: Long = 0L
)

data class GroqVerboseSegment(
    val text: String,
    val noSpeechProb: Double,
    val avgLogprob: Double
)

data class GroqVerboseTranscriptionResult(
    val success: Boolean,
    val statusCode: Int,
    val text: String = "",
    val rawText: String = "",
    val segments: List<GroqVerboseSegment> = emptyList(),
    val errorMessage: String = "",
    val latencyMs: Long = 0L
)

class GroqClient(
    private val baseUrl: String = BASE_URL
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun fetchModels(apiKey: String): GroqModelsFetchResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext GroqModelsFetchResult(
                success = false,
                statusCode = 0,
                errorMessage = "Groq API key is missing."
            )
        }
        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/models")
            .header("Authorization", "Bearer $cleanKey")
            .header("Accept", "application/json")
            .get()
            .build()

        runCatching {
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val err = extractGroqErrorMessage(raw).ifBlank { "HTTP ${res.code} ${res.message}" }
                    return@use GroqModelsFetchResult(
                        success = false,
                        statusCode = res.code,
                        rawJson = raw,
                        errorMessage = err
                    )
                }
                val parsed = ModelRepository.parseModelsJson(raw)
                GroqModelsFetchResult(
                    success = true,
                    statusCode = res.code,
                    models = parsed,
                    rawJson = raw
                )
            }
        }.getOrElse { err ->
            GroqModelsFetchResult(
                success = false,
                statusCode = -1,
                errorMessage = err.localizedMessage ?: "Network error"
            )
        }
    }

    fun buildChatPayloadJson(
        modelId: String,
        messages: JSONArray,
        tools: JSONArray?,
        stream: Boolean = true,
        temperature: Double = 0.65,
        maxTokens: Int = 2048
    ): String {
        val obj = JSONObject()
            .put("model", modelId)
            .put("messages", messages)
            .put("stream", stream)
            .put("temperature", temperature)
            .put("max_tokens", maxTokens)
        if (tools != null && tools.length() > 0) {
            obj.put("tools", tools)
            obj.put("tool_choice", "auto")
        }
        return obj.toString()
    }

    fun streamChatCompletion(
        apiKey: String,
        modelId: String,
        role: GroqRole,
        messages: JSONArray,
        tools: JSONArray?,
        temperature: Double = 0.65,
        maxTokens: Int = 2048,
        onRequestBuilt: (CapturedChatRequest) -> Unit = {}
    ): Flow<GroqStreamEvent> = callbackFlow {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            trySend(GroqStreamEvent.Error(401, "Groq API key is missing."))
            close()
            return@callbackFlow
        }
        val endpoint = "${baseUrl.trimEnd('/')}/chat/completions"
        val payloadJson = buildChatPayloadJson(
            modelId = modelId,
            messages = messages,
            tools = tools,
            stream = true,
            temperature = temperature,
            maxTokens = maxTokens
        )
        onRequestBuilt(
            CapturedChatRequest(
                modelId = modelId,
                role = role,
                endpointUrl = endpoint,
                payloadJson = payloadJson,
                estimatedTokens = (payloadJson.length / 3.5f).toInt()
            )
        )

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $cleanKey")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(payloadJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) {
                    trySend(
                        GroqStreamEvent.Error(
                            statusCode = -1,
                            message = e.localizedMessage ?: "Network timeout or connection failed"
                        )
                    )
                }
                close()
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    val rateSnapshot = extractRateLimitSnapshot(res)
                    trySend(GroqStreamEvent.RateLimit(rateSnapshot))

                    val body = res.body
                    if (!res.isSuccessful || body == null) {
                        val rawErr = runCatching { body?.string().orEmpty() }.getOrDefault("")
                        val msg = extractGroqErrorMessage(rawErr).ifBlank { "HTTP ${res.code} ${res.message}" }
                        val retryAfter = res.header("retry-after")?.toIntOrNull()
                            ?: rateSnapshot.retryAfterSeconds
                        trySend(
                            GroqStreamEvent.Error(
                                statusCode = res.code,
                                message = msg,
                                retryAfterSeconds = retryAfter,
                                isToolUnsupported = isToolUnsupportedError(res.code, msg),
                                isModelUnavailable = isModelUnavailableError(res.code, msg)
                            )
                        )
                        close()
                        return
                    }

                    try {
                        val assembledToolCalls = mutableMapOf<Int, MutableToolCallBuffer>()
                        var promptTokens = 0
                        var completionTokens = 0
                        var totalTokens = 0

                        readOpenAiSseStream(
                            source = body.source(),
                            onContentDelta = { delta ->
                                trySend(GroqStreamEvent.Token(delta))
                            },
                            onToolDelta = { idx, idPart, namePart, argsPart ->
                                val buf = assembledToolCalls.getOrPut(idx) { MutableToolCallBuffer() }
                                if (idPart.isNotEmpty()) buf.id = idPart
                                if (namePart.isNotEmpty()) buf.name.append(namePart)
                                if (argsPart.isNotEmpty()) buf.arguments.append(argsPart)
                            },
                            onUsage = { p, c, t ->
                                promptTokens = p
                                completionTokens = c
                                totalTokens = t
                            }
                        )

                        if (assembledToolCalls.isNotEmpty()) {
                            val calls = assembledToolCalls.toSortedMap().values.mapNotNull { buf ->
                                val name = buf.name.toString().trim()
                                if (name.isEmpty()) null
                                else OpenAiToolCall(
                                    id = buf.id.ifBlank { "call_${System.nanoTime()}" },
                                    name = name,
                                    argumentsJson = buf.arguments.toString().ifBlank { "{}" }
                                )
                            }
                            if (calls.isNotEmpty()) {
                                trySend(GroqStreamEvent.ToolCalls(calls))
                            }
                        }
                        if (totalTokens > 0 || promptTokens > 0 || completionTokens > 0) {
                            trySend(GroqStreamEvent.Usage(promptTokens, completionTokens, totalTokens))
                        }
                        trySend(GroqStreamEvent.Completed)
                    } catch (t: Throwable) {
                        if (!call.isCanceled()) {
                            trySend(
                                GroqStreamEvent.Error(
                                    statusCode = -2,
                                    message = t.localizedMessage ?: "Stream read interrupted"
                                )
                            )
                        }
                    } finally {
                        close()
                    }
                }
            }
        })

        awaitClose { call.cancel() }
    }.flowOn(Dispatchers.IO)

    suspend fun transcribeAudioWav(
        apiKey: String,
        modelId: String,
        wavFile: File,
        language: String? = null
    ): GroqTranscriptionResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext GroqTranscriptionResult(false, 401, errorMessage = "Groq API key is missing.")
        }
        val startMs = System.currentTimeMillis()
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", modelId)
            .addFormDataPart("response_format", "json")
            .apply {
                if (!language.isNullOrBlank()) {
                    addFormDataPart("language", language)
                }
            }
            .addFormDataPart(
                "file",
                wavFile.name,
                wavFile.asRequestBody("audio/wav".toMediaType())
            )
            .build()

        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/audio/transcriptions")
            .header("Authorization", "Bearer $cleanKey")
            .post(multipart)
            .build()

        runCatching {
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val latency = System.currentTimeMillis() - startMs
                if (!res.isSuccessful) {
                    val err = extractGroqErrorMessage(raw).ifBlank { "HTTP ${res.code} ${res.message}" }
                    return@use GroqTranscriptionResult(false, res.code, errorMessage = err, latencyMs = latency)
                }
                val text = runCatching { JSONObject(raw).optString("text").trim() }.getOrDefault("")
                GroqTranscriptionResult(true, res.code, text = text, latencyMs = latency)
            }
        }.getOrElse { err ->
            GroqTranscriptionResult(
                success = false,
                statusCode = -1,
                errorMessage = err.localizedMessage ?: "Audio upload failed",
                latencyMs = System.currentTimeMillis() - startMs
            )
        }
    }

    suspend fun transcribeAudioVerbose(
        apiKey: String,
        modelId: String,
        wavFile: File,
        language: String? = null,
        prompt: String? = null
    ): GroqVerboseTranscriptionResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext GroqVerboseTranscriptionResult(false, 401, errorMessage = "Groq API key is missing.")
        }
        val startMs = System.currentTimeMillis()
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", modelId)
            .addFormDataPart("temperature", "0")
            .addFormDataPart("response_format", "verbose_json")
            .apply {
                if (!language.isNullOrBlank()) {
                    addFormDataPart("language", language.trim())
                }
                if (!prompt.isNullOrBlank()) {
                    addFormDataPart("prompt", prompt.trim().take(240))
                }
            }
            .addFormDataPart(
                "file",
                wavFile.name,
                wavFile.asRequestBody("audio/wav".toMediaType())
            )
            .build()

        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/audio/transcriptions")
            .header("Authorization", "Bearer $cleanKey")
            .post(multipart)
            .build()

        runCatching {
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val latency = System.currentTimeMillis() - startMs
                if (!res.isSuccessful) {
                    val err = extractGroqErrorMessage(raw).ifBlank { "HTTP ${res.code} ${res.message}" }
                    return@use GroqVerboseTranscriptionResult(false, res.code, errorMessage = err, latencyMs = latency)
                }
                parseVerboseWhisperResponse(raw, res.code, latency)
            }
        }.getOrElse { err ->
            GroqVerboseTranscriptionResult(
                success = false,
                statusCode = -1,
                errorMessage = err.localizedMessage ?: "Audio upload failed",
                latencyMs = System.currentTimeMillis() - startMs
            )
        }
    }

    private fun parseVerboseWhisperResponse(
        rawJson: String,
        statusCode: Int,
        latencyMs: Long
    ): GroqVerboseTranscriptionResult {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return GroqVerboseTranscriptionResult(false, statusCode, errorMessage = "Invalid Whisper JSON", latencyMs = latencyMs)
        val rawText = obj.optString("text", "").trim()
        val segArr = obj.optJSONArray("segments")
        if (segArr == null || segArr.length() == 0) {
            return GroqVerboseTranscriptionResult(
                success = true,
                statusCode = statusCode,
                text = rawText,
                rawText = rawText,
                latencyMs = latencyMs
            )
        }
        val segments = mutableListOf<GroqVerboseSegment>()
        val kept = mutableListOf<String>()
        for (i in 0 until segArr.length()) {
            val seg = segArr.optJSONObject(i) ?: continue
            val segText = seg.optString("text", "").trim()
            val noSpeechProb = seg.optDouble("no_speech_prob", 0.0)
            val avgLogprob = seg.optDouble("avg_logprob", -0.2)
            segments.add(GroqVerboseSegment(segText, noSpeechProb, avgLogprob))
            val isSilenceHallucination = noSpeechProb > 0.65 || avgLogprob < -1.15
            if (!isSilenceHallucination && segText.isNotEmpty()) {
                kept.add(segText)
            }
        }
        val filteredText = kept.joinToString(" ").replace(Regex("\\s+"), " ").trim()
        return GroqVerboseTranscriptionResult(
            success = true,
            statusCode = statusCode,
            text = filteredText,
            rawText = rawText,
            segments = segments,
            latencyMs = latencyMs
        )
    }

    private fun readOpenAiSseStream(
        source: BufferedSource,
        onContentDelta: (String) -> Unit,
        onToolDelta: (index: Int, id: String, name: String, args: String) -> Unit,
        onUsage: (prompt: Int, completion: Int, total: Int) -> Unit
    ) {
        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            if (data.isEmpty() || data == "[DONE]") continue

            val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
            val usage = json.optJSONObject("usage")
                ?: json.optJSONObject("x_groq")?.optJSONObject("usage")
            if (usage != null) {
                onUsage(
                    usage.optInt("prompt_tokens", 0),
                    usage.optInt("completion_tokens", 0),
                    usage.optInt("total_tokens", 0)
                )
            }

            val choices = json.optJSONArray("choices") ?: continue
            if (choices.length() == 0) continue
            val choice0 = choices.optJSONObject(0) ?: continue
            val delta = choice0.optJSONObject("delta") ?: choice0.optJSONObject("message") ?: continue

            val content = delta.optString("content", "")
            if (content.isNotEmpty() && content != "null") {
                onContentDelta(content)
            }

            val toolCalls = delta.optJSONArray("tool_calls")
            if (toolCalls != null) {
                for (i in 0 until toolCalls.length()) {
                    val tc = toolCalls.optJSONObject(i) ?: continue
                    val idx = tc.optInt("index", i)
                    val id = tc.optString("id", "")
                    val fn = tc.optJSONObject("function")
                    val name = fn?.optString("name", "").orEmpty()
                    val args = fn?.optString("arguments", "").orEmpty()
                    onToolDelta(idx, id, name, args)
                }
            }
        }
    }

    private fun extractRateLimitSnapshot(res: Response): RateLimitSnapshot = RateLimitSnapshot(
        limitRequests = res.header("x-ratelimit-limit-requests").orEmpty(),
        remainingRequests = res.header("x-ratelimit-remaining-requests").orEmpty(),
        limitTokens = res.header("x-ratelimit-limit-tokens").orEmpty(),
        remainingTokens = res.header("x-ratelimit-remaining-tokens").orEmpty(),
        resetRequests = res.header("x-ratelimit-reset-requests").orEmpty(),
        resetTokens = res.header("x-ratelimit-reset-tokens").orEmpty(),
        retryAfterSeconds = res.header("retry-after")?.toIntOrNull() ?: 0,
        capturedAtMs = System.currentTimeMillis()
    )

    private class MutableToolCallBuffer {
        var id: String = ""
        val name = StringBuilder()
        val arguments = StringBuilder()
    }

    companion object {
        const val BASE_URL = "https://api.groq.com/openai/v1"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun extractGroqErrorMessage(raw: String): String {
            if (raw.isBlank()) return ""
            return runCatching {
                val obj = JSONObject(raw)
                obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: obj.optString("message")
            }.getOrDefault("")
        }

        fun isToolUnsupportedError(code: Int, message: String): Boolean {
            if (code != 400 && code != 422) return false
            val low = message.lowercase()
            return low.contains("tool") ||
                low.contains("function calling") ||
                low.contains("tools are not supported") ||
                low.contains("tool_choice")
        }

        fun isModelUnavailableError(code: Int, message: String): Boolean {
            if (code == 404) return true
            if (code != 400) return false
            val low = message.lowercase()
            return low.contains("model_not_found") ||
                low.contains("does not exist") ||
                low.contains("decommissioned") ||
                low.contains("not available") ||
                low.contains("model not found")
        }
    }
}
