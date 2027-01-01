package com.xos20.launcher

import android.os.Build
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

@Immutable
data class XosSafeAreaInsets(
    val topDp: Float,
    val bottomDp: Float,
    val startDp: Float,
    val endDp: Float,
    val cutoutTopDp: Float,
    val cutoutStartDp: Float,
    val cutoutEndDp: Float,
    val hasCenterCutout: Boolean,
    val hasLeftCutout: Boolean,
    val hasRightCutout: Boolean,
    val cutoutWidthDp: Float,
    val cutoutBottomEdgeDp: Float
) {
    /** Extra clearance for top status bar / Dynamic Island capsule. */
    val dynamicBarTopDp: Float
        get() = max(cutoutTopDp, 10f).coerceAtLeast(if (hasCenterCutout) 10f else 12f)

    /** Safe top offset for floating widgets/clock so display cutouts never clip content. */
    val clockSafeTopDp: Float
        get() = max(topDp + 34f, cutoutBottomEdgeDp + 22f)
}

/**
 * Pure safe-area & cutout geometry calculator (also directly testable in JVM / Robolectric).
 */
fun computeXosSafeArea(
    statusTopDp: Float,
    navBottomDp: Float,
    safeLeftDp: Float,
    safeRightDp: Float,
    cutoutTopDp: Float,
    cutoutLeftDp: Float,
    cutoutRightDp: Float,
    screenWidthDp: Float,
    cutoutRectsLeftPx: List<Triple<Float, Float, Float>> = emptyList(), // (leftDp, rightDp, bottomDp)
    cutoutBottomMaxDp: Float = cutoutTopDp
): XosSafeAreaInsets {
    val w = screenWidthDp.coerceAtLeast(320f)
    var hasCenter = false
    var hasLeft = cutoutLeftDp > 0f
    var hasRight = cutoutRightDp > 0f
    var centerW = 0f
    var maxCutoutBot = max(cutoutTopDp, cutoutBottomMaxDp)

    cutoutRectsLeftPx.forEach { (lDp, rDp, bDp) ->
        maxCutoutBot = max(maxCutoutBot, bDp)
        val cx = (lDp + rDp) * 0.5f
        when {
            cx < w * 0.30f -> hasLeft = true
            cx > w * 0.70f -> hasRight = true
            else -> {
                hasCenter = true
                centerW = max(centerW, (rDp - lDp).coerceAtLeast(0f))
            }
        }
    }

    val effTop = max(statusTopDp, cutoutTopDp)
    val effStart = max(safeLeftDp, cutoutLeftDp)
    val effEnd = max(safeRightDp, cutoutRightDp)
    return XosSafeAreaInsets(
        topDp = effTop,
        bottomDp = navBottomDp,
        startDp = effStart,
        endDp = effEnd,
        cutoutTopDp = cutoutTopDp,
        cutoutStartDp = cutoutLeftDp,
        cutoutEndDp = cutoutRightDp,
        hasCenterCutout = hasCenter,
        hasLeftCutout = hasLeft,
        hasRightCutout = hasRight,
        cutoutWidthDp = centerW,
        cutoutBottomEdgeDp = maxCutoutBot
    )
}

/**
 * Computes the Dynamic Bar top Y offset (dp):
 * - In IDLE / RETURNING_TO_IDLE / DISMISSED: hugs the top display cutout region flush without clipping status icons.
 * - In active or expanded states: clears below [XosSafeAreaInsets.cutoutBottomEdgeDp] + 8dp so cards never clip the camera cutout.
 */
fun computeDynamicBarTopOffsetDp(
    safeArea: XosSafeAreaInsets,
    placement: BarPlacement,
    lifecycleState: DynamicBarLifecycleState
): Float {
    // Center compact/idle pill directly ON/OVER the physical camera cutout (zero extra status bar padding)
    val cutoutOverlayTop = if (safeArea.cutoutBottomEdgeDp > 0f) {
        val cutoutMidDp = (safeArea.cutoutTopDp + safeArea.cutoutBottomEdgeDp) * 0.5f
        val compactHalfDp = 15f * placement.compactScale.coerceIn(0.8f, 1.35f)
        (cutoutMidDp - compactHalfDp).coerceAtLeast(2f)
    } else {
        placement.yDp.coerceIn(2f, 12f)
    }
    if (placement.followCutout && lifecycleState != DynamicBarLifecycleState.EXPANDED) {
        return cutoutOverlayTop
    }
    if (lifecycleState == DynamicBarLifecycleState.EXPANDED) {
        return if (safeArea.cutoutBottomEdgeDp > 0f) {
            (safeArea.cutoutTopDp.coerceAtLeast(4f))
        } else {
            maxOf(placement.yDp, 8f)
        }
    }
    return cutoutOverlayTop
}

/**
 * Computes the horizontal offset (dp) relative to screen center for Dynamic Bar alignment (Left/Center/Right)
 * while respecting cutout centering when [BarPlacement.followCutout] is enabled and clamping safely within margins.
 */
fun computeDynamicBarHorizontalOffsetDp(
    screenWidthDp: Float,
    placement: BarPlacement,
    style: DynamicBarStyleConfig,
    cutoutCenterOffsetDp: Float,
    activeWidthDp: Float
): Float {
    val w = screenWidthDp.coerceAtLeast(320f)
    val margin = 12f
    val maxOffset = ((w - activeWidthDp) * 0.5f - margin).coerceAtLeast(0f)
    val raw = when (style.alignment) {
        BarHorizontalAlign.LEFT -> -maxOffset
        BarHorizontalAlign.RIGHT -> maxOffset
        BarHorizontalAlign.CENTER -> if (placement.followCutout) cutoutCenterOffsetDp else placement.xOffsetDp
    }
    return raw.coerceIn(-maxOffset, maxOffset)
}

@Composable
fun rememberXosSafeArea(): XosSafeAreaInsets {
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val config = LocalConfiguration.current
    val view = LocalView.current

    val safePad = WindowInsets.safeDrawing.asPaddingValues()
    val cutoutPad = WindowInsets.displayCutout.asPaddingValues()

    val safeTopDp = safePad.calculateTopPadding().value
    val safeBottomDp = safePad.calculateBottomPadding().value
    val safeLeftDp = safePad.calculateLeftPadding(layoutDir).value
    val safeRightDp = safePad.calculateRightPadding(layoutDir).value

    val cutoutTopDp = cutoutPad.calculateTopPadding().value
    val cutoutLeftDp = cutoutPad.calculateLeftPadding(layoutDir).value
    val cutoutRightDp = cutoutPad.calculateRightPadding(layoutDir).value

    val (cutoutTriples, maxBotDp) = remember(view, config.screenWidthDp, config.orientation, density.density) {
        val list = mutableListOf<Triple<Float, Float, Float>>()
        var botDp = cutoutTopDp
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dc = view.rootWindowInsets?.displayCutout
            dc?.boundingRects?.forEach { r ->
                val l = r.left / density.density
                val ri = r.right / density.density
                val b = r.bottom / density.density
                list.add(Triple(l, ri, b))
                if (b > botDp) botDp = b
            }
        }
        list to botDp
    }

    return remember(
        safeTopDp, safeBottomDp, safeLeftDp, safeRightDp,
        cutoutTopDp, cutoutLeftDp, cutoutRightDp,
        config.screenWidthDp, cutoutTriples, maxBotDp
    ) {
        computeXosSafeArea(
            statusTopDp = safeTopDp,
            navBottomDp = safeBottomDp,
            safeLeftDp = safeLeftDp,
            safeRightDp = safeRightDp,
            cutoutTopDp = cutoutTopDp,
            cutoutLeftDp = cutoutLeftDp,
            cutoutRightDp = cutoutRightDp,
            screenWidthDp = config.screenWidthDp.toFloat(),
            cutoutRectsLeftPx = cutoutTriples,
            cutoutBottomMaxDp = maxBotDp
        )
    }
}

fun Modifier.xosSafeHorizontalAndBottomPadding(extraHorizontal: Dp = 0.dp, extraBottom: Dp = 0.dp): Modifier = composed {
    val sa = rememberXosSafeArea()
    this.padding(
        start = sa.startDp.dp + extraHorizontal,
        end = sa.endDp.dp + extraHorizontal,
        bottom = sa.bottomDp.dp + extraBottom
    )
}
