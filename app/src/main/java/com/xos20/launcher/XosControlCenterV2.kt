package com.xos20.launcher

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness7
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiCalling3
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xos20.launcher.perf.WallpaperBlurCache
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.shape.CornerBasedShape
import com.xos20.launcher.iosapps.IosAppPalette
import com.xos20.launcher.iosapps.IosLiquidGlassSlider
import com.xos20.launcher.iosapps.IosLiquidGlassSwitch
import com.xos20.launcher.iosapps.TorchSvgIcon
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Default 14 tiles matching the 4-4-4-2 layout of the Control Center reference.
 */
val REFERENCE_CC_TILE_IDS = listOf(
    "air", "hotspot", "torch", "bt",
    "loc", "apps", "battery", "silent",
    "rec", "dnd", "rot", "vib",
    "sync", "qr"
)

/**
 * Void Launcher 4x3 quick tile grid matching Screenshot 2.
 */
val VOID_CC_TILE_IDS = listOf(
    "calc", "torch", "cast", "watch",
    "rec", "theme", "darkmode", "voice",
    "music", "hearing", "remote", "camera"
)

/**
 * Default 4x3 quick toggles for VoidUI XOS Control Center (12 non-hero tiles = 3 full balanced rows of 4).
 */
val VOIDUI_CC_TILE_IDS = listOf(
    "torch", "dnd", "rot", "battery",
    "hotspot", "rec", "loc", "silent",
    "darkmode", "calc", "camera", "settings"
)

@Composable
private fun Modifier.ccGlassSurface(
    slot: GlassSlot = GlassSlot.Pill,
    shape: CornerBasedShape = CircleShape,
    isTile: Boolean = false
): Modifier {
    val _snap = LiquidGlassManager.versionState
    val base = GlassTheme.config(slot)
    val thinRimOn = LiquidGlassManager.thinWhiteRimEnabled
    // Authentic OriginOS 6 milky optical glass:
    // vibrant wallpaper bleed-through, zero rainbow/fisheye warp, silky vertical lift,
    // and razor-sharp diagonal specular rim (strong top-left & bottom-right, delicate mid-sides).
    val resolved = base.copy(
        adaptive = true,
        dark = false,
        blurDp = base.blurDp.coerceIn(22f, 30f),
        bevelDp = 0f,
        strengthDp = 0f,
        chroma = 0f,
        saturation = 1.24f,
        contrast = 1.03f,
        tint = Color.White.copy(alpha = if (isTile) 0.16f else 0.11f),
        rimAlpha = 0.36f,
        specAlpha = 0.16f,
        innerShadow = 0.03f,
        shadowDp = base.shadowDp.coerceIn(0f, 6f),
        shadowAlpha = base.shadowAlpha.coerceIn(0.04f, 0.12f)
    )
    return this
        .clip(shape)
        .liquidGlass(resolved, shape)
        .background(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (isTile) 0.24f else 0.17f),
                0.5f to Color.White.copy(alpha = if (isTile) 0.16f else 0.09f),
                1f to Color.White.copy(alpha = if (isTile) 0.20f else 0.14f)
            ),
            shape = shape
        )
        .let { mod ->
            if (!thinRimOn) mod
            else mod.border(
                width = 0.95.dp,
                brush = Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.56f),
                    0.26f to Color.White.copy(alpha = 0.22f),
                    0.50f to Color.White.copy(alpha = 0.07f),
                    0.76f to Color.White.copy(alpha = 0.18f),
                    1f to Color.White.copy(alpha = 0.38f)
                ),
                shape = shape
            )
        }
}

@Immutable
private data class OriginOs6TileSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val dimmed: Boolean = false
)

private val ORIGIN_OS6_TILES = listOf(
    OriginOs6TileSpec("vowifi", "VoWiFi", Icons.Rounded.WifiCalling3),
    OriginOs6TileSpec("bt", "Bluetooth", Icons.Rounded.Bluetooth),
    OriginOs6TileSpec("rot", "Auto-rotate", Icons.Rounded.ScreenRotation),
    OriginOs6TileSpec("torch", "Flashlight", Icons.Rounded.FlashlightOn),
    OriginOs6TileSpec("loc", "Location", Icons.Rounded.LocationOn),
    OriginOs6TileSpec("hotspot", "Personal hotspot", Icons.Rounded.WifiTethering),
    OriginOs6TileSpec("device_controls", "Device controls", Icons.Rounded.Home),
    OriginOs6TileSpec("wallet", "Wallet", Icons.Rounded.AccountBalanceWallet),
    OriginOs6TileSpec("quick_share", "Quick Share", Icons.Rounded.Link),
    OriginOs6TileSpec("calc", "Calculator", Icons.Rounded.Calculate),
    OriginOs6TileSpec("ultra_game", "Ultra Game Mode", Icons.Rounded.SportsEsports),
    OriginOs6TileSpec("qr", "Scan code", Icons.Rounded.QrCodeScanner)
)

private val ORIGIN_BLUE = Color(0xFF2E80FF)
private val ORIGIN_DATA_GREEN = Color(0xFF34C759)
private val ORIGIN_LABEL_SHADOW = Shadow(
    color = Color.Black.copy(alpha = 0.28f),
    offset = Offset(0f, 1.2f),
    blurRadius = 4f
)

private fun ccLightActiveFill(): Color = Color.White.copy(alpha = 0.84f)
private fun ccTileLightActiveFill(): Color = Color.White.copy(alpha = 0.86f)

private sealed interface CcMiniPanel {
    data object Wifi : CcMiniPanel
    data object MobileData : CcMiniPanel
    data object Brightness : CcMiniPanel
    data object Volume : CcMiniPanel
    data class Tile(val tileId: String, val title: String) : CcMiniPanel
}

private object CcTelemetry {
    fun dateLabel(): String =
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())

    @SuppressLint("MissingPermission")
    fun networkTypeLabel(c: Context): String {
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == false &&
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        ) {
            return "Wi-Fi"
        }
        val tm = c.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return "4G+"
        if (ContextCompat.checkSelfPermission(c, android.Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return "4G+"
        }
        return when (tm.dataNetworkType) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G"
            TelephonyManager.NETWORK_TYPE_LTE -> "4G+"
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSPAP -> "3G"
            else -> "4G"
        }
    }

    fun isHeadsetConnected(c: Context): Boolean {
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return runCatching {
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET || dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
            }
        }.getOrDefault(false)
    }

    fun isAutoBrightness(c: Context): Boolean = runCatching {
        Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }.getOrDefault(false)

    fun setAutoBrightness(c: Context, auto: Boolean) {
        if (Settings.System.canWrite(c)) {
            Settings.System.putInt(
                c.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (auto) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
        } else {
            Sys.open(c, Settings.ACTION_DISPLAY_SETTINGS)
        }
    }

    fun activeMediaController(c: Context): MediaController? {
        if (!NotifStore.enabled.value) return null
        return runCatching {
            val msm = c.getSystemService(MediaSessionManager::class.java)
            val sessions = msm?.getActiveSessions(android.content.ComponentName(c, XosNotificationService::class.java)).orEmpty()
            sessions.firstOrNull {
                val st = it.playbackState?.state
                st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
            } ?: sessions.firstOrNull()
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    fun pairedBluetoothDevices(c: Context): List<String> {
        return runCatching {
            val adapter = c.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(c, android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                return emptyList()
            }
            adapter.bondedDevices.orEmpty().mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }.take(6)
        }.getOrDefault(emptyList())
    }
}

@Composable
fun XosControlCenterV2(
    ui: Ui,
    panel: PanelController,
    onOpenStandBy: () -> Unit = {}
) {
    val c = ui.act
    val view = LocalView.current
    val ccScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) { VoidyFocusStore.initOnce(c) }
    val activeFocus by VoidyFocusStore.mode.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(panel.visible, lifecycleOwner) {
        if (panel.visible) {
            tick++
            while (true) {
                kotlinx.coroutines.delay(1500)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    tick++
                }
            }
        }
    }
    val wallTick = WallpaperStore.changeTick
    var blurredBackdrop by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(panel.visible, wallTick) {
        if (panel.visible) {
            val cacheKey = "cc_origin_blur_v1_$wallTick"
            blurredBackdrop = WallpaperBlurCache.getOrCreateAsync(
                ctx = c,
                key = cacheKey,
                sourceProvider = { WallpaperStore.loadHome(c, 360, 720) },
                maxSidePx = 160,
                radius = 18
            )
        }
    }
    val notifs by NotifStore.items.collectAsState()
    val isScreenRec by NotifStore.screenRecording.collectAsState()
    val jarvisBusy by DynamicBarLiveSignals.jarvisBusyLabel.collectAsState()
    val _glassVer by GlassTheme.version.collectAsState()

    val am = remember { c.getSystemService(AudioManager::class.java) }
    var vol by remember {
        mutableFloatStateOf(
            am.getStreamVolume(AudioManager.STREAM_MUSIC) /
                am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat().coerceAtLeast(1f)
        )
    }
    var bri by remember {
        mutableFloatStateOf(
            runCatching { Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }
                .getOrDefault(0.45f)
        )
    }

    val s = remember(tick, Torch.on) {
        mapOf(
            "wifi" to Sys.wifi(c),
            "cell" to Sys.mobileData(c),
            "bt" to Sys.bt(c),
            "air" to Sys.airplane(c),
            "loc" to Sys.location(c),
            "rot" to Sys.rotation(c),
            "silent" to Sys.silent(c),
            "vib" to Sys.vibrateOnly(c),
            "dnd" to Sys.dnd(c),
            "battery" to Sys.powerSaver(c),
            "sync" to Sys.syncEnabled(),
            "hotspot" to Sys.wifiHotspotActive(c)
        )
    }

    val carriers = remember(tick) { Sys.simCarriers(c) }
    val carrierText = (carriers.firstOrNull()?.takeIf { it.isNotBlank() && it != "Mobile Data" } ?: "Mobile")
    val isVolte = remember(tick) { Sys.volteActive(c) }
    val netType = remember(tick) { CcTelemetry.networkTypeLabel(c) }
    val headsetConnected = remember(tick) { CcTelemetry.isHeadsetConnected(c) }
    val autoBright = remember(tick) { CcTelemetry.isAutoBrightness(c) }
    val batteryPct = remember(tick) {
        runCatching {
            c.getSystemService(BatteryManager::class.java)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                .coerceIn(1, 100)
        }.getOrDefault(76)
    }
    val isCharging = remember(tick) {
        runCatching {
            c.getSystemService(BatteryManager::class.java).isCharging
        }.getOrDefault(false)
    }

    val mediaController = remember(tick, notifs) { CcTelemetry.activeMediaController(c) }
    val notifMedia = notifs.firstOrNull { it.transport }
    val mediaMeta = mediaController?.metadata
    val mediaState = mediaController?.playbackState
    val mediaTitle = mediaMeta?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
        ?.takeIf { it.isNotBlank() }
        ?: notifMedia?.title?.takeIf { it.isNotBlank() }
    val mediaArtist = mediaMeta?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)
        ?.takeIf { it.isNotBlank() }
        ?: notifMedia?.text?.takeIf { it.isNotBlank() }
    val mediaArt: Bitmap? = mediaMeta?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
        ?: mediaMeta?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART)
        ?: notifMedia?.albumArt
    val mediaDuration = mediaMeta?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    val mediaPos = mediaState?.position ?: 0L
    val isMediaPlaying = (mediaState?.state == PlaybackState.STATE_PLAYING) || Sys.isMediaPlaying(c)
    var localPlaying by remember(mediaTitle, isMediaPlaying) { mutableStateOf(isMediaPlaying) }

    var editingCc by remember { mutableStateOf(false) }
    var miniPanel by remember { mutableStateOf<CcMiniPanel?>(null) }

    // Migrate legacy default lists seamlessly to the balanced 4x3 XOS quick tile grid
    var activeTileIds by remember {
        val raw = ui.cfg.ccTiles.v
        val list = if (raw.isBlank() ||
            raw == DEFAULT_ACTIVE_CC_IDS.joinToString(",") ||
            raw == REFERENCE_CC_TILE_IDS.joinToString(",") ||
            raw == VOID_CC_TILE_IDS.joinToString(",") ||
            raw == "bt,torch,air,dnd,rot,battery,hotspot,rec,loc,silent,theme,settings"
        ) {
            VOIDUI_CC_TILE_IDS
        } else {
            raw.split(",").filter { it.isNotBlank() }
        }
        mutableStateOf(list)
    }

    if (miniPanel != null) {
        BackHandler { miniPanel = null }
    } else if (editingCc) {
        BackHandler { editingCc = false }
    }

    val panelProgress = panel.progress.value.coerceIn(0f, 1f)
    val allTileMap = remember { ALL_CC_TILES.associateBy { it.id } }

    fun persistTiles(next: List<String>) {
        activeTileIds = next
        ui.cfg.ccTiles.set(next.joinToString(","))
    }

    fun runTileAction(tileId: String) {
        MotionCatalog.performHaptic(view, HapticCue.Tick)
        when (tileId) {
            "air" -> Sys.open(c, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            "hotspot" -> {
                Toast.makeText(c, "Opening Hotspot & Tethering", Toast.LENGTH_SHORT).show()
                Sys.open(c, Settings.ACTION_WIRELESS_SETTINGS)
            }
            "torch" -> Torch.toggle(c)
            "bt" -> {
                val adapter = runCatching { c.getSystemService(BluetoothManager::class.java)?.adapter }.getOrNull()
                val toggledSilently = runCatching {
                    @Suppress("DEPRECATION")
                    if (adapter != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        if (adapter.isEnabled) adapter.disable() else adapter.enable()
                        true
                    } else false
                }.getOrDefault(false)
                if (!toggledSilently) Sys.open(c, Settings.ACTION_BLUETOOTH_SETTINGS)
            }
            "loc" -> Sys.open(c, Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            "apps" -> {
                ccScope.launch { panel.settle(false) }
                runCatching { c.startActivity(Intent(Settings.ACTION_APPLICATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            "battery" -> Sys.open(c, Settings.ACTION_BATTERY_SAVER_SETTINGS)
            "silent" -> Sys.toggleSilent(c)
            "rec" -> {
                val active = NotifStore.toggleScreenRecording()
                Toast.makeText(c, if (active) "Screen recording started" else "Screen recording saved", Toast.LENGTH_SHORT).show()
            }
            "dnd" -> {
                Sys.toggleDnd(c)
                VoidyFocusStore.setMode(
                    c,
                    if (activeFocus == VoidyFocusMode.DND) VoidyFocusMode.OFF else VoidyFocusMode.DND
                )
            }
            "rot" -> Sys.toggleRotation(c)
            "vib" -> Sys.toggleVibrate(c)
            "sync" -> Sys.open(c, Settings.ACTION_SYNC_SETTINGS)
            "qr", "camera" -> {
                ccScope.launch { panel.settle(false) }
                ui.launch(AppEntry(OWN, "camera", "Camera", -1, 0))
            }
            "vowifi" -> {
                val opened = runCatching {
                    c.startActivity(Intent("android.settings.WIFI_CALLING_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    true
                }.getOrDefault(false)
                if (!opened) Sys.open(c, Settings.ACTION_WIRELESS_SETTINGS)
            }
            "device_controls" -> {
                val opened = runCatching {
                    c.startActivity(Intent("android.settings.ACTION_CAST_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    true
                }.getOrDefault(false)
                if (!opened) Sys.open(c, Settings.ACTION_SETTINGS)
            }
            "wallet" -> {
                val opened = runCatching {
                    c.startActivity(Intent(Settings.ACTION_NFC_PAYMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    true
                }.getOrDefault(false)
                if (!opened) Sys.open(c, Settings.ACTION_NFC_SETTINGS)
            }
            "quick_share" -> {
                ccScope.launch { panel.settle(false) }
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Shared from VoidUI")
                }
                runCatching {
                    c.startActivity(Intent.createChooser(sendIntent, "Quick Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure { Sys.open(c, Settings.ACTION_BLUETOOTH_SETTINGS) }
            }
            "ultra_game" -> {
                ccScope.launch { panel.settle(false) }
                ui.launch(AppEntry(OWN, "xarena", "XArena", -1, 0))
            }
            "dark", "darkmode", "theme" -> Sys.open(c, Settings.ACTION_DISPLAY_SETTINGS)
            "nfc" -> Sys.open(c, Settings.ACTION_NFC_SETTINGS)
            "eye" -> Sys.open(c, Settings.ACTION_NIGHT_DISPLAY_SETTINGS)
            "cast", "remote" -> Sys.open(c, Settings.ACTION_CAST_SETTINGS)
            "watch" -> Sys.open(c, Settings.ACTION_BLUETOOTH_SETTINGS)
            "calc" -> {
                ccScope.launch { panel.settle(false) }
                ui.launch(AppEntry(OWN, "calc", "Calculator", -1, 0))
            }
            "voice" -> {
                ccScope.launch { panel.settle(false) }
                ui.launch(AppEntry(OWN, "recorder", "Voice Memos", -1, 0))
            }
            "music" -> {
                ccScope.launch { panel.settle(false) }
                ui.launch(AppEntry(OWN, "music", "Music", -1, 0))
            }
            "hearing" -> Sys.open(c, Settings.ACTION_SOUND_SETTINGS)
            "jarvis" -> {
                ccScope.launch { panel.settle(false) }
                if (!DynamicBarLiveSignals.openJarvis()) {
                    runCatching {
                        c.startActivity(
                            Intent(c, com.xos20.launcher.jarvis.JarvisAssistantActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }
            "settings" -> Sys.open(c, Settings.ACTION_SETTINGS)
            else -> Sys.open(c, Settings.ACTION_SETTINGS)
        }
    }

    val hasNfc = remember {
        runCatching { c.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC) }.getOrDefault(false)
    }

    fun isTileOn(tileId: String): Boolean = when (tileId) {
        "torch" -> Torch.on
        "silent" -> s["silent"] == true
        "loc" -> s["loc"] == true
        "rot" -> s["rot"] != true
        "dnd" -> s["dnd"] == true
        "air" -> s["air"] == true
        "bt" -> s["bt"] == true
        "rec" -> isScreenRec
        "vib" -> s["vib"] == true
        "battery" -> s["battery"] == true
        "hotspot" -> s["hotspot"] == true
        "sync" -> s["sync"] == true
        "vowifi" -> isVolte
        "device_controls" -> SidekickAiStore.isCompanionVisible && SidekickAiStore.triggerMode != SidekickTriggerMode.OFF
        "jarvis" -> !jarvisBusy.isNullOrBlank()
        else -> false
    }

    fun tileActiveColor(tileId: String): Color = when (tileId) {
        "torch" -> Color(0xFFD97706)
        "silent", "rec" -> IosAppPalette.SystemRed
        "battery", "eye" -> Color(0xFFEAB308)
        "dnd" -> IosAppPalette.SystemIndigo
        else -> ORIGIN_BLUE
    }

    val wifiOn = s["wifi"] == true
    val cellOn = s["cell"] == true && s["air"] != true
    val airOn = s["air"] == true
    val vibOn = s["vib"] == true
    val silentOn = s["silent"] == true
    val dndOn = s["dnd"] == true || activeFocus == VoidyFocusMode.DND

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("control_center_root")
    ) {
        // Cached downsampled blurred wallpaper backdrop (zero per-frame blur cost, 1:1 OriginOS 6 depth)
        val cachedBmp = blurredBackdrop
        if (cachedBmp != null && !cachedBmp.isRecycled) {
            Image(
                bitmap = cachedBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = (panelProgress * 1.15f).coerceIn(0f, 1f)
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x1C0B100D),
                        0.48f to Color(0x100D1210),
                        1f to Color(0x260A0D0C)
                    )
                )
        )
        val availW = maxWidth.value.coerceAtLeast(320f)
        val frameW = availW.coerceAtMost(420f)
        val sc = frameW / 412f
        val sideMargin = (28f * sc).dp
        val cardGap = (20f * sc).dp
        val contentW = (frameW.dp - sideMargin * 2)
        val squareCardSide = (contentW - cardGap) / 2f
        val tileGap = (16f * sc).dp
        val tileSize = minOf((64f * sc).dp, (contentW - tileGap * 3f) / 4f)
        val topCardH = squareCardSide
        val midSectionH = (166f * sc).dp
        val pillH = (midSectionH - (16f * sc).dp) / 2f

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .width(frameW.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = sideMargin)
                .padding(top = (44f * sc).dp, bottom = (28f * sc).dp),
            verticalArrangement = Arrangement.spacedBy((22f * sc).dp)
        ) {
            // 1. OriginOS 6 Top Hero Row: Left 2x2 Connectivity Card | Right Media Player Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topCardH),
                horizontalArrangement = Arrangement.spacedBy(cardGap)
            ) {
                OriginConnectivityCard(
                    wifiOn = wifiOn,
                    cellOn = cellOn,
                    airOn = airOn,
                    staggerProgress = ccStagger(panelProgress, 0),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onWifiClick = {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        val toggled = runCatching {
                            @Suppress("DEPRECATION")
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                (c.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).setWifiEnabled(!wifiOn)
                                true
                            } else false
                        }.getOrDefault(false)
                        if (!toggled) Sys.panel(c, Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)
                    },
                    onWifiLongPress = {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        miniPanel = CcMiniPanel.Wifi
                    },
                    onCellClick = {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        Sys.panel(c, Settings.Panel.ACTION_INTERNET_CONNECTIVITY, Settings.ACTION_DATA_ROAMING_SETTINGS)
                    },
                    onCellLongPress = {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        miniPanel = CcMiniPanel.MobileData
                    },
                    onAirClick = {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        runTileAction("air")
                    }
                )

                OriginMediaCard(
                    title = mediaTitle,
                    artwork = mediaArt,
                    isPlaying = localPlaying,
                    staggerProgress = ccStagger(panelProgress, 1),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("cc_media_card"),
                    onOpenMedia = {
                        runCatching {
                            mediaController?.sessionActivity?.send() ?: notifMedia?.pi?.send()
                        }
                    },
                    onCast = { Sys.open(c, Settings.ACTION_CAST_SETTINGS) },
                    onPrev = {
                        mediaController?.transportControls?.skipToPrevious()
                            ?: Sys.media(c, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                    },
                    onPlayPause = {
                        localPlaying = !localPlaying
                        if (mediaController != null) {
                            if (localPlaying) mediaController.transportControls.play()
                            else mediaController.transportControls.pause()
                        } else {
                            Sys.media(c, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        }
                    },
                    onNext = {
                        mediaController?.transportControls?.skipToNext()
                            ?: Sys.media(c, KeyEvent.KEYCODE_MEDIA_NEXT)
                    }
                )
            }

            // 2. OriginOS 6 Middle Section: Left stacked pills (Vibrate/Mute + DND) | Right Volume & Brightness sliders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(midSectionH),
                horizontalArrangement = Arrangement.spacedBy(cardGap)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy((14f * sc).dp)
                ) {
                    OriginSplitSoundPill(
                        vibOn = vibOn,
                        silentOn = silentOn,
                        staggerProgress = ccStagger(panelProgress, 2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(pillH)
                            .testTag("cc_split_sound_pill"),
                        onVibrateClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            Sys.toggleVibrate(c)
                        },
                        onSilentClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            Sys.toggleSilent(c)
                        }
                    )

                    OriginDndPill(
                        dndOn = dndOn,
                        staggerProgress = ccStagger(panelProgress, 3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(pillH)
                            .testTag("cc_focus_pill"),
                        onClick = {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            Sys.toggleDnd(c)
                            VoidyFocusStore.setMode(
                                c,
                                if (dndOn) VoidyFocusMode.OFF else VoidyFocusMode.DND
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(cardGap)
                ) {
                    // Left slider: Volume (OriginOS 6 blue speaker icon inside crisp white fill)
                    CcRefVerticalSlider(
                        value = vol,
                        onValueChange = { next ->
                            vol = next
                            val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            am.setStreamVolume(AudioManager.STREAM_MUSIC, (next * maxV).roundToInt(), 0)
                        },
                        icon = if (headsetConnected) Icons.Rounded.Headphones else Icons.AutoMirrored.Rounded.VolumeUp,
                        iconTint = ORIGIN_BLUE,
                        badgeColor = Color.White,
                        isAutoBadge = false,
                        contentDescription = if (headsetConnected) "Headphone Volume" else "Volume",
                        staggerProgress = ccStagger(panelProgress, 2),
                        onLongPress = { miniPanel = CcMiniPanel.Volume },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("cc_volume_slider")
                    )

                    // Right slider: Brightness (exact OriginOS 6 charcoal sun-ring with 'A' inside milky white fill)
                    CcRefVerticalSlider(
                        value = bri,
                        onValueChange = { next ->
                            bri = next
                            if (Settings.System.canWrite(c)) {
                                Settings.System.putInt(
                                    c.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS,
                                    (next * 255).toInt().coerceIn(1, 255)
                                )
                            } else {
                                c.window.attributes = c.window.attributes.also { a ->
                                    a.screenBrightness = next.coerceIn(0.02f, 1f)
                                }
                            }
                        },
                        icon = Icons.Rounded.BrightnessAuto,
                        iconTint = Color(0xFF434547),
                        badgeColor = Color.White,
                        isAutoBadge = true,
                        contentDescription = "Brightness",
                        staggerProgress = ccStagger(panelProgress, 3),
                        onLongPress = { miniPanel = CcMiniPanel.Brightness },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("cc_brightness_slider")
                    )
                }
            }

            // 3. OriginOS 6 Bottom 4x3 Labeled Circular Quick Toggle Grid
            val originRows = remember { ORIGIN_OS6_TILES.chunked(4) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = (14f * sc).dp),
                verticalArrangement = Arrangement.spacedBy((22f * sc).dp)
            ) {
                originRows.forEachIndexed { rowIdx, rowTiles ->
                    key(rowIdx) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(tileGap),
                            verticalAlignment = Alignment.Top
                        ) {
                            rowTiles.forEachIndexed { colIdx, tile ->
                                key(tile.id) {
                                    val flatIdx = rowIdx * 4 + colIdx
                                    val isOn = isTileOn(tile.id)
                                    val isDimmed = tile.id == "wallet" && !hasNfc
                                    val activeCol = tileActiveColor(tile.id)
                                    OriginRoundLabeledTile(
                                        spec = tile,
                                        isOn = isOn,
                                        dimmed = isDimmed,
                                        activeIconTint = activeCol,
                                        tileSize = tileSize,
                                        staggerProgress = ccStagger(panelProgress, 4 + flatIdx),
                                        modifier = Modifier.weight(1f),
                                        onClick = { runTileAction(tile.id) },
                                        onLongPress = {
                                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                                            miniPanel = CcMiniPanel.Tile(tile.id, tile.label)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Subtle secondary controls placed cleanly below primary OriginOS 6 viewport
            Spacer(Modifier.height((34f * sc).dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(0.68f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .ccGlassSurface(GlassSlot.Pill, CircleShape, isTile = true)
                        .clickable {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            val next = VoidOsStyleStore.cycleNext(c)
                            Toast.makeText(c, "${next.label} style active", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 16.dp)
                        .testTag("cc_os_style_cycle_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = VoidOsStyleStore.current.label,
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .ccGlassSurface(GlassSlot.Pill, CircleShape, isTile = true)
                        .clickable {
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                            ccScope.launch { panel.settle(false) }
                            ui.launch(AppEntry(OWN, "settings", "Settings", -1, 0))
                        }
                        .padding(horizontal = 16.dp)
                        .testTag("cc_edit_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Settings",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 6. P4 Long-press Mini Quick Panel
        AnimatedVisibility(
            visible = miniPanel != null,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.92f, animationSpec = MotionCatalog.byId("P4").spec()),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.94f),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { miniPanel = null }
                    ),
                contentAlignment = Alignment.Center
            ) {
                miniPanel?.let { activePanel ->
                    CcMiniQuickPanelCard(
                        panel = activePanel,
                        ctx = c,
                        bri = bri,
                        vol = vol,
                        autoBright = autoBright,
                        onSetBri = { v ->
                            bri = v
                            if (Settings.System.canWrite(c)) {
                                Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (v * 255).toInt().coerceIn(1, 255))
                            }
                        },
                        onSetVol = { v ->
                            vol = v
                            val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            am.setStreamVolume(AudioManager.STREAM_MUSIC, (v * maxV).roundToInt(), 0)
                        },
                        onDismiss = { miniPanel = null }
                    )
                }
            }
        }
    }
}

private fun ccStagger(panelProgress: Float, index: Int): Float {
    val start = (index * 0.018f).coerceAtMost(0.32f)
    return ((panelProgress - start) / (1f - start)).coerceIn(0f, 1f)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CcIosConnectivitySquare(
    airOn: Boolean,
    btOn: Boolean,
    wifiOn: Boolean,
    cellOn: Boolean,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onAirplaneClick: () -> Unit,
    onBluetoothClick: () -> Unit,
    onBluetoothLongPress: () -> Unit,
    onWifiClick: () -> Unit,
    onWifiLongPress: () -> Unit,
    onCellClick: () -> Unit,
    onCellLongPress: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.92f + 0.08f * staggerProgress
                scaleX = sc
                scaleY = sc
            }
            .ccGlassSurface(GlassSlot.Panel, shape)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CcConnectivityOrb(
                icon = Icons.Rounded.Flight,
                label = "Airplane Mode",
                on = airOn,
                activeColor = IosAppPalette.SystemOrange,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("cc_airplane_pill"),
                onClick = onAirplaneClick,
                onLongPress = onAirplaneClick
            )
            CcConnectivityOrb(
                icon = Icons.Rounded.Bluetooth,
                label = "Bluetooth",
                on = btOn,
                activeColor = IosAppPalette.SystemBlue,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("cc_bluetooth_pill"),
                onClick = onBluetoothClick,
                onLongPress = onBluetoothLongPress
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CcConnectivityOrb(
                icon = Icons.Rounded.Wifi,
                label = "Wi-Fi",
                on = wifiOn,
                activeColor = IosAppPalette.SystemBlue,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("cc_wifi_pill"),
                onClick = onWifiClick,
                onLongPress = onWifiLongPress
            )
            CcConnectivityOrb(
                icon = Icons.Rounded.SignalCellularAlt,
                label = "Mobile Data",
                on = cellOn,
                activeColor = IosAppPalette.SystemGreen,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("cc_mobile_data_pill"),
                onClick = onCellClick,
                onLongPress = onCellLongPress
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CcConnectivityOrb(
    icon: ImageVector,
    label: String,
    on: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (on) activeColor else Color.White.copy(alpha = 0.16f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "cc_conn_orb_bg"
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = 0.8.dp,
                color = if (on) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.24f),
                shape = CircleShape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CcHeroCircleOrb(
    icon: ImageVector,
    label: String,
    isOn: Boolean,
    activeIconTint: Color,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    val fillFrac by animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "cc_hero_orb_fill"
    )
    val glyphTint by animateColorAsState(
        targetValue = if (isOn) activeIconTint else Color.White,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "cc_hero_orb_tint"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.92f + 0.08f * staggerProgress
                scaleX = sc
                scaleY = sc
            }
            .ccGlassSurface(GlassSlot.Pill, CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress
            ),
        contentAlignment = Alignment.Center
    ) {
        if (fillFrac > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .scale(fillFrac)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.96f), ccTileLightActiveFill())
                        )
                    )
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = glyphTint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun CcFocusCapsulePill(
    focusMode: VoidyFocusMode,
    isOn: Boolean,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val activeAccent = if (focusMode != VoidyFocusMode.OFF) focusMode.color else IosAppPalette.SystemIndigo
    val orbBg by animateColorAsState(
        targetValue = if (isOn) activeAccent else Color.White.copy(alpha = 0.16f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "cc_focus_orb"
    )
    val inkTint = if (isOn) Color(0xFF0F172A) else Color.White
    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.92f + 0.08f * staggerProgress
                scaleX = sc
                scaleY = sc
            }
            .then(
                if (isOn) {
                    Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.94f), ccLightActiveFill())
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                } else {
                    Modifier.ccGlassSurface(GlassSlot.Pill, CircleShape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(orbBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = focusMode.icon,
                contentDescription = "Focus",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = when {
                focusMode != VoidyFocusMode.OFF -> focusMode.label
                isOn -> "Do Not Disturb"
                else -> "Focus"
            },
            color = inkTint,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CcStandByCapsulePill(
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.92f + 0.08f * staggerProgress
                scaleX = sc
                scaleY = sc
            }
            .ccGlassSurface(GlassSlot.Pill, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFF0A84FF).copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.WbSunny,
                contentDescription = "StandBy",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = "StandBy",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CcNetworkCapsulePill(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isOn: Boolean,
    activeColor: Color,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    val orbBg by animateColorAsState(
        targetValue = if (isOn) activeColor else Color.White.copy(alpha = 0.18f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "cc_net_orb"
    )
    // Exact XOS look: frosted glass pill stays translucent even when ON, active circular badge glows in color!
    val titleColor = Color.White.copy(alpha = 0.96f)
    val subtitleColor = Color.White.copy(alpha = 0.76f)
    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.92f + 0.08f * staggerProgress
                scaleX = sc
                scaleY = sc
            }
            .ccGlassSurface(GlassSlot.Pill, CircleShape)
            .then(
                if (isOn) {
                    Modifier.border(
                        width = 1.dp,
                        color = activeColor.copy(alpha = 0.50f),
                        shape = CircleShape
                    )
                } else Modifier
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(orbBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 13.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = subtitleColor,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CcRefMediaCard(
    title: String?,
    artist: String?,
    artwork: Bitmap?,
    isPlaying: Boolean,
    progress: Float?,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onOpenMedia: () -> Unit,
    onCast: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    val active = title != null
    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.92f + 0.08f * staggerProgress
                scaleX = sc
                scaleY = sc
            }
            .ccGlassSurface(GlassSlot.Panel, shape)
            .clickable(onClick = onOpenMedia)
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.32f)
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(modifier = Modifier.size(44.dp)) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (artwork != null) {
                            Image(
                                bitmap = artwork.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF007AFF))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onCast),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Cast,
                        contentDescription = "Cast media",
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title ?: "Not Playing",
                    color = Color.White.copy(alpha = if (active) 0.98f else 0.92f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start
                )
                if (!artist.isNullOrBlank()) {
                    Text(
                        text = artist,
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start
                    )
                }
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .height(2.5.dp)
                            .clip(CircleShape),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.22f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val ctrlAlpha = if (active) 0.96f else 0.45f
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(32.dp).clip(CircleShape).clickable(onClick = onPrev),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White.copy(alpha = ctrlAlpha), modifier = Modifier.size(21.dp))
                }
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(36.dp).clip(CircleShape).clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying && active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Play or Pause",
                        tint = Color.White.copy(alpha = if (active) 0.98f else 0.72f),
                        modifier = Modifier.size(26.dp)
                    )
                }
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(32.dp).clip(CircleShape).clickable(onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White.copy(alpha = ctrlAlpha), modifier = Modifier.size(21.dp))
                }
            }
        }
    }
}

private fun formatCcMediaTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.getDefault(), "%d:%02d", m, s)
}

@Composable
private fun CcOriginWideMediaCard(
    title: String?,
    artist: String?,
    artwork: Bitmap?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onOpenMedia: () -> Unit,
    onCast: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    val active = title != null
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    var liked by remember(title) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.94f + 0.06f * staggerProgress
                scaleX = sc
                scaleY = sc
            }
            .ccGlassSurface(GlassSlot.Panel, shape)
            .clickable(onClick = onOpenMedia)
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.24f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (artwork != null) {
                            Image(
                                bitmap = artwork.asImageBitmap(),
                                contentDescription = "Album art",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = title ?: "Not Playing",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artist ?: "Tap to open music",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onCast),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Cast,
                        contentDescription = "Audio output",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formatCcMediaTime(positionMs),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
                LinearProgressIndicator(
                    progress = { if (active) progress else 0.08f },
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape),
                    color = Color.White.copy(alpha = 0.95f),
                    trackColor = Color.White.copy(alpha = 0.25f)
                )
                Text(
                    text = if (durationMs > 0L) formatCcMediaTime(durationMs) else "--:--",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(32.dp).clip(CircleShape).clickable { liked = !liked },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (liked) Color(0xFFFF2D55) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(34.dp).clip(CircleShape).clickable(onClick = onPrev),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(38.dp).clip(CircleShape).clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying && active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Play or Pause",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(34.dp).clip(CircleShape).clickable(onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(32.dp).clip(CircleShape).clickable(onClick = onCast),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.GraphicEq, "Equalizer & Cast", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun CcRefVerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    icon: ImageVector,
    iconTint: Color,
    badgeColor: Color = Color.White,
    isAutoBadge: Boolean = false,
    contentDescription: String,
    staggerProgress: Float,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var sliderVal by remember(value) { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    var touched by remember { mutableStateOf(false) }
    var overshootPx by remember { mutableFloatStateOf(0f) }
    var lastBucket by remember { mutableIntStateOf(if (value >= 0.99f) 2 else if (value <= 0.01f) 0 else 1) }

    val touchScale by animateFloatAsState(
        targetValue = if (touched) 1.03f else 1f,
        animationSpec = MotionCatalog.byId("P3").spec(),
        label = "slider_touch_scale"
    )
    val animatedOvershoot by animateFloatAsState(
        targetValue = overshootPx,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 420f),
        label = "slider_overshoot"
    )

    fun checkMilestoneHaptic(next: Float) {
        val bucket = when {
            next <= 0.01f -> 0
            next >= 0.99f -> 2
            abs(next - 0.5f) < 0.03f -> 50
            else -> -1
        }
        if (bucket != -1 && bucket != lastBucket) {
            MotionCatalog.performHaptic(view, HapticCue.Tick)
        }
        if (bucket != -1) lastBucket = bucket
    }

    val shape = RoundedCornerShape(32.dp)
    val iconOnLight = sliderVal >= 0.22f
    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                scaleX = touchScale * (0.92f + 0.08f * staggerProgress)
                scaleY = touchScale * (0.92f + 0.08f * staggerProgress)
                translationY = animatedOvershoot
            }
            .ccGlassSurface(GlassSlot.Pill, shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { off ->
                        val h = size.height.coerceAtLeast(1).toFloat()
                        val next = (1f - off.y / h).coerceIn(0f, 1f)
                        sliderVal = next
                        checkMilestoneHaptic(next)
                        onValueChange(next)
                    },
                    onLongPress = {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        onLongPress()
                    }
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { touched = true },
                    onDragEnd = {
                        touched = false
                        overshootPx = 0f
                    },
                    onDragCancel = {
                        touched = false
                        overshootPx = 0f
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        val candidate = sliderVal - (dragAmount / h)
                        overshootPx = when {
                            candidate > 1f -> -((candidate - 1f) * 32f).coerceAtMost(14f)
                            candidate < 0f -> ((-candidate) * 32f).coerceAtMost(14f)
                            else -> 0f
                        }
                        val next = candidate.coerceIn(0f, 1f)
                        sliderVal = next
                        checkMilestoneHaptic(next)
                        onValueChange(next)
                    }
                )
            }
    ) {
        // Draw-phase fill isolation: updates at 120/144 Hz without recomposing child layout nodes
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val frac = sliderVal.coerceIn(0f, 1f)
                    if (frac > 0.01f) {
                        val fillH = size.height * frac
                        drawRect(
                            color = Color(0xFFF3F5F4),
                            topLeft = Offset(0f, size.height - fillH),
                            size = Size(size.width, fillH)
                        )
                    }
                }
        )
        // Outer luminous glass rim drawn OVER the white fill so even 95% brightness stays glassy
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 0.95.dp,
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.56f),
                        0.3f to Color.White.copy(alpha = 0.18f),
                        0.6f to Color.White.copy(alpha = 0.08f),
                        1f to Color.White.copy(alpha = 0.36f)
                    ),
                    shape = shape
                )
        )
        // Exact OriginOS 6 bottom glyph (custom Sun-with-'A' for Brightness, crisp blue Speaker for Volume)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 17.dp),
            contentAlignment = Alignment.Center
        ) {
            val activeTint = if (iconOnLight) iconTint else Color.White.copy(alpha = 0.95f)
            if (isAutoBadge) {
                OriginAutoBrightnessIcon(
                    tint = activeTint,
                    size = 30.dp,
                    showAutoLetter = true
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = activeTint,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CcRefRoundTile(
    tile: CcTileDef,
    index: Int,
    isOn: Boolean,
    activeColor: Color,
    editMode: Boolean,
    isBeingDragged: Boolean,
    dragOffset: Offset,
    staggerProgress: Float,
    tileSize: Dp,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val fillFrac by animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "cc_tile_fill"
    )
    val glyphTint by animateColorAsState(
        targetValue = if (isOn) activeColor else Color.White,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "cc_tile_glyph"
    )

    val jiggleRot = if (editMode) {
        val inf = rememberInfiniteTransition(label = "cc_jiggle_$index")
        val phaseShift = if (index % 2 == 0) 1f else -1f
        val r by inf.animateFloat(
            initialValue = -2.2f * phaseShift,
            targetValue = 2.2f * phaseShift,
            animationSpec = infiniteRepeatable(tween(150 + (index % 4) * 20), RepeatMode.Reverse),
            label = "rot"
        )
        r
    } else 0f

    // Exact XOS screenshot: crisp pure circular frosted buttons, ZERO text labels outside edit mode
    val tileShape = CircleShape
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = (0.9f + 0.1f * staggerProgress) * (if (isBeingDragged) 1.12f else 1f)
                scaleX = sc
                scaleY = sc
                rotationZ = if (isBeingDragged) 0f else jiggleRot
                translationX = dragOffset.x
                translationY = dragOffset.y
            }
    ) {
        Box(modifier = Modifier.size(tileSize)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .ccGlassSurface(GlassSlot.Pill, tileShape)
                    .then(
                        if (editMode) {
                            Modifier
                                .clickable(onClick = onClick)
                                .pointerInput(tile.id) {
                                    detectDragGestures(
                                        onDragStart = { onDragStart() },
                                        onDragEnd = { onDragEnd() },
                                        onDragCancel = { onDragEnd() },
                                        onDrag = { ch, amt ->
                                            ch.consume()
                                            onDragDelta(amt.x, amt.y)
                                        }
                                    )
                                }
                        } else {
                            Modifier.combinedClickable(
                                onClick = onClick,
                                onLongClick = onLongPress
                            )
                        }
                    )
                    .testTag("cc_tile_${tile.id}"),
                contentAlignment = Alignment.Center
            ) {
                if (fillFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(fillFrac)
                            .clip(tileShape)
                            .background(Color.White)
                    )
                }
                if (tile.id == "torch") {
                    TorchSvgIcon(
                        isOn = isOn,
                        size = tileSize * 0.42f,
                        onTint = Color(0xFFD97706),
                        offTint = Color.White,
                        beamColor = Color(0xFFF59E0B),
                        showGlow = false
                    )
                } else {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = tile.label,
                        tint = glyphTint,
                        modifier = Modifier.size(tileSize * 0.41f)
                    )
                }
            }
            if (editMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                        .clickable(onClick = onClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Remove, "Remove ${tile.label}", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        if (editMode) {
            Text(
                text = tile.label,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CcMiniQuickPanelCard(
    panel: CcMiniPanel,
    ctx: Context,
    bri: Float,
    vol: Float,
    autoBright: Boolean,
    onSetBri: (Float) -> Unit,
    onSetVol: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth(0.84f)
            .ccGlassSurface(GlassSlot.Panel, RoundedCornerShape(28.dp))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {}
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (panel) {
            CcMiniPanel.Wifi -> {
                Text("Wi-Fi Networks", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (Sys.wifi(ctx)) "Wi-Fi is active • Tap below to switch network" else "Wi-Fi is currently Off",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.5.sp
                )
                CcPanelActionButton("Open Wi-Fi Picker") {
                    onDismiss()
                    Sys.panel(ctx, Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)
                }
            }
            CcMiniPanel.MobileData -> {
                val totalMb = (Sys.totalBytesTxRx() / (1024.0 * 1024.0))
                Text("Mobile Data & Usage", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Carrier: ${Sys.carrierLabel(ctx)} • Network: ${CcTelemetry.networkTypeLabel(ctx)}", color = Color.White.copy(0.75f), fontSize = 12.5.sp)
                Text("Session traffic: ${String.format("%.1f", totalMb)} MB", color = Color(0xFF22C55E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                CcPanelActionButton("Open Network Settings") {
                    onDismiss()
                    Sys.open(ctx, Settings.ACTION_DATA_USAGE_SETTINGS)
                }
            }
            CcMiniPanel.Brightness -> {
                var autoOn by remember { mutableStateOf(autoBright) }
                Text("Display Brightness", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Adaptive / Auto Brightness", color = Color.White, fontSize = 13.sp)
                    IosLiquidGlassSwitch(
                        checked = autoOn,
                        onCheckedChange = {
                            autoOn = it
                            CcTelemetry.setAutoBrightness(ctx, it)
                        },
                        accentColor = IosAppPalette.SystemOrange,
                        darkSurface = true
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.25f to "25%", 0.5f to "50%", 0.75f to "75%", 1f to "100%").forEach { (v, lbl) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable { onSetBri(v) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            CcMiniPanel.Volume -> {
                var vState by remember { mutableFloatStateOf(vol) }
                Text("Media Volume", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                IosLiquidGlassSlider(
                    value = vState,
                    onValueChange = {
                        vState = it
                        onSetVol(it)
                    },
                    accentColor = IosAppPalette.SystemBlue,
                    darkSurface = true
                )
                CcPanelActionButton("Sound Settings") {
                    onDismiss()
                    Sys.open(ctx, Settings.ACTION_SOUND_SETTINGS)
                }
            }
            is CcMiniPanel.Tile -> {
                Text(panel.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (panel.tileId == "bt") {
                    val devices = remember { CcTelemetry.pairedBluetoothDevices(ctx) }
                    if (devices.isEmpty()) {
                        Text("Open Bluetooth to pair or connect audio devices.", color = Color.White.copy(0.72f), fontSize = 12.5.sp)
                    } else {
                        devices.forEach { dev ->
                            Text("• $dev", color = Color.White.copy(0.86f), fontSize = 13.sp)
                        }
                    }
                    CcPanelActionButton("Bluetooth Devices") {
                        onDismiss()
                        Sys.open(ctx, Settings.ACTION_BLUETOOTH_SETTINGS)
                    }
                } else if (panel.tileId == "silent" || panel.tileId == "vib") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AudioManager.RINGER_MODE_NORMAL to "Ring",
                            AudioManager.RINGER_MODE_VIBRATE to "Vibrate",
                            AudioManager.RINGER_MODE_SILENT to "Silent"
                        ).forEach { (mode, lbl) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable {
                                        runCatching { ctx.getSystemService(AudioManager::class.java).ringerMode = mode }
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    Text("Configure ${panel.title} in system settings.", color = Color.White.copy(0.72f), fontSize = 12.5.sp)
                    CcPanelActionButton("Open Settings") {
                        onDismiss()
                        Sys.open(ctx, Settings.ACTION_SETTINGS)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OriginConnectivityCard(
    wifiOn: Boolean,
    cellOn: Boolean,
    airOn: Boolean,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onWifiClick: () -> Unit,
    onWifiLongPress: () -> Unit,
    onCellClick: () -> Unit,
    onCellLongPress: () -> Unit,
    onAirClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(30.dp)
    val wifiOrbBg by animateColorAsState(
        targetValue = if (wifiOn) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_wifi_bg"
    )
    val cellOrbBg by animateColorAsState(
        targetValue = if (cellOn) ORIGIN_DATA_GREEN else Color.White.copy(alpha = 0.20f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_cell_bg"
    )
    val airOrbBg by animateColorAsState(
        targetValue = if (airOn) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.20f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_air_bg"
    )
    val airGlyphTint by animateColorAsState(
        targetValue = if (airOn) Color(0xFFF59E0B) else Color.White,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_air_tint"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.94f + 0.06f * staggerProgress
                scaleX = sc
                scaleY = sc
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .ccGlassSurface(GlassSlot.Panel, cardShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top row: Wi-Fi circular orb + "Wi-Fi" label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(26.dp))
                .combinedClickable(
                    onClick = onWifiClick,
                    onLongClick = onWifiLongPress
                )
                .testTag("cc_wifi_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(wifiOrbBg)
                    .border(
                        width = 0.6.dp,
                        color = Color.White.copy(alpha = if (wifiOn) 0.34f else 0.16f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = "Wi-Fi",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "Wi-Fi",
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = ORIGIN_LABEL_SHADOW)
            )
        }

        // Delicate horizontal hairline divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 7.dp)
                .height(0.75.dp)
                .background(Color.White.copy(alpha = 0.22f))
        )

        // Bottom row: Mobile Data (emerald green #34C759 when ON) & Airplane Mode (pointed right!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(cellOrbBg)
                    .combinedClickable(
                        onClick = onCellClick,
                        onLongClick = onCellLongPress
                    )
                    .testTag("cc_mobile_data_pill"),
                contentAlignment = Alignment.Center
            ) {
                OriginMobileDataIcon(
                    tint = Color.White,
                    size = 28.dp
                )
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(airOrbBg)
                    .clickable(onClick = onAirClick)
                    .testTag("cc_airplane_orb"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flight,
                    contentDescription = "Airplane Mode",
                    tint = airGlyphTint,
                    modifier = Modifier
                        .size(26.dp)
                        .rotate(90f)
                )
            }
        }
    }
}

@Composable
private fun OriginMediaCard(
    title: String?,
    artwork: Bitmap?,
    isPlaying: Boolean,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onOpenMedia: () -> Unit,
    onCast: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val cardShape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.94f + 0.06f * staggerProgress
                scaleX = sc
                scaleY = sc
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .ccGlassSurface(GlassSlot.Panel, cardShape)
            .clickable(onClick = onOpenMedia)
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.28f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 15.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFECEFED).copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (artwork != null) {
                        Image(
                            bitmap = artwork.asImageBitmap(),
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color(0xFFB5BABC),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onCast),
                    contentAlignment = Alignment.Center
                ) {
                    OriginCastOutputIcon(
                        tint = Color.White.copy(alpha = 0.34f),
                        size = 24.dp
                    )
                }
            }

            Text(
                text = title ?: "Not playing",
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = ORIGIN_LABEL_SHADOW)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPrev),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying && title != null) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Play or Pause",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        "Next",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OriginSplitSoundPill(
    vibOn: Boolean,
    silentOn: Boolean,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onVibrateClick: () -> Unit,
    onSilentClick: () -> Unit
) {
    val vibBg by animateColorAsState(
        targetValue = if (vibOn) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.14f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_vib_bg"
    )
    val vibTint by animateColorAsState(
        targetValue = if (vibOn) ORIGIN_BLUE else Color.White,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_vib_tint"
    )
    val silentBg by animateColorAsState(
        targetValue = if (silentOn) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.14f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_silent_bg"
    )
    val silentTint by animateColorAsState(
        targetValue = if (silentOn) IosAppPalette.SystemRed else Color.White,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_silent_tint"
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.94f + 0.06f * staggerProgress
                scaleX = sc
                scaleY = sc
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .ccGlassSurface(GlassSlot.Pill, CircleShape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onVibrateClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(vibBg),
                contentAlignment = Alignment.Center
            ) {
                OriginVibrateIcon(
                    tint = vibTint,
                    size = 26.dp
                )
            }
        }
        Box(
            modifier = Modifier
                .width(0.8.dp)
                .height(24.dp)
                .background(Color.White.copy(alpha = 0.25f))
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onSilentClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(silentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = "Mute",
                    tint = silentTint,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun OriginDndPill(
    dndOn: Boolean,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgFill by animateColorAsState(
        targetValue = if (dndOn) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.16f),
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_dnd_orb"
    )
    val iconTint by animateColorAsState(
        targetValue = if (dndOn) IosAppPalette.SystemIndigo else Color.White,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_dnd_tint"
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.94f + 0.06f * staggerProgress
                scaleX = sc
                scaleY = sc
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .ccGlassSurface(GlassSlot.Pill, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(bgFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.DarkMode,
                contentDescription = "Do Not Disturb",
                tint = iconTint,
                modifier = Modifier.size(23.dp)
            )
        }
        Text(
            text = "Do Not\nDisturb",
            color = Color.White,
            fontSize = 14.sp,
            lineHeight = 16.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.15).sp,
            maxLines = 2,
            style = TextStyle(shadow = ORIGIN_LABEL_SHADOW)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OriginRoundLabeledTile(
    spec: OriginOs6TileSpec,
    isOn: Boolean,
    dimmed: Boolean,
    activeIconTint: Color,
    tileSize: Dp,
    staggerProgress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val fillFrac by animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_tile_fill"
    )
    val glyphTint by animateColorAsState(
        targetValue = when {
            isOn -> activeIconTint
            dimmed -> Color.White.copy(alpha = 0.36f)
            else -> Color.White
        },
        animationSpec = MotionCatalog.byId("P2").spec(),
        label = "origin_tile_glyph"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                alpha = staggerProgress
                val sc = 0.92f + 0.08f * staggerProgress
                scaleX = sc
                scaleY = sc
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(tileSize)
                .ccGlassSurface(GlassSlot.Pill, CircleShape, isTile = true)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongPress
                )
                .testTag("cc_tile_${spec.id}"),
            contentAlignment = Alignment.Center
        ) {
            if (fillFrac > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(fillFrac)
                        .clip(CircleShape)
                        .background(Color(0xFFF6F7F7))
                )
            }
            val iconSz = tileSize * 0.45f
            when (spec.id) {
                "torch" -> TorchSvgIcon(
                    isOn = isOn,
                    size = iconSz,
                    onTint = activeIconTint,
                    offTint = glyphTint,
                    beamColor = Color(0xFFF59E0B),
                    showGlow = false
                )
                "rot" -> OriginAutoRotateIcon(tint = glyphTint, size = iconSz)
                "hotspot" -> OriginHotspotIcon(tint = glyphTint, size = iconSz)
                "device_controls" -> OriginDeviceHomeIcon(tint = glyphTint, size = iconSz * 0.94f)
                "quick_share" -> OriginQuickShareIcon(tint = glyphTint, size = iconSz)
                "calc" -> OriginCalculatorIcon(tint = glyphTint, size = iconSz)
                "qr" -> OriginScanCodeIcon(tint = glyphTint, size = iconSz)
                else -> Icon(
                    imageVector = spec.icon,
                    contentDescription = spec.label,
                    tint = glyphTint,
                    modifier = Modifier.size(iconSz)
                )
            }
        }
        Text(
            text = spec.label,
            color = if (dimmed) Color.White.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.95f),
            fontSize = 11.8.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.1).sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(shadow = ORIGIN_LABEL_SHADOW)
        )
    }
}

@Composable
private fun CcPanelActionButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .background(Color(0xFF0A84FF))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
