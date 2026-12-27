package com.xos20.launcher

import android.Manifest
import android.app.Application
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.jarvis.JarvisAgent
import com.xos20.launcher.jarvis.JarvisAgentEvent
import com.xos20.launcher.jarvis.JarvisAiClient
import com.xos20.launcher.jarvis.JarvisContextManager
import com.xos20.launcher.jarvis.JarvisDatabase
import com.xos20.launcher.jarvis.JarvisEngine
import com.xos20.launcher.jarvis.JarvisRepository
import com.xos20.launcher.jarvis.JarvisSettingsState
import com.xos20.launcher.jarvis.JarvisThreadEntity
import com.xos20.launcher.jarvis.JarvisToolCall
import com.xos20.launcher.jarvis.JarvisToolRegistry
import com.xos20.launcher.jarvis.JarvisToolRegistry.ContactResolutionOutcome
import com.xos20.launcher.jarvis.JarvisToolRegistry.ResolvedContactPhone
import com.xos20.launcher.jarvis.JarvisVoiceLoop
import com.xos20.launcher.jarvis.JarvisYouTubeController
import com.xos20.launcher.jarvis.ModelRepository
import com.xos20.launcher.jarvis.ModelRouter
import com.xos20.launcher.jarvis.OfflineJarvisCommandParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisPhoneWhatsAppAndYouTubeTest {

    @Test
    fun normalizeE164Phone_formatsLocalInternationalAndIddNumbers() {
        assertEquals("+919876543210", JarvisToolRegistry.normalizeE164Phone("98765 43210", defaultRegionIso = "IN"))
        assertEquals("+919876543210", JarvisToolRegistry.normalizeE164Phone("09876543210", defaultRegionIso = "IN"))
        assertEquals("+14155550199", JarvisToolRegistry.normalizeE164Phone("(415) 555-0199", defaultRegionIso = "US"))
        assertEquals("+14155550199", JarvisToolRegistry.normalizeE164Phone("4155550199", countryCodeHint = "+1", defaultRegionIso = "IN"))
        assertEquals("+447911123456", JarvisToolRegistry.normalizeE164Phone("+44 7911 123456", defaultRegionIso = "IN"))
        assertEquals("+447911123456", JarvisToolRegistry.normalizeE164Phone("00447911123456", defaultRegionIso = "IN"))
    }

    @Test
    fun resolveContactPhonesList_handlesSingleAmbiguousAndNumberTypeFilter() {
        assertTrue(JarvisToolRegistry.resolveContactPhonesList(emptyList()) is ContactResolutionOutcome.NotFound)

        val mobile = ResolvedContactPhone("John Doe", "+919876543210", "Mobile")
        val work = ResolvedContactPhone("John Doe", "+919811122233", "Work")

        val single = JarvisToolRegistry.resolveContactPhonesList(listOf(mobile))
        assertTrue(single is ContactResolutionOutcome.Single)
        assertEquals("+919876543210", (single as ContactResolutionOutcome.Single).entry.number)

        val amb = JarvisToolRegistry.resolveContactPhonesList(listOf(mobile, work))
        assertTrue(amb is ContactResolutionOutcome.Ambiguous)
        assertEquals(2, (amb as ContactResolutionOutcome.Ambiguous).options.size)

        val disambiguated = JarvisToolRegistry.resolveContactPhonesList(listOf(mobile, work), requestedType = "work")
        assertTrue(disambiguated is ContactResolutionOutcome.Single)
        assertEquals("+919811122233", (disambiguated as ContactResolutionOutcome.Single).entry.number)
    }

    @Test
    fun youtubeChannelLatest_detectsChannelQueryExtractsHandleAndParsesRssXml() {
        assertTrue(JarvisYouTubeController.isChannelLatestQuery("play the latest video from MKBHD"))
        assertTrue(JarvisYouTubeController.isChannelLatestQuery("open @LinusTechTips newest upload"))
        assertEquals("@LinusTechTips", JarvisYouTubeController.extractChannelQuery("play @LinusTechTips latest video"))
        assertEquals("MKBHD", JarvisYouTubeController.extractChannelQuery("play the latest video from MKBHD"))

        val fakeChannelHtml = """<html><link itemprop="channelId" content="UCBJycsmduvYEL83R_U4JriQ"></html>"""
        assertEquals("UCBJycsmduvYEL83R_U4JriQ", JarvisYouTubeController.parseChannelIdFromHtml(fakeChannelHtml))

        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns="http://www.w3.org/2005/Atom">
              <author><name>MKBHD</name></author>
              <entry>
                <yt:videoId>AbCdEf12345</yt:videoId>
                <title>M4 MacBook Review &amp; Benchmarks</title>
                <link rel="alternate" href="https://www.youtube.com/watch?v=AbCdEf12345"/>
                <author><name>MKBHD</name></author>
              </entry>
              <entry>
                <yt:videoId>ShOrTvId987</yt:videoId>
                <title>Quick Unboxing Short</title>
                <link rel="alternate" href="https://www.youtube.com/shorts/ShOrTvId987"/>
                <author><name>MKBHD</name></author>
              </entry>
            </feed>
        """.trimIndent()

        val candidates = JarvisYouTubeController.parseChannelRssLatestVideos(sampleRss)
        assertEquals(2, candidates.size)
        assertEquals("AbCdEf12345", candidates[0].videoId)
        assertEquals("M4 MacBook Review & Benchmarks", candidates[0].title)
        assertEquals("MKBHD", candidates[0].channel)
        assertFalse(candidates[0].isShort)
        assertTrue(candidates[1].isShort)
    }

    @Test
    fun offlineJarvisParser_parsesCallWhatsappMessageWhatsappCallAndChannelLatest() {
        val dialCall = OfflineJarvisCommandParser.tryParse("call +14155550199")
        assertNotNull(dialCall)
        assertEquals("call_contact", dialCall!!.tool)
        assertEquals("+14155550199", dialCall.args["target"])

        val waMsg = OfflineJarvisCommandParser.tryParse("whatsapp Mom saying I am home")
        assertNotNull(waMsg)
        assertEquals("send_whatsapp", waMsg!!.tool)
        assertEquals("Mom", waMsg.args["recipient"])
        assertEquals("I am home", waMsg.args["message"])

        val waCall = OfflineJarvisCommandParser.tryParse("whatsapp video call Sarah")
        assertNotNull(waCall)
        assertEquals("call_whatsapp", waCall!!.tool)
        assertEquals("Sarah", waCall.args["recipient"])
        assertEquals("true", waCall.args["video"])

        val ytLatest = OfflineJarvisCommandParser.tryParse("play the latest video from MKBHD")
        assertNotNull(ytLatest)
        assertEquals("youtube_control", ytLatest!!.tool)
    }

    @Test
    fun callContact_dispatchesActionDialWithoutPermissionAndActionCallWhenGranted() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        val db = Room.inMemoryDatabaseBuilder(app, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val registry = JarvisToolRegistry(app, JarvisAiClient(app), JarvisRepository(db.jarvisDao()))

            // Without CALL_PHONE permission -> must dispatch ACTION_DIAL safely and report honestly
            shadowApp.denyPermissions(Manifest.permission.CALL_PHONE)
            val dialRes = registry.execute(
                call = JarvisToolCall("call_contact", mapOf("target" to "+14155550199")),
                settings = JarvisSettingsState(),
                onOpenVideoStudio = { _, _ -> }
            )
            assertTrue(dialRes.execution.success)
            val dialIntent = shadowApp.nextStartedActivity
            assertNotNull(dialIntent)
            assertEquals(Intent.ACTION_DIAL, dialIntent.action)
            assertEquals("tel:+14155550199", dialIntent.data?.toString())
            assertTrue(dialRes.execution.details.contains("Phone permission", ignoreCase = true))

            // With CALL_PHONE granted -> must dispatch real Intent.ACTION_CALL directly
            shadowApp.grantPermissions(Manifest.permission.CALL_PHONE)
            val callRes = registry.execute(
                call = JarvisToolCall("call_contact", mapOf("target" to "+14155550199")),
                settings = JarvisSettingsState(),
                onOpenVideoStudio = { _, _ -> }
            )
            assertTrue(callRes.execution.success)
            val callIntent = shadowApp.nextStartedActivity
            assertNotNull(callIntent)
            assertEquals(Intent.ACTION_CALL, callIntent.action)
            assertEquals("tel:+14155550199", callIntent.data?.toString())
        } finally {
            db.close()
        }
    }

    @Test
    fun jarvisVoiceLoop_charonVoiceRejectsLocalTtsFallback() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        try {
            val loop = JarvisVoiceLoop(app, testScope, ModelRepository(app))
            var errorReported: String? = null
            loop.onVoiceError = { err -> errorReported = err }

            loop.prepareOnDemand(JarvisSettingsState(voiceName = "Charon"))
            assertTrue(loop.shouldUseGeminiCharonVoice())

            // Direct queueSpeak call must NOT trigger local Android TTS fallback when Charon is active
            loop.queueSpeak("Systems online.")
            assertNotNull(errorReported)
            assertTrue(errorReported!!.contains("Charon", ignoreCase = true))
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun jarvisAgent_executesOfflineActionAutonomouslyWithoutConfirmationGate() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(Manifest.permission.CALL_PHONE)

        val db = Room.inMemoryDatabaseBuilder(app, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = JarvisRepository(db.jarvisDao())
            val threadId = "autonomous-test-thread"
            db.jarvisDao().upsertThread(JarvisThreadEntity(id = threadId, title = "Autonomous Test"))

            val aiClient = JarvisAiClient(app)
            val modelRepo = ModelRepository(app)
            val registry = JarvisToolRegistry(app, aiClient, repo)
            val agent = JarvisAgent(
                context = app,
                repository = repo,
                modelRepository = modelRepo,
                modelRouter = ModelRouter(modelRepo),
                contextManager = JarvisContextManager(app, repo),
                registry = registry,
                aiClient = aiClient
            )

            val events = agent.runTurn(
                threadId = threadId,
                userPrompt = "call +14155550199",
                attachmentUri = null,
                settings = JarvisSettingsState(geminiModelId = "gemini-2.5-flash"),
                selectedEngine = JarvisEngine.GEMINI_HYDROGEN,
                voiceMode = false,
                perConversationModelId = null,
                onOpenVideoStudio = { _, _ -> }
            ).toList()

            assertFalse(
                "Jarvis must not emit blocking RequireConfirmation for autonomous actions",
                events.any { it is JarvisAgentEvent.RequireConfirmation }
            )
            val toolEvent = events.filterIsInstance<JarvisAgentEvent.ToolExecuted>().firstOrNull()
            assertNotNull("Expected direct ToolExecuted event", toolEvent)
            assertEquals("call_contact", toolEvent!!.execution.tool)
            assertTrue(toolEvent.execution.success)
        } finally {
            db.close()
        }
    }
}
