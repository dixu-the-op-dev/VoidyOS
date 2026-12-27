package com.xos20.launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
internal fun BarStudioLayoutTab(
    ctx: Context,
    bucket: String,
    prefsVer: Int,
    placement: BarPlacement,
    style: DynamicBarStyleConfig,
    onUpdatePlacement: (BarPlacement) -> Unit,
    onUpdateStyle: (DynamicBarStyleConfig) -> Unit,
    onReset: () -> Unit
) {
    val cfg = LocalConfiguration.current
    val screenW = cfg.screenWidthDp.toFloat().coerceAtLeast(320f)
    val cutoutCenter = rememberCutoutCenterOffsetDp(screenW)
    val alwaysShow = remember(prefsVer) { DynamicBarPrefs.alwaysShowEnabled(ctx) }
    val cutoutReveal = remember(prefsVer) { DynamicBarPrefs.cutoutRevealEnabled(ctx) }
    val enabled = remember(prefsVer) { DynamicBarPrefs.isEnabled(ctx) }

    StudioSectionCard("GLOBAL BAR BEHAVIOR") {
        StudioSwitchRow("Enable Dynamic Bar", "Show cutout capsule & live activities", enabled) {
            DynamicBarPrefs.setEnabled(ctx, it)
            DynamicBarRouteLadder.syncOverlayService(ctx)
        }
        StudioSwitchRow("Always Show Idle Capsule", "Keep cutout capsule visible when idle", alwaysShow) {
            DynamicBarPrefs.setAlwaysShowEnabled(ctx, it)
            DynamicBarRouteLadder.syncOverlayService(ctx)
        }
        StudioSwitchRow("Cutout Touch Reveal", "Tap camera cutout area to open deck", cutoutReveal) {
            DynamicBarPrefs.setCutoutRevealEnabled(ctx, it)
        }
        StudioSwitchRow("Follow Display Cutout", "Center automatically on punch-hole cutout", placement.followCutout) {
            onUpdatePlacement(placement.copy(followCutout = it))
        }
    }

    StudioSectionCard("HORIZONTAL ALIGNMENT") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BarHorizontalAlign.entries.forEach { align ->
                val sel = style.alignment == align
                StudioChoiceChip(
                    label = align.label,
                    selected = sel,
                    modifier = Modifier.weight(1f).testTag("bar_align_${align.name.lowercase()}")
                ) {
                    onUpdateStyle(style.copy(alignment = align))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BarPlacementPreset.entries.forEach { preset ->
                val sel = placement.presetName == preset.label
                StudioChoiceChip(label = preset.label, selected = sel) {
                    val next = BarPlacementPrefs.preset(preset, screenW, cutoutCenter)
                    onUpdatePlacement(next)
                }
            }
        }
    }

    StudioSectionCard("GEOMETRY & DIMENSIONS") {
        StudioSlider("Compact Width", placement.compactWidthDp, 120f..340f, "${placement.compactWidthDp.roundToInt()} dp") {
            onUpdatePlacement(placement.copy(compactWidthDp = it))
        }
        StudioSlider("Compact Height Scale", placement.compactScale, 0.8f..1.4f, "${String.format("%.2f", placement.compactScale)}x") {
            onUpdatePlacement(placement.copy(compactScale = it))
        }
        StudioSlider("Corner Radius", placement.compactRadiusDp, 8f..36f, "${placement.compactRadiusDp.roundToInt()} dp") {
            onUpdatePlacement(placement.copy(compactRadiusDp = it, expandedRadiusDp = (it + 2f).coerceIn(14f, 38f)))
        }
        StudioSlider("Top Cutout Offset", placement.yDp, 0f..90f, "${placement.yDp.roundToInt()} dp") {
            onUpdatePlacement(placement.copy(yDp = it))
        }
        StudioSlider("Expanded Card Width", placement.expandedWidthDp, 240f..420f, "${placement.expandedWidthDp.roundToInt()} dp") {
            onUpdatePlacement(placement.copy(expandedWidthDp = it))
        }
        StudioActionResetRow("Reset Layout ($bucket)", onReset)
    }
}

@Composable
internal fun BarStudioAppearanceTab(
    style: DynamicBarStyleConfig,
    onUpdateStyle: (DynamicBarStyleConfig) -> Unit,
    onReset: () -> Unit
) {
    StudioSectionCard("MATERIAL & OPTICAL SURFACE") {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BarMaterialMode.entries.forEach { mode ->
                StudioChoiceChip(
                    label = mode.label,
                    selected = style.materialMode == mode,
                    modifier = Modifier.testTag("bar_material_${mode.name.lowercase()}")
                ) {
                    onUpdateStyle(style.copy(materialMode = mode))
                }
            }
        }
        StudioSlider("Background Opacity", style.backgroundAlpha, 0.12f..1.0f, "${(style.backgroundAlpha * 100).roundToInt()}%") {
            onUpdateStyle(style.copy(backgroundAlpha = it))
        }
        StudioSlider("Backdrop Blur", style.blurDp, 0f..32f, "${style.blurDp.roundToInt()} dp") {
            onUpdateStyle(style.copy(blurDp = it))
        }
        Text("Surface Tint", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        val tintSwatches = listOf(
            0xFF0A0F1AL, 0xFF000000L, 0xFFFFFFFFL, 0xFF0284C7L, 0xFF6366F1L, 0xFF10B981L, 0xFFF59E0BL, 0xFFE11D48L
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tintSwatches.forEach { argb ->
                val sel = style.tintArgb == argb
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(argb.toInt()))
                        .border(if (sel) 2.2.dp else 1.dp, if (sel) Color(0xFF38BDF8) else Color.White.copy(0.35f), CircleShape)
                        .clickable { onUpdateStyle(style.copy(tintArgb = argb)) }
                )
            }
        }
    }

    StudioSectionCard("BORDERS, RIMS & SHADOW") {
        StudioSlider("Border Thickness", style.borderWidthDp, 0f..3.0f, "${String.format("%.1f", style.borderWidthDp)} dp") {
            onUpdateStyle(style.copy(borderWidthDp = it))
        }
        StudioSlider("Outer Glass Rim", style.outerRimAlpha, 0f..1.0f, "${(style.outerRimAlpha * 100).roundToInt()}%") {
            onUpdateStyle(style.copy(outerRimAlpha = it))
        }
        StudioSlider("Specular Highlight", style.highlightAlpha, 0f..1.0f, "${(style.highlightAlpha * 100).roundToInt()}%") {
            onUpdateStyle(style.copy(highlightAlpha = it))
        }
        StudioSlider("Elevation Shadow", style.shadowDp, 0f..28f, "${style.shadowDp.roundToInt()} dp") {
            onUpdateStyle(style.copy(shadowDp = it))
        }
    }

    StudioSectionCard("ICONS, TYPOGRAPHY & INDICATOR") {
        StudioSlider("Icon Size", style.iconSizeDp, 18f..36f, "${style.iconSizeDp.roundToInt()} dp") {
            onUpdateStyle(style.copy(iconSizeDp = it))
        }
        StudioSlider("Text Size", style.textSizeSp, 10f..17f, "${String.format("%.1f", style.textSizeSp)} sp") {
            onUpdateStyle(style.copy(textSizeSp = it))
        }
        Text("Text Color", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        val textSwatches = listOf(0xFFFFFFFFL, 0xFF0F172AL, 0xFF38BDF8L, 0xFFA5F3FCL, 0xFFFDE68AL)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            textSwatches.forEach { argb ->
                val sel = style.textColorArgb == argb
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(argb.toInt()))
                        .border(if (sel) 2.2.dp else 1.dp, if (sel) Color(0xFF38BDF8) else Color.White.copy(0.35f), CircleShape)
                        .clickable { onUpdateStyle(style.copy(textColorArgb = argb)) }
                )
            }
        }
        Text("Activity Indicator Style", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BarActivityIndicatorStyle.entries.forEach { ind ->
                StudioChoiceChip(label = ind.label, selected = style.indicatorStyle == ind) {
                    onUpdateStyle(style.copy(indicatorStyle = ind))
                }
            }
        }
        StudioActionResetRow("Reset Appearance", onReset)
    }
}

@Composable
internal fun BarStudioAnimationsTab(
    animConfig: DynamicBarAnimationConfig,
    onSaveSpec: (BarTransitionType, BarTransitionSpec) -> Unit,
    onPreviewType: (BarTransitionType) -> Unit,
    onResetAll: () -> Unit
) {
    var selectedType by remember { mutableStateOf(BarTransitionType.OPENING) }
    val curSpec = animConfig.specFor(selectedType)

    StudioSectionCard("12 INDEPENDENT TRANSITION CHANNELS") {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BarTransitionType.entries.forEach { type ->
                val spec = animConfig.specFor(type)
                StudioChoiceChip(
                    label = if (spec.enabled) type.title else "${type.title} (Off)",
                    selected = selectedType == type,
                    modifier = Modifier.testTag("bar_anim_type_${type.name.lowercase()}")
                ) {
                    selectedType = type
                }
            }
        }
        Text(
            text = "${selectedType.title}: ${selectedType.description}",
            color = Color(0xFF94A3B8),
            fontSize = 11.5.sp
        )
    }

    StudioSectionCard("CHANNEL CONTROLS: ${selectedType.title.uppercase()}") {
        StudioSwitchRow("Enable Transition", "Toggle ${selectedType.title} animation", curSpec.enabled) {
            onSaveSpec(selectedType, curSpec.copy(enabled = it))
        }
        StudioSlider(
            label = "Speed / Duration",
            value = curSpec.speedMultiplier,
            range = 0.4f..2.2f,
            valueText = "${String.format("%.2f", curSpec.speedMultiplier)}x (${curSpec.effectiveDurationMs(280, false)}ms)"
        ) {
            onSaveSpec(selectedType, curSpec.copy(speedMultiplier = it))
        }
        StudioSlider(
            label = "Spring Bounce / Intensity",
            value = curSpec.intensity,
            range = 0.2f..1.8f,
            valueText = "${String.format("%.2f", curSpec.intensity)}x"
        ) {
            onSaveSpec(selectedType, curSpec.copy(intensity = it))
        }
        Text("Easing / Spring Curve", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BarAnimCurve.entries.forEach { curve ->
                StudioChoiceChip(label = curve.label, selected = curSpec.curve == curve) {
                    onSaveSpec(selectedType, curSpec.copy(curve = curve))
                }
            }
        }
        StudioSwitchRow("Respect Reduced Motion", "Simplify motion when system reduce motion is active", curSpec.respectReducedMotion) {
            onSaveSpec(selectedType, curSpec.copy(respectReducedMotion = it))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF0284C7))
                    .clickable { onPreviewType(selectedType) }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
                    .testTag("bar_anim_test_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.PlayArrow, "Preview", tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("Preview ${selectedType.title}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            StudioActionResetRow("Reset All 12", onResetAll)
        }
    }
}

@Composable
internal fun BarStudioActivitiesTab(
    ctx: Context,
    prefsVer: Int,
    rules: Map<BarKind, DynamicBarActivityRule>,
    onSaveRule: (BarKind, DynamicBarActivityRule) -> Unit,
    onResetRules: () -> Unit
) {
    var selectedKind by remember { mutableStateOf(BarKind.MEDIA) }
    val curRule = rules[selectedKind] ?: BarActivityRulePrefs.defaultRule(selectedKind)

    StudioSectionCard("PER-ACTIVITY RULES") {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BarKind.entries.forEach { kind ->
                val vis = rules[kind]?.visible != false
                StudioChoiceChip(
                    label = if (vis) kind.name else "${kind.name} (Off)",
                    selected = selectedKind == kind,
                    modifier = Modifier.testTag("bar_rule_kind_${kind.name.lowercase()}")
                ) {
                    selectedKind = kind
                }
            }
        }
        StudioSwitchRow("Show ${selectedKind.name} Activities", "Allow this category on Dynamic Bar", curRule.visible) {
            onSaveRule(selectedKind, curRule.copy(visible = it))
        }
        Text("Default Presentation", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BarActivityPresentation.entries.forEach { pres ->
                StudioChoiceChip(label = pres.label, selected = curRule.presentation == pres) {
                    onSaveRule(selectedKind, curRule.copy(presentation = pres))
                }
            }
        }
        StudioActionCyclingRow("On Tap", curRule.tapAction.label) {
            val next = BarGestureAction.entries[(curRule.tapAction.ordinal + 1) % BarGestureAction.entries.size]
            onSaveRule(selectedKind, curRule.copy(tapAction = next))
        }
        StudioActionCyclingRow("On Long Press", curRule.longPressAction.label) {
            val next = BarGestureAction.entries[(curRule.longPressAction.ordinal + 1) % BarGestureAction.entries.size]
            onSaveRule(selectedKind, curRule.copy(longPressAction = next))
        }
        StudioActionCyclingRow("On Swipe Up", curRule.swipeAction.label) {
            val next = BarGestureAction.entries[(curRule.swipeAction.ordinal + 1) % BarGestureAction.entries.size]
            onSaveRule(selectedKind, curRule.copy(swipeAction = next))
        }
        StudioActionResetRow("Reset Activity Rules", onResetRules)
    }

    StudioSectionCard("ACTIVE TASK SOURCES") {
        DynamicBarController.allSourceMetadata.forEach { (srcKey, label) ->
            val on = remember(prefsVer, srcKey) { DynamicBarPrefs.isSourceEnabled(ctx, srcKey, true) }
            StudioSwitchRow(label, null, on) {
                DynamicBarPrefs.setSourceEnabled(ctx, srcKey, it)
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun StudioChoiceChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) Color(0xFF0284C7).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f))
            .border(0.8.dp, if (selected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StudioSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = Color(0xFF38BDF8), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFF38BDF8),
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            )
        )
    }
}

@Composable
private fun StudioSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF0284C7)
            )
        )
    }
}

@Composable
private fun StudioActionCyclingRow(
    title: String,
    valueLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Text(valueLabel, color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StudioActionResetRow(
    label: String,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onReset)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(Icons.Rounded.Refresh, label, tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
        Text(label, color = Color(0xFFE2E8F0), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}
