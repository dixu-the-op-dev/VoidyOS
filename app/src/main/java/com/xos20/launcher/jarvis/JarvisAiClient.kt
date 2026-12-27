package com.xos20.launcher.jarvis

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.util.LruCache
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

sealed interface JarvisStreamEvent {
    data class EngineResolved(val engineLabel: String) : JarvisStreamEvent
    data class Token(val delta: String) : JarvisStreamEvent
    data object Completed : JarvisStreamEvent
    data class Error(val message: String) : JarvisStreamEvent
}

data class JarvisImageResult(
    val uriString: String,
    val displayPath: String,
    val error: String? = null
)

class JarvisAiClient(private val context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val ttsAudioCache = LruCache<String, GeminiSynthesizedAudio>(24)

    fun resolveEngineForPrompt(
        preferred: JarvisEngine,
        settings: JarvisSettingsState,
        prompt: String,
        hasMediaAttachment: Boolean
    ): JarvisEngine {
        val hasGroq = settings.groqApiKey.isNotBlank()
        return when (preferred) {
            JarvisEngine.GROQ_FAST -> if (hasGroq) JarvisEngine.GROQ_FAST else JarvisEngine.GEMINI_HYDROGEN
            JarvisEngine.GEMINI_HYDROGEN -> JarvisEngine.GEMINI_HYDROGEN
            JarvisEngine.AUTO -> {
                if (hasMediaAttachment) return JarvisEngine.GEMINI_HYDROGEN
                if (isCodingOrComplexPrompt(prompt)) return JarvisEngine.GEMINI_HYDROGEN
                if (hasGroq) JarvisEngine.GROQ_FAST else JarvisEngine.GEMINI_HYDROGEN
            }
        }
    }

    fun isCodingOrComplexPrompt(prompt: String): Boolean {
        val lower = prompt.lowercase()
        val keywords = listOf(
            "code", "kotlin", "python", "html", "css", "javascript", "typescript", "sql",
            "refactor", "architecture", "algorithm", "compile", "debug", "stacktrace",
            "compose", "android studio", "regex", "json schema", "write a script"
        )
        return keywords.any { lower.contains(it) } || prompt.length > 420
    }

    fun streamChat(
        engine: JarvisEngine,
        settings: JarvisSettingsState,
        systemInstruction: String,
        history: List<JarvisMessageEntity>,
        userPrompt: String,
        attachmentUri: String?
    ): Flow<JarvisStreamEvent> = channelFlow {
        val resolved = resolveEngineForPrompt(
            preferred = engine,
            settings = settings,
            prompt = userPrompt,
            hasMediaAttachment = !attachmentUri.isNullOrBlank()
        )

        if (resolved == JarvisEngine.GROQ_FAST && settings.groqApiKey.isNotBlank()) {
            send(JarvisStreamEvent.EngineResolved("Groq Fast (${settings.groqModelId.ifBlank { "auto" }})"))
            val request = buildGroqRequest(settings, systemInstruction, history, userPrompt)
            val err = executeSseCall(request, isGroq = true) { delta ->
                trySend(JarvisStreamEvent.Token(delta))
            }
            if (err != null) {
                send(JarvisStreamEvent.Error(err))
            } else {
                send(JarvisStreamEvent.Completed)
            }
            return@channelFlow
        }

        val primaryId = normalizeGeminiModelId(settings.geminiModelId)
        val primaryLevel = if (primaryId == MODEL_GEMINI_FALLBACK) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        send(JarvisStreamEvent.EngineResolved("Gemini AI ($primaryId)"))

        val attachedBmp = decodeImageBitmap(attachmentUri, maxDim = 1024)
        val promptContents = buildList<Content> {
            history.takeLast(14).forEach { msg ->
                if (msg.content.isNotBlank()) {
                    val role = if (msg.role == "assistant") "model" else "user"
                    add(content(role) { text(msg.content) })
                }
            }
            add(
                content("user") {
                    if (attachedBmp != null) image(attachedBmp)
                    text(userPrompt)
                }
            )
        }

        var emittedAny = false
        try {
            val primaryModel = createFirebaseTextModel(primaryId, primaryLevel, systemInstruction)
            val fallbackModel = createFirebaseTextModel(MODEL_GEMINI_FALLBACK, ThinkingLevel.MINIMAL, systemInstruction)

            runWithFirebaseFailover(primaryModel, fallbackModel) { model ->
                emittedAny = false
                model.generateContentStream(promptContents).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        send(JarvisStreamEvent.Token(delta))
                    }
                }
            }
            send(JarvisStreamEvent.Completed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat failed", e)
            if (!emittedAny) {
                send(JarvisStreamEvent.Error(e.localizedMessage ?: "Gemini request failed"))
            } else {
                send(JarvisStreamEvent.Completed)
            }
        } finally {
            if (attachedBmp != null && !attachedBmp.isRecycled) {
                runCatching { attachedBmp.recycle() }
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun normalizeGeminiModelId(raw: String): String {
        val clean = raw.trim()
        return when {
            clean.isBlank() -> MODEL_GEMINI_PRIMARY
            clean.contains("2.5") -> MODEL_GEMINI_PRIMARY
            else -> clean
        }
    }

    private fun createFirebaseTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                temperature = 0.7f
                maxOutputTokens = 4096
            },
            systemInstruction = if (systemInstruction.isNotBlank()) content { text(systemInstruction) } else null
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFirebaseFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini timed out; failing over to $MODEL_GEMINI_FALLBACK", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini transient error; failing over to $MODEL_GEMINI_FALLBACK", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun executeSseCall(
        request: Request,
        isGroq: Boolean,
        onDelta: (String) -> Unit
    ): String? = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) {
                    cont.resume(if (call.isCanceled()) null else "Network error (${e.localizedMessage ?: "connection failed"})")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    val body = res.body
                    if (!res.isSuccessful || body == null) {
                        val errBody = runCatching { body?.string().orEmpty() }.getOrDefault("")
                        val parsedErr = extractApiError(errBody).ifBlank { "HTTP ${res.code} ${res.message}" }
                        if (cont.isActive) cont.resume(parsedErr)
                        return
                    }
                    try {
                        readSseStream(source = body.source(), isGroq = isGroq, onDelta = onDelta)
                        if (cont.isActive) cont.resume(null)
                    } catch (t: Throwable) {
                        if (cont.isActive) {
                            cont.resume(if (call.isCanceled()) null else "Stream interrupted: ${t.localizedMessage ?: "unknown error"}")
                        }
                    }
                }
            }
        })
    }

    private fun buildGroqRequest(
        settings: JarvisSettingsState,
        systemInstruction: String,
        history: List<JarvisMessageEntity>,
        userPrompt: String
    ): Request {
        val messagesArr = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemInstruction))
            history.takeLast(14).forEach { msg ->
                val role = if (msg.role == "assistant") "assistant" else "user"
                if (msg.content.isNotBlank()) {
                    put(JSONObject().put("role", role).put("content", msg.content))
                }
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val payload = JSONObject()
            .put("model", settings.groqModelId)
            .put("stream", true)
            .put("temperature", 0.65)
            .put("max_tokens", 2048)
            .put("messages", messagesArr)
            .toString()

        return Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer ${settings.groqApiKey}")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun buildGeminiRequest(
        settings: JarvisSettingsState,
        systemInstruction: String,
        history: List<JarvisMessageEntity>,
        userPrompt: String,
        attachmentUri: String?
    ): Request {
        val contentsArr = JSONArray()
        history.takeLast(14).forEach { msg ->
            if (msg.content.isNotBlank()) {
                val role = if (msg.role == "assistant") "model" else "user"
                contentsArr.put(
                    JSONObject()
                        .put("role", role)
                        .put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                )
            }
        }
        val userParts = JSONArray().put(JSONObject().put("text", userPrompt))
        encodeImageAttachment(attachmentUri)?.let { (mime, b64) ->
            userParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", mime).put("data", b64)
                )
            )
        }
        contentsArr.put(JSONObject().put("role", "user").put("parts", userParts))

        val payload = JSONObject()
            .put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            )
            .put("contents", contentsArr)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.7)
                    .put("maxOutputTokens", 4096)
            )
            .toString()

        val modelId = settings.geminiModelId.ifBlank { "gemini-4-hydrogen" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:streamGenerateContent?alt=sse&key=${settings.geminiApiKey}"
        return Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun readSseStream(
        source: BufferedSource,
        isGroq: Boolean,
        onDelta: (String) -> Unit
    ) {
        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            if (data.isEmpty() || data == "[DONE]") continue

            val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
            if (isGroq) {
                val choices = json.optJSONArray("choices") ?: continue
                if (choices.length() > 0) {
                    val deltaObj = choices.optJSONObject(0)?.optJSONObject("delta")
                    val content = deltaObj?.optString("content").orEmpty()
                    if (content.isNotEmpty()) onDelta(content)
                }
            } else {
                val candidates = json.optJSONArray("candidates") ?: continue
                if (candidates.length() > 0) {
                    val parts = candidates.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts") ?: continue
                    for (i in 0 until parts.length()) {
                        val txt = parts.optJSONObject(i)?.optString("text").orEmpty()
                        if (txt.isNotEmpty()) onDelta(txt)
                    }
                }
            }
        }
    }

    suspend fun generateImage(
        prompt: String,
        aspectRatio: String,
        settings: JarvisSettingsState
    ): JarvisImageResult = withContext(Dispatchers.IO) {
        val normalizedRatio = when (aspectRatio.trim()) {
            "16:9", "9:16", "4:3", "3:4", "1:1" -> aspectRatio.trim()
            else -> "1:1"
        }

        val firebaseBytes = runCatching {
            val imgModel = Firebase.ai.generativeModel(
                modelName = MODEL_GEMINI_IMAGE,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
                }
            )
            val resp = withTimeout(35_000L) {
                imgModel.generateContent("$prompt (aspect ratio $normalizedRatio)")
            }
            resp.inlineDataParts.firstOrNull { it.inlineData.isNotEmpty() }?.inlineData
        }.getOrNull()

        val apiKey = settings.geminiApiKey.trim()
        val imageModel = settings.imageModelId.ifBlank { "imagen-3.0-generate-002" }
        val finalBytes = firebaseBytes
            ?: if (apiKey.isNotBlank()) callImagenPredict(apiKey, imageModel, prompt, normalizedRatio) else null

        if (finalBytes == null || finalBytes.isEmpty()) {
            return@withContext JarvisImageResult(
                uriString = "",
                displayPath = "",
                error = "Image generation returned no image bytes."
            )
        }

        saveImageBytesToPicturesJarvis(finalBytes)
    }

    private fun callImagenPredict(
        apiKey: String,
        model: String,
        prompt: String,
        aspectRatio: String
    ): ByteArray? {
        return runCatching {
            val payload = JSONObject()
                .put("instances", JSONArray().put(JSONObject().put("prompt", prompt)))
                .put(
                    "parameters",
                    JSONObject()
                        .put("sampleCount", 1)
                        .put("aspectRatio", aspectRatio)
                )
                .toString()

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$model:predict?key=$apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string().orEmpty()
                val preds = JSONObject(body).optJSONArray("predictions") ?: return null
                if (preds.length() == 0) return null
                val b64 = preds.getJSONObject(0).optString("bytesBase64Encoded")
                if (b64.isBlank()) null else Base64.decode(b64, Base64.DEFAULT)
            }
        }.getOrNull()
    }

    private fun callGeminiInlineImage(apiKey: String, prompt: String): ByteArray? {
        return runCatching {
            val payload = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE"))
                )
                .toString()

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent?key=$apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string().orEmpty()
                val candidates = JSONObject(body).optJSONArray("candidates") ?: return null
                val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                    ?: return null
                for (i in 0 until parts.length()) {
                    val inlineData = parts.optJSONObject(i)?.optJSONObject("inlineData")
                        ?: parts.optJSONObject(i)?.optJSONObject("inline_data")
                    val data = inlineData?.optString("data")
                    if (!data.isNullOrBlank()) {
                        return@runCatching Base64.decode(data, Base64.DEFAULT)
                    }
                }
                null
            }
        }.getOrNull()
    }

    suspend fun saveBitmapOrUriToGallery(uriString: String): JarvisImageResult = withContext(Dispatchers.IO) {
        val bytes = runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (bytes == null || bytes.isEmpty()) {
            JarvisImageResult(uriString, "", "Could not read generated image bytes.")
        } else {
            saveImageBytesToPicturesJarvis(bytes)
        }
    }

    private fun saveImageBytesToPicturesJarvis(bytes: ByteArray): JarvisImageResult {
        val filename = "jarvis_img_${System.currentTimeMillis()}.png"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Jarvis")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return JarvisImageResult(uri.toString(), "Pictures/Jarvis/$filename")
                }
            }
            val dir = File(context.filesDir, "jarvis_pictures").apply { mkdirs() }
            val file = File(dir, filename)
            file.writeBytes(bytes)
            JarvisImageResult(Uri.fromFile(file).toString(), "Pictures/Jarvis/$filename")
        } catch (t: Throwable) {
            val dir = File(context.filesDir, "jarvis_pictures").apply { mkdirs() }
            val file = File(dir, filename)
            file.writeBytes(bytes)
            JarvisImageResult(Uri.fromFile(file).toString(), file.absolutePath, t.message)
        }
    }

    private fun decodeImageBitmap(attachmentUri: String?, maxDim: Int): Bitmap? {
        if (attachmentUri.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(attachmentUri)
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (!mime.startsWith("image/")) return null
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return null
                val scaled = scaleBitmapIfNeeded(bmp, maxDim)
                if (scaled !== bmp && !bmp.isRecycled) bmp.recycle()
                scaled
            }
        }.getOrNull()
    }

    private fun encodeImageAttachment(attachmentUri: String?): Pair<String, String>? {
        val scaled = decodeImageBitmap(attachmentUri, 1024) ?: return null
        return try {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            "image/jpeg" to Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } finally {
            if (!scaled.isRecycled) scaled.recycle()
        }
    }

    private fun scaleBitmapIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bmp.width, bmp.height)
        if (maxSide <= maxDim) return bmp
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        return Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * ratio).toInt().coerceAtLeast(1),
            (bmp.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    data class GeminiSynthesizedAudio(
        val pcmOrEncodedBytes: ByteArray,
        val mimeType: String,
        val sampleRate: Int = 24000
    )

    data class TtsSynthesisResult(
        val audio: GeminiSynthesizedAudio? = null,
        val errorMessage: String? = null
    )

    suspend fun synthesizeSpeechWithGemini(
        text: String,
        settings: JarvisSettingsState
    ): GeminiSynthesizedAudio? = synthesizeSpeechWithGeminiResult(text, settings).audio

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeSpeechWithGeminiResult(
        text: String,
        settings: JarvisSettingsState
    ): TtsSynthesisResult = withContext(Dispatchers.IO) {
        val cleanText = text.trim().take(700)
        if (cleanText.isBlank()) return@withContext TtsSynthesisResult(errorMessage = "Empty speech text.")
        val requestedRaw = settings.voiceName.ifBlank { JarvisSecurityStore.DEFAULT_VOICE_NAME }
        if (requestedRaw.equals("System", ignoreCase = true) || requestedRaw.equals("Friday", ignoreCase = true)) {
            return@withContext TtsSynthesisResult(errorMessage = "Device voice '$requestedRaw' selected instead of Charon.")
        }
        val requestedVoice = JarvisVoiceLoop.resolveEffectiveGeminiVoice(requestedRaw)

        val cacheKey = "${requestedVoice.lowercase(Locale.US)}|$cleanText"
        ttsAudioCache.get(cacheKey)?.let { cached ->
            return@withContext TtsSynthesisResult(audio = cached)
        }

        var firebaseError: String? = null
        try {
            val ttsModel = Firebase.ai.generativeModel(
                modelName = MODEL_GEMINI_TTS,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(Voice(requestedVoice))
                }
            )
            val response = withTimeout(25_000L) {
                ttsModel.generateContent(cleanText)
            }
            val part = response.inlineDataParts.firstOrNull { it.inlineData.isNotEmpty() }
            if (part != null) {
                val mime = part.mimeType.ifBlank { "audio/L16;rate=24000" }
                val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
                val audio = GeminiSynthesizedAudio(
                    pcmOrEncodedBytes = part.inlineData,
                    mimeType = mime,
                    sampleRate = rate
                )
                ttsAudioCache.put(cacheKey, audio)
                return@withContext TtsSynthesisResult(audio = audio)
            }
            firebaseError = "Google $requestedVoice returned no audio data."
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI TTS ($requestedVoice) failed", e)
            firebaseError = e.localizedMessage ?: "Google $requestedVoice voice failed."
        }

        val apiKey = settings.geminiApiKey.trim()
        if (apiKey.isNotBlank()) {
            val restAudio = synthesizeViaLegacyRest(apiKey, cleanText, requestedVoice)
            if (restAudio != null) {
                ttsAudioCache.put(cacheKey, restAudio)
                return@withContext TtsSynthesisResult(audio = restAudio)
            }
        }
        TtsSynthesisResult(errorMessage = firebaseError ?: "Google $requestedVoice voice unavailable.")
    }

    private fun synthesizeViaLegacyRest(
        apiKey: String,
        cleanText: String,
        requestedVoice: String
    ): GeminiSynthesizedAudio? {
        return runCatching {
            val payload = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", cleanText))
                        )
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put(
                            "speechConfig",
                            JSONObject().put(
                                "voiceConfig",
                                JSONObject().put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().put("voiceName", requestedVoice)
                                )
                            )
                        )
                )
                .toString()

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$MODEL_GEMINI_TTS:generateContent?key=$apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val parts = JSONObject(body)
                    .optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts") ?: return@use null
                for (i in 0 until parts.length()) {
                    val inline = parts.optJSONObject(i)?.optJSONObject("inlineData")
                        ?: parts.optJSONObject(i)?.optJSONObject("inline_data")
                    val b64 = inline?.optString("data").orEmpty()
                    if (b64.isNotBlank()) {
                        val mime = inline?.optString("mimeType")
                            ?.ifBlank { inline.optString("mime_type") }
                            .orEmpty()
                            .ifBlank { "audio/L16;rate=24000" }
                        val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
                        return@use GeminiSynthesizedAudio(
                            pcmOrEncodedBytes = Base64.decode(b64, Base64.DEFAULT),
                            mimeType = mime,
                            sampleRate = rate
                        )
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun extractApiError(raw: String): String {
        return runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
    }

    companion object {
        private const val TAG = "JarvisAiClient"
        private const val MODEL_GEMINI_PRIMARY = "gemini-4-hydrogen"
        private const val MODEL_GEMINI_FALLBACK = "gemini-3.5-flash-lite"
        private const val MODEL_GEMINI_TTS = "gemini-3.1-flash-tts-preview"
        private const val MODEL_GEMINI_IMAGE = "gemini-3-pro-image-preview"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
