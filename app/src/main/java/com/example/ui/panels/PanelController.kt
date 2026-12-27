package com.example.ui.panels

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs

enum class PanelSide { Notifications, ControlCenter }

class PanelController {
    val progress = Animatable(0f)
    var side by mutableStateOf(PanelSide.Notifications)
        private set
    val isVisible get() = progress.value > 0.001f

    fun begin(s: PanelSide) { side = s }
    suspend fun drag(p: Float) = progress.snapTo(p)
    suspend fun settle(open: Boolean) = progress.animateTo(
        if (open) 1f else 0f,
        spring(dampingRatio = 0.82f, stiffness = 380f)
    )
}

/**
 * Top-corner gesture modifier:
 * Claims only vertical drags starting in the top 15% zone.
 * Left half opens Notifications, right half opens Control Center.
 * Does not intercept taps or horizontal drags in that zone.
 */
fun Modifier.topCornerPanels(
    enabled: Boolean,
    zoneFraction: Float = 0.15f,
    onBegin: (PanelSide) -> Unit,
    onDrag: (Float) -> Unit,
    onEnd: (commit: Boolean) -> Unit
): Modifier = this.pointerInput(enabled) {
    if (!enabled) return@pointerInput
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.position.y > size.height * zoneFraction) return@awaitEachGesture
        val side = if (down.position.x < size.width / 2f) PanelSide.Notifications else PanelSide.ControlCenter
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var dragging = false
        var progress = 0f
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            tracker.addPosition(change.uptimeMillis, change.position)
            val dy = change.position.y - down.position.y
            val dx = change.position.x - down.position.x
            if (!change.pressed) break
            if (!dragging) {
                if (abs(dx) > slop && abs(dx) > abs(dy)) return@awaitEachGesture
                if (dy > slop && dy > abs(dx)) {
                    dragging = true
                    onBegin(side)
                }
            }
            if (dragging) {
                change.consume()
                progress = (dy / (size.height * 0.55f)).coerceIn(0f, 1f)
                onDrag(progress)
            }
        }
        if (dragging) {
            val vy = tracker.calculateVelocity().y
            onEnd(progress > 0.35f || vy > 1500f)
        }
    }
}

/**
 * Panel host: renders ONLY the active panel with progress-driven translation, scale, and alpha scrim
 */
@Composable
fun PanelHost(panel: PanelController, content: @Composable (PanelSide) -> Unit) {
    val p = panel.progress.value
    if (p <= 0.001f) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = constraints.maxHeight.toFloat()
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    translationY = -(1f - p) * h * 0.25f
                    alpha = p
                    scaleX = 0.94f + 0.06f * p
                    scaleY = 0.94f + 0.06f * p
                }
                .background(Color.Black.copy(alpha = 0.35f * p))
        ) {
            content(panel.side)
        }
    }
}
