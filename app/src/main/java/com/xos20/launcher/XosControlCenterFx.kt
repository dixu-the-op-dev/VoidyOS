package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.painterResource
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.VoidyGlassConfig
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Interactive rim light & hold/swipe rim glow modifier.
 * - Draws an ultra-thin crisp white rim (~0.65.dp) when [thinWhiteRim] is enabled.
 * - Tracks pointer hold & swipe without consuming child gestures, lighting up a
 *   localized radial rim glow & inner edge bloom under the user's finger.
 */
fun Modifier.interactiveRimGlow(
    shape: Shape,
    glowColor: Color = Color.White,
    thinWhiteRim: Boolean = LiquidGlassManager.thinWhiteRimEnabled,
    rimWidthDp: Dp = 0.65.dp,
    baseRimAlpha: Float = 0.34f,
    enabled: Boolean = true,
    grainyParticles: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this

    var pointerPos by remember { mutableStateOf(Offset.Zero) }
    var trailPos by remember { mutableStateOf(Offset.Zero) }
    var pointerActive by remember { mutableStateOf(false) }
    var dragBoost by remember { mutableFloatStateOf(0f) }
    var dragTick by remember { mutableIntStateOf(0) }

    val glowAlpha by animateFloatAsState(
        targetValue = if (pointerActive) (0.76f + dragBoost * 0.24f).coerceIn(0f, 1f) else 0f,
        animationSpec = if (pointerActive) tween(100) else tween(420),
        label = "rimGlowAlpha"
    )

    // Precomputed deterministic sparse crystal grain offsets (subtle white stipple, not noisy confetti)
    val grainSeeds = remember {
        val rng = Random(202607)
        List(14) { idx ->
            Triple(
                (idx.toFloat() / 14f) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.42f,
                0.18f + rng.nextFloat() * 0.82f,
                0.75f + rng.nextFloat() * 1.15f
            )
        }
    }

    this
        .pointerInput(enabled) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pointerPos = down.position
                trailPos = down.position
                pointerActive = true
                dragBoost = 0.20f
                dragTick++
                var lastPos = down.position
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    val dist = hypot(ch.position.x - lastPos.x, ch.position.y - lastPos.y)
                    trailPos = Offset(
                        trailPos.x * 0.55f + lastPos.x * 0.45f,
                        trailPos.y * 0.55f + lastPos.y * 0.45f
                    )
                    pointerPos = ch.position
                    lastPos = ch.position
                    if (dist > 1.5f) dragTick++
                    dragBoost = (dragBoost * 0.72f + (dist / 22f).coerceIn(0f, 1f) * 0.62f).coerceIn(0f, 1f)
                }
                pointerActive = false
                dragBoost = 0f
            }
        }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val outlinePath = Path().apply { addOutline(outline) }
            val rimStrokePx = rimWidthDp.toPx().coerceAtLeast(0.75f)
            val rimBrush = if (thinWhiteRim) {
                Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = (baseRimAlpha * 1.50f).coerceIn(0.20f, 0.78f)),
                    0.35f to Color.White.copy(alpha = (baseRimAlpha * 0.45f).coerceIn(0.06f, 0.28f)),
                    0.70f to Color.White.copy(alpha = (baseRimAlpha * 0.30f).coerceIn(0.05f, 0.22f)),
                    1.0f to Color.White.copy(alpha = (baseRimAlpha * 1.15f).coerceIn(0.16f, 0.56f)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            } else null

            onDrawWithContent {
                drawContent()
                if (rimBrush != null) {
                    drawOutline(outline, rimBrush, style = Stroke(rimStrokePx))
                }

                if (glowAlpha > 0.01f && size.maxDimension > 1f) {
                    val hotspot = if (pointerPos == Offset.Zero) {
                        Offset(size.width * 0.5f, size.height * 0.5f)
                    } else {
                        pointerPos
                    }
                    val trailHotspot = if (trailPos == Offset.Zero) hotspot else trailPos
                    val glowRadius = (size.maxDimension * 0.78f).coerceAtLeast(56f)
                    clipPath(outlinePath) {
                        // Multi-layer soft white/tinted touch aura without per-frame shader creation
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f * glowAlpha),
                            radius = glowRadius,
                            center = hotspot
                        )
                        drawCircle(
                            color = glowColor.copy(alpha = 0.14f * glowAlpha),
                            radius = glowRadius * 0.56f,
                            center = hotspot
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f * glowAlpha),
                            radius = glowRadius * 0.26f,
                            center = hotspot
                        )
                        // Sparse grainy white micro-particles orbiting touch + subtle drag trail
                        if (grainyParticles) {
                            val spreadR = (size.minDimension * 0.44f).coerceIn(24f, 68f) * (0.85f + dragBoost * 0.55f)
                            val jitterPhase = dragTick * 0.37f
                            grainSeeds.forEachIndexed { idx, (angle, radFrac, dotDp) ->
                                val anchor = if (idx >= 10 && dragBoost > 0.08f) trailHotspot else hotspot
                                val theta = angle + jitterPhase * (if (idx % 2 == 0) 0.18f else -0.14f)
                                val dist = spreadR * radFrac
                                val px = anchor.x + cos(theta) * dist
                                val py = anchor.y + sin(theta) * dist
                                val ptAlpha = ((0.68f - radFrac * 0.36f) * glowAlpha).coerceIn(0f, 0.72f)
                                val ptRadius = dotDp.dp.toPx() * (0.72f + glowAlpha * 0.34f)
                                if (ptAlpha > 0.02f) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = ptAlpha * 0.26f),
                                        radius = ptRadius * 2.4f,
                                        center = Offset(px, py)
                                    )
                                    drawCircle(
                                        color = glowColor.copy(alpha = ptAlpha),
                                        radius = ptRadius,
                                        center = Offset(px, py)
                                    )
                                }
                            }
                        }
                    }
                    val activeBorderBrush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.96f * glowAlpha),
                        0.35f to glowColor.copy(alpha = 0.78f * glowAlpha),
                        0.75f to Color.White.copy(alpha = 0.26f * glowAlpha),
                        1.0f to Color.Transparent,
                        center = hotspot,
                        radius = glowRadius * 0.95f
                    )
                    drawOutline(outline, activeBorderBrush, style = Stroke(2.2.dp.toPx()))
                }
            }
        }
}

private data class BurstParticle(
    val angleRad: Float,
    val speedPxPerSec: Float,
    val sizeDp: Float,
    val isAccent: Boolean,
    val startOffsetFrac: Float
)

/**
 * Emits a short celebratory burst of micro-particles whenever [checked] changes
 * (every ON/OFF toggle in Control Centre, pills, and Settings switches).
 */
@Composable
fun ToggleParticleBurstBox(
    checked: Boolean,
    accentColor: Color = Color(0xFF38BDF8),
    modifier: Modifier = Modifier,
    clipToBounds: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    var firstRender by remember { mutableStateOf(true) }
    var lastChecked by remember { mutableStateOf(checked) }
    var burstId by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var burstActive by remember { mutableStateOf(false) }

    val particles = remember(burstId) {
        val rng = Random(burstId * 7919 + if (lastChecked) 31 else 17)
        List(18) { i ->
            val baseAngle = (i.toFloat() / 18f) * (2f * PI.toFloat())
            BurstParticle(
                angleRad = baseAngle + rng.nextFloat() * 0.35f,
                speedPxPerSec = 52f + rng.nextFloat() * 96f,
                sizeDp = 1.6f + rng.nextFloat() * 2.2f,
                isAccent = i % 2 == 0,
                startOffsetFrac = 0.32f + rng.nextFloat() * 0.30f
            )
        }
    }

    LaunchedEffect(checked) {
        if (firstRender) {
            firstRender = false
            lastChecked = checked
            return@LaunchedEffect
        }
        if (checked != lastChecked) {
            lastChecked = checked
            burstId++
            burstActive = true
            progress = 0f
            val durationNs = 560_000_000L
            val startNs = System.nanoTime()
            while (isActive) {
                val elapsed = withFrameNanos { frameTime -> frameTime - startNs }
                val p = (elapsed.toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)
                progress = p
                if (p >= 1f) break
            }
            burstActive = false
            progress = 0f
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        content()
        if (burstActive) {
            val activeAccent = if (lastChecked) accentColor else Color.White
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .let { if (clipToBounds) it.clip(RoundedCornerShape(24.dp)) else it }
            ) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val maxR = (size.minDimension * 0.52f).coerceAtLeast(18f)
                val eased = 1f - (1f - progress) * (1f - progress)
                val alpha = ((1f - progress) * 1.15f).coerceIn(0f, 1f)
                particles.forEach { p ->
                    val dist = maxR * p.startOffsetFrac + eased * p.speedPxPerSec * 0.42f * density
                    val px = cx + cos(p.angleRad) * dist
                    val py = cy + sin(p.angleRad) * dist
                    val radiusPx = (p.sizeDp.dp.toPx() * (1f - progress * 0.55f)).coerceAtLeast(1f)
                    val col = if (p.isAccent) activeAccent else Color.White
                    drawCircle(
                        color = col.copy(alpha = alpha * 0.9f),
                        radius = radiusPx,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = col.copy(alpha = alpha * 0.35f),
                        radius = radiusPx * 2.1f,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

private data class SliderParticleSeed(
    val xFrac: Float,
    val yPhase: Float,
    val speed: Float,
    val radiusDp: Float,
    val swayAmp: Float
)

/**
 * Ambient + drag-boosted floating particles inside vertical Control Centre sliders
 * (Brightness and Volume capsules).
 */
@Composable
fun SliderParticleField(
    fillFraction: Float,
    isDragging: Boolean,
    particleColor: Color,
    modifier: Modifier = Modifier
) {
    val seeds = remember {
        val rng = Random(4242)
        List(16) {
            SliderParticleSeed(
                xFrac = 0.14f + rng.nextFloat() * 0.72f,
                yPhase = rng.nextFloat(),
                speed = 0.18f + rng.nextFloat() * 0.24f,
                radiusDp = 1.2f + rng.nextFloat() * 1.8f,
                swayAmp = 2.5f + rng.nextFloat() * 4.5f
            )
        }
    }
    var phase by remember { mutableFloatStateOf(0f) }
    val dragFactor by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "sliderParticleBoost"
    )

    LaunchedEffect(isDragging, fillFraction > 0.02f) {
        if (fillFraction <= 0.02f && !isDragging) return@LaunchedEffect
        var lastNs = System.nanoTime()
        while (isActive) {
            withFrameNanos { now ->
                val dt = ((now - lastNs).coerceIn(0L, 48_000_000L)) / 1_000_000_000f
                lastNs = now
                val rate = if (isDragging) 1.55f else 0.55f
                phase = (phase + dt * rate) % 1000f
            }
            if (!isDragging) delay(16)
        }
    }

    Canvas(modifier = modifier) {
        val clampedFill = fillFraction.coerceIn(0.02f, 1f)
        val fillTopY = size.height * (1f - clampedFill)
        val fillHeight = (size.height - fillTopY).coerceAtLeast(6f)

        // Subtle luminous meniscus line at the top edge of the slider liquid fill
        val meniscusAlpha = (0.35f + 0.55f * dragFactor).coerceIn(0f, 0.9f)
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, particleColor.copy(alpha = meniscusAlpha), Color.White.copy(alpha = meniscusAlpha), Color.Transparent)
            ),
            start = Offset(4.dp.toPx(), fillTopY),
            end = Offset(size.width - 4.dp.toPx(), fillTopY),
            strokeWidth = (1.2.dp + 1.1.dp * dragFactor).toPx()
        )

        seeds.forEachIndexed { idx, s ->
            val localProg = (s.yPhase + phase * s.speed) % 1f
            val py = size.height - localProg * fillHeight
            val sway = sin((phase * 2.4f + idx) * 1.6f) * s.swayAmp.dp.toPx()
            val px = (size.width * s.xFrac + sway).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
            val fadeEdge = sin(localProg * PI.toFloat()).coerceIn(0f, 1f)
            val alpha = fadeEdge * (0.28f + 0.58f * dragFactor)
            val rPx = s.radiusDp.dp.toPx() * (0.85f + 0.45f * dragFactor)
            val dotColor = if (idx % 3 == 0) Color.White else particleColor
            drawCircle(
                color = dotColor.copy(alpha = alpha),
                radius = rPx,
                center = Offset(px, py)
            )
            if (isDragging && idx % 2 == 0) {
                drawCircle(
                    color = particleColor.copy(alpha = alpha * 0.35f),
                    radius = rPx * 2.2f,
                    center = Offset(px, py)
                )
            }
        }
    }
}

private data class MusicParticleSeed(
    val tOffset: Float,
    val yDrift: Float,
    val speed: Float,
    val radiusDp: Float,
    val colorSlot: Int
)

/**
 * Interactive Media Player playing bar with AI-extracted thumbnail color gradients & particles.
 */
@Composable
fun MusicBarParticleProgress(
    progress: Float,
    isPlaying: Boolean,
    paletteColors: List<Color>,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedPalette = remember(paletteColors) {
        when {
            paletteColors.size >= 2 -> paletteColors
            paletteColors.size == 1 -> listOf(paletteColors.first(), Color.White)
            else -> listOf(Color(0xFF38BDF8), Color(0xFFA855F7), Color.White)
        }
    }
    var phase by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    val seeds = remember {
        val rng = Random(9191)
        List(20) { i ->
            MusicParticleSeed(
                tOffset = rng.nextFloat(),
                yDrift = (rng.nextFloat() - 0.5f) * 2f,
                speed = 0.25f + rng.nextFloat() * 0.45f,
                radiusDp = 1.1f + rng.nextFloat() * 1.7f,
                colorSlot = i
            )
        }
    }

    LaunchedEffect(isPlaying, dragging) {
        var lastNs = System.nanoTime()
        while (isActive) {
            withFrameNanos { now ->
                val dt = ((now - lastNs).coerceIn(0L, 48_000_000L)) / 1_000_000_000f
                lastNs = now
                val spd = when {
                    dragging -> 2.1f
                    isPlaying -> 1.15f
                    else -> 0.28f
                }
                phase = (phase + dt * spd) % 1000f
            }
            if (!isPlaying && !dragging) delay(28)
        }
    }

    val clampedProgress = progress.coerceIn(0.02f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onSeek((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cy = size.height * 0.5f
            val trackH = 3.2.dp.toPx()
            val padX = 2.dp.toPx()
            val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
            val fillW = trackW * clampedProgress
            val headX = padX + fillW

            // Track background
            drawRoundRect(
                color = Color.White.copy(alpha = 0.16f),
                topLeft = Offset(padX, cy - trackH * 0.5f),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackH * 0.5f)
            )

            // Active progress bar tinted by AI-extracted thumbnail palette
            val primary = resolvedPalette.first()
            val secondary = resolvedPalette.getOrElse(1) { primary }
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(primary, secondary, Color.White.copy(alpha = 0.92f)),
                    startX = padX,
                    endX = (headX + 8f).coerceAtLeast(padX + 1f)
                ),
                topLeft = Offset(padX, cy - trackH * 0.5f),
                size = Size(fillW.coerceAtLeast(trackH), trackH),
                cornerRadius = CornerRadius(trackH * 0.5f)
            )

            // Drifting AI-colored particles along the active bar & bursting near playhead
            val intensity = when {
                dragging -> 1.0f
                isPlaying -> 0.85f
                else -> 0.35f
            }
            seeds.forEach { s ->
                val col = resolvedPalette[s.colorSlot % resolvedPalette.size]
                val p = (s.tOffset + phase * s.speed) % 1f
                val isPlayheadSpark = s.colorSlot % 3 == 0
                val px = if (isPlayheadSpark) {
                    (headX + (p - 0.15f) * 18.dp.toPx() * (if (s.yDrift >= 0f) 1f else -1f))
                        .coerceIn(padX, size.width - padX)
                } else {
                    padX + p * fillW.coerceAtLeast(12.dp.toPx())
                }
                val spread = (if (isPlayheadSpark) 7.5.dp.toPx() else 5.0.dp.toPx()) * intensity
                val py = cy + sin((phase * 3.1f + s.colorSlot).toDouble()).toFloat() * spread * s.yDrift
                val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f) * intensity
                val rPx = s.radiusDp.dp.toPx() * (if (dragging) 1.25f else 1f)
                drawCircle(
                    color = col.copy(alpha = alpha * 0.92f),
                    radius = rPx,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = col.copy(alpha = alpha * 0.28f),
                    radius = rPx * 2.2f,
                    center = Offset(px, py)
                )
            }

            // Luminous playhead dot
            val headR = if (dragging) 5.5.dp.toPx() else 4.2.dp.toPx()
            drawCircle(
                color = secondary.copy(alpha = 0.42f * intensity),
                radius = headR * 2.1f,
                center = Offset(headX, cy)
            )
            drawCircle(
                color = Color.White,
                radius = headR,
                center = Offset(headX, cy)
            )
        }
    }
}

/**
 * 3-Mode Color & AI Theme Chooser Dialog:
 *  Mode 0: Wallpaper AI Color Chooser (Home or Lock wallpaper)
 *  Mode 1: Custom Image AI Color Chooser (Android Photo Picker -> AI color extraction)
 *  Mode 2: Custom Manual Color Chooser (Interactive Hue/Sat/Brightness + Swatches)
 */
@Composable
fun XosColorThemeChooserDialog(
    ctx: Context,
    cfg: Cfg,
    homeWall: ImageBitmap?,
    lockWall: ImageBitmap?,
    onDismiss: () -> Unit,
    onApplied: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val glassSp = remember { ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE) }
    val lockSp = remember { ctx.getSharedPreferences("xos_lock_prefs", Context.MODE_PRIVATE) }
    remember { XosWallpaperThemeEngine.loadSavedTheme(glassSp); true }

    var selectedTab by remember { mutableIntStateOf(XosWallpaperThemeEngine.activeThemeMode.coerceIn(0, 2)) }

    // Mode 0 state: Wallpaper AI
    var wallSourceIndex by remember { mutableIntStateOf(0) } // 0 = Home, 1 = Lock
    val activeWallBmp = remember(wallSourceIndex, homeWall, lockWall) {
        when (wallSourceIndex) {
            1 -> lockWall?.asAndroidBitmap() ?: homeWall?.asAndroidBitmap()
            else -> homeWall?.asAndroidBitmap() ?: lockWall?.asAndroidBitmap()
        }
    }
    var wallTheme by remember { mutableStateOf<ExtractedWallpaperTheme?>(null) }
    var wallPrimaryIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(activeWallBmp) {
        val bmp = activeWallBmp ?: return@LaunchedEffect
        wallTheme = XosWallpaperThemeEngine.extractThemeFromBitmap(bmp, cfg.apiKey.v)
        wallPrimaryIdx = 0
    }

    // Mode 1 state: Custom Image AI via zero-permission PickVisualMedia
    var pickedImageBmp by remember { mutableStateOf<Bitmap?>(null) }
    var pickedImageTheme by remember { mutableStateOf<ExtractedWallpaperTheme?>(null) }
    var pickedPrimaryIdx by remember { mutableIntStateOf(0) }
    var loadingImage by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            loadingImage = true
            scope.launch {
                val bmp = decodeSampledBitmap(ctx, uri, 512)
                pickedImageBmp = bmp
                pickedImageTheme = bmp?.let { XosWallpaperThemeEngine.extractThemeFromBitmap(it, cfg.apiKey.v) }
                pickedPrimaryIdx = 0
                loadingImage = false
            }
        }
    }

    // Mode 2 state: Custom Manual Color
    val initAccent = remember {
        XosWallpaperThemeEngine.activeThemeAccentArgb.takeIf { it != 0 } ?: 0xFF00E5FF.toInt()
    }
    val initHsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initAccent, it) }
    }
    var manualHue by remember { mutableFloatStateOf(initHsv[0]) }
    var manualSat by remember { mutableFloatStateOf(initHsv[1].coerceIn(0.15f, 1f)) }
    var manualVal by remember { mutableFloatStateOf(initHsv[2].coerceIn(0.35f, 1f)) }
    var secondaryHueOffset by remember { mutableFloatStateOf(38f) }

    val manualPrimaryArgb = android.graphics.Color.HSVToColor(floatArrayOf(manualHue, manualSat, manualVal))
    val manualSecondaryArgb = android.graphics.Color.HSVToColor(
        floatArrayOf((manualHue + secondaryHueOffset) % 360f, manualSat, manualVal)
    )
    val manualHex = remember(manualPrimaryArgb) { "#%06X".format(0xFFFFFF and manualPrimaryArgb) }

    var clearGlassMode by remember { mutableStateOf(cfg.iconStyle.v == 2) }
    var selectedOsStyle by remember { mutableStateOf(VoidOsStyleStore.current) }
    val activeGlassCfg by VoidyGlassConfig.state.collectAsState()
    val palette = rememberPopupGlassPalette()
    val applyExtracted: (ExtractedWallpaperTheme, Int, Int) -> Unit = { theme, selIdx, mode ->
        val reordered = buildList {
            val chosen = theme.swatches.getOrElse(selIdx) { theme.accentArgb }
            add(chosen)
            theme.swatches.forEach { if (it != chosen && it !in this) add(it) }
        }
        val secondary = reordered.getOrElse(1) { reordered.first() }
        XosWallpaperThemeEngine.applyManualColorTheme(
            primaryArgb = reordered.first(),
            secondaryArgb = secondary,
            name = theme.name,
            sp = glassSp,
            lockConfig = LockCustomConfig(lockSp),
            sourceMode = mode,
            fullPaletteArgb = reordered,
            ctx = ctx
        )
    }

    XosSettingsModalSheet(
        title = "AI & Color Studio",
        subtitle = "Auto 5-color wallpaper palette • Custom Image • Manual",
        onDismiss = onDismiss,
        palette = palette,
        testTag = "ai_color_studio_sheet",
        footer = {
            when (selectedTab) {
                0 -> {
                    val theme = wallTheme
                    XosSettingsActionPill(
                        label = "Close",
                        onClick = onDismiss,
                        palette = palette,
                        modifier = Modifier.weight(0.75f)
                    )
                    if (theme != null) {
                        XosSettingsActionPill(
                            label = "Apply Wallpaper AI",
                            primary = true,
                            onClick = {
                                applyExtracted(theme, wallPrimaryIdx, 0)
                                Toast.makeText(ctx, "Applied Wallpaper AI: ${theme.name}", Toast.LENGTH_SHORT).show()
                                onApplied()
                                onDismiss()
                            },
                            palette = palette,
                            modifier = Modifier.weight(1.25f),
                            testTag = "apply_extracted_theme_btn"
                        )
                    }
                }
                1 -> {
                    val imgTheme = pickedImageTheme
                    XosSettingsActionPill(
                        label = "Close",
                        onClick = onDismiss,
                        palette = palette,
                        modifier = Modifier.weight(0.75f)
                    )
                    if (imgTheme != null) {
                        XosSettingsActionPill(
                            label = "Apply Image AI",
                            primary = true,
                            onClick = {
                                applyExtracted(imgTheme, pickedPrimaryIdx, 1)
                                Toast.makeText(ctx, "Applied Image AI: ${imgTheme.name}", Toast.LENGTH_SHORT).show()
                                onApplied()
                                onDismiss()
                            },
                            palette = palette,
                            modifier = Modifier.weight(1.25f),
                            testTag = "apply_extracted_theme_btn"
                        )
                    }
                }
                else -> {
                    XosSettingsActionPill(
                        label = "Close",
                        onClick = onDismiss,
                        palette = palette,
                        modifier = Modifier.weight(0.75f)
                    )
                    XosSettingsActionPill(
                        label = "Apply Custom Color",
                        primary = true,
                        onClick = {
                            XosWallpaperThemeEngine.applyManualColorTheme(
                                primaryArgb = manualPrimaryArgb,
                                secondaryArgb = manualSecondaryArgb,
                                name = "Custom $manualHex",
                                sp = glassSp,
                                lockConfig = LockCustomConfig(lockSp),
                                sourceMode = 2,
                                ctx = ctx
                            )
                            Toast.makeText(ctx, "Applied Manual Color: $manualHex", Toast.LENGTH_SHORT).show()
                            onApplied()
                            onDismiss()
                        },
                        palette = palette,
                        modifier = Modifier.weight(1.25f),
                        testTag = "apply_manual_color_btn"
                    )
                }
            }
        }
    ) {
        // VoidUI OS Style & Icon Studio (Balanced • iOS • HyperOS • ColorOS • XOS)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1A2230).copy(alpha = 0.72f),
                            selectedOsStyle.primaryColor.copy(alpha = 0.14f),
                            Color(0xFF0E131D).copy(alpha = 0.80f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.56f),
                            Color.White.copy(alpha = 0.16f),
                            selectedOsStyle.primaryColor.copy(alpha = 0.42f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(14.dp)
                .testTag("voidui_os_style_studio_card"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.controlTrack.copy(alpha = 0.72f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "VoidUI • ${selectedOsStyle.label}",
                        color = palette.inkPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedOsStyle.subtitle,
                        color = palette.inkSecondary,
                        fontSize = 11.sp,
                        maxLines = 2
                    )
                }
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF1F2633), Color(0xFF0B0E14)))
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(18.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.img_voidui_mark),
                        contentDescription = "VoidUI Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Switchable OS Style Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoidOsStyle.entries.forEach { style ->
                    val sel = selectedOsStyle == style
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(CircleShape)
                            .background(
                                if (sel) style.primaryColor else palette.controlTrack
                            )
                            .border(
                                width = if (sel) 1.dp else 0.7.dp,
                                color = if (sel) Color.White.copy(alpha = 0.72f) else palette.cardBorder,
                                shape = CircleShape
                            )
                            .clickable {
                                selectedOsStyle = style
                                VoidOsStyleStore.apply(ctx, style)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("os_style_chip_${style.name}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = style.label,
                            color = if (sel) Color.White else palette.inkPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = "Icon Pack",
                color = palette.inkPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )

            // Live 4x3 neutral Crystal Liquid Glass squircle Icon Pack preview
            val previewPlateCfg = GlassTheme.config(GlassSlot.IconPlates).let { basePlate ->
                if (clearGlassMode) {
                    basePlate.copy(
                        tint = Color.White.copy(alpha = 0.055f),
                        blurDp = activeGlassCfg.blurDp.coerceAtMost(5.5f),
                        strengthDp = max(basePlate.strengthDp, 28f),
                        bevelDp = max(basePlate.bevelDp, 22f)
                    )
                } else {
                    basePlate.copy(
                        tint = Color(0xFFE2E8F0).copy(alpha = 0.14f),
                        blurDp = activeGlassCfg.blurDp.coerceAtLeast(6f),
                        strengthDp = max(basePlate.strengthDp, 28f),
                        bevelDp = max(basePlate.bevelDp, 22f)
                    )
                }
            }
            val styleAccent = selectedOsStyle.primaryColor
            val styleSecondary = selectedOsStyle.secondaryColor
            val stylePositive = selectedOsStyle.positiveColor
            val iconPackPreview = listOf(
                Triple("Phone", Icons.Rounded.Call, stylePositive),
                Triple("Messages", Icons.Rounded.ChatBubble, styleAccent),
                Triple("Camera", Icons.Rounded.PhotoCamera, Color(0xFFE2E8F0)),
                Triple("Gallery", Icons.Rounded.Photo, styleSecondary),
                Triple("Music", Icons.Rounded.MusicNote, Color(0xFFF43F5E)),
                Triple("Chrome", Icons.Rounded.Public, styleAccent),
                Triple("WhatsApp", Icons.Rounded.Forum, Color(0xFF10B981)),
                Triple("Settings", Icons.Rounded.Settings, Color(0xFFCBD5E1)),
                Triple("Notes", Icons.Rounded.EditNote, Color(0xFFF59E0B)),
                Triple("Files", Icons.Rounded.Folder, styleSecondary),
                Triple("XArena", Icons.Rounded.SportsEsports, styleAccent),
                Triple("VoidUI Core", Icons.Rounded.AutoAwesome, Color(0xFFF8FAFC))
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                iconPackPreview.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowItems.forEach { (label, vec, glyphTint) ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .liquidGlass(previewPlateCfg, RoundedCornerShape(15.dp))
                                        .border(
                                            1.dp,
                                            Brush.linearGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.72f),
                                                    Color.White.copy(alpha = 0.16f),
                                                    Color.White.copy(alpha = 0.36f)
                                                )
                                            ),
                                            RoundedCornerShape(15.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(vec, contentDescription = label, tint = glyphTint, modifier = Modifier.size(23.dp))
                                }
                                Text(
                                    text = label,
                                    color = palette.inkSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Crystal Clear" to true, "Frosted Satin" to false).forEach { (lbl, isClear) ->
                    val sel = clearGlassMode == isClear
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(CircleShape)
                            .background(if (sel) styleAccent else palette.controlTrack)
                            .border(
                                width = if (sel) 1.dp else 0.7.dp,
                                color = if (sel) Color.White.copy(alpha = 0.72f) else palette.cardBorder,
                                shape = CircleShape
                            )
                            .clickable {
                                clearGlassMode = isClear
                                if (isClear) VoidyGlassConfig.applyFlagshipClear(ctx) else VoidyGlassConfig.applyFlagshipFrosted(ctx)
                                cfg.iconStyle.set(if (isClear) 2 else 1)
                            }
                            .testTag(if (isClear) "voidui_glass_clear_pill" else "voidui_glass_frosted_pill"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            lbl,
                            color = if (sel) Color.White else palette.inkPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(listOf(styleAccent, styleSecondary))
                    )
                    .clickable {
                        VoidOsStyleStore.apply(ctx, selectedOsStyle)
                        if (clearGlassMode) VoidyGlassConfig.applyFlagshipClear(ctx) else VoidyGlassConfig.applyFlagshipFrosted(ctx)
                        cfg.iconStyle.set(if (clearGlassMode) 2 else 1)
                        XosWallpaperThemeEngine.applyManualColorTheme(
                            primaryArgb = selectedOsStyle.paletteArgb[0],
                            secondaryArgb = selectedOsStyle.paletteArgb[1],
                            name = "VoidUI ${selectedOsStyle.label}",
                            sp = glassSp,
                            lockConfig = LockCustomConfig(lockSp),
                            sourceMode = 2,
                            fullPaletteArgb = selectedOsStyle.paletteArgb,
                            ctx = ctx
                        )
                        WallpaperStore.saveResource(ctx, com.example.R.drawable.img_voidui_flagship_wp, WallpaperTarget.BOTH)
                        Toast.makeText(ctx, "VoidUI ${selectedOsStyle.label} applied", Toast.LENGTH_SHORT).show()
                        onApplied()
                        onDismiss()
                    }
                    .testTag("apply_voidui_style_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Apply ${selectedOsStyle.label} Style",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "iOS • HyperOS • ColorOS • XOS • Flagship Wallpaper Included",
                color = palette.inkSecondary,
                fontSize = 10.5.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        // 3 Mode Selector Tabs (Pixel + iOS segmented capsule)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.controlTrack)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Wallpaper AI", "Image AI", "Manual").forEachIndexed { idx, label ->
                val sel = selectedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) palette.cardSurface else Color.Transparent)
                        .border(
                            width = if (sel) 0.8.dp else 0.dp,
                            color = if (sel) palette.cardBorder else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { selectedTab = idx }
                        .testTag("theme_mode_tab_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (sel) palette.accent else palette.inkSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        when (selectedTab) {
            // MODE 0: Wallpaper AI Color Chooser
            0 -> {
                XosSettingsPreferenceGroup(title = "Source & Preview", palette = palette) {
                    XosSegmentedPillSelector(
                        options = listOf("Home Wallpaper", "Lock Wallpaper"),
                        selectedIndex = wallSourceIndex.coerceIn(0, 1),
                        onSelect = { wallSourceIndex = it },
                        palette = palette,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val previewBmp = if (wallSourceIndex == 1) lockWall ?: homeWall else homeWall ?: lockWall
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp,
                            contentDescription = "Wallpaper preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(0.75.dp, palette.cardBorder, RoundedCornerShape(16.dp))
                        )
                    }
                }

                val theme = wallTheme
                if (theme != null) {
                    ExtractedThemePaletteSection(
                        theme = theme,
                        selectedIdx = wallPrimaryIdx,
                        onSelectIdx = { wallPrimaryIdx = it },
                        palette = palette
                    )
                } else {
                    XosSettingsPreferenceGroup(palette = palette) {
                        Text("Load a wallpaper to extract AI swatches.", color = palette.inkSecondary, fontSize = 13.sp)
                    }
                }
            }

            // MODE 1: Custom Image AI Color Chooser
            1 -> {
                XosSettingsPreferenceGroup(title = "Custom Image", palette = palette) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 104.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.controlTrack)
                            .border(0.8.dp, palette.cardBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .padding(14.dp)
                            .testTag("pick_custom_ai_image_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val bmp = pickedImageBmp
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Chosen image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                Icon(Icons.Rounded.AddPhotoAlternate, null, tint = palette.accent, modifier = Modifier.size(32.dp))
                            }
                            Text(
                                when {
                                    loadingImage -> "Analyzing colors with AI..."
                                    bmp == null -> "Pick Any Photo / Album Art / Image"
                                    else -> "Tap to Pick Another Image"
                                },
                                color = palette.inkPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                val imgTheme = pickedImageTheme
                if (imgTheme != null) {
                    ExtractedThemePaletteSection(
                        theme = imgTheme,
                        selectedIdx = pickedPrimaryIdx,
                        onSelectIdx = { pickedPrimaryIdx = it },
                        palette = palette
                    )
                }
            }

            // MODE 2: Custom Manual Color Chooser
            else -> {
                val primaryColor = Color(manualPrimaryArgb)
                val secondaryColor = Color(manualSecondaryArgb)

                XosSettingsPreferenceGroup(title = "Live Preview", palette = palette) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(primaryColor.copy(0.22f), secondaryColor.copy(0.18f))))
                            .border(0.8.dp, palette.cardBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(primaryColor)
                                .border(1.5.dp, Color.White, CircleShape)
                        )
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(secondaryColor)
                                .border(1.dp, Color.White.copy(0.85f), CircleShape)
                        )
                        Column(Modifier.weight(1f)) {
                            Text("Custom Color ($manualHex)", color = palette.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Generates 5 harmonic tones for pop-ups & glass", color = palette.inkSecondary, fontSize = 11.sp)
                        }
                    }

                    val presets = listOf(
                        0xFF007AFF.toInt(), 0xFF6352C7.toInt(), 0xFF10B981.toInt(),
                        0xFFF59E0B.toInt(), 0xFFF43F5E.toInt(), 0xFF38BDF8.toInt(),
                        0xFFA855F7.toInt()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        presets.forEach { argb ->
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (argb == manualPrimaryArgb) 2.5.dp else 0.9.dp,
                                        color = if (argb == manualPrimaryArgb) palette.inkPrimary else Color.White,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        val h = FloatArray(3)
                                        android.graphics.Color.colorToHSV(argb, h)
                                        manualHue = h[0]
                                        manualSat = h[1]
                                        manualVal = h[2]
                                    }
                            )
                        }
                    }
                }

                XosSettingsPreferenceGroup(title = "Tune Color", palette = palette) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Red, Color.Yellow, Color.Green,
                                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                    )
                                )
                            )
                    )
                    XosExpressiveSliderRow(
                        title = "Hue",
                        value = manualHue,
                        valueRange = 0f..360f,
                        valueText = "${manualHue.toInt()}°",
                        palette = palette,
                        onValueChange = { manualHue = it }
                    )
                    XosExpressiveSliderRow(
                        title = "Saturation",
                        value = manualSat,
                        valueRange = 0f..1f,
                        valueText = "${(manualSat * 100).toInt()}%",
                        palette = palette,
                        onValueChange = { manualSat = it }
                    )
                    XosExpressiveSliderRow(
                        title = "Brightness",
                        value = manualVal,
                        valueRange = 0.25f..1f,
                        valueText = "${(manualVal * 100).toInt()}%",
                        palette = palette,
                        onValueChange = { manualVal = it }
                    )
                    XosExpressiveSliderRow(
                        title = "Harmonic Shift",
                        value = secondaryHueOffset,
                        valueRange = 0f..180f,
                        valueText = "+${secondaryHueOffset.toInt()}°",
                        palette = palette,
                        onValueChange = { secondaryHueOffset = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtractedThemePaletteSection(
    theme: ExtractedWallpaperTheme,
    selectedIdx: Int,
    onSelectIdx: (Int) -> Unit,
    palette: PopupGlassPalette
) {
    XosSettingsPreferenceGroup(
        title = "5 AI Colors • ${theme.name}",
        palette = palette
    ) {
        Text(
            text = "Tap primary swatch; all 5 tint pop-ups & glass",
            color = palette.inkSecondary,
            fontSize = 12.sp
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            theme.swatches.forEachIndexed { idx, argb ->
                val sel = idx == selectedIdx
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (sel) 2.5.dp else 1.dp,
                            color = if (sel) palette.inkPrimary else Color.White.copy(alpha = 0.85f),
                            shape = CircleShape
                        )
                        .clickable { onSelectIdx(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    if (sel) {
                        val c = Color(argb)
                        val lum = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Selected color",
                            tint = if (lum > 0.65f) Color(0xFF111111) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private suspend fun decodeSampledBitmap(ctx: Context, uri: Uri, maxDim: Int): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()
}
