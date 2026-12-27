package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint as ComposePaint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.GlassQuality
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class FodColorMode(val id: Int, val label: String) {
    SUBJECT(0, "Subject Colours"),
    WHITE(1, "Pure White"),
    ACCENT(2, "Theme Accent");

    companion object {
        fun fromId(id: Int): FodColorMode = entries.firstOrNull { it.id == id } ?: SUBJECT
    }
}

enum class FodParticleShape(val id: Int, val label: String) {
    DOTS(0, "Dots"),
    SHORT_LINES(1, "Short Lines");

    companion object {
        fun fromId(id: Int): FodParticleShape = entries.firstOrNull { it.id == id } ?: DOTS
    }
}

data class FodConfig(
    val particleCount: Int = 1400,
    val particleSizeDp: Float = 2.4f,
    val speed: Float = 1.0f,
    val colorMode: FodColorMode = FodColorMode.SUBJECT,
    val hazeStrength: Float = 0.85f,
    val durationMs: Int = 2400,
    val pinchDepth: Float = 1.0f,
    val shape: FodParticleShape = FodParticleShape.DOTS,
    val hapticsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true
)

object FodPrefs {
    private const val PREFS = "xos_fod_prefs"

    fun load(ctx: Context): FodConfig {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return FodConfig(
            particleCount = sp.getInt("count", 1400).coerceIn(400, 3000),
            particleSizeDp = sp.getFloat("size_dp", 2.4f).coerceIn(1.2f, 5.0f),
            speed = sp.getFloat("speed", 1.0f).coerceIn(0.4f, 2.2f),
            colorMode = FodColorMode.fromId(sp.getInt("color_mode", FodColorMode.SUBJECT.id)),
            hazeStrength = sp.getFloat("haze", 0.85f).coerceIn(0f, 1.2f),
            durationMs = sp.getInt("duration_ms", 2400).coerceIn(1200, 4200),
            pinchDepth = sp.getFloat("pinch_depth", 1.0f).coerceIn(0.2f, 1.5f),
            shape = FodParticleShape.fromId(sp.getInt("shape", FodParticleShape.DOTS.id)),
            hapticsEnabled = sp.getBoolean("haptics", true),
            sfxEnabled = sp.getBoolean("sfx", true)
        )
    }

    fun save(ctx: Context, cfg: FodConfig) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("count", cfg.particleCount.coerceIn(400, 3000))
            .putFloat("size_dp", cfg.particleSizeDp.coerceIn(1.2f, 5.0f))
            .putFloat("speed", cfg.speed.coerceIn(0.4f, 2.2f))
            .putInt("color_mode", cfg.colorMode.id)
            .putFloat("haze", cfg.hazeStrength.coerceIn(0f, 1.2f))
            .putInt("duration_ms", cfg.durationMs.coerceIn(1200, 4200))
            .putFloat("pinch_depth", cfg.pinchDepth.coerceIn(0.2f, 1.5f))
            .putInt("shape", cfg.shape.id)
            .putBoolean("haptics", cfg.hapticsEnabled)
            .putBoolean("sfx", cfg.sfxEnabled)
            .apply()
    }

    fun scaledParticleCount(baseCount: Int, perfProfile: Int): Int {
        val factor = when (LiquidGlassPerformance.quality(perfProfile)) {
            GlassQuality.High -> 1.0f
            GlassQuality.Balanced -> 0.72f
            GlassQuality.Low -> 0.42f
        }
        return (baseCount * factor).roundToInt().coerceIn(400, 3000)
    }
}

data class FodFieldBuffers(
    val maskA: FloatArray,
    val rgb: IntArray,
    val mw: Int,
    val mh: Int
)

/**
 * Legacy-compatible flow-field particle engine preserved for external callers/tests.
 */
class FodParticles(
    val n: Int,
    val w: Float,
    val h: Float,
    val maskA: FloatArray,
    val rgb: IntArray,
    val mw: Int,
    val mh: Int
) {
    val x = FloatArray(n) { w * 0.5f + (Random.nextFloat() - 0.5f) * w * 0.28f }
    val y = FloatArray(n) { h * 0.5f + (Random.nextFloat() - 0.5f) * h * 0.28f }
    val vx = FloatArray(n)
    val vy = FloatArray(n)
    val tint = FloatArray(n)
    private val seed = FloatArray(n) { Random.nextFloat() * 6.28318f }
    val sizeMul = FloatArray(n) { 0.65f + Random.nextFloat() * 0.75f }

    private fun idx(i: Int): Int {
        val mx = ((x[i] / max(1f, w)) * (mw - 1)).toInt().coerceIn(0, mw - 1)
        val my = ((y[i] / max(1f, h)) * (mh - 1)).toInt().coerceIn(0, mh - 1)
        return my * mw + mx
    }

    fun step(dt: Float, t: Float, speed: Float, colorTransferActive: Boolean = true) {
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        for (i in 0 until n) {
            val a = sin(x[i] * 0.004f + t * 0.6f + seed[i]) + cos(y[i] * 0.004f - t * 0.5f)
            val dx = cos(a * 1.7f) * 90f * speed * safeDt
            val dy = sin(a * 1.7f) * 90f * speed * safeDt
            vx[i] = dx
            vy[i] = dy
            x[i] = ((x[i] + dx) % w + w) % w
            y[i] = ((y[i] + dy) % h + h) % h

            if (colorTransferActive) {
                val cell = idx(i)
                tint[i] = if (maskA[cell] > 0.5f) {
                    min(1f, tint[i] + safeDt * 1.15f)
                } else {
                    max(0f, tint[i] - safeDt * 1.6f)
                }
            } else {
                tint[i] = max(0f, tint[i] - safeDt * 2.0f)
            }
        }
    }

    fun color(i: Int, mode: FodColorMode = FodColorMode.SUBJECT, accentColor: Color = Color(0xFF00E5FF)): Color {
        return when (mode) {
            FodColorMode.WHITE -> Color.White
            FodColorMode.ACCENT -> lerp(Color.White, accentColor, tint[i])
            FodColorMode.SUBJECT -> {
                val target = Color(rgb[idx(i)])
                lerp(Color.White, target, tint[i])
            }
        }
    }
}

/**
 * Fixed-capacity primitive-backed particle pool for the 1200ms XOS Depth Apply choreography.
 * Zero per-frame heap allocations during rendering.
 */
class DepthApplyParticlePool(val capacity: Int = 48) {
    val xNorm = FloatArray(capacity)
    val yNorm = FloatArray(capacity)
    val angleRad = FloatArray(capacity)
    val driftDp = FloatArray(capacity)
    val radiusDp = FloatArray(capacity)
    val baseAlpha = FloatArray(capacity)
    val delayFrac = FloatArray(capacity)
    val isCyan = BooleanArray(capacity)

    fun seedFromMask(maskA: FloatArray?, mw: Int, mh: Int, rng: Random = Random(2026)) {
        if (maskA == null || mw <= 2 || mh <= 2 || maskA.size < mw * mh) {
            seedFallbackOval(rng)
            return
        }

        // Collect silhouette contour pixels & interior pixels without large per-frame structures
        val contourX = FloatArray(256)
        val contourY = FloatArray(256)
        var contourCount = 0

        val insideX = FloatArray(256)
        val insideY = FloatArray(256)
        var insideCount = 0

        val stepY = max(1, mh / 64)
        val stepX = max(1, mw / 64)
        for (y in 1 until mh - 1 step stepY) {
            for (x in 1 until mw - 1 step stepX) {
                val a = maskA[y * mw + x]
                if (a > 0.35f) {
                    val left = maskA[y * mw + (x - 1)]
                    val right = maskA[y * mw + (x + 1)]
                    val up = maskA[(y - 1) * mw + x]
                    val down = maskA[(y + 1) * mw + x]
                    val isEdge = left < 0.35f || right < 0.35f || up < 0.35f || down < 0.35f
                    if (isEdge) {
                        if (contourCount < contourX.size) {
                            contourX[contourCount] = x.toFloat() / mw.toFloat()
                            contourY[contourCount] = y.toFloat() / mh.toFloat()
                            contourCount++
                        } else {
                            val slot = rng.nextInt(contourX.size)
                            contourX[slot] = x.toFloat() / mw.toFloat()
                            contourY[slot] = y.toFloat() / mh.toFloat()
                        }
                    } else {
                        if (insideCount < insideX.size) {
                            insideX[insideCount] = x.toFloat() / mw.toFloat()
                            insideY[insideCount] = y.toFloat() / mh.toFloat()
                            insideCount++
                        } else if (rng.nextInt(4) == 0) {
                            val slot = rng.nextInt(insideX.size)
                            insideX[slot] = x.toFloat() / mw.toFloat()
                            insideY[slot] = y.toFloat() / mh.toFloat()
                        }
                    }
                }
            }
        }

        if (contourCount == 0 && insideCount == 0) {
            seedFallbackOval(rng)
            return
        }

        val contourTarget = ((capacity * 3) / 4).coerceAtMost(capacity)
        for (i in 0 until capacity) {
            val useContour = i < contourTarget && contourCount > 0
            val px: Float
            val py: Float
            if (useContour) {
                val pick = rng.nextInt(contourCount)
                px = contourX[pick]
                py = contourY[pick]
            } else if (insideCount > 0) {
                val pick = rng.nextInt(insideCount)
                px = insideX[pick]
                py = insideY[pick]
            } else {
                val pick = rng.nextInt(contourCount)
                px = contourX[pick]
                py = contourY[pick]
            }

            xNorm[i] = px.coerceIn(0.03f, 0.97f)
            yNorm[i] = py.coerceIn(0.05f, 0.95f)
            // Drift gently upward and outward from center-bottom subject anchor
            val dx = px - 0.5f
            val dy = (py - 0.56f) - 0.32f
            val baseAngle = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat()
            angleRad[i] = baseAngle + (rng.nextFloat() - 0.5f) * 0.7f
            driftDp[i] = 12f + rng.nextFloat() * 12f // 12dp..24dp
            radiusDp[i] = 1.5f + rng.nextFloat() * 2.0f // 1.5dp..3.5dp
            baseAlpha[i] = 0.30f + rng.nextFloat() * 0.65f // 0.30..0.95
            delayFrac[i] = rng.nextFloat() * 0.28f
            isCyan[i] = i % 3 != 0
        }
    }

    private fun seedFallbackOval(rng: Random) {
        for (i in 0 until capacity) {
            val theta = (i.toFloat() / capacity.toFloat()) * (2f * PI.toFloat())
            xNorm[i] = (0.5f + cos(theta) * 0.25f).coerceIn(0.1f, 0.9f)
            yNorm[i] = (0.54f + sin(theta) * 0.30f).coerceIn(0.1f, 0.9f)
            angleRad[i] = theta - 0.4f
            driftDp[i] = 12f + rng.nextFloat() * 12f
            radiusDp[i] = 1.5f + rng.nextFloat() * 2.0f
            baseAlpha[i] = 0.35f + rng.nextFloat() * 0.55f
            delayFrac[i] = rng.nextFloat() * 0.25f
            isCyan[i] = i % 3 != 0
        }
    }
}

@Immutable
data class DepthApplyPhaseState(
    val progress: Float,
    val bgScale: Float,
    val bgDimAlpha: Float,
    val scanLineYFrac: Float,
    val scanLineAlpha: Float,
    val sweepFraction: Float,
    val sweepAlpha: Float,
    val contourAlpha: Float,
    val subjectScale: Float,
    val particleVisibility: Float,
    val particleTravel: Float,
    val pillAlpha: Float
)

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Pure 4-phase choreography evaluator over normalized time [0f..1f] (~1200ms).
 * Phase 1 (0–350ms, u=0.00..0.29): Background settle (1.025 -> 1.00) + soft dim + initial scan.
 * Phase 2 (250–850ms, u=0.20..0.71): Subject-clipped luminous diagonal sweep + 48 contour particles.
 * Phase 3 (550–1000ms, u=0.46..0.83): Contour edge glow (0.85 -> 0) + 3D spring subject lift (1.00 -> 1.035 -> 1.015).
 * Phase 4 (1000–1200ms, u=0.83..1.00): Everything settles cleanly to neutral (0f particle/sweep/contour alpha).
 */
fun computeDepthApplyPhases(u: Float, pinchDepth: Float = 1f): DepthApplyPhaseState {
    val p = u.coerceIn(0f, 1f)
    val depthScale = pinchDepth.coerceIn(0.4f, 1.5f)

    // Phase 1: background settles gently 1.022 -> 1.000
    val settleT = smoothStep(0f, 0.30f, p)
    val bgScale = 1f + (0.024f * depthScale) * (1f - settleT)

    // Subtle dim across isolation phases, fading completely in Phase 4
    val dimUp = smoothStep(0.02f, 0.22f, p)
    val dimDown = 1f - smoothStep(0.80f, 1.00f, p)
    val bgDimAlpha = 0.24f * dimUp * dimDown

    // Early scan band across Phase 1..2 transition
    val scanLineYFrac = ((p - 0.02f) / 0.30f).coerceIn(0f, 1f)
    val scanLineAlpha = 0.42f * smoothStep(0.02f, 0.08f, p) * (1f - smoothStep(0.24f, 0.34f, p))

    // Phase 2: diagonal cyan-white shimmer wave through subject alpha mask
    val sweepFraction = ((p - 0.18f) / 0.56f).coerceIn(0f, 1f)
    val sweepIn = smoothStep(0.18f, 0.28f, p)
    val sweepOut = 1f - smoothStep(0.64f, 0.78f, p)
    val sweepAlpha = if (p >= 0.99f) 0f else (0.90f * sweepIn * sweepOut)

    // Phase 3: Subject contour glow (alpha up to 0.85f -> 0f)
    val contourIn = smoothStep(0.42f, 0.58f, p)
    val contourOut = 1f - smoothStep(0.76f, 0.97f, p)
    val contourAlpha = if (p >= 0.99f) 0f else (0.85f * contourIn * contourOut)

    // Phase 3 -> 4: Subject bouncy 3D parallax lift (1.00 -> 1.035 -> 1.015 -> 1.00)
    val subjectScale = when {
        p < 0.44f -> 1f
        p < 0.62f -> {
            val liftT = smoothStep(0.44f, 0.62f, p)
            1f + 0.035f * depthScale * liftT
        }
        p < 0.84f -> {
            val settleLift = smoothStep(0.62f, 0.84f, p)
            1f + (0.035f * (1f - settleLift) + 0.015f * settleLift) * depthScale
        }
        else -> {
            val releaseT = smoothStep(0.84f, 1.00f, p)
            1f + 0.015f * depthScale * (1f - releaseT)
        }
    }

    // Particles (Phase 2 -> Phase 4 fade out cleanly)
    val pIn = smoothStep(0.18f, 0.32f, p)
    val pOut = 1f - smoothStep(0.74f, 0.98f, p)
    val particleVisibility = if (p >= 0.99f) 0f else (pIn * pOut)
    val particleTravel = ((p - 0.18f) / 0.80f).coerceIn(0f, 1f)

    // Subtle status glass pill during analysis & reveal
    val pillIn = smoothStep(0.22f, 0.36f, p)
    val pillOut = 1f - smoothStep(0.84f, 0.98f, p)
    val pillAlpha = if (p >= 0.99f) 0f else (pillIn * pillOut)

    return DepthApplyPhaseState(
        progress = p,
        bgScale = bgScale,
        bgDimAlpha = bgDimAlpha,
        scanLineYFrac = scanLineYFrac,
        scanLineAlpha = scanLineAlpha,
        sweepFraction = sweepFraction,
        sweepAlpha = sweepAlpha,
        contourAlpha = contourAlpha,
        subjectScale = subjectScale,
        particleVisibility = particleVisibility,
        particleTravel = particleTravel,
        pillAlpha = pillAlpha
    )
}

fun buildFodFieldBuffers(
    wall: Bitmap,
    cutout: Bitmap?,
    mask: FloatArray? = null,
    maskW: Int = 0,
    maskH: Int = 0
): FodFieldBuffers {
    val mw = (wall.width / 8).coerceIn(32, 256)
    val mh = (wall.height / 8).coerceIn(32, 256)
    val smallWall = Bitmap.createScaledBitmap(wall, mw, mh, true)
    val rgb = IntArray(mw * mh)
    smallWall.getPixels(rgb, 0, mw, 0, 0, mw, mh)
    if (smallWall !== wall && !smallWall.isRecycled) smallWall.recycle()

    val maskA = when {
        mask != null && maskW > 0 && maskH > 0 && mask.size >= maskW * maskH -> {
            IntelligentSegmentation.resampleFloatGrid(mask, maskW, maskH, mw, mh)
        }
        cutout != null && !cutout.isRecycled -> {
            val sc = Bitmap.createScaledBitmap(cutout, mw, mh, true)
            val px = IntArray(mw * mh)
            sc.getPixels(px, 0, mw, 0, 0, mw, mh)
            if (sc !== cutout && !sc.isRecycled) sc.recycle()
            FloatArray(mw * mh) { i -> ((px[i] ushr 24) and 0xFF) / 255f }
        }
        else -> {
            FloatArray(mw * mh) { idx ->
                val x = (idx % mw).toFloat() / mw
                val y = (idx / mw).toFloat() / mh
                val dx = (x - 0.5f) / 0.28f
                val dy = (y - 0.55f) / 0.36f
                if (dx * dx + dy * dy <= 1f) 0.85f else 0f
            }
        }
    }
    return FodFieldBuffers(maskA = maskA, rgb = rgb, mw = mw, mh = mh)
}

/**
 * Off-thread precomputation of a soft white feathered silhouette contour bitmap from [cutout] or [maskA].
 * Tinted cyan-white during Phase 3 so there is zero runtime blur cost per frame.
 */
fun buildSubjectContourBitmap(
    cutout: Bitmap?,
    maskA: FloatArray?,
    mw: Int,
    mh: Int
): Bitmap? {
    if (mw <= 4 || mh <= 4) return null
    val pixels = IntArray(mw * mh)
    var hasEdge = false
    if (cutout != null && !cutout.isRecycled) {
        val sc = Bitmap.createScaledBitmap(cutout, mw, mh, true)
        val raw = IntArray(mw * mh)
        sc.getPixels(raw, 0, mw, 0, 0, mw, mh)
        if (sc !== cutout && !sc.isRecycled) sc.recycle()
        for (y in 1 until mh - 1) {
            for (x in 1 until mw - 1) {
                val i = y * mw + x
                val a = (raw[i] ushr 24) and 0xFF
                if (a > 90) {
                    val nL = (raw[i - 1] ushr 24) and 0xFF
                    val nR = (raw[i + 1] ushr 24) and 0xFF
                    val nU = (raw[i - mw] ushr 24) and 0xFF
                    val nD = (raw[i + mw] ushr 24) and 0xFF
                    if (nL < 90 || nR < 90 || nU < 90 || nD < 90) {
                        pixels[i] = android.graphics.Color.WHITE
                        hasEdge = true
                    }
                }
            }
        }
    } else if (maskA != null && maskA.size >= mw * mh) {
        for (y in 1 until mh - 1) {
            for (x in 1 until mw - 1) {
                val i = y * mw + x
                if (maskA[i] > 0.35f) {
                    if (maskA[i - 1] < 0.35f || maskA[i + 1] < 0.35f || maskA[i - mw] < 0.35f || maskA[i + mw] < 0.35f) {
                        pixels[i] = android.graphics.Color.WHITE
                        hasEdge = true
                    }
                }
            }
        }
    }
    if (!hasEdge) return null

    val edgeRaw = Bitmap.createBitmap(pixels, mw, mh, Bitmap.Config.ARGB_8888)
    val glowOut = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(glowOut)
    val blurPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        maskFilter = BlurMaskFilter(3.5f, BlurMaskFilter.Blur.NORMAL)
    }
    canvas.drawBitmap(edgeRaw, 0f, 0f, blurPaint)
    canvas.drawBitmap(edgeRaw, 0f, 0f, null)
    edgeRaw.recycle()
    return glowOut
}

fun Modifier.pinch(p: Float, depth: Float = 1f): Modifier = graphicsLayer {
    val s = (1f - 0.12f * depth * p).coerceIn(0.75f, 1.02f)
    scaleX = s
    scaleY = s
    clip = p > 0.005f
    shape = RoundedCornerShape((48f * p * depth.coerceIn(0.4f, 1.4f)).coerceAtLeast(0f).dp)
}

private val depthApplyLayerPaint = ComposePaint()

/**
 * 4-Phase XOS Depth Apply Particle Overlay (~1200ms bounded Animatable, zero idle drain):
 * 1) Background settle & initial scan
 * 2) Diagonal cyan-white luminous sweep clipped strictly to subject alpha mask (`BlendMode.DstIn`) + 48 contour particles
 * 3) Subject contour edge glow + 3D subject lift + subtle "Subject Isolated • 3D Layer" glass pill
 * 4) Clean fade to 0 + confirmation haptic + `onFinished()`
 */
@Composable
fun FieldOfDepthOverlay(
    visible: Boolean,
    wallpaper: Bitmap?,
    cutout: Bitmap?,
    fodConfig: FodConfig,
    isSegmenting: Boolean = false,
    segmentationProgress: Float = 1f,
    segmentationStageLabel: String = "",
    note: String? = null,
    accentColor: Color = Color(0xFF00E5FF),
    onFinished: () -> Unit
) {
    if (!visible || wallpaper == null) return
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val reduceMotion = MotionPrefs.reduce || isSystemAnimatorScaleZero(ctx)
    val animProgress = remember { Animatable(0f) }

    val preparedAssets by produceState<Triple<FodFieldBuffers, DepthApplyParticlePool, ImageBitmap?>?>(
        initialValue = null,
        wallpaper,
        cutout
    ) {
        value = withContext(Dispatchers.Default) {
            val bufs = buildFodFieldBuffers(wallpaper, cutout)
            val pool = DepthApplyParticlePool(capacity = 48).apply {
                seedFromMask(bufs.maskA, bufs.mw, bufs.mh)
            }
            val contour = buildSubjectContourBitmap(cutout, bufs.maskA, bufs.mw, bufs.mh)?.asImageBitmap()
            Triple(bufs, pool, contour)
        }
    }

    val cutoutIb = remember(cutout) {
        cutout?.takeIf { !it.isRecycled }?.asImageBitmap()
    }

    LaunchedEffect(visible, wallpaper, cutout, isSegmenting, reduceMotion) {
        if (!visible) return@LaunchedEffect

        // Wait cleanly if live segmentation is still producing the cutout
        if (isSegmenting) {
            val waitStart = System.currentTimeMillis()
            while (isSegmenting && System.currentTimeMillis() - waitStart < 12_000L) {
                delay(32L)
            }
        }

        if (fodConfig.sfxEnabled) {
            XosSfxEngine.play(XosSfxEvent.FOD_REVEAL, ctx)
        }

        if (reduceMotion) {
            animProgress.snapTo(1f)
            if (fodConfig.hapticsEnabled) {
                triggerFodConfirmHaptic(ctx, durationMs = 24L)
            }
            delay(140L)
            onFinished()
            return@LaunchedEffect
        }

        animProgress.snapTo(0f)
        val totalMs = ((1200f / fodConfig.speed.coerceIn(0.6f, 1.8f)).roundToInt()).coerceIn(850, 1800)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = totalMs, easing = LinearEasing)
        )
        if (fodConfig.hapticsEnabled) {
            triggerFodConfirmHaptic(ctx, durationMs = 34L)
        }
        onFinished()
    }

    val phase = computeDepthApplyPhases(animProgress.value, fodConfig.pinchDepth)
    val particlePool = preparedAssets?.second
    val contourGlowIb = preparedAssets?.third
    val dpPx = with(density) { 1.dp.toPx() }
    val sizeMultiplier = (fodConfig.particleSizeDp / 2.4f).coerceIn(0.65f, 1.6f)
    val cyanPeak = Color(0xFF67E8F9)
    val whiteHot = Color(0xFFF0FDFF)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { /* capture touches cleanly during reveal */ }
            .testTag("field_of_depth_overlay")
    ) {
        // Layer A: Background wallpaper subtle settle (1.024 -> 1.00) & depth dim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = phase.bgScale
                    scaleY = phase.bgScale
                }
        ) {
            Image(
                bitmap = wallpaper.asImageBitmap(),
                contentDescription = "Depth background layer",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (phase.bgDimAlpha > 0.004f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF060B16).copy(alpha = phase.bgDimAlpha))
                )
            }
        }

        // Layer B: Isolated Foreground Subject (with Phase 3 3D lift + strict alpha-masked diagonal shimmer + contour glow)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = phase.subjectScale
                    scaleY = phase.subjectScale
                }
        ) {
            if (cutoutIb != null) {
                Image(
                    bitmap = cutoutIb,
                    contentDescription = "Isolated depth subject layer",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // GPU canvas: Phase 1 scan band, Phase 2 subject-masked diagonal wave, Phase 3 contour glow, Phase 2-4 micro-particles
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w < 2f || h < 2f) return@Canvas
                val boundsRect = Rect(0f, 0f, w, h)

                // Phase 1 translucent vertical scan pass
                if (phase.scanLineAlpha > 0.01f) {
                    val scanY = phase.scanLineYFrac * h
                    val bandH = h * 0.16f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentColor.copy(alpha = phase.scanLineAlpha * 0.45f),
                                Color.White.copy(alpha = phase.scanLineAlpha),
                                Color.Transparent
                            ),
                            startY = scanY - bandH,
                            endY = scanY + bandH * 0.5f
                        ),
                        size = size
                    )
                }

                // Compute Crop transform matching ContentScale.Crop for cutout/contour bitmaps
                fun drawCropAligned(img: ImageBitmap, alpha: Float = 1f, blendMode: BlendMode = BlendMode.SrcOver, colorFilter: ColorFilter? = null) {
                    val iw = img.width.toFloat().coerceAtLeast(1f)
                    val ih = img.height.toFloat().coerceAtLeast(1f)
                    val scale = max(w / iw, h / ih)
                    val visibleW = (w / scale).roundToInt().coerceIn(1, img.width)
                    val visibleH = (h / scale).roundToInt().coerceIn(1, img.height)
                    val srcX = ((img.width - visibleW) / 2).coerceIn(0, max(0, img.width - visibleW))
                    val srcY = ((img.height - visibleH) / 2).coerceIn(0, max(0, img.height - visibleH))
                    drawImage(
                        image = img,
                        srcOffset = IntOffset(srcX, srcY),
                        srcSize = IntSize(visibleW, visibleH),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                        alpha = alpha.coerceIn(0f, 1f),
                        blendMode = blendMode,
                        colorFilter = colorFilter
                    )
                }

                // Phase 2: Luminous diagonal cyan-white sweep clipped strictly to foreground cutout alpha mask
                if (phase.sweepAlpha > 0.01f && cutoutIb != null) {
                    val diagStart = Offset(-w * 0.25f + phase.sweepFraction * (w * 1.5f), h * 1.15f - phase.sweepFraction * (h * 1.3f))
                    val sweepSpan = w * 0.42f
                    val sweepEnd = Offset(diagStart.x + sweepSpan, diagStart.y - sweepSpan * 0.7f)
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(boundsRect, depthApplyLayerPaint)
                        drawRect(
                            brush = Brush.linearGradient(
                                0.0f to Color.Transparent,
                                0.24f to accentColor.copy(alpha = phase.sweepAlpha * 0.38f),
                                0.48f to cyanPeak.copy(alpha = phase.sweepAlpha * 0.78f),
                                0.56f to whiteHot.copy(alpha = phase.sweepAlpha),
                                0.74f to accentColor.copy(alpha = phase.sweepAlpha * 0.35f),
                                1.0f to Color.Transparent,
                                start = diagStart,
                                end = sweepEnd
                            ),
                            size = size
                        )
                        drawCropAligned(cutoutIb, alpha = 1f, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                }

                // Phase 3: Precomputed cyan-white silhouette contour glow (fades 0.85 -> 0)
                if (phase.contourAlpha > 0.01f && contourGlowIb != null) {
                    drawCropAligned(
                        img = contourGlowIb,
                        alpha = phase.contourAlpha,
                        colorFilter = ColorFilter.tint(lerp(accentColor, Color.White, 0.35f), BlendMode.SrcIn)
                    )
                }

                // Phase 2-4: Fixed-capacity 48 micro-particles anchored along subject edge
                val pool = particlePool
                if (pool != null && phase.particleVisibility > 0.01f) {
                    for (i in 0 until pool.capacity) {
                        val localT = ((phase.particleTravel - pool.delayFrac[i]) / (1f - pool.delayFrac[i])).coerceIn(0f, 1f)
                        val lifeAlpha = sin(localT * PI.toFloat()).coerceIn(0f, 1f)
                        val alpha = (pool.baseAlpha[i] * phase.particleVisibility * (0.28f + 0.72f * lifeAlpha)).coerceIn(0f, 1f)
                        if (alpha > 0.015f) {
                            val driftPx = pool.driftDp[i] * dpPx * localT
                            val px = pool.xNorm[i] * w + cos(pool.angleRad[i]) * driftPx
                            val py = pool.yNorm[i] * h + sin(pool.angleRad[i]) * driftPx
                            val rPx = pool.radiusDp[i] * sizeMultiplier * dpPx
                            val col = if (pool.isCyan[i]) lerp(cyanPeak, Color.White, 0.35f) else Color.White

                            // Subtle soft halo + crisp core (2 draws total per particle, <= 48 particles = ultra fast)
                            drawCircle(
                                color = accentColor.copy(alpha = alpha * 0.28f),
                                radius = rPx * 2.1f,
                                center = Offset(px, py)
                            )
                            drawCircle(
                                color = col.copy(alpha = alpha),
                                radius = rPx,
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }
        }

        // Top segmentation progress pill OR clean "Subject Isolated • 3D Layer" glass pill
        if (isSegmenting) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xD90A1224))
                    .border(0.9.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = segmentationStageLabel.ifBlank { "Segmenting subject..." },
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = { segmentationProgress.coerceIn(0.05f, 1f) },
                    modifier = Modifier.width(180.dp).height(4.dp).clip(CircleShape),
                    color = accentColor,
                    trackColor = Color.White.copy(alpha = 0.16f)
                )
            }
        } else if (phase.pillAlpha > 0.02f) {
            val statusText = when {
                !note.isNullOrBlank() && !note.contains("preview", ignoreCase = true) -> note
                phase.progress < 0.45f -> "Analyzing depth subject..."
                else -> "Subject Isolated • 3D Layer"
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp)
                    .graphicsLayer { alpha = phase.pillAlpha }
                    .clip(CircleShape)
                    .background(Color(0xCC0D1526))
                    .border(1.dp, accentColor.copy(alpha = 0.52f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = statusText,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun triggerFodConfirmHaptic(ctx: Context, durationMs: Long) {
    runCatching {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vib?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

@Composable
fun FodCustomizeDialog(
    initial: FodConfig,
    onSave: (FodConfig) -> Unit,
    onPlayPreview: (FodConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(initial) }
    val ctx = LocalContext.current
    val palette = rememberPopupGlassPalette()

    XosSettingsModalSheet(
        title = "Field of Depth Style",
        subtitle = "Tune contour particles, shimmer sweep & 3D depth parallax",
        onDismiss = onDismiss,
        palette = palette,
        testTag = "fod_customize_dialog",
        footer = {
            XosSettingsActionPill(
                label = "Cancel",
                onClick = onDismiss,
                palette = palette,
                modifier = Modifier.weight(1f)
            )
            XosSettingsActionPill(
                label = "Play",
                onClick = {
                    FodPrefs.save(ctx, draft)
                    onSave(draft)
                    onPlayPreview(draft)
                },
                palette = palette,
                modifier = Modifier.weight(1f),
                testTag = "fod_play_preview_btn"
            )
            XosSettingsActionPill(
                label = "Save",
                primary = true,
                onClick = {
                    FodPrefs.save(ctx, draft)
                    onSave(draft)
                    onDismiss()
                },
                palette = palette,
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        XosSettingsPreferenceGroup(title = "Particle & Sweep Tuning", palette = palette) {
            XosExpressiveSliderRow(
                title = "Particles",
                value = draft.particleCount.toFloat(),
                valueRange = 400f..3000f,
                valueText = "${draft.particleCount}",
                icon = Icons.Rounded.AutoAwesome,
                palette = palette,
                onValueChange = { draft = draft.copy(particleCount = (it / 50f).roundToInt() * 50) }
            )
            XosSettingsDivider(palette)
            XosExpressiveSliderRow(
                title = "Dot Size",
                value = draft.particleSizeDp,
                valueRange = 1.2f..4.8f,
                valueText = "${"%.1f".format(draft.particleSizeDp)} dp",
                icon = Icons.Rounded.BlurOn,
                palette = palette,
                onValueChange = { draft = draft.copy(particleSizeDp = it) }
            )
            XosSettingsDivider(palette)
            XosExpressiveSliderRow(
                title = "Sweep Speed",
                value = draft.speed,
                valueRange = 0.4f..2.2f,
                valueText = "${"%.2f".format(draft.speed)}x",
                icon = Icons.Rounded.Speed,
                palette = palette,
                onValueChange = { draft = draft.copy(speed = it) }
            )
            XosSettingsDivider(palette)
            XosExpressiveSliderRow(
                title = "3D Depth Lift",
                value = draft.pinchDepth,
                valueRange = 0.3f..1.5f,
                valueText = "${(draft.pinchDepth * 100).roundToInt()}%",
                icon = Icons.Rounded.Tune,
                palette = palette,
                onValueChange = { draft = draft.copy(pinchDepth = it) }
            )
            XosSettingsDivider(palette)
            XosExpressiveSliderRow(
                title = "Duration",
                value = draft.durationMs.toFloat(),
                valueRange = 1400f..4000f,
                valueText = "${"%.1f".format(draft.durationMs / 1000f)} s",
                icon = Icons.Rounded.Timer,
                palette = palette,
                onValueChange = { draft = draft.copy(durationMs = (it / 100f).roundToInt() * 100) }
            )
        }

        XosSettingsPreferenceGroup(title = "Particle Style", palette = palette) {
            Text(
                text = "Colour Mode",
                color = palette.inkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            XosSegmentedPillSelector(
                options = FodColorMode.entries.map { it.label.substringBefore(" ") },
                selectedIndex = FodColorMode.entries.indexOf(draft.colorMode).coerceAtLeast(0),
                onSelect = { idx -> draft = draft.copy(colorMode = FodColorMode.entries[idx]) },
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                testTagPrefix = "fod_color_mode"
            )
            Text(
                text = "Particle Shape",
                color = palette.inkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
            XosSegmentedPillSelector(
                options = FodParticleShape.entries.map { it.label },
                selectedIndex = FodParticleShape.entries.indexOf(draft.shape).coerceAtLeast(0),
                onSelect = { idx -> draft = draft.copy(shape = FodParticleShape.entries[idx]) },
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                testTagPrefix = "fod_shape"
            )
        }

        XosSettingsPreferenceGroup(title = "Sensory Feedback", palette = palette) {
            XosM3ExpressiveSwitchRow(
                title = "Haptic Confirmation",
                subtitle = "Tactile pulse when subject isolation locks in",
                icon = Icons.Rounded.Vibration,
                checked = draft.hapticsEnabled,
                onCheckedChange = { draft = draft.copy(hapticsEnabled = it) },
                palette = palette
            )
            XosSettingsDivider(palette, startIndent = 44.dp)
            XosM3ExpressiveSwitchRow(
                title = "Reveal Sound Effect",
                subtitle = "Play spatial depth tone on wallpaper apply",
                icon = Icons.Rounded.VolumeUp,
                checked = draft.sfxEnabled,
                onCheckedChange = { draft = draft.copy(sfxEnabled = it) },
                palette = palette
            )
        }
    }
}
