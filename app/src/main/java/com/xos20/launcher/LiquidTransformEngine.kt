package com.xos20.launcher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.max

/**
 * Classification of surfaces participating in XOS 2.0 interruptible Liquid Transform motion.
 */
enum class LiquidTransformKind {
    APP_LAUNCH,
    FOLDER,
    DOCK,
    SEARCH,
    CONTROL_CENTER,
    NOTIFICATIONS,
    DYNAMIC_ISLAND,
    WIDGET,
    RECENTS,
    PANEL,
    DEX_WINDOW
}

data class LiquidBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val cornerDp: Float = 24f
) {
    val centerX: Float get() = left + width * 0.5f
    val centerY: Float get() = top + height * 0.5f

    companion object {
        fun fromRect(rect: Rect, cornerDp: Float = 24f): LiquidBounds = LiquidBounds(
            left = rect.left,
            top = rect.top,
            width = rect.width.coerceAtLeast(1f),
            height = rect.height.coerceAtLeast(1f),
            cornerDp = cornerDp
        )
    }
}

/**
 * Unified GPU-friendly interruptible spring morph engine for XOS 2.0.
 * Zero main-thread polling, respects Reduced Motion and user animation speed scale,
 * and operates strictly via RenderNode/graphicsLayer transforms.
 */
object LiquidTransformEngine {
    var reducedMotion by mutableStateOf(false)
    var speedScale by mutableFloatStateOf(1.0f)

    private val anchorBounds = mutableStateMapOf<String, LiquidBounds>()

    fun recordAnchor(key: String, bounds: LiquidBounds) {
        if (key.isNotBlank() && bounds.width > 1f && bounds.height > 1f) {
            anchorBounds[key] = bounds
        }
    }

    fun recordAnchor(key: String, coords: LayoutCoordinates?, cornerDp: Float = 24f) {
        if (coords == null || !coords.isAttached || key.isBlank()) return
        anchorBounds[key] = LiquidBounds.fromRect(coords.boundsInRoot(), cornerDp)
    }

    fun getAnchor(key: String): LiquidBounds? = anchorBounds[key]

    fun clearAnchors() {
        anchorBounds.clear()
    }

    fun springFor(kind: LiquidTransformKind): AnimationSpec<Float> {
        if (reducedMotion) {
            return spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
        }
        val k = speedScale.coerceIn(0.55f, 1.85f)
        return when (kind) {
            LiquidTransformKind.APP_LAUNCH -> spring(dampingRatio = 0.78f, stiffness = 430f * k)
            LiquidTransformKind.FOLDER -> spring(dampingRatio = 0.72f, stiffness = 400f * k)
            LiquidTransformKind.DOCK -> spring(dampingRatio = 0.66f, stiffness = 390f * k)
            LiquidTransformKind.SEARCH -> spring(dampingRatio = 0.76f, stiffness = 440f * k)
            LiquidTransformKind.CONTROL_CENTER -> spring(dampingRatio = 0.80f, stiffness = 410f * k)
            LiquidTransformKind.NOTIFICATIONS -> spring(dampingRatio = 0.82f, stiffness = 400f * k)
            LiquidTransformKind.DYNAMIC_ISLAND -> spring(dampingRatio = 0.65f, stiffness = 420f * k)
            LiquidTransformKind.WIDGET -> spring(dampingRatio = 0.74f, stiffness = 380f * k)
            LiquidTransformKind.RECENTS -> spring(dampingRatio = 0.76f, stiffness = 390f * k)
            LiquidTransformKind.PANEL -> spring(dampingRatio = 0.80f, stiffness = 380f * k)
            LiquidTransformKind.DEX_WINDOW -> spring(dampingRatio = 0.75f, stiffness = 420f * k)
        }
    }

    /**
     * Pure deterministic interpolation for morph progress p in [0f, 1f], suitable for both GPU draw and JVM unit tests.
     */
    fun computeMorphFrame(
        progress: Float,
        source: LiquidBounds?,
        viewportW: Float,
        viewportH: Float,
        kind: LiquidTransformKind,
        isReducedMotion: Boolean = reducedMotion
    ): MorphFrame {
        val p = progress.coerceIn(0f, 1f)
        if (isReducedMotion) {
            return MorphFrame(
                scaleX = 1f,
                scaleY = 1f,
                translationX = 0f,
                translationY = 0f,
                alpha = p,
                pivotX = 0.5f,
                pivotY = 0.5f
            )
        }
        val vw = max(viewportW, 1f)
        val vh = max(viewportH, 1f)
        if (source != null) {
            val startScaleX = (source.width / vw).coerceIn(0.14f, 0.96f)
            val startScaleY = (source.height / vh).coerceIn(0.10f, 0.96f)
            val sx = startScaleX + (1f - startScaleX) * p
            val sy = startScaleY + (1f - startScaleY) * p
            val tx = (source.centerX - vw * 0.5f) * (1f - p)
            val ty = (source.centerY - vh * 0.5f) * (1f - p)
            return MorphFrame(
                scaleX = sx,
                scaleY = sy,
                translationX = tx,
                translationY = ty,
                alpha = (p * 1.35f).coerceIn(0f, 1f),
                pivotX = 0.5f,
                pivotY = 0.5f
            )
        }
        val minScale = when (kind) {
            LiquidTransformKind.FOLDER -> 0.84f
            LiquidTransformKind.APP_LAUNCH -> 0.88f
            LiquidTransformKind.DYNAMIC_ISLAND -> 0.82f
            LiquidTransformKind.SEARCH -> 0.92f
            LiquidTransformKind.WIDGET -> 0.90f
            LiquidTransformKind.DEX_WINDOW -> 0.90f
            else -> 0.94f
        }
        val s = minScale + (1f - minScale) * p
        val slideY = when (kind) {
            LiquidTransformKind.NOTIFICATIONS, LiquidTransformKind.CONTROL_CENTER -> -(1f - p) * vh * 0.08f
            LiquidTransformKind.SEARCH, LiquidTransformKind.RECENTS -> (1f - p) * vh * 0.06f
            else -> 0f
        }
        return MorphFrame(
            scaleX = s,
            scaleY = s,
            translationX = 0f,
            translationY = slideY,
            alpha = (p * 1.25f).coerceIn(0f, 1f),
            pivotX = 0.5f,
            pivotY = 0.5f
        )
    }
}

data class MorphFrame(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
    val alpha: Float,
    val pivotX: Float,
    val pivotY: Float
)

/**
 * Records this composable's root bounds so opening overlays or folders can liquid-morph directly from its origin.
 */
fun Modifier.liquidAnchorTracker(key: String, cornerDp: Float = 24f): Modifier = this.onGloballyPositioned { coords ->
    LiquidTransformEngine.recordAnchor(key, coords, cornerDp)
}

/**
 * Applies GPU-only interruptible spring liquid transform on mount / key change.
 */
fun Modifier.liquidMorphContainer(
    visible: Boolean,
    kind: LiquidTransformKind,
    anchorKey: String? = null
): Modifier = composed {
    val progress: Animatable<Float, AnimationVector1D> = remember(kind) {
        Animatable(if (visible) 0.12f else 0f)
    }
    LaunchedEffect(visible, kind, LiquidTransformEngine.reducedMotion, LiquidTransformEngine.speedScale) {
        progress.animateTo(
            targetValue = if (visible) 1f else 0f,
            animationSpec = LiquidTransformEngine.springFor(kind)
        )
    }
    val sourceBounds = anchorKey?.let { LiquidTransformEngine.getAnchor(it) }
    this.graphicsLayer {
        val frame = LiquidTransformEngine.computeMorphFrame(
            progress = progress.value,
            source = sourceBounds,
            viewportW = size.width,
            viewportH = size.height,
            kind = kind
        )
        transformOrigin = TransformOrigin(frame.pivotX, frame.pivotY)
        scaleX = frame.scaleX
        scaleY = frame.scaleY
        translationX = frame.translationX
        translationY = frame.translationY
        alpha = frame.alpha
    }
}
