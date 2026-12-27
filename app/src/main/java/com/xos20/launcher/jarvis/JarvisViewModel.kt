package com.xos20.launcher.jarvis

import android.app.Application
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xos20.launcher.DynamicBarLiveSignals
import com.xos20.launcher.XosSfxEngine
import com.xos20.launcher.XosSfxEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class JarvisLifecycleState {
    INACTIVE,
    ACTIVATING,
    ACTIVE,
    PROCESSING,
    CLOSING
}

data class JarvisUiState(
    val activeThreadId: String = "",
    val lifecycleState: JarvisLifecycleState = JarvisLifecycleState.INACTIVE,
    val selectedEngine: JarvisEngine = JarvisEngine.AUTO,
    val route: JarvisScreenRoute = JarvisScreenRoute.Chat,
    val searchQuery: String = "",
    val inputText: String = "",
    val attachmentUri: String? = null,
    val isGenerating: Boolean = false,
    val streamingContent: String = "",
    val streamingEngineLabel: String = "Jarvis Auto",
    val activeModelId: String = "",
    val perConversationModelId: String? = null,
    val modelSwitchedNotice: String? = null,
    val activeSteps: List<JarvisStepChip> = emptyList(),
    val pendingConfirmation: PendingToolConfirmation? = null,
    val lastUndoHook: ToolUndoHook? = null,
    val lastCapturedRequest: CapturedChatRequest? = null,
    val lastBudgetReport: TokenBudgetReport? = null,
    val showRequestInspector: Boolean = false,
    val connectionTestStatus: String? = null,
    val isTestingConnection: Boolean = false,
    val testingModelId: String? = null,
    val modelTestResults: Map<String, ModelTestResult> = emptyMap(),
    val voiceState: JarvisVoiceState = JarvisVoiceState.IDLE,
    val isListening: Boolean = false,
    val isMicMuted: Boolean = false,
    val isSpeaking: Boolean = false,
    val voiceTranscript: String = "",
    val transcriptWords: List<TWord> = emptyList(),
    val liveSpeechRoute: String = "",
    val quickTakeUpdatedMark: Boolean = false,
    val isQuickTakeActive: Boolean = false,
    val voiceStatusText: String = "How can I help?",
    val voiceRmsNormalized: Float = 0.08f,
    val uiMode: JarvisUiMode = JarvisUiMode.ORB,
    val wakeTrigger: Int = 0,
    val isDismissing: Boolean = false,
    val hasOrbError: Boolean = false,
    val isPushToTalkActive: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val appCtx = application.applicationContext
    val securityStore = JarvisSecurityStore(appCtx)
    private val groqClient = GroqClient()
    val modelRepository = ModelRepository(appCtx, groqClient)
    val modelRouter = ModelRouter(modelRepository, groqClient)
    private val aiClient = JarvisAiClient(appCtx)
    private val repository = JarvisRepository(JarvisDatabase.getInstance(appCtx).jarvisDao())
    val toolRegistry = JarvisToolRegistry(appCtx, aiClient, repository)
    val contextManager = JarvisContextManager(appCtx, repository, groqClient)
    val jarvisAgent = JarvisAgent(
        context = appCtx,
        repository = repository,
        modelRepository = modelRepository,
        modelRouter = modelRouter,
        contextManager = contextManager,
        registry = toolRegistry,
        aiClient = aiClient
    )
    val routineRunner = JarvisRoutineRunner(appCtx, repository, toolRegistry)
    val toolExecutor = JarvisToolExecutor(appCtx, aiClient)
    val ffmpegExecutor = JarvisFfmpegExecutor(appCtx)
    private val voiceLoop = JarvisVoiceLoop(appCtx, viewModelScope, modelRepository, groqClient, aiClient)

    val settingsState: StateFlow<JarvisSettingsState> = securityStore.state
    val modelRepoState: StateFlow<ModelRepositoryState> = modelRepository.state
    val diagnostics: StateFlow<GroqDiagnosticsSnapshot> = modelRouter.diagnostics

    private val _uiState = MutableStateFlow(
        JarvisUiState(selectedEngine = securityStore.current.preferredEngine)
    )
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")

    val threads: StateFlow<List<JarvisThreadEntity>> = _searchQuery
        .flatMapLatest { q -> repository.observeThreads(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeThreadId = MutableStateFlow("")

    val messages: StateFlow<List<JarvisMessageEntity>> = _activeThreadId
        .flatMapLatest { tid ->
            if (tid.isBlank()) flowOf(emptyList()) else repository.observeMessages(tid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<JarvisMemoryEntity>> = repository.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<JarvisLogEntity>> = repository.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routines: StateFlow<List<JarvisRoutineEntity>> = repository.observeRoutines()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var streamJob: Job? = null
    private var pendingConfirmationDeferred: CompletableDeferred<Boolean>? = null
    private var activeQuickTakeAssistantMsgId: String? = null
    private var activeQuickTakeDraftText: String? = null
    private val cancelToken: () -> Unit = { stopGenerationAndSpeech() }

    init {
        XosSfxEngine.initOnce(appCtx)
        DynamicBarLiveSignals.setJarvisCancelHandler(cancelToken)
        voiceLoop.updateSettings(securityStore.current)
        voiceLoop.setEntityCandidatesProvider {
            EntitySnapper.collectCandidates(appCtx, routines.value)
        }
        voiceLoop.onRmsChanged = { rms ->
            _uiState.value = _uiState.value.copy(voiceRmsNormalized = rms)
        }
        voiceLoop.onTranscriptWordsChanged = { words ->
            _uiState.value = _uiState.value.copy(
                transcriptWords = words,
                liveSpeechRoute = voiceLoop.activeLiveSpeechRoute()
            )
        }
        voiceLoop.onStateChanged = { st, statusMsg ->
            val prevState = _uiState.value.voiceState
            if (st == JarvisVoiceState.SPEAKING && prevState != JarvisVoiceState.SPEAKING) {
                XosSfxEngine.play(XosSfxEvent.SPEAK_READY, appCtx)
            }
            val keepVoiceError = _uiState.value.hasOrbError && statusMsg == "Ready" && st == JarvisVoiceState.IDLE
            _uiState.value = _uiState.value.copy(
                voiceState = st,
                isListening = st == JarvisVoiceState.LISTENING || st == JarvisVoiceState.TRANSCRIBING,
                isSpeaking = st == JarvisVoiceState.SPEAKING,
                hasOrbError = if (st == JarvisVoiceState.SPEAKING || st == JarvisVoiceState.LISTENING) false else _uiState.value.hasOrbError,
                liveSpeechRoute = voiceLoop.activeLiveSpeechRoute(),
                voiceStatusText = if (keepVoiceError) _uiState.value.voiceStatusText else statusMsg.ifBlank { _uiState.value.voiceStatusText }
            )
        }
        voiceLoop.onVoiceError = { errMsg ->
            XosSfxEngine.play(XosSfxEvent.ERROR, appCtx)
            _uiState.value = _uiState.value.copy(
                hasOrbError = true,
                isSpeaking = false,
                voiceState = JarvisVoiceState.IDLE,
                voiceStatusText = errMsg
            )
        }
        voiceLoop.onQuickTakeReady = { draft ->
            activeQuickTakeDraftText = draft
            _uiState.value = _uiState.value.copy(
                voiceTranscript = draft,
                isQuickTakeActive = true,
                quickTakeUpdatedMark = false
            )
            // Start Fast model answering immediately before accurate Whisper completes
            sendMessage(
                promptOverride = draft,
                speakResponse = false,
                forceFastQuickTake = true
            )
        }
        voiceLoop.onTranscriptAccurateFinal = { snapped, raw, quickTakeDraft ->
            val threadId = _activeThreadId.value
            if (raw.isNotBlank() && !raw.equals(snapped, ignoreCase = false)) {
                viewModelScope.launch {
                    repository.appendLog(
                        JarvisLogEntity(
                            threadId = threadId,
                            toolName = "entity_snapper",
                            argsSummary = "raw=\"$raw\"",
                            riskLevel = "Info",
                            approved = true,
                            success = true,
                            resultSummary = "Snapped -> \"$snapped\""
                        )
                    )
                }
            }
            securityStore.recordRecentVocabTerms(snapped.split(Regex("\\s+")))
            val sim = if (!quickTakeDraft.isNullOrBlank()) {
                EntitySnapper.jaroWinkler(quickTakeDraft, snapped)
            } else 0.0

            _uiState.value = _uiState.value.copy(
                voiceTranscript = snapped,
                isQuickTakeActive = false
            )
            if (quickTakeDraft.isNullOrBlank() || sim < 0.88) {
                // Materially different (or no Quick Take ran): restart/run accurate response with subtle Updated badge
                val wasUpdated = !quickTakeDraft.isNullOrBlank()
                _uiState.value = _uiState.value.copy(quickTakeUpdatedMark = wasUpdated)
                sendMessage(
                    promptOverride = snapped,
                    speakResponse = true,
                    forceFastQuickTake = false,
                    replacingQuickTakeDraft = wasUpdated
                )
            } else {
                // Quick Take matched closely; speak once if still generating/completed
                if (securityStore.current.autoSpeakReplies) {
                    val lastAssistant = messages.value.lastOrNull { it.role == "assistant" }?.content
                        ?: _uiState.value.streamingContent
                    if (!lastAssistant.isNullOrBlank()) {
                        voiceLoop.setContinuous(true)
                        voiceLoop.startStreamingSpeech()
                        voiceLoop.appendSpeechToken(lastAssistant, enabled = true)
                        voiceLoop.flushSpeech(enabled = true)
                    }
                }
            }
        }
        voiceLoop.onTranscriptFinal = { transcript ->
            _uiState.value = _uiState.value.copy(voiceTranscript = transcript)
            sendMessage(promptOverride = transcript, speakResponse = true)
        }

        viewModelScope.launch {
            repository.seedDefaultRoutines()
            val thread = repository.ensureActiveThread(securityStore.current.preferredEngine.id)
            _activeThreadId.value = thread.id
            _uiState.value = _uiState.value.copy(
                activeThreadId = thread.id,
                perConversationModelId = thread.perConversationModelId
            )
        }

        viewModelScope.launch {
            settingsState
                .map { it.groqApiKey }
                .distinctUntilChanged()
                .collect { key ->
                    if (key.isNotBlank()) {
                        modelRepository.refreshIfStale(key)
                    }
                    modelRouter.snapshotDiagnostics(key)
                }
        }

        viewModelScope.launch {
            settingsState.collect { s ->
                voiceLoop.updateSettings(s)
            }
        }
    }

    fun selectEngine(engine: JarvisEngine) {
        securityStore.updatePreferredEngine(engine)
        _uiState.value = _uiState.value.copy(selectedEngine = engine)
    }

    fun setThreadModelOverride(modelId: String?) {
        val tid = _activeThreadId.value
        val clean = modelId?.trim()?.takeIf { it.isNotBlank() }
        _uiState.value = _uiState.value.copy(perConversationModelId = clean)
        if (tid.isNotBlank()) {
            viewModelScope.launch {
                repository.setThreadModelOverride(tid, clean)
            }
        }
    }

    fun navigate(route: JarvisScreenRoute) {
        if (route == JarvisScreenRoute.Diagnostics) {
            modelRouter.snapshotDiagnostics(securityStore.current.groqApiKey)
        }
        _uiState.value = _uiState.value.copy(route = route, isDismissing = false)
    }

    fun toggleOrbConsoleMode() {
        val next = if (_uiState.value.uiMode == JarvisUiMode.ORB) JarvisUiMode.CONSOLE else JarvisUiMode.ORB
        _uiState.value = _uiState.value.copy(uiMode = next)
    }

    fun setUiMode(mode: JarvisUiMode) {
        _uiState.value = _uiState.value.copy(uiMode = mode)
    }

    fun triggerWakeSequence() {
        _uiState.value = _uiState.value.copy(
            isDismissing = false,
            hasOrbError = false,
            wakeTrigger = _uiState.value.wakeTrigger + 1
        )
        XosSfxEngine.play(XosSfxEvent.WAKE_CHIME, appCtx)
    }

    fun triggerDismissSequence() {
        _uiState.value = _uiState.value.copy(isDismissing = true)
        XosSfxEngine.play(XosSfxEvent.DISMISS, appCtx)
    }

    fun setPushToTalk(active: Boolean) {
        if (active) {
            _uiState.value = _uiState.value.copy(isPushToTalkActive = true, isMicMuted = false, hasOrbError = false)
            voiceLoop.setMuted(false)
            startVoiceListening()
        } else {
            _uiState.value = _uiState.value.copy(isPushToTalkActive = false)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun updateInputText(text: String) {
        _uiState.value = _uiState.value.copy(inputText = text)
    }

    fun setAttachmentUri(uri: String?) {
        _uiState.value = _uiState.value.copy(attachmentUri = uri)
    }

    fun toggleRequestInspector(show: Boolean) {
        _uiState.value = _uiState.value.copy(showRequestInspector = show)
    }

    fun refreshModels(force: Boolean = true) {
        val key = securityStore.current.groqApiKey
        viewModelScope.launch {
            if (force) modelRepository.forceRefresh(key) else modelRepository.refreshIfStale(key)
            modelRouter.snapshotDiagnostics(key)
        }
    }

    fun toggleFavoriteModel(modelId: String) {
        modelRepository.toggleFavorite(modelId)
    }

    fun pinRoleModel(role: GroqRole, modelId: String?) {
        modelRepository.pinModelForRole(role, modelId)
        modelRouter.snapshotDiagnostics(securityStore.current.groqApiKey)
    }

    fun testGroqConnection() {
        val key = securityStore.current.groqApiKey.trim()
        if (key.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                isTestingConnection = false,
                connectionTestStatus = "Error: Enter a Groq API key first."
            )
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isTestingConnection = true,
                connectionTestStatus = "Discovering active models..."
            )
            val fetchRes = modelRepository.forceRefresh(key)
            if (!fetchRes.success) {
                modelRouter.snapshotDiagnostics(key)
                _uiState.value = _uiState.value.copy(
                    isTestingConnection = false,
                    connectionTestStatus = "Error (${fetchRes.statusCode}): ${fetchRes.errorMessage}"
                )
                return@launch
            }
            val probeModel = modelRepository.resolveBestModelForRole(GroqRole.FAST)
                ?: modelRepository.resolveBestModelForRole(GroqRole.BRAIN)
            if (probeModel == null) {
                modelRouter.snapshotDiagnostics(key)
                _uiState.value = _uiState.value.copy(
                    isTestingConnection = false,
                    connectionTestStatus = "Discovered ${fetchRes.models.size} models, but no active chat model found."
                )
                return@launch
            }
            val testRes = modelRouter.testModel(key, probeModel.id)
            _uiState.value = _uiState.value.copy(
                isTestingConnection = false,
                modelTestResults = _uiState.value.modelTestResults + (probeModel.id to testRes),
                connectionTestStatus = if (testRes.success) {
                    "Connected (${fetchRes.models.size} models) • ${probeModel.id} OK in ${testRes.latencyMs}ms"
                } else {
                    "Models fetched (${fetchRes.models.size}), probe failed: ${testRes.error}"
                }
            )
        }
    }

    fun testSpecificModel(modelId: String) {
        val key = securityStore.current.groqApiKey.trim()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(testingModelId = modelId)
            val res = modelRouter.testModel(key, modelId)
            _uiState.value = _uiState.value.copy(
                testingModelId = null,
                modelTestResults = _uiState.value.modelTestResults + (modelId to res)
            )
        }
    }

    fun toggleWakeWord(enabled: Boolean) {
        securityStore.updateWakeWord(enabled)
        JarvisWakeWordService.syncService(appCtx, enabled)
    }

    fun startNewChat() {
        stopGenerationAndSpeech()
        viewModelScope.launch {
            val thread = repository.createThread(
                title = "New Chat",
                engineId = _uiState.value.selectedEngine.id
            )
            _activeThreadId.value = thread.id
            _uiState.value = _uiState.value.copy(
                activeThreadId = thread.id,
                perConversationModelId = null,
                activeSteps = emptyList(),
                lastUndoHook = null,
                modelSwitchedNotice = null,
                uiMode = JarvisUiMode.CONSOLE,
                route = JarvisScreenRoute.Chat
            )
        }
    }

    fun selectThread(threadId: String) {
        stopGenerationAndSpeech()
        _activeThreadId.value = threadId
        viewModelScope.launch {
            val t = repository.getThreadById(threadId)
            _uiState.value = _uiState.value.copy(
                activeThreadId = threadId,
                perConversationModelId = t?.perConversationModelId,
                activeSteps = emptyList(),
                lastUndoHook = null,
                modelSwitchedNotice = null,
                uiMode = JarvisUiMode.CONSOLE,
                route = JarvisScreenRoute.Chat
            )
        }
    }

    fun renameThread(threadId: String, title: String) {
        viewModelScope.launch { repository.renameThread(threadId, title) }
    }

    fun togglePinThread(threadId: String) {
        securityStore.togglePinnedThread(threadId)
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            repository.deleteThread(threadId)
            if (_activeThreadId.value == threadId) {
                val next = repository.ensureActiveThread(_uiState.value.selectedEngine.id)
                _activeThreadId.value = next.id
                _uiState.value = _uiState.value.copy(
                    activeThreadId = next.id,
                    perConversationModelId = next.perConversationModelId
                )
            }
        }
    }

    fun respondToConfirmation(approved: Boolean) {
        pendingConfirmationDeferred?.complete(approved)
        pendingConfirmationDeferred = null
        _uiState.value = _uiState.value.copy(pendingConfirmation = null)
    }

    fun executeLastUndo() {
        val hook = _uiState.value.lastUndoHook ?: return
        _uiState.value = _uiState.value.copy(lastUndoHook = null)
        viewModelScope.launch {
            val resultMsg = runCatching { hook.undoAction() }.getOrElse { it.message ?: "Undo failed" }
            _uiState.value = _uiState.value.copy(voiceStatusText = resultMsg)
        }
    }

    fun rememberFact(key: String, value: String, category: String = "user") {
        viewModelScope.launch { repository.rememberFact(key, value, category) }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun clearLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }

    fun runRoutine(routine: JarvisRoutineEntity) {
        viewModelScope.launch {
            val exec = routineRunner.runRoutine(routine, securityStore.current) { cmd, uri ->
                _uiState.value = _uiState.value.copy(
                    route = JarvisScreenRoute.VideoStudio(initialVideoUri = uri, initialCommand = cmd)
                )
            }
            _uiState.value = _uiState.value.copy(voiceStatusText = exec.summary)
        }
    }

    fun toggleRoutineSchedule(routine: JarvisRoutineEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = routine.copy(enabled = enabled)
            repository.upsertRoutine(updated)
            JarvisRoutineScheduler.syncSchedule(appCtx, updated)
        }
    }

    fun sendMessage(
        promptOverride: String? = null,
        speakResponse: Boolean = false,
        forceFastQuickTake: Boolean = false,
        replacingQuickTakeDraft: Boolean = false
    ) {
        val raw = (promptOverride ?: _uiState.value.inputText).trim()
        val attach = _uiState.value.attachmentUri
        if (raw.isEmpty() && attach == null) return

        val prompt = raw.ifBlank { "Analyze this attached image." }
        if (promptOverride == null) {
            _uiState.value = _uiState.value.copy(inputText = "", attachmentUri = null, quickTakeUpdatedMark = false)
        }

        pendingConfirmationDeferred?.cancel()
        pendingConfirmationDeferred = null
        streamJob?.cancel()

        val currentSettings = securityStore.current
        val shouldSpeak = speakResponse && currentSettings.autoSpeakReplies
        val fastModelId = if (forceFastQuickTake) {
            modelRepository.resolveBestModelForRole(GroqRole.FAST)?.id
        } else null

        streamJob = viewModelScope.launch {
            val threadId = _activeThreadId.value.ifBlank {
                repository.ensureActiveThread(_uiState.value.selectedEngine.id).id.also {
                    _activeThreadId.value = it
                }
            }
            val chosenEngine = _uiState.value.selectedEngine
            val thread = repository.getThreadById(threadId)

            val assistantMsgId: String
            if (replacingQuickTakeDraft && activeQuickTakeAssistantMsgId != null) {
                assistantMsgId = activeQuickTakeAssistantMsgId!!
                activeQuickTakeAssistantMsgId = null
                repository.upsertAssistantMessage(
                    JarvisMessageEntity(
                        id = assistantMsgId,
                        threadId = threadId,
                        role = "assistant",
                        content = "",
                        engineLabel = "Updated • ${chosenEngine.shortLabel}"
                    )
                )
            } else {
                repository.addUserMessage(
                    threadId = threadId,
                    content = prompt,
                    engineLabel = chosenEngine.shortLabel,
                    attachmentUri = attach
                )
                assistantMsgId = UUID.randomUUID().toString()
                if (forceFastQuickTake) {
                    activeQuickTakeAssistantMsgId = assistantMsgId
                } else {
                    activeQuickTakeAssistantMsgId = null
                }
                repository.upsertAssistantMessage(
                    JarvisMessageEntity(
                        id = assistantMsgId,
                        threadId = threadId,
                        role = "assistant",
                        content = "",
                        engineLabel = chosenEngine.shortLabel
                    )
                )
            }

            _uiState.value = _uiState.value.copy(
                lifecycleState = JarvisLifecycleState.PROCESSING,
                isGenerating = true,
                streamingContent = "",
                streamingEngineLabel = chosenEngine.shortLabel,
                activeSteps = emptyList(),
                pendingConfirmation = null,
                lastUndoHook = null,
                modelSwitchedNotice = null,
                hasOrbError = false,
                voiceState = JarvisVoiceState.THINKING,
                voiceStatusText = if (replacingQuickTakeDraft) "Updated transcript — refining..." else "Thinking..."
            )
            XosSfxEngine.play(XosSfxEvent.THINKING_PULSE, appCtx)

            if (shouldSpeak) {
                voiceLoop.setContinuous(true)
                voiceLoop.startStreamingSpeech()
            } else {
                voiceLoop.setContinuous(false)
            }

            val fullBuffer = StringBuilder()
            var activeLabel = chosenEngine.shortLabel
            val executions = mutableListOf<JarvisToolExecution>()
            var generatedImgUri: String? = null
            var encounteredError: String? = null
            var finalized = false

            try {
                jarvisAgent.runTurn(
                    threadId = threadId,
                    userPrompt = prompt,
                    attachmentUri = attach,
                    settings = currentSettings,
                    selectedEngine = chosenEngine,
                    voiceMode = speakResponse,
                    perConversationModelId = fastModelId ?: thread?.perConversationModelId ?: _uiState.value.perConversationModelId,
                    onOpenVideoStudio = { cmd, uri ->
                        _uiState.value = _uiState.value.copy(
                            route = JarvisScreenRoute.VideoStudio(
                                initialVideoUri = uri,
                                initialCommand = cmd
                            )
                        )
                    }
                ).collect { ev ->
                    when (ev) {
                        is JarvisAgentEvent.EngineResolved -> {
                            activeLabel = ev.label
                            _uiState.value = _uiState.value.copy(
                                streamingEngineLabel = activeLabel,
                                activeModelId = ev.modelId,
                                modelSwitchedNotice = ev.switchedNotice ?: _uiState.value.modelSwitchedNotice
                            )
                        }
                        is JarvisAgentEvent.RequestCaptured -> {
                            _uiState.value = _uiState.value.copy(lastCapturedRequest = ev.captured)
                        }
                        is JarvisAgentEvent.BudgetReport -> {
                            _uiState.value = _uiState.value.copy(lastBudgetReport = ev.report)
                        }
                        is JarvisAgentEvent.StepUpdate -> {
                            val list = _uiState.value.activeSteps.toMutableList()
                            val idx = list.indexOfFirst { it.id == ev.step.id }
                            if (idx >= 0) list[idx] = ev.step else list.add(ev.step)
                            if (ev.step.status == "running") {
                                XosSfxEngine.play(XosSfxEvent.TOOL_SATELLITE, appCtx)
                            }
                            _uiState.value = _uiState.value.copy(activeSteps = list)
                        }
                        is JarvisAgentEvent.RequireConfirmation -> {
                            pendingConfirmationDeferred = ev.decision
                            _uiState.value = _uiState.value.copy(
                                pendingConfirmation = ev.confirmation,
                                voiceStatusText = "Confirmation needed: ${ev.confirmation.previewTitle}"
                            )
                        }
                        is JarvisAgentEvent.ToolExecuted -> {
                            executions.add(ev.execution)
                            if (ev.undoHook != null) {
                                _uiState.value = _uiState.value.copy(lastUndoHook = ev.undoHook)
                            }
                            if (ev.execution.tool == "generate_image" && ev.execution.success && !ev.execution.outputUri.isNullOrBlank()) {
                                generatedImgUri = ev.execution.outputUri
                            }
                        }
                        is JarvisAgentEvent.Token -> {
                            fullBuffer.append(ev.delta)
                            _uiState.value = _uiState.value.copy(streamingContent = fullBuffer.toString())
                            if (shouldSpeak) {
                                voiceLoop.appendSpeechToken(ev.delta, enabled = true)
                            }
                        }
                        is JarvisAgentEvent.Error -> {
                            encounteredError = ev.message
                            _uiState.value = _uiState.value.copy(hasOrbError = true)
                            XosSfxEngine.play(XosSfxEvent.ERROR, appCtx)
                        }
                        is JarvisAgentEvent.Completed -> {
                            val finalText = ev.finalText.ifBlank { fullBuffer.toString() }.ifBlank { "Done." }
                            repository.finalizeAssistantMessage(
                                messageId = assistantMsgId,
                                content = finalText,
                                engineLabel = activeLabel,
                                generatedImageUri = generatedImgUri,
                                executions = executions,
                                isError = false
                            )
                            finalized = true
                            XosSfxEngine.play(XosSfxEvent.SUCCESS, appCtx)
                            _uiState.value = _uiState.value.copy(
                                lifecycleState = if (_uiState.value.lifecycleState == JarvisLifecycleState.PROCESSING) JarvisLifecycleState.ACTIVE else _uiState.value.lifecycleState,
                                isGenerating = false,
                                streamingContent = "",
                                pendingConfirmation = null,
                                hasOrbError = false,
                                voiceStatusText = finalText.lineSequence().firstOrNull()?.take(110) ?: "Done"
                            )
                        }
                    }
                }

                if (!finalized) {
                    val err = encounteredError
                    if (err != null && fullBuffer.isEmpty()) {
                        repository.finalizeAssistantMessage(
                            messageId = assistantMsgId,
                            content = err,
                            engineLabel = activeLabel,
                            generatedImageUri = generatedImgUri,
                            executions = executions,
                            isError = true
                        )
                        _uiState.value = _uiState.value.copy(
                            lifecycleState = if (_uiState.value.lifecycleState == JarvisLifecycleState.PROCESSING) JarvisLifecycleState.ACTIVE else _uiState.value.lifecycleState,
                            isGenerating = false,
                            streamingContent = "",
                            pendingConfirmation = null,
                            hasOrbError = true,
                            voiceState = JarvisVoiceState.IDLE,
                            voiceStatusText = err
                        )
                    } else {
                        val txt = fullBuffer.toString().ifBlank { "Completed." }
                        repository.finalizeAssistantMessage(
                            messageId = assistantMsgId,
                            content = txt,
                            engineLabel = activeLabel,
                            generatedImageUri = generatedImgUri,
                            executions = executions,
                            isError = false
                        )
                        _uiState.value = _uiState.value.copy(
                            lifecycleState = if (_uiState.value.lifecycleState == JarvisLifecycleState.PROCESSING) JarvisLifecycleState.ACTIVE else _uiState.value.lifecycleState,
                            isGenerating = false,
                            streamingContent = "",
                            pendingConfirmation = null,
                            voiceStatusText = txt.lineSequence().firstOrNull()?.take(110) ?: "Done"
                        )
                    }
                }
                if (shouldSpeak) {
                    voiceLoop.flushSpeech(enabled = true)
                } else {
                    _uiState.value = _uiState.value.copy(voiceState = JarvisVoiceState.IDLE)
                }
            } catch (ce: CancellationException) {
                val partial = fullBuffer.toString().ifBlank { "Stopped." }
                runCatching {
                    repository.finalizeAssistantMessage(
                        messageId = assistantMsgId,
                        content = partial,
                        engineLabel = activeLabel,
                        generatedImageUri = generatedImgUri,
                        executions = executions,
                        isError = false
                    )
                }
                throw ce
            } finally {
                pendingConfirmationDeferred = null
            }
        }
    }

    fun triggerQuickImageGeneration(prompt: String, aspectRatio: String = "1:1") {
        viewModelScope.launch {
            val threadId = _activeThreadId.value.ifBlank {
                repository.ensureActiveThread(_uiState.value.selectedEngine.id).id.also {
                    _activeThreadId.value = it
                }
            }
            repository.addUserMessage(threadId, "Generate image: $prompt", "Jarvis Imagen")
            val msgId = UUID.randomUUID().toString()
            repository.upsertAssistantMessage(
                JarvisMessageEntity(id = msgId, threadId = threadId, role = "assistant", content = "Generating image...", engineLabel = "Jarvis Imagen")
            )
            _uiState.value = _uiState.value.copy(isGenerating = true, streamingContent = "Generating image for \"$prompt\"...")

            val outcome = toolRegistry.execute(
                call = JarvisToolCall("generate_image", mapOf("prompt" to prompt, "aspect_ratio" to aspectRatio)),
                settings = securityStore.current,
                onOpenVideoStudio = { _, _ -> }
            )
            val exec = outcome.execution
            val text = if (exec.success) "Here is your generated image saved to `${exec.details}`." else exec.details
            repository.finalizeAssistantMessage(
                messageId = msgId,
                content = text,
                engineLabel = "Jarvis Imagen",
                generatedImageUri = exec.outputUri,
                executions = listOf(exec),
                isError = !exec.success
            )
            _uiState.value = _uiState.value.copy(isGenerating = false, streamingContent = "")
        }
    }

    fun saveGeneratedImageToGallery(uriString: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val res = aiClient.saveBitmapOrUriToGallery(uriString)
            onResult(if (res.error == null) "Saved to ${res.displayPath}" else res.error)
        }
    }

    fun startVoiceListening() {
        if (_uiState.value.isMicMuted) return
        _uiState.value = _uiState.value.copy(hasOrbError = false, isDismissing = false)
        XosSfxEngine.play(XosSfxEvent.LISTEN_PING, appCtx)
        voiceLoop.setContinuous(true)
        voiceLoop.beginConversation(securityStore.current)
    }

    fun toggleMicMute() {
        val nextMuted = !_uiState.value.isMicMuted
        _uiState.value = _uiState.value.copy(isMicMuted = nextMuted)
        voiceLoop.setMuted(nextMuted)
        if (nextMuted) {
            _uiState.value = _uiState.value.copy(
                isListening = false,
                voiceState = JarvisVoiceState.IDLE,
                voiceRmsNormalized = 0.05f,
                voiceStatusText = "Mic muted"
            )
        } else {
            startVoiceListening()
        }
    }

    fun speakMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        voiceLoop.setContinuous(false)
        voiceLoop.startStreamingSpeech()
        voiceLoop.appendSpeechToken(clean, enabled = true)
        voiceLoop.flushSpeech(enabled = true)
    }

    fun regenerateMessage(assistantMsgId: String) {
        val list = messages.value
        val idx = list.indexOfFirst { it.id == assistantMsgId }
        if (idx <= 0) return
        val userMsg = (idx - 1 downTo 0).map { list[it] }.firstOrNull { it.role == "user" } ?: return
        stopGenerationAndSpeech()
        viewModelScope.launch {
            repository.deleteMessage(assistantMsgId)
            userMsg.attachmentUri?.let { _uiState.value = _uiState.value.copy(attachmentUri = it) }
            sendMessage(promptOverride = userMsg.content, speakResponse = false)
        }
    }

    fun saveBitmapAttachmentToCache(bmp: android.graphics.Bitmap, prefix: String = "jarvis_attach"): String? {
        return runCatching {
            val file = java.io.File(appCtx.cacheDir, "${prefix}_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { out ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out)
            }
            android.net.Uri.fromFile(file).toString()
        }.getOrNull()
    }

    fun resolveUserDisplayName(): String {
        val honorific = securityStore.current.userHonorific.trim()
        if (honorific.isNotBlank() && !honorific.equals("sir", true) && !honorific.equals("ma'am", true)) {
            return honorific
        }
        if (androidx.core.content.ContextCompat.checkSelfPermission(appCtx, android.Manifest.permission.READ_CONTACTS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            val profileName = runCatching {
                appCtx.contentResolver.query(
                    android.provider.ContactsContract.Profile.CONTENT_URI,
                    arrayOf(android.provider.ContactsContract.Profile.DISPLAY_NAME_PRIMARY),
                    null, null, null
                )?.use { c ->
                    if (c.moveToFirst()) c.getString(0)?.trim()?.takeIf { it.isNotBlank() } else null
                }
            }.getOrNull()
            if (!profileName.isNullOrBlank()) return profileName
        }
        return honorific.ifBlank { "sir" }
    }

    fun activateOnDemand(startVoice: Boolean = false) {
        val current = _uiState.value.lifecycleState
        if (current == JarvisLifecycleState.INACTIVE || current == JarvisLifecycleState.CLOSING) {
            _uiState.value = _uiState.value.copy(
                lifecycleState = JarvisLifecycleState.ACTIVATING,
                isDismissing = false,
                hasOrbError = false,
                voiceStatusText = "How can I help?"
            )
            voiceLoop.prepareOnDemand(securityStore.current)
            _uiState.value = _uiState.value.copy(lifecycleState = JarvisLifecycleState.ACTIVE)
        }
        if (startVoice) {
            startVoiceListening()
        }
    }

    fun deactivateOnDemand() {
        val st = _uiState.value
        if (st.lifecycleState == JarvisLifecycleState.INACTIVE &&
            !st.isGenerating && !st.isSpeaking && !st.isListening && streamJob == null
        ) {
            return
        }
        _uiState.value = st.copy(lifecycleState = JarvisLifecycleState.CLOSING)
        pendingConfirmationDeferred?.complete(false)
        pendingConfirmationDeferred = null
        streamJob?.cancel()
        streamJob = null
        voiceLoop.deactivateAndReleaseTransientResources()
        DynamicBarLiveSignals.jarvisBusyLabel.value = null
        _uiState.value = _uiState.value.copy(
            lifecycleState = JarvisLifecycleState.INACTIVE,
            isGenerating = false,
            isSpeaking = false,
            isListening = false,
            isPushToTalkActive = false,
            pendingConfirmation = null,
            streamingContent = "",
            voiceState = JarvisVoiceState.IDLE,
            voiceRmsNormalized = 0.08f,
            voiceStatusText = "How can I help?"
        )
    }

    fun stopGenerationAndSpeech() {
        pendingConfirmationDeferred?.complete(false)
        pendingConfirmationDeferred = null
        streamJob?.cancel()
        streamJob = null
        voiceLoop.stopAll()
        DynamicBarLiveSignals.jarvisBusyLabel.value = null
        val cur = _uiState.value.lifecycleState
        val nextLifecycle = if (cur == JarvisLifecycleState.PROCESSING) JarvisLifecycleState.ACTIVE else cur
        _uiState.value = _uiState.value.copy(
            lifecycleState = nextLifecycle,
            isGenerating = false,
            isSpeaking = false,
            isListening = false,
            pendingConfirmation = null,
            streamingContent = "",
            voiceState = JarvisVoiceState.IDLE,
            voiceRmsNormalized = 0.08f,
            voiceStatusText = "Stopped"
        )
    }

    fun isDefaultAssistantHeld(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                return rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)
            }
        }
        return false
    }

    fun createDefaultAssistantIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                return rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
            }
        }
        return Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
    }

    override fun onCleared() {
        super.onCleared()
        DynamicBarLiveSignals.clearJarvisCancelHandler(cancelToken)
        deactivateOnDemand()
        voiceLoop.release()
    }
}

class JarvisViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return JarvisViewModel(application) as T
    }
}
