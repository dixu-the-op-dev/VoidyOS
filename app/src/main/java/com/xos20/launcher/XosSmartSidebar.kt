package com.xos20.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Data model for a floating window instance.
 */
data class FloatingWindow(
    val id: String = UUID.randomUUID().toString(),
    val app: AppEntry?,
    val title: String,
    val type: String, // "calc", "notes", "browser", "app"
    var offsetX: Float = 60f,
    var offsetY: Float = 140f,
    var widthDp: Float = 300f,
    var heightDp: Float = 420f,
    var isMinimized: Boolean = false
)

/**
 * Global manager for multitasking floating windows.
 */
class FloatingWindowManager {
    val activeWindows = mutableStateListOf<FloatingWindow>()

    fun openWindow(app: AppEntry?, title: String, type: String) {
        val existing = activeWindows.firstOrNull { it.type == type && (app == null || it.app?.id == app.id) }
        if (existing != null) {
            existing.isMinimized = false
            // Bring to front
            activeWindows.remove(existing)
            activeWindows.add(existing)
            return
        }
        val cascadeOffset = (activeWindows.size * 28f).coerceAtMost(120f)
        activeWindows.add(
            FloatingWindow(
                app = app,
                title = title,
                type = type,
                offsetX = 40f + cascadeOffset,
                offsetY = 120f + cascadeOffset
            )
        )
    }

    fun closeWindow(id: String) {
        activeWindows.removeAll { it.id == id }
    }

    fun toggleMinimize(id: String) {
        val w = activeWindows.firstOrNull { it.id == id } ?: return
        w.isMinimized = !w.isMinimized
    }
}

/**
 * Normal Screen XOS Smart Sidebar.
 * Displays on home screen with direct multitasking floating window apps,
 * quick action shortcuts (Screenshot, Recording, Torch, Mute, Freezer), and custom app dock.
 */
@Composable
fun XosSmartSidebar(
    open: Boolean,
    ui: Ui,
    floatingManager: FloatingWindowManager,
    onTakeScreenshot: () -> Unit,
    onClose: () -> Unit
) {
    val ctx = ui.act

    AnimatedVisibility(
        visible = open,
        enter = slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { -it } + fadeIn(),
        exit = slideOutHorizontally(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) { -it } + fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(0.40f))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClose() }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(290.dp)
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { /* absorb clicks */ }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(start = 10.dp, top = 16.dp, bottom = 16.dp)
                        .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                        .background(Color(0xE6141822))
                        .border(1.dp, Color.White.copy(0.18f), RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Smart Sidebar", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Multitasking & Quick Tools", color = Color.White.copy(0.6f), fontSize = 11.5.sp)
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(0.12f))
                                .clickable { onClose() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Floating Multitasking Apps Row
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FLOATING WINDOW APPS", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SidebarFloatingAppItem(
                                icon = Icons.Rounded.Calculate,
                                label = "Calculator",
                                color = Color(0xFF22D168)
                            ) {
                                floatingManager.openWindow(null, "Calculator", "calc")
                                onClose()
                            }

                            SidebarFloatingAppItem(
                                icon = Icons.Rounded.NoteAlt,
                                label = "Notes",
                                color = Color(0xFFFF9100)
                            ) {
                                floatingManager.openWindow(null, "Notes", "notes")
                                onClose()
                            }

                            SidebarFloatingAppItem(
                                icon = Icons.Rounded.Web,
                                label = "Browser",
                                color = Color(0xFF2979FF)
                            ) {
                                floatingManager.openWindow(null, "Browser", "browser")
                                onClose()
                            }
                        }
                    }

                    // Quick System Shortcuts
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("QUICK TOOLS", color = Color.White.copy(0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)

                        SidebarToolRow(
                            icon = Icons.Rounded.Screenshot,
                            title = "Screenshot",
                            subtitle = "Capture screen (or swipe 3 fingers down)",
                            accent = Color(0xFF00E5FF)
                        ) {
                            onClose()
                            onTakeScreenshot()
                        }

                        SidebarToolRow(
                            icon = Icons.Rounded.Videocam,
                            title = "Screen Recording",
                            subtitle = "Record display & internal audio",
                            accent = Color(0xFFFF5252)
                        ) {
                            android.widget.Toast.makeText(ctx, "Screen recording ready", android.widget.Toast.LENGTH_SHORT).show()
                            onClose()
                        }

                        SidebarToolRow(
                            icon = Icons.Rounded.FlashlightOn,
                            title = "Flashlight",
                            subtitle = if (Torch.on) "Torch is currently ON" else "Torch is OFF",
                            accent = if (Torch.on) Color(0xFFFFD54F) else Color.White
                        ) {
                            Torch.toggle(ctx)
                        }

                        SidebarToolRow(
                            icon = Icons.Rounded.NotificationsOff,
                            title = "Silent / Mute",
                            subtitle = if (Sys.silent(ctx)) "Silent mode Active" else "Sound is Normal",
                            accent = Color(0xFFAB47BC)
                        ) {
                            Sys.toggleSilent(ctx)
                        }

                        SidebarToolRow(
                            icon = Icons.Rounded.Link,
                            title = "Joy Connect",
                            subtitle = "Instant wireless transfer",
                            accent = Color(0xFF2979FF)
                        ) {
                            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("*/*"), "Joy Connect").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            onClose()
                        }

                        SidebarToolRow(
                            icon = Icons.Rounded.Lock,
                            title = "Lock Screen",
                            subtitle = "Lock device with depth clock & biometrics",
                            accent = Color(0xFF00E676)
                        ) {
                            XosLockSecurityManager(ui.act.getSharedPreferences("xos_security", 0)).lockDevice()
                            ui.act.startActivity(Intent(ui.act, LockActivity::class.java))
                            onClose()
                        }
                    }

                    // Installed Apps Floating Launcher
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("PINNED OVERLAY APPS", color = Color.White.copy(0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)

                        val overlayCandidates = ui.apps.values.filter { it.pkg != OWN }.take(6)
                        overlayCandidates.forEach { a ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(0.08f))
                                    .clickable {
                                        floatingManager.openWindow(a, a.label, "app")
                                        onClose()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppGlyph(a, ui, 34.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(a.label, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.OpenInNew, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarFloatingAppItem(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(0.08f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.2f))
                .border(1.dp, color.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
        }
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SidebarToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(0.08f))
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(0.55f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Floating Window Overlay Renderer.
 * Renders multiple floating movable windows on top of the home screen.
 */
@Composable
fun FloatingWindowsOverlayHost(
    floatingManager: FloatingWindowManager,
    ui: Ui
) {
    floatingManager.activeWindows.forEach { window ->
        if (!window.isMinimized) {
            FloatingWindowView(
                window = window,
                ui = ui,
                onClose = { floatingManager.closeWindow(window.id) },
                onMinimize = { floatingManager.toggleMinimize(window.id) }
            )
        }
    }
}

@Composable
fun FloatingWindowView(
    window: FloatingWindow,
    ui: Ui,
    onClose: () -> Unit,
    onMinimize: () -> Unit
) {
    var posX by remember { mutableFloatStateOf(window.offsetX) }
    var posY by remember { mutableFloatStateOf(window.offsetY) }

    Box(
        modifier = Modifier
            .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
            .width(window.widthDp.dp)
            .height(window.heightDp.dp)
            .shadow(16.dp, RoundedCornerShape(22.dp), spotColor = Color.Black.copy(0.5f))
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xF0181D28))
            .border(1.5.dp, Color(0xFF00E5FF).copy(0.4f), RoundedCornerShape(22.dp))
            .zIndex(100f)
    ) {
        Column(Modifier.fillMaxSize()) {
            // Drag-to-move Header Title Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(Color.White.copy(0.08f))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            posX += dragAmount.x
                            posY += dragAmount.y
                            window.offsetX = posX
                            window.offsetY = posY
                        }
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    window.app?.let { AppGlyph(it, ui, 22.dp) } ?: Icon(
                        when (window.type) {
                            "calc" -> Icons.Rounded.Calculate
                            "notes" -> Icons.Rounded.NoteAlt
                            else -> Icons.Rounded.Web
                        },
                        null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        window.title,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(0.12f))
                            .clickable { onMinimize() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AspectRatio, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF5252).copy(0.2f))
                            .clickable { onClose() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, null, tint = Color(0xFFFF5252), modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Window Body Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                when (window.type) {
                    "calc" -> {
                        CalculatorScreen(onBack = onClose)
                    }
                    "notes" -> {
                        NotesScreen(ui = ui, onBack = onClose)
                    }
                    "browser" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Web, null, tint = Color(0xFF2979FF), modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Voidy Floating Browser", color = Color(0xFF141822), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Direct internet web window", color = Color.Gray, fontSize = 12.sp)
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFF2979FF))
                                    .clickable {
                                        runCatching {
                                            ui.act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text("Open in Full Browser", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    else -> {
                        // Regular app launcher window
                        window.app?.let { app ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                AppGlyph(app, ui, 72.dp)
                                Spacer(Modifier.height(12.dp))
                                Text(app.label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E5FF))
                                        .clickable {
                                            ui.launch(app)
                                            onClose()
                                        }
                                        .padding(horizontal = 16.dp, vertical = 9.dp)
                                ) {
                                    Text("Launch Application", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

enum class ThreeFingerSwipeDirection {
    NONE,
    UP,
    DOWN
}

/**
 * Pure, unit-testable classifier for 3-finger vertical swipes.
 * Rejects 1/2-finger drags, pinches, horizontal swipes, and mixed opposing finger directions.
 */
fun classifyThreeFingerVerticalSwipe(
    startYById: Map<Long, Float>,
    currentYById: Map<Long, Float>,
    startXById: Map<Long, Float> = emptyMap(),
    currentXById: Map<Long, Float> = emptyMap(),
    thresholdPx: Float
): ThreeFingerSwipeDirection {
    if (currentYById.size != 3 || startYById.size < 3 || thresholdPx <= 0f) {
        return ThreeFingerSwipeDirection.NONE
    }
    var allUp = true
    var allDown = true
    for ((id, curY) in currentYById) {
        val startY = startYById[id] ?: return ThreeFingerSwipeDirection.NONE
        val dy = curY - startY
        val dx = kotlin.math.abs((currentXById[id] ?: 0f) - (startXById[id] ?: 0f))
        val absDy = kotlin.math.abs(dy)
        if (absDy <= dx * 0.9f) {
            return ThreeFingerSwipeDirection.NONE
        }
        if (dy > -thresholdPx) allUp = false
        if (dy < thresholdPx) allDown = false
    }
    return when {
        allUp && !allDown -> ThreeFingerSwipeDirection.UP
        allDown && !allUp -> ThreeFingerSwipeDirection.DOWN
        else -> ThreeFingerSwipeDirection.NONE
    }
}

/**
 * Conflict-free 3-finger vertical swipe detector:
 * - 3 fingers up -> Jarvis on-demand activation (when enabled)
 * - 3 fingers down -> Instant screenshot
 */
fun Modifier.threeFingerVerticalGestures(
    swipeUpEnabled: Boolean,
    swipeUpThresholdDp: Float = 56f,
    onSwipeUp: () -> Unit,
    onSwipeDown: () -> Unit
): Modifier = pointerInput(swipeUpEnabled, swipeUpThresholdDp) {
    val upThreshPx = swipeUpThresholdDp.coerceIn(40f, 90f).dp.toPx()
    val downThreshPx = 90.dp.toPx()
    awaitEachGesture {
        val startY = mutableMapOf<Long, Float>()
        val startX = mutableMapOf<Long, Float>()
        var triggered = false

        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val activeChanges = event.changes.filter { it.pressed }

            if (activeChanges.size == 3 && !triggered) {
                activeChanges.forEach { ch ->
                    if (!startY.containsKey(ch.id.value)) {
                        startY[ch.id.value] = ch.position.y
                        startX[ch.id.value] = ch.position.x
                    }
                }
                val currentY = activeChanges.associate { it.id.value to it.position.y }
                val currentX = activeChanges.associate { it.id.value to it.position.x }
                val minThresh = minOf(upThreshPx, downThreshPx)
                val dir = classifyThreeFingerVerticalSwipe(
                    startYById = startY,
                    currentYById = currentY,
                    startXById = startX,
                    currentXById = currentX,
                    thresholdPx = minThresh
                )
                val upReady = dir == ThreeFingerSwipeDirection.UP &&
                    swipeUpEnabled &&
                    activeChanges.all { (it.position.y - (startY[it.id.value] ?: it.position.y)) <= -upThreshPx }
                val downReady = dir == ThreeFingerSwipeDirection.DOWN &&
                    activeChanges.all { (it.position.y - (startY[it.id.value] ?: it.position.y)) >= downThreshPx }

                if (upReady) {
                    triggered = true
                    activeChanges.forEach { it.consume() }
                    onSwipeUp()
                } else if (downReady) {
                    triggered = true
                    activeChanges.forEach { it.consume() }
                    onSwipeDown()
                }
            } else if (activeChanges.size != 3 && startY.isNotEmpty() && activeChanges.isNotEmpty()) {
                // Finger count changed (e.g. lifted to 2-finger pinch or 4th finger); reset anchors cleanly
                startY.clear()
                startX.clear()
            } else if (activeChanges.isEmpty()) {
                startY.clear()
                startX.clear()
                triggered = false
                break
            }
        }
    }
}

/**
 * Three-finger swipe down gesture detector for instant screenshot.
 */
fun Modifier.threeFingerScreenshotGesture(
    onTrigger: () -> Unit
): Modifier = threeFingerVerticalGestures(
    swipeUpEnabled = false,
    onSwipeUp = {},
    onSwipeDown = onTrigger
)

/**
 * Shutter flash effect and floating interactive screenshot preview capsule.
 */
@Composable
fun ScreenshotVisualEffect(
    visible: Boolean,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    var flashVisible by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            flashVisible = true
            delay(120)
            flashVisible = false
        }
    }

    // Camera Shutter White Flash
    AnimatedVisibility(
        visible = flashVisible,
        enter = fadeIn(tween(40)),
        exit = fadeOut(tween(220))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(0.85f))
                .zIndex(999f)
        )
    }

    // Screenshot Thumbnail Preview Capsule at Bottom-Left
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(spring(dampingRatio = 0.8f)) { it } + fadeIn(),
        exit = slideOutVertically(spring(dampingRatio = 0.85f)) { it } + fadeOut(),
        modifier = Modifier
            .zIndex(500f)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF0141822))
                .border(1.dp, Color(0xFF00E5FF).copy(0.4f), RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp, 52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(0.18f))
                    .border(1.dp, Color.White.copy(0.3f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Screenshot, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
            }

            Column {
                Text("Screenshot captured", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Text("Saved to Gallery", color = Color.White.copy(0.6f), fontSize = 11.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(0.12f))
                        .clickable { onShare() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Share, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(0.12f))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
