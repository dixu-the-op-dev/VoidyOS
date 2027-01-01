package com.xos20.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.xos20.launcher.jarvis.JarvisColors
import com.xos20.launcher.jarvis.JarvisOrb
import com.xos20.launcher.jarvis.JarvisOrbMath
import com.xos20.launcher.jarvis.JarvisOrbMotionState
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
private fun Modifier.dynamicBarSurface(
    shape: CornerBasedShape,
    style: DynamicBarStyleConfig,
    animConfig: DynamicBarAnimationConfig,
    elevation: Dp = 14.dp,
    borderAlpha: Float = 0.14f,
    isCompletionPulse: Boolean = false
): Modifier {
    val _glassVer by GlassTheme.version.collectAsState()
    val dynCfg = GlassTheme.config(GlassSlot.DynamicBar)
    val reducedMotion = MotionPrefs.reduce
    val matSpec = animConfig.specFor(BarTransitionType.MATERIAL_TRANSITION)
    val compSpec = animConfig.specFor(BarTransitionType.COMPLETION)

    val cornerDp = if (dynCfg.cornerRadiusDp >= 0f && shape != CircleShape) dynCfg.cornerRadiusDp else 28f
    val resolvedGlass = remember(style, dynCfg, cornerDp, _glassVer) {
        style.toLiquidGlassConfig(dynCfg, cornerDp)
    }

    val animBgAlpha by animateFloatAsState(
        targetValue = style.backgroundAlpha,
        animationSpec = matSpec.floatSpec(260, reducedMotion),
        label = "bar_mat_alpha"
    )
    val animRimAlpha by animateFloatAsState(
        targetValue = if (isCompletionPulse && compSpec.enabled) 0.95f else style.outerRimAlpha.coerceIn(0f, 1f),
        animationSpec = matSpec.floatSpec(240, reducedMotion),
        label = "bar_rim_alpha"
    )
    val animTint by animateColorAsState(
        targetValue = Color(style.tintArgb.toInt()),
        animationSpec = matSpec.colorSpec(260, reducedMotion),
        label = "bar_mat_tint"
    )
    val animBorder by animateColorAsState(
        targetValue = if (isCompletionPulse && compSpec.enabled) Color(0xFF34D399) else Color(style.borderColorArgb.toInt()),
        animationSpec = matSpec.colorSpec(240, reducedMotion),
        label = "bar_border_color"
    )

    if (style.materialMode != BarMaterialMode.SOLID_BLACK || LiquidGlassManager.reduceTransparency || LiquidGlassManager.increaseContrast) {
        val scaledTintAlpha = (resolvedGlass.tint.alpha * (animBgAlpha / style.backgroundAlpha.coerceAtLeast(0.01f))).coerceIn(0.02f, 0.96f)
        val effCfg = resolvedGlass.copy(
            tint = resolvedGlass.tint.copy(alpha = scaledTintAlpha),
            rimAlpha = animRimAlpha,
            borderTint = animBorder
        )
        return this.liquidGlass(effCfg, shape)
    }

    val effShadow = if (style.shadowDp > 0f) style.shadowDp.dp else elevation
    return this
        .shadow(
            elevation = effShadow,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.42f * animBgAlpha),
            spotColor = Color.Black.copy(alpha = 0.48f * animBgAlpha)
        )
        .clip(shape)
        .background(animTint.copy(alpha = animBgAlpha.coerceIn(0.72f, 1f)))
        .let { m ->
            if (style.borderWidthDp > 0.05f && (LiquidGlassManager.thinWhiteRimEnabled || animRimAlpha > 0.05f)) {
                m.border(
                    width = style.borderWidthDp.coerceIn(0.3f, 3.0f).dp,
                    color = animBorder.copy(alpha = maxOf(borderAlpha, animRimAlpha * 0.55f).coerceIn(0f, 0.95f)),
                    shape = shape
                )
            } else m
        }
}

private fun dispatchBarRuleAction(
    action: BarGestureAction,
    card: BarCard,
    onRequestEdit: ((Boolean) -> Unit)? = null
) {
    when (action) {
        BarGestureAction.EXPAND_CARD -> DynamicBarController.expandFront()
        BarGestureAction.OPEN_APP -> {
            card.onOpen?.invoke() ?: DynamicBarController.expandFront()
            DynamicBarController.collapse()
        }
        BarGestureAction.PRIMARY_ACTION -> card.onPrimaryAction?.invoke() ?: DynamicBarController.expandFront()
        BarGestureAction.CYCLE_NEXT -> DynamicBarController.cycleNext()
        BarGestureAction.TOGGLE_PIN -> DynamicBarController.togglePin(card.id)
        BarGestureAction.DISMISS -> DynamicBarController.collapse()
        BarGestureAction.OPEN_STUDIO -> onRequestEdit?.invoke(false) ?: DynamicBarController.expandFront()
        BarGestureAction.NONE -> Unit
    }
}

@Composable
fun DynamicBarHost(
    modifier: Modifier = Modifier,
    onOpenBarStudio: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    val cfg = LocalConfiguration.current
    val view = LocalView.current
    LaunchedEffect(ctx) {
        BarPlacementPrefs.preloadSync(ctx)
        DynamicBarController.ensureStarted(ctx)
    }

    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    LaunchedEffect(imeBottom) {
        DynamicBarController.setImeVisible(imeBottom > 0)
    }

    val state by DynamicBarController.state.collectAsState()
    val lifecycleState by DynamicBarController.lifecycleState.collectAsState()
    val suppressedByLauncher by DynamicBarController.launcherSuppressBar.collectAsState()
    val completionSeq by DynamicBarController.completionPulseSeq.collectAsState()
    val prefsVer by DynamicBarPrefs.version.collectAsState()
    val placeVer by BarPlacementPrefs.version.collectAsState()
    val styleVer by BarStylePrefs.version.collectAsState()
    val animVer by BarAnimationPrefs.version.collectAsState()
    val ruleVer by BarActivityRulePrefs.version.collectAsState()
    val isEditing by BarEditController.isEditing.collectAsState()
    val safeArea = rememberXosSafeArea()
    val screenW = cfg.screenWidthDp.toFloat().coerceAtLeast(320f)
    val cutoutCenterOffset = rememberCutoutCenterOffsetDp(screenW)
    val bucket = remember(cfg.orientation, cfg.smallestScreenWidthDp) { BarPlacementPrefs.bucketKey(ctx) }
    val placement = remember(bucket, placeVer) { BarPlacementPrefs.load(ctx, bucket) }
    val style = remember(styleVer) { BarStylePrefs.load(ctx) }
    val animConfig = remember(animVer) { BarAnimationPrefs.loadAll(ctx) }
    val rules = remember(ruleVer) { BarActivityRulePrefs.loadAll(ctx) }
    val reducedMotion = MotionPrefs.reduce

    var completionActive by remember { mutableStateOf(false) }
    LaunchedEffect(completionSeq) {
        if (completionSeq > 0L) {
            val compSpec = animConfig.specFor(BarTransitionType.COMPLETION)
            if (compSpec.enabled) {
                completionActive = true
                delay(compSpec.effectiveDurationMs(520, reducedMotion).toLong())
                completionActive = false
            }
        }
    }

    val activeWidthDp = when (state.mode) {
        DynamicBarMode.EXPANDED, DynamicBarMode.DECK -> placement.expandedWidthDp
        DynamicBarMode.PEEK -> placement.compactWidthDp
        DynamicBarMode.HIDDEN -> (placement.compactWidthDp * 0.54f).coerceIn(90f, 220f)
    }
    val effectiveTopDp = computeDynamicBarTopOffsetDp(safeArea, placement, lifecycleState)
    val barOffsetX = computeDynamicBarHorizontalOffsetDp(
        screenWidthDp = screenW,
        placement = placement,
        style = style,
        cutoutCenterOffsetDp = cutoutCenterOffset,
        activeWidthDp = activeWidthDp
    )
    val clampedOffsetXPx = with(density) { barOffsetX.dp.roundToPx() }
    val topOffsetPx = with(density) { effectiveTopDp.dp.roundToPx() }
    val posSpec = animConfig.specFor(BarTransitionType.POSITION_MOVEMENT)
    val targetOffset by animateIntOffsetAsState(
        targetValue = IntOffset(clampedOffsetXPx, topOffsetPx),
        animationSpec = posSpec.intOffsetSpec(300, reducedMotion),
        label = "bar_placement_offset"
    )

    val enabled = remember(prefsVer) { DynamicBarPrefs.isEnabled(ctx) }
    val cutoutReveal = remember(prefsVer) { DynamicBarPrefs.cutoutRevealEnabled(ctx) }
    val idleDot = remember(prefsVer) { DynamicBarPrefs.idleDotEnabled(ctx) }
    val alwaysShow = remember(prefsVer) { DynamicBarPrefs.alwaysShowEnabled(ctx) }

    if (!enabled) return

    if (isEditing) {
        BackHandler { BarEditController.exitEditMode() }
        DynamicBarEditOverlay(
            state = state,
            onDone = { BarEditController.exitEditMode() }
        )
        return
    }

    if (suppressedByLauncher) return

    if (state.mode == DynamicBarMode.DECK || state.mode == DynamicBarMode.EXPANDED) {
        BackHandler {
            DynamicBarController.collapse()
        }
    }

    val openSpec = animConfig.specFor(BarTransitionType.OPENING)
    val closeSpec = animConfig.specFor(BarTransitionType.CLOSING)
    val dismissSpec = animConfig.specFor(BarTransitionType.DISMISSAL)
    val arrivalSpec = animConfig.specFor(BarTransitionType.NOTIFICATION_ARRIVAL)
    val persistentSpec = animConfig.specFor(BarTransitionType.PERSISTENT_ACTIVATION)

    val pulseScale by animateFloatAsState(
        targetValue = when {
            completionActive -> 1f + 0.05f * animConfig.specFor(BarTransitionType.COMPLETION).intensity
            lifecycleState == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION && arrivalSpec.enabled ->
                1f + 0.02f * (arrivalSpec.intensity - 1f).coerceAtLeast(0f)
            lifecycleState == DynamicBarLifecycleState.PERSISTENT_ACTIVITY && persistentSpec.enabled ->
                1f + 0.01f * (persistentSpec.intensity - 0.8f).coerceAtLeast(0f)
            else -> 1f
        },
        animationSpec = arrivalSpec.floatSpec(260, reducedMotion),
        label = "bar_lifecycle_scale"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(140f)
    ) {
        val hostWPx = constraints.maxWidth
        val hostHPx = constraints.maxHeight
        val cutoutPx = remember(view, safeArea.cutoutBottomEdgeDp, cutoutCenterOffset, hostWPx, density.density) {
            val cCenter = ((hostWPx * 0.5f) + with(density) { cutoutCenterOffset.dp.toPx() }).roundToInt()
            val cBot = with(density) { safeArea.cutoutBottomEdgeDp.dp.toPx() }.roundToInt()
            (if (safeArea.hasCenterCutout || safeArea.cutoutBottomEdgeDp > 0f) cCenter else null) to cBot
        }
        if ((state.mode == DynamicBarMode.DECK || state.mode == DynamicBarMode.EXPANDED) && !state.imeVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { DynamicBarController.collapse() }
                    )
            )
        }

        if (state.mode == DynamicBarMode.HIDDEN && !state.imeVisible) {
            if (alwaysShow) {
                DynamicBarIdlePill(
                    state = state,
                    placement = placement,
                    style = style,
                    animConfig = animConfig,
                    onLongPressEdit = {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        onOpenBarStudio?.invoke() ?: BarEditController.enterEditMode(expanded = false)
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { targetOffset }
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            if (!DynamicBarController.serviceRunning.value) {
                                DynamicBarController.barWindowRuntimeInfo.value = BarWindowRuntimeInfo(
                                    attached = true,
                                    route = DynamicBarRoute.IN_LAUNCHER,
                                    windowLeftPx = b.left.roundToInt(),
                                    windowTopPx = b.top.roundToInt(),
                                    windowWidthPx = b.width.roundToInt(),
                                    windowHeightPx = b.height.roundToInt(),
                                    measuredBarWidthPx = coords.size.width,
                                    measuredBarHeightPx = coords.size.height,
                                    screenWidthPx = hostWPx,
                                    screenHeightPx = hostHPx,
                                    cutoutCenterPx = cutoutPx.first,
                                    cutoutBottomPx = cutoutPx.second,
                                    cutoutRectValid = true,
                                    touchFlagsValid = true,
                                    recalcCount = DynamicBarController.barWindowRuntimeInfo.value.recalcCount
                                )
                            }
                        }
                )
            } else if (cutoutReveal) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(clampedOffsetXPx, (topOffsetPx - with(density) { 4.dp.roundToPx() }).coerceAtLeast(0)) }
                        .size(width = 48.dp, height = 28.dp)
                        .pointerInput(Unit) {
                            detectQuickLongPressOrTap(
                                onTap = { DynamicBarController.revealDeck() },
                                onLongPress = {
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    onOpenBarStudio?.invoke() ?: BarEditController.enterEditMode(expanded = false)
                                }
                            )
                        }
                        .testTag("dynamic_bar_cutout_trigger"),
                    contentAlignment = Alignment.Center
                ) {
                    if (idleDot && state.cards.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(state.activeCard?.accentColor ?: Color(0xFF00E5FF))
                        )
                    }
                }
            }
        }

        val activeExitSpec = if (lifecycleState == DynamicBarLifecycleState.DISMISSED) dismissSpec else closeSpec
        AnimatedVisibility(
            visible = state.mode != DynamicBarMode.HIDDEN && !state.imeVisible && state.cards.isNotEmpty(),
            enter = slideInVertically(
                animationSpec = openSpec.intOffsetSpec(280, reducedMotion)
            ) { -it } + scaleIn(
                initialScale = (0.90f - 0.08f * openSpec.intensity).coerceIn(0.68f, 0.98f),
                animationSpec = openSpec.floatSpec(280, reducedMotion)
            ) + fadeIn(animationSpec = openSpec.floatSpec(220, reducedMotion)),
            exit = slideOutVertically(
                animationSpec = activeExitSpec.intOffsetSpec(240, reducedMotion)
            ) { -it } + scaleOut(
                targetScale = 0.88f,
                animationSpec = activeExitSpec.floatSpec(240, reducedMotion)
            ) + fadeOut(animationSpec = activeExitSpec.floatSpec(200, reducedMotion)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { targetOffset }
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
                .padding(
                    start = maxOf(10.dp, safeArea.startDp.dp + 4.dp),
                    end = maxOf(10.dp, safeArea.endDp.dp + 4.dp)
                )
                .onGloballyPositioned { coords ->
                    val b = coords.boundsInWindow()
                    if (!DynamicBarController.serviceRunning.value && coords.size.width > 0) {
                        DynamicBarController.barWindowRuntimeInfo.value = BarWindowRuntimeInfo(
                            attached = true,
                            route = DynamicBarRoute.IN_LAUNCHER,
                            windowLeftPx = b.left.roundToInt(),
                            windowTopPx = b.top.roundToInt(),
                            windowWidthPx = b.width.roundToInt(),
                            windowHeightPx = b.height.roundToInt(),
                            measuredBarWidthPx = coords.size.width,
                            measuredBarHeightPx = coords.size.height,
                            screenWidthPx = hostWPx,
                            screenHeightPx = hostHPx,
                            cutoutCenterPx = cutoutPx.first,
                            cutoutBottomPx = cutoutPx.second,
                            cutoutRectValid = true,
                            touchFlagsValid = true,
                            recalcCount = DynamicBarController.barWindowRuntimeInfo.value.recalcCount
                        )
                    }
                }
        ) {
            DynamicBarStage(
                state = state,
                placement = placement,
                style = style,
                animConfig = animConfig,
                rules = rules,
                isCompletionPulse = completionActive,
                onRequestEdit = { expanded ->
                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                    onOpenBarStudio?.invoke() ?: BarEditController.enterEditMode(expanded = expanded)
                }
            )
        }
    }
}

/**
 * Custom 0.2s (200ms) long-press + short-tap gesture detector that yields immediately on drag
 * so swipe-up/down/next handlers continue to function without interference.
 */
private suspend fun PointerInputScope.detectQuickLongPressOrTap(
    longPressTimeoutMs: Long = 200L,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val startPos = down.position
        var movedPastSlop = false
        var longPressed = false
        val deadline = System.currentTimeMillis() + longPressTimeoutMs
        while (true) {
            val remaining = (deadline - System.currentTimeMillis()).coerceAtLeast(1L)
            val ev = withTimeoutOrNull(remaining) { awaitPointerEvent() }
            if (ev == null) {
                if (!movedPastSlop) {
                    longPressed = true
                    onLongPress()
                }
                break
            }
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
            if (ch == null || !ch.pressed) {
                if (!movedPastSlop && !longPressed && ch?.isConsumed == false) {
                    ch.consume()
                    onTap()
                }
                break
            }
            if ((ch.position - startPos).getDistance() > slop) {
                movedPastSlop = true
                break
            }
        }
    }
}

@Composable
fun DynamicBarIdlePill(
    state: DynamicBarState,
    modifier: Modifier = Modifier,
    placement: BarPlacement = BarPlacement(),
    style: DynamicBarStyleConfig = DynamicBarStyleConfig(),
    animConfig: DynamicBarAnimationConfig = DynamicBarAnimationConfig(),
    onLongPressEdit: (() -> Unit)? = null
) {
    val active = state.activeCard
    val hasCards = state.cards.isNotEmpty()
    val accent = active?.accentColor ?: Color(0xFF00E5FF)
    val pillW = (placement.compactWidthDp * 0.54f).coerceIn(90f, 220f).dp
    val pillH = (30f * placement.compactScale.coerceIn(0.8f, 1.35f)).dp
    val pillShape = RoundedCornerShape(placement.compactRadiusDp.dp)
    val textInk = Color(style.textColorArgb.toInt())

    Box(
        modifier = modifier
            .size(width = pillW, height = pillH)
            .dynamicBarSurface(pillShape, style = style, animConfig = animConfig, elevation = 8.dp, borderAlpha = 0.14f)
            .pointerInput(hasCards, onLongPressEdit) {
                detectQuickLongPressOrTap(
                    onTap = {
                        if (hasCards) {
                            DynamicBarController.revealDeck()
                        } else {
                            DynamicBarController.postSystemTransient(
                                BarCard(
                                    id = "sys_bar_ready",
                                    sourceKey = "system",
                                    kind = BarKind.SYSTEM,
                                    priority = 50,
                                    title = "Dynamic Bar",
                                    subtitle = "Live & monitoring tasks",
                                    isLive = false,
                                    isPassiveEvent = true,
                                    accentColor = Color(0xFF38BDF8),
                                    onCancel = { DynamicBarLiveSignals.systemTransientCard.value = null }
                                ),
                                durationMs = 1800L
                            )
                        }
                    },
                    onLongPress = { onLongPressEdit?.invoke() }
                )
            }
            .padding(horizontal = 10.dp)
            .testTag("dynamic_bar_idle_pill"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (hasCards) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    if (state.cards.size > 1) {
                        Text(
                            text = "${state.cards.size}",
                            color = textInk.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Spacer(Modifier.width(6.dp))
            }

            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0A0A))
                    .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(3.5.dp)
                        .clip(CircleShape)
                        .background(if (hasCards) accent.copy(alpha = 0.72f) else Color(0x4538BDF8))
                )
            }
        }
    }
}

@Composable
fun DynamicBarStage(
    state: DynamicBarState,
    modifier: Modifier = Modifier,
    placement: BarPlacement = BarPlacement(),
    style: DynamicBarStyleConfig = DynamicBarStyleConfig(),
    animConfig: DynamicBarAnimationConfig = DynamicBarAnimationConfig(),
    rules: Map<BarKind, DynamicBarActivityRule> = emptyMap(),
    isCompletionPulse: Boolean = false,
    onRequestEdit: ((Boolean) -> Unit)? = null
) {
    val active = state.activeCard ?: return
    val reducedMotion = MotionPrefs.reduce
    val switchSpec = animConfig.specFor(BarTransitionType.ACTIVITY_SWITCH)

    AnimatedContent(
        targetState = state.mode to active.id,
        transitionSpec = {
            (fadeIn(switchSpec.floatSpec(220, reducedMotion)) +
                scaleIn(initialScale = 0.94f, animationSpec = switchSpec.floatSpec(240, reducedMotion)))
                .togetherWith(fadeOut(switchSpec.floatSpec(180, reducedMotion)))
        },
        label = "dynamic_bar_mode",
        modifier = modifier
    ) { (mode, _) ->
        val rule = rules[active.kind] ?: BarActivityRulePrefs.defaultRule(active.kind)
        when (mode) {
            DynamicBarMode.PEEK -> {
                DynamicBarPeekPill(
                    card = active,
                    totalCount = state.cards.size,
                    isPinned = state.pinnedCardId == active.id,
                    placement = placement,
                    style = style,
                    animConfig = animConfig,
                    isCompletionPulse = isCompletionPulse,
                    onTap = { dispatchBarRuleAction(rule.tapAction, active, onRequestEdit) },
                    onLongPress = { dispatchBarRuleAction(rule.longPressAction, active, onRequestEdit) },
                    onSwipeUp = { dispatchBarRuleAction(rule.swipeAction, active, onRequestEdit) },
                    onSwipeNext = { DynamicBarController.cycleNext() },
                    onCancel = { DynamicBarController.cancelCard(active) }
                )
            }
            DynamicBarMode.DECK -> {
                DynamicBarDeck(
                    cards = state.cards,
                    frontIndex = state.frontIndex,
                    pinnedCardId = state.pinnedCardId,
                    placement = placement,
                    style = style,
                    animConfig = animConfig,
                    isCompletionPulse = isCompletionPulse,
                    onRequestEdit = onRequestEdit
                )
            }
            DynamicBarMode.EXPANDED -> {
                DynamicBarExpandedCard(
                    card = active,
                    totalCount = state.cards.size,
                    frontIndex = state.frontIndex,
                    isPinned = state.pinnedCardId == active.id,
                    placement = placement,
                    style = style,
                    animConfig = animConfig,
                    isCompletionPulse = isCompletionPulse,
                    onTogglePin = { DynamicBarController.togglePin(active.id) },
                    onEditLayout = onRequestEdit?.let { cb -> { cb(true) } },
                    onNextCard = { DynamicBarController.cycleNext() },
                    onCollapse = { DynamicBarController.collapse() },
                    onCancel = { DynamicBarController.cancelCard(active) }
                )
            }
            DynamicBarMode.HIDDEN -> Unit
        }
    }
}

@Composable
private fun DynamicBarPeekPill(
    card: BarCard,
    totalCount: Int,
    isPinned: Boolean,
    placement: BarPlacement,
    style: DynamicBarStyleConfig,
    animConfig: DynamicBarAnimationConfig,
    isCompletionPulse: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeUp: () -> Unit,
    onSwipeNext: () -> Unit,
    onCancel: () -> Unit
) {
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val reducedMotion = MotionPrefs.reduce
    val iconSpec = animConfig.specFor(BarTransitionType.ICON_TRANSITION)
    val textSpec = animConfig.specFor(BarTransitionType.TEXT_TRANSITION)
    val peekShape = RoundedCornerShape(placement.compactRadiusDp.dp)
    val baseW = if (card.presentation == BarActivityPresentation.COMPACT_MINIMAL) {
        (placement.compactWidthDp * 0.68f).coerceIn(110f, 220f)
    } else {
        placement.compactWidthDp.coerceIn(90f, 340f)
    }
    val peekWidth = baseW.dp
    val peekHeight = (44f * placement.compactScale.coerceIn(0.8f, 1.4f)).dp
    val ink = Color(style.textColorArgb.toInt())

    Box(
        modifier = Modifier
            .widthIn(min = peekWidth, max = maxOf(peekWidth, 340.dp))
            .height(peekHeight)
            .dynamicBarSurface(
                peekShape,
                style = style,
                animConfig = animConfig,
                elevation = 12.dp,
                borderAlpha = 0.14f,
                isCompletionPulse = isCompletionPulse
            )
            .pointerInput(card.id, totalCount) {
                detectQuickLongPressOrTap(
                    onTap = { onTap() },
                    onLongPress = { onLongPress() }
                )
            }
            .pointerInput(card.id, totalCount) {
                detectDragGestures(
                    onDragStart = { dragX = 0f; dragY = 0f },
                    onDragEnd = {
                        when {
                            dragY < -36f -> onSwipeUp()
                            dragY > 40f -> DynamicBarController.expandFront()
                            abs(dragX) > 64f && totalCount > 1 -> onSwipeNext()
                        }
                    }
                ) { ch, amt ->
                    ch.consume()
                    dragX += amt.x
                    dragY += amt.y
                }
            }
            .padding(start = 8.dp, end = 8.dp)
            .testTag("dynamic_bar_peek_pill"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = card.id to card.kind,
                transitionSpec = {
                    (fadeIn(iconSpec.floatSpec(200, reducedMotion)) +
                        scaleIn(initialScale = 0.8f, animationSpec = iconSpec.floatSpec(220, reducedMotion)))
                        .togetherWith(fadeOut(iconSpec.floatSpec(160, reducedMotion)))
                },
                label = "bar_peek_icon"
            ) { _ ->
                BarCardIconOrArt(card, size = style.iconSizeDp.coerceIn(18f, 34f).dp)
            }
            AnimatedContent(
                targetState = card.title to card.subtitle,
                transitionSpec = {
                    fadeIn(textSpec.floatSpec(200, reducedMotion))
                        .togetherWith(fadeOut(textSpec.floatSpec(160, reducedMotion)))
                },
                label = "bar_peek_text",
                modifier = Modifier.weight(1f)
            ) { (tTitle, tSub) ->
                Column {
                    Text(
                        text = tTitle,
                        color = ink,
                        fontSize = style.textSizeSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tSub.isNotBlank() && card.presentation != BarActivityPresentation.COMPACT_MINIMAL) {
                        Text(
                            text = tSub,
                            color = ink.copy(alpha = 0.72f),
                            fontSize = (style.textSizeSp - 2.2f).coerceAtLeast(9.5f).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            when (style.indicatorStyle) {
                BarActivityIndicatorStyle.WAVEFORM -> {
                    if (card.kind == BarKind.MEDIA && card.isPlaying) {
                        MiniWaveformBars(color = card.accentColor)
                    } else if (isPinned) {
                        Icon(Icons.Rounded.PushPin, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(13.dp))
                    }
                }
                BarActivityIndicatorStyle.DOT -> {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(card.accentColor))
                }
                BarActivityIndicatorStyle.RING -> {
                    Box(Modifier.size(11.dp).border(1.8.dp, card.accentColor, CircleShape))
                }
                BarActivityIndicatorStyle.PILL_COUNT, BarActivityIndicatorStyle.NONE -> {
                    if (isPinned) {
                        Icon(Icons.Rounded.PushPin, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(13.dp))
                    }
                }
            }
            if (totalCount > 1 && style.indicatorStyle != BarActivityIndicatorStyle.NONE) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.14f))
                        .border(0.6.dp, card.accentColor.copy(alpha = 0.55f), CircleShape)
                        .clickable { onSwipeNext() }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .testTag("dynamic_bar_split_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(card.accentColor)
                    )
                    Text(
                        text = "+${totalCount - 1}",
                        color = ink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            DynamicBarCancelButton(
                requiresHold = card.requiresHoldCancel,
                accentColor = card.accentColor,
                onCancel = onCancel
            )
        }
    }
}

@Composable
private fun DynamicBarDeck(
    cards: List<BarCard>,
    frontIndex: Int,
    pinnedCardId: String?,
    placement: BarPlacement = BarPlacement(),
    style: DynamicBarStyleConfig = DynamicBarStyleConfig(),
    animConfig: DynamicBarAnimationConfig = DynamicBarAnimationConfig(),
    isCompletionPulse: Boolean = false,
    onRequestEdit: ((Boolean) -> Unit)? = null
) {
    if (cards.isEmpty()) return
    val visibleLayers = minOf(3, cards.size)
    val scope = rememberCoroutineScope()
    val reducedMotion = MotionPrefs.reduce
    val switchSpec = animConfig.specFor(BarTransitionType.ACTIVITY_SWITCH)
    val progressSpec = animConfig.specFor(BarTransitionType.PROGRESS)
    val maxAvailW = (LocalConfiguration.current.screenWidthDp - 20).toFloat().coerceAtLeast(240f)
    val deckMaxW = minOf(placement.expandedWidthDp.coerceIn(240f, 440f), maxAvailW).dp
    val deckCardH = (84f * placement.expandedScale.coerceIn(0.85f, 1.3f)).dp
    val deckRadius = placement.expandedRadiusDp.coerceIn(14f, 38f).dp
    val ink = Color(style.textColorArgb.toInt())

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = deckMaxW)
            .height(deckCardH + 8.dp + ((visibleLayers - 1) * 7).dp)
            .testTag("dynamic_bar_deck"),
        contentAlignment = Alignment.TopCenter
    ) {
        val cardWidthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(300f)
        // Draw back-to-front up to 3 layers
        for (layerOffset in (visibleLayers - 1) downTo 0) {
            val cardIdx = (frontIndex + layerOffset) % cards.size
            val card = cards[cardIdx]
            val isFront = layerOffset == 0
            val layerScale = 1f - (layerOffset * 0.055f)
            val layerYDp = (layerOffset * 8).dp
            val layerAlpha = 1f - (layerOffset * 0.18f)

            if (!isFront) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(deckCardH - 2.dp)
                        .graphicsLayer {
                            scaleX = layerScale
                            scaleY = layerScale
                            translationY = layerYDp.toPx()
                            alpha = layerAlpha
                        }
                        .dynamicBarSurface(
                            RoundedCornerShape(deckRadius),
                            style = style,
                            animConfig = animConfig,
                            elevation = 12.dp,
                            borderAlpha = 0.20f
                        )
                )
            } else {
                var offsetX by remember(card.id) { mutableFloatStateOf(0f) }
                var offsetY by remember(card.id) { mutableFloatStateOf(0f) }
                val animatedX by animateFloatAsState(
                    targetValue = offsetX,
                    animationSpec = switchSpec.floatSpec(240, reducedMotion),
                    label = "deck_swipe_x"
                )
                val tiltDeg = ((animatedX / cardWidthPx) * 18f).coerceIn(-6f, 6f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(deckCardH)
                        .graphicsLayer {
                            translationX = animatedX
                            translationY = (offsetY * 0.35f).coerceIn(-40f, 36f)
                            rotationZ = tiltDeg
                        }
                        .dynamicBarSurface(
                            RoundedCornerShape(deckRadius),
                            style = style,
                            animConfig = animConfig,
                            elevation = 16.dp,
                            borderAlpha = 0.14f,
                            isCompletionPulse = isCompletionPulse
                        )
                        .pointerInput(card.id, cards.size, onRequestEdit) {
                            detectQuickLongPressOrTap(
                                onTap = { DynamicBarController.expandFront() },
                                onLongPress = {
                                    if (onRequestEdit != null) onRequestEdit(true)
                                    else DynamicBarController.togglePin(card.id)
                                }
                            )
                        }
                        .pointerInput(card.id, cards.size) {
                            detectDragGestures(
                                onDragStart = { offsetX = 0f; offsetY = 0f; DynamicBarController.onUserInteraction() },
                                onDragCancel = { offsetX = 0f; offsetY = 0f },
                                onDragEnd = {
                                    when {
                                        offsetY < -48f -> DynamicBarController.collapse()
                                        offsetY > 56f -> DynamicBarController.expandFront()
                                        abs(offsetX) > cardWidthPx * 0.25f && cards.size > 1 -> {
                                            if (offsetX < 0f) DynamicBarController.cycleNext()
                                            else DynamicBarController.cyclePrev()
                                        }
                                    }
                                    scope.launch {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            ) { ch, amt ->
                                ch.consume()
                                offsetX += amt.x
                                offsetY += amt.y
                                DynamicBarController.onUserInteraction()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("dynamic_bar_deck_front")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BarCardIconOrArt(card, size = (style.iconSizeDp * 1.65f).coerceIn(36f, 54f).dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = card.title,
                                    color = ink,
                                    fontSize = (style.textSizeSp + 1.5f).sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (pinnedCardId == card.id) {
                                    Icon(Icons.Rounded.PushPin, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(13.dp))
                                }
                            }
                            Text(
                                text = card.subtitle,
                                color = ink.copy(alpha = 0.74f),
                                fontSize = (style.textSizeSp - 0.8f).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            card.progress?.let { frac ->
                                val animFrac by animateFloatAsState(
                                    targetValue = frac.coerceIn(0f, 1f),
                                    animationSpec = progressSpec.floatSpec(280, reducedMotion),
                                    label = "deck_progress"
                                )
                                LinearProgressIndicator(
                                    progress = { animFrac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.5.dp)
                                        .clip(CircleShape),
                                    color = card.accentColor,
                                    trackColor = ink.copy(alpha = 0.16f)
                                )
                            }
                        }

                        if (cards.size > 1) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(ink.copy(alpha = 0.14f))
                                    .clickable { DynamicBarController.cycleNext() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("dynamic_bar_deck_counter")
                            ) {
                                Text(
                                    text = "${frontIndex + 1}/${cards.size}",
                                    color = ink.copy(alpha = 0.90f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        DynamicBarCancelButton(
                            requiresHold = card.requiresHoldCancel,
                            accentColor = card.accentColor,
                            onCancel = { DynamicBarController.cancelCard(card) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicBarExpandedCard(
    card: BarCard,
    totalCount: Int,
    frontIndex: Int,
    isPinned: Boolean,
    placement: BarPlacement = BarPlacement(),
    style: DynamicBarStyleConfig = DynamicBarStyleConfig(),
    animConfig: DynamicBarAnimationConfig = DynamicBarAnimationConfig(),
    isCompletionPulse: Boolean = false,
    onTogglePin: () -> Unit,
    onEditLayout: (() -> Unit)? = null,
    onNextCard: () -> Unit,
    onCollapse: () -> Unit,
    onCancel: () -> Unit
) {
    val maxAvailW = (LocalConfiguration.current.screenWidthDp - 20).toFloat().coerceAtLeast(240f)
    val expMaxW = minOf(placement.expandedWidthDp.coerceIn(240f, 440f), maxAvailW).dp
    val expRadius = placement.expandedRadiusDp.coerceIn(14f, 38f).dp
    val expPad = (16f * placement.expandedScale.coerceIn(0.85f, 1.3f)).dp
    val reducedMotion = MotionPrefs.reduce
    val progressSpec = animConfig.specFor(BarTransitionType.PROGRESS)
    val ink = Color(style.textColorArgb.toInt())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = expMaxW)
            .dynamicBarSurface(
                RoundedCornerShape(expRadius),
                style = style,
                animConfig = animConfig,
                elevation = 20.dp,
                borderAlpha = 0.14f,
                isCompletionPulse = isCompletionPulse
            )
            .pointerInput(card.id) {
                var dragY = 0f
                detectDragGestures(
                    onDragStart = { dragY = 0f },
                    onDragEnd = { if (dragY < -48f) onCollapse() }
                ) { ch, amt ->
                    ch.consume()
                    dragY += amt.y
                }
            }
            .padding(expPad)
            .testTag("dynamic_bar_expanded"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BarCardIconOrArt(
                card = card,
                size = if (card.kind == BarKind.JARVIS) 56.dp else 54.dp,
                modifier = Modifier.clickable {
                    card.onOpen?.invoke()
                    onCollapse()
                }
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        card.onOpen?.invoke()
                        onCollapse()
                    }
            ) {
                Text(
                    text = card.title,
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.subtitle,
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (totalCount > 1) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(0.14f))
                        .clickable { onNextCard() }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text("${frontIndex + 1}/$totalCount", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (onEditLayout != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(0.12f))
                        .clickable { onEditLayout() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.OpenWith,
                        contentDescription = "Resize or move bar",
                        tint = Color.White.copy(0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (isPinned) Color(0xFF00E5FF).copy(0.24f) else Color.White.copy(0.12f))
                    .clickable { onTogglePin() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = if (isPinned) "Unpin" else "Pin",
                    tint = if (isPinned) Color(0xFF00E5FF) else Color.White.copy(0.85f),
                    modifier = Modifier.size(15.dp)
                )
            }
            DynamicBarCancelButton(
                requiresHold = card.requiresHoldCancel,
                accentColor = card.accentColor,
                onCancel = onCancel
            )
        }

        // Progress / Seekbar row
        if (card.kind == BarKind.MEDIA && card.durationMs > 0L) {
            var sliderFrac by remember(card.id, card.positionMs) {
                mutableFloatStateOf((card.positionMs.toFloat() / card.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f))
            }
            Column {
                Slider(
                    value = sliderFrac,
                    onValueChange = { sliderFrac = it },
                    onValueChangeFinished = {
                        card.onSeek?.invoke((sliderFrac * card.durationMs).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(0.22f)
                    ),
                    modifier = Modifier.fillMaxWidth().height(26.dp)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatDurationMs(card.positionMs), color = Color.White.copy(0.65f), fontSize = 10.5.sp)
                    Text("-${formatDurationMs((card.durationMs - card.positionMs).coerceAtLeast(0L))}", color = Color.White.copy(0.65f), fontSize = 10.5.sp)
                }
            }
        } else if (card.progress != null) {
            val animFrac by animateFloatAsState(
                targetValue = card.progress.coerceIn(0f, 1f),
                animationSpec = progressSpec.floatSpec(280, reducedMotion),
                label = "expanded_progress"
            )
            LinearProgressIndicator(
                progress = { animFrac },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = card.accentColor,
                trackColor = ink.copy(0.18f)
            )
        }

        // Interactive Transport / Task Controls Row
        when (card.kind) {
            BarKind.MEDIA -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { card.prevAction?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(0.16f))
                            .clickable { card.onPrimaryAction?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (card.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (card.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { card.nextAction?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            }
            else -> {
                if (card.primaryActionLabel != null || card.secondaryActionLabel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        card.primaryActionLabel?.let { label ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(card.accentColor.copy(alpha = 0.28f))
                                    .border(0.8.dp, card.accentColor.copy(0.65f), CircleShape)
                                    .clickable { card.onPrimaryAction?.invoke() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        card.secondaryActionLabel?.let { label ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(0.14f))
                                    .clickable { card.onSecondaryAction?.invoke() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 26dp circular glass cancel button with optional 0.6s hold-confirm safety ring for ongoing calls.
 */
@Composable
fun DynamicBarCancelButton(
    requiresHold: Boolean,
    accentColor: Color,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val holdProgress = remember { Animatable(0f) }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 34.dp, minHeight = 34.dp)
            .pointerInput(requiresHold, onCancel) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (!requiresHold) {
                        val up = waitForUpOrCancellation()
                        if (up != null) {
                            up.consume()
                            onCancel()
                        }
                    } else {
                        val job = scope.launch {
                            holdProgress.snapTo(0f)
                            holdProgress.animateTo(1f, animationSpec = tween(600))
                            onCancel()
                        }
                        val up = waitForUpOrCancellation()
                        up?.consume()
                        if (holdProgress.value < 0.98f) {
                            job.cancel()
                            scope.launch { holdProgress.snapTo(0f) }
                        }
                    }
                }
            }
            .testTag("dynamic_bar_cancel_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (requiresHold) Color(0x55FF3B30) else Color.White.copy(alpha = 0.22f))
                .border(0.75.dp, Color.White.copy(alpha = 0.36f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (requiresHold && holdProgress.value > 0.01f) {
                Canvas(Modifier.fillMaxSize().padding(1.5.dp)) {
                    drawArc(
                        color = Color(0xFFFF3B30),
                        startAngle = -90f,
                        sweepAngle = 360f * holdProgress.value,
                        useCenter = false,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = if (requiresHold) "Hold 0.6s to end call" else "Cancel task",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun BarCardIconOrArt(
    card: BarCard,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val art = card.artwork
    if (art == null && card.kind == BarKind.JARVIS) {
        val orbSize = if (size >= 50.dp) 56.dp else size
        Box(
            modifier = modifier
                .size(orbSize)
                .clip(CircleShape)
                .background(JarvisColors.BgMid)
                .border(0.8.dp, JarvisColors.AccentBlue.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            JarvisOrb(
                size = orbSize,
                motionState = if (card.isPlaying) JarvisOrbMotionState.SPEAKING else JarvisOrbMotionState.LISTENING,
                rmsNormalized = if (card.isPlaying) 0.56f else 0.22f,
                particleCountOverride = JarvisOrbMath.LITE_PARTICLES,
                enableWakeTextMorph = false,
                showHalo = false,
                showSatelliteArcs = card.progress != null || card.subtitle.contains("tool", ignoreCase = true),
                testTagName = "dynamic_bar_jarvis_orb"
            )
        }
        return
    }
    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(card.accentColor.copy(alpha = 0.24f))
            .border(0.6.dp, Color.White.copy(0.24f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (art != null) {
            Image(
                bitmap = art.asImageBitmap(),
                contentDescription = card.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (card.appPkg.isNotBlank() && card.appPkg != "com.xos20.launcher") {
            CachedAppIcon(
                packageName = card.appPkg,
                label = card.title,
                size = size,
                shape = shape,
                fallbackContent = {
                    Icon(
                        imageVector = iconForBarKind(card.kind),
                        contentDescription = card.title,
                        tint = card.accentColor,
                        modifier = Modifier.size(size * 0.56f)
                    )
                }
            )
        } else if (card.id.contains("torch", ignoreCase = true)) {
            com.xos20.launcher.iosapps.TorchSvgIcon(
                isOn = !card.subtitle.contains("off", ignoreCase = true),
                size = size * 0.62f,
                onTint = card.accentColor,
                offTint = Color.White.copy(alpha = 0.85f)
            )
        } else {
            Icon(
                imageVector = iconForBarKind(card.kind),
                contentDescription = card.title,
                tint = card.accentColor,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

private fun iconForBarKind(kind: BarKind): ImageVector = when (kind) {
    BarKind.CALL -> Icons.Rounded.Call
    BarKind.RECORDING -> Icons.Rounded.FiberManualRecord
    BarKind.NAVIGATION -> Icons.Rounded.Navigation
    BarKind.TIMER -> Icons.Rounded.Timer
    BarKind.MEDIA -> Icons.Rounded.MusicNote
    BarKind.JOY_CONNECT -> Icons.Rounded.Share
    BarKind.DOWNLOAD -> Icons.Rounded.Download
    BarKind.SYSTEM -> Icons.Rounded.Bolt
    BarKind.JARVIS -> Icons.Rounded.AutoAwesome
    BarKind.ALERT -> Icons.Rounded.NotificationsActive
}

@Composable
private fun MiniWaveformBars(color: Color) {
    val inf = rememberInfiniteTransition(label = "eq_wave")
    val p1 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "w1")
    val p2 by inf.animateFloat(0.95f, 0.30f, infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "w2")
    val p3 by inf.animateFloat(0.35f, 0.90f, infiniteRepeatable(tween(490, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "w3")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(16.dp)
    ) {
        listOf(p1, p2, p3).forEach { h ->
            Box(
                Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(h)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return String.format("%d:%02d", m, s)
}
