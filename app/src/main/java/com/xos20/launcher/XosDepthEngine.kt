package com.xos20.launcher

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * XOS 2.0 Two-Mode Depth Composition Engine.
 * Supports:
 * - Mode A: Clock Depth Only (Wallpaper background -> Clock -> Foreground Subject -> Apps/Widgets/Dock)
 * - Mode B: Full UI Depth (Wallpaper background -> Clock -> Subject -> Configurable App/Widget/Dock planes with 3D Parallax)
 */
enum class DepthMode(val id: Int, val label: String, val subtitle: String) {
    OFF(0, "Depth Off", "Flat standard wallpaper"),
    CLOCK_ONLY(1, "Clock Depth Only", "Clock tucked naturally behind wallpaper subject"),
    FULL_UI(2, "Full UI Depth", "Multi-plane 3D depth composition across clock, apps & widgets")
}

enum class LiveWallpaperType(val id: Int, val label: String) {
    STATIC_DEPTH(0, "Static / 3D Depth"),
    PARTICLE_SHADER(1, "Interactive Petals & Sparks"),
    SYSTEM_LIVE(2, "System Live Wallpaper")
}

data class ParallaxOffsets(
    val bgOffset: Offset = Offset.Zero,
    val uiOffset: Offset = Offset.Zero,
    val subjectOffset: Offset = Offset.Zero,
    val rawTilt: Offset = Offset.Zero
)

class XosDepthEngine(private val sp: SharedPreferences) {

    var depthMode by mutableStateOf(
        DepthMode.values().firstOrNull { it.id == sp.getInt("depth_mode_v2", 1) } ?: DepthMode.CLOCK_ONLY
    )
        private set

    var parallaxEnabled by mutableStateOf(sp.getBoolean("depth_parallax_enabled", true))
        private set

    var characterGlowEnabled by mutableStateOf(sp.getBoolean("depth_glow_enabled", true))
        private set

    var glowIntensity by mutableFloatStateOf(sp.getFloat("depth_glow_intensity", 1.0f))
        private set

    var glowSpeed by mutableFloatStateOf(sp.getFloat("depth_glow_speed", 1.0f))
        private set

    var glowColorIndex by mutableIntStateOf(sp.getInt("depth_glow_color", 0))
        private set

    var liveWallpaperType by mutableStateOf(
        LiveWallpaperType.values().firstOrNull { it.id == sp.getInt("live_wp_type", 0) } ?: LiveWallpaperType.STATIC_DEPTH
    )
        private set

    var parallaxIntensity by mutableFloatStateOf(sp.getFloat("depth_parallax_intensity", 1.0f))
        private set

    var clockDepthOffset by mutableFloatStateOf(sp.getFloat("depth_clock_offset", -8f))
        private set

    var appPlaneOffset by mutableFloatStateOf(sp.getFloat("depth_app_offset", 10f))
        private set

    var widgetPlaneOffset by mutableFloatStateOf(sp.getFloat("depth_widget_offset", 16f))
        private set

    var dockPlaneOffset by mutableFloatStateOf(sp.getFloat("depth_dock_offset", 22f))
        private set

    fun updateDepthMode(mode: DepthMode) {
        depthMode = mode
        sp.edit().putInt("depth_mode_v2", mode.id).apply()
    }

    fun updateParallaxEnabled(enabled: Boolean) {
        parallaxEnabled = enabled
        sp.edit().putBoolean("depth_parallax_enabled", enabled).apply()
    }

    fun updateCharacterGlowEnabled(enabled: Boolean) {
        characterGlowEnabled = enabled
        sp.edit().putBoolean("depth_glow_enabled", enabled).apply()
    }

    fun updateGlowIntensity(value: Float) {
        glowIntensity = value.coerceIn(0.2f, 2.0f)
        sp.edit().putFloat("depth_glow_intensity", glowIntensity).apply()
    }

    fun updateGlowSpeed(value: Float) {
        glowSpeed = value.coerceIn(0.5f, 2.5f)
        sp.edit().putFloat("depth_glow_speed", glowSpeed).apply()
    }

    fun updateGlowColorIndex(index: Int) {
        glowColorIndex = index.coerceIn(0, 3)
        sp.edit().putInt("depth_glow_color", glowColorIndex).apply()
    }

    fun updateLiveWallpaperType(type: LiveWallpaperType) {
        liveWallpaperType = type
        sp.edit().putInt("live_wp_type", type.id).apply()
    }

    fun updateParallaxIntensity(value: Float) {
        parallaxIntensity = value.coerceIn(0f, 2.5f)
        sp.edit().putFloat("depth_parallax_intensity", parallaxIntensity).apply()
    }

    fun updateClockOffset(value: Float) {
        clockDepthOffset = value.coerceIn(-30f, 10f)
        sp.edit().putFloat("depth_clock_offset", clockDepthOffset).apply()
    }

    fun updateAppOffset(value: Float) {
        appPlaneOffset = value.coerceIn(0f, 40f)
        sp.edit().putFloat("depth_app_offset", appPlaneOffset).apply()
    }

    fun updateWidgetOffset(value: Float) {
        widgetPlaneOffset = value.coerceIn(0f, 40f)
        sp.edit().putFloat("depth_widget_offset", widgetPlaneOffset).apply()
    }

    fun updateDockOffset(value: Float) {
        dockPlaneOffset = value.coerceIn(0f, 40f)
        sp.edit().putFloat("depth_dock_offset", dockPlaneOffset).apply()
    }
}

/**
 * High-precision sensor listener managing Gyroscope/Rotation Vector/Accelerometer
 * with low-pass exponential dampening (alpha = 0.12f) and deadband threshold to prevent jitter.
 *
 * Automatically unregisters sensor listeners when disabled or disposed to preserve battery.
 */
@Composable
fun rememberParallaxSensorState(
    enabled: Boolean,
    intensity: Float = 1.0f
): State<ParallaxOffsets> {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val offsetsState = remember { mutableStateOf(ParallaxOffsets()) }

    DisposableEffect(enabled, intensity, lifecycleOwner) {
        if (!enabled || intensity <= 0f) {
            offsetsState.value = ParallaxOffsets()
            return@DisposableEffect onDispose { }
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            return@DisposableEffect onDispose { }
        }

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        var smoothX = 0f
        var smoothY = 0f
        var hasBaseline = false
        var baseX = 0f
        var baseY = 0f
        var lastEmitNs = 0L
        var lastEmittedSubX = 0f
        var lastEmittedSubY = 0f
        val deadband = 0.004f
        val alpha = 0.14f

        val rotationMatrix = FloatArray(9)
        val orientationVals = FloatArray(3)
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null) return
                val nowNs = event.timestamp
                if (lastEmitNs != 0L && nowNs - lastEmitNs < 16_000_000L) return

                var rawX = 0f
                var rawY = 0f

                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationVals)
                        rawX = orientationVals[2] / 0.65f
                        rawY = orientationVals[1] / 0.65f
                    }
                    Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                        rawX = -event.values[0] / 5.5f
                        rawY = event.values[1] / 5.5f
                    }
                }

                if (!hasBaseline) {
                    baseX = rawX
                    baseY = rawY
                    hasBaseline = true
                } else {
                    // Gently adapt resting angle over time while keeping instantaneous tilt responsive
                    baseX += 0.0015f * (rawX - baseX)
                    baseY += 0.0015f * (rawY - baseY)
                }

                val targetX = (rawX - baseX).coerceIn(-0.95f, 0.95f)
                val targetY = (rawY - baseY).coerceIn(-0.95f, 0.95f)

                if (abs(targetX - smoothX) > deadband) {
                    smoothX += alpha * (targetX - smoothX)
                }
                if (abs(targetY - smoothY) > deadband) {
                    smoothY += alpha * (targetY - smoothY)
                }

                val subX = smoothX * 14f * intensity
                val subY = smoothY * 14f * intensity
                if (abs(subX - lastEmittedSubX) < 0.08f && abs(subY - lastEmittedSubY) < 0.08f) {
                    return
                }
                lastEmitNs = nowNs
                lastEmittedSubX = subX
                lastEmittedSubY = subY

                val bgX = -smoothX * 9f * intensity
                val bgY = -smoothY * 9f * intensity
                val uiX = smoothX * 5f * intensity
                val uiY = smoothY * 5f * intensity

                offsetsState.value = ParallaxOffsets(
                    bgOffset = Offset(bgX, bgY),
                    uiOffset = Offset(uiX, uiY),
                    subjectOffset = Offset(subX, subY),
                    rawTilt = Offset(smoothX, smoothY)
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        fun register() {
            if (!registered && rotationSensor != null) {
                hasBaseline = false
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
                registered = true
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
                hasBaseline = false
            }
        }

        val lifecycleObserver = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> register()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            unregister()
            offsetsState.value = ParallaxOffsets()
        }
    }

    return offsetsState
}

@Composable
fun rememberParallaxSensorController(
    enabled: Boolean,
    intensity: Float = 1.0f
): ParallaxOffsets = rememberParallaxSensorState(enabled = enabled, intensity = intensity).value

/**
 * Character Scanning Glow Particle specification
 */
private data class GlowParticleSpec(
    val relX: Float,
    val relYOffset: Float,
    val radius: Float,
    val baseAlpha: Float,
    val color: Color,
    val phase: Float
)

/**
 * Renders the isolated foreground character/subject cutout with:
 * - Authentic Particle-Based Character Scan: smooth luminous particle swarm travelling
 *   down-to-up and up-to-down along the character silhouette.
 * - Strictly clipped to character mask using BlendMode.SrcAtop.
 * - Soft bloom and sparkling diamond points.
 * - Independent 3D Parallax offset.
 */
@Composable
fun DepthSubjectCutoutView(
    cutoutBitmap: Bitmap,
    modifier: Modifier = Modifier,
    glowEnabled: Boolean = true,
    parallaxEnabled: Boolean = true,
    tiltOffset: Offset = Offset.Zero,
    intensity: Float = 1.0f,
    glowSpeed: Float = 1.0f,
    colorSchemeIndex: Int = 0,
    subjectOffset: Offset? = null,
    parallaxState: State<ParallaxOffsets>? = null,
    glowTriggerKey: Int = 0,
    alpha: Float = 1.0f
) {
    val view = LocalView.current
    val totalDurationMs = (1200f / glowSpeed.coerceIn(0.6f, 2.0f)).toInt().coerceIn(700, 1800)
    val phaseAnim = remember { Animatable(0f) }
    var activeSequence by remember { mutableStateOf(false) }

    // Run 4-phase ~1.2s Depth Apply sequence ONLY when glowTriggerKey > 0; 0% idle CPU after completion
    LaunchedEffect(glowTriggerKey, glowEnabled) {
        if (glowEnabled && glowTriggerKey > 0) {
            activeSequence = true
            phaseAnim.snapTo(0f)
            if (MotionPrefs.reduce) {
                phaseAnim.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            } else {
                phaseAnim.animateTo(1f, animationSpec = tween(totalDurationMs, easing = LinearEasing))
                MotionCatalog.performHaptic(view, HapticCue.Confirm)
            }
            phaseAnim.snapTo(0f)
            activeSequence = false
        } else {
            phaseAnim.snapTo(0f)
            activeSequence = false
        }
    }
    val pProgress = phaseAnim.value

    // Phase-driven 3D subject lift & settle
    val sequenceScale = if (!activeSequence || MotionPrefs.reduce) {
        1f
    } else {
        when {
            pProgress < 0.29f -> {
                val t = (pProgress / 0.29f).coerceIn(0f, 1f)
                1.02f - 0.02f * t
            }
            pProgress < 0.50f -> 1f
            pProgress < 0.72f -> {
                val t = ((pProgress - 0.50f) / 0.22f).coerceIn(0f, 1f)
                1f + 0.032f * sin(t * kotlin.math.PI.toFloat())
            }
            pProgress < 0.88f -> {
                val t = ((pProgress - 0.72f) / 0.16f).coerceIn(0f, 1f)
                1f + 0.014f * (1f - t)
            }
            else -> 1f
        }
    }

    val colorPalette = remember(colorSchemeIndex) {
        listOf(
            Color(0xFF7AD7F0),
            Color(0xFFF8FAFF),
            Color(0xFFB89BFF),
            Color(0xFFFFD166)
        )
    }

    // Pre-allocated pool of 48 micro-particles for zero per-frame allocation
    val particles = remember(colorPalette) {
        val list = ArrayList<GlowParticleSpec>(48)
        for (i in 0 until 48) {
            list.add(
                GlowParticleSpec(
                    relX = Random.nextFloat() * 0.86f + 0.07f,
                    relYOffset = (Random.nextFloat() - 0.5f) * 0.36f,
                    radius = Random.nextFloat() * 2.8f + 1.4f,
                    baseAlpha = Random.nextFloat() * 0.52f + 0.44f,
                    color = colorPalette[i % colorPalette.size],
                    phase = Random.nextFloat() * 6.28318f
                )
            )
        }
        list
    }

    if (cutoutBitmap.isRecycled || cutoutBitmap.width <= 0 || cutoutBitmap.height <= 0) return
    val cutoutIb = remember(cutoutBitmap) {
        runCatching { cutoutBitmap.asImageBitmap() }.getOrNull()
    } ?: return

    Image(
        bitmap = cutoutIb,
        contentDescription = "Depth Character Subject",
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                this.alpha = alpha.coerceIn(0f, 1f)
                scaleX = sequenceScale
                scaleY = sequenceScale
                if (parallaxEnabled) {
                    val liveSub = parallaxState?.value?.subjectOffset ?: subjectOffset
                    translationX = liveSub?.x ?: (tiltOffset.x * intensity * 12f).coerceIn(-25f, 25f)
                    translationY = liveSub?.y ?: (tiltOffset.y * intensity * 12f).coerceIn(-25f, 25f)
                }
            }
            .drawWithContent {
                drawContent()

                if (glowEnabled && activeSequence && pProgress > 0.005f) {
                    val w = size.width
                    val h = size.height
                    val globalFade = when {
                        pProgress < 0.14f -> (pProgress / 0.14f).coerceIn(0f, 1f)
                        pProgress > 0.83f -> (1f - (pProgress - 0.83f) / 0.17f).coerceIn(0f, 1f)
                        else -> 1f
                    } * intensity.coerceIn(0.2f, 1.5f)

                    // Phase 2 (250–850ms): Diagonal cyan-white BlendMode.SrcIn shimmer across cutout
                    if (pProgress in 0.20f..0.75f && !MotionPrefs.reduce) {
                        val sT = ((pProgress - 0.20f) / 0.55f).coerceIn(0f, 1f)
                        val shimmerAlpha = sin(sT * kotlin.math.PI.toFloat()) * 0.34f * globalFade
                        if (shimmerAlpha > 0.01f) {
                            val cx = w * (-0.2f + 1.4f * sT)
                            val bandW = w * 0.42f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFF7AD7F0).copy(alpha = shimmerAlpha * 0.72f),
                                        Color(0xFFF8FAFF).copy(alpha = shimmerAlpha),
                                        Color(0xFFB89BFF).copy(alpha = shimmerAlpha * 0.65f),
                                        Color.Transparent
                                    ),
                                    start = Offset(cx - bandW, 0f),
                                    end = Offset(cx + bandW, h)
                                ),
                                blendMode = BlendMode.SrcAtop
                            )
                        }
                    }

                    // Phase 2/3: 48 pooled micro-particles clipped strictly to subject silhouette
                    if (pProgress in 0.15f..0.88f && !MotionPrefs.reduce) {
                        val swarmT = ((pProgress - 0.15f) / 0.73f).coerceIn(0f, 1f)
                        val waveY = h * (0.88f - swarmT * 0.76f)
                        val bandHalfH = h * 0.28f
                        for (i in particles.indices) {
                            val p = particles[i]
                            val py = waveY + p.relYOffset * h
                            val px = (p.relX + sin(swarmT * 6.28f + p.phase) * 0.04f).coerceIn(0.05f, 0.95f) * w
                            val dist = abs(py - waveY) / bandHalfH
                            if (dist < 1f) {
                                val falloff = 1f - dist * dist
                                val a = (p.baseAlpha * falloff * globalFade).coerceIn(0f, 1f)
                                val center = Offset(px, py)
                                val r = p.radius
                                drawCircle(
                                    color = p.color.copy(alpha = a * 0.28f),
                                    radius = r * 2.4f,
                                    center = center,
                                    blendMode = BlendMode.SrcAtop
                                )
                                drawCircle(
                                    color = Color(0xFFF8FAFF).copy(alpha = a * 0.92f),
                                    radius = r,
                                    center = center,
                                    blendMode = BlendMode.SrcAtop
                                )
                            }
                        }
                    }

                    // Phase 3 (550–1000ms): Luminous contour edge trace aura
                    if (pProgress in 0.45f..0.86f) {
                        val cT = ((pProgress - 0.45f) / 0.41f).coerceIn(0f, 1f)
                        val traceAlpha = sin(cT * kotlin.math.PI.toFloat()) * 0.46f * globalFade
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFB89BFF).copy(alpha = traceAlpha * 0.35f),
                                    Color(0xFF7AD7F0).copy(alpha = traceAlpha)
                                ),
                                center = Offset(w * 0.5f, h * 0.45f),
                                radius = maxOf(w, h) * 0.65f
                            ),
                            blendMode = BlendMode.SrcAtop
                        )
                    }
                }
            },
        contentScale = ContentScale.Crop
    )
}

/**
 * Interactive GPU Particle Shader:
 * Floating cherry blossom and celestial sparkles drifting across the sky,
 * reacting to touch drag gestures and gyro tilt.
 */
private data class Petal(
    var x: Float,
    var y: Float,
    var size: Float,
    var speedY: Float,
    var speedX: Float,
    var rotation: Float,
    var rotSpeed: Float,
    var alpha: Float,
    var color: Color
)

@Composable
fun InteractiveParticleShaderView(
    modifier: Modifier = Modifier,
    tiltOffset: Offset = Offset.Zero,
    parallaxState: State<ParallaxOffsets>? = null
) {
    val petals = remember {
        val colors = listOf(
            Color(0xFF80D8FF),
            Color(0xFFFF80AB),
            Color(0xFFB388FF),
            Color(0xFFFFFFFF),
            Color(0xFFFFD54F)
        )
        Array(24) {
            Petal(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                size = Random.nextFloat() * 14f + 8f,
                speedY = Random.nextFloat() * 0.0022f + 0.0010f,
                speedX = (Random.nextFloat() - 0.5f) * 0.0014f,
                rotation = Random.nextFloat() * 360f,
                rotSpeed = (Random.nextFloat() - 0.5f) * 3.5f,
                alpha = Random.nextFloat() * 0.55f + 0.35f,
                color = colors[Random.nextInt(colors.size)]
            )
        }
    }
    val sharedPath = remember { Path() }
    var frameTick by remember { mutableIntStateOf(0) }
    var touchRipple by remember { mutableStateOf<Offset?>(null) }
    var touchStrength by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(32L) // 30fps ambient motion cuts GPU glass re-recording overhead in half
            if (touchStrength > 0.01f) {
                touchStrength *= 0.90f
            } else {
                touchStrength = 0f
            }
            val effTilt = parallaxState?.value?.rawTilt ?: tiltOffset
            val gyroBiasX = effTilt.x * 0.0025f
            val gyroBiasY = effTilt.y * 0.0015f
            for (i in petals.indices) {
                val p = petals[i]
                p.y += p.speedY + gyroBiasY
                p.x += p.speedX + gyroBiasX + sin(p.y * 12f) * 0.0008f
                p.rotation += p.rotSpeed
                if (p.y > 1.05f) {
                    p.y = -0.05f
                    p.x = Random.nextFloat()
                }
                if (p.x < -0.05f) p.x = 1.05f
                if (p.x > 1.05f) p.x = -0.05f
            }
            frameTick++
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        touchRipple = offset
                        touchStrength = 1.0f
                    },
                    onDrag = { change, _ ->
                        touchRipple = change.position
                        touchStrength = 1.0f
                    },
                    onDragEnd = {
                        touchStrength = 0.5f
                    }
                )
            }
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        val w = size.width
        val h = size.height

        for (i in petals.indices) {
            val p = petals[i]
            var px = p.x * w
            var py = p.y * h

            touchRipple?.let { touch ->
                if (touchStrength > 0.01f) {
                    val dx = px - touch.x
                    val dy = py - touch.y
                    val distSq = dx * dx + dy * dy
                    val radius = 240f
                    if (distSq < radius * radius && distSq > 1f) {
                        val push = (1f - distSq / (radius * radius)) * 16f * touchStrength
                        px += (dx / kotlin.math.sqrt(distSq)) * push
                        py += (dy / kotlin.math.sqrt(distSq)) * push
                    }
                }
            }

            val pw = p.size
            val ph = p.size * 1.6f
            sharedPath.rewind()
            sharedPath.moveTo(px, py - ph / 2f)
            sharedPath.cubicTo(px + pw / 2f, py - ph / 4f, px + pw / 2f, py + ph / 4f, px, py + ph / 2f)
            sharedPath.cubicTo(px - pw / 2f, py + ph / 4f, px - pw / 2f, py - ph / 4f, px, py - ph / 2f)
            sharedPath.close()

            rotate(degrees = p.rotation, pivot = Offset(px, py)) {
                drawPath(
                    path = sharedPath,
                    color = p.color.copy(alpha = p.alpha)
                )
            }
        }
    }
}

/**
 * System Live Wallpaper launcher helper
 */
object LiveWallpaperHelper {
    fun launchSystemLiveWallpaperChooser(context: Context) {
        val intents = listOf(
            Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER),
            Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, context.javaClass))
            },
            Intent(Intent.ACTION_SET_WALLPAPER)
        )
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
    }
}
