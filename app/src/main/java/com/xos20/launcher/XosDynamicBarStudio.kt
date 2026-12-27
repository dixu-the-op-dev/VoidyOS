package com.xos20.launcher

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DynamicBarStudioScreen(
    onEnterEditOverlay: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val cfg = LocalConfiguration.current
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        DynamicBarController.ensureStarted(ctx)
        DynamicBarController.studioPreviewActive.value = true
        onDispose {
            DynamicBarController.studioPreviewActive.value = false
        }
    }

    val barState by DynamicBarController.state.collectAsState()
    val completionSeq by DynamicBarController.completionPulseSeq.collectAsState()
    val placeVer by BarPlacementPrefs.version.collectAsState()
    val styleVer by BarStylePrefs.version.collectAsState()
    val animVer by BarAnimationPrefs.version.collectAsState()
    val ruleVer by BarActivityRulePrefs.version.collectAsState()
    val prefsVer by DynamicBarPrefs.version.collectAsState()

    val bucket = remember(cfg.orientation, cfg.smallestScreenWidthDp) { BarPlacementPrefs.bucketKey(ctx) }
    var placement by remember(bucket, placeVer) { mutableStateOf(BarPlacementPrefs.load(ctx, bucket)) }
    var style by remember(styleVer) { mutableStateOf(BarStylePrefs.load(ctx)) }
    var animConfig by remember(animVer) { mutableStateOf(BarAnimationPrefs.loadAll(ctx)) }
    var rules by remember(ruleVer) { mutableStateOf(BarActivityRulePrefs.loadAll(ctx)) }
    var activeTab by remember { mutableIntStateOf(0) }
    var previewCompletion by remember { mutableStateOf(false) }

    LaunchedEffect(completionSeq) {
        if (completionSeq > 0L) {
            previewCompletion = true
            delay(550L)
            previewCompletion = false
        }
    }

    val demoCard = remember {
        BarCard(
            id = "studio_preview_music",
            sourceKey = "media",
            kind = BarKind.MEDIA,
            priority = 60,
            title = "Midnight Telemetry",
            subtitle = "Voidy Studio • Live Preview",
            isLive = true,
            isPersistentActivity = true,
            isPlaying = true,
            progress = 0.62f,
            durationMs = 210_000L,
            positionMs = 130_000L,
            accentColor = Color(0xFF38BDF8),
            primaryActionLabel = "Pause",
            onPrimaryAction = {},
            onCancel = { DynamicBarController.collapse() }
        )
    }

    val previewState = remember(barState, style) {
        if (barState.cards.isNotEmpty() && barState.mode != DynamicBarMode.HIDDEN) {
            barState
        } else {
            DynamicBarState(
                cards = listOf(demoCard),
                mode = DynamicBarMode.PEEK,
                frontIndex = 0
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF060913), Color(0xFF0E162B), Color(0xFF090D18))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("dynamic_bar_studio_screen")
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("bar_studio_back")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                }
                Column {
                    Text("Dynamic Bar Studio", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Live Preview • Cutout Geometry • 12 Animations", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable { onEnterEditOverlay() }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("bar_studio_drag_edit")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.OpenWith, "Drag layout", tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
                        Text("Drag", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable { onOpenDiagnostics() }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("bar_studio_diagnostics")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Tune, "Diagnostics", tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
                        Text("Routes", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Always-visible Live Stage inside Studio
        StudioLiveStage(
            previewState = previewState,
            realState = barState,
            placement = placement,
            style = style,
            animConfig = animConfig,
            rules = rules,
            isCompletionPulse = previewCompletion,
            onTriggerAction = { actionName ->
                triggerStudioSimulation(ctx, scope, actionName)
            }
        )

        // 4 Studio Category Tabs
        val tabs = listOf("Layout", "Appearance", "Animations", "Activities")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                val sel = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (sel) Color(0xFF0284C7) else Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, if (sel) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable { activeTab = idx }
                        .padding(vertical = 9.dp)
                        .testTag("bar_studio_tab_${label.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        // Scrollable Tab Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> BarStudioLayoutTab(
                    ctx = ctx,
                    bucket = bucket,
                    prefsVer = prefsVer,
                    placement = placement,
                    style = style,
                    onUpdatePlacement = { next ->
                        placement = next
                        BarPlacementPrefs.save(ctx, next, bucket)
                    },
                    onUpdateStyle = { next ->
                        style = next
                        BarStylePrefs.save(ctx, next)
                    },
                    onReset = {
                        placement = BarPlacementPrefs.reset(ctx, bucket)
                        style = style.copy(alignment = BarHorizontalAlign.CENTER)
                        BarStylePrefs.save(ctx, style)
                    }
                )
                1 -> BarStudioAppearanceTab(
                    style = style,
                    onUpdateStyle = { next ->
                        style = next
                        BarStylePrefs.save(ctx, next)
                    },
                    onReset = {
                        style = BarStylePrefs.reset(ctx)
                    }
                )
                2 -> BarStudioAnimationsTab(
                    animConfig = animConfig,
                    onSaveSpec = { type, spec ->
                        BarAnimationPrefs.saveSpec(ctx, type, spec)
                        animConfig = BarAnimationPrefs.loadAll(ctx)
                    },
                    onPreviewType = { type ->
                        triggerTransitionPreview(ctx, scope, type)
                    },
                    onResetAll = {
                        animConfig = BarAnimationPrefs.resetAll(ctx)
                    }
                )
                else -> BarStudioActivitiesTab(
                    ctx = ctx,
                    prefsVer = prefsVer,
                    rules = rules,
                    onSaveRule = { kind, rule ->
                        BarActivityRulePrefs.saveRule(ctx, kind, rule)
                        rules = BarActivityRulePrefs.loadAll(ctx)
                    },
                    onResetRules = {
                        rules = BarActivityRulePrefs.resetAll(ctx)
                    }
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StudioLiveStage(
    previewState: DynamicBarState,
    realState: DynamicBarState,
    placement: BarPlacement,
    style: DynamicBarStyleConfig,
    animConfig: DynamicBarAnimationConfig,
    rules: Map<BarKind, DynamicBarActivityRule>,
    isCompletionPulse: Boolean,
    onTriggerAction: (String) -> Unit
) {
    val density = LocalDensity.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0F2442), Color(0xFF1E1B4B), Color(0xFF0F323F))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (previewState.mode == DynamicBarMode.EXPANDED) 186.dp else if (previewState.mode == DynamicBarMode.DECK) 128.dp else 72.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val stageW = maxWidth.value.coerceAtLeast(280f)
            val activeW = when (previewState.mode) {
                DynamicBarMode.EXPANDED, DynamicBarMode.DECK -> minOf(placement.expandedWidthDp, stageW - 12f)
                else -> minOf(placement.compactWidthDp, stageW - 12f)
            }
            val xOffDp = computeDynamicBarHorizontalOffsetDp(
                screenWidthDp = stageW,
                placement = placement,
                style = style,
                cutoutCenterOffsetDp = 0f,
                activeWidthDp = activeW
            )
            val xOffPx = with(density) { xOffDp.dp.roundToPx() }
            if (realState.mode == DynamicBarMode.HIDDEN && realState.cards.isEmpty()) {
                DynamicBarIdlePill(
                    state = previewState,
                    placement = placement,
                    style = style,
                    animConfig = animConfig,
                    modifier = Modifier.offset { IntOffset(xOffPx, 0) }
                )
            } else {
                DynamicBarStage(
                    state = previewState,
                    placement = placement,
                    style = style,
                    animConfig = animConfig,
                    rules = rules,
                    isCompletionPulse = isCompletionPulse,
                    modifier = Modifier.offset { IntOffset(xOffPx, 0) }
                )
            }
        }

        // Simulation Buttons Strip
        val actions = listOf(
            "Notify", "Timer", "Music", "Torch", "Complete", "Expand", "Deck", "Idle"
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            actions.forEach { act ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(0.7.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), CircleShape)
                        .clickable { onTriggerAction(act) }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                        .testTag("bar_studio_sim_${act.lowercase()}")
                ) {
                    Text(act, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun triggerStudioSimulation(ctx: Context, scope: kotlinx.coroutines.CoroutineScope, action: String) {
    DynamicBarController.ensureStarted(ctx)
    when (action) {
        "Notify" -> {
            DynamicBarController.postSystemTransient(
                BarCard(
                    id = "studio_notify_${System.currentTimeMillis() % 10_000}",
                    sourceKey = "system",
                    kind = BarKind.ALERT,
                    priority = 85,
                    title = "Incoming Alert",
                    subtitle = "Notification arrival preview",
                    isLive = false,
                    isPassiveEvent = true,
                    accentColor = Color(0xFF38BDF8),
                    onCancel = { DynamicBarLiveSignals.systemTransientCard.value = null }
                ),
                durationMs = 3500L
            )
            DynamicBarController.triggerPeek(active = false)
        }
        "Timer" -> {
            DynamicBarLiveSignals.startCountdown(60_000L)
            DynamicBarController.triggerPeek(active = true)
        }
        "Music" -> {
            DynamicBarLiveSignals.unsuppress("studio_music_card")
            DynamicBarController.postSystemTransient(
                BarCard(
                    id = "studio_music_card",
                    sourceKey = "system",
                    kind = BarKind.MEDIA,
                    priority = 74,
                    title = "Starlight Synth",
                    subtitle = "Voidy Audio • Playing",
                    isLive = true,
                    isPersistentActivity = true,
                    isPlaying = true,
                    progress = 0.48f,
                    durationMs = 185_000L,
                    positionMs = 88_000L,
                    accentColor = Color(0xFFFA233B),
                    primaryActionLabel = "Pause",
                    onCancel = { DynamicBarLiveSignals.systemTransientCard.value = null }
                ),
                durationMs = 20_000L
            )
            DynamicBarController.triggerPeek(active = true)
        }
        "Torch" -> {
            Torch.toggle(ctx)
            DynamicBarController.triggerPeek(active = true)
        }
        "Complete" -> {
            DynamicBarController.emitCompletionPulse()
            scope.launch {
                delay(420L)
                DynamicBarController.collapse()
            }
        }
        "Expand" -> {
            if (DynamicBarController.state.value.cards.isEmpty()) {
                DynamicBarLiveSignals.startCountdown(45_000L)
            }
            scope.launch {
                delay(40L)
                DynamicBarController.expandFront()
            }
        }
        "Deck" -> {
            if (DynamicBarController.state.value.cards.isEmpty()) {
                DynamicBarLiveSignals.startCountdown(45_000L)
            }
            scope.launch {
                delay(40L)
                DynamicBarController.revealDeck()
            }
        }
        "Idle" -> {
            DynamicBarLiveSignals.stopTimer()
            DynamicBarLiveSignals.systemTransientCard.value = null
            DynamicBarController.collapse()
        }
    }
}

private fun triggerTransitionPreview(ctx: Context, scope: kotlinx.coroutines.CoroutineScope, type: BarTransitionType) {
    when (type) {
        BarTransitionType.OPENING, BarTransitionType.PERSISTENT_ACTIVATION -> triggerStudioSimulation(ctx, scope, "Timer")
        BarTransitionType.CLOSING, BarTransitionType.DISMISSAL -> triggerStudioSimulation(ctx, scope, "Idle")
        BarTransitionType.NOTIFICATION_ARRIVAL -> triggerStudioSimulation(ctx, scope, "Notify")
        BarTransitionType.COMPLETION -> triggerStudioSimulation(ctx, scope, "Complete")
        BarTransitionType.ICON_TRANSITION, BarTransitionType.TEXT_TRANSITION, BarTransitionType.ACTIVITY_SWITCH -> {
            triggerStudioSimulation(ctx, scope, "Music")
            scope.launch {
                delay(450L)
                DynamicBarController.cycleNext()
            }
        }
        BarTransitionType.PROGRESS -> triggerStudioSimulation(ctx, scope, "Expand")
        BarTransitionType.POSITION_MOVEMENT -> {
            val cur = BarStylePrefs.load(ctx)
            val nextAlign = BarHorizontalAlign.entries[(cur.alignment.ordinal + 1) % BarHorizontalAlign.entries.size]
            BarStylePrefs.save(ctx, cur.copy(alignment = nextAlign))
        }
        BarTransitionType.MATERIAL_TRANSITION -> {
            val cur = BarStylePrefs.load(ctx)
            val nextMat = BarMaterialMode.entries[(cur.materialMode.ordinal + 1) % BarMaterialMode.entries.size]
            BarStylePrefs.save(ctx, cur.copy(materialMode = nextMat))
        }
    }
}
