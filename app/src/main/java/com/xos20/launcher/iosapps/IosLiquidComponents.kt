package com.xos20.launcher.iosapps

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.HapticCue
import com.xos20.launcher.MotionCatalog
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Authentic Apple iOS 26/27 & Pixel+iOS color tokens for opaque app screens
 * with zero wallpaper transparency bleed. Liquid Glass sits exclusively on floating
 * bars, capsules, switches, and interactive sliders.
 */
object IosAppPalette {
    val LightGroupedBg = Color(0xFFF2F2F7)
    val LightCard = Color(0xFFFFFFFF)
    val LightSecondaryFill = Color(0xFFE5E5EA)
    val LightSeparator = Color(0xFFC6C6C8)
    val LightTextPrimary = Color(0xFF000000)
    val LightTextSecondary = Color(0xFF6E6E73)

    val DarkBg = Color(0xFF000000)
    val DarkCard = Color(0xFF1C1C1E)
    val DarkElevated = Color(0xFF2C2C2E)
    val DarkSeparator = Color(0xFF38383A)
    val DarkTextPrimary = Color(0xFFFFFFFF)
    val DarkTextSecondary = Color(0xFF8E8E93)

    val SystemBlue = Color(0xFF007AFF)
    val SystemGreen = Color(0xFF34C759)
    val SystemOrange = Color(0xFFFF9500)
    val SystemRed = Color(0xFFFF3B30)
    val SystemPurple = Color(0xFFAF52DE)
    val SystemIndigo = Color(0xFF5856D6)
    val SystemPink = Color(0xFFFF2D55)
    val SystemTeal = Color(0xFF30B0C7)
    val SystemYellow = Color(0xFFFFCC00)
    val PixelIris = Color(0xFF6352C7)
}

/**
 * Pure geometry descriptor for our custom Vector/SVG Torch icon, verified in unit tests.
 */
data class TorchSvgSpec(
    val isOn: Boolean,
    val rayCount: Int,
    val raySpreadDegrees: Float,
    val showsGlowHalo: Boolean
)

object TorchSvgGeometry {
    fun specFor(isOn: Boolean): TorchSvgSpec = TorchSvgSpec(
        isOn = isOn,
        rayCount = if (isOn) 3 else 0,
        raySpreadDegrees = if (isOn) 52f else 0f,
        showsGlowHalo = isOn
    )
}

/**
 * Custom Canvas Vector/SVG Flashlight Glyph:
 * - OFF: Clean upright cylindrical flashlight body with flared bezel & off switch dot, zero beam rays.
 * - ON: Lit cylindrical flashlight + vibrant V-shaped divergent light beam rays radiating upward from lens.
 */
@Composable
fun TorchSvgIcon(
    isOn: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    onTint: Color = Color(0xFFFFF7D6),
    offTint: Color = Color.White,
    beamColor: Color = Color(0xFFFFD60A),
    showGlow: Boolean = true
) {
    val beamProgress by animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "torch_svg_beam"
    )
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val bodyTint = if (isOn) onTint else offTint

        // Soft warm ambient halo behind head when Torch is ON
        if (beamProgress > 0.02f && showGlow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        beamColor.copy(alpha = 0.42f * beamProgress),
                        beamColor.copy(alpha = 0f)
                    ),
                    center = Offset(cx, h * 0.25f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(cx, h * 0.25f)
            )
        }

        // V-shaped forward light beam + crisp rays when Torch is ON
        if (beamProgress > 0.02f) {
            val lensY = h * 0.31f
            val tipY = h * (0.31f - 0.24f * beamProgress)
            val spreadX = w * 0.27f * beamProgress
            val vBeamPath = Path().apply {
                moveTo(cx - w * 0.13f, lensY)
                lineTo(cx - spreadX, tipY)
                lineTo(cx + spreadX, tipY)
                lineTo(cx + w * 0.13f, lensY)
                close()
            }
            drawPath(
                path = vBeamPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        beamColor.copy(alpha = 0.06f * beamProgress),
                        beamColor.copy(alpha = 0.42f * beamProgress)
                    ),
                    startY = tipY,
                    endY = lensY
                )
            )

            // Crisp V-ray strokes (left outer ray, center core ray, right outer ray)
            val rayStroke = w * 0.072f
            drawLine(
                color = beamColor.copy(alpha = 0.95f * beamProgress),
                start = Offset(cx - w * 0.10f, h * 0.27f),
                end = Offset(cx - w * 0.25f * beamProgress, h * (0.27f - 0.20f * beamProgress)),
                strokeWidth = rayStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.96f * beamProgress),
                start = Offset(cx, h * 0.26f),
                end = Offset(cx, h * (0.26f - 0.21f * beamProgress)),
                strokeWidth = rayStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = beamColor.copy(alpha = 0.95f * beamProgress),
                start = Offset(cx + w * 0.10f, h * 0.27f),
                end = Offset(cx + w * 0.25f * beamProgress, h * (0.27f - 0.20f * beamProgress)),
                strokeWidth = rayStroke,
                cap = StrokeCap.Round
            )
        }

        // Flared flashlight bezel head
        val headTopY = h * (if (isOn) 0.31f else 0.20f)
        val bezelBottomY = headTopY + h * 0.17f
        val headPath = Path().apply {
            moveTo(cx - w * 0.20f, headTopY)
            lineTo(cx + w * 0.20f, headTopY)
            lineTo(cx + w * 0.14f, bezelBottomY)
            lineTo(cx - w * 0.14f, bezelBottomY)
            close()
        }
        drawPath(
            path = headPath,
            color = bodyTint
        )
        // Lens rim highlight
        drawLine(
            color = if (isOn) Color.White else bodyTint.copy(alpha = 0.78f),
            start = Offset(cx - w * 0.18f, headTopY),
            end = Offset(cx + w * 0.18f, headTopY),
            strokeWidth = w * 0.06f,
            cap = StrokeCap.Round
        )

        // Cylindrical handle body
        val bodyTop = bezelBottomY + h * 0.015f
        val bodyHeight = h * 0.42f
        val bodyW = w * 0.22f
        drawRoundRect(
            color = bodyTint,
            topLeft = Offset(cx - bodyW / 2f, bodyTop),
            size = Size(bodyW, bodyHeight),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )

        // Tactile power slider indicator on barrel
        val switchY = bodyTop + bodyHeight * (if (isOn) 0.28f else 0.42f)
        drawRoundRect(
            color = if (isOn) Color(0xFF1C1C1E) else Color(0xFF1C1C1E).copy(alpha = 0.72f),
            topLeft = Offset(cx - w * 0.036f, switchY),
            size = Size(w * 0.072f, h * 0.13f),
            cornerRadius = CornerRadius(w * 0.036f, w * 0.036f)
        )
        drawCircle(
            color = if (isOn) beamColor else Color.White.copy(alpha = 0.55f),
            radius = w * 0.025f,
            center = Offset(cx, switchY + if (isOn) h * 0.036f else h * 0.094f)
        )
    }
}

/**
 * iOS 26/27 Refractive Liquid Glass Switch:
 * Supports both tap and horizontal scrubbing. When pressed or slid, the convex droplet thumb
 * expands smoothly past the track height/width, turns crystal clear, and refracts a magnified
 * curved view of the colored track inside the droplet with RGB chromatic edge dispersion and
 * bright top/bottom specular meniscus arcs.
 */
@Composable
fun IosLiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = IosAppPalette.SystemGreen,
    darkSurface: Boolean = false
) {
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }

    val targetPos = dragFraction ?: if (checked) 1f else 0f
    val thumbPos by animateFloatAsState(
        targetValue = targetPos,
        animationSpec = if (dragFraction != null) {
            spring(dampingRatio = 0.86f, stiffness = 1400f)
        } else {
            spring(dampingRatio = 0.68f, stiffness = 480f)
        },
        label = "lg_switch_pos"
    )
    val dropletActive by animateFloatAsState(
        targetValue = if (pressed || dragFraction != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "lg_switch_droplet"
    )

    Box(
        modifier = modifier
            .size(width = 58.dp, height = 36.dp)
            .pointerInput(checked) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val slop = viewConfiguration.touchSlop
                    val startX = down.position.x
                    val startY = down.position.y
                    val baseFrac = if (checked) 1f else 0f
                    var isHorizDrag = false
                    var curFrac = baseFrac
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) break
                        val dx = ch.position.x - startX
                        val dy = ch.position.y - startY
                        if (!isHorizDrag && abs(dy) > slop * 1.4f && abs(dy) > abs(dx)) {
                            pressed = false
                            dragFraction = null
                            return@awaitEachGesture
                        }
                        if (!isHorizDrag && abs(dx) > slop * 0.65f) {
                            isHorizDrag = true
                        }
                        if (isHorizDrag) {
                            ch.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val next = (baseFrac + dx / (w * 0.58f)).coerceIn(0f, 1f)
                            if ((curFrac < 0.5f && next >= 0.5f) || (curFrac >= 0.5f && next < 0.5f)) {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                            }
                            curFrac = next
                            dragFraction = next
                        }
                    }
                    pressed = false
                    val finalDrag = dragFraction
                    dragFraction = null
                    if (isHorizDrag && finalDrag != null) {
                        val nextState = finalDrag >= 0.5f
                        if (nextState != checked) {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            onCheckedChange(nextState)
                        }
                    } else {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        onCheckedChange(!checked)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pos = thumbPos.coerceIn(0f, 1f)
            val dActive = dropletActive.coerceIn(0f, 1f)

            val trackW = 50.dp.toPx()
            val trackH = 26.dp.toPx()
            val trackLeft = (size.width - trackW) * 0.5f
            val trackTop = (size.height - trackH) * 0.5f
            val trackRadius = trackH * 0.5f

            val offTrack = if (darkSurface) Color(0xFF39393D) else Color(0xFFE5E5EA)
            val trackColor = lerp(offTrack, accentColor, pos)
            val trackBotColor = lerp(
                if (darkSurface) Color(0xFF2C2C30) else Color(0xFFDADAE0),
                accentColor.copy(alpha = 0.92f),
                pos
            )

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(trackColor, trackBotColor),
                    startY = trackTop,
                    endY = trackTop + trackH
                ),
                topLeft = Offset(trackLeft, trackTop),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackRadius, trackRadius)
            )
            drawRoundRect(
                color = if (pos > 0.5f) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f),
                topLeft = Offset(trackLeft, trackTop),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackRadius, trackRadius),
                style = Stroke(width = 0.65.dp.toPx())
            )

            // Swelling optical droplet thumb extending past track bounds during press/drag
            val thumbW = (29f + 11f * dActive).dp.toPx()
            val thumbH = (22f + 11f * dActive).dp.toPx()
            val travelMin = trackLeft + 16.5.dp.toPx()
            val travelMax = trackLeft + trackW - 16.5.dp.toPx()
            val thumbCx = travelMin + (travelMax - travelMin) * pos
            val thumbCy = size.height * 0.5f
            val thumbLeft = thumbCx - thumbW * 0.5f
            val thumbTop = thumbCy - thumbH * 0.5f
            val thumbRadius = thumbH * 0.5f

            // Soft elevation shadow beneath thumb
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.14f + 0.09f * dActive),
                topLeft = Offset(thumbLeft - 0.6.dp.toPx(), thumbTop + 1.5.dp.toPx()),
                size = Size(thumbW + 1.2.dp.toPx(), thumbH + 1.4.dp.toPx()),
                cornerRadius = CornerRadius(thumbRadius, thumbRadius)
            )

            val thumbRect = Rect(thumbLeft, thumbTop, thumbLeft + thumbW, thumbTop + thumbH)
            val thumbPath = Path().apply {
                addRoundRect(RoundRect(thumbRect, CornerRadius(thumbRadius, thumbRadius)))
            }

            clipPath(thumbPath) {
                // Smoothly transition interior from glossy ceramic white at rest to crystal water droplet
                val restAlpha = (1f - 0.86f * dActive).coerceIn(0.14f, 1f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = restAlpha),
                            Color(0xFFF3F6FA).copy(alpha = restAlpha * 0.94f)
                        ),
                        startY = thumbTop,
                        endY = thumbTop + thumbH
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH)
                )

                // Refracted & magnified track passthrough inside the crystal droplet
                if (dActive > 0.02f) {
                    val magTrackH = trackH * (1f + 0.28f * dActive)
                    val magLeft = thumbCx - (thumbCx - trackLeft) * 1.28f
                    val magRight = thumbCx + ((trackLeft + trackW) - thumbCx) * 1.28f
                    val magTop = thumbCy - magTrackH * 0.5f
                    val magW = (magRight - magLeft).coerceAtLeast(1f)
                    val magR = magTrackH * 0.5f

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                trackColor.copy(alpha = 0.88f * dActive),
                                trackBotColor.copy(alpha = 0.92f * dActive)
                            ),
                            startY = magTop,
                            endY = magTop + magTrackH
                        ),
                        topLeft = Offset(magLeft, magTop),
                        size = Size(magW, magTrackH),
                        cornerRadius = CornerRadius(magR, magR)
                    )
                    // Subtle optical refraction line along the magnified track edge
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.12f * dActive),
                        topLeft = Offset(magLeft, magTop),
                        size = Size(magW, magTrackH),
                        cornerRadius = CornerRadius(magR, magR),
                        style = Stroke(width = 0.8.dp.toPx())
                    )

                    // RGB chromatic edge dispersion along curved droplet ends
                    drawRect(
                        brush = Brush.linearGradient(
                            0.0f to Color(0xFF5AC8FA).copy(alpha = 0.42f * dActive),
                            0.28f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1.0f to Color(0xFFFF5E84).copy(alpha = 0.34f * dActive),
                            start = Offset(thumbLeft, thumbTop),
                            end = Offset(thumbLeft + thumbW, thumbTop + thumbH)
                        ),
                        topLeft = Offset(thumbLeft, thumbTop),
                        size = Size(thumbW, thumbH)
                    )
                }

                // 3D lens perimeter curvature shadow
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.04f + 0.10f * dActive)
                        ),
                        center = Offset(thumbCx, thumbCy),
                        radius = (thumbW * 0.62f).coerceAtLeast(1f)
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH)
                )

                // Bright curved top & bottom white specular meniscus highlights
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.32f + 0.56f * dActive),
                        0.26f to Color.White.copy(alpha = 0.08f + 0.10f * dActive),
                        0.50f to Color.Transparent,
                        0.76f to Color.White.copy(alpha = 0.06f + 0.10f * dActive),
                        1.0f to Color.White.copy(alpha = 0.16f + 0.46f * dActive),
                        startY = thumbTop,
                        endY = thumbTop + thumbH
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH)
                )
            }

            // Crisp luminous outer contour rim
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = 0.98f),
                    0.42f to Color.White.copy(alpha = 0.32f + 0.16f * dActive),
                    1.0f to Color.White.copy(alpha = 0.64f + 0.28f * dActive),
                    startY = thumbTop,
                    endY = thumbTop + thumbH
                ),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbRadius, thumbRadius),
                style = Stroke(width = (0.9f + 0.2f * dActive).dp.toPx())
            )
        }
    }
}

/**
 * iOS 26/27 Refractive Liquid Glass Slider:
 * Slim colored progress track + crystal-clear optical glass droplet thumb where the underlying
 * track remains visibly magnified & edge-bent inside the droplet with chromatic bevel glint
 * and curved top/bottom meniscus gleams.
 */
@Composable
fun IosLiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    accentColor: Color = IosAppPalette.SystemBlue,
    darkSurface: Boolean = false,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val view = LocalView.current
    val density = LocalDensity.current
    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val dropletActive by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 480f),
        label = "lg_slider_droplet"
    )

    fun mapOffsetToValue(xPx: Float): Float {
        val pad = with(density) { 21.dp.toPx() }
        val usable = (widthPx - pad * 2f).coerceAtLeast(1f)
        val norm = ((xPx - pad) / usable).coerceIn(0f, 1f)
        return valueRange.start + norm * span
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(valueRange, span) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    val startX = down.position.x
                    val startY = down.position.y
                    var isDragging = false
                    var lastVal = value
                    dragging = true

                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) {
                            if (!isDragging) {
                                val tapVal = mapOffsetToValue(ch?.position?.x ?: startX)
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                onValueChange(tapVal)
                                onValueChangeFinished?.invoke()
                            } else {
                                onValueChangeFinished?.invoke()
                            }
                            dragging = false
                            break
                        }
                        val dx = ch.position.x - startX
                        val dy = ch.position.y - startY
                        if (!isDragging && abs(dy) > slop * 1.4f && abs(dy) > abs(dx)) {
                            dragging = false
                            return@awaitEachGesture
                        }
                        if (!isDragging && abs(dx) > slop * 0.45f) {
                            isDragging = true
                        }
                        if (isDragging) {
                            ch.consume()
                            val next = mapOffsetToValue(ch.position.x)
                            val prevNorm = ((lastVal - valueRange.start) / span)
                            val nextNorm = ((next - valueRange.start) / span)
                            if ((prevNorm > 0.02f && nextNorm <= 0.01f) || (prevNorm < 0.98f && nextNorm >= 0.99f)) {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                            }
                            lastVal = next
                            onValueChange(next)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dActive = dropletActive.coerceIn(0f, 1f)
            val pad = 21.dp.toPx()
            val trackH = 6.5.dp.toPx()
            val trackTop = (size.height - trackH) * 0.5f
            val trackLeft = 4.dp.toPx()
            val trackW = (size.width - 8.dp.toPx()).coerceAtLeast(1f)
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val thumbCx = pad + usableW * fraction
            val thumbCy = size.height * 0.5f

            val inactiveColor = if (darkSurface) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.11f)
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(trackLeft, trackTop),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
            )
            val activeW = (thumbCx - trackLeft).coerceIn(trackH * 0.5f, trackW)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.88f), accentColor),
                    startX = trackLeft,
                    endX = trackLeft + activeW
                ),
                topLeft = Offset(trackLeft, trackTop),
                size = Size(activeW, trackH),
                cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
            )

            // Crystal-clear optical capsule droplet thumb
            val thumbW = (38f + 8f * dActive).dp.toPx()
            val thumbH = (24f + 5f * dActive).dp.toPx()
            val thumbLeft = (thumbCx - thumbW * 0.5f).coerceIn(0f, (size.width - thumbW).coerceAtLeast(0f))
            val thumbTop = thumbCy - thumbH * 0.5f
            val thumbR = thumbH * 0.5f

            // Ambient elevation shadow underneath thumb
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.14f + 0.08f * dActive),
                topLeft = Offset(thumbLeft - 0.6.dp.toPx(), thumbTop + 1.8.dp.toPx()),
                size = Size(thumbW + 1.2.dp.toPx(), thumbH + 1.2.dp.toPx()),
                cornerRadius = CornerRadius(thumbR, thumbR)
            )

            val thumbRect = Rect(thumbLeft, thumbTop, thumbLeft + thumbW, thumbTop + thumbH)
            val thumbPath = Path().apply {
                addRoundRect(RoundRect(thumbRect, CornerRadius(thumbR, thumbR)))
            }

            clipPath(thumbPath) {
                // Optical crystal veil (transparent enough to show magnified track right inside)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (darkSurface) 0.16f else (0.28f - 0.14f * dActive)),
                            Color(0xFFEEF4FC).copy(alpha = if (darkSurface) 0.08f else (0.18f - 0.10f * dActive))
                        ),
                        startY = thumbTop,
                        endY = thumbTop + thumbH
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH)
                )

                // Magnified & curved track passthrough inside the crystal droplet thumb
                val magTrackH = trackH * (1.28f + 0.16f * dActive)
                val magTop = thumbCy - magTrackH * 0.5f
                val magLeft = thumbLeft - 2.dp.toPx()
                val magW = thumbW + 4.dp.toPx()
                drawRoundRect(
                    color = if (darkSurface) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.13f),
                    topLeft = Offset(magLeft, magTop),
                    size = Size(magW, magTrackH),
                    cornerRadius = CornerRadius(magTrackH * 0.5f, magTrackH * 0.5f)
                )
                val magActiveRight = (thumbCx + 2.dp.toPx() * (0.4f + 0.6f * dActive)).coerceIn(magLeft, magLeft + magW)
                val magActiveW = (magActiveRight - magLeft).coerceAtLeast(1f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.86f), accentColor.copy(alpha = 0.96f)),
                        startX = magLeft,
                        endX = magLeft + magActiveW
                    ),
                    topLeft = Offset(magLeft, magTop),
                    size = Size(magActiveW, magTrackH),
                    cornerRadius = CornerRadius(magTrackH * 0.5f, magTrackH * 0.5f)
                )

                // Subtle RGB chromatic dispersion along left/right curved bevels
                drawRect(
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFF5AC8FA).copy(alpha = 0.24f + 0.18f * dActive),
                        0.30f to Color.Transparent,
                        0.70f to Color.Transparent,
                        1.0f to accentColor.copy(alpha = 0.20f + 0.20f * dActive),
                        start = Offset(thumbLeft, thumbTop),
                        end = Offset(thumbLeft + thumbW, thumbTop + thumbH)
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH)
                )

                // Inner perimeter 3D dome shadow
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = if (darkSurface) 0.16f else (0.06f + 0.06f * dActive))
                        ),
                        center = Offset(thumbLeft + thumbW * 0.5f, thumbCy),
                        radius = (thumbW * 0.58f).coerceAtLeast(1f)
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH)
                )

                // Bright curved top & bottom white specular meniscus highlights
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.72f + 0.18f * dActive),
                        0.28f to Color.White.copy(alpha = 0.14f),
                        0.50f to Color.Transparent,
                        0.74f to Color.White.copy(alpha = 0.12f),
                        1.0f to Color.White.copy(alpha = 0.56f + 0.20f * dActive),
                        startY = thumbTop,
                        endY = thumbTop + thumbH
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH)
                )
            }

            // Crisp specular contour rim
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = 0.96f),
                    0.45f to Color.White.copy(alpha = 0.34f + 0.14f * dActive),
                    1.0f to Color.White.copy(alpha = 0.84f),
                    startY = thumbTop,
                    endY = thumbTop + thumbH
                ),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbR, thumbR),
                style = Stroke(width = (1.0f + 0.15f * dActive).dp.toPx())
            )
        }
    }
}

/**
 * Clean Apple iOS top navigation header with translucent Liquid Glass circular back pill.
 */
@Composable
fun IosLiquidNavBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backLabel: String = "Home",
    darkSurface: Boolean = false,
    accentColor: Color = IosAppPalette.SystemBlue,
    trailing: @Composable (RowScope.() -> Unit)? = null
) {
    val bgColor = if (darkSurface) Color(0xFF000000) else Color(0xFFF2F2F7)
    val ink = if (darkSurface) Color.White else Color(0xFF000000)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bgColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .inAppLiquidGlass(
                    shape = CircleShape,
                    tone = InAppGlassTone.Elevated,
                    accentColor = accentColor,
                    darkSurface = darkSurface
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onBack
                )
                .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                .testTag("ios_app_back_pill"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = "Back",
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = backLabel,
                color = accentColor,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailing
            )
        }
    }
}

data class IosTabSpec(
    val id: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Floating iOS 26/27 Liquid Glass bottom tab capsule bar with fluid selected pill indicator.
 */
@Composable
fun IosLiquidBottomTabBar(
    tabs: List<IosTabSpec>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false,
    accentColor: Color = IosAppPalette.SystemBlue
) {
    val view = LocalView.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.16f)
                )
                .inAppLiquidGlass(
                    shape = RoundedCornerShape(30.dp),
                    tone = InAppGlassTone.Elevated,
                    accentColor = accentColor,
                    darkSurface = darkSurface
                )
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val pillScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.96f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
                    label = "tab_scale_$index"
                )
                val pillColor by animateColorAsState(
                    targetValue = if (selected) {
                        if (darkSurface) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)
                    } else Color.Transparent,
                    animationSpec = tween(180),
                    label = "tab_bg_$index"
                )
                val contentTint = when {
                    selected -> accentColor
                    darkSurface -> Color.White.copy(alpha = 0.72f)
                    else -> Color(0xFF48484A)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer { scaleX = pillScale; scaleY = pillScale }
                        .clip(RoundedCornerShape(26.dp))
                        .background(pillColor)
                        .clickable {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            onSelect(index)
                        }
                        .testTag("ios_tab_${tab.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = contentTint,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = contentTint,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun IosLiquidCapsuleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = IosAppPalette.SystemBlue,
    primary: Boolean = true,
    darkSurface: Boolean = false
) {
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 560f),
        label = "capsule_scale"
    )
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 42.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (primary) {
                    Modifier
                        .clip(CircleShape)
                        .background(accentColor)
                } else {
                    Modifier.inAppLiquidGlass(
                        shape = CircleShape,
                        tone = InAppGlassTone.Elevated,
                        accentColor = accentColor,
                        darkSurface = darkSurface
                    )
                }
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) break
                    }
                    pressed = false
                }
            }
            .clickable {
                MotionCatalog.performHaptic(view, HapticCue.Tick)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (primary) Color.White else accentColor,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = if (primary) Color.White else if (darkSurface) Color.White else Color.Black,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
