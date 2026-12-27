package com.xos20.launcher

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.LiquidGlassConfig
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import com.xos20.launcher.liquidglass.liquidGlass
import com.xos20.launcher.liquidglass.xosModalGlassSurface
import kotlin.math.abs
import kotlin.math.sin

/**
 * Shared spring-bouncy motion, XOS pixelated halftone transition sweeps,
 * and unified iOS + XOS Liquid Glass menus/dialogs/bars for built-in launcher apps.
 */

fun Modifier.xosBouncyPress(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f
): Modifier = composed {
    if (!enabled) return@composed this
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 500f * Springs.speedScale.coerceIn(0.6f, 1.5f)
        ),
        label = "xos_bouncy_press"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val slop = viewConfiguration.touchSlop
                pressed = true
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        if (kotlin.math.abs(change.position.x - down.position.x) > slop ||
                            kotlin.math.abs(change.position.y - down.position.y) > slop
                        ) {
                            break
                        }
                    }
                } finally {
                    pressed = false
                }
            }
        }
}

/**
 * Draws a crisp, smooth 120fps XOS pixelated/halftone shimmer wave on appear or triggerKey change.
 * Lightweight procedural Canvas with zero bitmap/object allocations per frame.
 */
fun Modifier.xosPixelSweep(
    triggerKey: Any? = Unit,
    accentColor: Color = Color(0xFF38BDF8),
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    val sweep = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        sweep.snapTo(0f)
        sweep.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing)
        )
    }
    this.drawWithContent {
        drawContent()
        val p = sweep.value
        if (p > 0.01f && p < 0.99f && size.minDimension > 8f) {
            val cols = (size.width / 16.dp.toPx()).toInt().coerceIn(5, 16)
            val rows = (size.height / 16.dp.toPx()).toInt().coerceIn(4, 22)
            val cellW = size.width / cols
            val cellH = size.height / rows
            val fadeEnv = sin(p * Math.PI).toFloat().coerceIn(0f, 1f)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val diag = (c.toFloat() / cols + r.toFloat() / rows) * 0.5f
                    val dist = abs(diag - p)
                    if (dist < 0.28f) {
                        val local = (1f - dist / 0.28f) * fadeEnv
                        val sq = (minOf(cellW, cellH) * 0.34f * local).coerceAtLeast(1f)
                        val px = c * cellW + (cellW - sq) * 0.5f
                        val py = r * cellH + (cellH - sq) * 0.5f
                        val tint = if ((r + c) % 3 == 0) accentColor else Color.White
                        drawRoundRect(
                            color = tint.copy(alpha = (0.28f * local).coerceIn(0f, 0.34f)),
                            topLeft = Offset(px, py),
                            size = Size(sq, sq),
                            cornerRadius = CornerRadius(sq * 0.28f, sq * 0.28f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Smooth XOS pixelated dissolve reveal veil shown briefly when entering a screen/folder.
 */
@Composable
fun XosPixelRevealVeil(
    triggerKey: Any?,
    accentColor: Color = Color(0xFF00E5FF),
    modifier: Modifier = Modifier
) {
    val progress = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    if (progress.value < 0.99f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val p = progress.value
            val cols = 14
            val rows = 24
            val cw = size.width / cols
            val ch = size.height / rows
            val band = 0.34f
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val norm = (c.toFloat() / cols * 0.45f + r.toFloat() / rows * 0.55f)
                    val delta = (p * 1.35f - 0.18f) - norm
                    val strength = (1f - abs(delta) / band).coerceIn(0f, 1f) * (1f - p * 0.85f)
                    if (strength > 0.03f) {
                        val sz = minOf(cw, ch) * (0.22f + 0.40f * strength)
                        val left = c * cw + (cw - sz) * 0.5f
                        val top = r * ch + (ch - sz) * 0.5f
                        val col = if ((r * 3 + c) % 4 == 0) accentColor else Color.White
                        drawRoundRect(
                            color = col.copy(alpha = (0.24f * strength).coerceIn(0f, 0.26f)),
                            topLeft = Offset(left, top),
                            size = Size(sz, sz),
                            cornerRadius = CornerRadius(sz * 0.25f, sz * 0.25f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen unified iOS + XOS Liquid Glass atmosphere backdrop for default launcher apps.
 */
@Composable
fun XosGlassAppBackdrop(
    accentColor: Color = Color(0xFF007AFF),
    secondaryColor: Color = Color(0xFF007AFF),
    revealKey: Any? = Unit,
    modifier: Modifier = Modifier,
    baseGradient: List<Color>? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColors = baseGradient ?: listOf(Color(0xFF000000), Color(0xFF0A0A0C), Color(0xFF000000))
    val glowAlpha1 = if (baseGradient != null) 0.16f else 0.08f
    val glowAlpha2 = if (baseGradient != null) 0.12f else 0.05f
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bgColors))
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val c1 = Offset(size.width * 0.18f, size.height * 0.14f)
                    val r1 = size.maxDimension * 0.55f
                    val b1 = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = glowAlpha1), Color.Transparent),
                        center = c1,
                        radius = r1.coerceAtLeast(1f)
                    )
                    val c2 = Offset(size.width * 0.85f, size.height * 0.82f)
                    val r2 = size.maxDimension * 0.50f
                    val b2 = Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = glowAlpha2), Color.Transparent),
                        center = c2,
                        radius = r2.coerceAtLeast(1f)
                    )
                    onDrawBehind {
                        drawCircle(brush = b1, radius = r1, center = c1)
                        drawCircle(brush = b2, radius = r2, center = c2)
                    }
                }
        )
        content()
        XosPixelRevealVeil(triggerKey = revealKey, accentColor = accentColor)
    }
}

/**
 * Unified iOS + XOS Liquid Glass header bar with bouncy pill Back button and trailing glass controls.
 */
@Composable
fun XosGlassTopBar(
    title: String,
    backLabel: String = "Home",
    accentColor: Color = Color(0xFF007AFF),
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    centerContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val glassVer = com.xos20.launcher.liquidglass.GlassTheme.snapshotVersion
    val barCfg = remember(accentColor, glassVer) {
        GlassTheme.config(GlassSlot.Bar).copy(
            dark = true,
            tint = Color(0xFF1C1C1E).copy(alpha = 0.72f),
            rimAlpha = 0.72f,
            rimDp = 0.85f
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .xosBouncyPress()
                .defaultMinSize(minHeight = 44.dp)
                .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral, accentColor = accentColor)
                .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.42f)
                .clickable { onBack() }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = backLabel,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                backLabel,
                color = accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }

        if (centerContent != null) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                centerContent()
            }
        } else {
            Text(
                title,
                color = Color.White,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        if (trailingContent != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = trailingContent
            )
        } else {
            Spacer(Modifier.width(68.dp))
        }
    }
}

/**
 * Reusable translucent Liquid Glass container card with thin crisp rim & sparse grainy touch particles.
 */
@Composable
fun XosGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    tintColor: Color = Color(0xFF1C1C1E).copy(alpha = 0.90f),
    accentGlow: Color = Color.White,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val glassVer = com.xos20.launcher.liquidglass.GlassTheme.snapshotVersion
    val cfg = remember(tintColor, glassVer) {
        GlassTheme.config(GlassSlot.Card).copy(
            dark = true,
            tint = tintColor,
            rimAlpha = 0.72f,
            rimDp = 0.9f,
            specAlpha = 0.24f
        )
    }
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.xosBouncyPress() else Modifier)
            .inAppLiquidGlass(
                shape = shape,
                tone = InAppGlassTone.Neutral,
                accentColor = accentGlow,
                tintOverride = tintColor
            )
            .interactiveRimGlow(shape, glowColor = accentGlow, baseRimAlpha = 0.40f)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        content = content
    )
}

/**
 * Small frosted Liquid Glass action icon button or pill with bouncy spring & grainy touch particles.
 */
@Composable
fun XosGlassIconPill(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    label: String? = null,
    active: Boolean = false,
    accentColor: Color = Color(0xFF007AFF),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassVer = com.xos20.launcher.liquidglass.GlassTheme.snapshotVersion
    val cfg = remember(active, accentColor, glassVer) {
        GlassTheme.config(GlassSlot.Pill).copy(
            dark = true,
            tint = if (active) accentColor.copy(alpha = 0.34f) else Color(0xFF2C2C2E).copy(alpha = 0.78f),
            borderTint = if (active) accentColor else Color.White,
            rimAlpha = if (active) 0.92f else 0.68f,
            rimDp = 0.9f
        )
    }
    Row(
        modifier = modifier
            .xosBouncyPress()
            .defaultMinSize(minWidth = 42.dp, minHeight = 42.dp)
            .inAppLiquidGlass(
                shape = CircleShape,
                tone = if (active) InAppGlassTone.Accent else InAppGlassTone.Neutral,
                accentColor = accentColor
            )
            .interactiveRimGlow(CircleShape, glowColor = if (active) accentColor else Color.White, baseRimAlpha = 0.44f)
            .clickable { onClick() }
            .padding(horizontal = if (label != null) 13.dp else 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
        if (label != null) {
            Spacer(Modifier.width(6.dp))
            Text(label, color = tint, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

data class XosGlassMenuItem(
    val label: String,
    val icon: ImageVector,
    val tint: Color = Color.White,
    val destructive: Boolean = false,
    val selected: Boolean = false,
    val onClick: () -> Unit
)

/**
 * True Liquid Glass frosted popover menu with bouncy spring expand & XOS pixel shimmer.
 * Replaces plain opaque Material DropdownMenu across default apps.
 */
@Composable
fun XosGlassActionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    items: List<XosGlassMenuItem>,
    alignment: Alignment = Alignment.TopEnd,
    accentColor: Color = Color(0xFF007AFF)
) {
    if (!expanded) return
    val scale = remember { Animatable(0.84f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 420f))
    }
    Popup(
        alignment = alignment,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        val shape = RoundedCornerShape(20.dp)
        val glassVer = com.xos20.launcher.liquidglass.GlassTheme.snapshotVersion
        val menuCfg = remember(accentColor, glassVer) {
            GlassTheme.config(GlassSlot.Panel).copy(
                dark = true,
                blurDp = 22f,
                tint = Color(0xFF1C1C1E).copy(alpha = 0.92f),
                rimAlpha = 0.84f,
                rimDp = 1.0f,
                specAlpha = 0.28f
            )
        }
        Column(
            modifier = Modifier
                .padding(top = 6.dp, end = 4.dp)
                .widthIn(min = 196.dp, max = 250.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = ((scale.value - 0.80f) / 0.20f).coerceIn(0f, 1f)
                }
                .inAppLiquidGlass(shape, tone = InAppGlassTone.Elevated, accentColor = accentColor)
                .interactiveRimGlow(shape, glowColor = accentColor, baseRimAlpha = 0.50f)
                .xosPixelSweep(triggerKey = expanded, accentColor = accentColor)
                .padding(vertical = 4.dp)
        ) {
            items.forEachIndexed { idx, item ->
                val itemColor = when {
                    item.destructive -> Color(0xFFFF453A)
                    item.selected -> accentColor
                    else -> item.tint
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .xosBouncyPress(pressedScale = 0.96f)
                        .defaultMinSize(minHeight = 46.dp)
                        .clickable {
                            item.onClick()
                            onDismiss()
                        }
                        .padding(horizontal = 15.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Icon(item.icon, contentDescription = item.label, tint = itemColor, modifier = Modifier.size(18.dp))
                    Text(
                        text = item.label,
                        color = itemColor,
                        fontSize = 14.sp,
                        fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.selected) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                }
            }
        }
    }
}

/**
 * Unified Liquid Glass Modal Dialog replacing plain opaque AlertDialogs & dark slabs.
 */
@Composable
fun XosGlassModalDialog(
    onDismiss: () -> Unit,
    accentColor: Color = Color(0xFF0A84FF),
    widthMax: Dp = 360.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val scale = remember { Animatable(0.88f) }
        LaunchedEffect(Unit) {
            scale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 400f))
        }
        val shape = RoundedCornerShape(26.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .widthIn(max = widthMax)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = ((scale.value - 0.85f) / 0.15f).coerceIn(0f, 1f)
                }
                .xosModalGlassSurface(shape = shape, lightWallpaper = false)
                .interactiveRimGlow(shape, glowColor = accentColor, baseRimAlpha = 0.52f)
                .xosPixelSweep(triggerKey = Unit, accentColor = accentColor)
                .padding(20.dp)
        ) {
            Column(content = content)
        }
    }
}

/**
 * Unified floating translucent iOS + XOS Liquid Glass Bottom Tab Capsule.
 */
@Composable
fun XosGlassFloatingTabBar(
    tabs: List<Triple<Int, String, ImageVector>>,
    selectedIndex: Int,
    accentColor: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val barShape = RoundedCornerShape(30.dp)
    val glassVer = com.xos20.launcher.liquidglass.GlassTheme.snapshotVersion
    val barCfg = remember(glassVer) {
        GlassTheme.config(GlassSlot.Bar).copy(
            dark = true,
            blurDp = 20f,
            tint = Color(0xFF1C1C1E).copy(alpha = 0.84f),
            rimAlpha = 0.78f,
            rimDp = 0.95f
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .inAppLiquidGlass(barShape, tone = InAppGlassTone.Elevated, accentColor = accentColor)
                .interactiveRimGlow(barShape, glowColor = accentColor, baseRimAlpha = 0.45f)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (idx, label, icon) ->
                val sel = selectedIndex == idx
                val tint = if (sel) accentColor else Color.White.copy(alpha = 0.66f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .xosBouncyPress(pressedScale = 0.92f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            if (sel) accentColor.copy(alpha = 0.18f) else Color.Transparent
                        )
                        .then(
                            if (sel) Modifier.border(0.75.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                            else Modifier
                        )
                        .clickable { onSelect(idx) }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        label,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
