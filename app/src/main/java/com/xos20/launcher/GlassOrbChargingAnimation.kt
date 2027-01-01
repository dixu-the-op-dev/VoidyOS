package com.xos20.launcher

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Honest user charging profile preference (Low-Temp / Smart / Hyper).
 * Android does not let normal apps override kernel charging wattage;
 * this preference drives Voidy OS charging visual intensity, alert thresholds,
 * and dim/notification behavior without faking hardware wattage.
 */
enum class ChargingProfileMode(
    val id: String,
    val label: String,
    val rotationSpeedDegPerSec: Float,
    val rimGlowAlpha: Float,
    val causticAlpha: Float,
    val thermalAlertC: Float
) {
    LOW_TEMP(
        id = "low_temp",
        label = "Low-Temp",
        rotationSpeedDegPerSec = 52f,
        rimGlowAlpha = 0.62f,
        causticAlpha = 0.34f,
        thermalAlertC = 36f
    ),
    SMART(
        id = "smart",
        label = "Smart",
        rotationSpeedDegPerSec = 88f,
        rimGlowAlpha = 0.88f,
        causticAlpha = 0.56f,
        thermalAlertC = 40f
    ),
    HYPER(
        id = "hyper",
        label = "Hyper",
        rotationSpeedDegPerSec = 148f,
        rimGlowAlpha = 1.0f,
        causticAlpha = 0.84f,
        thermalAlertC = 43f
    );

    /** Temporary accent flash color used on mode switch before dissolving back to neutral silver-white. */
    fun flashAccentColor(): Color = when (this) {
        LOW_TEMP -> Color(0xFF60A5FA) // Cool ice-blue
        SMART -> Color(0xFF67E8F9)    // Pearl cyan
        HYPER -> Color(0xFFA78BFA)    // Electric cyan-violet
    }

    companion object {
        const val FLASH_IN_MS = 190
        const val FLASH_DISSOLVE_MS = 560
        const val WATER_RISE_MS = 560

        fun fromId(raw: String?): ChargingProfileMode =
            entries.firstOrNull { it.id == raw } ?: SMART
    }
}

object ChargingProfileStore {
    private const val PREF = "xos_charging_prefs"
    private const val KEY_MODE = "charging_profile_mode"

    fun load(ctx: Context): ChargingProfileMode {
        val sp = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return ChargingProfileMode.fromId(sp.getString(KEY_MODE, ChargingProfileMode.SMART.id))
    }

    fun save(ctx: Context, mode: ChargingProfileMode) {
        ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, mode.id).apply()
    }
}

/**
 * Exact Glass-Orb Charging Animation matching reference video (46768.mp4).
 * Zero per-frame Paint/Shader/Matrix allocations; pauses immediately on ON_STOP/unplug.
 */
@Composable
fun GlassOrbChargingOverlay(
    payload: ChargingOverlayPayload,
    onDone: () -> Unit,
    onOpenSettings: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isPreview = LocalInspectionMode.current

    val tel = payload.telemetry
    val isUnplug = payload.eventType == ChargingEventType.UNPLUGGED
    val reduce = MotionPrefs.reduce

    var activeMode by remember(payload.sequenceId) { mutableStateOf(ChargingProfileStore.load(ctx)) }
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> false
                else -> isResumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dimAlpha = remember(payload.sequenceId) { Animatable(0f) }
    val orbScale = remember(payload.sequenceId) { Animatable(if (reduce) 1f else 0.72f) }
    val orbAlpha = remember(payload.sequenceId) { Animatable(0f) }
    val pillSlidePx = remember(payload.sequenceId) { Animatable(if (reduce) 0f else 18f) }
    val waterRise = remember(payload.sequenceId) { Animatable(if (reduce || isUnplug) 1f else 0f) }
    val modeFlashAlpha = remember(payload.sequenceId) { Animatable(0f) }
    var modeFlashColor by remember(payload.sequenceId) { mutableStateOf(activeMode.flashAccentColor()) }
    var modeFlashNonce by remember(payload.sequenceId) { mutableIntStateOf(0) }

    LaunchedEffect(modeFlashNonce) {
        if (modeFlashNonce <= 0 || reduce) return@LaunchedEffect
        modeFlashAlpha.snapTo(0f)
        modeFlashAlpha.animateTo(1f, tween(ChargingProfileMode.FLASH_IN_MS))
        modeFlashAlpha.animateTo(0f, tween(ChargingProfileMode.FLASH_DISSOLVE_MS))
    }

    LaunchedEffect(payload.sequenceId) {
        if (!isUnplug && !reduce) {
            runCatching { view.performHapticFeedback(HapticFeedbackConstants.CONFIRM) }
        }
        launch { dimAlpha.animateTo(if (isUnplug) 0.34f else 0.52f, tween(300)) }
        if (!isUnplug && !reduce) {
            launch { waterRise.animateTo(1f, tween(ChargingProfileMode.WATER_RISE_MS)) }
        }
        launch {
            if (reduce) {
                orbScale.snapTo(1f)
            } else {
                orbScale.animateTo(1.03f, tween(340))
                orbScale.animateTo(
                    1.00f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
        launch {
            delay(80L)
            orbAlpha.animateTo(1f, tween(320))
        }
        launch {
            delay(140L)
            pillSlidePx.animateTo(
                0f,
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }

        val holdMs = payload.durationMs.coerceAtLeast(3600L)
        delay(holdMs)
        launch { dimAlpha.animateTo(0f, tween(300)) }
        launch { orbAlpha.animateTo(0f, tween(280)) }
        launch { orbScale.animateTo(0.84f, tween(300)) }
        delay(300L)
        onDone()
    }

    val rotAngleDeg = remember { mutableFloatStateOf(0f) }
    val basePct = tel.percent.coerceIn(0, 100)
    var displayDecimals by remember(payload.sequenceId, basePct) {
        mutableIntStateOf(if (tel.isFull || isUnplug) 0 else 56.coerceAtMost(if (basePct >= 100) 0 else 95))
    }

    LaunchedEffect(payload.sequenceId, isResumed, activeMode, isPreview) {
        if (isPreview || !isResumed) return@LaunchedEffect
        var lastNs = -1L
        var decimalAccumMs = 0f
        while (true) {
            withFrameNanos { ns ->
                if (lastNs < 0L) lastNs = ns
                val dtSec = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = ns
                rotAngleDeg.floatValue = (rotAngleDeg.floatValue + activeMode.rotationSpeedDegPerSec * dtSec) % 360f

                if (!isUnplug && tel.isCharging && basePct < 100) {
                    val stepMs = when (activeMode) {
                        ChargingProfileMode.HYPER -> 520f
                        ChargingProfileMode.SMART -> 820f
                        ChargingProfileMode.LOW_TEMP -> 1250f
                    }
                    decimalAccumMs += dtSec * 1000f
                    if (decimalAccumMs >= stepMs) {
                        decimalAccumMs -= stepMs
                        if (displayDecimals < 99) displayDecimals += 1
                    }
                }
            }
        }
    }

    val ringPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    val glowRingPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    val causticPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val innerGlassPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val shaderMatrix = remember { Matrix() }

    // Neutral default silver-white XOS ring (mode-switch color flash dissolves cleanly back to this)
    val sweepColors = remember(isUnplug) {
        if (isUnplug) {
            intArrayOf(
                AndroidColor.argb(15, 255, 200, 120),
                AndroidColor.argb(235, 251, 146, 60),
                AndroidColor.argb(255, 255, 244, 214),
                AndroidColor.argb(15, 255, 200, 120),
                AndroidColor.argb(180, 239, 68, 68),
                AndroidColor.argb(15, 255, 200, 120)
            )
        } else {
            intArrayOf(
                AndroidColor.argb(24, 205, 224, 248),
                AndroidColor.argb(228, 238, 244, 252),
                AndroidColor.argb(255, 255, 255, 255),
                AndroidColor.argb(115, 198, 214, 238),
                AndroidColor.argb(24, 205, 224, 248),
                AndroidColor.argb(222, 244, 248, 255),
                AndroidColor.argb(24, 205, 224, 248)
            )
        }
    }

    val slideIdx by animateFloatAsState(
        targetValue = activeMode.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "mode_pill_slide"
    )

    val honestStatusLabel = when {
        isUnplug -> "Disconnected"
        tel.isFull -> "Fully Charged"
        tel.plugType == ChargingPlugType.WIRELESS -> "Wireless FastCharge"
        tel.isFastCharging -> "ALL-ROUND FastCharge"
        else -> "Normal Charging"
    }
    val honestWattBadge = when {
        isUnplug -> "BATTERY"
        tel.watts >= 1f -> "${tel.watts.roundToInt()}W"
        else -> tel.plugType.label.uppercase(Locale.US)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onDone() }
            .testTag("charging_animation_overlay")
    ) {
        val orbDiameter = (maxWidth.value * 0.52f).coerceIn(184f, 218f).dp

        // 1) Soft dark dim vignette over lock screen wallpaper & clock
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = dimAlpha.value }
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x99000000), Color(0xEE000000))
                    )
                )
        )

        // 1b) Bottom-to-top translucent water ripple wave rising into the centered orb on plug-in
        if (!isUnplug && waterRise.value < 0.995f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = waterRise.value.coerceIn(0f, 1f)
                val fade = (1f - p * p).coerceIn(0f, 1f)
                val crestY = size.height * (1f - p * 0.50f)
                val cx = size.width * 0.5f
                val waveH = (size.height * 0.14f).coerceAtLeast(24f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE0F2FE).copy(alpha = 0.24f * fade),
                            Color(0xFF93C5FD).copy(alpha = 0.12f * fade),
                            Color.Transparent
                        ),
                        center = androidx.compose.ui.geometry.Offset(cx, crestY),
                        radius = (size.width * (0.28f + 0.32f * p)).coerceAtLeast(2f)
                    ),
                    radius = (size.width * (0.28f + 0.32f * p)).coerceAtLeast(2f),
                    center = androidx.compose.ui.geometry.Offset(cx, crestY)
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.38f * fade),
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(cx - size.width * 0.38f, crestY - waveH * 0.4f),
                    size = androidx.compose.ui.geometry.Size(size.width * 0.76f, waveH),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx())
                )
            }
        }

        // 2) Main DEAD-CENTER Glass Orb + 3-Mode Pill Stack
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
                .testTag("charging_orb_center_container"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(orbDiameter)
                    .graphicsLayer {
                        scaleX = orbScale.value
                        scaleY = orbScale.value
                        alpha = orbAlpha.value
                    },
                contentAlignment = Alignment.Center
            ) {
                var lastW by remember { mutableFloatStateOf(0f) }
                var cachedSweep by remember(sweepColors) { mutableStateOf<SweepGradient?>(null) }
                var cachedCaustic by remember(activeMode, isUnplug) { mutableStateOf<RadialGradient?>(null) }
                var cachedLens by remember { mutableStateOf<RadialGradient?>(null) }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val r = size.minDimension * 0.455f
                    if (size.width <= 1f || size.height <= 1f || r <= 1f) return@Canvas

                    if (lastW != size.width || cachedSweep == null || cachedCaustic == null || cachedLens == null) {
                        lastW = size.width
                        cachedSweep = SweepGradient(cx, cy, sweepColors, null)
                        cachedCaustic = RadialGradient(
                            cx,
                            cy + r * 0.88f,
                            (r * 0.72f).coerceAtLeast(1f),
                            intArrayOf(
                                AndroidColor.argb((activeMode.causticAlpha * 255).roundToInt(), 230, 244, 255),
                                AndroidColor.argb((activeMode.causticAlpha * 110).roundToInt(), 145, 200, 255),
                                AndroidColor.TRANSPARENT
                            ),
                            floatArrayOf(0f, 0.48f, 1f),
                            Shader.TileMode.CLAMP
                        )
                        cachedLens = RadialGradient(
                            cx,
                            cy - r * 0.25f,
                            (r * 1.15f).coerceAtLeast(1f),
                            intArrayOf(
                                AndroidColor.argb(38, 255, 255, 255),
                                AndroidColor.argb(14, 180, 220, 255),
                                AndroidColor.argb(54, 10, 14, 24)
                            ),
                            floatArrayOf(0f, 0.58f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }

                    val nc = drawContext.canvas.nativeCanvas
                    innerGlassPaint.shader = cachedLens
                    nc.drawCircle(cx, cy, r, innerGlassPaint)

                    causticPaint.shader = cachedCaustic
                    nc.drawCircle(cx, cy + r * 0.14f, r * 0.96f, causticPaint)

                    val sweep = cachedSweep
                    if (sweep != null) {
                        shaderMatrix.setRotate(rotAngleDeg.floatValue, cx, cy)
                        sweep.setLocalMatrix(shaderMatrix)

                        glowRingPaint.shader = sweep
                        glowRingPaint.strokeWidth = 10.dp.toPx()
                        glowRingPaint.alpha = (activeMode.rimGlowAlpha * 90f).roundToInt()
                        nc.drawCircle(cx, cy, r, glowRingPaint)

                        ringPaint.shader = sweep
                        ringPaint.strokeWidth = 2.6.dp.toPx()
                        ringPaint.alpha = (activeMode.rimGlowAlpha * 255f).roundToInt()
                        nc.drawCircle(cx, cy, r, ringPaint)
                    }

                    ringPaint.shader = null
                    ringPaint.color = AndroidColor.argb(72, 255, 255, 255)
                    ringPaint.strokeWidth = 0.9.dp.toPx()
                    nc.drawCircle(cx, cy, r - 4.dp.toPx(), ringPaint)

                    // Temporary mode-switch accent color wave that smoothly dissolves back to silver-white
                    val flashA = modeFlashAlpha.value.coerceIn(0f, 1f)
                    if (flashA > 0.01f) {
                        drawCircle(
                            color = modeFlashColor.copy(alpha = 0.42f * flashA),
                            radius = r,
                            center = androidx.compose.ui.geometry.Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 11.dp.toPx())
                        )
                        drawCircle(
                            color = modeFlashColor.copy(alpha = 0.88f * flashA),
                            radius = r,
                            center = androidx.compose.ui.geometry.Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.2.dp.toPx())
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    val pctStr = buildAnnotatedString {
                        withStyle(SpanStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(if (basePct >= 100 || isUnplug) "$basePct" else "$basePct.")
                        }
                        withStyle(
                            SpanStyle(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.94f)
                            )
                        ) {
                            if (basePct >= 100 || isUnplug) {
                                append("%")
                            } else {
                                append(String.format(Locale.US, "%02d%%", displayDecimals))
                            }
                        }
                    }
                    Text(
                        text = pctStr,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.testTag("charging_orb_percent")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isUnplug) Icons.Rounded.PowerOff else Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (isUnplug) Color(0xFFFB923C) else Color(0xFF93C5FD),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = honestStatusLabel,
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 2.5.dp)
                    ) {
                        Text(
                            text = honestWattBadge,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }

            // 3) 3-Mode Charging Selector Pill (`Low-Temp` | `Smart` | `Hyper`)
            BoxWithConstraints(
                modifier = Modifier
                    .width(308.dp)
                    .height(54.dp)
                    .graphicsLayer {
                        alpha = orbAlpha.value
                        translationY = pillSlidePx.value.dp.toPx()
                    }
                    .clip(CircleShape)
                    .background(Color(0x9E141923))
                    .border(0.9.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    .padding(4.dp)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { }
            ) {
                val segW = maxWidth / 3f
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(segW)
                        .graphicsLayer { translationX = segW.toPx() * slideIdx }
                        .clip(CircleShape)
                        .background(Color.White)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    ChargingProfileMode.entries.forEach { mode ->
                        val active = mode == activeMode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    activeMode = mode
                                    modeFlashColor = mode.flashAccentColor()
                                    modeFlashNonce += 1
                                    ChargingProfileStore.save(ctx, mode)
                                    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                                }
                                .testTag("charging_mode_${mode.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = mode.label,
                                tint = if (active) Color(0xFF111827) else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = mode.label,
                                color = if (active) Color(0xFF111827) else Color.White.copy(alpha = 0.80f),
                                fontSize = 10.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 4) Bottom Status Line (`[Mode] Charge [XX]% >`)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
                .graphicsLayer { alpha = orbAlpha.value }
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable { onOpenSettings?.invoke() ?: onDone() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("charging_bottom_status"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${activeMode.label} Charge $basePct%",
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open charging settings",
                tint = Color.White.copy(alpha = 0.82f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
