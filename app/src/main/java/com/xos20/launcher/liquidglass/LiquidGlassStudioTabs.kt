package com.xos20.launcher.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.iosapps.IosAppPalette
import com.xos20.launcher.iosapps.IosLiquidGlassSlider
import com.xos20.launcher.iosapps.IosLiquidGlassSwitch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val STUDIO_TINT_SWATCHES = listOf(
    "Pure Frost" to Color.White,
    "Smoky Dark" to Color(0xFF1C1C1E),
    "Island Black" to Color(0xFF000000),
    "iOS Blue" to IosAppPalette.SystemBlue,
    "Pixel Iris" to IosAppPalette.PixelIris,
    "Violet" to Color(0xFF7C3AED),
    "Emerald" to Color(0xFF34C759),
    "Amber" to Color(0xFFFF9500),
    "Rose" to Color(0xFFFF2D55)
)

@Composable
fun NumericParamSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String = "",
    decimals: Int = 1,
    accent: Color = IosAppPalette.SystemBlue,
    onValueChange: (Float) -> Unit
) {
    var textValue by remember(value, label) {
        mutableStateOf(
            if (decimals == 0) value.roundToInt().toString()
            else String.format(Locale.US, "%.${decimals}f", value)
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = textValue,
                    onValueChange = { raw ->
                        textValue = raw
                        raw.toFloatOrNull()?.let { parsed ->
                            onValueChange(parsed.coerceIn(range.start, range.endInclusive))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        color = accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End
                    ),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier.width(46.dp)
                )
                if (unit.isNotEmpty()) {
                    Text(
                        text = unit,
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
            }
        }
        IosLiquidGlassSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            accentColor = accent,
            darkSurface = true
        )
    }
}

@Composable
fun StudioSlotsTab(
    selectedSlot: GlassSlot,
    onSelectSlot: (GlassSlot) -> Unit,
    draftSlots: Map<GlassSlot, LiquidGlassConfig>,
    appearanceMode: Int,
    scheduleEnabled: Boolean,
    dayStartHour: Int,
    nightStartHour: Int,
    onChangeAppearanceMode: (Int, Boolean, Int, Int) -> Unit,
    reduceTransparency: Boolean,
    increaseContrast: Boolean,
    thinWhiteRim: Boolean,
    onToggleReduceTransparency: (Boolean) -> Unit,
    onToggleIncreaseContrast: (Boolean) -> Unit,
    onToggleThinWhiteRim: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Surface Slots (10 Independent)",
            color = Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Tap any preview object above or pick a slot below to edit its optics independently.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 11.sp
        )

        // 3x3 Slot Selector Grid
        GlassSlot.entries.chunked(3).forEach { rowSlots ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowSlots.forEach { slot ->
                    val active = slot == selectedSlot
                    val cfg = draftSlots[slot] ?: slot.defaultConfig()
                    val count = LiquidGlassManager.estimatedSurfaceCountForSlot(slot)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) IosAppPalette.SystemBlue.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
                            .border(
                                1.dp,
                                if (active) IosAppPalette.SystemBlue else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectSlot(slot) }
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                            .testTag("studio_slot_${slot.name}"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = slot.label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${cfg.blurDp.roundToInt()}dp • $count surf.",
                            color = if (active) Color(0xFF93C5FD) else Color.White.copy(alpha = 0.58f),
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

        Text("Light & Dark Looks + Schedule", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Auto", 1 to "Light Look", 2 to "Dark Look").forEach { (idx, lbl) ->
                val sel = appearanceMode == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) IosAppPalette.SystemBlue else Color.White.copy(alpha = 0.08f))
                        .border(1.dp, if (sel) Color.White.copy(0.32f) else Color.White.copy(0.14f), RoundedCornerShape(12.dp))
                        .clickable { onChangeAppearanceMode(idx, scheduleEnabled, dayStartHour, nightStartHour) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, color = Color.White, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Day / Night Schedule", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Text("Switch between Light (${dayStartHour}:00) & Dark (${nightStartHour}:00)", color = Color.White.copy(0.6f), fontSize = 10.5.sp)
            }
            IosLiquidGlassSwitch(
                checked = scheduleEnabled,
                onCheckedChange = { onChangeAppearanceMode(appearanceMode, it, dayStartHour, nightStartHour) },
                darkSurface = true
            )
        }
        if (scheduleEnabled) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    NumericParamSlider("Day Start", dayStartHour.toFloat(), 4f..11f, "h", 0) {
                        onChangeAppearanceMode(appearanceMode, true, it.roundToInt(), nightStartHour)
                    }
                }
                Column(Modifier.weight(1f)) {
                    NumericParamSlider("Night Start", nightStartHour.toFloat(), 16f..23f, "h", 0) {
                        onChangeAppearanceMode(appearanceMode, true, dayStartHour, it.roundToInt())
                    }
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

        Text("Accessibility & Rim", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        StudioSwitchRow(
            title = "Reduce Transparency",
            subtitle = "Turn all glass surfaces clean & solid while keeping layout",
            checked = reduceTransparency,
            testTag = "studio_reduce_transparency_switch",
            onCheckedChange = onToggleReduceTransparency
        )
        StudioSwitchRow(
            title = "Increase Contrast",
            subtitle = "Stronger border outlines & surface separation",
            checked = increaseContrast,
            testTag = "studio_increase_contrast_switch",
            onCheckedChange = onToggleIncreaseContrast
        )
        StudioSwitchRow(
            title = "Thin White Rim Outline",
            subtitle = "Razor highlight border around liquid glass shapes",
            checked = thinWhiteRim,
            testTag = "studio_thin_rim_switch",
            onCheckedChange = onToggleThinWhiteRim
        )
    }
}

@Composable
fun StudioMaterialTab(
    config: LiquidGlassConfig,
    selectedPresetIndex: Int,
    onSelectPreset: (Int) -> Unit,
    onUpdateConfig: (LiquidGlassConfig) -> Unit
) {
    val tintHsv = remember(config.tint) {
        FloatArray(3).also {
            android.graphics.Color.colorToHSV(
                android.graphics.Color.rgb(
                    (config.tint.red * 255).roundToInt(),
                    (config.tint.green * 255).roundToInt(),
                    (config.tint.blue * 255).roundToInt()
                ),
                it
            )
        }
    }
    var hue by remember(config.tint) { mutableFloatStateOf(tintHsv[0]) }
    var hsvSat by remember(config.tint) { mutableFloatStateOf(tintHsv[1]) }
    var hsvVal by remember(config.tint) { mutableFloatStateOf(tintHsv[2]) }
    var editingBorderTint by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Preset Material Base", color = Color.White.copy(0.8f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassPresets.all.forEachIndexed { idx, (name, _) ->
                val sel = idx == selectedPresetIndex
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sel) IosAppPalette.SystemBlue else Color.White.copy(0.08f))
                        .border(1.dp, if (sel) Color.White.copy(0.4f) else Color.White.copy(0.14f), CircleShape)
                        .clickable { onSelectPreset(idx) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        if (idx == LiquidGlassPresets.DEFAULT_PRESET_INDEX) "$name (Default)" else name,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        NumericParamSlider("Optical Intensity", config.intensity, 0.25f..1.85f, "x", 2) {
            onUpdateConfig(config.copy(intensity = it))
        }
        NumericParamSlider("Blur Radius", config.blurDp, 0f..40f, "dp", 1) {
            onUpdateConfig(config.copy(blurDp = it))
        }
        NumericParamSlider("Refraction Strength", config.strengthDp, 0f..48f, "dp", 1) {
            onUpdateConfig(config.copy(strengthDp = it))
        }
        NumericParamSlider("Rim Bevel Width", config.bevelDp, 0f..40f, "dp", 1) {
            onUpdateConfig(config.copy(bevelDp = it))
        }
        NumericParamSlider("Dispersion (Chroma)", config.chroma, 0f..0.40f, "", 2) {
            onUpdateConfig(config.copy(chroma = it))
        }
        NumericParamSlider("Backdrop Saturation", config.saturation, 0.5f..2.2f, "x", 2) {
            onUpdateConfig(config.copy(saturation = it))
        }
        NumericParamSlider("Backdrop Contrast", config.contrast, 0.7f..1.6f, "x", 2) {
            onUpdateConfig(config.copy(contrast = it))
        }
        NumericParamSlider("Surface Brightness", config.brightness, 0.6f..1.5f, "x", 2) {
            onUpdateConfig(config.copy(brightness = it))
        }
        NumericParamSlider("Material Opacity", config.opacity, 0.15f..1.0f, "", 2) {
            onUpdateConfig(config.copy(opacity = it))
        }
        NumericParamSlider(
            label = if (config.cornerRadiusDp < 0f) "Corner Radius (Auto)" else "Corner Radius Override",
            value = if (config.cornerRadiusDp < 0f) 24f else config.cornerRadiusDp,
            range = 0f..48f,
            unit = "dp",
            decimals = 0
        ) {
            onUpdateConfig(config.copy(cornerRadiusDp = it))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                "Use Auto Corner Radius",
                color = Color(0xFF93C5FD),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onUpdateConfig(config.copy(cornerRadiusDp = -1f)) }
            )
        }
        NumericParamSlider("Optical Thickness", config.thicknessDp, 0.3f..3.0f, "x", 2) {
            onUpdateConfig(config.copy(thicknessDp = it))
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Material Tint", true to "Border Tint").forEach { (isBorder, lbl) ->
                val sel = editingBorderTint == isBorder
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) IosAppPalette.SystemBlue.copy(0.28f) else Color.White.copy(0.07f))
                        .border(1.dp, if (sel) IosAppPalette.SystemBlue else Color.White.copy(0.14f), RoundedCornerShape(10.dp))
                        .clickable { editingBorderTint = isBorder }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Swatch strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            STUDIO_TINT_SWATCHES.forEach { (label, col) ->
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(1.5.dp, Color.White.copy(0.65f), CircleShape)
                        .clickable {
                            if (editingBorderTint) {
                                onUpdateConfig(config.copy(borderTint = col))
                            } else {
                                onUpdateConfig(config.copy(tint = col.copy(alpha = config.tint.alpha)))
                            }
                        }
                )
            }
        }

        if (!editingBorderTint) {
            NumericParamSlider("Hue", hue, 0f..360f, "°", 0) { h ->
                hue = h
                val col = Color.hsv(h, hsvSat.coerceIn(0f, 1f), hsvVal.coerceIn(0f, 1f))
                onUpdateConfig(config.copy(tint = col.copy(alpha = config.tint.alpha)))
            }
            NumericParamSlider("Tint Vividness", hsvSat, 0f..1f, "", 2) { s ->
                hsvSat = s
                val col = Color.hsv(hue.coerceIn(0f, 360f), s, hsvVal.coerceIn(0f, 1f))
                onUpdateConfig(config.copy(tint = col.copy(alpha = config.tint.alpha)))
            }
            NumericParamSlider("Tint Brightness", hsvVal, 0f..1f, "", 2) { v ->
                hsvVal = v
                val col = Color.hsv(hue.coerceIn(0f, 360f), hsvSat.coerceIn(0f, 1f), v)
                onUpdateConfig(config.copy(tint = col.copy(alpha = config.tint.alpha)))
            }
            NumericParamSlider("Tint Alpha", config.tint.alpha, 0f..0.92f, "", 2) { a ->
                onUpdateConfig(config.copy(tint = config.tint.copy(alpha = a)))
            }
        } else {
            val bHsv = remember(config.borderTint) {
                FloatArray(3).also {
                    android.graphics.Color.colorToHSV(
                        android.graphics.Color.rgb(
                            (config.borderTint.red * 255).roundToInt(),
                            (config.borderTint.green * 255).roundToInt(),
                            (config.borderTint.blue * 255).roundToInt()
                        ),
                        it
                    )
                }
            }
            NumericParamSlider("Border Hue", bHsv[0], 0f..360f, "°", 0) { h ->
                onUpdateConfig(config.copy(borderTint = Color.hsv(h, bHsv[1].coerceAtLeast(0.0f), bHsv[2].coerceAtLeast(0.5f))))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "Reset Border to Pure White",
                    color = Color(0xFF93C5FD),
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { onUpdateConfig(config.copy(borderTint = Color.White)) }
                )
            }
        }

        StudioSwitchRow(
            title = "Adaptive Backdrop Tint",
            subtitle = "Automatically adapts contrast & tint to wallpaper brightness",
            checked = config.adaptive,
            onCheckedChange = { onUpdateConfig(config.copy(adaptive = it)) }
        )
        StudioSwitchRow(
            title = "Dark Glass Material",
            subtitle = "Uses dark smoky translucent base & bright ink contrast",
            checked = config.dark,
            onCheckedChange = { onUpdateConfig(config.copy(dark = it)) }
        )
    }
}

@Composable
fun StudioLightTab(
    config: LiquidGlassConfig,
    onUpdateConfig: (LiquidGlassConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Light Direction & Specular", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LightDirectionDial(
                angleDeg = config.lightAngleDeg,
                onAngleChange = { deg -> onUpdateConfig(config.copy(lightAngleDeg = deg)) }
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Light Angle: ${config.lightAngleDeg.roundToInt()}°",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Drag the orb to rotate the rim highlight & specular bloom across your glass surfaces.",
                    color = Color.White.copy(alpha = 0.66f),
                    fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(315f to "TL", 45f to "TR", 225f to "BL").forEach { (deg, lbl) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { onUpdateConfig(config.copy(lightAngleDeg = deg)) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(lbl, color = Color(0xFF93C5FD), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        NumericParamSlider("Light Angle", config.lightAngleDeg, 0f..360f, "°", 0) {
            onUpdateConfig(config.copy(lightAngleDeg = it))
        }
        NumericParamSlider("Rim Width", config.rimDp, 0.3f..3.5f, "dp", 2) {
            onUpdateConfig(config.copy(rimDp = it))
        }
        NumericParamSlider("Rim Strength", config.rimAlpha, 0f..1.0f, "", 2) {
            onUpdateConfig(config.copy(rimAlpha = it))
        }
        NumericParamSlider("Border Brightness", config.borderBrightness, 0.4f..1.6f, "x", 2) {
            onUpdateConfig(config.copy(borderBrightness = it))
        }
        NumericParamSlider("Specular Bloom", config.specAlpha, 0f..1.0f, "", 2) {
            onUpdateConfig(config.copy(specAlpha = it))
        }
        NumericParamSlider("Inner Shadow", config.innerShadow, 0f..0.40f, "", 3) {
            onUpdateConfig(config.copy(innerShadow = it))
        }
        NumericParamSlider("Bottom Edge Shade", config.bottomShade, 0f..0.40f, "", 3) {
            onUpdateConfig(config.copy(bottomShade = it))
        }
        NumericParamSlider("Outer Shadow Elevation", config.shadowDp, 0f..28f, "dp", 1) {
            onUpdateConfig(config.copy(shadowDp = it))
        }
        NumericParamSlider("Outer Shadow Alpha", config.shadowAlpha, 0f..0.60f, "", 2) {
            onUpdateConfig(config.copy(shadowAlpha = it))
        }
        NumericParamSlider("Fluid Caustic Intensity", config.fluid, 0f..0.30f, "", 3) {
            onUpdateConfig(config.copy(fluid = it))
        }
        NumericParamSlider("Fluid Caustic Speed", config.causticSpeed, 0.1f..3.0f, "x", 2) {
            onUpdateConfig(config.copy(causticSpeed = it))
        }
    }
}

@Composable
private fun LightDirectionDial(
    angleDeg: Float,
    onAngleChange: (Float) -> Unit
) {
    Box(
        modifier = Modifier
            .size(92.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val deg = ((atan2(pos.y - cy, pos.x - cx) * 180.0 / PI).toFloat() + 360f) % 360f
                    onAngleChange(deg)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val deg = ((atan2(change.position.y - cy, change.position.x - cx) * 180.0 / PI).toFloat() + 360f) % 360f
                    onAngleChange(deg)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = Color.White.copy(alpha = 0.16f), radius = r, style = Stroke(1.5.dp.toPx()))
            val rad = Math.toRadians(angleDeg.toDouble())
            val handle = Offset(
                center.x + (cos(rad) * (r * 0.85f)).toFloat(),
                center.y + (sin(rad) * (r * 0.85f)).toFloat()
            )
            drawLine(
                brush = Brush.linearGradient(listOf(IosAppPalette.SystemBlue, Color.White), start = center, end = handle),
                start = center,
                end = handle,
                strokeWidth = 2.dp.toPx()
            )
            drawCircle(color = IosAppPalette.SystemBlue, radius = 4.dp.toPx(), center = center)
            drawCircle(color = Color.White, radius = 7.dp.toPx(), center = handle)
            drawCircle(color = IosAppPalette.SystemBlue, radius = 4.dp.toPx(), center = handle)
        }
    }
}

@Composable
internal fun StudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String = "",
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.60f), fontSize = 10.5.sp)
        }
        IosLiquidGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            darkSurface = true
        )
    }
}
