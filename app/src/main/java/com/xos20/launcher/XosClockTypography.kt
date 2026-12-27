package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect as AndroidRect
import android.graphics.Typeface
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint as ComposePaint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.xos20.launcher.liquidglass.LiquidGlassConfig
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LocalGlassEnv
import com.xos20.launcher.liquidglass.resolveAutoBlackWhiteInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Provides real blurred backdrop coordinates + bitmap to clock glyphs so Frosted Glass,
 * Liquid Glass, Blur-Tinted, and Outline Glass clock numerals refract & blur what is directly behind them.
 */
data class ClockBackdropState(
    val blurredBitmap: ImageBitmap?,
    val containerBoundsInRoot: Rect = Rect.Zero,
    val cropScale: Float = 1f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val cropOffsetProvider: (() -> Offset)? = null
)

val LocalClockBackdrop = compositionLocalOf<ClockBackdropState?> { null }

/**
 * Window-coordinate subject mask state so depth clocks punch out the foreground subject
 * on an offscreen layer using [BlendMode.DstOut] with exact Crop parity.
 */
data class ClockMaskState(
    val maskBitmap: ImageBitmap?,
    val containerBoundsInRoot: Rect = Rect.Zero,
    val cropScale: Float = 1f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val behindSubject: Boolean = true,
    val cropOffsetProvider: (() -> Offset)? = null
)

val LocalClockMask = compositionLocalOf<ClockMaskState?> { null }

enum class ClockFill {
    Solid,
    Gradient,
    WallpaperAdaptive,
    FrostedGlass,
    LiquidGlass,
    Glass,
    OutlineOnly,
    Neon
}

data class ClockStyle(
    val fill: ClockFill = ClockFill.LiquidGlass,
    val color: Color = Color.White,
    val colors: List<Color> = listOf(Color.White, Color(0xFF8EC5FF)),
    val sizeSp: Float = 112f,
    val weight: Int = 500,
    val fontIndex: Int = 14,
    val outlineDp: Float = 0f,
    val outlineColor: Color = Color.White,
    val behindSubject: Boolean = true,
    val opacity: Float = 0.94f,
    val shadowRadius: Float = 12f,
    val glass: LiquidGlassConfig? = null
)

fun Modifier.subjectMask(
    mask: ImageBitmap?,
    behindSubject: Boolean = true,
    containerBoundsInRoot: Rect = Rect.Zero,
    cropScale: Float = 1f,
    cropOffsetX: Float = 0f,
    cropOffsetY: Float = 0f,
    cropOffsetProvider: (() -> Offset)? = null
): Modifier = composed {
    if (!behindSubject || mask == null) return@composed this
    var selfBounds by remember { mutableStateOf(Rect.Zero) }
    this
        .onGloballyPositioned { selfBounds = it.boundsInRoot() }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (size.width < 1f || size.height < 1f) return@drawWithContent
            val cw = containerBoundsInRoot.width
            val ch = containerBoundsInRoot.height
            val mw = mask.width.toFloat().coerceAtLeast(1f)
            val mh = mask.height.toFloat().coerceAtLeast(1f)
            if (cw > 1f && ch > 1f && !selfBounds.isEmpty) {
                val dyn = cropOffsetProvider?.invoke() ?: Offset.Zero
                val effOffX = cropOffsetX + dyn.x
                val effOffY = cropOffsetY + dyn.y
                val relL = selfBounds.left - containerBoundsInRoot.left
                val relT = selfBounds.top - containerBoundsInRoot.top
                val relR = selfBounds.right - containerBoundsInRoot.left
                val relB = selfBounds.bottom - containerBoundsInRoot.top

                val effScale = cropScale.coerceAtLeast(0.5f)
                val ux0 = (relL - effOffX - cw * 0.5f) / effScale + cw * 0.5f
                val uy0 = (relT - effOffY - ch * 0.5f) / effScale + ch * 0.5f
                val ux1 = (relR - effOffX - cw * 0.5f) / effScale + cw * 0.5f
                val uy1 = (relB - effOffY - ch * 0.5f) / effScale + ch * 0.5f

                val fillScale = maxOf(cw / mw, ch / mh).coerceAtLeast(0.001f)
                val drawLeft = (cw - mw * fillScale) * 0.5f
                val drawTop = (ch - mh * fillScale) * 0.5f

                val sx = ((ux0 - drawLeft) / fillScale).roundToInt().coerceIn(0, (mask.width - 2).coerceAtLeast(0))
                val sy = ((uy0 - drawTop) / fillScale).roundToInt().coerceIn(0, (mask.height - 2).coerceAtLeast(0))
                val rx = ((ux1 - drawLeft) / fillScale).roundToInt().coerceIn(sx + 1, mask.width)
                val by = ((uy1 - drawTop) / fillScale).roundToInt().coerceIn(sy + 1, mask.height)
                val sw = (rx - sx).coerceIn(1, (mask.width - sx).coerceAtLeast(1))
                val sh = (by - sy).coerceIn(1, (mask.height - sy).coerceAtLeast(1))

                drawImage(
                    image = mask,
                    srcOffset = IntOffset(sx, sy),
                    srcSize = IntSize(sw, sh),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                    blendMode = BlendMode.DstOut
                )
            } else {
                drawImage(
                    image = mask,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(mask.width, mask.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                    blendMode = BlendMode.DstOut
                )
            }
        }
}

internal data class ClockGlyphBitmaps(
    val fillMask: ImageBitmap,
    val rimMask: ImageBitmap?,
    val outlineMask: ImageBitmap?,
    val widthPx: Int,
    val heightPx: Int
)

internal object ClockGlyphMaskCache {
    private val cache = object : LruCache<String, ClockGlyphBitmaps>(48) {}

    fun getOrCreate(
        context: Context,
        text: String,
        fontResId: Int,
        weightInt: Int,
        isItalic: Boolean,
        fontSizePx: Float,
        letterSpacingPx: Float,
        rimWidthPx: Float,
        outlineWidthPx: Float,
        baseW: Float,
        baseH: Float,
        baselinePx: Float
    ): ClockGlyphBitmaps? {
        if (text.isEmpty()) return null
        val key = "${text}_${fontResId}_${weightInt}_${isItalic}_${fontSizePx.roundToInt()}_${(letterSpacingPx * 10f).roundToInt()}_${(rimWidthPx * 10f).roundToInt()}_${(outlineWidthPx * 10f).roundToInt()}"
        cache.get(key)?.let { return it }

        val baseTf = XosClockFonts.getCachedTypeface(context, resId = fontResId)
        val styledTf = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Typeface.create(baseTf, weightInt.coerceIn(100, 900), isItalic)
            } else {
                Typeface.create(baseTf, if (isItalic) Typeface.ITALIC else Typeface.NORMAL)
            }
        }.getOrDefault(baseTf)

        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = styledTf
            textSize = fontSizePx.coerceAtLeast(1f)
            color = android.graphics.Color.WHITE
            fontFeatureSettings = "tnum"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { fontVariationSettings = "'wght' ${weightInt.coerceIn(100, 900)}" }
            }
            val emSpacing = if (fontSizePx > 0.5f) letterSpacingPx / fontSizePx else 0f
            if (abs(emSpacing) > 0.0001f) {
                letterSpacing = emSpacing
            }
            if (isItalic && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                textSkewX = -0.22f
            }
        }

        val textBounds = AndroidRect()
        paint.getTextBounds(text, 0, text.length, textBounds)
        val measuredAdv = paint.measureText(text)
        val strokePad = ceil((maxOf(rimWidthPx, outlineWidthPx) * 1.2f).toDouble()).toInt().coerceIn(4, 24)
        val w = maxOf(
            baseW.roundToInt(),
            ceil(maxOf(textBounds.width().toFloat(), measuredAdv).toDouble()).toInt() + strokePad * 2
        ).coerceIn(2, 1600)
        val h = maxOf(
            baseH.roundToInt(),
            textBounds.height() + strokePad * 2
        ).coerceIn(2, 1600)

        // Draw centered horizontally and cleanly inside vertical canvas bounds using exact measured glyph box
        val drawX = (w * 0.5f) - (textBounds.left + textBounds.right) * 0.5f
        val centerY = (h * 0.5f) - (textBounds.top + textBounds.bottom) * 0.5f
        val drawBaseline = if (textBounds.height() > 0) centerY else baselinePx

        val fillBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        AndroidCanvas(fillBmp).drawText(text, drawX, drawBaseline, paint)

        val rimBmp = if (rimWidthPx > 0.4f) {
            val rb = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = AndroidCanvas(rb)
            val stPaint = AndroidPaint(paint).apply {
                style = AndroidPaint.Style.STROKE
                strokeWidth = (rimWidthPx * 2.1f).coerceIn(2.2f, 12f)
                strokeJoin = AndroidPaint.Join.ROUND
                strokeCap = AndroidPaint.Cap.ROUND
            }
            c.drawText(text, drawX, drawBaseline, stPaint)
            // Keep ONLY the inner bevel rim strictly inside the true glyph contour
            val maskPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
            c.drawBitmap(fillBmp, 0f, 0f, maskPaint)
            rb
        } else null

        val outlineBmp = if (outlineWidthPx > 0.4f) {
            val ob = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val stPaint = AndroidPaint(paint).apply {
                style = AndroidPaint.Style.STROKE
                strokeWidth = outlineWidthPx.coerceIn(1.5f, 22f)
                strokeJoin = AndroidPaint.Join.ROUND
                strokeCap = AndroidPaint.Cap.ROUND
            }
            AndroidCanvas(ob).drawText(text, drawX, drawBaseline, stPaint)
            ob
        } else null

        val entry = ClockGlyphBitmaps(
            fillMask = fillBmp.asImageBitmap(),
            rimMask = rimBmp?.asImageBitmap(),
            outlineMask = outlineBmp?.asImageBitmap(),
            widthPx = w,
            heightPx = h
        )
        cache.put(key, entry)
        return entry
    }
}

private val glyphLayerPaint = ComposePaint()

@Composable
fun DepthClockText(
    text: String,
    st: ClockStyle,
    mask: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val baseDensity = LocalDensity.current
    val fixed = remember(baseDensity.density) { Density(baseDensity.density, 1f) }
    val fontSpec = remember(st.fontIndex) { XosClockFonts.get(st.fontIndex) }
    val resolvedWeight = st.weight.coerceIn(100, 900)
    val fontFamily = remember(fontSpec.resId, resolvedWeight) {
        XosClockFonts.familyWithWeight(fontSpec.resId, resolvedWeight)
    }
    val clockBackdrop = LocalClockBackdrop.current
    val clockMask = LocalClockMask.current
    val glassEnv = LocalGlassEnv.current
    val activeStudio = st.glass ?: LiquidGlassManager.activeConfig
    val activeBlur = clockBackdrop?.blurredBitmap ?: glassEnv?.blurred
    val containerBounds = when {
        clockBackdrop != null && !clockBackdrop.containerBoundsInRoot.isEmpty -> clockBackdrop.containerBoundsInRoot
        glassEnv != null && glassEnv.rootSize.value.width > 0 -> Rect(
            glassEnv.origin.value.x,
            glassEnv.origin.value.y,
            glassEnv.origin.value.x + glassEnv.rootSize.value.width,
            glassEnv.origin.value.y + glassEnv.rootSize.value.height
        )
        else -> Rect.Zero
    }
    val effMask = mask ?: clockMask?.maskBitmap
    val effBehind = if (mask != null) st.behindSubject else (clockMask?.behindSubject == true && st.behindSubject)
    val effMaskBounds = clockMask?.containerBoundsInRoot?.takeIf { !it.isEmpty } ?: containerBounds

    LaunchedEffect(fontSpec.id, resolvedWeight) {
        XosRuntimeMetrics.recordClockFont(ctx, fontSpec, resolvedWeight)
    }

    CompositionLocalProvider(LocalDensity provides fixed) {
        val tm = rememberTextMeasurer()
        val textStyle = remember(st.sizeSp, resolvedWeight, fontFamily) {
            TextStyle(
                fontFamily = fontFamily,
                fontSize = st.sizeSp.sp,
                fontWeight = FontWeight(resolvedWeight),
                letterSpacing = 0.sp,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
        }
        val layout = remember(text, textStyle) {
            tm.measure(text, textStyle, maxLines = 1, softWrap = false)
        }
        val rimStrokePx = (1.35f * fixed.density).coerceIn(1.5f, 4.5f)
        val outStrokePx = if (st.fill == ClockFill.OutlineOnly) {
            (st.outlineDp.coerceAtLeast(2.2f) * fixed.density)
        } else if (st.outlineDp > 0f) {
            with(fixed) { st.outlineDp.dp.toPx() }
        } else 0f

        val glyphs = remember(
            text, fontSpec.resId, resolvedWeight, st.sizeSp, fixed.density, rimStrokePx, outStrokePx, layout
        ) {
            ClockGlyphMaskCache.getOrCreate(
                context = ctx,
                text = text,
                fontResId = fontSpec.resId,
                weightInt = resolvedWeight,
                isItalic = false,
                fontSizePx = with(fixed) { st.sizeSp.sp.toPx() },
                letterSpacingPx = 0f,
                rimWidthPx = rimStrokePx,
                outlineWidthPx = outStrokePx,
                baseW = layout.size.width.toFloat().coerceAtLeast(1f),
                baseH = layout.size.height.toFloat().coerceAtLeast(1f),
                baselinePx = layout.firstBaseline
            )
        }
        val canvasWPx = glyphs?.widthPx ?: layout.size.width.coerceAtLeast(1)
        val canvasHPx = glyphs?.heightPx ?: layout.size.height.coerceAtLeast(1)
        val wDp = with(fixed) { canvasWPx.toDp() }
        val hDp = with(fixed) { canvasHPx.toDp() }
        var selfBounds by remember { mutableStateOf(Rect.Zero) }

        Canvas(
            modifier
                .size(wDp, hDp)
                .onGloballyPositioned { selfBounds = it.boundsInRoot() }
                .subjectMask(
                    mask = effMask,
                    behindSubject = effBehind,
                    containerBoundsInRoot = effMaskBounds,
                    cropScale = clockMask?.cropScale ?: clockBackdrop?.cropScale ?: 1f,
                    cropOffsetX = clockMask?.cropOffsetX ?: clockBackdrop?.cropOffsetX ?: 0f,
                    cropOffsetY = clockMask?.cropOffsetY ?: clockBackdrop?.cropOffsetY ?: 0f,
                    cropOffsetProvider = clockMask?.cropOffsetProvider ?: clockBackdrop?.cropOffsetProvider
                )
        ) {
            val masks = glyphs ?: return@Canvas
            val alpha = st.opacity.coerceIn(0.15f, 1f)
            val dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
            val boundsRect = Rect(0f, 0f, size.width, size.height)

            when (st.fill) {
                ClockFill.Solid -> {
                    drawImage(
                        image = masks.fillMask,
                        dstSize = dstSize,
                        colorFilter = ColorFilter.tint(st.color.copy(alpha = st.color.alpha * alpha), BlendMode.SrcIn)
                    )
                }
                ClockFill.Gradient, ClockFill.WallpaperAdaptive -> {
                    val cols = if (st.colors.size >= 2) st.colors.map { it.copy(alpha = it.alpha * alpha) }
                    else listOf(st.color.copy(alpha = alpha), st.color.copy(alpha = 0.72f * alpha))
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(boundsRect, glyphLayerPaint)
                        drawRect(Brush.verticalGradient(cols))
                        drawImage(masks.fillMask, dstSize = dstSize, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                }
                ClockFill.Neon -> {
                    val c = st.color.copy(alpha = alpha)
                    val brush = Brush.linearGradient(listOf(Color(0xFF00E5FF).copy(alpha), c, Color(0xFFE879F9).copy(alpha)))
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(boundsRect, glyphLayerPaint)
                        drawRect(brush)
                        drawImage(masks.fillMask, dstSize = dstSize, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                }
                ClockFill.OutlineOnly -> {
                    masks.outlineMask?.let { om ->
                        drawImage(
                            image = om,
                            dstSize = dstSize,
                            colorFilter = ColorFilter.tint(st.outlineColor.copy(alpha = alpha), BlendMode.SrcIn)
                        )
                    }
                }
                ClockFill.FrostedGlass, ClockFill.LiquidGlass, ClockFill.Glass -> {
                    val dyn = clockBackdrop?.cropOffsetProvider?.invoke() ?: Offset.Zero
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(boundsRect, glyphLayerPaint)
                        drawBackdropSliceInsideClip(
                            blurredBitmap = activeBlur,
                            selfBoundsInRoot = selfBounds,
                            containerBoundsInRoot = containerBounds,
                            cropScale = clockBackdrop?.cropScale ?: 1f,
                            cropOffsetX = (clockBackdrop?.cropOffsetX ?: 0f) + dyn.x,
                            cropOffsetY = (clockBackdrop?.cropOffsetY ?: 0f) + dyn.y,
                            refractZoom = if (st.fill == ClockFill.LiquidGlass || st.fill == ClockFill.Glass) {
                                1.06f + (activeStudio.strengthDp / 220f).coerceIn(0f, 0.14f)
                            } else 1.03f,
                            backdropAlpha = (0.86f * activeStudio.brightness * alpha).coerceIn(0.2f, 1f),
                            veilBrush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = (0.38f * alpha).coerceIn(0.10f, 0.85f)),
                                    activeStudio.tint.copy(alpha = (activeStudio.tint.alpha * alpha + 0.16f).coerceIn(0.06f, 0.85f)),
                                    Color.White.copy(alpha = (0.26f * alpha).coerceIn(0.08f, 0.78f))
                                )
                            )
                        )
                        drawImage(masks.fillMask, dstSize = dstSize, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                    masks.rimMask?.let { rm ->
                        val rimA = (activeStudio.rimAlpha * 0.88f * alpha).coerceIn(0.18f, 0.96f)
                        val rimBrush = Brush.linearGradient(
                            0f to activeStudio.borderTint.copy(alpha = rimA),
                            0.5f to activeStudio.borderTint.copy(alpha = rimA * 0.28f),
                            1f to activeStudio.borderTint.copy(alpha = rimA * 0.72f)
                        )
                        drawIntoCanvas { canvas ->
                            canvas.saveLayer(boundsRect, glyphLayerPaint)
                            drawImage(rm, dstSize = dstSize)
                            drawRect(rimBrush, blendMode = BlendMode.SrcIn)
                            canvas.restore()
                        }
                    }
                }
            }
            if (st.outlineDp > 0f && st.fill != ClockFill.OutlineOnly) {
                masks.outlineMask?.let { om ->
                    drawImage(
                        image = om,
                        dstSize = dstSize,
                        colorFilter = ColorFilter.tint(st.outlineColor.copy(alpha = st.outlineColor.alpha * alpha), BlendMode.SrcIn)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawBackdropSliceInsideClip(
    blurredBitmap: ImageBitmap?,
    selfBoundsInRoot: Rect,
    containerBoundsInRoot: Rect,
    cropScale: Float,
    cropOffsetX: Float,
    cropOffsetY: Float,
    refractZoom: Float,
    backdropAlpha: Float,
    veilBrush: Brush
) {
    val cw = containerBoundsInRoot.width
    val ch = containerBoundsInRoot.height
    if (blurredBitmap != null && cw > 1f && ch > 1f && !selfBoundsInRoot.isEmpty) {
        val relL = selfBoundsInRoot.left - containerBoundsInRoot.left
        val relT = selfBoundsInRoot.top - containerBoundsInRoot.top
        val relR = selfBoundsInRoot.right - containerBoundsInRoot.left
        val relB = selfBoundsInRoot.bottom - containerBoundsInRoot.top

        val effCropScale = cropScale.coerceAtLeast(0.5f)
        val ux0 = (relL - cropOffsetX - cw * 0.5f) / effCropScale + cw * 0.5f
        val uy0 = (relT - cropOffsetY - ch * 0.5f) / effCropScale + ch * 0.5f
        val ux1 = (relR - cropOffsetX - cw * 0.5f) / effCropScale + cw * 0.5f
        val uy1 = (relB - cropOffsetY - ch * 0.5f) / effCropScale + ch * 0.5f

        val bw = blurredBitmap.width.toFloat().coerceAtLeast(1f)
        val bh = blurredBitmap.height.toFloat().coerceAtLeast(1f)
        val fillScale = maxOf(cw / bw, ch / bh).coerceAtLeast(0.001f)
        val drawLeft = (cw - bw * fillScale) * 0.5f
        val drawTop = (ch - bh * fillScale) * 0.5f

        val rawL = (ux0 - drawLeft) / fillScale
        val rawT = (uy0 - drawTop) / fillScale
        val rawR = (ux1 - drawLeft) / fillScale
        val rawB = (uy1 - drawTop) / fillScale
        val rCx = (rawL + rawR) * 0.5f
        val rCy = (rawT + rawB) * 0.5f
        val halfW = ((rawR - rawL) * 0.5f) / refractZoom
        val halfH = ((rawB - rawT) * 0.5f) / refractZoom

        val sx = (rCx - halfW).roundToInt().coerceIn(0, (blurredBitmap.width - 2).coerceAtLeast(0))
        val sy = (rCy - halfH).roundToInt().coerceIn(0, (blurredBitmap.height - 2).coerceAtLeast(0))
        val sw = ((halfW * 2f).roundToInt()).coerceIn(1, (blurredBitmap.width - sx).coerceAtLeast(1))
        val sh = ((halfH * 2f).roundToInt()).coerceIn(1, (blurredBitmap.height - sy).coerceAtLeast(1))

        drawImage(
            image = blurredBitmap,
            srcOffset = IntOffset(sx, sy),
            srcSize = IntSize(sw, sh),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
            alpha = backdropAlpha.coerceIn(0f, 1f)
        )
    }
    drawRect(brush = veilBrush)
}

data class ClockFontSpec(
    val id: Int,
    val name: String,
    val subtitle: String,
    val fontFamily: FontFamily,
    val resId: Int,
    val weight: FontWeight = FontWeight.Bold,
    val tallMultiplier: Float = 1f,
    val trackingDelta: Float = 0f
)

object XosClockFonts {
    val all: List<ClockFontSpec> = listOf(
        ClockFontSpec(
            id = 0,
            name = "XOS Tall Slab",
            subtitle = "Stacked Outline Display",
            fontFamily = FontFamily(Font(R.font.bebas_neue)),
            resId = R.font.bebas_neue,
            weight = FontWeight.Normal,
            tallMultiplier = 1.06f,
            trackingDelta = -1.5f
        ),
        ClockFontSpec(
            id = 1,
            name = "XOS Tall Stretch",
            subtitle = "Ultra-Condensed 08:39",
            fontFamily = FontFamily(Font(R.font.six_caps)),
            resId = R.font.six_caps,
            weight = FontWeight.Normal,
            tallMultiplier = 1.18f,
            trackingDelta = 1.0f
        ),
        ClockFontSpec(
            id = 2,
            name = "Ultra Impact",
            subtitle = "Bold Heavy Block",
            fontFamily = FontFamily(Font(R.font.anton)),
            resId = R.font.anton,
            weight = FontWeight.Normal,
            tallMultiplier = 0.96f,
            trackingDelta = -2.0f
        ),
        ClockFontSpec(
            id = 3,
            name = "XOS Condensed",
            subtitle = "Crisp Editorial Narrow",
            fontFamily = FontFamily(Font(R.font.oswald)),
            resId = R.font.oswald,
            weight = FontWeight.Bold,
            tallMultiplier = 1.02f,
            trackingDelta = -2.5f
        ),
        ClockFontSpec(
            id = 4,
            name = "Skyline Narrow",
            subtitle = "Tall Geometric",
            fontFamily = FontFamily(Font(R.font.antonio)),
            resId = R.font.antonio,
            weight = FontWeight.Bold,
            tallMultiplier = 1.06f,
            trackingDelta = -2.0f
        ),
        ClockFontSpec(
            id = 5,
            name = "Sport Chrono",
            subtitle = "Supercar Dash Squared",
            fontFamily = FontFamily(Font(R.font.teko)),
            resId = R.font.teko,
            weight = FontWeight.Bold,
            tallMultiplier = 1.12f,
            trackingDelta = -1.5f
        ),
        ClockFontSpec(
            id = 6,
            name = "Modern Round",
            subtitle = "XOS Smooth Geometric",
            fontFamily = FontFamily(Font(R.font.outfit)),
            resId = R.font.outfit,
            weight = FontWeight.ExtraBold,
            tallMultiplier = 0.94f,
            trackingDelta = -3.0f
        ),
        ClockFontSpec(
            id = 7,
            name = "Neo Grotesk",
            subtitle = "Precision Clean Sans",
            fontFamily = FontFamily(Font(R.font.space_grotesk)),
            resId = R.font.space_grotesk,
            weight = FontWeight.Bold,
            tallMultiplier = 0.92f,
            trackingDelta = -3.0f
        ),
        ClockFontSpec(
            id = 8,
            name = "Editorial Serif",
            subtitle = "Luxury Classic",
            fontFamily = FontFamily(Font(R.font.playfair_display)),
            resId = R.font.playfair_display,
            weight = FontWeight.Bold,
            tallMultiplier = 0.92f,
            trackingDelta = -1.5f
        ),
        ClockFontSpec(
            id = 9,
            name = "Cyber Mono",
            subtitle = "Terminal Precision",
            fontFamily = FontFamily(Font(R.font.jetbrains_mono)),
            resId = R.font.jetbrains_mono,
            weight = FontWeight.ExtraBold,
            tallMultiplier = 0.86f,
            trackingDelta = -2.0f
        ),
        ClockFontSpec(
            id = 10,
            name = "XArena HUD",
            subtitle = "Sci-Fi Performance",
            fontFamily = FontFamily(Font(R.font.orbitron)),
            resId = R.font.orbitron,
            weight = FontWeight.ExtraBold,
            tallMultiplier = 0.84f,
            trackingDelta = 0.5f
        ),
        ClockFontSpec(
            id = 11,
            name = "Avant-Garde",
            subtitle = "Wide Expressive Art",
            fontFamily = FontFamily(Font(R.font.syne)),
            resId = R.font.syne,
            weight = FontWeight.ExtraBold,
            tallMultiplier = 0.88f,
            trackingDelta = -2.5f
        ),
        ClockFontSpec(
            id = 12,
            name = "iOS SF Rounded",
            subtitle = "Apple Lock Classic Soft",
            fontFamily = FontFamily(Font(R.font.rubik)),
            resId = R.font.rubik,
            weight = FontWeight.SemiBold,
            tallMultiplier = 0.96f,
            trackingDelta = -2.4f
        ),
        ClockFontSpec(
            id = 13,
            name = "iOS SF Display",
            subtitle = "Exact iOS Lock Numerals",
            fontFamily = FontFamily(Font(R.font.inter)),
            resId = R.font.inter,
            weight = FontWeight.Bold,
            tallMultiplier = 0.96f,
            trackingDelta = -2.8f
        ),
        ClockFontSpec(
            id = 14,
            name = "iOS Tall Soft",
            subtitle = "Elongated Rounded Variable",
            fontFamily = FontFamily(Font(R.font.dosis)),
            resId = R.font.dosis,
            weight = FontWeight.Light,
            tallMultiplier = 1.08f,
            trackingDelta = -2.4f
        ),
        ClockFontSpec(
            id = 15,
            name = "Barlow Tall",
            subtitle = "iOS 26 Narrow Display",
            fontFamily = FontFamily(Font(R.font.barlow_condensed)),
            resId = R.font.barlow_condensed,
            weight = FontWeight.Medium,
            tallMultiplier = 1.12f,
            trackingDelta = -1.8f
        ),
        ClockFontSpec(
            id = 16,
            name = "Saira Tall",
            subtitle = "Sleek Condensed Precision",
            fontFamily = FontFamily(Font(R.font.saira_condensed)),
            resId = R.font.saira_condensed,
            weight = FontWeight.Medium,
            tallMultiplier = 1.12f,
            trackingDelta = -1.4f
        ),
        ClockFontSpec(
            id = 17,
            name = "Encode Condensed",
            subtitle = "Modern Editorial Tall",
            fontFamily = FontFamily(Font(R.font.encode_sans_condensed)),
            resId = R.font.encode_sans_condensed,
            weight = FontWeight.Medium,
            tallMultiplier = 1.08f,
            trackingDelta = -1.8f
        ),
        ClockFontSpec(
            id = 18,
            name = "Fredoka Round",
            subtitle = "Soft Pill Numerals",
            fontFamily = FontFamily(Font(R.font.fredoka)),
            resId = R.font.fredoka,
            weight = FontWeight.Medium,
            tallMultiplier = 0.98f,
            trackingDelta = -1.6f
        )
    )

    private val typefaceCache = ConcurrentHashMap<Int, Typeface>()
    @Volatile
    private var preloadedFlag = false

    fun get(index: Int): ClockFontSpec = all[index.coerceIn(0, all.lastIndex)]

    fun getCachedTypeface(context: Context, resId: Int): Typeface {
        typefaceCache[resId]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT
        typefaceCache[resId] = loaded
        return loaded
    }

    suspend fun preloadAll(context: Context) {
        if (preloadedFlag && typefaceCache.size >= all.size) return
        val appCtx = context.applicationContext ?: context
        withContext(Dispatchers.Default) {
            all.forEach { spec ->
                if (!typefaceCache.containsKey(spec.resId)) {
                    runCatching {
                        val tf = ResourcesCompat.getFont(appCtx, spec.resId) ?: Typeface.DEFAULT
                        typefaceCache[spec.resId] = tf
                    }
                }
            }
            preloadedFlag = true
        }
    }

    fun isPreloaded(): Boolean = preloadedFlag

    @OptIn(ExperimentalTextApi::class)
    fun familyWithWeight(resId: Int, weightValue: Int): FontFamily {
        val w = weightValue.coerceIn(100, 900)
        return FontFamily(
            Font(
                resId = resId,
                weight = FontWeight(w),
                variationSettings = FontVariation.Settings(FontVariation.weight(w))
            )
        )
    }
}

fun formatClockPreviewTime(nowMillis: Long, use24Hour: Boolean): String {
    val fmt = SimpleDateFormat(if (use24Hour) "HH:mm" else "h:mm", Locale.getDefault())
    return fmt.format(Date(nowMillis))
}

@Composable
fun XosLiveClockFontCard(
    spec: ClockFontSpec,
    selected: Boolean,
    formattedTime: String,
    accentColor: Color,
    isLightSurface: Boolean = false,
    italic: Boolean = false,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val liftScale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "font_card_lift_${spec.id}"
    )
    val cardShape = RoundedCornerShape(18.dp)
    val tileBg = when {
        selected && isLightSurface -> accentColor.copy(alpha = 0.16f)
        selected -> accentColor.copy(alpha = 0.22f)
        isLightSurface -> Color.White.copy(alpha = 0.84f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val tileBorderBrush = if (selected) {
        Brush.linearGradient(listOf(accentColor, Color(0xFFA855F7), accentColor))
    } else {
        Brush.linearGradient(
            listOf(
                if (isLightSurface) Color(0xFF94A3B8).copy(alpha = 0.34f) else Color.White.copy(alpha = 0.20f),
                if (isLightSurface) Color(0xFF94A3B8).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f)
            )
        )
    }
    val numeralColor = when {
        selected && !isLightSurface -> Color.White
        selected && isLightSurface -> accentColor
        isLightSurface -> Color(0xFF0F172A)
        else -> Color.White
    }
    val labelColor = when {
        selected -> accentColor
        isLightSurface -> Color(0xFF475569)
        else -> Color.White.copy(alpha = 0.78f)
    }

    Column(
        modifier = modifier
            .width(86.dp)
            .graphicsLayer {
                scaleX = liftScale
                scaleY = liftScale
            }
            .springPress(pressedScale = 0.94f)
            .clickable {
                MotionCatalog.performHaptic(view, HapticCue.Tick)
                onClick()
            }
            .let { if (testTag != null) it.testTag(testTag) else it },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .then(
                    if (selected) Modifier.shadow(10.dp, cardShape, spotColor = accentColor.copy(alpha = 0.45f))
                    else Modifier
                )
                .clip(cardShape)
                .background(tileBg)
                .border(
                    width = if (selected) 1.8.dp else 0.9.dp,
                    brush = tileBorderBrush,
                    shape = cardShape
                )
        ) {
            // Subtle glossy top highlight
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (isLightSurface) 0.42f else 0.16f), Color.Transparent)
                        )
                    )
            )
            Text(
                text = formattedTime,
                color = numeralColor,
                fontSize = 23.sp,
                fontFamily = spec.fontFamily,
                fontWeight = spec.weight,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                modifier = Modifier.align(Alignment.Center)
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected font",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        Text(
            text = spec.name,
            color = labelColor,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

object XosClockOptions {
    val layoutNames = listOf(
        "Tall Stack (08/39)",
        "Tall Inline (08:39)",
        "Slanted Motion",
        "iOS Classic",
        "Editorial Italic",
        "Split Pill Duo",
        "iOS 26 Oversized"
    )

    val appearanceNames = listOf(
        "Solid Crisp",
        "Frosted Glass",
        "Blur-Tinted",
        "Neon Gradient",
        "Outline Glass",
        "Dual-Tone Split",
        "Chrome Bevel",
        "Liquid Glass"
    )

    val datePositionNames = listOf("Above", "Below", "Inline Pill", "Hidden")
    val dateStyleNames = listOf("Wed Oct 8", "Wednesday, Oct 8", "8 Oct", "10/08")
    val alignmentNames = listOf("Left", "Center", "Right")

    const val COLOR_AUTO_BW = 0x00FFFFFFL

    val colorSwatches = listOf(
        COLOR_AUTO_BW, // Auto Black / White by BG
        0xFF0A0D14L,   // Crisp Pure Black
        0xFFFFFFFFL,   // Crisp Pure White
        0xFFD9381EL,   // Racing Crimson (Reference Left Phone 08:39)
        0xFF00E5FFL,   // XOS Cyan Glow
        0xFF1D4ED8L,   // Bugatti Racing Blue
        0xFF0F172AL,   // Obsidian Ink
        0xFF38BDF8L,   // Electric Sky
        0xFFA855F7L,   // Royal Violet
        0xFFF472B6L,   // Neon Flamingo
        0xFFFFD54FL,   // Championship Gold
        0xFF34D399L,   // Emerald Pulse
        0xFFFF7043L    // Sunset Blaze
    )

    fun colorSwatchLabel(hex: Long): String = when (hex) {
        COLOR_AUTO_BW -> "Auto (B/W)"
        0xFF0A0D14L -> "Black"
        0xFFFFFFFFL -> "White"
        0xFFD9381EL -> "Crimson"
        0xFF00E5FFL -> "Cyan"
        0xFF1D4ED8L -> "Bugatti"
        else -> "Custom"
    }
}

data class XosClockRenderParams(
    val style: Int = 6,
    val fontIndex: Int = 14,
    val appearance: Int = 7,
    val colorHex: Long = XosClockOptions.COLOR_AUTO_BW,
    val secondaryColorHex: Long = 0xFF00E5FFL,
    val scale: Float = 1.0f,
    val verticalStretch: Float = 1.0f,
    val opacity: Float = 0.92f,
    val weight: Int = 0, // 0 = use fontSpec default; 100..900 = explicit variable weight
    val alignment: Int = 1, // 0 = Left, 1 = Center, 2 = Right
    val dateStyle: Int = 0, // 0 = Wed Oct 8, 1 = Wednesday, Oct 8, 2 = 8 Oct, 3 = 10/08
    val use24Hour: Boolean = false,
    val showSeconds: Boolean = false,
    val datePosition: Int = 0,
    val letterSpacingDelta: Float = 0f,
    val outlineWidthDp: Float = 3.4f,
    val shadowIntensity: Float = 1.0f,
    val italicEnabled: Boolean = false,
    val showDayPill: Boolean = false,
    val lightWallpaper: Boolean = false,
    val textColorMode: Int = 0 // 0 = Auto (B/W by BG), 1 = Black, 2 = White
)

@Composable
fun XosUnifiedDigitalClock(
    params: XosClockRenderParams,
    modifier: Modifier = Modifier,
    timeMillis: Long = System.currentTimeMillis(),
    onClick: (() -> Unit)? = null
) {
    val cal = remember(timeMillis) { Calendar.getInstance().apply { timeInMillis = timeMillis } }
    val rawHour = if (params.use24Hour) {
        cal.get(Calendar.HOUR_OF_DAY)
    } else {
        val h = cal.get(Calendar.HOUR)
        if (h == 0) 12 else h
    }
    val hh = "%02d".format(rawHour)
    val iosHour = if (params.use24Hour) hh else rawHour.toString()
    val mm = "%02d".format(cal.get(Calendar.MINUTE))
    val ss = "%02d".format(cal.get(Calendar.SECOND))

    val dateStr = remember(timeMillis / 60000L, params.style, params.dateStyle) {
        val pattern = when (params.dateStyle.coerceIn(0, 3)) {
            1 -> "EEEE, MMM d"
            2 -> "d MMM"
            3 -> "MM/dd"
            else -> if (params.style == 3) "EEEE, MMMM d" else "EEE MMM d"
        }
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timeMillis))
    }
    val dayShort = remember(timeMillis / 60000L) {
        SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timeMillis)).uppercase(Locale.getDefault())
    }

    val fontSpec = remember(params.fontIndex) { XosClockFonts.get(params.fontIndex) }
    val effectiveResId = when {
        params.style == 4 && params.fontIndex == 0 -> XosClockFonts.get(8).resId
        else -> fontSpec.resId
    }
    val resolvedWeightInt = if (params.weight in 100..900) params.weight else fontSpec.weight.weight
    val fontFamily = remember(effectiveResId, resolvedWeightInt) {
        XosClockFonts.familyWithWeight(effectiveResId, resolvedWeightInt)
    }
    val baseWeight = FontWeight(resolvedWeightInt.coerceIn(100, 900))
    val fontStyle = if (params.italicEnabled || params.style == 4) FontStyle.Italic else FontStyle.Normal

    val autoInk = resolveAutoBlackWhiteInk(params.lightWallpaper, params.textColorMode)
    val isAutoPrimary = params.colorHex == XosClockOptions.COLOR_AUTO_BW
    val isAutoSecondary = params.secondaryColorHex == XosClockOptions.COLOR_AUTO_BW
    val baseColor = if (isAutoPrimary) autoInk else Color(params.colorHex)
    val secondaryColor = if (isAutoSecondary) {
        if (autoInk == Color.White) Color(0xFF00E5FF) else Color(0xFF1D4ED8)
    } else if (params.secondaryColorHex == 0xFFFFFFFFL && params.lightWallpaper && params.textColorMode == 0) {
        Color(0xFF1D4ED8)
    } else {
        Color(params.secondaryColorHex)
    }
    val usesDarkTextTheme = (isAutoPrimary && autoInk != Color.White) ||
        (isAutoPrimary && params.textColorMode == 1)

    val s = params.scale.coerceIn(0.42f, 1.75f)
    val vStretch = params.verticalStretch.coerceIn(0.85f, 2.25f)
    val clockAlpha = params.opacity.coerceIn(0.25f, 1.0f)
    val fMul = fontSpec.tallMultiplier
    val density = LocalDensity.current.density
    val outlineStroke = remember(s, density, params.outlineWidthDp) {
        Stroke(
            width = (params.outlineWidthDp.coerceIn(1.2f, 7.0f) * s * density).coerceIn(2f, 16f),
            join = StrokeJoin.Round
        )
    }
    val glassBevelStroke = remember(s, density) {
        Stroke(
            width = (1.15f * s * density).coerceIn(1.5f, 3.6f),
            join = StrokeJoin.Round
        )
    }

    val shadowMul = params.shadowIntensity.coerceIn(0f, 1.6f)
    val shadow = if (shadowMul <= 0.02f) {
        null
    } else {
        when {
            params.appearance == 2 -> Shadow(baseColor.copy(alpha = 0.65f * clockAlpha), Offset(0f, 0f), 22f * shadowMul)
            params.appearance == 3 -> Shadow(Color(0xFF00E5FF).copy(alpha = 0.6f * clockAlpha), Offset(0f, 4f), 16f * shadowMul)
            usesDarkTextTheme -> Shadow(Color.Black.copy(alpha = 0.16f * clockAlpha), Offset(0f, 2f), 6f * shadowMul)
            else -> Shadow(Color.Black.copy(alpha = 0.50f * clockAlpha), Offset(0f, 4f), 14f * shadowMul)
        }
    }

    val horizAlign = when (params.alignment.coerceIn(0, 2)) {
        0 -> Alignment.Start
        2 -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val textAlign = when (params.alignment.coerceIn(0, 2)) {
        0 -> TextAlign.Start
        2 -> TextAlign.End
        else -> TextAlign.Center
    }

    fun applyAppearance(style: TextStyle, overrideColor: Color = baseColor): TextStyle {
        val noPadPlatform = PlatformTextStyle(includeFontPadding = false)
        val tnumStyle = style.copy(fontFeatureSettings = "tnum", platformStyle = noPadPlatform)
        val c = overrideColor.copy(alpha = overrideColor.alpha * clockAlpha)
        return when (params.appearance) {
            1 -> tnumStyle.copy(
                brush = Brush.verticalGradient(
                    if (usesDarkTextTheme && isAutoPrimary) {
                        listOf(
                            Color(0xFF0A0D14).copy(alpha = 0.72f * clockAlpha),
                            Color(0xFF1E293B).copy(alpha = 0.50f * clockAlpha),
                            Color(0xFF0F172A).copy(alpha = 0.64f * clockAlpha)
                        )
                    } else {
                        listOf(
                            overrideColor.copy(alpha = 0.78f * clockAlpha),
                            overrideColor.copy(alpha = 0.42f * clockAlpha),
                            overrideColor.copy(alpha = 0.62f * clockAlpha)
                        )
                    }
                ),
                shadow = Shadow(
                    color = Color.Black.copy(alpha = (if (usesDarkTextTheme) 0.10f else 0.28f) * clockAlpha),
                    offset = Offset(0f, 3f),
                    blurRadius = (10f * shadowMul).coerceAtLeast(1f)
                )
            )
            2 -> tnumStyle.copy(
                brush = Brush.verticalGradient(
                    listOf(
                        (if (usesDarkTextTheme && isAutoPrimary) Color(0xFF0A0D14) else Color.White).copy(alpha = 0.92f * clockAlpha),
                        overrideColor.copy(alpha = 0.78f * clockAlpha)
                    )
                ),
                shadow = shadow
            )
            3 -> tnumStyle.copy(
                brush = Brush.linearGradient(
                    listOf(
                        Color(0xFF00E5FF).copy(alpha = clockAlpha),
                        c,
                        Color(0xFFE879F9).copy(alpha = clockAlpha)
                    )
                ),
                shadow = shadow
            )
            4 -> tnumStyle.copy(
                color = overrideColor.copy(alpha = 0.96f * clockAlpha),
                drawStyle = outlineStroke
            )
            5 -> tnumStyle.copy(color = overrideColor.copy(alpha = 0.98f * clockAlpha), shadow = shadow)
            6 -> tnumStyle.copy(
                brush = Brush.verticalGradient(
                    if (!isAutoPrimary) {
                        listOf(
                            Color.White.copy(alpha = 0.92f * clockAlpha),
                            overrideColor.copy(alpha = 0.95f * clockAlpha),
                            overrideColor.copy(alpha = 0.72f * clockAlpha)
                        )
                    } else if (usesDarkTextTheme) {
                        listOf(
                            Color(0xFF0A0D14).copy(alpha = clockAlpha),
                            Color(0xFF475569).copy(alpha = clockAlpha),
                            Color(0xFF1E293B).copy(alpha = clockAlpha)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = clockAlpha),
                            Color(0xFFCBD5E1).copy(alpha = clockAlpha),
                            Color(0xFF94A3B8).copy(alpha = clockAlpha)
                        )
                    }
                ),
                shadow = shadow
            )
            7 -> tnumStyle.copy(
                brush = Brush.verticalGradient(
                    if (usesDarkTextTheme && isAutoPrimary) {
                        listOf(
                            Color(0xFF0F172A).copy(alpha = 0.42f * clockAlpha),
                            Color(0xFF334155).copy(alpha = 0.24f * clockAlpha),
                            Color(0xFF0F172A).copy(alpha = 0.36f * clockAlpha)
                        )
                    } else {
                        listOf(
                            overrideColor.copy(alpha = 0.56f * clockAlpha),
                            overrideColor.copy(alpha = 0.22f * clockAlpha),
                            overrideColor.copy(alpha = 0.42f * clockAlpha)
                        )
                    }
                ),
                shadow = Shadow(
                    color = Color.Black.copy(alpha = (if (usesDarkTextTheme) 0.14f else 0.34f) * clockAlpha),
                    offset = Offset(0f, 4f),
                    blurRadius = (14f * shadowMul).coerceAtLeast(1f)
                )
            )
            else -> tnumStyle.copy(color = overrideColor.copy(alpha = 0.98f * clockAlpha), shadow = shadow)
        }
    }

    val clockBackdrop = LocalClockBackdrop.current
    val glassEnv = LocalGlassEnv.current
    val activeBlurBitmap = clockBackdrop?.blurredBitmap ?: glassEnv?.blurred
    val activeContainerBounds = when {
        clockBackdrop != null && !clockBackdrop.containerBoundsInRoot.isEmpty -> clockBackdrop.containerBoundsInRoot
        glassEnv != null && glassEnv.rootSize.value.width > 0 && glassEnv.rootSize.value.height > 0 -> Rect(
            glassEnv.origin.value.x,
            glassEnv.origin.value.y,
            glassEnv.origin.value.x + glassEnv.rootSize.value.width,
            glassEnv.origin.value.y + glassEnv.rootSize.value.height
        )
        else -> Rect.Zero
    }
    val activeCropScale = clockBackdrop?.cropScale ?: 1f
    val activeCropOx = clockBackdrop?.cropOffsetX ?: 0f
    val activeCropOy = clockBackdrop?.cropOffsetY ?: 0f

    val clockMask = LocalClockMask.current
    val activeStudioConfig = LiquidGlassManager.activeConfig
    val appCtx = LocalContext.current
    LaunchedEffect(fontSpec.id, resolvedWeightInt) {
        XosRuntimeMetrics.recordClockFont(appCtx, fontSpec, resolvedWeightInt)
    }

    @Composable
    fun ClockDigits(
        text: String,
        style: TextStyle,
        overrideColor: Color = baseColor,
        digitModifier: Modifier = Modifier
    ) {
        val baseDensity = LocalDensity.current
        val fixedDensity = remember(baseDensity.density) { Density(baseDensity.density, 1f) }
        val isGlassBackdropMode = params.appearance in listOf(1, 2, 4, 7)

        CompositionLocalProvider(LocalDensity provides fixedDensity) {
            val tm = rememberTextMeasurer()
            val explicitLetterSpacing = if (style.letterSpacing.isSp) style.letterSpacing else 0.sp
            val noPadStyle = remember(style, explicitLetterSpacing) {
                style.copy(
                    letterSpacing = explicitLetterSpacing,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            }
            val layout = remember(text, noPadStyle) {
                tm.measure(text = text, style = noPadStyle, maxLines = 1, softWrap = false)
            }
        val outlineStrokeW = remember(s, density, params.outlineWidthDp) {
            (params.outlineWidthDp.coerceIn(1.2f, 7.0f) * s * density).coerceIn(2f, 16f)
        }
        val rimStrokeW = remember(params.appearance, s, density, activeStudioConfig.rimDp) {
            when (params.appearance) {
                4 -> 0f
                7 -> (1.45f * s * density * activeStudioConfig.rimDp.coerceIn(0.8f, 1.8f)).coerceIn(1.8f, 4.8f)
                else -> (1.15f * s * density).coerceIn(1.5f, 3.6f)
            }
        }

        val isItalicGlyph = fontStyle == FontStyle.Italic
        val clockGlyphs = remember(
            text, effectiveResId, resolvedWeightInt, isItalicGlyph,
            noPadStyle.fontSize, explicitLetterSpacing, fixedDensity.density,
            params.appearance, outlineStrokeW, rimStrokeW, layout
        ) {
            val fsPx = with(fixedDensity) { noPadStyle.fontSize.toPx() }
            val lsPx = with(fixedDensity) { explicitLetterSpacing.toPx() }
            val outW = if (params.appearance == 4) outlineStrokeW else 0f
            ClockGlyphMaskCache.getOrCreate(
                context = appCtx,
                text = text,
                fontResId = effectiveResId,
                weightInt = resolvedWeightInt,
                isItalic = isItalicGlyph,
                fontSizePx = fsPx,
                letterSpacingPx = lsPx,
                rimWidthPx = rimStrokeW,
                outlineWidthPx = outW,
                baseW = layout.size.width.toFloat().coerceAtLeast(1f),
                baseH = layout.size.height.toFloat().coerceAtLeast(1f),
                baselinePx = layout.firstBaseline
            )
        }
        val canvasWPx = clockGlyphs?.widthPx ?: layout.size.width.coerceAtLeast(1)
        val canvasHPx = clockGlyphs?.heightPx ?: layout.size.height.coerceAtLeast(1)
        val wDp = with(fixedDensity) { canvasWPx.toDp() }
        val hDp = with(fixedDensity) { canvasHPx.toDp() }
        var digitBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

        val maskedDigitMod = digitModifier
            .size(wDp, hDp)
            .onGloballyPositioned { digitBoundsInRoot = it.boundsInRoot() }
            .subjectMask(
                mask = clockMask?.maskBitmap,
                behindSubject = clockMask?.behindSubject == true,
                containerBoundsInRoot = clockMask?.containerBoundsInRoot ?: Rect.Zero,
                cropScale = clockMask?.cropScale ?: 1f,
                cropOffsetX = clockMask?.cropOffsetX ?: 0f,
                cropOffsetY = clockMask?.cropOffsetY ?: 0f,
                cropOffsetProvider = clockMask?.cropOffsetProvider
            )

        if (isGlassBackdropMode) {
            val isLiquidCrystal = params.appearance == 7
            val isFrosted = params.appearance == 1
            val isBlurTinted = params.appearance == 2
            val isOutline = params.appearance == 4

            val studioTintStrength = (activeStudioConfig.opacity * activeStudioConfig.intensity).coerceIn(0.45f, 1.45f)
            val studioBright = activeStudioConfig.brightness.coerceIn(0.70f, 1.35f)
            val studioRimScale = (activeStudioConfig.rimAlpha * activeStudioConfig.borderBrightness).coerceIn(0.35f, 1.45f)

            val glassVeilBrush = remember(
                params.appearance, overrideColor, usesDarkTextTheme, isAutoPrimary, clockAlpha,
                activeStudioConfig.tint, studioTintStrength, studioBright
            ) {
                when {
                    isLiquidCrystal -> {
                        val tintOverlay = activeStudioConfig.tint
                        if (isAutoPrimary) {
                            if (usesDarkTextTheme) {
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF0F172A).copy(alpha = 0.28f * clockAlpha),
                                        Color(0xFF1E293B).copy(alpha = 0.14f * clockAlpha),
                                        Color(0xFF0F172A).copy(alpha = 0.24f * clockAlpha)
                                    )
                                )
                            } else {
                                Brush.linearGradient(
                                    0.0f to Color.White.copy(alpha = (0.44f * clockAlpha * studioBright).coerceIn(0.18f, 0.78f)),
                                    0.35f to Color.White.copy(alpha = (0.22f * clockAlpha * studioBright).coerceIn(0.10f, 0.56f))
                                        .let { base -> if (tintOverlay == Color.White) base else tintOverlay.copy(alpha = (0.22f * clockAlpha * studioTintStrength).coerceIn(0.08f, 0.58f)) },
                                    0.68f to Color.White.copy(alpha = (0.18f * clockAlpha * studioBright).coerceIn(0.08f, 0.45f)),
                                    1.0f to Color.White.copy(alpha = (0.36f * clockAlpha * studioBright).coerceIn(0.14f, 0.70f))
                                )
                            }
                        } else {
                            Brush.linearGradient(
                                0.0f to overrideColor.copy(alpha = 0.76f * clockAlpha),
                                0.28f to overrideColor.copy(alpha = 0.56f * clockAlpha),
                                0.62f to overrideColor.copy(alpha = 0.44f * clockAlpha),
                                1.0f to overrideColor.copy(alpha = 0.72f * clockAlpha)
                            )
                        }
                    }
                    isFrosted -> {
                        if (isAutoPrimary && usesDarkTextTheme) {
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF0F172A).copy(alpha = 0.48f * clockAlpha),
                                    Color(0xFF334155).copy(alpha = 0.30f * clockAlpha),
                                    Color(0xFF0F172A).copy(alpha = 0.42f * clockAlpha)
                                )
                            )
                        } else if (isAutoPrimary) {
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = (0.48f * clockAlpha * studioBright).coerceIn(0.18f, 0.85f)),
                                    Color.White.copy(alpha = 0.28f * clockAlpha),
                                    Color.White.copy(alpha = 0.38f * clockAlpha)
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(
                                    overrideColor.copy(alpha = 0.80f * clockAlpha),
                                    overrideColor.copy(alpha = 0.62f * clockAlpha),
                                    overrideColor.copy(alpha = 0.74f * clockAlpha)
                                )
                            )
                        }
                    }
                    isBlurTinted -> {
                        if (isAutoPrimary) {
                            val topTint = (if (usesDarkTextTheme) Color(0xFF0F172A) else Color.White).copy(alpha = 0.34f * clockAlpha)
                            val botTint = overrideColor.copy(alpha = 0.56f * clockAlpha)
                            Brush.verticalGradient(listOf(topTint, botTint))
                        } else {
                            Brush.verticalGradient(
                                listOf(
                                    overrideColor.copy(alpha = 0.58f * clockAlpha),
                                    overrideColor.copy(alpha = 0.86f * clockAlpha)
                                )
                            )
                        }
                    }
                    else -> {
                        val tint = if (isAutoPrimary) {
                            if (usesDarkTextTheme) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f)
                        } else {
                            overrideColor.copy(alpha = 0.28f)
                        }
                        Brush.verticalGradient(listOf(tint.copy(alpha = tint.alpha * clockAlpha), tint.copy(alpha = tint.alpha * 0.5f * clockAlpha)))
                    }
                }
            }

            val fallbackFillBrush = remember(params.appearance, overrideColor, usesDarkTextTheme, isAutoPrimary, clockAlpha) {
                Brush.verticalGradient(
                    if (usesDarkTextTheme && isAutoPrimary) {
                        listOf(
                            Color(0xFF0F172A).copy(alpha = (if (isLiquidCrystal) 0.45f else 0.68f) * clockAlpha),
                            Color(0xFF334155).copy(alpha = (if (isLiquidCrystal) 0.26f else 0.46f) * clockAlpha)
                        )
                    } else {
                        listOf(
                            overrideColor.copy(alpha = (if (!isAutoPrimary) 0.84f else if (isLiquidCrystal) 0.52f else 0.72f) * clockAlpha),
                            overrideColor.copy(alpha = (if (!isAutoPrimary) 0.56f else if (isLiquidCrystal) 0.24f else 0.44f) * clockAlpha)
                        )
                    }
                )
            }

            val borderCol = activeStudioConfig.borderTint
            val rimBrush = when {
                isOutline -> Brush.verticalGradient(listOf(overrideColor.copy(alpha = 0.96f * clockAlpha), overrideColor.copy(alpha = 0.88f * clockAlpha)))
                isLiquidCrystal -> if (!isAutoPrimary) {
                    Brush.linearGradient(
                        0.0f to borderCol.copy(alpha = (0.88f * clockAlpha * studioRimScale).coerceIn(0.25f, 1f)),
                        0.32f to overrideColor.copy(alpha = 0.82f * clockAlpha),
                        0.68f to overrideColor.copy(alpha = 0.58f * clockAlpha),
                        1.0f to borderCol.copy(alpha = (0.74f * clockAlpha * studioRimScale).coerceIn(0.2f, 1f))
                    )
                } else {
                    Brush.linearGradient(
                        0.0f to borderCol.copy(alpha = ((if (usesDarkTextTheme) 0.86f else 0.92f) * clockAlpha * studioRimScale).coerceIn(0.25f, 1f)),
                        0.35f to borderCol.copy(alpha = 0.22f * clockAlpha),
                        0.68f to (if (usesDarkTextTheme) Color(0xFF0F172A) else borderCol).copy(alpha = 0.34f * clockAlpha),
                        1.0f to (if (usesDarkTextTheme) Color(0xFF0F172A).copy(alpha = 0.62f * clockAlpha) else borderCol.copy(alpha = 0.72f * clockAlpha))
                    )
                }
                else -> if (!isAutoPrimary) {
                    Brush.verticalGradient(
                        listOf(
                            borderCol.copy(alpha = 0.72f * clockAlpha),
                            overrideColor.copy(alpha = 0.76f * clockAlpha),
                            overrideColor.copy(alpha = 0.92f * clockAlpha)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            (if (usesDarkTextTheme) Color(0xFF0F172A) else borderCol).copy(alpha = 0.72f * clockAlpha),
                            (if (usesDarkTextTheme) Color(0xFF334155) else borderCol).copy(alpha = 0.28f * clockAlpha),
                            (if (usesDarkTextTheme) Color(0xFF0F172A) else borderCol).copy(alpha = 0.56f * clockAlpha)
                        )
                    )
                }
            }

            val refractZoom = if (isLiquidCrystal) (1.07f + (activeStudioConfig.strengthDp / 240f).coerceIn(0f, 0.14f)) else 1.04f
            val backdropAlpha = when {
                isOutline -> 0.40f * clockAlpha
                !isAutoPrimary && isLiquidCrystal -> 0.62f * clockAlpha
                !isAutoPrimary -> 0.54f * clockAlpha
                isLiquidCrystal -> (0.94f * clockAlpha * studioBright).coerceIn(0.35f, 1f)
                else -> (0.88f * clockAlpha * studioBright).coerceIn(0.35f, 1f)
            }

            Canvas(modifier = maskedDigitMod) {
                val masks = clockGlyphs ?: return@Canvas
                val dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
                val boundsRect = Rect(0f, 0f, size.width, size.height)

                // Pass 1: Soft ambient drop shadow behind the glass numerals
                if (shadowMul > 0.02f && !isOutline) {
                    val shA = ((if (usesDarkTextTheme) 0.10f else 0.24f) * clockAlpha * (shadowMul / 1.6f).coerceIn(0.25f, 1f))
                    val shDy = (3f * s * fixedDensity.density).roundToInt().coerceIn(1, 10)
                    drawImage(
                        image = masks.fillMask,
                        dstOffset = IntOffset(0, shDy),
                        dstSize = dstSize,
                        colorFilter = ColorFilter.tint(Color.Black.copy(alpha = shA), BlendMode.SrcIn)
                    )
                }

                // Pass 2: True glyph-masked refracted backdrop + Studio glass veil (saveLayer isolates DstIn)
                val dyn = clockBackdrop?.cropOffsetProvider?.invoke() ?: Offset.Zero
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(boundsRect, glyphLayerPaint)
                    if (activeBlurBitmap != null) {
                        drawBackdropSliceInsideClip(
                            blurredBitmap = activeBlurBitmap,
                            selfBoundsInRoot = digitBoundsInRoot,
                            containerBoundsInRoot = activeContainerBounds,
                            cropScale = activeCropScale,
                            cropOffsetX = activeCropOx + dyn.x,
                            cropOffsetY = activeCropOy + dyn.y,
                            refractZoom = refractZoom,
                            backdropAlpha = backdropAlpha,
                            veilBrush = glassVeilBrush
                        )
                    } else {
                        drawRect(brush = fallbackFillBrush)
                        drawRect(brush = glassVeilBrush)
                    }
                    drawImage(
                        image = masks.fillMask,
                        dstSize = dstSize,
                        blendMode = BlendMode.DstIn
                    )
                    canvas.restore()
                }

                // Pass 3: Directional inner Liquid-Glass Bevel / Outline Stroke
                val edgeMask = if (isOutline) masks.outlineMask else masks.rimMask
                if (edgeMask != null) {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(boundsRect, glyphLayerPaint)
                        drawImage(image = edgeMask, dstSize = dstSize)
                        drawRect(brush = rimBrush, blendMode = BlendMode.SrcIn)
                        canvas.restore()
                    }
                }
            }
        } else {
            val styled = applyAppearance(noPadStyle, overrideColor)
            Canvas(modifier = maskedDigitMod) {
                val masks = clockGlyphs ?: return@Canvas
                val dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
                val boundsRect = Rect(0f, 0f, size.width, size.height)
                if (shadowMul > 0.02f && params.appearance != 4) {
                    val shA = (if (usesDarkTextTheme) 0.12f else 0.28f) * clockAlpha
                    val shDy = (3f * s * fixedDensity.density).roundToInt().coerceIn(1, 10)
                    drawImage(
                        image = masks.fillMask,
                        dstOffset = IntOffset(0, shDy),
                        dstSize = dstSize,
                        colorFilter = ColorFilter.tint(Color.Black.copy(alpha = shA), BlendMode.SrcIn)
                    )
                }
                val b = styled.brush
                if (b != null) {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(boundsRect, glyphLayerPaint)
                        drawRect(brush = b)
                        drawImage(image = masks.fillMask, dstSize = dstSize, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                } else {
                    drawImage(
                        image = masks.fillMask,
                        dstSize = dstSize,
                        colorFilter = ColorFilter.tint(styled.color, BlendMode.SrcIn)
                    )
                }
            }
        }
        }
    }

    @Composable
    fun IosAlignedTimeRow(
        hourText: String,
        minuteText: String,
        secSuffix: String,
        style: TextStyle,
        hourColor: Color = baseColor,
        minColor: Color = if (params.appearance == 5) secondaryColor else baseColor,
        colonOffsetDp: Dp = (-5.5f * s).dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            ClockDigits(hourText, style, hourColor)
            ClockDigits(
                text = ":",
                style = style.copy(letterSpacing = (-1f * s).sp),
                overrideColor = hourColor.copy(alpha = 0.90f),
                digitModifier = Modifier.offset(y = colonOffsetDp)
            )
            ClockDigits(minuteText, style, minColor)
            if (secSuffix.isNotEmpty()) {
                ClockDigits(
                    text = secSuffix,
                    style = style.copy(fontSize = (style.fontSize.value * 0.42f).sp),
                    overrideColor = minColor.copy(alpha = 0.82f),
                    digitModifier = Modifier.padding(start = 3.dp)
                )
            }
        }
    }

    val verticalStretchMod = Modifier
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val stretchedH = (placeable.height * vStretch).roundToInt().coerceAtLeast(1)
            layout(placeable.width, stretchedH) {
                placeable.placeRelative(0, 0)
            }
        }
        .graphicsLayer {
            scaleY = vStretch
            transformOrigin = TransformOrigin(0.5f, 0f)
        }

    val clickMod = if (onClick != null) {
        modifier.springPress().clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onClick
        )
    } else {
        modifier
    }

    val dateTextColor = when {
        !isAutoPrimary -> baseColor.copy(alpha = (0.94f * clockAlpha).coerceIn(0.45f, 1f))
        params.textColorMode == 1 -> Color(0xFF0A0D14).copy(alpha = (0.94f * clockAlpha).coerceIn(0.45f, 1f))
        params.textColorMode == 2 -> Color.White.copy(alpha = (0.96f * clockAlpha).coerceIn(0.45f, 1f))
        params.lightWallpaper -> Color(0xFF1E293B).copy(alpha = (0.94f * clockAlpha).coerceIn(0.45f, 1f))
        else -> autoInk.copy(alpha = (0.94f * clockAlpha).coerceIn(0.45f, 1f))
    }

    val dateFontFamily = if (params.style == 3 || params.style == 6) XosClockFonts.get(13).fontFamily else FontFamily.SansSerif
    val dateBadge: @Composable () -> Unit = {
        Text(
            text = dateStr,
            color = dateTextColor,
            fontSize = (if (params.style == 3 || params.style == 6) 17.5f * s else 15.5f * s).sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = dateFontFamily,
            letterSpacing = (if (params.style == 3 || params.style == 6) -0.25f else 0f).sp,
            textAlign = textAlign,
            style = TextStyle(
                shadow = if (usesDarkTextTheme) {
                    Shadow(Color.Black.copy(0.08f), Offset(0f, 1f), 3f)
                } else {
                    Shadow(Color.Black.copy(0.45f), Offset(0f, 2f), 8f)
                }
            )
        )
    }

    val effectiveTracking = params.letterSpacingDelta * s

    Column(
        modifier = clickMod,
        horizontalAlignment = horizAlign,
        verticalArrangement = Arrangement.spacedBy(if (params.style == 3 || params.style == 6) 2.dp else 4.dp)
    ) {
        val showDayPillOnClock = params.showDayPill && params.datePosition != 3 && (params.style == 0 || params.style == 1)
        if (params.datePosition == 0 && (!showDayPillOnClock || params.style == 1)) {
            dateBadge()
        }

        val timeSuffix = if (params.showSeconds) ":$ss" else ""

        Box(modifier = verticalStretchMod, contentAlignment = Alignment.Center) {
            when (params.style) {
                0 -> {
                    // Tall Stack (08 / 39) + optional vertical rotated MON pill badge
                    val tall = TextStyle(
                        fontSize = (126f * s * fMul).sp,
                        fontWeight = baseWeight,
                        fontFamily = fontFamily,
                        fontStyle = fontStyle,
                        letterSpacing = effectiveTracking.sp,
                        lineHeight = (104f * s).sp,
                        textAlign = textAlign
                    )
                    val mmColor = if (params.appearance == 5) secondaryColor else baseColor
                    Box(contentAlignment = Alignment.TopCenter) {
                        Column(
                            horizontalAlignment = horizAlign,
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            ClockDigits(hh, tall, baseColor)
                            ClockDigits(mm, tall, mmColor)
                        }
                        if (params.showDayPill && params.datePosition != 3) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (24f * s).dp, y = (16f * s).dp)
                                    .clip(CircleShape)
                                    .background(if (usesDarkTextTheme) Color(0xFF111827) else Color.White.copy(alpha = 0.90f))
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayShort,
                                    color = if (usesDarkTextTheme) Color.White else Color(0xFF0F172A),
                                    fontSize = (10f * s).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.rotate(-90f)
                                )
                            }
                        }
                    }
                    if (params.showSeconds) {
                        Text(
                            text = "$ss SEC",
                            color = baseColor.copy(alpha = 0.82f * clockAlpha),
                            fontSize = (12f * s).sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
                1 -> {
                    // Tall Inline (08:39)
                    val inlineStyle = TextStyle(
                        fontSize = (132f * s * fMul).sp,
                        fontWeight = baseWeight,
                        fontFamily = fontFamily,
                        fontStyle = fontStyle,
                        letterSpacing = (effectiveTracking + 1f * s).sp,
                        lineHeight = (122f * s).sp,
                        textAlign = textAlign
                    )
                    if (params.appearance == 5) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ClockDigits("$hh:", inlineStyle, baseColor)
                            ClockDigits("$mm$timeSuffix", inlineStyle, secondaryColor)
                        }
                    } else {
                        ClockDigits("$hh:$mm$timeSuffix", inlineStyle, baseColor)
                    }
                }
                2 -> {
                    // Slanted Motion
                    val slantStyle = TextStyle(
                        fontSize = (86f * s * fMul.coerceAtMost(1.06f)).sp,
                        fontWeight = baseWeight,
                        fontFamily = fontFamily,
                        fontStyle = fontStyle,
                        letterSpacing = effectiveTracking.sp
                    )
                    Row(
                        modifier = Modifier.graphicsLayer { rotationZ = -2.5f },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (params.appearance == 5) {
                            ClockDigits("$hh:", slantStyle, baseColor)
                            ClockDigits("$mm$timeSuffix", slantStyle, secondaryColor)
                        } else {
                            ClockDigits("$hh:$mm$timeSuffix", slantStyle, baseColor)
                        }
                    }
                }
                3 -> {
                    // iOS Classic Lock Display
                    val iosStyle = TextStyle(
                        fontSize = (94f * s * fMul.coerceAtMost(1.04f)).sp,
                        fontWeight = baseWeight,
                        fontFamily = fontFamily,
                        fontStyle = fontStyle,
                        letterSpacing = (effectiveTracking - 0.6f * s).sp,
                        lineHeight = (92f * s).sp
                    )
                    IosAlignedTimeRow(
                        hourText = iosHour,
                        minuteText = mm,
                        secSuffix = if (params.showSeconds) ":$ss" else "",
                        style = iosStyle
                    )
                }
                4 -> {
                    // Editorial Italic Display
                    val edStyle = TextStyle(
                        fontSize = (92f * s).sp,
                        fontWeight = baseWeight,
                        fontFamily = fontFamily,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = ((1f + params.letterSpacingDelta) * s).sp
                    )
                    ClockDigits("$hh:$mm$timeSuffix", edStyle, baseColor)
                }
                6 -> {
                    // iOS 26 Oversized Tall Display (11:44 / 13:00 / 3:59 reference geometry)
                    val charCount = iosHour.length + 1 + mm.length + (if (params.showSeconds) 3 else 0)
                    val sizeScaleForWidth = when {
                        charCount >= 7 -> 0.78f
                        charCount == 5 -> 0.94f
                        else -> 1.04f
                    }
                    val oversizedSp = (122f * s * fMul.coerceIn(0.92f, 1.18f) * sizeScaleForWidth).coerceIn(36f, 220f)
                    val oversizedStyle = TextStyle(
                        fontSize = oversizedSp.sp,
                        fontWeight = baseWeight,
                        fontFamily = fontFamily,
                        fontStyle = fontStyle,
                        letterSpacing = (effectiveTracking - 1.2f * s).sp,
                        lineHeight = (oversizedSp * 0.92f).sp,
                        textAlign = textAlign
                    )
                    IosAlignedTimeRow(
                        hourText = iosHour,
                        minuteText = mm,
                        secSuffix = if (params.showSeconds) ":$ss" else "",
                        style = oversizedStyle,
                        colonOffsetDp = (-6.5f * s * sizeScaleForWidth).dp
                    )
                }
                else -> {
                    // Split Pill Duo
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val parts = if (params.showSeconds) listOf(hh, mm, ss) else listOf(hh, mm)
                        parts.forEachIndexed { idx, part ->
                            val pillColor = if (params.appearance == 5 && idx % 2 == 1) secondaryColor else baseColor
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (params.lightWallpaper) Color.White.copy(alpha = 0.62f * clockAlpha)
                                        else Color.White.copy(alpha = 0.14f * clockAlpha)
                                    )
                                    .border(
                                        1.dp,
                                        if (params.lightWallpaper) Color(0xFF0F172A).copy(alpha = 0.16f * clockAlpha)
                                        else pillColor.copy(alpha = 0.45f * clockAlpha),
                                        RoundedCornerShape(20.dp)
                                    )
                                    .padding(horizontal = (16f * s).dp, vertical = (6f * s).dp)
                            ) {
                                ClockDigits(
                                    text = part,
                                    style = TextStyle(
                                        fontSize = ((if (params.showSeconds) 50f else 64f) * s * fMul.coerceAtMost(1.05f)).sp,
                                        fontWeight = baseWeight,
                                        fontFamily = fontFamily,
                                        fontStyle = fontStyle,
                                        letterSpacing = effectiveTracking.sp
                                    ),
                                    overrideColor = pillColor
                                )
                            }
                        }
                    }
                }
            }
        }

        if (params.datePosition == 1) {
            dateBadge()
        } else if (params.datePosition == 2) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (usesDarkTextTheme) Color(0xFF0F172A).copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.40f))
                    .border(0.8.dp, if (usesDarkTextTheme) Color(0xFF0F172A).copy(0.22f) else baseColor.copy(alpha = 0.35f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (usesDarkTextTheme) Color(0xFF38BDF8) else baseColor))
                Text(
                    text = dateStr.uppercase(),
                    color = Color.White,
                    fontSize = (11f * s).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

/**
 * Minimal XOS/iOS 26 single vertical-stretch handle shown when the clock is selected in Edit Mode.
 * Dragging UPWARD stretches the clock numerals vertically; dragging DOWNWARD compresses them.
 */
@Composable
fun ClockVerticalStretchHandle(
    stretchValue: Float,
    modifier: Modifier = Modifier,
    minStretch: Float = 0.85f,
    maxStretch: Float = 2.15f,
    sensitivity: Float = 0.0052f,
    accentColor: Color = Color(0xFF00E5FF),
    tag: String = "clock_vertical_stretch_handle",
    onStretchChange: (Float) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var currentStretch by remember(stretchValue) { mutableStateOf(stretchValue) }
    currentStretch = stretchValue

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AnimatedVisibility(visible = dragging, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xD80A101D))
                    .border(0.8.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${(stretchValue * 100f).roundToInt()}%",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .pointerInput(minStretch, maxStretch, sensitivity) {
                    detectVerticalDragGestures(
                        onDragStart = { dragging = true },
                        onDragCancel = { dragging = false },
                        onDragEnd = { dragging = false }
                    ) { change, dy ->
                        change.consume()
                        // Drag UPWARD (dy < 0) stretches vertically; drag DOWNWARD (dy > 0) compresses
                        val next = (currentStretch - dy * sensitivity).coerceIn(minStretch, maxStretch)
                        currentStretch = next
                        onStretchChange(next)
                    }
                }
                .testTag(tag),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(if (dragging) accentColor.copy(alpha = 0.34f) else Color(0xCC0F172A))
                    .border(
                        width = if (dragging) 1.4.dp else 1.dp,
                        color = if (dragging) accentColor else Color.White.copy(alpha = 0.72f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (dragging) accentColor else Color.White.copy(alpha = 0.90f))
                )
            }
        }
    }
}


@Composable
fun TextColorModeSelectorRow(
    selectedMode: Int,
    resolvedAutoIsLightBg: Boolean,
    accentColor: Color,
    textColor: Color,
    subTextColor: Color,
    rowBgColor: Color,
    testTagPrefix: String = "text_color_mode",
    onSelect: (Int) -> Unit
) {
    val autoTarget = if (resolvedAutoIsLightBg) "Black" else "White"
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Text Colour Selector", color = textColor, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Text(
                text = when (selectedMode) {
                    1 -> "Forced Black"
                    2 -> "Forced White"
                    else -> "Auto → $autoTarget"
                },
                color = subTextColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Auto (B/W)", "Black", "White").forEachIndexed { idx, lbl ->
                val sel = selectedMode == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) accentColor.copy(alpha = 0.22f) else rowBgColor)
                        .border(1.dp, if (sel) accentColor else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { onSelect(idx) }
                        .padding(vertical = 8.dp)
                        .testTag("${testTagPrefix}_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        color = if (sel) accentColor else textColor,
                        fontSize = 11.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ClockColorSwatchItem(
    hex: Long,
    selected: Boolean,
    size: Dp,
    accentColor: Color,
    borderFallback: Color,
    onClick: () -> Unit
) {
    val isAuto = hex == XosClockOptions.COLOR_AUTO_BW
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (isAuto) Modifier else Modifier.background(Color(hex))
            )
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) accentColor else borderFallback,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isAuto) {
            Canvas(Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                drawCircle(Color.White)
                val darkHalf = Path().apply {
                    moveTo(w, 0f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(darkHalf, Color(0xFF0A0D14))
            }
        }
    }
}
