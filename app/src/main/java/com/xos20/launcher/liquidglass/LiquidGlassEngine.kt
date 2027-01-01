package com.xos20.launcher.liquidglass

import android.graphics.ColorMatrixColorFilter
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class GlassEnv(
    val backdrop: GraphicsLayer?,
    val blurred: ImageBitmap?,
    val blurScale: Float,
    val quality: GlassQuality,
    val time: State<Float>,
    val origin: MutableState<Offset>,
    val rootSize: MutableState<IntSize> = mutableStateOf(IntSize.Zero)
)
val LocalGlassEnv = staticCompositionLocalOf<GlassEnv?> { null }
val LocalIsLightWallpaper = staticCompositionLocalOf { false }
/** 0 = Auto (Black/White by BG), 1 = Black, 2 = White */
val LocalTextColorMode = staticCompositionLocalOf { 0 }

data class BackdropStats(
    val luminance: Float = 0.5f,
    val uniformity: Float = 0f
)

fun glassContentColor(luminance: Float): Color = if (luminance > 0.54f) Color(0xFF0A0D14) else Color.White

fun resolveAutoBlackWhiteInk(isLightBg: Boolean, mode: Int = 0): Color = when (mode) {
    1 -> Color(0xFF0A0D14)
    2 -> Color.White
    else -> if (isLightBg) Color(0xFF0A0D14) else Color.White
}

fun resolveAutoBlackWhiteSubInk(isLightBg: Boolean, mode: Int = 0): Color {
    val primary = resolveAutoBlackWhiteInk(isLightBg, mode)
    return if (primary == Color.White) Color.White.copy(alpha = 0.76f) else Color(0xFF334155)
}

fun isGlassSurfaceLight(
    lightWallpaper: Boolean,
    config: LiquidGlassConfig = LiquidGlassManager.activeConfig
): Boolean {
    if (!lightWallpaper) return false
    if (config.dark) return false
    val tintLum = 0.2126f * config.tint.red + 0.7152f * config.tint.green + 0.0722f * config.tint.blue
    return config.tint.alpha < 0.45f || tintLum > 0.45f
}

fun adaptiveGlassInk(
    lightWallpaper: Boolean,
    config: LiquidGlassConfig = LiquidGlassManager.activeConfig,
    textColorMode: Int = 0
): Color = when (textColorMode) {
    1 -> Color(0xFF0A0D14)
    2 -> Color.White
    else -> if (isGlassSurfaceLight(lightWallpaper, config)) Color(0xFF0F172A) else Color.White
}

fun adaptiveGlassSubInk(
    lightWallpaper: Boolean,
    config: LiquidGlassConfig = LiquidGlassManager.activeConfig,
    textColorMode: Int = 0
): Color = when (textColorMode) {
    1 -> Color(0xFF334155)
    2 -> Color.White.copy(alpha = 0.74f)
    else -> if (isGlassSurfaceLight(lightWallpaper, config)) Color(0xFF475569) else Color.White.copy(alpha = 0.74f)
}

fun adaptiveGlassAccent(
    lightWallpaper: Boolean,
    config: LiquidGlassConfig = LiquidGlassManager.activeConfig,
    textColorMode: Int = 0
): Color = when (textColorMode) {
    1 -> Color(0xFF0284C7)
    2 -> Color(0xFF00E5FF)
    else -> if (isGlassSurfaceLight(lightWallpaper, config)) Color(0xFF0284C7) else Color(0xFF00E5FF)
}

fun adaptiveGlassRowBg(
    lightWallpaper: Boolean,
    config: LiquidGlassConfig = LiquidGlassManager.activeConfig,
    textColorMode: Int = 0
): Color = when (textColorMode) {
    1 -> Color(0xFF0F172A).copy(alpha = 0.08f)
    2 -> Color.White.copy(alpha = 0.11f)
    else -> if (isGlassSurfaceLight(lightWallpaper, config)) Color(0xFF0F172A).copy(alpha = 0.08f) else Color.White.copy(alpha = 0.11f)
}

/** Computes optical separation plates so uniform single-color BGs and dark wallpapers retain crisp luminous glass separation without darkening non-dark presets. */
fun computeSingleColorGlassVeil(
    luminance: Float,
    uniformity: Float,
    darkGlass: Boolean,
    opacity: Float
): Pair<Color, Color> {
    val u = uniformity.coerceIn(0f, 1f)
    val op = opacity.coerceIn(0.2f, 1f)
    if (darkGlass) {
        val topA = ((0.24f + 0.28f * u) * op).coerceIn(0.16f, 0.58f)
        val botA = ((0.18f + 0.22f * u) * op).coerceIn(0.12f, 0.48f)
        return Color(0xFF283347).copy(alpha = topA) to Color(0xFF121824).copy(alpha = botA)
    }
    val solidWeight = ((u - 0.55f) / 0.45f).coerceIn(0f, 1f)
    val darkLiftWeight = ((0.38f - luminance) / 0.38f).coerceIn(0f, 1f)
    if (solidWeight <= 0.001f && darkLiftWeight <= 0.001f) {
        return Color.Transparent to Color.Transparent
    }
    return if (luminance > 0.56f) {
        val topA = ((0.14f + 0.24f * solidWeight) * op).coerceIn(0f, 0.44f)
        val botA = ((0.18f + 0.30f * solidWeight) * op).coerceIn(0f, 0.52f)
        Color(0xFFD6E0EE).copy(alpha = topA) to Color(0xFFBAC8DC).copy(alpha = botA)
    } else {
        // Luminous crystalline surface lift on uniform dark BGs & dark backdrops (prevents charcoal black-glass appearance)
        val lift = max(solidWeight * 0.36f, darkLiftWeight * 0.16f)
        val topA = (lift * op).coerceIn(0f, 0.38f)
        val botA = (lift * 0.38f * op).coerceIn(0f, 0.18f)
        Color(0xFFF8FAFF).copy(alpha = topA) to Color(0xFFE6EEFF).copy(alpha = botA)
    }
}

fun analyzeBitmapRegionStats(bmp: android.graphics.Bitmap, x: Int, y: Int, w: Int, h: Int): BackdropStats {
    if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return BackdropStats()
    var sumLum = 0f
    var minLum = 1f
    var maxLum = 0f
    var minR = 1f; var maxR = 0f
    var minG = 1f; var maxG = 0f
    var minB = 1f; var maxB = 0f
    var n = 0
    val grid = 6
    val sx0 = x.coerceIn(0, bmp.width - 1)
    val sy0 = y.coerceIn(0, bmp.height - 1)
    val ww = max(1, min(w, bmp.width - sx0))
    val hh = max(1, min(h, bmp.height - sy0))
    for (gy in 0 until grid) {
        val sy = (sy0 + (gy * hh) / grid).coerceIn(0, bmp.height - 1)
        for (gx in 0 until grid) {
            val sx = (sx0 + (gx * ww) / grid).coerceIn(0, bmp.width - 1)
            val p = bmp.getPixel(sx, sy)
            val r = ((p ushr 16) and 255) / 255f
            val g = ((p ushr 8) and 255) / 255f
            val b = (p and 255) / 255f
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            sumLum += lum
            if (lum < minLum) minLum = lum
            if (lum > maxLum) maxLum = lum
            if (r < minR) minR = r; if (r > maxR) maxR = r
            if (g < minG) minG = g; if (g > maxG) maxG = g
            if (b < minB) minB = b; if (b > maxB) maxB = b
            n++
        }
    }
    val avgLum = (sumLum / max(1, n)).coerceIn(0f, 1f)
    val channelSpread = max(maxLum - minLum, max(maxR - minR, max(maxG - minG, maxB - minB)))
    val uniformity = (1f - (channelSpread / 0.14f)).coerceIn(0f, 1f)
    return BackdropStats(luminance = avgLum, uniformity = uniformity)
}

@Composable
fun Modifier.xosModalGlassSurface(
    shape: CornerBasedShape = RoundedCornerShape(24.dp),
    lightWallpaper: Boolean = LocalIsLightWallpaper.current,
    config: LiquidGlassConfig = GlassTheme.config(GlassSlot.Panel)
): Modifier {
    val _snapVer = LiquidGlassManager.versionState
    val resolvedCfg = if (config.dark) {
        config.copy(
            tint = config.tint.copy(alpha = config.tint.alpha.coerceIn(0.32f, 0.62f)),
            dark = true
        )
    } else if (lightWallpaper) {
        config.copy(
            tint = config.tint.copy(alpha = max(config.tint.alpha, 0.28f)),
            dark = false
        )
    } else {
        // Keep transparent/frosted glass optical properties intact even on darker wallpapers
        config.copy(
            tint = config.tint.copy(alpha = config.tint.alpha.coerceIn(0.06f, 0.34f)),
            brightness = max(config.brightness, 1.02f),
            rimAlpha = max(config.rimAlpha, 0.72f),
            dark = false
        )
    }
    return this.liquidGlass(resolvedCfg, shape)
}

private const val LENS = """
uniform shader image;
uniform float2 size;
uniform float pad;
uniform float radius;
uniform float bevel;
uniform float strength;
uniform float chroma;
uniform float time;
uniform float uniformFactor;
uniform float lightAngle;
uniform float specAlpha;
uniform float innerShadow;

float sdRR(float2 p, float2 hs, float r) {
    float2 q = abs(p) - (hs - float2(r));
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 frag) {
    float2 hs = size * 0.5;
    float2 p = frag - float2(pad) - hs;
    float minHalf = max(min(hs.x, hs.y), 1.0);
    float inside = -sdRR(p, hs, radius);
    float2 g = float2(
        sdRR(p + float2(1.0, 0.0), hs, radius) - sdRR(p - float2(1.0, 0.0), hs, radius),
        sdRR(p + float2(0.0, 1.0), hs, radius) - sdRR(p - float2(0.0, 1.0), hs, radius));
    float2 n = g / max(length(g), 0.0001);

    float u = clamp(inside / minHalf, 0.0, 1.0);
    float rimBand = min(max(bevel * 0.86, 8.0), minHalf * 0.54);
    float t = clamp(1.0 - inside / rimBand, 0.0, 1.0);
    float k = t * t * (3.0 - 2.0 * t);
    float rimCurve = pow(t, 1.55);
    float depthEnable = clamp(strength / max(minHalf * 0.12, 3.5), 0.0, 1.0);

    float wob = 0.98 + 0.03 * sin((frag.x + frag.y) * 0.016 + time)
        + 0.015 * cos((frag.x - frag.y) * 0.020 - time * 0.8);
    float2 c = float2(pad) + hs;
    float2 domeCoord = p / max(hs, float2(1.0));
    float radialSq = clamp(dot(domeCoord, domeCoord), 0.0, 1.0);
    float sphereZ = sqrt(max(0.04, 1.0 - radialSq));
    float dome = mix(1.0 - pow(1.0 - u, 1.45), sphereZ, 0.40);
    float zoomAmount = clamp(strength / max(minHalf * 3.4, 58.0), 0.0, 0.062) * depthEnable;
    float domeMag = 1.0 - zoomAmount * dome;
    float2 pos = c + (frag - c) * domeMag;
    float nx = clamp(p.x / max(hs.x, 1.0), -1.0, 1.0);
    float ny = clamp(p.y / max(hs.y, 1.0), -1.0, 1.0);
    float2 perp = float2(-n.y, n.x);
    float edgeCurl = sin((nx * 1.4 - ny * 1.4) + time * 0.55) * 0.03;
    float maxDist = max(0.0, pad - 2.5);
    float lensDispPx = min(strength * 0.58, min(maxDist, min(minHalf * 0.44, 42.0))) * (k * 0.22 + rimCurve * 0.78) * wob;
    float2 disp = (-n + perp * (rimCurve * edgeCurl)) * lensDispPx;

    float rimDispZone = pow(t, 2.20);
    float chromaPx = min(chroma * 11.5, 3.2) * rimDispZone * depthEnable;
    float2 maxCoord = size + float2(2.0 * pad);
    float2 samplePos = clamp(pos + disp, float2(0.0), maxCoord);
    float2 samplePosR = clamp(samplePos - n * chromaPx, float2(0.0), maxCoord);
    float2 samplePosB = clamp(samplePos + n * chromaPx, float2(0.0), maxCoord);

    half4 baseCol = image.eval(samplePos);
    half4 col;
    if (chromaPx > 0.08) {
        col.r = image.eval(samplePosR).r;
        col.g = baseCol.g;
        col.b = image.eval(samplePosB).b;
        col.a = baseCol.a;
    } else {
        col = baseCol;
    }

    float diag = clamp(0.62 - (nx * 0.28 + ny * 0.48), 0.0, 1.0);
    float luma = dot(col.rgb, half3(0.2126, 0.7152, 0.0722));
    float solidMix = clamp((uniformFactor - 0.55) / 0.45, 0.0, 1.0);
    if (solidMix > 0.01) {
        if (luma > 0.62) {
            half3 coolMist = mix(half3(0.80, 0.86, 0.94), half3(0.92, 0.95, 0.99), half(diag));
            col.rgb = mix(col.rgb, coolMist, half(0.18 * solidMix));
        } else {
            col.rgb += half3(0.05, 0.07, 0.10) * half((0.35 + 0.65 * diag) * solidMix);
        }
    }

    float bevelSlope = (0.34 + 1.55 * pow(t, 1.18)) * depthEnable;
    float3 surfN = normalize(float3(n.x * bevelSlope + domeCoord.x * 0.18 * depthEnable,
                                    n.y * bevelSlope + domeCoord.y * 0.18 * depthEnable,
                                    max(0.20, sphereZ)));
    float radAngle = radians(lightAngle);
    float3 lightDir = normalize(float3(cos(radAngle), sin(radAngle), 0.72));
    float3 oppDir = normalize(float3(-cos(radAngle), -sin(radAngle), 0.54));
    float ndotl = max(0.0, dot(surfN, lightDir));
    float oppSpec = max(0.0, dot(surfN, oppDir));
    float fresnelRim = pow(1.0 - surfN.z, 2.2) * pow(t, 1.25) * (0.40 + 0.60 * depthEnable);

    float primaryHighlight = pow(ndotl, 8.0) * pow(t, 1.45) * specAlpha;
    float causticArc = pow(oppSpec, 5.5) * pow(t, 1.75) * (0.22 * specAlpha * (0.35 + 0.65 * depthEnable));
    float domeGloss = pow(max(0.0, sphereZ), 3.0) * (0.018 * specAlpha);
    col.rgb += half3(0.98, 0.99, 1.0) * half((primaryHighlight * 0.26 + causticArc + fresnelRim * 0.18 + domeGloss) * col.a);

    float meniscusBand = sin(t * 3.14159265) * pow(t, 0.85);
    float crease = meniscusBand * innerShadow * (0.45 + 0.75 * depthEnable);
    col.rgb *= half(clamp(1.0 - crease, 0.74, 1.0));
    return col;
}
"""

fun Modifier.recordInto(
    layer: GraphicsLayer,
    origin: MutableState<Offset>,
    rootSize: MutableState<IntSize>? = null
) = this
    .onGloballyPositioned {
        origin.value = it.positionInRoot()
        rootSize?.value = it.size
    }
    .drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }

/**
 * Root of a glass scene. [backdrop] is everything that should be visible THROUGH glass (wallpaper, masked clock, ...).
 * [content] is drawn above it and may contain any number of glass surfaces.
 */
@Composable
fun GlassRoot(
    blurred: ImageBitmap?, blurScale: Float, quality: GlassQuality, active: Boolean,
    backdrop: @Composable BoxScope.() -> Unit, content: @Composable BoxScope.() -> Unit
) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        LiquidGlassManager.initOnce(ctx)
    }

    val layer = rememberGraphicsLayer()
    val time = remember { mutableFloatStateOf(0f) }
    val origin = remember { mutableStateOf(Offset.Zero) }
    val rootSize = remember { mutableStateOf(IntSize.Zero) }
    val isInteracting by com.xos20.launcher.perf.InteractionGate.isInteracting.collectAsState()
    LaunchedEffect(active, quality, isInteracting) {
        val level = com.xos20.launcher.perf.LagGuard.level
        if (quality == GlassQuality.High && level == com.xos20.launcher.perf.LagLevel.Full && (active || isInteracting)) {
            val start = android.os.SystemClock.uptimeMillis()
            // Bounded 1.2s interaction/motion caustic window; zero loop at idle
            while (isInteracting || (android.os.SystemClock.uptimeMillis() - start) <= 1200L) {
                withFrameNanos {
                    time.floatValue += 0.025f
                }
            }
        }
    }
    val env = remember(layer, blurred, blurScale, quality) {
        GlassEnv(layer, blurred, blurScale, quality, time, origin, rootSize)
    }
    val needLiveLayer = GlassTextures.sharp == null
    CompositionLocalProvider(LocalGlassEnv provides env) {
        Box(Modifier.fillMaxSize()) {
            if (needLiveLayer) {
                Box(Modifier.fillMaxSize().recordInto(layer, origin, rootSize), content = backdrop)
            } else {
                Box(
                    Modifier.fillMaxSize().onGloballyPositioned { coords ->
                        val p = coords.positionInRoot()
                        val rx = p.x.roundToInt().toFloat()
                        val ry = p.y.roundToInt().toFloat()
                        if (origin.value.x != rx || origin.value.y != ry) origin.value = Offset(rx, ry)
                        if (rootSize.value != coords.size) rootSize.value = coords.size
                    },
                    content = backdrop
                )
            }
            content()
        }
    }
}

private fun resolveBlurredRegion(
    env: GlassEnv,
    blWidth: Int,
    blHeight: Int,
    rel: Offset,
    size: IntSize
): Pair<IntOffset, IntSize> {
    val root = env.rootSize.value
    val sx: Float
    val sy: Float
    if (root.width > 0 && root.height > 0) {
        sx = blWidth.toFloat() / root.width.toFloat()
        sy = blHeight.toFloat() / root.height.toFloat()
    } else {
        val fallbackScale = if (env.blurScale > 1f) 1f / env.blurScale else env.blurScale.coerceAtLeast(0.01f)
        sx = fallbackScale
        sy = fallbackScale
    }
    val x = (rel.x * sx).toInt().coerceIn(0, max(0, blWidth - 1))
    val y = (rel.y * sy).toInt().coerceIn(0, max(0, blHeight - 1))
    val w = max(1, min((size.width * sx).roundToInt(), max(1, blWidth - x)))
    val h = max(1, min((size.height * sy).roundToInt(), max(1, blHeight - y)))
    return IntOffset(x, y) to IntSize(w, h)
}

@Composable
private fun rememberBackdropStats(env: GlassEnv, rel: Offset, size: IntSize): State<BackdropStats> {
    val root = env.rootSize.value
    return produceState(
        BackdropStats(),
        env.blurred,
        root.width,
        root.height,
        (rel.x / 64f).toInt(),
        (rel.y / 64f).toInt(),
        size.width / 64,
        size.height / 64
    ) {
        val bl = env.blurred?.asAndroidBitmap()
        if (bl == null || bl.isRecycled || size.width <= 0 || size.height <= 0) return@produceState
        value = withContext(Dispatchers.Default) {
            if (bl.isRecycled) return@withContext BackdropStats()
            val (off, sz) = resolveBlurredRegion(env, bl.width, bl.height, rel, size)
            analyzeBitmapRegionStats(bl, off.x, off.y, sz.width, sz.height)
        }
    }
}

/** The one modifier every glass surface in XOS 2.0 uses. */
@Composable
fun Modifier.liquidGlass(config: LiquidGlassConfig = Glass.Default, shape: CornerBasedShape = RoundedCornerShape(32.dp), press: Float = 0f): Modifier {
    val _glassVer by GlassTheme.version.collectAsState()
    val _snapVer = LiquidGlassManager.versionState
    val _texVer = GlassTextures.version
    val env = LocalGlassEnv.current
    val isLightRoot = LocalIsLightWallpaper.current
    val reduceTrans = LiquidGlassManager.reduceTransparency
    val highContrast = LiquidGlassManager.increaseContrast
    val resolvedShape: Shape = remember(shape, config.cornerRadiusDp, _glassVer) {
        if (config.cornerRadiusDp >= 0f && shape != androidx.compose.foundation.shape.CircleShape) {
            RoundedCornerShape(config.cornerRadiusDp.dp)
        } else {
            shape
        }
    }
    val effectiveCfg = if (highContrast) {
        config.copy(
            rimAlpha = max(config.rimAlpha, 0.96f),
            rimDp = max(config.rimDp, 1.4f),
            contrast = max(config.contrast, 1.16f),
            opacity = 1f,
            tint = config.tint.copy(alpha = max(config.tint.alpha, if (config.dark) 0.52f else 0.42f))
        )
    } else {
        config
    }

    // Fast Modifier.Node path: shared GlassTextures + cached SAMPLER shader + zero per-surface GraphicsLayer/blur
    if (GlassTextures.sharp != null || com.xos20.launcher.perf.LagGuard.level != com.xos20.launcher.perf.LagLevel.Full) {
        return this.then(modifierFastLiquidGlass(effectiveCfg, resolvedShape, press))
    }

    val kIntensity = effectiveCfg.intensity.coerceIn(0.25f, 1.85f)
    val thinRimOn = LiquidGlassManager.thinWhiteRimEnabled

    // Reduce Transparency accessibility mode: keeps exact shape/layout/shadow/border as clean solid material
    if (reduceTrans) {
        val solidBg = when {
            effectiveCfg.dark -> {
                val tintBlend = effectiveCfg.tint.copy(alpha = 0.25f).compositeOver(Color(0xFF141B29))
                Brush.verticalGradient(listOf(tintBlend.copy(alpha = 0.98f), Color(0xFF0E131E)))
            }
            isLightRoot -> {
                val top = effectiveCfg.tint.copy(alpha = 0.18f).compositeOver(Color(0xFFF8FAFC))
                val bot = effectiveCfg.tint.copy(alpha = 0.22f).compositeOver(Color(0xFFE2E8F0))
                Brush.verticalGradient(listOf(top, bot))
            }
            else -> {
                val top = effectiveCfg.tint.copy(alpha = 0.30f).compositeOver(Color(0xFF1E293B))
                val bot = effectiveCfg.tint.copy(alpha = 0.22f).compositeOver(Color(0xFF0F172A))
                Brush.verticalGradient(listOf(top, bot))
            }
        }
        val borderCol = if (highContrast) {
            effectiveCfg.borderTint.copy(alpha = 0.92f)
        } else {
            effectiveCfg.borderTint.copy(alpha = (effectiveCfg.rimAlpha * 0.65f).coerceIn(0.24f, 0.85f))
        }
        val borderWidth = if (highContrast) max(effectiveCfg.rimDp, 1.5f).dp else effectiveCfg.rimDp.coerceIn(0.6f, 2.5f).dp
        return this
            .shadow(
                elevation = effectiveCfg.shadowDp.coerceAtLeast(0f).dp,
                shape = resolvedShape,
                ambientColor = Color.Black.copy(effectiveCfg.shadowAlpha.coerceIn(0.10f, 0.60f)),
                spotColor = Color.Black.copy(effectiveCfg.shadowAlpha.coerceIn(0.10f, 0.60f))
            )
            .clip(resolvedShape)
            .background(solidBg)
            .let { mod ->
                if (!thinRimOn && !highContrast) mod else mod.border(borderWidth, borderCol, resolvedShape)
            }
    }

    if (env == null) {
        val rimA = (effectiveCfg.rimAlpha * effectiveCfg.opacity * (0.55f + 0.45f * kIntensity)).coerceIn(0f, 1f)
        val baseAlpha = (effectiveCfg.tint.alpha * effectiveCfg.opacity * (0.65f + 0.35f * kIntensity)).coerceIn(0f, 0.92f)
        val specBoost = (effectiveCfg.specAlpha * 0.14f).coerceIn(0f, 0.14f)
        val topCol: Color
        val botCol: Color
        if (effectiveCfg.dark) {
            topCol = Color(0xFF283347).copy(alpha = 0.54f * effectiveCfg.opacity.coerceIn(0.3f, 1f)).compositeOver(effectiveCfg.tint.copy(alpha = baseAlpha))
            botCol = Color(0xFF141B29).copy(alpha = 0.64f * effectiveCfg.opacity.coerceIn(0.3f, 1f)).compositeOver(effectiveCfg.tint.copy(alpha = baseAlpha))
        } else if (isLightRoot) {
            val mistA = (0.24f + baseAlpha).coerceIn(0.22f, 0.56f)
            topCol = Color(0xFFF8FAFC).copy(alpha = (mistA + 0.08f).coerceAtMost(0.66f)).compositeOver(effectiveCfg.tint.copy(alpha = baseAlpha * 0.5f))
            botCol = Color(0xFFE2E8F0).copy(alpha = mistA).compositeOver(effectiveCfg.tint.copy(alpha = baseAlpha * 0.5f))
        } else {
            val crystalA = (0.14f + baseAlpha).coerceIn(0.14f, 0.56f)
            topCol = Color.White.copy(alpha = (crystalA + 0.08f + specBoost).coerceAtMost(0.68f)).compositeOver(effectiveCfg.tint.copy(alpha = baseAlpha))
            botCol = Color.White.copy(alpha = crystalA).compositeOver(effectiveCfg.tint.copy(alpha = baseAlpha))
        }
        val shadowA = (if (isLightRoot && !effectiveCfg.dark) max(effectiveCfg.shadowAlpha, 0.12f) else effectiveCfg.shadowAlpha).coerceIn(0f, 1f)
        val rimTint = effectiveCfg.borderTint
        return this
            .shadow(effectiveCfg.shadowDp.coerceAtLeast(0f).dp, resolvedShape, ambientColor = Color.Black.copy(shadowA), spotColor = Color.Black.copy(shadowA))
            .clip(resolvedShape)
            .background(Brush.verticalGradient(listOf(topCol, botCol)))
            .let { mod ->
                if (!thinRimOn && !highContrast) mod
                else mod.border(
                    width = effectiveCfg.rimDp.coerceIn(0.45f, 3.0f).dp,
                    brush = Brush.linearGradient(
                        0f to rimTint.copy((rimA * 0.94f).coerceIn(0.16f, 0.98f)),
                        0.24f to rimTint.copy((rimA * 0.42f).coerceIn(0.08f, 0.64f)),
                        0.50f to rimTint.copy((rimA * 0.24f).coerceIn(0.05f, 0.42f)),
                        0.76f to rimTint.copy((rimA * 0.44f).coerceIn(0.08f, 0.66f)),
                        1f to rimTint.copy((rimA * 0.86f).coerceIn(0.14f, 0.94f))
                    ),
                    shape = resolvedShape
                )
            }
    }
    var pos by remember { mutableStateOf(Offset.Zero) }
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(LENS) }.getOrNull() else null }
    val layer = rememberGraphicsLayer()
    var lensOk by remember { mutableStateOf(false) }
    DisposableEffect(env.quality) {
        val got = env.quality == GlassQuality.High && LiquidGlassPerformance.acquireLens()
        lensOk = got
        onDispose { if (got) LiquidGlassPerformance.releaseLens() }
    }
    val stats by rememberBackdropStats(env, pos - env.origin.value, sizePx)
    val lum = if (env.blurred != null) stats.luminance else if (isLightRoot) 0.85f else 0.42f
    val uniformity = if (env.blurred != null) stats.uniformity else 0f
    val eff = if (effectiveCfg.adaptive && lum > 0.58f && !effectiveCfg.dark)
        effectiveCfg.copy(
            tint = Color(0xFFE2E8F0).copy(((lum - 0.58f) * 0.32f).coerceAtMost(0.22f)).compositeOver(effectiveCfg.tint),
            rimAlpha = (effectiveCfg.rimAlpha + 0.08f).coerceAtMost(0.95f),
            contrast = max(effectiveCfg.contrast, 1.03f)
        )
    else if (effectiveCfg.adaptive && lum < 0.36f && !effectiveCfg.dark) {
        val frostFrac = (effectiveCfg.blurDp / 26f).coerceIn(0f, 1f)
        effectiveCfg.copy(
            // Preserve crisp optical contrast on darker backdrops without blowing out highlights
            brightness = max(effectiveCfg.brightness, 1.02f + frostFrac * 0.03f),
            rimAlpha = (effectiveCfg.rimAlpha + 0.08f).coerceAtMost(0.96f),
            tint = effectiveCfg.tint.copy(
                alpha = (effectiveCfg.tint.alpha + (0.36f - lum) * (0.03f + 0.16f * frostFrac))
                    .coerceIn(0.03f, 0.36f)
            )
        )
    } else effectiveCfg
    val lightBackdrop = !eff.dark && (lum > 0.54f || isLightRoot)
    val thicknessMul = eff.thicknessDp.coerceIn(0.25f, 3.0f)
    val effBlurDp = (eff.blurDp * kIntensity).coerceIn(0f, 44f)
    val effStrengthDp = (eff.strengthDp * (0.40f + 0.60f * kIntensity) * (0.75f + 0.25f * thicknessMul)).coerceIn(0f, 48f)
    val effChroma = (eff.chroma * kIntensity).coerceIn(0f, 0.55f)
    val tint = eff.tint.copy(alpha = (eff.tint.alpha * eff.opacity * (0.60f + 0.40f * kIntensity)).coerceIn(0f, 0.96f))
    val (veilTop, veilBot) = remember(lum, uniformity, eff.dark, eff.opacity) {
        computeSingleColorGlassVeil(lum, uniformity, eff.dark, eff.opacity)
    }
    // Clear/Glossy presets (low blur) stay crystal clear rather than milky glazed
    val glazeMul = if (eff.dark) 1f else (0.14f + 0.86f * (eff.blurDp / 24f).coerceIn(0f, 1f))
    val separationBrush = remember(veilTop, veilBot, glazeMul) {
        Brush.verticalGradient(
            listOf(
                veilTop.copy(alpha = (veilTop.alpha * glazeMul).coerceIn(0f, 1f)),
                veilBot.copy(alpha = (veilBot.alpha * glazeMul).coerceIn(0f, 1f))
            )
        )
    }
    val effShadowAlpha = (if (lightBackdrop) max(eff.shadowAlpha, 0.12f) else eff.shadowAlpha).coerceIn(0f, 1f)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val staticColorBlurFx = remember(eff.saturation, eff.contrast, eff.brightness, effBlurDp, density.density) {
        if (Build.VERSION.SDK_INT >= 31) {
            val m = AndroidColorMatrix().apply { setSaturation(eff.saturation) }
            val k = eff.contrast
            val brightShift = (eff.brightness.coerceIn(0.6f, 1.5f) - 1f) * 255f * 0.42f
            val t = ((1f - k) * 0.5f * 255f) + brightShift
            m.postConcat(AndroidColorMatrix(floatArrayOf(k, 0f, 0f, 0f, t, 0f, k, 0f, 0f, t, 0f, 0f, k, 0f, t, 0f, 0f, 0f, 1f, 0f)))
            val colorFx = AndroidRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(m))
            if (effBlurDp > 0.05f) {
                val b = max(0.1f, effBlurDp * density.density)
                val blurFx = AndroidRenderEffect.createBlurEffect(b, b, AndroidShader.TileMode.CLAMP)
                AndroidRenderEffect.createChainEffect(colorFx, blurFx)
            } else {
                colorFx
            }
        } else null
    }
    val staticComposeFx = remember(staticColorBlurFx) {
        if (Build.VERSION.SDK_INT >= 31) staticColorBlurFx?.asComposeRenderEffect() else null
    }
    return this
        .onGloballyPositioned { pos = it.positionInRoot(); sizePx = it.size }
        .shadow(eff.shadowDp.coerceAtLeast(0f).dp, resolvedShape, ambientColor = Color.Black.copy(effShadowAlpha), spotColor = Color.Black.copy(effShadowAlpha))
        .clip(resolvedShape)
        .drawWithContent {
            val bd = env.backdrop
            val rel = pos - env.origin.value
            if (Build.VERSION.SDK_INT >= 31 && bd != null && env.quality != GlassQuality.Low && staticColorBlurFx != null && size.width >= 2f && size.height >= 2f) {
                val pad = 38.dp.toPx()
                layer.record(this, layoutDirection, IntSize((size.width + 2 * pad).toInt(), (size.height + 2 * pad).toInt())) {
                    translate(pad - rel.x, pad - rel.y) { drawLayer(bd) }
                }
                val cornerR = if (resolvedShape is CornerBasedShape) {
                    resolvedShape.topStart.toPx(size, this).coerceIn(0f, size.minDimension * 0.5f)
                } else {
                    min(24.dp.toPx(), size.minDimension * 0.5f)
                }
                layer.renderEffect = if (Build.VERSION.SDK_INT >= 33 && lensOk && shader != null) {
                    shader.setFloatUniform("size", size.width, size.height)
                    shader.setFloatUniform("pad", pad)
                    shader.setFloatUniform("radius", cornerR)
                    val maxBevel = (size.minDimension * 0.48f).coerceAtLeast(1f)
                    val maxStr = (size.minDimension * 0.42f).coerceAtLeast(0f)
                    shader.setFloatUniform("bevel", min((eff.bevelDp * thicknessMul).dp.toPx(), maxBevel))
                    shader.setFloatUniform("strength", min(effStrengthDp.dp.toPx(), maxStr))
                    shader.setFloatUniform("chroma", effChroma)
                    val shaderTime = if (eff.fluid > 0.002f) env.time.value * eff.causticSpeed.coerceIn(0.1f, 3f) else 0f
                    shader.setFloatUniform("time", shaderTime)
                    shader.setFloatUniform("uniformFactor", uniformity)
                    shader.setFloatUniform("lightAngle", eff.lightAngleDeg)
                    shader.setFloatUniform("specAlpha", (eff.specAlpha * eff.opacity * kIntensity).coerceIn(0f, 1.2f))
                    shader.setFloatUniform("innerShadow", (eff.innerShadow * 3.2f).coerceIn(0f, 0.38f))
                    AndroidRenderEffect.createChainEffect(
                        AndroidRenderEffect.createRuntimeShaderEffect(shader, "image"),
                        staticColorBlurFx
                    ).asComposeRenderEffect()
                } else {
                    staticComposeFx
                }
                translate(-pad, -pad) { drawLayer(layer) }
            } else env.blurred?.let { bl ->
                val (srcOff, srcSz) = resolveBlurredRegion(env, bl.width, bl.height, rel, sizePx)
                drawImage(
                    bl, srcOff, srcSz,
                    IntOffset.Zero, IntSize(max(1, size.width.toInt()), max(1, size.height.toInt()))
                )
            }
            drawRect(tint)
            if (eff.dark || (eff.blurDp > 0.1f && (uniformity > 0.55f || lum < 0.38f))) {
                drawRect(separationBrush)
            }
            drawContent()
        }
        .glassRim(resolvedShape, eff, press, env.time, lightBackdrop, uniformity, thinRimOn || highContrast)
}

private fun Modifier.glassRim(
    shape: Shape,
    c: LiquidGlassConfig,
    press: Float,
    time: State<Float>,
    lightBackdrop: Boolean = false,
    uniformity: Float = 0f,
    thinWhiteRim: Boolean = true
) = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val outlinePath = Path().apply { addOutline(outline) }
    val kInt = c.intensity.coerceIn(0.25f, 1.85f)
    val thick = c.thicknessDp.coerceIn(0.25f, 3.0f)
    val rimBright = c.borderBrightness.coerceIn(0.4f, 1.6f)
    val rimColor = c.borderTint
    val a = ((c.rimAlpha + 0.22f * press) * c.opacity * (0.58f + 0.42f * kInt) * rimBright).coerceIn(0f, 1f)
    val rad = Math.toRadians(c.lightAngleDeg.toDouble())
    val lx = cos(rad).toFloat()
    val ly = sin(rad).toFloat()
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val spanX = size.width * 0.5f
    val spanY = size.height * 0.5f
    val startOffset = Offset(cx - lx * spanX, cy - ly * spanY)
    val endOffset = Offset(cx + lx * spanX, cy + ly * spanY)

    // Directional opposing specular rim peaks matching user's light dial angle
    val rim = Brush.linearGradient(
        0.0f to rimColor.copy((a * 0.90f).coerceIn(0.14f, 0.96f)),
        0.24f to rimColor.copy((a * 0.40f).coerceIn(0.08f, 0.62f)),
        0.50f to rimColor.copy((a * 0.22f).coerceIn(0.04f, 0.40f)),
        0.76f to rimColor.copy((a * 0.42f).coerceIn(0.08f, 0.64f)),
        1.0f to rimColor.copy((a * 0.82f).coerceIn(0.12f, 0.92f)),
        start = startOffset,
        end = endOffset
    )
    val innerMeniscusBrush = Brush.linearGradient(
        0.0f to rimColor.copy((0.065f * c.opacity * kInt).coerceIn(0f, 0.14f)),
        0.35f to rimColor.copy((0.018f * c.opacity * kInt).coerceIn(0f, 0.05f)),
        0.65f to rimColor.copy((0.015f * c.opacity * kInt).coerceIn(0f, 0.045f)),
        1.0f to rimColor.copy((0.055f * c.opacity * kInt).coerceIn(0f, 0.12f)),
        start = startOffset,
        end = endOffset
    )
    val innerMeniscusStroke = Stroke((1.15f * thick).coerceIn(0.75f, 2.8f).dp.toPx())
    val topLipAlpha = (c.specAlpha * 0.12f * c.opacity * (0.45f + 0.55f * kInt) * (1f + press)).coerceIn(0f, 0.22f)
    val cornerSpecAlpha = (c.specAlpha * 0.20f * c.opacity * (0.45f + 0.55f * kInt) * (1f + press)).coerceIn(0f, 0.32f)
    val cornerBotAlpha = (c.specAlpha * 0.12f * c.opacity * (0.45f + 0.55f * kInt) * (1f + press)).coerceIn(0f, 0.20f)
    val fluidA = ((c.fluid * kInt) + uniformity * 0.02f).coerceIn(0f, 1f)
    val topLipBrush = Brush.verticalGradient(0.0f to rimColor.copy(topLipAlpha), 0.24f to Color.Transparent)
    val cornerSpecCenter = Offset(
        (size.width * (0.5f - lx * 0.38f)).coerceIn(0f, size.width),
        (size.height * (0.5f - ly * 0.44f)).coerceIn(0f, size.height)
    )
    val cornerBotCenter = Offset(
        (size.width * (0.5f + lx * 0.38f)).coerceIn(0f, size.width),
        (size.height * (0.5f + ly * 0.44f)).coerceIn(0f, size.height)
    )
    val cornerSpecBrush = Brush.radialGradient(
        listOf(rimColor.copy(cornerSpecAlpha), Color.Transparent),
        center = cornerSpecCenter,
        radius = (size.maxDimension * 0.46f).coerceAtLeast(1f)
    )
    val cornerBotBrush = Brush.radialGradient(
        listOf(rimColor.copy(cornerBotAlpha), Color.Transparent),
        center = cornerBotCenter,
        radius = (size.maxDimension * 0.40f).coerceAtLeast(1f)
    )
    val shadeMul = (if (c.dark) 1f else 0.14f) * (0.75f + 0.25f * thick)
    val vignetteBrush = Brush.radialGradient(
        listOf(Color.Transparent, Color.Black.copy((c.innerShadow * shadeMul).coerceIn(0f, 1f))),
        center = Offset(size.width * 0.5f, size.height * 0.5f),
        radius = (size.maxDimension * 0.80f).coerceAtLeast(1f)
    )
    val bottomShadeBrush = Brush.verticalGradient(
        0.78f to Color.Transparent,
        1f to Color.Black.copy((c.bottomShade * shadeMul).coerceIn(0f, 1f))
    )
    val rimStroke = Stroke(c.rimDp.coerceIn(0.30f, 3.0f).dp.toPx())
    val showContourGlow = !(c.dark && c.tint == Color.Black && c.blurDp <= 0.1f)
    val glowStrength = ((0.04f + 0.05f * press) * c.opacity * (0.55f + 0.45f * kInt) * rimBright)
        .coerceIn(0.02f, 0.13f)
    val contourGlowBrush = Brush.linearGradient(
        0.0f to rimColor.copy(alpha = glowStrength),
        0.34f to rimColor.copy(alpha = glowStrength * 0.25f),
        0.66f to rimColor.copy(alpha = glowStrength * 0.22f),
        1.0f to rimColor.copy(alpha = glowStrength * 0.82f),
        start = startOffset,
        end = endOffset
    )
    val contourGlowStroke = Stroke((1.8f * (0.85f + 0.15f * thick)).coerceIn(1.2f, 2.6f).dp.toPx())
    val solidWeight = ((uniformity - 0.58f) / 0.42f).coerceIn(0f, 1f)
    val separationStrokeCol = when {
        c.dark -> null
        lightBackdrop && solidWeight > 0.05f -> Color(0xFF0F172A).copy(alpha = (0.12f + 0.14f * solidWeight).coerceIn(0f, 0.26f))
        !lightBackdrop && solidWeight > 0.05f -> Color.White.copy(alpha = (0.14f + 0.14f * solidWeight).coerceIn(0f, 0.28f))
        else -> null
    }
    val separationStroke = Stroke(if (lightBackdrop) 1.0.dp.toPx() else 0.9.dp.toPx())
    val glossySheenAlpha = ((c.specAlpha - 0.12f).coerceAtLeast(0f) * 0.30f * c.opacity * (1f + press)).coerceIn(0f, 0.28f)
    val glossySheenBrush = if (glossySheenAlpha > 0.01f) {
        Brush.linearGradient(
            0.0f to Color.Transparent,
            0.22f to rimColor.copy(alpha = glossySheenAlpha * 0.35f),
            0.34f to rimColor.copy(alpha = glossySheenAlpha),
            0.46f to rimColor.copy(alpha = glossySheenAlpha * 0.25f),
            0.62f to Color.Transparent,
            start = startOffset,
            end = endOffset
        )
    } else null
    val fluidRadius1 = (size.maxDimension * 0.62f).coerceAtLeast(1f)
    val fluidRadius2 = (size.maxDimension * 0.52f).coerceAtLeast(1f)
    val fluidBrush1 = if (fluidA > 0.002f) {
        Brush.radialGradient(
            listOf(rimColor.copy(fluidA), Color.Transparent),
            center = Offset.Zero,
            radius = fluidRadius1
        )
    } else null
    val fluidBrush2 = if (fluidA > 0.002f) {
        Brush.radialGradient(
            listOf(rimColor.copy(fluidA * 0.55f), Color.Transparent),
            center = Offset.Zero,
            radius = fluidRadius2
        )
    } else null
    val cSpeed = c.causticSpeed.coerceIn(0.1f, 3f)

    onDrawWithContent {
        drawContent()
        clipPath(outlinePath) {
            drawRect(topLipBrush)
            if (glossySheenBrush != null) {
                drawRect(glossySheenBrush)
            }
            drawRect(cornerSpecBrush)
            drawRect(cornerBotBrush)
            drawOutline(outline, innerMeniscusBrush, style = innerMeniscusStroke)
            if (showContourGlow && thinWhiteRim) {
                drawOutline(outline, contourGlowBrush, style = contourGlowStroke)
            }
            if (fluidBrush1 != null && fluidBrush2 != null) {
                val t = time.value * cSpeed
                val c1x = size.width * (0.5f + 0.35f * sin(t))
                val c1y = size.height * (0.5f + 0.35f * cos(t * 0.8f))
                translate(c1x, c1y) {
                    drawRect(
                        brush = fluidBrush1,
                        topLeft = Offset(-fluidRadius1, -fluidRadius1),
                        size = Size(fluidRadius1 * 2f, fluidRadius1 * 2f)
                    )
                }
                val c2x = size.width * (0.5f - 0.3f * cos(t * 0.7f))
                val c2y = size.height * (0.5f + 0.3f * sin(t * 0.9f))
                translate(c2x, c2y) {
                    drawRect(
                        brush = fluidBrush2,
                        topLeft = Offset(-fluidRadius2, -fluidRadius2),
                        size = Size(fluidRadius2 * 2f, fluidRadius2 * 2f)
                    )
                }
            }
            drawRect(vignetteBrush)
            drawRect(bottomShadeBrush)
        }
        if (thinWhiteRim) {
            drawOutline(outline, rim, style = rimStroke)
        }
        // Subtle RGB chromatic dispersion edge line for high-refraction optical glass (Clear/Bubble)
        if (!c.dark && c.chroma > 0.12f && showContourGlow) {
            val dispAlpha = (c.chroma * 0.24f * c.opacity).coerceIn(0.03f, 0.16f)
            val dispBrush = Brush.linearGradient(
                0.0f to Color(0xFF7DD3FC).copy(alpha = dispAlpha),
                0.28f to Color(0xFFFDE68A).copy(alpha = dispAlpha * 0.7f),
                0.52f to Color.Transparent,
                0.76f to Color(0xFFFDA4AF).copy(alpha = dispAlpha * 0.8f),
                1.0f to Color(0xFF67E8F9).copy(alpha = dispAlpha),
                start = startOffset,
                end = endOffset
            )
            drawOutline(outline, dispBrush, style = Stroke(width = 1.25.dp.toPx()))
        }
        if (separationStrokeCol != null) {
            drawOutline(outline, separationStrokeCol, style = separationStroke)
        }
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    config: LiquidGlassConfig = Glass.Default,
    shape: CornerBasedShape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.liquidGlass(config, shape), content = content)
}

@Composable
fun GlassButton(
    spec: LiquidGlassConfig, shape: CornerBasedShape, modifier: Modifier = Modifier, onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val p by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.65f, stiffness = 420f), label = "p")
    val sc by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.62f, stiffness = 420f), label = "sc")
    Box(
        modifier
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .clickable(src, null, onClick = onClick)
            .liquidGlass(spec, shape, p),
        contentAlignment = Alignment.Center, content = content
    )
}

enum class InAppGlassTone { Neutral, Elevated, Subtle, Accent }

/**
 * Isolated per-app optical backdrop holder so floating bars, capsules, and sheets inside an app
 * can refract live scrolling app content without ever sampling Home Screen wallpaper textures.
 */
class InAppGlassEnv(
    val backdrop: GraphicsLayer,
    val origin: MutableState<Offset>
)

val LocalInAppGlassEnv = staticCompositionLocalOf<InAppGlassEnv?> { null }

private const val IN_APP_LENS_AGSL = """
uniform shader image;
uniform float2 size;
uniform float pad;
uniform float radius;
uniform float bevel;
uniform float strength;
uniform float chroma;
uniform float lightAngle;
uniform float specAlpha;
uniform float innerShadow;

float sdRR(float2 p, float2 hs, float r) {
    float2 q = abs(p) - (hs - float2(r));
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 frag) {
    float2 hs = size * 0.5;
    float2 p = frag - float2(pad) - hs;
    float minHalf = max(min(hs.x, hs.y), 1.0);
    float inside = -sdRR(p, hs, radius);
    float2 g = float2(
        sdRR(p + float2(1.0, 0.0), hs, radius) - sdRR(p - float2(1.0, 0.0), hs, radius),
        sdRR(p + float2(0.0, 1.0), hs, radius) - sdRR(p - float2(0.0, 1.0), hs, radius));
    float2 n = g / max(length(g), 0.0001);

    float u = clamp(inside / minHalf, 0.0, 1.0);
    float rimBand = min(max(bevel * 0.62, 6.0), minHalf * 0.44);
    float t = clamp(1.0 - inside / rimBand, 0.0, 1.0);
    float k = t * t * (3.0 - 2.0 * t);
    float rimCurve = pow(t, 1.85);
    float depthEnable = clamp(strength / max(minHalf * 0.14, 4.0), 0.0, 1.0);

    float2 c = float2(pad) + hs;
    float2 domeCoord = p / max(hs, float2(1.0));
    float radialSq = clamp(dot(domeCoord, domeCoord), 0.0, 1.0);
    float sphereZ = sqrt(max(0.04, 1.0 - radialSq));
    float dome = mix(1.0 - pow(1.0 - u, 1.45), sphereZ, 0.35);
    float zoomAmount = clamp(strength / max(minHalf * 4.2, 76.0), 0.0, 0.034) * depthEnable;
    float domeMag = 1.0 - zoomAmount * dome;
    float2 pos = c + (frag - c) * domeMag;
    float maxDist = max(0.0, pad - 2.5);
    float lensDispPx = min(strength * 0.34, min(maxDist, min(minHalf * 0.32, 30.0))) * (k * 0.25 + rimCurve * 0.75);
    float2 disp = -n * lensDispPx;

    float rimDispZone = pow(t, 3.0);
    float chromaPx = min(chroma * 6.0, 1.5) * rimDispZone * depthEnable;
    float2 maxCoord = size + float2(2.0 * pad);
    float2 samplePos = clamp(pos + disp, float2(0.0), maxCoord);
    float2 samplePosR = clamp(samplePos - n * chromaPx, float2(0.0), maxCoord);
    float2 samplePosB = clamp(samplePos + n * chromaPx, float2(0.0), maxCoord);

    half4 baseCol = image.eval(samplePos);
    half4 col;
    if (chromaPx > 0.08) {
        col.r = image.eval(samplePosR).r;
        col.g = baseCol.g;
        col.b = image.eval(samplePosB).b;
        col.a = baseCol.a;
    } else {
        col = baseCol;
    }

    float bevelSlope = (0.30 + 1.35 * pow(t, 1.25)) * depthEnable;
    float3 surfN = normalize(float3(n.x * bevelSlope + domeCoord.x * 0.16 * depthEnable,
                                    n.y * bevelSlope + domeCoord.y * 0.16 * depthEnable,
                                    max(0.22, sphereZ)));
    float radAngle = radians(lightAngle);
    float3 lightDir = normalize(float3(cos(radAngle), sin(radAngle), 0.74));
    float3 oppDir = normalize(float3(-cos(radAngle), -sin(radAngle), 0.56));
    float ndotl = max(0.0, dot(surfN, lightDir));
    float oppSpec = max(0.0, dot(surfN, oppDir));
    float fresnelRim = pow(1.0 - surfN.z, 2.4) * pow(t, 1.35) * (0.35 + 0.65 * depthEnable);

    float primaryHighlight = pow(ndotl, 9.0) * pow(t, 1.65) * specAlpha;
    float causticArc = pow(oppSpec, 6.0) * pow(t, 1.95) * (0.16 * specAlpha * (0.30 + 0.70 * depthEnable));
    float domeGloss = pow(max(0.0, sphereZ), 3.0) * (0.012 * specAlpha);
    col.rgb += half3(0.98, 0.99, 1.0) * half((primaryHighlight * 0.16 + causticArc + fresnelRim * 0.09 + domeGloss) * col.a);

    float meniscusBand = sin(t * 3.14159265) * pow(t, 0.90);
    float crease = meniscusBand * innerShadow * (0.45 + 0.75 * depthEnable);
    col.rgb *= half(clamp(1.0 - crease, 0.76, 1.0));
    return col;
}
"""

/**
 * Provides an isolated live backdrop layer inside an app screen so floating [overlay] controls
 * (such as bottom floating tab capsules or action bars) using `Modifier.inAppLiquidGlass` refract
 * live scrolling app content behind them. Inside [backdrop], `LocalInAppGlassEnv` is null to
 * prevent recursive GraphicsLayer capture cycles.
 */
@Composable
fun InAppGlassScaffold(
    modifier: Modifier = Modifier,
    backdrop: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit
) {
    val layer = rememberGraphicsLayer()
    val origin = remember { mutableStateOf(Offset.Zero) }
    val env = remember(layer) { InAppGlassEnv(layer, origin) }
    Box(modifier = modifier) {
        CompositionLocalProvider(LocalInAppGlassEnv provides null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .recordInto(layer, origin),
                content = backdrop
            )
        }
        CompositionLocalProvider(LocalInAppGlassEnv provides env) {
            overlay()
        }
    }
}

/**
 * Apple iOS 26/27 Optical In-App Liquid Glass for floating bars, capsules, buttons, and pills.
 * Never samples Home Screen wallpaper textures (`GlassTextures` or `LocalGlassEnv`).
 * When [config] is supplied (e.g. from Liquid Glass Studio), drives exact per-config blur,
 * 3D water-droplet dome refraction, chromatic dispersion, meniscus bevel, rim shine, and shadow.
 */
@Composable
fun Modifier.inAppLiquidGlass(
    shape: Shape = RoundedCornerShape(20.dp),
    tone: InAppGlassTone = InAppGlassTone.Neutral,
    accentColor: Color = Color(0xFF0A84FF),
    darkSurface: Boolean = true,
    tintOverride: Color? = null,
    press: Float = 0f,
    config: LiquidGlassConfig? = null
): Modifier {
    val reduceTrans = LiquidGlassManager.reduceTransparency
    val highContrast = LiquidGlassManager.increaseContrast
    val thinRim = LiquidGlassManager.thinWhiteRimEnabled
    val inAppEnv = LocalInAppGlassEnv.current
    val density = androidx.compose.ui.platform.LocalDensity.current

    val useLiveLens = inAppEnv != null && !reduceTrans && Build.VERSION.SDK_INT >= 33
    val livePos = remember { mutableStateOf(Offset.Zero) }
    val liveLayer = if (useLiveLens) rememberGraphicsLayer() else null
    val liveShader = remember(useLiveLens) {
        if (useLiveLens) runCatching { RuntimeShader(IN_APP_LENS_AGSL) }.getOrNull() else null
    }
    val kInt = (config?.intensity ?: 1f).coerceIn(0.25f, 1.85f)
    val thickMul = (config?.thicknessDp ?: 1f).coerceIn(0.25f, 3.0f)
    val reqBlurDp = if (config != null) {
        val raw = (config.blurDp * kInt).coerceIn(0f, 40f)
        if (raw < 0.15f) 0f else raw.coerceIn(0f, 36f)
    } else 3.5f
    val microBlurFx = remember(
        useLiveLens,
        density.density,
        reqBlurDp,
        config?.saturation,
        config?.contrast,
        config?.brightness
    ) {
        if (useLiveLens && Build.VERSION.SDK_INT >= 33) {
            val blurFx = if (reqBlurDp >= 0.20f) {
                val b = max(0.35f, reqBlurDp * density.density)
                AndroidRenderEffect.createBlurEffect(b, b, AndroidShader.TileMode.CLAMP)
            } else null

            val colorFx = if (config != null) {
                val m = AndroidColorMatrix().apply { setSaturation(config.saturation.coerceIn(0.4f, 1.6f)) }
                val k = config.contrast.coerceIn(0.75f, 1.25f)
                val brightShift = (config.brightness.coerceIn(0.7f, 1.15f) - 1f) * 255f * 0.35f
                val t = ((1f - k) * 0.5f * 255f) + brightShift
                m.postConcat(AndroidColorMatrix(floatArrayOf(k, 0f, 0f, 0f, t, 0f, k, 0f, 0f, t, 0f, 0f, k, 0f, t, 0f, 0f, 0f, 1f, 0f)))
                AndroidRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(m))
            } else null

            when {
                blurFx != null && colorFx != null -> AndroidRenderEffect.createChainEffect(colorFx, blurFx)
                blurFx != null -> blurFx
                colorFx != null -> colorFx
                else -> null
            }
        } else null
    }

    val shadowMod = if (!reduceTrans && config != null && config.shadowDp > 0.2f) {
        val sAlpha = config.shadowAlpha.coerceIn(0.04f, 0.48f)
        Modifier.shadow(
            elevation = config.shadowDp.coerceIn(0f, 24f).dp,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = sAlpha),
            spotColor = Color.Black.copy(alpha = (sAlpha * 1.15f).coerceAtMost(0.52f))
        )
    } else Modifier

    return this
        .then(shadowMod)
        .then(
            if (useLiveLens) {
                Modifier.onGloballyPositioned { livePos.value = it.positionInRoot() }
            } else {
                Modifier
            }
        )
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val outlinePath = Path().apply { addOutline(outline) }
            val rimW = if (config != null) {
                (if (highContrast) max(config.rimDp, 1.4f) else config.rimDp.coerceIn(0.35f, 3.0f)).dp.toPx()
            } else {
                (if (highContrast) 1.35.dp else 0.95.dp).toPx()
            }
            val topColor: Color
            val bottomColor: Color

            if (reduceTrans) {
                val baseDark = Color(0xFF1C1C1E)
                val baseLight = Color(0xFFF2F2F7)
                val base = if (darkSurface) baseDark else baseLight
                val tintBlend = tintOverride ?: config?.tint ?: when (tone) {
                    InAppGlassTone.Accent -> accentColor.copy(alpha = 0.24f)
                    InAppGlassTone.Elevated -> Color.White.copy(alpha = if (darkSurface) 0.10f else 0.76f)
                    else -> Color.Transparent
                }
                topColor = tintBlend.compositeOver(base)
                bottomColor = tintBlend.copy(alpha = (tintBlend.alpha * 0.7f)).compositeOver(
                    if (darkSurface) Color(0xFF141416) else Color(0xFFE5E5EA)
                )
            } else if (config != null) {
                val boost = if (highContrast) 0.14f else 0f
                val effTint = tintOverride ?: config.tint
                val baseA = (effTint.alpha * config.opacity * (0.65f + 0.35f * kInt) + boost + press * 0.04f).coerceIn(0f, 0.88f)
                topColor = effTint.copy(alpha = baseA)
                bottomColor = effTint.copy(alpha = (baseA * 0.78f).coerceIn(0f, 0.82f))
            } else if (useLiveLens) {
                // Crystal-clear optical glass veil allowing refracted live content to shine through
                val boost = if (highContrast) 0.10f else 0f
                if (tintOverride != null) {
                    topColor = tintOverride.copy(alpha = (tintOverride.alpha * 0.35f + boost + press * 0.04f).coerceIn(0.08f, 0.42f))
                    bottomColor = tintOverride.copy(alpha = (tintOverride.alpha * 0.24f + boost).coerceIn(0.06f, 0.34f))
                } else if (darkSurface) {
                    topColor = when (tone) {
                        InAppGlassTone.Accent -> accentColor.copy(alpha = 0.16f).compositeOver(Color(0xFF20242C).copy(0.28f))
                        InAppGlassTone.Subtle -> Color(0xFF1C2028).copy(alpha = (0.18f + boost).coerceAtMost(0.40f))
                        else -> Color(0xFF22262E).copy(alpha = (0.24f + boost + press * 0.06f).coerceAtMost(0.46f))
                    }
                    bottomColor = Color(0xFF14171D).copy(alpha = (0.18f + boost).coerceAtMost(0.38f))
                } else {
                    topColor = when (tone) {
                        InAppGlassTone.Accent -> accentColor.copy(alpha = 0.12f).compositeOver(Color.White.copy(0.16f))
                        InAppGlassTone.Subtle -> Color.White.copy(alpha = (0.09f + boost).coerceAtMost(0.28f))
                        else -> Color.White.copy(alpha = (0.14f + boost + press * 0.05f).coerceAtMost(0.34f))
                    }
                    bottomColor = Color(0xFFF6F9FF).copy(alpha = (0.09f + boost).coerceAtMost(0.26f))
                }
            } else if (tintOverride != null) {
                val boost = if (highContrast) 0.12f else 0f
                val alphaTop = (tintOverride.alpha * 0.62f + 0.06f + boost + press * 0.05f).coerceIn(0.14f, 0.78f)
                val alphaBot = (tintOverride.alpha * 0.46f + boost).coerceIn(0.10f, 0.68f)
                topColor = tintOverride.copy(alpha = alphaTop)
                bottomColor = tintOverride.copy(alpha = alphaBot)
            } else if (darkSurface) {
                val boost = if (highContrast) 0.14f else 0f
                when (tone) {
                    InAppGlassTone.Subtle -> {
                        topColor = Color(0xFF2A2D34).copy(alpha = (0.34f + boost + press * 0.06f).coerceAtMost(0.76f))
                        bottomColor = Color(0xFF1A1C22).copy(alpha = (0.26f + boost).coerceAtMost(0.70f))
                    }
                    InAppGlassTone.Elevated -> {
                        topColor = Color(0xFF343842).copy(alpha = (0.50f + boost + press * 0.08f).coerceAtMost(0.84f))
                        bottomColor = Color(0xFF1F2229).copy(alpha = (0.38f + boost).coerceAtMost(0.78f))
                    }
                    InAppGlassTone.Accent -> {
                        topColor = accentColor.copy(alpha = (0.22f + boost * 0.4f + press * 0.06f).coerceAtMost(0.55f))
                            .compositeOver(Color(0xFF242830).copy(alpha = 0.48f))
                        bottomColor = Color(0xFF181B21).copy(alpha = (0.38f + boost).coerceAtMost(0.76f))
                    }
                    InAppGlassTone.Neutral -> {
                        topColor = Color(0xFF2B2F37).copy(alpha = (0.42f + boost + press * 0.06f).coerceAtMost(0.80f))
                        bottomColor = Color(0xFF1B1E24).copy(alpha = (0.32f + boost).coerceAtMost(0.74f))
                    }
                }
            } else {
                val boost = if (highContrast) 0.14f else 0f
                when (tone) {
                    InAppGlassTone.Subtle -> {
                        topColor = Color.White.copy(alpha = (0.24f + boost).coerceAtMost(0.68f))
                        bottomColor = Color(0xFFEFF3FA).copy(alpha = (0.16f + boost).coerceAtMost(0.60f))
                    }
                    InAppGlassTone.Elevated -> {
                        topColor = Color.White.copy(alpha = (0.38f + boost + press * 0.06f).coerceAtMost(0.78f))
                        bottomColor = Color(0xFFEAF0F9).copy(alpha = (0.26f + boost).coerceAtMost(0.70f))
                    }
                    InAppGlassTone.Accent -> {
                        topColor = accentColor.copy(alpha = 0.12f).compositeOver(Color.White.copy(alpha = 0.34f))
                        bottomColor = accentColor.copy(alpha = 0.06f).compositeOver(Color(0xFFEAF0F9).copy(alpha = 0.24f))
                    }
                    InAppGlassTone.Neutral -> {
                        topColor = Color.White.copy(alpha = (0.30f + boost).coerceAtMost(0.74f))
                        bottomColor = Color(0xFFEFF4FB).copy(alpha = (0.20f + boost).coerceAtMost(0.66f))
                    }
                }
            }

            val bodyBrush = Brush.verticalGradient(listOf(topColor, bottomColor))
            val specMul = if (config != null) (config.specAlpha * config.opacity * kInt).coerceIn(0f, 1.35f) else 1f
            val meniscusHighlightBrush = Brush.verticalGradient(
                0.0f to (config?.borderTint ?: Color.White).copy(alpha = ((if (darkSurface) 0.16f else 0.22f) * specMul).coerceIn(0f, 0.28f)),
                0.12f to (config?.borderTint ?: Color.White).copy(alpha = ((if (darkSurface) 0.03f else 0.05f) * specMul).coerceIn(0f, 0.09f)),
                0.50f to Color.Transparent,
                0.88f to (config?.borderTint ?: Color.White).copy(alpha = ((if (darkSurface) 0.03f else 0.05f) * specMul).coerceIn(0f, 0.08f)),
                1.0f to (config?.borderTint ?: Color.White).copy(alpha = ((if (darkSurface) 0.11f else 0.16f) * specMul).coerceIn(0f, 0.24f))
            )
            val innerShadowAmt = if (config != null) {
                (config.innerShadow * 1.15f * (0.75f + 0.25f * thickMul)).coerceIn(0f, 0.22f)
            } else if (darkSurface) 0.14f else 0.05f
            val innerShadowBrush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Transparent,
                    Color.Black.copy(alpha = innerShadowAmt)
                ),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = (size.maxDimension * 0.68f).coerceAtLeast(1f)
            )
            val rimAlphaPeak = when {
                highContrast -> 0.88f
                config != null -> (config.rimAlpha * config.opacity * (0.58f + 0.42f * kInt) * config.borderBrightness).coerceIn(0.05f, 0.98f)
                tone == InAppGlassTone.Accent -> 0.70f
                darkSurface -> 0.46f
                else -> 0.82f
            }
            val rimColor = config?.borderTint ?: Color.White
            val rimLead = if (config == null && tone == InAppGlassTone.Accent) {
                accentColor.copy(alpha = rimAlphaPeak)
            } else {
                rimColor.copy(alpha = rimAlphaPeak)
            }
            val rimTrail = if (config != null) {
                rimColor.copy(alpha = (rimAlphaPeak * 0.88f).coerceIn(0.04f, 0.94f))
            } else if (darkSurface) {
                Color.White.copy(alpha = if (highContrast) 0.36f else 0.28f)
            } else {
                Color.White.copy(alpha = if (highContrast) 0.60f else 0.72f)
            }
            val angleRad = Math.toRadians((config?.lightAngleDeg ?: 315f).toDouble())
            val lx = cos(angleRad).toFloat()
            val ly = sin(angleRad).toFloat()
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val rimStart = if (config != null) Offset(cx - lx * cx, cy - ly * cy) else Offset.Zero
            val rimEnd = if (config != null) Offset(cx + lx * cx, cy + ly * cy) else Offset(size.width, size.height)

            val rimBrush = Brush.linearGradient(
                0.0f to rimLead,
                0.28f to rimColor.copy(alpha = rimAlphaPeak * 0.34f),
                0.55f to (if (darkSurface) Color.White else Color(0xFF0F172A)).copy(alpha = 0.08f),
                0.82f to rimColor.copy(alpha = rimAlphaPeak * 0.38f),
                1.0f to rimTrail,
                start = rimStart,
                end = rimEnd
            )
            val rimStroke = Stroke(width = rimW)
            val cornerR = when {
                config != null && config.cornerRadiusDp >= 0f -> config.cornerRadiusDp.dp.toPx()
                shape is CornerBasedShape -> shape.topStart.toPx(size, this)
                else -> size.minDimension * 0.48f
            }.coerceIn(0f, size.minDimension * 0.5f).coerceAtLeast(1f)

            onDrawWithContent {
                if (useLiveLens && inAppEnv != null && liveLayer != null && liveShader != null &&
                    Build.VERSION.SDK_INT >= 33 && size.width >= 2f && size.height >= 2f
                ) {
                    val pad = 34.dp.toPx()
                    val rel = livePos.value - inAppEnv.origin.value
                    liveLayer.record(
                        this,
                        layoutDirection,
                        IntSize((size.width + 2f * pad).toInt().coerceAtLeast(4), (size.height + 2f * pad).toInt().coerceAtLeast(4))
                    ) {
                        translate(pad - rel.x, pad - rel.y) {
                            drawLayer(inAppEnv.backdrop)
                        }
                    }
                    val shaderBevel = if (config != null) {
                        min((config.bevelDp * thickMul).dp.toPx(), size.minDimension * 0.48f).coerceAtLeast(1f)
                    } else {
                        min(16.dp.toPx(), size.minDimension * 0.46f)
                    }
                    val shaderStrength = if (config != null) {
                        min((config.strengthDp * (0.4f + 0.6f * kInt) * (0.75f + 0.25f * thickMul) * (1f + press * 0.20f)).dp.toPx(), size.minDimension * 0.44f)
                    } else {
                        min(11.dp.toPx() * (1f + press * 0.22f), size.minDimension * 0.36f)
                    }
                    val shaderChroma = if (config != null) {
                        (config.chroma * kInt).coerceIn(0f, 0.36f)
                    } else if (highContrast) 0.012f else 0.042f

                    liveShader.setFloatUniform("size", size.width, size.height)
                    liveShader.setFloatUniform("pad", pad)
                    liveShader.setFloatUniform("radius", cornerR)
                    liveShader.setFloatUniform("bevel", shaderBevel)
                    liveShader.setFloatUniform("strength", shaderStrength)
                    liveShader.setFloatUniform("chroma", shaderChroma)
                    liveShader.setFloatUniform("lightAngle", config?.lightAngleDeg ?: 315f)
                    liveShader.setFloatUniform("specAlpha", if (config != null) (config.specAlpha * config.opacity * kInt).coerceIn(0f, 1.2f) else 0.42f)
                    liveShader.setFloatUniform("innerShadow", if (config != null) (config.innerShadow * 3.2f).coerceIn(0f, 0.38f) else 0.06f)

                    val shaderFx = AndroidRenderEffect.createRuntimeShaderEffect(liveShader, "image")
                    val finalFx = if (microBlurFx != null) {
                        AndroidRenderEffect.createChainEffect(shaderFx, microBlurFx)
                    } else {
                        shaderFx
                    }
                    liveLayer.renderEffect = finalFx.asComposeRenderEffect()
                    translate(-pad, -pad) { drawLayer(liveLayer) }
                }

                clipPath(outlinePath) {
                    drawRect(brush = bodyBrush)
                    if (!reduceTrans) {
                        drawRect(brush = innerShadowBrush)
                        drawRect(brush = meniscusHighlightBrush)
                    }
                }
                drawContent()
                if (thinRim || highContrast) {
                    drawOutline(outline = outline, brush = rimBrush, style = rimStroke)
                }
            }
        }
}

