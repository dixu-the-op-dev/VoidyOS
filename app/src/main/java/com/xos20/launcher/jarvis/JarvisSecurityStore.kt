package com.xos20.launcher.jarvis

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class JarvisContextPrivacyConfig(
    val shareScreen: Boolean = false,
    val shareClipboard: Boolean = false,
    val shareMedia: Boolean = true,
    val shareNotifications: Boolean = false,
    val shareLocation: Boolean = false,
    val shareContacts: Boolean = false
)

data class JarvisSettingsState(
    val groqApiKey: String = "",
    val geminiApiKey: String = "",
    val preferredEngine: JarvisEngine = JarvisEngine.AUTO,
    val groqModelId: String = "",
    val geminiModelId: String = "gemini-4-hydrogen",
    val imageModelId: String = "imagen-3.0-generate-002",
    val systemPrompt: String = DEFAULT_JARVIS_SYSTEM_PROMPT,
    val userHonorific: String = "sir",
    val conciseVoiceReplies: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val speechRate: Float = 1.05f,
    val voiceName: String = JarvisSecurityStore.DEFAULT_VOICE_NAME,
    val voicePitch: Float = JarvisSecurityStore.DEFAULT_VOICE_PITCH,
    val wakeWordEnabled: Boolean = false,
    val vadSensitivity: Float = 0.45f,
    val threeFingerSwipeJarvisEnabled: Boolean = true,
    val threeFingerSwipeDistanceDp: Float = 56f,
    val speechLanguage: String = "auto", // "auto", "en", "hi", "hinglish"
    val reducedMotion: Boolean = false,
    val pinnedThreadIds: Set<String> = emptySet(),
    val trustedWhatsAppContacts: Set<String> = emptySet(),
    val recentSttVocab: List<String> = emptyList(),
    val contextPrivacy: JarvisContextPrivacyConfig = JarvisContextPrivacyConfig(),
    val plugins: JarvisPluginConfig = JarvisPluginConfig(),
    val encryptionBacked: Boolean = true
)

class JarvisSecurityStore(context: Context) {

    private val appContext = context.applicationContext
    private var usingEncryptedPrefs = true

    private val prefs: SharedPreferences = createSecurePrefs(appContext)
    private val legacyPrefs: SharedPreferences = appContext.getSharedPreferences("xos20", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<JarvisSettingsState> = _state.asStateFlow()

    val current: JarvisSettingsState
        get() = _state.value

    private fun createSecurePrefs(ctx: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(ctx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            usingEncryptedPrefs = true
            EncryptedSharedPreferences.create(
                ctx,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Throwable) {
            usingEncryptedPrefs = false
            ctx.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
        }
    }

    private fun loadState(): JarvisSettingsState {
        val storedGemini = prefs.getString(KEY_GEMINI_API, "")?.trim().orEmpty()
        val legacyGemini = if (storedGemini.isEmpty()) {
            legacyPrefs.getString("apiKey", "")?.trim().orEmpty()
        } else {
            storedGemini
        }
        if (storedGemini.isEmpty() && legacyGemini.isNotEmpty()) {
            prefs.edit().putString(KEY_GEMINI_API, legacyGemini).apply()
        }
        return JarvisSettingsState(
            groqApiKey = prefs.getString(KEY_GROQ_API, "")?.trim().orEmpty(),
            geminiApiKey = legacyGemini,
            preferredEngine = JarvisEngine.fromId(prefs.getString(KEY_ENGINE, JarvisEngine.AUTO.id)),
            groqModelId = prefs.getString(KEY_GROQ_MODEL, "")?.trim().orEmpty(),
            geminiModelId = prefs.getString(KEY_GEMINI_MODEL, "gemini-4-hydrogen")
                ?.ifBlank { "gemini-4-hydrogen" } ?: "gemini-4-hydrogen",
            imageModelId = prefs.getString(KEY_IMAGE_MODEL, "imagen-3.0-generate-002")
                ?.ifBlank { "imagen-3.0-generate-002" } ?: "imagen-3.0-generate-002",
            systemPrompt = prefs.getString(KEY_SYSTEM_PROMPT, DEFAULT_JARVIS_SYSTEM_PROMPT)
                ?.ifBlank { DEFAULT_JARVIS_SYSTEM_PROMPT } ?: DEFAULT_JARVIS_SYSTEM_PROMPT,
            userHonorific = prefs.getString(KEY_HONORIFIC, "sir")?.ifBlank { "sir" } ?: "sir",
            conciseVoiceReplies = prefs.getBoolean(KEY_CONCISE_VOICE, true),
            autoSpeakReplies = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.05f).coerceIn(0.7f, 1.6f),
            voiceName = prefs.getString(KEY_VOICE_NAME, DEFAULT_VOICE_NAME)
                ?.ifBlank { DEFAULT_VOICE_NAME } ?: DEFAULT_VOICE_NAME,
            voicePitch = prefs.getFloat(KEY_VOICE_PITCH, DEFAULT_VOICE_PITCH).coerceIn(0.58f, 1.15f),
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_WORD, false),
            vadSensitivity = prefs.getFloat(KEY_VAD_SENSITIVITY, 0.45f).coerceIn(0.15f, 0.9f),
            threeFingerSwipeJarvisEnabled = prefs.getBoolean(KEY_THREE_FINGER_JARVIS, true),
            threeFingerSwipeDistanceDp = prefs.getFloat(KEY_THREE_FINGER_DIST_DP, 56f).coerceIn(40f, 90f),
            speechLanguage = prefs.getString(KEY_SPEECH_LANG, "auto")?.ifBlank { "auto" } ?: "auto",
            reducedMotion = prefs.getBoolean(KEY_REDUCED_MOTION, false),
            pinnedThreadIds = prefs.getStringSet(KEY_PINNED_THREADS, emptySet())?.toSet() ?: emptySet(),
            trustedWhatsAppContacts = prefs.getStringSet(KEY_TRUSTED_WA, emptySet())?.toSet() ?: emptySet(),
            recentSttVocab = prefs.getString(KEY_RECENT_VOCAB, "").orEmpty()
                .split('|').map { it.trim() }.filter { it.isNotEmpty() }.take(24),
            contextPrivacy = JarvisContextPrivacyConfig(
                shareScreen = prefs.getBoolean(KEY_CTX_SCREEN, false),
                shareClipboard = prefs.getBoolean(KEY_CTX_CLIPBOARD, false),
                shareMedia = prefs.getBoolean(KEY_CTX_MEDIA, true),
                shareNotifications = prefs.getBoolean(KEY_CTX_NOTIFS, false),
                shareLocation = prefs.getBoolean(KEY_CTX_LOCATION, false),
                shareContacts = prefs.getBoolean(KEY_CTX_CONTACTS, false)
            ),
            plugins = JarvisPluginConfig(
                appLauncher = prefs.getBoolean(KEY_PLUGIN_APP_LAUNCHER, true),
                webBrowser = prefs.getBoolean(KEY_PLUGIN_WEB_BROWSER, true),
                imageGen = prefs.getBoolean(KEY_PLUGIN_IMAGE_GEN, true),
                ffmpegVideo = prefs.getBoolean(KEY_PLUGIN_FFMPEG, true),
                codeWebView = prefs.getBoolean(KEY_PLUGIN_CODE_WEBVIEW, true)
            ),
            encryptionBacked = usingEncryptedPrefs
        )
    }

    fun reload() {
        _state.value = loadState()
    }

    fun updateGroqApiKey(key: String) {
        val clean = key.trim()
        prefs.edit().putString(KEY_GROQ_API, clean).apply()
        _state.value = _state.value.copy(groqApiKey = clean)
    }

    fun updateGeminiApiKey(key: String) {
        val clean = key.trim()
        prefs.edit().putString(KEY_GEMINI_API, clean).apply()
        legacyPrefs.edit().putString("apiKey", clean).apply()
        _state.value = _state.value.copy(geminiApiKey = clean)
    }

    fun updatePreferredEngine(engine: JarvisEngine) {
        prefs.edit().putString(KEY_ENGINE, engine.id).apply()
        _state.value = _state.value.copy(preferredEngine = engine)
    }

    fun updateGroqModelId(modelId: String) {
        val clean = modelId.trim()
        prefs.edit().putString(KEY_GROQ_MODEL, clean).apply()
        _state.value = _state.value.copy(groqModelId = clean)
    }

    fun updateGeminiModelId(modelId: String) {
        val clean = modelId.trim().ifBlank { "gemini-4-hydrogen" }
        prefs.edit().putString(KEY_GEMINI_MODEL, clean).apply()
        _state.value = _state.value.copy(geminiModelId = clean)
    }

    fun updateImageModelId(modelId: String) {
        val clean = modelId.trim().ifBlank { "imagen-3.0-generate-002" }
        prefs.edit().putString(KEY_IMAGE_MODEL, clean).apply()
        _state.value = _state.value.copy(imageModelId = clean)
    }

    fun updateSystemPrompt(prompt: String) {
        val clean = prompt.trim().ifBlank { DEFAULT_JARVIS_SYSTEM_PROMPT }
        prefs.edit().putString(KEY_SYSTEM_PROMPT, clean).apply()
        _state.value = _state.value.copy(systemPrompt = clean)
    }

    fun updatePersona(honorific: String, conciseVoice: Boolean, autoSpeak: Boolean, speechRate: Float) {
        val cleanH = honorific.trim().ifBlank { "sir" }
        val clampedRate = speechRate.coerceIn(0.7f, 1.6f)
        prefs.edit()
            .putString(KEY_HONORIFIC, cleanH)
            .putBoolean(KEY_CONCISE_VOICE, conciseVoice)
            .putBoolean(KEY_AUTO_SPEAK, autoSpeak)
            .putFloat(KEY_SPEECH_RATE, clampedRate)
            .apply()
        _state.value = _state.value.copy(
            userHonorific = cleanH,
            conciseVoiceReplies = conciseVoice,
            autoSpeakReplies = autoSpeak,
            speechRate = clampedRate
        )
    }

    fun updateVoiceProfile(voiceName: String, voicePitch: Float) {
        val cleanName = voiceName.trim().ifBlank { DEFAULT_VOICE_NAME }
        val clampedPitch = voicePitch.coerceIn(0.58f, 1.15f)
        prefs.edit()
            .putString(KEY_VOICE_NAME, cleanName)
            .putFloat(KEY_VOICE_PITCH, clampedPitch)
            .apply()
        _state.value = _state.value.copy(
            voiceName = cleanName,
            voicePitch = clampedPitch
        )
    }

    fun updateWakeWord(enabled: Boolean, vadSensitivity: Float = _state.value.vadSensitivity) {
        val clamped = vadSensitivity.coerceIn(0.15f, 0.9f)
        prefs.edit()
            .putBoolean(KEY_WAKE_WORD, enabled)
            .putFloat(KEY_VAD_SENSITIVITY, clamped)
            .apply()
        _state.value = _state.value.copy(wakeWordEnabled = enabled, vadSensitivity = clamped)
    }

    fun updateThreeFingerGesture(enabled: Boolean, distanceDp: Float = _state.value.threeFingerSwipeDistanceDp) {
        val clamped = distanceDp.coerceIn(40f, 90f)
        prefs.edit()
            .putBoolean(KEY_THREE_FINGER_JARVIS, enabled)
            .putFloat(KEY_THREE_FINGER_DIST_DP, clamped)
            .apply()
        _state.value = _state.value.copy(
            threeFingerSwipeJarvisEnabled = enabled,
            threeFingerSwipeDistanceDp = clamped
        )
    }

    fun updateSpeechLanguage(langId: String) {
        val clean = langId.trim().lowercase().takeIf { it in setOf("auto", "en", "hi", "hinglish") } ?: "auto"
        prefs.edit().putString(KEY_SPEECH_LANG, clean).apply()
        _state.value = _state.value.copy(speechLanguage = clean)
    }

    fun updateReducedMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_MOTION, enabled).apply()
        _state.value = _state.value.copy(reducedMotion = enabled)
    }

    fun togglePinnedThread(threadId: String) {
        val cur = _state.value.pinnedThreadIds
        val next = if (threadId in cur) cur - threadId else cur + threadId
        prefs.edit().putStringSet(KEY_PINNED_THREADS, next).apply()
        _state.value = _state.value.copy(pinnedThreadIds = next)
    }

    fun setTrustedWhatsAppContact(contactKey: String, trusted: Boolean) {
        val clean = contactKey.trim().lowercase()
        if (clean.isEmpty()) return
        val next = if (trusted) _state.value.trustedWhatsAppContacts + clean else _state.value.trustedWhatsAppContacts - clean
        prefs.edit().putStringSet(KEY_TRUSTED_WA, next).apply()
        _state.value = _state.value.copy(trustedWhatsAppContacts = next)
    }

    fun recordRecentVocabTerms(words: List<String>) {
        if (words.isEmpty()) return
        val cleanNew = words.map { it.trim() }.filter { it.length >= 3 }
        val merged = (cleanNew + _state.value.recentSttVocab).distinct().take(24)
        prefs.edit().putString(KEY_RECENT_VOCAB, merged.joinToString("|")).apply()
        _state.value = _state.value.copy(recentSttVocab = merged)
    }

    fun updateContextPrivacy(transform: (JarvisContextPrivacyConfig) -> JarvisContextPrivacyConfig) {
        val next = transform(_state.value.contextPrivacy)
        prefs.edit()
            .putBoolean(KEY_CTX_SCREEN, next.shareScreen)
            .putBoolean(KEY_CTX_CLIPBOARD, next.shareClipboard)
            .putBoolean(KEY_CTX_MEDIA, next.shareMedia)
            .putBoolean(KEY_CTX_NOTIFS, next.shareNotifications)
            .putBoolean(KEY_CTX_LOCATION, next.shareLocation)
            .putBoolean(KEY_CTX_CONTACTS, next.shareContacts)
            .apply()
        _state.value = _state.value.copy(contextPrivacy = next)
    }

    fun updatePluginConfig(transform: (JarvisPluginConfig) -> JarvisPluginConfig) {
        val next = transform(_state.value.plugins)
        prefs.edit()
            .putBoolean(KEY_PLUGIN_APP_LAUNCHER, next.appLauncher)
            .putBoolean(KEY_PLUGIN_WEB_BROWSER, next.webBrowser)
            .putBoolean(KEY_PLUGIN_IMAGE_GEN, next.imageGen)
            .putBoolean(KEY_PLUGIN_FFMPEG, next.ffmpegVideo)
            .putBoolean(KEY_PLUGIN_CODE_WEBVIEW, next.codeWebView)
            .apply()
        _state.value = _state.value.copy(plugins = next)
    }

    companion object {
        private const val PREFS_NAME = "jarvis_encrypted_prefs"
        private const val KEY_GROQ_API = "groq_api_key"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_ENGINE = "preferred_engine"
        private const val KEY_GROQ_MODEL = "groq_model_id"
        private const val KEY_GEMINI_MODEL = "gemini_model_id"
        private const val KEY_IMAGE_MODEL = "image_model_id"
        private const val KEY_SYSTEM_PROMPT = "system_prompt"
        private const val KEY_HONORIFIC = "user_honorific"
        private const val KEY_CONCISE_VOICE = "concise_voice_replies"
        private const val KEY_AUTO_SPEAK = "auto_speak_replies"
        private const val KEY_SPEECH_RATE = "speech_rate"
        private const val KEY_VOICE_NAME = "voice_name"
        private const val KEY_VOICE_PITCH = "voice_pitch"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_VAD_SENSITIVITY = "vad_sensitivity"
        private const val KEY_THREE_FINGER_JARVIS = "three_finger_jarvis_enabled"
        private const val KEY_THREE_FINGER_DIST_DP = "three_finger_jarvis_distance_dp"
        private const val KEY_SPEECH_LANG = "speech_language"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
        private const val KEY_PINNED_THREADS = "pinned_thread_ids"
        private const val KEY_TRUSTED_WA = "trusted_whatsapp_contacts"
        private const val KEY_RECENT_VOCAB = "recent_stt_vocab"
        private const val KEY_CTX_SCREEN = "ctx_share_screen"
        private const val KEY_CTX_CLIPBOARD = "ctx_share_clipboard"
        private const val KEY_CTX_MEDIA = "ctx_share_media"
        private const val KEY_CTX_NOTIFS = "ctx_share_notifications"
        private const val KEY_CTX_LOCATION = "ctx_share_location"
        private const val KEY_CTX_CONTACTS = "ctx_share_contacts"
        private const val KEY_PLUGIN_APP_LAUNCHER = "plugin_app_launcher"
        private const val KEY_PLUGIN_WEB_BROWSER = "plugin_web_browser"
        private const val KEY_PLUGIN_IMAGE_GEN = "plugin_image_gen"
        private const val KEY_PLUGIN_FFMPEG = "plugin_ffmpeg_video"
        private const val KEY_PLUGIN_CODE_WEBVIEW = "plugin_code_webview"

        const val DEFAULT_VOICE_NAME = "Charon"
        const val DEFAULT_VOICE_PITCH = 0.76f

        val VOICE_PRESETS = listOf(
            Triple("Charon", "Charon (Jarvis AI)", 0.76f),
            Triple("Friday", "Friday (Independent)", 0.96f),
            Triple("System", "Device Default", 1.00f)
        )

        val GEMINI_MODEL_PRESETS = listOf(
            "gemini-4-hydrogen" to "Gemini 4 Hydrogen",
            "gemini-3.5-flash-lite" to "Gemini 3.5 Flash Lite"
        )
    }
}
