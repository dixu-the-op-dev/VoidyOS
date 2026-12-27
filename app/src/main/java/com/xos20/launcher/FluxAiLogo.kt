package com.xos20.launcher

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.cos
import kotlin.math.sin

/**
 * Official Flux AI / Infinix AI Brand Identity:
 * Iconic 3D Dual-Triangle / Mobius Loop logo with glowing neon vertices,
 * smooth continuous 3D rotation, and luminous energy core.
 */
@Composable
fun FluxAiLogo(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    animated: Boolean = true,
    primaryColor: Color = Color(0xFF00E5FF),   // Electric Cyan
    secondaryColor: Color = Color(0xFF9C27B0), // Quantum Purple
    accentColor: Color = Color(0xFF2979FF)     // Deep Royal Blue
) {
    val infiniteTransition = rememberInfiniteTransition(label = "flux_ai_3d")

    val rotationZ by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "flux_rot_z"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val rotationY by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = -25f,
            targetValue = 25f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flux_rot_y"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val pulseScale by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flux_pulse"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
                this.rotationY = rotationY
                cameraDistance = 12f * density
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val radius = w * 0.42f

            // 1. Central pulsating radiant core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.45f),
                        secondaryColor.copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.1f
                ),
                radius = radius * 1.1f,
                center = center
            )

            // 2. Triangle A (Cyan-to-Blue neon primary loop)
            rotate(rotationZ, pivot = center) {
                drawRoundedTriangle(
                    center = center,
                    radius = radius,
                    tiltAngle = 0f,
                    strokeWidth = radius * 0.16f,
                    brush = Brush.linearGradient(
                        colors = listOf(primaryColor, accentColor, primaryColor),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )
            }

            // 3. Triangle B (Purple-to-Magenta intersecting mobius loop)
            rotate(-rotationZ * 0.75f + 60f, pivot = center) {
                drawRoundedTriangle(
                    center = center,
                    radius = radius * 0.88f,
                    tiltAngle = 180f,
                    strokeWidth = radius * 0.14f,
                    brush = Brush.linearGradient(
                        colors = listOf(secondaryColor, Color(0xFFFF4081), primaryColor),
                        start = Offset(w, 0f),
                        end = Offset(0f, h)
                    )
                )
            }

            // 4. Specular glowing vertex sparkles
            val sparkleX = center.x + radius * 0.65f * cos(Math.toRadians(rotationZ.toDouble())).toFloat()
            val sparkleY = center.y + radius * 0.65f * sin(Math.toRadians(rotationZ.toDouble())).toFloat()
            drawCircle(
                color = Color.White.copy(alpha = 0.95f),
                radius = radius * 0.08f,
                center = Offset(sparkleX, sparkleY)
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.5f),
                radius = radius * 0.18f,
                center = Offset(sparkleX, sparkleY)
            )
        }
    }
}

/**
 * Draws an equilateral triangle with rounded vertices
 */
private fun DrawScope.drawRoundedTriangle(
    center: Offset,
    radius: Float,
    tiltAngle: Float,
    strokeWidth: Float,
    brush: Brush
) {
    val path = Path()
    val baseAngle = Math.toRadians(tiltAngle.toDouble())

    val points = (0..2).map { i ->
        val angle = baseAngle + i * (2.0 * Math.PI / 3.0) - (Math.PI / 2.0)
        Offset(
            x = center.x + radius * cos(angle).toFloat(),
            y = center.y + radius * sin(angle).toFloat()
        )
    }

    path.moveTo(points[0].x, points[0].y)
    path.lineTo(points[1].x, points[1].y)
    path.lineTo(points[2].x, points[2].y)
    path.close()

    drawPath(
        path = path,
        brush = brush,
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

/**
 * Modal dialog displayed while Flux AI processes wallpaper depth segmentation
 */
@Composable
fun FluxAiDepthProcessingDialog(
    isProcessing: Boolean,
    wallpaperName: String = "Selected Wallpaper",
    onDismiss: () -> Unit = {}
) {
    if (!isProcessing) return

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .width(300.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xE610141E))
                .border(1.dp, Brush.linearGradient(listOf(Color(0xFF00E5FF).copy(0.6f), Color(0xFF9C27B0).copy(0.4f))), RoundedCornerShape(26.dp))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                FluxAiLogo(size = 72.dp, animated = true)

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "Jarvis Depth Engine",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Segmenting foreground subject for $wallpaperName...",
                    color = Color.White.copy(0.70f),
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(18.dp))

                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Color(0xFF00E5FF),
                    strokeWidth = 2.5.dp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Dual-Triangle Neural Mesh Active",
                    color = Color(0xFF00E5FF).copy(0.85f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
