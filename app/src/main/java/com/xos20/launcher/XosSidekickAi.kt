package com.xos20.launcher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.xos20.launcher.jarvis.JarvisOrb
import com.xos20.launcher.jarvis.JarvisOrbMotionState
import com.xos20.launcher.jarvis.JarvisWakeMatcher
import com.xos20.launcher.jarvis.JarvisWakeWordService
import com.xos20.launcher.jarvis.SidekickWakeEventBus
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.liquidGlass
import com.xos20.launcher.sidekick.MoraSkin
import com.xos20.launcher.sidekick.RigCharacterType
import com.xos20.launcher.sidekick.Sidekick3dRigCanvas
import com.xos20.launcher.sidekick.SidekickAnimCatalog
import com.xos20.launcher.sidekick.SidekickAnimCategory
import com.xos20.launcher.sidekick.SidekickAnimClip
import com.xos20.launcher.sidekick.SidekickVoiceEngine
import com.xos20.launcher.sidekick.computeClampedPopupPosition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Trigger mode controlling when the Desktop Mate AI companion appears on screen.
 */
enum class SidekickTriggerMode(val id: String, val label: String, val subtitle: String) {
    OFF("off", "Off", "Hidden"),
    ALWAYS("always", "Always On", "Lives on dock like Desktop Mate"),
    WAKE_WORD("wake_word", "Wake Word", "Say \"Hey Mora\" or \"Hey Jarvis\""),
    HOLD_SEARCH("hold_search", "Hold Search", "Long-press Search pill to summon");

    companion object {
        fun fromId(raw: String?): SidekickTriggerMode =
            entries.firstOrNull { it.id == raw } ?: ALWAYS
    }
}

/**
 * Pose override for 3D Mora Desktop Mate companion.
 */
enum class SidekickPose(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    IDLE("idle", "Idle"),
    WALK("walk", "Walk"),
    RUN("run", "Run"),
    SIT_DOCK("sit_dock", "Sit Dock"),
    DANCE("dance", "Dance"),
    WAVE("wave", "Wave"),
    SPIN("spin", "360°"),
    CHARGE_CHIBI("charge_chibi", "⚡ Chibi");

    companion object {
        fun fromId(raw: String?): SidekickPose =
            entries.firstOrNull { it.id == raw } ?: AUTO
    }
}

/**
 * Redmagic 3D Desktop Mate AI sidekick avatar catalog.
 * Default is Mora with full 3D pose pack (Idle, Walk, Sit-on-Dock dangling legs,
 * and 2-frame Running Chibi when charging).
 */
enum class SidekickAvatar(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val frontDrawableRes: Int?,
    val backDrawableRes: Int? = null,
    val sideDrawableRes: Int? = null,
    val fullBodyDrawableRes: Int? = null,
    val walkDrawableRes: Int? = null,
    val sitDrawableRes: Int? = null,
    val chibiChargeFrameA: Int? = null,
    val chibiChargeFrameB: Int? = null,
    val happyDrawableRes: Int? = null,
    val portraitDrawableRes: Int? = null,
    val accentColor: Color
) {
    ANIME_3D_GIRL(
        id = "anime_3d_girl",
        displayName = "Mora",
        subtitle = "3D CGI Companion",
        frontDrawableRes = R.drawable.img_mora_3d_idle,
        backDrawableRes = R.drawable.img_mora_3d_back,
        sideDrawableRes = R.drawable.img_mora_3d_walk,
        fullBodyDrawableRes = R.drawable.img_mora_3d_idle,
        walkDrawableRes = R.drawable.img_mora_3d_walk,
        sitDrawableRes = R.drawable.img_mora_3d_sit,
        chibiChargeFrameA = R.drawable.img_mora_chibi_run_a,
        chibiChargeFrameB = R.drawable.img_mora_chibi_run_b,
        happyDrawableRes = R.drawable.img_mora_3d_talk,
        portraitDrawableRes = R.drawable.img_mora_portrait,
        accentColor = Color(0xFFFF2D55)
    ),
    ROBLOX_AVATAR(
        id = "roblox_avatar",
        displayName = "Roblox Avatar",
        subtitle = "3D CGI 360° Avatar",
        frontDrawableRes = R.drawable.img_roblox_3d_idle,
        backDrawableRes = R.drawable.img_roblox_3d_back,
        sideDrawableRes = R.drawable.img_roblox_3d_walk,
        fullBodyDrawableRes = R.drawable.img_roblox_3d_idle,
        walkDrawableRes = R.drawable.img_roblox_3d_walk,
        sitDrawableRes = R.drawable.img_roblox_3d_idle,
        chibiChargeFrameA = R.drawable.img_roblox_3d_walk,
        chibiChargeFrameB = R.drawable.img_roblox_3d_idle,
        happyDrawableRes = R.drawable.img_roblox_3d_wave,
        portraitDrawableRes = R.drawable.img_roblox_3d_idle,
        accentColor = Color(0xFF38BDF8)
    ),
    CYBER_ORB(
        id = "cyber_orb",
        displayName = "Jarvis Orb",
        subtitle = "3D Particle Core",
        frontDrawableRes = null,
        backDrawableRes = null,
        accentColor = Color(0xFF00E5FF)
    );

    val hasBackView: Boolean get() = backDrawableRes != null
    val hasMultiAngle: Boolean get() = sideDrawableRes != null && backDrawableRes != null
    val has3dPoses: Boolean get() = walkDrawableRes != null && sitDrawableRes != null && chibiChargeFrameA != null

    fun drawableForSpin(spinIndex: Int, happy: Boolean = false): Int? {
        if (happy && happyDrawableRes != null) return happyDrawableRes
        if (hasMultiAngle) {
            return when (spinIndex.mod(3)) {
                1 -> sideDrawableRes
                2 -> backDrawableRes
                else -> frontDrawableRes
            }
        }
        return frontDrawableRes
    }

    companion object {
        fun fromId(raw: String?): SidekickAvatar =
            entries.firstOrNull { it.id == raw } ?: ANIME_3D_GIRL
    }
}

enum class SidekickMood(val label: String, val lines: List<String>) {
    IDLE(
        label = "Ready",
        lines = listOf(
            "Hey! I'm right here on your dock.",
            "Thermals cool. Ready when you are!",
            "Pat me, drag me, or make me sit!"
        )
    ),
    BOOST(
        label = "Rise Mode",
        lines = listOf(
            "Peak performance engaged!",
            "Frame lock ready. Go dominate!",
            "RAM flushed — zero distractions."
        )
    ),
    VICTORY(
        label = "Happy",
        lines = listOf(
            "Hehe! That tickles~",
            "MVP energy detected!",
            "Yay! Let's keep winning!"
        )
    ),
    LISTENING(
        label = "Listening",
        lines = listOf(
            "I heard you! What's the play?",
            "Voice link active — speak now.",
            "Listening closely, tell me!"
        )
    ),
    CHARGING(
        label = "Charging",
        lines = listOf(
            "Turbo charging! Zoom zoom ⚡",
            "Powering up at full speed!",
            "Battery energy incoming~"
        )
    ),
    ALERT(
        label = "Alert",
        lines = listOf(
            "Battery getting low — plug me in!",
            "Heavy background load cleared.",
            "DND armed for focus."
        )
    )
}

/**
 * Persistent preferences & reactive state store for 3D Desktop Mate Sidekick AI.
 */
object SidekickAiStore {
    private const val PREFS_NAME = "xos_sidekick_ai"
    private const val KEY_AVATAR = "selected_avatar"
    private const val KEY_ENABLED = "floating_enabled"
    private const val KEY_TRIGGER_MODE = "trigger_mode"
    private const val KEY_POSE = "forced_pose"
    private const val KEY_SHOW_IN_ARENA = "show_in_arena"
    private const val KEY_AUTO_REACT = "auto_react"
    private const val KEY_PATROL_ENABLED = "patrol_enabled"
    private const val KEY_SIZE_DP = "companion_size_dp"
    private const val KEY_OFFSET_X = "bubble_offset_x"
    private const val KEY_OFFSET_Y = "bubble_offset_y"
    private const val KEY_MORA_SKIN = "mora_skin"
    private const val KEY_ANIM_DEF_ID = "active_anim_def_id"
    private const val KEY_JIGGLE_ENABLED = "jiggle_enabled"

    var selectedAvatar by mutableStateOf(SidekickAvatar.ANIME_3D_GIRL)
        private set
    var triggerMode by mutableStateOf(SidekickTriggerMode.ALWAYS)
        private set
    var selectedPose by mutableStateOf(SidekickPose.AUTO)
        private set
    var floatingEnabled by mutableStateOf(true)
        private set
    var showInArena by mutableStateOf(true)
        private set
    var autoReact by mutableStateOf(true)
        private set
    var patrolEnabled by mutableStateOf(true)
        private set
    var companionSizeDp by mutableFloatStateOf(138f)
        private set
    var currentMood by mutableStateOf(SidekickMood.IDLE)
        private set
    var speechLine by mutableStateOf<String?>(null)
        private set
    var bubbleOffsetX by mutableFloatStateOf(0f)
        private set
    var bubbleOffsetY by mutableFloatStateOf(0f)
        private set
    var flippedToBack by mutableStateOf(false)
        private set
    var robloxSpinIndex by mutableIntStateOf(0)
        private set
    var summonedTemporarily by mutableStateOf(false)
        private set
    var happyPulseTick by mutableLongStateOf(0L)
        private set
    var tempAnimClip by mutableStateOf<SidekickAnimClip?>(null)
        private set
    var tempAnimUntilMs by mutableLongStateOf(0L)
        private set
    var customYawDeg by mutableFloatStateOf(0f)
        private set
    var moraSkin by mutableStateOf(MoraSkin.SILVER_WUTHERING)
        private set
    var activeAnimDefId by mutableStateOf<String?>(null)
        private set
    var jiggleEnabled by mutableStateOf(true)
        private set
    var jigglePulseSeq by mutableIntStateOf(0)
        private set
    var isDeviceCharging by mutableStateOf(false)
    var batteryPercent by mutableIntStateOf(100)
    var wakeWordListening by mutableStateOf(false)
    var lastHeardWakePhrase by mutableStateOf<String?>(null)
    var showStudioDialog by mutableStateOf(false)
    var version by mutableIntStateOf(0)
        private set

    val isCompanionVisible: Boolean
        get() = when (triggerMode) {
            SidekickTriggerMode.OFF -> false
            SidekickTriggerMode.ALWAYS -> true
            SidekickTriggerMode.WAKE_WORD,
            SidekickTriggerMode.HOLD_SEARCH -> summonedTemporarily
        }

    private var loaded = false

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(ctx: Context) {
        if (loaded) return
        val sp = prefs(ctx)
        selectedAvatar = SidekickAvatar.fromId(sp.getString(KEY_AVATAR, SidekickAvatar.ANIME_3D_GIRL.id))
        val savedMode = sp.getString(KEY_TRIGGER_MODE, null)
        triggerMode = if (savedMode != null) {
            SidekickTriggerMode.fromId(savedMode)
        } else {
            val legacyEnabled = sp.getBoolean(KEY_ENABLED, true)
            if (legacyEnabled) SidekickTriggerMode.ALWAYS else SidekickTriggerMode.OFF
        }
        selectedPose = SidekickPose.fromId(sp.getString(KEY_POSE, SidekickPose.AUTO.id))
        floatingEnabled = triggerMode != SidekickTriggerMode.OFF
        showInArena = sp.getBoolean(KEY_SHOW_IN_ARENA, true)
        autoReact = sp.getBoolean(KEY_AUTO_REACT, true)
        patrolEnabled = sp.getBoolean(KEY_PATROL_ENABLED, true)
        companionSizeDp = sp.getFloat(KEY_SIZE_DP, 138f).coerceIn(96f, 178f)
        bubbleOffsetX = sp.getFloat(KEY_OFFSET_X, 0f)
        bubbleOffsetY = sp.getFloat(KEY_OFFSET_Y, 0f)
        val savedSkin = sp.getString(KEY_MORA_SKIN, MoraSkin.SILVER_WUTHERING.id)
        moraSkin = MoraSkin.fromId(savedSkin)
        activeAnimDefId = sp.getString(KEY_ANIM_DEF_ID, null)?.takeIf { it.isNotBlank() }
        jiggleEnabled = sp.getBoolean(KEY_JIGGLE_ENABLED, true)
        loaded = true
        version++
    }

    fun selectAvatar(ctx: Context, avatar: SidekickAvatar) {
        selectedAvatar = avatar
        flippedToBack = false
        robloxSpinIndex = 0
        prefs(ctx).edit().putString(KEY_AVATAR, avatar.id).apply()
        triggerMood(SidekickMood.IDLE, "${avatar.displayName} is ready!")
        version++
    }

    fun setPose(ctx: Context, pose: SidekickPose) {
        selectedPose = pose
        tempAnimClip = null
        activeAnimDefId = null
        prefs(ctx).edit()
            .putString(KEY_POSE, pose.id)
            .remove(KEY_ANIM_DEF_ID)
            .apply()
        val line = when (pose) {
            SidekickPose.AUTO -> "Free roaming 3D mode!"
            SidekickPose.IDLE -> "Standing ready~"
            SidekickPose.WALK -> "Going for a stroll!"
            SidekickPose.RUN -> "Full sprint engaged!"
            SidekickPose.SIT_DOCK -> "Comfy seat on your dock!"
            SidekickPose.DANCE -> "Check out these dance moves!"
            SidekickPose.WAVE -> "Hiii! Waving at you!"
            SidekickPose.SPIN -> "Spinning 360 degrees in 3D!"
            SidekickPose.CHARGE_CHIBI -> "Chibi charging zoom ⚡"
        }
        triggerMood(
            if (pose == SidekickPose.CHARGE_CHIBI) SidekickMood.CHARGING
            else if (pose == SidekickPose.DANCE || pose == SidekickPose.WAVE) SidekickMood.VICTORY
            else SidekickMood.IDLE,
            line
        )
        version++
    }

    fun triggerTempAnim(clip: SidekickAnimClip, durationMs: Long = 4000L) {
        tempAnimClip = clip
        tempAnimUntilMs = System.currentTimeMillis() + durationMs
        version++
    }

    fun clearExpiredTempAnim() {
        if (tempAnimClip != null && System.currentTimeMillis() > tempAnimUntilMs) {
            tempAnimClip = null
            version++
        }
    }

    fun setCustomYaw(yawDeg: Float) {
        customYawDeg = ((yawDeg % 360f) + 360f) % 360f
    }

    fun setMoraSkin(ctx: Context, skin: MoraSkin) {
        moraSkin = skin
        prefs(ctx).edit().putString(KEY_MORA_SKIN, skin.id).apply()
        triggerHappyPulse()
        triggerMood(
            SidekickMood.VICTORY,
            if (skin == MoraSkin.SILVER_WUTHERING) "Silver-Pink Mora ready!" else "Classic Peach Mora ready!"
        )
        version++
    }

    fun setCatalogAnimation(ctx: Context, animDefId: String?) {
        val clean = animDefId?.takeIf { it.isNotBlank() }
        activeAnimDefId = clean
        tempAnimClip = null
        val editor = prefs(ctx).edit()
        if (clean == null) editor.remove(KEY_ANIM_DEF_ID) else editor.putString(KEY_ANIM_DEF_ID, clean)
        editor.apply()
        if (clean != null) {
            val def = SidekickAnimCatalog.byId(clean)
            triggerHappyPulse()
            triggerMood(
                if (def.baseClip == SidekickAnimClip.CHARGE_CHIBI) SidekickMood.CHARGING
                else if (def.baseClip == SidekickAnimClip.DANCE || def.baseClip == SidekickAnimClip.WAVE) SidekickMood.VICTORY
                else SidekickMood.IDLE,
                "Playing: ${def.label}"
            )
        }
        version++
    }

    fun setJiggleEnabled(ctx: Context, enabled: Boolean) {
        jiggleEnabled = enabled
        prefs(ctx).edit().putBoolean(KEY_JIGGLE_ENABLED, enabled).apply()
        if (enabled) triggerHappyPulse()
        version++
    }

    fun cyclePose(ctx: Context) {
        val next = SidekickPose.entries[(selectedPose.ordinal + 1) % SidekickPose.entries.size]
        setPose(ctx, next)
    }

    fun setTriggerMode(ctx: Context, mode: SidekickTriggerMode) {
        triggerMode = mode
        floatingEnabled = mode != SidekickTriggerMode.OFF
        if (mode == SidekickTriggerMode.OFF || mode == SidekickTriggerMode.ALWAYS) {
            summonedTemporarily = false
        }
        prefs(ctx).edit()
            .putString(KEY_TRIGGER_MODE, mode.id)
            .putBoolean(KEY_ENABLED, floatingEnabled)
            .apply()
        if (mode == SidekickTriggerMode.WAKE_WORD) {
            JarvisWakeWordService.syncService(ctx, true)
        } else {
            wakeWordListening = false
            runCatching {
                val jarvisStore = com.xos20.launcher.jarvis.JarvisSecurityStore(ctx)
                if (!jarvisStore.current.wakeWordEnabled) {
                    JarvisWakeWordService.syncService(ctx, false)
                }
            }
        }
        version++
    }

    fun setFloatingEnabled(ctx: Context, enabled: Boolean) {
        setTriggerMode(ctx, if (enabled) SidekickTriggerMode.ALWAYS else SidekickTriggerMode.OFF)
    }

    fun setShowInArena(ctx: Context, show: Boolean) {
        showInArena = show
        prefs(ctx).edit().putBoolean(KEY_SHOW_IN_ARENA, show).apply()
        version++
    }

    fun setAutoReact(ctx: Context, react: Boolean) {
        autoReact = react
        prefs(ctx).edit().putBoolean(KEY_AUTO_REACT, react).apply()
        version++
    }

    fun setPatrolEnabled(ctx: Context, enabled: Boolean) {
        patrolEnabled = enabled
        prefs(ctx).edit().putBoolean(KEY_PATROL_ENABLED, enabled).apply()
        version++
    }

    fun setCompanionSizeDp(ctx: Context, sizeDp: Float) {
        val clamped = sizeDp.coerceIn(96f, 178f)
        companionSizeDp = clamped
        prefs(ctx).edit().putFloat(KEY_SIZE_DP, clamped).apply()
        version++
    }

    fun saveBubbleOffset(ctx: Context, x: Float, y: Float) {
        bubbleOffsetX = x
        bubbleOffsetY = y
        prefs(ctx).edit()
            .putFloat(KEY_OFFSET_X, x)
            .putFloat(KEY_OFFSET_Y, y)
            .apply()
    }

    fun summonFromWakeWord(transcript: String? = null) {
        summonedTemporarily = true
        lastHeardWakePhrase = transcript?.takeIf { it.isNotBlank() }
        val cmd = transcript?.let { JarvisWakeMatcher.extractCommandAfterWakeWord(it) }.orEmpty()
        triggerHappyPulse()
        triggerMood(
            SidekickMood.LISTENING,
            if (cmd.isNotBlank()) "Got it: \"$cmd\"" else "Yes! ${selectedAvatar.displayName} is listening~"
        )
        version++
    }

    fun summonFromHoldSearch() {
        summonedTemporarily = true
        triggerHappyPulse()
        triggerMood(SidekickMood.LISTENING, "Holding Search! Speak or tap me~")
        version++
    }

    fun dismissSummoned() {
        summonedTemporarily = false
        clearSpeech()
        version++
    }

    fun triggerHappyPulse() {
        happyPulseTick = System.currentTimeMillis()
        jigglePulseSeq++
    }

    fun toggleFlip() {
        if (selectedAvatar.hasBackView) {
            flippedToBack = !flippedToBack
            robloxSpinIndex = if (flippedToBack) 2 else 0
            speechLine = if (flippedToBack) "Back view — wings out!" else "Front view locked."
        } else {
            triggerHappyPulse()
            triggerMood(SidekickMood.VICTORY)
        }
    }

    fun cycleRobloxSpin() {
        if (selectedAvatar.hasMultiAngle) {
            robloxSpinIndex = (robloxSpinIndex + 1) % 3
            flippedToBack = robloxSpinIndex == 2
            speechLine = when (robloxSpinIndex) {
                1 -> "3/4 Side angle!"
                2 -> "Back view — wings out!"
                else -> "Front view locked."
            }
        } else {
            toggleFlip()
        }
    }

    fun triggerMood(mood: SidekickMood, customLine: String? = null) {
        currentMood = mood
        speechLine = customLine ?: mood.lines[(System.currentTimeMillis() / 900L).toInt().mod(mood.lines.size)]
        version++
    }

    fun clearSpeech() {
        speechLine = null
    }
}

/**
 * In-launcher continuous wake-word listener for "Hey Mora" / "Hey Jarvis".
 */
@Composable
fun SidekickWakeListenerHost() {
    val ctx = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val mode = SidekickAiStore.triggerMode

    LaunchedEffect(Unit) {
        SidekickAiStore.ensureLoaded(ctx)
        SidekickWakeEventBus.events.collect { heard ->
            if (SidekickAiStore.triggerMode == SidekickTriggerMode.WAKE_WORD) {
                SidekickAiStore.summonFromWakeWord(heard)
            }
        }
    }

    DisposableEffect(Unit) {
        SidekickWakeEventBus.launcherInForeground = true
        onDispose { SidekickWakeEventBus.launcherInForeground = false }
    }

    val hasMic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    if (isPreview || mode != SidekickTriggerMode.WAKE_WORD || !hasMic) {
        SidekickAiStore.wakeWordListening = false
        return
    }

    DisposableEffect(ctx, mode, hasMic) {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            SidekickAiStore.wakeWordListening = false
            return@DisposableEffect onDispose {}
        }

        val handler = Handler(Looper.getMainLooper())
        var active = true
        var lastTriggerMs = 0L
        var recognizer: SpeechRecognizer? = null
        var restartRunnable: Runnable? = null

        fun scheduleRestart(delayMs: Long) {
            if (!active) return
            restartRunnable?.let { handler.removeCallbacks(it) }
            val r = Runnable {
                if (!active) return@Runnable
                runCatching {
                    recognizer?.cancel()
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    }
                    recognizer?.startListening(intent)
                }
            }
            restartRunnable = r
            handler.postDelayed(r, delayMs)
        }

        fun checkWake(bundle: Bundle?) {
            val candidates = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val match = candidates.firstOrNull { JarvisWakeMatcher.matches(it) } ?: return
            val now = System.currentTimeMillis()
            if (now - lastTriggerMs < 3500L) return
            lastTriggerMs = now
            SidekickAiStore.summonFromWakeWord(match)
        }

        runCatching {
            val rec = SpeechRecognizer.createSpeechRecognizer(ctx)
            recognizer = rec
            rec.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    SidekickAiStore.wakeWordListening = true
                }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                override fun onPartialResults(partialResults: Bundle?) = checkWake(partialResults)
                override fun onResults(results: Bundle?) {
                    checkWake(results)
                    scheduleRestart(550L)
                }
                override fun onError(error: Int) {
                    val delayMs = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 650L
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1100L
                        else -> 1400L
                    }
                    scheduleRestart(delayMs)
                }
            })
            scheduleRestart(250L)
        }

        onDispose {
            active = false
            SidekickAiStore.wakeWordListening = false
            restartRunnable?.let { handler.removeCallbacks(it) }
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }
}

/**
 * 3D-tilting holographic avatar portrait used in Studio, XArena, XBoost, and Jarvis Settings.
 */
@Composable
fun SidekickAvatarPortrait(
    avatar: SidekickAvatar,
    size: Dp,
    mood: SidekickMood = SidekickMood.IDLE,
    flippedToBack: Boolean = false,
    spinIndex: Int = if (flippedToBack) 2 else 0,
    happyExpression: Boolean = false,
    showRing: Boolean = true,
    animate3d: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isPreview = LocalInspectionMode.current
    val motionEnabled = animate3d && !isPreview
    val inf = rememberInfiniteTransition(label = "sidekick_3d")

    val breathY by if (motionEnabled) {
        inf.animateFloat(
            initialValue = -3f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sidekick_breath_y"
        )
    } else remember { mutableFloatStateOf(0f) }

    val swayYaw by if (motionEnabled) {
        inf.animateFloat(
            initialValue = -7f,
            targetValue = 7f,
            animationSpec = infiniteRepeatable(
                animation = tween(3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sidekick_sway_yaw"
        )
    } else remember { mutableFloatStateOf(0f) }

    val ringSweep by if (motionEnabled) {
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sidekick_ring_sweep"
        )
    } else remember { mutableFloatStateOf(0f) }

    val flipDeg by animateFloatAsState(
        targetValue = if (flippedToBack && avatar.hasBackView && !avatar.hasMultiAngle) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "sidekick_flip_deg"
    )

    val moodColor = when (mood) {
        SidekickMood.BOOST -> Color(0xFFFF2D55)
        SidekickMood.VICTORY -> Color(0xFFFACC15)
        SidekickMood.LISTENING -> Color(0xFF38BDF8)
        SidekickMood.CHARGING -> Color(0xFF34C759)
        SidekickMood.ALERT -> Color(0xFFFF9500)
        SidekickMood.IDLE -> avatar.accentColor
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                translationY = if (size >= 84.dp) breathY else breathY * 0.45f
            },
        contentAlignment = Alignment.Center
    ) {
        if (showRing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = (size.toPx() * 0.045f).coerceIn(2f, 6f)
                val inset = stroke * 0.7f
                drawArc(
                    color = moodColor.copy(alpha = 0.25f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - inset * 2f, this.size.height - inset * 2f),
                    style = Stroke(width = stroke)
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.55f to moodColor.copy(alpha = 0.9f),
                        0.85f to Color.White.copy(alpha = 0.92f),
                        1f to Color.Transparent
                    ),
                    startAngle = ringSweep,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - inset * 2f, this.size.height - inset * 2f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }

        val innerPad = if (showRing) size * 0.08f else 0.dp
        val innerSize = (size - innerPad * 2).coerceAtLeast(16.dp)
        if (avatar == SidekickAvatar.CYBER_ORB) {
            JarvisOrb(
                size = innerSize,
                motionState = when (mood) {
                    SidekickMood.LISTENING -> JarvisOrbMotionState.LISTENING
                    SidekickMood.BOOST -> JarvisOrbMotionState.ACTING
                    SidekickMood.ALERT -> JarvisOrbMotionState.ERROR
                    else -> JarvisOrbMotionState.IDLE
                },
                rmsNormalized = if (mood == SidekickMood.LISTENING) 0.55f else 0.14f,
                showHalo = true,
                enableWakeTextMorph = false
            )
        } else {
            val rigType = if (avatar == SidekickAvatar.ROBLOX_AVATAR) {
                RigCharacterType.ROBLOX_R15_3D
            } else {
                RigCharacterType.MORA_ANIME_3D
            }
            val clip = when (mood) {
                SidekickMood.LISTENING -> SidekickAnimClip.TALK
                SidekickMood.BOOST -> SidekickAnimClip.RUN
                SidekickMood.VICTORY -> SidekickAnimClip.WAVE
                SidekickMood.CHARGING -> SidekickAnimClip.CHARGE_CHIBI
                else -> SidekickAnimClip.IDLE
            }
            val spinYaw = if (avatar.hasMultiAngle) spinIndex.mod(3) * 78f else if (flippedToBack) 180f else 0f
            Box(
                modifier = Modifier
                    .size(innerSize)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(moodColor.copy(alpha = 0.24f), Color(0xFF0D0F16))
                        )
                    )
                    .border(
                        width = if (size >= 84.dp) 1.5.dp else 1.dp,
                        color = Color.White.copy(alpha = 0.36f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Sidekick3dRigCanvas(
                    character = rigType,
                    animClip = clip,
                    yawOverrideDeg = spinYaw,
                    isSpeaking = SidekickVoiceEngine.isSpeaking,
                    mouthOpen = SidekickVoiceEngine.mouthOpen,
                    mouthViseme = SidekickVoiceEngine.mouthViseme,
                    happyPulse = happyExpression,
                    isCharging = mood == SidekickMood.CHARGING,
                    showGroundShadow = size >= 72.dp,
                    accentColor = avatar.accentColor,
                    moraSkin = SidekickAiStore.moraSkin,
                    animDefId = SidekickAiStore.activeAnimDefId,
                    jiggleEnabled = SidekickAiStore.jiggleEnabled,
                    jigglePulseSeq = SidekickAiStore.jigglePulseSeq,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * Full-screen Desktop Mate companion host:
 * - Real 3D Mora character with automatic pose transitions:
 *   • Idle standing right above the dock
 *   • Walking mid-stride across the dock shelf (flips direction smoothly)
 *   • Sitting right on the top rim of the dock with BOTH legs dangling downwards!
 *   • Small 3D Chibi Mora with 2-frame running animation & electric spark trail when charging!
 * - Switchable to 3-angle Roblox avatar or Jarvis 3D Orb.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingSidekickBubble(
    onOpenJarvisVoice: () -> Unit,
    onOpenArena: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val isPreview = LocalInspectionMode.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { SidekickAiStore.ensureLoaded(ctx) }
    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            SidekickVoiceEngine.startListening(ctx)
        } else {
            SidekickVoiceEngine.speak(
                ctx,
                "Hey! I'm ${SidekickAiStore.selectedAvatar.displayName}! Allow mic access anytime to chat with me, or tap Dance and Wave!",
                SidekickMood.VICTORY
            )
        }
    }
    fun startInlineTalk() {
        val hasMic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            SidekickVoiceEngine.startListening(ctx)
        } else {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Real Android charging & battery level receiver
    DisposableEffect(ctx) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent == null) return
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                val chargingNow = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL ||
                    plugged != 0
                val wasCharging = SidekickAiStore.isDeviceCharging
                SidekickAiStore.isDeviceCharging = chargingNow
                if (level >= 0) {
                    SidekickAiStore.batteryPercent = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
                }
                if (chargingNow && !wasCharging && SidekickAiStore.selectedAvatar.has3dPoses) {
                    SidekickAiStore.triggerMood(SidekickMood.CHARGING, "Charging! Chibi sprint ⚡")
                }
            }
        }
        val sticky = ctx.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) receiver.onReceive(ctx, sticky)
        onDispose { runCatching { ctx.unregisterReceiver(receiver) } }
    }

    if (!SidekickAiStore.isCompanionVisible) return

    val avatar = SidekickAiStore.selectedAvatar
    val has3dMora = avatar.has3dPoses
    val companionDp = SidekickAiStore.companionSizeDp.dp
    val density = LocalDensity.current

    val line = SidekickAiStore.speechLine
    LaunchedEffect(line) {
        if (line != null) {
            delay(3800L)
            SidekickAiStore.clearSpeech()
        }
    }

    // Happy wink expression flash on tap/headpat
    var isHappyFlash by remember { mutableStateOf(false) }
    val happyTick = SidekickAiStore.happyPulseTick
    LaunchedEffect(happyTick) {
        if (happyTick > 0L) {
            isHappyFlash = true
            delay(1450L)
            isHappyFlash = false
        }
    }

    // Clear expired temporary animations (Wave, Dance, Spin, Jump)
    val tempClip = SidekickAiStore.tempAnimClip
    LaunchedEffect(tempClip, SidekickAiStore.tempAnimUntilMs) {
        if (tempClip != null) {
            val remaining = (SidekickAiStore.tempAnimUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)
            if (remaining > 0L) delay(remaining)
            SidekickAiStore.clearExpiredTempAnim()
        }
    }

    // Autonomous pose state machine (works on BOTH 3D Mora and 3D Roblox!)
    val isRigAvatar = avatar != SidekickAvatar.CYBER_ORB
    var autoPose by remember { mutableStateOf(SidekickPose.IDLE) }
    val effectivePose = remember(SidekickAiStore.selectedPose, autoPose, SidekickAiStore.isDeviceCharging, isRigAvatar) {
        when {
            !isRigAvatar -> SidekickPose.IDLE
            SidekickAiStore.selectedPose != SidekickPose.AUTO -> SidekickAiStore.selectedPose
            SidekickAiStore.isDeviceCharging -> SidekickPose.CHARGE_CHIBI
            else -> autoPose
        }
    }
    val isChibiCharging = isRigAvatar && effectivePose == SidekickPose.CHARGE_CHIBI
    val isSittingOnDock = isRigAvatar && effectivePose == SidekickPose.SIT_DOCK
    val isWalkingPose = isRigAvatar && (effectivePose == SidekickPose.WALK || effectivePose == SidekickPose.RUN)

    val activeAnimClip = remember(tempClip, effectivePose, SidekickVoiceEngine.isSpeaking) {
        when {
            SidekickVoiceEngine.isSpeaking -> SidekickAnimClip.TALK
            tempClip != null -> tempClip
            else -> when (effectivePose) {
                SidekickPose.WALK -> SidekickAnimClip.WALK
                SidekickPose.RUN -> SidekickAnimClip.RUN
                SidekickPose.SIT_DOCK -> SidekickAnimClip.SIT_DOCK
                SidekickPose.DANCE -> SidekickAnimClip.DANCE
                SidekickPose.WAVE -> SidekickAnimClip.WAVE
                SidekickPose.SPIN -> SidekickAnimClip.SPIN
                SidekickPose.CHARGE_CHIBI -> SidekickAnimClip.CHARGE_CHIBI
                else -> SidekickAnimClip.IDLE
            }
        }
    }

    val burstProgress = remember { Animatable(1f) }
    val hopAnim = remember { Animatable(0f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val drawWidthDp = when {
            isChibiCharging -> (companionDp * 0.60f).coerceAtLeast(70.dp)
            isSittingOnDock -> companionDp * 0.66f
            isWalkingPose -> companionDp * 0.72f
            else -> companionDp * 0.68f
        }
        val drawHeightDp = when {
            isChibiCharging -> (companionDp * 0.68f).coerceAtLeast(78.dp)
            isSittingOnDock -> companionDp * 1.12f
            has3dMora -> companionDp * 1.24f
            else -> companionDp * 0.76f
        }
        val spriteWidthPx = with(density) { drawWidthDp.toPx() }
        val spriteHeightPx = with(density) { drawHeightDp.toPx() }

        // Ground height:
        // - Standing/Walking/Chibi stand right on top of the iOS dock shelf
        // - Sitting pose lowers down so her bent knees sit ON the dock rim and legs dangle DOWNWARDS over the dock!
        val dockTopReservePx = with(density) {
            when {
                isSittingOnDock -> 64.dp.toPx() // Legs dangle right down across the dock pill!
                isChibiCharging -> 126.dp.toPx()
                else -> 122.dp.toPx()
            }
        }
        val minXPx = with(density) { 8.dp.toPx() }
        val maxXPx = (widthPx - spriteWidthPx - minXPx).coerceAtLeast(minXPx)
        val floorYPx = (heightPx - spriteHeightPx - dockTopReservePx).coerceAtLeast(48f)

        val posX = remember {
            Animatable(
                if (SidekickAiStore.bubbleOffsetX != 0f) SidekickAiStore.bubbleOffsetX.coerceIn(minXPx, maxXPx)
                else (maxXPx * 0.80f).coerceIn(minXPx, maxXPx)
            )
        }
        val posY = remember {
            Animatable(
                if (SidekickAiStore.bubbleOffsetY != 0f && !SidekickAiStore.patrolEnabled) {
                    SidekickAiStore.bubbleOffsetY.coerceIn(48f, floorYPx)
                } else floorYPx
            )
        }
        var facingLeft by remember { mutableStateOf(true) }
        var isDragging by remember { mutableStateOf(false) }
        var dragTiltDeg by remember { mutableFloatStateOf(0f) }
        var showBubbleMenu by remember { mutableStateOf(false) }

        // Smoothly adjust vertical seat when switching between Standing <-> Sitting on Dock <-> Chibi
        LaunchedEffect(floorYPx, isSittingOnDock, SidekickAiStore.patrolEnabled) {
            if (!isDragging && (SidekickAiStore.patrolEnabled || isSittingOnDock || isChibiCharging)) {
                posY.animateTo(floorYPx, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow))
            }
        }

        // Autonomous movement + pose director:
        // • Chibi Charging: continuously sprints happily back & forth across the dock!
        // • Forced Walk: continuously strolls back & forth!
        // • Auto: cycles naturally between Idle -> Walk -> Sit on Dock (legs dangling!) -> Idle!
        LaunchedEffect(
            SidekickAiStore.patrolEnabled,
            SidekickAiStore.selectedPose,
            isChibiCharging,
            isDragging,
            showBubbleMenu,
            maxXPx
        ) {
            if (isPreview || isDragging || showBubbleMenu) return@LaunchedEffect

            if (isChibiCharging) {
                while (true) {
                    val targetX = if (facingLeft) minXPx + 8f else (maxXPx - 8f).coerceAtLeast(minXPx)
                    val delta = abs(targetX - posX.value)
                    if (delta > 20f) {
                        val ms = (delta / with(density) { 86.dp.toPx() } * 1000f).roundToInt().coerceIn(700, 3200)
                        posX.animateTo(targetX, tween(ms, easing = LinearEasing))
                    }
                    facingLeft = !facingLeft
                    delay(120L)
                }
            }

            if (SidekickAiStore.selectedPose == SidekickPose.WALK || SidekickAiStore.selectedPose == SidekickPose.RUN) {
                val moveSpeedDp = if (SidekickAiStore.selectedPose == SidekickPose.RUN) 82.dp else 46.dp
                while (true) {
                    val targetX = (minXPx + (maxXPx - minXPx) * (0.06f + Math.random().toFloat() * 0.88f))
                        .coerceIn(minXPx, maxXPx)
                    val delta = targetX - posX.value
                    if (abs(delta) > 20f) {
                        facingLeft = delta < 0f
                        val ms = (abs(delta) / with(density) { moveSpeedDp.toPx() } * 1000f).roundToInt().coerceIn(700, 3800)
                        posX.animateTo(targetX, tween(ms, easing = FastOutSlowInEasing))
                    }
                    delay(if (SidekickAiStore.selectedPose == SidekickPose.RUN) 260L else 900L)
                }
            }

            if (!SidekickAiStore.patrolEnabled || SidekickAiStore.selectedPose != SidekickPose.AUTO) {
                return@LaunchedEffect
            }

            var cycleStep = 0
            while (true) {
                // Phase 1: Idle standing
                autoPose = SidekickPose.IDLE
                delay((2600L..4200L).random())
                if (isDragging || showBubbleMenu || !SidekickAiStore.patrolEnabled) break

                // Phase 2: Walk across dock
                val targetX = (minXPx + (maxXPx - minXPx) * (0.08f + Math.random().toFloat() * 0.84f))
                    .coerceIn(minXPx, maxXPx)
                val delta = targetX - posX.value
                if (abs(delta) >= 22f) {
                    facingLeft = delta < 0f
                    autoPose = SidekickPose.WALK
                    val ms = (abs(delta) / with(density) { 44.dp.toPx() } * 1000f).roundToInt().coerceIn(950, 3800)
                    posX.animateTo(targetX, tween(ms, easing = FastOutSlowInEasing))
                    SidekickAiStore.saveBubbleOffset(ctx, posX.value, posY.value)
                }

                // Phase 3: Rotate fun 3D animations (Sit perched on dock, Wave, Dance!)
                if (isRigAvatar && !isDragging && !showBubbleMenu) {
                    autoPose = when (cycleStep % 3) {
                        0 -> SidekickPose.SIT_DOCK
                        1 -> SidekickPose.DANCE
                        else -> SidekickPose.WAVE
                    }
                    cycleStep++
                    delay((4200L..6400L).random())
                }
            }
        }

        val inf = rememberInfiniteTransition(label = "desktop_mate_3d_motion")
        val breathScaleY by if (!isPreview) {
            inf.animateFloat(
                initialValue = if (isChibiCharging) 0.94f else 0.985f,
                targetValue = if (isChibiCharging) 1.05f else 1.02f,
                animationSpec = infiniteRepeatable(
                    tween(if (isChibiCharging) 210 else 2100, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse
                ),
                label = "mate_breath_y"
            )
        } else remember { mutableFloatStateOf(1f) }

        val bobDp by if (!isPreview) {
            inf.animateFloat(
                initialValue = 0f,
                targetValue = when {
                    isChibiCharging -> -10f
                    isWalkingPose -> -6f
                    isSittingOnDock -> -1.5f
                    else -> -4f
                },
                animationSpec = infiniteRepeatable(
                    tween(
                        when {
                            isChibiCharging -> 205
                            isWalkingPose -> 340
                            else -> 2100
                        },
                        easing = FastOutSlowInEasing
                    ),
                    RepeatMode.Reverse
                ),
                label = "mate_bob"
            )
        } else remember { mutableFloatStateOf(0f) }

        val sitSwayDeg by if (!isPreview && isSittingOnDock) {
            inf.animateFloat(
                initialValue = -2.2f,
                targetValue = 2.2f,
                animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "mate_sit_sway"
            )
        } else remember { mutableFloatStateOf(0f) }

        val smoothTilt by animateFloatAsState(
            targetValue = when {
                isDragging -> dragTiltDeg
                isChibiCharging -> if (facingLeft) -7f else 7f
                isSittingOnDock -> sitSwayDeg
                else -> 0f
            },
            animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
            label = "mate_tilt"
        )

        val anchorOnRight = posX.value > (minXPx + maxXPx) * 0.5f
        var popupSize by remember { mutableStateOf(IntSize.Zero) }
        val marginPx = with(density) { 10.dp.toPx() }
        val gapPx = with(density) { 8.dp.toPx() }
        val topSafePx = with(density) { 44.dp.toPx() }
        val popupMaxWidthDp = (maxWidth - 20.dp).coerceAtLeast(180.dp)
        val hasOverlay = line != null || showBubbleMenu

        // Mora 3D Companion Stage (draggable, anchored directly inside screen bounds)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = posX.value.roundToInt(),
                        y = (posY.value + hopAnim.value).roundToInt()
                    )
                }
                .pointerInput(maxXPx, floorYPx, SidekickAiStore.patrolEnabled) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            showBubbleMenu = false
                        },
                        onDragEnd = {
                            isDragging = false
                            dragTiltDeg = 0f
                            scope.launch {
                                if (SidekickAiStore.patrolEnabled) {
                                    posY.animateTo(
                                        floorYPx,
                                        spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessLow)
                                    )
                                }
                                SidekickAiStore.saveBubbleOffset(ctx, posX.value, posY.value)
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragTiltDeg = 0f
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        if (abs(dragAmount.x) > 1.5f) {
                            facingLeft = dragAmount.x < 0f
                        }
                        dragTiltDeg = (dragAmount.x * 0.9f).coerceIn(-18f, 18f)
                        scope.launch {
                            posX.snapTo((posX.value + dragAmount.x).coerceIn(minXPx, maxXPx))
                            posY.snapTo((posY.value + dragAmount.y).coerceIn(48f, floorYPx))
                        }
                    }
                }
                .testTag("floating_sidekick_bubble")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Tiny charging battery chip when chibi is sprinting
                AnimatedVisibility(visible = isChibiCharging) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xE60C1812))
                            .border(1.dp, Color(0xFF34C759).copy(alpha = 0.85f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, null, tint = Color(0xFF34C759), modifier = Modifier.size(12.dp))
                        Text(
                            text = "${SidekickAiStore.batteryPercent}%",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // 3D Companion Character Stage
                Box(
                    modifier = Modifier
                        .size(width = drawWidthDp, height = drawHeightDp)
                        .graphicsLayer {
                            rotationZ = smoothTilt
                            scaleY = breathScaleY
                            translationY = bobDp
                        }
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                VoidyUiSfx.play(ctx, VoidySfx.POP)
                                SidekickAiStore.triggerHappyPulse()
                                SidekickAiStore.triggerMood(
                                    if (isChibiCharging) SidekickMood.CHARGING else SidekickMood.VICTORY
                                )
                                scope.launch {
                                    burstProgress.snapTo(0f)
                                    launch {
                                        burstProgress.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
                                    }
                                    hopAnim.animateTo(-26f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh))
                                    hopAnim.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
                                }
                                showBubbleMenu = !showBubbleMenu
                            },
                            onLongClick = {
                                MotionCatalog.performHaptic(view, HapticCue.Confirm)
                                SidekickAiStore.showStudioDialog = true
                            }
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Ground contact shadow (hidden under dangling feet when sitting on dock)
                    if (!isSittingOnDock) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth(0.74f)
                                .height(13.dp)
                                .align(Alignment.BottomCenter)
                        ) {
                            val glowColor = if (isChibiCharging) Color(0xFF34C759) else avatar.accentColor
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        glowColor.copy(alpha = if (isDragging) 0.14f else 0.52f),
                                        Color.Black.copy(alpha = 0.36f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.width * 0.52f
                                )
                            )
                        }
                    }

                    if (isRigAvatar) {
                        Sidekick3dRigCanvas(
                            character = if (avatar == SidekickAvatar.ROBLOX_AVATAR) RigCharacterType.ROBLOX_R15_3D else RigCharacterType.MORA_ANIME_3D,
                            animClip = activeAnimClip,
                            yawOverrideDeg = SidekickAiStore.customYawDeg,
                            autoSpin = activeAnimClip == SidekickAnimClip.SPIN,
                            facingLeft = facingLeft,
                            isSpeaking = SidekickVoiceEngine.isSpeaking,
                            mouthOpen = SidekickVoiceEngine.mouthOpen,
                            mouthViseme = SidekickVoiceEngine.mouthViseme,
                            happyPulse = isHappyFlash,
                            isCharging = isChibiCharging,
                            showGroundShadow = !isSittingOnDock,
                            accentColor = avatar.accentColor,
                            moraSkin = SidekickAiStore.moraSkin,
                            animDefId = SidekickAiStore.activeAnimDefId,
                            jiggleEnabled = SidekickAiStore.jiggleEnabled,
                            jigglePulseSeq = SidekickAiStore.jigglePulseSeq,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.align(Alignment.Center)) {
                            SidekickAvatarPortrait(
                                avatar = avatar,
                                size = (companionDp * 0.68f).coerceAtLeast(68.dp),
                                mood = SidekickAiStore.currentMood,
                                flippedToBack = SidekickAiStore.flippedToBack,
                                spinIndex = SidekickAiStore.robloxSpinIndex,
                                happyExpression = isHappyFlash,
                                showRing = true
                            )
                        }
                    }

                    // Headpat floating hearts & sparkles burst
                    if (burstProgress.value < 0.99f) {
                        val t = burstProgress.value
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val topY = size.height * 0.22f
                            repeat(5) { idx ->
                                val angle = -130f + idx * 32f
                                val rad = Math.toRadians(angle.toDouble())
                                val dist = (24f + t * 52f)
                                val px = cx + (cos(rad) * dist).toFloat()
                                val py = topY + (sin(rad) * dist).toFloat() - t * 20f
                                val alpha = (1f - t).coerceIn(0f, 1f)
                                if (idx % 2 == 0) {
                                    val s = 6f + (1f - t) * 4f
                                    val p = Path().apply {
                                        moveTo(px, py + s * 0.7f)
                                        cubicTo(px - s, py, px - s * 1.1f, py - s * 0.9f, px, py - s * 0.25f)
                                        cubicTo(px + s * 1.1f, py - s * 0.9f, px + s, py, px, py + s * 0.7f)
                                    }
                                    drawPath(p, color = Color(0xFFFF2D55).copy(alpha = alpha))
                                } else {
                                    drawCircle(
                                        color = (if (isChibiCharging) Color(0xFF34C759) else Color(0xFFFACC15)).copy(alpha = alpha),
                                        radius = 4f * (1f - t * 0.5f),
                                        center = Offset(px, py)
                                    )
                                }
                            }
                        }
                    }

                    if (SidekickAiStore.triggerMode == SidekickTriggerMode.WAKE_WORD && SidekickAiStore.wakeWordListening) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF34C759))
                                .border(1.dp, Color.White, CircleShape)
                        )
                    }
                }
            }
        }

        // Screen-safe clamped sibling overlay for speech bubble & expanded action menu (NEVER clips off-screen!)
        if (hasOverlay) {
            val clamped = computeClampedPopupPosition(
                anchorXPx = posX.value,
                anchorYPx = posY.value + hopAnim.value,
                anchorWidthPx = spriteWidthPx,
                anchorHeightPx = spriteHeightPx,
                popupWidthPx = popupSize.width.toFloat().coerceAtLeast(1f),
                popupHeightPx = popupSize.height.toFloat().coerceAtLeast(1f),
                containerWidthPx = widthPx,
                containerHeightPx = heightPx,
                marginPx = marginPx,
                gapPx = gapPx,
                topSafePx = topSafePx
            )
            Column(
                modifier = Modifier
                    .onSizeChanged { popupSize = it }
                    .offset { IntOffset(clamped.xPx, clamped.yPx) }
                    .widthIn(max = popupMaxWidthDp)
                    .testTag("sidekick_expanded_overlay"),
                horizontalAlignment = if (anchorOnRight) Alignment.End else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = line != null,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.86f),
                    exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.90f)
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = popupMaxWidthDp.coerceAtMost(240.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xEA0C0F16))
                            .border(
                                1.dp,
                                (if (isChibiCharging) Color(0xFF34C759) else avatar.accentColor).copy(alpha = 0.78f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (has3dMora && isHappyFlash) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(avatar.accentColor.copy(alpha = 0.24f))
                                    .border(1.dp, avatar.accentColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Happy pulse",
                                    tint = avatar.accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = line.orEmpty(),
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showBubbleMenu,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.9f)
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = popupMaxWidthDp)
                            .clip(CircleShape)
                            .background(Color(0xEE11151E))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            VoidyUiSfx.play(ctx, VoidySfx.TICK)
                            showBubbleMenu = false
                            startInlineTalk()
                        }) {
                            Icon(
                                Icons.Rounded.Mic,
                                "Talk to ${avatar.displayName}",
                                tint = if (SidekickVoiceEngine.isListening) Color(0xFFFF2D55) else Color(0xFF38BDF8),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (isRigAvatar) {
                            IconButton(onClick = {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                VoidyUiSfx.play(ctx, VoidySfx.POP)
                                SidekickAiStore.cyclePose(ctx)
                            }) {
                                Icon(Icons.Rounded.AutoAwesome, "Next Animation", tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            VoidyUiSfx.play(ctx, VoidySfx.CHIME)
                            showBubbleMenu = false
                            SidekickAiStore.triggerTempAnim(SidekickAnimClip.DANCE, 5500L)
                            SidekickVoiceEngine.speak(ctx, "Time to dance!", SidekickMood.VICTORY)
                        }) {
                            Icon(Icons.Rounded.Bolt, "Dance", tint = Color(0xFF34C759), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Confirm)
                            VoidyUiSfx.play(ctx, VoidySfx.WHOOSH)
                            showBubbleMenu = false
                            SidekickAiStore.triggerMood(SidekickMood.BOOST)
                            onOpenArena()
                        }) {
                            Icon(Icons.Rounded.SportsEsports, "Open Arena", tint = Color(0xFFFF2D55), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            VoidyUiSfx.play(ctx, VoidySfx.TICK)
                            SidekickAiStore.setPatrolEnabled(ctx, !SidekickAiStore.patrolEnabled)
                        }) {
                            Icon(
                                if (SidekickAiStore.patrolEnabled) Icons.Rounded.DirectionsWalk else Icons.Rounded.Pause,
                                "Toggle Walk",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (isRigAvatar) {
                            IconButton(onClick = {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                VoidyUiSfx.play(ctx, VoidySfx.SWIPE)
                                SidekickAiStore.triggerTempAnim(SidekickAnimClip.SPIN, 4200L)
                            }) {
                                Icon(Icons.Rounded.FlipCameraAndroid, "Spin 360°", tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Confirm)
                            VoidyUiSfx.play(ctx, VoidySfx.CHIME)
                            showBubbleMenu = false
                            SidekickAiStore.showStudioDialog = true
                        }) {
                            Icon(Icons.Rounded.Settings, "Sidekick Studio", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        if (SidekickAiStore.triggerMode != SidekickTriggerMode.ALWAYS) {
                            IconButton(onClick = {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                VoidyUiSfx.play(ctx, VoidySfx.TICK)
                                showBubbleMenu = false
                                SidekickAiStore.dismissSummoned()
                            }) {
                                Icon(Icons.Rounded.Close, "Dismiss", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive 3D Mora & Sidekick AI Studio modal with Pose Preview selector
 * (Auto, Idle, Walk, Sit Dock, Running Charging Chibi), 3 Trigger Modes, and live mic permission.
 */
@Composable
fun SidekickStudioDialog(
    onDismiss: () -> Unit,
    onOpenJarvisVoice: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    LaunchedEffect(Unit) { SidekickAiStore.ensureLoaded(ctx) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            SidekickAiStore.setTriggerMode(ctx, SidekickTriggerMode.WAKE_WORD)
            SidekickAiStore.triggerMood(SidekickMood.LISTENING, "Wake word armed! Say \"Hey Mora\"~")
        }
    }

    val active = SidekickAiStore.selectedAvatar
    val mood = SidekickAiStore.currentMood
    val speech = SidekickAiStore.speechLine ?: mood.lines.first()
    val currentPose = SidekickAiStore.selectedPose

    // Animate chibi inside Studio preview too!
    var stageChibiFlip by remember { mutableStateOf(false) }
    LaunchedEffect(currentPose, active) {
        if (active.has3dPoses && currentPose == SidekickPose.CHARGE_CHIBI) {
            while (true) {
                delay(220L)
                stageChibiFlip = !stageChibiFlip
            }
        }
    }

    val glassCfg = remember(active.accentColor) {
        GlassTheme.config(GlassSlot.Panel).copy(
            dark = true,
            blurDp = 20f,
            strengthDp = 0f,
            chroma = 0f,
            tint = Color(0xE00C0F16),
            rimAlpha = 0.45f,
            borderTint = active.accentColor.copy(alpha = 0.65f)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .liquidGlass(glassCfg, RoundedCornerShape(28.dp))
                    .background(Color(0xD811141E), RoundedCornerShape(28.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            0f to active.accentColor.copy(alpha = 0.85f),
                            0.5f to Color.White.copy(alpha = 0.28f),
                            1f to Color(0xFF38BDF8).copy(alpha = 0.65f)
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(18.dp)
                    .testTag("sidekick_studio_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "3D DESKTOP MATE AI",
                            color = active.accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = "${active.displayName} Studio",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("sidekick_studio_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                // Live 3D Multi-Pose Stage Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    (if (currentPose == SidekickPose.CHARGE_CHIBI) Color(0xFF34C759) else active.accentColor).copy(alpha = 0.28f),
                                    Color(0xFF0A0D14)
                                ),
                                radius = 420f
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .padding(vertical = 14.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .height(210.dp)
                                .fillMaxWidth()
                                .pointerInput(active) {
                                    detectHorizontalDragGestures { change, dragAmount ->
                                        change.consume()
                                        SidekickAiStore.setCustomYaw(SidekickAiStore.customYawDeg + dragAmount * 0.7f)
                                    }
                                }
                                .clickable {
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    if (active != SidekickAvatar.CYBER_ORB) {
                                        SidekickAiStore.cyclePose(ctx)
                                    } else {
                                        val nextMood = SidekickMood.entries[(mood.ordinal + 1) % SidekickMood.entries.size]
                                        SidekickAiStore.triggerMood(nextMood)
                                    }
                                }
                                .testTag("sidekick_stage_avatar"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (active != SidekickAvatar.CYBER_ORB) {
                                val studioClip = when {
                                    SidekickVoiceEngine.isSpeaking -> SidekickAnimClip.TALK
                                    currentPose == SidekickPose.WALK -> SidekickAnimClip.WALK
                                    currentPose == SidekickPose.RUN -> SidekickAnimClip.RUN
                                    currentPose == SidekickPose.SIT_DOCK -> SidekickAnimClip.SIT_DOCK
                                    currentPose == SidekickPose.DANCE -> SidekickAnimClip.DANCE
                                    currentPose == SidekickPose.WAVE -> SidekickAnimClip.WAVE
                                    currentPose == SidekickPose.SPIN -> SidekickAnimClip.SPIN
                                    currentPose == SidekickPose.CHARGE_CHIBI -> SidekickAnimClip.CHARGE_CHIBI
                                    else -> SidekickAnimClip.IDLE
                                }
                                Sidekick3dRigCanvas(
                                    character = if (active == SidekickAvatar.ROBLOX_AVATAR) RigCharacterType.ROBLOX_R15_3D else RigCharacterType.MORA_ANIME_3D,
                                    animClip = studioClip,
                                    yawOverrideDeg = SidekickAiStore.customYawDeg,
                                    autoSpin = studioClip == SidekickAnimClip.SPIN,
                                    isSpeaking = SidekickVoiceEngine.isSpeaking,
                                    mouthOpen = SidekickVoiceEngine.mouthOpen,
                                    mouthViseme = SidekickVoiceEngine.mouthViseme,
                                    isCharging = currentPose == SidekickPose.CHARGE_CHIBI,
                                    accentColor = active.accentColor,
                                    moraSkin = SidekickAiStore.moraSkin,
                                    animDefId = SidekickAiStore.activeAnimDefId,
                                    jiggleEnabled = SidekickAiStore.jiggleEnabled,
                                    jigglePulseSeq = SidekickAiStore.jigglePulseSeq,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                SidekickAvatarPortrait(
                                    avatar = active,
                                    size = 148.dp,
                                    mood = mood,
                                    flippedToBack = SidekickAiStore.flippedToBack,
                                    spinIndex = SidekickAiStore.robloxSpinIndex,
                                    showRing = true
                                )
                            }
                        }

                        Text(
                            text = if (active != SidekickAvatar.CYBER_ORB) "Drag sideways to rotate 360° • Tap for next animation" else "Tap to cycle mood",
                            color = Color.White.copy(alpha = 0.56f),
                            fontSize = 10.sp
                        )

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.8.dp, active.accentColor.copy(alpha = 0.45f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "\"$speech\"",
                                color = Color.White.copy(alpha = 0.94f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Inline TALK button with live mouth lip-sync (stays right here — does NOT launch Jarvis!)
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(active.accentColor.copy(alpha = 0.30f))
                                    .border(1.dp, active.accentColor.copy(alpha = 0.85f), CircleShape)
                                    .clickable {
                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                        if (hasMicPermission) {
                                            SidekickVoiceEngine.startListening(ctx)
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("sidekick_talk_inline_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (SidekickVoiceEngine.isListening) "Listening..." else "Talk",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable {
                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                        SidekickVoiceEngine.speak(
                                            ctx,
                                            "Hi! I'm ${active.displayName}, live in 3D with full lip-sync animation!",
                                            SidekickMood.VICTORY
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFFACC15), modifier = Modifier.size(15.dp))
                                Text("Say Hi", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (onOpenJarvisVoice != null) {
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                        .clickable {
                                            onDismiss()
                                            onOpenJarvisVoice()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Jarvis", color = Color.White.copy(alpha = 0.72f), fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }

                // Full 3D Animation Clip Selector (works on BOTH Mora & Roblox!)
                if (active != SidekickAvatar.CYBER_ORB) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = "${active.displayName.uppercase()} 3D ANIMATIONS",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SidekickPose.entries.forEach { pose ->
                                val selected = currentPose == pose
                                val chipAccent = if (pose == SidekickPose.CHARGE_CHIBI) Color(0xFF34C759) else active.accentColor
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (selected) chipAccent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.07f))
                                        .border(
                                            width = if (selected) 1.3.dp else 0.7.dp,
                                            color = if (selected) chipAccent else Color.White.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(11.dp)
                                        )
                                        .clickable {
                                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                                            SidekickAiStore.setPose(ctx, pose)
                                        }
                                        .padding(vertical = 8.dp, horizontal = 12.dp)
                                        .testTag("sidekick_pose_${pose.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pose.label,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.76f),
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        val activeSkin = SidekickAiStore.moraSkin
                        val activeAnimId = SidekickAiStore.activeAnimDefId
                        val jiggleOn = SidekickAiStore.jiggleEnabled
                        var animCategory by remember { mutableStateOf<SidekickAnimCategory?>(null) }
                        var animSearch by remember { mutableStateOf("") }
                        val filteredAnims = remember(animCategory, animSearch) {
                            SidekickAnimCatalog.search(animSearch, animCategory)
                        }

                        // Mora RedMagic Skin Selector (Classic Peach-Pink vs Silver-Pink Wuthering)
                        if (active == SidekickAvatar.ANIME_3D_GIRL) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MoraSkin.entries.forEach { skin ->
                                    val skinSelected = activeSkin == skin
                                    val skinAccent = if (skin == MoraSkin.CLASSIC_PINK) Color(0xFFFF7A9E) else Color(0xFFE5E7EB)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (skinSelected) skinAccent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                                            .border(
                                                if (skinSelected) 1.3.dp else 0.7.dp,
                                                if (skinSelected) skinAccent else Color.White.copy(alpha = 0.16f),
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                                SidekickAiStore.setMoraSkin(ctx, skin)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("sidekick_mora_skin_${skin.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = skin.label,
                                            color = if (skinSelected) Color.White else Color.White.copy(alpha = 0.74f),
                                            fontSize = 11.sp,
                                            fontWeight = if (skinSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Jiggle Physics Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Secondary Jiggle Physics",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Hair, horns, skirt & elastic bounce • ${SidekickAnimCatalog.totalCount} moves",
                                    color = Color.White.copy(alpha = 0.56f),
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = jiggleOn,
                                onCheckedChange = {
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    SidekickAiStore.setJiggleEnabled(ctx, it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = active.accentColor
                                ),
                                modifier = Modifier.testTag("sidekick_jiggle_switch")
                            )
                        }

                        // Searchable 108-Animation Library
                        OutlinedTextField(
                            value = animSearch,
                            onValueChange = { animSearch = it },
                            placeholder = { Text("Search ${SidekickAnimCatalog.totalCount} animations...", fontSize = 11.5.sp, color = Color.White.copy(0.45f)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = active.accentColor,
                                unfocusedBorderColor = Color.White.copy(0.16f),
                                focusedContainerColor = Color.White.copy(0.06f),
                                unfocusedContainerColor = Color.White.copy(0.04f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("sidekick_anim_search")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val catOptions = remember { listOf<SidekickAnimCategory?>(null) + SidekickAnimCategory.entries }
                            catOptions.forEach { cat ->
                                val isSel = animCategory == cat
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(if (isSel) active.accentColor.copy(0.32f) else Color.White.copy(0.07f))
                                        .border(0.8.dp, if (isSel) active.accentColor else Color.White.copy(0.15f), CircleShape)
                                        .clickable { animCategory = cat }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cat?.label ?: "All (${SidekickAnimCatalog.totalCount})",
                                        color = if (isSel) Color.White else Color.White.copy(0.75f),
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Compact horizontally scrollable 2-row animation chip strip
                        val chunkedRows = remember(filteredAnims) {
                            val topRow = filteredAnims.filterIndexed { i, _ -> i % 2 == 0 }
                            val botRow = filteredAnims.filterIndexed { i, _ -> i % 2 == 1 }
                            listOf(topRow, botRow)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            chunkedRows.forEach { rowItems ->
                                if (rowItems.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        rowItems.forEach { def ->
                                            val isDefSel = activeAnimId == def.id
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isDefSel) active.accentColor.copy(0.36f) else Color.White.copy(0.07f))
                                                    .border(
                                                        if (isDefSel) 1.2.dp else 0.6.dp,
                                                        if (isDefSel) active.accentColor else Color.White.copy(0.14f),
                                                        RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable {
                                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                                        SidekickAiStore.setCatalogAnimation(ctx, def.id)
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                                    .testTag("sidekick_anim_${def.id}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = def.label,
                                                    color = if (isDefSel) Color.White else Color.White.copy(0.80f),
                                                    fontSize = 10.5.sp,
                                                    fontWeight = if (isDefSel) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val overlayEnabled by com.xos20.launcher.sidekick.SidekickOverlayPrefs.enabledFlow.collectAsState()
                        LaunchedEffect(Unit) {
                            com.xos20.launcher.sidekick.SidekickOverlayPrefs.isOverlayEnabled(ctx)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (overlayEnabled) Color(0xFF22C55E).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
                                    .border(
                                        1.dp,
                                        if (overlayEnabled) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.20f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        if (!android.provider.Settings.canDrawOverlays(ctx)) {
                                            runCatching {
                                                ctx.startActivity(
                                                    android.content.Intent(
                                                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                        android.net.Uri.parse("package:${ctx.packageName}")
                                                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        } else {
                                            val next = !overlayEnabled
                                            com.xos20.launcher.sidekick.SidekickOverlayPrefs.setOverlayEnabled(ctx, next)
                                            com.xos20.launcher.sidekick.SidekickOverlayService.syncService(ctx)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                    .testTag("sidekick_overlay_toggle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (overlayEnabled) "Cross-App Overlay ON" else "Enable Cross-App Overlay",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.09f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        runCatching {
                                            ctx.startActivity(
                                                android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                    .testTag("sidekick_accessibility_shortcut"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Smart Perch",
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Avatar Picker Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SidekickAvatar.entries.forEach { option ->
                        val isSelected = option == active
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isSelected) option.accentColor.copy(alpha = 0.20f)
                                    else Color.White.copy(alpha = 0.06f)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.8.dp,
                                    color = if (isSelected) option.accentColor else Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    SidekickAiStore.selectAvatar(ctx, option)
                                }
                                .padding(9.dp)
                                .testTag("sidekick_pick_${option.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                SidekickAvatarPortrait(
                                    avatar = option,
                                    size = 68.dp,
                                    mood = if (isSelected) mood else SidekickMood.IDLE,
                                    showRing = isSelected,
                                    animate3d = isSelected
                                )
                            }
                            Text(
                                text = option.displayName,
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = option.subtitle,
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Trigger Modes
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "APPEARANCE TRIGGER MODE",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SidekickTriggerMode.entries.forEach { m ->
                            val selected = SidekickAiStore.triggerMode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) active.accentColor.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.07f))
                                    .border(
                                        width = if (selected) 1.3.dp else 0.7.dp,
                                        color = if (selected) active.accentColor else Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                        if (m == SidekickTriggerMode.WAKE_WORD && !hasMicPermission) {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        } else {
                                            SidekickAiStore.setTriggerMode(ctx, m)
                                        }
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                                    .testTag("sidekick_mode_${m.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = m.label,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    when (SidekickAiStore.triggerMode) {
                        SidekickTriggerMode.WAKE_WORD -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (hasMicPermission) Color(0xFF34C759).copy(alpha = 0.14f)
                                        else Color(0xFFFF9500).copy(alpha = 0.16f)
                                    )
                                    .clickable(enabled = !hasMicPermission) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    if (hasMicPermission) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                    contentDescription = null,
                                    tint = if (hasMicPermission) Color(0xFF34C759) else Color(0xFFFF9500),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (hasMicPermission) "Listening for \"Hey Mora\" or \"Hey Jarvis\""
                                    else "Tap to grant Microphone permission for wake word",
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        SidekickTriggerMode.HOLD_SEARCH -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF38BDF8).copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.TouchApp, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Long-press the Home Search pill to summon ${active.displayName}",
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        else -> Unit
                    }
                }

                // Toggles + Size slider
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    SidekickToggleRow(
                        title = "Auto Roam & Sit on Dock",
                        subtitle = "Walks across dock, sits with legs dangling & charges as Chibi",
                        checked = SidekickAiStore.patrolEnabled,
                        accent = active.accentColor,
                        onCheckedChange = { SidekickAiStore.setPatrolEnabled(ctx, it) },
                        testTag = "sidekick_toggle_patrol"
                    )
                    SidekickToggleRow(
                        title = "Show in Game Arena",
                        subtitle = "Displays active mascot inside Void Arena",
                        checked = SidekickAiStore.showInArena,
                        accent = active.accentColor,
                        onCheckedChange = { SidekickAiStore.setShowInArena(ctx, it) },
                        testTag = "sidekick_toggle_arena"
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Companion Size", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${SidekickAiStore.companionSizeDp.roundToInt()} dp",
                            color = active.accentColor,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = SidekickAiStore.companionSizeDp,
                        onValueChange = { SidekickAiStore.setCompanionSizeDp(ctx, it) },
                        valueRange = 96f..178f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = active.accentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.testTag("sidekick_size_slider")
                    )
                }
            }
        }
    }
}

@Composable
private fun SidekickToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.60f), fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
    }
}
