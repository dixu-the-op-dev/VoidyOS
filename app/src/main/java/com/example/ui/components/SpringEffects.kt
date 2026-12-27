package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

/**
 * Standard iOS-style spring animation specification for smooth fluid feel.
 */
fun <T> iosSpringSpec(
    dampingRatio: Float = 0.72f,
    stiffness: Float = Spring.StiffnessLow
): AnimationSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

fun <T> iosBouncySpringSpec(
    dampingRatio: Float = Spring.DampingRatioMediumBouncy,
    stiffness: Float = Spring.StiffnessMediumLow
): AnimationSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

/**
 * Adds an iOS-style spring bounce effect on tap/press.
 * When touched, scales down smoothly; upon release, springs back with realistic bouncy physics.
 */
fun Modifier.bounceClick(
    targetScale: Float = 0.92f,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val scaleAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    Modifier
        .graphicsLayer {
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
        }
        .pointerInput(onClick) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                scope.launch {
                    scaleAnim.animateTo(
                        targetValue = targetScale,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
                val up = waitForUpOrCancellation()
                scope.launch {
                    scaleAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                if (up != null && !up.isConsumed) {
                    onClick?.invoke()
                }
            }
        }
}
