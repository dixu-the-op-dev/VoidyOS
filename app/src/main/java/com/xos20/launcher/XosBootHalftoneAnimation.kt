package com.xos20.launcher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.sin

/**
 * VoidUI Splash Sequence blending Apple iOS Liquid Glass depth with Google Pixel Material 3 Expressive motion.
 * Features the transparent crystal V chibi mascot emblem over a subtle royal-violet expressive aura.
 */
@Composable
fun XosHalftoneBootSequence(
    onFinished: () -> Unit
) {
    val alphaAnim = remember { Animatable(1f) }
    val scaleAnim = remember { Animatable(0.88f) }
    val progressAnim = remember { Animatable(0.18f) }
    var bootPhase by remember { mutableStateOf("PREPARING VOIDUI WORKSPACE...") }

    val infiniteTransition = rememberInfiniteTransition(label = "voidui_splash")
    val waveOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voidui_wave"
    )

    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voidui_ring_rotation"
    )

    LaunchedEffect(Unit) {
        scaleAnim.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 360f))
        progressAnim.animateTo(0.45f, tween(380, easing = FastOutSlowInEasing))
        delay(300)
        bootPhase = "WARMING LIQUID GLASS OPTICS..."
        progressAnim.animateTo(0.75f, tween(380, easing = FastOutSlowInEasing))
        delay(320)
        bootPhase = "ADAPTIVE 120Hz MOTION CALIBRATED"
        progressAnim.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        delay(260)
        bootPhase = "VOIDUI ENGINE READY"
        delay(280)
        alphaAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = alphaAnim.value
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1A0A3B),
                        Color(0xFF0A0518),
                        Color(0xFF04030A)
                    )
                )
            )
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                onFinished()
            }
            .testTag("voidui_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Expressive M3 Halftone Aura Canvas in royal violet & lavender tones
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 22
            val rows = 38
            val cellW = size.width / cols
            val cellH = size.height / rows
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxDist = hypot(cx, cy)

            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val px = c * cellW + cellW / 2f
                    val py = r * cellH + cellH / 2f
                    val dist = hypot(px - cx, py - cy)
                    val normDist = dist / maxDist

                    val wave = (sin(normDist * 13f - waveOffset) + 1f) / 2f
                    val radius = (1.1f + 3.2f * wave) * (1f - normDist * 0.48f)

                    val dotColor = when {
                        wave > 0.78f -> Color(0xFFA855F7).copy(alpha = 0.56f * wave)
                        wave > 0.48f -> Color(0xFF7C3AED).copy(alpha = 0.36f * wave)
                        else -> Color(0xFF38BDF8).copy(alpha = 0.14f * wave)
                    }

                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = Offset(px, py)
                    )
                }
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF8B5CF6).copy(alpha = 0.34f),
                        Color(0xFF5B21B6).copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = size.width * 0.52f
                ),
                radius = size.width * 0.52f,
                center = Offset(cx, cy)
            )
        }

        // Center VoidUI Liquid Glass Halo + Transparent Chibi V Character Logo
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Neutral titanium-sapphire ambient halo behind the sculpted VoidUI mark
                Canvas(
                    modifier = Modifier
                        .size(210.dp)
                        .graphicsLayer { rotationZ = ringRotation }
                ) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.18f),
                                Color(0xFF64748B).copy(alpha = 0.12f),
                                Color.Transparent
                            )
                        )
                    )
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                Color(0xFFE2E8F0).copy(alpha = 0.45f),
                                Color(0xFF64748B).copy(alpha = 0.18f),
                                Color(0xFF38BDF8).copy(alpha = 0.36f),
                                Color.Transparent,
                                Color(0xFFE2E8F0).copy(alpha = 0.45f)
                            )
                        ),
                        radius = size.minDimension * 0.47f,
                        style = Stroke(width = 1.25.dp.toPx())
                    )
                }

                Image(
                    painter = painterResource(id = R.drawable.img_voidui_mark),
                    contentDescription = "VoidUI Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(188.dp)
                        .testTag("voidui_splash_logo")
                )
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = "VoidUI",
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = (-0.8).sp
            )

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "iOS • HyperOS • ColorOS • XOS",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                )
            }

            Spacer(Modifier.height(26.dp))

            // Material 3 Expressive Pill Progress Bar
            Box(
                modifier = Modifier
                    .width(204.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressAnim.value.coerceIn(0.08f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFA855F7),
                                    Color(0xFF7C3AED),
                                    Color(0xFF38BDF8)
                                )
                            )
                        )
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = bootPhase,
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 11.sp,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp
            )
        }
    }
}
