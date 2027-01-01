package com.xos20.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.xos20.launcher.liquidglass.GlassRoot
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LocalIsLightWallpaper
import com.xos20.launcher.liquidglass.LocalTextColorMode
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import com.xos20.launcher.liquidglass.liquidGlass
import com.xos20.launcher.liquidglass.resolveAutoBlackWhiteInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 3 Authentic XOS Charging Modes:
 * - Low-Temp: Maintains cool thermals during charging
 * - Smart: AI optimized adaptive charging (default)
 * - Hyper: Maximum 100W ultra-rapid turbo charge
 */
enum class XosChargingMode(
    val id: Int,
    val title: String,
    val badge: String,
    val iconPrefix: String,
    val color: Color
) {
    LOW_TEMP(0, "Low-Temp", "Cool & Safe", "⚡❄️", Color(0xFF00E5FF)),
    SMART(1, "Smart", "AI Optimized", "⚡Ai", Color(0xFF2563EB)),
    HYPER(2, "Hyper", "MAX 100W", "⚡⚡", Color(0xFFFF9100))
}

data class ChargingVisualPalette(
    val primary: Color,
    val secondary: Color,
    val textInk: Color,
    val subTextInk: Color,
    val trackColor: Color,
    val dialSurface: Color,
    val badgeBg: Color,
    val badgeBorder: Color,
    val badgeText: Color,
    val sparkCore: Color
)

private fun Color.contrastAdjustedForBackground(lightBackground: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb((red * 255f).toInt(), (green * 255f).toInt(), (blue * 255f).toInt()),
        hsv
    )
    return if (lightBackground) {
        // Near-achromatic or very bright white colors vanish on white/light wallpapers -> rich cobalt/slate
        if (hsv[1] < 0.16f) {
            Color(0xFF2563EB)
        } else {
            hsv[1] = hsv[1].coerceAtLeast(0.72f)
            hsv[2] = hsv[2].coerceIn(0.34f, 0.62f)
            Color(android.graphics.Color.HSVToColor(255, hsv))
        }
    } else {
        if (hsv[1] < 0.16f) {
            Color(0xFF38BDF8)
        } else {
            hsv[1] = hsv[1].coerceAtLeast(0.62f)
            hsv[2] = hsv[2].coerceAtLeast(0.88f)
            Color(android.graphics.Color.HSVToColor(255, hsv))
        }
    }
}

internal fun resolveChargingVisualPalette(
    chargingMode: XosChargingMode,
    lightBackground: Boolean,
    themeAccent: Color? = null,
    themeSecondary: Color? = null,
    glassTint: Color? = null
): ChargingVisualPalette {
    val chromaticTint = glassTint?.takeIf {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(
            android.graphics.Color.rgb((it.red * 255f).toInt(), (it.green * 255f).toInt(), (it.blue * 255f).toInt()),
            hsv
        )
        it.alpha > 0.04f && hsv[1] >= 0.16f
    }
    val baseTheme = (themeAccent ?: chromaticTint ?: Color(0xFF2563EB)).contrastAdjustedForBackground(lightBackground)
    val baseSecondary = (themeSecondary ?: themeAccent ?: chromaticTint ?: Color(0xFF7C3AED)).contrastAdjustedForBackground(lightBackground)

    val primary = when (chargingMode) {
        XosChargingMode.LOW_TEMP -> if (lightBackground) Color(0xFF0284C7) else Color(0xFF00E5FF)
        XosChargingMode.SMART -> baseTheme
        XosChargingMode.HYPER -> if (lightBackground) Color(0xFFEA580C) else Color(0xFFFF9100)
    }
    val secondary = when (chargingMode) {
        XosChargingMode.LOW_TEMP -> baseTheme
        XosChargingMode.SMART -> baseSecondary
        XosChargingMode.HYPER -> if (lightBackground) Color(0xFFD97706) else Color(0xFFFACC15)
    }

    return if (lightBackground) {
        ChargingVisualPalette(
            primary = primary,
            secondary = secondary,
            textInk = Color(0xFF0F172A),
            subTextInk = Color(0xFF334155),
            trackColor = primary.copy(alpha = 0.24f),
            dialSurface = Color.White.copy(alpha = 0.72f),
            badgeBg = primary.copy(alpha = 0.14f),
            badgeBorder = primary.copy(alpha = 0.45f),
            badgeText = primary,
            sparkCore = primary
        )
    } else {
        ChargingVisualPalette(
            primary = primary,
            secondary = secondary,
            textInk = Color.White,
            subTextInk = Color.White.copy(alpha = 0.88f),
            trackColor = primary.copy(alpha = 0.28f),
            dialSurface = Color(0xFF070C18).copy(alpha = 0.48f),
            badgeBg = Color.White.copy(alpha = 0.18f),
            badgeBorder = primary.copy(alpha = 0.55f),
            badgeText = Color.White,
            sparkCore = Color.White
        )
    }
}

/**
 * Ultra-Durable Security Engine for XOS Lock Screen.
 * Enforces:
 * - Salted SHA-256 cryptographic PIN verification
 * - Default PIN "1234" on cold start if not set, ensuring strict startup security
 * - Anti-brute force rate limiting (5 failed attempts -> 30s lockout, 10 -> 60s lockout)
 * - Persistent lockout timestamp preventing bypass via force-close / reboot
 * - Optical Biometric & Fingerprint authentication
 */
class XosLockSecurityManager(private val sp: SharedPreferences) {

    private val SALT = "XOS_20_ULTRA_SECURE_SALT_98234"

    var failedAttempts by mutableIntStateOf(sp.getInt("sec_failed_attempts", 0))
        private set

    var lockoutUntilMillis by mutableLongStateOf(sp.getLong("sec_lockout_until", 0L))
        private set

    var isDeviceLocked by mutableStateOf(sp.getBoolean("sec_is_locked", false))
        private set

    init {
        // Enforce default initial PIN 1234 if no PIN hash exists yet
        if (!hasPinSet()) {
            setPin("1234")
        }
    }

    fun lockDevice() {
        isDeviceLocked = true
        sp.edit().putBoolean("sec_is_locked", true).apply()
    }

    fun unlockDevice() {
        isDeviceLocked = false
        failedAttempts = 0
        lockoutUntilMillis = 0L
        sp.edit()
            .putBoolean("sec_is_locked", false)
            .putInt("sec_failed_attempts", 0)
            .putLong("sec_lockout_until", 0L)
            .apply()
    }

    fun isCurrentlyLockedOut(): Boolean {
        val now = System.currentTimeMillis()
        return now < lockoutUntilMillis
    }

    fun getRemainingLockoutSeconds(): Int {
        val diff = lockoutUntilMillis - System.currentTimeMillis()
        return if (diff > 0) (diff / 1000).toInt() + 1 else 0
    }

    fun setPin(plainPin: String) {
        val hash = hashPin(plainPin)
        sp.edit().putString("sec_pin_hash", hash).apply()
    }

    fun hasPinSet(): Boolean {
        return !sp.getString("sec_pin_hash", "").isNullOrEmpty()
    }

    fun isPinSet(): Boolean = hasPinSet()

    fun unlock() = unlockDevice()

    fun checkPin(enteredPin: String): Boolean {
        val storedHash = sp.getString("sec_pin_hash", "") ?: ""
        if (storedHash.isEmpty()) return true
        val enteredHash = hashPin(enteredPin)
        return constantTimeEquals(enteredHash, storedHash)
    }

    fun verifyPin(enteredPin: String): Boolean {
        if (isCurrentlyLockedOut()) return false
        val storedHash = sp.getString("sec_pin_hash", "") ?: ""
        if (storedHash.isEmpty()) {
            unlockDevice()
            return true
        }

        val enteredHash = hashPin(enteredPin)
        val matches = constantTimeEquals(enteredHash, storedHash)

        if (matches) {
            unlockDevice()
            return true
        } else {
            failedAttempts++
            val now = System.currentTimeMillis()
            if (failedAttempts >= 10) {
                lockoutUntilMillis = now + 60_000L
            } else if (failedAttempts >= 5) {
                lockoutUntilMillis = now + 30_000L
            }
            sp.edit()
                .putInt("sec_failed_attempts", failedAttempts)
                .putLong("sec_lockout_until", lockoutUntilMillis)
                .apply()
            return false
        }
    }

    private fun hashPin(pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val input = "$SALT$pin$SALT".toByteArray(StandardCharsets.UTF_8)
        val digest = md.digest(input)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var result = 0
        for (i in a.indices) {
            result = result or (a[i].code xor b[i].code)
        }
        return result == 0
    }
}

/**
 * Boot & Screen Lock Receiver ensuring XOS starts from Lock Screen on reboot or screen on.
 */
class XosBootLockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            runCatching { DynamicBarRouteLadder.syncOverlayService(context) }
        }
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            runCatching { PhotosWidgetConfigStore.advanceAllForBoot(context) }
        }
        // Only lock the device on real boot or real power-button screen-off (never on SCREEN_ON or app update)
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_SCREEN_OFF
        ) {
            val sp = context.getSharedPreferences("xos_security", Context.MODE_PRIVATE)
            if (shouldActivateXosLockScreen(context)) {
                sp.edit().putBoolean("sec_is_locked", true).apply()
            } else {
                sp.edit().putBoolean("sec_is_locked", false).apply()
                runCatching { context.stopService(Intent(context, LockWatcherService::class.java)) }
            }
        }
        if (action == Intent.ACTION_MY_PACKAGE_REPLACED && !shouldActivateXosLockScreen(context)) {
            context.getSharedPreferences("xos_security", Context.MODE_PRIVATE)
                .edit().putBoolean("sec_is_locked", false).apply()
            runCatching { context.stopService(Intent(context, LockWatcherService::class.java)) }
        }
    }
}

/**
 * Primary Secure Lock Screen entry point.
 */
@Composable
fun SecureGlowLockScreen(
    act: Context,
    securityManager: XosLockSecurityManager,
    wall: Bitmap?,
    cutout: Bitmap?,
    bgClean: Bitmap? = null,
    isChargingActive: Boolean = false,
    onToggleChargingSim: () -> Unit = {},
    onUnlocked: () -> Unit
) {
    val cfg = remember(act) { Cfg(act.getSharedPreferences("xos20", 0)) }
    val depthEngine = remember(act) { XosDepthEngine(act.getSharedPreferences("xos_depth", 0)) }
    val fingerprintManager = remember(act) { VirtualFingerprintManager(act) }

    SecureGlowLockScreen(
        ctx = act,
        cfg = cfg,
        depthEngine = depthEngine,
        wall = wall,
        cutout = cutout,
        bgClean = bgClean,
        securityManager = securityManager,
        fingerprintManager = fingerprintManager,
        isChargingActive = isChargingActive,
        onToggleChargingSim = onToggleChargingSim,
        onUnlocked = onUnlocked
    )
}

/**
 * Authentic XOS 16 / 20 Secure Lock Screen Composable:
 * - Depth Effect Character with animated Scanning Sheen (down to up, up to down)
 * - Parallax Toggle
 * - Authentic ALL-Round FastCharge MAX 100W animation (from hqdefault.jpg)
 * - 3 Selectable Charging Modes: Low-Temp, Smart AI, Hyper
 * - Central Long-Press Gesture -> Opens XOS Lock Screen Customisation Mode (Part 13.1)
 * - In-Display Optical Fingerprint Sensor & Liquid Glass PIN Pad
 */
@Composable
fun SecureGlowLockScreen(
    ctx: Context,
    cfg: Cfg,
    depthEngine: XosDepthEngine,
    wall: Bitmap?,
    cutout: Bitmap?,
    bgClean: Bitmap? = null,
    securityManager: XosLockSecurityManager,
    fingerprintManager: VirtualFingerprintManager,
    isChargingActive: Boolean,
    onToggleChargingSim: () -> Unit,
    onUnlocked: () -> Unit
) {
    var showPin by remember { mutableStateOf(false) }
    var entry by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var dragUp by remember { mutableFloatStateOf(0f) }
    var lockoutSeconds by remember { mutableIntStateOf(securityManager.getRemainingLockoutSeconds()) }
    var securityWarning by remember { mutableStateOf("") }

    // Lock screen customisation modal state (Part 13.1)
    var showLockCustomizer by remember { mutableStateOf(false) }

    // One-shot particle scanning glow trigger (fires ONLY after new wallpaper / depth is applied)
    var lockGlowTrigger by remember { mutableIntStateOf(0) }
    var pendingLockGlow by remember { mutableStateOf(false) }
    var lastLockWallVer by remember { mutableIntStateOf(cfg.wallVer.v) }
    var lastLockDepth by remember { mutableStateOf(cfg.depth.v) }
    var lastLockCutoutRef by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(cfg.wallVer.v, cfg.depth.v) {
        val wallChanged = cfg.wallVer.v != lastLockWallVer
        val depthTurnedOn = !lastLockDepth && cfg.depth.v
        lastLockWallVer = cfg.wallVer.v
        lastLockDepth = cfg.depth.v
        if (cfg.depth.v && (wallChanged || depthTurnedOn)) {
            pendingLockGlow = true
        } else if (!cfg.depth.v) {
            pendingLockGlow = false
        }
    }

    LaunchedEffect(cutout, cfg.depth.v) {
        if (cfg.depth.v && cutout != null) {
            if (pendingLockGlow && (cutout !== lastLockCutoutRef || lastLockCutoutRef != null)) {
                pendingLockGlow = false
                lockGlowTrigger++
            }
            lastLockCutoutRef = cutout
        }
    }

    // Charging mode & lock studio customisation state
    val lockSp = remember(ctx) { ctx.getSharedPreferences("xos_lock_prefs", Context.MODE_PRIVATE) }
    val lockConfig = remember(lockSp) { LockCustomConfig(lockSp) }
    var lockConfigVersion by remember { mutableIntStateOf(0) }
    val lockSnapshot = remember(
        lockConfigVersion,
        lockConfig.clockStyle,
        lockConfig.clockFontIndex,
        lockConfig.clockAppearance,
        lockConfig.clockColorHex,
        lockConfig.clockSecondaryColorHex,
        lockConfig.clockScale,
        lockConfig.clockVerticalStretch,
        lockConfig.clockOpacity,
        lockConfig.clockWeight,
        lockConfig.clockAlignment,
        lockConfig.clockDateStyle,
        lockConfig.clockOffsetX,
        lockConfig.clockOffsetY,
        lockConfig.datePosition,
        lockConfig.cropScale,
        lockConfig.cropOffsetX,
        lockConfig.cropOffsetY,
        lockConfig.clockBehindSubject,
        lockConfig.clockLetterSpacingDelta,
        lockConfig.clockOutlineWidth,
        lockConfig.clockShadowIntensity,
        lockConfig.clockUse24Hour,
        lockConfig.clockShowSeconds,
        lockConfig.clockItalic,
        lockConfig.clockShowDayPill,
        lockConfig.textColorMode,
        lockConfig.showLockWidgets,
        lockConfig.depthEdgeRefinement,
        lockConfig.depthOverlapAmount,
        lockConfig.depthSubjectVisibility,
        lockConfig.depthIntensity,
        lockConfig.depthSelectedSubjectIds
    ) {
        lockConfig.snapshot()
    }
    var chargingMode by remember {
        mutableStateOf(
            XosChargingMode.values().firstOrNull { it.id == lockSp.getInt("charging_mode", 1) } ?: XosChargingMode.SMART
        )
    }
    LaunchedEffect(Unit) {
        val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        XosWallpaperThemeEngine.loadSavedTheme(glassSp)
    }

    // Live battery level + hardware charging state + optional preview toggle
    var localChargingSim by remember { mutableStateOf(false) }
    var hwCharging by remember { mutableStateOf(false) }
    var liveBatteryPct by remember {
        mutableIntStateOf(
            (ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                ?.takeIf { it > 0 } ?: 85
        )
    }
    DisposableEffect(ctx) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) liveBatteryPct = (level * 100 / scale)
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                hwCharging = plugged != 0
            }
        }
        ctx.registerReceiver(receiver, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { runCatching { ctx.unregisterReceiver(receiver) } }
    }
    val effectiveCharging = isChargingActive || hwCharging || localChargingSim
    var showCustomizeHint by remember { mutableStateOf(false) }
    LaunchedEffect(showCustomizeHint) {
        if (showCustomizeHint) {
            delay(2200)
            showCustomizeHint = false
        }
    }

    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    // Lockout countdown timer
    LaunchedEffect(securityManager.lockoutUntilMillis) {
        while (securityManager.isCurrentlyLockedOut()) {
            lockoutSeconds = securityManager.getRemainingLockoutSeconds()
            delay(1000)
        }
        lockoutSeconds = 0
    }

    fun trySlideUnlock() {
        val requirePin = cfg.lockPinEnabled.v && (securityManager.hasPinSet() || cfg.pin.v.isNotEmpty())
        if (!requirePin) {
            securityManager.unlockDevice()
            onUnlocked()
        } else {
            entry = ""
            securityWarning = ""
            showPin = true
        }
    }

    fun submitPin(pin: String) {
        if (securityManager.isCurrentlyLockedOut()) {
            vibrator?.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
            return
        }

        val success = securityManager.verifyPin(pin) || (cfg.pin.v.isNotEmpty() && Pin.ok(cfg, pin))
        if (success) {
            securityManager.unlockDevice()
            vibrator?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
            onUnlocked()
        } else {
            entry = ""
            securityWarning = "Incorrect PIN. ${5 - (securityManager.failedAttempts % 5)} attempts remaining."
            scope.launch {
                repeat(4) {
                    shake.animateTo(22f, spring(0.35f, 1000f))
                    shake.animateTo(-22f, spring(0.35f, 1000f))
                }
                shake.animateTo(0f)
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 70, 50, 90), intArrayOf(0, 200, 0, 255), -1))
        }
    }

    val lockZones = remember(wall) { WallpaperStore.analyzeZones(wall) }
    val isLightWall = lockZones.overallLight
    val topBarInk = resolveAutoBlackWhiteInk(lockZones.topBarLight, lockSnapshot.textColorMode)
    val onWallInk = resolveAutoBlackWhiteInk(lockZones.dockLight, lockSnapshot.textColorMode)
    val lockGlassInk = resolveAutoBlackWhiteInk(
        isGlassSurfaceLight(lockZones.dockLight, LiquidGlassManager.activeConfig),
        lockSnapshot.textColorMode
    )
    val lockGlassSub = adaptiveGlassSubInk(lockZones.dockLight, LiquidGlassManager.activeConfig, lockSnapshot.textColorMode)
    val notifs by NotifStore.items.collectAsState()

    val savedThemeAccent = remember(
        XosWallpaperThemeEngine.activeThemeAccentArgb,
        lockSnapshot.clockColorHex
    ) {
        when {
            XosWallpaperThemeEngine.activeThemeAccentArgb != 0 -> Color(XosWallpaperThemeEngine.activeThemeAccentArgb)
            lockSnapshot.clockColorHex != XosClockOptions.COLOR_AUTO_BW &&
                lockSnapshot.clockColorHex != 0xFFFFFFFFL &&
                lockSnapshot.clockColorHex != 0xFF0F172AL -> Color(lockSnapshot.clockColorHex)
            else -> null
        }
    }
    val savedThemeSecondary = remember(XosWallpaperThemeEngine.activeThemeSecondaryArgb) {
        if (XosWallpaperThemeEngine.activeThemeSecondaryArgb != 0) {
            Color(XosWallpaperThemeEngine.activeThemeSecondaryArgb)
        } else null
    }
    val chargingPalette = remember(
        chargingMode,
        isLightWall,
        savedThemeAccent,
        savedThemeSecondary,
        LiquidGlassManager.activeConfig.tint
    ) {
        resolveChargingVisualPalette(
            chargingMode = chargingMode,
            lightBackground = isLightWall,
            themeAccent = savedThemeAccent,
            themeSecondary = savedThemeSecondary,
            glassTint = LiquidGlassManager.activeConfig.tint
        )
    }

    val lockBlurred by produceState<ImageBitmap?>(null, wall) {
        value = withContext(Dispatchers.Default) {
            wall?.let { src -> WallpaperStore.blur(src, scale = 10, r = 3).asImageBitmap() }
        }
    }
    val lockClockBlurred by produceState<ImageBitmap?>(null, wall) {
        value = withContext(Dispatchers.Default) {
            wall?.let { src -> WallpaperStore.blur(src, scale = 5, r = 6).asImageBitmap() }
        }
    }
    var lockWallBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    val parallaxState = rememberParallaxSensorState(
        enabled = cfg.depth.v && depthEngine.parallaxEnabled,
        intensity = depthEngine.parallaxIntensity
    )
    val lockBgParallaxProvider: () -> Offset = remember(cfg.depth.v, depthEngine.parallaxEnabled, parallaxState) {
        { if (cfg.depth.v && depthEngine.parallaxEnabled) parallaxState.value.bgOffset else Offset.Zero }
    }

    CompositionLocalProvider(
        LocalIsLightWallpaper provides lockZones.dockLight,
        LocalTextColorMode provides lockSnapshot.textColorMode
    ) {
        GlassRoot(
            blurred = lockBlurred,
            blurScale = 1f / 10f,
            quality = cfg.q(),
            active = showPin || effectiveCharging,
            backdrop = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { lockWallBoundsInRoot = it.boundsInRoot() }
                        .background(if (isLightWall) Color(0xFFF5F7FA) else Color.Black)
                ) {
                    val layerABg = if (cfg.depth.v && depthEngine.parallaxEnabled && cutout != null && bgClean != null) bgClean else wall
                    val layerABgIb = remember(layerABg) { layerABg?.asImageBitmap() }
                    layerABgIb?.let {
                        Image(
                            bitmap = it,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = lockSnapshot.cropScale
                                    scaleY = lockSnapshot.cropScale
                                    val pBg = parallaxState.value.bgOffset
                                    translationX = pBg.x + lockSnapshot.cropOffsetX
                                    translationY = pBg.y + lockSnapshot.cropOffsetY
                                },
                            contentScale = ContentScale.Crop
                        )
                    }

                    if (!isLightWall) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.24f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.36f)
                                        )
                                    )
                                )
                        )
                    }

                    if (depthEngine.liveWallpaperType == LiveWallpaperType.PARTICLE_SHADER) {
                        InteractiveParticleShaderView(
                            modifier = Modifier.fillMaxSize(),
                            parallaxState = parallaxState
                        )
                    }

                    val effectiveLockClockStretch by animateFloatAsState(
                        targetValue = when {
                            notifs.isNotEmpty() && lockSnapshot.clockVerticalStretch > 1.38f ->
                                (lockSnapshot.clockVerticalStretch * 0.84f).coerceIn(1.05f, 1.48f)
                            else -> lockSnapshot.clockVerticalStretch.coerceIn(0.85f, 2.15f)
                        },
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                        label = "lockClockStretch"
                    )
                    val renderLockSnapshot = remember(lockSnapshot, effectiveLockClockStretch) {
                        lockSnapshot.copy(clockVerticalStretch = effectiveLockClockStretch)
                    }
                    val lockClockAlign = when (lockSnapshot.clockAlignment) {
                        0 -> Alignment.TopStart
                        2 -> Alignment.TopEnd
                        else -> Alignment.TopCenter
                    }
                    val lockClockLayer: @Composable () -> Unit = {
                        StyledLockClock(
                            snapshot = renderLockSnapshot,
                            lightWallpaper = lockZones.clockLight,
                            modifier = Modifier
                                .align(lockClockAlign)
                                .statusBarsPadding()
                                .padding(
                                    top = 58.dp,
                                    start = if (lockSnapshot.clockAlignment == 0) 24.dp else 0.dp,
                                    end = if (lockSnapshot.clockAlignment == 2) 24.dp else 0.dp
                                )
                                .offset {
                                    IntOffset(
                                        lockSnapshot.clockOffsetX.roundToInt(),
                                        lockSnapshot.clockOffsetY.roundToInt()
                                    )
                                }
                                .graphicsLayer {
                                    val pUi = parallaxState.value.uiOffset
                                    translationX = pUi.x
                                    translationY = pUi.y
                                },
                            onClick = { showCustomizeHint = true }
                        )
                    }

                    val depthCutoutLayer: @Composable () -> Unit = {
                        if (cfg.depth.v && cutout != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = lockSnapshot.cropScale
                                        scaleY = lockSnapshot.cropScale
                                        translationX = lockSnapshot.cropOffsetX
                                        translationY = lockSnapshot.cropOffsetY
                                    }
                            ) {
                                DepthSubjectCutoutView(
                                    cutoutBitmap = cutout,
                                    glowEnabled = depthEngine.characterGlowEnabled,
                                    parallaxEnabled = depthEngine.parallaxEnabled,
                                    parallaxState = parallaxState,
                                    intensity = depthEngine.parallaxIntensity * lockSnapshot.depthIntensity,
                                    glowSpeed = depthEngine.glowSpeed,
                                    colorSchemeIndex = depthEngine.glowColorIndex,
                                    glowTriggerKey = lockGlowTrigger,
                                    alpha = lockSnapshot.depthSubjectVisibility
                                )
                            }
                        }
                    }

                    val cutoutIb = remember(cutout) { cutout?.asImageBitmap() }
                    val lockClockWithBackdrop: @Composable () -> Unit = {
                        CompositionLocalProvider(
                            LocalClockBackdrop provides ClockBackdropState(
                                blurredBitmap = lockClockBlurred,
                                containerBoundsInRoot = lockWallBoundsInRoot,
                                cropScale = lockSnapshot.cropScale,
                                cropOffsetX = lockSnapshot.cropOffsetX,
                                cropOffsetY = lockSnapshot.cropOffsetY,
                                cropOffsetProvider = lockBgParallaxProvider
                            ),
                            LocalClockMask provides ClockMaskState(
                                maskBitmap = if (cfg.depth.v && lockSnapshot.clockBehindSubject) cutoutIb else null,
                                containerBoundsInRoot = lockWallBoundsInRoot,
                                cropScale = lockSnapshot.cropScale,
                                cropOffsetX = lockSnapshot.cropOffsetX,
                                cropOffsetY = lockSnapshot.cropOffsetY,
                                behindSubject = cfg.depth.v && lockSnapshot.clockBehindSubject,
                                cropOffsetProvider = lockBgParallaxProvider
                            )
                        ) {
                            lockClockLayer()
                        }
                    }

                    if (cfg.depth.v && lockSnapshot.clockBehindSubject && cutout != null) {
                        lockClockWithBackdrop()
                        depthCutoutLayer()
                    } else {
                        depthCutoutLayer()
                        lockClockWithBackdrop()
                    }
                }
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = (dragUp * 0.42f).coerceIn(-160f, 0f)
                    }
                    .testTag("xos_lock_screen")
                    .pointerInput(Unit) {
                        var triggered = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragUp = 0f
                                triggered = false
                            },
                            onDragCancel = {
                                dragUp = 0f
                                triggered = false
                            },
                            onDragEnd = {
                                if (!triggered && dragUp < -45f) trySlideUnlock()
                                dragUp = 0f
                                triggered = false
                            }
                        ) { _, dy ->
                            dragUp = (dragUp + dy).coerceAtMost(24f)
                            if (!triggered && dragUp < -85f) {
                                triggered = true
                                trySlideUnlock()
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { showCustomizeHint = true },
                            onLongPress = {
                                vibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
                                showLockCustomizer = true
                            }
                        )
                    }
            ) {
                // 1. Flagship XOS / OriginOS / ColorOS Top Status Bar + Atomic Capsule
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Locked",
                            tint = topBarInk.copy(alpha = 0.90f),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Voidy 5G",
                            color = topBarInk.copy(alpha = 0.88f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp
                        )
                    }

                    // OriginOS Atomic / ColorOS Live Capsule
                    Box(
                        modifier = Modifier
                            .springPress()
                            .clip(CircleShape)
                            .background(Color(0xE80A0E18))
                            .border(
                                0.8.dp,
                                if (effectiveCharging) chargingPalette.primary.copy(0.75f) else Color.White.copy(0.16f),
                                CircleShape
                            )
                            .clickable {
                                if (effectiveCharging) {
                                    localChargingSim = !localChargingSim
                                    onToggleChargingSim()
                                } else {
                                    showLockCustomizer = true
                                }
                            }
                            .padding(
                                horizontal = if (effectiveCharging || showCustomizeHint) 12.dp else 10.dp,
                                vertical = 4.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            effectiveCharging -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Bolt, null, tint = chargingPalette.primary, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "${chargingMode.title} • $liveBatteryPct%",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            showCustomizeHint -> {
                                Text(
                                    text = "Hold to Customize",
                                    color = Color(0xFF00E5FF),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            else -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF10B981)))
                                    Icon(Icons.Rounded.Lock, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(11.dp))
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SignalCellularAlt,
                            contentDescription = "Signal",
                            tint = topBarInk.copy(alpha = 0.88f),
                            modifier = Modifier.size(14.dp)
                        )
                        Icon(
                            Icons.Rounded.Wifi,
                            contentDescription = "Wi-Fi",
                            tint = topBarInk.copy(alpha = 0.88f),
                            modifier = Modifier.size(14.dp)
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (effectiveCharging) chargingPalette.primary.copy(alpha = if (isLightWall) 0.18f else 0.24f)
                                    else topBarInk.copy(alpha = 0.10f)
                                )
                                .clickable {
                                    localChargingSim = !localChargingSim
                                    onToggleChargingSim()
                                    vibrator?.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("lock_battery_charge_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                if (effectiveCharging) Icons.Rounded.Bolt else Icons.Rounded.BatteryFull,
                                contentDescription = "Toggle Charging Mode",
                                tint = if (effectiveCharging) chargingPalette.primary else topBarInk,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$liveBatteryPct%",
                                color = topBarInk,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // 2. OriginOS / ColorOS / iOS Mini Lock Widgets Strip (Liquid Glass)
                val activeStretchForWidgets = when {
                    notifs.isNotEmpty() && lockSnapshot.clockVerticalStretch > 1.38f ->
                        (lockSnapshot.clockVerticalStretch * 0.84f).coerceIn(1.05f, 1.48f)
                    else -> lockSnapshot.clockVerticalStretch.coerceIn(0.85f, 2.15f)
                }
                val baseDigitHeightDp = when (lockSnapshot.clockStyle) {
                    0 -> 212f
                    6 -> 126f
                    1 -> 124f
                    else -> 96f
                }
                val dateAllowanceDp = if (lockSnapshot.datePosition == 3) 8f else 32f
                val miniWidgetTopDp = (
                    (58f + dateAllowanceDp + baseDigitHeightDp * lockSnapshot.clockScale * activeStretchForWidgets + 12f)
                        .coerceIn(176f, 430f)
                ).dp
                AnimatedVisibility(
                    visible = lockSnapshot.showLockWidgets && !effectiveCharging && !showPin,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = miniWidgetTopDp)
                        .offset {
                            IntOffset(
                                lockSnapshot.clockOffsetX.roundToInt(),
                                lockSnapshot.clockOffsetY.roundToInt()
                            )
                        }
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .height(32.dp)
                                .liquidGlass(LiquidGlassManager.activeConfig, CircleShape)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.WbSunny, "Weather", tint = Color(0xFFF59E0B), modifier = Modifier.size(14.dp))
                            Text("24° Clear", color = lockGlassInk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Row(
                            modifier = Modifier
                                .height(32.dp)
                                .springPress()
                                .liquidGlass(LiquidGlassManager.activeConfig, CircleShape)
                                .clickable {
                                    localChargingSim = !localChargingSim
                                    onToggleChargingSim()
                                    vibrator?.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, "Battery", tint = Color(0xFF10B981), modifier = Modifier.size(14.dp))
                            Text("$liveBatteryPct%", color = lockGlassInk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .springPress()
                                .liquidGlass(LiquidGlassManager.activeConfig, CircleShape)
                                .clickable {
                                    vibrator?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
                                    showLockCustomizer = true
                                }
                                .testTag("lock_quick_customize_chip"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Tune, "Customize Lock Screen", tint = lockGlassInk, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // 3. Center Charging Presentation (100W SuperFastCharge / OriginOS FlashCharge)
                if (effectiveCharging) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AllRoundFastChargeRing(
                            batteryPct = liveBatteryPct,
                            chargingMode = chargingMode,
                            lightBackground = isLightWall,
                            themeAccentColor = savedThemeAccent,
                            themeSecondaryColor = savedThemeSecondary
                        )

                        Spacer(Modifier.height(20.dp))

                        Row(
                            modifier = Modifier
                                .liquidGlass(LiquidGlassManager.activeConfig, RoundedCornerShape(32.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            XosChargingMode.values().forEach { mode ->
                                val isSelected = chargingMode == mode
                                val selectedBg = if (isLightWall) chargingPalette.primary else Color.White
                                val selectedTextCol = if (isLightWall) Color.White else Color(0xFF1E212B)
                                Box(
                                    modifier = Modifier
                                        .springPress()
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(if (isSelected) selectedBg else Color.Transparent)
                                        .clickable {
                                            chargingMode = mode
                                            lockSp.edit().putInt("charging_mode", mode.id).apply()
                                            vibrator?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(text = mode.iconPrefix, fontSize = 13.sp)
                                        Text(
                                            text = mode.title,
                                            color = if (isSelected) selectedTextCol else lockGlassInk,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Frosted Liquid Glass Notifications Stack (Lower Center, avoids stretched clock collision)
                if (notifs.isNotEmpty() && !effectiveCharging && !showPin) {
                    val lockNotifFmt = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }
                    val notifMaxCount = if (lockSnapshot.clockVerticalStretch > 1.60f || lockSnapshot.clockOffsetY > 140f) 1 else 2
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .fillMaxWidth()
                            .heightIn(max = if (notifMaxCount == 1) 96.dp else 186.dp)
                            .padding(start = 20.dp, end = 20.dp, bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        notifs.take(notifMaxCount).forEach { notif ->
                            val appLabel = notif.pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                            val timeLabel = remember(notif.time) { lockNotifFmt.format(Date(notif.time)) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .springPress()
                                    .liquidGlass(LiquidGlassManager.activeConfig, RoundedCornerShape(22.dp))
                                    .clickable { trySlideUnlock() }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E5FF).copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Notifications,
                                        contentDescription = appLabel,
                                        tint = Color(0xFF00E5FF),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = notif.title.ifBlank { appLabel },
                                            color = lockGlassInk,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = timeLabel,
                                            color = lockGlassSub,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                    if (notif.text.isNotBlank()) {
                                        Text(
                                            text = notif.text,
                                            color = lockGlassSub,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Flagship iOS / XOS Bottom Controls (Flashlight • Swipe up to unlock • Camera)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 28.dp, end = 28.dp, bottom = 30.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .springPress()
                            .liquidGlass(LiquidGlassManager.activeConfig, CircleShape)
                            .clickable { Torch.toggle(ctx) }
                            .testTag("lock_torch_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        com.xos20.launcher.iosapps.TorchSvgIcon(
                            isOn = Torch.on,
                            size = 24.dp,
                            onTint = Color(0xFFF59E0B),
                            offTint = lockGlassInk
                        )
                    }

                    Column(
                        modifier = Modifier
                            .pointerInput(Unit) {
                                var bottomDrag = 0f
                                var fired = false
                                detectVerticalDragGestures(
                                    onDragStart = { bottomDrag = 0f; fired = false },
                                    onDragCancel = { bottomDrag = 0f; fired = false },
                                    onDragEnd = {
                                        if (!fired && bottomDrag < -40f) trySlideUnlock()
                                        bottomDrag = 0f
                                        fired = false
                                    }
                                ) { _, dy ->
                                    bottomDrag += dy
                                    if (!fired && bottomDrag < -60f) {
                                        fired = true
                                        trySlideUnlock()
                                    }
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { trySlideUnlock() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("lock_swipe_unlock_hint"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Swipe up to unlock",
                            tint = onWallInk.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Swipe up to unlock",
                            color = onWallInk.copy(alpha = 0.86f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .springPress()
                            .liquidGlass(LiquidGlassManager.activeConfig, CircleShape)
                            .clickable {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                            .testTag("lock_camera_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CameraAlt, "Camera", tint = lockGlassInk)
                    }
                }

                // Bottom iOS Home Swipe Indicator Bar
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp)
                        .width(134.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(onWallInk.copy(alpha = 0.62f))
                        .pointerInput(Unit) {
                            var barDrag = 0f
                            detectVerticalDragGestures(
                                onDragStart = { barDrag = 0f },
                                onDragCancel = { barDrag = 0f },
                                onDragEnd = {
                                    if (barDrag < -35f) trySlideUnlock()
                                    barDrag = 0f
                                }
                            ) { _, dy -> barDrag += dy }
                        }
                        .clickable { trySlideUnlock() }
                        .testTag("lock_home_bar")
                )

                // =====================================================================
                // DITTO iOS PASSCODE INPUT SCREEN (Blurred Backdrop + 3x4 Circle Keypad)
                // =====================================================================
                if (showPin) {
                    val targetPinLength = remember(cfg.pinLength.v, cfg.pin.v) {
                        if (cfg.pin.v.isNotEmpty() && cfg.pin.v.length in listOf(4, 6)) {
                            cfg.pin.v.length
                        } else {
                            if (cfg.pinLength.v in listOf(4, 6)) cfg.pinLength.v else 4
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("lock_ios_pin_screen")
                    ) {
                        if (lockBlurred != null) {
                            Image(
                                bitmap = lockBlurred!!,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.34f))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xE8141A26), Color(0xEE0B101B))
                                        )
                                    )
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.weight(1.1f))

                            Column(
                                modifier = Modifier.offset { IntOffset(shake.value.roundToInt(), 0) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = "Locked",
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (lockoutSeconds > 0) "Try Again in ${lockoutSeconds}s" else "Enter Passcode",
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Normal,
                                    fontFamily = XosClockFonts.get(13).fontFamily
                                )

                                if (securityWarning.isNotEmpty() && lockoutSeconds == 0) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = securityWarning,
                                        color = Color(0xFFFFB74D),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Spacer(Modifier.height(22.dp))

                                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                    repeat(targetPinLength) { i ->
                                        val filled = i < entry.length
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(if (filled) Color.White else Color.Transparent)
                                                .border(1.3.dp, Color.White.copy(alpha = 0.92f), CircleShape)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(38.dp))

                            val keypadRows = listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf("", "0", "")
                            )

                            keypadRows.forEach { rowKeys ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    rowKeys.forEach { key ->
                                        if (key.isEmpty()) {
                                            Spacer(Modifier.size(78.dp))
                                        } else {
                                            LiquidGlassKeypadButton(
                                                label = key,
                                                enabled = lockoutSeconds == 0,
                                                onClick = {
                                                    if (entry.length < targetPinLength) {
                                                        entry += key
                                                        if (entry.length == targetPinLength) {
                                                            submitPin(entry)
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.weight(0.9f))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 26.dp, vertical = 22.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Emergency",
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Normal,
                                    fontFamily = XosClockFonts.get(13).fontFamily,
                                    modifier = Modifier
                                        .clickable {
                                            runCatching {
                                                ctx.startActivity(
                                                    Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        }
                                        .padding(8.dp)
                                        .testTag("lock_pin_emergency")
                                )
                                Text(
                                    text = if (entry.isNotEmpty()) "Delete" else "Cancel",
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Normal,
                                    fontFamily = XosClockFonts.get(13).fontFamily,
                                    modifier = Modifier
                                        .clickable {
                                            if (entry.isNotEmpty()) {
                                                entry = entry.dropLast(1)
                                            } else {
                                                securityWarning = ""
                                                showPin = false
                                            }
                                        }
                                        .padding(8.dp)
                                        .testTag("lock_pin_cancel")
                                )
                            }
                        }
                    }
                }

        // =====================================================================
        // PART 13.1: XOS 16.2.0 LOCK SCREEN STUDIO EDITOR
        // =====================================================================
        if (showLockCustomizer) {
            LockScreenEditorScreen(
                ctx = ctx,
                cfg = cfg,
                depthEngine = depthEngine,
                initialWall = wall,
                initialCutout = cutout,
                onWallApplied = {
                    lockConfigVersion++
                    cfg.wallVer.set(cfg.wallVer.v + 1)
                },
                onDismiss = { showLockCustomizer = false }
            )
        }
        }
    }
    }
}

private data class ChargingDustParticle(
    val angleOffsetRad: Float,
    val orbitRatio: Float,
    val angularSpeed: Float,
    val driftAmplitude: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val useSecondaryColor: Boolean,
    val twinklePhase: Float
)

/**
 * Centered Circular Glowing Holographic Energy Ring:
 * - Adaptive ink & high-contrast frosted center so Smart AI & all modes remain sharp on white/light backgrounds
 * - Rotating energy arc + leading comet spark
 * - Tiny floating dust-like particles colored using the active AI Theme
 */
@Composable
fun AllRoundFastChargeRing(
    batteryPct: Int,
    chargingMode: XosChargingMode,
    lightBackground: Boolean = false,
    themeAccentColor: Color? = null,
    themeSecondaryColor: Color? = null
) {
    val palette = remember(
        chargingMode,
        lightBackground,
        themeAccentColor,
        themeSecondaryColor,
        LiquidGlassManager.activeConfig.tint
    ) {
        resolveChargingVisualPalette(
            chargingMode = chargingMode,
            lightBackground = lightBackground,
            themeAccent = themeAccentColor,
            themeSecondary = themeSecondaryColor,
            glassTint = LiquidGlassManager.activeConfig.tint
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "fast_charge_spin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val dustPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(6400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dust_phase"
    )

    val dustParticles = remember {
        List(32) { i ->
            val seed = ((i * 73 + 19) % 97) / 97f
            val seed2 = ((i * 41 + 31) % 89) / 89f
            ChargingDustParticle(
                angleOffsetRad = ((i.toFloat() / 32f) * (Math.PI * 2.0)).toFloat(),
                orbitRatio = 0.56f + seed * 0.84f,
                angularSpeed = if (i % 3 == 0) 1f else if (i % 3 == 1) 2f else -1f,
                driftAmplitude = 0.04f + seed2 * 0.08f,
                radiusDp = 0.9f + seed2 * 1.45f,
                baseAlpha = 0.42f + seed * 0.48f,
                useSecondaryColor = (i % 3 == 1),
                twinklePhase = seed * 6.28f
            )
        }
    }

    Box(
        modifier = Modifier
            .size(228.dp)
            .testTag("lock_charging_ring"),
        contentAlignment = Alignment.Center
    ) {
        // Multi-layer glowing orbital arcs + themed floating dust motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerOffset = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 20.dp.toPx()

            // Outer aura (high visibility on light & dark backgrounds)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = (if (lightBackground) 0.24f else 0.28f) * pulseAlpha),
                        palette.secondary.copy(alpha = (if (lightBackground) 0.12f else 0.10f) * pulseAlpha),
                        Color.Transparent
                    ),
                    center = centerOffset,
                    radius = radius * 1.42f
                ),
                radius = radius * 1.42f,
                center = centerOffset
            )

            // Subtle frosted inner backdrop so percentage text & AI badge contrast sharply on pure white BG
            drawCircle(
                color = palette.dialSurface,
                radius = radius - 4.dp.toPx(),
                center = centerOffset
            )

            // Outer contrast track ring
            drawCircle(
                color = palette.trackColor,
                radius = radius,
                center = centerOffset,
                style = Stroke(width = if (lightBackground) 3.dp.toPx() else 2.5.dp.toPx())
            )

            // Tiny themed dust particles drifting gracefully inside & around the ring
            for (p in dustParticles) {
                val theta = p.angleOffsetRad + dustPhase * p.angularSpeed * 0.5f
                val radialWobble = sin(dustPhase * 2f + p.twinklePhase) * p.driftAmplitude
                val verticalFloat = sin(dustPhase + p.twinklePhase) * 5.dp.toPx()
                val r = radius * (p.orbitRatio + radialWobble)
                val px = centerOffset.x + r * cos(theta)
                val py = centerOffset.y + r * sin(theta) - verticalFloat
                val twinkle = 0.55f + 0.45f * sin(dustPhase * 2f + p.twinklePhase)
                val dotColor = if (p.useSecondaryColor) palette.secondary else palette.primary
                val dotR = p.radiusDp.dp.toPx()
                val alpha = (p.baseAlpha * twinkle).coerceIn(0.20f, 0.96f)

                drawCircle(
                    color = dotColor.copy(alpha = alpha * 0.28f),
                    radius = dotR * 2.15f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = dotColor.copy(alpha = alpha),
                    radius = dotR,
                    center = Offset(px, py)
                )
            }

            // Rotating electric energy arc (contrast-safe on white & dark wallpapers)
            val inset = centerOffset.x - radius
            val arcDiameter = radius * 2f
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.secondary.copy(alpha = 0.48f),
                        palette.primary,
                        palette.sparkCore
                    ),
                    center = centerOffset
                ),
                startAngle = rotation,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(inset, centerOffset.y - radius),
                size = Size(arcDiameter, arcDiameter),
                style = Stroke(width = 4.8.dp.toPx(), cap = StrokeCap.Round)
            )

            // Leading orbital energy comet spark
            val headRad = Math.toRadians((rotation + 140f).toDouble())
            val dotX = centerOffset.x + (radius * cos(headRad)).toFloat()
            val dotY = centerOffset.y + (radius * sin(headRad)).toFloat()
            drawCircle(
                color = palette.primary.copy(alpha = 0.35f * pulseAlpha),
                radius = 9.dp.toPx(),
                center = Offset(dotX, dotY)
            )
            drawCircle(
                color = palette.sparkCore,
                radius = 4.6.dp.toPx(),
                center = Offset(dotX, dotY)
            )
        }

        // Center Content: Percentage & Badges
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$batteryPct",
                    color = palette.textInk,
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = " %",
                    color = palette.subTextInk,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            Spacer(Modifier.height(4.dp))

            // ALL-Round FastCharge Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "ALL-Round FastCharge",
                    color = palette.subTextInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(5.dp))

            // Mode Tag Pill (AI Optimized / MAX 100W / Cool & Safe)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.badgeBg)
                    .border(0.9.dp, palette.badgeBorder, CircleShape)
                    .padding(horizontal = 9.dp, vertical = 2.5.dp)
            ) {
                Text(
                    text = chargingMode.badge,
                    color = palette.badgeText,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Part 13.1: Contextual Lock Screen Customisation Modal.
 * Allows customising Clock style, Clock color, Lock Wallpaper, Depth, Glow, and Parallax.
 */
@Composable
fun LockScreenCustomizerDialog(
    ctx: Context,
    cfg: Cfg,
    depthEngine: XosDepthEngine,
    onDismiss: () -> Unit
) {
    val lockSp = remember(ctx) { ctx.getSharedPreferences("xos_lock_prefs", Context.MODE_PRIVATE) }
    var selectedClockStyle by remember { mutableIntStateOf(cfg.clockStyle.v) }
    var depthEnabled by remember { mutableStateOf(cfg.depth.v) }
    var glowEnabled by remember { mutableStateOf(depthEngine.characterGlowEnabled) }
    var parallaxEnabled by remember { mutableStateOf(depthEngine.parallaxEnabled) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xE6141824))
                .border(1.2.dp, Color.White.copy(0.25f), RoundedCornerShape(28.dp))
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tune, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Lock Screen Customisation", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp).clickable { onDismiss() }
                )
            }

            Text("VOIDUI LOCK CUSTOMISATION", color = Color(0xFF38BDF8), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)

            val lockCfg = remember(lockSp) { LockCustomConfig(lockSp) }
            var selectedFont by remember { mutableIntStateOf(lockCfg.clockFontIndex) }
            var selectedAppearance by remember { mutableIntStateOf(lockCfg.clockAppearance) }

            // 1. Clock Layout Selector (6 XOS 16 Layouts)
            Text("Clock Layout (${XosClockOptions.layoutNames.getOrElse(selectedClockStyle) { "Tall Stack" }})", color = Color.White.copy(0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                XosClockOptions.layoutNames.forEachIndexed { index, name ->
                    val isSel = selectedClockStyle == index
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSel) Color(0xFF00E5FF).copy(0.25f) else Color.White.copy(0.08f))
                            .border(1.dp, if (isSel) Color(0xFF00E5FF) else Color.White.copy(0.15f), RoundedCornerShape(14.dp))
                            .clickable {
                                selectedClockStyle = index
                                lockCfg.applySnapshot(lockCfg.snapshot().copy(clockStyle = index))
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(name, color = Color.White, fontSize = 11.5.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }

            // 1B. Clock Typography (14 Bundled Fonts including XOS Tall Slab & XOS Tall Stretch)
            Text("Clock Font (${XosClockFonts.get(selectedFont).name})", color = Color.White.copy(0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                XosClockFonts.all.forEach { spec ->
                    val isSel = selectedFont == spec.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSel) Color(0xFF00E5FF).copy(0.25f) else Color.White.copy(0.08f))
                            .border(1.dp, if (isSel) Color(0xFF00E5FF) else Color.White.copy(0.15f), RoundedCornerShape(14.dp))
                            .clickable {
                                selectedFont = spec.id
                                lockCfg.applySnapshot(lockCfg.snapshot().copy(clockFontIndex = spec.id))
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("08:39", color = Color.White, fontSize = 16.sp, fontFamily = spec.fontFamily, fontWeight = spec.weight)
                            Text(spec.name, color = Color.White.copy(0.75f), fontSize = 10.sp)
                        }
                    }
                }
            }

            // 1C. Clock Material Finish (7 Finishes incl. Outline Glass & Neon Glow)
            Text("Clock Finish (${XosClockOptions.appearanceNames.getOrElse(selectedAppearance) { "Outline Glass" }})", color = Color.White.copy(0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                XosClockOptions.appearanceNames.forEachIndexed { index, name ->
                    val isSel = selectedAppearance == index
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSel) Color(0xFF00E5FF).copy(0.25f) else Color.White.copy(0.08f))
                            .border(1.dp, if (isSel) Color(0xFF00E5FF) else Color.White.copy(0.15f), RoundedCornerShape(14.dp))
                            .clickable {
                                selectedAppearance = index
                                lockCfg.applySnapshot(lockCfg.snapshot().copy(clockAppearance = index))
                            }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(name, color = Color.White, fontSize = 11.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }

            // 2. Depth Effect & Glow & Parallax Toggles
            Text("Depth & Cinematic Effects", color = Color.White.copy(0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

            // Depth switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Depth Effect", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Layer clock behind character subject", color = Color.White.copy(0.6f), fontSize = 11.sp)
                }
                Switch(
                    checked = depthEnabled,
                    onCheckedChange = {
                        depthEnabled = it
                        cfg.depth.set(it)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF00E5FF))
                )
            }

            // Character Scanning Glow switch (up & down)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Character Scanning Glow", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Luminous beam sweeps from down to up and back down", color = Color.White.copy(0.6f), fontSize = 11.sp)
                }
                Switch(
                    checked = glowEnabled,
                    onCheckedChange = {
                        glowEnabled = it
                        depthEngine.updateCharacterGlowEnabled(it)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF00E5FF))
                )
            }

            // Parallax switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("3D Parallax Tilt", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Gyro/tilt perspective motion on subject", color = Color.White.copy(0.6f), fontSize = 11.sp)
                }
                Switch(
                    checked = parallaxEnabled,
                    onCheckedChange = {
                        parallaxEnabled = it
                        depthEngine.updateParallaxEnabled(it)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF00E5FF))
                )
            }

            // Live Wallpaper Petals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Interactive Petal Particles", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Floating anime petals reacting to touch & tilt", color = Color.White.copy(0.6f), fontSize = 11.sp)
                }
                Switch(
                    checked = depthEngine.liveWallpaperType == LiveWallpaperType.PARTICLE_SHADER,
                    onCheckedChange = {
                        depthEngine.updateLiveWallpaperType(if (it) LiveWallpaperType.PARTICLE_SHADER else LiveWallpaperType.STATIC_DEPTH)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF00E5FF))
                )
            }

            // System Live Wallpaper Chooser
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(0.12f))
                    .clickable {
                        LiveWallpaperHelper.launchSystemLiveWallpaperChooser(ctx)
                        onDismiss()
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Wallpaper, null, tint = Color(0xFFFFD54F), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open System Live Wallpapers", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            // 3. Built-in Wallpapers for Lock Screen (Part 8 separate wallpaper)
            Text("Set Lock Screen Wallpaper", color = Color.White.copy(0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            val presets = listOf(
                "VoidUI" to com.example.R.drawable.img_voidui_flagship_wp,
                "Bolide" to com.example.R.drawable.wp_bugatti_bolide_default,
                "Bugatti" to com.example.R.drawable.img_bugatti_white_wp,
                "Giyu" to com.example.R.drawable.wp_giyu_overlook,
                "Tanjiro" to com.example.R.drawable.wp_tanjiro_clean,
                "Forest" to com.example.R.drawable.wp_anime_forest,
                "Bronze" to com.example.R.drawable.wp_bronze_ribbon,
                "Mountain" to com.example.R.drawable.wp_mountain_sunset,
                "Aurora" to com.example.R.drawable.wp_aurora_nebula
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (title, resId) ->
                    Box(
                        modifier = Modifier
                            .width(68.dp)
                            .height(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(0.12f))
                            .border(1.dp, Color.White.copy(0.2f), RoundedCornerShape(10.dp))
                            .clickable {
                                WallpaperStore.saveResource(ctx, resId, WallpaperTarget.LOCK)
                                android.widget.Toast.makeText(ctx, "Applied to Lock Screen!", android.widget.Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Done / Apply Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF00E5FF))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Text("Apply Changes", color = Color(0xFF090E17), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Authentic Liquid Glass Numeric Button for Secure Lock Keypad.
 */
@Composable
private fun LiquidGlassKeypadButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val ctx = LocalContext.current
    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    val subLetters = when (label) {
        "2" -> "A B C"
        "3" -> "D E F"
        "4" -> "G H I"
        "5" -> "J K L"
        "6" -> "M N O"
        "7" -> "P Q R S"
        "8" -> "T U V"
        "9" -> "W X Y Z"
        else -> ""
    }

    val keysCfg = com.xos20.launcher.liquidglass.GlassTheme.config(com.xos20.launcher.liquidglass.GlassSlot.Keys)
    val keyOpacity = if (enabled) 1f else 0.45f
    Box(
        modifier = Modifier
            .size(78.dp)
            .springPress()
            .liquidGlass(keysCfg.copy(opacity = keysCfg.opacity * keyOpacity), CircleShape)
            .clickable(enabled = enabled) {
                vibrator?.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 33.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = XosClockFonts.get(13).fontFamily,
                lineHeight = 34.sp
            )
            if (subLetters.isNotEmpty()) {
                Text(
                    text = subLetters,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
            }
        }
    }
}
