package com.xos20.launcher

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.xos20.launcher.iosapps.IosAppPalette
import com.xos20.launcher.iosapps.IosLiquidGlassSlider
import com.xos20.launcher.iosapps.IosLiquidGlassSwitch
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTextures
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassConfig
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import com.xos20.launcher.liquidglass.LocalGlassEnv
import com.xos20.launcher.liquidglass.LocalIsLightWallpaper
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Resolved palette for Launcher Settings modal sheets & dialogs:
 * combines the user's active GlassConfig (tint hue, rim highlight, dark preference, light angle)
 * with Material 3 Expressive frosted readability guarantees so underlying icons/wallpaper never bleed through.
 */
@Immutable
data class PopupGlassPalette(
    val isDarkSheet: Boolean,
    val boostedBlurDp: Float,
    val scrimAlpha: Float,
    val surfaceTop: Color,
    val surfaceBottom: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val controlTrack: Color,
    val dividerColor: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val sectionTitle: Color,
    val accent: Color,
    val accentContent: Color,
    val accentSoftBg: Color,
    val switchUncheckedTrack: Color,
    val rimColor: Color,
    val rimAlpha: Float,
    val lightAngleDeg: Float,
    val showThinWhiteRim: Boolean
)

fun computePopupGlassPalette(
    config: LiquidGlassConfig,
    isLightWallpaper: Boolean,
    reduceTransparency: Boolean,
    increaseContrast: Boolean,
    forceDarkSheet: Boolean? = null,
    themePalette: List<Color> = XosThemeStore.state.value.activePalette
): PopupGlassPalette {
    val tintLum = 0.2126f * config.tint.red + 0.7152f * config.tint.green + 0.0722f * config.tint.blue
    val isDarkSheet = forceDarkSheet ?: (config.dark || (config.tint.alpha >= 0.34f && tintLum < 0.32f))

    val boostedBlur = max(config.blurDp, 32f)
    val baseOpacity = when {
        reduceTransparency -> 0.98f
        increaseContrast -> if (isDarkSheet) 0.94f else 0.93f
        isDarkSheet -> max(0.84f, config.tint.alpha.coerceIn(0.82f, 0.92f))
        isLightWallpaper -> 0.88f
        else -> 0.86f
    }.coerceIn(0.80f, 0.98f)

    // Use the active 5-color AI Theme palette so light-mode pop-ups have a soft tinted pastel atmosphere instead of sterile white
    val aiPrimary = themePalette.getOrNull(0) ?: IosAppPalette.SystemBlue
    val aiSecondary = themePalette.getOrNull(1) ?: aiPrimary
    val aiSurface = themePalette.getOrNull(2) ?: aiPrimary
    val aiSecondaryLum = 0.2126f * aiSecondary.red + 0.7152f * aiSecondary.green + 0.0722f * aiSecondary.blue

    val tintWeight = if (reduceTransparency) 0.14f else (config.tint.alpha * 0.36f).coerceIn(0.10f, 0.28f)
    val neutralTop = if (isDarkSheet) {
        aiSurface.copy(alpha = 0.12f).compositeOver(Color(0xFF1C1C1E))
    } else {
        val softTop = aiSurface.copy(alpha = if (reduceTransparency) 0.09f else 0.14f).compositeOver(Color(0xFFF3F4F8))
        aiPrimary.copy(alpha = if (reduceTransparency) 0.04f else 0.06f).compositeOver(softTop)
    }
    val neutralBottom = if (isDarkSheet) {
        aiPrimary.copy(alpha = 0.09f).compositeOver(Color(0xFF121214))
    } else {
        aiSecondary.copy(alpha = if (reduceTransparency) 0.08f else 0.12f).compositeOver(Color(0xFFEBECF2))
    }
    val userTintSample = if (isDarkSheet) {
        if (tintLum > 0.65f) Color(0xFF2C2C2E) else config.tint
    } else {
        if (tintLum < 0.25f) aiSurface else config.tint
    }

    val topBlended = userTintSample.copy(alpha = tintWeight * 0.65f).compositeOver(neutralTop).copy(alpha = baseOpacity)
    val botBlended = userTintSample.copy(alpha = tintWeight * 0.52f).compositeOver(neutralBottom).copy(alpha = (baseOpacity + 0.04f).coerceAtMost(0.99f))

    val cardBg = if (isDarkSheet) {
        aiSurface.copy(alpha = 0.10f).compositeOver(Color(0xFF2C2C2E))
            .copy(alpha = if (reduceTransparency) 0.96f else if (increaseContrast) 0.88f else 0.76f)
    } else {
        aiSurface.copy(alpha = if (reduceTransparency) 0.04f else 0.07f).compositeOver(Color.White)
            .copy(alpha = if (reduceTransparency) 0.98f else if (increaseContrast) 0.94f else 0.90f)
    }

    val cardBorder = if (isDarkSheet) {
        aiSecondary.copy(alpha = 0.24f).compositeOver(Color.White)
            .copy(alpha = if (increaseContrast) 0.28f else 0.15f)
    } else {
        aiSecondary.copy(alpha = 0.28f).compositeOver(Color(0xFFD1D1D6))
            .copy(alpha = if (increaseContrast) 0.80f else 0.52f)
    }

    val controlTrack = if (isDarkSheet) {
        aiSecondary.copy(alpha = 0.14f).compositeOver(Color(0xFF3A3A3C)).copy(alpha = 0.75f)
    } else {
        aiSecondary.copy(alpha = 0.11f).compositeOver(Color(0xFFE6E6EC)).copy(alpha = 0.92f)
    }

    val divider = if (isDarkSheet) {
        Color.White.copy(alpha = if (increaseContrast) 0.20f else 0.11f)
    } else {
        aiPrimary.copy(alpha = 0.12f).compositeOver(Color(0xFFC6C6C8))
            .copy(alpha = if (increaseContrast) 0.50f else 0.34f)
    }

    val inkPrimary = if (isDarkSheet) Color(0xFFFFFFFF) else Color(0xFF111111)
    val inkSecondary = if (isDarkSheet) Color(0xFFAEAEB2) else Color(0xFF5E5E64)
    val sectionTitle = if (isDarkSheet) Color(0xFFE5E5EA) else Color(0xFF3A3A3C)

    // Ensure high-contrast interactive accent honoring the user's AI Theme or Pixel/iOS defaults
    val isPixel = LiquidGlassPresets.isPixelPresetActive()
    val aiLum = 0.2126f * aiPrimary.red + 0.7152f * aiPrimary.green + 0.0722f * aiPrimary.blue
    val readableAiAccent = when {
        !isDarkSheet && aiLum > 0.62f -> Color(
            red = (aiPrimary.red * 0.58f).coerceIn(0f, 1f),
            green = (aiPrimary.green * 0.58f).coerceIn(0f, 1f),
            blue = (aiPrimary.blue * 0.62f).coerceIn(0f, 1f),
            alpha = 1f
        )
        isDarkSheet && aiLum < 0.24f -> Color(
            red = (aiPrimary.red * 0.65f + 0.35f).coerceIn(0f, 1f),
            green = (aiPrimary.green * 0.65f + 0.35f).coerceIn(0f, 1f),
            blue = (aiPrimary.blue * 0.65f + 0.35f).coerceIn(0f, 1f),
            alpha = 1f
        )
        else -> aiPrimary.copy(alpha = 1f)
    }
    val accent = when {
        themePalette.isNotEmpty() -> readableAiAccent
        isPixel && isDarkSheet -> Color(0xFFA78BFA)
        isPixel -> IosAppPalette.PixelIris
        else -> IosAppPalette.SystemBlue
    }
    val accentLum = 0.2126f * accent.red + 0.7152f * accent.green + 0.0722f * accent.blue
    val accentContent = if (accentLum > 0.68f) Color(0xFF111111) else Color.White
    val accentSoftBg = if (isDarkSheet) accent.copy(alpha = 0.22f) else accent.copy(alpha = 0.14f)
    val uncheckedTrack = if (isDarkSheet) Color(0xFF39393D) else {
        if (aiSecondaryLum > 0.2f) aiSecondary.copy(alpha = 0.16f).compositeOver(Color(0xFFD1D1D6)) else Color(0xFFD1D1D6)
    }

    return PopupGlassPalette(
        isDarkSheet = isDarkSheet,
        boostedBlurDp = boostedBlur,
        scrimAlpha = baseOpacity,
        surfaceTop = topBlended,
        surfaceBottom = botBlended,
        cardSurface = cardBg,
        cardBorder = cardBorder,
        controlTrack = controlTrack,
        dividerColor = divider,
        inkPrimary = inkPrimary,
        inkSecondary = inkSecondary,
        sectionTitle = sectionTitle,
        accent = accent,
        accentContent = accentContent,
        accentSoftBg = accentSoftBg,
        switchUncheckedTrack = uncheckedTrack,
        rimColor = if (isDarkSheet) config.borderTint else Color.White,
        rimAlpha = max(config.rimAlpha, 0.72f),
        lightAngleDeg = config.lightAngleDeg,
        showThinWhiteRim = LiquidGlassManager.thinWhiteRimEnabled || increaseContrast
    )
}

@Composable
fun rememberPopupGlassPalette(
    isLightWallpaper: Boolean = LocalIsLightWallpaper.current,
    forceDarkSheet: Boolean? = null
): PopupGlassPalette {
    val _ver = LiquidGlassManager.versionState
    val config = GlassTheme.config(GlassSlot.Panel)
    val reduceTrans = LiquidGlassManager.reduceTransparency
    val highContrast = LiquidGlassManager.increaseContrast
    val themeState by XosThemeStore.state.collectAsState()
    return remember(
        _ver, config, isLightWallpaper, reduceTrans, highContrast, forceDarkSheet, themeState.paletteArgb
    ) {
        computePopupGlassPalette(
            config = config,
            isLightWallpaper = isLightWallpaper,
            reduceTransparency = reduceTrans,
            increaseContrast = highContrast,
            forceDarkSheet = forceDarkSheet,
            themePalette = themeState.activePalette
        )
    }
}

fun isSystemAnimatorScaleZero(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
}

@Composable
fun ApplyDialogWindowBlur(blurRadiusPx: Int = 96, dimAmount: Float = 0.28f) {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        runCatching {
            window.setDimAmount(dimAmount.coerceIn(0f, 0.7f))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val lp = window.attributes
                lp.blurBehindRadius = blurRadiusPx.coerceIn(24, 160)
                window.attributes = lp
                window.setBackgroundBlurRadius(blurRadiusPx.coerceIn(24, 160))
            }
        }
    }
}

/**
 * Boosted backdrop blur + frosted readability surface for Launcher Settings pop-ups & sheets.
 * Samples pre-blurred wallpaper if present (never crisp wallpaper!), applies boosted frosted veil,
 * soft top sheen, and crisp 1dp directional specular rim matching the user's Glass light angle.
 */
@Composable
fun Modifier.xosSettingsSheetSurface(
    shape: Shape = RoundedCornerShape(30.dp),
    palette: PopupGlassPalette = rememberPopupGlassPalette()
): Modifier {
    val env = LocalGlassEnv.current
    val blurredBackdrop = env?.blurred ?: GlassTextures.heavyImageBitmap ?: GlassTextures.softImageBitmap
    val reduceTrans = LiquidGlassManager.reduceTransparency

    return this
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val rad = Math.toRadians(palette.lightAngleDeg.toDouble())
            val lx = cos(rad).toFloat()
            val ly = sin(rad).toFloat()
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val start = Offset(cx - lx * cx, cy - ly * cy)
            val end = Offset(cx + lx * cx, cy + ly * cy)

            val frostedVeil = Brush.verticalGradient(
                0f to palette.surfaceTop,
                0.55f to palette.surfaceTop.copy(alpha = ((palette.surfaceTop.alpha + palette.surfaceBottom.alpha) * 0.5f).coerceIn(0.80f, 0.99f)),
                1f to palette.surfaceBottom
            )
            val topHighlight = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (palette.isDarkSheet) 0.14f else 0.42f),
                0.18f to Color.Transparent
            )
            val rimStrokeWidth = 1.dp.toPx()
            val rimAlphaPeak = (palette.rimAlpha * if (palette.isDarkSheet) 0.52f else 0.88f).coerceIn(0.24f, 0.94f)
            val rimBrush = Brush.linearGradient(
                0f to palette.rimColor.copy(alpha = rimAlphaPeak),
                0.36f to palette.rimColor.copy(alpha = rimAlphaPeak * 0.35f),
                0.68f to palette.rimColor.copy(alpha = rimAlphaPeak * 0.22f),
                1f to palette.rimColor.copy(alpha = rimAlphaPeak * 0.68f),
                start = start,
                end = end
            )

            onDrawBehind {
                if (!reduceTrans && blurredBackdrop != null) {
                    drawImage(
                        image = blurredBackdrop,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(blurredBackdrop.width, blurredBackdrop.height),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(max(1, size.width.toInt()), max(1, size.height.toInt())),
                        alpha = 0.88f
                    )
                }
                drawRect(frostedVeil)
                drawRect(topHighlight)
            }
        }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val rad = Math.toRadians(palette.lightAngleDeg.toDouble())
            val lx = cos(rad).toFloat()
            val ly = sin(rad).toFloat()
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val rimStroke = Stroke(width = 1.dp.toPx())
            val rimAlphaPeak = (palette.rimAlpha * if (palette.isDarkSheet) 0.46f else 0.84f).coerceIn(0.22f, 0.92f)
            val rimBrush = Brush.linearGradient(
                0f to palette.rimColor.copy(alpha = rimAlphaPeak),
                0.4f to palette.rimColor.copy(alpha = rimAlphaPeak * 0.25f),
                1f to palette.rimColor.copy(alpha = rimAlphaPeak * 0.62f),
                start = Offset(cx - lx * cx, cy - ly * cy),
                end = Offset(cx + lx * cx, cy + ly * cy)
            )
            onDrawWithContent {
                drawContent()
                if (palette.showThinWhiteRim) {
                    drawOutline(outline = outline, brush = rimBrush, style = rimStroke)
                }
            }
        }
}

/**
 * Full-width bottom modal sheet styled as iOS Liquid Glass + Pixel Material 3 Expressive hybrid.
 * Includes drag handle, "XOS 2.0" pill badge, circular close button (48dp touch target),
 * optional scrollable body, and optional sticky footer row.
 */
@Composable
fun XosSettingsModalSheet(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    badgeText: String = "Voidy OS",
    testTag: String = "xos_settings_sheet",
    footer: (@Composable RowScope.() -> Unit)? = null,
    scrollableBody: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val reduceMotion = MotionPrefs.reduce || isSystemAnimatorScaleZero(ctx)
    val enterAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            enterAnim.snapTo(1f)
        } else {
            enterAnim.animateTo(
                1f,
                spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ApplyDialogWindowBlur(blurRadiusPx = 104, dimAmount = 0.26f)
        val p = enterAnim.value.coerceIn(0f, 1f)
        val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 0.dp, bottomEnd = 0.dp)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f * p))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = 720.dp)
                    .graphicsLayer {
                        val inv = 1f - p
                        translationY = inv * 140f
                        val sc = 0.96f + 0.04f * p
                        scaleX = sc
                        scaleY = sc
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .xosSettingsSheetSurface(shape = sheetShape, palette = palette)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* consume sheet taps so scrim doesn't dismiss */ }
                    .navigationBarsPadding()
                    .imePadding()
                    .testTag(testTag)
            ) {
                // Drag Handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.inkSecondary.copy(alpha = 0.36f))
                    )
                }

                // Header Row: XOS 2.0 Pill Badge + Close Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.accent)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = palette.accentContent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .springPress(pressedScale = 0.92f)
                            .clip(CircleShape)
                            .background(palette.controlTrack)
                            .clickable {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                onDismiss()
                            }
                            .testTag("${testTag}_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Title & Subtitle
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 6.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = title,
                        color = palette.inkPrimary,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = palette.inkSecondary,
                            fontSize = 13.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                // Scrollable Body Content
                val bodyMod = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .let { if (scrollableBody) it.verticalScroll(rememberScrollState()) else it }
                    .padding(horizontal = 18.dp)
                    .padding(bottom = if (footer != null) 12.dp else 18.dp)

                Column(
                    modifier = bodyMod,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )

                // Optional Sticky Footer
                if (footer != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(top = 4.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = footer
                    )
                }
            }
        }
    }
}

/**
 * Centered compact Modal Dialog styled with the exact same iOS + Pixel Material 3 frosted hybrid.
 */
@Composable
fun XosSettingsModalDialog(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    badgeText: String = "Voidy OS",
    maxWidth: Dp = 360.dp,
    testTag: String = "xos_settings_dialog",
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val reduceMotion = MotionPrefs.reduce || isSystemAnimatorScaleZero(ctx)
    val enterAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            enterAnim.snapTo(1f)
        } else {
            enterAnim.animateTo(
                1f,
                spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        ApplyDialogWindowBlur(blurRadiusPx = 96, dimAmount = 0.28f)
        val p = enterAnim.value.coerceIn(0f, 1f)
        val dialogShape = RoundedCornerShape(28.dp)

        Column(
            modifier = Modifier
                .widthIn(min = 280.dp, max = maxWidth)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .graphicsLayer {
                    val sc = 0.92f + 0.08f * p
                    scaleX = sc
                    scaleY = sc
                    alpha = p
                }
                .xosSettingsSheetSurface(shape = dialogShape, palette = palette)
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.accent)
                        .padding(horizontal = 11.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = palette.accentContent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .springPress(pressedScale = 0.92f)
                        .clip(CircleShape)
                        .background(palette.controlTrack)
                        .clickable {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            onDismiss()
                        }
                        .testTag("${testTag}_close_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    color = palette.inkPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = palette.inkSecondary,
                        fontSize = 12.5.sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )

            if (footer != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = footer
                )
            }
        }
    }
}

@Composable
fun XosSettingsPreferenceGroup(
    title: String? = null,
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurface)
            .border(0.9.dp, palette.cardBorder, cardShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                color = palette.sectionTitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
            )
        }
        content()
    }
}

@Composable
fun XosSettingsDivider(
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    startIndent: Dp = 0.dp
) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent),
        thickness = 0.75.dp,
        color = palette.dividerColor
    )
}

@Composable
fun XosM3ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    modifier: Modifier = Modifier
) {
    IosLiquidGlassSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        accentColor = if (LiquidGlassPresets.isPixelPresetActive()) palette.accent else IosAppPalette.SystemGreen,
        darkSurface = palette.isDarkSheet
    )
}

@Composable
fun XosM3ExpressiveSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    icon: ImageVector? = null,
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    testTag: String? = null
) {
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                MotionCatalog.performHaptic(view, HapticCue.Tick)
                onCheckedChange(!checked)
            }
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.controlTrack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                color = palette.inkPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = palette.inkSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        XosM3ExpressiveSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            palette = palette
        )
    }
}

@Composable
fun XosExpressiveSliderRow(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    icon: ImageVector? = null,
    palette: PopupGlassPalette = rememberPopupGlassPalette()
) {
    val view = LocalView.current
    var lastHapticLabel by remember { mutableStateOf(valueText) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(palette.controlTrack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    color = palette.inkPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.accent)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = valueText,
                    color = palette.accentContent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        IosLiquidGlassSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { next ->
                onValueChange(next)
                if (valueText != lastHapticLabel) {
                    lastHapticLabel = valueText
                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                }
            },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            accentColor = palette.accent,
            darkSurface = palette.isDarkSheet
        )
    }
}

@Composable
fun XosSegmentedPillSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    testTagPrefix: String = "seg_pill"
) {
    val view = LocalView.current
    val rowMod = modifier
        .clip(CircleShape)
        .background(palette.controlTrack)
        .padding(3.dp)
        .let { if (scrollable) it.horizontalScroll(rememberScrollState()) else it }

    Row(
        modifier = rowMod,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) palette.accent else Color.Transparent,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
                label = "pill_bg_$idx"
            )
            val fg = if (selected) palette.accentContent else palette.inkPrimary
            Box(
                modifier = Modifier
                    .then(if (!scrollable) Modifier.weight(1f) else Modifier)
                    .heightIn(min = 38.dp)
                    .springPress(pressedScale = 0.95f)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        onSelect(idx)
                    }
                    .padding(horizontal = if (scrollable) 13.dp else 8.dp, vertical = 7.dp)
                    .testTag("${testTagPrefix}_$idx"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun XosSettingsActionRow(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    trailingValue: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    selected: Boolean = false,
    showChevron: Boolean = true,
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    testTag: String? = null
) {
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .springPress(pressedScale = 0.97f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.accentSoftBg else Color.Transparent)
            .clickable {
                MotionCatalog.performHaptic(view, HapticCue.Tick)
                onClick()
            }
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.accent else palette.controlTrack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint ?: if (selected) palette.accentContent else palette.inkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                color = if (selected) palette.accent else palette.inkPrimary,
                fontSize = 14.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = palette.inkSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                color = palette.inkSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
        } else if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.inkSecondary.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun XosSettingsActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    destructive: Boolean = false,
    palette: PopupGlassPalette = rememberPopupGlassPalette(),
    testTag: String? = null
) {
    val view = LocalView.current
    val bgColor = when {
        destructive -> Color(0xFFEF4444).copy(alpha = if (palette.isDarkSheet) 0.22f else 0.12f)
        primary -> palette.accent
        else -> palette.cardSurface
    }
    val textColor = when {
        destructive -> if (palette.isDarkSheet) Color(0xFFFCA5A5) else Color(0xFFDC2626)
        primary -> palette.accentContent
        else -> palette.inkPrimary
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .springPress(pressedScale = 0.96f)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (!primary) Modifier.border(0.9.dp, palette.cardBorder, CircleShape) else Modifier
            )
            .clickable {
                MotionCatalog.performHaptic(view, if (primary) HapticCue.Confirm else HapticCue.Tick)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = if (primary) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
