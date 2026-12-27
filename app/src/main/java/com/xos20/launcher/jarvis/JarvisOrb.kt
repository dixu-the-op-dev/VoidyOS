package com.xos20.launcher.jarvis

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xos20.launcher.liquidglass.GlassQuality
import com.xos20.launcher.liquidglass.GlassRoot
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class JarvisOrbMotionState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ACTING,
    ERROR
}

fun resolveOrbMotionState(
    voiceState: JarvisVoiceState,
    activeSteps: List<JarvisStepChip> = emptyList(),
    hasError: Boolean = false
): JarvisOrbMotionState = when {
    hasError -> JarvisOrbMotionState.ERROR
    activeSteps.any { it.status == "running" } -> JarvisOrbMotionState.ACTING
    voiceState == JarvisVoiceState.SPEAKING -> JarvisOrbMotionState.SPEAKING
    voiceState == JarvisVoiceState.LISTENING -> JarvisOrbMotionState.LISTENING
    voiceState == JarvisVoiceState.THINKING || voiceState == JarvisVoiceState.TRANSCRIBING -> JarvisOrbMotionState.THINKING
    else -> JarvisOrbMotionState.IDLE
}

/**
 * Pure Kotlin 3D Fibonacci sphere & rasterized text-morph math with zero-allocation bucket projection.
 */
object JarvisOrbMath {
    const val ULTRA_PARTICLES = 1600
    const val BALANCED_PARTICLES = 900
    const val LITE_PARTICLES = 450

    fun adaptiveParticleCount(
        perfProfile: Int,
        adaptiveLevel: GlassQuality = GlassQuality.High
    ): Int {
        val fromProfile = when {
            perfProfile >= 3 -> ULTRA_PARTICLES
            perfProfile == 2 -> BALANCED_PARTICLES
            else -> LITE_PARTICLES
        }
        return when (adaptiveLevel) {
            GlassQuality.High -> fromProfile
            GlassQuality.Balanced -> minOf(fromProfile, BALANCED_PARTICLES)
            GlassQuality.Low -> LITE_PARTICLES
        }
    }

    /**
     * Generates [count] * 3 unit sphere coordinates (x, y, z) using a Fibonacci spiral lattice.
     */
    fun fibonacciSphere(count: Int): FloatArray {
        val n = count.coerceAtLeast(1)
        val out = FloatArray(n * 3)
        val goldenAngle = PI * (3.0 - sqrt(5.0))
        for (i in 0 until n) {
            val y = if (n == 1) 0f else 1f - (i.toFloat() / (n - 1).toFloat()) * 2f
            val r = sqrt((1f - y * y).coerceAtLeast(0f))
            val theta = goldenAngle * i
            val x = (cos(theta) * r).toFloat()
            val z = (sin(theta) * r).toFloat()
            val base = i * 3
            out[base] = x
            out[base + 1] = y
            out[base + 2] = z
        }
        return out
    }

    /**
     * Rasterizes 5x7 dot-matrix glyphs for [text] (default "J.A.R.V.I.S") into [count] * 3 normalized 3D targets.
     */
    fun rasterizeTextTargets(text: String = "J.A.R.V.I.S", count: Int): FloatArray {
        val n = count.coerceAtLeast(1)
        val clean = text.uppercase().ifBlank { "J.A.R.V.I.S" }
        val activeCells = ArrayList<Pair<Float, Float>>(256)
        val totalCols = clean.length * 6 - 1
        var colCursor = 0
        for (ch in clean) {
            val glyph = GLYPHS_5X7[ch] ?: GLYPHS_5X7[' ']!!
            for (row in 0 until 7) {
                val bits = glyph[row]
                for (col in 0 until 5) {
                    if (((bits shr (4 - col)) and 1) == 1) {
                        val nx = (((colCursor + col).toFloat() / totalCols.coerceAtLeast(1)) * 2f - 1f) * 1.12f
                        val ny = ((row.toFloat() / 6f) * 2f - 1f) * 0.24f
                        activeCells.add(nx to ny)
                    }
                }
            }
            colCursor += 6
        }
        if (activeCells.isEmpty()) {
            activeCells.add(0f to 0f)
        }
        val out = FloatArray(n * 3)
        val cellCount = activeCells.size
        for (i in 0 until n) {
            val (tx, ty) = activeCells[i % cellCount]
            // Slight deterministic Z and micro-jitter for volumetric point cloud feel
            val jitterX = (((i * 37) % 11) - 5) * 0.0045f
            val jitterY = (((i * 53) % 11) - 5) * 0.0045f
            val tz = (((i * 71) % 13) - 6) * 0.015f
            val base = i * 3
            out[base] = tx + jitterX
            out[base + 1] = ty + jitterY
            out[base + 2] = tz
        }
        return out
    }

    /**
     * Projects [count] particles into 3 caller-owned depth buckets (far, mid, near) with zero heap allocations.
     * [outCounts] has size >= 3 and receives exact float counts (numPoints * 2) for [farBuf], [midBuf], [nearBuf].
     */
    fun projectParticles(
        unitPoints: FloatArray,
        textTargets: FloatArray?,
        count: Int,
        centerX: Float,
        centerY: Float,
        radiusPx: Float,
        yawRad: Float,
        pitchRad: Float,
        timeSec: Float,
        rms: Float,
        morphToText: Float,
        scatterProgress: Float,
        shimmerInward: Float,
        errorShakeX: Float,
        farBuf: FloatArray,
        midBuf: FloatArray,
        nearBuf: FloatArray,
        outCounts: IntArray
    ) {
        val n = minOf(count, unitPoints.size / 3)
        val maxCoords = minOf(farBuf.size, midBuf.size, nearBuf.size)
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)
        val clampedMorph = morphToText.coerceIn(0f, 1f)
        val hasText = textTargets != null && textTargets.size >= n * 3 && clampedMorph > 0.001f

        var farIdx = 0
        var midIdx = 0
        var nearIdx = 0

        for (i in 0 until n) {
            val base = i * 3
            val sx0 = unitPoints[base]
            val sy0 = unitPoints[base + 1]
            val sz0 = unitPoints[base + 2]

            // Harmonic wave displacement along sphere surface
            val wave = sin(sx0 * 4.2f + timeSec * 3.1f) * cos(sy0 * 3.8f - timeSec * 2.4f)
            val breathScale = 1f + rms * 0.16f + wave * (0.032f + rms * 0.085f) -
                shimmerInward * (0.06f + 0.06f * sin(timeSec * 6.5f + i * 0.04f))

            var px = sx0 * breathScale
            var py = sy0 * breathScale
            var pz = sz0 * breathScale

            // Rotate by Y (yaw) then X (pitch) while in sphere coordinates
            val x1 = px * cosY + pz * sinY
            val z1 = -px * sinY + pz * cosY
            val y2 = py * cosP - z1 * sinP
            val z2 = py * sinP + z1 * cosP
            px = x1
            py = y2
            pz = z2

            // Blend toward "J.A.R.V.I.S" point cloud during wake morph
            if (hasText) {
                val tx = textTargets!![base]
                val ty = textTargets[base + 1]
                val tz = textTargets[base + 2]
                px = px * (1f - clampedMorph) + tx * clampedMorph
                py = py * (1f - clampedMorph) + ty * clampedMorph
                pz = pz * (1f - clampedMorph) + tz * clampedMorph
            }

            // Wake burst or dismiss radial edge dispersion
            if (scatterProgress > 0.001f) {
                val radialBoost = 1f + scatterProgress * (1.85f + (i % 7) * 0.24f)
                px *= radialBoost
                py *= radialBoost
            }

            val persp = 2.45f / (2.45f - pz * 0.62f).coerceAtLeast(0.75f)
            val screenX = centerX + errorShakeX + px * radiusPx * persp
            val screenY = centerY + py * radiusPx * persp

            when {
                pz < -0.22f -> if (farIdx + 1 < maxCoords) {
                    farBuf[farIdx++] = screenX
                    farBuf[farIdx++] = screenY
                }
                pz < 0.28f -> if (midIdx + 1 < maxCoords) {
                    midBuf[midIdx++] = screenX
                    midBuf[midIdx++] = screenY
                }
                else -> if (nearIdx + 1 < maxCoords) {
                    nearBuf[nearIdx++] = screenX
                    nearBuf[nearIdx++] = screenY
                }
            }
        }

        outCounts[0] = farIdx
        outCounts[1] = midIdx
        outCounts[2] = nearIdx
    }

    private val GLYPHS_5X7: Map<Char, IntArray> = mapOf(
        'J' to intArrayOf(0b00111, 0b00010, 0b00010, 0b00010, 0b10010, 0b10010, 0b01100),
        'A' to intArrayOf(0b01110, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001),
        'R' to intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10100, 0b10010, 0b10001),
        'V' to intArrayOf(0b10001, 0b10001, 0b10001, 0b10001, 0b01010, 0b01010, 0b00100),
        'I' to intArrayOf(0b11111, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b11111),
        'S' to intArrayOf(0b01111, 0b10000, 0b10000, 0b01110, 0b00001, 0b00001, 0b11110),
        '.' to intArrayOf(0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b01100, 0b01100),
        ' ' to intArrayOf(0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b00000)
    )
}

/**
 * Hero 3D White Fibonacci Particle Sphere for J.A.R.V.I.S.
 * Supports 260dp (Orb Mode), 96dp (Console), and 56dp (Dynamic Bar) with zero per-frame allocations.
 */
@Composable
fun JarvisOrb(
    size: Dp,
    motionState: JarvisOrbMotionState,
    rmsNormalized: Float,
    modifier: Modifier = Modifier,
    isMicMuted: Boolean = false,
    activeToolCount: Int = 0,
    wakeTrigger: Int = 0,
    isDismissing: Boolean = false,
    showHalo: Boolean = true,
    showSatelliteArcs: Boolean = true,
    enableWakeTextMorph: Boolean = true,
    particleCountOverride: Int? = null,
    testTagName: String = "jarvis_orb_3d",
    onTap: (() -> Unit)? = null,
    onDoubleTap: (() -> Unit)? = null,
    onPushToTalkChange: ((Boolean) -> Unit)? = null
) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { LiquidGlassManager.initOnce(ctx) }

    val perfProfile = LiquidGlassManager.activePerfProfile
    val adaptiveQuality = LiquidGlassPerformance.adaptiveLevel
    var liveTierDrop by remember { mutableIntStateOf(0) }

    val targetParticles = remember(perfProfile, adaptiveQuality, particleCountOverride, liveTierDrop, size) {
        val base = particleCountOverride ?: JarvisOrbMath.adaptiveParticleCount(perfProfile, adaptiveQuality)
        val sizeCap = if (size <= 64.dp) minOf(base, JarvisOrbMath.LITE_PARTICLES) else base
        when {
            liveTierDrop >= 2 -> minOf(sizeCap, JarvisOrbMath.LITE_PARTICLES)
            liveTierDrop == 1 -> minOf(sizeCap, JarvisOrbMath.BALANCED_PARTICLES)
            else -> sizeCap
        }
    }

    val unitSphere = remember(targetParticles) { JarvisOrbMath.fibonacciSphere(targetParticles) }
    val textTargets = remember(targetParticles, enableWakeTextMorph) {
        if (enableWakeTextMorph) JarvisOrbMath.rasterizeTextTargets("J.A.R.V.I.S", targetParticles) else null
    }

    // Preallocated zero-alloc draw buffers (max capacity = ULTRA_PARTICLES)
    val farBuf = remember { FloatArray(JarvisOrbMath.ULTRA_PARTICLES * 2) }
    val midBuf = remember { FloatArray(JarvisOrbMath.ULTRA_PARTICLES * 2) }
    val nearBuf = remember { FloatArray(JarvisOrbMath.ULTRA_PARTICLES * 2) }
    val bucketCounts = remember { IntArray(3) }
    val satelliteBuf = remember { FloatArray(48 * 2) }

    val farPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    }
    val midPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    }
    val nearPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    }
    val satPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    }

    val smoothRms by animateFloatAsState(
        targetValue = if (isMicMuted) 0.03f else rmsNormalized.coerceIn(0.05f, 1f),
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
        label = "orb_rms"
    )
    val shimmerInward by animateFloatAsState(
        targetValue = if (motionState == JarvisOrbMotionState.THINKING) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f),
        label = "orb_shimmer"
    )
    val dismissSpread by animateFloatAsState(
        targetValue = if (isDismissing) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 240f),
        label = "orb_dismiss"
    )

    val wakeBurst = remember { Animatable(0f) }
    val wakeMorph = remember { Animatable(0f) }
    val errorShake = remember { Animatable(0f) }

    LaunchedEffect(wakeTrigger) {
        if (wakeTrigger > 0) {
            wakeBurst.snapTo(0.85f)
            wakeBurst.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 300f))
            if (enableWakeTextMorph && size >= 120.dp) {
                wakeMorph.snapTo(0f)
                wakeMorph.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 320f))
                delay(520L)
                wakeMorph.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 300f))
            }
        }
    }

    LaunchedEffect(motionState) {
        if (motionState == JarvisOrbMotionState.ERROR) {
            errorShake.snapTo(-18f)
            errorShake.animateTo(14f, spring(dampingRatio = 0.35f, stiffness = 850f))
            errorShake.animateTo(-9f, spring(dampingRatio = 0.42f, stiffness = 800f))
            errorShake.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 480f))
        }
    }

    var simTimeSec by remember { mutableFloatStateOf(0f) }
    var manualYaw by remember { mutableFloatStateOf(0f) }
    var manualPitch by remember { mutableFloatStateOf(0.18f) }
    var dragVelX by remember { mutableFloatStateOf(0f) }
    var dragVelY by remember { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }

    val motionSpeed = when (motionState) {
        JarvisOrbMotionState.THINKING -> 1.55f
        JarvisOrbMotionState.ACTING -> 1.35f
        JarvisOrbMotionState.SPEAKING -> 1.10f
        JarvisOrbMotionState.LISTENING -> 0.85f
        JarvisOrbMotionState.ERROR -> 0.45f
        JarvisOrbMotionState.IDLE -> 0.42f
    }

    LaunchedEffect(motionSpeed) {
        var lastNs = 0L
        var slowFrames = 0
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    simTimeSec += dt * motionSpeed
                    manualYaw += dragVelX * dt
                    manualPitch = (manualPitch + dragVelY * dt).coerceIn(-1.25f, 1.25f)
                    val decay = (1f - 3.6f * dt).coerceIn(0.70f, 0.99f)
                    dragVelX *= decay
                    dragVelY *= decay
                    if (dt > 0.022f) {
                        slowFrames++
                        if (slowFrames >= 18 && liveTierDrop < 2) {
                            liveTierDrop++
                            slowFrames = 0
                        }
                    } else {
                        slowFrames = 0
                    }
                }
                lastNs = ns
            }
        }
    }

    var gestureMod = modifier.size(size).testTag(testTagName)
    if (onTap != null || onDoubleTap != null || onPushToTalkChange != null) {
        gestureMod = gestureMod
            .pointerInput(onTap, onDoubleTap, onPushToTalkChange) {
                detectTapGestures(
                    onTap = { onTap?.invoke() },
                    onDoubleTap = { onDoubleTap?.invoke() },
                    onLongPress = {
                        if (onPushToTalkChange != null) {
                            isHolding = true
                            onPushToTalkChange(true)
                        }
                    },
                    onPress = {
                        tryAwaitRelease()
                        if (isHolding) {
                            isHolding = false
                            onPushToTalkChange?.invoke(false)
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragVelX = dragAmount.x * 0.08f
                        dragVelY = dragAmount.y * 0.08f
                        manualYaw += dragAmount.x * 0.006f
                        manualPitch = (manualPitch + dragAmount.y * 0.006f).coerceIn(-1.25f, 1.25f)
                    }
                )
            }
    }

    Box(modifier = gestureMod, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val baseScale = when {
                isHolding -> 1.09f
                motionState == JarvisOrbMotionState.SPEAKING -> 1.03f + smoothRms * 0.10f
                motionState == JarvisOrbMotionState.LISTENING -> 1.00f + smoothRms * 0.12f
                motionState == JarvisOrbMotionState.THINKING -> 0.96f
                else -> 1f
            }
            val radiusPx = (this.size.minDimension * 0.36f) * baseScale

            // 1. Soft white radial halo behind the pure white orb (or warm crimson/amber in ERROR)
            if (showHalo) {
                val haloColor = when (motionState) {
                    JarvisOrbMotionState.ERROR -> JarvisColors.ErrorRed
                    else -> Color.White
                }
                val haloAlpha = when (motionState) {
                    JarvisOrbMotionState.ERROR -> 0.22f
                    JarvisOrbMotionState.SPEAKING, JarvisOrbMotionState.LISTENING -> 0.10f + smoothRms * 0.06f
                    else -> 0.10f
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            haloColor.copy(alpha = haloAlpha),
                            haloColor.copy(alpha = haloAlpha * 0.38f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = radiusPx * 1.48f
                    ),
                    radius = radiusPx * 1.48f,
                    center = Offset(cx, cy)
                )
            }

            // 2. Project 3D Fibonacci points into 3 preallocated depth buckets
            val combinedScatter = maxOf(wakeBurst.value * 0.42f, dismissSpread)
            JarvisOrbMath.projectParticles(
                unitPoints = unitSphere,
                textTargets = textTargets,
                count = targetParticles,
                centerX = cx,
                centerY = cy,
                radiusPx = radiusPx,
                yawRad = manualYaw + simTimeSec * 0.52f,
                pitchRad = manualPitch + sin(simTimeSec * 0.35f) * 0.14f,
                timeSec = simTimeSec,
                rms = smoothRms,
                morphToText = wakeMorph.value,
                scatterProgress = combinedScatter,
                shimmerInward = shimmerInward,
                errorShakeX = errorShake.value * density,
                farBuf = farBuf,
                midBuf = midBuf,
                nearBuf = nearBuf,
                outCounts = bucketCounts
            )

            val scaleDot = (this.size.minDimension / 260.dp.toPx()).coerceIn(0.45f, 1.35f)
            val tintRgb = when {
                motionState == JarvisOrbMotionState.ERROR -> 0x00EF4444
                isMicMuted -> 0x00B8CCE8
                else -> 0x00FFFFFF
            }
            val shimmerBoost = if (motionState == JarvisOrbMotionState.SPEAKING || motionState == JarvisOrbMotionState.THINKING) {
                (0.08f * abs(sin(simTimeSec * 5f)))
            } else 0f

            farPaint.color = (((0x44 + (shimmerBoost * 40).toInt()).coerceIn(0x28, 0x80)) shl 24) or tintRgb
            farPaint.strokeWidth = (2.2f * scaleDot).coerceAtLeast(1.4f)

            midPaint.color = (((0x96 + (shimmerBoost * 50).toInt()).coerceIn(0x70, 0xD8)) shl 24) or tintRgb
            midPaint.strokeWidth = (3.4f * scaleDot).coerceAtLeast(2.0f)

            nearPaint.color = (0xF2 shl 24) or tintRgb
            nearPaint.strokeWidth = (4.6f * scaleDot).coerceAtLeast(2.6f)

            val native = drawContext.canvas.nativeCanvas
            if (bucketCounts[0] >= 2) native.drawPoints(farBuf, 0, bucketCounts[0], farPaint)
            if (bucketCounts[1] >= 2) native.drawPoints(midBuf, 0, bucketCounts[1], midPaint)
            if (bucketCounts[2] >= 2) native.drawPoints(nearBuf, 0, bucketCounts[2], nearPaint)

            // 3. Orbiting blue/ice-white satellite particles during ACTING state
            if (showSatelliteArcs && (motionState == JarvisOrbMotionState.ACTING || activeToolCount > 0)) {
                val satTotal = (activeToolCount.coerceIn(1, 4) * 8).coerceAtMost(32)
                val orbitR = radiusPx * 1.24f
                for (s in 0 until satTotal) {
                    val angle = simTimeSec * 2.6f + (s * (2f * PI.toFloat() / satTotal))
                    val tilt = sin(angle * 2f) * orbitR * 0.24f
                    satelliteBuf[s * 2] = cx + cos(angle) * orbitR
                    satelliteBuf[s * 2 + 1] = cy + sin(angle) * (orbitR * 0.44f) + tilt
                }
                satPaint.color = 0xEE5CA8FF.toInt()
                satPaint.strokeWidth = (5.0f * scaleDot).coerceAtLeast(2.8f)
                native.drawPoints(satelliteBuf, 0, satTotal * 2, satPaint)
            }
        }
    }
}

/**
 * Tony Stark Blue HUD backdrop (#030816 -> #061236 -> #0A2A7A) with drifting faint blue dust particles,
 * wrapped inside Liquid Glass [GlassRoot] so every `.liquidGlass(Glass.Jarvis, ...)` panel refracts live HUD content.
 */
@Composable
fun JarvisHudBackground(
    modifier: Modifier = Modifier,
    dustCount: Int = 72,
    content: @Composable BoxScope.() -> Unit
) {
    val safeDustCount = dustCount.coerceIn(12, 120)
    val dustSeeds = remember(safeDustCount) {
        FloatArray(safeDustCount * 4).also { arr ->
            for (i in 0 until safeDustCount) {
                val base = i * 4
                arr[base] = (((i * 73 + 17) % 100) / 100f)      // x fraction
                arr[base + 1] = (((i * 41 + 31) % 100) / 100f)  // y fraction
                arr[base + 2] = 0.008f + ((i % 5) * 0.004f)     // drift speed
                arr[base + 3] = 0.06f + ((i % 4) * 0.02f)       // alpha 0.06..0.12
            }
        }
    }
    val dustBufA = remember(safeDustCount) { FloatArray(safeDustCount * 2) }
    val dustBufB = remember(safeDustCount) { FloatArray(safeDustCount * 2) }
    val dustPaintA = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x128FC1FF; strokeCap = Paint.Cap.ROUND; strokeWidth = 3f } }
    val dustPaintB = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1E5CA8FF; strokeCap = Paint.Cap.ROUND; strokeWidth = 4.2f } }

    var dustTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var prevNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (prevNs != 0L) {
                    val dt = ((ns - prevNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    dustTime += dt
                }
                prevNs = ns
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        GlassRoot(
            blurred = null,
            blurScale = 0.25f,
            quality = GlassQuality.High,
            active = true,
            backdrop = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.00f to JarvisColors.BgDeep,
                                0.56f to JarvisColors.BgMid,
                                1.00f to JarvisColors.BgGlow
                            )
                        )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        var idxA = 0
                        var idxB = 0
                        val w = size.width
                        val h = size.height
                        for (i in 0 until safeDustCount) {
                            val b = i * 4
                            val xFrac = (dustSeeds[b] + sin(dustTime * 0.25f + i) * 0.015f).let {
                                ((it % 1f) + 1f) % 1f
                            }
                            val yFrac = (((dustSeeds[b + 1] - dustTime * dustSeeds[b + 2]) % 1f) + 1f) % 1f
                            val px = xFrac * w
                            val py = yFrac * h
                            if (i % 2 == 0) {
                                dustBufA[idxA++] = px
                                dustBufA[idxA++] = py
                            } else {
                                dustBufB[idxB++] = px
                                dustBufB[idxB++] = py
                            }
                        }
                        val nc = drawContext.canvas.nativeCanvas
                        if (idxA >= 2) nc.drawPoints(dustBufA, 0, idxA, dustPaintA)
                        if (idxB >= 2) nc.drawPoints(dustBufB, 0, idxB, dustPaintB)
                    }
                }
            },
            content = content
        )
    }
}
