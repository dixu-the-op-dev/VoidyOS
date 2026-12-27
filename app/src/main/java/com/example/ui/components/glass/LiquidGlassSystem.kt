package com.example.ui.components.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GlassBorderSpecular
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassDarkCard
import com.example.ui.theme.GlassWhiteHigh
import com.example.ui.theme.GlassWhiteLow
import com.example.ui.theme.GlassWhiteMedium

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    glassTint: Color = GlassWhiteLow,
    borderAlpha: Float = 0.25f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(glassTint)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = borderAlpha),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = RoundedCornerShape(cornerRadius)
            ),
        content = content
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    isActive: Boolean = false,
    activeColor: Color = Color(0xFF2979FF),
    content: @Composable BoxScope.() -> Unit
) {
    val bgTint = if (isActive) activeColor.copy(alpha = 0.85f) else Color(0x351F2430)
    val borderBrush = if (isActive) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.6f), activeColor.copy(alpha = 0.3f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.05f)))
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = Color.Black.copy(alpha = 0.2f),
                spotColor = Color.Black.copy(alpha = 0.3f)
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgTint)
            .border(width = 1.dp, brush = borderBrush, shape = RoundedCornerShape(cornerRadius)),
        content = content
    )
}

@Composable
fun LiquidGlassTile(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    isActive: Boolean = false,
    activeColor: Color = Color.White,
    activeIconColor: Color = Color(0xFF1E212B),
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit = {}
) {
    val bgTint = if (isActive) activeColor else Color(0x331F2430)
    val iconTint = if (isActive) activeIconColor else Color.White

    Box(
        modifier = modifier
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(bgTint)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isActive) 0.6f else 0.25f),
                        Color.White.copy(alpha = 0.04f)
                    )
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.padding(14.dp)
        )
    }
}

/**
 * Vertical Liquid Glass Slider for Volume and Brightness as seen in XOS & iOS Control Center
 */
@Composable
fun LiquidGlassVerticalSlider(
    modifier: Modifier = Modifier,
    value: Float, // 0f .. 1f
    onValueChange: (Float) -> Unit,
    icon: ImageVector,
    contentDescription: String,
    accentColor: Color = Color.White
) {
    var currentValue by remember(value) { mutableFloatStateOf(value.coerceIn(0f, 1f)) }

    Box(
        modifier = modifier
            .width(76.dp)
            .height(180.dp)
            .shadow(8.dp, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0x40181C26))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.05f))
                ),
                shape = RoundedCornerShape(26.dp)
            )
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    val totalHeight = size.height.toFloat()
                    val touchY = change.position.y.coerceIn(0f, totalHeight)
                    val newValue = 1f - (touchY / totalHeight)
                    currentValue = newValue.coerceIn(0f, 1f)
                    onValueChange(currentValue)
                }
            }
    ) {
        // Rising filled pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(currentValue)
                .align(Alignment.BottomCenter)
                .background(accentColor)
        )

        // Bottom Icon
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (currentValue > 0.15f) Color(0xFF1A1C24) else Color.White,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
        )
    }
}
