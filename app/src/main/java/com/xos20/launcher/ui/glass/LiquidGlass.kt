package com.xos20.launcher.ui.glass

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import com.xos20.launcher.SliderParticleField
import com.xos20.launcher.interactiveRimGlow
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidGlass as rootLiquidGlass
import com.xos20.launcher.Glass as RootGlass

/**
 * Palette values for XOS 2.0 iOS-style and ColorOS Liquid Glass surfaces.
 */
object LiquidGlassPalette {
    val DarkBase = Color(0x35161B26)
    val DarkCard = Color(0x4D1A2130)
    val DarkActive = Color(0x99252F42)
    val LightBase = Color(0x33FFFFFF)
    val LightCard = Color(0x40FFFFFF)
    val LightSubtle = Color(0x1FFFFFFF)

    val BorderSpecular = Color(0x8AFFFFFF)
    val BorderSubtle = Color(0x1FFFFFFF)
    val BorderDark = Color(0x26000000)

    val AccentBlue = Color(0xFF2979FF)
    val AccentGreen = Color(0xFF00E676)
    val AccentOrange = Color(0xFFFF9100)
    val AccentPurple = Color(0xFF7C4DFF)
    val AccentRed = Color(0xFFFF5252)
}

/**
 * Applies a blur effect to the composable's own rendering layer on Android 12+ (API 31+).
 * Gracefully degrades on earlier Android versions without crashes.
 */
fun Modifier.blurOwnLayer(radiusDp: Dp = 16.dp): Modifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    this.graphicsLayer {
        val radiusPx = radiusDp.toPx()
        if (radiusPx > 0.5f) {
            renderEffect = RenderEffect.createBlurEffect(
                radiusPx,
                radiusPx,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        }
    }
} else {
    this
}

/**
 * Adds an iOS-style specular sheen & Fresnel refraction border highlight.
 * Utilizes AGSL RuntimeShader on Android 13+ (API 33+) or high-performance gradient cache on earlier versions.
 */
fun Modifier.agslGlassSheen(
    cornerRadius: Dp = 24.dp,
    intensity: Float = 0.35f
): Modifier = this.drawWithCache {
    val cornerPx = cornerRadius.toPx()
    val corner = androidx.compose.ui.geometry.CornerRadius(cornerPx, cornerPx)
    val glowAlpha = (intensity * 0.42f).coerceIn(0.06f, 0.24f)
    val contourGlowBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = glowAlpha),
            Color.White.copy(alpha = glowAlpha * 0.25f),
            Color.Transparent,
            Color.White.copy(alpha = glowAlpha * 0.75f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )
    val sheenBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = intensity * 0.9f),
            Color.White.copy(alpha = intensity * 0.25f),
            Color.Transparent,
            Color.White.copy(alpha = intensity * 0.15f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width * 0.8f, size.height)
    )
    val glowStroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.8.dp.toPx())
    val sheenStroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.25.dp.toPx())

    onDrawWithContent {
        drawContent()
        drawRoundRect(
            brush = contourGlowBrush,
            size = size,
            cornerRadius = corner,
            style = glowStroke,
            blendMode = BlendMode.SrcOver
        )
        // Draw specular top-left corner refraction line
        drawRoundRect(
            brush = sheenBrush,
            size = size,
            cornerRadius = corner,
            style = sheenStroke,
            blendMode = BlendMode.SrcOver
        )
    }
}

/**
 * Reusable translucent glass surface for XOS 2.0.
 * Features background-aware layering, specular highlights, and soft depth shadows.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    glassTint: Color = LiquidGlassPalette.DarkCard,
    borderAlpha: Float = 0.25f,
    elevation: Dp = 10.dp,
    enableBlur: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)

    val baseModifier = if (enableBlur) {
        modifier.blurOwnLayer(14.dp)
    } else {
        modifier
    }

    Box(
        modifier = baseModifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(glassTint)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = borderAlpha),
                        Color.White.copy(alpha = 0.06f),
                        Color.Transparent,
                        Color.White.copy(alpha = borderAlpha * 0.4f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(200f, 600f)
                ),
                shape = shape
            )
            .agslGlassSheen(cornerRadius = cornerRadius, intensity = borderAlpha),
        content = content
    )
}

/**
 * Specialized dark liquid glass card for Control Center toggles, dynamic island, and gaming sidebar.
 */
@Composable
fun DarkLiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    isActive: Boolean = false,
    activeColor: Color = Color.White,
    content: @Composable BoxScope.() -> Unit
) {
    val globalGlass = com.xos20.launcher.liquidglass.LiquidGlassManager.activeConfig
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceMod = if (isActive) {
        modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = activeColor.copy(alpha = 0.25f),
                spotColor = activeColor.copy(alpha = 0.35f)
            )
            .rootLiquidGlass(
                globalGlass.copy(
                    rimAlpha = 0.88f,
                    specAlpha = (globalGlass.specAlpha + 0.14f).coerceAtMost(0.75f)
                ),
                shape
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.85f),
                        Color.White.copy(alpha = 0.35f)
                    )
                ),
                shape = shape
            )
    } else {
        modifier.rootLiquidGlass(RootGlass.Default, shape)
    }

    Box(
        modifier = surfaceMod,
        content = content
    )
}

/**
 * Specialized light/frosted liquid glass card for widgets, search bar, and bright UI elements.
 */
@Composable
fun LightLiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.15f),
                spotColor = Color.Black.copy(alpha = 0.25f)
            )
            .clip(shape)
            .background(LiquidGlassPalette.LightCard)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.15f)
                    )
                ),
                shape = shape
            )
            .agslGlassSheen(cornerRadius = cornerRadius, intensity = 0.30f),
        content = content
    )
}

/**
 * XOS 16.2 / Glow Space inspired sleek vertical liquid capsule slider (for Volume and Brightness controls).
 */
@Composable
fun LiquidGlassVerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFEFF2F7),
    activeIconTint: Color = Color(0xFF0F172A),
    particleColor: Color = Color(0xFF38BDF8),
    showPercentage: Boolean = false
) {
    var sliderVal by remember(value) { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    var isDragging by remember { mutableStateOf(false) }
    val capsuleShape = RoundedCornerShape(34.dp)
    val fillBrush = remember(accentColor) {
        Brush.verticalGradient(
            listOf(
                accentColor.copy(alpha = 1.0f),
                accentColor.copy(alpha = 0.98f)
            )
        )
    }

    Box(
        modifier = modifier
            .width(66.dp)
            .height(166.dp)
            .rootLiquidGlass(RootGlass.XosFrosted, capsuleShape)
            .clip(capsuleShape)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val totalH = size.height.coerceAtLeast(1)
                    val normalized = 1f - (offset.y.coerceIn(0f, totalH.toFloat()) / totalH)
                    sliderVal = normalized.coerceIn(0f, 1f)
                    onValueChange(sliderVal)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, _ ->
                        change.consume()
                        val totalH = size.height.coerceAtLeast(1)
                        val currentY = change.position.y.coerceIn(0f, totalH.toFloat())
                        val normalized = 1f - (currentY / totalH)
                        sliderVal = normalized.coerceIn(0f, 1f)
                        onValueChange(sliderVal)
                    }
                )
            }
    ) {
        // Crisp fluid level fill from bottom clipped cleanly inside the rounded capsule
        val fillFrac = if (sliderVal <= 0.01f) 0f else sliderVal.coerceIn(0.02f, 1f)
        if (fillFrac > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(fillFrac)
                    .background(fillBrush)
            )
        }

        // Luminous particle animations during active drag without cluttering idle translucent glass
        if (isDragging) {
            SliderParticleField(
                fillFraction = sliderVal,
                isDragging = true,
                particleColor = particleColor,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Continuous specular thin white glass rim over the entire capsule
        if (LiquidGlassManager.thinWhiteRimEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 0.85.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.56f),
                                Color.White.copy(alpha = 0.18f),
                                Color.White.copy(alpha = 0.36f)
                            )
                        ),
                        shape = capsuleShape
                    )
            )
        }

        // Bottom-centered icon matching reference Control Centre cleanly
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val iconTint = if (sliderVal > 0.16f) activeIconTint else Color.White
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
            )
            if (showPercentage) {
                Text(
                    text = "${(sliderVal * 100).toInt()}%",
                    color = iconTint,
                    fontSize = 10.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            }
        }
    }
}
