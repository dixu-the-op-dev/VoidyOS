package com.xos20.launcher.jarvis

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.capability.CapabilityCenterScreen
import com.xos20.launcher.DynamicBarLiveSignals
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun JarvisExperienceRoot(
    viewModel: JarvisViewModel,
    initialPrompt: String? = null,
    onConsumeInitialPrompt: () -> Unit = {},
    onDismissAssistant: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val repoState by viewModel.modelRepoState.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.triggerWakeSequence()
    }

    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank()) {
            viewModel.setUiMode(JarvisUiMode.CONSOLE)
            viewModel.navigate(JarvisScreenRoute.Chat)
            viewModel.sendMessage(promptOverride = initialPrompt, speakResponse = false)
            onConsumeInitialPrompt()
        }
    }

    val route = uiState.route
    BackHandler {
        when (route) {
            is JarvisScreenRoute.Chat -> onDismissAssistant()
            else -> viewModel.navigate(JarvisScreenRoute.Chat)
        }
    }

    when (route) {
        is JarvisScreenRoute.VoiceFull -> {
            JarvisFullVoiceOverlay(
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
                wakeTrigger = uiState.wakeTrigger,
                isDismissing = uiState.isDismissing,
                hasError = uiState.hasOrbError,
                onConfirmTool = { viewModel.respondToConfirmation(it) },
                onToggleMute = { viewModel.toggleMicMute() },
                onPushToTalkChange = { viewModel.setPushToTalk(it) },
                onInterruptStop = { viewModel.stopGenerationAndSpeech() },
                onCloseToChat = {
                    viewModel.stopGenerationAndSpeech()
                    viewModel.setUiMode(JarvisUiMode.CONSOLE)
                    viewModel.navigate(JarvisScreenRoute.Chat)
                },
                onStartVoiceIfPermitted = { viewModel.startVoiceListening() }
            )
        }

        is JarvisScreenRoute.Settings -> {
            JarvisSettingsScreen(
                settings = settings,
                securityStore = viewModel.securityStore,
                isDefaultAssistant = viewModel.isDefaultAssistantHeld(context),
                createAssistantIntent = { viewModel.createDefaultAssistantIntent(context) },
                discoveredModels = repoState.models,
                connectionTestStatus = uiState.connectionTestStatus,
                isTestingConnection = uiState.isTestingConnection,
                onTestGroqConnection = { viewModel.testGroqConnection() },
                onOpenModels = { viewModel.navigate(JarvisScreenRoute.Models) },
                onOpenDiagnostics = { viewModel.navigate(JarvisScreenRoute.Diagnostics) },
                onToggleWakeWord = { viewModel.toggleWakeWord(it) },
                onBack = { viewModel.navigate(JarvisScreenRoute.Chat) }
            )
        }

        is JarvisScreenRoute.Models -> {
            JarvisModelsScreen(
                repoState = repoState,
                testingModelId = uiState.testingModelId,
                testResults = uiState.modelTestResults,
                onRefreshModels = { viewModel.refreshModels(force = true) },
                onToggleFavorite = { viewModel.toggleFavoriteModel(it) },
                onPinRole = { r, id -> viewModel.pinRoleModel(r, id) },
                onTestModel = { viewModel.testSpecificModel(it) },
                onOpenDiagnostics = { viewModel.navigate(JarvisScreenRoute.Diagnostics) },
                onBack = { viewModel.navigate(JarvisScreenRoute.Chat) }
            )
        }

        is JarvisScreenRoute.Diagnostics -> {
            JarvisDiagnosticsScreen(
                snapshot = diagnostics,
                onRefreshDiagnostics = { viewModel.refreshModels(force = true) },
                onBack = { viewModel.navigate(JarvisScreenRoute.Chat) }
            )
        }

        is JarvisScreenRoute.Memory -> {
            JarvisMemoryLogsScreen(
                memories = memories,
                logs = logs,
                onRememberFact = { k, v, c -> viewModel.rememberFact(k, v, c) },
                onDeleteMemory = { viewModel.deleteMemory(it) },
                onClearLogs = { viewModel.clearLogs() },
                onBack = { viewModel.navigate(JarvisScreenRoute.Chat) }
            )
        }

        is JarvisScreenRoute.Routines -> {
            JarvisRoutinesScreen(
                routines = routines,
                onRunRoutine = { r ->
                    viewModel.runRoutine(r)
                    Toast.makeText(context, "Running ${r.name} protocol", Toast.LENGTH_SHORT).show()
                },
                onToggleSchedule = { r, en -> viewModel.toggleRoutineSchedule(r, en) },
                onBack = { viewModel.navigate(JarvisScreenRoute.Chat) }
            )
        }

        is JarvisScreenRoute.Capabilities -> {
            CapabilityCenterScreen(
                onBack = { viewModel.navigate(JarvisScreenRoute.Chat) }
            )
        }

        is JarvisScreenRoute.VideoStudio -> {
            JarvisVideoStudioScreen(
                initialVideoUri = route.initialVideoUri,
                initialCommand = route.initialCommand,
                executor = viewModel.ffmpegExecutor,
                onBack = { viewModel.navigate(JarvisScreenRoute.Chat) },
                onOpenSettings = { viewModel.navigate(JarvisScreenRoute.Settings) },
                onVideoExported = { _, _ -> }
            )
        }

        is JarvisScreenRoute.CodeStudio -> {
            JarvisCodeStudioScreen(
                initialCode = route.code,
                initialLanguage = route.language,
                initialFilename = route.filename,
                webViewRunnerEnabled = settings.plugins.codeWebView,
                onBack = { viewModel.navigate(JarvisScreenRoute.Chat) },
                onOpenSettings = { viewModel.navigate(JarvisScreenRoute.Settings) }
            )
        }

        is JarvisScreenRoute.Chat -> {
            JarvisChatWorkspace(
                uiState = uiState,
                settings = settings,
                discoveredModels = repoState.models,
                threads = threads,
                messages = messages,
                pinnedThreadIds = settings.pinnedThreadIds,
                userDisplayName = viewModel.resolveUserDisplayName(),
                onSelectEngine = { viewModel.selectEngine(it) },
                onSelectThreadModelOverride = { viewModel.setThreadModelOverride(it) },
                onInputChanged = { viewModel.updateInputText(it) },
                onSend = { viewModel.sendMessage() },
                onRunPrompt = { viewModel.sendMessage(promptOverride = it) },
                onStop = { viewModel.stopGenerationAndSpeech() },
                onPickAttachment = { viewModel.setAttachmentUri(it) },
                onClearAttachment = { viewModel.setAttachmentUri(null) },
                onSaveBitmapAttachment = { bmp, pfx -> viewModel.saveBitmapAttachmentToCache(bmp, pfx) },
                onQuickPrompt = { viewModel.updateInputText(it) },
                onQuickImage = { viewModel.triggerQuickImageGeneration(it) },
                onSaveImageToGallery = { uri ->
                    viewModel.saveGeneratedImageToGallery(uri) { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onSpeakMessage = { viewModel.speakMessage(it) },
                onRegenerateMessage = { viewModel.regenerateMessage(it) },
                onConfirmTool = { viewModel.respondToConfirmation(it) },
                onUndoLastAction = { viewModel.executeLastUndo() },
                onToggleInspector = { viewModel.toggleRequestInspector(it) },
                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                onNewChat = { viewModel.startNewChat() },
                onSelectThread = { viewModel.selectThread(it) },
                onTogglePinThread = { viewModel.togglePinThread(it) },
                onRenameThread = { id, title -> viewModel.renameThread(id, title) },
                onDeleteThread = { viewModel.deleteThread(it) },
                onToggleMicMute = { viewModel.toggleMicMute() },
                onPushToTalkChange = { viewModel.setPushToTalk(it) },
                onToggleOrbConsoleMode = { viewModel.toggleOrbConsoleMode() },
                onTriggerWake = { viewModel.triggerWakeSequence() },
                onTriggerDismiss = { viewModel.triggerDismissSequence() },
                onOpenVoiceMode = { viewModel.navigate(JarvisScreenRoute.VoiceFull) },
                onOpenSettings = { viewModel.navigate(JarvisScreenRoute.Settings) },
                onOpenModels = { viewModel.navigate(JarvisScreenRoute.Models) },
                onOpenMemory = { viewModel.navigate(JarvisScreenRoute.Memory) },
                onOpenRoutines = { viewModel.navigate(JarvisScreenRoute.Routines) },
                onOpenCapabilities = { viewModel.navigate(JarvisScreenRoute.Capabilities) },
                onOpenDiagnostics = { viewModel.navigate(JarvisScreenRoute.Diagnostics) },
                onOpenVideoStudio = { uri, cmd ->
                    viewModel.navigate(JarvisScreenRoute.VideoStudio(uri, cmd))
                },
                onOpenCodeStudio = { code, lang ->
                    val ext = if (lang.equals("js", true) || lang.equals("javascript", true)) "script.js" else "index.html"
                    viewModel.navigate(JarvisScreenRoute.CodeStudio(code, lang, ext))
                },
                onDismissAssistant = onDismissAssistant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JarvisChatWorkspace(
    uiState: JarvisUiState,
    settings: JarvisSettingsState,
    discoveredModels: List<GroqModel>,
    threads: List<JarvisThreadEntity>,
    messages: List<JarvisMessageEntity>,
    pinnedThreadIds: Set<String>,
    userDisplayName: String,
    onSelectEngine: (JarvisEngine) -> Unit,
    onSelectThreadModelOverride: (String?) -> Unit,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit,
    onRunPrompt: (String) -> Unit,
    onStop: () -> Unit,
    onPickAttachment: (String) -> Unit,
    onClearAttachment: () -> Unit,
    onSaveBitmapAttachment: (Bitmap, String) -> String?,
    onQuickPrompt: (String) -> Unit,
    onQuickImage: (String) -> Unit,
    onSaveImageToGallery: (String) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onRegenerateMessage: (String) -> Unit,
    onConfirmTool: (Boolean) -> Unit,
    onUndoLastAction: () -> Unit,
    onToggleInspector: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectThread: (String) -> Unit,
    onTogglePinThread: (String) -> Unit,
    onRenameThread: (String, String) -> Unit,
    onDeleteThread: (String) -> Unit,
    onToggleMicMute: () -> Unit,
    onPushToTalkChange: (Boolean) -> Unit,
    onToggleOrbConsoleMode: () -> Unit,
    onTriggerWake: () -> Unit,
    onTriggerDismiss: () -> Unit,
    onOpenVoiceMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenRoutines: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenVideoStudio: (String?, String?) -> Unit,
    onOpenCodeStudio: (String, String) -> Unit,
    onDismissAssistant: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val listState = rememberLazyListState()
    var modelDropdownOpen by remember { mutableStateOf(false) }
    var composerAttachOpen by remember { mutableStateOf(false) }
    var composerModelOpen by remember { mutableStateOf(false) }
    val busyStrip = DynamicBarLiveSignals.jarvisBusyLabel.value

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPickAttachment(uri.toString())
        }
    }
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPickAttachment(uri.toString())
        }
    }
    val cameraPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSaveBitmapAttachment(bmp, "jarvis_cam")?.let(onPickAttachment)
        }
    }

    LaunchedEffect(messages.size, uiState.streamingContent) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val motionState = remember(uiState.voiceState, uiState.activeSteps, uiState.hasOrbError) {
        resolveOrbMotionState(uiState.voiceState, uiState.activeSteps, uiState.hasOrbError)
    }
    val runningToolCount = remember(uiState.activeSteps) {
        uiState.activeSteps.count { it.status == "running" }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            JarvisDrawerContent(
                threads = threads,
                activeThreadId = uiState.activeThreadId,
                pinnedThreadIds = pinnedThreadIds,
                searchQuery = uiState.searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                onNewChat = onNewChat,
                onSelectThread = onSelectThread,
                onTogglePinThread = onTogglePinThread,
                onRenameThread = onRenameThread,
                onDeleteThread = onDeleteThread,
                onOpenVideoStudio = { onOpenVideoStudio(null, null) },
                onOpenCodeStudio = { onOpenCodeStudio(DEFAULT_HTML_PREVIEW, "html") },
                onOpenModels = onOpenModels,
                onOpenMemory = onOpenMemory,
                onOpenRoutines = onOpenRoutines,
                onOpenCapabilities = onOpenCapabilities,
                onOpenDiagnostics = onOpenDiagnostics,
                onOpenSettings = onOpenSettings,
                onCloseDrawer = { scope.launch { drawerState.close() } }
            )
        }
    ) {
        JarvisHudBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .testTag("jarvis_chat_screen")
            ) {
                // HUD Top Bar (shared across Orb & Console Modes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("jarvis_menu_btn")
                        ) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Open Threads Drawer", tint = JarvisColors.TextPrimary)
                        }
                        if (uiState.uiMode == JarvisUiMode.CONSOLE) {
                            JarvisOrb(
                                size = 96.dp,
                                motionState = motionState,
                                rmsNormalized = uiState.voiceRmsNormalized,
                                isMicMuted = uiState.isMicMuted,
                                activeToolCount = runningToolCount,
                                wakeTrigger = uiState.wakeTrigger,
                                isDismissing = uiState.isDismissing,
                                showHalo = true,
                                enableWakeTextMorph = false,
                                testTagName = "jarvis_console_orb",
                                onTap = onToggleMicMute,
                                onDoubleTap = onToggleOrbConsoleMode,
                                onPushToTalkChange = onPushToTalkChange
                            )
                        }
                    }

                    // Tracked Uppercase HUD Title + Engine/Thread Model Pill
                    Column(
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (uiState.uiMode == JarvisUiMode.ORB) "J.A.R.V.I.S. // VOICE CORE" else "J.A.R.V.I.S. // CONSOLE",
                            color = JarvisColors.AccentBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val pillLabel = uiState.perConversationModelId
                            ?: uiState.activeModelId.takeIf { it.isNotBlank() }
                            ?: uiState.selectedEngine.shortLabel
                        Box(contentAlignment = Alignment.Center) {
                            Row(
                                modifier = Modifier
                                    .liquidGlass(Glass.Jarvis, CircleShape)
                                    .background(JarvisColors.GlassTint, CircleShape)
                                    .border(1.dp, JarvisColors.SurfaceBorder, CircleShape)
                                    .clickable { modelDropdownOpen = true }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("jarvis_model_pill"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = JarvisColors.AccentBlue,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = pillLabel,
                                    color = JarvisColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 140.dp)
                                )
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Select Engine or Thread Model",
                                    tint = JarvisColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = modelDropdownOpen,
                                onDismissRequest = { modelDropdownOpen = false },
                                containerColor = JarvisColors.SurfaceElevated
                            ) {
                                JarvisEngine.entries.forEach { engine ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(engine.label, color = JarvisColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                                Text(engine.subtitle, color = JarvisColors.TextSecondary, fontSize = 11.sp)
                                            }
                                        },
                                        onClick = {
                                            onSelectThreadModelOverride(null)
                                            onSelectEngine(engine)
                                            modelDropdownOpen = false
                                        }
                                    )
                                }
                                val chatModels = discoveredModels.filter { it.kind == ModelKind.CHAT }
                                if (chatModels.isNotEmpty()) {
                                    HorizontalDivider(color = JarvisColors.SurfaceBorder)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Auto Route (Reset thread override)",
                                                color = JarvisColors.AccentBlue,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        onClick = {
                                            onSelectThreadModelOverride(null)
                                            modelDropdownOpen = false
                                        }
                                    )
                                    chatModels.take(12).forEach { m ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        m.id,
                                                        color = if (uiState.perConversationModelId == m.id) JarvisColors.AccentBlue else JarvisColors.TextPrimary,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        "Pin for this chat • Ctx ${m.contextWindow / 1000}k",
                                                        color = JarvisColors.TextSecondary,
                                                        fontSize = 10.5.sp
                                                    )
                                                }
                                            },
                                            onClick = {
                                                onSelectThreadModelOverride(m.id)
                                                modelDropdownOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.lastCapturedRequest != null) {
                            IconButton(onClick = { onToggleInspector(true) }, modifier = Modifier.testTag("jarvis_show_request_btn")) {
                                Icon(Icons.Rounded.DataObject, contentDescription = "Show request", tint = JarvisColors.AccentBlue)
                            }
                        }
                        IconButton(onClick = onOpenVoiceMode, modifier = Modifier.testTag("jarvis_voice_btn")) {
                            Icon(
                                if (uiState.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = "Voice Mode",
                                tint = if (uiState.isMicMuted) JarvisColors.ErrorRed else JarvisColors.TextPrimary
                            )
                        }
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("jarvis_settings_btn")) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = JarvisColors.TextPrimary)
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    onTriggerDismiss()
                                    delay(180L)
                                    onDismissAssistant()
                                }
                            },
                            modifier = Modifier.testTag("jarvis_close_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Jarvis", tint = JarvisColors.TextSecondary)
                        }
                    }
                }

                // Switched Model Notice Banner
                AnimatedVisibility(visible = !uiState.modelSwitchedNotice.isNullOrBlank()) {
                    uiState.modelSwitchedNotice?.let { notice ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .liquidGlass(Glass.Jarvis, RoundedCornerShape(12.dp))
                                .background(JarvisColors.GlassTint, RoundedCornerShape(12.dp))
                                .border(1.dp, JarvisColors.WarningAmber.copy(0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, null, tint = JarvisColors.WarningAmber, modifier = Modifier.size(16.dp))
                            Text(notice, color = JarvisColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Live Tool Step Chips
                AnimatedVisibility(visible = uiState.activeSteps.isNotEmpty() && (uiState.isGenerating || uiState.uiMode == JarvisUiMode.ORB)) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.activeSteps.takeLast(5).forEach { chip ->
                            val chipColor = when (chip.status) {
                                "done" -> JarvisColors.SuccessGreen
                                "denied", "error" -> JarvisColors.WarningAmber
                                else -> JarvisColors.AccentBlue
                            }
                            Box(
                                modifier = Modifier
                                    .liquidGlass(Glass.Jarvis, CircleShape)
                                    .background(JarvisColors.GlassTint, CircleShape)
                                    .border(1.dp, chipColor.copy(alpha = 0.55f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(chip.label, color = JarvisColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = uiState.uiMode,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        if (settings.reducedMotion) {
                            fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                        } else {
                            (fadeIn(spring(0.75f, 360f)) + scaleIn(initialScale = 0.92f, animationSpec = spring(0.70f, 340f))) togetherWith
                                (fadeOut(tween(180)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180)))
                        }
                    },
                    label = "orb_console_morph"
                ) { mode ->
                    if (mode == JarvisUiMode.ORB) {
                        // ORB MODE: Calm full-screen voice stage with 260dp white particle sphere + LiveTranscript
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Spacer(Modifier.height(4.dp))

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                JarvisOrb(
                                    size = 250.dp,
                                    motionState = motionState,
                                    rmsNormalized = uiState.voiceRmsNormalized,
                                    isMicMuted = uiState.isMicMuted,
                                    activeToolCount = runningToolCount,
                                    wakeTrigger = uiState.wakeTrigger,
                                    isDismissing = uiState.isDismissing,
                                    showHalo = true,
                                    enableWakeTextMorph = !settings.reducedMotion,
                                    testTagName = "jarvis_orb_primary",
                                    onTap = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleMicMute()
                                    },
                                    onDoubleTap = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleOrbConsoleMode()
                                    },
                                    onPushToTalkChange = onPushToTalkChange
                                )

                                Text(
                                    text = when (motionState) {
                                        JarvisOrbMotionState.LISTENING -> "LISTENING // VOICE ACTIVE"
                                        JarvisOrbMotionState.THINKING -> "THINKING // ANALYZING"
                                        JarvisOrbMotionState.SPEAKING -> "SPEAKING // CHARON CORE"
                                        JarvisOrbMotionState.ACTING -> "ACTING // EXECUTING TOOLS"
                                        JarvisOrbMotionState.ERROR -> "SYSTEM ALERT // RECOVERABLE"
                                        JarvisOrbMotionState.IDLE -> if (uiState.isMicMuted) "MIC MUTED // TAP ORB TO RESUME" else "STANDBY // DOUBLE-TAP FOR CONSOLE"
                                    },
                                    color = if (motionState == JarvisOrbMotionState.ERROR) JarvisColors.ErrorRed else JarvisColors.GlowBlue,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.sp,
                                    textAlign = TextAlign.Center
                                )

                                if (uiState.transcriptWords.isNotEmpty() || uiState.isListening) {
                                    LiveTranscript(
                                        words = uiState.transcriptWords,
                                        isListening = uiState.isListening,
                                        reducedMotion = settings.reducedMotion,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                                    )
                                    LiveWaveformBar(
                                        rmsNormalized = uiState.voiceRmsNormalized,
                                        active = uiState.isListening || uiState.isSpeaking,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                                    )
                                } else {
                                    Text(
                                        text = uiState.voiceStatusText.ifBlank { "At your service, $userDisplayName." },
                                        color = if (uiState.hasOrbError) JarvisColors.ErrorRed else JarvisColors.TextPrimary,
                                        fontSize = if (uiState.hasOrbError) 15.sp else 20.sp,
                                        lineHeight = if (uiState.hasOrbError) 22.sp else 27.sp,
                                        fontWeight = if (uiState.hasOrbError) FontWeight.SemiBold else FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                }

                                AnimatedVisibility(visible = !busyStrip.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .liquidGlass(Glass.Jarvis, CircleShape)
                                            .background(JarvisColors.GlassTint, CircleShape)
                                            .border(1.dp, JarvisColors.AccentBlue.copy(0.65f), CircleShape)
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Jarvis is acting: ${busyStrip.orEmpty()}",
                                            color = JarvisColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 210.dp)
                                        )
                                        Text(
                                            text = "Stop",
                                            color = JarvisColors.ErrorRed,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clickable {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onStop()
                                                }
                                                .testTag("jarvis_acting_stop_btn")
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnimatedVisibility(visible = uiState.pendingConfirmation != null) {
                                    uiState.pendingConfirmation?.let { conf ->
                                        JarvisConfirmationGlassCard(conf = conf, onConfirmTool = onConfirmTool)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    QuickActionPill(Icons.Rounded.Keyboard, "Console", JarvisColors.AccentBlue) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleOrbConsoleMode()
                                    }
                                    QuickActionPill(Icons.Rounded.Shield, "Capabilities", JarvisColors.GlowBlue) {
                                        onOpenCapabilities()
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                onTriggerDismiss()
                                                delay(200L)
                                                onDismissAssistant()
                                            }
                                        },
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, JarvisColors.ErrorRed.copy(alpha = 0.65f)),
                                        modifier = Modifier.testTag("jarvis_orb_dismiss_btn")
                                    ) {
                                        Text("Dismiss", color = JarvisColors.ErrorRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    } else {
                        // CONSOLE MODE
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (messages.isEmpty()) {
                                val emptyScroll = rememberScrollState()
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(emptyScroll)
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    JarvisOrb(
                                        size = 132.dp,
                                        motionState = motionState,
                                        rmsNormalized = uiState.voiceRmsNormalized,
                                        isMicMuted = uiState.isMicMuted,
                                        activeToolCount = runningToolCount,
                                        wakeTrigger = uiState.wakeTrigger,
                                        isDismissing = uiState.isDismissing,
                                        showHalo = true,
                                        enableWakeTextMorph = false,
                                        testTagName = "jarvis_console_hero_orb",
                                        onTap = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onTriggerWake()
                                        },
                                        onDoubleTap = onToggleOrbConsoleMode,
                                        onPushToTalkChange = onPushToTalkChange
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = "At your service, $userDisplayName.",
                                        color = JarvisColors.TextPrimary,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (discoveredModels.isNotEmpty()) {
                                            "${discoveredModels.size} live Groq models ready • Tap a capability below"
                                        } else {
                                            "OS Agent, Vision & Voice Core • Tap a starter below"
                                        },
                                        color = JarvisColors.TextSecondary,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(18.dp))

                                    val starterCards = remember {
                                        listOf(
                                            Triple(Icons.Rounded.PlayArrow, "Search YouTube and play the first video", "YouTube Agent"),
                                            Triple(Icons.Rounded.Apps, "Message someone on WhatsApp", "Ghost Hands"),
                                            Triple(Icons.Rounded.Notifications, "Summarize my notifications", "Live Context"),
                                            Triple(Icons.Rounded.AutoAwesome, "Make my dock more transparent", "Liquid Glass")
                                        )
                                    }
                                    starterCards.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            pair.forEach { (icon, promptText, tag) ->
                                                StarterSuggestionCard(
                                                    icon = icon,
                                                    category = tag,
                                                    prompt = promptText,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onRunPrompt(promptText)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(messages, key = { _, it -> it.id }) { idx, msg ->
                                        val isLast = idx == messages.lastIndex
                                        val isStreamingNow = isLast && msg.role == "assistant" && uiState.isGenerating
                                        val displayMarkdown = if (isStreamingNow) {
                                            uiState.streamingContent.ifBlank { "Thinking..." }
                                        } else {
                                            msg.content
                                        }
                                        ChatMessageCard(
                                            msg = msg,
                                            displayMarkdown = displayMarkdown,
                                            isStreaming = isStreamingNow,
                                            isLastAssistant = isLast && msg.role == "assistant" && !uiState.isGenerating,
                                            showUpdatedBadge = (isLast && uiState.quickTakeUpdatedMark) ||
                                                msg.engineLabel.startsWith("Updated", ignoreCase = true),
                                            reducedMotion = settings.reducedMotion,
                                            codeWebViewEnabled = settings.plugins.codeWebView,
                                            onRunPreview = onOpenCodeStudio,
                                            onSaveImage = onSaveImageToGallery,
                                            onSpeak = { onSpeakMessage(displayMarkdown) },
                                            onRegenerate = { onRegenerateMessage(msg.id) },
                                            onShare = {
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, displayMarkdown)
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Jarvis Reply"))
                                            },
                                            onRunFollowUp = { followUp ->
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onRunPrompt(followUp)
                                            }
                                        )
                                    }
                                    item { Spacer(Modifier.height(6.dp)) }
                                }
                            }

                            // Explicit Voice / System Error Banner in Console Mode
                            AnimatedVisibility(visible = uiState.hasOrbError && uiState.voiceStatusText.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                        .liquidGlass(Glass.Jarvis, RoundedCornerShape(14.dp))
                                        .background(JarvisColors.ErrorRed.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                        .border(1.dp, JarvisColors.ErrorRed.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("jarvis_console_error_banner"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = "Voice Error", tint = JarvisColors.ErrorRed, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = uiState.voiceStatusText,
                                        color = JarvisColors.TextPrimary,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Tool Risk Confirmation Card
                            AnimatedVisibility(visible = uiState.pendingConfirmation != null) {
                                uiState.pendingConfirmation?.let { conf ->
                                    Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                        JarvisConfirmationGlassCard(conf = conf, onConfirmTool = onConfirmTool)
                                    }
                                }
                            }

                            // Reversible Action Undo Chip
                            AnimatedVisibility(visible = uiState.lastUndoHook != null) {
                                uiState.lastUndoHook?.let { hook ->
                                    Row(
                                        modifier = Modifier
                                            .padding(horizontal = 14.dp, vertical = 4.dp)
                                            .liquidGlass(Glass.Jarvis, CircleShape)
                                            .background(JarvisColors.GlassTint, CircleShape)
                                            .border(1.dp, JarvisColors.AccentBlue.copy(0.55f), CircleShape)
                                            .clickable(onClick = onUndoLastAction)
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                            .testTag("jarvis_undo_btn"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Undo, null, tint = JarvisColors.AccentBlue, modifier = Modifier.size(16.dp))
                                        Text("Undo: ${hook.label}", color = JarvisColors.GlowBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            // Attachment badge if picked
                            uiState.attachmentUri?.let { attach ->
                                Row(
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .liquidGlass(Glass.Jarvis, RoundedCornerShape(12.dp))
                                        .background(JarvisColors.GlassTint, RoundedCornerShape(12.dp))
                                        .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AsyncImage(
                                        model = Uri.parse(attach),
                                        contentDescription = "Attached Media",
                                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Text(
                                        "Attached to prompt",
                                        color = JarvisColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove attachment",
                                        tint = JarvisColors.TextSecondary,
                                        modifier = Modifier.size(18.dp).clickable { onClearAttachment() }
                                    )
                                }
                            }

                            // Single Liquid Glass Composer Pill
                            val composerPillLabel = uiState.perConversationModelId
                                ?: uiState.activeModelId.takeIf { it.isNotBlank() }
                                ?: uiState.selectedEngine.shortLabel
                            val hasDraft = uiState.inputText.isNotBlank() || uiState.attachmentUri != null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp)
                                    .liquidGlass(Glass.Jarvis, RoundedCornerShape(28.dp))
                                    .background(JarvisColors.GlassTint, RoundedCornerShape(28.dp))
                                    .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(28.dp))
                                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Attach Button with 4 options (Photo, File, Screen snapshot, Camera photo)
                                Box {
                                    IconButton(
                                        onClick = { composerAttachOpen = true },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("jarvis_attach_btn")
                                            .semantics { contentDescription = "Attach photo, file, screenshot, or camera photo" }
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Attach", tint = JarvisColors.GlowBlue)
                                    }
                                    DropdownMenu(
                                        expanded = composerAttachOpen,
                                        onDismissRequest = { composerAttachOpen = false },
                                        containerColor = JarvisColors.SurfaceElevated
                                    ) {
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Image, null, tint = JarvisColors.AccentBlue) },
                                            text = { Text("Photo", color = JarvisColors.TextPrimary) },
                                            onClick = {
                                                composerAttachOpen = false
                                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Description, null, tint = JarvisColors.GlowBlue) },
                                            text = { Text("File", color = JarvisColors.TextPrimary) },
                                            onClick = {
                                                composerAttachOpen = false
                                                filePicker.launch("*/*")
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Screenshot, null, tint = JarvisColors.AccentCyan) },
                                            text = { Text("Screen snapshot", color = JarvisColors.TextPrimary) },
                                            onClick = {
                                                composerAttachOpen = false
                                                val w = view.width.coerceAtLeast(1)
                                                val h = view.height.coerceAtLeast(1)
                                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                                val canvas = AndroidCanvas(bmp)
                                                view.draw(canvas)
                                                onSaveBitmapAttachment(bmp, "jarvis_screen")?.let { uri ->
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onPickAttachment(uri)
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.CameraAlt, null, tint = JarvisColors.SuccessGreen) },
                                            text = { Text("Camera photo", color = JarvisColors.TextPrimary) },
                                            onClick = {
                                                composerAttachOpen = false
                                                cameraPicker.launch(null)
                                            }
                                        )
                                    }
                                }

                                Box(Modifier.weight(1f)) {
                                    if (uiState.inputText.isEmpty()) {
                                        Text(
                                            "Ask J.A.R.V.I.S...",
                                            color = JarvisColors.TextMuted,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = uiState.inputText,
                                        onValueChange = onInputChanged,
                                        maxLines = 4,
                                        textStyle = TextStyle(color = JarvisColors.TextPrimary, fontSize = 15.sp),
                                        cursorBrush = SolidColor(JarvisColors.AccentBlue),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("jarvis_chat_input")
                                            .semantics { contentDescription = "Message Jarvis text input" }
                                    )
                                }

                                // Compact Active Model Chip inside composer pill
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(JarvisColors.SurfaceElevated.copy(alpha = 0.78f))
                                            .border(0.8.dp, JarvisColors.SurfaceBorder, CircleShape)
                                            .clickable { composerModelOpen = true }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                            .testTag("jarvis_composer_model_chip")
                                            .semantics { contentDescription = "Active model $composerPillLabel" },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = composerPillLabel.substringAfterLast('/').take(12),
                                            color = JarvisColors.GlowBlue,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = JarvisColors.TextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = composerModelOpen,
                                        onDismissRequest = { composerModelOpen = false },
                                        containerColor = JarvisColors.SurfaceElevated
                                    ) {
                                        JarvisEngine.entries.forEach { engine ->
                                            DropdownMenuItem(
                                                text = { Text(engine.label, color = JarvisColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
                                                onClick = {
                                                    onSelectThreadModelOverride(null)
                                                    onSelectEngine(engine)
                                                    composerModelOpen = false
                                                }
                                            )
                                        }
                                        val chatModels = discoveredModels.filter { it.kind == ModelKind.CHAT }
                                        if (chatModels.isNotEmpty()) {
                                            HorizontalDivider(color = JarvisColors.SurfaceBorder)
                                            chatModels.take(8).forEach { m ->
                                                DropdownMenuItem(
                                                    text = { Text(m.id, color = JarvisColors.TextPrimary, fontSize = 12.sp) },
                                                    onClick = {
                                                        onSelectThreadModelOverride(m.id)
                                                        composerModelOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Morphing Mic (hold-to-talk) <-> Send/Stop button
                                val btnState = when {
                                    uiState.isGenerating -> 2
                                    hasDraft -> 1
                                    else -> 0
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .shadow(10.dp, CircleShape, ambientColor = JarvisColors.AccentBlue)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                if (btnState == 2) listOf(JarvisColors.ErrorRed, Color(0xFFB91C1C))
                                                else listOf(JarvisColors.AccentPrimary, JarvisColors.AccentBlue)
                                            )
                                        )
                                        .pointerInput(btnState) {
                                            detectTapGestures(
                                                onPress = {
                                                    if (btnState == 0) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onPushToTalkChange(true)
                                                        tryAwaitRelease()
                                                        onPushToTalkChange(false)
                                                    }
                                                },
                                                onTap = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    when (btnState) {
                                                        2 -> onStop()
                                                        1 -> onSend()
                                                        else -> onOpenVoiceMode()
                                                    }
                                                }
                                            )
                                        }
                                        .testTag("jarvis_send_btn")
                                        .semantics {
                                            contentDescription = when (btnState) {
                                                2 -> "Stop generation"
                                                1 -> "Send message"
                                                else -> "Hold to talk or tap for voice mode"
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AnimatedContent(
                                        targetState = btnState,
                                        transitionSpec = {
                                            if (settings.reducedMotion) fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                                            else (fadeIn(tween(150)) + scaleIn(initialScale = 0.72f)) togetherWith
                                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.72f))
                                        },
                                        label = "mic_send_morph"
                                    ) { state ->
                                        Icon(
                                            imageVector = when (state) {
                                                2 -> Icons.Rounded.Stop
                                                1 -> Icons.AutoMirrored.Rounded.Send
                                                else -> Icons.Rounded.Mic
                                            },
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showRequestInspector && uiState.lastCapturedRequest != null) {
        val req = uiState.lastCapturedRequest
        val budget = uiState.lastBudgetReport
        AlertDialog(
            onDismissRequest = { onToggleInspector(false) },
            containerColor = JarvisColors.SurfaceElevated,
            title = {
                Text("REQUEST INSPECTOR", color = JarvisColors.TextPrimary, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, fontSize = 15.sp)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Role: ${req.role.label} • Model: ${req.modelId}",
                        color = JarvisColors.AccentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    budget?.let { b ->
                        Text(
                            "Token Budget: ~${b.estimatedTokens} / ${b.maxContextTokens} (75% cap = ${b.budgetThresholdTokens}, rolled=${b.truncatedCount})",
                            color = JarvisColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                        LinearProgressIndicator(
                            progress = { b.utilizationFraction },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            color = if (b.utilizationFraction > 0.72f) JarvisColors.WarningAmber else JarvisColors.AccentBlue,
                            trackColor = JarvisColors.SurfaceBorder
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(12.dp))
                            .background(JarvisColors.BgDeep)
                            .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = req.prettyJson(),
                            color = JarvisColors.TextPrimary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onToggleInspector(false) }) {
                    Text("Close", color = JarvisColors.AccentBlue)
                }
            }
        )
    }
}

@Composable
private fun StarterSuggestionCard(
    icon: ImageVector,
    category: String,
    prompt: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .heightIn(min = 104.dp)
            .liquidGlass(Glass.Jarvis, RoundedCornerShape(18.dp))
            .background(JarvisColors.GlassTint, RoundedCornerShape(18.dp))
            .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .semantics { contentDescription = "Run prompt: $prompt" },
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = JarvisColors.GlowBlue, modifier = Modifier.size(16.dp))
            Text(category.uppercase(), color = JarvisColors.GlowBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = prompt,
            color = JarvisColors.TextPrimary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun JarvisConfirmationGlassCard(
    conf: PendingToolConfirmation,
    onConfirmTool: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(Glass.Jarvis, RoundedCornerShape(16.dp))
            .background(JarvisColors.GlassTint, RoundedCornerShape(16.dp))
            .border(1.dp, JarvisColors.WarningAmber.copy(0.62f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Shield, null, tint = JarvisColors.WarningAmber, modifier = Modifier.size(18.dp))
            Text("${conf.risk.label}: ${conf.previewTitle}", color = JarvisColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
        Text(conf.previewDetails, color = JarvisColors.TextSecondary, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { onConfirmTool(false) },
                modifier = Modifier.weight(1f).testTag("confirm_tool_deny"),
                shape = CircleShape,
                border = BorderStroke(1.dp, JarvisColors.ErrorRed.copy(alpha = 0.65f))
            ) { Text("Deny", color = JarvisColors.ErrorRed, fontWeight = FontWeight.SemiBold) }
            Button(
                onClick = { onConfirmTool(true) },
                modifier = Modifier.weight(1f).testTag("confirm_tool_approve"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.AccentPrimary)
            ) { Text("Approve", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageCard(
    msg: JarvisMessageEntity,
    displayMarkdown: String,
    isStreaming: Boolean,
    isLastAssistant: Boolean,
    showUpdatedBadge: Boolean,
    reducedMotion: Boolean,
    codeWebViewEnabled: Boolean,
    onRunPreview: (String, String) -> Unit,
    onSaveImage: (String) -> Unit,
    onSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onShare: () -> Unit,
    onRunFollowUp: (String) -> Unit
) {
    val context = LocalContext.current
    val isUser = msg.role == "user"
    val executions = remember(msg.toolExecutionsJson) {
        JarvisRepository.decodeExecutions(msg.toolExecutionsJson)
    }
    val entryAnim = remember(msg.id) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(msg.id) {
        if (!reducedMotion) {
            entryAnim.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 360f))
        } else {
            entryAnim.snapTo(1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entryAnim.value
                translationY = (1f - entryAnim.value) * 18.dp.toPx()
            },
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Column(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(JarvisColors.SurfaceBubbleUser)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                msg.attachmentUri?.let { uriStr ->
                    AsyncImage(
                        model = Uri.parse(uriStr),
                        contentDescription = "User Attachment",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                Text(msg.content, color = Color.White, fontSize = 15.sp, lineHeight = 20.sp)
            }
        } else {
            // Clean full-width assistant typography + collapsible tool timeline + action chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (msg.isError) {
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x442E1019))
                                .border(1.dp, JarvisColors.ErrorRed.copy(0.55f), RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        } else {
                            Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showUpdatedBadge) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(JarvisColors.AccentBlue.copy(alpha = 0.22f))
                            .border(0.8.dp, JarvisColors.AccentBlue.copy(0.6f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Updated from high-accuracy transcript", color = JarvisColors.GlowBlue, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (executions.isNotEmpty()) {
                    var timelineExpanded by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(Glass.Jarvis, RoundedCornerShape(14.dp))
                            .background(JarvisColors.GlassTint, RoundedCornerShape(14.dp))
                            .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(14.dp))
                            .clickable { timelineExpanded = !timelineExpanded }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                if (executions.all { it.success }) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (executions.all { it.success }) JarvisColors.SuccessGreen else JarvisColors.WarningAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Agent Timeline (${executions.size} step${if (executions.size == 1) "" else "s"}) • ${executions.last().summary}",
                                color = JarvisColors.GlowBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Toggle timeline", tint = JarvisColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                        AnimatedVisibility(visible = timelineExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                executions.forEachIndexed { stepIdx, exec ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            if (exec.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (exec.success) JarvisColors.SuccessGreen else JarvisColors.ErrorRed,
                                            modifier = Modifier.size(14.dp).padding(top = 2.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${stepIdx + 1}. ${exec.summary}", color = JarvisColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            if (exec.details.isNotBlank()) {
                                                Text(exec.details, color = JarvisColors.TextSecondary, fontSize = 11.sp)
                                            }
                                            exec.outputUri?.takeIf { it.isNotBlank() }?.let { thumb ->
                                                Spacer(Modifier.height(4.dp))
                                                AsyncImage(
                                                    model = Uri.parse(thumb),
                                                    contentDescription = "Jarvis view snapshot",
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(100.dp)
                                                        .clip(RoundedCornerShape(10.dp)),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                JarvisMarkdownMessage(
                    markdown = displayMarkdown,
                    codeWebViewEnabled = codeWebViewEnabled,
                    isStreaming = isStreaming,
                    onRunPreview = onRunPreview
                )

                if (!isStreaming) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistantActionChip(Icons.Rounded.ContentCopy, "Copy") {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Jarvis Reply", displayMarkdown))
                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        }
                        AssistantActionChip(Icons.Rounded.Refresh, "Regenerate", onClick = onRegenerate)
                        AssistantActionChip(Icons.Rounded.Share, "Share", onClick = onShare)
                        AssistantActionChip(Icons.AutoMirrored.Rounded.VolumeUp, "Speak", onClick = onSpeak)
                    }

                    if (isLastAssistant) {
                        val followUps = remember(msg.id, displayMarkdown) {
                            when {
                                displayMarkdown.contains("youtube", true) -> listOf("Pause the video", "Next video")
                                displayMarkdown.contains("whatsapp", true) -> listOf("Summarize unread messages", "Open WhatsApp")
                                else -> listOf("Explain in short", "Turn this into a routine")
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            followUps.forEach { suggestion ->
                                QuickActionPill(Icons.Rounded.AutoAwesome, suggestion, JarvisColors.GlowBlue) {
                                    onRunFollowUp(suggestion)
                                }
                            }
                        }
                    }
                }
            }

            msg.generatedImageUri?.let { imgUri ->
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(18.dp))
                ) {
                    AsyncImage(
                        model = Uri.parse(imgUri),
                        contentDescription = "Generated Image",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC061236))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(msg.engineLabel, color = JarvisColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xDD0B1E55))
                            .border(1.dp, JarvisColors.SurfaceBorder, CircleShape)
                            .clickable { onSaveImage(imgUri) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Download, null, tint = JarvisColors.AccentBlue, modifier = Modifier.size(15.dp))
                        Text("Save to Gallery", color = JarvisColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(JarvisColors.SurfaceElevated.copy(alpha = 0.72f))
            .border(0.8.dp, JarvisColors.SurfaceBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .semantics { contentDescription = "$label assistant message" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = JarvisColors.TextSecondary, modifier = Modifier.size(13.dp))
        Text(label, color = JarvisColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .liquidGlass(Glass.Jarvis, CircleShape)
            .background(JarvisColors.GlassTint, CircleShape)
            .border(1.dp, JarvisColors.SurfaceBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(15.dp))
        Text(label, color = JarvisColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}
