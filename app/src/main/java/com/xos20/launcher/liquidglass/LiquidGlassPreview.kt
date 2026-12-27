package com.xos20.launcher.liquidglass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.xos20.launcher.HapticCue
import com.xos20.launcher.MotionCatalog
import com.xos20.launcher.XosThemeStore
import com.xos20.launcher.iosapps.IosAppPalette
import com.xos20.launcher.iosapps.IosLiquidGlassSlider
import com.xos20.launcher.iosapps.IosLiquidGlassSwitch
import com.xos20.launcher.spec
import com.xos20.launcher.xosBouncyPress
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val VoidBgLight = Color(0xFFF5F6FA)
private val VoidTrackLight = Color(0xFFECEEF3)
private val VoidInkDark = Color(0xFF111827)
private val VoidInkMuted = Color(0xFF6B7280)
private val VoidBlue = Color(0xFF1D6CF2)
private val VoidDivider = Color(0xFFE6E8EF)

fun applyStudioGlassConfig(
    context: Context,
    config: LiquidGlassConfig,
    presetIndex: Int,
    perfProfile: Int
) {
    val draft = GlassSlot.entries.associateWith { slot ->
        if (slot == GlassSlot.DynamicBar || slot == GlassSlot.Jarvis) slot.defaultConfig(config) else config
    }
    LiquidGlassManager.applyStudioChanges(
        context = context,
        draftSlots = draft,
        selectedSlot = GlassSlot.Card,
        applyToAll = true,
        presetIndex = presetIndex,
        perfProfile = perfProfile,
        recordUndo = true
    )
}

fun applyStudioSlotConfig(
    context: Context,
    slot: GlassSlot,
    config: LiquidGlassConfig
) {
    val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
    LiquidGlassManager.updateSlotConfig(slot = slot, config = config, sp = sp)
}

private enum class StudioAdvancedTab(val label: String) {
    Material("Material"),
    Light("Light"),
    Slots("Per-Slot"),
    Widgets("Widgets"),
    Looks("Looks & Export"),
    Check("Check")
}

private fun makeFallbackGradientBitmap(topRgb: Int, botRgb: Int): Bitmap {
    val bmp = Bitmap.createBitmap(64, 128, Bitmap.Config.ARGB_8888)
    for (y in 0 until 128) {
        val t = y / 127f
        val r = ((android.graphics.Color.red(topRgb) * (1f - t)) + (android.graphics.Color.red(botRgb) * t)).roundToInt().coerceIn(0, 255)
        val g = ((android.graphics.Color.green(topRgb) * (1f - t)) + (android.graphics.Color.green(botRgb) * t)).roundToInt().coerceIn(0, 255)
        val b = ((android.graphics.Color.blue(topRgb) * (1f - t)) + (android.graphics.Color.blue(botRgb) * t)).roundToInt().coerceIn(0, 255)
        val col = android.graphics.Color.rgb(r, g, b)
        for (x in 0 until 64) {
            bmp.setPixel(x, y, col)
        }
    }
    return bmp
}

@Composable
fun LiquidGlassPreviewScreen(
    wallpaper: ImageBitmap? = null,
    blurred: ImageBitmap? = null,
    textColorMode: Int = 0,
    onTextColorModeChange: (Int) -> Unit = {},
    onApplied: (Int) -> Unit = {},
    onBack: () -> Unit = {}
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    remember(ctx) { LiquidGlassManager.initOnce(ctx); true }

    var isAdvancedMode by remember { mutableStateOf(false) }
    var applyScope by remember { mutableStateOf(StudioApplyScope.Everything) }
    var selectedSlot by remember { mutableStateOf(GlassSlot.Card) }
    val draftSlots = remember {
        mutableStateMapOf<GlassSlot, LiquidGlassConfig>().apply {
            GlassSlot.entries.forEach { slot -> put(slot, GlassTheme.config(slot)) }
        }
    }
    var selectedCarouselIdx by remember {
        mutableIntStateOf(
            LiquidGlassPresets.resolveCarouselIndexForConfig(
                draftSlots[GlassSlot.Card] ?: GlassTheme.config(GlassSlot.Card)
            )
        )
    }
    var holdingCompare by remember { mutableStateOf(false) }
    var advancedTab by remember { mutableStateOf(StudioAdvancedTab.Material) }
    var selectedPresetIndex by remember {
        mutableIntStateOf(LiquidGlassManager.activePresetIndex.coerceIn(0, LiquidGlassPresets.all.lastIndex))
    }
    var glassIntensity by remember(selectedPresetIndex) {
        val cfg = draftSlots[GlassSlot.Card] ?: LiquidGlassPresets.all[selectedPresetIndex].second
        mutableFloatStateOf(((cfg.blurDp / 26f + cfg.strengthDp / 22f) * 0.5f).coerceIn(0.15f, 1.0f))
    }
    var profile by remember { mutableIntStateOf(LiquidGlassManager.activePerfProfile) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    val themeState by XosThemeStore.state.collectAsState()
    val accentColor = when {
        selectedPresetIndex == 1 -> IosAppPalette.PixelIris
        else -> VoidBlue
    }

    fun showToast(msg: String) {
        toastMsg = msg
        scope.launch {
            delay(1900)
            if (toastMsg == msg) toastMsg = null
        }
    }

    var pickedPhotoBmp by remember { mutableStateOf<Bitmap?>(null) }
    val bronzeHeroBmp = remember(ctx) {
        runCatching {
            BitmapFactory.decodeResource(ctx.resources, R.drawable.img_glass_bronze_wave)
        }.getOrNull() ?: makeFallbackGradientBitmap(
            android.graphics.Color.rgb(174, 145, 110),
            android.graphics.Color.rgb(66, 56, 48)
        )
    }
    val bronzeHeroImg = remember(bronzeHeroBmp) { bronzeHeroBmp.asImageBitmap() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { bmp -> pickedPhotoBmp = bmp }
        }
    }

    val activeStageBitmap: Bitmap = remember(pickedPhotoBmp, wallpaper, bronzeHeroBmp) {
        pickedPhotoBmp ?: wallpaper?.asAndroidBitmap() ?: bronzeHeroBmp
    }
    val heroStageImage: ImageBitmap = remember(pickedPhotoBmp, bronzeHeroImg) {
        pickedPhotoBmp?.asImageBitmap() ?: bronzeHeroImg
    }
    val stageLuminance = remember(activeStageBitmap) {
        analyzeBitmapRegionStats(activeStageBitmap, 0, 0, activeStageBitmap.width, activeStageBitmap.height).luminance
    }
    val isLightBg = stageLuminance > 0.56f

    val activeDraft = draftSlots[selectedSlot] ?: GlassTheme.config(selectedSlot)
    val easyProps = remember(activeDraft) { LiquidGlassPresets.extractVoidEasyProperties(activeDraft) }

    fun effectiveStageConfig(slot: GlassSlot): LiquidGlassConfig {
        return if (holdingCompare) {
            LiquidGlassManager.previousAppliedSlots[slot] ?: GlassTheme.config(slot)
        } else {
            draftSlots[slot] ?: GlassTheme.config(slot)
        }
    }

    val liveStageSampleCfg = effectiveStageConfig(selectedSlot)
    val smoothBlur by animateFloatAsState(liveStageSampleCfg.blurDp, MotionCatalog.L6.spec(), label = "stage_blur")
    val smoothStrength by animateFloatAsState(liveStageSampleCfg.strengthDp, MotionCatalog.L6.spec(), label = "stage_strength")
    val smoothTint by animateColorAsState(liveStageSampleCfg.tint, MotionCatalog.L6.spec(), label = "stage_tint")
    val smoothRim by animateFloatAsState(liveStageSampleCfg.rimAlpha, MotionCatalog.L6.spec(), label = "stage_rim")
    val smoothSpec by animateFloatAsState(liveStageSampleCfg.specAlpha, MotionCatalog.L6.spec(), label = "stage_spec")

    fun displayConfigFor(slot: GlassSlot): LiquidGlassConfig {
        val raw = effectiveStageConfig(slot)
        return if (holdingCompare) raw else raw.copy(
            blurDp = if (applyScope == StudioApplyScope.Everything || slot in applyScope.slots) smoothBlur else raw.blurDp,
            strengthDp = if (applyScope == StudioApplyScope.Everything || slot in applyScope.slots) smoothStrength else raw.strengthDp,
            tint = if (applyScope == StudioApplyScope.Everything || slot in applyScope.slots) smoothTint else raw.tint,
            rimAlpha = if (applyScope == StudioApplyScope.Everything || slot in applyScope.slots) smoothRim else raw.rimAlpha,
            specAlpha = if (applyScope == StudioApplyScope.Everything || slot in applyScope.slots) smoothSpec else raw.specAlpha
        )
    }

    fun updateScopeDraft(transform: (LiquidGlassConfig) -> LiquidGlassConfig) {
        val targets = if (applyScope == StudioApplyScope.Everything) GlassSlot.entries else applyScope.slots
        targets.forEach { slot ->
            val current = draftSlots[slot] ?: GlassTheme.config(slot)
            draftSlots[slot] = transform(current)
        }
    }

    fun applyAllChanges(silent: Boolean = false) {
        val count = LiquidGlassManager.applyStudioScope(
            context = ctx,
            draftSlots = draftSlots,
            selectedSlot = selectedSlot,
            scope = applyScope,
            presetIndex = selectedPresetIndex,
            perfProfile = profile
        )
        onApplied(profile)
        if (!silent) {
            MotionCatalog.performHaptic(view, HapticCue.Confirm)
            showToast("Applied to $count surfaces")
        }
    }

    fun resetToDefault() {
        LiquidGlassManager.resetAll(context = ctx)
        GlassSlot.entries.forEach { s -> draftSlots[s] = GlassTheme.config(s) }
        selectedPresetIndex = LiquidGlassManager.activePresetIndex
        selectedCarouselIdx = LiquidGlassPresets.resolveCarouselIndexForConfig(
            draftSlots[selectedSlot] ?: GlassTheme.config(selectedSlot)
        )
        profile = LiquidGlassManager.activePerfProfile
        MotionCatalog.performHaptic(view, HapticCue.Confirm)
        showToast("Restored default Liquid Glass")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBgLight)
            .testTag("liquid_glass_studio_v2")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header Row: circular white Back button (<), subtle Undo / Photo test actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(0.08f), spotColor = Color.Black.copy(0.10f))
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { onBack() }
                        .testTag("studio_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = VoidBlue,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (LiquidGlassManager.canUndo) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(0.06f))
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    if (LiquidGlassManager.undo(ctx)) {
                                        GlassSlot.entries.forEach { s -> draftSlots[s] = GlassTheme.config(s) }
                                        selectedPresetIndex = LiquidGlassManager.activePresetIndex
                                        selectedCarouselIdx = LiquidGlassPresets.resolveCarouselIndexForConfig(
                                            draftSlots[selectedSlot] ?: GlassTheme.config(selectedSlot)
                                        )
                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                        showToast("Restored previous look")
                                    }
                                }
                                .testTag("studio_undo_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, "Undo", tint = VoidInkDark, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (isAdvancedMode) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(0.06f))
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, "Test Wallpaper", tint = VoidBlue, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Large Bold Display Title matching Screenshot 1
            Text(
                text = "Liquid Glass",
                color = VoidInkDark,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp
            )

            // Live Interactive Void Liquid Glass Hero Card
            VoidLiquidGlassHeroCard(
                heroImage = heroStageImage,
                config = displayConfigFor(selectedSlot),
                isAdvanced = isAdvancedMode,
                selectedSlot = selectedSlot,
                isLightBg = isLightBg,
                showPixelAtAGlance = selectedPresetIndex == 1,
                accentColor = accentColor,
                configProvider = ::displayConfigFor,
                onPickSurface = { slot, scopeOpt ->
                    selectedSlot = slot
                    applyScope = scopeOpt
                },
                onHoldCompare = { holdingCompare = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isAdvancedMode) 220.dp else 196.dp)
            )

            // Segmented Pill: Easy | Advanced
            VoidModeSegmentedPill(
                isAdvanced = isAdvancedMode,
                onSelectMode = { adv ->
                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                    isAdvancedMode = adv
                    if (!adv) {
                        applyScope = StudioApplyScope.Everything
                        selectedSlot = GlassSlot.Card
                    }
                }
            )

            // Body Content: Easy vs Advanced
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = isAdvancedMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "void_studio_mode_switch"
                ) { advanced ->
                    if (!advanced) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "LIQUID GLASS PROPERTIES",
                                color = VoidInkMuted,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.7.sp,
                                modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(2.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black.copy(0.05f), spotColor = Color.Black.copy(0.06f))
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Color.White)
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Transparency (%)
                                VoidPropertySliderRow(
                                    label = "Transparency",
                                    pct = easyProps.transparencyPct,
                                    testTag = "studio_slider_tint",
                                    onPctChange = { nextPct ->
                                        updateScopeDraft { cur ->
                                            LiquidGlassPresets.applyVoidEasyProperties(
                                                base = cur,
                                                transparencyPct = nextPct,
                                                blurPct = easyProps.blurPct,
                                                depthEnabled = easyProps.depthEnabled
                                            )
                                        }
                                    }
                                )

                                HorizontalDivider(thickness = 0.6.dp, color = VoidDivider)

                                // Blur (%)
                                VoidPropertySliderRow(
                                    label = "Blur",
                                    pct = easyProps.blurPct,
                                    testTag = "studio_slider_blur",
                                    onPctChange = { nextPct ->
                                        updateScopeDraft { cur ->
                                            LiquidGlassPresets.applyVoidEasyProperties(
                                                base = cur,
                                                transparencyPct = easyProps.transparencyPct,
                                                blurPct = nextPct,
                                                depthEnabled = easyProps.depthEnabled
                                            )
                                        }
                                    }
                                )

                                HorizontalDivider(thickness = 0.6.dp, color = VoidDivider)

                                // Enable Depth Switch
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            val nextDepth = !easyProps.depthEnabled
                                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                                            updateScopeDraft { cur ->
                                                LiquidGlassPresets.applyVoidEasyProperties(
                                                    base = cur,
                                                    transparencyPct = easyProps.transparencyPct,
                                                    blurPct = easyProps.blurPct,
                                                    depthEnabled = nextDepth
                                                )
                                            }
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "Enable Depth",
                                            color = VoidInkDark,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "Toggle lens distortion and chromatic aberration",
                                            color = VoidInkMuted,
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.sp
                                        )
                                    }
                                    IosLiquidGlassSwitch(
                                        checked = easyProps.depthEnabled,
                                        onCheckedChange = { nextDepth ->
                                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                                            updateScopeDraft { cur ->
                                                LiquidGlassPresets.applyVoidEasyProperties(
                                                    base = cur,
                                                    transparencyPct = easyProps.transparencyPct,
                                                    blurPct = easyProps.blurPct,
                                                    depthEnabled = nextDepth
                                                )
                                            }
                                        },
                                        accentColor = VoidBlue,
                                        darkSurface = false,
                                        modifier = Modifier.testTag("studio_depth_switch")
                                    )
                                }
                            }
                            Spacer(Modifier.height(74.dp))
                        }
                    } else {
                        // Advanced Mode: full power controls housed cleanly in elevated dark panel
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color(0xFF1A1B1E))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudioStyleCarousel(
                                selectedIndex = selectedCarouselIdx,
                                accentColor = accentColor,
                                onSelect = { idx ->
                                    selectedCarouselIdx = idx
                                    selectedPresetIndex = LiquidGlassPresets.resolveAllIndexForCarousel(idx)
                                    val (_, presetCfg) = LiquidGlassPresets.studioCarousel9[idx]
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    val targets = if (applyScope == StudioApplyScope.Everything) GlassSlot.entries else applyScope.slots
                                    targets.forEach { slot -> draftSlots[slot] = slot.defaultConfig(presetCfg) }
                                }
                            )

                            StudioControlsBody(
                                ctx = ctx,
                                activeDraft = activeDraft,
                                draftSlots = draftSlots,
                                applyScope = applyScope,
                                selectedSlot = selectedSlot,
                                selectedPresetIndex = selectedPresetIndex,
                                glassIntensity = glassIntensity,
                                accentColor = accentColor,
                                profile = profile,
                                stageBitmap = activeStageBitmap,
                                stageLuminance = stageLuminance,
                                advancedTab = advancedTab,
                                onSelectScope = { newScope ->
                                    applyScope = newScope
                                    selectedSlot = newScope.slots.first()
                                },
                                onSelectSlot = { selectedSlot = it },
                                onSelectAdvancedTab = { advancedTab = it },
                                onIntensityChange = { nextIntensity ->
                                    glassIntensity = nextIntensity
                                    val base = LiquidGlassPresets.all.getOrElse(selectedPresetIndex) { LiquidGlassPresets.all.first() }.second
                                    val scaled = LiquidGlassPresets.applyGlassIntensity(base, nextIntensity)
                                    updateScopeDraft { scaled }
                                },
                                onUpdateDraft = ::updateScopeDraft,
                                onUpdateSlotConfig = { slot, cfg -> draftSlots[slot] = cfg },
                                onSelectPresetIdx = { selectedPresetIndex = it },
                                onSelectProfile = { profile = it },
                                onStatusToast = ::showToast,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Floating Bar: Dark Circular Reset button (bottom-left matching Screenshot 1) + Clean Apply pill (bottom-right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(0.20f))
                    .clip(CircleShape)
                    .background(Color(0xFF232426))
                    .clickable { resetToDefault() }
                    .testTag("studio_reset_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset Liquid Glass",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Button(
                onClick = { applyAllChanges(silent = false) },
                colors = ButtonDefaults.buttonColors(containerColor = VoidBlue),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 24.dp),
                modifier = Modifier
                    .height(48.dp)
                    .xosBouncyPress()
                    .testTag("studio_apply_all_btn")
            ) {
                Text(
                    text = if (isAdvancedMode) "Apply to ${applyScope.label}" else "Apply",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Spring Confirmation Banner
        AnimatedVisibility(
            visible = toastMsg != null,
            enter = fadeIn() + scaleIn(MotionCatalog.M8.spec()),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 60.dp)
        ) {
            toastMsg?.let { msg ->
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xEB1C1C1E))
                        .border(1.dp, accentColor, CircleShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = IosAppPalette.SystemGreen, modifier = Modifier.size(18.dp))
                    Text(msg, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VoidModeSegmentedPill(
    isAdvanced: Boolean,
    onSelectMode: (Boolean) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(VoidTrackLight)
            .padding(3.dp)
    ) {
        val tabW = maxWidth / 2f
        val thumbOffset by animateDpAsState(
            targetValue = if (isAdvanced) tabW else 0.dp,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
            label = "void_seg_thumb"
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(tabW)
                .fillMaxHeight()
                .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(0.08f))
                .clip(CircleShape)
                .background(Color(0xFFE3E6ED))
        )
        Row(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .clickable { onSelectMode(false) }
                    .testTag("studio_mode_easy"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Easy",
                    color = if (!isAdvanced) VoidBlue else VoidInkDark.copy(alpha = 0.72f),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .clickable { onSelectMode(true) }
                    .testTag("studio_mode_advanced"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Advanced",
                    color = if (isAdvanced) VoidBlue else VoidInkDark.copy(alpha = 0.72f),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun VoidPropertySliderRow(
    label: String,
    pct: Int,
    testTag: String,
    onPctChange: (Int) -> Unit
) {
    val fraction = (pct.coerceIn(0, 100) / 100f)
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val thumbW = 28.dp
    val thumbH = 20.dp
    val thumbWPx = with(density) { thumbW.toPx() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = VoidInkDark,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "${pct}%",
                color = VoidInkMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .onSizeChanged { trackWidthPx = it.width }
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(pct.toFloat(), 0f..100f)
                    setProgress { target ->
                        onPctChange(target.roundToInt().coerceIn(0, 100))
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val usable = (trackWidthPx.toFloat() - thumbWPx).coerceAtLeast(1f)
                        val norm = ((offset.x - thumbWPx * 0.5f) / usable).coerceIn(0f, 1f)
                        onPctChange((norm * 100f).roundToInt().coerceIn(0, 100))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val usable = (trackWidthPx.toFloat() - thumbWPx).coerceAtLeast(1f)
                        val norm = ((change.position.x - thumbWPx * 0.5f) / usable).coerceIn(0f, 1f)
                        onPctChange((norm * 100f).roundToInt().coerceIn(0, 100))
                    }
                }
                .testTag(testTag),
            contentAlignment = Alignment.CenterStart
        ) {
            val usablePx = (trackWidthPx.toFloat() - thumbWPx).coerceAtLeast(0f)
            val thumbCenterXPx = thumbWPx * 0.5f + usablePx * fraction
            val activeEndFraction = if (trackWidthPx > 0) (thumbCenterXPx / trackWidthPx.toFloat()).coerceIn(0f, 1f) else fraction

            // Inactive track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5E7EB))
            )
            // Active fill
            Box(
                modifier = Modifier
                    .fillMaxWidth(activeEndFraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(VoidBlue)
            )
            // Elevated crisp white capsule thumb
            val thumbOffsetDp = with(density) { (usablePx * fraction).toDp() }
            Box(
                modifier = Modifier
                    .offset(x = thumbOffsetDp)
                    .size(width = thumbW, height = thumbH)
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.16f),
                        spotColor = Color.Black.copy(alpha = 0.22f)
                    )
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(0.75.dp, Color(0xFFD1D5DB), CircleShape)
            )
        }
    }
}

@Composable
private fun VoidLiquidGlassHeroCard(
    heroImage: ImageBitmap,
    config: LiquidGlassConfig,
    isAdvanced: Boolean,
    selectedSlot: GlassSlot,
    isLightBg: Boolean,
    showPixelAtAGlance: Boolean,
    accentColor: Color,
    configProvider: (GlassSlot) -> LiquidGlassConfig,
    onPickSurface: (GlassSlot, StudioApplyScope) -> Unit,
    onHoldCompare: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .shadow(8.dp, cardShape, ambientColor = Color.Black.copy(0.10f), spotColor = Color.Black.copy(0.14f))
            .clip(cardShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onHoldCompare(true)
                        tryAwaitRelease()
                        onHoldCompare(false)
                    }
                )
            }
    ) {
        InAppGlassScaffold(
            modifier = Modifier.fillMaxSize(),
            backdrop = {
                Image(
                    bitmap = heroImage,
                    contentDescription = "Liquid Glass Backdrop Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            },
            overlay = {
                if (!isAdvanced) {
                    // Centered horizontal 3D Liquid Glass capsule matching real launcher optics
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(204.dp)
                            .height(74.dp)
                            .inAppLiquidGlass(
                                shape = CircleShape,
                                tone = InAppGlassTone.Subtle,
                                accentColor = Color.White,
                                darkSurface = config.dark,
                                press = 0f,
                                config = config
                            )
                            .testTag("stage_pill_surface"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Square ☐
                            Canvas(Modifier.size(19.dp)) {
                                val st = 1.8.dp.toPx()
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.94f),
                                    topLeft = Offset(st / 2f, st / 2f),
                                    size = Size(size.width - st, size.height - st),
                                    cornerRadius = CornerRadius(2.5.dp.toPx()),
                                    style = Stroke(width = st)
                                )
                            }
                            // Circle ○
                            Canvas(Modifier.size(19.dp)) {
                                val st = 1.8.dp.toPx()
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.94f),
                                    radius = (size.minDimension - st) / 2f,
                                    style = Stroke(width = st)
                                )
                            }
                            // Triangle △
                            Canvas(Modifier.size(19.dp)) {
                                val st = 1.8.dp.toPx()
                                val tri = Path().apply {
                                    moveTo(size.width * 0.5f, st)
                                    lineTo(size.width - st, size.height - st)
                                    lineTo(st, size.height - st)
                                    close()
                                }
                                drawPath(
                                    path = tri,
                                    color = Color.White.copy(alpha = 0.94f),
                                    style = Stroke(width = st, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                } else {
                    StudioLiveStage4Surfaces(
                        selectedSlot = selectedSlot,
                        isLightBg = isLightBg,
                        showPixelAtAGlance = showPixelAtAGlance,
                        accentColor = accentColor,
                        configProvider = configProvider,
                        onPickSurface = onPickSurface,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }
            }
        )
    }
}

@Composable
private fun StudioLiveStage4Surfaces(
    selectedSlot: GlassSlot,
    isLightBg: Boolean,
    showPixelAtAGlance: Boolean,
    accentColor: Color,
    configProvider: (GlassSlot) -> LiquidGlassConfig,
    onPickSurface: (GlassSlot, StudioApplyScope) -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = if (isLightBg) Color(0xFF1C1C1E) else Color.White
    fun outlineIfSelected(slot: GlassSlot): Modifier = if (selectedSlot == slot) {
        Modifier.border(1.5.dp, accentColor, RoundedCornerShape(18.dp))
    } else Modifier

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showPixelAtAGlance) {
            val glanceCfg = configProvider(GlassSlot.Card)
            Row(
                modifier = Modifier
                    .inAppLiquidGlass(CircleShape, darkSurface = glanceCfg.dark, config = glanceCfg)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("stage_pixel_at_a_glance"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("At a Glance", color = accentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Fri • Clear 22°C", color = ink, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        val pillCfg = configProvider(GlassSlot.Pill)
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 36.dp)
                .inAppLiquidGlass(CircleShape, darkSurface = pillCfg.dark, config = pillCfg)
                .then(if (selectedSlot == GlassSlot.Pill) Modifier.border(1.5.dp, accentColor, CircleShape) else Modifier)
                .clickable { onPickSurface(GlassSlot.Pill, StudioApplyScope.Panels) }
                .padding(horizontal = 16.dp, vertical = 7.dp)
                .testTag("stage_pill_surface"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.Search, "Pill", tint = if (pillCfg.dark) Color.White else ink, modifier = Modifier.size(14.dp))
            Text("Search", color = if (pillCfg.dark) Color.White else ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val widgetCfg = configProvider(GlassSlot.Widget)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(78.dp)
                    .inAppLiquidGlass(RoundedCornerShape(18.dp), darkSurface = widgetCfg.dark, config = widgetCfg)
                    .then(outlineIfSelected(GlassSlot.Widget))
                    .clickable { onPickSurface(GlassSlot.Widget, StudioApplyScope.Widgets) }
                    .padding(10.dp)
                    .testTag("stage_widget_surface"),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("WIDGET", color = accentColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFFFFCC00), modifier = Modifier.size(14.dp))
                }
                Text("22° Sunny", color = if (widgetCfg.dark) Color.White else ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            val panelCfg = configProvider(GlassSlot.Panel)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(78.dp)
                    .inAppLiquidGlass(RoundedCornerShape(18.dp), darkSurface = panelCfg.dark, config = panelCfg)
                    .then(outlineIfSelected(GlassSlot.Panel))
                    .clickable { onPickSurface(GlassSlot.Panel, StudioApplyScope.Panels) }
                    .padding(10.dp)
                    .testTag("stage_folder_panel_surface"),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Folder, null, tint = accentColor, modifier = Modifier.size(14.dp))
                    Text("Folder", color = if (panelCfg.dark) Color.White else ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    repeat(4) { i ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(listOf(IosAppPalette.SystemBlue, IosAppPalette.SystemGreen, IosAppPalette.SystemIndigo, Color(0xFFFF2D55))[i]),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Apps, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }
        }

        val dockCfg = configProvider(GlassSlot.Dock)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .inAppLiquidGlass(RoundedCornerShape(22.dp), darkSurface = dockCfg.dark, config = dockCfg)
                .then(if (selectedSlot == GlassSlot.Dock) Modifier.border(1.5.dp, accentColor, RoundedCornerShape(22.dp)) else Modifier)
                .clickable { onPickSurface(GlassSlot.Dock, StudioApplyScope.Dock) }
                .padding(horizontal = 16.dp)
                .testTag("stage_dock_surface"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                Icons.Rounded.Call to IosAppPalette.SystemGreen,
                Icons.Rounded.Explore to IosAppPalette.SystemBlue,
                Icons.Rounded.MusicNote to Color(0xFFFF2D55),
                Icons.Rounded.Apps to IosAppPalette.SystemIndigo
            ).forEach { (ic, col) ->
                Box(
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(col),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(ic, null, tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun StudioStyleCarousel(
    selectedIndex: Int,
    accentColor: Color,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_style_carousel"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LiquidGlassPresets.studioCarousel9.forEachIndexed { idx, (name, cfg) ->
            val selected = idx == selectedIndex
            val cardAccent = if (idx == 1) IosAppPalette.PixelIris else VoidBlue
            val subtitle = if (idx == 1) "M3 Expressive" else "Void Water Glass"
            Row(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 54.dp)
                    .xosBouncyPress()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) cardAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                    .border(
                        width = if (selected) 1.6.dp else 0.8.dp,
                        color = if (selected) cardAccent else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("studio_preset_$idx"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                if (idx == 1) listOf(Color(0xFF6352C7), Color(0xFF9E8CFF))
                                else listOf(Color(0xFF007AFF), Color(0xFF5AC8FA))
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.48f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (cfg.blurDp < 10f) 0.45f else 0.28f))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        color = if (selected) cardAccent.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.56f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioControlsBody(
    ctx: Context,
    activeDraft: LiquidGlassConfig,
    draftSlots: MutableMap<GlassSlot, LiquidGlassConfig>,
    applyScope: StudioApplyScope,
    selectedSlot: GlassSlot,
    selectedPresetIndex: Int,
    glassIntensity: Float,
    accentColor: Color,
    profile: Int,
    stageBitmap: Bitmap?,
    stageLuminance: Float,
    advancedTab: StudioAdvancedTab,
    onSelectScope: (StudioApplyScope) -> Unit,
    onSelectSlot: (GlassSlot) -> Unit,
    onSelectAdvancedTab: (StudioAdvancedTab) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onUpdateDraft: ((LiquidGlassConfig) -> LiquidGlassConfig) -> Unit,
    onUpdateSlotConfig: (GlassSlot, LiquidGlassConfig) -> Unit,
    onSelectPresetIdx: (Int) -> Unit,
    onSelectProfile: (Int) -> Unit,
    onStatusToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Scope selection
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StudioApplyScope.entries.forEach { scopeOpt ->
                val sel = applyScope == scopeOpt
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 34.dp)
                        .clip(CircleShape)
                        .background(if (sel) accentColor else Color.White.copy(alpha = 0.08f))
                        .clickable { onSelectScope(scopeOpt) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("studio_scope_${scopeOpt.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(scopeOpt.label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Intensity + Optical sliders
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Intensity", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Text("${(glassIntensity * 100f).roundToInt()}%", color = accentColor, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            IosLiquidGlassSlider(
                value = glassIntensity,
                onValueChange = onIntensityChange,
                valueRange = 0.15f..1.0f,
                accentColor = accentColor,
                modifier = Modifier.fillMaxWidth().testTag("studio_slider_intensity")
            )
            StudioLargeSlider("Blur", "${activeDraft.blurDp.roundToInt()} dp", activeDraft.blurDp, 0f..32f, accentColor, "studio_slider_blur") { v ->
                onUpdateDraft { it.copy(blurDp = v) }
            }
            StudioLargeSlider("Glass Refraction", "${activeDraft.strengthDp.roundToInt()} px", activeDraft.strengthDp, 0f..40f, accentColor, "studio_slider_glass") { v ->
                onUpdateDraft { it.copy(strengthDp = v, bevelDp = (v * 0.75f + 4f).coerceIn(4f, 34f)) }
            }
            StudioLargeSlider("Tint", "${(activeDraft.tint.alpha * 100f).roundToInt()}%", activeDraft.tint.alpha, 0f..0.75f, accentColor, "studio_slider_tint") { v ->
                onUpdateDraft { it.copy(tint = it.tint.copy(alpha = v)) }
            }
            StudioLargeSlider("Shine", "${(activeDraft.rimAlpha * 100f).roundToInt()}%", activeDraft.rimAlpha, 0f..1.0f, accentColor, "studio_slider_shine") { v ->
                onUpdateDraft { it.copy(rimAlpha = v, specAlpha = (v * 0.58f).coerceIn(0f, 0.85f)) }
            }
        }

        // Sub-tabs: Material | Light | Per-Slot | Widgets | Looks & Export | Check
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioAdvancedTab.entries.forEach { t ->
                val active = t == advancedTab
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 34.dp)
                        .clip(CircleShape)
                        .background(if (active) Color.White else Color.White.copy(alpha = 0.08f))
                        .clickable { onSelectAdvancedTab(t) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(t.label, color = if (active) Color(0xFF1C1C1E) else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        when (advancedTab) {
            StudioAdvancedTab.Material -> StudioMaterialTab(
                config = activeDraft,
                selectedPresetIndex = selectedPresetIndex,
                onSelectPreset = { idx ->
                    onSelectPresetIdx(idx)
                    val base = LiquidGlassPresets.all[idx].second
                    onUpdateDraft { selectedSlot.defaultConfig(base) }
                },
                onUpdateConfig = { updated -> onUpdateDraft { updated } }
            )
            StudioAdvancedTab.Light -> StudioLightTab(
                config = activeDraft,
                onUpdateConfig = { updated -> onUpdateDraft { updated } }
            )
            StudioAdvancedTab.Slots -> StudioSlotsTab(
                selectedSlot = selectedSlot,
                onSelectSlot = onSelectSlot,
                draftSlots = draftSlots,
                appearanceMode = LiquidGlassManager.activeAppearanceMode,
                scheduleEnabled = LiquidGlassManager.dayNightScheduleEnabled,
                dayStartHour = LiquidGlassManager.dayStartHour,
                nightStartHour = LiquidGlassManager.nightStartHour,
                onChangeAppearanceMode = { m, sch, dh, nh ->
                    LiquidGlassManager.setAppearanceMode(ctx, m, sch, dh, nh)
                    GlassSlot.entries.forEach { s -> draftSlots[s] = GlassTheme.config(s) }
                    onStatusToast("Switched appearance look")
                },
                reduceTransparency = LiquidGlassManager.reduceTransparency,
                increaseContrast = LiquidGlassManager.increaseContrast,
                thinWhiteRim = LiquidGlassManager.thinWhiteRimEnabled,
                onToggleReduceTransparency = { LiquidGlassManager.updateAccessibility(ctx, reduceTransparencyEnabled = it) },
                onToggleIncreaseContrast = { LiquidGlassManager.updateAccessibility(ctx, increaseContrastEnabled = it) },
                onToggleThinWhiteRim = { LiquidGlassManager.updateThinWhiteRim(it, context = ctx) }
            )
            StudioAdvancedTab.Widgets -> StudioWidgetsTab(onStatusToast = onStatusToast)
            StudioAdvancedTab.Looks -> StudioPresetsTab(
                draftSlots = draftSlots,
                selectedSlot = selectedSlot,
                selectedPresetIndex = selectedPresetIndex,
                onSelectBuiltInPreset = { idx ->
                    onSelectPresetIdx(idx)
                    val base = LiquidGlassPresets.all[idx].second
                    GlassSlot.entries.forEach { s -> draftSlots[s] = s.defaultConfig(base) }
                    onStatusToast("Loaded ${LiquidGlassPresets.all[idx].first}")
                },
                onLoadLookSnapshot = { snap ->
                    GlassSlot.entries.forEach { s -> draftSlots[s] = snap.slots[s] ?: s.defaultConfig() }
                    onSelectPresetIdx(snap.presetIndex)
                    onSelectProfile(snap.perfProfile)
                },
                onLoadCustomPresetConfig = { cfg -> onUpdateSlotConfig(selectedSlot, cfg) },
                onStatusToast = onStatusToast
            )
            StudioAdvancedTab.Check -> StudioCheckTab(
                selectedSlot = selectedSlot,
                draftSlots = draftSlots,
                previewBackdropBitmap = stageBitmap,
                previewBackdropLuminance = stageLuminance,
                profile = profile,
                onSelectProfile = onSelectProfile,
                onUpdateSlotConfig = onUpdateSlotConfig,
                onStatusToast = onStatusToast
            )
        }
        Spacer(Modifier.height(74.dp))
    }
}

@Composable
private fun StudioLargeSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    tag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(valueText, color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        IosLiquidGlassSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            accentColor = accentColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag)
        )
    }
}
