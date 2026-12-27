package com.xos20.launcher.liquidglass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 3D Water-Droplet Spring Sliding Capsule Control.
 *
 * Uses underdamped spring physics (damping 0.65, stiffness 360) with velocity-proportional
 * liquid stretch & squash, a convex radial specular dome highlight, and a crisp thin white
 * rim outline — matching iOS 26 Liquid Glass tactile selectors.
 */
@Composable
fun LiquidDropletSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isLightSurface: Boolean = false,
    accentColor: Color = Color(0xFF00E5FF),
    height: Dp = 40.dp,
    scrollable: Boolean = false,
    testTagPrefix: String? = null
) {
    if (options.isEmpty()) return
    val clampedSel = selectedIndex.coerceIn(0, options.lastIndex)
    val density = LocalDensity.current

    val itemLefts = remember(options.size) { mutableStateListOf<Float>().apply { repeat(options.size) { add(0f) } } }
    val itemWidths = remember(options.size) { mutableStateListOf<Float>().apply { repeat(options.size) { add(0f) } } }

    val animX = remember { Animatable(0f) }
    val animW = remember { Animatable(0f) }
    val scrollState = rememberScrollState()

    val targetX = itemLefts.getOrElse(clampedSel) { 0f }
    val targetW = itemWidths.getOrElse(clampedSel) { 0f }

    LaunchedEffect(clampedSel, targetX, targetW) {
        if (targetW > 1f) {
            if (animW.value <= 1f) {
                animX.snapTo(targetX)
                animW.snapTo(targetW)
            } else {
                val springSpec = spring<Float>(
                    dampingRatio = 0.65f,
                    stiffness = 360f
                )
                launch { animX.animateTo(targetX, springSpec) }
                launch { animW.animateTo(targetW, springSpec) }
            }
            if (scrollable && animW.value > 1f) {
                val centerTarget = (targetX - 180f).roundToInt().coerceAtLeast(0)
                runCatching { scrollState.animateScrollTo(centerTarget) }
            }
        }
    }

    val containerBg = if (isLightSurface) {
        Color(0xFF0F172A).copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.09f)
    }
    val containerBorder = if (isLightSurface) {
        Color(0xFF0F172A).copy(alpha = 0.14f)
    } else {
        Color.White.copy(alpha = 0.16f)
    }

    val dropletVelX = abs(animX.velocity)
    val travelDelta = abs(targetX - animX.value)
    // Water droplet elongates horizontally in flight & settles cleanly into convex lens
    val stretchFactor = ((travelDelta / 120f) * 0.14f + (dropletVelX / 2600f) * 0.10f).coerceIn(0f, 0.24f)

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerBg)
            .border(0.85.dp, containerBorder, CircleShape)
            .then(if (scrollable) Modifier.horizontalScroll(scrollState) else Modifier)
            .padding(4.dp)
            .height(height - 8.dp)
    ) {
        // Animated 3D Water Droplet Capsule
        if (animW.value > 2f) {
            val capsuleWidthDp = with(density) { animW.value.toDp() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(animX.value.roundToInt(), 0) }
                    .width(capsuleWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = 1f + stretchFactor
                        scaleY = 1f - stretchFactor * 0.28f
                    }
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(0.22f),
                        spotColor = accentColor.copy(0.32f)
                    )
                    .clip(CircleShape)
                    .drawBehind {
                        val cr = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                        // Crystal-clear translucent optical water-droplet fill
                        val baseTop = if (isLightSurface) {
                            Color.White.copy(alpha = 0.56f)
                        } else {
                            Color.White.copy(alpha = 0.22f)
                        }
                        val baseBot = if (isLightSurface) {
                            Color(0xFFEEF4FB).copy(alpha = 0.38f)
                        } else {
                            accentColor.copy(alpha = 0.18f)
                        }
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(baseTop, baseBot)),
                            cornerRadius = cr
                        )
                        // Subtle RGB chromatic dispersion along curved capsule endcaps
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                0.0f to Color(0xFF5AC8FA).copy(alpha = if (isLightSurface) 0.18f else 0.22f),
                                0.28f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1.0f to Color(0xFFFF6B8B).copy(alpha = if (isLightSurface) 0.15f else 0.18f),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            ),
                            cornerRadius = cr
                        )
                        // 3D curved dome specular gleam (upper-left to center meniscus)
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isLightSurface) 0.65f else 0.44f),
                                    Color.White.copy(alpha = 0.06f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.26f, size.height * 0.18f),
                                radius = (size.maxDimension * 0.72f).coerceAtLeast(1f)
                            ),
                            cornerRadius = cr
                        )
                        // Top & bottom curved horizontal meniscus arcs
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = if (isLightSurface) 0.72f else 0.44f),
                                0.24f to Color.Transparent,
                                0.76f to Color.Transparent,
                                1.0f to (if (isLightSurface) Color.White.copy(0.45f) else accentColor.copy(0.22f))
                            ),
                            cornerRadius = cr
                        )
                        // Subtle inner bevel shadow for droplet volume
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (isLightSurface) 0.055f else 0.14f)
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = (size.maxDimension * 0.66f).coerceAtLeast(1f)
                            ),
                            cornerRadius = cr
                        )
                        // Crisp thin luminous optical contour rim
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                0f to Color.White.copy(0.96f),
                                0.35f to Color.White.copy(0.36f),
                                0.70f to accentColor.copy(if (isLightSurface) 0.22f else 0.44f),
                                1f to Color.White.copy(0.88f)
                            ),
                            cornerRadius = cr,
                            style = Stroke(width = 1.05.dp.toPx())
                        )
                    }
            )
        }

        // Labels Row
        Row(
            modifier = if (scrollable) Modifier.fillMaxHeight() else Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (scrollable) Arrangement.spacedBy(2.dp) else Arrangement.Start
        ) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == clampedSel
                val targetTextColor = when {
                    isSelected && isLightSurface -> Color(0xFF0F172A)
                    isSelected -> Color.White
                    isLightSurface -> Color(0xFF334155)
                    else -> Color.White.copy(alpha = 0.76f)
                }
                val textColor by animateColorAsState(
                    targetValue = targetTextColor,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "droplet_tab_col"
                )
                Box(
                    modifier = Modifier
                        .then(if (scrollable) Modifier else Modifier.weight(1f))
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val xPos = coords.positionInParent().x
                            val w = coords.size.width.toFloat()
                            if (idx < itemLefts.size && abs(itemLefts[idx] - xPos) > 0.5f) {
                                itemLefts[idx] = xPos
                            }
                            if (idx < itemWidths.size && abs(itemWidths[idx] - w) > 0.5f) {
                                itemWidths[idx] = w
                            }
                        }
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(idx) }
                        .padding(horizontal = if (scrollable) 14.dp else 6.dp)
                        .then(
                            if (testTagPrefix != null) Modifier.testTag("${testTagPrefix}_$idx")
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
