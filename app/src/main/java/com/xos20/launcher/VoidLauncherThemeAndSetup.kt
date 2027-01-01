package com.xos20.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.liquidGlass
import com.xos20.launcher.sidekick.RigCharacterType
import com.xos20.launcher.sidekick.Sidekick3dRigCanvas
import com.xos20.launcher.sidekick.SidekickAnimClip
import com.xos20.launcher.sidekick.SidekickVoiceEngine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Curated Voidy Launcher visual theme palettes (replaces hardcoded Jarvis cyan on widgets!).
 * Defaults to Pearl (neutral silver-white Liquid Glass) so widgets look clean & flagship.
 */
enum class VoidWidgetPalette(
    val id: String,
    val label: String,
    val accentHex: Long,
    val accentLightBgHex: Long,
    val solidTopHex: Long,
    val solidBottomHex: Long,
    val rimHex: Long
) {
    PEARL(
        id = "pearl",
        label = "Pearl",
        accentHex = 0xFFF1F5F9,
        accentLightBgHex = 0xFF1E293B,
        solidTopHex = 0xFF20232B,
        solidBottomHex = 0xFF12141A,
        rimHex = 0xFFFFFFFF
    ),
    OBSIDIAN(
        id = "obsidian",
        label = "Obsidian",
        accentHex = 0xFFD4D4D8,
        accentLightBgHex = 0xFF18181B,
        solidTopHex = 0xFF1A1A1F,
        solidBottomHex = 0xFF0A0A0E,
        rimHex = 0xFFA1A1AA
    ),
    EMERALD(
        id = "emerald",
        label = "Emerald",
        accentHex = 0xFF34C759,
        accentLightBgHex = 0xFF0D9488,
        solidTopHex = 0xFF122820,
        solidBottomHex = 0xFF0A1713,
        rimHex = 0xFF6EE7B7
    ),
    SAKURA(
        id = "sakura",
        label = "Sakura",
        accentHex = 0xFFFF8AB3,
        accentLightBgHex = 0xFFBE185D,
        solidTopHex = 0xFF2B1722,
        solidBottomHex = 0xFF170C13,
        rimHex = 0xFFFBCFE8
    ),
    SUNSET(
        id = "sunset",
        label = "Sunset",
        accentHex = 0xFFFFAB5E,
        accentLightBgHex = 0xFFC2410C,
        solidTopHex = 0xFF2D1E15,
        solidBottomHex = 0xFF19100B,
        rimHex = 0xFFFED7AA
    ),
    INDIGO(
        id = "indigo",
        label = "Indigo",
        accentHex = 0xFFA5B4FC,
        accentLightBgHex = 0xFF4338CA,
        solidTopHex = 0xFF1A1C32,
        solidBottomHex = 0xFF0F1020,
        rimHex = 0xFFC7D2FE
    ),
    SKY(
        id = "sky",
        label = "Sky",
        accentHex = 0xFF7DD3FC,
        accentLightBgHex = 0xFF0369A1,
        solidTopHex = 0xFF132230,
        solidBottomHex = 0xFF0A141E,
        rimHex = 0xFFBAE6FD
    );

    val accent: Color get() = Color(accentHex)
    val accentOnLight: Color get() = Color(accentLightBgHex)
    val solidTop: Color get() = Color(solidTopHex)
    val solidBottom: Color get() = Color(solidBottomHex)
    val rim: Color get() = Color(rimHex)

    companion object {
        fun fromId(raw: String?): VoidWidgetPalette =
            entries.firstOrNull { it.id == raw } ?: PEARL
    }
}

/**
 * Global launcher widget surface mode chosen in Setup Studio.
 */
enum class VoidWidgetSurfaceMode(val id: String, val label: String, val subtitle: String) {
    LIQUID_GLASS("liquid_glass", "Liquid Glass", "Translucent blur + specular rim"),
    MINIMAL("minimal", "Minimal", "Airy ultra-clean floating cards"),
    SOLID("solid", "Solid", "Rich matte opaque themed surface");

    companion object {
        fun fromId(raw: String?): VoidWidgetSurfaceMode =
            entries.firstOrNull { it.id == raw } ?: LIQUID_GLASS
    }
}

/**
 * Persistent global store for Voidy Launcher aesthetic theme, first-launch setup,
 * and post-setup interactive Mora AI 3D guided tour.
 */
object VoidLauncherThemeStore {
    private const val PREF_NAME = "void_launcher_theme"
    private const val KEY_PALETTE = "widget_palette_id"
    private const val KEY_SURFACE = "widget_surface_mode"
    private const val KEY_SETUP_DONE = "void_setup_completed_v2"
    private const val KEY_GUIDE_DONE = "void_guide_completed_v1"

    var activePalette by mutableStateOf(VoidWidgetPalette.PEARL)
        private set
    var surfaceMode by mutableStateOf(VoidWidgetSurfaceMode.LIQUID_GLASS)
        private set
    var setupCompleted by mutableStateOf(false)
        private set
    var guideCompleted by mutableStateOf(false)
        private set
    var showSetupOverlay by mutableStateOf(false)
    var showLauncherGuide by mutableStateOf(false)
    var guideStepIndex by mutableIntStateOf(0)
    var version by mutableIntStateOf(0)
        private set

    private var loaded = false

    fun ensureLoaded(ctx: Context) {
        if (loaded) return
        val sp = ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        activePalette = VoidWidgetPalette.fromId(sp.getString(KEY_PALETTE, VoidWidgetPalette.PEARL.id))
        surfaceMode = VoidWidgetSurfaceMode.fromId(sp.getString(KEY_SURFACE, VoidWidgetSurfaceMode.LIQUID_GLASS.id))
        setupCompleted = sp.getBoolean(KEY_SETUP_DONE, false)
        guideCompleted = sp.getBoolean(KEY_GUIDE_DONE, false)
        // First launch automatically displays the Niagara-style Setup Screen!
        if (!setupCompleted) {
            showSetupOverlay = true
        }
        loaded = true
        version++
    }

    fun setPalette(ctx: Context, palette: VoidWidgetPalette) {
        activePalette = palette
        ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_PALETTE, palette.id).apply()
        version++
    }

    fun setSurfaceMode(ctx: Context, mode: VoidWidgetSurfaceMode) {
        surfaceMode = mode
        ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SURFACE, mode.id).apply()
        version++
    }

    fun markSetupComplete(ctx: Context) {
        setupCompleted = true
        showSetupOverlay = false
        ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SETUP_DONE, true).apply()
        version++
    }

    /** Called by "Let's Go" on the final Setup page — enters launcher and starts Mora 3D guide! */
    fun completeSetupAndStartGuide(ctx: Context) {
        setupCompleted = true
        showSetupOverlay = false
        guideStepIndex = 0
        showLauncherGuide = true
        ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SETUP_DONE, true)
            .putBoolean(KEY_GUIDE_DONE, false)
            .apply()
        version++
    }

    fun finishLauncherGuide(ctx: Context) {
        guideCompleted = true
        showLauncherGuide = false
        guideStepIndex = 0
        ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_GUIDE_DONE, true).apply()
        version++
    }

    fun openSetup() {
        showSetupOverlay = true
    }

    fun closeSetup() {
        showSetupOverlay = false
    }

    /** Helper for tests or replay from Settings. */
    fun resetForTest() {
        loaded = false
        setupCompleted = false
        guideCompleted = false
        showSetupOverlay = false
        showLauncherGuide = false
        guideStepIndex = 0
    }
}

/**
 * Niagara-Launcher-inspired First-Launch Setup Screen:
 * Stage 0: Full-screen serene greeting with live 3D GPU Mora AI + slide-up arrow gesture.
 * Stage 1: Left/Right swipeable HorizontalPager showcasing features with bottom Next button,
 *          turning into "Let's Go" on the final page which starts the main launcher + Mora 3D Guide!
 */
@Composable
fun VoidLiquidGlassSetupScreen(
    ui: Ui,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var showFeaturesPager by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
    var lastObservedPage by remember { mutableIntStateOf(0) }
    val palette = VoidLauncherThemeStore.activePalette
    val surfaceMode = VoidLauncherThemeStore.surfaceMode
    val nowTime = remember { SimpleDateFormat("h:mm", Locale.getDefault()).format(Date()) }
    val nowDate = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()) }
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..21 -> "Good Evening"
            else -> "Welcome"
        }
    }

    LaunchedEffect(Unit) {
        VoidLauncherThemeStore.ensureLoaded(ctx)
        SidekickAiStore.ensureLoaded(ctx)
    }

    LaunchedEffect(pagerState.currentPage, showFeaturesPager) {
        if (showFeaturesPager && pagerState.currentPage != lastObservedPage) {
            lastObservedPage = pagerState.currentPage
            MotionCatalog.performHaptic(view, HapticCue.Tick)
            VoidyUiSfx.play(ctx, VoidySfx.SWIPE)
        } else {
            lastObservedPage = pagerState.currentPage
        }
    }

    val accentColor by animateColorAsState(palette.accent, label = "setup_accent")
    var previewAnim by remember { mutableStateOf(SidekickAnimClip.WAVE) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0D14),
                        palette.solidTop.copy(alpha = 0.96f),
                        Color(0xFF05070B)
                    )
                )
            )
            .testTag("void_setup_screen")
    ) {
        // Ambient liquid glass aura orbs
        Box(
            modifier = Modifier
                .size(290.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(300.dp)
                .align(Alignment.BottomStart)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF2D55).copy(alpha = 0.14f), Color.Transparent)
                    )
                )
        )

        AnimatedContent(
            targetState = showFeaturesPager,
            transitionSpec = {
                if (targetState) {
                    (slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(340))) togetherWith
                        (slideOutVertically(tween(360, easing = FastOutSlowInEasing)) { -it / 3 } + fadeOut(tween(240)))
                } else {
                    (slideInVertically(tween(380)) { -it / 3 } + fadeIn(tween(280))) togetherWith
                        (slideOutVertically(tween(340)) { it / 2 } + fadeOut(tween(220)))
                }
            },
            label = "niagara_setup_stage"
        ) { inFeatures ->
            if (!inFeatures) {
                // =========================================================
                // STAGE 0: NIAGARA LAUNCHER GREETING + SLIDE-UP ARROW
                // =========================================================
                var dragOffsetY by remember { mutableFloatStateOf(0f) }
                val infinite = rememberInfiniteTransition(label = "arrow_bounce")
                val arrowBob by infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = -14f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(950, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "arrow_bob_y"
                )
                val progress = (-dragOffsetY / 180f).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetY < -110f) {
                                        MotionCatalog.performHaptic(view, HapticCue.Confirm)
                                        VoidyUiSfx.play(ctx, VoidySfx.WHOOSH)
                                        showFeaturesPager = true
                                    }
                                    dragOffsetY = 0f
                                },
                                onDragCancel = { dragOffsetY = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    dragOffsetY = (dragOffsetY + dragAmount).coerceIn(-260f, 40f)
                                }
                            )
                        }
                        .testTag("niagara_greeting_stage")
                ) {
                    // Subtle top-right close only if user already completed setup before (replaying from Settings)
                    if (VoidLauncherThemeStore.setupCompleted) {
                        IconButton(
                            onClick = { onDismiss() },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .testTag("void_setup_close")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close setup", tint = Color.White.copy(0.75f))
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset { IntOffset(0, (dragOffsetY * 0.45f).roundToInt()) }
                            .alpha(1f - progress * 0.35f)
                            .padding(horizontal = 28.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Spacer(Modifier.height(16.dp))

                        // Center Minimal Niagara Greeting + Real 3D GPU Mora AI Welcome!
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = greeting,
                                color = accentColor.copy(alpha = 0.85f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.6.sp
                            )
                            Text(
                                text = "Voidy OS",
                                color = Color.White,
                                fontSize = 44.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-1.2).sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Minimal speed. Liquid Glass.\nYour live 3D companion is ready.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 14.5.sp,
                                lineHeight = 22.sp,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(6.dp))

                            // Real High-Poly GPU 3D Mora AI waving hello (ZERO images!)
                            Box(
                                modifier = Modifier
                                    .size(width = 210.dp, height = 250.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Sidekick3dRigCanvas(
                                    character = RigCharacterType.MORA_ANIME_3D,
                                    animClip = SidekickAnimClip.IDLE,
                                    moraSkin = SidekickAiStore.moraSkin,
                                    accentColor = Color(0xFFFF2D55),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Niagara Slide-Up Arrow Affordance
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .padding(bottom = 18.dp)
                                .offset { IntOffset(0, arrowBob.roundToInt()) }
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    MotionCatalog.performHaptic(view, HapticCue.Confirm)
                                    VoidyUiSfx.play(ctx, VoidySfx.WHOOSH)
                                    showFeaturesPager = true
                                }
                                .testTag("niagara_slide_up_arrow")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(1.2.dp, Color.White.copy(alpha = 0.42f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Swipe up to continue",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = "Slide up to begin",
                                color = Color.White.copy(alpha = 0.76f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.4.sp
                            )
                        }
                    }
                }
            } else {
                // =========================================================
                // STAGE 1: SWIPEABLE FEATURE PAGES + NEXT / LET'S GO
                // =========================================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = accentColor, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Voidy OS Features",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (VoidLauncherThemeStore.setupCompleted) {
                            IconButton(
                                onClick = { onDismiss() },
                                modifier = Modifier.testTag("void_setup_close")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close setup", tint = Color.White.copy(0.82f))
                            }
                        } else {
                            Spacer(Modifier.width(48.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Left / Right swipeable Feature Showcase Pager
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("void_setup_pager")
                    ) { page ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            when (page) {
                                // Page 0: Widget Theme Palette
                                0 -> {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = 420.dp)
                                            .fillMaxWidth()
                                            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(32.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(32.dp))
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Icon(Icons.Rounded.Palette, null, tint = accentColor, modifier = Modifier.size(30.dp))
                                        Text(
                                            text = "Choose Widget Theme",
                                            color = Color.White,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Swipe left or tap Next to explore Voidy OS. Pick a clean aesthetic color for all widgets.",
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 12.5.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        SetupLiveWidgetPreview(nowTime, nowDate, palette, surfaceMode)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            VoidWidgetPalette.entries.forEach { option ->
                                                val selected = option == palette
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(if (selected) Color.White.copy(0.16f) else Color.White.copy(0.05f))
                                                        .border(
                                                            width = if (selected) 1.5.dp else 0.7.dp,
                                                            color = if (selected) option.accent else Color.White.copy(0.18f),
                                                            shape = RoundedCornerShape(16.dp)
                                                        )
                                                        .clickable {
                                                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                                                            VoidyUiSfx.play(ctx, VoidySfx.POP)
                                                            VoidLauncherThemeStore.setPalette(ctx, option)
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                                        .testTag("setup_palette_${option.id}")
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                            .background(option.accent)
                                                            .border(1.dp, Color.White.copy(0.55f), CircleShape),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (selected) {
                                                            Icon(
                                                                Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = if (option == VoidWidgetPalette.PEARL || option == VoidWidgetPalette.OBSIDIAN) Color(0xFF0F172A) else Color.White,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.height(5.dp))
                                                    Text(
                                                        text = option.label,
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Page 1: Widget Material Style
                                1 -> {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = 420.dp)
                                            .fillMaxWidth()
                                            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(32.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(32.dp))
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.Widgets, null, tint = accentColor, modifier = Modifier.size(30.dp))
                                        Text(
                                            text = "Widget Material Style",
                                            color = Color.White,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        SetupLiveWidgetPreview(nowTime, nowDate, palette, surfaceMode)
                                        VoidWidgetSurfaceMode.entries.forEach { mode ->
                                            val selected = mode == surfaceMode
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(if (selected) accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f))
                                                    .border(
                                                        width = if (selected) 1.4.dp else 0.8.dp,
                                                        color = if (selected) accentColor else Color.White.copy(0.18f),
                                                        shape = RoundedCornerShape(18.dp)
                                                    )
                                                    .clickable {
                                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                                        VoidyUiSfx.play(ctx, VoidySfx.POP)
                                                        VoidLauncherThemeStore.setSurfaceMode(ctx, mode)
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                                    .testTag("setup_surface_${mode.id}"),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(mode.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                                    Text(mode.subtitle, color = Color.White.copy(0.68f), fontSize = 11.5.sp)
                                                }
                                                if (selected) {
                                                    Icon(Icons.Rounded.Check, null, tint = accentColor, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                    }
                                }

                                // Page 2: OriginOS 6 Control Centre Showcase
                                2 -> {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = 420.dp)
                                            .fillMaxWidth()
                                            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(32.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(32.dp))
                                            .padding(22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.Speed, null, tint = accentColor, modifier = Modifier.size(30.dp))
                                        Text(
                                            text = "OriginOS 6 Control Centre",
                                            color = Color.White,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Swipe down from the top-right corner for frosted glass Wi-Fi, brightness, volume, media & flashlight with a live in-panel status bar.",
                                            color = Color.White.copy(alpha = 0.74f),
                                            fontSize = 12.8.sp,
                                            lineHeight = 19.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SetupFeatureChip(Icons.Rounded.Wifi, "Quick Tiles", accentColor)
                                            SetupFeatureChip(Icons.Rounded.FlashlightOn, "Real Controls", accentColor)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SetupFeatureChip(Icons.Rounded.Speed, "144 Hz Target", accentColor)
                                            SetupFeatureChip(Icons.Rounded.Notifications, "Live Status Bar", accentColor)
                                        }
                                    }
                                }

                                // Page 3: Real-Time 3D Companion Picker (Zero Images!)
                                3 -> {
                                    val selectedAv = SidekickAiStore.selectedAvatar
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = 420.dp)
                                            .fillMaxWidth()
                                            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(32.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(32.dp))
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "Your 3D Companion",
                                            color = Color.White,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Real-time 3D Mora AI & Roblox characters with live lip-sync voice guidance.",
                                            color = Color.White.copy(0.70f),
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(195.dp)
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(Color.Black.copy(alpha = 0.30f))
                                                .border(1.dp, Color.White.copy(0.18f), RoundedCornerShape(22.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Sidekick3dRigCanvas(
                                                character = if (selectedAv == SidekickAvatar.ROBLOX_AVATAR) RigCharacterType.ROBLOX_R15_3D else RigCharacterType.MORA_ANIME_3D,
                                                animClip = previewAnim,
                                                moraSkin = SidekickAiStore.moraSkin,
                                                accentColor = selectedAv.accentColor,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(SidekickAnimClip.WAVE, SidekickAnimClip.DANCE, SidekickAnimClip.SIT_DOCK, SidekickAnimClip.SPIN).forEach { clip ->
                                                val isOn = previewAnim == clip
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(if (isOn) accentColor.copy(0.26f) else Color.White.copy(0.08f))
                                                        .border(0.8.dp, if (isOn) accentColor else Color.White.copy(0.18f), CircleShape)
                                                        .clickable {
                                                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                                                            VoidyUiSfx.play(ctx, VoidySfx.TICK)
                                                            previewAnim = clip
                                                        }
                                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(clip.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            listOf(SidekickAvatar.ANIME_3D_GIRL, SidekickAvatar.ROBLOX_AVATAR).forEach { av ->
                                                val picked = selectedAv == av && SidekickAiStore.triggerMode != SidekickTriggerMode.OFF
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(if (picked) av.accentColor.copy(0.26f) else Color.White.copy(0.07f))
                                                        .border(1.2.dp, if (picked) av.accentColor else Color.White.copy(0.18f), RoundedCornerShape(16.dp))
                                                        .clickable {
                                                            MotionCatalog.performHaptic(view, HapticCue.Confirm)
                                                            VoidyUiSfx.play(ctx, VoidySfx.POP)
                                                            SidekickAiStore.selectAvatar(ctx, av)
                                                            SidekickAiStore.setTriggerMode(ctx, SidekickTriggerMode.ALWAYS)
                                                        }
                                                        .padding(vertical = 12.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(av.displayName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }

                                // Page 4: Final Ready Page -> "Let's Go"
                                else -> {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = 420.dp)
                                            .fillMaxWidth()
                                            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(32.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(32.dp))
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Tune, null, tint = accentColor, modifier = Modifier.size(30.dp))
                                        Text(
                                            text = "You're All Set",
                                            color = Color.White,
                                            fontSize = 23.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Tap Let's Go to launch Voidy OS and let Mora AI guide you through every gesture.",
                                            color = Color.White.copy(0.74f),
                                            fontSize = 12.5.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        SetupToggleRow(
                                            title = "High Refresh Target (144 Hz)",
                                            subtitle = "Requests fastest smooth panel mode",
                                            checked = ui.cfg.refreshRate.v == 4,
                                            accent = accentColor,
                                            onCheckedChange = { on -> ui.cfg.refreshRate.set(if (on) 4 else 0) }
                                        )
                                        SetupToggleRow(
                                            title = "Default Non-Tinted Icons",
                                            subtitle = "Keep original colorful app icons",
                                            checked = ui.cfg.iconStyle.v == 0,
                                            accent = accentColor,
                                            onCheckedChange = { on -> ui.cfg.iconStyle.set(if (on) 0 else 1) }
                                        )
                                        SetupActionPill(
                                            icon = Icons.Rounded.Home,
                                            label = "Set as Default Home App",
                                            accent = accentColor
                                        ) {
                                            runCatching {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                    val rm = ctx.getSystemService(RoleManager::class.java)
                                                    if (rm?.isRoleAvailable(RoleManager.ROLE_HOME) == true) {
                                                        ctx.startActivity(rm.createRequestRoleIntent(RoleManager.ROLE_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                        return@runCatching
                                                    }
                                                }
                                                ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }.onFailure {
                                                Toast.makeText(ctx, "Open Settings > Apps > Default Home", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        SetupActionPill(
                                            icon = Icons.Rounded.Notifications,
                                            label = "Notification Access (Optional)",
                                            accent = accentColor
                                        ) {
                                            Sys.open(ctx, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Animated capsule page indicator dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(5) { idx ->
                            val active = pagerState.currentPage == idx
                            val dotW by animateDpAsState(
                                targetValue = if (active) 24.dp else 7.dp,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                label = "setup_dot_w"
                            )
                            Box(
                                modifier = Modifier
                                    .height(7.dp)
                                    .width(dotW)
                                    .clip(CircleShape)
                                    .background(if (active) accentColor else Color.White.copy(alpha = 0.28f))
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Bottom Back + Next / Let's Go buttons
                    Row(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable {
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    VoidyUiSfx.play(ctx, VoidySfx.TICK)
                                    if (pagerState.currentPage > 0) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    } else {
                                        showFeaturesPager = false
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Back", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }

                        val isLast = pagerState.currentPage == 4
                        val btnBg = if (isLast) accentColor else Color.White.copy(alpha = 0.94f)
                        val btnFg = if (isLast && palette != VoidWidgetPalette.PEARL && palette != VoidWidgetPalette.OBSIDIAN) Color.White else Color(0xFF0F172A)

                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(btnBg)
                                .clickable {
                                    if (isLast) {
                                        MotionCatalog.performHaptic(view, HapticCue.Confirm)
                                        VoidyUiSfx.play(ctx, VoidySfx.SUCCESS)
                                        VoidLauncherThemeStore.completeSetupAndStartGuide(ctx)
                                        onDismiss()
                                    } else {
                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                        VoidyUiSfx.play(ctx, VoidySfx.POP)
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    }
                                }
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                                .testTag(if (isLast) "void_setup_lets_go" else "void_setup_next"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isLast) "Let's Go" else "Next",
                                color = btnFg,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                if (isLast) Icons.Rounded.AutoAwesome else Icons.AutoMirrored.Rounded.ArrowForward,
                                null,
                                tint = btnFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class MoraGuideStep(
    val title: String,
    val message: String,
    val speech: String,
    val anim: SidekickAnimClip,
    val spotlight: GuideSpotlight
)

private enum class GuideSpotlight {
    CENTER,
    TOP_RIGHT,
    TOP_LEFT,
    BOTTOM_DOCK,
    SIDEKICK_AND_SETTINGS
}

private val MORA_GUIDE_STEPS = listOf(
    MoraGuideStep(
        title = "Welcome to Voidy OS!",
        message = "Hi, I'm Mora! Let me give you a quick 30-second tour of your new launcher.",
        speech = "Hi! I am Mora. Let me give you a quick tour of Voidy OS.",
        anim = SidekickAnimClip.WAVE,
        spotlight = GuideSpotlight.CENTER
    ),
    MoraGuideStep(
        title = "OriginOS 6 Control Centre",
        message = "Swipe down from the top-right corner for frosted glass Wi-Fi, volume, brightness, media & flashlight controls.",
        speech = "Swipe down from the top right corner to open the Control Centre.",
        anim = SidekickAnimClip.TALK,
        spotlight = GuideSpotlight.TOP_RIGHT
    ),
    MoraGuideStep(
        title = "Notifications Panel",
        message = "Swipe down from the top-left corner anytime to view notifications, messages & quick alerts.",
        speech = "Swipe down from the top left to check your notifications.",
        anim = SidekickAnimClip.TALK,
        spotlight = GuideSpotlight.TOP_LEFT
    ),
    MoraGuideStep(
        title = "144 Hz App Drawer",
        message = "Swipe up from the bottom dock to open your ultra-smooth app drawer and instant search.",
        speech = "Swipe up from the bottom to open all your apps.",
        anim = SidekickAnimClip.JUMP,
        spotlight = GuideSpotlight.BOTTOM_DOCK
    ),
    MoraGuideStep(
        title = "Talk Anytime & Customize",
        message = "Tap your 3D Sidekick to chat with live voice! Open Settings → Void Setup Studio to restyle Liquid Glass themes anytime.",
        speech = "Tap me anytime to talk! You are all set. Enjoy Voidy OS!",
        anim = SidekickAnimClip.DANCE,
        spotlight = GuideSpotlight.SIDEKICK_AND_SETTINGS
    )
)

/**
 * Interactive Launcher Guided Tour starring REAL GPU 3D Mora AI (zero images!)
 * Launches automatically right after tapping "Let's Go" on the Setup Screen.
 */
@Composable
fun MoraInteractiveGuideOverlay(
    onFinish: () -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val stepIdx = VoidLauncherThemeStore.guideStepIndex.coerceIn(0, MORA_GUIDE_STEPS.lastIndex)
    val step = MORA_GUIDE_STEPS[stepIdx]
    val isLast = stepIdx == MORA_GUIDE_STEPS.lastIndex
    val isSpeaking = SidekickVoiceEngine.isSpeaking
    val mouthOpen = SidekickVoiceEngine.mouthOpen
    val mouthViseme = SidekickVoiceEngine.mouthViseme

    val infinite = rememberInfiniteTransition(label = "guide_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "guide_ring_pulse"
    )
    val bounce by infinite.animateFloat(
        initialValue = -6f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "guide_arrow_bounce"
    )

    // Speak each guide step aloud with live 3D mouth lip-sync!
    LaunchedEffect(stepIdx) {
        runCatching {
            SidekickVoiceEngine.speak(ctx, step.speech)
        }
    }

    val cardOnTop = step.spotlight == GuideSpotlight.BOTTOM_DOCK

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .testTag("mora_guide_overlay")
    ) {
        // Spotlight pulsing ring + directional arrow pointing directly at the launcher gesture!
        Canvas(modifier = Modifier.fillMaxSize()) {
            val target = when (step.spotlight) {
                GuideSpotlight.TOP_RIGHT -> Offset(size.width * 0.84f, size.height * 0.08f)
                GuideSpotlight.TOP_LEFT -> Offset(size.width * 0.16f, size.height * 0.08f)
                GuideSpotlight.BOTTOM_DOCK -> Offset(size.width * 0.5f, size.height * 0.90f)
                GuideSpotlight.SIDEKICK_AND_SETTINGS -> Offset(size.width * 0.82f, size.height * 0.72f)
                GuideSpotlight.CENTER -> Offset(size.width * 0.5f, size.height * 0.42f)
            }
            if (step.spotlight != GuideSpotlight.CENTER) {
                drawCircle(
                    color = Color(0xFFFF2D55).copy(alpha = 0.22f),
                    radius = 58.dp.toPx() * pulse,
                    center = target
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.86f),
                    radius = 40.dp.toPx() * pulse,
                    center = target,
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }
        }

        // Directional bouncing chevron icon at spotlight
        when (step.spotlight) {
            GuideSpotlight.TOP_RIGHT -> Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Swipe down top right",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(end = 44.dp, top = 28.dp)
                    .offset { IntOffset(0, bounce.roundToInt()) }
                    .size(40.dp)
            )
            GuideSpotlight.TOP_LEFT -> Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Swipe down top left",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .safeDrawingPadding()
                    .padding(start = 44.dp, top = 28.dp)
                    .offset { IntOffset(0, bounce.roundToInt()) }
                    .size(40.dp)
            )
            GuideSpotlight.BOTTOM_DOCK -> Icon(
                Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Swipe up from bottom",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = 56.dp)
                    .offset { IntOffset(0, (-bounce).roundToInt()) }
                    .size(44.dp)
            )
            else -> Unit
        }

        // Live 3D GPU Mora AI Guide + Frosted Speech Card
        Column(
            modifier = Modifier
                .align(if (cardOnTop) Alignment.TopCenter else Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 22.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Mora 3D GPU Character standing cleanly right beside/above the guide card!
            Box(
                modifier = Modifier
                    .size(width = 185.dp, height = 210.dp),
                contentAlignment = Alignment.Center
            ) {
                Sidekick3dRigCanvas(
                    character = RigCharacterType.MORA_ANIME_3D,
                    animClip = if (isSpeaking) SidekickAnimClip.TALK else step.anim,
                    moraSkin = SidekickAiStore.moraSkin,
                    isSpeaking = isSpeaking,
                    mouthOpen = mouthOpen,
                    mouthViseme = mouthViseme,
                    accentColor = Color(0xFFFF2D55),
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(Glass.XosFrosted, RoundedCornerShape(28.dp))
                    .border(1.1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(28.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MORA GUIDE • ${stepIdx + 1}/${MORA_GUIDE_STEPS.size}",
                        color = Color(0xFFFF6B8B),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Skip",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                VoidyUiSfx.play(ctx, VoidySfx.TICK)
                                runCatching { SidekickVoiceEngine.stopAll() }
                                VoidLauncherThemeStore.finishLauncherGuide(ctx)
                                onFinish()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("mora_guide_skip")
                    )
                }

                Text(
                    text = step.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = step.message,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (stepIdx > 0) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    VoidyUiSfx.play(ctx, VoidySfx.TICK)
                                    VoidLauncherThemeStore.guideStepIndex = stepIdx - 1
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Back", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Spacer(Modifier.width(64.dp))
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color(0xFFFF2D55))
                            .clickable {
                                if (isLast) {
                                    MotionCatalog.performHaptic(view, HapticCue.Confirm)
                                    VoidyUiSfx.play(ctx, VoidySfx.CHIME)
                                    runCatching { SidekickVoiceEngine.stopAll() }
                                    VoidLauncherThemeStore.finishLauncherGuide(ctx)
                                    onFinish()
                                } else {
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    VoidyUiSfx.play(ctx, VoidySfx.POP)
                                    VoidLauncherThemeStore.guideStepIndex = stepIdx + 1
                                }
                            }
                            .padding(horizontal = 22.dp, vertical = 10.dp)
                            .testTag(if (isLast) "mora_guide_done" else "mora_guide_next"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isLast) "Got It!" else "Next",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupLiveWidgetPreview(
    timeText: String,
    dateText: String,
    palette: VoidWidgetPalette,
    surfaceMode: VoidWidgetSurfaceMode
) {
    val bgBrush = when (surfaceMode) {
        VoidWidgetSurfaceMode.SOLID -> Brush.verticalGradient(listOf(palette.solidTop, palette.solidBottom))
        VoidWidgetSurfaceMode.MINIMAL -> Brush.verticalGradient(listOf(Color.White.copy(0.06f), Color.White.copy(0.02f)))
        VoidWidgetSurfaceMode.LIQUID_GLASS -> Brush.verticalGradient(listOf(Color.White.copy(0.20f), palette.solidTop.copy(0.32f)))
    }
    val borderColor = when (surfaceMode) {
        VoidWidgetSurfaceMode.MINIMAL -> palette.rim.copy(alpha = 0.22f)
        else -> palette.rim.copy(alpha = 0.48f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1.2f)
                .clip(RoundedCornerShape(22.dp))
                .background(bgBrush)
                .border(1.dp, borderColor, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = timeText,
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif
            )
            Text(
                text = dateText,
                color = palette.accent.copy(alpha = 0.90f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Column(
            modifier = Modifier
                .weight(0.8f)
                .clip(RoundedCornerShape(22.dp))
                .background(bgBrush)
                .border(1.dp, borderColor, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("THEME", color = palette.accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(palette.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(surfaceMode.label, color = Color.White.copy(0.72f), fontSize = 10.5.sp)
        }
    }
}

@Composable
private fun SetupFeatureChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, accent: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.8.dp, accent.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(14.dp))
        Text(text, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SetupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.66f), fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent.copy(alpha = 0.72f)
            )
        )
    }
}

@Composable
private fun SetupActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.8.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
