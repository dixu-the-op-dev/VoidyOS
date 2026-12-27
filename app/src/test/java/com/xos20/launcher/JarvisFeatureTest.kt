package com.xos20.launcher

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.jarvis.GroqClient
import com.xos20.launcher.jarvis.GroqRole
import com.xos20.launcher.jarvis.JarvisAiClient
import com.xos20.launcher.jarvis.JarvisDatabase
import com.xos20.launcher.jarvis.JarvisEngine
import com.xos20.launcher.jarvis.JarvisLogEntity
import com.xos20.launcher.jarvis.JarvisMarkdownBlock
import com.xos20.launcher.jarvis.JarvisPluginConfig
import com.xos20.launcher.jarvis.JarvisRepository
import com.xos20.launcher.jarvis.JarvisSecurityStore
import com.xos20.launcher.jarvis.JarvisSettingsState
import com.xos20.launcher.jarvis.JarvisToolCall
import com.xos20.launcher.jarvis.JarvisToolExecutor
import com.xos20.launcher.jarvis.JarvisWakeMatcher
import com.xos20.launcher.jarvis.ModelKind
import com.xos20.launcher.jarvis.ModelRepository
import com.xos20.launcher.jarvis.ModelRouter
import com.xos20.launcher.jarvis.OfflineJarvisCommandParser
import com.xos20.launcher.jarvis.RouterChatEvent
import com.xos20.launcher.jarvis.splitMarkdownBlocks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisFeatureTest {

    private lateinit var context: Context
    private lateinit var db: JarvisDatabase
    private lateinit var repo: JarvisRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("jarvis_groq_models", Context.MODE_PRIVATE).edit().clear().apply()
        db = Room.inMemoryDatabaseBuilder(context, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = JarvisRepository(db.jarvisDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun repository_createSearchRenameAndDeleteThreads() = runBlocking {
        val t1 = repo.createThread("Python Scraper Script", JarvisEngine.GEMINI_HYDROGEN.id)
        val t2 = repo.createThread("FFmpeg Reel Edit", JarvisEngine.GROQ_FAST.id)
        repo.addUserMessage(t1.id, "Write a BeautifulSoup scraper", "Gemini 4 Hydrogen")
        repo.addUserMessage(t2.id, "Trim this clip", "Groq Fast")

        val all = repo.observeThreads("").first()
        assertEquals(2, all.size)

        val filtered = repo.observeThreads("Scraper").first()
        assertEquals(1, filtered.size)
        assertEquals(t1.id, filtered.first().id)

        repo.renameThread(t1.id, "Renamed Scraper")
        val renamed = repo.observeThreads("Renamed").first()
        assertEquals("Renamed Scraper", renamed.first().title)

        repo.deleteThread(t1.id)
        val remaining = repo.observeThreads("").first()
        assertEquals(1, remaining.size)
        assertEquals(t2.id, remaining.first().id)
    }

    @Test
    fun toolExecutor_parsesFencedAndBareToolCalls_andRespectsDisabledPlugins() = runBlocking {
        val raw = """
            Opening Spotify and generating cyberpunk cover art.
            ```jarvis_tool
            [
              {"tool": "open_app", "args": {"app_name": "Spotify"}},
              {"tool": "generate_image", "args": {"prompt": "Cyberpunk skyline", "aspect_ratio": "16:9"}}
            ]
            ```
        """.trimIndent()

        val executor = JarvisToolExecutor(context, JarvisAiClient(context))
        val parsed = executor.parseToolCalls(raw)
        assertEquals(2, parsed.toolCalls.size)
        assertEquals("open_app", parsed.toolCalls[0].tool)
        assertEquals("Spotify", parsed.toolCalls[0].args["app_name"])
        assertEquals("generate_image", parsed.toolCalls[1].tool)
        assertTrue(parsed.displayText.contains("Opening Spotify"))

        val disabledSettings = JarvisSettingsState(
            plugins = JarvisPluginConfig(
                appLauncher = false,
                webBrowser = false,
                imageGen = false,
                ffmpegVideo = false,
                codeWebView = false
            )
        )
        val blockedApp = executor.executeTool(
            JarvisToolCall("open_app", mapOf("app_name" to "Spotify")),
            disabledSettings
        ) { _, _ -> }
        assertFalse(blockedApp.success)
        assertTrue(blockedApp.summary.contains("disabled"))

        val (h, m) = JarvisToolExecutor.parseHourMinute("7:45 pm")
        assertEquals(19, h)
        assertEquals(45, m)
        assertEquals(300, JarvisToolExecutor.parseDurationSeconds("5 min"))
    }

    @Test
    fun securityStore_persistsKeysModelsAndPluginToggles() {
        val store = JarvisSecurityStore(context)
        store.updateGroqApiKey("gsk_test_12345")
        store.updateGeminiApiKey("AIza_test_67890")
        store.updatePreferredEngine(JarvisEngine.GEMINI_HYDROGEN)
        store.updatePluginConfig { it.copy(ffmpegVideo = false, codeWebView = true) }

        val reloaded = JarvisSecurityStore(context)
        assertEquals("gsk_test_12345", reloaded.current.groqApiKey)
        assertEquals("AIza_test_67890", reloaded.current.geminiApiKey)
        assertEquals(JarvisEngine.GEMINI_HYDROGEN, reloaded.current.preferredEngine)
        assertFalse(reloaded.current.plugins.ffmpegVideo)
        assertTrue(reloaded.current.plugins.codeWebView)
    }

    @Test
    fun aiClient_autoEngineRoutesCodeToGeminiAndChatToGroq() {
        val client = JarvisAiClient(context)
        val dualKeySettings = JarvisSettingsState(
            groqApiKey = "gsk_123",
            geminiApiKey = "AIza_456"
        )
        assertEquals(
            JarvisEngine.GEMINI_HYDROGEN,
            client.resolveEngineForPrompt(
                JarvisEngine.AUTO,
                dualKeySettings,
                "Write a Kotlin Jetpack Compose dashboard screen",
                hasMediaAttachment = false
            )
        )
        assertEquals(
            JarvisEngine.GROQ_FAST,
            client.resolveEngineForPrompt(
                JarvisEngine.AUTO,
                dualKeySettings,
                "What's the weather like for running?",
                hasMediaAttachment = false
            )
        )
    }

    @Test
    fun markdownSplitter_extractsTextAndHtmlCodeBlock() {
        val md = """
            Here is your dashboard preview:
            ```html
            <div>Hello Jarvis</div>
            ```
            Enjoy!
        """.trimIndent()
        val blocks = splitMarkdownBlocks(md)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is JarvisMarkdownBlock.TextBlock)
        val codeBlock = blocks[1] as JarvisMarkdownBlock.CodeBlock
        assertEquals("html", codeBlock.language)
        assertEquals("<div>Hello Jarvis</div>", codeBlock.code)
        assertTrue(blocks[2] is JarvisMarkdownBlock.TextBlock)
    }

    @Test
    fun modelRepository_parsesActiveCatalogAndRanksRolesDynamically() {
        val sampleCatalog = """
            {
              "data": [
                {"id": "llama-3.1-8b-instant", "owned_by": "Meta", "context_window": 131072, "active": true},
                {"id": "llama-3.3-70b-versatile", "owned_by": "Meta", "context_window": 131072, "active": true},
                {"id": "meta-llama/llama-4-scout-17b-16e-instruct", "owned_by": "Meta", "context_window": 131072, "active": true},
                {"id": "deepseek-r1-distill-llama-70b", "owned_by": "DeepSeek", "context_window": 131072, "active": true},
                {"id": "whisper-large-v3-turbo", "owned_by": "OpenAI", "context_window": 448, "active": true},
                {"id": "playai-tts", "owned_by": "PlayAI", "context_window": 8192, "active": true},
                {"id": "retired-model-x", "owned_by": "Meta", "context_window": 8192, "active": false}
              ]
            }
        """.trimIndent()

        val parsed = ModelRepository.parseModelsJson(sampleCatalog)
        assertEquals(6, parsed.size)
        assertFalse(parsed.any { it.id == "retired-model-x" })
        assertEquals(ModelKind.STT, parsed.first { it.id == "whisper-large-v3-turbo" }.kind)
        assertEquals(ModelKind.TTS, parsed.first { it.id == "playai-tts" }.kind)
        assertTrue(parsed.first { it.id.contains("scout") }.supportsVision)
        assertTrue(parsed.first { it.id.contains("deepseek-r1") }.supportsReasoning)

        val repoModel = ModelRepository(context)
        repoModel.applyModelsFromJson(sampleCatalog)
        assertEquals("llama-3.3-70b-versatile", repoModel.resolveBestModelForRole(GroqRole.BRAIN)?.id)
        assertEquals("llama-3.1-8b-instant", repoModel.resolveBestModelForRole(GroqRole.FAST)?.id)
        assertTrue(repoModel.resolveBestModelForRole(GroqRole.VISION)!!.id.contains("scout"))
        assertTrue(repoModel.resolveBestModelForRole(GroqRole.REASONING)!!.supportsReasoning)
        assertEquals("whisper-large-v3-turbo", repoModel.resolveBestModelForRole(GroqRole.EARS)?.id)
    }

    @Test
    fun modelRouter_handles400NoToolsRetry_404Fallback_429Cooldown_and401ImmediateHalt() = runBlocking {
        val requestLog = mutableListOf<String>()
        val mode = AtomicInteger(0) // 0=400+SSE, 1=404+SSE, 2=429+SSE, 3=401
        val callCount = AtomicInteger(0)

        val server = ServerSocket(0)
        val port = server.localPort
        val running = AtomicBoolean(true)
        val serverThread = Thread {
            while (running.get()) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                try {
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val reqLine = reader.readLine().orEmpty()
                    var contentLength = 0
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        if (line.lowercase().startsWith("content-length:")) {
                            contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                        }
                    }
                    val bodyChars = CharArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val r = reader.read(bodyChars, read, contentLength - read)
                        if (r < 0) break
                        read += r
                    }
                    val bodyStr = String(bodyChars, 0, read)
                    requestLog += "$reqLine | $bodyStr"
                    val step = callCount.getAndIncrement()
                    val out = socket.getOutputStream()

                    val sseOk = "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nConnection: close\r\n\r\n" +
                        "data: {\"choices\":[{\"delta\":{\"content\":\"Systems online, sir.\"}}]}\n\n" +
                        "data: [DONE]\n\n"

                    val resp = when (mode.get()) {
                        0 -> if (step == 0) {
                            "HTTP/1.1 400 Bad Request\r\nContent-Type: application/json\r\nConnection: close\r\n\r\n" +
                                "{\"error\":{\"message\":\"Tool use is not supported for this model\"}}"
                        } else sseOk
                        1 -> if (step == 0) {
                            "HTTP/1.1 404 Not Found\r\nContent-Type: application/json\r\nConnection: close\r\n\r\n" +
                                "{\"error\":{\"message\":\"model not found\"}}"
                        } else sseOk
                        2 -> if (step == 0) {
                            "HTTP/1.1 429 Too Many Requests\r\nRetry-After: 30\r\nContent-Type: application/json\r\nConnection: close\r\n\r\n" +
                                "{\"error\":{\"message\":\"rate limit exceeded\"}}"
                        } else sseOk
                        else -> "HTTP/1.1 401 Unauthorized\r\nContent-Type: application/json\r\nConnection: close\r\n\r\n" +
                            "{\"error\":{\"message\":\"Invalid API key\"}}"
                    }
                    out.write(resp.toByteArray(Charsets.UTF_8))
                    out.flush()
                } finally {
                    runCatching { socket.close() }
                }
            }
        }.apply { isDaemon = true; start() }

        try {
            val catalog = """
                {
                  "data": [
                    {"id": "primary-brain-70b", "owned_by": "Meta", "context_window": 131072, "active": true},
                    {"id": "backup-fast-8b", "owned_by": "Meta", "context_window": 131072, "active": true}
                  ]
                }
            """.trimIndent()
            val localClient = GroqClient("http://127.0.0.1:$port")
            val modelRepo = ModelRepository(context, localClient).apply { applyModelsFromJson(catalog) }
            val router = ModelRouter(modelRepo, localClient)
            val msgs = JSONArray().put(JSONObject().put("role", "user").put("content", "Status"))
            val tools = JSONArray().put(JSONObject().put("type", "function").put("function", JSONObject().put("name", "device_status")))

            // Case 1: 400 tool unsupported -> learns noTools & retries same model without tools
            mode.set(0)
            callCount.set(0)
            val evs0 = router.streamWithFallback("gsk_test", GroqRole.BRAIN, msgs, tools).toList()
            assertTrue(evs0.any { it is RouterChatEvent.Token && it.delta.contains("Systems online") })
            assertTrue("primary-brain-70b" in modelRepo.current.noToolsIds)

            // Case 2: 404 model unavailable -> removes unavailable & switches to backup with notice
            context.getSharedPreferences("jarvis_groq_models", Context.MODE_PRIVATE).edit().clear().commit()
            val repo404 = ModelRepository(context, localClient).apply { applyModelsFromJson(catalog) }
            val router404 = ModelRouter(repo404, localClient)
            mode.set(1)
            callCount.set(0)
            val evs1 = router404.streamWithFallback("gsk_test", GroqRole.BRAIN, msgs, tools).toList()
            assertTrue(evs1.any { it is RouterChatEvent.UsingModel && it.switchedNotice?.contains("Switched to backup-fast-8b") == true })
            assertFalse(repo404.current.models.any { it.id == "primary-brain-70b" })

            // Case 3: 429 rate limit cooldown -> switches to fallback model
            val repo429 = ModelRepository(context, localClient).apply { applyModelsFromJson(catalog) }
            val router429 = ModelRouter(repo429, localClient)
            mode.set(2)
            callCount.set(0)
            val evs2 = router429.streamWithFallback("gsk_test", GroqRole.BRAIN, msgs, null).toList()
            assertTrue(evs2.any { it is RouterChatEvent.UsingModel && it.model.id == "backup-fast-8b" && it.switchedNotice != null })

            // Case 4: 401 unauthorized -> stops immediately with isInvalidKey=true
            mode.set(3)
            callCount.set(0)
            val evs3 = router.streamWithFallback("gsk_bad", GroqRole.BRAIN, msgs, null).toList()
            val err = evs3.filterIsInstance<RouterChatEvent.Error>().firstOrNull()
            assertNotNull(err)
            assertEquals(401, err!!.statusCode)
            assertTrue(err.isInvalidKey)
            assertFalse(modelRepo.current.keyValid)
        } finally {
            running.set(false)
            runCatching { server.close() }
            serverThread.join(1000)
        }
    }

    @Test
    fun offlineCommandParser_handles15PlusOfflineCommands() {
        assertEquals("open_app", OfflineJarvisCommandParser.tryParse("open Spotify")?.tool)
        assertEquals("toggle_wifi", OfflineJarvisCommandParser.tryParse("wifi off")?.tool)
        assertEquals("toggle_bluetooth", OfflineJarvisCommandParser.tryParse("bluetooth on")?.tool)
        assertEquals("toggle_flashlight", OfflineJarvisCommandParser.tryParse("flashlight on")?.tool)
        assertEquals("toggle_dnd", OfflineJarvisCommandParser.tryParse("turn on dnd")?.tool)
        assertEquals("toggle_auto_rotate", OfflineJarvisCommandParser.tryParse("auto rotate off")?.tool)
        assertEquals("toggle_silent_mode", OfflineJarvisCommandParser.tryParse("mute phone")?.tool)
        assertEquals("set_volume", OfflineJarvisCommandParser.tryParse("set volume to 80")?.tool)
        assertEquals("set_brightness", OfflineJarvisCommandParser.tryParse("brightness 45%")?.tool)
        assertEquals("set_alarm", OfflineJarvisCommandParser.tryParse("set alarm 6:30 am")?.tool)
        assertEquals("set_timer", OfflineJarvisCommandParser.tryParse("start timer 10 min")?.tool)
        assertEquals("calculate", OfflineJarvisCommandParser.tryParse("calc 14*8")?.tool)
        assertEquals("convert_units", OfflineJarvisCommandParser.tryParse("convert 5 km to miles")?.tool)
        assertEquals("media_control", OfflineJarvisCommandParser.tryParse("next song")?.tool)
        assertEquals("set_glass", OfflineJarvisCommandParser.tryParse("set glass Frosted")?.tool)
        assertEquals("performance_report", OfflineJarvisCommandParser.tryParse("show fps performance")?.tool)
        assertEquals("device_status", OfflineJarvisCommandParser.tryParse("battery status")?.tool)
    }

    @Test
    fun databaseV2_migrationMemoriesLogsAndRoutinesWork() = runBlocking {
        // Test Room MIGRATION_1_2 on a real SQLite v1 schema
        val dbName = "jarvis_migration_test_${System.nanoTime()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE jarvis_threads (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, engineId TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE jarvis_messages (id TEXT NOT NULL PRIMARY KEY, threadId TEXT NOT NULL, role TEXT NOT NULL, content TEXT NOT NULL, timestamp INTEGER NOT NULL, engineLabel TEXT NOT NULL, attachmentUri TEXT, generatedImageUri TEXT, toolExecutionsJson TEXT, isError INTEGER NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        JarvisDatabase.MIGRATION_1_2.migrate(rawDb)
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)

        // Memories, Logs & Default Routines CRUD
        repo.rememberFact("honorific", "Commander", "persona")
        val found = repo.searchMemories("Commander")
        assertEquals(1, found.size)
        assertEquals("honorific", found.first().factKey)

        repo.appendLog(
            JarvisLogEntity(
                threadId = "t1",
                toolName = "set_brightness",
                argsSummary = "percent=70",
                riskLevel = "MEDIUM",
                approved = true,
                success = true,
                resultSummary = "Brightness 70%"
            )
        )
        assertEquals(1, repo.getLogsOnce().size)

        repo.seedDefaultRoutines()
        val routines = repo.getRoutinesOnce()
        assertEquals(4, routines.size)
        assertTrue(routines.any { it.name == "Goodnight" })
        assertTrue(routines.any { it.name == "Morning Brief" })
    }

    @Test
    fun dynamicBarCancelHook_invokesCallbackAndClearsBusyState() {
        var cancelled = false
        val handler: () -> Unit = { cancelled = true }
        DynamicBarLiveSignals.jarvisBusyLabel.value = "Running tool..."
        DynamicBarLiveSignals.setJarvisCancelHandler(handler)
        DynamicBarLiveSignals.cancelJarvisJob()
        assertTrue(cancelled)
        assertEquals(null, DynamicBarLiveSignals.jarvisBusyLabel.value)
        DynamicBarLiveSignals.clearJarvisCancelHandler(handler)
    }

    @Test
    fun securityStore_defaultsToCharonMaleDeepVoiceAndPersistsVoiceProfile() {
        val store = JarvisSecurityStore(context)
        assertEquals("Charon", store.current.voiceName)
        assertTrue(store.current.voicePitch <= 0.82f)
        assertEquals(0.76f, store.current.voicePitch, 0.01f)

        store.updateVoiceProfile("Fenrir", 0.88f)
        val reloaded = JarvisSecurityStore(context)
        assertEquals("Fenrir", reloaded.current.voiceName)
        assertEquals(0.88f, reloaded.current.voicePitch, 0.01f)
    }

    @Test
    fun wakeMatcher_matchesHeyJarvisHiJarvisAndAnyPhraseContainingJarvis() {
        assertTrue(JarvisWakeMatcher.matches("Hey Jarvis"))
        assertTrue(JarvisWakeMatcher.matches("hi jarvis"))
        assertTrue(JarvisWakeMatcher.matches("Jarvis"))
        assertTrue(JarvisWakeMatcher.matches("Hey Jarvis, turn on flashlight"))
        assertTrue(JarvisWakeMatcher.matches("Hi Jarvis open YouTube"))
        assertTrue(JarvisWakeMatcher.matches("Could you please ask Jarvis what time it is"))
        assertTrue(JarvisWakeMatcher.matches("Turn on Wi-Fi Jarvis"))

        assertFalse(JarvisWakeMatcher.matches("Hello world"))
        assertFalse(JarvisWakeMatcher.matches("Harvest festival"))
        assertFalse(JarvisWakeMatcher.matches(""))

        assertEquals("", JarvisWakeMatcher.extractCommandAfterWakeWord("Hey Jarvis"))
        assertEquals("", JarvisWakeMatcher.extractCommandAfterWakeWord("Hi Jarvis!"))
        assertEquals("turn on flashlight", JarvisWakeMatcher.extractCommandAfterWakeWord("Hey Jarvis, turn on flashlight"))
        assertEquals("open YouTube", JarvisWakeMatcher.extractCommandAfterWakeWord("Hi Jarvis open YouTube"))
        assertEquals("Turn on Wi-Fi", JarvisWakeMatcher.extractCommandAfterWakeWord("Turn on Wi-Fi Jarvis"))
    }
}
