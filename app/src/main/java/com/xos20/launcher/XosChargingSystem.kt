package com.xos20.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.ToneGenerator
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ChargingStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val origin: String
) {
    C0_GLASS_ORB("C0", "Glass Orb", "Optical lens orb with Low-Temp • Smart • Hyper pill", "Voidy Glass"),
    C1_RING_PULSE("C1", "Ring Pulse", "Breathing halo ring filled to live battery %", "Voidy OS"),
    C2_LIQUID_FILL("C2", "Liquid Fill", "Twin moving liquid waves with rising bubbles", "Voidy Aquamorphic"),
    C3_EDGE_GLOW("C3", "Edge Glow", "Border light sweep settling around screen edges", "Samsung Edge"),
    C4_LIGHTNING_ARC("C4", "Lightning Arc", "Electric plasma arcs triggered on fast charge", "Voidy Hyper"),
    C5_DOT_MATRIX("C5", "Dot-Matrix", "Assembling LED matrix readout & bolt glyph", "Nothing"),
    C6_ORB_CHARGE("C6", "Orb Charge", "Jarvis particles orbiting and condensing to level", "Voidy Jarvis"),
    C7_BUBBLE_RISE("C7", "Bubble Rise", "Luminous Liquid Glass pearls rising from bottom", "Voidy Glass"),
    C8_MINIMAL_PILL("C8", "Minimal Pill", "Top-drop Liquid Glass pill with live charging ETA", "iOS"),
    C9_EVENTS("C9", "Event Reactive", "Adaptive ring, unplug deflation & 100% shimmer", "Voidy Suite");

    companion object {
        fun fromId(id: String?): ChargingStyle = entries.firstOrNull { it.id == id } ?: C0_GLASS_ORB
    }
}

enum class ChargingEventType {
    PLUGGED,
    UNPLUGGED,
    FULL_100,
    PREVIEW
}

enum class ChargingPlugType(val label: String) {
    AC("AC Adapter"),
    USB("USB Power"),
    WIRELESS("Wireless"),
    DOCK("Dock"),
    NONE("Battery")
}

data class ChargingBatteryTelemetry(
    val percent: Int = 78,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val plugType: ChargingPlugType = ChargingPlugType.NONE,
    val isFastCharging: Boolean = false,
    val chargeModeBadge: String = "Smart",
    val currentMa: Int = 0,
    val voltageMv: Int = 0,
    val watts: Float = 0f,
    val temperatureC: Float = 30.0f,
    val chargeCounterMah: Int = 0,
    val estimatedMinutesToFull: Int? = null,
    val healthLabel: String = "Good",
    val healthTips: List<String> = emptyList()
)

data class ChargingConfig(
    val style: ChargingStyle = ChargingStyle.C0_GLASS_ORB,
    val durationMs: Long = 4500L,
    val showOverApps: Boolean = true,
    val soundAndHaptics: Boolean = true,
    val showTimeToFull: Boolean = true,
    val onPlugEnabled: Boolean = true,
    val onUnplugEnabled: Boolean = true,
    val onFullEnabled: Boolean = true
)

data class ChargingOverlayPayload(
    val eventType: ChargingEventType,
    val style: ChargingStyle,
    val telemetry: ChargingBatteryTelemetry,
    val durationMs: Long,
    val showTimeToFull: Boolean,
    val sequenceId: Long = System.nanoTime()
)

object ChargingPrefs {
    private const val PREF = "xos_charging_prefs"
    private const val K_STYLE = "style_id"
    private const val K_DURATION = "duration_ms"
    private const val K_OVER_APPS = "show_over_apps"
    private const val K_SOUND_HAPTICS = "sound_haptics"
    private const val K_ETA = "show_eta"
    private const val K_ON_PLUG = "ev_plug"
    private const val K_ON_UNPLUG = "ev_unplug"
    private const val K_ON_FULL = "ev_full"

    private val _config = MutableStateFlow(ChargingConfig())
    val config: StateFlow<ChargingConfig> = _config.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun load(ctx: Context): ChargingConfig {
        if (!loaded) {
            val sp = prefs(ctx)
            _config.value = ChargingConfig(
                style = ChargingStyle.fromId(sp.getString(K_STYLE, ChargingStyle.C0_GLASS_ORB.id)),
                durationMs = sp.getLong(K_DURATION, 4500L).coerceIn(1500L, 8000L),
                showOverApps = sp.getBoolean(K_OVER_APPS, true),
                soundAndHaptics = sp.getBoolean(K_SOUND_HAPTICS, true),
                showTimeToFull = sp.getBoolean(K_ETA, true),
                onPlugEnabled = sp.getBoolean(K_ON_PLUG, true),
                onUnplugEnabled = sp.getBoolean(K_ON_UNPLUG, true),
                onFullEnabled = sp.getBoolean(K_ON_FULL, true)
            )
            loaded = true
        }
        return _config.value
    }

    fun update(ctx: Context, transform: (ChargingConfig) -> ChargingConfig) {
        val next = transform(load(ctx))
        _config.value = next
        prefs(ctx).edit()
            .putString(K_STYLE, next.style.id)
            .putLong(K_DURATION, next.durationMs.coerceIn(1500L, 8000L))
            .putBoolean(K_OVER_APPS, next.showOverApps)
            .putBoolean(K_SOUND_HAPTICS, next.soundAndHaptics)
            .putBoolean(K_ETA, next.showTimeToFull)
            .putBoolean(K_ON_PLUG, next.onPlugEnabled)
            .putBoolean(K_ON_UNPLUG, next.onUnplugEnabled)
            .putBoolean(K_ON_FULL, next.onFullEnabled)
            .apply()
    }
}

object ChargingBatteryTelemetryReader {
    fun read(ctx: Context, batteryIntent: Intent? = null): ChargingBatteryTelemetry {
        val appCtx = ctx.applicationContext
        val intent = batteryIntent ?: runCatching {
            appCtx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val bm = appCtx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

        val rawLevel = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val rawScale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val intentPct = if (rawLevel >= 0 && rawScale > 0) ((rawLevel * 100f) / rawScale).roundToInt() else -1
        val propPct = runCatching { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) }.getOrNull() ?: -1
        val pct = (if (propPct in 0..100) propPct else if (intentPct in 0..100) intentPct else 80).coerceIn(0, 100)

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL || pct >= 100
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || plugged != 0 || (bm?.isCharging == true)

        val plugType = when {
            (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> ChargingPlugType.AC
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> ChargingPlugType.USB
            (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> ChargingPlugType.WIRELESS
            (plugged and BatteryManager.BATTERY_PLUGGED_DOCK) != 0 -> ChargingPlugType.DOCK
            isCharging -> ChargingPlugType.AC
            else -> ChargingPlugType.NONE
        }

        val voltageMv = (intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0).let {
            if (it in 1..20) it * 1000 else it
        }
        val rawCurrentNow = runCatching { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }.getOrNull() ?: 0
        val rawCurrentAvg = runCatching { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) }.getOrNull() ?: 0
        val currentUa = if (kotlin.math.abs(rawCurrentNow) > 0) rawCurrentNow else rawCurrentAvg
        // Some OEMs report microamperes, others milliamperes
        val currentMa = if (kotlin.math.abs(currentUa) > 20_000) kotlin.math.abs(currentUa) / 1000 else kotlin.math.abs(currentUa)

        val maxCurrentUa = intent?.getIntExtra("max_charging_current", 0)
            ?.takeIf { it > 0 }
            ?: 0
        val maxVoltageUv = intent?.getIntExtra("max_charging_voltage", 0)
            ?.takeIf { it > 0 }
            ?: 0

        val measuredWatts = if (voltageMv > 0 && currentMa > 0) {
            (voltageMv / 1000f) * (currentMa / 1000f)
        } else if (maxCurrentUa > 0 && maxVoltageUv > 0) {
            (maxCurrentUa / 1_000_000f) * (maxVoltageUv / 1_000_000f)
        } else 0f

        val isFastCharging = isCharging && (
            measuredWatts >= 14.5f ||
                currentMa >= 2400 ||
                maxCurrentUa >= 2_500_000 ||
                (plugType == ChargingPlugType.AC && measuredWatts == 0f)
            )

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val temperatureC = (tempTenths / 10f).coerceIn(-10f, 80f)

        val chargeCounterUah = runCatching { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) }.getOrNull() ?: 0
        val chargeCounterMah = (chargeCounterUah / 1000).coerceAtLeast(0)

        val systemEtaMinutes = if (isCharging && !isFull && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ms = runCatching { bm?.computeChargeTimeRemaining() ?: -1L }.getOrDefault(-1L)
            if (ms > 0L) (ms / 60_000L).toInt().coerceAtLeast(1) else null
        } else null

        val fallbackEtaMinutes = if (systemEtaMinutes == null && isCharging && !isFull && pct < 100) {
            val estCapacityMah = when {
                chargeCounterMah > 0 && pct >= 5 -> ((chargeCounterMah * 100f) / pct).roundToInt().coerceIn(1500, 10000)
                else -> 4500
            }
            val remainingMah = estCapacityMah * ((100 - pct) / 100f)
            val effectiveRateMa = when {
                currentMa >= 150 -> currentMa.toFloat()
                plugType == ChargingPlugType.AC -> 2400f
                plugType == ChargingPlugType.WIRELESS -> 1400f
                else -> 750f
            }
            ((remainingMah / effectiveRateMa) * 60f).roundToInt().coerceIn(1, 600)
        } else systemEtaMinutes

        val healthInt = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val healthLabel = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Needs Service"
            else -> "Good"
        }

        val modeBadge = when {
            isFull -> "Full"
            !isCharging -> "Standby"
            temperatureC >= 41f -> "Thermal Guard"
            measuredWatts >= 30f || currentMa >= 4200 -> "Hyper"
            isFastCharging -> "Fast"
            temperatureC <= 26f || measuredWatts in 0.1f..8.5f -> "Low-Temp"
            else -> "Smart"
        }

        val tips = buildList {
            if (temperatureC >= 40f) {
                add("Battery temperature is elevated (${temperatureC.roundToInt()}°C). Remove thick cases during fast charge.")
            } else {
                add("Battery temperature is healthy (${temperatureC.roundToInt()}°C) for optimal longevity.")
            }
            if (isFull) {
                add("Reached 100%. Unplugging avoids prolonged trickle top-up wear.")
            } else if (pct in 80..99 && isCharging) {
                add("Charging slows above 80% automatically to protect lithium cell chemistry.")
            } else if (pct <= 20 && !isCharging) {
                add("Level is below 20%. Plug in soon to avoid deep discharge cycles.")
            }
            if (plugType == ChargingPlugType.USB) {
                add("USB port detected: slower charge rate preserves lower cell heat.")
            } else if (isFastCharging) {
                add("High-rate power delivery active (${if (measuredWatts > 0f) "${measuredWatts.roundToInt()}W" else "Fast AC"}).")
            }
        }

        return ChargingBatteryTelemetry(
            percent = pct,
            isCharging = isCharging,
            isFull = isFull,
            plugType = plugType,
            isFastCharging = isFastCharging,
            chargeModeBadge = modeBadge,
            currentMa = currentMa,
            voltageMv = voltageMv,
            watts = measuredWatts,
            temperatureC = temperatureC,
            chargeCounterMah = chargeCounterMah,
            estimatedMinutesToFull = fallbackEtaMinutes,
            healthLabel = healthLabel,
            healthTips = tips
        )
    }

    fun formatEta(minutes: Int?): String {
        if (minutes == null || minutes <= 0) return ""
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "${h}h ${m}m to full" else "${m} min to full"
    }
}

class XosChargingOverlayWindow(private val ctx: Context) : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private var view: ComposeView? = null
    private var attached = false

    init {
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    fun show(payload: ChargingOverlayPayload, onDismiss: () -> Unit) {
        if (!Settings.canDrawOverlays(ctx) || wm == null) return
        if (attached) detach()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val cv = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(this@XosChargingOverlayWindow)
            setViewTreeSavedStateRegistryOwner(this@XosChargingOverlayWindow)
            setContent {
                ChargingAnimationOverlay(
                    payload = payload,
                    onDone = {
                        detach()
                        onDismiss()
                    }
                )
            }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val manager = wm ?: return
        runCatching {
            manager.addView(cv, lp)
            view = cv
            attached = true
        }
    }

    fun detach() {
        val cv = view ?: return
        runCatching { wm?.removeView(cv) }
        view = null
        attached = false
    }
}

object XosChargingController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _activeInLauncherOverlay = MutableStateFlow<ChargingOverlayPayload?>(null)
    val activeInLauncherOverlay: StateFlow<ChargingOverlayPayload?> = _activeInLauncherOverlay.asStateFlow()

    private val _liveTelemetry = MutableStateFlow(ChargingBatteryTelemetry())
    val liveTelemetry: StateFlow<ChargingBatteryTelemetry> = _liveTelemetry.asStateFlow()

    @Volatile
    private var started = false
    @Volatile
    var isLauncherForeground: Boolean = false
    @Volatile
    private var lastChargingState: Boolean? = null
    @Volatile
    private var lastFullTriggerPct: Int = -1

    private var overlayWindow: XosChargingOverlayWindow? = null
    private var dismissJob: Job? = null
    private var appContext: Context? = null

    fun ensureStarted(ctx: Context) {
        val appCtx = ctx.applicationContext
        appContext = appCtx
        ChargingPrefs.load(appCtx)
        _liveTelemetry.value = ChargingBatteryTelemetryReader.read(appCtx)
        if (started) return
        started = true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val targetCtx = context ?: appCtx
                when (intent?.action) {
                    Intent.ACTION_POWER_CONNECTED -> {
                        val tel = ChargingBatteryTelemetryReader.read(targetCtx)
                        _liveTelemetry.value = tel
                        lastChargingState = true
                        trigger(targetCtx, ChargingEventType.PLUGGED, tel)
                    }
                    Intent.ACTION_POWER_DISCONNECTED -> {
                        val tel = ChargingBatteryTelemetryReader.read(targetCtx)
                        _liveTelemetry.value = tel
                        lastChargingState = false
                        lastFullTriggerPct = -1
                        trigger(targetCtx, ChargingEventType.UNPLUGGED, tel)
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val tel = ChargingBatteryTelemetryReader.read(targetCtx, intent)
                        _liveTelemetry.value = tel
                        if (tel.isCharging && tel.percent >= 100 && lastFullTriggerPct < 100) {
                            lastFullTriggerPct = 100
                            trigger(targetCtx, ChargingEventType.FULL_100, tel)
                        } else if (tel.percent < 99) {
                            lastFullTriggerPct = tel.percent
                        }
                        lastChargingState = tel.isCharging
                    }
                }
            }
        }
        runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                appCtx,
                receiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    fun triggerPreview(
        ctx: Context,
        style: ChargingStyle = ChargingPrefs.load(ctx).style,
        eventType: ChargingEventType = ChargingEventType.PREVIEW,
        forceRoute1Overlay: Boolean = false
    ) {
        val tel = ChargingBatteryTelemetryReader.read(ctx).let { real ->
            if (eventType == ChargingEventType.FULL_100) {
                real.copy(percent = 100, isCharging = true, isFull = true, chargeModeBadge = "Full")
            } else {
                real
            }
        }
        _liveTelemetry.value = tel
        trigger(
            ctx = ctx,
            eventType = eventType,
            telemetry = tel,
            styleOverride = style,
            forceOverlayWindow = forceRoute1Overlay,
            ignoreEventToggles = true
        )
    }

    fun dismiss() {
        dismissJob?.cancel()
        _activeInLauncherOverlay.value = null
        Handler(Looper.getMainLooper()).post { overlayWindow?.detach() }
    }

    private fun trigger(
        ctx: Context,
        eventType: ChargingEventType,
        telemetry: ChargingBatteryTelemetry,
        styleOverride: ChargingStyle? = null,
        forceOverlayWindow: Boolean = false,
        ignoreEventToggles: Boolean = false
    ) {
        val appCtx = ctx.applicationContext
        val cfg = ChargingPrefs.load(appCtx)
        if (!ignoreEventToggles) {
            when (eventType) {
                ChargingEventType.PLUGGED -> if (!cfg.onPlugEnabled) return
                ChargingEventType.UNPLUGGED -> if (!cfg.onUnplugEnabled) return
                ChargingEventType.FULL_100 -> if (!cfg.onFullEnabled) return
                ChargingEventType.PREVIEW -> Unit
            }
        }

        val activeStyle = styleOverride ?: cfg.style
        val payload = ChargingOverlayPayload(
            eventType = eventType,
            style = activeStyle,
            telemetry = telemetry,
            durationMs = cfg.durationMs,
            showTimeToFull = cfg.showTimeToFull
        )

        // Route 3: Always publish a Dynamic Bar charging card + haptic/chime
        publishDynamicBarCard(appCtx, payload)
        if (cfg.soundAndHaptics) {
            playChargeFeedback(appCtx, eventType)
        }

        // Route 1: System overlay over any app for durationMs (when overlay permission granted & showOverApps enabled)
        val canRoute1 = Settings.canDrawOverlays(appCtx) && cfg.showOverApps && (!isLauncherForeground || forceOverlayWindow)
        if (canRoute1) {
            Handler(Looper.getMainLooper()).post {
                val win = overlayWindow ?: XosChargingOverlayWindow(appCtx).also { overlayWindow = it }
                win.show(payload) {
                    _activeInLauncherOverlay.value = null
                }
            }
            dismissJob?.cancel()
            dismissJob = scope.launch {
                delay(cfg.durationMs)
                Handler(Looper.getMainLooper()).post { overlayWindow?.detach() }
            }
            return
        }

        // Route 2: In-launcher full-screen overlay
        _activeInLauncherOverlay.value = payload
        dismissJob?.cancel()
        dismissJob = scope.launch {
            delay(cfg.durationMs)
            if (_activeInLauncherOverlay.value?.sequenceId == payload.sequenceId) {
                _activeInLauncherOverlay.value = null
            }
        }
    }

    private fun publishDynamicBarCard(ctx: Context, payload: ChargingOverlayPayload) {
        val tel = payload.telemetry
        val etaText = if (payload.showTimeToFull && tel.isCharging && !tel.isFull) {
            ChargingBatteryTelemetryReader.formatEta(tel.estimatedMinutesToFull)
        } else ""
        val title = when (payload.eventType) {
            ChargingEventType.UNPLUGGED -> "Unplugged • ${tel.percent}%"
            ChargingEventType.FULL_100 -> "Fully Charged • 100%"
            else -> "${tel.chargeModeBadge} Charging • ${tel.percent}%"
        }
        val subtitle = buildString {
            append(tel.plugType.label)
            if (tel.watts >= 1f) append(" • ${tel.watts.roundToInt()}W")
            if (etaText.isNotBlank()) append(" • $etaText")
        }
        val accent = when (payload.eventType) {
            ChargingEventType.UNPLUGGED -> Color(0xFFF59E0B)
            ChargingEventType.FULL_100 -> Color(0xFF10B981)
            else -> if (tel.isFastCharging) Color(0xFF38BDF8) else Color(0xFF34C759)
        }
        DynamicBarController.postSystemTransient(
            BarCard(
                id = "sys_chg_${payload.eventType.name.lowercase()}",
                sourceKey = "system",
                kind = BarKind.SYSTEM,
                priority = 59,
                title = title,
                subtitle = subtitle,
                isLive = false,
                isPassiveEvent = true,
                progress = tel.percent / 100f,
                accentColor = accent,
                onCancel = { DynamicBarLiveSignals.systemTransientCard.value = null }
            ),
            durationMs = payload.durationMs.coerceAtLeast(2500L)
        )
    }

    private fun playChargeFeedback(ctx: Context, eventType: ChargingEventType) {
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vib != null && vib.hasVibrator()) {
                when (eventType) {
                    ChargingEventType.FULL_100 -> {
                        // Gentle double haptic on 100% full
                        vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 42, 95, 58), intArrayOf(0, 140, 0, 200), -1))
                    }
                    ChargingEventType.UNPLUGGED -> {
                        vib.vibrate(VibrationEffect.createOneShot(28, 100))
                    }
                    else -> {
                        vib.vibrate(VibrationEffect.createOneShot(45, 165))
                    }
                }
            }
        }
        // Optional subtle chime via ToneGenerator when system sound is unmuted
        runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null && am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
                val toneType = when (eventType) {
                    ChargingEventType.FULL_100 -> ToneGenerator.TONE_PROP_ACK
                    ChargingEventType.UNPLUGGED -> ToneGenerator.TONE_PROP_NACK
                    else -> ToneGenerator.TONE_PROP_BEEP2
                }
                tone.startTone(toneType, 160)
                Handler(Looper.getMainLooper()).postDelayed({ runCatching { tone.release() } }, 260)
            }
        }
    }
}

private data class ChargeOrbParticle(
    val angleOffset: Float,
    val radiusFactor: Float,
    val sizeDp: Float,
    val speedFactor: Float,
    val alpha: Float
)

private data class ChargeBubbleSeed(
    val xFrac: Float,
    val speed: Float,
    val phase: Float,
    val radiusDp: Float,
    val wobbleAmp: Float
)

@Composable
fun ChargingAnimationOverlay(
    payload: ChargingOverlayPayload,
    onDone: () -> Unit,
    onOpenSettings: (() -> Unit)? = null
) {
    if (payload.style == ChargingStyle.C0_GLASS_ORB) {
        GlassOrbChargingOverlay(
            payload = payload,
            onDone = onDone,
            onOpenSettings = onOpenSettings
        )
        return
    }
    val tel = payload.telemetry
    val isUnplug = payload.eventType == ChargingEventType.UNPLUGGED
    val isFull = payload.eventType == ChargingEventType.FULL_100 || (tel.isFull && !isUnplug)
    val style = if (payload.style == ChargingStyle.C9_EVENTS) {
        ChargingStyle.C9_EVENTS
    } else {
        payload.style
    }

    val motionDef = remember(style) { MotionCatalog.byId(style.id) }
    val reduce = MotionPrefs.reduce

    // Progress animates to live percentage, or deflates with soft bounce on unplug (C9)
    val targetLevel = (tel.percent.coerceIn(0, 100)) / 100f
    val animProgress = remember(payload.sequenceId) { Animatable(if (isUnplug) targetLevel else 0f) }
    val appearScale = remember(payload.sequenceId) { Animatable(if (reduce) 1f else 0.86f) }

    LaunchedEffect(payload.sequenceId) {
        launch {
            appearScale.animateTo(
                targetValue = 1f,
                animationSpec = if (reduce) tween(120) else MotionCatalog.C8.spec()
            )
        }
        launch {
            if (isUnplug) {
                animProgress.animateTo(
                    targetValue = (targetLevel * 0.65f).coerceAtLeast(0.08f),
                    animationSpec = spring(dampingRatio = 0.56f, stiffness = 240f)
                )
            } else {
                animProgress.animateTo(
                    targetValue = targetLevel,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 210f)
                )
            }
        }
        delay(payload.durationMs)
        onDone()
    }

    val infinite = rememberInfiniteTransition(label = "charge_fx")
    val continuousPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val breath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )

    // Pre-allocated particle pools (zero per-frame allocations)
    val orbParticles = remember {
        List(36) { idx ->
            ChargeOrbParticle(
                angleOffset = (idx * (2f * PI.toFloat() / 36f)),
                radiusFactor = 0.76f + (idx % 5) * 0.065f,
                sizeDp = 2.5f + (idx % 4) * 1.1f,
                speedFactor = 0.7f + (idx % 3) * 0.35f,
                alpha = 0.45f + (idx % 5) * 0.11f
            )
        }
    }
    val bubbleSeeds = remember {
        List(26) { idx ->
            ChargeBubbleSeed(
                xFrac = ((idx * 37) % 100) / 100f,
                speed = 0.55f + (idx % 5) * 0.22f,
                phase = ((idx * 19) % 100) / 100f,
                radiusDp = 4f + (idx % 6) * 2.5f,
                wobbleAmp = 8f + (idx % 4) * 5f
            )
        }
    }

    val accentA = when {
        isUnplug -> Color(0xFFF59E0B)
        isFull -> Color(0xFF10B981)
        tel.isFastCharging -> Color(0xFF38BDF8)
        else -> Color(0xFF30E39A)
    }
    val accentB = when {
        isUnplug -> Color(0xFFEF4444)
        isFull -> Color(0xFF34D399)
        tel.isFastCharging -> Color(0xFF818CF8)
        else -> Color(0xFF5CE1FF)
    }

    val etaString = remember(payload.sequenceId) {
        if (payload.showTimeToFull && tel.isCharging && !tel.isFull && !isUnplug) {
            ChargingBatteryTelemetryReader.formatEta(tel.estimatedMinutesToFull)
        } else ""
    }

    // Mode badge morph (C9)
    val badgeState = remember(payload.sequenceId) { mutableStateOf(if (isUnplug) "Disconnected" else tel.plugType.label) }
    LaunchedEffect(payload.sequenceId) {
        if (!isUnplug) {
            delay(650L)
            badgeState.value = "${tel.chargeModeBadge} Charge"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (style == ChargingStyle.C8_MINIMAL_PILL) 0.24f else 0.74f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onDone() }
            .testTag("charging_animation_overlay")
    ) {
        // Style C3 Edge Glow renders across full display border
        if (style == ChargingStyle.C3_EDGE_GLOW || isFull) {
            Canvas(Modifier.fillMaxSize()) {
                val strokePx = if (style == ChargingStyle.C3_EDGE_GLOW) 14.dp.toPx() else 8.dp.toPx()
                val cr = 36.dp.toPx()
                val angleDeg = continuousPhase * 360f
                val sweep = if (isFull) {
                    listOf(Color(0xFF10B981), Color(0xFFFDE047), Color(0xFF34D399), Color(0xFF10B981))
                } else {
                    listOf(accentA.copy(alpha = 0.08f), accentA, accentB, accentA.copy(alpha = 0.08f))
                }
                drawRoundRect(
                    brush = Brush.sweepGradient(sweep, center = center),
                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(width = strokePx)
                )
                if (style == ChargingStyle.C3_EDGE_GLOW) {
                    val perimeterX = center.x + (size.width * 0.44f) * cos(angleDeg * PI.toFloat() / 180f)
                    val perimeterY = center.y + (size.height * 0.44f) * sin(angleDeg * PI.toFloat() / 180f)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(accentB.copy(alpha = 0.45f), Color.Transparent), Offset(perimeterX, perimeterY), 110.dp.toPx()),
                        radius = 110.dp.toPx(),
                        center = Offset(perimeterX, perimeterY)
                    )
                }
            }
        }

        // Style C7 Bubble Rise renders across lower screen
        if (style == ChargingStyle.C7_BUBBLE_RISE) {
            Canvas(Modifier.fillMaxSize()) {
                bubbleSeeds.forEach { seed ->
                    val yProg = ((continuousPhase * seed.speed + seed.phase) % 1f)
                    val y = size.height * (1.05f - yProg * 0.92f)
                    val wobble = sin((continuousPhase * 4f + seed.phase) * 2f * PI.toFloat()) * seed.wobbleAmp.dp.toPx()
                    val x = (seed.xFrac * size.width) + wobble
                    val r = seed.radiusDp.dp.toPx()
                    val fade = (1f - yProg).coerceIn(0f, 1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.45f * fade), accentA.copy(alpha = 0.20f * fade), Color.Transparent),
                            center = Offset(x - r * 0.25f, y - r * 0.25f),
                            radius = r * 1.4f
                        ),
                        radius = r,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.42f * fade),
                        radius = r,
                        center = Offset(x, y),
                        style = Stroke(1.2.dp.toPx())
                    )
                }
            }
        }

        if (style == ChargingStyle.C8_MINIMAL_PILL) {
            // Top-drop Liquid Glass pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp, start = 20.dp, end = 20.dp)
                    .graphicsLayer {
                        scaleX = appearScale.value
                        scaleY = appearScale.value
                        translationY = (1f - appearScale.value) * -60f
                    }
                    .clip(CircleShape)
                    .background(Color(0xD8111827))
                    .border(1.dp, accentA.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accentA.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isUnplug) Icons.Rounded.PowerOff else Icons.Rounded.Bolt,
                            contentDescription = "Charging status",
                            tint = accentA,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${(animProgress.value * 100f).roundToInt()}%",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = badgeState.value,
                                color = accentA,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (etaString.isNotBlank()) {
                            Text(
                                text = etaString,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
        } else {
            // Centered showcase card / ring / orb / liquid / dot matrix
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        scaleX = appearScale.value * (if (style == ChargingStyle.C1_RING_PULSE && !reduce) breath else 1f)
                        scaleY = appearScale.value * (if (style == ChargingStyle.C1_RING_PULSE && !reduce) breath else 1f)
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(236.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (style) {
                        ChargingStyle.C2_LIQUID_FILL -> {
                            val wavePath = remember { Path() }
                            val clipCircle = remember { Path() }
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension * 0.44f
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                drawCircle(
                                    color = accentA.copy(alpha = 0.12f),
                                    radius = r + 14.dp.toPx()
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.16f),
                                    radius = r,
                                    style = Stroke(3.dp.toPx())
                                )
                                clipCircle.reset()
                                clipCircle.addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r))
                                clipPath(clipCircle) {
                                    val levelY = cy + r - (2f * r * animProgress.value)
                                    wavePath.reset()
                                    wavePath.moveTo(cx - r, cy + r + 10f)
                                    val step = 12f
                                    var x = cx - r
                                    while (x <= cx + r + step) {
                                        val normX = (x - (cx - r)) / (2f * r)
                                        val y = levelY +
                                            sin((normX * 2f + continuousPhase * 2f) * PI.toFloat()) * 7.dp.toPx() +
                                            cos((normX * 3f - continuousPhase * 2f) * PI.toFloat()) * 4.dp.toPx()
                                        wavePath.lineTo(x, y)
                                        x += step
                                    }
                                    wavePath.lineTo(cx + r, cy + r + 10f)
                                    wavePath.close()
                                    drawPath(
                                        path = wavePath,
                                        brush = Brush.verticalGradient(listOf(accentB.copy(alpha = 0.72f), accentA.copy(alpha = 0.90f)))
                                    )
                                }
                            }
                        }

                        ChargingStyle.C4_LIGHTNING_ARC -> {
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension * 0.41f
                                drawCircle(
                                    brush = Brush.radialGradient(listOf(accentA.copy(alpha = 0.25f), Color.Transparent)),
                                    radius = r * 1.25f
                                )
                                drawCircle(Color.White.copy(alpha = 0.14f), r, style = Stroke(8.dp.toPx()))
                                drawArc(
                                    brush = Brush.sweepGradient(listOf(accentA, accentB, Color.White, accentA)),
                                    startAngle = -90f,
                                    sweepAngle = 360f * animProgress.value,
                                    useCenter = false,
                                    topLeft = Offset(center.x - r, center.y - r),
                                    size = Size(r * 2f, r * 2f),
                                    style = Stroke(10.dp.toPx(), cap = StrokeCap.Round)
                                )
                                // Electric plasma arcs reaching into the ring
                                val boltCount = if (tel.isFastCharging) 8 else 4
                                for (i in 0 until boltCount) {
                                    val baseAng = (i * (360f / boltCount) + continuousPhase * 360f) * PI.toFloat() / 180f
                                    val outerR = r * 1.22f
                                    val midR = r * 1.07f
                                    val jitter = sin((continuousPhase * 12f + i) * PI.toFloat()) * 0.14f
                                    val p0 = Offset(center.x + cos(baseAng) * outerR, center.y + sin(baseAng) * outerR)
                                    val p1 = Offset(center.x + cos(baseAng + jitter) * midR, center.y + sin(baseAng + jitter) * midR)
                                    val p2 = Offset(center.x + cos(baseAng) * (r * 0.96f), center.y + sin(baseAng) * (r * 0.96f))
                                    drawLine(Color.White.copy(alpha = 0.85f), p0, p1, strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
                                    drawLine(accentB, p1, p2, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                                }
                            }
                        }

                        ChargingStyle.C5_DOT_MATRIX -> {
                            Canvas(Modifier.fillMaxSize()) {
                                val cols = 15
                                val rows = 15
                                val cell = size.minDimension / cols
                                val centerIdx = 7f
                                val assembleProgress = ((appearScale.value - 0.86f) / 0.14f).coerceIn(0f, 1f)
                                for (row in 0 until rows) {
                                    for (col in 0 until cols) {
                                        val dx = col - centerIdx
                                        val dy = row - centerIdx
                                        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                                        if (dist <= 6.8f && dist >= 4.4f) {
                                            val angle = (kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat() * 180f / PI.toFloat() + 450f) % 360f
                                            val lit = angle <= 360f * animProgress.value
                                            val dotR = (cell * 0.28f) * (0.4f + 0.6f * assembleProgress)
                                            drawCircle(
                                                color = if (lit) Color.White else Color.White.copy(alpha = 0.16f),
                                                radius = dotR,
                                                center = Offset((col + 0.5f) * cell, (row + 0.5f) * cell)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ChargingStyle.C6_ORB_CHARGE -> {
                            Canvas(Modifier.fillMaxSize()) {
                                val baseR = size.minDimension * 0.40f
                                drawCircle(
                                    brush = Brush.radialGradient(listOf(Color(0xFF38BDF8).copy(alpha = 0.30f), Color.Transparent)),
                                    radius = baseR * 1.25f
                                )
                                val litCount = (orbParticles.size * animProgress.value).roundToInt()
                                orbParticles.forEachIndexed { idx, p ->
                                    val ang = p.angleOffset + continuousPhase * 2f * PI.toFloat() * p.speedFactor
                                    val rad = baseR * p.radiusFactor
                                    val cx = center.x + cos(ang) * rad
                                    val cy = center.y + sin(ang) * rad
                                    val active = idx <= litCount
                                    drawCircle(
                                        color = if (active) Color(0xFFE0F2FE).copy(alpha = p.alpha) else Color(0xFF38BDF8).copy(alpha = 0.18f),
                                        radius = p.sizeDp.dp.toPx() * (if (active) 1.15f else 0.75f),
                                        center = Offset(cx, cy)
                                    )
                                }
                            }
                        }

                        else -> {
                            // C1 Ring Pulse, C3 center gauge, C7 center gauge, C9 Event ring
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension * 0.41f
                                drawCircle(
                                    brush = Brush.radialGradient(listOf(accentA.copy(alpha = 0.24f), Color.Transparent)),
                                    radius = r * 1.22f
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.15f),
                                    radius = r,
                                    style = Stroke(12.dp.toPx())
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(listOf(accentA, accentB, accentA)),
                                    startAngle = -90f,
                                    sweepAngle = 360f * animProgress.value,
                                    useCenter = false,
                                    topLeft = Offset(center.x - r, center.y - r),
                                    size = Size(r * 2f, r * 2f),
                                    style = Stroke(13.dp.toPx(), cap = StrokeCap.Round)
                                )
                                if (isFull) {
                                    // C9 Full-charge shimmer highlight traveling along arc
                                    val sweepAngle = continuousPhase * 360f
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.85f),
                                        startAngle = sweepAngle,
                                        sweepAngle = 36f,
                                        useCenter = false,
                                        topLeft = Offset(center.x - r, center.y - r),
                                        size = Size(r * 2f, r * 2f),
                                        style = Stroke(14.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = when {
                                isUnplug -> Icons.Rounded.PowerOff
                                isFull -> Icons.Rounded.CheckCircle
                                else -> Icons.Rounded.Bolt
                            },
                            contentDescription = null,
                            tint = accentA,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "${(animProgress.value * 100f).roundToInt()}%",
                            color = Color.White,
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isFull) "Charged" else if (isUnplug) "Unplugged" else tel.plugType.label,
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Mode badge morph (C9) + real wattage + time to full
                AnimatedContent(
                    targetState = badgeState.value,
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(initialScale = 0.9f)) togetherWith
                            (fadeOut(tween(180)) + scaleOut(targetScale = 0.9f))
                    },
                    label = "charge_badge_morph"
                ) { badgeText ->
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, accentA.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = accentA,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (tel.watts >= 1f && !isUnplug) {
                            Text(
                                text = "• ${tel.watts.roundToInt()}W",
                                color = Color.White.copy(alpha = 0.86f),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (etaString.isNotBlank()) {
                    Text(
                        text = etaString,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun XosChargingOverlayHost(onOpenSettings: (() -> Unit)? = null) {
    val active by XosChargingController.activeInLauncherOverlay.collectAsState()
    val payload = active
    AnimatedVisibility(
        visible = payload != null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(220))
    ) {
        if (payload != null) {
            ChargingAnimationOverlay(
                payload = payload,
                onDone = { XosChargingController.dismiss() },
                onOpenSettings = onOpenSettings
            )
        }
    }
}

@Composable
fun ChargingSettingsScreen(
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val cfg by ChargingPrefs.config.collectAsState()
    val telemetry by XosChargingController.liveTelemetry.collectAsState()
    val hasOverlayPerm = remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }

    LaunchedEffect(Unit) {
        ChargingPrefs.load(ctx)
        XosChargingController.ensureStarted(ctx)
        hasOverlayPerm.value = Settings.canDrawOverlays(ctx)
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(48.dp).testTag("charging_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                        }
                        Column {
                            Text("Charging Animations", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("10 styles • Real BatteryManager telemetry", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                        }
                    }
                    Button(
                        onClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Confirm)
                            XosChargingController.triggerPreview(ctx, cfg.style, ChargingEventType.PREVIEW)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        modifier = Modifier.height(44.dp).testTag("charging_preview_btn")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Live telemetry card
            item(key = "telemetry") {
                val eta = ChargingBatteryTelemetryReader.formatEta(telemetry.estimatedMinutesToFull)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color(0xFF34D399).copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.BatteryChargingFull, null, tint = Color(0xFF34D399), modifier = Modifier.size(22.dp))
                            Text(
                                "${telemetry.percent}% • ${if (telemetry.isCharging) telemetry.chargeModeBadge else "On Battery"}",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            telemetry.plugType.label,
                            color = Color(0xFF38BDF8),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        buildString {
                            append("Temp ${telemetry.temperatureC.roundToInt()}°C")
                            append(" • Health: ${telemetry.healthLabel}")
                            if (telemetry.currentMa > 0) append(" • ${telemetry.currentMa} mA")
                            if (telemetry.watts >= 1f) append(" (${telemetry.watts.roundToInt()}W)")
                            if (eta.isNotBlank()) append(" • $eta")
                        },
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { XosChargingController.triggerPreview(ctx, cfg.style, ChargingEventType.UNPLUGGED) },
                            modifier = Modifier.weight(1f).height(44.dp).testTag("charging_test_unplug_btn")
                        ) {
                            Icon(Icons.Rounded.PowerOff, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test Unplug", color = Color.White, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { XosChargingController.triggerPreview(ctx, cfg.style, ChargingEventType.FULL_100) },
                            modifier = Modifier.weight(1f).height(44.dp).testTag("charging_test_full_btn")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test 100%", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Style carousel C0..C9
            item(key = "styles_header") {
                Text("Animation Styles (C0–C9)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            items(ChargingStyle.entries, key = { it.id }) { style ->
                val selected = cfg.style == style
                val styleIcon: ImageVector = when (style) {
                    ChargingStyle.C0_GLASS_ORB -> Icons.Rounded.Bolt
                    ChargingStyle.C1_RING_PULSE -> Icons.Rounded.RadioButtonChecked
                    ChargingStyle.C2_LIQUID_FILL -> Icons.Rounded.WaterDrop
                    ChargingStyle.C3_EDGE_GLOW -> Icons.Rounded.AutoAwesome
                    ChargingStyle.C4_LIGHTNING_ARC -> Icons.Rounded.ElectricBolt
                    ChargingStyle.C5_DOT_MATRIX -> Icons.Rounded.GridOn
                    ChargingStyle.C6_ORB_CHARGE -> Icons.Rounded.BubbleChart
                    ChargingStyle.C7_BUBBLE_RISE -> Icons.Rounded.BubbleChart
                    ChargingStyle.C8_MINIMAL_PILL -> Icons.Rounded.Power
                    ChargingStyle.C9_EVENTS -> Icons.Rounded.GraphicEq
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (selected) Color(0xFF0EA5E9).copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f))
                        .border(1.dp, if (selected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                        .clickable {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            ChargingPrefs.update(ctx) { it.copy(style = style) }
                            XosChargingController.triggerPreview(ctx, style, ChargingEventType.PREVIEW)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("charging_style_${style.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(styleIcon, null, tint = if (selected) Color(0xFF071324) else Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${style.id} • ${style.title}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(style.origin, color = Color(0xFF38BDF8), fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                        }
                        Text(style.subtitle, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (selected) {
                        Icon(Icons.Rounded.CheckCircle, "Selected", tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Duration & Toggles
            item(key = "controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Schedule, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            Text("Display Duration", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                        Text("${(cfg.durationMs / 1000f)}s", color = Color(0xFF38BDF8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = cfg.durationMs.toFloat(),
                        onValueChange = { ms -> ChargingPrefs.update(ctx) { it.copy(durationMs = ms.roundToInt().toLong()) } },
                        valueRange = 1500f..6000f,
                        steps = 8,
                        colors = SliderDefaults.colors(thumbColor = Color(0xFF38BDF8), activeTrackColor = Color(0xFF38BDF8)),
                        modifier = Modifier.testTag("charging_duration_slider")
                    )

                    ChargingToggleRow(
                        title = "Show Over Other Apps",
                        subtitle = if (hasOverlayPerm.value) "Route 1 overlay window active" else "Tap to grant overlay permission (Route 3/2 active)",
                        checked = cfg.showOverApps,
                        tag = "charging_toggle_over_apps",
                        onCheckedChange = { want ->
                            if (want && !Settings.canDrawOverlays(ctx)) {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                            ChargingPrefs.update(ctx) { it.copy(showOverApps = want) }
                        }
                    )
                    ChargingToggleRow(
                        title = "Sound & Haptics",
                        subtitle = "Chime and pulse patterns on plug, unplug & 100%",
                        checked = cfg.soundAndHaptics,
                        tag = "charging_toggle_haptics",
                        onCheckedChange = { on -> ChargingPrefs.update(ctx) { it.copy(soundAndHaptics = on) } }
                    )
                    ChargingToggleRow(
                        title = "Show Time to Full",
                        subtitle = "Computed via BatteryManager rate & charge counter",
                        checked = cfg.showTimeToFull,
                        tag = "charging_toggle_eta",
                        onCheckedChange = { on -> ChargingPrefs.update(ctx) { it.copy(showTimeToFull = on) } }
                    )
                    ChargingToggleRow(
                        title = "Plug-in Trigger",
                        subtitle = "Animate on charger connected",
                        checked = cfg.onPlugEnabled,
                        tag = "charging_toggle_plug",
                        onCheckedChange = { on -> ChargingPrefs.update(ctx) { it.copy(onPlugEnabled = on) } }
                    )
                    ChargingToggleRow(
                        title = "Unplug Deflation (C9)",
                        subtitle = "Soft bounce animation when charger disconnects",
                        checked = cfg.onUnplugEnabled,
                        tag = "charging_toggle_unplug",
                        onCheckedChange = { on -> ChargingPrefs.update(ctx) { it.copy(onUnplugEnabled = on) } }
                    )
                    ChargingToggleRow(
                        title = "100% Full Shimmer (C9)",
                        subtitle = "Celebrate full charge with shimmer & double haptic",
                        checked = cfg.onFullEnabled,
                        tag = "charging_toggle_full",
                        onCheckedChange = { on -> ChargingPrefs.update(ctx) { it.copy(onFullEnabled = on) } }
                    )
                }
            }

            // Battery-health tips
            item(key = "health_tips") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.TipsAndUpdates, null, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                        Text("Battery-Health Insights", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    }
                    telemetry.healthTips.forEach { tip ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.HealthAndSafety, null, tint = Color(0xFF34D399), modifier = Modifier.size(15.dp).padding(top = 2.dp))
                            Text(tip, color = Color.White.copy(alpha = 0.80f), fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChargingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8))
        )
    }
}
