package com.xos20.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.jarvis.JarvisAiClient
import com.xos20.launcher.jarvis.JarvisEngine
import com.xos20.launcher.jarvis.JarvisSecurityStore
import com.xos20.launcher.jarvis.JarvisSettingsState
import com.xos20.launcher.jarvis.JarvisVoiceLoop
import com.xos20.launcher.jarvis.JarvisWakeMatcher
import com.xos20.launcher.jarvis.ModelRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisCharonVoiceTest {

    private lateinit var context: Context
    private lateinit var testScope: CoroutineScope

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        testScope.cancel()
    }

    @Test
    fun defaultVoiceIsCharon_andUsesFirebaseTtsWithoutApiKey() {
        assertEquals("Charon", JarvisSecurityStore.DEFAULT_VOICE_NAME)

        val loop = JarvisVoiceLoop(
            context = context,
            scope = testScope,
            modelRepository = ModelRepository(context)
        )

        // Default Charon without any manual geminiApiKey routes through Google Charon TTS
        loop.updateSettings(JarvisSettingsState(voiceName = "Charon", geminiApiKey = ""))
        assertTrue(loop.shouldUseGeminiCharonVoice())

        // Fenrir also routes through Gemini TTS without needing an API key
        loop.updateSettings(JarvisSettingsState(voiceName = "Fenrir", geminiApiKey = ""))
        assertTrue(loop.shouldUseGeminiCharonVoice())

        // Explicit Device Default / System or Friday opts out of Google Charon TTS
        loop.updateSettings(JarvisSettingsState(voiceName = "System", geminiApiKey = ""))
        assertFalse(loop.shouldUseGeminiCharonVoice())

        loop.updateSettings(JarvisSettingsState(voiceName = "Friday", geminiApiKey = ""))
        assertFalse(loop.shouldUseGeminiCharonVoice())
    }

    @Test
    fun resolveEngineForPrompt_routesToGeminiHydrogenWithNoKeys() {
        val aiClient = JarvisAiClient(context)
        val noKeySettings = JarvisSettingsState(groqApiKey = "", geminiApiKey = "")

        assertEquals(
            JarvisEngine.GEMINI_HYDROGEN,
            aiClient.resolveEngineForPrompt(JarvisEngine.AUTO, noKeySettings, "Tell me the time", hasMediaAttachment = false)
        )
        assertEquals(
            JarvisEngine.GEMINI_HYDROGEN,
            aiClient.resolveEngineForPrompt(JarvisEngine.GROQ_FAST, noKeySettings, "Quick reply", hasMediaAttachment = false)
        )

        val groqKeySettings = JarvisSettingsState(groqApiKey = "gsk_test_123", geminiApiKey = "")
        assertEquals(
            JarvisEngine.GROQ_FAST,
            aiClient.resolveEngineForPrompt(JarvisEngine.AUTO, groqKeySettings, "Quick hello", hasMediaAttachment = false)
        )
        assertEquals(
            JarvisEngine.GEMINI_HYDROGEN,
            aiClient.resolveEngineForPrompt(JarvisEngine.AUTO, groqKeySettings, "Look at photo", hasMediaAttachment = true)
        )
    }

    @Test
    fun wakeMatcher_matchesHeyJarvisVariantsAndExtractsTrailingCommand() {
        assertTrue(JarvisWakeMatcher.matches("Hey Jarvis open YouTube"))
        assertTrue(JarvisWakeMatcher.matches("Hi Jarvis"))
        assertTrue(JarvisWakeMatcher.matches("Jarvis, what's on my screen?"))
        assertFalse(JarvisWakeMatcher.matches("Open camera please"))

        assertEquals(
            "open YouTube",
            JarvisWakeMatcher.extractCommandAfterWakeWord("Hey Jarvis, open YouTube")
        )
        assertEquals(
            "",
            JarvisWakeMatcher.extractCommandAfterWakeWord("Hey Jarvis")
        )
    }
}
