package com.xos20.launcher.jarvis

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Translucent edge-to-edge overlay Activity triggered by android.intent.action.ASSIST / VOICE_COMMAND
 * when Jarvis is invoked as the system Default Digital Assistant over any screen or Home Screen.
 */
class JarvisAssistantActivity : ComponentActivity() {

    private lateinit var viewModel: JarvisViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        viewModel = ViewModelProvider(
            this,
            JarvisViewModelFactory(application)
        )[JarvisViewModel::class.java]
        viewModel.activateOnDemand()

        val initialQuery = intent?.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        val wakeTriggered = intent?.getBooleanExtra(JarvisWakeWordService.EXTRA_WAKE_TRIGGERED, false) == true
        if (wakeTriggered && !initialQuery.isNullOrBlank()) {
            viewModel.sendMessage(promptOverride = initialQuery, speakResponse = true)
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val settings by viewModel.settingsState.collectAsStateWithLifecycle()
            var showFullWorkspace by remember { mutableStateOf(!initialQuery.isNullOrBlank()) }

            if (!showFullWorkspace) {
                JarvisEdgeGlowOverlay(
                    statusText = uiState.voiceStatusText,
                    rmsNormalized = uiState.voiceRmsNormalized,
                    isMicMuted = uiState.isMicMuted,
                    isListening = uiState.isListening,
                    voiceState = uiState.voiceState,
                    pendingConfirmation = uiState.pendingConfirmation,
                    activeSteps = uiState.activeSteps,
                    transcriptWords = uiState.transcriptWords,
                    reducedMotion = settings.reducedMotion,
                    actingStripText = com.xos20.launcher.DynamicBarLiveSignals.jarvisBusyLabel.value,
                    liveRouteLabel = uiState.liveSpeechRoute,
                    hasError = uiState.hasOrbError,
                    onConfirmTool = { viewModel.respondToConfirmation(it) },
                    onToggleMute = { viewModel.toggleMicMute() },
                    onInterruptStop = { viewModel.stopGenerationAndSpeech() },
                    onSwitchToKeyboard = {
                        viewModel.stopGenerationAndSpeech()
                        viewModel.navigate(JarvisScreenRoute.Chat)
                        showFullWorkspace = true
                    },
                    onClose = {
                        viewModel.deactivateOnDemand()
                        finish()
                    },
                    onStartVoiceIfPermitted = { viewModel.startVoiceListening() }
                )
            } else {
                JarvisExperienceRoot(
                    viewModel = viewModel,
                    initialPrompt = if (wakeTriggered) null else initialQuery,
                    onConsumeInitialPrompt = {},
                    onDismissAssistant = {
                        viewModel.deactivateOnDemand()
                        finish()
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (::viewModel.isInitialized) {
            viewModel.activateOnDemand()
        }
    }

    override fun onStop() {
        super.onStop()
        if (::viewModel.isInitialized) {
            viewModel.deactivateOnDemand()
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::viewModel.isInitialized) {
            viewModel.activateOnDemand()
        }
        val query = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)?.trim()
        val wakeTriggered = intent.getBooleanExtra(JarvisWakeWordService.EXTRA_WAKE_TRIGGERED, false)
        if (!query.isNullOrBlank()) {
            viewModel.sendMessage(promptOverride = query, speakResponse = wakeTriggered)
        } else if (wakeTriggered) {
            viewModel.startVoiceListening()
        }
    }
}

class JarvisVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
    }
}

class JarvisVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return JarvisVoiceInteractionSession(this)
    }
}

private class JarvisVoiceInteractionSession(
    private val serviceContext: Context
) : VoiceInteractionSession(serviceContext), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    private var sessionViewModel: JarvisViewModel? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        sessionViewModel?.activateOnDemand()
    }

    override fun onHide() {
        super.onHide()
        sessionViewModel?.deactivateOnDemand()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    override fun onDestroy() {
        super.onDestroy()
        sessionViewModel?.deactivateOnDemand()
        store.clear()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }

    override fun onCreateContentView(): View {
        val app = serviceContext.applicationContext as Application
        val vm = ViewModelProvider(this, JarvisViewModelFactory(app))[JarvisViewModel::class.java]
        sessionViewModel = vm

        return ComposeView(serviceContext).apply {
            setViewTreeLifecycleOwner(this@JarvisVoiceInteractionSession)
            setViewTreeViewModelStoreOwner(this@JarvisVoiceInteractionSession)
            setViewTreeSavedStateRegistryOwner(this@JarvisVoiceInteractionSession)
            setContent {
                val uiState by vm.uiState.collectAsStateWithLifecycle()
                val settings by vm.settingsState.collectAsStateWithLifecycle()
                var showFullChat by remember { mutableStateOf(false) }

                if (!showFullChat) {
                    JarvisEdgeGlowOverlay(
                        statusText = uiState.voiceStatusText,
                        rmsNormalized = uiState.voiceRmsNormalized,
                        isMicMuted = uiState.isMicMuted,
                        isListening = uiState.isListening,
                        voiceState = uiState.voiceState,
                        pendingConfirmation = uiState.pendingConfirmation,
                        activeSteps = uiState.activeSteps,
                        transcriptWords = uiState.transcriptWords,
                        reducedMotion = settings.reducedMotion,
                        actingStripText = com.xos20.launcher.DynamicBarLiveSignals.jarvisBusyLabel.value,
                        liveRouteLabel = uiState.liveSpeechRoute,
                        hasError = uiState.hasOrbError,
                        onConfirmTool = { vm.respondToConfirmation(it) },
                        onToggleMute = { vm.toggleMicMute() },
                        onInterruptStop = { vm.stopGenerationAndSpeech() },
                        onSwitchToKeyboard = {
                            vm.stopGenerationAndSpeech()
                            vm.navigate(JarvisScreenRoute.Chat)
                            showFullChat = true
                        },
                        onClose = {
                            vm.stopGenerationAndSpeech()
                            hide()
                        },
                        onStartVoiceIfPermitted = { vm.startVoiceListening() }
                    )
                } else {
                    JarvisExperienceRoot(
                        viewModel = vm,
                        initialPrompt = null,
                        onConsumeInitialPrompt = {},
                        onDismissAssistant = { hide() }
                    )
                }
            }
        }
    }
}
