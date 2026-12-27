package com.xos20.launcher

import android.content.Context
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class VoidyFocusMode(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val summary: String
) {
    OFF(
        label = "Off",
        icon = Icons.Rounded.Bedtime,
        color = Color(0xFF8E8E93),
        summary = "All alerts & live banners allowed"
    ),
    PERSONAL(
        label = "Personal",
        icon = Icons.Rounded.Person,
        color = Color(0xFF5E5CE6),
        summary = "Prioritizes family, messages & calendar"
    ),
    WORK(
        label = "Work",
        icon = Icons.Rounded.Work,
        color = Color(0xFF0A84FF),
        summary = "Focuses productivity apps & schedule"
    ),
    SLEEP(
        label = "Sleep",
        icon = Icons.Rounded.NightlightRound,
        color = Color(0xFF32D74B),
        summary = "Dims lock screen & preserves alarms"
    ),
    GAMING(
        label = "Gaming",
        icon = Icons.Rounded.SportsEsports,
        color = Color(0xFFFF9F0A),
        summary = "Silence banners while in XArena Boost"
    ),
    DND(
        label = "Do Not Disturb",
        icon = Icons.Rounded.NotificationsOff,
        color = Color(0xFF5E5CE6),
        summary = "Mutes calls & popups except starred"
    )
}

object VoidyFocusStore {
    private const val PREF_FILE = "voidy_focus_prefs"
    private const val KEY_FOCUS = "focus_mode"

    @Volatile
    private var initialized = false

    private val _mode = MutableStateFlow(VoidyFocusMode.OFF)
    val mode: StateFlow<VoidyFocusMode> = _mode.asStateFlow()

    fun initOnce(ctx: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val sp = ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            val saved = sp.getString(KEY_FOCUS, VoidyFocusMode.OFF.name)
            _mode.value = VoidyFocusMode.entries.firstOrNull { it.name == saved } ?: VoidyFocusMode.OFF
            initialized = true
        }
    }

    fun setMode(ctx: Context, next: VoidyFocusMode) {
        _mode.value = next
        initialized = true
        ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FOCUS, next.name)
            .apply()
    }

    fun cycleNext(ctx: Context): VoidyFocusMode {
        val entries = VoidyFocusMode.entries
        val next = entries[(entries.indexOf(_mode.value) + 1) % entries.size]
        setMode(ctx, next)
        return next
    }
}

enum class VoidyEcosystem(
    val label: String,
    val accent: Color,
    val tagline: String
) {
    APPLE_IOS(
        label = "iOS",
        accent = Color(0xFF007AFF),
        tagline = "Super Liquid Glass, StandBy & Continuity"
    ),
    HYPER_OS(
        label = "HyperOS",
        accent = Color(0xFF2563EB),
        tagline = "Frosted depth tiles, tactile physics & Control Center"
    ),
    COLOR_OS(
        label = "ColorOS",
        accent = Color(0xFF00B894),
        tagline = "Aquamorphic cards, Fluid Bar & smooth transitions"
    ),
    PIXEL_M3E(
        label = "Pixel M3E",
        accent = Color(0xFF34A853),
        tagline = "Material 3 Expressive, At a Glance & AI"
    ),
    XOS_16(
        label = "XOS 16",
        accent = Color(0xFFFF6D00),
        tagline = "Smart Sidebar, XArena, Charging & AI Depth"
    )
}

sealed interface VoidyFeatureAction {
    data class OpenScreen(val key: String) : VoidyFeatureAction
    data class OpenDialog(val key: String) : VoidyFeatureAction
    data object OpenStandBy : VoidyFeatureAction
    data object CycleFocus : VoidyFeatureAction
    data object OpenSmartSidebar : VoidyFeatureAction
    data object OpenSpotlight : VoidyFeatureAction
    data object OpenControlCenter : VoidyFeatureAction
    data object ToggleDepthEffect : VoidyFeatureAction
    data object ToggleDynamicBar : VoidyFeatureAction
    data object TriggerScreenshot : VoidyFeatureAction
}

data class VoidyFeatureSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val ecosystem: VoidyEcosystem,
    val icon: ImageVector,
    val action: VoidyFeatureAction
)

object VoidyOsFeatureCatalog {
    val all: List<VoidyFeatureSpec> = listOf(
        // Apple iOS 26 & 18 Signature Capabilities
        VoidyFeatureSpec(
            id = "ios_liquid_glass",
            title = "Liquid Glass Studio",
            subtitle = "Real-time 3D refraction, bevel, chromatic edge & presets",
            badge = "iOS 26",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.AutoAwesome,
            action = VoidyFeatureAction.OpenDialog("glass_preview")
        ),
        VoidyFeatureSpec(
            id = "ios_dynamic_island",
            title = "Dynamic Island Studio",
            subtitle = "Morphing live activities, timers, calls & 12 motion curves",
            badge = "Live",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Tune,
            action = VoidyFeatureAction.OpenScreen("DynamicBarStudio")
        ),
        VoidyFeatureSpec(
            id = "ios_standby",
            title = "StandBy Smart Display",
            subtitle = "Full-screen ambient clock, calendar, battery & red Night Mode",
            badge = "OLED",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.LockClock,
            action = VoidyFeatureAction.OpenStandBy
        ),
        VoidyFeatureSpec(
            id = "ios_focus",
            title = "Focus Profiles",
            subtitle = "Switch Personal, Work, Sleep, Gaming & Do Not Disturb",
            badge = "Modes",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Bedtime,
            action = VoidyFeatureAction.CycleFocus
        ),
        VoidyFeatureSpec(
            id = "ios_control_center",
            title = "Control Center 2.0",
            subtitle = "Modular glass tiles, brightness/volume pills & quick media",
            badge = "Swipe",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.DashboardCustomize,
            action = VoidyFeatureAction.OpenControlCenter
        ),
        VoidyFeatureSpec(
            id = "ios_lock_studio",
            title = "Lock Screen Studio",
            subtitle = "Custom tall serif/slab clocks, depth layer & color finishes",
            badge = "Poster",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.ScreenLockPortrait,
            action = VoidyFeatureAction.OpenDialog("lock_studio")
        ),
        VoidyFeatureSpec(
            id = "ios_spotlight",
            title = "Spotlight Search",
            subtitle = "Instant glass search across installed apps, web & tools",
            badge = "Search",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Search,
            action = VoidyFeatureAction.OpenSpotlight
        ),
        VoidyFeatureSpec(
            id = "ios_passwords",
            title = "Passwords Keychain",
            subtitle = "Vault for logins, passkeys & security health checks",
            badge = "Vault",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Key,
            action = VoidyFeatureAction.OpenScreen("Passwords")
        ),
        VoidyFeatureSpec(
            id = "ios_shortcuts",
            title = "Shortcuts",
            subtitle = "One-tap automations for flashlight, apps & routines",
            badge = "Auto",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Shortcut,
            action = VoidyFeatureAction.OpenScreen("Shortcuts")
        ),
        VoidyFeatureSpec(
            id = "ios_wallet",
            title = "Wallet & Passes",
            subtitle = "Boarding passes, transit cards & tap-to-pay organizer",
            badge = "Cards",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Wallet,
            action = VoidyFeatureAction.OpenScreen("Wallet")
        ),
        VoidyFeatureSpec(
            id = "ios_health_fitness",
            title = "Health & Fitness Rings",
            subtitle = "Daily move rings, vitals trends & mindfulness logs",
            badge = "Vitals",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Favorite,
            action = VoidyFeatureAction.OpenScreen("Health")
        ),
        VoidyFeatureSpec(
            id = "ios_journal_freeform",
            title = "Journal & Freeform",
            subtitle = "Rich reflections alongside an infinite visual board",
            badge = "Notes",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.EditNote,
            action = VoidyFeatureAction.OpenScreen("Journal")
        ),
        VoidyFeatureSpec(
            id = "ios_find_my",
            title = "Find My",
            subtitle = "Locate paired devices, people & smart tags on map",
            badge = "Radar",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Explore,
            action = VoidyFeatureAction.OpenScreen("FindMy")
        ),
        VoidyFeatureSpec(
            id = "ios_app_store",
            title = "App Store & Software Update",
            subtitle = "Discover Voidy OS modules & 26.3 Beta 7 updates",
            badge = "Store",
            ecosystem = VoidyEcosystem.APPLE_IOS,
            icon = Icons.Rounded.Storefront,
            action = VoidyFeatureAction.OpenScreen("AppStore")
        ),

        // Google Pixel Material 3 Expressive & Pixel Drop Capabilities
        VoidyFeatureSpec(
            id = "pixel_material_you",
            title = "Wallpaper AI Color Engine",
            subtitle = "Dynamic Material You palettes extracted from wallpaper art",
            badge = "M3E",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.Palette,
            action = VoidyFeatureAction.OpenDialog("ai_theme_chooser")
        ),
        VoidyFeatureSpec(
            id = "pixel_motion_physics",
            title = "Expressive Spring Motion",
            subtitle = "Spatial & expressive spring curves across 35 system motions",
            badge = "Physics",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.Animation,
            action = VoidyFeatureAction.OpenScreen("MotionLibrary")
        ),
        VoidyFeatureSpec(
            id = "pixel_jarvis_ai",
            title = "Jarvis Gemini Assistant",
            subtitle = "Multimodal on-screen Q&A, device tools & natural voice",
            badge = "Gemini",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.AutoAwesome,
            action = VoidyFeatureAction.OpenDialog("jarvis_chat")
        ),
        VoidyFeatureSpec(
            id = "pixel_live_translate",
            title = "Live Translate",
            subtitle = "Real-time bilingual phrasebook, camera & voice translation",
            badge = "Translate",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.Translate,
            action = VoidyFeatureAction.OpenScreen("Translate")
        ),
        VoidyFeatureSpec(
            id = "pixel_privacy_dashboard",
            title = "Privacy & Permission Hub",
            subtitle = "Inspect microphone/location access, App Lock & hidden vaults",
            badge = "Audit",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.Shield,
            action = VoidyFeatureAction.OpenScreen("PrivacyDashboard")
        ),
        VoidyFeatureSpec(
            id = "pixel_automation",
            title = "Pixel-Style Rules & Routines",
            subtitle = "Battery, Wi-Fi & time triggers that adapt launcher state",
            badge = "Rules",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.Bolt,
            action = VoidyFeatureAction.OpenScreen("AutomationStudio")
        ),
        VoidyFeatureSpec(
            id = "pixel_diagnostics",
            title = "Telemetry & LagGuard",
            subtitle = "Frame pacing monitor, depth cache health & adaptive tiering",
            badge = "120Hz",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.Speed,
            action = VoidyFeatureAction.OpenScreen("DiagnosticsHub")
        ),
        VoidyFeatureSpec(
            id = "pixel_sound_accessibility",
            title = "Adaptive Sound & Accessibility",
            subtitle = "Reduced motion, high contrast glass & tactile haptics",
            badge = "A11y",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.AccessibilityNew,
            action = VoidyFeatureAction.OpenScreen("AccessibilitySettings")
        ),
        VoidyFeatureSpec(
            id = "pixel_measure_camera",
            title = "Measure & Camera Pro",
            subtitle = "Level tool, ruler calibration & quick viewfinder capture",
            badge = "Tools",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.Straighten,
            action = VoidyFeatureAction.OpenScreen("Measure")
        ),
        VoidyFeatureSpec(
            id = "pixel_backup",
            title = "Backup & JSON Sync",
            subtitle = "Export/restore full Voidy OS layout, glass & preferences",
            badge = "Backup",
            ecosystem = VoidyEcosystem.PIXEL_M3E,
            icon = Icons.Rounded.Backup,
            action = VoidyFeatureAction.OpenScreen("BackupRestore")
        ),

        // Infinix XOS 16 Signature Capabilities
        VoidyFeatureSpec(
            id = "xos_smart_sidebar",
            title = "Smart Floating Sidebar",
            subtitle = "Edge dock launching movable floating apps & screenshot tools",
            badge = "Edge",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.ViewWeek,
            action = VoidyFeatureAction.OpenSmartSidebar
        ),
        VoidyFeatureSpec(
            id = "xos_xarena",
            title = "XArena Game Space & XBoost",
            subtitle = "Per-game GPU/CPU profile, FPS reticle & eye-care HUD",
            badge = "Esports",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.SportsEsports,
            action = VoidyFeatureAction.OpenScreen("GameHub")
        ),
        VoidyFeatureSpec(
            id = "xos_charging_studio",
            title = "9 Charging Animations",
            subtitle = "Aquamorphic liquid waves, Jarvis core orb & plasma arcs",
            badge = "Charge",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.BatteryChargingFull,
            action = VoidyFeatureAction.OpenScreen("ChargingSettings")
        ),
        VoidyFeatureSpec(
            id = "xos_depth_wallpaper",
            title = "3D Depth Subject Isolation",
            subtitle = "On-device ML segmentation layering clock & icons behind subject",
            badge = "3D Depth",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.Layers,
            action = VoidyFeatureAction.ToggleDepthEffect
        ),
        VoidyFeatureSpec(
            id = "xos_wallpaper_library",
            title = "Depth Wallpaper Vault",
            subtitle = "Cached subject cutouts, depth grades & instant FOD replay",
            badge = "Library",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.PhotoLibrary,
            action = VoidyFeatureAction.OpenScreen("WallpaperLibrary")
        ),
        VoidyFeatureSpec(
            id = "xos_screenshot_3f",
            title = "3-Finger Screenshot Shutter",
            subtitle = "Three-finger vertical swipe capture with floating preview",
            badge = "Gesture",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.Gesture,
            action = VoidyFeatureAction.TriggerScreenshot
        ),
        VoidyFeatureSpec(
            id = "xos_app_lock_vault",
            title = "App Lock & Hidden Vault",
            subtitle = "PIN / biometric lock per app plus hidden drawer isolation",
            badge = "Lock",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.Lock,
            action = VoidyFeatureAction.OpenDialog("app_lock")
        ),
        VoidyFeatureSpec(
            id = "xos_hidden_apps",
            title = "Hidden Apps Drawer",
            subtitle = "Keep private apps off home grid behind passcode protection",
            badge = "Private",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.VisibilityOff,
            action = VoidyFeatureAction.OpenDialog("hidden_apps")
        ),
        VoidyFeatureSpec(
            id = "xos_dynamic_bar_toggle",
            title = "Dynamic Capsule Overlay",
            subtitle = "Toggle always-available system capsule across all apps",
            badge = "Overlay",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.GraphicEq,
            action = VoidyFeatureAction.ToggleDynamicBar
        ),
        VoidyFeatureSpec(
            id = "xos_software_update",
            title = "Voidy OS 26.3 Beta 7",
            subtitle = "Unified iOS + Pixel M3E + XOS 16 changelog & build info",
            badge = "Update",
            ecosystem = VoidyEcosystem.XOS_16,
            icon = Icons.Rounded.SystemUpdate,
            action = VoidyFeatureAction.OpenScreen("SoftwareUpdate")
        )
    )
}

@Composable
fun VoidyStandByOverlay(
    cfg: Cfg,
    focusMode: VoidyFocusMode,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val ctx = LocalContext.current
    var nightMode by remember { mutableStateOf(false) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val batteryPct = remember(nowMs / 15000L) {
        runCatching {
            val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(1, 100) ?: 84
        }.getOrDefault(84)
    }
    val isCharging = remember(nowMs / 15000L) {
        runCatching {
            val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.isCharging == true
        }.getOrDefault(false)
    }

    val clockFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val secFmt = remember { SimpleDateFormat("ss", Locale.getDefault()) }
    val dayNameFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val dayNumFmt = remember { SimpleDateFormat("d", Locale.getDefault()) }
    val monthFmt = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }

    val nowDate = Date(nowMs)
    val primaryInk by animateColorAsState(
        targetValue = if (nightMode) Color(0xFFFF3B30) else Color.White,
        animationSpec = tween(260),
        label = "standby_ink"
    )
    val accentInk by animateColorAsState(
        targetValue = if (nightMode) Color(0xFFD70015) else Color(0xFF0A84FF),
        animationSpec = tween(260),
        label = "standby_accent"
    )
    val secondaryInk = primaryInk.copy(alpha = 0.65f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("standby_overlay_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top StandBy bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = focusMode.icon,
                        contentDescription = "Focus status",
                        tint = if (nightMode) primaryInk else focusMode.color,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (focusMode == VoidyFocusMode.OFF) "StandBy • Voidy OS" else "Focus: ${focusMode.label}",
                        color = primaryInk.copy(alpha = 0.9f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .background(if (nightMode) Color(0x33FF3B30) else Color.White.copy(alpha = 0.10f))
                            .border(
                                1.dp,
                                if (nightMode) Color(0x88FF3B30) else Color.White.copy(alpha = 0.16f),
                                CircleShape
                            )
                            .clickable { nightMode = !nightMode }
                            .padding(horizontal = 14.dp)
                            .testTag("standby_night_mode_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (nightMode) "Night Red" else "Night",
                            color = primaryInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 16.dp)
                            .testTag("standby_close_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Done",
                            color = primaryInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Responsive StandBy dual-widget stage
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val isWide = maxWidth >= 560.dp
                val clockBlock: @Composable (Modifier) -> Unit = { m ->
                    Column(
                        modifier = m
                            .clip(RoundedCornerShape(32.dp))
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        accentInk.copy(alpha = if (nightMode) 0.14f else 0.16f),
                                        Color(0xFF0A0A0D)
                                    )
                                )
                            )
                            .border(1.dp, primaryInk.copy(alpha = 0.14f), RoundedCornerShape(32.dp))
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = clockFmt.format(nowDate),
                                color = primaryInk,
                                fontSize = if (isWide) 88.sp else 78.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.SansSerif,
                                letterSpacing = (-3).sp
                            )
                            Text(
                                text = secFmt.format(nowDate),
                                color = accentInk,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 14.dp)
                            )
                        }
                        Text(
                            text = monthFmt.format(nowDate),
                            color = secondaryInk,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                val widgetsBlock: @Composable (Modifier) -> Unit = { m ->
                    Column(
                        modifier = m,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Calendar Day Widget
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(Color(0xFF121216))
                                    .border(1.dp, primaryInk.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = dayNameFmt.format(nowDate).uppercase(Locale.getDefault()),
                                    color = if (nightMode) primaryInk else Color(0xFFFF453A),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = dayNumFmt.format(nowDate),
                                    color = primaryInk,
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (cfg.depth.v) "Depth Clock Ready" else "Ambient StandBy",
                                    color = secondaryInk,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Battery & Charging Widget
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(Color(0xFF121216))
                                    .border(1.dp, primaryInk.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BatteryChargingFull,
                                        contentDescription = "Battery",
                                        tint = if (nightMode) primaryInk else Color(0xFF30D158),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (isCharging) "Charging" else "Battery",
                                        color = secondaryInk,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "$batteryPct%",
                                    color = primaryInk,
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isCharging) "Fast Charge Shield" else "All-day power ready",
                                    color = secondaryInk,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Pixel At a Glance + Focus Footer Card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF121216))
                                .border(1.dp, primaryInk.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = "Weather",
                                tint = if (nightMode) primaryInk else Color(0xFFFFD60A),
                                modifier = Modifier.size(24.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "24°C Clear • Pixel At a Glance",
                                    color = primaryInk,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = focusMode.summary,
                                    color = secondaryInk,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 860.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        clockBlock(Modifier.weight(1f).fillMaxHeight(0.76f))
                        widgetsBlock(Modifier.weight(1f))
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        clockBlock(Modifier.fillMaxWidth())
                        widgetsBlock(Modifier.fillMaxWidth())
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
fun VoidyOsEcosystemScreen(
    cfg: Cfg,
    focusMode: VoidyFocusMode,
    onSelectFocus: (VoidyFocusMode) -> Unit,
    onTriggerAction: (VoidyFeatureAction) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val view = LocalView.current
    var selectedEcosystem by remember { mutableStateOf<VoidyEcosystem?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val scroll = rememberScrollState()

    val filtered = remember(selectedEcosystem, searchQuery) {
        val q = searchQuery.trim()
        VoidyOsFeatureCatalog.all.filter { item ->
            val ecoMatch = selectedEcosystem == null || item.ecosystem == selectedEcosystem
            val queryMatch = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.subtitle.contains(q, ignoreCase = true) ||
                item.badge.contains(q, ignoreCase = true) ||
                item.ecosystem.label.contains(q, ignoreCase = true)
            ecoMatch && queryMatch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosSettingsColors.Background)
            .testTag("voidy_ecosystem_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // iOS Translucent Sticky Navigation Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(IosSettingsColors.Background.copy(alpha = 0.94f))
                .statusBarsPadding()
                .height(44.dp)
                .padding(horizontal = 8.dp)
        ) {
            IosNavBackButton(
                label = "Settings",
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("voidy_ecosystem_back_btn")
            )
            Text(
                text = "Voidy OS Suite",
                color = IosSettingsColors.LabelPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = IosSettingsColors.Separator.copy(alpha = 0.65f)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header Banner
            IosGroupedSection {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "iOS • HyperOS • ColorOS • XOS • Pixel M3E",
                        color = VoidOsStyleStore.current.primaryColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "VoidUI Unified Feature Directory",
                        color = IosSettingsColors.LabelPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "All ${VoidyOsFeatureCatalog.all.size} flagship capabilities wired directly to live launcher controls, studios & apps.",
                        color = IosSettingsColors.LabelSecondary,
                        fontSize = 13.5.sp
                    )
                }
            }

            // Search
            IosSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it }
            )

            // Ecosystem Filter Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterOptions: List<Pair<VoidyEcosystem?, String>> = listOf(
                    null to "All (${VoidyOsFeatureCatalog.all.size})",
                    VoidyEcosystem.APPLE_IOS to "iOS",
                    VoidyEcosystem.HYPER_OS to "HyperOS",
                    VoidyEcosystem.COLOR_OS to "ColorOS",
                    VoidyEcosystem.PIXEL_M3E to "Pixel M3E",
                    VoidyEcosystem.XOS_16 to "XOS 16"
                )
                filterOptions.forEach { (eco, label) ->
                    val selected = selectedEcosystem == eco
                    val pillColor = eco?.accent ?: IosSettingsColors.SystemBlue
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(CircleShape)
                            .background(if (selected) pillColor else IosSettingsColors.CardSurface)
                            .clickable {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                selectedEcosystem = eco
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("ecosystem_filter_${eco?.name ?: "ALL"}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else IosSettingsColors.LabelPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Live Focus Quick Selector
            IosGroupedSection(header = "Focus Mode • Active: ${focusMode.label}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoidyFocusMode.entries.forEach { mode ->
                        val active = focusMode == mode
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(CircleShape)
                                .background(if (active) mode.color else IosSettingsColors.Background)
                                .clickable {
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    onSelectFocus(mode)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("ecosystem_focus_${mode.name}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = mode.icon,
                                contentDescription = mode.label,
                                tint = if (active) Color.White else mode.color,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = mode.label,
                                color = if (active) Color.White else IosSettingsColors.LabelPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Grouped Feature Rows
            val grouped = remember(filtered) { filtered.groupBy { it.ecosystem } }
            if (grouped.isEmpty()) {
                IosGroupedSection {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching Voidy OS features for \"$searchQuery\"",
                            color = IosSettingsColors.LabelSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                grouped.forEach { (eco, items) ->
                    IosGroupedSection(header = "${eco.label} — ${eco.tagline}") {
                        items.forEachIndexed { idx, spec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clickable {
                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                        onTriggerAction(spec.action)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("voidy_feature_${spec.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                IosSquircleBadge(icon = spec.icon, tintColor = eco.accent)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = spec.title,
                                        color = IosSettingsColors.LabelPrimary,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = spec.subtitle,
                                        color = IosSettingsColors.LabelSecondary,
                                        fontSize = 12.5.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(eco.accent.copy(alpha = 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = spec.badge,
                                        color = eco.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = IosSettingsColors.Chevron,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (idx < items.lastIndex) {
                                IosInsetDivider(58.dp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
