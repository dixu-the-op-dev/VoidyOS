package com.xos20.launcher.liquidglass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.xos20.launcher.perf.InteractionGate
import com.xos20.launcher.perf.LagGuard
import com.xos20.launcher.perf.LagLevel
import com.xos20.launcher.perf.xosTrace
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance

private const val SAMPLER_AGSL = """
uniform shader sharp;
uniform shader soft;
uniform shader heavy;
uniform float2 size;
uniform float2 origin;
uniform float2 cropOffset;
uniform float cropScale;
uniform float radius;
uniform float bevel;
uniform float strength;
uniform float chroma;
uniform float blurMix;
uniform float sat;
uniform float bright;
uniform float contrast;
uniform float lightAngle;
uniform float specAlpha;
uniform float innerShadow;

float sdRR(float2 p, float2 hs, float r) {
    float2 q = abs(p) - (hs - float2(r));
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float2 toTex(float2 screenPt) {
    return (screenPt - cropOffset) / max(cropScale, 0.0001);
}

half4 tap(float2 texPt) {
    half4 a = sharp.eval(texPt);
    half4 b = soft.eval(texPt);
    half4 c = heavy.eval(texPt);
    return blurMix < 0.45 ? mix(a, b, half(blurMix / 0.45)) : mix(b, c, half((blurMix - 0.45) / 0.55));
}

half4 main(float2 frag) {
    float2 hs = size * 0.5;
    float2 p = frag - hs;
    float minHalf = max(min(hs.x, hs.y), 1.0);
    float inside = -sdRR(p, hs, radius);
    float2 g = float2(
        sdRR(p + float2(1.0, 0.0), hs, radius) - sdRR(p - float2(1.0, 0.0), hs, radius),
        sdRR(p + float2(0.0, 1.0), hs, radius) - sdRR(p - float2(0.0, 1.0), hs, radius)
    );
    float2 n = g / max(length(g), 0.0001);
    float u = clamp(inside / minHalf, 0.0, 1.0);
    float rimBand = min(max(bevel * 1.18, 12.0), minHalf * 0.64);
    float t = clamp(1.0 - inside / rimBand, 0.0, 1.0);
    float k = t * t * (3.0 - 2.0 * t);
    float rimPow = pow(t, 1.40);
    float rimLip = pow(t, 3.20);
    float depthEnable = clamp(strength / max(minHalf * 0.10, 3.0), 0.0, 1.0);

    // Super Liquid Glass 3D water-droplet dome magnification + pronounced curved bezel meniscus refraction
    float2 domeCoord = p / max(hs, float2(1.0));
    float radialSq = clamp(dot(domeCoord, domeCoord), 0.0, 1.0);
    float sphereZ = sqrt(max(0.03, 1.0 - radialSq));
    float dome = mix(1.0 - pow(1.0 - u, 1.55), sphereZ, 0.44);
    float zoomAmount = clamp(strength / max(minHalf * 2.8, 48.0), 0.0, 0.095) * depthEnable;
    float domeMag = 1.0 - zoomAmount * dome;
    float2 center = origin + hs;
    float2 base = center + (origin + frag - center) * domeMag;

    // Strong curved edge S-bend refraction so icons & clocks visibly wrap around the glass rim
    float lensDispPx = min(strength * 0.90, min(minHalf * 0.54, 52.0)) * (k * 0.24 + rimPow * 0.52 + rimLip * 0.24);
    float2 tang = float2(-n.y, n.x);
    float2 swirlBend = tang * (dot(domeCoord, tang) * 0.16 * lensDispPx * rimPow);
    float2 sampleCenter = base - n * lensDispPx + swirlBend;

    // Authentic Super Liquid Glass prism chromatic dispersion strictly along the outer meniscus curve
    float rimDispZone = pow(t, 2.05);
    float chromaPx = min(chroma * 15.5, 4.4) * rimDispZone * depthEnable;
    float2 texG = toTex(sampleCenter);
    half4 col;
    if (chromaPx > 0.08) {
        half4 centerCol = tap(texG);
        float2 rPt = sampleCenter - n * (chromaPx * 1.15);
        float2 bPt = sampleCenter + n * (chromaPx * 1.05);
        half4 rTap = mix(tap(toTex(rPt)), soft.eval(toTex(rPt)), half(0.38 * rimDispZone));
        half4 bTap = mix(tap(toTex(bPt)), soft.eval(toTex(bPt)), half(0.38 * rimDispZone));
        col = half4(rTap.r, centerCol.g, bTap.b, 1.0);
    } else {
        col = tap(texG);
    }

    half l = dot(col.rgb, half3(0.299, 0.587, 0.114));
    col.rgb = mix(half3(l), col.rgb, half(sat));
    col.rgb = (col.rgb - half3(0.5)) * half(contrast) + half3(0.5);
    col.rgb *= half(bright);

    // 3D Surface Normal & Dual-Crescent Specular + Internal Caustic Bounce
    float bevelSlope = (0.38 + 2.05 * pow(t, 1.15)) * depthEnable;
    float3 surfN = normalize(float3(n.x * bevelSlope + domeCoord.x * 0.22 * depthEnable,
                                    n.y * bevelSlope + domeCoord.y * 0.22 * depthEnable,
                                    max(0.16, sphereZ)));
    float radAngle = radians(lightAngle);
    float3 lightDir = normalize(float3(cos(radAngle), sin(radAngle), 0.68));
    float3 oppDir = normalize(float3(-cos(radAngle), -sin(radAngle), 0.50));
    float ndotl = max(0.0, dot(surfN, lightDir));
    float oppSpec = max(0.0, dot(surfN, oppDir));
    float fresnelRim = pow(1.0 - surfN.z, 2.0) * pow(t, 1.15) * (0.45 + 0.55 * depthEnable);

    float primaryHighlight = pow(ndotl, 7.5) * pow(t, 1.30) * specAlpha;
    float sharpLip = pow(ndotl, 16.0) * rimLip * specAlpha;
    float causticArc = pow(oppSpec, 4.8) * pow(t, 1.55) * (0.30 * specAlpha * (0.40 + 0.60 * depthEnable));
    float domeGloss = pow(max(0.0, sphereZ), 2.8) * (0.028 * specAlpha);
    half3 prismGlow = mix(half3(0.96, 0.99, 1.0), half3(0.84, 0.95, 1.0), half(rimLip));
    col.rgb += prismGlow * half(primaryHighlight * 0.34 + sharpLip * 0.26 + causticArc + fresnelRim * 0.22 + domeGloss);

    // 3D Inner Bevel Thickness Crease (meniscus depth just inside the bright outer rim)
    float meniscusBand = sin(t * 3.14159265) * pow(t, 0.78);
    float crease = meniscusBand * innerShadow * (0.55 + 0.85 * depthEnable);
    col.rgb *= half(clamp(1.0 - crease, 0.66, 1.0));

    return clamp(col, half4(0.0), half4(1.0));
}
"""

/**
 * Shared window-sized GlassTextures computed ONCE off the main thread per wallpaper.
 * Eliminates N-per-surface blur passes and per-surface GraphicsLayer allocations.
 */
object GlassTextures {
    @Volatile var sharp: BitmapShader? = null
        private set
    @Volatile var soft: BitmapShader? = null
        private set
    @Volatile var heavy: BitmapShader? = null
        private set
    @Volatile var softImageBitmap: ImageBitmap? = null
        private set
    @Volatile var heavyImageBitmap: ImageBitmap? = null
        private set
    @Volatile var widthPx: Int = 0
        private set
    @Volatile var heightPx: Int = 0
        private set
    @Volatile var lastBuildId: Int = 0
        private set
    @Volatile var lastWallIdentity: Int = 0
        private set

    var version by mutableIntStateOf(0)
        private set

    private var prevSoftBmp: Bitmap? = null
    private var prevHeavyBmp: Bitmap? = null

    fun build(wall: Bitmap, wallId: Int, blurDownsampled: (Bitmap, Int) -> Bitmap) {
        if (wall.isRecycled || wall.width <= 0 || wall.height <= 0) return
        val identity = System.identityHashCode(wall)
        if (lastBuildId == wallId && lastWallIdentity == identity && sharp != null && widthPx == wall.width && heightPx == wall.height) return

        xosTrace("GlassTextures.build") {
            fun wrap(b: Bitmap): BitmapShader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply {
                    setScale(wall.width / max(1f, b.width.toFloat()), wall.height / max(1f, b.height.toFloat()))
                })
            }

            val softBmp = blurDownsampled(wall, 9)
            val heavyBmp = blurDownsampled(wall, 22)
            val sShader = wrap(wall)
            val mShader = wrap(softBmp)
            val hShader = wrap(heavyBmp)
            val sIb = softBmp.asImageBitmap()
            val hIb = heavyBmp.asImageBitmap()

            sharp = sShader
            soft = mShader
            heavy = hShader
            softImageBitmap = sIb
            heavyImageBitmap = hIb
            prevSoftBmp = softBmp
            prevHeavyBmp = heavyBmp
            widthPx = wall.width
            heightPx = wall.height
            lastBuildId = wallId
            lastWallIdentity = identity
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                version++
            }
        }
    }
}

internal fun modifierFastLiquidGlass(
    config: LiquidGlassConfig,
    shape: Shape,
    press: Float
): Modifier {
    val reduceTrans = LiquidGlassManager.reduceTransparency
    val shadowMod = if (!reduceTrans && config.shadowDp > 0.2f) {
        val sAlpha = config.shadowAlpha.coerceIn(0.04f, 0.45f)
        Modifier.shadow(
            elevation = config.shadowDp.coerceIn(0f, 24f).dp,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = sAlpha),
            spotColor = Color.Black.copy(alpha = (sAlpha * 1.15f).coerceAtMost(0.50f))
        )
    } else Modifier
    return shadowMod.then(LiquidGlassNodeElement(config, shape, press, GlassTextures.version))
}

private data class LiquidGlassNodeElement(
    val config: LiquidGlassConfig,
    val shape: Shape,
    val press: Float,
    val texVer: Int
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create(): LiquidGlassNode = LiquidGlassNode(config, shape, press, texVer)

    override fun update(node: LiquidGlassNode) {
        node.updateParams(config, shape, press, texVer)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlassNode"
        properties["preset"] = config.tint.value
        properties["blurDp"] = config.blurDp
        properties["press"] = press
        properties["texVer"] = texVer
    }
}

private class LiquidGlassNode(
    private var config: LiquidGlassConfig,
    private var shape: Shape,
    private var press: Float,
    private var texVer: Int
) : Modifier.Node(),
    DrawModifierNode,
    LayoutAwareModifierNode,
    CompositionLocalConsumerModifierNode {

    private var originRoot = Offset.Zero
    private var cachedSize = Size.Zero
    private var cachedDensity = -1f
    private var cachedTexVersion = -1
    private var cachedOutline: Outline? = null
    private var cachedPath: Path? = null
    private var cachedRimBrush: Brush? = null
    private var cachedInnerMeniscusBrush: Brush? = null
    private var cachedTopLipBrush: Brush? = null
    private var cachedBottomShadeBrush: Brush? = null
    private var cachedSolidBrush: Brush? = null
    private var cachedWarmupBrush: Brush? = null
    private var cachedRimStroke: Stroke? = null
    private var cachedInnerStroke: Stroke? = null
    private var cachedContourOuterBrush: Brush? = null
    private var cachedContourInnerBrush: Brush? = null
    private var cachedContourOuterStroke: Stroke? = null
    private var cachedContourInnerStroke: Stroke? = null
    private var allowContourGlow: Boolean = true

    private var samplerShader: RuntimeShader? = null
    private var shaderBrush: ShaderBrush? = null
    private var shaderFailed: Boolean = false

    fun updateParams(config: LiquidGlassConfig, shape: Shape, press: Float, texVer: Int) {
        val invalidateGeom = this.shape != shape ||
            this.config.cornerRadiusDp != config.cornerRadiusDp ||
            this.config != config ||
            this.press != press
        val texChanged = this.texVer != texVer
        this.config = config
        this.shape = shape
        this.press = press
        this.texVer = texVer
        if (texChanged) {
            cachedTexVersion = -1
            shaderBrush = null
        }
        if (invalidateGeom) {
            cachedSize = Size.Zero
        }
        if (invalidateGeom || texChanged) {
            invalidateDraw()
        }
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        val next = coordinates.positionInRoot()
        val rx = next.x.roundToInt().toFloat()
        val ry = next.y.roundToInt().toFloat()
        if (originRoot.x != rx || originRoot.y != ry) {
            originRoot = Offset(rx, ry)
            invalidateDraw()
        }
    }

    private fun ensureGeometryAndBrushes(scope: ContentDrawScope, eff: LiquidGlassConfig, lightBg: Boolean) {
        val sz = scope.size
        val den = scope.density
        if (cachedSize == sz && cachedDensity == den && cachedOutline != null) return

        cachedSize = sz
        cachedDensity = den
        val outline = shape.createOutline(sz, scope.layoutDirection, scope)
        cachedOutline = outline
        cachedPath = Path().apply { addOutline(outline) }

        val kInt = eff.intensity.coerceIn(0.25f, 1.85f)
        val thick = eff.thicknessDp.coerceIn(0.25f, 3.0f)
        val rimBright = eff.borderBrightness.coerceIn(0.4f, 1.6f)
        val rimColor = eff.borderTint
        val a = ((eff.rimAlpha + 0.22f * press) * eff.opacity * (0.58f + 0.42f * kInt) * rimBright).coerceIn(0f, 1f)
        val rad = Math.toRadians(eff.lightAngleDeg.toDouble())
        val lx = cos(rad).toFloat()
        val ly = sin(rad).toFloat()
        val cx = sz.width * 0.5f
        val cy = sz.height * 0.5f
        val startOffset = Offset(cx - lx * cx, cy - ly * cy)
        val endOffset = Offset(cx + lx * cx, cy + ly * cy)
        val isObsidianBar = eff.dark && eff.tint == Color.Black && eff.blurDp <= 0.1f

        cachedRimBrush = Brush.linearGradient(
            0.0f to rimColor.copy((a * 0.96f).coerceIn(0.18f, 0.98f)),
            0.22f to rimColor.copy((a * 0.42f).coerceIn(0.08f, 0.62f)),
            0.50f to rimColor.copy((a * 0.14f).coerceIn(0.03f, 0.32f)),
            0.78f to rimColor.copy((a * 0.44f).coerceIn(0.08f, 0.64f)),
            1.0f to rimColor.copy((a * 0.88f).coerceIn(0.16f, 0.94f)),
            start = startOffset,
            end = endOffset
        )
        cachedInnerMeniscusBrush = Brush.linearGradient(
            0.0f to rimColor.copy((0.065f * eff.opacity * kInt).coerceIn(0f, 0.13f)),
            0.50f to rimColor.copy((0.012f * eff.opacity * kInt).coerceIn(0f, 0.03f)),
            1.0f to rimColor.copy((0.055f * eff.opacity * kInt).coerceIn(0f, 0.11f)),
            start = startOffset,
            end = endOffset
        )
        val topLipAlpha = (eff.specAlpha * 0.12f * eff.opacity * (0.50f + 0.50f * kInt) * (1f + press)).coerceIn(0f, 0.16f)
        cachedTopLipBrush = Brush.verticalGradient(
            0.0f to rimColor.copy(topLipAlpha),
            0.12f to rimColor.copy(topLipAlpha * 0.24f),
            0.24f to Color.Transparent
        )
        val shadeMul = (if (eff.dark) 1f else 0.14f) * (0.75f + 0.25f * thick)
        cachedBottomShadeBrush = Brush.verticalGradient(
            0.78f to Color.Transparent,
            1.0f to Color.Black.copy((eff.bottomShade * shadeMul).coerceIn(0f, 1f))
        )
        cachedRimStroke = Stroke(with(scope) { eff.rimDp.coerceIn(0.35f, 2.8f).dp.toPx() })
        cachedInnerStroke = Stroke(with(scope) { (1.10f * thick).coerceIn(0.6f, 2.4f).dp.toPx() })
        allowContourGlow = !isObsidianBar
        val glowStrength = ((0.045f + 0.04f * press) * eff.opacity * (0.55f + 0.45f * kInt) * rimBright)
            .coerceIn(0.02f, 0.10f)
        cachedContourOuterBrush = Brush.linearGradient(
            0.0f to rimColor.copy(alpha = glowStrength),
            0.35f to rimColor.copy(alpha = glowStrength * 0.28f),
            0.65f to rimColor.copy(alpha = glowStrength * 0.22f),
            1.0f to rimColor.copy(alpha = glowStrength * 0.80f),
            start = startOffset,
            end = endOffset
        )
        cachedContourInnerBrush = Brush.linearGradient(
            0.0f to rimColor.copy(alpha = (glowStrength * 1.1f).coerceIn(0.03f, 0.16f)),
            0.42f to rimColor.copy(alpha = glowStrength * 0.18f),
            1.0f to rimColor.copy(alpha = (glowStrength * 0.85f).coerceIn(0.03f, 0.14f)),
            start = startOffset,
            end = endOffset
        )
        cachedContourOuterStroke = Stroke(with(scope) { (1.8f * (0.85f + 0.15f * thick)).coerceIn(1.2f, 2.6f).dp.toPx() })
        cachedContourInnerStroke = Stroke(with(scope) { (1.5f * (0.85f + 0.15f * thick)).coerceIn(1.0f, 2.2f).dp.toPx() })

        cachedSolidBrush = when {
            eff.dark -> {
                val t = eff.tint.copy(alpha = 0.28f).compositeOver(Color(0xFF141B29))
                Brush.verticalGradient(listOf(t.copy(alpha = 0.96f), Color(0xFF0E131E)))
            }
            lightBg -> {
                val top = eff.tint.copy(alpha = 0.20f).compositeOver(Color(0xFFF8FAFC))
                val bot = eff.tint.copy(alpha = 0.24f).compositeOver(Color(0xFFE2E8F0))
                Brush.verticalGradient(listOf(top, bot))
            }
            else -> {
                val top = eff.tint.copy(alpha = 0.28f).compositeOver(Color(0xFF1E293B))
                val bot = eff.tint.copy(alpha = 0.22f).compositeOver(Color(0xFF0F172A))
                Brush.verticalGradient(listOf(top, bot))
            }
        }
        cachedWarmupBrush = if (eff.dark) {
            Brush.verticalGradient(
                listOf(
                    eff.tint.copy(alpha = eff.tint.alpha.coerceIn(0.32f, 0.56f)).compositeOver(Color(0x66121A2B)),
                    Color(0x520D1420)
                )
            )
        } else {
            val aTop = (eff.tint.alpha.coerceAtLeast(0.18f) * eff.opacity).coerceIn(0.14f, 0.42f)
            val aBot = (aTop * 0.72f).coerceIn(0.10f, 0.34f)
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = aTop),
                    Color.White.copy(alpha = aBot)
                )
            )
        }
    }

    override fun ContentDrawScope.draw() {
        if (size.width < 1f || size.height < 1f) {
            drawContent()
            return
        }
        val currentTexVer = GlassTextures.version
        val env = currentValueOf(LocalGlassEnv)
        val isLightRoot = currentValueOf(LocalIsLightWallpaper)
        val reduceTrans = LiquidGlassManager.reduceTransparency
        val highContrast = LiquidGlassManager.increaseContrast
        val thinRimOn = LiquidGlassManager.thinWhiteRimEnabled
        val lagLevel = LagGuard.level

        val eff = if (highContrast) {
            config.copy(
                rimAlpha = max(config.rimAlpha, 0.96f),
                rimDp = max(config.rimDp, 1.4f),
                contrast = max(config.contrast, 1.16f),
                opacity = 1f,
                tint = config.tint.copy(alpha = max(config.tint.alpha, if (config.dark) 0.52f else 0.42f))
            )
        } else config

        ensureGeometryAndBrushes(this, eff, isLightRoot)
        val outline = cachedOutline ?: return
        val outlinePath = cachedPath ?: return

        xosTrace("LiquidGlassNode.draw") {
            clipPath(outlinePath) {
                if (reduceTrans || lagLevel == LagLevel.Solid) {
                    cachedSolidBrush?.let { drawRect(it) }
                } else {
                    val sharpShader = GlassTextures.sharp
                    val softShader = GlassTextures.soft
                    val heavyShader = GlassTextures.heavy

                    val rs = if (!shaderFailed && Build.VERSION.SDK_INT >= 33 && sharpShader != null && softShader != null && heavyShader != null) {
                        samplerShader ?: runCatching { RuntimeShader(SAMPLER_AGSL) }
                            .onFailure { shaderFailed = true }
                            .getOrNull()
                            ?.also { samplerShader = it }
                    } else null

                    if (rs != null && sharpShader != null && softShader != null && heavyShader != null) {
                        val texVer = currentTexVer
                        if (cachedTexVersion != texVer || shaderBrush == null) {
                            rs.setInputShader("sharp", sharpShader)
                            rs.setInputShader("soft", softShader)
                            rs.setInputShader("heavy", heavyShader)
                            shaderBrush = ShaderBrush(rs)
                            cachedTexVersion = texVer
                        }
                        val kInt = eff.intensity.coerceIn(0.25f, 1.85f)
                        val thickMul = eff.thicknessDp.coerceIn(0.25f, 3.0f)
                        val currentShape = shape
                        val cornerR = when {
                            eff.cornerRadiusDp >= 0f -> eff.cornerRadiusDp.dp.toPx()
                            currentShape is CornerBasedShape -> currentShape.topStart.toPx(size, this)
                            else -> 24.dp.toPx()
                        }.coerceIn(0f, size.minDimension * 0.5f)
                        val relOrigin = env?.origin?.value?.let { originRoot - it } ?: originRoot
                        val rootW = (env?.rootSize?.value?.width ?: 0).toFloat()
                        val rootH = (env?.rootSize?.value?.height ?: 0).toFloat()
                        val wallW = GlassTextures.widthPx.toFloat()
                        val wallH = GlassTextures.heightPx.toFloat()
                        val cropScale = if (rootW > 1f && rootH > 1f && wallW > 1f && wallH > 1f) {
                            max(rootW / wallW, rootH / wallH)
                        } else 1f
                        val cropOffX = if (rootW > 1f && wallW > 1f) (rootW - wallW * cropScale) * 0.5f else 0f
                        val cropOffY = if (rootH > 1f && wallH > 1f) (rootH - wallH * cropScale) * 0.5f else 0f

                        val lensAllowed = lagLevel.ordinal < LagLevel.NoLens.ordinal
                        val chromaAllowed = lagLevel.ordinal < LagLevel.Light.ordinal
                        val effStrength = if (lensAllowed) min((eff.strengthDp * (0.45f + 0.55f * kInt) * (0.78f + 0.22f * thickMul)).dp.toPx(), size.minDimension * 0.48f) else 0f
                        val effChroma = if (chromaAllowed) eff.chroma.coerceIn(0f, 0.45f) * (0.65f + 0.35f * kInt).coerceAtMost(1.25f) else 0f
                        val blurMix = if (eff.blurDp <= 0.05f) 0f else (0.04f + 0.96f * (eff.blurDp / 26f)).coerceIn(0f, 1f)

                        rs.setFloatUniform("size", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                        rs.setFloatUniform("origin", relOrigin.x, relOrigin.y)
                        rs.setFloatUniform("cropOffset", cropOffX, cropOffY)
                        rs.setFloatUniform("cropScale", cropScale)
                        rs.setFloatUniform("radius", cornerR)
                        rs.setFloatUniform("bevel", min((eff.bevelDp * thickMul).dp.toPx(), size.minDimension * 0.48f).coerceAtLeast(1f))
                        rs.setFloatUniform("strength", effStrength)
                        rs.setFloatUniform("chroma", effChroma.coerceIn(0f, 0.45f))
                        rs.setFloatUniform("blurMix", blurMix)
                        rs.setFloatUniform("sat", eff.saturation.coerceIn(0.4f, 2.2f))
                        rs.setFloatUniform("bright", eff.brightness.coerceIn(0.6f, 1.5f))
                        rs.setFloatUniform("contrast", eff.contrast.coerceIn(0.6f, 1.8f))
                        rs.setFloatUniform("lightAngle", eff.lightAngleDeg)
                        rs.setFloatUniform("specAlpha", (eff.specAlpha * eff.opacity * kInt).coerceIn(0f, 1.5f))
                        rs.setFloatUniform("innerShadow", (eff.innerShadow * 2.6f).coerceIn(0f, 0.32f))
                        shaderBrush?.let { drawRect(it) }
                    } else {
                        val fallbackImg = when {
                            eff.blurDp > 14f -> GlassTextures.heavyImageBitmap ?: env?.blurred
                            else -> GlassTextures.softImageBitmap ?: env?.blurred
                        }
                        if (fallbackImg != null) {
                            val relOrigin = env?.origin?.value?.let { originRoot - it } ?: originRoot
                            val rootW = max(1, env?.rootSize?.value?.width ?: GlassTextures.widthPx.coerceAtLeast(1080))
                            val rootH = max(1, env?.rootSize?.value?.height ?: GlassTextures.heightPx.coerceAtLeast(1920))
                            val sx = fallbackImg.width.toFloat() / rootW.toFloat()
                            val sy = fallbackImg.height.toFloat() / rootH.toFloat()
                            val srcX = (relOrigin.x * sx).toInt().coerceIn(0, max(0, fallbackImg.width - 1))
                            val srcY = (relOrigin.y * sy).toInt().coerceIn(0, max(0, fallbackImg.height - 1))
                            val srcW = max(1, min((size.width * sx).roundToInt(), max(1, fallbackImg.width - srcX)))
                            val srcH = max(1, min((size.height * sy).roundToInt(), max(1, fallbackImg.height - srcY)))
                            drawImage(
                                image = fallbackImg,
                                srcOffset = IntOffset(srcX, srcY),
                                srcSize = IntSize(srcW, srcH),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(max(1, size.width.roundToInt()), max(1, size.height.roundToInt()))
                            )
                        } else {
                            (cachedWarmupBrush ?: cachedSolidBrush)?.let { drawRect(it) }
                        }
                    }

                    // Adaptive translucent glass tint + specular sheen + optional bounded caustics
                    val tintA = (eff.tint.alpha * eff.opacity * (0.65f + 0.35f * eff.intensity)).coerceIn(0f, 0.90f)
                    drawRect(eff.tint.copy(alpha = tintA))
                    cachedTopLipBrush?.let { drawRect(it) }
                    cachedInnerStroke?.let { st ->
                        cachedInnerMeniscusBrush?.let { b -> drawOutline(outline, b, style = st) }
                    }
                    if (allowContourGlow && (thinRimOn || highContrast)) {
                        cachedContourInnerStroke?.let { st ->
                            cachedContourInnerBrush?.let { b -> drawOutline(outline, b, style = st) }
                        }
                    }

                    if (lagLevel == LagLevel.Full && eff.fluid > 0.004f && InteractionGate.isInCausticsWindow(SystemClock.uptimeMillis())) {
                        val t = (env?.time?.value ?: 0f) * eff.causticSpeed.coerceIn(0.1f, 3f)
                        val cx = size.width * (0.5f + 0.30f * sin(t))
                        val cy = size.height * (0.5f + 0.30f * cos(t * 0.8f))
                        drawCircle(
                            color = eff.borderTint.copy(alpha = (eff.fluid * 0.45f).coerceIn(0f, 0.25f)),
                            radius = size.maxDimension * 0.38f,
                            center = Offset(cx, cy)
                        )
                    }
                    cachedBottomShadeBrush?.let { drawRect(it) }
                }

                this@draw.drawContent()
            }

            if (allowContourGlow && !reduceTrans && lagLevel != LagLevel.Solid && (thinRimOn || highContrast)) {
                cachedContourOuterStroke?.let { st ->
                    cachedContourOuterBrush?.let { b -> drawOutline(outline, b, style = st) }
                }
            }
            if (thinRimOn || highContrast) {
                cachedRimStroke?.let { st ->
                    cachedRimBrush?.let { b -> drawOutline(outline, b, style = st) }
                }
            }
        }
    }
}
