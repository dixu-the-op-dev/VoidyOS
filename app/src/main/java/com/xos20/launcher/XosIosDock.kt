package com.xos20.launcher

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.iosapps.IosAppPalette
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LocalTextColorMode
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import com.xos20.launcher.liquidglass.liquidGlass
import com.xos20.launcher.liquidglass.resolveAutoBlackWhiteInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class DockDefaultArtworkKind { NONE, PHONE, SAFARI, MESSAGES, MUSIC }

/**
 * Classifies whether a dock app corresponds to the iconic 4 iOS Dock defaults (Phone, Browser,
 * Messages, Music) so crisp glossy vector artwork can render cleanly if no external icon pack
 * or third-party app icon overrides it.
 */
fun classifyDockArtworkKind(app: AppEntry): DockDefaultArtworkKind {
    val pkg = app.pkg.lowercase()
    val cls = app.cls.lowercase()
    val label = app.label.lowercase()
    val isBuiltIn = pkg == OWN
    if (!isBuiltIn && pkg.isNotBlank()) {
        // Real installed apps only use classic glossy art if they are standard system dialer/sms/music/browser
        // without conflicting with third-party branding (e.g. Chrome, WhatsApp, Spotify keep their real app icons).
        return when {
            pkg == "com.android.dialer" || pkg == "com.google.android.dialer" || pkg == "com.samsung.android.dialer" ->
                DockDefaultArtworkKind.PHONE
            pkg == "com.android.mms" || pkg == "com.google.android.apps.messaging" || pkg == "com.samsung.android.messaging" ->
                DockDefaultArtworkKind.MESSAGES
            pkg == "com.android.browser" || pkg == "org.lineageos.jelly" ->
                DockDefaultArtworkKind.SAFARI
            pkg == "com.android.music" || pkg == "com.apple.android.music" ->
                DockDefaultArtworkKind.MUSIC
            else -> DockDefaultArtworkKind.NONE
        }
    }
    return when {
        cls == "dialer" || label.contains("phone") || label.contains("dialer") -> DockDefaultArtworkKind.PHONE
        cls == "messages" || cls == "sms" || label.contains("message") -> DockDefaultArtworkKind.MESSAGES
        cls == "browser" || label.contains("browser") || label.contains("safari") -> DockDefaultArtworkKind.SAFARI
        cls == "music" || label.contains("music") -> DockDefaultArtworkKind.MUSIC
        else -> DockDefaultArtworkKind.NONE
    }
}

fun formatDockBadgeText(count: Int): String = if (count > 999) "99+" else count.toString()

data class IosDockMetrics(
    val scale: Float,
    val dockWidth: Dp,
    val dockHeight: Dp,
    val cornerRadius: Dp,
    val innerHorizontalPad: Dp,
    val iconSpacing: Dp,
    val iconSize: Dp,
    val searchPillWidth: Dp,
    val searchPillHeight: Dp,
    val searchAboveDockGap: Dp,
    val dotsAboveSearchGap: Dp
)

fun computeIosDockMetrics(
    screenWidthDp: Float,
    screenHeightDp: Float,
    slotCount: Int,
    baseIconDp: Float,
    isLandscape: Boolean
): IosDockMetrics {
    val refBase = if (isLandscape) min(screenWidthDp, screenHeightDp) else screenWidthDp
    val scale = (refBase / 412f).coerceIn(0.78f, 1.30f)
    val clampedSlots = slotCount.coerceIn(4, 5)
    val rawDockW = (372f * scale).coerceAtMost(screenWidthDp - 24f)
    val dockHeight = (100f * scale).coerceIn(82f, 124f)
    val innerPad = 16f * scale
    val spacing = if (clampedSlots >= 5) 10f * scale else 15f * scale
    val maxAvailPerIcon = ((rawDockW - innerPad * 2f - spacing * (clampedSlots - 1)) / clampedSlots)
        .coerceAtLeast(48f)
    val targetIcon = (baseIconDp * scale).coerceAtMost(maxAvailPerIcon)
    return IosDockMetrics(
        scale = scale,
        dockWidth = rawDockW.dp,
        dockHeight = dockHeight.dp,
        cornerRadius = (42f * scale).dp,
        innerHorizontalPad = innerPad.dp,
        iconSpacing = spacing.dp,
        iconSize = targetIcon.dp,
        searchPillWidth = (84f * scale).coerceAtLeast(76f).dp,
        searchPillHeight = (28f * scale).coerceAtLeast(26f).dp,
        searchAboveDockGap = (27f * scale).dp,
        dotsAboveSearchGap = (14f * scale).dp
    )
}

@Composable
fun XosIosDockHost(
    ui: Ui,
    pageCount: Int,
    currentPage: Int,
    visible: Boolean,
    editing: Boolean,
    selecting: Boolean,
    dockLightWallpaper: Boolean,
    onSearchPillClick: () -> Unit,
    onSearchPillLongClick: (() -> Unit)? = null,
    onOpenPersonalizeDialog: (String) -> Unit,
    onExitEdit: () -> Unit,
    onDockTopChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfgOrientation = LocalConfiguration.current.orientation
    val isLandscape = cfgOrientation == Configuration.ORIENTATION_LANDSCAPE

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)
        ) { it / 2 } + fadeIn(),
        exit = slideOutVertically(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
        ) { it / 2 } + fadeOut(),
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            val slotLimit = ui.cfg.dockSlots.v.coerceIn(4, 5)
            val metrics = remember(maxWidth, maxHeight, slotLimit, ui.cfg.dockIconSizeDp.v, isLandscape) {
                computeIosDockMetrics(
                    screenWidthDp = maxWidth.value,
                    screenHeightDp = maxHeight.value,
                    slotCount = slotLimit,
                    baseIconDp = ui.cfg.dockIconSizeDp.v.toFloat(),
                    isLandscape = isLandscape
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (editing && !selecting) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E1E22).copy(alpha = 0.56f))
                            .border(
                                width = 0.85.dp,
                                color = Color.White.copy(alpha = 0.24f),
                                shape = CircleShape
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("edit_page_indicator_pill"),
                        contentAlignment = Alignment.Center
                    ) {
                        PageIndicator(
                            count = pageCount,
                            current = currentPage.coerceAtMost((pageCount - 1).coerceAtLeast(0)),
                            lightWallpaper = false
                        )
                    }
                    HomePersonalizeBottomBar(
                        ui = ui,
                        onOpenDialog = onOpenPersonalizeDialog,
                        onDone = onExitEdit
                    )
                } else {
                    PageIndicator(
                        count = pageCount,
                        current = currentPage.coerceAtMost((pageCount - 1).coerceAtLeast(0)),
                        lightWallpaper = dockLightWallpaper,
                        modifier = Modifier.padding(
                            bottom = if (ui.cfg.showHomeSearchPill.v) metrics.dotsAboveSearchGap else metrics.searchAboveDockGap
                        )
                    )

                    if (ui.cfg.showHomeSearchPill.v) {
                        IosSearchCapsulePill(
                            width = metrics.searchPillWidth,
                            height = metrics.searchPillHeight,
                            lightWallpaper = dockLightWallpaper,
                            onClick = onSearchPillClick,
                            onLongClick = onSearchPillLongClick,
                            modifier = Modifier
                                .padding(bottom = metrics.searchAboveDockGap)
                        )
                    }

                    XosIosDock(
                        ui = ui,
                        metrics = metrics,
                        slotLimit = slotLimit,
                        modifier = Modifier.onGloballyPositioned { onDockTopChanged(it.positionInRoot().y) }
                    )
                }
            }
        }
    }
}

@Composable
fun IosSearchCapsulePill(
    width: Dp,
    height: Dp,
    lightWallpaper: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pillGlass = GlassTheme.config(GlassSlot.Pill)
    val ink = resolveAutoBlackWhiteInk(
        isLightBg = isGlassSurfaceLight(lightWallpaper, pillGlass),
        mode = LocalTextColorMode.current
    )
    val pillRimStops = remember {
        arrayOf(
            0f to Color.White.copy(alpha = 0.72f),
            0.40f to Color.White.copy(alpha = 0.16f),
            0.75f to Color.White.copy(alpha = 0.14f),
            1f to Color.White.copy(alpha = 0.52f)
        )
    }
    Box(
        modifier = modifier
            .xosBouncyPress(pressedScale = 0.91f)
            .defaultMinSize(minWidth = width, minHeight = 48.dp)
            .pointerInput(onClick, onLongClick) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongClick?.invoke() }
                )
            }
            .testTag("home_search_pill"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = width)
                .height(height)
                .clip(CircleShape)
                .liquidGlass(pillGlass, CircleShape)
                .border(
                    width = 0.95.dp,
                    brush = Brush.linearGradient(colorStops = pillRimStops),
                    shape = CircleShape
                )
                .interactiveRimGlow(
                    CircleShape,
                    glowColor = Color.White,
                    baseRimAlpha = 0.48f
                )
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search apps",
                tint = ink.copy(alpha = 0.92f),
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (SidekickAiStore.triggerMode == SidekickTriggerMode.HOLD_SEARCH) "Hold" else "Search",
                color = ink.copy(alpha = 0.95f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            if (SidekickAiStore.triggerMode == SidekickTriggerMode.HOLD_SEARCH) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(SidekickAiStore.selectedAvatar.accentColor)
                )
            }
        }
    }
}

@Composable
fun XosIosDock(
    ui: Ui,
    metrics: IosDockMetrics,
    slotLimit: Int,
    modifier: Modifier = Modifier
) {
    val dockGlass = if (ui.cfg.dockGlass.v == 0) {
        GlassTheme.config(GlassSlot.Dock)
    } else {
        GlassTheme.config(GlassSlot.Panel)
    }
    val dockApps = remember(ui.st.dock.toList(), ui.apps, slotLimit, ui.cfg.hiddenApps.v) {
        ui.st.dock.mapNotNull { id ->
            ui.apps[id]?.takeIf { !ui.cfg.isEntryHidden(it) }
        }.take(slotLimit)
    }
    val dockShape = RoundedCornerShape(metrics.cornerRadius)
    val dockHover = ui.dragCoordinator.hoveredTarget as? DragHoverTarget.DockSlot

    var hoverSlideX by remember { mutableStateOf<Float?>(null) }
    val h10Magnify = MotionPrefs.isEnabled("H10") &&
        !MotionPrefs.reduce &&
        MotionPrefs.getVariant(MotionCatalog.H10) == "Bounce + Magnify"

    val dockRimStops = remember {
        arrayOf(
            0f to Color.White.copy(alpha = 0.74f),
            0.35f to Color.White.copy(alpha = 0.16f),
            0.70f to Color.White.copy(alpha = 0.16f),
            1f to Color.White.copy(alpha = 0.50f)
        )
    }
    Box(
        modifier = modifier
            .width(metrics.dockWidth)
            .height(metrics.dockHeight)
            .liquidGlass(dockGlass, dockShape)
            .border(
                width = 0.95.dp,
                brush = Brush.linearGradient(colorStops = dockRimStops),
                shape = dockShape
            )
            .interactiveRimGlow(
                dockShape,
                glowColor = if (dockHover?.valid == true) VoidOsStyleStore.current.primaryColor else Color.White,
                baseRimAlpha = if (dockHover?.valid == true) 0.78f else 0.48f
            )
            .then(
                if (dockHover != null && !dockHover.valid) {
                    Modifier.border(1.5.dp, Color(0xFFFF453A).copy(alpha = 0.85f), dockShape)
                } else Modifier
            )
            .pointerInput(h10Magnify, ui.st.editing) {
                if (h10Magnify && !ui.st.editing) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val active = ev.changes.firstOrNull { it.pressed }
                            hoverSlideX = active?.position?.x
                        }
                    }
                } else {
                    hoverSlideX = null
                }
            }
            .padding(horizontal = metrics.innerHorizontalPad)
            .testTag("xos_ios_dock"),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(metrics.iconSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dockWidthPx = with(density) { metrics.dockWidth.toPx() }.coerceAtLeast(1f)
            dockApps.forEachIndexed { idx, app ->
                val shiftDp by animateDpAsState(
                    targetValue = when {
                        dockHover == null || !dockHover.valid -> 0.dp
                        idx < dockHover.index -> (-5).dp
                        idx >= dockHover.index -> 5.dp
                        else -> 0.dp
                    },
                    animationSpec = MotionCatalog.byId("H5").spec(),
                    label = "dock_reflow_${app.id}"
                )
                val centerFrac = (idx + 0.5f) / dockApps.size.coerceAtLeast(1)
                val distFrac = hoverSlideX?.let { kotlin.math.abs((it / dockWidthPx) - centerFrac) } ?: 1f
                val targetMag = if (h10Magnify && hoverSlideX != null && distFrac < 0.24f) {
                    1f + (1f - distFrac / 0.24f) * 0.22f
                } else 1f
                val magScale by animateFloatAsState(
                    targetValue = targetMag,
                    animationSpec = MotionCatalog.byId("H10").spec(),
                    label = "dock_mag_$idx"
                )
                IosDockAppSlot(
                    app = app,
                    ui = ui,
                    iconSize = metrics.iconSize,
                    shiftX = shiftDp,
                    externalScale = magScale
                )
            }
        }
    }
}

@Composable
private fun IosDockAppSlot(
    app: AppEntry,
    ui: Ui,
    iconSize: Dp,
    shiftX: Dp = 0.dp,
    externalScale: Float = 1f
) {
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var pressed by remember { mutableStateOf(false) }
    val scaleAnim by animateFloatAsState(
        targetValue = if (pressed) 0.89f else 1f,
        animationSpec = MotionCatalog.byId("H8").spec(),
        label = "dock_icon_press"
    )
    val jiggle = rememberEditJiggle(ui.st.editing, app.id.hashCode())
    val drag = ui.st.drag
    val hidden = drag != null && drag.dockApp == app.id
    val badgeCount = ui.badges[app.pkg] ?: 0
    val badgeWhiteStyle = ui.cfg.dockBadgeStyle.v == 1

    Box(
        modifier = Modifier
            .size(iconSize)
            .offset(x = shiftX)
            .graphicsLayer {
                scaleX = scaleAnim * externalScale
                scaleY = scaleAnim * externalScale
                rotationZ = jiggle
                alpha = if (hidden) 0f else 1f
            }
            .onGloballyPositioned { coords = it }
            .pointerInput(ui.st.editing, ui.st.selecting, app.id) {
                if (!ui.st.editing) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            tryAwaitRelease()
                            pressed = false
                        },
                        onTap = {
                            ui.launch(app)
                        },
                        onLongPress = {
                            if (!ui.st.selecting) {
                                triggerShortHaptic(ui.act)
                                ui.st.menuAnchorPos = coords?.positionInRoot() ?: Offset.Zero
                                ui.st.menuForDockApp = app.id
                                ui.st.menuFor = null
                            }
                        }
                    )
                }
            }
            .dragHandlers(ui, { coords }, item = null, dockApp = app.id, editing = ui.st.editing)
            .testTag("dock_app_${app.cls.ifBlank { app.pkg }}"),
        contentAlignment = Alignment.Center
    ) {
        IosDockGlyph(app = app, ui = ui, size = iconSize)

        if (badgeCount > 0 && ui.cfg.showIconBadges.v) {
            IosDockCountBadge(
                count = badgeCount,
                whiteStyle = badgeWhiteStyle,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-8).dp)
            )
        }

        if (ui.st.editing) {
            EditMinusBadge(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-8).dp, y = (-8).dp),
                tag = "remove_badge_${app.id}",
                onClick = { ui.st.deleteConfirmDockApp = app.id }
            )
        }
    }
}

@Composable
fun IosDockCountBadge(
    count: Int,
    whiteStyle: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (count <= 0) return
    val bgColor = if (whiteStyle) Color.White else Color(0xFFFF3B30)
    val fgColor = if (whiteStyle) Color(0xFF111827) else Color.White
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
            .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(0.35f))
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .testTag("dock_badge_pill"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = formatDockBadgeText(count),
            color = fgColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun IosDockGlyph(
    app: AppEntry,
    ui: Ui,
    size: Dp
) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val style = ui.cfg.iconStyle.v
    val hasCustomPackIcon = remember(app.id, ui.icons.ver) {
        ui.icons.hasPack && ui.icons.hasPackOverride(app)
    }
    val artworkKind = remember(app.id, hasCustomPackIcon, style) {
        if (hasCustomPackIcon || style != 0) DockDefaultArtworkKind.NONE else classifyDockArtworkKind(app)
    }
    val shape = RoundedCornerShape((size.value * 0.225f).dp)

    Box(
        modifier = Modifier
            .size(size)
            .shadow(6.dp, shape, ambientColor = Color.Black.copy(0.28f), spotColor = Color.Black.copy(0.35f))
            .clip(shape)
    ) {
        when (artworkKind) {
            DockDefaultArtworkKind.PHONE -> GlossyPhoneIcon(Modifier.fillMaxSize())
            DockDefaultArtworkKind.SAFARI -> GlossySafariIcon(Modifier.fillMaxSize())
            DockDefaultArtworkKind.MESSAGES -> GlossyMessagesIcon(Modifier.fillMaxSize())
            DockDefaultArtworkKind.MUSIC -> GlossyMusicIcon(Modifier.fillMaxSize())
            DockDefaultArtworkKind.NONE -> {
                val bmp by produceState(ui.icons.peek(app, style, px), app.id, style, px, ui.icons.ver) {
                    value = withContext(com.xos20.launcher.perf.InteractionGate.ioDispatcher) { ui.icons.get(app, style, px) }
                }
                bmp?.let {
                    Image(it, contentDescription = app.label, modifier = Modifier.fillMaxSize())
                } ?: Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.14f))
                )
            }
        }
        // Subtle glossy top specular rim matching crisp iOS squircle hardware polish
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 0.75.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.12f),
                            Color.White.copy(alpha = 0.24f)
                        )
                    ),
                    shape = shape
                )
        )
    }
}

@Composable
private fun GlossyPhoneIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF6CF282), Color(0xFF28CD41)))
        )
        val w = size.width
        val h = size.height
        val handset = Path().apply {
            moveTo(w * 0.30f, h * 0.24f)
            cubicTo(w * 0.23f, h * 0.24f, w * 0.21f, h * 0.33f, w * 0.25f, h * 0.42f)
            cubicTo(w * 0.32f, h * 0.58f, w * 0.43f, h * 0.69f, w * 0.59f, h * 0.76f)
            cubicTo(w * 0.68f, h * 0.79f, w * 0.76f, h * 0.75f, h * 0.76f, h * 0.68f)
            lineTo(w * 0.76f, h * 0.58f)
            cubicTo(w * 0.76f, h * 0.55f, w * 0.72f, h * 0.53f, w * 0.67f, h * 0.54f)
            lineTo(w * 0.58f, h * 0.56f)
            cubicTo(w * 0.54f, h * 0.54f, w * 0.47f, h * 0.47f, w * 0.45f, h * 0.42f)
            lineTo(w * 0.47f, h * 0.34f)
            cubicTo(w * 0.48f, h * 0.29f, w * 0.46f, h * 0.25f, w * 0.42f, h * 0.24f)
            close()
        }
        drawPath(handset, Color.White)
    }
}

@Composable
private fun GlossySafariIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEFF3F8)))
        )
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.40f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF33B5FF), Color(0xFF007AFF), Color(0xFF0055D4)),
                center = Offset(cx, cy - r * 0.15f),
                radius = r * 1.1f
            ),
            radius = r,
            center = Offset(cx, cy)
        )
        // Compass degree ticks
        for (i in 0 until 24) {
            val angle = Math.toRadians(i * 15.0)
            val isMajor = i % 2 == 0
            val inner = r * if (isMajor) 0.76f else 0.84f
            val outer = r * 0.93f
            drawLine(
                color = Color.White.copy(alpha = if (isMajor) 0.90f else 0.52f),
                start = Offset(cx + (cos(angle) * inner).toFloat(), cy + (sin(angle) * inner).toFloat()),
                end = Offset(cx + (cos(angle) * outer).toFloat(), cy + (sin(angle) * outer).toFloat()),
                strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.9.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Rotated 45-degree needle (Red NE tip, White SW tail)
        rotate(degrees = 45f, pivot = Offset(cx, cy)) {
            val needleLen = r * 0.72f
            val needleW = r * 0.17f
            val north = Path().apply {
                moveTo(cx, cy - needleLen)
                lineTo(cx + needleW, cy)
                lineTo(cx - needleW, cy)
                close()
            }
            val south = Path().apply {
                moveTo(cx, cy + needleLen)
                lineTo(cx + needleW, cy)
                lineTo(cx - needleW, cy)
                close()
            }
            drawPath(north, Color(0xFFFF3B30))
            drawPath(south, Color.White)
            drawCircle(Color(0xFFE5E7EB), radius = needleW * 0.45f, center = Offset(cx, cy))
        }
    }
}

@Composable
private fun GlossyMessagesIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF6CF282), Color(0xFF28CD41)))
        )
        val w = size.width
        val h = size.height
        val bw = w * 0.66f
        val bh = h * 0.52f
        val bx = (w - bw) / 2f
        val by = h * 0.21f
        // Oval speech bubble body
        drawOval(
            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFF3F6FA))),
            topLeft = Offset(bx, by),
            size = Size(bw, bh)
        )
        // Bubble tail bottom-left
        val tail = Path().apply {
            moveTo(bx + bw * 0.22f, by + bh * 0.78f)
            lineTo(bx + bw * 0.08f, by + bh * 1.12f)
            lineTo(bx + bw * 0.40f, by + bh * 0.90f)
            close()
        }
        drawPath(tail, Color(0xFFF6F8FC))
    }
}

@Composable
private fun GlossyMusicIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFFFC5C7D), Color(0xFFFA233B)))
        )
        val w = size.width
        val h = size.height
        val beam = Path().apply {
            moveTo(w * 0.37f, h * 0.25f)
            lineTo(w * 0.72f, h * 0.19f)
            lineTo(w * 0.72f, h * 0.295f)
            lineTo(w * 0.37f, h * 0.355f)
            close()
        }
        drawPath(beam, Color.White)
        // Left & right stems
        drawRect(
            color = Color.White,
            topLeft = Offset(w * 0.37f, h * 0.30f),
            size = Size(w * 0.072f, h * 0.39f)
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(w * 0.648f, h * 0.24f),
            size = Size(w * 0.072f, h * 0.39f)
        )
        // Left & right angled note heads
        drawOval(
            color = Color.White,
            topLeft = Offset(w * 0.25f, h * 0.605f),
            size = Size(w * 0.195f, h * 0.155f)
        )
        drawOval(
            color = Color.White,
            topLeft = Offset(w * 0.525f, h * 0.545f),
            size = Size(w * 0.195f, h * 0.155f)
        )
    }
}
