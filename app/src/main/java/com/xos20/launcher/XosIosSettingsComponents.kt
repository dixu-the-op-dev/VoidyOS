package com.xos20.launcher

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import kotlin.math.abs

/**
 * Authentic Apple iOS Settings palette, switches, icon badges, search bar, and grouped cards.
 * Uses pure opaque iOS grouped light surfaces with zero wallpaper transparency bleed.
 */
object IosSettingsColors {
    val Background = Color(0xFFF2F2F7)
    val CardSurface = Color(0xFFFFFFFF)
    val RowPressed = Color(0xFFE5E5EA)
    val SearchField = Color(0xFFE3E3E8)
    val Separator = Color(0xFFC6C6C8)
    val LabelPrimary = Color(0xFF000000)
    val LabelSecondary = Color(0xFF8E8E93)
    val SectionHeader = Color(0xFF6D6D72)
    val Chevron = Color(0xFFC7C7CC)
    val SystemBlue = Color(0xFF007AFF)
    val SystemGreen = Color(0xFF34C759)
    val SystemIndigo = Color(0xFF5856D6)
    val SystemOrange = Color(0xFFFF9500)
    val SystemRed = Color(0xFFFF3B30)
    val SystemPurple = Color(0xFFAF52DE)
    val SystemPink = Color(0xFFFF2D55)
    val SystemTeal = Color(0xFF30B0C7)
    val SystemCyan = Color(0xFF32ADE6)
    val SystemGray = Color(0xFF8E8E93)
    val SwitchOffTrack = Color(0xFFE9E9EA)
}

/**
 * Butter-smooth Apple iOS 26/27 Refractive Liquid Glass UISwitch with #34C759 green active track
 * and magnifying crystal water-droplet thumb on press/drag.
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    com.xos20.launcher.iosapps.IosLiquidGlassSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        accentColor = IosSettingsColors.SystemGreen,
        darkSurface = false
    )
}

/**
 * Classic Apple iOS 29dp x 29dp rounded-7dp icon container with crisp white icon.
 */
@Composable
fun IosSquircleBadge(
    icon: ImageVector,
    tintColor: Color,
    size: Dp = 29.dp,
    cornerRadius: Dp = 7.dp,
    invertedWhite: Boolean = false
) {
    val bgColor = if (invertedWhite) Color.White else tintColor
    val fgColor = if (invertedWhite) tintColor else Color.White
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.verticalGradient(
                    listOf(
                        bgColor.copy(alpha = 0.96f),
                        bgColor
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(size * 0.62f)
        )
    }
}

/**
 * Classic iOS "< Label" blue navigation back control with tactile fade feedback.
 */
@Composable
fun IosNavBackButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (pressed) 0.42f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 55 else 150),
        label = "ios_back_alpha"
    )
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .graphicsLayer { this.alpha = alpha }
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
            .clip(CircleShape)
            .inAppLiquidGlass(
                shape = CircleShape,
                tone = InAppGlassTone.Elevated,
                accentColor = IosSettingsColors.SystemBlue,
                darkSurface = false
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.ChevronLeft,
            contentDescription = "Back to $label",
            tint = IosSettingsColors.SystemBlue,
            modifier = Modifier
                .size(24.dp)
                .offset(x = (-2).dp)
        )
        Text(
            text = label,
            color = IosSettingsColors.SystemBlue,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.offset(x = (-3).dp)
        )
    }
}

/**
 * Compact Apple iOS Search bar (#E3E3E8, 10dp corner radius, 38dp height).
 */
@Composable
fun IosSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search",
    inputTestTag: String = "settings_search_input",
    clearTestTag: String = "settings_search_clear_button",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(IosSettingsColors.SearchField)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search settings",
            tint = IosSettingsColors.LabelSecondary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = IosSettingsColors.LabelSecondary,
                    fontSize = 16.sp
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                textStyle = TextStyle(
                    color = IosSettingsColors.LabelPrimary,
                    fontSize = 16.sp
                ),
                cursorBrush = SolidColor(IosSettingsColors.SystemBlue),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTestTag)
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
                    .testTag(clearTestTag),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(IosSettingsColors.LabelSecondary.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Pure white 12dp-rounded iOS grouped section card with optional uppercase header & footer.
 */
@Composable
fun IosGroupedSection(
    header: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header.uppercase(),
                color = IosSettingsColors.SectionHeader,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.35.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IosSettingsColors.CardSurface),
            content = content
        )
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                color = IosSettingsColors.SectionHeader,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
            )
        }
    }
}

@Composable
fun IosInsetDivider(insetStart: Dp = 58.dp) {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = IosSettingsColors.Separator.copy(alpha = 0.65f),
        modifier = Modifier.padding(start = insetStart)
    )
}

/**
 * Signature VoidUI obsidian emblem featuring the sculpted titanium V mark.
 */
@Composable
fun IosSettingsEmblem(size: Dp = 56.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1F2633), Color(0xFF111620), Color(0xFF0B0E14))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .padding((size * 0.12f).coerceAtLeast(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_voidui_mark),
            contentDescription = "VoidUI Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}
