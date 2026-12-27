package com.xos20.launcher.jarvis

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class ModelRepositoryState(
    val models: List<GroqModel> = emptyList(),
    val lastFetchMs: Long = 0L,
    val rawJson: String = "",
    val noToolsIds: Set<String> = emptySet(),
    val favoriteIds: Set<String> = emptySet(),
    val pinnedRoles: Map<GroqRole, String> = emptyMap(),
    val latencyEmaMs: Map<String, Long> = emptyMap(),
    val isRefreshing: Boolean = false,
    val keyValid: Boolean = true,
    val lastFetchError: String? = null
)

class ModelRepository(
    context: Context,
    private val client: GroqClient = GroqClient()
) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadPersistedState())
    val state: StateFlow<ModelRepositoryState> = _state.asStateFlow()

    val current: ModelRepositoryState
        get() = _state.value

    private fun loadPersistedState(): ModelRepositoryState {
        val raw = sp.getString(KEY_RAW_JSON, "").orEmpty()
        val lastFetch = sp.getLong(KEY_LAST_FETCH_MS, 0L)
        val noTools = sp.getStringSet(KEY_NO_TOOLS, emptySet())?.toSet() ?: emptySet()
        val favs = sp.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
        val pinned = mutableMapOf<GroqRole, String>()
        GroqRole.entries.forEach { role ->
            val v = sp.getString("$KEY_PIN_PREFIX${role.id}", "").orEmpty().trim()
            if (v.isNotEmpty()) pinned[role] = v
        }
        val latencyMap = mutableMapOf<String, Long>()
        runCatching {
            val lObj = JSONObject(sp.getString(KEY_LATENCY_JSON, "{}").orEmpty())
            val keys = lObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                latencyMap[k] = lObj.optLong(k, 0L)
            }
        }
        val parsed = if (raw.isNotBlank()) {
            parseModelsJson(raw).map { it.copy(supportsTools = it.supportsTools && it.id !in noTools) }
        } else {
            emptyList()
        }
        return ModelRepositoryState(
            models = parsed,
            lastFetchMs = lastFetch,
            rawJson = raw,
            noToolsIds = noTools,
            favoriteIds = favs,
            pinnedRoles = pinned,
            latencyEmaMs = latencyMap
        )
    }

    suspend fun refreshIfStale(apiKey: String): GroqModelsFetchResult? {
        val clean = apiKey.trim()
        if (clean.isEmpty()) return null
        val cur = _state.value
        val age = System.currentTimeMillis() - cur.lastFetchMs
        if (cur.models.isNotEmpty() && age in 0 until CACHE_TTL_MS) {
            return null
        }
        return forceRefresh(clean)
    }

    suspend fun forceRefresh(apiKey: String): GroqModelsFetchResult {
        val clean = apiKey.trim()
        if (clean.isEmpty()) {
            _state.value = _state.value.copy(isRefreshing = false, lastFetchError = "No Groq API key saved.")
            return GroqModelsFetchResult(false, 0, errorMessage = "No Groq API key saved.")
        }
        _state.value = _state.value.copy(isRefreshing = true, lastFetchError = null)
        val result = client.fetchModels(clean)
        if (result.success) {
            val noTools = _state.value.noToolsIds
            val models = result.models.map { it.copy(supportsTools = it.supportsTools && it.id !in noTools) }
            val now = System.currentTimeMillis()
            sp.edit()
                .putString(KEY_RAW_JSON, result.rawJson)
                .putLong(KEY_LAST_FETCH_MS, now)
                .apply()
            _state.value = _state.value.copy(
                models = models,
                lastFetchMs = now,
                rawJson = result.rawJson,
                isRefreshing = false,
                keyValid = true,
                lastFetchError = null
            )
        } else {
            _state.value = _state.value.copy(
                isRefreshing = false,
                keyValid = result.statusCode != 401,
                lastFetchError = result.errorMessage
            )
        }
        return result
    }

    fun applyModelsFromJson(rawJson: String) {
        val noTools = _state.value.noToolsIds
        val models = parseModelsJson(rawJson).map { it.copy(supportsTools = it.supportsTools && it.id !in noTools) }
        val now = System.currentTimeMillis()
        sp.edit()
            .putString(KEY_RAW_JSON, rawJson)
            .putLong(KEY_LAST_FETCH_MS, now)
            .apply()
        _state.value = _state.value.copy(
            models = models,
            lastFetchMs = now,
            rawJson = rawJson,
            keyValid = true,
            lastFetchError = null
        )
    }

    fun markKeyValid(valid: Boolean) {
        _state.value = _state.value.copy(keyValid = valid)
    }

    fun markNoTools(modelId: String) {
        val nextSet = _state.value.noToolsIds + modelId
        sp.edit().putStringSet(KEY_NO_TOOLS, nextSet).apply()
        val updated = _state.value.models.map {
            if (it.id == modelId) it.copy(supportsTools = false) else it
        }
        _state.value = _state.value.copy(noToolsIds = nextSet, models = updated)
    }

    fun removeUnavailableModel(modelId: String) {
        val updated = _state.value.models.filterNot { it.id == modelId }
        val nextPinned = _state.value.pinnedRoles.filterValues { it != modelId }
        if (nextPinned.size != _state.value.pinnedRoles.size) {
            val ed = sp.edit()
            GroqRole.entries.forEach { r ->
                if (!nextPinned.containsKey(r)) ed.remove("$KEY_PIN_PREFIX${r.id}")
            }
            ed.apply()
        }
        _state.value = _state.value.copy(models = updated, pinnedRoles = nextPinned)
    }

    fun toggleFavorite(modelId: String) {
        val cur = _state.value.favoriteIds
        val next = if (modelId in cur) cur - modelId else cur + modelId
        sp.edit().putStringSet(KEY_FAVORITES, next).apply()
        _state.value = _state.value.copy(favoriteIds = next)
    }

    fun pinModelForRole(role: GroqRole, modelId: String?) {
        val next = _state.value.pinnedRoles.toMutableMap()
        val ed = sp.edit()
        if (modelId.isNullOrBlank()) {
            next.remove(role)
            ed.remove("$KEY_PIN_PREFIX${role.id}")
        } else {
            next[role] = modelId
            ed.putString("$KEY_PIN_PREFIX${role.id}", modelId)
        }
        ed.apply()
        _state.value = _state.value.copy(pinnedRoles = next)
    }

    fun recordLatency(modelId: String, latencyMs: Long) {
        if (latencyMs <= 0L) return
        val curMap = _state.value.latencyEmaMs.toMutableMap()
        val prev = curMap[modelId]
        val ema = if (prev == null || prev <= 0L) latencyMs else ((prev * 7L + latencyMs * 3L) / 10L)
        curMap[modelId] = ema
        val obj = JSONObject()
        curMap.forEach { (k, v) -> obj.put(k, v) }
        sp.edit().putString(KEY_LATENCY_JSON, obj.toString()).apply()
        _state.value = _state.value.copy(latencyEmaMs = curMap)
    }

    fun activeModelsByKind(): Map<ModelKind, List<GroqModel>> =
        _state.value.models.groupBy { it.kind }

    fun orderedCandidatesForRole(
        role: GroqRole,
        perConversationOverrideId: String? = null
    ): List<GroqModel> {
        val cur = _state.value
        val active = cur.models.filter { it.active }
        if (active.isEmpty()) return emptyList()

        val pinnedId = perConversationOverrideId?.takeIf { it.isNotBlank() } ?: cur.pinnedRoles[role]
        val ranked = rankForRole(role, active, cur.favoriteIds, cur.noToolsIds, cur.latencyEmaMs)
        if (pinnedId.isNullOrBlank()) return ranked
        val pinnedModel = active.firstOrNull { it.id == pinnedId } ?: return ranked
        return listOf(pinnedModel) + ranked.filterNot { it.id == pinnedModel.id }
    }

    fun resolveBestModelForRole(
        role: GroqRole,
        perConversationOverrideId: String? = null
    ): GroqModel? = orderedCandidatesForRole(role, perConversationOverrideId).firstOrNull()

    fun resolveAccurateSttModel(): GroqModel? {
        val stt = _state.value.models.filter { it.active && it.kind == ModelKind.STT }
        if (stt.isEmpty()) return null
        return stt.sortedByDescending { m ->
            val low = m.id.lowercase(Locale.US)
            var s = 0
            if (low.contains("large-v3") && !low.contains("turbo")) s += 300
            else if (low.contains("large-v3")) s += 200
            else if (low.contains("large")) s += 150
            if (m.id in _state.value.favoriteIds) s += 40
            s
        }.firstOrNull()
    }

    fun resolveFastTurboSttModel(): GroqModel? {
        val stt = _state.value.models.filter { it.active && it.kind == ModelKind.STT }
        if (stt.isEmpty()) return null
        return stt.sortedByDescending { m ->
            val low = m.id.lowercase(Locale.US)
            var s = 0
            if (low.contains("turbo")) s += 300
            if (low.contains("distil")) s += 160
            if (low.contains("large")) s += 80
            s
        }.firstOrNull()
    }

    fun activeRoleSummary(): Map<GroqRole, String> = buildMap {
        GroqRole.entries.forEach { role ->
            val m = resolveBestModelForRole(role)
            put(role, m?.id ?: if (role == GroqRole.VOICE) "Android TextToSpeech (Local)" else "None discovered")
        }
    }

    companion object {
        private const val PREFS_NAME = "jarvis_groq_models"
        private const val KEY_RAW_JSON = "raw_models_json"
        private const val KEY_LAST_FETCH_MS = "last_fetch_ms"
        private const val KEY_NO_TOOLS = "no_tools_ids"
        private const val KEY_FAVORITES = "favorite_ids"
        private const val KEY_PIN_PREFIX = "pinned_role_"
        private const val KEY_LATENCY_JSON = "latency_ema_json"
        const val CACHE_TTL_MS = 12L * 3600L * 1000L

        fun parseModelsJson(rawJson: String): List<GroqModel> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching {
                val root = JSONObject(rawJson)
                val data = root.optJSONArray("data") ?: return emptyList()
                buildList {
                    for (i in 0 until data.length()) {
                        val obj = data.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        if (id.isEmpty()) continue
                        val active = if (obj.has("active")) obj.optBoolean("active", true) else true
                        if (!active) continue
                        val ownedBy = obj.optString("owned_by", "")
                        val contextWindow = obj.optInt("context_window", 8192).coerceAtLeast(1024)
                        val created = obj.optLong("created", 0L)
                        val kind = classifyKind(id, ownedBy)
                        val vision = detectVision(id)
                        val reasoning = detectReasoning(id)
                        add(
                            GroqModel(
                                id = id,
                                ownedBy = ownedBy,
                                contextWindow = contextWindow,
                                active = true,
                                created = created,
                                kind = kind,
                                supportsVision = vision,
                                supportsReasoning = reasoning,
                                supportsTools = (kind == ModelKind.CHAT)
                            )
                        )
                    }
                }.sortedBy { it.id }
            }.getOrDefault(emptyList())
        }

        fun classifyKind(id: String, ownedBy: String = ""): ModelKind {
            val low = "${id.lowercase(Locale.US)} ${ownedBy.lowercase(Locale.US)}"
            return when {
                low.contains("whisper") || low.contains("stt") || low.contains("transcrib") -> ModelKind.STT
                low.contains("tts") || low.contains("playai") || low.contains("orpheus") || low.contains("speech") -> ModelKind.TTS
                low.contains("guard") || low.contains("safeguard") || low.contains("shield") -> ModelKind.GUARD
                low.contains("embed") || low.contains("rerank") -> ModelKind.OTHER
                else -> ModelKind.CHAT
            }
        }

        fun detectVision(id: String): Boolean {
            val low = id.lowercase(Locale.US)
            return low.contains("vision") ||
                low.contains("-vl") ||
                low.contains("llava") ||
                low.contains("scout") ||
                low.contains("maverick") ||
                low.contains("multimodal")
        }

        fun detectReasoning(id: String): Boolean {
            val low = id.lowercase(Locale.US)
            return low.contains("-r1") ||
                low.contains("deepseek") ||
                low.contains("qwq") ||
                low.contains("qwen3") ||
                low.contains("reasoning") ||
                low.contains("thinking") ||
                low.contains("gpt-oss-120b") ||
                low.contains("compound")
        }

        private fun extractParamScaleScore(id: String): Int {
            val match = Regex("(\\d+)b\\b", RegexOption.IGNORE_CASE).find(id)
            return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 16
        }

        fun rankForRole(
            role: GroqRole,
            activeModels: List<GroqModel>,
            favoriteIds: Set<String> = emptySet(),
            noToolsIds: Set<String> = emptySet(),
            latencyEmaMs: Map<String, Long> = emptyMap()
        ): List<GroqModel> {
            return when (role) {
                GroqRole.EARS -> {
                    activeModels.filter { it.kind == ModelKind.STT }
                        .sortedByDescending { m ->
                            val low = m.id.lowercase(Locale.US)
                            var s = 0
                            if (m.id in favoriteIds) s += 200
                            if (low.contains("turbo")) s += 120
                            if (low.contains("large-v3")) s += 100
                            if (low.contains("distil")) s += 40
                            s
                        }
                }

                GroqRole.VOICE -> {
                    activeModels.filter { it.kind == ModelKind.TTS }
                        .sortedByDescending { m ->
                            var s = 0
                            if (m.id in favoriteIds) s += 200
                            if (m.id.contains("english", true) || m.id.contains("en", true)) s += 50
                            s
                        }
                }

                GroqRole.VISION -> {
                    val chat = activeModels.filter { it.kind == ModelKind.CHAT }
                    val visionCapable = chat.filter { it.supportsVision }
                    val pool = visionCapable.ifEmpty { chat }
                    pool.sortedByDescending { m ->
                        var s = 0
                        if (m.supportsVision) s += 1000
                        if (m.id in favoriteIds) s += 200
                        if (m.id !in noToolsIds && m.supportsTools) s += 50
                        s += (m.contextWindow / 2048).coerceAtMost(80)
                        s
                    }
                }

                GroqRole.REASONING -> {
                    val chat = activeModels.filter { it.kind == ModelKind.CHAT }
                    chat.sortedByDescending { m ->
                        var s = 0
                        if (m.supportsReasoning) s += 1000
                        if (m.id in favoriteIds) s += 200
                        if (m.id !in noToolsIds && m.supportsTools) s += 40
                        s += extractParamScaleScore(m.id).coerceAtMost(400)
                        s += (m.contextWindow / 4096).coerceAtMost(60)
                        s
                    }
                }

                GroqRole.FAST -> {
                    val chat = activeModels.filter { it.kind == ModelKind.CHAT }
                    chat.sortedByDescending { m ->
                        val low = m.id.lowercase(Locale.US)
                        var s = 0
                        if (m.id in favoriteIds) s += 150
                        if (low.contains("instant")) s += 320
                        if (low.contains("flash") || low.contains("fast") || low.contains("mini")) s += 260
                        if (low.contains("8b") || low.contains("9b") || low.contains("scout")) s += 220
                        if (low.contains("20b") || low.contains("17b")) s += 140
                        if (low.contains("70b") || low.contains("120b")) s -= 80
                        if (m.id !in noToolsIds && m.supportsTools) s += 60
                        val ema = latencyEmaMs[m.id]
                        if (ema != null && ema > 0) {
                            s += (1000L / ema.coerceAtLeast(50L)).toInt().coerceAtMost(100)
                        }
                        s
                    }
                }

                GroqRole.BRAIN -> {
                    val chat = activeModels.filter { it.kind == ModelKind.CHAT }
                    chat.sortedByDescending { m ->
                        val low = m.id.lowercase(Locale.US)
                        var s = 0
                        if (m.id in favoriteIds) s += 180
                        if (m.id !in noToolsIds && m.supportsTools) s += 300
                        val params = extractParamScaleScore(m.id)
                        s += params.coerceAtMost(450)
                        if (low.contains("versatile") || low.contains("maverick") || low.contains("qwen")) s += 160
                        if (low.contains("compound")) s += 140
                        if (low.contains("instant")) s -= 30
                        s += (m.contextWindow / 4096).coerceAtMost(80)
                        s
                    }
                }
            }
        }
    }
}
