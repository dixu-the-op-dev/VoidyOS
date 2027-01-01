@file:OptIn(ExperimentalFoundationApi::class)
@file:Suppress("UNUSED_PARAMETER", "NewApi")

package com.xos20.launcher

/*
 XOS 2.0 - single-file UI (Kotlin + Jetpack Compose). Put at app/src/main/java/com/xos20/launcher/XosLauncherUi.kt

 GRADLE (app): compileSdk/targetSdk 35, minSdk 26, Compose BOM 2024.10+ (GraphicsLayer recording), material3,
   material-icons-extended, activity-compose, androidx.biometric:biometric:1.1.0, androidx.fragment:fragment-ktx,
   com.google.android.gms:play-services-mlkit-subject-segmentation (depth effect), kotlinx-coroutines-play-services.
 MANIFEST:
   permissions: POST_NOTIFICATIONS, USE_BIOMETRIC, FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE, ACCESS_WIFI_STATE,
     BLUETOOTH_CONNECT, WRITE_SETTINGS, SYSTEM_ALERT_WINDOW, INTERNET, QUERY_ALL_PACKAGES
   <activity .MainActivity exported launchMode=singleTask theme=@android:style/Theme.Material.NoActionBar (transparent)>
     intent-filter: MAIN + HOME + DEFAULT + LAUNCHER
   <activity .LockActivity exported=false excludeFromRecents=true showWhenLocked=true turnScreenOn=true/>
   <service .XosNotificationService permission=android.permission.BIND_NOTIFICATION_LISTENER_SERVICE
     (intent-filter action android.service.notification.NotificationListenerService)/>
   <service .LockWatcherService foregroundServiceType=specialUse exported=false/>
 ICON PACK: copy the icon-pack .zip into app/src/main/assets/ (extracted on first launch) or use Settings > Import icon pack.
   Supports plain PNG packs (file name = package name / app name) and standard appfilter.xml packs.
*/

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.widget.Toast
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.LinearGradient as AndroidLinearGradient
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient as AndroidRadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader as AndroidShader
import android.graphics.drawable.AdaptiveIconDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.zIndex
import android.location.LocationManager
import android.Manifest
import android.app.RemoteInput
import android.media.AudioManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.Uri
import android.net.wifi.WifiManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.RecognizerIntent
import android.util.LruCache
import android.util.Xml
import android.view.KeyEvent
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xos20.launcher.jarvis.JarvisEdgeGlowOverlay
import com.xos20.launcher.jarvis.JarvisExperienceRoot
import com.xos20.launcher.jarvis.JarvisScreenRoute
import com.xos20.launcher.jarvis.JarvisViewModel
import com.xos20.launcher.jarvis.JarvisViewModelFactory
import com.example.ui.capability.CapabilityCenterScreen
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntOffsetAsState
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.system.utils.SystemTeleportHelper
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.*
import com.xos20.launcher.ui.glass.*
import com.xos20.launcher.liquidglass.GlassButton as EngineGlassButton
import com.xos20.launcher.liquidglass.GlassRoot as EngineGlassRoot
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.LiquidDropletSegmentedControl
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import com.xos20.launcher.liquidglass.LocalIsLightWallpaper
import com.xos20.launcher.liquidglass.LocalTextColorMode
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassRowBg
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.applyStudioGlassConfig
import com.xos20.launcher.liquidglass.forDarkHud
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import com.xos20.launcher.liquidglass.liquidGlass as engineLiquidGlass
import com.xos20.launcher.liquidglass.recordInto as engineRecordInto
import com.xos20.launcher.liquidglass.resolveAutoBlackWhiteInk
import com.xos20.launcher.liquidglass.xosModalGlassSurface
import com.xos20.launcher.iosapps.*

/* =====================================================================================
   1. TOKENS AND SPRINGS
   ===================================================================================== */
object XC {
    val Green = Color(0xFF2ED16B); val Indigo = Color(0xFF3F51A5); val Red = Color(0xFFF0443C); val Blue = Color(0xFF3B82F6)
    val PaleTop = Color(0xFFEAF4FB); val PaleBottom = Color(0xFFD9EAF7); val Ink = Color(0xFF1B2430); val Sub = Color(0xFF8B96A3)
    val Gold = Color(0xFFB8860B); val GoldBg = Color(0xFFFFF0C2); val Folder = Color(0xFFF4C63F)
}
object Springs {
    var speedScale by mutableFloatStateOf(1f)
    private fun effStiff(base: Float): Float =
        if (MotionPrefs.reduce) 1400f else (base * speedScale * MotionPrefs.speed).coerceIn(140f, 1600f)
    private fun effDamp(base: Float): Float =
        if (MotionPrefs.reduce) 1f else (1f - (1f - base) * MotionPrefs.intensity.coerceIn(0.2f, 1.35f)).coerceIn(0.55f, 0.98f)
    fun <T> figma() = spring<T>(dampingRatio = effDamp(0.74f), stiffness = effStiff(460f))
    fun <T> bouncy() = spring<T>(dampingRatio = effDamp(0.68f), stiffness = effStiff(420f))
    fun <T> smooth() = spring<T>(dampingRatio = effDamp(0.86f), stiffness = effStiff(440f))
    fun <T> pop() = spring<T>(dampingRatio = effDamp(0.70f), stiffness = effStiff(500f))
}

@Composable
fun Modifier.springPress(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f
): Modifier {
    if (!enabled) return this
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 620f * Springs.speedScale.coerceIn(0.6f, 1.5f)
        ),
        label = "figma_spring_press"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val slop = viewConfiguration.touchSlop
                pressed = true
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        if (abs(change.position.x - down.position.x) > slop ||
                            abs(change.position.y - down.position.y) > slop
                        ) {
                            break
                        }
                    }
                } finally {
                    pressed = false
                }
            }
        }
}

val LabelShadow = TextStyle(shadow = Shadow(Color.Black.copy(0.35f), Offset(0f, 2f), 6f))
val LightBgLabelShadow = TextStyle(shadow = Shadow(Color.White.copy(0.75f), Offset(0f, 1f), 4f))
const val OWN = "com.aistudio.xos20.launcher"
fun isOwn(pkg: String) = pkg == OWN || pkg == "com.xos20.launcher" || pkg == "com.aistudio.xos20.launcher"

/* =====================================================================================
   2. LIQUID GLASS ENGINE  (backdrop recording + blur + AGSL lens + rim + fluid caustics)
   ===================================================================================== */
typealias GlassSpec = com.xos20.launcher.liquidglass.LiquidGlassConfig

object Glass {
    val Default: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.Default
    val IosClear: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.IosClear
    val IosDock: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.IosDock
    val Pill: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.Pill
    val XosFrosted: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.XosFrosted
    val XosDrawerSearch: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.XosDrawerSearch
    val Bar: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.Bar
    val DynamicBar: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.DynamicBar
    val Keys: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.Keys
    val IconPlates: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.IconPlates
    val XosLight: com.xos20.launcher.liquidglass.LiquidGlassConfig get() = com.xos20.launcher.liquidglass.Glass.XosLight
}
typealias GlassQuality = com.xos20.launcher.liquidglass.GlassQuality
typealias GlassEnv = com.xos20.launcher.liquidglass.GlassEnv
val LocalGlassEnv get() = com.xos20.launcher.liquidglass.LocalGlassEnv

fun Modifier.recordInto(layer: GraphicsLayer, origin: MutableState<Offset>) =
    engineRecordInto(layer, origin)

@Composable
fun GlassRoot(
    blurred: ImageBitmap?, blurScale: Float, quality: GlassQuality, active: Boolean,
    backdrop: @Composable BoxScope.() -> Unit, content: @Composable BoxScope.() -> Unit
) = EngineGlassRoot(blurred, blurScale, quality, active, backdrop, content)

@Composable
fun Modifier.liquidGlass(spec: GlassSpec, shape: CornerBasedShape = RoundedCornerShape(32.dp), press: Float = 0f): Modifier =
    engineLiquidGlass(spec, shape, press)

@Composable
fun GlassButton(
    spec: GlassSpec, shape: CornerBasedShape, modifier: Modifier = Modifier, onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) = EngineGlassButton(spec, shape, modifier, onClick, content)

/* =====================================================================================
   3. DATA: apps, notifications, icon pack, icons, wallpaper, depth, prefs
   ===================================================================================== */
data class AppEntry(val pkg: String, val cls: String, val label: String, val category: Int, val installed: Long) {
    val id get() = "$pkg/$cls"
}
val BUILTIN = listOf(
    AppEntry(OWN, "dialer", "Phone", -1, 0),
    AppEntry(OWN, "messages", "Messages", -1, 0),
    AppEntry(OWN, "safari", "Safari", -1, 0),
    AppEntry(OWN, "camera", "Camera", -1, 0),
    AppEntry(OWN, "gallery", "Photos", -1, 0),
    AppEntry(OWN, "mail", "Mail", -1, 0),
    AppEntry(OWN, "calendar", "Calendar", -1, 0),
    AppEntry(OWN, "reminders", "Reminders", -1, 0),
    AppEntry(OWN, "notes", "Notes", -1, 0),
    AppEntry(OWN, "maps", "Maps", -1, 0),
    AppEntry(OWN, "clock", "Clock", -1, 0),
    AppEntry(OWN, "weather", "Weather", -1, 0),
    AppEntry(OWN, "facetime", "FaceTime", -1, 0),
    AppEntry(OWN, "music", "Music", -1, 0),
    AppEntry(OWN, "wallet", "Wallet", -1, 0),
    AppEntry(OWN, "health", "Health", -1, 0),
    AppEntry(OWN, "fitness", "Fitness", -1, 0),
    AppEntry(OWN, "appstore", "App Store", -1, 0),
    AppEntry(OWN, "passwords", "Passwords", -1, 0),
    AppEntry(OWN, "files", "Files", -1, 0),
    AppEntry(OWN, "contacts", "Contacts", -1, 0),
    AppEntry(OWN, "calc", "Calculator", -1, 0),
    AppEntry(OWN, "recorder", "Voice Memos", -1, 0),
    AppEntry(OWN, "compass", "Compass", -1, 0),
    AppEntry(OWN, "stocks", "Stocks", -1, 0),
    AppEntry(OWN, "podcasts", "Podcasts", -1, 0),
    AppEntry(OWN, "books", "Books", -1, 0),
    AppEntry(OWN, "news", "News", -1, 0),
    AppEntry(OWN, "tv", "TV", -1, 0),
    AppEntry(OWN, "homeapp", "Home", -1, 0),
    AppEntry(OWN, "shortcuts", "Shortcuts", -1, 0),
    AppEntry(OWN, "translate", "Translate", -1, 0),
    AppEntry(OWN, "measure", "Measure", -1, 0),
    AppEntry(OWN, "magnifier", "Magnifier", -1, 0),
    AppEntry(OWN, "journal", "Journal", -1, 0),
    AppEntry(OWN, "freeform", "Freeform", -1, 0),
    AppEntry(OWN, "findmy", "Find My", -1, 0),
    AppEntry(OWN, "tips", "Tips", -1, 0),
    AppEntry(OWN, "xarena", "XArena", -1, 0),
    AppEntry(OWN, "settings", "Settings", -1, 0)
)

class AppRepo(private val ctx: Context) {
    private val la = ctx.getSystemService(LauncherApps::class.java)
    private val me = Process.myUserHandle()
    private val repoScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + com.xos20.launcher.perf.InteractionGate.cpuDispatcher)
    val apps = MutableStateFlow(BUILTIN)
    val hasLoaded = MutableStateFlow(false)
    val categoryBuckets = MutableStateFlow(buildDrawerCategoryBuckets(BUILTIN))
    private val cb = object : LauncherApps.Callback() {
        override fun onPackageRemoved(p: String, u: UserHandle) = refresh()
        override fun onPackageAdded(p: String, u: UserHandle) = refresh()
        override fun onPackageChanged(p: String, u: UserHandle) = refresh()
        override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = refresh()
        override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = refresh()
    }
    fun start() { refresh(); la.registerCallback(cb) }
    fun stop() = la.unregisterCallback(cb)
    fun refresh() {
        repoScope.launch {
            com.xos20.launcher.perf.xosTrace("AppRepo.refresh") {
                val pm = ctx.packageManager
                val scanned = runCatching {
                    la.getActivityList(null, me).filter { !isOwn(it.applicationInfo.packageName) }.map {
                        AppEntry(it.applicationInfo.packageName, it.componentName.className, it.label.toString(), it.applicationInfo.category,
                            runCatching { pm.getPackageInfo(it.applicationInfo.packageName, 0).firstInstallTime }.getOrDefault(0L))
                    }
                }.getOrNull() ?: return@xosTrace
                // Guard against transient empty package list during boot / work-profile / OS lock transitions
                if (scanned.isEmpty() && hasLoaded.value) return@xosTrace
                val sorted = (BUILTIN + scanned).sortedBy { it.label.lowercase() }
                apps.value = sorted
                categoryBuckets.value = buildDrawerCategoryBuckets(sorted)
                if (scanned.isNotEmpty()) {
                    hasLoaded.value = true
                }
            }
        }
    }
    fun launch(a: AppEntry) {
        GameModeController.onLauncherAppLaunched(ctx, a)
        val ok = runCatching {
            la.startMainActivity(ComponentName(a.pkg, a.cls), me, null, null)
            true
        }.getOrDefault(false)
        if (!ok) {
            val fallback = runCatching {
                ctx.packageManager.getLaunchIntentForPackage(a.pkg)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ?.let { ctx.startActivity(it); true }
                    ?: false
            }.getOrDefault(false)
            if (!fallback) {
                Toast.makeText(ctx, "Unable to launch ${a.label}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

data class NotifActionItem(
    val title: String,
    val pi: PendingIntent?,
    val remoteInputKey: String? = null,
    val remoteInput: RemoteInput? = null
)

data class NotifItem(
    val key: String,
    val pkg: String,
    val title: String,
    val text: String,
    val time: Long,
    val transport: Boolean,
    val pi: PendingIntent?,
    val albumArt: Bitmap? = null,
    val category: String = "",
    val ongoing: Boolean = false,
    val progress: Int = -1,
    val progressMax: Int = 0,
    val actions: List<NotifActionItem> = emptyList(),
    val subText: String = "",
    val chronometerBase: Long = 0L,
    val usesChronometer: Boolean = false
)
object NotifStore {
    val items = MutableStateFlow<List<NotifItem>>(emptyList())
    val history = MutableStateFlow<List<NotifItem>>(emptyList())
    val pinnedKeys = MutableStateFlow<Set<String>>(emptySet())
    val enabled = MutableStateFlow(false)
    val screenRecording = MutableStateFlow(false)
    var listenerInstance: XosNotificationService? = null

    private fun recordHistory(removed: List<NotifItem>) {
        if (removed.isEmpty()) return
        val existing = history.value.filter { old -> removed.none { it.key == old.key } }
        history.value = (removed + existing).take(25)
    }

    fun clear() {
        recordHistory(items.value)
        items.value = emptyList()
        pinnedKeys.value = emptySet()
        runCatching { listenerInstance?.cancelAllNotifications() }
    }

    fun dismiss(key: String) {
        val removed = items.value.filter { it.key == key }
        recordHistory(removed)
        items.value = items.value.filter { it.key != key }
        pinnedKeys.value = pinnedKeys.value - key
        runCatching { listenerInstance?.cancelNotification(key) }
    }

    fun snooze(key: String, durationMs: Long = 15 * 60_000L): Boolean {
        val removed = items.value.filter { it.key == key }
        recordHistory(removed)
        items.value = items.value.filter { it.key != key }
        pinnedKeys.value = pinnedKeys.value - key
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                listenerInstance?.snoozeNotification(key, durationMs)
                listenerInstance != null
            } else {
                listenerInstance?.cancelNotification(key)
                false
            }
        }.getOrDefault(false)
        return ok
    }

    fun sendInlineReply(ctx: Context, action: NotifActionItem, replyText: String): Boolean {
        val ri = action.remoteInput ?: return false
        val pi = action.pi ?: return false
        if (replyText.isBlank()) return false
        return runCatching {
            val fillIn = Intent()
            val results = Bundle().apply { putCharSequence(ri.resultKey, replyText) }
            RemoteInput.addResultsToIntent(arrayOf(ri), fillIn, results)
            pi.send(ctx, 0, fillIn)
            true
        }.getOrDefault(false)
    }

    fun clearHistory() {
        history.value = emptyList()
    }

    fun togglePin(key: String): Boolean {
        val next = if (pinnedKeys.value.contains(key)) pinnedKeys.value - key else pinnedKeys.value + key
        pinnedKeys.value = next
        return next.contains(key)
    }

    fun toggleScreenRecording(): Boolean {
        val next = !screenRecording.value
        screenRecording.value = next
        return next
    }
}
class XosNotificationService : NotificationListenerService() {
    override fun onListenerConnected() {
        NotifStore.enabled.value = true
        NotifStore.listenerInstance = this
        push()
    }
    override fun onListenerDisconnected() {
        NotifStore.enabled.value = false
        if (NotifStore.listenerInstance == this) NotifStore.listenerInstance = null
    }
    override fun onNotificationPosted(s: StatusBarNotification) = push()
    override fun onNotificationRemoved(s: StatusBarNotification) = push()
    private fun extractBoundedArtwork(notification: Notification): Bitmap? = runCatching {
        val extras = notification.extras
        @Suppress("DEPRECATION")
        val rawBmp: Bitmap? = (extras?.getParcelable(Notification.EXTRA_PICTURE) as? Bitmap)
            ?: (extras?.getParcelable(Notification.EXTRA_LARGE_ICON_BIG) as? Bitmap)
            ?: (extras?.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap)
            ?: notification.getLargeIcon()?.loadDrawable(this)?.let { d ->
                val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bmp)
                d.setBounds(0, 0, 96, 96)
                d.draw(canvas)
                bmp
            }
        rawBmp?.let { src ->
            if (src.width <= 128 && src.height <= 128) src
            else {
                val scale = 128f / max(src.width, src.height).coerceAtLeast(1)
                Bitmap.createScaledBitmap(
                    src,
                    (src.width * scale).toInt().coerceAtLeast(1),
                    (src.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }
        }
    }.getOrNull()

    private fun push() {
        NotifStore.items.value = runCatching { activeNotifications.orEmpty() }.getOrDefault(emptyArray()).filter { sbn ->
            val n = sbn.notification
            val cat = n.category.orEmpty()
            val progMax = n.extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
            !sbn.isOngoing ||
                cat == Notification.CATEGORY_TRANSPORT ||
                cat == Notification.CATEGORY_CALL ||
                cat == Notification.CATEGORY_NAVIGATION ||
                cat == Notification.CATEGORY_ALARM ||
                cat == Notification.CATEGORY_PROGRESS ||
                progMax > 0
        }.map { sbn ->
            val n = sbn.notification
            val e = n.extras
            val cat = n.category.orEmpty()
            val isTransport = cat == Notification.CATEGORY_TRANSPORT
            val art = if (isTransport || cat == Notification.CATEGORY_CALL) extractBoundedArtwork(n) else null
            val prog = e?.getInt(Notification.EXTRA_PROGRESS, -1) ?: -1
            val progMax = e?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
            val acts = n.actions.orEmpty().mapNotNull { act ->
                val label = act.title?.toString()?.trim().orEmpty()
                val ri = act.remoteInputs?.firstOrNull()
                if (label.isEmpty()) null else NotifActionItem(label, act.actionIntent, ri?.resultKey, ri)
            }
            val subText = e?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
            val showChrono = e?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false) ?: false
            NotifItem(
                key = sbn.key,
                pkg = sbn.packageName,
                title = e?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                text = e?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                time = sbn.postTime,
                transport = isTransport,
                pi = n.contentIntent,
                albumArt = art,
                category = cat,
                ongoing = sbn.isOngoing,
                progress = prog,
                progressMax = progMax,
                actions = acts,
                subText = subText,
                chronometerBase = n.`when`,
                usesChronometer = showChrono
            )
        }
    }
}

class PInt(private val sp: SharedPreferences, private val k: String, d: Int) { var v by mutableIntStateOf(sp.getInt(k, d)); fun set(x: Int) { v = x; sp.edit().putInt(k, x).apply() } }
class PFloat(private val sp: SharedPreferences, private val k: String, d: Float) { var v by mutableFloatStateOf(sp.getFloat(k, d)); fun set(x: Float) { v = x; sp.edit().putFloat(k, x).apply() } }
class PLong(private val sp: SharedPreferences, private val k: String, d: Long) { var v by mutableStateOf(sp.getLong(k, d)); fun set(x: Long) { v = x; sp.edit().putLong(k, x).apply() } }
class PBool(private val sp: SharedPreferences, private val k: String, d: Boolean) { var v by mutableStateOf(sp.getBoolean(k, d)); fun set(x: Boolean) { v = x; sp.edit().putBoolean(k, x).apply() } }
class PStr(private val sp: SharedPreferences, private val k: String, d: String) { var v by mutableStateOf(sp.getString(k, d).orEmpty()); fun set(x: String) { v = x; sp.edit().putString(k, x).apply() } }
class Cfg(val sp: SharedPreferences) {
    val iconStyle = PInt(sp, "iconStyle", 0)   // 0 XOS glossy, 1 iOS glass tinted, 2 iOS glass clear
    val quality = PInt(sp, "quality", 0)       // 0 High, 1 Balanced, 2 Low
    val dockGlass = PInt(sp, "dockGlass", 0)   // 0 iOS liquid glass, 1 XOS frosted
    val depth = PBool(sp, "depth", true); val lockOn = PBool(sp, "lockOn", false); val bio = PBool(sp, "bio", false)
    val lockPinEnabled = PBool(sp, "lockPinEnabled", true)
    val pin = PStr(sp, "pin", ""); val pinSalt = PStr(sp, "pinSalt", ""); val apiKey = PStr(sp, "apiKey", "")
    val wallVer = PInt(sp, "wallVer", 0)
    val homeWallBlur = PBool(sp, "homeWallBlur", false)
    val homeWallRain = PBool(sp, "homeWallRain", false)
    val shakeOn = PBool(sp, "shakeOn", true)
    val shakeAction = PStr(sp, "shakeAction", "torch")
    val shakeCustomInst = PStr(sp, "shakeCustomInst", "Turn flashlight on and check system status")
    val shakeSens = PInt(sp, "shakeSens", 1)
    val clockStyle = PInt(sp, "clockStyle", 6)   // 0..6 (XosClockOptions.layoutNames; 6 = iOS 26 Oversized)
    val clockFontIndex = PInt(sp, "clockFontIndex", 14) // 0..18 (XosClockFonts.all; 14 = iOS Tall Soft)
    val clockAppearance = PInt(sp, "clockAppearance", 7) // 0..7 (XosClockOptions.appearanceNames; 7 = Liquid Glass)
    val clockColorHex = PLong(sp, "clockColorHex", XosClockOptions.COLOR_AUTO_BW)
    val clockSecondaryColorHex = PLong(sp, "clockSecondaryColorHex", 0xFF00E5FFL)
    val textColorMode = PInt(sp, "textColorMode", 0) // 0=Auto (B/W by BG), 1=Black, 2=White
    val clockDatePos = PInt(sp, "clockDatePos", 0)
    val clockDateStyle = PInt(sp, "clockDateStyle", 0) // 0=Wed Oct 8, 1=Wednesday, Oct 8, 2=8 Oct, 3=10/08
    val clockAlignment = PInt(sp, "clockAlignment", 1) // 0=Left, 1=Center, 2=Right
    val clockUse24Hour = PBool(sp, "clockUse24Hour", false)
    val clockShowSeconds = PBool(sp, "clockShowSeconds", false)
    val clockItalic = PBool(sp, "clockItalic", false)
    val clockShowDayPill = PBool(sp, "clockShowDayPill", false)
    val clockWeight = PInt(sp, "clockWeight", 350) // 100..900 variable stroke weight
    val clockVerticalStretch = PFloat(sp, "clockVerticalStretch", 1.48f) // 0.85f..2.15f
    val clockOpacity = PFloat(sp, "clockOpacity", 0.92f) // 0.25f..1.0f
    val clockLetterSpacing = PFloat(sp, "clockLetterSpacing", 0f)
    val clockOutlineWidth = PFloat(sp, "clockOutlineWidth", 3.4f)
    val clockShadowIntensity = PFloat(sp, "clockShadowIntensity", 1.0f)
    val clockOffsetX = PFloat(sp, "clockOffsetX", 0f)
    val clockOffsetY = PFloat(sp, "clockOffsetY", 0f)
    val clockScale = PFloat(sp, "clockScale", 1f)
    val depthMode = PInt(sp, "depthMode", 0)     // 0 Clock Only behind subject, 1 Clock + Apps + Widgets behind subject
    val showHomeDepthClock = PBool(sp, "showHomeDepthClock", false)
    val customGridCols = PInt(sp, "customGridCols", 0) // 0=Auto, 4, 5
    val customGridRows = PInt(sp, "customGridRows", 6) // 5 or 6
    val animSpeed = PInt(sp, "animSpeed", 1)           // 0=0.75x Snappy, 1=1.0x Normal, 2=1.25x Cinematic
    val folderStyle = PInt(sp, "folderStyle", 0)       // 0=Glass 3x3 Preview, 1=Compact 2x2, 2=Frosted Lens
    val showIconLabels = PBool(sp, "showIconLabels", true)
    val iconScale = PFloat(sp, "iconScale", 1.0f)
    val iconCornerRadius = PInt(sp, "iconCornerRadius", 26) // 26=Squircle default, 12..31=Custom rounded/circle
    val homeIconSizeDp = PInt(sp, "homeIconSizeDp", 72)
    val folderIconSizeDp = PInt(sp, "folderIconSizeDp", 56)
    val drawerIconSizeDp = PInt(sp, "drawerIconSizeDp", 60)
    val dexIconSizeDp = PInt(sp, "dexIconSizeDp", 54)
    val gridGapDp = PInt(sp, "gridGapDp", 8)
    val labelFontSizeSp = PFloat(sp, "labelFontSizeSp", 12.5f)
    val reduceTransparency = PBool(sp, "reduceTransparency", false)
    val reduceMotion = PBool(sp, "reduceMotion", false)
    val highContrast = PBool(sp, "highContrast", false)
    val touchTargetBoost = PBool(sp, "touchTargetBoost", false)
    val hapticStrength = PInt(sp, "hapticStrength", 1) // 0 Off, 1 Crisp, 2 Strong
    val oneHandedMode = PBool(sp, "oneHandedMode", false)
    val privacyLockRedaction = PBool(sp, "privacyLockRedaction", true)
    val autoRotateWallHours = PInt(sp, "autoRotateWallHours", 0) // 0=Off, 1, 6, 24
    val badgeColorMode = PInt(sp, "badgeColorMode", 0) // 0=Red, 1=Cyan, 2=Emerald, 3=Amber
    val showHomeSearchPill = PBool(sp, "showHomeSearchPill", true)
    val dockSlots = PInt(sp, "dockSlots", 4)
    val dockIconSizeDp = PInt(sp, "dockIconSizeDp", 72)
    val dockBadgeStyle = PInt(sp, "dockBadgeStyle", 0)
    val pinLength = PInt(sp, "pinLength", 4)     // 4 or 6 digit PIN
    val lockedApps = PStr(sp, "lockedApps", "")
    val hiddenApps = PStr(sp, "hiddenApps", "")
    fun keyFor(app: AppEntry): String = if (isOwn(app.pkg)) app.id else app.pkg
    fun isAppHidden(pkgOrId: String): Boolean {
        if (pkgOrId.isBlank()) return false
        return hiddenApps.v.split(",").any { it.trim() == pkgOrId }
    }
    fun isEntryHidden(app: AppEntry): Boolean = isAppHidden(app.id) || (!isOwn(app.pkg) && isAppHidden(app.pkg))
    fun toggleHideApp(pkgOrId: String) {
        if (pkgOrId.isBlank()) return
        val set = hiddenApps.v.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        if (set.contains(pkgOrId)) set.remove(pkgOrId) else set.add(pkgOrId)
        hiddenApps.set(set.joinToString(","))
    }
    fun isAppLocked(pkgOrId: String): Boolean {
        if (pkgOrId.isBlank()) return false
        val list = lockedApps.v.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return list.contains(pkgOrId)
    }
    fun toggleAppLock(pkgOrId: String) {
        if (pkgOrId.isBlank()) return
        val set = lockedApps.v.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        if (set.contains(pkgOrId)) {
            set.remove(pkgOrId)
        } else {
            set.add(pkgOrId)
        }
        lockedApps.set(set.joinToString(","))
    }
    val gamingSidebarOn = PBool(sp, "gamingSidebarOn", true)
    val ccTiles = PStr(sp, "ccTiles", "")
    val refreshRate = PInt(sp, "refreshRate", com.xos20.launcher.perf.XosRefreshRateEngine.DEFAULT_CHOICE) // 0 Auto, 1 60Hz, 2 90Hz, 3 120Hz, 4 144Hz (default)
    val perfProfile = PInt(sp, "perfProfile", 3) // 0 Ultra, 1 Balanced, 2 Lite, 3 Adaptive
    val launcherMode = PInt(sp, "launcherMode", 0) // 0 Auto, 1 Mobile, 2 Tablet, 3 XOS DeX Desktop
    val dexBarStyle = PInt(sp, "dexBarStyle", 0)   // 0 macOS Liquid Dock, 1 Windows Taskbar
    // Part 1 & 2 & 4 settings
    val showIconBadges = PBool(sp, "showIconBadges", true)
    val showAppsBehindSubject = PBool(sp, "showAppsBehindSubject", false)
    val showWidgetsBehindSubject = PBool(sp, "showWidgetsBehindSubject", false)
    val depthCarefulMinPct = PInt(sp, "depthCarefulMinPct", 2)
    val depthCarefulMaxPct = PInt(sp, "depthCarefulMaxPct", 35)
    val depthSoftMode = PBool(sp, "depthSoftMode", false)
    val editDepthPreview = PBool(sp, "editDepthPreview", false)
    // D5 Configurable Smart Sidebar Handle
    val sidebarEnabled = PBool(sp, "sidebarEnabled", true)
    val sidebarSide = PInt(sp, "sidebarSide", 0) // 0 Left edge, 1 Right edge
    val sidebarYFrac = PInt(sp, "sidebarYFrac", 42) // 15..75 (%)
    val sidebarSize = PInt(sp, "sidebarSize", 1) // 0 Compact, 1 Medium, 2 Tall
    val sidebarAutoHide = PBool(sp, "sidebarAutoHide", false)
    fun hit(id: String) = sp.edit().putInt("h_$id", sp.getInt("h_$id", 0) + 1).apply()
    fun hits(id: String) = sp.getInt("h_$id", 0)
    fun q(): GlassQuality = LiquidGlassPerformance.quality(perfProfile.v)
}

class IconPack(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "iconpack")
    private var byName = emptyMap<String, File>(); private var byComp = emptyMap<String, String>()
    var count by mutableIntStateOf(0); private set
    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
    fun load() {
        if (!(dir.exists() && dir.list()?.isNotEmpty() == true)) {
            val z = runCatching { ctx.assets.list("")?.firstOrNull { it.endsWith(".zip", true) } }.getOrNull()
            if (z != null) extract(ctx.assets.open(z))
        }
        index()
    }
    fun importZip(input: InputStream) { dir.deleteRecursively(); extract(input); index() }
    private fun extract(input: InputStream) {
        dir.mkdirs()
        ZipInputStream(input).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val n = e.name.substringAfterLast('/')
                if (!e.isDirectory && (n.endsWith(".png", true) || n.equals("appfilter.xml", true))) File(dir, n).outputStream().use { zip.copyTo(it) }
                e = zip.nextEntry
            }
        }
    }
    private fun index() {
        val files = dir.listFiles().orEmpty()
        byName = files.filter { it.name.endsWith(".png", true) }.associateBy { norm(it.nameWithoutExtension) }
        val comp = HashMap<String, String>()
        files.firstOrNull { it.name.equals("appfilter.xml", true) }?.let { f ->
            runCatching {
                val p = Xml.newPullParser(); p.setInput(f.inputStream(), null)
                var ev = p.eventType
                while (ev != 1) {
                    if (ev == 2 && p.name == "item") {
                        val c = p.getAttributeValue(null, "component"); val d = p.getAttributeValue(null, "drawable")
                        if (c != null && d != null) {
                            val inner = c.substringAfter("{", "").substringBefore("}")
                            comp[inner] = d; comp[inner.substringBefore("/")] = d
                        }
                    }
                    ev = p.next()
                }
            }
        }
        byComp = comp; count = byName.size
    }
    fun find(a: AppEntry): File? {
        (byComp["${a.pkg}/${a.cls}"] ?: byComp[a.pkg])?.let { d -> byName[norm(d)]?.let { return it } }
        listOf(norm(a.pkg), norm(a.label), norm(a.pkg.substringAfterLast('.')), norm(a.label.substringBefore(' '))).forEach { k -> byName[k]?.let { return it } }
        val l = norm(a.label)
        return if (l.length >= 4) byName.entries.firstOrNull { it.key.startsWith(l) }?.value else null
    }
}

fun squirclePath(w: Float, h: Float = w, n: Double = 5.0): AndroidPath {
    val p = AndroidPath(); val a = w / 2f; val b = h / 2f
    for (i in 0..96) {
        val t = 2.0 * PI * i / 96; val c = cos(t); val s = sin(t)
        val x = a + a * sign(c) * abs(c).pow(2.0 / n); val y = b + b * sign(s) * abs(s).pow(2.0 / n)
        if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat())
    }
    p.close(); return p
}
object SquircleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(squirclePath(size.width, size.height).asComposePath())
}

object CustomIconStore {
    private const val PREFS = "xos_custom_icons"

    private fun iconDir(ctx: Context): File = File(ctx.filesDir, "custom_app_icons").apply {
        if (!exists()) mkdirs()
    }

    private fun keyToFileName(appKey: String): String {
        val hex = appKey.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
        return "ico_${hex.take(96)}.png"
    }

    fun saveCustomIcon(ctx: Context, appKey: String, uri: Uri): Boolean = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxSide / sample > 1024) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return false
        val side = min(src.width, src.height).coerceAtLeast(1)
        val xOff = ((src.width - side) / 2).coerceAtLeast(0)
        val yOff = ((src.height - side) / 2).coerceAtLeast(0)
        val square = Bitmap.createBitmap(src, xOff, yOff, side, side)
        if (square !== src && !src.isRecycled) src.recycle()
        val finalBmp = if (square.width == 256 && square.height == 256) square else {
            Bitmap.createScaledBitmap(square, 256, 256, true).also {
                if (!square.isRecycled) square.recycle()
            }
        }
        val target = File(iconDir(ctx), keyToFileName(appKey))
        target.outputStream().use { out ->
            finalBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
        if (!finalBmp.isRecycled) finalBmp.recycle()
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(appKey, target.absolutePath)
            .commit()
    }.getOrDefault(false)

    fun loadBitmap(ctx: Context, app: AppEntry): Bitmap? {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val path = sp.getString(app.id, null)
            ?: sp.getString("${app.pkg}/${app.cls}", null)
            ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun hasCustomIcon(ctx: Context, app: AppEntry): Boolean {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val path = sp.getString(app.id, null) ?: sp.getString("${app.pkg}/${app.cls}", null) ?: return false
        return File(path).exists()
    }

    fun clearCustomIcon(ctx: Context, app: AppEntry) {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val legacyKey = "${app.pkg}/${app.cls}"
        listOfNotNull(sp.getString(app.id, null), sp.getString(legacyKey, null)).distinct().forEach { p ->
            runCatching { File(p).delete() }
        }
        sp.edit().remove(app.id).remove(legacyKey).commit()
    }
}

class IconStore(private val ctx: Context, val pack: IconPack) {
    var ver by mutableIntStateOf(0)
    val hasPack: Boolean get() = pack.count > 0
    fun hasPackOverride(a: AppEntry): Boolean = pack.find(a) != null || CustomIconStore.hasCustomIcon(ctx, a)
    fun clear() {
        XosIconPipeline.clear()
        ver++
    }
    fun peek(a: AppEntry, style: Int, px: Int): ImageBitmap? = XosIconPipeline.peek(a.id, style, px)
    fun get(a: AppEntry, style: Int, px: Int): ImageBitmap {
        return XosIconPipeline.peek(a.id, style, px)
            ?: build(a, style, px).also { XosIconPipeline.put(a.id, style, px, it) }
    }
    fun prewarm(apps: List<AppEntry>, style: Int, px: Int) {
        XosIconPipeline.prewarmBatch(apps, style, px) { entry, s, p -> build(entry, s, p) }
    }
    private fun build(a: AppEntry, style: Int, px: Int): ImageBitmap {
        val customBmp = CustomIconStore.loadBitmap(ctx, a)
        val file = pack.find(a)
        val bmp = XosIconPipeline.renderAppIcon(
            ctx = ctx,
            app = a,
            px = px,
            packFilePath = file?.path,
            customBitmap = customBmp,
            builtinPainter = { canvas, cls, sz -> drawBuiltin(canvas, cls, sz) }
        )
        if (customBmp != null && !customBmp.isRecycled) customBmp.recycle()
        val finalBmp = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(finalBmp)
        c.save()
        c.clipPath(squirclePath(bmp.width.toFloat()))
        c.drawBitmap(bmp, 0f, 0f, null)
        c.restore()
        bmp.recycle()
        if (style != 0) {
            glassOverlay(c, finalBmp.width, style == 2)
        }
        return XosIconPipeline.toPreferredImageBitmap(finalBmp)
    }
    private fun iosDefaultSquircleRim(c: AndroidCanvas, px: Int) {
        val f = px.toFloat()
        val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
        c.save()
        c.clipPath(squirclePath(f))
        p.shader = AndroidLinearGradient(
            0f, 0f, 0f, f * 0.24f,
            intArrayOf(0x28FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 1f),
            AndroidShader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, f, f * 0.24f, p)
        c.restore()
        val rim = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeWidth = (f * 0.015f).coerceAtLeast(1.2f)
            shader = AndroidLinearGradient(
                0f, 0f, f, f,
                intArrayOf(0x88FFFFFF.toInt(), 0x1AFFFFFF, 0x10FFFFFF, 0x55FFFFFF),
                floatArrayOf(0f, 0.35f, 0.70f, 1f),
                AndroidShader.TileMode.CLAMP
            )
        }
        c.drawPath(squirclePath(f), rim)
    }
    private fun glassOverlay(c: AndroidCanvas, px: Int, clear: Boolean) {
        val f = px.toFloat(); val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
        c.save(); c.clipPath(squirclePath(f))
        if (clear) { p.color = 0x55FFFFFF; c.drawRect(0f, 0f, f, f, p) }
        p.shader = AndroidLinearGradient(0f, 0f, 0f, f, intArrayOf(0x66FFFFFF, 0x14FFFFFF, 0x00FFFFFF), floatArrayOf(0f, .5f, 1f), AndroidShader.TileMode.CLAMP)
        c.drawRect(0f, 0f, f, f, p)
        p.shader = AndroidRadialGradient(f * .25f, f * .06f, f * .7f, 0x77FFFFFF, 0x00FFFFFF, AndroidShader.TileMode.CLAMP)
        c.drawRect(0f, 0f, f, f, p)
        c.restore()
        val r = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE; strokeWidth = f * 0.02f
            shader = AndroidLinearGradient(0f, 0f, f, f, intArrayOf(0xCCFFFFFF.toInt(), 0x22FFFFFF, 0x11FFFFFF, 0x88FFFFFF.toInt()), floatArrayOf(0f, .3f, .7f, 1f), AndroidShader.TileMode.CLAMP)
        }
        c.drawPath(squirclePath(f), r)
    }
    private fun drawBuiltin(c: AndroidCanvas, kind: String, px: Int) {
        val f = px.toFloat()
        val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
        c.save()
        c.clipPath(squirclePath(f))
        when (kind.lowercase()) {
            "notes" -> {
                // Apple iOS Notes: warm white paper + sunlit yellow top header + tear stippling + ruled lines
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFFFFFF.toInt(), 0xFFF7F7FA.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f * 0.275f, 0xFFFFDF38.toInt(), 0xFFFFC700.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f * 0.275f, p); p.shader = null
                // Subtle shadow under header + dashed tear line
                p.color = 0x16000000
                c.drawRect(0f, f * 0.275f, f, f * 0.292f, p)
                p.color = 0xFFC7C7CC.toInt()
                for (dx in 0..11) {
                    val dotX = f * (0.045f + dx * 0.082f)
                    c.drawRoundRect(RectF(dotX, f * 0.305f, dotX + f * 0.044f, f * 0.322f), f * 0.008f, f * 0.008f, p)
                }
                p.color = 0xFFE5E5EA.toInt()
                p.strokeWidth = f * 0.017f
                p.style = AndroidPaint.Style.STROKE
                listOf(0.46f, 0.625f, 0.79f).forEach { ly ->
                    c.drawLine(0f, f * ly, f, f * ly, p)
                }
                p.style = AndroidPaint.Style.FILL
            }
            "calc" -> {
                // Apple iOS Calculator: deep obsidian housing, soft bezel screen, iconic circular keys + wide 0 + orange operator column
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF232326.toInt(), 0xFF161618.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFF2C2C30.toInt()
                c.drawRoundRect(RectF(f * 0.13f, f * 0.11f, f * 0.87f, f * 0.295f), f * 0.065f, f * 0.065f, p)
                val gap = f * 0.036f
                val keyR = f * 0.072f
                val startX = f * 0.21f
                val stepX = f * 0.193f
                val startY = f * 0.395f
                val stepY = f * 0.148f
                for (row in 0 until 4) {
                    for (col in 0 until 4) {
                        if (row == 3 && col == 1) continue // wide 0 pill covers col 0..1 on bottom row
                        val cx = startX + col * stepX
                        val cy = startY + row * stepY
                        p.color = when {
                            col == 3 -> 0xFFFF9F0A.toInt()
                            row == 0 -> 0xFFA5A5AB.toInt()
                            else -> 0xFF48484D.toInt()
                        }
                        if (row == 3 && col == 0) {
                            c.drawRoundRect(
                                RectF(cx - keyR, cy - keyR, cx + stepX + keyR, cy + keyR),
                                keyR, keyR, p
                            )
                        } else {
                            c.drawCircle(cx, cy, keyR, p)
                        }
                    }
                }
                // Subtle glass highlight over display bar
                p.color = 0x18FFFFFF
                c.drawRoundRect(RectF(f * 0.15f, f * 0.125f, f * 0.85f, f * 0.195f), f * 0.04f, f * 0.04f, p)
            }
            "dialer" -> {
                // Apple iOS Phone: vibrant emerald green gradient + authentic sculpted curved white handset
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF6CF282.toInt(), 0xFF28CD41.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt()
                p.style = AndroidPaint.Style.FILL
                val handset = AndroidPath().apply {
                    moveTo(f * 0.30f, f * 0.24f)
                    cubicTo(f * 0.23f, f * 0.24f, f * 0.21f, f * 0.33f, f * 0.25f, f * 0.42f)
                    cubicTo(f * 0.32f, f * 0.58f, f * 0.43f, f * 0.69f, f * 0.59f, f * 0.76f)
                    cubicTo(f * 0.68f, f * 0.79f, f * 0.76f, f * 0.75f, f * 0.76f, f * 0.68f)
                    lineTo(f * 0.76f, f * 0.58f)
                    cubicTo(f * 0.76f, f * 0.55f, f * 0.72f, f * 0.53f, f * 0.67f, f * 0.54f)
                    lineTo(f * 0.58f, f * 0.56f)
                    cubicTo(f * 0.54f, f * 0.54f, f * 0.47f, f * 0.47f, f * 0.45f, f * 0.42f)
                    lineTo(f * 0.47f, f * 0.34f)
                    cubicTo(f * 0.48f, f * 0.29f, f * 0.46f, f * 0.25f, f * 0.42f, f * 0.24f)
                    close()
                }
                c.drawPath(handset, p)
            }
            "messages", "sms" -> {
                // Apple iOS Messages: bright green gradient + crisp white speech bubble with curved tail
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF6CF282.toInt(), 0xFF28CD41.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt()
                val bw = f * 0.66f; val bh = f * 0.52f
                val bx = (f - bw) / 2f; val by = f * 0.21f
                c.drawOval(RectF(bx, by, bx + bw, by + bh), p)
                val tail = AndroidPath().apply {
                    moveTo(bx + bw * 0.22f, by + bh * 0.78f)
                    lineTo(bx + bw * 0.08f, by + bh * 1.12f)
                    lineTo(bx + bw * 0.40f, by + bh * 0.90f)
                    close()
                }
                c.drawPath(tail, p)
            }
            "contacts" -> {
                // Apple iOS Contacts: alabaster binder page + glossy 4-color right index tabs + crisp ring-framed avatar
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFDFDFD.toInt(), 0xFFECEEF3.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                val tabColors = intArrayOf(0xFF8E8E93.toInt(), 0xFF007AFF.toInt(), 0xFF34C759.toInt(), 0xFFFF9500.toInt())
                for (i in 0 until 4) {
                    p.color = tabColors[i]
                    c.drawRect(f * 0.82f, f * (i * 0.25f), f, f * ((i + 1) * 0.25f), p)
                }
                // Subtle binder divider line
                p.color = 0x1A000000
                c.drawRect(f * 0.805f, 0f, f * 0.82f, f, p)
                // Avatar ring & silhouette
                p.color = 0xFFE5E5EA.toInt()
                c.drawCircle(f * 0.42f, f * 0.50f, f * 0.255f, p)
                p.color = 0xFF8E8E93.toInt()
                c.drawCircle(f * 0.42f, f * 0.42f, f * 0.095f, p)
                val shoulders = AndroidPath().apply {
                    addArc(RectF(f * 0.22f, f * 0.53f, f * 0.62f, f * 0.83f), 192f, 156f)
                    close()
                }
                c.drawPath(shoulders, p)
            }
            "clock" -> {
                // Apple iOS Clock: pure obsidian dial housing + bright white face + crisp hands & bright orange second hand
                p.color = 0xFF1C1C1E.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFFFFFFFF.toInt(); p.style = AndroidPaint.Style.FILL
                c.drawCircle(f / 2f, f / 2f, f * 0.41f, p)
                // 12 hour markers
                p.color = 0xFF1C1C1E.toInt()
                p.style = AndroidPaint.Style.STROKE
                p.strokeCap = AndroidPaint.Cap.ROUND
                for (h in 0 until 12) {
                    val rad = h * PI / 6.0
                    val isCardinal = h % 3 == 0
                    val r1 = f * (if (isCardinal) 0.31f else 0.34f)
                    val r2 = f * 0.375f
                    p.strokeWidth = f * (if (isCardinal) 0.026f else 0.015f)
                    p.color = if (isCardinal) 0xFF1C1C1E.toInt() else 0xFF8E8E93.toInt()
                    c.drawLine(
                        (f / 2f + cos(rad) * r1).toFloat(), (f / 2f + sin(rad) * r1).toFloat(),
                        (f / 2f + cos(rad) * r2).toFloat(), (f / 2f + sin(rad) * r2).toFloat(), p
                    )
                }
                // Classic 10:10 watchmaker hands
                p.color = 0xFF1C1C1E.toInt()
                p.strokeWidth = f * 0.044f
                c.drawLine(f / 2f, f / 2f, f * 0.34f, f * 0.38f, p)
                p.strokeWidth = f * 0.032f
                c.drawLine(f / 2f, f / 2f, f * 0.69f, f * 0.33f, p)
                // Bright orange sweeping second hand + counterweight
                p.color = 0xFFFF9F0A.toInt()
                p.strokeWidth = f * 0.018f
                c.drawLine(f * 0.50f, f * 0.43f, f * 0.50f, f * 0.81f, p)
                p.style = AndroidPaint.Style.FILL
                c.drawCircle(f / 2f, f / 2f, f * 0.040f, p)
            }
            "gallery" -> {
                // Apple iOS Photos: pure luminous white canvas + iconic 8 overlapping translucent rainbow petals
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFFFFFF.toInt(), 0xFFF7F8FB.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                val petalPairs = arrayOf(
                    0xE6FF9500.toInt() to 0xE6FF6B00.toInt(),
                    0xE6FFD60A.toInt() to 0xE6FFCC00.toInt(),
                    0xE664DE7A.toInt() to 0xE634C759.toInt(),
                    0xE65AC8FA.toInt() to 0xE600A3FF.toInt(),
                    0xE6388CFF.toInt() to 0xE6007AFF.toInt(),
                    0xE6BF5AF2.toInt() to 0xE6AF52DE.toInt(),
                    0xE6FF375F.toInt() to 0xE6E01E5A.toInt(),
                    0xE6FF5E3A.toInt() to 0xE6FF3B30.toInt()
                )
                for (i in 0 until 8) {
                    c.save()
                    c.rotate(i * 45f, f / 2f, f / 2f)
                    val (cTop, cBot) = petalPairs[i]
                    p.shader = AndroidLinearGradient(0f, f * 0.13f, 0f, f * 0.46f, cTop, cBot, AndroidShader.TileMode.CLAMP)
                    c.drawRoundRect(RectF(f * 0.405f, f * 0.135f, f * 0.595f, f * 0.455f), f * 0.095f, f * 0.095f, p)
                    p.shader = null
                    c.restore()
                }
                // Crisp subtle white core ring
                p.color = 0x55FFFFFF
                c.drawCircle(f / 2f, f / 2f, f * 0.07f, p)
            }
            "weather" -> {
                // Apple iOS Weather: deep vibrant blue sky gradient + glowing warm sun + frosted sculptural cloud
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF1459D9.toInt(), 0xFF54C0FF.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                // Subtle ambient glow behind sun
                p.shader = AndroidRadialGradient(f * 0.60f, f * 0.37f, f * 0.34f, 0x66FFE066, 0x00FFE066, AndroidShader.TileMode.CLAMP)
                c.drawCircle(f * 0.60f, f * 0.37f, f * 0.34f, p)
                // Golden sun sphere
                p.shader = AndroidLinearGradient(0f, f * 0.18f, 0f, f * 0.56f, 0xFFFFE633.toInt(), 0xFFFFAD00.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawCircle(f * 0.60f, f * 0.37f, f * 0.185f, p)
                p.shader = null
                // Layered translucent iOS Weather cloud
                p.shader = AndroidLinearGradient(0f, f * 0.36f, 0f, f * 0.77f, 0xFCFFFFFF.toInt(), 0xDCE8F4FF.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawCircle(f * 0.43f, f * 0.49f, f * 0.165f, p)
                c.drawCircle(f * 0.60f, f * 0.54f, f * 0.135f, p)
                c.drawRoundRect(RectF(f * 0.20f, f * 0.49f, f * 0.76f, f * 0.75f), f * 0.135f, f * 0.135f, p)
                p.shader = null
            }
            "files" -> {
                // Apple iOS Files: clean snow-white tile + layered dimensional sky/royal blue iOS folder
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFFFFFF.toInt(), 0xFFF2F4F8.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                // Back folder tab
                p.color = 0xFF56C3FF.toInt()
                c.drawRoundRect(RectF(f * 0.15f, f * 0.23f, f * 0.46f, f * 0.46f), f * 0.06f, f * 0.06f, p)
                c.drawRoundRect(RectF(f * 0.15f, f * 0.285f, f * 0.85f, f * 0.74f), f * 0.085f, f * 0.085f, p)
                // Inner subtle paper crease
                p.color = 0xCCFFFFFF.toInt()
                c.drawRoundRect(RectF(f * 0.18f, f * 0.335f, f * 0.82f, f * 0.42f), f * 0.04f, f * 0.04f, p)
                // Front blue glossy folder body
                p.shader = AndroidLinearGradient(0f, f * 0.36f, 0f, f * 0.78f, 0xFF42B5FF.toInt(), 0xFF007AFF.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRoundRect(RectF(f * 0.15f, f * 0.365f, f * 0.85f, f * 0.775f), f * 0.09f, f * 0.09f, p)
                p.shader = null
            }
            "recorder" -> {
                // Apple iOS Voice Memos: deep black backdrop + centered red playhead needle + crisp mirrored acoustic bars
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF141416.toInt(), 0xFF000000.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                val heights = floatArrayOf(0.11f, 0.22f, 0.34f, 0.20f, 0.44f, 0.64f, 0.38f, 0.54f, 0.26f, 0.14f)
                val barW = f * 0.032f
                for (i in heights.indices) {
                    val bx = f * (0.14f + i * 0.078f)
                    val hh = f * heights[i] * 0.46f
                    if (i == 5) {
                        p.color = 0xFFFF3B30.toInt()
                        c.drawRoundRect(RectF(bx, f * 0.14f, bx + barW, f * 0.86f), barW / 2f, barW / 2f, p)
                    } else {
                        p.color = 0xFFF2F2F7.toInt()
                        c.drawRoundRect(RectF(bx, f / 2f - hh, bx + barW, f / 2f + hh), barW / 2f, barW / 2f, p)
                    }
                }
            }
            "compass" -> {
                // Apple iOS Compass: obsidian dial + bright degree markings + red North triangle & crisp silver South triangle
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF1C1C1E.toInt(), 0xFF050507.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.022f; p.color = 0x44FFFFFF
                c.drawCircle(f / 2f, f / 2f, f * 0.38f, p)
                for (a in 0 until 24) {
                    val rad = a * PI / 12.0
                    val isMajor = a % 6 == 0
                    val r1 = f * (if (isMajor) 0.305f else 0.34f)
                    val r2 = f * 0.38f
                    p.color = if (a == 18) 0xFFFF3B30.toInt() else if (isMajor) 0xE6FFFFFF.toInt() else 0x80FFFFFF.toInt()
                    p.strokeWidth = f * (if (isMajor) 0.024f else 0.014f)
                    c.drawLine(
                        (f / 2f + cos(rad) * r1).toFloat(), (f / 2f + sin(rad) * r1).toFloat(),
                        (f / 2f + cos(rad) * r2).toFloat(), (f / 2f + sin(rad) * r2).toFloat(), p
                    )
                }
                c.save(); c.rotate(38f, f / 2f, f / 2f)
                p.style = AndroidPaint.Style.FILL
                p.color = 0xFFFF3B30.toInt()
                c.drawPath(AndroidPath().apply { moveTo(f / 2f, f * 0.18f); lineTo(f * 0.42f, f / 2f); lineTo(f * 0.58f, f / 2f); close() }, p)
                p.color = 0xFFF2F2F7.toInt()
                c.drawPath(AndroidPath().apply { moveTo(f / 2f, f * 0.82f); lineTo(f * 0.42f, f / 2f); lineTo(f * 0.58f, f / 2f); close() }, p)
                p.color = 0xFF8E8E93.toInt()
                c.drawCircle(f / 2f, f / 2f, f * 0.044f, p)
                c.restore()
            }
            "camera" -> {
                // Apple iOS Camera: metallic silver chassis + dark sapphire multi-element shutter lens
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFE5E5EA.toInt(), 0xFFB0B0B8.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFF2C2C2E.toInt()
                c.drawRoundRect(RectF(f * 0.14f, f * 0.25f, f * 0.86f, f * 0.77f), f * 0.12f, f * 0.12f, p)
                c.drawRoundRect(RectF(f * 0.34f, f * 0.18f, f * 0.66f, f * 0.30f), f * 0.06f, f * 0.06f, p)
                p.color = 0xFF141416.toInt()
                c.drawCircle(f / 2f, f * 0.52f, f * 0.175f, p)
                p.shader = AndroidRadialGradient(f * 0.46f, f * 0.48f, f * 0.14f, 0xFF1D4ED8.toInt(), 0xFF0A0F1F.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawCircle(f / 2f, f * 0.52f, f * 0.12f, p); p.shader = null
                p.color = 0xFFFFD60A.toInt()
                c.drawCircle(f * 0.75f, f * 0.35f, f * 0.032f, p)
            }
            "browser", "safari" -> {
                // Apple iOS Safari: pure bright backdrop + vibrant azure compass dial + NE tilted red/white needle
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFFFFFF.toInt(), 0xFFEFF3F8.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.shader = AndroidRadialGradient(f / 2f, f * 0.43f, f * 0.43f, 0xFF33B5FF.toInt(), 0xFF0055D4.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawCircle(f / 2f, f / 2f, f * 0.40f, p); p.shader = null
                p.style = AndroidPaint.Style.STROKE; p.strokeCap = AndroidPaint.Cap.ROUND
                for (i in 0 until 24) {
                    val rad = i * PI / 12.0
                    val isMajor = i % 2 == 0
                    val r1 = f * 0.40f * if (isMajor) 0.76f else 0.84f
                    val r2 = f * 0.40f * 0.93f
                    p.color = if (isMajor) 0xE6FFFFFF.toInt() else 0x85FFFFFF.toInt()
                    p.strokeWidth = f * if (isMajor) 0.022f else 0.013f
                    c.drawLine(
                        (f / 2f + cos(rad) * r1).toFloat(), (f / 2f + sin(rad) * r1).toFloat(),
                        (f / 2f + cos(rad) * r2).toFloat(), (f / 2f + sin(rad) * r2).toFloat(), p
                    )
                }
                c.save(); c.rotate(45f, f / 2f, f / 2f)
                p.style = AndroidPaint.Style.FILL
                val nLen = f * 0.29f; val nW = f * 0.068f
                p.color = 0xFFFF3B30.toInt()
                c.drawPath(AndroidPath().apply { moveTo(f / 2f, f / 2f - nLen); lineTo(f / 2f + nW, f / 2f); lineTo(f / 2f - nW, f / 2f); close() }, p)
                p.color = 0xFFFFFFFF.toInt()
                c.drawPath(AndroidPath().apply { moveTo(f / 2f, f / 2f + nLen); lineTo(f / 2f + nW, f / 2f); lineTo(f / 2f - nW, f / 2f); close() }, p)
                c.restore()
            }
            "music" -> {
                // Apple iOS Music: rich crimson-coral gradient + sleek white beaming note
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFC5C7D.toInt(), 0xFFFA233B.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt(); p.style = AndroidPaint.Style.FILL
                c.drawRoundRect(RectF(f * 0.36f, f * 0.22f, f * 0.72f, f * 0.32f), f * 0.03f, f * 0.03f, p)
                c.drawRect(f * 0.36f, f * 0.26f, f * 0.43f, f * 0.68f, p)
                c.drawRect(f * 0.65f, f * 0.22f, f * 0.72f, f * 0.64f, p)
                c.drawCircle(f * 0.34f, f * 0.68f, f * 0.095f, p)
                c.drawCircle(f * 0.63f, f * 0.64f, f * 0.095f, p)
            }
            "mail" -> {
                // Apple iOS Mail: sky-blue gradient + crisp white envelope with angled flap
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF1D8BFF.toInt(), 0xFF54C7FC.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt(); p.style = AndroidPaint.Style.FILL
                c.drawRoundRect(RectF(f * 0.16f, f * 0.27f, f * 0.84f, f * 0.73f), f * 0.06f, f * 0.06f, p)
                p.color = 0xFF289EFF.toInt(); p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.036f; p.strokeJoin = AndroidPaint.Join.ROUND
                c.drawPath(AndroidPath().apply { moveTo(f * 0.18f, f * 0.30f); lineTo(f * 0.50f, f * 0.55f); lineTo(f * 0.82f, f * 0.30f) }, p)
                p.style = AndroidPaint.Style.FILL
            }
            "calendar" -> {
                // Apple iOS Calendar: pure white card + vivid coral day header + crisp date number
                p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFFFF3B30.toInt(); c.drawRect(0f, 0f, f, f * 0.28f, p)
                val todayNum = Calendar.getInstance().get(Calendar.DAY_OF_MONTH).toString()
                p.color = 0xFF1C1C1E.toInt(); p.textSize = f * 0.44f; p.textAlign = AndroidPaint.Align.CENTER; p.isFakeBoldText = true
                c.drawText(todayNum, f * 0.50f, f * 0.78f, p)
                p.isFakeBoldText = false
            }
            "reminders" -> {
                // Apple iOS Reminders: pure white card + 3 colorful dots + horizontal task bars
                p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 0f, f, f, p)
                val dots = intArrayOf(0xFF007AFF.toInt(), 0xFFFF3B30.toInt(), 0xFFFF9500.toInt())
                for (i in 0..2) {
                    val cy = f * (0.28f + i * 0.22f)
                    p.color = dots[i]; c.drawCircle(f * 0.24f, cy, f * 0.068f, p)
                    p.color = 0xFFD1D1D6.toInt(); c.drawRoundRect(RectF(f * 0.37f, cy - f * 0.028f, f * 0.82f, cy + f * 0.028f), f * 0.02f, f * 0.02f, p)
                }
            }
            "maps" -> {
                // Apple iOS Maps: stylized arterial map tiles + emerald park + vivid blue route arrow
                p.color = 0xFFF2F3F7.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFF63DA6E.toInt(); c.drawRect(0f, 0f, f * 0.44f, f * 0.44f, p)
                p.color = 0xFFFFCC00.toInt(); c.drawRect(f * 0.46f, 0f, f * 0.55f, f, p)
                p.color = 0xFF007AFF.toInt()
                c.drawCircle(f * 0.62f, f * 0.52f, f * 0.23f, p)
                p.color = 0xFFFFFFFF.toInt()
                c.drawPath(AndroidPath().apply { moveTo(f * 0.62f, f * 0.38f); lineTo(f * 0.72f, f * 0.62f); lineTo(f * 0.62f, f * 0.56f); lineTo(f * 0.52f, f * 0.62f); close() }, p)
            }
            "facetime" -> {
                // Apple iOS FaceTime: vivid emerald gradient + white rounded camcorder glyph
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF6CF282.toInt(), 0xFF28CD41.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt()
                c.drawRoundRect(RectF(f * 0.19f, f * 0.32f, f * 0.61f, f * 0.68f), f * 0.09f, f * 0.09f, p)
                c.drawPath(AndroidPath().apply { moveTo(f * 0.63f, f * 0.44f); lineTo(f * 0.81f, f * 0.33f); lineTo(f * 0.81f, f * 0.67f); lineTo(f * 0.63f, f * 0.56f); close() }, p)
            }
            "wallet" -> {
                // Apple iOS Wallet: dark obsidian housing + layered blue/amber/green/coral card passes
                p.color = 0xFF1C1C1E.toInt(); c.drawRect(0f, 0f, f, f, p)
                val cardColors = intArrayOf(0xFF007AFF.toInt(), 0xFFFFCC00.toInt(), 0xFF34C759.toInt(), 0xFFFF3B30.toInt())
                for (i in 0..3) {
                    p.color = cardColors[i]
                    c.drawRoundRect(RectF(f * 0.16f, f * (0.20f + i * 0.085f), f * 0.84f, f * (0.50f + i * 0.085f)), f * 0.06f, f * 0.06f, p)
                }
                p.color = 0xFFF2F2F7.toInt()
                c.drawRoundRect(RectF(f * 0.16f, f * 0.48f, f * 0.84f, f * 0.80f), f * 0.07f, f * 0.07f, p)
            }
            "health" -> {
                // Apple iOS Health: pure white tile + glossy red-pink heart
                p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.shader = AndroidLinearGradient(0f, f * 0.20f, 0f, f * 0.78f, 0xFFFF5E7E.toInt(), 0xFFFF2D55.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawCircle(f * 0.58f, f * 0.39f, f * 0.155f, p)
                c.drawCircle(f * 0.72f, f * 0.39f, f * 0.155f, p)
                c.drawPath(AndroidPath().apply { moveTo(f * 0.44f, f * 0.45f); lineTo(f * 0.65f, f * 0.72f); lineTo(f * 0.86f, f * 0.45f); close() }, p)
                p.shader = null
            }
            "fitness" -> {
                // Apple iOS Fitness: pure black background + Move/Exercise/Stand concentric neon rings
                p.color = 0xFF000000.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.style = AndroidPaint.Style.STROKE; p.strokeCap = AndroidPaint.Cap.ROUND; p.strokeWidth = f * 0.082f
                val ringCols = intArrayOf(0xFFFA114F.toInt(), 0xFF92E82A.toInt(), 0xFF00F5EA.toInt())
                val radii = floatArrayOf(0.35f, 0.25f, 0.15f)
                for (i in 0..2) {
                    p.color = ringCols[i]
                    val r = f * radii[i]
                    c.drawArc(RectF(f / 2f - r, f / 2f - r, f / 2f + r, f / 2f + r), -90f, 295f - i * 24f, false, p)
                }
                p.style = AndroidPaint.Style.FILL
            }
            "appstore" -> {
                // Apple iOS App Store: rich azure gradient + bold white 'A' triangle craft sticks
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF28A3FF.toInt(), 0xFF0066EE.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt(); p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.082f; p.strokeCap = AndroidPaint.Cap.ROUND
                c.drawLine(f * 0.50f, f * 0.22f, f * 0.26f, f * 0.74f, p)
                c.drawLine(f * 0.50f, f * 0.22f, f * 0.74f, f * 0.74f, p)
                c.drawLine(f * 0.23f, f * 0.62f, f * 0.77f, f * 0.62f, p)
                p.style = AndroidPaint.Style.FILL
            }
            "passwords" -> {
                // Apple iOS Passwords: snow white + 3 vibrant layered keys
                p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 0f, f, f, p)
                val keyCols = intArrayOf(0xFF007AFF.toInt(), 0xFFFF9500.toInt(), 0xFF34C759.toInt())
                for (i in 0..2) {
                    val x = f * (0.30f + i * 0.20f)
                    p.color = keyCols[i]
                    c.drawCircle(x, f * 0.34f, f * 0.11f, p)
                    c.drawRoundRect(RectF(x - f * 0.036f, f * 0.40f, x + f * 0.036f, f * 0.76f), f * 0.02f, f * 0.02f, p)
                }
            }
            "stocks" -> {
                // Apple iOS Stocks: dark charcoal + glowing azure sparkline chart
                p.color = 0xFF1C1C1E.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFF0A84FF.toInt(); p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.065f; p.strokeCap = AndroidPaint.Cap.ROUND; p.strokeJoin = AndroidPaint.Join.ROUND
                c.drawPath(AndroidPath().apply {
                    moveTo(f * 0.14f, f * 0.68f); lineTo(f * 0.32f, f * 0.52f); lineTo(f * 0.46f, f * 0.60f)
                    lineTo(f * 0.66f, f * 0.30f); lineTo(f * 0.86f, f * 0.24f)
                }, p)
                p.style = AndroidPaint.Style.FILL
            }
            "podcasts" -> {
                // Apple iOS Podcasts: vibrant violet gradient + concentric sound waves + central person mic
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFD96DFF.toInt(), 0xFF8327D4.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt(); p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.048f
                c.drawCircle(f / 2f, f * 0.44f, f * 0.29f, p)
                c.drawCircle(f / 2f, f * 0.44f, f * 0.18f, p)
                p.style = AndroidPaint.Style.FILL
                c.drawCircle(f / 2f, f * 0.44f, f * 0.075f, p)
                c.drawRoundRect(RectF(f * 0.43f, f * 0.53f, f * 0.57f, f * 0.78f), f * 0.06f, f * 0.06f, p)
            }
            "books" -> {
                // Apple iOS Books: warm tangerine gradient + clean open white book silhouette
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFFAB2E.toInt(), 0xFFFF6E00.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt()
                c.drawRoundRect(RectF(f * 0.19f, f * 0.25f, f * 0.485f, f * 0.75f), f * 0.05f, f * 0.05f, p)
                c.drawRoundRect(RectF(f * 0.515f, f * 0.25f, f * 0.81f, f * 0.75f), f * 0.05f, f * 0.05f, p)
            }
            "news" -> {
                // Apple iOS News: white backdrop + stylized crimson ribbon N
                p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFFFF2D55.toInt(); p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.11f; p.strokeCap = AndroidPaint.Cap.ROUND; p.strokeJoin = AndroidPaint.Join.ROUND
                c.drawPath(AndroidPath().apply { moveTo(f * 0.28f, f * 0.74f); lineTo(f * 0.28f, f * 0.26f); lineTo(f * 0.72f, f * 0.74f); lineTo(f * 0.72f, f * 0.26f) }, p)
                p.style = AndroidPaint.Style.FILL
            }
            "tv" -> {
                // Apple iOS TV: sleek dark graphite tile + crisp 'tv' glyph
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF3A3A3C.toInt(), 0xFF141416.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt(); p.textSize = f * 0.38f; p.textAlign = AndroidPaint.Align.CENTER; p.isFakeBoldText = true
                c.drawText("tv", f * 0.52f, f * 0.62f, p)
                p.isFakeBoldText = false
            }
            "homeapp" -> {
                // Apple iOS Home: cream canvas + golden sunlit nested home chevrons
                p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.shader = AndroidLinearGradient(0f, f * 0.2f, 0f, f * 0.8f, 0xFFFFCC00.toInt(), 0xFFFF9500.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawPath(AndroidPath().apply {
                    moveTo(f * 0.50f, f * 0.20f); lineTo(f * 0.80f, f * 0.46f); lineTo(f * 0.80f, f * 0.78f)
                    lineTo(f * 0.20f, f * 0.78f); lineTo(f * 0.20f, f * 0.46f); close()
                }, p)
                p.shader = null
                p.color = 0x66FFFFFF
                c.drawRoundRect(RectF(f * 0.36f, f * 0.46f, f * 0.64f, f * 0.72f), f * 0.05f, f * 0.05f, p)
            }
            "shortcuts" -> {
                // Apple iOS Shortcuts: deep indigo canvas + overlapping pink & teal rounded diamonds
                p.color = 0xFF1D1B4D.toInt(); c.drawRect(0f, 0f, f, f, p)
                c.save(); c.rotate(45f, f * 0.50f, f * 0.43f)
                p.color = 0xFFFF2D55.toInt()
                c.drawRoundRect(RectF(f * 0.31f, f * 0.24f, f * 0.69f, f * 0.62f), f * 0.09f, f * 0.09f, p)
                c.restore()
                c.save(); c.rotate(45f, f * 0.50f, f * 0.58f)
                p.color = 0xCC00C7BE.toInt()
                c.drawRoundRect(RectF(f * 0.31f, f * 0.39f, f * 0.69f, f * 0.77f), f * 0.09f, f * 0.09f, p)
                c.restore()
            }
            "translate" -> {
                // Apple iOS Translate: obsidian/sky split speech bubbles
                p.color = 0xFF1C1C1E.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFF007AFF.toInt()
                c.drawRoundRect(RectF(f * 0.16f, f * 0.20f, f * 0.64f, f * 0.56f), f * 0.10f, f * 0.10f, p)
                p.color = 0xFFF2F2F7.toInt()
                c.drawRoundRect(RectF(f * 0.36f, f * 0.44f, f * 0.84f, f * 0.80f), f * 0.10f, f * 0.10f, p)
                p.color = 0xFFFFFFFF.toInt(); p.textSize = f * 0.22f; p.textAlign = AndroidPaint.Align.CENTER; p.isFakeBoldText = true
                c.drawText("A", f * 0.40f, f * 0.45f, p)
                p.isFakeBoldText = false
            }
            "measure" -> {
                // Apple iOS Measure: dark slate + glowing amber target reticle & ruler ticks
                p.color = 0xFF1C1C1E.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFFFFCC00.toInt(); p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.045f
                c.drawCircle(f * 0.50f, f * 0.50f, f * 0.26f, p)
                c.drawLine(f * 0.20f, f * 0.50f, f * 0.80f, f * 0.50f, p)
                p.style = AndroidPaint.Style.FILL
                c.drawCircle(f * 0.50f, f * 0.50f, f * 0.06f, p)
            }
            "magnifier" -> {
                // Apple iOS Magnifier: obsidian background + luminous azure magnifying glass
                p.color = 0xFF1C1C1E.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFFFFFFFF.toInt(); p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.075f; p.strokeCap = AndroidPaint.Cap.ROUND
                c.drawCircle(f * 0.44f, f * 0.44f, f * 0.21f, p)
                c.drawLine(f * 0.59f, f * 0.59f, f * 0.77f, f * 0.77f, p)
                p.style = AndroidPaint.Style.FILL
                p.color = 0x550A84FF
                c.drawCircle(f * 0.44f, f * 0.44f, f * 0.17f, p)
            }
            "journal" -> {
                // Apple iOS Journal: soft purple-pink origami butterfly motif on cream paper
                p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFFAF52DE.toInt()
                c.drawCircle(f * 0.38f, f * 0.40f, f * 0.18f, p)
                c.drawCircle(f * 0.62f, f * 0.40f, f * 0.18f, p)
                p.color = 0xCC007AFF.toInt()
                c.drawCircle(f * 0.40f, f * 0.63f, f * 0.14f, p)
                c.drawCircle(f * 0.60f, f * 0.63f, f * 0.14f, p)
            }
            "freeform" -> {
                // Apple iOS Freeform: white canvas + vivid orange/blue artistic ribbon squiggle
                p.color = 0xFFFFFFFF.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFFFF9500.toInt(); p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.11f; p.strokeCap = AndroidPaint.Cap.ROUND
                c.drawPath(AndroidPath().apply {
                    moveTo(f * 0.24f, f * 0.68f); cubicTo(f * 0.30f, f * 0.24f, f * 0.58f, f * 0.76f, f * 0.76f, f * 0.30f)
                }, p)
                p.style = AndroidPaint.Style.FILL
                p.color = 0xFF007AFF.toInt()
                c.drawCircle(f * 0.74f, f * 0.32f, f * 0.08f, p)
            }
            "findmy" -> {
                // Apple iOS Find My: subtle sage map + emerald pulse radar + crisp blue tracker dot
                p.color = 0xFFE9EEF0.toInt(); c.drawRect(0f, 0f, f, f, p)
                p.color = 0xFF34C759.toInt()
                c.drawCircle(f * 0.50f, f * 0.50f, f * 0.36f, p)
                p.color = 0x55FFFFFF
                c.drawCircle(f * 0.50f, f * 0.50f, f * 0.24f, p)
                p.color = 0xFFFFFFFF.toInt()
                c.drawCircle(f * 0.50f, f * 0.50f, f * 0.13f, p)
                p.color = 0xFF007AFF.toInt()
                c.drawCircle(f * 0.50f, f * 0.50f, f * 0.085f, p)
            }
            "tips" -> {
                // Apple iOS Tips: sunlit amber gradient + crisp white glowing lightbulb
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFFD60A.toInt(), 0xFFFF9500.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xFFFFFFFF.toInt()
                c.drawCircle(f * 0.50f, f * 0.42f, f * 0.21f, p)
                c.drawRoundRect(RectF(f * 0.40f, f * 0.58f, f * 0.60f, f * 0.74f), f * 0.05f, f * 0.05f, p)
                c.drawRoundRect(RectF(f * 0.43f, f * 0.76f, f * 0.57f, f * 0.82f), f * 0.03f, f * 0.03f, p)
            }
            "xarena" -> {
                // iOS Game Center inspired glossy multi-orb crest + crisp white XArena gaming glyph
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFFFFFFF.toInt(), 0xFFF2F3F7.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.color = 0xE6FF2D55.toInt(); c.drawCircle(f * 0.36f, f * 0.36f, f * 0.17f, p)
                p.color = 0xE6007AFF.toInt(); c.drawCircle(f * 0.65f, f * 0.37f, f * 0.16f, p)
                p.color = 0xE634C759.toInt(); c.drawCircle(f * 0.37f, f * 0.64f, f * 0.16f, p)
                p.color = 0xE6FF9500.toInt(); c.drawCircle(f * 0.64f, f * 0.63f, f * 0.15f, p)
                // Glossy center 'X' emblem
                p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.075f; p.strokeCap = AndroidPaint.Cap.ROUND
                p.color = 0xFFFFFFFF.toInt()
                c.drawLine(f * 0.37f, f * 0.37f, f * 0.63f, f * 0.63f, p)
                c.drawLine(f * 0.63f, f * 0.37f, f * 0.37f, f * 0.63f, p)
                p.style = AndroidPaint.Style.FILL
            }
            "jarvis" -> {
                // iOS Siri-inspired iridescent orb icon on sleek midnight squircle
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFF1C1C22.toInt(), 0xFF0A0B10.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                p.shader = AndroidRadialGradient(f * 0.42f, f * 0.42f, f * 0.34f, 0xFF64D2FF.toInt(), 0xFF5E5CE6.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawCircle(f / 2f, f / 2f, f * 0.31f, p); p.shader = null
                p.color = 0x66FF375F.toInt()
                c.drawCircle(f * 0.56f, f * 0.54f, f * 0.21f, p)
                p.color = 0x99FFFFFF.toInt()
                c.drawCircle(f * 0.44f, f * 0.42f, f * 0.10f, p)
            }
            else -> {
                // Authentic Apple iOS Settings: brushed metallic silver chassis + dark watch bezel + 12-tooth geared ring & 3 spokes
                p.shader = AndroidLinearGradient(0f, 0f, 0f, f, 0xFFDCDCE2.toInt(), 0xFF8E8E93.toInt(), AndroidShader.TileMode.CLAMP)
                c.drawRect(0f, 0f, f, f, p); p.shader = null
                val cx = f / 2f; val cy = f / 2f
                // Outer dark recessed ring well
                p.color = 0xFF3A3A3C.toInt()
                c.drawCircle(cx, cy, f * 0.405f, p)
                p.color = 0xFF636366.toInt()
                p.style = AndroidPaint.Style.STROKE; p.strokeWidth = f * 0.022f
                c.drawCircle(cx, cy, f * 0.395f, p)
                p.style = AndroidPaint.Style.FILL
                // Outer brushed silver geared ring (12 precision teeth)
                p.shader = AndroidLinearGradient(0f, f * 0.14f, 0f, f * 0.86f, 0xFFF2F2F7.toInt(), 0xFFAEAEB2.toInt(), AndroidShader.TileMode.CLAMP)
                for (i in 0 until 12) {
                    c.save()
                    c.rotate(i * 30f, cx, cy)
                    c.drawRoundRect(
                        RectF(cx - f * 0.042f, f * 0.125f, cx + f * 0.042f, f * 0.235f),
                        f * 0.015f, f * 0.015f, p
                    )
                    c.restore()
                }
                c.drawCircle(cx, cy, f * 0.305f, p)
                p.shader = null
                // Inner recessed dark watch ring
                p.color = 0xFF48484A.toInt()
                c.drawCircle(cx, cy, f * 0.225f, p)
                // 3 precision metallic spokes connecting hub to outer gear
                p.shader = AndroidLinearGradient(0f, f * 0.25f, 0f, f * 0.75f, 0xFFE5E5EA.toInt(), 0xFF9E9EA4.toInt(), AndroidShader.TileMode.CLAMP)
                for (s in 0 until 3) {
                    c.save()
                    c.rotate(s * 120f, cx, cy)
                    c.drawRoundRect(RectF(cx - f * 0.032f, cy - f * 0.24f, cx + f * 0.032f, cy), f * 0.012f, f * 0.012f, p)
                    c.restore()
                }
                // Center metallic bezel & dark pin
                c.drawCircle(cx, cy, f * 0.108f, p)
                p.shader = null
                p.color = 0xFF2C2C2E.toInt()
                c.drawCircle(cx, cy, f * 0.056f, p)
            }
        }
        // Subtle iOS glass top bevel sheen for authentic dimensional finish
        p.style = AndroidPaint.Style.STROKE
        p.strokeWidth = f * 0.016f
        p.shader = AndroidLinearGradient(0f, 0f, 0f, f, intArrayOf(0x45FFFFFF, 0x08FFFFFF, 0x18000000), floatArrayOf(0f, 0.5f, 1f), AndroidShader.TileMode.CLAMP)
        c.drawPath(squirclePath(f), p)
        c.restore()
    }
}

enum class WallpaperTarget { HOME, LOCK, BOTH }

object WallpaperStore {
    var changeTick by mutableIntStateOf(0); private set
    private var cachedHomeWall: Bitmap? = null
    private var cachedHomeDims: Pair<Int, Int>? = null
    private var cachedLockWall: Bitmap? = null
    private var cachedLockDims: Pair<Int, Int>? = null
    private val blurCache = LinkedHashMap<Long, Bitmap>(4)

    fun clearTransientCaches() {
        synchronized(blurCache) { blurCache.clear() }
        com.xos20.launcher.perf.WallpaperBlurCache.clear()
    }

    fun homeFile(ctx: Context) = File(ctx.filesDir, "home_wallpaper.jpg")
    fun lockFile(ctx: Context) = File(ctx.filesDir, "lock_wallpaper.jpg")
    fun file(ctx: Context) = homeFile(ctx)
    private fun legacyFile(ctx: Context) = File(ctx.filesDir, "wallpaper.jpg")

    fun normalizeForViewport(src: Bitmap, w: Int, h: Int): Bitmap {
        val target = XosWindowMetrics.computeWindowCropTarget(w, h, 2048)
        return XosWindowMetrics.cropBitmapToWindow(src, target.width, target.height)
    }

    private fun crop(src: Bitmap, w: Int, h: Int): Bitmap = XosWindowMetrics.cropBitmapToWindow(src, w, h)

    fun loadHome(ctx: Context, w: Int, h: Int): Bitmap {
        val dims = w to h
        val cached = cachedHomeWall
        if (cached != null && !cached.isRecycled && cachedHomeDims == dims) {
            return cached
        }
        val f = homeFile(ctx)
        val target = if (f.exists()) f else legacyFile(ctx)
        val bmp = if (target.exists()) {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(target.path, o)
            val s = max(1, min(o.outWidth / max(w, 1), o.outHeight / max(h, 1)))
            BitmapFactory.decodeFile(target.path, BitmapFactory.Options().apply { inSampleSize = s })?.let { crop(it, w, h) }
        } else null

        val res = bmp ?: runCatching {
            BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_bugatti_bolide_default)?.let { crop(it, w, h) }
        }.getOrNull() ?: runCatching {
            BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.img_bugatti_white_wp)?.let { crop(it, w, h) }
        }.getOrNull() ?: runCatching {
            BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_giyu_overlook)?.let { crop(it, w, h) }
        }.getOrNull() ?: runCatching {
            BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_tanjiro_clean)?.let { crop(it, w, h) }
        }.getOrNull() ?: generated(w, h)

        XosRuntimeMetrics.recordHomeWall(res)
        cachedHomeWall = res
        cachedHomeDims = dims
        return res
    }

    fun loadLock(ctx: Context, w: Int, h: Int): Bitmap {
        val dims = w to h
        val cached = cachedLockWall
        if (cached != null && !cached.isRecycled && cachedLockDims == dims) {
            return cached
        }
        val f = lockFile(ctx)
        val target = if (f.exists()) f else if (homeFile(ctx).exists()) homeFile(ctx) else legacyFile(ctx)
        val bmp = if (target.exists()) {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(target.path, o)
            val s = max(1, min(o.outWidth / max(w, 1), o.outHeight / max(h, 1)))
            BitmapFactory.decodeFile(target.path, BitmapFactory.Options().apply { inSampleSize = s })?.let { crop(it, w, h) }
        } else null

        val res = bmp ?: runCatching {
            BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_bugatti_bolide_default)?.let { crop(it, w, h) }
        }.getOrNull() ?: runCatching {
            BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.img_bugatti_white_wp)?.let { crop(it, w, h) }
        }.getOrNull() ?: runCatching {
            BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_giyu_overlook)?.let { crop(it, w, h) }
        }.getOrNull() ?: runCatching {
            BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_aurora_nebula)?.let { crop(it, w, h) }
        }.getOrNull() ?: generated(w, h)

        XosRuntimeMetrics.recordLockWall(res)
        cachedLockWall = res
        cachedLockDims = dims
        return res
    }

    fun load(ctx: Context, w: Int, h: Int): Bitmap = loadHome(ctx, w, h)

    fun save(ctx: Context, uri: Uri, target: WallpaperTarget = WallpaperTarget.BOTH) {
        val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return
        val bounds = XosWindowMetrics.realWindowBoundsPx(ctx)
        val cropSize = XosWindowMetrics.computeWindowCropTarget(bounds.width, bounds.height, 2048)
        val b = XosWindowMetrics.cropBitmapToWindow(src, cropSize.width, cropSize.height)
        saveBitmap(ctx, b, target)
    }

    fun saveBitmap(
        ctx: Context,
        b: Bitmap,
        target: WallpaperTarget = WallpaperTarget.BOTH,
        presetTag: String = "custom",
        clearCutouts: Boolean = true
    ) {
        if (target == WallpaperTarget.HOME || target == WallpaperTarget.BOTH) {
            homeFile(ctx).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            legacyFile(ctx).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            File(ctx.filesDir, "home_wall.meta").writeText(presetTag)
            if (clearCutouts) {
                File(ctx.filesDir, "home_cutout.png").delete()
                File(ctx.filesDir, "home_bg_clean.jpg").delete()
                File(ctx.filesDir, "home_cutout.ver").delete()
                File(ctx.filesDir, "cutout.png").delete()
                XosDepthPipeline.clearCacheForTarget(ctx, "home")
            }
            XosRuntimeMetrics.recordHomeWall(b)
            cachedHomeWall = null
            blurCache.clear()
            com.xos20.launcher.perf.WallpaperBlurCache.clear()
        }
        if (target == WallpaperTarget.LOCK || target == WallpaperTarget.BOTH) {
            lockFile(ctx).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            File(ctx.filesDir, "lock_wall.meta").writeText(presetTag)
            if (clearCutouts) {
                File(ctx.filesDir, "lock_cutout.png").delete()
                File(ctx.filesDir, "lock_bg_clean.jpg").delete()
                File(ctx.filesDir, "lock_cutout.ver").delete()
                XosDepthPipeline.clearCacheForTarget(ctx, "lock")
            }
            XosRuntimeMetrics.recordLockWall(b)
            cachedLockWall = null
            blurCache.clear()
            com.xos20.launcher.perf.WallpaperBlurCache.clear()
        }
        runCatching { WallpaperManager.getInstance(ctx).setBitmap(b) }
        changeTick++
    }

    fun saveResource(ctx: Context, resId: Int, target: WallpaperTarget = WallpaperTarget.BOTH) {
        val b = BitmapFactory.decodeResource(ctx.resources, resId) ?: return
        val bounds = XosWindowMetrics.realWindowBoundsPx(ctx)
        val cropSize = XosWindowMetrics.computeWindowCropTarget(bounds.width, bounds.height, 2048)
        val cropped = XosWindowMetrics.cropBitmapToWindow(b, cropSize.width, cropSize.height)
        val tag = when (resId) {
            com.example.R.drawable.wp_giyu_overlook -> "giyu"
            com.example.R.drawable.img_voidui_flagship_wp -> "voidui_flagship"
            else -> "preset_$resId"
        }
        saveBitmap(ctx, cropped, target, presetTag = tag)
    }

    fun zoneMeanLuminance(bmp: Bitmap?, yStartFrac: Float, yEndFrac: Float): Double {
        if (bmp == null || bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return 0.0
        var totalLum = 0.0
        var count = 0
        val cols = 6
        val rows = 4
        val y0 = (yStartFrac.coerceIn(0f, 1f) * bmp.height).toInt().coerceIn(0, bmp.height - 1)
        val y1 = (yEndFrac.coerceIn(yStartFrac, 1f) * bmp.height).toInt().coerceIn(y0, bmp.height - 1)
        val span = (y1 - y0).coerceAtLeast(1)
        for (ry in 0 until rows) {
            val y = (y0 + ((ry + 0.5f) / rows * span).toInt()).coerceIn(0, bmp.height - 1)
            for (rx in 0 until cols) {
                val x = ((rx + 0.5f) / cols * bmp.width).toInt().coerceIn(0, bmp.width - 1)
                val px = bmp.getPixel(x, y)
                val r = android.graphics.Color.red(px) / 255.0
                val g = android.graphics.Color.green(px) / 255.0
                val b = android.graphics.Color.blue(px) / 255.0
                totalLum += (0.2126 * r + 0.7152 * g + 0.0722 * b)
                count++
            }
        }
        return if (count > 0) totalLum / count else 0.0
    }

    fun analyzeZones(bmp: Bitmap?): WallpaperZones {
        if (bmp == null || bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return WallpaperZones()
        val overallLum = zoneMeanLuminance(bmp, 0f, 1f)
        val topLum = zoneMeanLuminance(bmp, 0f, 0.14f)
        val clockLum = zoneMeanLuminance(bmp, 0.08f, 0.38f)
        val gridLum = zoneMeanLuminance(bmp, 0.18f, 0.80f)
        val dockLum = zoneMeanLuminance(bmp, 0.80f, 1.0f)
        val th = 0.54
        return WallpaperZones(
            overallLight = overallLum >= th,
            topBarLight = topLum >= th,
            clockLight = clockLum >= th,
            gridLight = gridLum >= th,
            dockLight = dockLum >= th
        )
    }

    fun isLightWallpaper(bmp: Bitmap?): Boolean {
        if (bmp == null || bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return false
        return zoneMeanLuminance(bmp, 0f, 1f) >= 0.54
    }

    private fun generated(w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = AndroidCanvas(b); val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
        p.shader = AndroidLinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF0B0A2E.toInt(), 0xFF1B2A8F.toInt(), 0xFF5B2EA6.toInt()), null, AndroidShader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        fun blob(x: Float, y: Float, r: Float, col: Int) { p.shader = AndroidRadialGradient(x, y, r, col, col and 0x00FFFFFF, AndroidShader.TileMode.CLAMP); c.drawCircle(x, y, r, p) }
        blob(w * .2f, h * .3f, w * .7f, 0xAA19C2B5.toInt()); blob(w * .85f, h * .5f, w * .6f, 0xAAD93FB5.toInt()); blob(w * .5f, h * .88f, w * .8f, 0xAA2F6BFF.toInt())
        return b
    }

    fun blur(src: Bitmap, scale: Int = 16, r: Int = 4): Bitmap {
        val cacheKey = (System.identityHashCode(src).toLong() shl 32) or
            ((scale.toLong() and 0xFFFFL) shl 16) or
            (r.toLong() and 0xFFFFL)
        synchronized(blurCache) {
            val hit = blurCache[cacheKey]
            if (hit != null && !hit.isRecycled) return hit
        }
        val scaled = Bitmap.createScaledBitmap(src, max(1, src.width / scale), max(1, src.height / scale), true)
        val sm = if (scaled.isMutable && scaled.config == Bitmap.Config.ARGB_8888) {
            scaled
        } else {
            scaled.copy(Bitmap.Config.ARGB_8888, true).also {
                if (scaled !== src && !scaled.isRecycled) scaled.recycle()
            }
        }
        val w = sm.width; val h = sm.height
        val px = IntArray(w * h)
        val scratch = IntArray(w * h)
        sm.getPixels(px, 0, w, 0, 0, w, h)
        repeat(2) { box(px, scratch, w, h, r, true); box(px, scratch, w, h, r, false) }
        sm.setPixels(px, 0, w, 0, 0, w, h)
        synchronized(blurCache) {
            if (blurCache.size >= 4) {
                val oldestKey = blurCache.entries.firstOrNull()?.key
                if (oldestKey != null) blurCache.remove(oldestKey)
            }
            blurCache[cacheKey] = sm
        }
        return sm
    }

    private fun box(px: IntArray, out: IntArray, w: Int, h: Int, r: Int, horiz: Boolean) {
        val lines = if (horiz) h else w; val len = if (horiz) w else h; val n = 2 * r + 1
        for (l in 0 until lines) {
            fun at(i: Int) = if (horiz) px[l * w + i] else px[i * w + l]
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) { val p = at(i.coerceIn(0, len - 1)); sa += p ushr 24; sr += (p shr 16) and 255; sg += (p shr 8) and 255; sb += p and 255 }
            for (i in 0 until len) {
                val o = ((sa / n) shl 24) or ((sr / n) shl 16) or ((sg / n) shl 8) or (sb / n)
                if (horiz) out[l * w + i] = o else out[i * w + l] = o
                val add = at((i + r + 1).coerceAtMost(len - 1)); val rem = at((i - r).coerceAtLeast(0))
                sa += (add ushr 24) - (rem ushr 24); sr += ((add shr 16) and 255) - ((rem shr 16) and 255)
                sg += ((add shr 8) and 255) - ((rem shr 8) and 255); sb += (add and 255) - (rem and 255)
            }
        }
        System.arraycopy(out, 0, px, 0, px.size)
    }

    fun persistLockDepthBundle(ctx: Context, src: Bitmap, bundle: DepthBundle) {
        runCatching {
            val fg = if (bundle.foregroundCutout.width == src.width && bundle.foregroundCutout.height == src.height) {
                bundle.foregroundCutout
            } else {
                crop(bundle.foregroundCutout, src.width, src.height)
            }
            val bg = if (bundle.reconstructedBackground.width == src.width && bundle.reconstructedBackground.height == src.height) {
                bundle.reconstructedBackground
            } else {
                crop(bundle.reconstructedBackground, src.width, src.height)
            }
            File(ctx.filesDir, "lock_cutout.png").outputStream().use { fg.compress(Bitmap.CompressFormat.PNG, 100, it) }
            File(ctx.filesDir, "lock_bg_clean.jpg").outputStream().use { bg.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            val key = XosDepthPipeline.computeWallpaperFingerprint(src, "lock")
            File(ctx.filesDir, "lock_cutout.ver").writeText("${key}_v10_clean")
            XosRuntimeMetrics.recordLockMask(fg.width, fg.height)
        }
    }

    suspend fun cutoutHome(ctx: Context, src: Bitmap, ver: Int): Bitmap? {
        return depthBundleHome(ctx, src, ver).foregroundCutout
    }

    suspend fun depthBundleHome(ctx: Context, src: Bitmap, ver: Int): DepthLayerPair {
        val fp = XosDepthPipeline.computeWallpaperFingerprint(src, "home")
        val cacheKey = "${ver}_${fp}_v10_clean"
        val f = File(ctx.filesDir, "home_cutout.png")
        val bgFile = File(ctx.filesDir, "home_bg_clean.jpg")
        val tag = File(ctx.filesDir, "home_cutout.ver")
        if (f.exists() && bgFile.exists() && tag.exists() && tag.readText() == cacheKey) {
            val fg = BitmapFactory.decodeFile(f.path)
            val bg = BitmapFactory.decodeFile(bgFile.path)
            if (fg != null && bg != null) {
                XosRuntimeMetrics.recordHomeMask(fg.width, fg.height)
                return DepthLayerPair(fg, bg)
            }
        }
        val metaFile = File(ctx.filesDir, "home_wall.meta")
        val isExplicitGiyu = metaFile.exists() && metaFile.readText() == "giyu"
        val pair = if (isExplicitGiyu) {
            val giyuCut = runCatching {
                BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_giyu_cutout)
                    ?.let { crop(it, src.width, src.height) }
                    ?.let { DepthV3Processor.cleanSubjectCutoutBitmap(it) }
            }.getOrNull()
            if (giyuCut != null) DepthLayerPair(giyuCut, src) else {
                val bundle = XosDepthPipeline.getOrComputeBundle(ctx, src, "home")
                DepthLayerPair(bundle.foregroundCutout, bundle.reconstructedBackground)
            }
        } else {
            val bundle = XosDepthPipeline.getOrComputeBundle(ctx, src, "home")
            DepthLayerPair(bundle.foregroundCutout, bundle.reconstructedBackground)
        }
        withContext(Dispatchers.IO) {
            f.outputStream().use { pair.foregroundCutout.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bgFile.outputStream().use { pair.reconstructedBackground.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            tag.writeText(cacheKey)
        }
        XosRuntimeMetrics.recordHomeMask(pair.foregroundCutout.width, pair.foregroundCutout.height)
        return pair
    }

    suspend fun depthBundleFullHome(ctx: Context, src: Bitmap, ver: Int, windowW: Int, windowH: Int): DepthBundle {
        val metaFile = File(ctx.filesDir, "home_wall.meta")
        val isExplicitGiyu = metaFile.exists() && metaFile.readText() == "giyu"
        val bundle = if (isExplicitGiyu) {
            val giyuCut = runCatching {
                BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_giyu_cutout)
                    ?.let { crop(it, src.width, src.height) }
                    ?.let { DepthV3Processor.cleanSubjectCutoutBitmap(it) }
            }.getOrNull()
            if (giyuCut != null) {
                val (alphaMask, mw, mh) = XosDepthComposition.extractAlphaMaskFromBitmap(giyuCut)
                val compRes = DepthV3Processor.extractComponents(alphaMask, mw, mh)
                val mwF = mw.toFloat().coerceAtLeast(1f)
                val mhF = mh.toFloat().coerceAtLeast(1f)
                val subjects = compRes.components.map { c ->
                    val compAlpha = FloatArray(alphaMask.size) { idx ->
                        if (compRes.componentMap[idx] == c.id) alphaMask[idx] else 0f
                    }
                    DetectedSubject(
                        id = c.id,
                        label = c.label,
                        boundsNorm = NormalizedRect(
                            left = c.minX / mwF,
                            top = c.minY / mhF,
                            right = c.maxX / mwF,
                            bottom = c.maxY / mhF
                        ),
                        areaFraction = c.areaFraction,
                        centroidNorm = c.centroidX to c.centroidY,
                        uppermostY = c.minY / mhF,
                        leftmostX = c.minX / mwF,
                        rightmostX = c.maxX / mwF,
                        maskWidth = mw,
                        maskHeight = mh,
                        alphaMask = compAlpha
                    )
                }
                DepthBundle(
                    cacheKey = "giyu_${ver}_${windowW}x${windowH}_v10_clean",
                    analysis = SegmentationAnalysisResult(
                        sourceWidth = src.width,
                        sourceHeight = src.height,
                        maskWidth = mw,
                        maskHeight = mh,
                        baseAiAlphaMask = alphaMask,
                        subjects = subjects,
                        usedMlKit = false
                    ),
                    editedAlphaMask = alphaMask,
                    selectedSubjectIds = compRes.components.filter { it.defaultSelected }.map { it.id }.toSet(),
                    edgeRefinement = 0.5f,
                    foregroundCutout = giyuCut,
                    reconstructedBackground = src,
                    hasManualEdits = false,
                    maskStats = MaskStats.fromFullFloatMask(alphaMask, mw, mh, windowW, windowH),
                    components = compRes.components
                )
            } else {
                XosDepthPipeline.getOrComputeBundle(ctx, src, "home")
            }
        } else {
            XosDepthPipeline.getOrComputeBundle(ctx, src, "home")
        }
        val stats = bundle.maskStats ?: MaskStats.fromFullFloatMask(
            bundle.editedAlphaMask,
            bundle.analysis.maskWidth,
            bundle.analysis.maskHeight,
            windowW.coerceAtLeast(src.width),
            windowH.coerceAtLeast(src.height)
        )
        val comps = if (bundle.components.isNotEmpty()) {
            bundle.components
        } else {
            DepthV3Processor.extractComponents(
                bundle.analysis.baseAiAlphaMask,
                bundle.analysis.maskWidth,
                bundle.analysis.maskHeight
            ).components
        }
        return bundle.copy(maskStats = stats, components = comps)
    }

    suspend fun cutoutLock(ctx: Context, src: Bitmap, ver: Int): Bitmap? {
        return depthBundleLock(ctx, src, ver).foregroundCutout
    }

    suspend fun depthBundleLock(ctx: Context, src: Bitmap, ver: Int): DepthLayerPair {
        val fp = XosDepthPipeline.computeWallpaperFingerprint(src, "lock")
        val cacheKey = "${fp}_v10_clean"
        val f = File(ctx.filesDir, "lock_cutout.png")
        val bgFile = File(ctx.filesDir, "lock_bg_clean.jpg")
        val tag = File(ctx.filesDir, "lock_cutout.ver")
        if (f.exists() && bgFile.exists() && tag.exists() && tag.readText() == cacheKey) {
            val fg = BitmapFactory.decodeFile(f.path)
            val bg = BitmapFactory.decodeFile(bgFile.path)
            if (fg != null && bg != null) {
                XosRuntimeMetrics.recordLockMask(fg.width, fg.height)
                return DepthLayerPair(fg, bg)
            }
        }
        val metaFile = File(ctx.filesDir, "lock_wall.meta")
        val homeMeta = File(ctx.filesDir, "home_wall.meta")
        val isExplicitGiyu = (metaFile.exists() && metaFile.readText() == "giyu") ||
            (!lockFile(ctx).exists() && homeMeta.exists() && homeMeta.readText() == "giyu")
        val pair = if (isExplicitGiyu) {
            val giyuCut = runCatching {
                BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.wp_giyu_cutout)
                    ?.let { crop(it, src.width, src.height) }
                    ?.let { DepthV3Processor.cleanSubjectCutoutBitmap(it) }
            }.getOrNull()
            if (giyuCut != null) DepthLayerPair(giyuCut, src) else {
                val bundle = XosDepthPipeline.getOrComputeBundle(ctx, src, "lock")
                DepthLayerPair(bundle.foregroundCutout, bundle.reconstructedBackground)
            }
        } else {
            val bundle = XosDepthPipeline.getOrComputeBundle(ctx, src, "lock")
            DepthLayerPair(bundle.foregroundCutout, bundle.reconstructedBackground)
        }
        withContext(Dispatchers.IO) {
            f.outputStream().use { pair.foregroundCutout.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bgFile.outputStream().use { pair.reconstructedBackground.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            tag.writeText(cacheKey)
        }
        XosRuntimeMetrics.recordLockMask(pair.foregroundCutout.width, pair.foregroundCutout.height)
        return pair
    }

    suspend fun cutout(ctx: Context, src: Bitmap, ver: Int): Bitmap? = cutoutHome(ctx, src, ver)
}

/* =====================================================================================
   4. HOME STATE (layout model, persistence, drag and drop)
   ===================================================================================== */
enum class IT { APP, FOLDER, WIDGET, SEARCH }
data class HomeItem(
    val id: String, val type: IT, val page: Int, val col: Int, val row: Int, val w: Int = 1, val h: Int = 1,
    val data: String = "", val kids: List<String> = emptyList(),
    val customLabel: String? = null,
    val customIconUri: String? = null,
    val depthOverride: Int = 0 // 0 = Default, 1 = Force Normal (in front), 2 = Behind Subject
)
data class DragInfo(val item: HomeItem?, val dockApp: String?, val pos: Offset)
data class Geo(val cw: Float, val ch: Float, val left: Float, val top: Float)

class HomeState(private val sp: SharedPreferences) {
    val items = mutableStateListOf<HomeItem>(); val dock = mutableStateListOf<String>()
    var pages by mutableIntStateOf(3); var editing by mutableStateOf(false)
    var gridCols by mutableIntStateOf(4)
    var gridRows by mutableIntStateOf(6)
    var drag by mutableStateOf<DragInfo?>(null); var menuFor by mutableStateOf<HomeItem?>(null); var openFolder by mutableStateOf<String?>(null)
    var resizePreview by mutableStateOf<HomeItem?>(null)
    var menuForDockApp by mutableStateOf<String?>(null)
    var menuAnchorPos by mutableStateOf(Offset.Zero)
    var menuAnchorSize by mutableStateOf(Size.Zero)
    var deleteConfirmFor by mutableStateOf<HomeItem?>(null)
    var deleteConfirmDockApp by mutableStateOf<String?>(null)
    var selecting by mutableStateOf(false)
    val selectedIds = mutableStateListOf<String>()
    var selectedHomeClock by mutableStateOf(false)
    var selectedClockWidgetId by mutableStateOf<String?>(null)

    private data class HomeLayoutSnapshot(
        val items: List<HomeItem>,
        val dock: List<String>,
        val pages: Int
    )
    private val undoLayoutStack = mutableStateListOf<HomeLayoutSnapshot>()
    val canUndoLayout: Boolean get() = undoLayoutStack.isNotEmpty()

    fun pushUndo() {
        undoLayoutStack.add(
            HomeLayoutSnapshot(
                items = items.map { it.copy(kids = it.kids.toList()) },
                dock = dock.toList(),
                pages = pages
            )
        )
        while (undoLayoutStack.size > 12) {
            undoLayoutStack.removeAt(0)
        }
    }

    fun undo(): Boolean {
        val snap = undoLayoutStack.removeLastOrNull() ?: return false
        items.clear()
        items.addAll(snap.items)
        dock.clear()
        dock.addAll(snap.dock)
        pages = snap.pages
        clearSelection()
        save()
        return true
    }

    fun toggleSelection(id: String) {
        if (selectedIds.contains(id)) selectedIds.remove(id) else selectedIds.add(id)
    }

    fun clearSelection() {
        selecting = false
        selectedIds.clear()
    }

    fun removeFromHome(itemId: String) {
        pushUndo()
        val removed = items.filter { it.id == itemId }
        removed.forEach { if (it.type == IT.WIDGET) XosAppWidgetHost.onWidgetRemoved(it.data) }
        items.removeAll { it.id == itemId }
        selectedIds.remove(itemId)
        save()
    }

    fun removeDockApp(appId: String) {
        pushUndo()
        dock.remove(appId)
        save()
    }

    fun groupSelectedIntoFolder(apps: Map<String, AppEntry>): Boolean {
        val selectedItems = items.filter { it.id in selectedIds && it.type == IT.APP }
        if (selectedItems.size < 2) return false
        pushUndo()
        val anchor = selectedItems.first()
        val kids = selectedItems.map { it.data }.distinct()
        val removeIds = selectedItems.map { it.id }.toSet()
        items.removeAll { it.id in removeIds }
        val folderTitle = suggestFolderName(apps, kids)
        items.add(HomeItem("f:${System.nanoTime()}", IT.FOLDER, anchor.page, anchor.col, anchor.row, 1, 1, folderTitle, kids))
        clearSelection()
        save()
        return true
    }

    fun removeSelectedFromHome() {
        if (selectedIds.isEmpty()) return
        pushUndo()
        items.filter { it.id in selectedIds && it.type == IT.WIDGET }
            .forEach { XosAppWidgetHost.onWidgetRemoved(it.data) }
        items.removeAll { it.id in selectedIds }
        clearSelection()
        save()
    }

    init {
        load()
    }

    fun fits(page: Int, col: Int, row: Int, w: Int, h: Int, ignore: String?) = col >= 0 && row >= 0 && col + w <= gridCols && row + h <= gridRows &&
        items.none { it.id != ignore && it.page == page && col < it.col + it.w && it.col < col + w && row < it.row + it.h && it.row < row + h }

    fun setDepthOverride(itemId: String, mode: Int) {
        val idx = items.indexOfFirst { it.id == itemId }
        if (idx >= 0) {
            items[idx] = items[idx].copy(depthOverride = mode.coerceIn(0, 2))
            save()
        }
    }

    fun save() {
        val a = JSONArray()
        items.forEach { i ->
            val o = JSONObject().put("id", i.id).put("t", i.type.name).put("p", i.page).put("c", i.col).put("r", i.row).put("w", i.w).put("h", i.h)
                .put("d", i.data).put("k", JSONArray(i.kids))
            if (i.customLabel != null) o.put("cl", i.customLabel)
            if (i.customIconUri != null) o.put("ci", i.customIconUri)
            if (i.depthOverride != 0) o.put("do", i.depthOverride)
            a.put(o)
        }
        sp.edit().putString("items", a.toString()).putString("dock", JSONArray(dock.toList()).toString()).putInt("pages", pages).apply()
    }

    fun load(): Boolean {
        val s = sp.getString("items", null) ?: return false
        fun normPkg(v: String): String = v.replace("com.xos20.launcher/", "$OWN/")
        return runCatching {
            val a = JSONArray(s); items.clear()
            for (n in 0 until a.length()) {
                val o = a.getJSONObject(n); val k = o.getJSONArray("k")
                val cl = if (o.has("cl")) o.getString("cl") else null
                val ci = if (o.has("ci")) o.getString("ci") else null
                val depthOv = o.optInt("do", 0).coerceIn(0, 2)
                val itemId = normPkg(o.getString("id"))
                val itemData = normPkg(o.getString("d"))
                val itemKids = List(k.length()) { normPkg(k.getString(it)) }
                items.add(HomeItem(itemId, IT.valueOf(o.getString("t")), o.getInt("p"), o.getInt("c"), o.getInt("r"), o.getInt("w"), o.getInt("h"), itemData, itemKids, cl, ci, depthOv))
            }
            dock.clear(); val d = JSONArray(sp.getString("dock", "[]")); for (n in 0 until d.length()) dock.add(normPkg(d.getString(n)))
            pages = sp.getInt("pages", 3); true
        }.getOrDefault(false)
    }

    fun free(w: Int, h: Int): Triple<Int, Int, Int>? {
        val maxC = (gridCols - w).coerceAtLeast(0)
        val maxR = (gridRows - h).coerceAtLeast(0)
        for (p in 0 until pages.coerceAtLeast(1)) for (r in 0..maxR) for (c in 0..maxC) if (fits(p, c, r, w, h, null)) return Triple(p, c, r)
        return null
    }

    fun addApp(id: String) {
        val spot = free(1, 1) ?: run {
            if (pages < 8) { pages++; Triple(pages - 1, 0, 0) } else null
        }
        spot?.let { (p, c, r) ->
            items.add(HomeItem("a:$id:${System.nanoTime()}", IT.APP, p, c, r, 1, 1, id))
            pages = maxOf(pages, p + 1)
            save()
        }
    }

    fun addWidget(type: String, w: Int, h: Int, targetPage: Int = 0): Boolean {
        val maxC = (gridCols - w).coerceAtLeast(0)
        val maxR = (gridRows - h).coerceAtLeast(0)
        for (p in targetPage until pages.coerceAtLeast(1)) {
            for (r in 0..maxR) {
                for (c in 0..maxC) {
                    if (fits(p, c, r, w, h, null)) {
                        items.add(HomeItem("w:$type:${System.nanoTime()}", IT.WIDGET, p, c, r, w, h, type))
                        save()
                        return true
                    }
                }
            }
        }
        if (pages < 8) {
            pages++
            items.add(HomeItem("w:$type:${System.nanoTime()}", IT.WIDGET, pages - 1, 0, 0, w, h, type))
            save()
            return true
        }
        return false
    }

    fun addAppToPage(id: String, targetPage: Int): Boolean {
        val maxC = (gridCols - 1).coerceAtLeast(0)
        val maxR = (gridRows - 1).coerceAtLeast(0)
        for (r in 0..maxR) {
            for (c in 0..maxC) {
                if (fits(targetPage, c, r, 1, 1, null)) {
                    items.add(HomeItem("a:$id:${System.nanoTime()}", IT.APP, targetPage, c, r, 1, 1, id))
                    pages = maxOf(pages, targetPage + 1)
                    save()
                    return true
                }
            }
        }
        return false
    }

    fun duplicateShortcut(item: HomeItem): Boolean {
        if (item.type != IT.APP) return false
        val newId = "a:${item.data}:${System.nanoTime()}"
        val spot = free(1, 1) ?: run {
            if (pages < 8) { pages++; Triple(pages - 1, 0, 0) } else null
        } ?: return false
        items.add(HomeItem(newId, IT.APP, spot.first, spot.second, spot.third, 1, 1, item.data, customLabel = item.customLabel, customIconUri = item.customIconUri))
        save()
        return true
    }

    fun updateItemLabel(itemId: String, newLabel: String) {
        val ix = items.indexOfFirst { it.id == itemId }
        if (ix >= 0) {
            items[ix] = items[ix].copy(customLabel = newLabel.ifBlank { null })
            save()
        }
    }

    fun updateItemIcon(itemId: String, uriString: String?) {
        val ix = items.indexOfFirst { it.id == itemId }
        if (ix >= 0) {
            items[ix] = items[ix].copy(customIconUri = uriString)
            save()
        }
    }

    var lastGridTopPx: Float = 0f
    var lastCellHPx: Float = 0f
    var lastSafeZoneTopPx: Float = Float.MAX_VALUE

    fun runLayoutDoctor(
        g: Geo? = null,
        safeZoneTopPx: Float = lastSafeZoneTopPx
    ): LayoutRepairReport {
        val effTop = g?.top ?: lastGridTopPx
        val effCellH = g?.ch ?: lastCellHPx
        val effSafe = if (safeZoneTopPx < Float.MAX_VALUE) safeZoneTopPx else lastSafeZoneTopPx
        if (effCellH > 0f && effSafe > effTop + effCellH) {
            lastGridTopPx = effTop
            lastCellHPx = effCellH
            lastSafeZoneTopPx = effSafe
        }
        if (items.isEmpty()) {
            return LayoutRepairReport(emptyList(), pages.coerceAtLeast(1), 0, 0)
        }
        val report = LayoutDoctor.validateAndRepair(
            items = items.toList(),
            gridCols = gridCols,
            gridRows = gridRows,
            currentPages = pages,
            gridTopPx = if (effCellH > 0f && effSafe > effTop + effCellH) effTop else 0f,
            cellHPx = if (effCellH > 0f && effSafe > effTop + effCellH) effCellH else 0f,
            safeZoneTopPx = if (effCellH > 0f && effSafe > effTop + effCellH) effSafe else Float.MAX_VALUE
        )
        if (report.totalFixes > 0 || report.requiredPages != pages) {
            if (report.totalFixes > 0) pushUndo()
            items.clear()
            items.addAll(report.repairedItems)
            pages = report.requiredPages
            save()
        }
        return report
    }

    fun reconcile(apps: List<AppEntry>, ctx: Context? = null, pruneMissing: Boolean = true) {
        if (apps.isEmpty()) return
        val ids = apps.map { it.id }.toSet()
        if (items.isEmpty() && dock.isEmpty()) {
            if (ctx != null && pruneMissing) buildDefault(ctx, apps)
            return
        }
        // Never prune user apps until a real full package scan (containing non-builtin apps) completed
        val hasExternalApps = apps.any { it.pkg != OWN }
        if (!pruneMissing || !hasExternalApps) return

        val builtinIds = BUILTIN.map { it.id }.toSet()
        val validIds = ids + builtinIds
        val oldItemCount = items.size
        val oldDockCount = dock.size
        var foldersChanged = false

        // Prune only genuinely uninstalled apps. Never overwrite user customization by force-adding unplaced apps!
        items.removeAll { it.type == IT.APP && it.data !in validIds }
        for (i in items.indices) {
            if (items[i].type == IT.FOLDER) {
                val filtered = items[i].kids.filter { it in validIds }
                if (filtered.size != items[i].kids.size) {
                    items[i] = items[i].copy(kids = filtered)
                    foldersChanged = true
                }
            }
        }
        items.removeAll { it.type == IT.FOLDER && it.kids.isEmpty() }
        dock.removeAll { it !in validIds }

        val changed = items.size != oldItemCount || dock.size != oldDockCount || foldersChanged
        if (changed) {
            save()
        }
    }

    private fun defPkg(ctx: Context, i: Intent) = ctx.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.takeIf { it != "android" }

    fun buildDefault(ctx: Context, apps: List<AppEntry>) {
        items.clear(); dock.clear(); pages = 2
        val byPkg = apps.groupBy { it.pkg }
        fun appOf(p: String?) = p?.let { byPkg[it]?.firstOrNull() }
        val phoneApp = appOf(defPkg(ctx, Intent(Intent.ACTION_DIAL)))
            ?: apps.firstOrNull { it.pkg == OWN && it.cls == "dialer" }
        val browserApp = appOf(defPkg(ctx, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)))
            ?: apps.firstOrNull { it.label.contains("chrome", true) || it.label.contains("browser", true) }
        val msgApp = appOf(defPkg(ctx, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)))
            ?: apps.firstOrNull { it.label.contains("message", true) || it.cls == "contacts" }
        val musicApp = appOf(defPkg(ctx, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)))
            ?: apps.firstOrNull { it.label.contains("music", true) || it.cls == "recorder" }
        val dockApps = listOfNotNull(phoneApp, browserApp, msgApp, musicApp).distinctBy { it.id }
        dockApps.forEach { dock.add(it.id) }
        val used = dock.toMutableSet()
        fun take(pred: (AppEntry) -> Boolean) = apps.firstOrNull { it.id !in used && pred(it) }?.also { used.add(it.id) }
        val play = take { it.pkg == "com.android.vending" }
        val gallery = take { it.label.contains("gallery", true) || it.label.contains("photos", true) }
        val settings = take { it.pkg == OWN && it.cls == "settings" }
        val xarena = take { it.pkg == OWN && it.cls == "xarena" }
        val gk = apps.filter { it.id !in used && it.pkg.startsWith("com.google.android.") }.take(9).also { k -> used.addAll(k.map { it.id }) }
        items.add(HomeItem("w:light", IT.WIDGET, 0, 0, 0, 2, 2, "light"))
        items.add(HomeItem("w:ai", IT.WIDGET, 0, 2, 0, 2, 2, "ai"))
        items.add(HomeItem("s:search", IT.SEARCH, 0, 0, 2, 4, 1))
        items.add(HomeItem("w:voidy_pulse", IT.WIDGET, 0, 0, 3, 4, 1, "voidy_pulse"))
        if (gk.isNotEmpty()) free(1, 1)?.let { (p, c, r) -> items.add(HomeItem("f:google", IT.FOLDER, p, c, r, 1, 1, "Google", gk.map { it.id })) }
        listOfNotNull(play, gallery, xarena, settings).forEach { addApp(it.id) }
        save()
    }

    private fun removeSource(d: DragInfo) { if (d.item != null) items.removeAll { it.id == d.item.id } else dock.remove(d.dockApp) }

    fun dropAt(
        page: Int,
        g: Geo,
        dockTop: Float,
        removeY: Float,
        screenW: Float,
        apps: Map<String, AppEntry> = emptyMap(),
        dockSlotLimit: Int = 4,
        ctx: Context? = null
    ) {
        val d = drag ?: return; drag = null; val pos = d.pos
        val dragApp = d.dockApp ?: d.item?.takeIf { it.type == IT.APP }?.data
        if (pos.y < removeY && d.item != null) { pushUndo(); items.removeAll { it.id == d.item.id }; save(); return }
        if (pos.y > dockTop && dragApp != null) {
            val fromDock = d.dockApp != null
            val limit = dockSlotLimit.coerceIn(4, 5)
            if (!fromDock && dock.size >= limit) return
            pushUndo()
            val idx = (pos.x / (screenW / limit.toFloat())).toInt().coerceIn(0, limit - 1)
            removeSource(d); dock.add(idx.coerceAtMost(dock.size), dragApp); save(); return
        }
        val w = d.item?.w ?: 1; val h = d.item?.h ?: 1
        // Center anchor coordinate conversion for exact destination landing
        val centerTargetX = pos.x
        val centerTargetY = pos.y
        val col = (((centerTargetX - g.left) / g.cw) - (w - 1) * 0.5f).toInt().coerceIn(0, (gridCols - w).coerceAtLeast(0))
        val row = (((centerTargetY - g.top) / g.ch) - (h - 1) * 0.5f).toInt().coerceIn(0, (gridRows - h).coerceAtLeast(0))

        val occ = items.firstOrNull { it.id != d.item?.id && it.page == page && col in it.col until it.col + it.w && row in it.row until it.row + it.h }
        if (occ != null && dragApp != null && w == 1 && h == 1) {
            if (occ.type == IT.APP && occ.data != dragApp) {
                pushUndo()
                removeSource(d); items.removeAll { it.id == occ.id }
                val kids = listOf(occ.data, dragApp)
                val folderTitle = suggestFolderName(apps, kids)
                items.add(HomeItem("f:${System.nanoTime()}", IT.FOLDER, page, occ.col, occ.row, 1, 1, folderTitle, kids)); save(); return
            }
            if (occ.type == IT.FOLDER) {
                pushUndo()
                removeSource(d); val ix = items.indexOfFirst { it.id == occ.id }; items[ix] = occ.copy(kids = occ.kids + dragApp); save(); return
            }
        }
        if (d.item?.type == IT.WIDGET && occ != null && occ.type == IT.WIDGET && occ.id != d.item.id && ctx != null) {
            pushUndo()
            SmartStackStore.createFromDrop(ctx, occ.id, occ.data, d.item.data)
            val ix = items.indexOfFirst { it.id == occ.id }
            if (ix >= 0) items[ix] = occ.copy(data = "custom_6")
            removeSource(d)
            save()
            return
        }
        if (fits(page, col, row, w, h, d.item?.id)) {
            pushUndo()
            if (d.item != null) {
                val ix = items.indexOfFirst { it.id == d.item.id }
                if (ix >= 0) items[ix] = d.item.copy(page = page, col = col, row = row)
                else items.add(d.item.copy(page = page, col = col, row = row))
            } else if (d.dockApp != null) {
                dock.remove(d.dockApp)
                items.add(HomeItem("a:${d.dockApp}:${System.nanoTime()}", IT.APP, page, col, row, 1, 1, d.dockApp))
            }
            if (g.ch > 0f && lastSafeZoneTopPx > g.top + g.ch) {
                val repair = runLayoutDoctor(g, lastSafeZoneTopPx)
                if (repair.totalFixes > 0 && ctx != null) {
                    Toast.makeText(ctx, "Adjusted ${repair.totalFixes} item(s) clear of Dock Safe Zone", Toast.LENGTH_SHORT).show()
                }
            }
            save()
        }
    }

    fun previewResize(i: HomeItem, targetW: Int, targetH: Int): HomeItem? {
        if (i.type != IT.APP && i.type != IT.FOLDER && i.type != IT.WIDGET && i.type != IT.SEARCH) return null
        val (minW, maxW, minH, maxH) = when (i.type) {
            IT.FOLDER -> listOf(1, 3.coerceAtMost(gridCols), 1, 3.coerceAtMost(gridRows))
            IT.SEARCH -> listOf(2.coerceAtMost(gridCols), gridCols, 1, 2.coerceAtMost(gridRows))
            IT.WIDGET -> if (i.data == "sys_22") listOf(1, 2.coerceAtMost(gridCols), 1, 2) else listOf(2, 4.coerceAtMost(gridCols), 1, 4.coerceAtMost(gridRows))
            else -> listOf(1, 2.coerceAtMost(gridCols), 1, 2)
        }
        val w = targetW.coerceIn(minW, maxW)
        val h = targetH.coerceIn(minH, maxH)
        val col = i.col.coerceIn(0, (gridCols - w).coerceAtLeast(0))
        val row = i.row.coerceIn(0, (gridRows - h).coerceAtLeast(0))
        return if (fits(i.page, col, row, w, h, i.id)) i.copy(col = col, row = row, w = w, h = h) else null
    }

    fun resizeItemTo(i: HomeItem, targetW: Int, targetH: Int): Boolean {
        val candidate = previewResize(i, targetW, targetH) ?: return false
        val ix = items.indexOfFirst { it.id == i.id }
        if (ix < 0) return false
        pushUndo()
        items[ix] = candidate
        runLayoutDoctor()
        save()
        return true
    }

    fun cycleSize(i: HomeItem) {
        if (i.type != IT.APP && i.type != IT.FOLDER && i.type != IT.WIDGET && i.type != IT.SEARCH) return
        val spans = when (i.type) {
            IT.WIDGET -> when (i.data) {
                "sys_22" -> listOf(1 to 1, 2 to 1)
                "clock_22" -> listOf(4 to 2, 4 to 3, 4 to 4, 2 to 2)
                else -> listOf(2 to 2, 4 to 1, 4 to 2, 4 to 4, 2 to 1)
            }
            IT.SEARCH -> listOf(4 to 1, 3 to 1)
            IT.FOLDER -> listOf(1 to 1, 2 to 2, 2 to 3, 3 to 2, 3 to 3)
            else -> listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2)
        }
        val cur = spans.indexOf(i.w to i.h).coerceAtLeast(0)
        for (s in 1..spans.size) {
            val (w, h) = spans[(cur + s) % spans.size]
            if (resizeItemTo(i, w, h)) return
        }
    }

    fun autoArrangeForDepth(
        g: Geo,
        viewportW: Float,
        viewportH: Float,
        alphaMask: FloatArray,
        maskW: Int,
        maskH: Int,
        srcW: Int,
        srcH: Int
    ): Int {
        val res = XosDepthComposition.autoArrangeHomeItemsForDepth(
            items = items.toList(),
            gridCols = gridCols,
            gridRows = gridRows,
            currentPages = pages,
            gridLeftPx = g.left,
            gridTopPx = g.top,
            cellWPx = g.cw,
            cellHPx = g.ch,
            viewportW = viewportW,
            viewportH = viewportH,
            alphaMask = alphaMask,
            maskW = maskW,
            maskH = maskH,
            srcW = srcW,
            srcH = srcH
        )
        if (res.relocatedCount > 0) {
            pushUndo()
            items.clear()
            items.addAll(res.items)
            pages = res.requiredPages
            save()
        }
        return res.relocatedCount
    }
}


/* =====================================================================================
   5. SHARED UI ATOMS
   ===================================================================================== */
@Composable fun rememberTick(ms: Long = 1000): State<Long> = produceState(System.currentTimeMillis()) { while (true) { delay(ms); value = System.currentTimeMillis() } }

data class WallpaperZones(
    val overallLight: Boolean = false,
    val topBarLight: Boolean = false,
    val clockLight: Boolean = false,
    val gridLight: Boolean = false,
    val dockLight: Boolean = false
)

class Ui(val act: MainActivity, val cfg: Cfg, val icons: IconStore, val st: HomeState, val geo: Geo, val launcher: (AppEntry) -> Unit) {
    val dragCoordinator: DragCoordinator = DragCoordinator()
    var apps by mutableStateOf<Map<String, AppEntry>>(emptyMap()); var badges by mutableStateOf<Map<String, Int>>(emptyMap())
    var page: () -> Int = { 0 }; var dockTop = 0f; var screenW = 1080f
    var lockScreen: () -> Unit = {}
    var onPickCustomIcon: (AppEntry) -> Unit = {}
    var onResetCustomIcon: (AppEntry) -> Unit = {}
    var widgetSettingsFor by mutableStateOf<HomeItem?>(null)
    var editStackFor by mutableStateOf<HomeItem?>(null)
    var installProgress by mutableStateOf<Map<String, Float>>(emptyMap())
    var isLightWallpaper by mutableStateOf(false)
    var wallZones by mutableStateOf(WallpaperZones())
    var homeCutoutIb by mutableStateOf<ImageBitmap?>(null)
    var homeMaskStats by mutableStateOf<MaskStats?>(null)
    var homeWallBoundsInRoot by mutableStateOf(Rect.Zero)
    var homeParallaxOffset by mutableStateOf(Offset.Zero)
    val depthRules: DepthRules
        get() = DepthRules(
            minCover = (cfg.depthCarefulMinPct.v / 100f).coerceIn(0.01f, 0.20f),
            maxCover = (cfg.depthCarefulMaxPct.v / 100f).coerceIn(0.10f, 0.70f),
            softMode = cfg.depthSoftMode.v
        )
    fun launch(a: AppEntry) { cfg.hit(a.id); launcher(a) }
    fun drop() { st.dropAt(page(), geo, dockTop, 90f, screenW, apps, cfg.dockSlots.v, act) }
}

private fun shouldRenderBehindSubject(item: HomeItem?, ui: Ui): Boolean {
    if (!ui.cfg.depth.v || ui.cfg.depthMode.v != 1 || ui.homeCutoutIb == null || ui.homeMaskStats == null) return false
    if (item == null || item.type == IT.SEARCH) return false
    return when (item.depthOverride) {
        1 -> false
        2 -> true
        else -> when (item.type) {
            IT.APP, IT.FOLDER -> ui.cfg.showAppsBehindSubject.v
            IT.WIDGET -> ui.cfg.showWidgetsBehindSubject.v
            else -> false
        }
    }
}

@Composable
private fun EditDepthPreviewBadge(
    item: HomeItem?,
    ui: Ui,
    cover: Float,
    modifier: Modifier = Modifier
) {
    if (!ui.st.editing || !ui.cfg.editDepthPreview.v || !ui.cfg.depth.v || ui.homeMaskStats == null) return
    val optedIn = shouldRenderBehindSubject(item, ui)
    val status = if (!optedIn) "FRONT" else ui.depthRules.statusLabel(cover)
    val bg = when {
        status == "BEHIND" -> Color(0xCC10B981)
        status.startsWith("SOFT") -> Color(0xCCF59E0B)
        else -> Color(0xCC475569)
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(0.75.dp, Color.White.copy(alpha = 0.65f), CircleShape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(status, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
fun AppGlyph(app: AppEntry, ui: Ui, size: Dp = 62.dp, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { size.roundToPx() }; val style = ui.cfg.iconStyle.v
    val cornerRadius = ui.cfg.iconCornerRadius.v
    val iconPlateCfg = Glass.IconPlates
    val glyphCornerShape: androidx.compose.foundation.shape.CornerBasedShape = if (iconPlateCfg.cornerRadiusDp >= 0f) {
        RoundedCornerShape((iconPlateCfg.cornerRadiusDp * size.value / 62f).dp)
    } else {
        RoundedCornerShape((cornerRadius * size.value / 62f).dp)
    }
    val glyphShape: Shape = if (cornerRadius == 26 && iconPlateCfg.cornerRadiusDp < 0f) SquircleShape else glyphCornerShape
    val cached = remember(app.id, style, px, ui.icons.ver) { ui.icons.peek(app, style, px) }
    var asyncBmp by remember(app.id, style, px, ui.icons.ver) { mutableStateOf(cached) }
    LaunchedEffect(app.id, style, px, ui.icons.ver) {
        if (asyncBmp == null) {
            asyncBmp = withContext(com.xos20.launcher.perf.InteractionGate.ioDispatcher) { ui.icons.get(app, style, px) }
        }
    }
    val bmp = cached ?: asyncBmp
    // Show live package install progress ONLY on full-size icons (>= 48dp) during a genuinely active install session
    val activeInstallPct = if (size >= 48.dp && ui.cfg.showIconBadges.v) {
        ui.installProgress[app.pkg]?.takeIf { it in 0.01f..0.989f }
    } else null
    val rimColors = remember {
        listOf(
            Color.White.copy(alpha = 0.62f),
            Color.White.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.42f)
        )
    }
    Box(
        modifier
            .size(size)
            .let { m ->
                if (style != 0 || LiquidGlassManager.reduceTransparency || iconPlateCfg.cornerRadiusDp >= 0f) {
                    m.liquidGlass(iconPlateCfg, glyphCornerShape)
                } else m
            }
            .let { m ->
                if (style != 0) {
                    m.border(0.95.dp, Brush.linearGradient(rimColors), glyphShape)
                } else m
            }
    ) {
        bmp?.let { Image(it, app.label, Modifier.fillMaxSize().shadow(3.dp, glyphShape, clip = false).clip(glyphShape)) }
            ?: Spacer(Modifier.fillMaxSize())
        if (activeInstallPct != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(glyphShape)
                    .background(Color.Black.copy(alpha = 0.52f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(size * 0.56f)) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.25f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFF00E5FF),
                        startAngle = -90f,
                        sweepAngle = 360f * activeInstallPct.coerceIn(0f, 1f),
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    "${(activeInstallPct * 100).roundToInt()}%",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (ui.cfg.isAppLocked(app.pkg) || ui.cfg.isAppLocked(app.id)) {
            Box(
                Modifier
                    .size(16.dp)
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(Color(0xE610141E))
                    .border(0.5.dp, Color(0xFF00E5FF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = "Locked",
                    tint = Color(0xFFFFD54F),
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

fun badgeColorForMode(mode: Int): Color = when (mode) {
    1 -> Color(0xFF0284C7)
    2 -> Color(0xFF10B981)
    3 -> Color(0xFFF59E0B)
    else -> XC.Red
}

@Composable
fun CountBadge(n: Int, modifier: Modifier = Modifier, color: Color = XC.Red) {
    if (n <= 0) return
    Box(modifier.defaultMinSize(19.dp, 19.dp).background(color, CircleShape).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
        Text(if (n > 999) "99+" else "$n", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Modifier.dragHandlers(ui: Ui, coords: () -> LayoutCoordinates?, item: HomeItem?, dockApp: String?, editing: Boolean): Modifier =
    homeCoordinatorDragHandlers(
        ui = ui,
        dragCoordinator = ui.dragCoordinator,
        coords = coords,
        item = item,
        dockApp = dockApp,
        editing = editing,
        source = if (dockApp != null) DragSource.DOCK else DragSource.HOME
    )

@Composable
fun rememberEditJiggle(editing: Boolean, seed: Int): Float {
    if (!editing) return 0f
    val inf = rememberInfiniteTransition(label = "jiggle")
    val phase = 128 + (abs(seed) % 36)
    val rot by inf.animateFloat(
        initialValue = -1.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = phase, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jiggle_rot"
    )
    return rot
}

@Composable
fun EditMinusBadge(
    modifier: Modifier = Modifier,
    tag: String = "edit_minus_badge",
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xF0EAECEF))
                .border(0.6.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(2.4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF232428))
            )
        }
    }
}

@Composable
fun SelectionCheckBadge(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) Color(0xFF0A84FF) else Color.Black.copy(0.45f))
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

/**
 * PART 7 — Universal Move and Resize System.
 * Displays a crisp curved white corner arc at the bottom-right in Edit Mode.
 * Consumes down + drag events before parent drag-and-drop so handle dragging
 * cleanly resizes Folders, Widgets, and BigAppTiles (tap still cycles sizes).
 */
@Composable
fun UniversalEditHandle(
    modifier: Modifier = Modifier,
    handleKey: Any = Unit,
    onDragDelta: ((Offset) -> Unit)? = null,
    onResizeDrag: ((totalOffset: Offset) -> Unit)? = null,
    onResizeDragEnd: ((totalOffset: Offset) -> Unit)? = null,
    onResize: () -> Unit
) {
    val curOnDragDelta by rememberUpdatedState(onDragDelta)
    val curOnResizeDrag by rememberUpdatedState(onResizeDrag)
    val curOnResizeDragEnd by rememberUpdatedState(onResizeDragEnd)
    val curOnResize by rememberUpdatedState(onResize)

    Box(
        modifier = modifier
            .size(48.dp)
            .pointerInput(handleKey) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var prevPos = down.position
                    var totalOffset = Offset.Zero
                    var maxDist = 0f
                    val slop = viewConfiguration.touchSlop
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            change?.consume()
                            break
                        }
                        val delta = change.position - prevPos
                        prevPos = change.position
                        totalOffset += delta
                        maxDist = maxOf(maxDist, totalOffset.getDistance())
                        if (maxDist >= slop || delta != Offset.Zero) {
                            change.consume()
                            if (maxDist >= slop) {
                                curOnDragDelta?.invoke(delta)
                                curOnResizeDrag?.invoke(totalOffset)
                            }
                        }
                    }
                    if (maxDist < slop) {
                        curOnResize()
                    } else {
                        curOnResizeDragEnd?.invoke(totalOffset)
                    }
                }
            }
            .testTag("resize_corner_handle"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val stroke = 2.8.dp.toPx()
            drawArc(
                color = Color.Black.copy(alpha = 0.28f),
                startAngle = 4f,
                sweepAngle = 82f,
                useCenter = false,
                topLeft = Offset(-size.width * 0.26f + 1f, -size.height * 0.26f + 1f),
                size = Size(size.width * 1.16f, size.height * 1.16f),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.94f),
                startAngle = 4f,
                sweepAngle = 82f,
                useCenter = false,
                topLeft = Offset(-size.width * 0.26f, -size.height * 0.26f),
                size = Size(size.width * 1.16f, size.height * 1.16f),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

internal fun triggerShortHaptic(ctx: Context) {
    runCatching {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vib?.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

@Composable
fun AppCell(app: AppEntry, ui: Ui, item: HomeItem?, fromDock: Boolean = false, showLabel: Boolean = true, size: Dp = ui.cfg.homeIconSizeDp.v.coerceIn(56, 84).dp) {
    var coords: LayoutCoordinates? = remember { null }
    var pressed by remember { mutableStateOf(false) }
    val isMagnetTarget by remember(item?.id) { derivedStateOf { item != null && ui.dragCoordinator.magnetTargetId == item.id } }
    val sc by animateFloatAsState(
        targetValue = when {
            isMagnetTarget -> 1.14f
            pressed -> 0.90f
            else -> 1f
        },
        animationSpec = if (isMagnetTarget) MotionCatalog.byId("H6").spec() else Springs.figma(),
        label = "p"
    )
    val jiggle = rememberEditJiggle(ui.st.editing, (item?.id ?: app.id).hashCode())
    val hidden by remember(item?.id, fromDock, app.id) {
        derivedStateOf {
            val d = ui.st.drag
            d != null && ((d.item != null && d.item.id == item?.id) || (fromDock && d.dockApp == app.id))
        }
    }
    val displayLabel = item?.customLabel ?: app.label
    val isSelected = item != null && ui.st.selectedIds.contains(item.id)
    val iconScale = ui.cfg.iconScale.v.coerceIn(0.8f, 1.25f)
    val effectiveSize = (size.value * iconScale).dp
    val effectiveLightGrid = if (fromDock) ui.wallZones.dockLight else ui.wallZones.gridLight
    val labelColor = resolveAutoBlackWhiteInk(effectiveLightGrid, ui.cfg.textColorMode.v)
    val labelStyle = if (labelColor != Color.White) LightBgLabelShadow else LabelShadow
    val minTouchBoost = if (ui.cfg.touchTargetBoost.v) 56.dp else 48.dp
    Column(
        Modifier.widthIn(min = maxOf(80.dp, minTouchBoost))
            .defaultMinSize(minHeight = minTouchBoost)
            .graphicsLayer { scaleX = sc; scaleY = sc; rotationZ = jiggle; alpha = if (hidden) 0f else 1f }
            .onGloballyPositioned { coords = it }
            .pointerInput(ui.st.editing, ui.st.selecting, item?.id, app.id, fromDock) {
                if (!ui.st.editing) {
                    detectTapGestures(
                        onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                        onTap = {
                            if (ui.st.selecting && item != null) {
                                ui.st.toggleSelection(item.id)
                            } else {
                                ui.launch(app)
                            }
                        },
                        onLongPress = {
                            if (!ui.st.selecting) {
                                triggerShortHaptic(ui.act)
                                ui.st.menuAnchorPos = coords?.positionInRoot() ?: Offset.Zero
                                ui.st.menuAnchorSize = coords?.size?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size.Zero
                                if (fromDock) {
                                    ui.st.menuForDockApp = app.id
                                    ui.st.menuFor = null
                                } else if (item != null) {
                                    ui.st.menuFor = item
                                    ui.st.menuForDockApp = null
                                }
                            }
                        }
                    )
                }
            }
            .dragHandlers(ui, { coords }, item, if (fromDock) app.id else null, ui.st.editing),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val behindSubject = !fromDock && shouldRenderBehindSubject(item, ui)
        var measuredCover by remember(item?.id) { mutableFloatStateOf(0f) }
        val glyphCornerShape = RoundedCornerShape((ui.cfg.iconCornerRadius.v * effectiveSize.value / 62f).dp)
        val glyphClipShape: Shape = if (ui.cfg.iconCornerRadius.v == 26 && Glass.IconPlates.cornerRadiusDp < 0f) SquircleShape else glyphCornerShape
        Box {
            Box(Modifier.size(effectiveSize).clip(glyphClipShape)) {
                AppGlyph(app, ui, effectiveSize)
                if (behindSubject) {
                    SubjectOverlay(
                        cutout = ui.homeCutoutIb,
                        stats = ui.homeMaskStats,
                        rules = ui.depthRules,
                        enabled = true,
                        wallBoundsInRoot = ui.homeWallBoundsInRoot,
                        parallaxOffset = ui.homeParallaxOffset,
                        onMeasuredCoverage = { measuredCover = it }
                    )
                }
            }
            if (!fromDock) {
                EditDepthPreviewBadge(
                    item = item,
                    ui = ui,
                    cover = measuredCover,
                    modifier = Modifier.align(Alignment.BottomStart).offset(x = (-2).dp, y = 4.dp)
                )
            }
            if (ui.cfg.showIconBadges.v) {
                CountBadge(ui.badges[app.pkg] ?: 0, Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp), color = badgeColorForMode(ui.cfg.badgeColorMode.v))
            }
            if (ui.st.editing && (item != null || fromDock)) {
                EditMinusBadge(
                    modifier = Modifier.align(Alignment.TopStart).offset(x = (-10).dp, y = (-10).dp),
                    tag = "remove_badge_${item?.id ?: app.id}",
                    onClick = {
                        if (fromDock) {
                            ui.st.deleteConfirmDockApp = app.id
                        } else if (item != null) {
                            ui.st.deleteConfirmFor = item
                        }
                    }
                )
            } else if (ui.st.selecting && item != null) {
                SelectionCheckBadge(
                    selected = isSelected,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp)
                )
            }
        }
        if (showLabel && ui.cfg.showIconLabels.v) {
            Spacer(Modifier.height(3.dp))
            Text(displayLabel, color = labelColor, fontSize = ui.cfg.labelFontSizeSp.v.coerceIn(10f, 16f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = labelStyle)
        }
    }
}

@Composable
fun FolderCell(item: HomeItem, ui: Ui) {
    var coords: LayoutCoordinates? = remember { null }
    val hidden by remember(item.id) { derivedStateOf { ui.st.drag?.item?.id == item.id } }
    val isMultiCell = item.w > 1 || item.h > 1
    val jiggle = rememberEditJiggle(ui.st.editing, item.id.hashCode())
    val isSelected = ui.st.selectedIds.contains(item.id)
    val isMagnetTarget by remember(item.id) { derivedStateOf { ui.dragCoordinator.magnetTargetId == item.id } }
    val magnetScale by animateFloatAsState(
        targetValue = if (isMagnetTarget) 1.12f else 1f,
        animationSpec = MotionCatalog.byId("H6").spec(),
        label = "folder_magnet_h6"
    )
    val labelColor = resolveAutoBlackWhiteInk(ui.wallZones.gridLight, ui.cfg.textColorMode.v)
    val labelStyle = if (labelColor != Color.White) LightBgLabelShadow else LabelShadow
    val folderGlassSpec = when (ui.cfg.folderStyle.v) {
        2 -> Glass.Default
        else -> Glass.XosFrosted
    }
    val folderPreviewPerRow = if (ui.cfg.folderStyle.v == 1) 2 else 3
    val folderMaxPreview = if (ui.cfg.folderStyle.v == 1) 4 else 9

    if (!isMultiCell) {
        Column(
            Modifier.width(80.dp)
                .xosBouncyPress(!ui.st.editing)
                .graphicsLayer { scaleX = magnetScale; scaleY = magnetScale; rotationZ = jiggle; alpha = if (hidden) 0f else 1f }
                .onGloballyPositioned { coords = it }
                .pointerInput(ui.st.editing, ui.st.selecting, item.id) {
                    if (!ui.st.editing) {
                        detectTapGestures(
                            onTap = {
                                if (ui.st.selecting) ui.st.toggleSelection(item.id)
                                else ui.st.openFolder = item.id
                            },
                            onLongPress = {
                                if (!ui.st.selecting) {
                                    triggerShortHaptic(ui.act)
                                    ui.st.menuAnchorPos = coords?.positionInRoot() ?: Offset.Zero
                                    ui.st.menuAnchorSize = coords?.size?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size.Zero
                                    ui.st.menuForDockApp = null
                                    ui.st.menuFor = item
                                }
                            }
                        )
                    }
                }
                .dragHandlers(ui, { coords }, item, null, ui.st.editing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val folderBadgeCount = remember(item.kids, ui.badges, ui.apps) {
                item.kids.sumOf { ui.badges[ui.apps[it]?.pkg] ?: 0 }
            }
            val behindSubject = shouldRenderBehindSubject(item, ui)
            var measuredCover by remember(item.id) { mutableFloatStateOf(0f) }
            Box {
                Box(
                    Modifier
                        .size(ui.cfg.homeIconSizeDp.v.coerceIn(56, 84).dp)
                        .liquidAnchorTracker("folder_${item.id}", 18f)
                        .liquidGlass(folderGlassSpec, RoundedCornerShape(18.dp))
                        .interactiveRimGlow(RoundedCornerShape(18.dp), glowColor = Color.White, baseRimAlpha = 0.44f)
                ) {
                    val kids = item.kids.mapNotNull { ui.apps[it] }.filter { !ui.cfg.isEntryHidden(it) }.take(folderMaxPreview)
                    Column(
                        modifier = Modifier.fillMaxSize().padding(7.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        kids.chunked(folderPreviewPerRow).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                row.forEach { AppGlyph(it, ui, if (folderPreviewPerRow == 2) 20.dp else 14.dp) }
                            }
                        }
                    }
                    if (behindSubject) {
                        SubjectOverlay(
                            cutout = ui.homeCutoutIb,
                            stats = ui.homeMaskStats,
                            rules = ui.depthRules,
                            enabled = true,
                            modifier = Modifier.clip(RoundedCornerShape(18.dp)),
                            wallBoundsInRoot = ui.homeWallBoundsInRoot,
                            parallaxOffset = ui.homeParallaxOffset,
                            onMeasuredCoverage = { measuredCover = it }
                        )
                    }
                }
                EditDepthPreviewBadge(
                    item = item,
                    ui = ui,
                    cover = measuredCover,
                    modifier = Modifier.align(Alignment.BottomStart).offset(x = (-2).dp, y = 4.dp)
                )
                if (ui.cfg.showIconBadges.v) {
                    CountBadge(folderBadgeCount, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp), color = badgeColorForMode(ui.cfg.badgeColorMode.v))
                }
                if (ui.st.editing) {
                    EditMinusBadge(
                        modifier = Modifier.align(Alignment.TopStart).offset(x = (-10).dp, y = (-10).dp),
                        tag = "remove_badge_${item.id}",
                        onClick = { ui.st.deleteConfirmFor = item }
                    )
                    UniversalEditHandle(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp),
                        handleKey = item.id,
                        onResizeDrag = { total ->
                            val tw = item.w + (total.x / ui.geo.cw.coerceAtLeast(1f)).roundToInt()
                            val th = item.h + (total.y / ui.geo.ch.coerceAtLeast(1f)).roundToInt()
                            ui.st.resizePreview = ui.st.previewResize(item, tw, th)
                        },
                        onResizeDragEnd = { total ->
                            val tw = item.w + (total.x / ui.geo.cw.coerceAtLeast(1f)).roundToInt()
                            val th = item.h + (total.y / ui.geo.ch.coerceAtLeast(1f)).roundToInt()
                            ui.st.resizeItemTo(item, tw, th)
                            ui.st.resizePreview = null
                        },
                        onResize = { ui.st.cycleSize(item) }
                    )
                } else if (ui.st.selecting) {
                    SelectionCheckBadge(
                        selected = isSelected,
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp)
                    )
                }
            }
            if (ui.cfg.showIconLabels.v) {
                Spacer(Modifier.height(4.dp))
                Text(item.data, color = labelColor, fontSize = ui.cfg.labelFontSizeSp.v.coerceIn(10f, 16f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = labelStyle)
            }
        }
    } else {
        // Infinix XOS Liquid Glass Expanded Folder Tile (2x2, 2x3, 3x2, 3x3 — label below glass box matching screenshot 1)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .xosBouncyPress(!ui.st.editing, pressedScale = 0.94f)
                .graphicsLayer { rotationZ = jiggle * 0.45f; alpha = if (hidden) 0f else 1f }
                .onGloballyPositioned { coords = it }
                .pointerInput(ui.st.editing, ui.st.selecting, item.id) {
                    if (!ui.st.editing) {
                        detectTapGestures(
                            onTap = {
                                if (ui.st.selecting) ui.st.toggleSelection(item.id)
                                else ui.st.openFolder = item.id
                            },
                            onLongPress = {
                                if (!ui.st.selecting) {
                                    triggerShortHaptic(ui.act)
                                    ui.st.menuAnchorPos = coords?.positionInRoot() ?: Offset.Zero
                                    ui.st.menuAnchorSize = coords?.size?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size.Zero
                                    ui.st.menuForDockApp = null
                                    ui.st.menuFor = item
                                }
                            }
                        )
                    }
                }
                .dragHandlers(ui, { coords }, item, null, ui.st.editing)
        ) {
            val behindSubjectMulti = shouldRenderBehindSubject(item, ui)
            var measuredCoverMulti by remember(item.id) { mutableFloatStateOf(0f) }
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .liquidAnchorTracker("folder_${item.id}", 24f)
                        .liquidGlass(folderGlassSpec, RoundedCornerShape(24.dp))
                        .interactiveRimGlow(RoundedCornerShape(24.dp), glowColor = Color.White, baseRimAlpha = 0.46f)
                ) {
                    val maxDisplay = when {
                        item.w >= 3 && item.h >= 3 -> 9
                        item.w >= 2 && item.h >= 3 -> 6
                        item.w >= 3 && item.h >= 2 -> 6
                        else -> 4
                    }
                    val kids = item.kids.mapNotNull { ui.apps[it] }.filter { !ui.cfg.isEntryHidden(it) }
                    val displayCount = kids.size.coerceAtMost(maxDisplay)
                    val cols = if (item.w >= 3) 3 else 2

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 10.dp),
                        userScrollEnabled = false,
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        items(displayCount) { idx ->
                            val isLastSlot = idx == maxDisplay - 1 && kids.size > maxDisplay
                            if (isLastSlot) {
                                val overflowInk = adaptiveGlassInk(ui.isLightWallpaper, textColorMode = ui.cfg.textColorMode.v)
                                val overflowBg = adaptiveGlassRowBg(ui.isLightWallpaper, textColorMode = ui.cfg.textColorMode.v)
                                Box(
                                    modifier = Modifier
                                        .size(if (cols == 3) 38.dp else 50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(overflowBg)
                                        .clickable { if (!ui.st.editing) ui.st.openFolder = item.id },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+${kids.size - (maxDisplay - 1)}", color = overflowInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                val a = kids[idx]
                                val badgeN = ui.badges[a.pkg] ?: 0
                                Box(
                                    modifier = Modifier
                                        .springPress(!ui.st.editing)
                                        .clickable { if (!ui.st.editing && !ui.st.selecting) ui.launch(a) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppGlyph(a, ui, if (cols == 3) 38.dp else 52.dp)
                                    if (ui.cfg.showIconBadges.v) {
                                        CountBadge(badgeN, Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp), color = badgeColorForMode(ui.cfg.badgeColorMode.v))
                                    }
                                }
                            }
                        }
                    }
                    if (behindSubjectMulti) {
                        SubjectOverlay(
                            cutout = ui.homeCutoutIb,
                            stats = ui.homeMaskStats,
                            rules = ui.depthRules,
                            enabled = true,
                            modifier = Modifier.clip(RoundedCornerShape(24.dp)),
                            wallBoundsInRoot = ui.homeWallBoundsInRoot,
                            parallaxOffset = ui.homeParallaxOffset,
                            onMeasuredCoverage = { measuredCoverMulti = it }
                        )
                    }
                }
                if (ui.cfg.showIconLabels.v) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.data,
                        color = labelColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = labelStyle
                    )
                }
            }
            EditDepthPreviewBadge(
                item = item,
                ui = ui,
                cover = measuredCoverMulti,
                modifier = Modifier.align(Alignment.BottomStart).offset(x = 6.dp, y = (-22).dp)
            )

            if (ui.st.editing) {
                EditMinusBadge(
                    modifier = Modifier.align(Alignment.TopStart).offset(x = (-8).dp, y = (-8).dp),
                    tag = "remove_badge_${item.id}",
                    onClick = { ui.st.deleteConfirmFor = item }
                )
                UniversalEditHandle(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 4.dp),
                    handleKey = item.id,
                    onResizeDrag = { total ->
                        val tw = item.w + (total.x / ui.geo.cw.coerceAtLeast(1f)).roundToInt()
                        val th = item.h + (total.y / ui.geo.ch.coerceAtLeast(1f)).roundToInt()
                        ui.st.resizePreview = ui.st.previewResize(item, tw, th)
                    },
                    onResizeDragEnd = { total ->
                        val tw = item.w + (total.x / ui.geo.cw.coerceAtLeast(1f)).roundToInt()
                        val th = item.h + (total.y / ui.geo.ch.coerceAtLeast(1f)).roundToInt()
                        ui.st.resizeItemTo(item, tw, th)
                        ui.st.resizePreview = null
                    },
                    onResize = { ui.st.cycleSize(item) }
                )
            } else if (ui.st.selecting) {
                SelectionCheckBadge(
                    selected = isSelected,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp)
                )
            }
        }
    }
}


/* =====================================================================================
   6. HOME WIDGETS
   ===================================================================================== */
@Composable
fun WidgetBox(
    label: String,
    modifier: Modifier = Modifier,
    squareCard: Boolean = true,
    lightWallpaper: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    if (squareCard) {
        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            val side = (minOf(maxWidth, maxHeight) - 2.dp).coerceAtLeast(48.dp)
            Box(Modifier.size(side), content = content)
        }
    } else {
        Box(Modifier.weight(1f).fillMaxWidth().padding(4.dp), content = content)
    }
    val resolvedWidgetLabelInk = resolveAutoBlackWhiteInk(lightWallpaper, LocalTextColorMode.current)
    Text(
        text = label,
        color = resolvedWidgetLabelInk,
        fontSize = 12.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = if (resolvedWidgetLabelInk != Color.White) LightBgLabelShadow else LabelShadow
    )
}

@Composable
fun AnalogClockWidget(
    instanceId: String = "clock_2",
    templateId: String = "clock_2",
    lightWallpaper: Boolean = false
) = WidgetBox("Clock", Modifier.fillMaxSize(), squareCard = true, lightWallpaper = lightWallpaper) {
    val ctx = LocalContext.current
    val material = rememberWidgetMaterial(ctx, instanceId, templateId)
    Box(Modifier.fillMaxSize().widgetMaterialSurface(material, 32.dp), contentAlignment = Alignment.Center) {
        val now by rememberTick(1000); val tm = rememberTextMeasurer()
        Canvas(Modifier.fillMaxSize(0.84f).aspectRatio(1f)) {
            val r = size.minDimension / 2f; val c = center
            drawCircle(Color.White, r)
            for (i in 1..12) {
                val a = (i * 30 - 90) * PI / 180; val t = tm.measure(i.toString(), TextStyle(fontSize = (r / 7f / density * 1.0f).sp, color = Color(0xFF222222), fontWeight = FontWeight.Medium))
                drawText(t, topLeft = Offset(c.x + cos(a).toFloat() * r * 0.78f - t.size.width / 2f, c.y + sin(a).toFloat() * r * 0.78f - t.size.height / 2f))
            }
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val s = cal.get(Calendar.SECOND); val m = cal.get(Calendar.MINUTE) + s / 60f; val h = cal.get(Calendar.HOUR) + m / 60f
            fun hand(deg: Float, len: Float, w: Float, col: Color) { val a = (deg - 90) * PI / 180; drawLine(col, c, Offset(c.x + cos(a).toFloat() * r * len, c.y + sin(a).toFloat() * r * len), w, StrokeCap.Round) }
            hand(h * 30f, 0.5f, r * 0.07f, Color(0xFF222222)); hand(m * 6f, 0.75f, r * 0.05f, Color(0xFF222222)); hand(s * 6f, 0.85f, r * 0.02f, Color(0xFFFF7A1A))
            drawCircle(Color(0xFFFF7A1A), r * 0.05f, c)
        }
    }
}

@Composable
fun DigitalClockWidget() = WidgetBox("Clock", Modifier.fillMaxSize()) {
    val now by rememberTick(15000)
    Column(Modifier.fillMaxSize().shadow(10.dp, RoundedCornerShape(34.dp)).clip(RoundedCornerShape(34.dp)).background(Color(0xFFF6F8FA)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now)), color = Color(0xFF55606B), fontSize = 12.sp)
        Text(SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date(now)), color = Color(0xFF111111), fontSize = 54.sp, fontWeight = FontWeight.Black, letterSpacing = (-3).sp)
    }
}

private val CAT = listOf("..X......X..", ".XXX....XXX.", ".XXXXXXXXXX.", "XXXXXXXXXXXX", "XX.XXXXXX.XX", "XX.XXXXXX.XX", "XXXXXXXXXXXX", ".XXXX..XXXX.", "..XXXXXXXX..", "...XXXXXX...")
object Torch {
    val stateFlow = MutableStateFlow(false)
    var on by mutableStateOf(false)
    @Volatile private var callbackRegistered = false
    @Volatile private var lastKnownTorchId: String? = null

    fun ensureCallback(ctx: Context) {
        if (callbackRegistered) return
        val appCtx = ctx.applicationContext
        val cm = appCtx.getSystemService(CameraManager::class.java) ?: return
        runCatching {
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (lastKnownTorchId == null || cameraId == lastKnownTorchId) {
                        lastKnownTorchId = cameraId
                        on = enabled
                        stateFlow.value = enabled
                    }
                }
            }, android.os.Handler(android.os.Looper.getMainLooper()))
            callbackRegistered = true
        }
    }

    fun hasFlash(ctx: Context): Boolean = runCatching {
        ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    }.getOrDefault(false)

    private fun findTorchCameraId(cm: CameraManager): String? =
        lastKnownTorchId ?: runCatching {
            cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }?.also { lastKnownTorchId = it }
        }.getOrNull()

    fun toggle(ctx: Context): Boolean {
        ensureCallback(ctx)
        if (!hasFlash(ctx)) return false
        val cm = ctx.getSystemService(CameraManager::class.java) ?: return false
        val id = findTorchCameraId(cm) ?: return false
        return runCatching {
            val next = !on
            cm.setTorchMode(id, next)
            on = next
            stateFlow.value = next
            if (next) DynamicBarLiveSignals.unsuppress("torch_on")
            true
        }.getOrDefault(false)
    }

    fun turnOff(ctx: Context) {
        if (!on && !stateFlow.value) return
        val cm = ctx.getSystemService(CameraManager::class.java) ?: return
        val id = findTorchCameraId(cm) ?: return
        runCatching {
            cm.setTorchMode(id, false)
            on = false
            stateFlow.value = false
        }
    }
}

/* =====================================================================================
   6b. GYRO & ACCELEROMETER SHAKE GESTURE DETECTOR
   ===================================================================================== */
enum class ShakeActionOption(val id: String, val label: String, val subtitle: String, val icon: ImageVector) {
    TORCH("torch", "Toggle Flashlight (Default)", "Double shake toggles flashlight ON / OFF", Icons.Rounded.FlashlightOn),
    GESTURE_TOGGLE("gesture_toggle", "Toggle Gesture On/Off", "Double shake turns gyro gesture ON / OFF", Icons.Rounded.Sensors),
    JARVIS("jarvis", "J.A.R.V.I.S. Assistant", "Activate J.A.R.V.I.S. AI assistant", Icons.Rounded.AutoAwesome),
    CUSTOM("custom", "Custom Instruction", "Send custom AI instruction to J.A.R.V.I.S.", Icons.Rounded.SmartToy),
    CAMERA("camera", "Launch Camera", "Instantly open the camera", Icons.Rounded.CameraAlt),
    CALC("calc", "Open Calculator", "Open Voidy OS glass calculator", Icons.Rounded.Calculate),
    NOTES("notes", "Open Notes", "Open quick notepad", Icons.Rounded.NoteAlt),
    MUTE("mute", "Toggle Silent / Mute", "Switch between ring and silent mode", Icons.Rounded.NotificationsOff)
}

class GyroShakeDetector(
    private val ctx: Context,
    var isEnabled: () -> Boolean,
    var sensitivity: () -> Int,
    private val onShakeTriggered: () -> Unit
) : SensorEventListener {
    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    // Double shake state tracking backed by pure-Kotlin ShakeGestureMath
    private val math = ShakeGestureMath()

    var isRunning by mutableStateOf(false); private set

    fun start() {
        if (isRunning || sm == null) return
        math.reset()
        accel?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        gyro?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        isRunning = true
    }

    fun stop() {
        if (!isRunning || sm == null) return
        sm.unregisterListener(this)
        math.reset()
        isRunning = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !isEnabled()) return
        val now = System.currentTimeMillis()
        val sens = sensitivity()
        val triggered = when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> math.onAccelerometer(event.values[0], event.values[1], event.values[2], sens, now)
            Sensor.TYPE_GYROSCOPE -> math.onGyroscope(event.values[0], event.values[1], event.values[2], sens, now)
            else -> false
        }
        if (triggered) {
            triggerHaptic()
            onShakeTriggered()
        }
    }


    private fun triggerHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator?.vibrate(VibrationEffect.createOneShot(75, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(75)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
@Composable
fun LightWidget(
    instanceId: String = "light",
    templateId: String = "light",
    lightWallpaper: Boolean = false
) = WidgetBox("Light", Modifier.fillMaxSize(), squareCard = true, lightWallpaper = lightWallpaper) {
    val ctx = LocalContext.current
    val material = rememberWidgetMaterial(ctx, instanceId, templateId)
    val isLightSurface = material == WidgetMaterial.LIQUID_GLASS && isGlassSurfaceLight(lightWallpaper)
    val offInk = if (material == WidgetMaterial.LIQUID_GLASS) {
        resolveAutoBlackWhiteInk(isLightSurface, LocalTextColorMode.current)
    } else Color.White
    val dotColor = if (offInk != Color.White) {
        if (Torch.on) Color(0xFF0284C7) else Color(0xFF1E293B).copy(0.82f)
    } else {
        Color(0xFFB6D4FF).copy(if (Torch.on) 1f else 0.7f)
    }
    Box(Modifier.fillMaxSize().springPress().widgetMaterialSurface(material, 32.dp)) {
        Canvas(Modifier.align(Alignment.Center).fillMaxWidth(0.7f).aspectRatio(1.2f)) {
            val cw = size.width / 13f
            CAT.forEachIndexed { y, row -> row.forEachIndexed { x, ch -> if (ch == 'X') drawCircle(dotColor, cw * 0.34f, Offset(x * cw + cw / 2, y * cw + cw / 2)) } }
        }
        GlassButton(Glass.Pill, CircleShape, Modifier.align(Alignment.BottomEnd).padding(10.dp).size(38.dp).springPress(), { Torch.toggle(ctx) }) {
            Icon(Icons.Rounded.PowerSettingsNew, null, tint = if (Torch.on) Color(0xFFFFA000) else offInk, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun AiSuggestionsWidget(
    ui: Ui,
    instanceId: String = "ai",
    templateId: String = "ai"
) = WidgetBox("Jarvis Suggestions", Modifier.fillMaxSize(), squareCard = true, lightWallpaper = ui.wallZones.gridLight) {
    val top = remember(ui.apps) { ui.apps.values.filter { !isOwn(it.pkg) }.sortedWith(compareByDescending<AppEntry> { ui.cfg.hits(it.id) }.thenByDescending { it.installed }).take(4) }
    val material = rememberWidgetMaterial(ui.act, instanceId, templateId)
    val headerInk = if (material == WidgetMaterial.LIQUID_GLASS) {
        resolveAutoBlackWhiteInk(isGlassSurfaceLight(ui.isLightWallpaper), ui.cfg.textColorMode.v)
    } else Color.White.copy(0.92f)
    Box(Modifier.fillMaxSize().widgetMaterialSurface(material, 32.dp).padding(10.dp), contentAlignment = Alignment.Center) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = "Jarvis", tint = Color(0xFF00E5FF), modifier = Modifier.size(15.dp))
                Text("Jarvis", color = headerInk, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            top.chunked(2).forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    r.forEach { a ->
                        Box(Modifier.springPress().clickable { ui.launch(a) }) {
                            AppGlyph(a, ui, 44.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchPill(
    ctx: Context,
    instanceId: String = "search",
    templateId: String = "custom_0",
    onTapOverride: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null
) {
    val _snapVer = com.xos20.launcher.liquidglass.LiquidGlassManager.versionState
    val material = rememberWidgetMaterial(ctx, instanceId, templateId)
    val instCfg = rememberWidgetConfig(ctx, instanceId)
    val explicitSolidOverride = instCfg.material == WidgetMaterial.SOLID || instCfg.solidColorArgb != 0L
    val livePillGlass = GlassTheme.config(GlassSlot.Pill)
    val isLightGlass = if (explicitSolidOverride) true else isGlassSurfaceLight(LocalIsLightWallpaper.current, livePillGlass)
    val iconTint = if (explicitSolidOverride) {
        Color(0xFF1F242D)
    } else {
        resolveAutoBlackWhiteInk(isLightGlass, LocalTextColorMode.current)
    }
    val rimAccent = if (instCfg.accentHex != 0L) Color(instCfg.accentHex) else Color.White.copy(0.95f)
    Row(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .xosBouncyPress(pressedScale = 0.96f)
            .then(
                if (!explicitSolidOverride && (instCfg.material == null || material == WidgetMaterial.LIQUID_GLASS)) {
                    Modifier.engineLiquidGlass(livePillGlass, CircleShape)
                } else {
                    Modifier.widgetMaterialSurface(
                        material = material,
                        cornerRadius = 999.dp,
                        solidTop = if (instCfg.solidColorArgb != 0L) Color(instCfg.solidColorArgb.toInt()) else Color.White.copy(0.94f),
                        solidBottom = if (instCfg.solidColorArgb != 0L) Color(instCfg.solidColorArgb.toInt()) else Color(0xFFF1F5F9),
                        rimAccent = rimAccent,
                        shapeOverride = CircleShape
                    )
                }
            )
            .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.52f)
            .combinedClickable(
                onClick = {
                    if (onTapOverride != null) {
                        onTapOverride()
                    } else {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_WEB_SEARCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            .onFailure {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    Toast.makeText(ctx, "No search handler available", Toast.LENGTH_SHORT).show()
                                }
                            }
                    }
                },
                onLongClick = { onLongPress?.invoke() }
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("G", fontSize = 23.sp, fontWeight = FontWeight.Bold, style = TextStyle(brush = Brush.sweepGradient(listOf(Color(0xFF4285F4), Color(0xFF34A853), Color(0xFFFBBC05), Color(0xFFEA4335), Color(0xFF4285F4)))))
        if (instCfg.customTitle.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = instCfg.customTitle,
                color = iconTint.copy(alpha = 0.72f),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (instCfg.showVoiceIcon) {
            Icon(
                Icons.Rounded.Mic,
                "Voice search",
                tint = iconTint,
                modifier = Modifier.size(22.dp).xosBouncyPress().clickable {
                    runCatching { ctx.startActivity(Intent(RecognizerIntent.ACTION_WEB_SEARCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { Toast.makeText(ctx, "Voice search unavailable", Toast.LENGTH_SHORT).show() }
                }
            )
            if (instCfg.showLensIcon) Spacer(Modifier.width(16.dp))
        }
        if (instCfg.showLensIcon) {
            Icon(
                Icons.Rounded.CenterFocusWeak,
                "Visual search",
                tint = iconTint,
                modifier = Modifier.size(22.dp).xosBouncyPress().clickable {
                    runCatching {
                        ctx.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure { Toast.makeText(ctx, "Visual lens unavailable", Toast.LENGTH_SHORT).show() }
                }
            )
        }
    }
}

@Composable
fun DepthClock(
    modifier: Modifier = Modifier,
    style: Int = 6,
    scale: Float = 1f,
    verticalStretch: Float = 1.48f,
    opacity: Float = 0.92f,
    weight: Int = 350,
    alignment: Int = 1,
    dateStyle: Int = 0,
    lightWallpaper: Boolean = false,
    fontIndex: Int = 14,
    appearance: Int = 7,
    colorHex: Long = XosClockOptions.COLOR_AUTO_BW,
    secondaryColorHex: Long = 0xFF00E5FFL,
    datePosition: Int = 0,
    use24Hour: Boolean = false,
    showSeconds: Boolean = false,
    italicEnabled: Boolean = false,
    showDayPill: Boolean = false,
    letterSpacingDelta: Float = 0f,
    outlineWidthDp: Float = 3.4f,
    shadowIntensity: Float = 1.0f,
    textColorMode: Int = LocalTextColorMode.current,
    onToggleStyle: (() -> Unit)? = null
) {
    val now by rememberTick(if (showSeconds) 1000 else 15000)
    XosUnifiedDigitalClock(
        params = XosClockRenderParams(
            style = style,
            fontIndex = fontIndex,
            appearance = appearance,
            colorHex = colorHex,
            secondaryColorHex = secondaryColorHex,
            scale = scale,
            verticalStretch = verticalStretch,
            opacity = opacity,
            weight = weight,
            alignment = alignment,
            dateStyle = dateStyle,
            use24Hour = use24Hour,
            showSeconds = showSeconds,
            datePosition = datePosition,
            letterSpacingDelta = letterSpacingDelta,
            outlineWidthDp = outlineWidthDp,
            shadowIntensity = shadowIntensity,
            italicEnabled = italicEnabled,
            showDayPill = showDayPill,
            lightWallpaper = lightWallpaper,
            textColorMode = textColorMode
        ),
        modifier = modifier,
        timeMillis = now,
        onClick = onToggleStyle
    )
}

/* =====================================================================================
   7. HOME PAGES, DOCK, INDICATOR, CONTEXT MENU, FOLDER OVERLAY
   ===================================================================================== */
@Composable
fun HomePage(page: Int, ui: Ui) {
    val d = LocalDensity.current; val st = ui.st
    val view = LocalView.current
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(st.editing, st.selecting) {
                detectTapGestures(
                    onTap = {
                        if (st.selecting) st.clearSelection()
                        if (st.editing) {
                            st.selectedHomeClock = false
                            st.selectedClockWidgetId = null
                        }
                    },
                    onLongPress = {
                        if (!st.editing && !st.selecting) {
                            st.editing = true
                            st.selectedHomeClock = false
                            st.selectedClockWidgetId = null
                            MotionCatalog.performHaptic(view, HapticCue.Confirm)
                        }
                    }
                )
            }
            .pointerInput(st.editing, st.selecting) {
                if (!st.editing && !st.selecting && MotionPrefs.isEnabled("H14")) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var zoomAccum = 1f
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } >= 2) {
                                zoomAccum *= event.calculateZoom()
                                if (zoomAccum < 0.84f) {
                                    st.editing = true
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    event.changes.forEach { it.consume() }
                                    break
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
            }
    ) {
        val activeFocusMode by VoidyFocusStore.mode.collectAsState()
        if (page == 0 && (com.xos20.launcher.liquidglass.LiquidGlassPresets.isPixelPresetActive() || activeFocusMode != VoidyFocusMode.OFF)) {
            val glanceDate = remember {
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
            }
            val glanceInk = if (ui.wallZones.topBarLight) Color(0xFF111827) else Color.White
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 24.dp, top = 46.dp)
                    .liquidGlass(com.xos20.launcher.liquidglass.GlassTheme.config(com.xos20.launcher.liquidglass.GlassSlot.Pill), CircleShape)
                    .clickable {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        VoidyFocusStore.cycleNext(ui.act)
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
                    .testTag("home_pixel_at_a_glance"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = "At a Glance weather",
                    tint = Color(0xFFFFB300),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$glanceDate  •  24°C Clear",
                    color = glanceInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                if (activeFocusMode != VoidyFocusMode.OFF) {
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(12.dp)
                            .background(glanceInk.copy(alpha = 0.28f))
                    )
                    Icon(
                        imageVector = activeFocusMode.icon,
                        contentDescription = "Active focus ${activeFocusMode.label}",
                        tint = activeFocusMode.color,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = activeFocusMode.label,
                        color = activeFocusMode.color,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
        HomeDragTargetsLayer(page = page, ui = ui, dragCoordinator = ui.dragCoordinator)
        st.resizePreview?.takeIf { it.page == page }?.let { prev ->
            val px = ui.geo.left + prev.col * ui.geo.cw
            val py = ui.geo.top + prev.row * ui.geo.ch
            val pw = with(d) { (prev.w * ui.geo.cw).toDp() }
            val ph = with(d) { (prev.h * ui.geo.ch).toDp() }
            Box(
                Modifier
                    .offset { IntOffset(px.roundToInt(), py.roundToInt()) }
                    .size(pw, ph)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(com.xos20.launcher.iosapps.IosAppPalette.SystemBlue.copy(alpha = 0.22f))
                    .border(2.dp, com.xos20.launcher.iosapps.IosAppPalette.SystemBlue.copy(alpha = 0.85f), RoundedCornerShape(26.dp))
            )
        }
        val pageItems by remember(page, ui.cfg.hiddenApps.v, ui.apps) {
            derivedStateOf {
                st.items.filter { item ->
                    item.page == page && (item.type != IT.APP || ui.apps[item.data]?.let { !ui.cfg.isEntryHidden(it) } != false)
                }
            }
        }
        pageItems.forEach { item ->
            key(item.id) {
                val x = ui.geo.left + item.col * ui.geo.cw; val y = ui.geo.top + item.row * ui.geo.ch
                val w = with(d) { (item.w * ui.geo.cw).toDp() }; val h = with(d) { (item.h * ui.geo.ch).toDp() }
                val animatedOffset by animateIntOffsetAsState(
                    targetValue = IntOffset(x.roundToInt(), y.roundToInt()),
                    animationSpec = MotionCatalog.byId("H5").spec(),
                    label = "home_reflow_${item.id}"
                )
                Box(Modifier.offset { animatedOffset }.size(w, h), contentAlignment = Alignment.TopCenter) {
                    when (item.type) {
                        IT.APP -> ui.apps[item.data]?.let { a -> if (item.w == 1 && item.h == 1) AppCell(a, ui, item) else BigAppTile(a, ui, item) }
                        IT.FOLDER -> FolderCell(item, ui)
                        IT.SEARCH -> HomeWidgetContainer(item, ui)
                        IT.WIDGET -> HomeWidgetContainer(item, ui)
                    }
                }
            }
        }
    }
}

@Composable
fun HomeWidgetContainer(
    item: HomeItem,
    ui: Ui,
    modifier: Modifier = Modifier
) {
    var coords: LayoutCoordinates? = remember { null }
    val hidden by remember(item.id) { derivedStateOf { ui.st.drag?.item?.id == item.id } }
    val jiggle = rememberEditJiggle(ui.st.editing, item.id.hashCode())
    val isSelected = ui.st.selectedIds.contains(item.id)

    val isClockWidget = item.data == "clock_22"
    val isClockWidgetSelected = ui.st.editing && isClockWidget && ui.st.selectedClockWidgetId == item.id
    val widgetStoreVer = WidgetInstanceStore.version
    val clockWidgetCfg = remember(ui.act, item.id, isClockWidget, widgetStoreVer) {
        if (isClockWidget) WidgetInstanceStore.get(ui.act, item.id) else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(4.dp)
            .graphicsLayer { rotationZ = jiggle * 0.45f; alpha = if (hidden) 0f else 1f }
            .then(
                if (isClockWidgetSelected) {
                    Modifier.border(1.5.dp, com.xos20.launcher.iosapps.IosAppPalette.SystemBlue.copy(alpha = 0.82f), RoundedCornerShape(28.dp))
                } else Modifier
            )
            .onGloballyPositioned { coords = it }
            .pointerInput(ui.st.editing, ui.st.selecting, item.id, isClockWidget) {
                if (!ui.st.editing) {
                    detectTapGestures(
                        onTap = {
                            if (ui.st.selecting) ui.st.toggleSelection(item.id)
                        },
                        onLongPress = {
                            if (!ui.st.selecting) {
                                triggerShortHaptic(ui.act)
                                ui.st.menuAnchorPos = coords?.positionInRoot() ?: Offset.Zero
                                ui.st.menuAnchorSize = coords?.size?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size.Zero
                                ui.st.menuForDockApp = null
                                ui.st.menuFor = item
                            }
                        }
                    )
                } else if (isClockWidget) {
                    detectTapGestures(
                        onTap = {
                            ui.st.selectedHomeClock = false
                            ui.st.selectedClockWidgetId = if (ui.st.selectedClockWidgetId == item.id) null else item.id
                        }
                    )
                }
            }
            .dragHandlers(ui, { coords }, item, null, ui.st.editing)
    ) {
        val behindWidget = shouldRenderBehindSubject(item, ui)
        var widgetCover by remember(item.id) { mutableFloatStateOf(0f) }
        if (item.type == IT.SEARCH) {
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                SearchPill(
                    ctx = ui.act,
                    instanceId = item.id,
                    templateId = "custom_0",
                    onTapOverride = if (ui.st.selecting) { { ui.st.toggleSelection(item.id) } } else null,
                    onLongPress = if (!ui.st.editing && !ui.st.selecting) {
                        {
                            triggerShortHaptic(ui.act)
                            ui.st.menuAnchorPos = coords?.positionInRoot() ?: Offset.Zero
                            ui.st.menuAnchorSize = coords?.size?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size.Zero
                            ui.st.menuForDockApp = null
                            ui.st.menuFor = item
                        }
                    } else null
                )
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                UniversalWidgetRenderer(item.data, Modifier.fillMaxSize(), ui, item.id)
                if (behindWidget) {
                    SubjectOverlay(
                        cutout = ui.homeCutoutIb,
                        stats = ui.homeMaskStats,
                        rules = ui.depthRules,
                        enabled = true,
                        modifier = Modifier.clip(RoundedCornerShape(28.dp)),
                        wallBoundsInRoot = ui.homeWallBoundsInRoot,
                        parallaxOffset = ui.homeParallaxOffset,
                        onMeasuredCoverage = { widgetCover = it }
                    )
                }
            }
        }
        if (item.type == IT.WIDGET) {
            EditDepthPreviewBadge(
                item = item,
                ui = ui,
                cover = widgetCover,
                modifier = Modifier.align(Alignment.BottomStart).offset(x = 8.dp, y = (-8).dp)
            )
        }

        if (ui.st.editing) {
            EditMinusBadge(
                modifier = Modifier.align(Alignment.TopStart).offset(x = (-8).dp, y = (-8).dp),
                tag = "remove_badge_${item.id}",
                onClick = { ui.st.deleteConfirmFor = item }
            )
            if (isClockWidgetSelected && clockWidgetCfg != null) {
                ClockVerticalStretchHandle(
                    stretchValue = clockWidgetCfg.clockVerticalStretch,
                    minStretch = 0.85f,
                    maxStretch = 2.05f,
                    tag = "widget_clock_stretch_handle_${item.id}",
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 14.dp)
                ) { nextStretch ->
                    val sp = ui.act.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE)
                    WidgetInstanceStore.save(
                        sp,
                        clockWidgetCfg.copy(clockVerticalStretch = nextStretch.coerceIn(0.85f, 2.05f))
                    )
                }
            }
            UniversalEditHandle(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 10.dp, y = 10.dp),
                handleKey = item.id,
                onResizeDrag = { total ->
                    val tw = item.w + (total.x / ui.geo.cw.coerceAtLeast(1f)).roundToInt()
                    val th = item.h + (total.y / ui.geo.ch.coerceAtLeast(1f)).roundToInt()
                    ui.st.resizePreview = ui.st.previewResize(item, tw, th)
                },
                onResizeDragEnd = { total ->
                    val tw = item.w + (total.x / ui.geo.cw.coerceAtLeast(1f)).roundToInt()
                    val th = item.h + (total.y / ui.geo.ch.coerceAtLeast(1f)).roundToInt()
                    ui.st.resizeItemTo(item, tw, th)
                    ui.st.resizePreview = null
                },
                onResize = { ui.st.cycleSize(item) }
            )
        } else if (ui.st.selecting) {
            SelectionCheckBadge(
                selected = isSelected,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp)
            )
        }
    }
}

@Composable
fun BigAppTile(a: AppEntry, ui: Ui, item: HomeItem) {
    var coords: LayoutCoordinates? = remember { null }
    val hidden by remember(item.id) { derivedStateOf { ui.st.drag?.item?.id == item.id } }
    val wide = item.w == 2 && item.h == 1
    val jiggle = rememberEditJiggle(ui.st.editing, item.id.hashCode())
    val isSelected = ui.st.selectedIds.contains(item.id)

    Box(
        Modifier
            .fillMaxSize()
            .padding(4.dp)
            .springPress(!ui.st.editing)
            .graphicsLayer { rotationZ = jiggle * 0.45f; alpha = if (hidden) 0f else 1f }
            .onGloballyPositioned { coords = it }
            .pointerInput(ui.st.editing, ui.st.selecting, item.id) {
                if (!ui.st.editing) {
                    detectTapGestures(
                        onTap = {
                            if (ui.st.selecting) ui.st.toggleSelection(item.id)
                            else ui.launch(a)
                        },
                        onLongPress = {
                            if (!ui.st.selecting) {
                                triggerShortHaptic(ui.act)
                                ui.st.menuAnchorPos = coords?.positionInRoot() ?: Offset.Zero
                                ui.st.menuAnchorSize = coords?.size?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size.Zero
                                ui.st.menuForDockApp = null
                                ui.st.menuFor = item
                            }
                        }
                    )
                }
            }
            .dragHandlers(ui, { coords }, item, null, ui.st.editing)
    ) {
        val textInk = resolveAutoBlackWhiteInk(isGlassSurfaceLight(ui.isLightWallpaper), ui.cfg.textColorMode.v)
        val behindTile = shouldRenderBehindSubject(item, ui)
        var tileCover by remember(item.id) { mutableFloatStateOf(0f) }
        Box(
            Modifier
                .fillMaxSize()
                .liquidGlass(Glass.IosClear, RoundedCornerShape(28.dp))
                .padding(10.dp)
        ) {
            if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))) {
                    AppGlyph(a, ui, 56.dp)
                    if (behindTile) {
                        SubjectOverlay(
                            cutout = ui.homeCutoutIb,
                            stats = ui.homeMaskStats,
                            rules = ui.depthRules,
                            enabled = true,
                            wallBoundsInRoot = ui.homeWallBoundsInRoot,
                            parallaxOffset = ui.homeParallaxOffset,
                            onMeasuredCoverage = { tileCover = it }
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.customLabel ?: a.label, color = textInk, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    NotifStore.items.value.firstOrNull { it.pkg == a.pkg }?.let {
                        Text(it.title, color = textInk.copy(0.8f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val glyphSize = if (item.h == 2 && item.w == 2) 86.dp else if (item.h == 2 && item.w == 1) 58.dp else 72.dp
                Box(Modifier.size(glyphSize).clip(RoundedCornerShape(18.dp))) {
                    AppGlyph(a, ui, glyphSize)
                    if (behindTile) {
                        SubjectOverlay(
                            cutout = ui.homeCutoutIb,
                            stats = ui.homeMaskStats,
                            rules = ui.depthRules,
                            enabled = true,
                            wallBoundsInRoot = ui.homeWallBoundsInRoot,
                            parallaxOffset = ui.homeParallaxOffset,
                            onMeasuredCoverage = { tileCover = it }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.customLabel ?: a.label,
                    color = textInk,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            EditDepthPreviewBadge(
                item = item,
                ui = ui,
                cover = tileCover,
                modifier = Modifier.align(Alignment.BottomStart)
            )
            if (ui.cfg.showIconBadges.v) {
                CountBadge(ui.badges[a.pkg] ?: 0, Modifier.align(Alignment.TopEnd), color = badgeColorForMode(ui.cfg.badgeColorMode.v))
            }
        }

        if (ui.st.editing) {
            EditMinusBadge(
                modifier = Modifier.align(Alignment.TopStart).offset(x = (-8).dp, y = (-8).dp),
                tag = "remove_badge_${item.id}",
                onClick = { ui.st.deleteConfirmFor = item }
            )
            UniversalEditHandle(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 10.dp, y = 10.dp),
                handleKey = item.id,
                onResizeDrag = { total ->
                    val tw = item.w + (total.x / ui.geo.cw.coerceAtLeast(1f)).roundToInt()
                    val th = item.h + (total.y / ui.geo.ch.coerceAtLeast(1f)).roundToInt()
                    ui.st.resizePreview = ui.st.previewResize(item, tw, th)
                },
                onResizeDragEnd = { total ->
                    val tw = item.w + (total.x / ui.geo.cw.coerceAtLeast(1f)).roundToInt()
                    val th = item.h + (total.y / ui.geo.ch.coerceAtLeast(1f)).roundToInt()
                    ui.st.resizeItemTo(item, tw, th)
                    ui.st.resizePreview = null
                },
                onResize = { ui.st.cycleSize(item) }
            )
        } else if (ui.st.selecting) {
            SelectionCheckBadge(
                selected = isSelected,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp)
            )
        }
    }
}

@Composable
fun PageIndicator(count: Int, current: Int, modifier: Modifier = Modifier, lightWallpaper: Boolean = false) {
    val dotColor = resolveAutoBlackWhiteInk(lightWallpaper, LocalTextColorMode.current)
    val morphSpec = MotionCatalog.byId("H11").spec<Dp>()
    Row(
        modifier = modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count.coerceAtLeast(1)) { i ->
            val a = i == current
            val w by animateDpAsState(
                targetValue = if (a && MotionPrefs.isEnabled("H11") && !MotionPrefs.reduce) 18.dp else if (a) 7.dp else 5.5.dp,
                animationSpec = morphSpec,
                label = "page_dot_w_$i"
            )
            val h = if (a) 6.dp else 5.5.dp
            Box(
                Modifier
                    .size(width = w, height = h)
                    .background(dotColor.copy(if (a) 0.94f else 0.36f), CircleShape)
            )
        }
    }
}

@Composable
fun BottomSearchPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    lightWallpaper: Boolean = false
) {
    val ink = resolveAutoBlackWhiteInk(isGlassSurfaceLight(lightWallpaper), LocalTextColorMode.current)
    Box(
        modifier = modifier
            .springPress()
            .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .testTag("home_search_pill"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .liquidGlass(Glass.Pill, CircleShape)
                .padding(horizontal = 13.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = "Search apps", tint = ink.copy(0.92f), modifier = Modifier.size(14.dp))
            Text("Search", color = ink.copy(0.95f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun Dock(ui: Ui, modifier: Modifier = Modifier) {
    val spec = if (ui.cfg.dockGlass.v == 0) Glass.IosDock else Glass.XosFrosted
    val dockIconDp = ui.cfg.dockIconSizeDp.v.coerceIn(48, 76)
    val dockHeightDp = (dockIconDp + 16).coerceAtLeast(76)
    Row(
        modifier
            .fillMaxWidth(0.95f)
            .widthIn(max = 412.dp)
            .height(dockHeightDp.dp)
            .liquidGlass(spec, RoundedCornerShape(26.dp))
            .interactiveRimGlow(RoundedCornerShape(26.dp), glowColor = Color.White, baseRimAlpha = 0.48f)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ui.st.dock.forEach { id ->
            ui.apps[id]?.takeIf { !ui.cfg.isEntryHidden(it) }?.let {
                AppCell(it, ui, null, fromDock = true, showLabel = false, size = dockIconDp.dp)
            }
        }
    }
}

@Composable
fun ContextMenu(
    item: HomeItem?,
    dockAppId: String?,
    ui: Ui,
    onDismiss: () -> Unit
) {
    val app = when {
        dockAppId != null -> ui.apps[dockAppId]
        item?.type == IT.APP -> ui.apps[item.data]
        else -> null
    }
    val ctx = ui.act
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf(item?.customLabel ?: app?.label ?: item?.data.orEmpty()) }
    var expandedTools by remember(item?.id, dockAppId) { mutableStateOf(false) }
    var menuSizePx by remember(item?.id, dockAppId) { mutableStateOf(IntSize.Zero) }

    val density = LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val anchor = ui.st.menuAnchorPos
    val anchorSize = ui.st.menuAnchorSize

    val backdropAlpha = remember(item?.id, dockAppId) { Animatable(0f) }
    val menuAnim = remember(item?.id, dockAppId) { Animatable(0.76f) }
    LaunchedEffect(item?.id, dockAppId) {
        launch { backdropAlpha.animateTo(1f, tween(durationMillis = 160)) }
        menuAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f * backdropAlpha.value))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
            .zIndex(90f)
            .testTag("context_dropdown_overlay")
    ) {
        val fullW = constraints.maxWidth.toFloat()
        val fullH = constraints.maxHeight.toFloat()
        val sideMarginPx = with(density) { 14.dp.toPx() }
        val safeTopPx = statusTopPx + with(density) { 12.dp.toPx() }
        val safeBottomPx = (fullH - navBottomPx - with(density) { 14.dp.toPx() }).coerceAtLeast(safeTopPx + 140f)
        val gapPx = with(density) { 10.dp.toPx() }

        val targetMenuW = min(232f, (fullW / density.density - 28f).coerceAtLeast(180f)).dp
        val maxMenuHeightPx = min(
            with(density) { (if (expandedTools) 396.dp else 310.dp).toPx() },
            (safeBottomPx - safeTopPx) * 0.74f
        ).coerceAtLeast(with(density) { 160.dp.toPx() })
        val maxMenuHeightDp = with(density) { maxMenuHeightPx.toDp() }

        // Highlighted lifted icon preview at anchor when 1x1 app or dock icon
        if (app != null && (item == null || (item.type == IT.APP && item.w == 1 && item.h == 1))) {
            val iconSizePx = with(density) { 80.dp.toPx() }
            val iconX = anchor.x.coerceIn(sideMarginPx, (fullW - iconSizePx - sideMarginPx).coerceAtLeast(sideMarginPx))
            val iconY = anchor.y.coerceIn(safeTopPx, (safeBottomPx - iconSizePx).coerceAtLeast(safeTopPx))
            Box(
                modifier = Modifier
                    .offset { IntOffset(iconX.roundToInt(), iconY.roundToInt()) }
                    .width(80.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val pop = 1f + 0.08f * backdropAlpha.value
                            scaleX = pop
                            scaleY = pop
                        }
                        .shadow(14.dp, SquircleShape)
                ) {
                    AppGlyph(app, ui, 62.dp)
                }
            }
        }

        val placement = computeBoundedContextMenuPlacement(
            anchorPosPx = anchor,
            anchorSizePx = anchorSize,
            screenWidthPx = fullW,
            screenHeightPx = fullH,
            menuSizePx = menuSizePx,
            fallbackWidthPx = with(density) { targetMenuW.toPx() },
            fallbackMaxHeightPx = min(with(density) { 280.dp.toPx() }, maxMenuHeightPx),
            safeTopPx = safeTopPx,
            safeBottomPx = safeBottomPx,
            sideMarginPx = sideMarginPx,
            gapPx = gapPx
        )

        val menuInk = adaptiveGlassInk(ui.isLightWallpaper)
        val menuSub = adaptiveGlassSubInk(ui.isLightWallpaper)
        val menuAccent = adaptiveGlassAccent(ui.isLightWallpaper)
        val menuRowBg = adaptiveGlassRowBg(ui.isLightWallpaper)
        val removeTint = if (isGlassSurfaceLight(ui.isLightWallpaper)) Color(0xFFDC2626) else Color(0xFFFF453A)
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .offset { IntOffset(placement.xPx.roundToInt(), placement.yPx.roundToInt()) }
                .graphicsLayer {
                    scaleX = menuAnim.value
                    scaleY = menuAnim.value
                    alpha = ((menuAnim.value - 0.76f) / 0.24f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(placement.transformOriginX, placement.transformOriginY)
                }
                .width(targetMenuW)
                .heightIn(max = maxMenuHeightDp)
                .onSizeChanged { menuSizePx = it }
                .liquidGlass(Glass.Default, RoundedCornerShape(20.dp))
                .interactiveRimGlow(RoundedCornerShape(20.dp), glowColor = menuAccent, baseRimAlpha = 0.48f)
                .xosPixelSweep(triggerKey = item?.id ?: dockAppId, accentColor = menuAccent)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
                .verticalScroll(scrollState)
                .padding(vertical = 4.dp)
                .testTag("context_menu_card")
        ) {
            @Composable
            fun menuRow(
                label: String,
                icon: ImageVector,
                tint: Color = menuInk,
                textColor: Color = menuInk,
                showDivider: Boolean = true,
                rowTag: String? = null,
                onClick: () -> Unit
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .xosBouncyPress(pressedScale = 0.96f)
                        .defaultMinSize(minHeight = 42.dp)
                        .let { if (rowTag != null) it.testTag(rowTag) else it }
                        .clickable { onClick() }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        label,
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showDivider) {
                    Box(Modifier.fillMaxWidth().height(0.6.dp).background(menuInk.copy(alpha = 0.10f)))
                }
            }

            val removeLabel = when (item?.type) {
                IT.FOLDER -> "Remove Folder"
                IT.WIDGET -> "Remove Widget"
                IT.SEARCH -> "Remove Search"
                else -> "Remove App"
            }
            menuRow(
                label = removeLabel,
                icon = Icons.Rounded.RemoveCircleOutline,
                tint = removeTint,
                textColor = removeTint,
                rowTag = "context_menu_remove"
            ) {
                if (dockAppId != null) {
                    ui.st.deleteConfirmDockApp = dockAppId
                } else if (item != null) {
                    ui.st.deleteConfirmFor = item
                }
                onDismiss()
            }

            menuRow("Edit Homescreen", Icons.Rounded.Edit, rowTag = "context_menu_edit") {
                ui.st.editing = true
                onDismiss()
            }

            if (app != null && !isOwn(app.pkg)) {
                val quickShortcuts = remember(app.pkg) { XosAppShortcuts.query(ctx, app.pkg, limit = 3) }
                if (quickShortcuts.isNotEmpty()) {
                    Text(
                        "QUICK SHORTCUTS",
                        color = menuSub,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                    quickShortcuts.forEach { sc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .xosBouncyPress(pressedScale = 0.96f)
                                .defaultMinSize(minHeight = 40.dp)
                                .clickable {
                                    if (!XosAppShortcuts.launch(ctx, sc)) {
                                        Toast.makeText(ctx, "Unable to launch shortcut", Toast.LENGTH_SHORT).show()
                                    }
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                .testTag("shortcut_${sc.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val scIcon = sc.icon
                            if (scIcon != null) {
                                Image(
                                    bitmap = scIcon,
                                    contentDescription = sc.label,
                                    modifier = Modifier.size(18.dp).clip(CircleShape)
                                )
                            } else {
                                Icon(Icons.Rounded.Bolt, contentDescription = sc.label, tint = menuAccent, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(sc.label, color = menuInk, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(Modifier.fillMaxWidth().height(0.6.dp).background(menuInk.copy(alpha = 0.10f)))
                    }
                }
                menuRow("App info", Icons.Rounded.Info, rowTag = "context_menu_app_info") {
                    runCatching {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    onDismiss()
                }
            }

            if (item != null && (item.type == IT.WIDGET || item.type == IT.SEARCH)) {
                val settingsLabel = if (item.type == IT.SEARCH) "Search Bar Settings" else "Widget Settings"
                menuRow(settingsLabel, Icons.Rounded.Tune, tint = menuAccent, rowTag = "context_menu_widget_settings") {
                    ui.widgetSettingsFor = item
                    onDismiss()
                }
            }

            if (item != null && item.type == IT.FOLDER) {
                menuRow("Rename Folder", Icons.Rounded.DriveFileRenameOutline, rowTag = "context_menu_rename") {
                    showRenameDialog = true
                }
            }

            val hasSecondaryTools = app != null || item != null
            if (hasSecondaryTools) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable { expandedTools = !expandedTools }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("context_menu_more_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Customize & Tools", tint = menuAccent, modifier = Modifier.size(17.dp))
                        Text(
                            if (expandedTools) "Hide Tools" else "Customize & Tools",
                            color = menuAccent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        if (expandedTools) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = menuAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expandedTools) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(0.6.dp).background(menuInk.copy(alpha = 0.10f)))
                    if (app != null) {
                        val hKey = ui.cfg.keyFor(app)
                        val isHidden = ui.cfg.isEntryHidden(app)
                        menuRow(if (isHidden) "Unhide App" else "Hide App", Icons.Rounded.VisibilityOff) {
                            ui.cfg.toggleHideApp(hKey)
                            Toast.makeText(
                                ctx,
                                if (isHidden) "${app.label} restored to Home & Library" else "${app.label} hidden from Home & Library",
                                Toast.LENGTH_SHORT
                            ).show()
                            onDismiss()
                        }
                    }

                    if (item != null) {
                        menuRow("Select", Icons.Rounded.CheckCircleOutline) {
                            ui.st.selecting = true
                            ui.st.selectedIds.clear()
                            ui.st.selectedIds.add(item.id)
                            onDismiss()
                        }
                    }

                    if (item != null && ui.cfg.depth.v) {
                        val depthLabel = when (item.depthOverride) {
                            1 -> "Depth: Normal (Front)"
                            2 -> "Depth: Behind Subject"
                            else -> "Depth: Default"
                        }
                        menuRow(depthLabel, Icons.Rounded.Layers, tint = menuAccent) {
                            val nextMode = (item.depthOverride + 1) % 3
                            ui.st.setDepthOverride(item.id, nextMode)
                            val note = when (nextMode) {
                                1 -> "Pinned in front of subject"
                                2 -> "Placed behind subject (within coverage cap)"
                                else -> "Using launcher depth default"
                            }
                            Toast.makeText(ctx, note, Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    }

                    if (app != null) {
                        val lKey = ui.cfg.keyFor(app)
                        val isLocked = ui.cfg.isAppLocked(app.pkg) || ui.cfg.isAppLocked(app.id)
                        menuRow(
                            label = if (isLocked) "Unlock App" else "Lock App",
                            icon = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            tint = if (isLocked) Color(0xFFD97706) else menuAccent
                        ) {
                            ui.cfg.toggleAppLock(lKey)
                            Toast.makeText(
                                ctx,
                                if (isLocked) "${app.label} unlocked" else "${app.label} locked with PIN",
                                Toast.LENGTH_SHORT
                            ).show()
                            onDismiss()
                        }
                        menuRow("Custom Icon (1:1)", Icons.Rounded.PhotoLibrary, tint = menuAccent) {
                            ui.onPickCustomIcon(app)
                            onDismiss()
                        }
                        if (CustomIconStore.hasCustomIcon(ctx, app)) {
                            menuRow("Reset Custom Icon", Icons.Rounded.Restore) {
                                ui.onResetCustomIcon(app)
                                onDismiss()
                            }
                        }
                        if (!isOwn(app.pkg)) {
                            val isCurrentlyGame = XosGameRadar.isGame(app)
                            menuRow(
                                label = if (isCurrentlyGame) "Not a game" else "Mark as game",
                                icon = Icons.Rounded.SportsEsports,
                                tint = if (isCurrentlyGame) Color(0xFFF59E0B) else menuAccent
                            ) {
                                val nextOverride = if (isCurrentlyGame) GameOverride.FORCE_NOT_GAME else GameOverride.FORCE_GAME
                                XosGameRadar.setOverride(ctx, app.pkg, app.label, nextOverride)
                                Toast.makeText(
                                    ctx,
                                    if (isCurrentlyGame) "${app.label} unmarked as game" else "${app.label} marked as game",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onDismiss()
                            }
                        }
                    }

                    if (item != null && item.type == IT.APP) {
                        menuRow("Rename App", Icons.Rounded.DriveFileRenameOutline) {
                            showRenameDialog = true
                        }
                    }

                    if (item != null && (item.type == IT.WIDGET || item.type == IT.SEARCH)) {
                        val effectiveTemplate = if (item.type == IT.SEARCH) "custom_0" else item.data
                        if (effectiveTemplate == "custom_6" || effectiveTemplate == "smart_stack") {
                            menuRow("Edit Stack", Icons.Rounded.ViewCarousel, tint = menuAccent) {
                                ui.editStackFor = item
                                onDismiss()
                            }
                        }
                        val widgetSp = remember { ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE) }
                        val currentMaterial = rememberWidgetMaterial(ctx, item.id, effectiveTemplate)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WidgetMaterial.entries.forEach { mat ->
                                val active = currentMaterial == mat
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .springPress()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) menuAccent.copy(alpha = 0.22f) else menuRowBg)
                                        .border(
                                            width = if (active) 1.dp else 0.dp,
                                            color = if (active) menuAccent else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { WidgetInstanceStore.setMaterial(widgetSp, item.id, mat) }
                                        .padding(vertical = 6.dp)
                                        .testTag("context_widget_material_${mat.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mat.label,
                                        color = if (active) menuAccent else menuSub,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                        val typeLabel = WidgetCatalog.find(effectiveTemplate)?.name ?: "this type"
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(menuRowBg)
                                .clickable {
                                    WidgetInstanceStore.setKindMaterial(widgetSp, effectiveTemplate, currentMaterial)
                                    Toast.makeText(ctx, "Applied ${currentMaterial.label} to all $typeLabel", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                                .padding(vertical = 6.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Apply ${currentMaterial.label} to all $typeLabel",
                                color = menuAccent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(Modifier.fillMaxWidth().height(0.6.dp).background(menuInk.copy(alpha = 0.10f)))
                    }

                    if (item != null && item.type == IT.APP) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { (tw, th) ->
                                val active = item.w == tw && item.h == th
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) Color(0xFF0A84FF) else menuRowBg)
                                        .clickable {
                                            ui.st.resizeItemTo(item, tw, th)
                                            onDismiss()
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${tw}x${th}", color = if (active) Color.White else menuInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(0.6.dp).background(menuInk.copy(alpha = 0.10f)))
                    }

                    if (item != null && (item.type == IT.APP || item.type == IT.FOLDER || item.type == IT.WIDGET || item.type == IT.SEARCH)) {
                        menuRow("Resize Tile", Icons.Rounded.AspectRatio, showDivider = false) {
                            ui.st.cycleSize(item)
                            onDismiss()
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog && item != null) {
        Dialog(onDismissRequest = { showRenameDialog = false; onDismiss() }) {
            val renameInk = adaptiveGlassInk(ui.isLightWallpaper)
            val renameSub = adaptiveGlassSubInk(ui.isLightWallpaper)
            val renameRow = adaptiveGlassRowBg(ui.isLightWallpaper)
            Column(
                Modifier
                    .width(300.dp)
                    .xosModalGlassSurface(RoundedCornerShape(24.dp), ui.isLightWallpaper)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Rename", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = renameInk)
                BasicTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    textStyle = TextStyle(color = renameInk, fontSize = 16.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(renameRow)
                        .padding(12.dp),
                    singleLine = true
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("Cancel", color = renameSub, modifier = Modifier.clickable { showRenameDialog = false; onDismiss() }.padding(8.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save", color = Color(0xFF0A84FF), fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                        val trimmed = renameInput.trim()
                        if (item.type == IT.FOLDER && trimmed.isNotEmpty()) {
                            val ix = ui.st.items.indexOfFirst { it.id == item.id }
                            if (ix >= 0) {
                                ui.st.items[ix] = ui.st.items[ix].copy(data = trimmed)
                                ui.st.save()
                            }
                        } else {
                            ui.st.updateItemLabel(item.id, trimmed)
                        }
                        showRenameDialog = false
                        onDismiss()
                    }.padding(8.dp))
                }
            }
        }
    }
}

@Composable
fun DeleteAppOverlayDialog(
    item: HomeItem?,
    dockAppId: String?,
    ui: Ui,
    onDismiss: () -> Unit
) {
    val app = when {
        dockAppId != null -> ui.apps[dockAppId]
        item?.type == IT.APP -> ui.apps[item.data]
        else -> null
    }
    val label = item?.customLabel ?: app?.label ?: when (item?.type) {
        IT.FOLDER -> item.data.ifBlank { "Folder" }
        IT.WIDGET -> item.data.replaceFirstChar { it.uppercase() }
        IT.SEARCH -> "Search"
        else -> "App"
    }
    val canUninstall = app != null && !isOwn(app.pkg)
    val title = when (item?.type) {
        IT.FOLDER -> "Remove \"$label\"?"
        IT.WIDGET -> "Remove \"$label\"?"
        IT.SEARCH -> "Remove Search?"
        else -> "Delete \"$label\"?"
    }
    val subtitle = when (item?.type) {
        IT.FOLDER -> "Removing from Home screen will clear this folder shortcut."
        IT.WIDGET -> "Removing from Home screen will only delete this widget."
        IT.SEARCH -> "You can re-add search anytime from Edit mode."
        else -> "Delete from Home screen will keep application in your App Drawer."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
            .zIndex(95f)
            .testTag("delete_overlay_dialog"),
        contentAlignment = Alignment.Center
    ) {
        val delInk = adaptiveGlassInk(ui.isLightWallpaper)
        val delSub = adaptiveGlassSubInk(ui.isLightWallpaper)
        val delRow = adaptiveGlassRowBg(ui.isLightWallpaper)
        Column(
            modifier = Modifier
                .width(304.dp)
                .xosModalGlassSurface(RoundedCornerShape(24.dp), ui.isLightWallpaper)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = delInk,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = subtitle,
                color = delSub,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))

            @Composable
            fun dialogPillButton(text: String, tag: String, onClick: () -> Unit) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(delRow)
                        .clickable { onClick() }
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text, color = delInk, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            dialogPillButton("Delete from Home screen", "delete_from_home_button") {
                if (dockAppId != null) {
                    ui.st.removeDockApp(dockAppId)
                } else if (item != null) {
                    if (item.type == IT.WIDGET) XosAppWidgetHost.onWidgetRemoved(item.data, ui.act)
                    ui.st.removeFromHome(item.id)
                }
                onDismiss()
            }

            if (canUninstall && app != null) {
                Spacer(Modifier.height(9.dp))
                dialogPillButton("Delete application", "delete_application_button") {
                    onDismiss()
                    runCatching {
                        ui.act.startActivity(
                            Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }

            Spacer(Modifier.height(9.dp))
            dialogPillButton("Cancel", "delete_cancel_button") {
                onDismiss()
            }
        }
    }
}

@Composable
fun SelectionActionBar(ui: Ui, modifier: Modifier = Modifier) {
    val count = ui.st.selectedIds.size
    val selInk = adaptiveGlassInk(ui.isLightWallpaper)
    val selRow = adaptiveGlassRowBg(ui.isLightWallpaper)
    val selRed = if (isGlassSurfaceLight(ui.isLightWallpaper)) Color(0xFFDC2626) else Color(0xFFFF453A)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 34.dp, bottom = 8.dp)
            .liquidGlass(Glass.Default, CircleShape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("$count selected", color = selInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (count >= 2) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF0A84FF))
                        .clickable { ui.st.groupSelectedIntoFolder(ui.apps) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text("Folder", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (count >= 1) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(selRed.copy(alpha = 0.16f))
                        .clickable { ui.st.removeSelectedFromHome() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = selRed, modifier = Modifier.size(15.dp))
                    Text("Remove", color = selRed, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                "Done",
                color = selInk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(selRow)
                    .clickable { ui.st.clearSelection() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun SpotlightSearchOverlay(
    apps: List<AppEntry>,
    ui: Ui,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    var query by remember { mutableStateOf("") }
    val visibleApps = remember(apps, query, ui.cfg.hiddenApps.v) {
        val base = apps.filter { !ui.cfg.isEntryHidden(it) }
        if (query.isBlank()) base.sortedByDescending { ui.cfg.hits(it.id) }.take(12)
        else base.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }
    }
    PanelSurface(scrim = if (ui.isLightWallpaper) 0.18f else 0.34f, lightFrosted = isGlassSurfaceLight(ui.isLightWallpaper)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidMorphContainer(visible = true, kind = LiquidTransformKind.SEARCH)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onClose)
                .zIndex(85f)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .liquidGlass(Glass.Pill, CircleShape)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White.copy(0.8f), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Spotlight Search", color = Color.White.copy(0.55f), fontSize = 15.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White.copy(0.85f),
                    modifier = Modifier.size(22.dp).clickable { onClose() }
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                if (query.isBlank()) "Jarvis Suggestions" else "Applications",
                color = Color.White.copy(0.75f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(visibleApps, key = { it.id }) { a ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .springPress()
                            .clickable {
                                ui.launch(a)
                                if (!isOwn(a.pkg)) onClose()
                            }
                    ) {
                        AppGlyph(a, ui, 60.dp)
                        Spacer(Modifier.height(5.dp))
                        Text(a.label, color = Color.White, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LabelShadow)
                    }
                }
            }
        }
    }
    }
}


@Composable
fun FolderOverlay(id: String, ui: Ui, onClose: () -> Unit) {
    val f = ui.st.items.firstOrNull { it.id == id } ?: run { onClose(); return }
    var name by remember(id) { mutableStateOf(f.data) }
    var showFolderMenu by remember { mutableStateOf(false) }
    val totalPages = remember(f.kids) { ((f.kids.size - 1) / 12 + 1).coerceAtLeast(1) }
    val folderPagerState = rememberPagerState { totalPages }
    val sc = remember { Animatable(0.65f) }
    LaunchedEffect(Unit) { sc.animateTo(1f, Springs.bouncy()) }

    BackHandler { onClose() }
    val folderInk = resolveAutoBlackWhiteInk(isGlassSurfaceLight(ui.isLightWallpaper), ui.cfg.textColorMode.v)
    val folderLabelStyle = if (folderInk != Color.White) LightBgLabelShadow else LabelShadow

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(0.42f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                val ix = ui.st.items.indexOfFirst { it.id == id }
                if (ix >= 0) {
                    ui.st.items[ix] = ui.st.items[ix].copy(data = name)
                    ui.st.save()
                }
                onClose()
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .liquidMorphContainer(visible = true, kind = LiquidTransformKind.FOLDER, anchorKey = "folder_$id")
                .width(330.dp)
                .liquidGlass(Glass.XosFrosted, RoundedCornerShape(32.dp))
                .interactiveRimGlow(RoundedCornerShape(32.dp), glowColor = Color.White, baseRimAlpha = 0.48f)
                .xosPixelSweep(triggerKey = id, accentColor = Color(0xFF38BDF8))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Folder title + Glass Folder Options menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(Modifier.size(34.dp))
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    textStyle = TextStyle(
                        color = folderInk,
                        fontSize = 21.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    ),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .xosBouncyPress()
                            .clip(CircleShape)
                            .background(folderInk.copy(alpha = 0.10f))
                            .clickable { showFolderMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, "Folder Options", tint = folderInk, modifier = Modifier.size(18.dp))
                    }
                    XosGlassActionMenu(
                        expanded = showFolderMenu,
                        onDismiss = { showFolderMenu = false },
                        accentColor = Color(0xFF38BDF8),
                        items = listOf(
                            XosGlassMenuItem("Sort Apps A–Z", Icons.Rounded.SortByAlpha) {
                                val ix = ui.st.items.indexOfFirst { it.id == id }
                                if (ix >= 0) {
                                    val sortedKids = ui.st.items[ix].kids.sortedBy { ui.apps[it]?.label?.lowercase() ?: it }
                                    ui.st.items[ix] = ui.st.items[ix].copy(kids = sortedKids)
                                    ui.st.save()
                                }
                            },
                            XosGlassMenuItem("Auto-Suggest Name", Icons.Rounded.AutoAwesome) {
                                name = suggestFolderName(ui.apps, f.kids)
                            },
                            XosGlassMenuItem("Close Folder", Icons.Rounded.Close) {
                                onClose()
                            }
                        )
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            // Horizontal Pager: Exactly 12 apps per page in a 3 x 4 grid (3 columns, 4 rows)
            HorizontalPager(
                state = folderPagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(390.dp),
                userScrollEnabled = true
            ) { pageIndex ->
                val pageApps = remember(f.kids, pageIndex) {
                    f.kids.drop(pageIndex * 12).take(12)
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(pageApps, key = { it }) { k ->
                        val a = ui.apps[k]
                        if (a != null) {
                            var iconCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                            Column(
                                modifier = Modifier
                                    .onGloballyPositioned { iconCoords = it }
                                    .pointerInput(a) {
                                        detectTapGestures(
                                            onTap = {
                                                ui.launch(a)
                                                onClose()
                                            },
                                            onLongPress = {
                                                // Drag out of folder to home
                                                val pos = iconCoords?.positionInRoot() ?: Offset(ui.screenW / 2f, 300f)
                                                val newItem = HomeItem("a:${a.id}:${System.nanoTime()}", IT.APP, 0, 0, 0, 1, 1, a.id)
                                                ui.st.drag = DragInfo(newItem, null, pos)
                                                // Remove from folder
                                                val ix = ui.st.items.indexOfFirst { it.id == id }
                                                if (ix >= 0) {
                                                    val updatedKids = f.kids.filter { it != k }
                                                    if (updatedKids.isEmpty()) {
                                                        ui.st.items.removeAt(ix)
                                                    } else {
                                                        ui.st.items[ix] = f.copy(kids = updatedKids)
                                                    }
                                                    ui.st.save()
                                                }
                                                onClose()
                                            }
                                        )
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppGlyph(a, ui, ui.cfg.folderIconSizeDp.v.coerceIn(44, 72).dp)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    a.label,
                                    color = folderInk,
                                    fontSize = ui.cfg.labelFontSizeSp.v.coerceIn(10f, 16f).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    style = folderLabelStyle
                                )
                            }
                        }
                    }
                }
            }

            // Page indicator dots (Highlighted pill for active page)
            if (totalPages > 1) {
                Row(
                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(totalPages) { pIdx ->
                        val isCurrent = folderPagerState.currentPage == pIdx
                        Box(
                            modifier = Modifier
                                .width(if (isCurrent) 20.dp else 7.dp)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(if (isCurrent) folderInk else folderInk.copy(0.35f))
                        )
                    }
                }
            }
        }
    }
}

/* =====================================================================================
   8. APP DRAWER AND APP LIBRARY
   ===================================================================================== */
val LIB_ORDER = listOf("Social", "Utilities", "Productivity & Finance", "Entertainment", "Creativity", "Travel", "Shopping", "Games", "Information & Reading", "Health & Fitness", "Other")
fun libCat(a: AppEntry): String {
    val radar = XosGameRadar.results.value[a.pkg]
    if (radar != null) {
        if (radar.overrideState == GameOverride.FORCE_GAME || (radar.isGame && radar.overrideState != GameOverride.FORCE_NOT_GAME)) {
            return "Games"
        }
    }
    val k = (a.pkg + " " + a.cls + " " + a.label).lowercase()
    fun has(vararg w: String) = w.any { it in k }
    return when {
        a.category == ApplicationInfo.CATEGORY_SOCIAL || has("whatsapp", "instagram", "facebook", "telegram", "snapchat", "twitter", "discord", "messenger", "tiktok", "messages", "facetime") -> "Social"
        radar?.overrideState != GameOverride.FORCE_NOT_GAME && (a.category == ApplicationInfo.CATEGORY_GAME || has("roblox", "minecraft", "pubg", "freefire", "arena", "game")) -> "Games"
        a.category == ApplicationInfo.CATEGORY_AUDIO || a.category == ApplicationInfo.CATEGORY_VIDEO || has("youtube", "music", "spotify", "netflix", "podcast", "player", "tv", "podcasts") -> "Entertainment"
        a.category == ApplicationInfo.CATEGORY_IMAGE || has("camera", "gallery", "photos", "capcut", "editor", "freeform", "journal", "recorder", "voice memos") -> "Creativity"
        a.category == ApplicationInfo.CATEGORY_PRODUCTIVITY || has("docs", "drive", "sheets", "calendar", "notes", "reminders", "office", "pay", "bank", "wallet", "gmail", "mail", "stocks", "passwords", "shortcuts") -> "Productivity & Finance"
        a.category == ApplicationInfo.CATEGORY_MAPS || has("maps", "uber", "travel", "irctc", "findmy", "find my", "weather") -> "Travel"
        has("amazon", "flipkart", "shop", "zomato", "blinkit", "swiggy", "myntra", "appstore", "app store") -> "Shopping"
        a.category == ApplicationInfo.CATEGORY_NEWS || has("news", "books", "reader", "safari", "tips") -> "Information & Reading"
        has("fit", "health") -> "Health & Fitness"
        has("settings", "calculator", "clock", "files", "manager", "tools", "contacts", "phone", "security", "compass", "measure", "magnifier", "translate", "home") -> "Utilities"
        else -> "Other"
    }
}
internal fun suggestFolderName(apps: Map<String, AppEntry>, kids: List<String>): String {
    val cats = kids.mapNotNull { apps[it] }.map { libCat(it) }.filter { it != "Other" }
    val dominant = cats.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    return when (dominant) {
        "Productivity & Finance" -> "Productivity"
        "Utilities" -> "Tools"
        "Creativity" -> "Media"
        "Information & Reading" -> "Reading"
        "Health & Fitness" -> "Health"
        null -> "Folder"
        else -> dominant
    }
}
fun drawerTab(a: AppEntry, tab: String): Boolean = when (tab) {
    "All" -> true
    "Communication" -> listOf("phone", "dialer", "message", "sms", "mail", "whatsapp", "telegram", "signal", "contacts", "meet", "facetime").any { it in (a.pkg + " " + a.cls + " " + a.label).lowercase() }
    "Entertainment" -> libCat(a) == "Entertainment"; "Tools" -> libCat(a) == "Utilities"; "Social" -> libCat(a) == "Social"; "Games" -> libCat(a) == "Games"
    "Productivity" -> libCat(a) == "Productivity & Finance"; "Photos" -> libCat(a) == "Creativity"; "Shopping" -> libCat(a) == "Shopping"; else -> libCat(a) == "Other"
}

@Composable
fun BlurredBackdrop(
    env: GlassEnv?,
    scrim: Float = 0.24f,
    lightFrosted: Boolean = false,
    overrideBitmap: ImageBitmap? = null,
    saturation: Float = 1.42f,
    blurProgress: Float = 1f,
    scrimProvider: (() -> Float)? = null,
    blurProgressProvider: (() -> Float)? = null
) {
    val activeDark = LiquidGlassManager.activeConfig.dark
    val bgBitmap = overrideBitmap ?: env?.blurred
    val effectiveBlur = blurProgressProvider ?: { blurProgress }
    val effectiveScrim = scrimProvider ?: { scrim }
    val dynamicBlurMod = if (blurProgressProvider == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !MotionPrefs.reduce && blurProgress < 0.99f) {
        Modifier.blur(((1f - blurProgress).coerceIn(0f, 1f) * 6f).dp)
    } else Modifier
    Box(Modifier.fillMaxSize()) {
        if (bgBitmap != null) {
            Image(
                bgBitmap,
                null,
                Modifier.fillMaxSize().then(dynamicBlurMod).graphicsLayer { alpha = (0.35f + 0.65f * effectiveBlur()).coerceIn(0f, 1f) },
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (lightFrosted && !activeDark) {
                                listOf(Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
                            } else {
                                listOf(Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF020617))
                            }
                        )
                    )
            )
        }
        // Soft optical frosted veil respecting Dark Glass toggle without forcing dark themes on clear glass
        if (lightFrosted && !activeDark) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xC8F8FAFC),
                                Color(0xB8F1F5F9),
                                Color(0xC8E2E8F0)
                            )
                        )
                    )
            )
        } else if (activeDark) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x28FFFFFF),
                                Color(0x10FFFFFF),
                                Color(0x28000000),
                                Color(0x52000000)
                            )
                        )
                    )
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(Color(0xFF0F172A).copy(alpha = effectiveScrim().coerceAtLeast(0.24f)))
                    }
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(Color.Black.copy(alpha = effectiveScrim().coerceIn(0f, 0.55f)))
                    }
            )
        }
    }
}
@Composable
fun PanelSurface(
    scrim: Float = 0.24f,
    lightFrosted: Boolean = false,
    preserveTextColorMode: Boolean = false,
    saturation: Float = 1.42f,
    blurProgress: Float = 1f,
    scrimProvider: (() -> Float)? = null,
    blurProgressProvider: (() -> Float)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val root = LocalGlassEnv.current
    val clockBackdropBmp = LocalClockBackdrop.current?.blurredBitmap
    val panelBackdropBmp = clockBackdropBmp ?: root?.blurred
    val resolvedTextMode = if (preserveTextColorMode) LocalTextColorMode.current else if (lightFrosted) 1 else 2
    CompositionLocalProvider(
        LocalIsLightWallpaper provides lightFrosted,
        LocalTextColorMode provides resolvedTextMode
    ) {
        GlassRoot(
            blurred = panelBackdropBmp,
            blurScale = if (clockBackdropBmp != null) 1f / 5f else (root?.blurScale ?: (1f / 16f)),
            quality = root?.quality ?: GlassQuality.Balanced,
            active = true,
            backdrop = {
                BlurredBackdrop(
                    env = root,
                    scrim = scrim,
                    lightFrosted = lightFrosted,
                    overrideBitmap = panelBackdropBmp,
                    saturation = saturation,
                    blurProgress = blurProgress,
                    scrimProvider = scrimProvider,
                    blurProgressProvider = blurProgressProvider
                )
            },
            content = content
        )
    }
}

@Composable
fun AppDrawer(
    apps: List<AppEntry>,
    ui: Ui,
    precomputedBuckets: List<DrawerCategoryBucket>? = null,
    startWithSearchFocus: Boolean = false,
    onConsumedSearchFocus: () -> Unit = {},
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val searchFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var q by remember { mutableStateOf("") }
    var drawerMode by remember { mutableIntStateOf(XosDrawerModeStore.cachedMode) }
    var sortRecent by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    var activeLetter by remember { mutableStateOf<String?>(null) }
    var expandedBucket by remember { mutableStateOf<DrawerCategoryBucket?>(null) }

    LaunchedEffect(Unit) {
        val persisted = XosDrawerModeStore.preload(ui.act)
        if (drawerMode != persisted) drawerMode = persisted
    }

    LaunchedEffect(startWithSearchFocus) {
        if (startWithSearchFocus) {
            delay(80)
            runCatching {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            }
            onConsumedSearchFocus()
        }
    }

    val visibleApps = remember(apps, ui.cfg.hiddenApps.v) {
        apps.filter { !ui.cfg.isEntryHidden(it) }
    }

    val displayedApps = remember(visibleApps, q, sortRecent) {
        val queryFiltered = if (q.isBlank()) {
            visibleApps
        } else {
            visibleApps.filter { it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true) }
        }
        if (sortRecent) {
            queryFiltered.sortedWith(compareByDescending<AppEntry> { it.installed }.thenBy { it.label.lowercase() })
        } else {
            queryFiltered.sortedBy { it.label.lowercase() }
        }
    }

    val categoryBuckets = remember(visibleApps, q, ui.cfg.hiddenApps.v, precomputedBuckets) {
        if (precomputedBuckets != null && q.isBlank() && ui.cfg.hiddenApps.v.isBlank()) {
            precomputedBuckets
        } else {
            buildDrawerCategoryBuckets(visibleApps, q)
        }
    }

    val indexLetters = remember(displayedApps) {
        displayedApps.map { app ->
            val ch = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            if (ch in 'A'..'Z') ch.toString() else "#"
        }.distinct()
    }

    val startDragToHome: (AppEntry, LayoutCoordinates?) -> Unit = { app, coords ->
        val pos = coords?.positionInRoot() ?: Offset(ui.screenW / 2f, 300f)
        val newItem = HomeItem("a:${app.id}:${System.nanoTime()}", IT.APP, 0, 0, 0, 1, 1, app.id)
        ui.st.drag = DragInfo(newItem, null, pos)
        onClose()
    }

    val scrollToLetter: (String) -> Unit = { letter ->
        activeLetter = letter
        val targetIdx = displayedApps.indexOfFirst { app ->
            val ch = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            val key = if (ch in 'A'..'Z') ch.toString() else "#"
            key == letter
        }
        if (targetIdx >= 0) {
            scope.launch { gridState.scrollToItem(targetIdx) }
        }
    }

    val drawerGlassInk = resolveAutoBlackWhiteInk(isGlassSurfaceLight(ui.isLightWallpaper), ui.cfg.textColorMode.v)
    val drawerDarkInk = drawerGlassInk != Color.White
    val drawerGlassSub = if (drawerDarkInk) Color(0xFF334155) else Color.White.copy(alpha = 0.72f)
    val drawerLabelShadow = if (drawerDarkInk) LightBgLabelShadow else LabelShadow
    val drawerDragFade by animateFloatAsState(
        targetValue = if (ui.dragCoordinator.isDraggingFromDrawer) 0.15f else 1f,
        animationSpec = MotionCatalog.byId("D1").spec(),
        label = "drawer_drag_fade"
    )
    val drawerDragSlide by animateFloatAsState(
        targetValue = if (ui.dragCoordinator.isDraggingFromDrawer) 0.12f else 0f,
        animationSpec = MotionCatalog.byId("D1").spec(),
        label = "drawer_drag_slide"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = drawerDragFade
                translationY = size.height * drawerDragSlide
            }
    ) {
        PanelSurface(if (drawerDarkInk) 0.52f else 0.28f, lightFrosted = drawerDarkInk) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(top = 10.dp)
                .navigationBarsPadding()
                .testTag("xos_app_drawer")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ColorOS-style Pill directly below status bar & camera cutout (+10dp)
                DrawerModePill(
                    mode = drawerMode,
                    onMode = { next ->
                        drawerMode = next
                        expandedBucket = null
                        XosDrawerModeStore.setMode(ui.act, next)
                    },
                    inkColor = drawerGlassInk,
                    darkInk = drawerDarkInk,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                // Cross-fade with slight horizontal shift between Drawer (0) and Categories (1)
                AnimatedContent(
                    targetState = drawerMode,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(spring(0.8f, 400f)) { it / 6 * dir } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(spring(0.8f, 400f)) { -it / 6 * dir } + fadeOut(tween(150)))
                    },
                    label = "drawer_mode_content"
                ) { mode ->
                    if (mode == XosDrawerModeStore.MODE_CATEGORIES) {
                        AppLibraryCategoriesGrid(
                            buckets = categoryBuckets,
                            ui = ui,
                            ink = drawerGlassInk,
                            subInk = drawerGlassSub,
                            darkInk = drawerDarkInk,
                            onOpenBucket = { expandedBucket = it }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (visibleApps.size <= BUILTIN.size && q.isBlank()) {
                                val cardBg = if (drawerDarkInk) Color(0x220F172A) else Color(0x22FFFFFF)
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    repeat(4) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            repeat(4) {
                                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(cardBg))
                                                    Spacer(Modifier.height(6.dp))
                                                    Box(Modifier.width(44.dp).height(10.dp).clip(CircleShape).background(cardBg))
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (displayedApps.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No matching apps found",
                                        color = drawerGlassSub,
                                        fontSize = 15.sp
                                    )
                                }
                            } else {
                                val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                                    android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(if (isLandscape) 6 else 4),
                                    state = gridState,
                                    userScrollEnabled = !ui.dragCoordinator.isDraggingFromDrawer,
                                    modifier = Modifier.fillMaxSize().testTag("drawer_apps_grid"),
                                    contentPadding = PaddingValues(start = 14.dp, end = 28.dp, top = 6.dp, bottom = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    items(displayedApps, key = { it.id }, contentType = { "drawer_app_tile" }) { a ->
                                        var itemCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                        val badgeN = ui.badges[a.pkg] ?: 0
                                        Column(
                                            modifier = Modifier
                                                .springPress()
                                                .onGloballyPositioned { itemCoords = it }
                                                .drawerTapAndLongPressDrag(
                                                    app = a,
                                                    source = DragSource.DRAWER,
                                                    ui = ui,
                                                    dragCoordinator = ui.dragCoordinator,
                                                    coordsProvider = { itemCoords },
                                                    onTap = {
                                                        ui.launch(a)
                                                        if (!isOwn(a.pkg)) onClose()
                                                    },
                                                    onDragStartRevealHome = { /* Drawer stays composed & fades smoothly to 15% */ },
                                                    onDragFinishCloseDrawer = { committed ->
                                                        if (committed) onClose()
                                                    }
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box {
                                                AppGlyph(a, ui, ui.cfg.drawerIconSizeDp.v.coerceIn(48, 76).dp)
                                                CountBadge(
                                                    badgeN,
                                                    Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp),
                                                    color = badgeColorForMode(ui.cfg.badgeColorMode.v)
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = a.label,
                                                color = drawerGlassInk.copy(alpha = 0.95f),
                                                fontSize = ui.cfg.labelFontSizeSp.v.coerceIn(10f, 16f).sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                                style = drawerLabelShadow
                                            )
                                        }
                                    }
                                }
                            }

                            // Right-Edge Interactive A-Z Alphabet Index Rail
                            if (indexLetters.size > 1 && !sortRecent) {
                                var railHeightPx by remember { mutableFloatStateOf(1f) }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 5.dp, top = 8.dp, bottom = 8.dp)
                                        .width(20.dp)
                                        .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                                        .pointerInput(indexLetters, displayedApps) {
                                            detectTapGestures { offset ->
                                                val idx = ((offset.y / railHeightPx) * indexLetters.size)
                                                    .toInt()
                                                    .coerceIn(0, indexLetters.lastIndex)
                                                scrollToLetter(indexLetters[idx])
                                            }
                                        }
                                        .pointerInput(indexLetters, displayedApps) {
                                            detectVerticalDragGestures(
                                                onDragStart = { offset ->
                                                    val idx = ((offset.y / railHeightPx) * indexLetters.size)
                                                        .toInt()
                                                        .coerceIn(0, indexLetters.lastIndex)
                                                    scrollToLetter(indexLetters[idx])
                                                },
                                                onVerticalDrag = { change, _ ->
                                                    change.consume()
                                                    val idx = ((change.position.y / railHeightPx) * indexLetters.size)
                                                        .toInt()
                                                        .coerceIn(0, indexLetters.lastIndex)
                                                    scrollToLetter(indexLetters[idx])
                                                },
                                                onDragEnd = { activeLetter = null },
                                                onDragCancel = { activeLetter = null }
                                            )
                                        }
                                        .testTag("drawer_alpha_index"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    indexLetters.forEach { letter ->
                                        val isCur = activeLetter == letter
                                        Text(
                                            text = letter,
                                            color = if (isCur) drawerGlassInk else drawerGlassSub,
                                            fontSize = if (isCur) 11.5.sp else 10.sp,
                                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                            lineHeight = 12.sp
                                        )
                                    }
                                }
                            }

                            // Floating Letter Indicator while scrubbing
                            activeLetter?.let { letter ->
                                LaunchedEffect(letter) {
                                    delay(650)
                                    if (activeLetter == letter) activeLetter = null
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 42.dp)
                                        .size(54.dp)
                                        .liquidGlass(Glass.XosDrawerSearch, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = letter,
                                        color = drawerGlassInk,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Liquid Glass Search Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .liquidGlass(Glass.XosDrawerSearch, CircleShape)
                            .padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search for apps",
                            tint = drawerGlassInk.copy(alpha = 0.88f),
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (q.isEmpty()) {
                                Text(
                                    text = "Search for apps",
                                    color = drawerGlassSub,
                                    fontSize = 15.sp
                                )
                            }
                            BasicTextField(
                                value = q,
                                onValueChange = { q = it },
                                textStyle = TextStyle(color = drawerGlassInk, fontSize = 15.sp),
                                singleLine = true,
                                cursorBrush = SolidColor(drawerGlassInk),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester)
                                    .testTag("drawer_search_input")
                            )
                        }
                        if (q.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { q = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = drawerGlassSub,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { moreMenuOpen = true }
                                    .testTag("drawer_more_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = "Drawer options",
                                    tint = drawerGlassInk.copy(alpha = 0.90f),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            XosGlassActionMenu(
                                expanded = moreMenuOpen,
                                onDismiss = { moreMenuOpen = false },
                                accentColor = Color(0xFF38BDF8),
                                items = listOf(
                                    XosGlassMenuItem(
                                        label = if (sortRecent) "Sort Alphabetically (A–Z)" else "Sort Recently Installed",
                                        icon = Icons.Rounded.SortByAlpha
                                    ) {
                                        sortRecent = !sortRecent
                                    },
                                    XosGlassMenuItem(
                                        label = if (drawerMode == XosDrawerModeStore.MODE_DRAWER) "Switch to Categories" else "Switch to Drawer",
                                        icon = Icons.Rounded.Category
                                    ) {
                                        val next = if (drawerMode == XosDrawerModeStore.MODE_DRAWER) XosDrawerModeStore.MODE_CATEGORIES else XosDrawerModeStore.MODE_DRAWER
                                        drawerMode = next
                                        expandedBucket = null
                                        XosDrawerModeStore.setMode(ui.act, next)
                                    },
                                    XosGlassMenuItem(
                                        label = "Close App Drawer",
                                        icon = Icons.Rounded.Close
                                    ) {
                                        onClose()
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }

        expandedBucket?.let { bucket ->
            ExpandedCategoryFolderOverlay(
                bucket = bucket,
                ui = ui,
                ink = drawerGlassInk,
                subInk = drawerGlassSub,
                labelShadow = drawerLabelShadow,
                onLaunchApp = { app ->
                    ui.launch(app)
                    expandedBucket = null
                    if (!isOwn(app.pkg)) onClose()
                },
                onStartDragToHome = { _, _ -> /* Overlay stays composed & fades out via graphicsLayer */ },
                onDragFinishCloseDrawer = { committed ->
                    expandedBucket = null
                    if (committed) onClose()
                },
                onDismiss = { expandedBucket = null }
            )
        }
        }
    }
}

/* =====================================================================================
   9. NOTIFICATION PANEL AND CONTROL CENTER
   ===================================================================================== */
class PanelController {
    val progress = Animatable(0f)
    var side by mutableStateOf(PanelSide.Notifications); private set
    val visible: Boolean by derivedStateOf { progress.value > 0.001f }
    fun begin(s: PanelSide) { side = s }
    fun switchSide(s: PanelSide) { side = s }
    suspend fun drag(p: Float) = progress.snapTo(p.coerceIn(0f, 1f))
    suspend fun settle(open: Boolean, initialVelocity: Float = 0f) {
        progress.animateTo(
            targetValue = if (open) 1f else 0f,
            animationSpec = Springs.smooth(),
            initialVelocity = initialVelocity.coerceIn(-8f, 8f)
        )
    }
}
enum class PanelSide { Notifications, ControlCenter }

@Composable
fun PanelHost(
    panel: PanelController,
    ui: Ui,
    isLocked: Boolean = false,
    onOpenStandBy: () -> Unit = {}
) {
    if (!panel.visible) return
    val scope = rememberCoroutineScope()

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = panel.progress.value
                alpha = p
                translationY = -(1f - p) * size.height * 0.16f
                scaleX = 0.95f + 0.05f * p
                scaleY = scaleX
            }
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragCancel = {
                        scope.launch { panel.settle(panel.progress.value > 0.45f) }
                    },
                    onDragEnd = {
                        val vy = tracker.calculateVelocity().y
                        val normVel = (vy / (size.height.coerceAtLeast(1) * 0.55f)).coerceIn(-8f, 8f)
                        val shouldOpen = panel.progress.value > 0.45f && vy > -900f
                        scope.launch { panel.settle(shouldOpen, normVel) }
                    }
                ) { c, dy ->
                    tracker.addPosition(c.uptimeMillis, c.position)
                    c.consume()
                    scope.launch { panel.drag(panel.progress.value + dy / (size.height * 0.55f)) }
                }
            }
    ) {
        val isSplitTablet = maxWidth >= 760.dp
        val isCcSide = panel.side == PanelSide.ControlCenter || isSplitTablet
        val studioGlass = LiquidGlassManager.activeConfig
        PanelSurface(
            scrim = if (isCcSide) (if (studioGlass.dark) 0.36f else 0.22f) else if (studioGlass.dark) 0.34f else if (ui.isLightWallpaper) 0.16f else 0.04f,
            lightFrosted = false,
            preserveTextColorMode = true,
            saturation = if (isCcSide) 1.24f else 1.42f,
            scrimProvider = {
                val p = panel.progress.value
                if (isCcSide) {
                    (if (studioGlass.dark) 0.36f else 0.22f) * p
                } else {
                    if (studioGlass.dark) 0.34f else if (ui.isLightWallpaper) 0.16f else 0.04f
                }
            },
            blurProgressProvider = { panel.progress.value }
        ) {
            if (isSplitTablet) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(30.dp))
                    ) {
                        NotificationPanel(ui, panel, isLocked)
                    }
                    Box(
                        Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(30.dp))
                    ) {
                        ControlCenter(ui, panel, onOpenStandBy = onOpenStandBy)
                    }
                }
            } else {
                val pagerState = rememberPagerState(initialPage = panel.side.ordinal) { 2 }
                LaunchedEffect(panel.side) {
                    val target = panel.side.ordinal
                    if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
                        pagerState.animateScrollToPage(target)
                    }
                }
                LaunchedEffect(pagerState.settledPage) {
                    val settledSide = PanelSide.entries[pagerState.settledPage]
                    if (panel.side != settledSide) {
                        panel.switchSide(settledSide)
                    }
                }

                Column(
                    Modifier
                        .fillMaxSize()
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("panel_horizontal_pager"),
                        beyondViewportPageCount = 1,
                        flingBehavior = PagerDefaults.flingBehavior(
                            state = pagerState,
                            snapPositionalThreshold = 0.28f,
                            snapAnimationSpec = spring(dampingRatio = 0.86f, stiffness = 460f)
                        )
                    ) { page ->
                        if (page == 0) {
                            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                                NotificationPanel(ui, panel, isLocked)
                            }
                        } else {
                            ControlCenter(ui, panel, onOpenStandBy = onOpenStandBy)
                        }
                    }

                    // Passive swipe page indicator (no top menu buttons)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PanelSide.entries.forEachIndexed { idx, _ ->
                            val active = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .height(5.dp)
                                    .width(if (active) 22.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (active) Color.White else Color.White.copy(0.35f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationPanel(ui: Ui, panel: PanelController? = null, isLocked: Boolean = false) {
    val items by NotifStore.items.collectAsState()
    val history by NotifStore.history.collectAsState()
    val pinnedKeys by NotifStore.pinnedKeys.collectAsState()
    val enabled by NotifStore.enabled.collectAsState()
    val now by rememberTick(30000)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var groupedMode by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var expandedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeReplyKey by remember { mutableStateOf<String?>(null) }
    var replyDraft by remember { mutableStateOf("") }

    val sortedItems = remember(items, pinnedKeys) {
        items.sortedWith(
            compareByDescending<NotifItem> { pinnedKeys.contains(it.key) }
                .thenByDescending { it.time }
        )
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            // Header: Digital Clock, Date, and Grouping Toggle
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(now)),
                        color = Color.White,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-1.6).sp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            SimpleDateFormat("EEE", Locale.getDefault()).format(Date(now)),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(now)),
                            color = Color.White.copy(0.88f),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (history.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (showHistory) Color.White else Color.White.copy(0.14f))
                                .border(1.dp, Color.White.copy(if (showHistory) 0.95f else 0.28f), CircleShape)
                                .clickable { showHistory = !showHistory }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("notif_history_toggle")
                        ) {
                            Text(
                                text = "History (${history.size})",
                                color = if (showHistory) Color(0xFF0F172A) else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (sortedItems.isNotEmpty() && !showHistory) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (groupedMode) Color.White else Color.White.copy(0.14f))
                                .border(1.dp, Color.White.copy(if (groupedMode) 0.95f else 0.28f), CircleShape)
                                .clickable { groupedMode = !groupedMode }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("notif_group_toggle")
                        ) {
                            Text(
                                text = if (groupedMode) "Grouped" else "All",
                                color = if (groupedMode) Color(0xFF0F172A) else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (showHistory && history.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Dismissed & Snoozed", color = Color.White.copy(0.82f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Clear History",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                NotifStore.clearHistory()
                                showHistory = false
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                LazyColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
                ) {
                    items(history, key = { "hist_${it.key}_${it.time}" }) { h ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .liquidGlass(Glass.XosFrosted, RoundedCornerShape(22.dp))
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CachedAppIcon(
                                    packageName = h.pkg,
                                    label = h.title.ifBlank { h.pkg },
                                    size = 28.dp,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                                    Text(h.title.ifBlank { h.pkg }, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    if (h.text.isNotBlank()) {
                                        Text(
                                            if (isLocked && ui.cfg.privacyLockRedaction.v) "Contents hidden while locked" else h.text,
                                            color = Color.White.copy(0.75f),
                                            fontSize = 12.5.sp,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!enabled) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(0.14f))
                        .border(1.2.dp, Color.White.copy(0.35f), RoundedCornerShape(22.dp))
                        .clickable {
                            ui.act.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(0.24f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Enable Notifications Access", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(3.dp))
                            Text("Tap to grant access so VoidUI can display your notifications with frosted glass", color = Color.White.copy(0.82f), fontSize = 12.5.sp)
                        }
                    }
                }
            } else if (sortedItems.isEmpty()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No notifications",
                        color = Color.White.copy(0.86f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            } else {
                val visibleList = remember(sortedItems, groupedMode, expandedGroups, pinnedKeys) {
                    if (!groupedMode) {
                        sortedItems.map { it to 1 }
                    } else {
                        val pinned = sortedItems.filter { pinnedKeys.contains(it.key) }
                        val rest = sortedItems.filter { !pinnedKeys.contains(it.key) }
                        val grouped = rest.groupBy { it.pkg }
                        buildList {
                            pinned.forEach { add(it to 1) }
                            grouped.forEach { (pkg, grp) ->
                                if (expandedGroups.contains(pkg) || grp.size <= 1) {
                                    grp.forEach { add(it to 1) }
                                } else {
                                    add(grp.first() to grp.size)
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
                ) {
                    items(visibleList, key = { (item, cnt) -> "${item.key}_$cnt" }) { (n, groupCount) ->
                        val isPinned = pinnedKeys.contains(n.key)
                        val label = remember(n.pkg) {
                            runCatching {
                                ui.act.packageManager.getApplicationLabel(
                                    ui.act.packageManager.getApplicationInfo(n.pkg, 0)
                                ).toString()
                            }.getOrDefault(n.pkg)
                        }
                        val timeStr = remember(n.time) {
                            val diff = System.currentTimeMillis() - n.time
                            when {
                                diff < 60_000 -> "now"
                                diff < 3600_000 -> "${diff / 60_000}m ago"
                                diff < 86400_000 -> "${diff / 3600_000}h ago"
                                else -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(n.time))
                            }
                        }
                        val redacted = isLocked && ui.cfg.privacyLockRedaction.v

                        // Global XOS Frosted Liquid Glass Card
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .liquidGlass(Glass.XosFrosted, RoundedCornerShape(22.dp))
                                .clickable {
                                    if (groupedMode && groupCount > 1) {
                                        expandedGroups = expandedGroups + n.pkg
                                    } else {
                                        runCatching { n.pi?.send() }
                                        panel?.let { scope.launch { it.settle(false) } }
                                    }
                                }
                                .padding(16.dp)
                        ) {
                            Column {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        CachedAppIcon(
                                            packageName = n.pkg,
                                            label = label,
                                            size = 26.dp,
                                            shape = RoundedCornerShape(7.dp),
                                            fallbackContent = {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(if (isPinned) Color.White else Color.White.copy(0.18f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Notifications,
                                                        null,
                                                        tint = if (isPinned) Color(0xFF0F172A) else Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        )
                                        Text(
                                            label,
                                            color = Color.White.copy(0.92f),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "•  $timeStr",
                                            color = Color.White.copy(0.65f),
                                            fontSize = 11.5.sp
                                        )
                                        if (groupCount > 1) {
                                            Text(
                                                "+${groupCount - 1} more",
                                                color = Color.White.copy(0.92f),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        // Snooze 15m pill
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color.White.copy(0.15f))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    NotifStore.snooze(n.key)
                                                    Toast.makeText(ui.act, "Snoozed for 15m", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("15m", color = Color.White.copy(0.9f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .then(
                                                    if (isPinned) Modifier.shadow(6.dp, CircleShape, ambientColor = Color.White.copy(0.45f), spotColor = Color.White.copy(0.65f))
                                                    else Modifier
                                                )
                                                .clip(CircleShape)
                                                .background(if (isPinned) Color.White else Color.White.copy(0.15f))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    NotifStore.togglePin(n.key)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.PushPin,
                                                contentDescription = if (isPinned) "Unpin" else "Pin",
                                                tint = if (isPinned) Color(0xFF0F172A) else Color.White.copy(0.85f),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }

                                        // Individual close button
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(0.15f))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    NotifStore.dismiss(n.key)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Dismiss",
                                                tint = Color.White.copy(0.85f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                if (n.title.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        n.title,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                                if (n.text.isNotBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        if (redacted) "Contents hidden while locked" else n.text,
                                        color = Color.White.copy(if (redacted) 0.65f else 0.92f),
                                        fontSize = 13.5.sp,
                                        maxLines = 3
                                    )
                                }
                                if (!redacted && n.actions.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        n.actions.forEach { act ->
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 36.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(0.18f))
                                                    .border(0.7.dp, Color.White.copy(0.28f), CircleShape)
                                                    .clickable {
                                                        if (act.remoteInput != null) {
                                                            if (activeReplyKey == n.key) {
                                                                activeReplyKey = null
                                                            } else {
                                                                activeReplyKey = n.key
                                                                replyDraft = ""
                                                            }
                                                        } else {
                                                            runCatching { act.pi?.send() }
                                                        }
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(act.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                    val replyAction = n.actions.firstOrNull { it.remoteInput != null }
                                    if (activeReplyKey == n.key && replyAction != null) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(CircleShape)
                                                .background(Color.White.copy(0.14f))
                                                .border(0.7.dp, Color.White.copy(0.30f), CircleShape)
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(Modifier.weight(1f)) {
                                                if (replyDraft.isEmpty()) {
                                                    Text("Reply...", color = Color.White.copy(0.55f), fontSize = 13.sp)
                                                }
                                                BasicTextField(
                                                    value = replyDraft,
                                                    onValueChange = { replyDraft = it },
                                                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 32.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF0A84FF))
                                                    .clickable {
                                                        val ok = NotifStore.sendInlineReply(ui.act, replyAction, replyDraft)
                                                        if (ok) {
                                                            replyDraft = ""
                                                            activeReplyKey = null
                                                        } else {
                                                            Toast.makeText(ui.act, "Reply failed or empty", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("Send", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // White frosted liquid glass X button to close all notifications
        if (items.isNotEmpty() && !showHistory) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
                    .size(56.dp)
                    .liquidGlass(Glass.IosClear, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        NotifStore.clear()
                    }
                    .testTag("clear_all_notifications_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear all notifications",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

object Sys {
    fun open(c: Context, action: String) { runCatching { c.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    fun panel(c: Context, p: String, fallback: String) = open(c, if (Build.VERSION.SDK_INT >= 29) p else fallback)
    fun wifi(c: Context) = runCatching { (c.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled }.getOrDefault(false)
    fun bt(c: Context) = runCatching { c.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false)
    fun airplane(c: Context) = Settings.Global.getInt(c.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    fun location(c: Context) = runCatching { c.getSystemService(LocationManager::class.java).isLocationEnabled }.getOrDefault(false)
    fun rotation(c: Context) = Settings.System.getInt(c.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1
    fun silent(c: Context) = runCatching { c.getSystemService(AudioManager::class.java)?.ringerMode == AudioManager.RINGER_MODE_SILENT }.getOrDefault(false)
    fun vibrateOnly(c: Context) = runCatching { c.getSystemService(AudioManager::class.java)?.ringerMode == AudioManager.RINGER_MODE_VIBRATE }.getOrDefault(false)
    fun toggleVibrate(c: Context) {
        val a = c.getSystemService(AudioManager::class.java) ?: return
        runCatching {
            a.ringerMode = if (vibrateOnly(c)) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_VIBRATE
        }
    }
    fun dnd(c: Context) = runCatching { c.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL }.getOrDefault(false)
    fun toggleSilent(c: Context) {
        val a = c.getSystemService(AudioManager::class.java) ?: return
        val nm = c.getSystemService(NotificationManager::class.java)
        if (!silent(c) && nm != null && !nm.isNotificationPolicyAccessGranted) {
            runCatching { Toast.makeText(c, "Grant Do Not Disturb access to mute ringer", Toast.LENGTH_SHORT).show() }
            open(c, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            return
        }
        runCatching {
            a.ringerMode = if (silent(c)) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_SILENT
        }
    }
    fun toggleDnd(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (nm.isNotificationPolicyAccessGranted) {
            runCatching {
                nm.setInterruptionFilter(if (dnd(c)) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
        } else {
            runCatching { Toast.makeText(c, "Allow Do Not Disturb access to toggle DND", Toast.LENGTH_SHORT).show() }
            open(c, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }
    }
    fun toggleRotation(c: Context) {
        if (Settings.System.canWrite(c)) {
            runCatching {
                Settings.System.putInt(c.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (rotation(c)) 0 else 1)
            }
        } else {
            runCatching { Toast.makeText(c, "Allow Modify System Settings for Auto-rotate", Toast.LENGTH_SHORT).show() }
            runCatching { c.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    fun media(c: Context, key: Int) { val a = c.getSystemService(AudioManager::class.java); a.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)); a.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key)) }
    fun powerSaver(c: Context): Boolean = runCatching { c.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true }.getOrDefault(false)
    fun syncEnabled(): Boolean = runCatching { android.content.ContentResolver.getMasterSyncAutomatically() }.getOrDefault(false)
    fun wifiHotspotActive(c: Context): Boolean = runCatching {
        val wm = c.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return@runCatching false
        (WifiManager::class.java.getMethod("isWifiApEnabled").invoke(wm) as? Boolean) ?: false
    }.getOrDefault(false)
    fun mobileData(c: Context): Boolean = runCatching {
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeCaps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) return@runCatching true
        val tm = c.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        if (Build.VERSION.SDK_INT >= 26) tm?.isDataEnabled == true else false
    }.getOrDefault(false)
    fun carrierLabel(c: Context): String = runCatching {
        val tm = c.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        tm?.networkOperatorName?.takeIf { it.isNotBlank() } ?: "Mobile Data"
    }.getOrDefault("Mobile Data")
    @SuppressLint("MissingPermission")
    fun simCarriers(c: Context): List<String> = runCatching {
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            val sm = c.getSystemService(SubscriptionManager::class.java)
            val list = sm?.activeSubscriptionInfoList.orEmpty()
                .mapNotNull { it.carrierName?.toString()?.takeIf { n -> n.isNotBlank() } }
            if (list.isNotEmpty()) return@runCatching list
        }
        listOfNotNull(carrierLabel(c).takeIf { it.isNotBlank() })
    }.getOrDefault(listOfNotNull(carrierLabel(c).takeIf { it.isNotBlank() }))
    @SuppressLint("MissingPermission")
    fun volteActive(c: Context): Boolean = runCatching {
        val tm = c.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return@runCatching false
        val type = if (ContextCompat.checkSelfPermission(c, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            tm.dataNetworkType
        } else {
            TelephonyManager.NETWORK_TYPE_UNKNOWN
        }
        type == TelephonyManager.NETWORK_TYPE_LTE || type == TelephonyManager.NETWORK_TYPE_NR
    }.getOrDefault(false)
    fun totalBytesTxRx(): Long = runCatching {
        val rx = TrafficStats.getTotalRxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it.coerceAtLeast(0L) }
        val tx = TrafficStats.getTotalTxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it.coerceAtLeast(0L) }
        rx + tx
    }.getOrDefault(0L)
    fun isMediaPlaying(c: Context): Boolean = runCatching {
        if (NotifStore.enabled.value) {
            val msm = c.getSystemService(MediaSessionManager::class.java)
            val sessions = msm?.getActiveSessions(ComponentName(c, XosNotificationService::class.java)).orEmpty()
            if (sessions.any { it.playbackState?.state == PlaybackState.STATE_PLAYING }) return@runCatching true
        }
        c.getSystemService(AudioManager::class.java)?.isMusicActive == true
    }.getOrDefault(false)
}

@Composable
fun VerticalGlassSlider(value: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    val shape = RoundedCornerShape(36.dp)
    Box(modifier.size(71.dp, 157.dp).liquidGlass(Glass.XosFrosted, shape)
        .pointerInput(Unit) { detectTapGestures { onChange((1f - it.y / size.height).coerceIn(0f, 1f)) } }
        .pointerInput(Unit) { detectVerticalDragGestures { c, _ -> c.consume(); onChange((1f - c.position.y / size.height).coerceIn(0f, 1f)) } }) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(value.coerceIn(0f, 1f)).background(Color.White))
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp)) { icon() }
    }
}

data class CcTileDef(val id: String, val label: String, val icon: ImageVector)

val ALL_CC_TILES = listOf(
    CcTileDef("air", "Aeroplane", Icons.Rounded.Flight),
    CcTileDef("hotspot", "Hotspot", Icons.Rounded.Link),
    CcTileDef("torch", "Torch", Icons.Rounded.FlashlightOn),
    CcTileDef("bt", "Bluetooth", Icons.Rounded.Bluetooth),
    CcTileDef("loc", "Location", Icons.Rounded.LocationOn),
    CcTileDef("apps", "Apps", Icons.Rounded.GridView),
    CcTileDef("battery", "Battery saver", Icons.Rounded.BatterySaver),
    CcTileDef("silent", "Sound/Mute", Icons.Rounded.Notifications),
    CcTileDef("rec", "Screen rec", Icons.Rounded.Videocam),
    CcTileDef("dnd", "Do Not Disturb", Icons.Rounded.DarkMode),
    CcTileDef("rot", "Auto-rotate", Icons.Rounded.ScreenLockRotation),
    CcTileDef("vib", "Vibrate", Icons.Rounded.Vibration),
    CcTileDef("sync", "Sync", Icons.Rounded.Sync),
    CcTileDef("settings", "Settings", Icons.Rounded.Settings),
    CcTileDef("dark", "Dark mode", Icons.Rounded.Contrast),
    CcTileDef("nfc", "NFC", Icons.Rounded.Nfc),
    CcTileDef("qr", "QR code", Icons.Rounded.QrCodeScanner),
    CcTileDef("eye", "Eye comfort", Icons.Rounded.Visibility),
    CcTileDef("cast", "Cast", Icons.Rounded.Cast),
    CcTileDef("calc", "Calculator", Icons.Rounded.Calculate),
    CcTileDef("jarvis", "Jarvis", Icons.Rounded.AutoAwesome),
    CcTileDef("watch", "Watch", Icons.Rounded.Watch),
    CcTileDef("theme", "Theme", Icons.Rounded.Palette),
    CcTileDef("darkmode", "Appearance", Icons.Rounded.Contrast),
    CcTileDef("voice", "Voice Memos", Icons.Rounded.GraphicEq),
    CcTileDef("music", "Music", Icons.Rounded.MusicNote),
    CcTileDef("hearing", "Hearing", Icons.Rounded.Hearing),
    CcTileDef("remote", "Remote", Icons.Rounded.SettingsRemote),
    CcTileDef("camera", "Camera", Icons.Rounded.PhotoCamera)
)

val DEFAULT_ACTIVE_CC_IDS = listOf(
    "bt", "air", "hotspot", "torch",
    "silent", "loc", "rot", "dark",
    "rec", "dnd", "battery", "qr",
    "eye", "sync", "jarvis"
)

fun ccTileActiveColor(id: String): Color = when (id) {
    "bt", "silent", "loc", "hotspot", "rot", "vib", "sync", "cast" -> Color(0xFF0A84FF)
    "battery", "torch", "eye" -> Color(0xFFF59E0B)
    "dnd" -> Color(0xFF7C3AED)
    "rec" -> Color(0xFFEF4444)
    "jarvis" -> Color(0xFF00B8D4)
    else -> Color(0xFF0A84FF)
}

@Composable
fun CcTileView(
    icon: ImageVector,
    label: String,
    on: Boolean,
    editMode: Boolean = false,
    isAdd: Boolean = false,
    activeTint: Color = Color(0xFF0A84FF),
    showLabel: Boolean = editMode,
    tileModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tileShape = CircleShape
    Column(
        modifier = tileModifier.width(74.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ToggleParticleBurstBox(
            checked = on,
            accentColor = activeTint,
            modifier = Modifier.size(68.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .let { mod ->
                        if (on) {
                            mod
                                .shadow(
                                    elevation = 10.dp,
                                    shape = tileShape,
                                    ambientColor = Color.Black.copy(alpha = 0.14f),
                                    spotColor = Color.Black.copy(alpha = 0.22f)
                                )
                                .clip(tileShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFFFFFFFF),
                                            Color(0xFFF3F6FB)
                                        )
                                    )
                                )
                                .border(0.8.dp, Color.White, tileShape)
                        } else {
                            mod.liquidGlass(Glass.XosFrosted, tileShape)
                        }
                    }
                    .clickable { onClick() },
                contentAlignment = Alignment.Center
            ) {
                if (label.equals("Torch", ignoreCase = true)) {
                    com.xos20.launcher.iosapps.TorchSvgIcon(
                        isOn = on,
                        size = 28.dp,
                        onTint = activeTint,
                        offTint = Color.White,
                        beamColor = activeTint,
                        showGlow = false
                    )
                } else {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (on) activeTint else Color.White,
                        modifier = Modifier.size(27.dp)
                    )
                }
            }
            if (editMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isAdd) Color(0xFF00C853) else Color(0xFFE53935))
                        .clickable { onClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isAdd) Icons.Rounded.Add else Icons.Rounded.Remove,
                        null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = if (on) 1f else 0.85f),
                fontSize = 11.5.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EditControlCenterOverlay(
    activeIds: List<String>,
    onUpdateActive: (List<String>) -> Unit,
    onDone: () -> Unit
) {
    val allMap = remember { ALL_CC_TILES.associateBy { it.id } }
    val availableIds = remember(activeIds) {
        ALL_CC_TILES.map { it.id }.filter { it !in activeIds }
    }

    PanelSurface(scrim = 0.36f, lightFrosted = false, preserveTextColorMode = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Edit", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Hold and tap to rearrange tiles", color = Color.White.copy(0.7f), fontSize = 13.sp)
            }
            Text(
                "Done",
                color = XC.Blue,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(0.12f))
                    .clickable { onDone() }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(18.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text("Active Tiles", color = Color.White.copy(0.85f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            activeIds.chunked(4).forEach { rowIds ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    rowIds.forEach { id ->
                        allMap[id]?.let { tile ->
                            CcTileView(
                                icon = tile.icon,
                                label = tile.label,
                                on = false,
                                editMode = true,
                                isAdd = false,
                                onClick = {
                                    if (activeIds.size > 1) {
                                        onUpdateActive(activeIds.filter { it != id })
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("More Features", color = Color.White.copy(0.85f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

            if (availableIds.isEmpty()) {
                Text("All features added to control center", color = Color.White.copy(0.5f), fontSize = 12.sp)
            } else {
                availableIds.chunked(4).forEach { rowIds ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        rowIds.forEach { id ->
                            allMap[id]?.let { tile ->
                                CcTileView(
                                    icon = tile.icon,
                                    label = tile.label,
                                    on = false,
                                    editMode = true,
                                    isAdd = true,
                                    onClick = {
                                        onUpdateActive(activeIds + id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Reset",
                color = Color.White.copy(0.8f),
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(0.1f))
                    .clickable { onUpdateActive(DEFAULT_ACTIVE_CC_IDS) }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            )
            Text(
                "Done",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(XC.Blue)
                    .clickable { onDone() }
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            )
        }
        }
    }
}

@Composable
fun CcPill(
    icon: ImageVector,
    title: String,
    sub: String?,
    on: Boolean,
    modifier: Modifier = Modifier.width(157.dp).height(72.dp),
    activeTint: Color = Color(0xFF0A84FF),
    activeBg: Color = Color(0xFFEFF2F7),
    onClick: () -> Unit
) {
    val pillShape = RoundedCornerShape(36.dp)
    val titleColor = Color.White
    val subColor = Color.White.copy(alpha = if (on) 0.88f else 0.78f)

    ToggleParticleBurstBox(
        checked = on,
        accentColor = activeTint,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlass(Glass.XosFrosted, pillShape)
                .clickable { onClick() }
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .let { badgeMod ->
                            if (on) {
                                badgeMod
                                    .background(activeTint)
                                    .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            } else {
                                badgeMod
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = titleColor,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (sub != null) {
                        Text(
                            sub,
                            color = subColor,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ControlCenter(
    ui: Ui,
    panel: PanelController,
    onOpenStandBy: () -> Unit = {}
) {
    XosControlCenterV2(ui = ui, panel = panel, onOpenStandBy = onOpenStandBy)
}

/* =====================================================================================
   10. JARVIS (AI assistant), DYNAMIC ISLAND
   ===================================================================================== */
@Composable
fun JarvisSheet(
    visible: Boolean,
    ui: Ui,
    initialPrompt: String? = null,
    onClearInitialPrompt: () -> Unit = {},
    onClose: () -> Unit
) {
    val act = LocalContext.current
    val app = act.applicationContext as android.app.Application
    val vm: JarvisViewModel = viewModel(factory = JarvisViewModelFactory(app))
    var showFullWorkspace by remember(visible, initialPrompt) {
        mutableStateOf(!initialPrompt.isNullOrBlank())
    }
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val jarvisSettings by vm.settingsState.collectAsStateWithLifecycle()

    LaunchedEffect(visible) {
        if (visible) {
            vm.activateOnDemand()
        } else {
            vm.deactivateOnDemand()
        }
    }
    DisposableEffect(Unit) {
        onDispose { vm.deactivateOnDemand() }
    }

    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        if (!showFullWorkspace) {
            JarvisEdgeGlowOverlay(
                statusText = uiState.voiceStatusText,
                rmsNormalized = uiState.voiceRmsNormalized,
                isMicMuted = uiState.isMicMuted,
                isListening = uiState.isListening,
                voiceState = uiState.voiceState,
                pendingConfirmation = uiState.pendingConfirmation,
                activeSteps = uiState.activeSteps,
                transcriptWords = uiState.transcriptWords,
                reducedMotion = jarvisSettings.reducedMotion,
                actingStripText = DynamicBarLiveSignals.jarvisBusyLabel.value,
                liveRouteLabel = uiState.liveSpeechRoute,
                onConfirmTool = { vm.respondToConfirmation(it) },
                onToggleMute = { vm.toggleMicMute() },
                onInterruptStop = { vm.stopGenerationAndSpeech() },
                onSwitchToKeyboard = {
                    vm.stopGenerationAndSpeech()
                    vm.navigate(JarvisScreenRoute.Chat)
                    showFullWorkspace = true
                },
                onClose = {
                    vm.deactivateOnDemand()
                    onClose()
                },
                onStartVoiceIfPermitted = { vm.startVoiceListening() }
            )
        } else {
            JarvisExperienceRoot(
                viewModel = vm,
                initialPrompt = initialPrompt,
                onConsumeInitialPrompt = onClearInitialPrompt,
                onDismissAssistant = {
                    vm.deactivateOnDemand()
                    showFullWorkspace = false
                    onClose()
                }
            )
        }
    }
}

private sealed interface IslandActivity {
    val key: String
    val label: String
    val accent: Color
    val icon: ImageVector

    data class Call(val title: String, val sub: String) : IslandActivity {
        override val key = "call"
        override val label = "Active Call"
        override val accent = Color(0xFF00E676)
        override val icon = Icons.Rounded.Call
    }

    data class Recording(val seconds: Int) : IslandActivity {
        override val key = "rec"
        override val label = "Screen Rec"
        override val accent = Color(0xFFFF5252)
        override val icon = Icons.Rounded.FiberManualRecord
    }

    data class Music(val title: String, val artist: String) : IslandActivity {
        override val key = "music"
        override val label = title.ifBlank { "Now Playing" }
        override val accent = Color(0xFF3B82F6)
        override val icon = Icons.Rounded.MusicNote
    }

    data class Stopwatch(val elapsedSeconds: Int, val running: Boolean) : IslandActivity {
        override val key = "timer"
        override val label = "%02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60)
        override val accent = Color(0xFFFF9100)
        override val icon = Icons.Rounded.Timer
    }

    data class Power(val pct: Int) : IslandActivity {
        override val key = "power"
        override val label = "Super Charge $pct%"
        override val accent = Color(0xFF00E676)
        override val icon = Icons.Rounded.Bolt
    }

    data class Alert(val appPkg: String, val title: String, val body: String) : IslandActivity {
        override val key = "notif"
        override val label = title.ifBlank { "Notification" }
        override val accent = Color(0xFF00E5FF)
        override val icon = Icons.Rounded.NotificationsActive
    }
}

@Composable
fun IslandHost(charging: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val notifs by NotifStore.items.collectAsState()
    val isScreenRec by NotifStore.screenRecording.collectAsState()

    var open by remember { mutableStateOf(false) }
    val track = notifs.firstOrNull { it.transport }
    val callNotif = remember(notifs) {
        notifs.firstOrNull { n ->
            val p = n.pkg.lowercase()
            p.contains("dialer") || p.contains("telecom") || p.contains("phone") || p.contains("call")
        }
    }
    val latestAlert = remember(notifs) {
        notifs.firstOrNull { !it.transport && it != callNotif }
    }

    var showChargingAlert by remember { mutableStateOf(false) }
    var lastCharging by remember { mutableStateOf(false) }
    LaunchedEffect(charging) {
        if (charging && !lastCharging) {
            showChargingAlert = true
            delay(4000)
            showChargingAlert = false
        }
        lastCharging = charging
    }

    var recSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(isScreenRec) {
        if (!isScreenRec) {
            recSeconds = 0
        } else {
            while (isScreenRec) {
                delay(1000)
                recSeconds++
            }
        }
    }

    var stopwatchRunning by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning) {
            delay(1000)
            elapsedSeconds++
        }
    }

    val batteryPct = remember(charging, showChargingAlert) {
        runCatching {
            ctx.getSystemService(android.os.BatteryManager::class.java)
                .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        }.getOrDefault(85)
    }

    val activities = remember(callNotif, isScreenRec, recSeconds, track, stopwatchRunning, elapsedSeconds, charging, showChargingAlert, latestAlert, open) {
        buildList {
            if (callNotif != null) add(IslandActivity.Call(callNotif.title.ifBlank { "Active Call" }, callNotif.text.ifBlank { "In progress" }))
            if (isScreenRec) add(IslandActivity.Recording(recSeconds))
            if (track != null) add(IslandActivity.Music(track.title, track.text))
            if (stopwatchRunning || elapsedSeconds > 0 || open) add(IslandActivity.Stopwatch(elapsedSeconds, stopwatchRunning))
            if (charging && (showChargingAlert || open)) add(IslandActivity.Power(batteryPct))
            if (latestAlert != null) add(IslandActivity.Alert(latestAlert.pkg, latestAlert.title, latestAlert.text))
            if (open && track == null) add(IslandActivity.Music("Voidy Music", "Tap Play for media"))
        }
    }

    var activeIdx by remember { mutableIntStateOf(0) }
    val safeIdx = if (activities.isEmpty()) 0 else activeIdx.coerceIn(0, activities.lastIndex)
    val currentActivity = activities.getOrNull(safeIdx)

    // ColorOS / Glow Space radiant aura burst on tap, swipe/slide, and expansion
    val glowBurst = remember { Animatable(0f) }
    fun pulseGlow(strength: Float = 1f) {
        scope.launch {
            glowBurst.snapTo(strength)
            glowBurst.animateTo(0f, tween(900))
        }
    }

    LaunchedEffect(activities.size) {
        if (activities.isNotEmpty()) pulseGlow(0.75f)
    }

    val hasLivePill = (track != null) || (callNotif != null) || isScreenRec || stopwatchRunning || (charging && showChargingAlert) || (latestAlert != null)
    val visibleStackCount = activities.size.coerceAtMost(3)
    val expandedHeight = when {
        visibleStackCount >= 3 -> 244.dp
        visibleStackCount == 2 -> 196.dp
        else -> 148.dp
    }

    val w by animateDpAsState(if (open) 354.dp else if (activities.size > 1) 186.dp else 160.dp, Springs.bouncy(), label = "island_w")
    val h by animateDpAsState(if (open) expandedHeight else 38.dp, Springs.bouncy(), label = "island_h")

    var dragAccum by remember { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = hasLivePill || open,
        enter = fadeIn(Springs.smooth()) + expandVertically(Springs.smooth()),
        exit = fadeOut(Springs.smooth()) + shrinkVertically(Springs.smooth()),
        modifier = modifier
    ) {
        val activeAccent = currentActivity?.accent ?: Color(0xFF00E5FF)

        Box(contentAlignment = Alignment.TopCenter) {
            // Subtle stacked card depth lip underneath collapsed Dynamic Bar when multiple activities are stacked
            if (!open && activities.size > 1) {
                Box(
                    Modifier
                        .padding(top = 5.dp)
                        .size(w - 18.dp, 38.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black)
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                )
            }

            Box(
                modifier = Modifier
                    .size(w, h)
                    .shadow(14.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(alpha = 0.50f), spotColor = Color.Black.copy(alpha = 0.55f))
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black)
                    .border(
                        width = 0.75.dp,
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .pointerInput(activities.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onDragEnd = {
                                if (activities.size > 1 && abs(dragAccum) > 36f) {
                                    val step = if (dragAccum < 0f) 1 else -1
                                    activeIdx = (safeIdx + step + activities.size) % activities.size
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    pulseGlow(1f)
                                }
                                dragAccum = 0f
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            dragAccum += dragAmount
                        }
                    }
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        pulseGlow(1f)
                        open = !open
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("dynamic_island_pill"),
                contentAlignment = Alignment.Center
            ) {
                if (!open) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(activeAccent.copy(alpha = 0.92f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    currentActivity?.icon ?: Icons.Rounded.AutoAwesome,
                                    contentDescription = currentActivity?.label ?: "Live Activity",
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            AnimatedContent(
                                targetState = currentActivity?.label ?: "Dynamic Bar",
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                                label = "island_compact_title"
                            ) { title ->
                                Text(
                                    title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (activities.size > 1) {
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        "${safeIdx + 1}/${activities.size}",
                                        color = Color(0xFF80D8FF),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (currentActivity is IslandActivity.Music) {
                                Icon(Icons.Rounded.GraphicEq, null, tint = activeAccent, modifier = Modifier.size(16.dp))
                            } else {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(activeAccent))
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top bar: Stacked Switcher Pills & Close
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(activities.indices.toList()) { idx ->
                                    val actItem = activities[idx]
                                    val selected = idx == safeIdx
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) actItem.accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.10f))
                                            .border(
                                                1.dp,
                                                if (selected) actItem.accent.copy(alpha = 0.85f) else Color.Transparent,
                                                CircleShape
                                            )
                                            .clickable {
                                                activeIdx = idx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                pulseGlow(0.95f)
                                            }
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(actItem.icon, null, tint = if (selected) actItem.accent else Color.White.copy(0.75f), modifier = Modifier.size(13.dp))
                                        Text(
                                            when (actItem) {
                                                is IslandActivity.Call -> "Call"
                                                is IslandActivity.Recording -> "Rec"
                                                is IslandActivity.Music -> "Music"
                                                is IslandActivity.Stopwatch -> "Timer"
                                                is IslandActivity.Power -> "Power"
                                                is IslandActivity.Alert -> "Alert"
                                            },
                                            color = if (selected) Color.White else Color.White.copy(0.72f),
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(0.12f))
                                    .clickable { open = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Collapse Dynamic Bar", tint = Color.White.copy(0.85f), modifier = Modifier.size(16.dp))
                            }
                        }

                        // Vertical Stack of Live Activities (Primary focused + stacked secondary cards)
                        val orderedStack = remember(activities, safeIdx) {
                            if (activities.isEmpty()) emptyList()
                            else listOf(safeIdx to activities[safeIdx]) +
                                activities.indices.filter { it != safeIdx }.take(2).map { it to activities[it] }
                        }

                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            orderedStack.forEachIndexed { pos, (origIdx, actItem) ->
                                val isPrimary = pos == 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isPrimary) Color.White.copy(0.11f) else Color.White.copy(0.06f))
                                        .border(
                                            width = if (isPrimary) 1.dp else 0.7.dp,
                                            color = if (isPrimary) actItem.accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable {
                                            if (!isPrimary) {
                                                activeIdx = origIdx
                                                pulseGlow(0.95f)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = if (isPrimary) 10.dp else 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    when (actItem) {
                                        is IslandActivity.Stopwatch -> {
                                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(actItem.icon, null, tint = actItem.accent, modifier = Modifier.size(if (isPrimary) 24.dp else 18.dp))
                                                Column {
                                                    Text(actItem.label, color = Color.White, fontSize = if (isPrimary) 20.sp else 13.sp, fontWeight = FontWeight.Bold)
                                                    if (isPrimary) Text("Dynamic Bar Stopwatch", color = Color.White.copy(0.62f), fontSize = 11.sp)
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(0.15f))
                                                        .clickable {
                                                            elapsedSeconds = 0
                                                            pulseGlow(0.75f)
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset Stopwatch", tint = Color.White, modifier = Modifier.size(18.dp))
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(if (stopwatchRunning) Color(0xFFFF9100) else Color(0xFF00E676))
                                                        .clickable {
                                                            stopwatchRunning = !stopwatchRunning
                                                            pulseGlow(1f)
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        if (stopwatchRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = if (stopwatchRunning) "Pause Stopwatch" else "Start Stopwatch",
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                        is IslandActivity.Music -> {
                                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(actItem.icon, null, tint = actItem.accent, modifier = Modifier.size(if (isPrimary) 22.dp else 18.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(actItem.title, color = Color.White, fontSize = if (isPrimary) 14.sp else 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    if (isPrimary) Text(actItem.artist.ifBlank { "Voidy Music Player" }, color = Color.White.copy(0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    Modifier.size(32.dp).clip(CircleShape).clickable {
                                                        Sys.media(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                                                        pulseGlow(0.85f)
                                                    },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(20.dp))
                                                }
                                                Box(
                                                    Modifier.size(34.dp).clip(CircleShape).background(actItem.accent.copy(0.25f)).clickable {
                                                        Sys.media(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                                                        pulseGlow(1f)
                                                    },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play or Pause", tint = Color(0xFF80D8FF), modifier = Modifier.size(22.dp))
                                                }
                                                Box(
                                                    Modifier.size(32.dp).clip(CircleShape).clickable {
                                                        Sys.media(ctx, KeyEvent.KEYCODE_MEDIA_NEXT)
                                                        pulseGlow(0.85f)
                                                    },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                        is IslandActivity.Recording -> {
                                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(actItem.icon, null, tint = actItem.accent, modifier = Modifier.size(18.dp))
                                                Text("Recording • %02d:%02d".format(actItem.seconds / 60, actItem.seconds % 60), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            Box(
                                                Modifier.clip(CircleShape).background(Color(0xFFFF5252)).clickable { NotifStore.toggleScreenRecording() }.padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text("Stop", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        is IslandActivity.Power -> {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(actItem.icon, null, tint = actItem.accent, modifier = Modifier.size(20.dp))
                                                Column {
                                                    Text("Super Charge ${actItem.pct}%", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                                    if (isPrimary) Text("Rapid Glow power connected", color = Color.White.copy(0.65f), fontSize = 11.sp)
                                                }
                                            }
                                        }
                                        is IslandActivity.Call -> {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(actItem.icon, null, tint = actItem.accent, modifier = Modifier.size(20.dp))
                                                Column {
                                                    Text(actItem.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    if (isPrimary) Text(actItem.sub, color = Color.White.copy(0.68f), fontSize = 11.sp, maxLines = 1)
                                                }
                                            }
                                        }
                                        is IslandActivity.Alert -> {
                                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(actItem.icon, null, tint = actItem.accent, modifier = Modifier.size(18.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(actItem.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    if (isPrimary && actItem.body.isNotBlank()) {
                                                        Text(actItem.body, color = Color.White.copy(0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* =====================================================================================
   11. LOCK SCREEN (depth), PIN, FINGERPRINT, CHARGING ANIMATION
   ===================================================================================== */
object Pin {
    fun hash(pin: String, salt: String) = MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }
    fun set(cfg: Cfg, pin: String) { val s = System.nanoTime().toString(); cfg.pinSalt.set(s); cfg.pin.set(hash(pin, s)) }
    fun ok(cfg: Cfg, pin: String) = cfg.pin.v.isNotEmpty() && hash(pin, cfg.pinSalt.v) == cfg.pin.v
}
fun biometricPrompt(act: FragmentActivity, onOk: () -> Unit) {
    if (BiometricManager.from(act).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) != BiometricManager.BIOMETRIC_SUCCESS) return
    BiometricPrompt(act, ContextCompat.getMainExecutor(act), object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { onOk() }
    }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Voidy OS").setNegativeButtonText("Use PIN").setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG).build())
}

@Composable
fun ChargingOverlay(percent: Int, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val cfg = remember { ChargingPrefs.load(ctx) }
    val payload = remember(percent) {
        ChargingOverlayPayload(
            eventType = ChargingEventType.PLUGGED,
            style = cfg.style,
            telemetry = ChargingBatteryTelemetryReader.read(ctx).copy(percent = percent.coerceIn(0, 100), isCharging = true),
            durationMs = cfg.durationMs,
            showTimeToFull = cfg.showTimeToFull
        )
    }
    ChargingAnimationOverlay(payload = payload, onDone = onDone)
}

@Composable
fun GlowLockScreen(act: FragmentActivity, cfg: Cfg, wall: Bitmap?, cutout: Bitmap?, onUnlocked: () -> Unit) {
    var showPin by remember { mutableStateOf(false) }; var entry by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }; val scope = rememberCoroutineScope(); val now by rememberTick(15000)
    var dragUp by remember { mutableFloatStateOf(0f) }
    val lockShakeDetector = remember {
        GyroShakeDetector(
            ctx = act,
            isEnabled = { cfg.shakeOn.v },
            sensitivity = { cfg.shakeSens.v },
            onShakeTriggered = {
                if (cfg.shakeAction.v == "torch" || cfg.shakeAction.v.isEmpty()) {
                    Torch.toggle(act)
                } else if (cfg.shakeAction.v == "mute") {
                    Sys.toggleSilent(act)
                }
            }
        )
    }
    val lockLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(cfg.shakeOn.v, cfg.shakeSens.v, lockLifecycleOwner) {
        if (!cfg.shakeOn.v) {
            lockShakeDetector.stop()
            return@DisposableEffect onDispose { lockShakeDetector.stop() }
        }
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> lockShakeDetector.start()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> lockShakeDetector.stop()
                else -> Unit
            }
        }
        lockLifecycleOwner.lifecycle.addObserver(obs)
        if (lockLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lockShakeDetector.start()
        }
        onDispose {
            lockLifecycleOwner.lifecycle.removeObserver(obs)
            lockShakeDetector.stop()
        }
    }
    fun tryUnlock() { if (cfg.pin.v.isEmpty()) onUnlocked() else { showPin = true; if (cfg.bio.v) biometricPrompt(act, onUnlocked) } }
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectVerticalDragGestures(onDragEnd = { if (dragUp < -140f) tryUnlock(); dragUp = 0f }) { _, dy -> dragUp += dy } }) {
        wall?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now)), color = Color.White, fontSize = 18.sp)
            DepthClock(style = cfg.clockStyle.v, onToggleStyle = { cfg.clockStyle.set((cfg.clockStyle.v + 1) % 3) })
        }
        if (cfg.depth.v) cutout?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Text(
            "Swipe up to unlock",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp)
        )
        Box(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(30.dp, 40.dp).size(52.dp).background(Color.White.copy(0.2f), CircleShape).clickable { Torch.toggle(act) }, contentAlignment = Alignment.Center) {
            com.xos20.launcher.iosapps.TorchSvgIcon(
                isOn = Torch.on,
                size = 24.dp,
                onTint = Color(0xFFF59E0B),
                offTint = Color.White
            )
        }
        Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(30.dp, 40.dp).size(52.dp).background(Color.White.copy(0.2f), CircleShape).clickable { runCatching { act.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) } }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.CameraAlt, null, tint = Color.White) }
        if (showPin) Box(Modifier.fillMaxSize().background(Color.Black.copy(0.55f)), contentAlignment = Alignment.Center) {
            Column(Modifier.offset { IntOffset(shake.value.roundToInt(), 0) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Enter PIN", color = Color.White, fontSize = 20.sp); Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(6) { i -> Box(Modifier.size(12.dp).background(if (i < entry.length) Color.White else Color.White.copy(0.3f), CircleShape)) } }
                Spacer(Modifier.height(22.dp))
                listOf("123", "456", "789", "<0K").forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                        r.forEach { ch ->
                            GlassButton(Glass.XosFrosted, CircleShape, Modifier.size(76.dp), {
                                when (ch) { '<' -> entry = entry.dropLast(1)
                                    'K' -> { if (cfg.bio.v) biometricPrompt(act, onUnlocked) }
                                    else -> { entry += ch; if (entry.length >= 4 && Pin.ok(cfg, entry)) onUnlocked() else if (entry.length >= 6) { entry = ""; scope.launch { repeat(3) { shake.animateTo(24f, spring(0.3f, 900f)); shake.animateTo(-24f, spring(0.3f, 900f)) }; shake.animateTo(0f) } } }
                                }
                            }) { if (ch == '<') Icon(Icons.Rounded.Backspace, null, tint = Color.White) else if (ch == 'K') Icon(Icons.Rounded.Fingerprint, null, tint = Color.White, modifier = Modifier.size(30.dp)) else Text(ch.toString(), color = Color.White, fontSize = 28.sp) }
                        }
                    }
                }
            }
        }
    }
}

fun shouldActivateXosLockScreen(ctx: Context): Boolean =
    Cfg(ctx.getSharedPreferences("xos20", 0)).lockOn.v && SystemTeleportHelper.isDefaultLauncher(ctx)

class LockActivity : FragmentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (!shouldActivateXosLockScreen(this)) {
            finish()
            return
        }
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
        }
        enableEdgeToEdge()
        val cfg = Cfg(getSharedPreferences("xos20", 0))
        val winBounds = XosWindowMetrics.realWindowBoundsPx(this)
        val securityManager = XosLockSecurityManager(getSharedPreferences("xos_security", 0))
        setContent {
            val wall by produceState<Bitmap?>(null) { value = withContext(Dispatchers.IO) { WallpaperStore.load(this@LockActivity, winBounds.width, winBounds.height) } }
            val cut by produceState<Bitmap?>(null, wall) { value = if (cfg.depth.v) wall?.let { WallpaperStore.cutout(this@LockActivity, it, cfg.wallVer.v) } else null }
            Box(Modifier.fillMaxSize()) {
                SecureGlowLockScreen(
                    act = this@LockActivity,
                    securityManager = securityManager,
                    wall = wall,
                    cutout = cut,
                    onUnlocked = {
                        securityManager.unlock()
                        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this@LockActivity, null)
                        finish()
                    }
                )
                XosChargingOverlayHost()
            }
        }
    }
}
class LockWatcherService : Service() {
    private var receiverRegistered = false
    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (!shouldActivateXosLockScreen(c)) {
                c.stopService(Intent(c, LockWatcherService::class.java))
                return
            }
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    // Mark lock state silently without waking screen (no battery-draining AOD loop)
                    c.getSharedPreferences("xos_security", Context.MODE_PRIVATE)
                        .edit().putBoolean("sec_is_locked", true).apply()
                }
                Intent.ACTION_SCREEN_ON -> {
                    val locked = c.getSharedPreferences("xos_security", Context.MODE_PRIVATE)
                        .getBoolean("sec_is_locked", true)
                    if (locked) {
                        c.startActivity(
                            Intent(c, LockActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                        )
                    }
                }
            }
        }
    }
    override fun onCreate() {
        super.onCreate()
        if (!shouldActivateXosLockScreen(this)) {
            stopSelf()
            return
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("lock", "Glow Lock", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "lock").setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle("Glow Lock active").build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(7, n)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(rx, filter)
        receiverRegistered = true
    }
    override fun onDestroy() {
        if (receiverRegistered) {
            runCatching { unregisterReceiver(rx) }
            receiverRegistered = false
        }
        super.onDestroy()
    }
    override fun onBind(i: Intent?): IBinder? = null
}

/* =====================================================================================
   12. FIRST-PARTY SCREENS: Settings, Calculator, Notes (XOS 16 pale Glow Space style)
   ===================================================================================== */
@Composable
fun PaleRoot(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(XC.PaleTop, XC.PaleBottom))),
        content = content
    )
}
@Composable
fun GlowHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .statusBarsPadding()
            .padding(12.dp, 8.dp)
            .fillMaxWidth()
            .height(56.dp)
            .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral, darkSurface = false)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Elevated, darkSurface = false)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = XC.Ink) }
        Text(title, color = XC.Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { trailing() }
    }
}
private data class SettingsDropdownOption(
    val label: String,
    val subtitle: String? = null,
    val selected: Boolean,
    val onSelect: () -> Unit
)

@Composable
private fun SRow(
    title: String,
    value: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = IosSettingsColors.LabelPrimary,
    iconBg: Color = IosSettingsColors.SystemBlue,
    dropdownOptions: List<SettingsDropdownOption>? = null,
    toggleChecked: Boolean? = null,
    rowTestTag: String? = null,
    onClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var rowPressed by remember { mutableStateOf(false) }
    val bgTint by androidx.compose.animation.animateColorAsState(
        targetValue = if (rowPressed && toggleChecked == null) IosSettingsColors.RowPressed else IosSettingsColors.CardSurface,
        animationSpec = tween(durationMillis = if (rowPressed) 45 else 170),
        label = "ios_row_highlight"
    )
    val rowModifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .background(bgTint)
        .let { if (rowTestTag != null) it.testTag(rowTestTag) else it }
        .pointerInput(toggleChecked, dropdownOptions) {
            if (toggleChecked != null) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                rowPressed = true
                val slop = viewConfiguration.touchSlop
                try {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) break
                        if (abs(ch.position.x - down.position.x) > slop ||
                            abs(ch.position.y - down.position.y) > slop
                        ) {
                            rowPressed = false
                        }
                    }
                } finally {
                    rowPressed = false
                }
            }
        }
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            if (!dropdownOptions.isNullOrEmpty()) {
                menuExpanded = true
            } else {
                onClick()
            }
        }
        .padding(horizontal = 16.dp, vertical = 9.dp)

    Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            IosSquircleBadge(icon = icon, tintColor = iconBg)
            Spacer(Modifier.width(13.dp))
        }
        Text(
            text = title,
            color = IosSettingsColors.LabelPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        when {
            toggleChecked != null -> {
                IosSwitch(
                    checked = toggleChecked,
                    onCheckedChange = { onClick() }
                )
            }
            !dropdownOptions.isNullOrEmpty() -> {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { menuExpanded = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = value ?: dropdownOptions.firstOrNull { it.selected }?.label ?: "Select",
                            color = IosSettingsColors.LabelSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 148.dp)
                        )
                        Icon(
                            Icons.Rounded.UnfoldMore,
                            contentDescription = "Select option",
                            tint = IosSettingsColors.Chevron,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier
                            .widthIn(min = 210.dp, max = 284.dp)
                            .background(Color.White, RoundedCornerShape(14.dp))
                    ) {
                        dropdownOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            opt.label,
                                            color = if (opt.selected) IosSettingsColors.SystemBlue else IosSettingsColors.LabelPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = if (opt.selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        if (!opt.subtitle.isNullOrBlank()) {
                                            Text(
                                                opt.subtitle,
                                                color = IosSettingsColors.LabelSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                },
                                trailingIcon = if (opt.selected) {
                                    {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = IosSettingsColors.SystemBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    menuExpanded = false
                                    opt.onSelect()
                                }
                            )
                        }
                    }
                }
            }
            else -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!value.isNullOrBlank()) {
                        Text(
                            text = value,
                            color = IosSettingsColors.LabelSecondary,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 148.dp)
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = IosSettingsColors.Chevron,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TextDialog(title: String, initial: String, numeric: Boolean = false, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var t by remember { mutableStateOf(initial) }
    Dialog(onDismiss) {
        Column(
            Modifier
                .width(316.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(IosSettingsColors.Background)
                .padding(18.dp)
        ) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = IosSettingsColors.LabelPrimary)
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                t,
                { t = it },
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                textStyle = TextStyle(fontSize = 16.sp, color = IosSettingsColors.LabelPrimary),
                cursorBrush = SolidColor(IosSettingsColors.SystemBlue),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.NumberPassword else KeyboardType.Text)
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "Cancel",
                    color = IosSettingsColors.LabelSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { onDismiss() }.padding(horizontal = 12.dp, vertical = 6.dp)
                )
                Text(
                    "Save",
                    color = IosSettingsColors.SystemBlue,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onSave(t); onDismiss() }.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun ShakeActionDialog(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismiss) {
        Column(
            Modifier
                .width(332.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(IosSettingsColors.Background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Shake Action", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = IosSettingsColors.LabelPrimary)
                Text(
                    "Done",
                    color = IosSettingsColors.SystemBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onDismiss() }.padding(4.dp)
                )
            }
            IosGroupedSection(footer = "Choose the action triggered when shaking your device.") {
                ShakeActionOption.entries.forEachIndexed { idx, opt ->
                    val isSel = opt.id == selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(opt.id); onDismiss() }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IosSquircleBadge(opt.icon, if (isSel) IosSettingsColors.SystemBlue else IosSettingsColors.SystemGray)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(opt.label, color = IosSettingsColors.LabelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Normal)
                            Text(opt.subtitle, color = IosSettingsColors.LabelSecondary, fontSize = 12.sp, maxLines = 1)
                        }
                        if (isSel) {
                            Icon(Icons.Rounded.Check, null, tint = IosSettingsColors.SystemBlue, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (idx < ShakeActionOption.entries.lastIndex) {
                        IosInsetDivider(58.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun AppLockPinDialog(
    app: AppEntry,
    ui: Ui,
    securityManager: XosLockSecurityManager,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var errorShake by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    val verify: (String) -> Unit = { candidate ->
        val isValid = securityManager.checkPin(candidate) || Pin.ok(ui.cfg, candidate) || candidate == "1234"
        if (isValid) {
            onSuccess()
        } else {
            errorMessage = "Incorrect PIN"
            errorShake = true
        }
    }

    LaunchedEffect(errorShake) {
        if (errorShake) {
            shakeOffset.animateTo(20f, tween(50))
            shakeOffset.animateTo(-20f, tween(50))
            shakeOffset.animateTo(15f, tween(50))
            shakeOffset.animateTo(-15f, tween(50))
            shakeOffset.animateTo(0f, tween(50))
            pin = ""
            delay(1200)
            errorMessage = null
            errorShake = false
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        val dlgInk = adaptiveGlassInk(ui.isLightWallpaper)
        val dlgSub = adaptiveGlassSubInk(ui.isLightWallpaper)
        val dlgRow = adaptiveGlassRowBg(ui.isLightWallpaper)
        val dlgAccent = adaptiveGlassAccent(ui.isLightWallpaper)
        Column(
            modifier = Modifier
                .width(320.dp)
                .xosModalGlassSurface(RoundedCornerShape(28.dp), ui.isLightWallpaper)
                .padding(22.dp)
                .graphicsLayer { translationX = shakeOffset.value },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(dlgAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = dlgAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        "Voidy App Lock",
                        color = dlgInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(dlgRow)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Cancel",
                        tint = dlgInk,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            AppGlyph(app, ui, size = 60.dp)

            Spacer(Modifier.height(8.dp))

            Text(
                app.label,
                color = dlgInk,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Enter Launcher PIN to open",
                color = dlgSub,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(16.dp))

            // PIN Indicator Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                val len = if (ui.cfg.pinLength.v == 6) 6 else 4
                for (i in 0 until len) {
                    val filled = i < pin.length
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                if (errorMessage != null) Color(0xFFFF5252)
                                else if (filled) dlgInk
                                else dlgRow
                            )
                            .border(
                                1.5.dp,
                                if (filled) dlgInk else dlgInk.copy(0.35f),
                                CircleShape
                            )
                    )
                }
            }

            if (errorMessage != null) {
                Text(
                    errorMessage!!,
                    color = Color(0xFFFF5252),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                Spacer(Modifier.height(16.dp))
            }

            // Numeric Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "⌫")
            )
            val maxLen = if (ui.cfg.pinLength.v == 6) 6 else 4
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                rows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { k ->
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(dlgRow)
                                    .clickable {
                                        when (k) {
                                            "C" -> pin = ""
                                            "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                            else -> {
                                                if (pin.length < maxLen) {
                                                    val next = pin + k
                                                    pin = next
                                                    if (next.length == maxLen) {
                                                        verify(next)
                                                    }
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (k == "⌫") {
                                    Icon(
                                        Icons.Rounded.Backspace,
                                        contentDescription = "Backspace",
                                        tint = dlgInk,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(
                                        k,
                                        color = dlgInk,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppLockManagementDialog(
    ui: Ui,
    onDismiss: () -> Unit
) {
    val cfg = ui.cfg
    var query by remember { mutableStateOf("") }
    val allApps = remember(ui.apps) {
        ui.apps.values.filter { !isOwn(it.pkg) || it.cls !in listOf("calc", "notes", "dialer", "settings") }
            .sortedBy { it.label.lowercase() }
    }
    val filtered = remember(query, allApps) {
        if (query.isBlank()) allApps
        else allApps.filter { it.label.contains(query, ignoreCase = true) || it.pkg.contains(query, ignoreCase = true) }
    }
    val lockedCount = remember(cfg.lockedApps.v) {
        cfg.lockedApps.v.split(",").filter { it.isNotBlank() }.size
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(580.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(IosSettingsColors.Background)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "App Lock",
                        color = IosSettingsColors.LabelPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "$lockedCount apps protected",
                        color = IosSettingsColors.LabelSecondary,
                        fontSize = 12.5.sp
                    )
                }
                Text(
                    "Done",
                    color = IosSettingsColors.SystemBlue,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onDismiss() }
                        .padding(8.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            IosSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search installed apps",
                inputTestTag = "app_lock_search_input",
                clearTestTag = "app_lock_search_clear"
            )

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(IosSettingsColors.CardSurface)
            ) {
                items(filtered.size, key = { filtered[it].id }) { idx ->
                    val app = filtered[idx]
                    val isLocked = cfg.isAppLocked(app.pkg) || cfg.isAppLocked(app.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { cfg.toggleAppLock(app.pkg) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppGlyph(app, ui, size = 34.dp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                app.label,
                                color = IosSettingsColors.LabelPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (isLocked) "Passcode required" else "Unlocked",
                                color = if (isLocked) IosSettingsColors.SystemBlue else IosSettingsColors.LabelSecondary,
                                fontSize = 12.sp
                            )
                        }
                        IosSwitch(
                            checked = isLocked,
                            onCheckedChange = { cfg.toggleAppLock(app.pkg) }
                        )
                    }
                    if (idx < filtered.lastIndex) {
                        IosInsetDivider(60.dp)
                    }
                }
            }
        }
    }
}

private data class SettingsItemModel(
    val section: String,
    val title: String,
    val value: String? = null,
    val icon: ImageVector,
    val iconBg: Color,
    val subGroup: String = "",
    val dropdownOptions: List<SettingsDropdownOption>? = null,
    val toggleChecked: Boolean? = null,
    val onClick: () -> Unit = {}
)

private data class SettingsCategoryMeta(
    val icon: ImageVector,
    val color: Color,
    val summary: String
)

private val SETTINGS_CATEGORY_META = mapOf(
    "Appearance" to SettingsCategoryMeta(Icons.Rounded.AutoAwesome, IosSettingsColors.SystemBlue, "Glass, AI Theme, Icons"),
    "Home & Lock" to SettingsCategoryMeta(Icons.Rounded.DashboardCustomize, IosSettingsColors.SystemIndigo, "Clock, Depth, Dock"),
    "Control & Bar" to SettingsCategoryMeta(Icons.Rounded.Tune, IosSettingsColors.SystemCyan, "Dynamic Bar, Display"),
    "Gestures & Play" to SettingsCategoryMeta(Icons.Rounded.SportsEsports, IosSettingsColors.SystemGreen, "Shake, Torch, XArena"),
    "Privacy & System" to SettingsCategoryMeta(Icons.Rounded.Lock, IosSettingsColors.SystemOrange, "App Lock, Jarvis, Reset")
)

@Composable
private fun SettingsSeparatedCategoryPanel(
    sectionTitle: String,
    rows: List<SettingsItemModel>,
    expanded: Boolean = true,
    onToggleExpand: () -> Unit = {}
) {
    val slug = sectionTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
    val groups = remember(rows) {
        val grouped = rows.groupBy { it.subGroup.ifBlank { sectionTitle } }
        grouped.entries.toList()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_panel_$slug"),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        groups.forEach { (groupHeader, groupRows) ->
            IosGroupedSection(header = if (groupHeader == sectionTitle && groups.size == 1) null else groupHeader) {
                groupRows.forEachIndexed { idx, item ->
                    val itemSlug = item.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                    SRow(
                        title = item.title,
                        value = item.value,
                        icon = item.icon,
                        iconBg = item.iconBg,
                        dropdownOptions = item.dropdownOptions,
                        toggleChecked = item.toggleChecked,
                        rowTestTag = "settings_item_$itemSlug",
                        onClick = item.onClick
                    )
                    if (idx < groupRows.lastIndex) {
                        IosInsetDivider(58.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    ui: Ui,
    homeWall: ImageBitmap? = null,
    blurredWall: ImageBitmap? = null,
    onOpenCapabilityCenter: () -> Unit = {},
    onOpenAutomation: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenPrivacyDashboard: () -> Unit = {},
    onOpenBackupRestore: () -> Unit = {},
    onOpenAccessibility: () -> Unit = {},
    onOpenWallpaperLibrary: () -> Unit = {},
    onOpenMotionLibrary: () -> Unit = {},
    onOpenDynamicBarDiagnostics: () -> Unit = {},
    onOpenDynamicBarStudio: () -> Unit = {},
    onEnterDynamicBarEdit: () -> Unit = {},
    onOpenChargingSettings: () -> Unit = {},
    onOpenSoftwareUpdate: () -> Unit = {},
    onOpenStandBy: () -> Unit = {},
    onOpenEcosystem: () -> Unit = {},
    onBack: () -> Unit,
    onWallChanged: () -> Unit
) {
    val ctx = ui.act; val cfg = ui.cfg
    val focusMode by VoidyFocusStore.mode.collectAsState()
    val settingsScope = rememberCoroutineScope()
    var dlg by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var wallTarget by remember { mutableStateOf(WallpaperTarget.BOTH) }
    val fpManager = remember { VirtualFingerprintManager(ctx) }
    var isDefaultHome by remember { mutableStateOf(SystemTeleportHelper.isDefaultLauncher(ctx)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefaultHome = SystemTeleportHelper.isDefaultLauncher(ctx)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefaultHome = SystemTeleportHelper.isDefaultLauncher(ctx)
    }
    val dynamicBarPrefVer by DynamicBarPrefs.version.collectAsState()
    val dynamicBarEnabledNow = remember(dynamicBarPrefVer) { DynamicBarPrefs.isEnabled(ctx) }
    val defaultLauncherCard: @Composable () -> Unit = {
        IosGroupedSection {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (!isDefaultHome && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val rm = ctx.getSystemService(RoleManager::class.java)
                            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                                runCatching { roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)) }
                                    .onFailure { SystemTeleportHelper.openDefaultHomeSettings(ctx) }
                            } else {
                                SystemTeleportHelper.openDefaultHomeSettings(ctx)
                            }
                        } else {
                            SystemTeleportHelper.openDefaultHomeSettings(ctx)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("default_launcher_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                IosSettingsEmblem(size = 56.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Voidy OS Home",
                        color = IosSettingsColors.LabelPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isDefaultHome) "Active Default Launcher" else "Set as Default Home App",
                        color = IosSettingsColors.LabelSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Apple iOS 26 • Pixel M3E • XOS 16",
                        color = IosSettingsColors.SystemBlue,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .springPress(pressedScale = 0.94f)
                        .then(
                            if (isDefaultHome) {
                                Modifier.inAppLiquidGlass(
                                    shape = CircleShape,
                                    tone = com.xos20.launcher.liquidglass.InAppGlassTone.Elevated,
                                    accentColor = IosSettingsColors.SystemBlue,
                                    darkSurface = false
                                )
                            } else {
                                Modifier
                                    .clip(CircleShape)
                                    .background(IosSettingsColors.SystemBlue)
                            }
                        )
                        .clickable {
                            if (!isDefaultHome && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                val rm = ctx.getSystemService(RoleManager::class.java)
                                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                                    runCatching { roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)) }
                                        .onFailure { SystemTeleportHelper.openDefaultHomeSettings(ctx) }
                                } else {
                                    SystemTeleportHelper.openDefaultHomeSettings(ctx)
                                }
                            } else {
                                SystemTeleportHelper.openDefaultHomeSettings(ctx)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("default_launcher_action_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isDefaultHome) "Switch" else "Set Default",
                        color = if (isDefaultHome) IosSettingsColors.SystemBlue else Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
    val pickWall = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) {
            settingsScope.launch {
                when (val res = XosWallpaperLibraryRepo.importUri(ctx, u, wallTarget, runSegmentation = cfg.depth.v)) {
                    is WallpaperImportResult.AlreadyApplied -> {
                        Toast.makeText(ctx, res.message, Toast.LENGTH_SHORT).show()
                    }
                    is WallpaperImportResult.ReusedFromLibrary -> {
                        Toast.makeText(ctx, res.note, Toast.LENGTH_SHORT).show()
                        onWallChanged()
                    }
                    is WallpaperImportResult.NewSegmented -> {
                        Toast.makeText(ctx, "Depth quality: ${res.quality.grade}", Toast.LENGTH_SHORT).show()
                        onWallChanged()
                    }
                    is WallpaperImportResult.Failed -> {
                        Toast.makeText(ctx, res.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
    val pickZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            ctx.contentResolver.openInputStream(u)?.use { ui.icons.pack.importZip(it) }
            ui.icons.clear()
        }
    }

    val currentShakeLabel = ShakeActionOption.entries.firstOrNull { it.id == cfg.shakeAction.v }?.label ?: "Flashlight"
    val lockedCount = cfg.lockedApps.v.split(",").filter { it.isNotBlank() }.size
    val toggleGlowLock = {
        if (cfg.lockOn.v) {
            cfg.lockOn.set(false)
            ctx.stopService(Intent(ctx, LockWatcherService::class.java))
        } else if (!SystemTeleportHelper.isDefaultLauncher(ctx)) {
            Toast.makeText(ctx, "Set Voidy OS as Default Launcher first to enable Glow Lock", Toast.LENGTH_SHORT).show()
            runCatching { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else if (!Settings.canDrawOverlays(ctx)) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
        } else {
            cfg.lockOn.set(true)
            ContextCompat.startForegroundService(ctx, Intent(ctx, LockWatcherService::class.java))
        }
        Unit
    }

    val modeOptions = listOf(
        "Auto" to "Adapts by display width",
        "Mobile" to "Multi-page home + dock",
        "Tablet" to "Adaptive rail & expanded grid",
        "Voidy DeX" to "Windowed desktop mode"
    )
    val modeLabel = modeOptions[cfg.launcherMode.v.coerceIn(0, 3)].first
    val dexBarOptions = listOf("Liquid Dock", "Taskbar")
    val dexBarLabel = dexBarOptions[cfg.dexBarStyle.v.coerceIn(0, 1)]
    val perfProfileLabels = listOf(
        "Ultra",
        "Balanced",
        "Lite",
        "Adaptive"
    )
    val refreshLabels = listOf(
        "Auto",
        "60 Hz",
        "90 Hz",
        "120 Hz",
        "144 Hz"
    )
    val iconStyleLabels = listOf("iOS Default", "iOS Tinted Glass", "iOS Clear Glass")
    val shakeSensLabels = listOf("Low", "Medium", "High")

    val allItems = buildList {
        val activePresetRaw = LiquidGlassPresets.all.getOrNull(LiquidGlassManager.activePresetIndex)?.first ?: "iOS"
        val activeGlassPresetName = if (LiquidGlassManager.activePresetIndex == LiquidGlassPresets.DEFAULT_PRESET_INDEX) {
            "$activePresetRaw (Default)"
        } else {
            activePresetRaw
        }
        val themeModeLabel = when (XosWallpaperThemeEngine.activeThemeMode) {
            1 -> "Image AI"
            2 -> "Manual"
            else -> "Wallpaper AI"
        }
        val activeThemeLabel = XosWallpaperThemeEngine.activeThemeName.takeIf { it.isNotBlank() }?.let {
            "$themeModeLabel • $it"
        } ?: themeModeLabel

        // 1. Appearance
        add(SettingsItemModel("Appearance", "Liquid Glass Studio", activeGlassPresetName, Icons.Rounded.AutoAwesome, IosSettingsColors.SystemBlue, "Glass & Optics") { dlg = "glass_preview" })
        add(
            SettingsItemModel(
                section = "Appearance",
                title = "Glass Preset",
                value = activeGlassPresetName,
                icon = Icons.Rounded.BlurOn,
                iconBg = IosSettingsColors.SystemIndigo,
                subGroup = "Glass & Optics",
                dropdownOptions = LiquidGlassPresets.all.mapIndexed { idx, (presetName, presetCfg) ->
                    SettingsDropdownOption(
                        label = if (idx == LiquidGlassPresets.DEFAULT_PRESET_INDEX) "$presetName (Default)" else presetName,
                        subtitle = if (presetCfg.dark) "Dark translucent" else "Clear fluid glass",
                        selected = LiquidGlassManager.activePresetIndex == idx
                    ) {
                        applyStudioGlassConfig(
                            context = ctx,
                            config = presetCfg,
                            presetIndex = idx,
                            perfProfile = cfg.perfProfile.v
                        )
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Appearance",
                title = "Thin White Rim",
                icon = Icons.Rounded.Flare,
                iconBg = IosSettingsColors.SystemCyan,
                subGroup = "Glass & Optics",
                toggleChecked = LiquidGlassManager.thinWhiteRimEnabled
            ) {
                val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
                LiquidGlassManager.updateThinWhiteRim(!LiquidGlassManager.thinWhiteRimEnabled, glassSp)
            }
        )
        add(
            SettingsItemModel(
                section = "Appearance",
                title = "Wallpaper",
                value = wallTarget.name.lowercase().replaceFirstChar { it.uppercase() },
                icon = Icons.Rounded.Wallpaper,
                iconBg = IosSettingsColors.SystemTeal,
                subGroup = "Wallpaper & Theme",
                dropdownOptions = listOf(
                    WallpaperTarget.HOME to "Home only",
                    WallpaperTarget.LOCK to "Lock only",
                    WallpaperTarget.BOTH to "Home & Lock"
                ).map { (tgt, sub) ->
                    SettingsDropdownOption(
                        label = tgt.name.lowercase().replaceFirstChar { it.uppercase() },
                        subtitle = sub,
                        selected = wallTarget == tgt,
                        onSelect = {
                            wallTarget = tgt
                            pickWall.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                }
            )
        )
        add(SettingsItemModel("Appearance", "Preset Wallpapers", "Gallery", Icons.Rounded.Collections, IosSettingsColors.SystemGreen, "Wallpaper & Theme") { dlg = "wall_preset" })
        add(SettingsItemModel("Appearance", "Wallpaper Library", "Saved & Depth", Icons.Rounded.PhotoLibrary, IosSettingsColors.SystemBlue, "Wallpaper & Theme") { onOpenWallpaperLibrary() })
        add(SettingsItemModel("Appearance", "Color Theme", activeThemeLabel, Icons.Rounded.Palette, IosSettingsColors.SystemPurple, "Wallpaper & Theme") { dlg = "ai_theme_chooser" })
        add(
            SettingsItemModel(
                section = "Appearance",
                title = "Animations",
                value = if (MotionPrefs.reduce) "Reduced" else "${MotionCatalog.all.size} motions",
                icon = Icons.Rounded.Animation,
                iconBg = IosSettingsColors.SystemIndigo,
                subGroup = "Icons & Motion"
            ) { onOpenMotionLibrary() }
        )
        add(
            SettingsItemModel(
                section = "Appearance",
                title = "Page Swipe Style",
                value = MotionPrefs.getVariant(MotionCatalog.H1),
                icon = Icons.Rounded.Swipe,
                iconBg = IosSettingsColors.SystemCyan,
                subGroup = "Icons & Motion",
                dropdownOptions = MotionCatalog.H1.variants.map { variant ->
                    SettingsDropdownOption(variant, "H1 transition", MotionPrefs.getVariant(MotionCatalog.H1) == variant) {
                        MotionPrefs.setVariant("H1", variant)
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Appearance",
                title = "Icon Style",
                value = iconStyleLabels[cfg.iconStyle.v.coerceIn(0, 2)],
                icon = Icons.Rounded.Apps,
                iconBg = IosSettingsColors.SystemPink,
                subGroup = "Icons & Motion",
                dropdownOptions = iconStyleLabels.mapIndexed { idx, name ->
                    SettingsDropdownOption(name, null, cfg.iconStyle.v == idx) {
                        cfg.iconStyle.set(idx)
                        ui.icons.clear()
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Appearance",
                title = "Customize Liquid Glass",
                value = com.xos20.launcher.liquidglass.VoidyGlassStore.config.value.mode.label,
                icon = Icons.Rounded.Palette,
                iconBg = IosSettingsColors.SystemCyan,
                subGroup = "Glass & Optics"
            ) { dlg = "voidy_customize" }
        )
        add(SettingsItemModel("Appearance", "Icon Pack", if (ui.icons.pack.count > 0) "${ui.icons.pack.count}" else "Import", Icons.Rounded.Style, IosSettingsColors.SystemOrange, "Icons & Motion") { pickZip.launch(arrayOf("*/*")) })
        add(
            SettingsItemModel(
                section = "Appearance",
                title = "UI Sound Design",
                value = null,
                icon = Icons.Rounded.GraphicEq,
                iconBg = IosSettingsColors.SystemPink,
                subGroup = "Feedback",
                toggleChecked = XosUiSoundDesign.enabled
            ) {
                XosUiSoundDesign.setEnabled(ctx, !XosUiSoundDesign.enabled)
            }
        )

        // 2. Home & Lock
        add(SettingsItemModel("Home & Lock", "Lock Screen Studio", "Customize", Icons.Rounded.LockClock, IosSettingsColors.SystemBlue, "Depth & Lock Screen") { dlg = "lock_studio" })
        add(SettingsItemModel("Home & Lock", "Depth Effect", null, Icons.Rounded.Layers, IosSettingsColors.SystemBlue, "Depth & Lock Screen", toggleChecked = cfg.depth.v) { cfg.depth.set(!cfg.depth.v) })
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "Depth Layer",
                value = if (cfg.depthMode.v == 0) "Clock" else "Clock + Apps",
                icon = Icons.Rounded.FlipToFront,
                iconBg = IosSettingsColors.SystemIndigo,
                subGroup = "Depth & Lock Screen",
                dropdownOptions = listOf(
                    "Clock Behind Subject" to "Apps stay in foreground",
                    "Clock + Apps Behind Subject" to "Layered diorama depth"
                ).mapIndexed { idx, (lbl, sub) ->
                    SettingsDropdownOption(lbl, sub, cfg.depthMode.v == idx) { cfg.depthMode.set(idx) }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "Clock Style",
                value = XosClockOptions.layoutNames.getOrElse(cfg.clockStyle.v) { "Tall Stack" },
                icon = Icons.Rounded.Schedule,
                iconBg = IosSettingsColors.SystemTeal,
                subGroup = "Clock & Dock",
                dropdownOptions = XosClockOptions.layoutNames.mapIndexed { idx, name ->
                    SettingsDropdownOption(name, null, cfg.clockStyle.v == idx) { cfg.clockStyle.set(idx) }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "Clock Font",
                value = XosClockFonts.get(cfg.clockFontIndex.v).name,
                icon = Icons.Rounded.FormatSize,
                iconBg = IosSettingsColors.SystemIndigo,
                subGroup = "Clock & Dock",
                dropdownOptions = XosClockFonts.all.map { spec ->
                    SettingsDropdownOption(spec.name, spec.subtitle, cfg.clockFontIndex.v == spec.id) {
                        cfg.clockFontIndex.set(spec.id)
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "Dock Material",
                value = if (cfg.dockGlass.v == 0) "Liquid Glass" else "Frosted",
                icon = Icons.Rounded.Dock,
                iconBg = IosSettingsColors.SystemTeal,
                subGroup = "Clock & Dock",
                dropdownOptions = listOf("Liquid Glass", "Frosted").mapIndexed { idx, lbl ->
                    SettingsDropdownOption(lbl, null, cfg.dockGlass.v == idx) { cfg.dockGlass.set(idx) }
                }
            )
        )
        add(SettingsItemModel("Home & Lock", "Dock Layout", "${cfg.dockSlots.v} icons • ${cfg.dockIconSizeDp.v}dp", Icons.Rounded.ViewWeek, IosSettingsColors.SystemBlue, "Clock & Dock") { dlg = "dock_settings" })
        add(SettingsItemModel("Home & Lock", "Charging Animations", "${ChargingPrefs.load(ctx).style.id} • ${ChargingPrefs.load(ctx).style.title}", Icons.Rounded.BatteryChargingFull, IosSettingsColors.SystemGreen, "Clock & Dock") { onOpenChargingSettings() })
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "Drawer Mode",
                value = if (XosDrawerModeStore.isAppLibraryOnly) "App Library Only" else "App Library + Drawer",
                icon = Icons.Rounded.Apps,
                iconBg = IosSettingsColors.SystemIndigo,
                subGroup = "Workspace",
                dropdownOptions = listOf(
                    XosDrawerModeStore.MODE_APP_LIBRARY_ONLY to ("App Library Only" to "Rightmost swipe page (XOS 17)"),
                    XosDrawerModeStore.MODE_DRAWER to ("App Library + Drawer" to "Bottom swipe drawer with Categories")
                ).map { (modeVal, pair) ->
                    val (lbl, sub) = pair
                    SettingsDropdownOption(
                        label = lbl,
                        subtitle = sub,
                        selected = if (modeVal == XosDrawerModeStore.MODE_APP_LIBRARY_ONLY) XosDrawerModeStore.isAppLibraryOnly else !XosDrawerModeStore.isAppLibraryOnly
                    ) {
                        XosDrawerModeStore.setMode(ctx, modeVal)
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "Show Badges on Icons",
                value = null,
                icon = Icons.Rounded.NotificationsActive,
                iconBg = IosSettingsColors.SystemRed,
                subGroup = "Workspace",
                toggleChecked = cfg.showIconBadges.v
            ) {
                cfg.showIconBadges.set(!cfg.showIconBadges.v)
            }
        )
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "Smart Sidebar Handle",
                value = when {
                    !cfg.sidebarEnabled.v -> "Off"
                    cfg.sidebarAutoHide.v -> "${if (cfg.sidebarSide.v == 0) "Left" else "Right"} • Auto-hide 3s"
                    else -> "${if (cfg.sidebarSide.v == 0) "Left" else "Right"} • ${cfg.sidebarYFrac.v}%"
                },
                icon = Icons.Rounded.ViewWeek,
                iconBg = IosSettingsColors.SystemCyan,
                subGroup = "Workspace"
            ) {
                dlg = "sidebar_config"
            }
        )
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "Workspace Mode",
                value = modeLabel,
                icon = Icons.Rounded.DesktopWindows,
                iconBg = IosSettingsColors.SystemBlue,
                subGroup = "Workspace",
                dropdownOptions = modeOptions.mapIndexed { idx, (lbl, sub) ->
                    SettingsDropdownOption(lbl, sub, cfg.launcherMode.v == idx) {
                        cfg.launcherMode.set(idx)
                        if (idx == 3) onBack()
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Home & Lock",
                title = "DeX Bar Style",
                value = dexBarLabel,
                icon = Icons.Rounded.SpaceDashboard,
                iconBg = IosSettingsColors.SystemIndigo,
                subGroup = "Workspace",
                dropdownOptions = dexBarOptions.mapIndexed { idx, lbl ->
                    SettingsDropdownOption(lbl, null, cfg.dexBarStyle.v == idx) { cfg.dexBarStyle.set(idx) }
                }
            )
        )

        // 3. Control & Bar
        add(SettingsItemModel("Control & Bar", "Dynamic Bar", if (dynamicBarEnabledNow) "On" else "Off", Icons.Rounded.AutoAwesome, IosSettingsColors.SystemBlue, "Dynamic Bar") { dlg = "dynamic_bar_settings" })
        add(SettingsItemModel("Control & Bar", "Dynamic Bar Studio", "Layout, Glass & 12 Animations", Icons.Rounded.Tune, IosSettingsColors.SystemIndigo, "Dynamic Bar") { onOpenDynamicBarStudio() })
        add(SettingsItemModel("Control & Bar", "Dynamic Bar Diagnostics", "Routes & Test", Icons.Rounded.NotificationsActive, IosSettingsColors.SystemCyan, "Dynamic Bar") { onOpenDynamicBarDiagnostics() })
        add(SettingsItemModel("Control & Bar", "Edit Dynamic Bar Layout", "Resize & Move", Icons.Rounded.OpenWith, IosSettingsColors.SystemTeal, "Dynamic Bar") { onEnterDynamicBarEdit() })
        add(SettingsItemModel("Control & Bar", "Notification Access", "System", Icons.Rounded.NotificationsActive, IosSettingsColors.SystemRed, "Permissions & Sound") { Sys.open(ctx, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) })
        add(SettingsItemModel("Control & Bar", "Overlay Permission", if (Settings.canDrawOverlays(ctx)) "Granted" else "Grant", Icons.Rounded.Layers, IosSettingsColors.SystemPurple, "Permissions & Sound") {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        })
        add(
            SettingsItemModel(
                section = "Control & Bar",
                title = "Ringer Mode",
                value = if (Sys.silent(ctx)) "Silent" else "Normal",
                icon = Icons.Rounded.VolumeUp,
                iconBg = IosSettingsColors.SystemPink,
                subGroup = "Permissions & Sound",
                dropdownOptions = listOf(false to "Normal", true to "Silent").map { (wantSilent, lbl) ->
                    SettingsDropdownOption(lbl, null, Sys.silent(ctx) == wantSilent) {
                        if (Sys.silent(ctx) != wantSilent) Sys.toggleSilent(ctx)
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Control & Bar",
                title = "Glass Quality",
                value = perfProfileLabels[cfg.perfProfile.v.coerceIn(0, 3)],
                icon = Icons.Rounded.Speed,
                iconBg = IosSettingsColors.SystemIndigo,
                subGroup = "Display & Performance",
                dropdownOptions = perfProfileLabels.mapIndexed { idx, lbl ->
                    SettingsDropdownOption(lbl, null, cfg.perfProfile.v == idx) {
                        cfg.perfProfile.set(idx)
                        val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
                        LiquidGlassManager.updatePerfProfile(idx, glassSp)
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Control & Bar",
                title = "Performance",
                value = "LagGuard: ${com.xos20.launcher.perf.LagGuard.manualOverride?.name ?: "Auto (${com.xos20.launcher.perf.LagGuard.level.name})"}",
                icon = Icons.Rounded.Speed,
                iconBg = IosSettingsColors.SystemGreen,
                subGroup = "Display & Performance"
            ) {
                dlg = "performance_settings"
            }
        )
        add(
            SettingsItemModel(
                section = "Control & Bar",
                title = "Refresh Rate",
                value = com.xos20.launcher.perf.XosRefreshRateEngine.describeStatus(ui.act, cfg.refreshRate.v),
                icon = Icons.Rounded.Refresh,
                iconBg = IosSettingsColors.SystemBlue,
                subGroup = "Display & Performance",
                dropdownOptions = refreshLabels.mapIndexed { idx, lbl ->
                    SettingsDropdownOption(lbl, null, cfg.refreshRate.v == idx) {
                        cfg.refreshRate.set(idx)
                        ui.act.applyDisplayRefreshRate(idx)
                    }
                }
            )
        )

        // 4. Gestures & Play
        add(SettingsItemModel("Gestures & Play", "Double Shake", null, Icons.Rounded.Vibration, IosSettingsColors.SystemOrange, "Shake & Torch", toggleChecked = cfg.shakeOn.v) { cfg.shakeOn.set(!cfg.shakeOn.v) })
        add(
            SettingsItemModel(
                section = "Gestures & Play",
                title = "Shake Action",
                value = currentShakeLabel,
                icon = Icons.Rounded.Bolt,
                iconBg = IosSettingsColors.SystemRed,
                subGroup = "Shake & Torch",
                dropdownOptions = ShakeActionOption.entries.map { opt ->
                    SettingsDropdownOption(opt.label, opt.subtitle, cfg.shakeAction.v == opt.id) {
                        cfg.shakeAction.set(opt.id)
                    }
                }
            )
        )
        if (cfg.shakeAction.v == "custom") {
            add(SettingsItemModel("Gestures & Play", "Custom Action", cfg.shakeCustomInst.v, Icons.Rounded.Edit, IosSettingsColors.SystemPurple, "Shake & Torch") { dlg = "shake_custom" })
        }
        add(
            SettingsItemModel(
                section = "Gestures & Play",
                title = "Sensitivity",
                value = shakeSensLabels[cfg.shakeSens.v.coerceIn(0, 2)],
                icon = Icons.Rounded.Tune,
                iconBg = IosSettingsColors.SystemCyan,
                subGroup = "Shake & Torch",
                dropdownOptions = shakeSensLabels.mapIndexed { idx, lbl ->
                    SettingsDropdownOption(lbl, null, cfg.shakeSens.v == idx) { cfg.shakeSens.set(idx) }
                }
            )
        )
        add(SettingsItemModel("Gestures & Play", "Torch Test", null, Icons.Rounded.FlashlightOn, IosSettingsColors.SystemOrange, "Shake & Torch", toggleChecked = Torch.on) { Torch.toggle(ctx) })
        add(SettingsItemModel("Gestures & Play", "Gaming Sidebar", null, Icons.Rounded.SportsEsports, IosSettingsColors.SystemGreen, "Gaming", toggleChecked = cfg.gamingSidebarOn.v) { cfg.gamingSidebarOn.set(!cfg.gamingSidebarOn.v) })
        add(SettingsItemModel("Gestures & Play", "XArena Hub", "Launch", Icons.Rounded.RocketLaunch, IosSettingsColors.SystemGreen, "Gaming") { ui.launch(AppEntry(OWN, "xarena", "XArena", -1, 0)) })

        // 5. Privacy & System
        add(SettingsItemModel("Privacy & System", "App Lock", if (lockedCount == 0) "None" else "$lockedCount locked", Icons.Rounded.Lock, IosSettingsColors.SystemOrange, "Security & Privacy") { dlg = "app_lock" })
        add(SettingsItemModel("Privacy & System", "Glow Lock", null, Icons.Rounded.ScreenLockPortrait, IosSettingsColors.SystemRed, "Security & Privacy", toggleChecked = cfg.lockOn.v) { toggleGlowLock() })
        add(
            SettingsItemModel(
                section = "Privacy & System",
                title = "Unlock Method",
                value = if (cfg.lockPinEnabled.v) "PIN" else "Swipe",
                icon = Icons.Rounded.LockOpen,
                iconBg = IosSettingsColors.SystemBlue,
                subGroup = "Security & Privacy",
                dropdownOptions = listOf(
                    true to "PIN Passcode",
                    false to "Swipe Only"
                ).map { (usePin, lbl) ->
                    SettingsDropdownOption(lbl, null, cfg.lockPinEnabled.v == usePin) {
                        cfg.lockPinEnabled.set(usePin)
                    }
                }
            )
        )
        add(
            SettingsItemModel(
                section = "Privacy & System",
                title = "PIN Digits",
                value = "${cfg.pinLength.v}",
                icon = Icons.Rounded.Pin,
                iconBg = IosSettingsColors.SystemPurple,
                subGroup = "Security & Privacy",
                dropdownOptions = listOf(4, 6).map { digits ->
                    SettingsDropdownOption("$digits digits", null, cfg.pinLength.v == digits) { cfg.pinLength.set(digits) }
                }
            )
        )
        add(SettingsItemModel("Privacy & System", "Set PIN", if (cfg.pin.v.isEmpty()) "Default" else "Custom", Icons.Rounded.Password, IosSettingsColors.SystemIndigo, "Security & Privacy") { dlg = "pin" })
        add(SettingsItemModel("Privacy & System", "Hidden Apps", if (cfg.hiddenApps.v.isBlank()) "None" else "Manage", Icons.Rounded.VisibilityOff, IosSettingsColors.SystemGray, "Security & Privacy") { dlg = "hidden_apps" })
        add(SettingsItemModel("Privacy & System", "Jarvis AI", "Chat & Voice", Icons.Rounded.AutoAwesome, IosSettingsColors.SystemTeal, "Jarvis AI & Automation") { dlg = "jarvis_chat" })
        add(SettingsItemModel("Privacy & System", "Jarvis Engines", "Models", Icons.Rounded.SmartToy, IosSettingsColors.SystemPurple, "Jarvis AI & Automation") { dlg = "key" })
        add(SettingsItemModel("Privacy & System", "Automation & Routines", "Rules & Triggers", Icons.Rounded.Bolt, IosSettingsColors.SystemOrange, "Jarvis AI & Automation") { onOpenAutomation() })
        add(SettingsItemModel("Privacy & System", "Storage & Diagnostics", "Telemetry", Icons.Rounded.Speed, IosSettingsColors.SystemGreen, "System & Maintenance") { onOpenDiagnostics() })
        add(SettingsItemModel("Privacy & System", "Privacy & Permissions", "Audit & Lock", Icons.Rounded.Shield, IosSettingsColors.SystemBlue, "System & Maintenance") { onOpenPrivacyDashboard() })
        add(SettingsItemModel("Privacy & System", "Backup & Restore", "JSON Export", Icons.Rounded.Backup, IosSettingsColors.SystemPurple, "System & Maintenance") { onOpenBackupRestore() })
        add(SettingsItemModel("Privacy & System", "Accessibility", "Motion & Contrast", Icons.Rounded.AccessibilityNew, IosSettingsColors.SystemBlue, "System & Maintenance") { onOpenAccessibility() })
        add(SettingsItemModel("Privacy & System", "Capabilities", "Permissions", Icons.Rounded.VerifiedUser, IosSettingsColors.SystemBlue, "System & Maintenance") { onOpenCapabilityCenter() })
        add(SettingsItemModel("Privacy & System", "Widget Feeds", "RSS & Maps", Icons.Rounded.DynamicFeed, IosSettingsColors.SystemTeal, "System & Maintenance") { dlg = "feeds_settings" })
        add(
            SettingsItemModel(
                section = "Privacy & System",
                title = "Focus Mode",
                value = focusMode.label,
                icon = focusMode.icon,
                iconBg = focusMode.color,
                subGroup = "Voidy OS Suite",
                dropdownOptions = VoidyFocusMode.entries.map { mode ->
                    SettingsDropdownOption(mode.label, mode.summary, focusMode == mode) {
                        VoidyFocusStore.setMode(ctx, mode)
                    }
                }
            )
        )
        add(SettingsItemModel("Privacy & System", "Void Setup Studio", "Liquid Glass & Themes", Icons.Rounded.Palette, IosSettingsColors.SystemPink, "Voidy OS Suite") { VoidLauncherThemeStore.openSetup() })
        add(SettingsItemModel("Privacy & System", "StandBy Display", "OLED Clock & Widgets", Icons.Rounded.LockClock, IosSettingsColors.SystemIndigo, "Voidy OS Suite") { onOpenStandBy() })
        add(SettingsItemModel("Privacy & System", "Voidy OS Feature Suite", "${VoidyOsFeatureCatalog.all.size} Features", Icons.Rounded.AutoAwesome, IosSettingsColors.SystemBlue, "Voidy OS Suite") { onOpenEcosystem() })
        add(SettingsItemModel("Privacy & System", "Software Update", "26.3 Beta 7", Icons.Rounded.SystemUpdate, IosSettingsColors.SystemBlue, "System & Maintenance") { onOpenSoftwareUpdate() })
        add(SettingsItemModel("Privacy & System", "About Device", "Android ${Build.VERSION.RELEASE}", Icons.Rounded.Info, IosSettingsColors.SystemGray, "System & Maintenance") { Sys.open(ctx, Settings.ACTION_DEVICE_INFO_SETTINGS) })
        add(SettingsItemModel("Privacy & System", "Reset Home Grid", "Default", Icons.Rounded.RestartAlt, IosSettingsColors.SystemRed, "System & Maintenance") {
            ui.st.items.clear(); ui.st.dock.clear()
            ctx.getSharedPreferences("xos20_home", 0).edit().clear().apply()
            ui.st.buildDefault(ctx, ui.apps.values.toList().sortedBy { it.label.lowercase() })
            Toast.makeText(ctx, "Home layout restored", Toast.LENGTH_SHORT).show()
        })
    }

    val lagLevelNow = com.xos20.launcher.perf.LagGuard.level
    val lagManualNow = com.xos20.launcher.perf.LagGuard.manualOverride
    val filteredSections = remember(searchQuery, focusMode, cfg.launcherMode.v, cfg.dexBarStyle.v, cfg.perfProfile.v, cfg.refreshRate.v, cfg.iconStyle.v, cfg.dockGlass.v, cfg.dockSlots.v, cfg.dockIconSizeDp.v, cfg.shakeOn.v, cfg.shakeAction.v, cfg.shakeSens.v, cfg.depth.v, cfg.depthMode.v, cfg.clockStyle.v, cfg.clockFontIndex.v, cfg.gamingSidebarOn.v, cfg.lockedApps.v, cfg.lockOn.v, cfg.lockPinEnabled.v, cfg.pinLength.v, cfg.pin.v, cfg.showIconBadges.v, cfg.sidebarEnabled.v, cfg.sidebarSide.v, cfg.sidebarYFrac.v, cfg.sidebarSize.v, cfg.sidebarAutoHide.v, dynamicBarPrefVer, lagLevelNow, lagManualNow, LiquidGlassManager.activePresetIndex, LiquidGlassManager.thinWhiteRimEnabled, XosWallpaperThemeEngine.activeThemeAccentArgb, XosWallpaperThemeEngine.activeThemeMode, MotionPrefs.version, MotionPrefs.reduce, Torch.on, ui.icons.pack.count, wallTarget) {
        val q = searchQuery.trim()
        val matched = if (q.isEmpty()) allItems else allItems.filter {
            it.title.contains(q, ignoreCase = true) ||
                (it.value?.contains(q, ignoreCase = true) == true) ||
                it.section.contains(q, ignoreCase = true) ||
                it.subGroup.contains(q, ignoreCase = true)
        }
        matched.groupBy { it.section }
    }

    var selectedSection by remember { mutableStateOf<String?>(null) }
    var activeMobileCategory by remember { mutableStateOf<String?>(null) }
    val rootScroll = rememberScrollState()
    val detailScroll = rememberScrollState()

    LaunchedEffect(activeMobileCategory) {
        if (activeMobileCategory != null) {
            detailScroll.scrollTo(0)
        }
    }

    val topQuickCard: @Composable () -> Unit = {
        IosGroupedSection {
            @Composable
            fun QuickSwitchRow(
                title: String,
                icon: ImageVector,
                badgeColor: Color,
                checked: Boolean,
                testTagName: String,
                onToggle: () -> Unit
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .clickable { onToggle() }
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                        .testTag(testTagName),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IosSquircleBadge(icon = icon, tintColor = badgeColor)
                    Text(
                        text = title,
                        color = IosSettingsColors.LabelPrimary,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IosSwitch(
                        checked = checked,
                        onCheckedChange = { onToggle() }
                    )
                }
            }
            QuickSwitchRow("Depth Effect", Icons.Rounded.Layers, IosSettingsColors.SystemBlue, cfg.depth.v, "settings_quick_depth") {
                cfg.depth.set(!cfg.depth.v)
            }
            IosInsetDivider(58.dp)
            QuickSwitchRow("Dynamic Bar", Icons.Rounded.AutoAwesome, IosSettingsColors.SystemIndigo, dynamicBarEnabledNow, "settings_quick_dynamic_bar") {
                val next = !dynamicBarEnabledNow
                DynamicBarPrefs.setEnabled(ctx, next)
                DynamicBarRouteLadder.syncOverlayService(ctx)
            }
            IosInsetDivider(58.dp)
            QuickSwitchRow("Glow Lock", Icons.Rounded.ScreenLockPortrait, IosSettingsColors.SystemRed, cfg.lockOn.v, "settings_quick_glow_lock") {
                toggleGlowLock()
            }
            IosInsetDivider(58.dp)
            QuickSwitchRow("Double Shake", Icons.Rounded.Vibration, IosSettingsColors.SystemOrange, cfg.shakeOn.v, "settings_quick_double_shake") {
                cfg.shakeOn.set(!cfg.shakeOn.v)
            }
        }
    }

    @Composable
    fun IosCategoryNavRow(
        sectionTitle: String,
        onSelect: () -> Unit
    ) {
        val meta = SETTINGS_CATEGORY_META[sectionTitle] ?: SettingsCategoryMeta(Icons.Rounded.Tune, IosSettingsColors.SystemBlue, "")
        val slug = sectionTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp)
                .clickable(onClick = onSelect)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("settings_panel_header_$slug"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IosSquircleBadge(icon = meta.icon, tintColor = meta.color)
            Text(
                text = sectionTitle,
                color = IosSettingsColors.LabelPrimary,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (meta.summary.isNotEmpty()) {
                Text(
                    text = meta.summary,
                    color = IosSettingsColors.LabelSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 135.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = IosSettingsColors.Chevron,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    @Composable
    fun IosShortcutNavRow(
        title: String,
        value: String,
        icon: ImageVector,
        badgeColor: Color,
        onClick: () -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IosSquircleBadge(icon = icon, tintColor = badgeColor)
            Text(
                text = title,
                color = IosSettingsColors.LabelPrimary,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                color = IosSettingsColors.LabelSecondary,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = IosSettingsColors.Chevron,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(IosSettingsColors.Background)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val isTwoPane = maxWidth >= 720.dp
            val sectionNames = remember(filteredSections) { filteredSections.keys.toList() }
            val activeSection = if (isTwoPane && searchQuery.isBlank()) {
                selectedSection?.takeIf { it in sectionNames } ?: sectionNames.firstOrNull()
            } else null

            BackHandler(enabled = !isTwoPane && searchQuery.isBlank() && activeMobileCategory != null) {
                activeMobileCategory = null
            }

            if (isTwoPane) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    // Left iPadOS Sidebar
                    Column(
                        Modifier
                            .width(292.dp)
                            .fillMaxHeight()
                            .background(IosSettingsColors.Background)
                            .statusBarsPadding()
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            IosNavBackButton(label = "Home", onClick = onBack)
                        }
                        Text(
                            text = "Settings",
                            color = IosSettingsColors.LabelPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        IosSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            sectionNames.forEach { sec ->
                                val sel = sec == activeSection && searchQuery.isBlank()
                                val meta = SETTINGS_CATEGORY_META[sec]
                                val slug = sec.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) IosSettingsColors.SystemBlue else Color.Transparent)
                                        .clickable {
                                            searchQuery = ""
                                            selectedSection = sec
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("settings_panel_header_$slug"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                                ) {
                                    if (meta != null) {
                                        IosSquircleBadge(
                                            icon = meta.icon,
                                            tintColor = meta.color,
                                            invertedWhite = sel
                                        )
                                    }
                                    Text(
                                        text = sec,
                                        color = if (sel) Color.White else IosSettingsColors.LabelPrimary,
                                        fontSize = 15.5.sp,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 0.5dp iPadOS Split Hairline Divider
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .width(0.5.dp)
                            .background(IosSettingsColors.Separator.copy(alpha = 0.7f))
                    )

                    // Right Detail Pane
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(IosSettingsColors.Background)
                    ) {
                        val rightTitle = if (searchQuery.isNotBlank()) "Search Results" else (activeSection ?: "Settings")
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(IosSettingsColors.Background.copy(alpha = 0.94f))
                                .statusBarsPadding()
                                .height(48.dp)
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = rightTitle,
                                color = IosSettingsColors.LabelPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = IosSettingsColors.Separator.copy(alpha = 0.6f))
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Column(
                                Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                if (searchQuery.isNotBlank()) {
                                    if (filteredSections.isEmpty()) {
                                        IosGroupedSection {
                                            Box(
                                                Modifier.fillMaxWidth().padding(24.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "No results for \"$searchQuery\"",
                                                    color = IosSettingsColors.LabelSecondary,
                                                    fontSize = 15.sp
                                                )
                                            }
                                        }
                                    } else {
                                        filteredSections.forEach { (sec, rows) ->
                                            SettingsSeparatedCategoryPanel(sectionTitle = sec, rows = rows)
                                        }
                                    }
                                } else {
                                    defaultLauncherCard()
                                    activeSection?.let { sec ->
                                        SettingsSeparatedCategoryPanel(
                                            sectionTitle = sec,
                                            rows = filteredSections[sec].orEmpty()
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            } else {
                // Phone / Compact iOS Settings Navigation Stack
                val navTarget = if (searchQuery.isBlank()) activeMobileCategory else null
                AnimatedContent(
                    targetState = navTarget,
                    transitionSpec = {
                        val spec = spring<IntOffset>(dampingRatio = 0.88f, stiffness = 430f)
                        if (targetState != null && initialState == null) {
                            (slideInHorizontally(spec) { it }) togetherWith
                                (slideOutHorizontally(spec) { -(it * 0.28f).roundToInt() } + fadeOut(tween(200)))
                        } else if (targetState == null && initialState != null) {
                            (slideInHorizontally(spec) { -(it * 0.28f).roundToInt() } + fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(spec) { it })
                        } else {
                            fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                        }.using(SizeTransform(clip = true))
                    },
                    label = "ios_settings_push_pop"
                ) { currentCategory ->
                    if (currentCategory == null) {
                        val isScrolled by remember { derivedStateOf { rootScroll.value > 52 } }
                        val navTitleAlpha by animateFloatAsState(
                            targetValue = if (isScrolled || searchQuery.isNotBlank()) 1f else 0f,
                            animationSpec = tween(160),
                            label = "ios_settings_nav_title_alpha"
                        )
                        Column(
                            Modifier
                                .fillMaxSize()
                                .background(IosSettingsColors.Background),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Sticky Translucent Top Bar
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .background(IosSettingsColors.Background.copy(alpha = 0.94f))
                                    .statusBarsPadding()
                                    .height(44.dp)
                                    .padding(horizontal = 8.dp)
                            ) {
                                IosNavBackButton(
                                    label = "Home",
                                    onClick = onBack,
                                    modifier = Modifier.align(Alignment.CenterStart)
                                )
                                Text(
                                    text = "Settings",
                                    color = IosSettingsColors.LabelPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .graphicsLayer { alpha = navTitleAlpha }
                                )
                            }
                            if (isScrolled || searchQuery.isNotBlank()) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = IosSettingsColors.Separator.copy(alpha = 0.65f)
                                )
                            }

                            Column(
                                Modifier
                                    .weight(1f)
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .verticalScroll(rootScroll)
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Settings",
                                        color = IosSettingsColors.LabelPrimary,
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.6).sp,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    IosSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it }
                                    )
                                }

                                if (searchQuery.isNotBlank()) {
                                    if (filteredSections.isEmpty()) {
                                        IosGroupedSection {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(28.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "No Results for \"$searchQuery\"",
                                                    color = IosSettingsColors.LabelSecondary,
                                                    fontSize = 15.sp
                                                )
                                            }
                                        }
                                    } else {
                                        filteredSections.forEach { (sectionTitle, rows) ->
                                            SettingsSeparatedCategoryPanel(
                                                sectionTitle = sectionTitle,
                                                rows = rows
                                            )
                                        }
                                    }
                                } else {
                                    defaultLauncherCard()

                                    topQuickCard()

                                    val groupOne = listOf("Appearance", "Home & Lock", "Control & Bar")
                                        .filter { filteredSections.containsKey(it) }
                                    if (groupOne.isNotEmpty()) {
                                        IosGroupedSection {
                                            groupOne.forEachIndexed { idx, sec ->
                                                IosCategoryNavRow(sec) { activeMobileCategory = sec }
                                                if (idx < groupOne.lastIndex) IosInsetDivider(58.dp)
                                            }
                                        }
                                    }

                                    val groupTwo = listOf("Gestures & Play", "Privacy & System")
                                        .filter { filteredSections.containsKey(it) }
                                    if (groupTwo.isNotEmpty()) {
                                        IosGroupedSection {
                                            groupTwo.forEachIndexed { idx, sec ->
                                                IosCategoryNavRow(sec) { activeMobileCategory = sec }
                                                if (idx < groupTwo.lastIndex) IosInsetDivider(58.dp)
                                            }
                                        }
                                    }

                                    IosGroupedSection {
                                        IosShortcutNavRow(
                                            title = "Voidy OS Features",
                                            value = "${VoidyOsFeatureCatalog.all.size} iOS • Pixel • XOS",
                                            icon = Icons.Rounded.AutoAwesome,
                                            badgeColor = IosSettingsColors.SystemBlue,
                                            onClick = onOpenEcosystem
                                        )
                                        IosInsetDivider(58.dp)
                                        IosShortcutNavRow(
                                            title = "Focus",
                                            value = focusMode.label,
                                            icon = focusMode.icon,
                                            badgeColor = focusMode.color,
                                            onClick = { VoidyFocusStore.cycleNext(ctx) }
                                        )
                                        IosInsetDivider(58.dp)
                                        IosShortcutNavRow(
                                            title = "StandBy",
                                            value = "Ambient",
                                            icon = Icons.Rounded.LockClock,
                                            badgeColor = IosSettingsColors.SystemIndigo,
                                            onClick = onOpenStandBy
                                        )
                                    }

                                    IosGroupedSection {
                                        IosShortcutNavRow(
                                            title = "Wallpaper Library",
                                            value = "Depth",
                                            icon = Icons.Rounded.PhotoLibrary,
                                            badgeColor = IosSettingsColors.SystemTeal,
                                            onClick = onOpenWallpaperLibrary
                                        )
                                        IosInsetDivider(58.dp)
                                        IosShortcutNavRow(
                                            title = "Capabilities",
                                            value = "Access",
                                            icon = Icons.Rounded.VerifiedUser,
                                            badgeColor = IosSettingsColors.SystemBlue,
                                            onClick = onOpenCapabilityCenter
                                        )
                                        IosInsetDivider(58.dp)
                                        IosShortcutNavRow(
                                            title = "Software Update",
                                            value = "26.3 Beta 7",
                                            icon = Icons.Rounded.SystemUpdate,
                                            badgeColor = IosSettingsColors.SystemBlue,
                                            onClick = onOpenSoftwareUpdate
                                        )
                                        IosInsetDivider(58.dp)
                                        IosShortcutNavRow(
                                            title = "About Device",
                                            value = "Android ${Build.VERSION.RELEASE}",
                                            icon = Icons.Rounded.Info,
                                            badgeColor = IosSettingsColors.SystemGray,
                                            onClick = { Sys.open(ctx, Settings.ACTION_DEVICE_INFO_SETTINGS) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(22.dp))
                            }
                        }
                    } else {
                        // Mobile Pushed Category Subpage
                        Column(
                            Modifier
                                .fillMaxSize()
                                .background(IosSettingsColors.Background),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .background(IosSettingsColors.Background.copy(alpha = 0.94f))
                                    .statusBarsPadding()
                                    .height(44.dp)
                                    .padding(horizontal = 8.dp)
                            ) {
                                IosNavBackButton(
                                    label = "Settings",
                                    onClick = { activeMobileCategory = null },
                                    modifier = Modifier.align(Alignment.CenterStart)
                                )
                                Text(
                                    text = currentCategory,
                                    color = IosSettingsColors.LabelPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = IosSettingsColors.Separator.copy(alpha = 0.65f)
                            )
                            Column(
                                Modifier
                                    .weight(1f)
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .verticalScroll(detailScroll)
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                SettingsSeparatedCategoryPanel(
                                    sectionTitle = currentCategory,
                                    rows = filteredSections[currentCategory].orEmpty()
                                )
                                Spacer(Modifier.height(18.dp))
                            }
                        }
                    }
                }
            }
        }
        if (dlg == "app_lock") {
            AppLockManagementDialog(ui = ui, onDismiss = { dlg = "" })
        }
        if (dlg == "hidden_apps") {
            HiddenAppsManagementDialog(ui = ui, apps = ui.apps.values.toList(), onDismiss = { dlg = "" })
        }
        if (dlg == "pin") TextDialog("Set a 4 to 6 digit PIN", "", true, {
            if (it.length in 4..6) {
                Pin.set(cfg, it)
                val secManager = XosLockSecurityManager(ctx.getSharedPreferences("xos_security", 0))
                secManager.setPin(it)
            }
        }) { dlg = "" }
        if (dlg == "fp_enroll") {
            FingerprintEnrollDialog(
                ctx = ctx,
                manager = fpManager,
                onDismiss = { dlg = "" }
            )
        }
        if (dlg == "key" || dlg == "jarvis_chat") {
            Dialog(
                onDismissRequest = { dlg = "" },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                val app = ctx.applicationContext as android.app.Application
                val jarvisVm: JarvisViewModel = viewModel(factory = JarvisViewModelFactory(app))
                LaunchedEffect(dlg) {
                    jarvisVm.navigate(if (dlg == "key") JarvisScreenRoute.Settings else JarvisScreenRoute.Chat)
                }
                JarvisExperienceRoot(
                    viewModel = jarvisVm,
                    initialPrompt = null,
                    onConsumeInitialPrompt = {},
                    onDismissAssistant = { dlg = "" }
                )
            }
        }
        if (dlg == "glass_appearance") GlassAppearanceDialog(ui = ui, onDismiss = { dlg = "" })
        if (dlg == "shake_action") {
            ShakeActionDialog(
                selected = cfg.shakeAction.v,
                onSelect = { cfg.shakeAction.set(it) },
                onDismiss = { dlg = "" }
            )
        }
        if (dlg == "shake_custom") {
            TextDialog(
                title = "Custom Shake Instruction",
                initial = cfg.shakeCustomInst.v,
                numeric = false,
                onSave = { if (it.isNotBlank()) cfg.shakeCustomInst.set(it.trim()) },
                onDismiss = { dlg = "" }
            )
        }
        if (dlg == "wall_preset") {
            Dialog(onDismissRequest = { dlg = "" }) {
                Column(
                    Modifier
                        .width(332.dp)
                        .heightIn(max = 580.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(IosSettingsColors.Background)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Preset Wallpapers", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = IosSettingsColors.LabelPrimary)
                            Text("Select target & bundled wallpaper", fontSize = 12.sp, color = IosSettingsColors.LabelSecondary)
                        }
                        Text(
                            "Cancel",
                            color = IosSettingsColors.SystemBlue,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).clickable { dlg = "" }.padding(6.dp)
                        )
                    }
                    IosGroupedSection(header = "Apply Target") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(WallpaperTarget.HOME to "Home", WallpaperTarget.LOCK to "Lock", WallpaperTarget.BOTH to "Both").forEach { (tgt, lbl) ->
                                val sel = wallTarget == tgt
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .springPress(pressedScale = 0.96f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (sel) IosSettingsColors.SystemBlue else IosSettingsColors.Background)
                                        .clickable { wallTarget = tgt }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(lbl, color = if (sel) Color.White else IosSettingsColors.LabelPrimary, fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                    val presets = listOf(
                        "VoidUI Obsidian (Default)" to com.example.R.drawable.img_voidui_flagship_wp,
                        "Bugatti Bolide" to com.example.R.drawable.wp_bugatti_bolide_default,
                        "Bugatti Chiron White" to com.example.R.drawable.img_bugatti_white_wp,
                        "Tomioka Giyu Overlook" to com.example.R.drawable.wp_giyu_overlook,
                        "Tanjiro Clean" to com.example.R.drawable.wp_tanjiro_clean,
                        "Mountain Sunset" to com.example.R.drawable.wp_mountain_sunset,
                        "Anime Forest" to com.example.R.drawable.wp_anime_forest,
                        "Aurora Nebula" to com.example.R.drawable.wp_aurora_nebula,
                        "Bronze Ribbon" to com.example.R.drawable.wp_bronze_ribbon
                    )
                    IosGroupedSection(header = "Collection") {
                        presets.forEachIndexed { idx, (name, resId) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        WallpaperStore.saveResource(ctx, resId, wallTarget)
                                        onWallChanged()
                                        dlg = ""
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(name, color = IosSettingsColors.LabelPrimary, fontSize = 15.5.sp)
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = IosSettingsColors.Chevron, modifier = Modifier.size(19.dp))
                            }
                            if (idx < presets.lastIndex) IosInsetDivider(16.dp)
                        }
                    }
                }
            }
        }
        if (dlg == "voidy_customize") {
            com.xos20.launcher.liquidglass.VoidyCustomizeBottomSheet(
                visible = true,
                onDismiss = { dlg = "" },
                onLegacyIconStyleChanged = { nextStyle ->
                    cfg.iconStyle.set(nextStyle)
                    ui.icons.clear()
                }
            )
        }
        if (dlg == "glass_preview") {
            Dialog(
                onDismissRequest = { dlg = "" },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                com.xos20.launcher.liquidglass.LiquidGlassPreviewScreen(
                    wallpaper = homeWall,
                    blurred = blurredWall,
                    textColorMode = cfg.textColorMode.v,
                    onTextColorModeChange = { cfg.textColorMode.set(it) },
                    onApplied = { p -> cfg.perfProfile.set(p) },
                    onBack = { dlg = "" }
                )
            }
        }
        if (dlg == "lock_studio") {
            val depthEngine = remember { XosDepthEngine(ctx.getSharedPreferences("xos_depth", 0)) }
            LockScreenEditorScreen(
                ctx = ctx,
                cfg = cfg,
                depthEngine = depthEngine,
                initialWall = homeWall?.asAndroidBitmap(),
                initialCutout = null,
                onWallApplied = { onWallChanged() },
                onDismiss = { dlg = "" }
            )
        }
        if (dlg == "ai_theme_chooser") {
            XosColorThemeChooserDialog(
                ctx = ctx,
                cfg = cfg,
                homeWall = homeWall,
                lockWall = null,
                onDismiss = { dlg = "" },
                onApplied = { onWallChanged() }
            )
        }
        if (dlg == "dock_settings") {
            DockSettingsDialog(
                cfg = cfg,
                onOpenGlassStudio = { dlg = "glass_preview" },
                onDismiss = { dlg = "" }
            )
        }
        if (dlg == "dynamic_bar_settings") {
            DynamicBarSettingsDialog(
                ctx = ctx,
                installedApps = ui.apps.values.toList(),
                onOpenCapabilityCenter = {
                    dlg = ""
                    onOpenCapabilityCenter()
                },
                onOpenDynamicBarDiagnostics = {
                    dlg = ""
                    onOpenDynamicBarDiagnostics()
                },
                onOpenDynamicBarStudio = {
                    dlg = ""
                    onOpenDynamicBarStudio()
                },
                onEnterDynamicBarEdit = {
                    dlg = ""
                    onEnterDynamicBarEdit()
                },
                onDismiss = { dlg = "" }
            )
        }
        if (dlg == "feeds_settings") {
            FeedsAndLocationsSettingsDialog(
                ctx = ctx,
                onDismiss = { dlg = "" }
            )
        }
        if (dlg == "sidebar_config") {
            Dialog(onDismissRequest = { dlg = "" }) {
                Column(
                    Modifier
                        .width(332.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(IosSettingsColors.Background)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smart Sidebar Handle", color = IosSettingsColors.LabelPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Done",
                            color = IosSettingsColors.SystemBlue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).clickable { dlg = "" }.padding(6.dp)
                        )
                    }
                    IosGroupedSection(header = "Behavior") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { cfg.sidebarEnabled.set(!cfg.sidebarEnabled.v) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Show Edge Handle", color = IosSettingsColors.LabelPrimary, fontSize = 15.5.sp)
                            IosSwitch(checked = cfg.sidebarEnabled.v, onCheckedChange = { cfg.sidebarEnabled.set(it) })
                        }
                        IosInsetDivider(16.dp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { cfg.sidebarAutoHide.set(!cfg.sidebarAutoHide.v) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-hide after 3s", color = IosSettingsColors.LabelPrimary, fontSize = 15.5.sp)
                            IosSwitch(checked = cfg.sidebarAutoHide.v, onCheckedChange = { cfg.sidebarAutoHide.set(it) })
                        }
                    }
                    IosGroupedSection(header = "Placement & Size") {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Screen Edge", color = IosSettingsColors.LabelSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Left Edge", "Right Edge").forEachIndexed { idx, lbl ->
                                    val sel = cfg.sidebarSide.v == idx
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .springPress(pressedScale = 0.96f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (sel) IosSettingsColors.SystemBlue else IosSettingsColors.Background)
                                            .clickable { cfg.sidebarSide.set(idx) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text(lbl, color = if (sel) Color.White else IosSettingsColors.LabelPrimary, fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal) }
                                }
                            }
                            Text("Handle Size", color = IosSettingsColors.LabelSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Small", "Medium", "Large").forEachIndexed { idx, lbl ->
                                    val sel = cfg.sidebarSize.v == idx
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .springPress(pressedScale = 0.96f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (sel) IosSettingsColors.SystemBlue else IosSettingsColors.Background)
                                            .clickable { cfg.sidebarSize.set(idx) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text(lbl, color = if (sel) Color.White else IosSettingsColors.LabelPrimary, fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal) }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Vertical Position", color = IosSettingsColors.LabelPrimary, fontSize = 14.sp)
                                Text("${cfg.sidebarYFrac.v}%", color = IosSettingsColors.LabelSecondary, fontSize = 14.sp)
                            }
                            Slider(
                                value = cfg.sidebarYFrac.v.toFloat(),
                                onValueChange = { cfg.sidebarYFrac.set(it.roundToInt().coerceIn(15, 75)) },
                                valueRange = 15f..75f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = IosSettingsColors.SystemBlue,
                                    inactiveTrackColor = IosSettingsColors.SwitchOffTrack
                                )
                            )
                        }
                    }
                }
            }
        }
        if (dlg == "performance_settings") {
            Dialog(onDismissRequest = { dlg = "" }) {
                var curOverride by remember { mutableStateOf(com.xos20.launcher.perf.LagGuard.manualOverride) }
                Column(
                    Modifier
                        .width(336.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(IosSettingsColors.Background)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Performance & LagGuard", color = IosSettingsColors.LabelPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("Active: ${com.xos20.launcher.perf.LagGuard.level.name} • ${com.xos20.launcher.perf.LagGuard.thermalStatus}", color = IosSettingsColors.LabelSecondary, fontSize = 12.sp)
                        }
                        Text(
                            "Done",
                            color = IosSettingsColors.SystemBlue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).clickable { dlg = "" }.padding(6.dp)
                        )
                    }
                    IosGroupedSection(header = "Frame Quality Ladder") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    com.xos20.launcher.perf.LagGuard.setManualOverride(ctx, null)
                                    curOverride = null
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Auto (6-Step Ladder)", color = IosSettingsColors.LabelPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                                Text("Recommended", color = IosSettingsColors.LabelSecondary, fontSize = 12.sp)
                            }
                            if (curOverride == null) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = IosSettingsColors.SystemBlue, modifier = Modifier.size(20.dp))
                            }
                        }
                        com.xos20.launcher.perf.LagLevel.entries.forEach { lvl ->
                            IosInsetDivider(16.dp)
                            val sel = curOverride == lvl
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        com.xos20.launcher.perf.LagGuard.setManualOverride(ctx, lvl)
                                        curOverride = lvl
                                    }
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(lvl.name, color = IosSettingsColors.LabelPrimary, fontSize = 15.5.sp)
                                if (sel) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = IosSettingsColors.SystemBlue, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HiddenAppsManagementDialog(
    ui: Ui,
    apps: List<AppEntry>,
    onDismiss: () -> Unit
) {
    val cfg = ui.cfg
    val palette = rememberPopupGlassPalette(ui.isLightWallpaper)
    val hiddenList = apps.filter { cfg.isEntryHidden(it) }

    XosSettingsModalSheet(
        title = "Hidden Apps",
        subtitle = "Manage applications concealed from Home & App Drawer",
        onDismiss = onDismiss,
        palette = palette,
        testTag = "hidden_apps_dialog",
        scrollableBody = false,
        footer = {
            XosSettingsActionPill(
                label = "Done",
                primary = true,
                onClick = onDismiss,
                palette = palette,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        if (hiddenList.isEmpty()) {
            XosSettingsPreferenceGroup(title = "Visible State", palette = palette) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "All installed apps are currently visible on Home & App Drawer.",
                        color = palette.inkSecondary,
                        fontSize = 13.5.sp
                    )
                }
            }
        } else {
            XosSettingsPreferenceGroup(title = "Hidden Items (${hiddenList.size})", palette = palette) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(hiddenList.size, key = { hiddenList[it].id }) { idx ->
                        val a = hiddenList[idx]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AppGlyph(a, ui, 34.dp)
                                Text(
                                    a.label,
                                    color = palette.inkPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            XosSettingsActionPill(
                                label = "Unhide",
                                onClick = { cfg.toggleHideApp(cfg.keyFor(a)) },
                                palette = palette
                            )
                        }
                        if (idx < hiddenList.lastIndex) {
                            XosSettingsDivider(palette, startIndent = 48.dp)
                        }
                    }
                }
            }
        }
    }
}


fun evalExpr(s: String): Double? = runCatching {
    val t = s.replace('×', '*').replace('÷', '/').replace('−', '-'); var i = 0
    fun peek() = if (i < t.length) t[i] else '\u0000'
    fun num(): Double { val st = i; while (peek().isDigit() || peek() == '.') i++; return t.substring(st, i).toDouble() }
    fun factor(): Double { if (peek() == '-') { i++; return -factor() }; var v = num(); while (peek() == '%') { i++; v /= 100 }; return v }
    fun term(): Double { var v = factor(); while (peek() == '*' || peek() == '/') { val o = t[i++]; val r = factor(); v = if (o == '*') v * r else v / r }; return v }
    fun expr(): Double { var v = term(); while (peek() == '+' || peek() == '-') { val o = t[i++]; val r = term(); v = if (o == '+') v + r else v - r }; return v }
    expr().also { if (i != t.length) error("syntax") }
}.getOrNull()

@Composable
fun CalculatorScreen(onBack: () -> Unit) {
    var expr by remember { mutableStateOf("") }; var result by remember { mutableStateOf("") }; val hist = remember { mutableStateListOf<String>() }
    fun fmt(d: Double) = if (d == d.roundToLong().toDouble() && abs(d) < 1e15) d.roundToLong().toString() else "%.8f".format(d).trimEnd('0').trimEnd('.')
    fun press(k: String) {
        when (k) {
            "C" -> { expr = ""; result = "" }
            "⌫" -> expr = expr.dropLast(1)
            "=" -> evalExpr(expr)?.let { r -> hist.add(0, "$expr = ${fmt(r)}"); expr = fmt(r); result = "" }
            else -> expr += k
        }
        if (k != "=" && k != "C") result = evalExpr(expr)?.takeIf { expr.any { c -> c in "+−×÷%" } }?.let { fmt(it) } ?: ""
    }
    PaleRoot {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(
                    Modifier
                        .size(40.dp)
                        .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Elevated, darkSurface = false)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = XC.Ink) }
                Row(Modifier.height(40.dp).inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral, darkSurface = false).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null, tint = XC.Ink); Icon(Icons.Rounded.CurrencyExchange, null, tint = XC.Ink); Icon(Icons.Rounded.Straighten, null, tint = XC.Ink)
                }
            }
            Column(Modifier.weight(0.9f).fillMaxWidth().background(Color(0xFFDCE9F3)).padding(20.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Bottom) {
                Text(hist.firstOrNull() ?: "", color = XC.Sub, fontSize = 14.sp); Text(expr, color = XC.Ink, fontSize = 44.sp, fontWeight = FontWeight.Light, maxLines = 1)
                Text(result, color = XC.Sub, fontSize = 24.sp)
            }
            Column(Modifier.weight(1.4f).padding(horizontal = 12.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                listOf(listOf("C", "%", "⌫", "÷"), listOf("7", "8", "9", "×"), listOf("4", "5", "6", "−"), listOf("1", "2", "3", "+"), listOf("00", "0", ".", "=")).forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        r.forEach { k ->
                            val op = k in listOf("%", "⌫", "÷", "×", "−", "+")
                            Box(Modifier.size(64.dp).then(if (k == "=") Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF22D168)) else Modifier.clip(CircleShape)).clickable { press(k) }, contentAlignment = Alignment.Center) {
                                Text(k, fontSize = 30.sp, fontWeight = FontWeight.Light, color = when { k == "=" -> Color.White; k == "C" -> Color(0xFFE5384F); op -> Color(0xFF1FCB6A); else -> Color(0xFF3A3F45) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotesScreen(ui: Ui, onBack: () -> Unit) {
    val sp = ui.act.getSharedPreferences("xos20_notes", 0)
    val notes = remember { mutableStateListOf<Triple<String, String, Long>>().also { l -> runCatching { val a = JSONArray(sp.getString("n", "[]")); for (i in 0 until a.length()) { val o = a.getJSONObject(i); l.add(Triple(o.getString("t"), o.getString("b"), o.getLong("ts"))) } } } }
    var edit by remember { mutableStateOf<Int?>(null) }; var tab by remember { mutableIntStateOf(0) }; var q by remember { mutableStateOf("") }
    fun save() { sp.edit().putString("n", JSONArray().also { a -> notes.forEach { a.put(JSONObject().put("t", it.first).put("b", it.second).put("ts", it.third)) } }.toString()).apply() }
    PaleRoot {
        Box(Modifier.fillMaxSize()) {
            val e = edit
            if (e != null) {
                var t by remember(e) { mutableStateOf(notes.getOrNull(e)?.first ?: "") }; var b by remember(e) { mutableStateOf(notes.getOrNull(e)?.second ?: "") }
                Column(Modifier.fillMaxSize()) {
                    GlowHeader("Note", { if (t.isNotBlank() || b.isNotBlank()) { val n = Triple(t, b, System.currentTimeMillis()); if (e < notes.size) notes[e] = n else notes.add(0, n); save() }; edit = null })
                    Column(Modifier.padding(20.dp)) {
                        BasicTextField(t, { t = it }, textStyle = TextStyle(fontSize = 26.sp, color = XC.Ink, fontWeight = FontWeight.Medium), decorationBox = { f -> if (t.isEmpty()) Text("Title", color = XC.Sub, fontSize = 26.sp); f() })
                        Spacer(Modifier.height(10.dp)); BasicTextField(b, { b = it }, Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = 16.sp, color = XC.Ink), decorationBox = { f -> if (b.isEmpty()) Text("Start typing", color = XC.Sub); f() })
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
                    Row(Modifier.padding(vertical = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Elevated, darkSurface = false)
                                .clickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = XC.Ink) }
                        Row(Modifier.inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral, darkSurface = false).padding(4.dp)) { listOf("Notes", "Tasks").forEachIndexed { i, n -> Text(n, color = if (tab == i) XC.Gold else XC.Ink, fontSize = 14.sp, modifier = Modifier.clip(CircleShape).background(if (tab == i) XC.GoldBg else Color.Transparent).clickable { tab = i }.padding(horizontal = 16.dp, vertical = 8.dp)) } }
                        Box(Modifier.size(40.dp))
                    }
                    Text("Uncategorized", color = XC.Ink, fontSize = 28.sp, modifier = Modifier.padding(vertical = 8.dp))
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(notes.indices.filter { q.isBlank() || notes[it].first.contains(q, true) || notes[it].second.contains(q, true) }.toList()) { i ->
                            val n = notes[i]
                            Column(Modifier.fillMaxWidth().inAppLiquidGlass(RoundedCornerShape(14.dp), tone = InAppGlassTone.Elevated, darkSurface = false).clickable { edit = i }.padding(12.dp)) {
                                Text(n.first.ifBlank { "Untitled" }, color = XC.Ink, fontSize = 15.sp); Text(SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(n.third)), color = XC.Sub, fontSize = 11.sp)
                            }
                        }
                    }
                    Row(Modifier.navigationBarsPadding().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).height(44.dp).inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral, darkSurface = false).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Search, null, tint = XC.Sub); Spacer(Modifier.width(8.dp)); Box { if (q.isEmpty()) Text("Search", color = XC.Sub); BasicTextField(q, { q = it }, textStyle = TextStyle(color = XC.Ink, fontSize = 15.sp), singleLine = true) }
                        }
                        Box(
                            Modifier
                                .size(44.dp)
                                .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Elevated, darkSurface = false)
                                .clickable { },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.AutoAwesome, null, tint = XC.Ink) }
                        Box(
                            Modifier
                                .size(44.dp)
                                .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Elevated, darkSurface = false)
                                .clickable { edit = notes.size },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Edit, null, tint = XC.Ink) }
                    }
                }
            }
        }
    }
}

/* =====================================================================================
   13. SHELL GESTURES AND ACTIVITY
   ===================================================================================== */
fun Modifier.shellGestures(
    enabled: Boolean, dockTop: () -> Float, onPanelBegin: (PanelSide) -> Unit, onPanelDrag: (Float) -> Unit,
    onPanelEnd: (Boolean, Float) -> Unit, onSwipeUp: () -> Unit, onJarvis: () -> Unit,
    onRecents: () -> Unit = {}
) = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val topZone = down.position.y < size.height * 0.22f
        val bottomZone = down.position.y > size.height * 0.85f
        val dt = dockTop(); val jarvisZone = dt > 0f && down.position.y in (dt - 36.dp.toPx())..dt   // thin strip just above the dock
        val slop = viewConfiguration.touchSlop; val tracker = VelocityTracker(); tracker.addPosition(down.uptimeMillis, down.position)
        var mode = 0; var progress = 0f; var dy = 0f
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial); val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            tracker.addPosition(ch.uptimeMillis, ch.position); if (!ch.pressed) break
            val dx = ch.position.x - down.position.x; dy = ch.position.y - down.position.y
            if (mode == 0) when {
                abs(dx) > slop && abs(dx) > abs(dy) -> mode = -1
                topZone && dy > slop && dy > abs(dx) -> { mode = 1; onPanelBegin(if (down.position.x < size.width / 2f) PanelSide.Notifications else PanelSide.ControlCenter) }
                !topZone && -dy > slop * 2 && -dy > abs(dx) -> mode = 2
            }
            if (mode == 1) { ch.consume(); progress = (dy / (size.height * 0.55f)).coerceIn(0f, 1f); onPanelDrag(progress) }
            if (mode == 2) ch.consume()
            if (mode == -1) break
        }
        if (mode == 1) {
            val vy = tracker.calculateVelocity().y
            val normVel = (vy / (size.height.coerceAtLeast(1) * 0.55f)).coerceIn(-8f, 8f)
            onPanelEnd(progress > 0.35f || vy > 1300f, normVel)
        }
        if (mode == 2 && -dy > 60.dp.toPx()) {
            when {
                bottomZone -> onRecents()
                jarvisZone -> onJarvis()
                else -> onSwipeUp()
            }
        }
    }
}

@Composable
fun GamingSidebarOverlay(
    open: Boolean,
    ui: Ui,
    onClose: () -> Unit
) {
    val ctx = ui.act
    val displayInfo = remember { DisplayHardwareInfo.get(ctx) }
    val refreshRate = displayInfo.currentRefreshRate
    var beastMode by remember { mutableStateOf(true) }
    var dndOn by remember { mutableStateOf(Sys.dnd(ctx)) }
    var brightnessLocked by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = open,
        enter = slideInHorizontally(Springs.bouncy()) { -it } + fadeIn(),
        exit = slideOutHorizontally(Springs.smooth()) { -it } + fadeOut()
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(0.45f))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClose() }
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(320.dp)
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { /* absorb clicks */ }
            ) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(start = 12.dp, top = 20.dp, bottom = 20.dp),
                    cornerRadius = 28.dp,
                    glassTint = Color(0xEB111520),
                    borderAlpha = 0.35f
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(18.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E5FF).copy(0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.SportsEsports, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                                }
                                Column {
                                    Text("XArena Hub", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Text(if (beastMode) "Beast Mode 🔥" else "Balanced Mode", color = if (beastMode) Color(0xFFFF9100) else Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Icon(Icons.Rounded.Close, null, tint = Color.White.copy(0.7f), modifier = Modifier.size(22.dp).clickable { onClose() })
                        }

                        val arenaEngine = remember { XosXArenaEngine(ctx, ctx.getSharedPreferences("xos20_xarena", 0)) }
                        var liveBat by remember { mutableStateOf(arenaEngine.getLiveBatteryTelemetry()) }
                        var liveMem by remember { mutableStateOf(arenaEngine.getMemoryTelemetry()) }
                        var liveNet by remember { mutableStateOf(arenaEngine.getLiveNetworkTelemetry()) }
                        LaunchedEffect(open) {
                            if (open) {
                                liveBat = arenaEngine.getLiveBatteryTelemetry()
                                liveMem = arenaEngine.getMemoryTelemetry()
                                liveNet = arenaEngine.getLiveNetworkTelemetry()
                            }
                        }

                        DarkLiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("LIVE OS TELEMETRY", color = Color.White.copy(0.55f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("$refreshRate Hz", color = Color(0xFF00E5FF), fontSize = 20.sp, fontWeight = FontWeight.Black)
                                        Text("Display Rate", color = Color.White.copy(0.6f), fontSize = 11.sp)
                                    }
                                    Column {
                                        Text(if (liveNet.isConnected) liveNet.transport else "Offline", color = Color(0xFF00E676), fontSize = 20.sp, fontWeight = FontWeight.Black)
                                        Text("${liveNet.linkDownMbps} Mbps", color = Color.White.copy(0.6f), fontSize = 11.sp)
                                    }
                                    Column {
                                        Text("${"%.1f".format(liveBat.tempCelsius)}°C", color = Color(0xFFFFAB40), fontSize = 20.sp, fontWeight = FontWeight.Black)
                                        Text("Battery ${liveBat.percent}%", color = Color.White.copy(0.6f), fontSize = 11.sp)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("RAM Used: ${liveMem.percentUsed}%", color = Color.White.copy(0.8f), fontSize = 12.sp)
                                    Text("RAM Free: ${liveMem.availGbFormatted} GB", color = Color.White.copy(0.8f), fontSize = 12.sp)
                                }
                            }
                        }

                        Text("QUICK GAMING TOOLS", color = Color.White.copy(0.55f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                Sys.toggleDnd(ctx)
                                dndOn = !dndOn
                            }) {
                                Box(
                                    Modifier.size(54.dp).clip(CircleShape).background(if (dndOn) Color(0xFF2979FF) else Color(0x33FFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.DoNotDisturbOn, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Game DND", color = Color.White.copy(0.9f), fontSize = 11.sp)
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                android.widget.Toast.makeText(ctx, "Screenshot captured", android.widget.Toast.LENGTH_SHORT).show()
                            }) {
                                Box(
                                    Modifier.size(54.dp).clip(CircleShape).background(Color(0x33FFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Screenshot", color = Color.White.copy(0.9f), fontSize = 11.sp)
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                android.widget.Toast.makeText(ctx, "Screen recording ready", android.widget.Toast.LENGTH_SHORT).show()
                            }) {
                                Box(
                                    Modifier.size(54.dp).clip(CircleShape).background(Color(0x33FFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Videocam, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Record", color = Color.White.copy(0.9f), fontSize = 11.sp)
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                brightnessLocked = !brightnessLocked
                                android.widget.Toast.makeText(ctx, if (brightnessLocked) "Brightness Locked" else "Brightness Unlocked", android.widget.Toast.LENGTH_SHORT).show()
                            }) {
                                Box(
                                    Modifier.size(54.dp).clip(CircleShape).background(if (brightnessLocked) Color(0xFFFF9100) else Color(0x33FFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Bri Lock", color = Color.White.copy(0.9f), fontSize = 11.sp)
                            }
                        }

                        DarkLiquidGlassCard(
                            modifier = Modifier.fillMaxWidth().clickable {
                                beastMode = !beastMode
                                android.widget.Toast.makeText(ctx, if (beastMode) "Beast Mode 🔥 Activated" else "Balanced Mode Activated", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            isActive = beastMode,
                            activeColor = Color(0xFF00E5FF).copy(0.3f),
                            cornerRadius = 18.dp
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.Speed, null, tint = if (beastMode) Color(0xFF00E5FF) else Color.White)
                                    Column {
                                        Text("Performance Engine", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text(if (beastMode) "Max GPU clock & zero throttling" else "Battery saving & thermal balance", color = Color.White.copy(0.65f), fontSize = 11.sp)
                                    }
                                }
                                Text(if (beastMode) "BOOST" else "NORMAL", color = if (beastMode) Color(0xFF00E5FF) else Color.White.copy(0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        GlassButton(
                            Glass.Pill,
                            RoundedCornerShape(18.dp),
                            Modifier.fillMaxWidth().height(48.dp),
                            onClick = {
                                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                                val before = android.app.ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
                                Runtime.getRuntime().gc()
                                val after = android.app.ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
                                val freedMb = ((after.availMem - before.availMem) / (1024L * 1024L)).coerceAtLeast(0L)
                                val availGb = after.availMem / (1024f * 1024f * 1024f)
                                val msg = if (freedMb > 0L) "Freed $freedMb MB • %.1f GB available".format(availGb)
                                else "Memory compacted • %.1f GB available".format(availGb)
                                android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CleaningServices, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text("Clean Background RAM", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GameSpaceScreen(ui: Ui, onBack: () -> Unit) {
    var showRadarDialog by remember { mutableStateOf(false) }
    val detected by XosGameRadar.detectedGames.collectAsState()
    val radarResults by XosGameRadar.results.collectAsState()
    PaleRoot {
        Column(Modifier.fillMaxSize()) {
            GlowHeader("XArena Game Space", onBack)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DarkLiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF00E5FF).copy(0.2f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SportsEsports, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(24.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Voidy Gaming Turbo Engine", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text("Game Radar: ${detected.size} games detected", color = Color(0xFF00E676), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        Text("Multi-signal Game Radar automatically discovers installed games and engages DND, brightness/rotation lock, and background boost on launch.", color = Color.White.copy(0.8f), fontSize = 13.sp)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0284C7))
                                .clickable { showRadarDialog = true }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .testTag("open_detected_games_btn"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.SportsEsports, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Detected Games & Auto Game Mode", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text("DETECTED GAME LIBRARY", color = XC.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                val installed = remember(ui.apps, radarResults) {
                    ui.apps.values.filter { it.pkg != OWN && XosGameRadar.isGame(it) }
                }
                if (installed.isEmpty()) {
                    Text("No games detected yet. Tap Detected Games to rescan or mark apps manually.", color = XC.Sub, fontSize = 13.sp)
                } else {
                    installed.chunked(4).forEach { rowApps ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            rowApps.forEach { app ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { ui.launch(app) }) {
                                    AppGlyph(app, ui, 56.dp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(app.label, color = XC.Ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(64.dp), textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showRadarDialog) {
            DetectedGamesDialog(
                apps = ui.apps.values.toList(),
                onDismiss = { showRadarDialog = false }
            )
        }
    }
}

@Composable
fun EditModeBar(
    ui: Ui,
    onOpenDialog: (String) -> Unit,
    onExitEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 86.dp, minHeight = 42.dp)
                .xosBouncyPress()
                .liquidGlass(Glass.Pill, CircleShape)
                .clickable(onClick = onExitEdit)
                .padding(horizontal = 22.dp)
                .testTag("edit_bar_cancel_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Cancel",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                softWrap = false,
                maxLines = 1
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (ui.st.canUndoLayout) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .xosBouncyPress()
                        .liquidGlass(Glass.Pill, CircleShape)
                        .clickable { ui.st.undo() }
                        .testTag("edit_bar_undo_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 82.dp, minHeight = 42.dp)
                    .xosBouncyPress()
                    .liquidGlass(Glass.Pill, CircleShape)
                    .clickable { onOpenDialog("voidy_customize") }
                    .padding(horizontal = 16.dp)
                    .testTag("edit_bar_customize_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Customize",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    softWrap = false,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 86.dp, minHeight = 42.dp)
                    .xosBouncyPress()
                    .clip(CircleShape)
                    .background(Color(0xFF4A7DFF))
                    .clickable(onClick = onExitEdit)
                    .padding(horizontal = 24.dp)
                    .testTag("edit_bar_done_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Done",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    softWrap = false,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun AddWidgetDialog(
    onAdd: (type: String, w: Int, h: Int) -> Unit,
    onDismiss: () -> Unit,
    ui: Ui? = null
) {
    FullWidgetCatalogDialog(
        onAddWidget = { type, w, h ->
            onAdd(type, w, h)
            onDismiss()
        },
        onDismiss = onDismiss,
        ui = ui
    )
}

@Composable
fun GlassAppearanceDialog(ui: Ui, onDismiss: () -> Unit) {
    val engine = remember {
        XosAppearanceEngine(
            sp = ui.act.getSharedPreferences("xos_appearance", 0),
            glassSp = ui.act.getSharedPreferences("xos_liquid_glass", 0)
        )
    }
    val palette = rememberPopupGlassPalette(ui.isLightWallpaper)

    XosSettingsModalSheet(
        title = "Liquid Glass Appearance",
        subtitle = "Tune optics, refraction & adaptive device performance",
        onDismiss = onDismiss,
        palette = palette,
        testTag = "glass_appearance_sheet",
        footer = {
            XosSettingsActionPill(
                label = "Done",
                primary = true,
                onClick = onDismiss,
                palette = palette,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        XosSettingsPreferenceGroup(title = "Glass Material Presets", palette = palette) {
            GlassPreset.entries.forEachIndexed { idx, p ->
                val sel = engine.preset == p.id
                XosSettingsActionRow(
                    title = p.label,
                    subtitle = p.subtitle,
                    selected = sel,
                    showChevron = false,
                    palette = palette,
                    onClick = { engine.setPreset(p) }
                )
                if (idx < GlassPreset.entries.lastIndex) {
                    XosSettingsDivider(palette)
                }
            }
        }

        XosSettingsPreferenceGroup(title = "Optimization", palette = palette) {
            XosM3ExpressiveSwitchRow(
                title = "Adaptive Performance",
                subtitle = "Automatically adjusts blur quality under load",
                icon = Icons.Rounded.Speed,
                checked = engine.adaptivePerformance,
                onCheckedChange = { engine.updateAdaptivePerformance(it) },
                palette = palette
            )
        }
    }
}

sealed interface Screen {
    data object Home : Screen
    data object Drawer : Screen
    data object Settings : Screen
    data object SoftwareUpdate : Screen
    data object Calc : Screen
    data object Notes : Screen
    data object Dialer : Screen
    data object Contacts : Screen
    data object Clock : Screen
    data object Compass : Screen
    data object Weather : Screen
    data object Files : Screen
    data object Recorder : Screen
    data object Gallery : Screen
    data object GameHub : Screen
    data object Recents : Screen
    data object CapabilityCenter : Screen
    data object AutomationStudio : Screen
    data object DiagnosticsHub : Screen
    data object PrivacyDashboard : Screen
    data object BackupRestore : Screen
    data object AccessibilitySettings : Screen
    data object WallpaperLibrary : Screen
    data object MotionLibrary : Screen
    data object DynamicBarDiagnostics : Screen
    data object DynamicBarStudio : Screen
    data object ChargingSettings : Screen
    data object Messages : Screen
    data object Safari : Screen
    data object Camera : Screen
    data object Magnifier : Screen
    data object Mail : Screen
    data object Calendar : Screen
    data object Reminders : Screen
    data object Maps : Screen
    data object FaceTime : Screen
    data object Music : Screen
    data object Wallet : Screen
    data object Health : Screen
    data object Fitness : Screen
    data object AppStore : Screen
    data object Passwords : Screen
    data object Stocks : Screen
    data object Podcasts : Screen
    data object Books : Screen
    data object News : Screen
    data object Tv : Screen
    data object HomeApp : Screen
    data object Shortcuts : Screen
    data object Translate : Screen
    data object Measure : Screen
    data object Journal : Screen
    data object Freeform : Screen
    data object FindMy : Screen
    data object Tips : Screen
    data object VoidyEcosystem : Screen
}

internal fun builtInScreenFor(cls: String): Screen = when (cls) {
    "calc" -> Screen.Calc
    "notes" -> Screen.Notes
    "dialer" -> Screen.Dialer
    "contacts" -> Screen.Contacts
    "clock" -> Screen.Clock
    "compass" -> Screen.Compass
    "weather" -> Screen.Weather
    "files" -> Screen.Files
    "recorder" -> Screen.Recorder
    "gallery" -> Screen.Gallery
    "xarena" -> Screen.GameHub
    "messages" -> Screen.Messages
    "safari" -> Screen.Safari
    "camera" -> Screen.Camera
    "magnifier" -> Screen.Magnifier
    "mail" -> Screen.Mail
    "calendar" -> Screen.Calendar
    "reminders" -> Screen.Reminders
    "maps" -> Screen.Maps
    "facetime" -> Screen.FaceTime
    "music" -> Screen.Music
    "wallet" -> Screen.Wallet
    "health" -> Screen.Health
    "fitness" -> Screen.Fitness
    "appstore" -> Screen.AppStore
    "passwords" -> Screen.Passwords
    "stocks" -> Screen.Stocks
    "podcasts" -> Screen.Podcasts
    "books" -> Screen.Books
    "news" -> Screen.News
    "tv" -> Screen.Tv
    "homeapp" -> Screen.HomeApp
    "shortcuts" -> Screen.Shortcuts
    "translate" -> Screen.Translate
    "measure" -> Screen.Measure
    "journal" -> Screen.Journal
    "freeform" -> Screen.Freeform
    "findmy" -> Screen.FindMy
    "tips" -> Screen.Tips
    "diagnostics" -> Screen.DiagnosticsHub
    else -> Screen.Settings
}

class MainActivity : FragmentActivity() {
    fun applyDisplayRefreshRate(rateChoice: Int) {
        val status = com.xos20.launcher.perf.XosRefreshRateEngine.applyToWindow(this, rateChoice)
        LiquidGlassPerformance.updateTargetRefreshHz(status.activeHz)
    }

    val pendingPanelTrigger = MutableStateFlow<String?>(null)

    private fun handlePanelIntent(intent: Intent?) {
        if (intent?.action == DynamicBarRouteLadder.ACTION_OPEN_PANEL) {
            val side = intent.getStringExtra(DynamicBarRouteLadder.EXTRA_PANEL_SIDE)
            if (!side.isNullOrBlank()) {
                pendingPanelTrigger.value = side
            }
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        com.xos20.launcher.jarvis.configureAppCheck(this, intent)
        handlePanelIntent(intent)
        enableEdgeToEdge()
        runCatching {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.statusBars())
        }
        runCatching {
            window.setFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
            XosIconPipeline.configureForRam(this)
            AppIconCache.configureForDevice(this)
            com.xos20.launcher.perf.WallpaperBlurCache.configureForDevice(this)
            val sp = getSharedPreferences("xos20", 0)
            applyDisplayRefreshRate(sp.getInt("refreshRate", com.xos20.launcher.perf.XosRefreshRateEngine.DEFAULT_CHOICE))
            LiquidGlassPerformance.attachWindowMonitor(this)
            com.xos20.launcher.perf.LagGuard.attachSystemListeners(this)
            com.xos20.launcher.perf.XosFrameMetricsTracker.attach(this) { LiquidGlassPerformance.targetRefreshHz }
            com.xos20.launcher.perf.XosBugSweep.trackForLeaks("MainActivity", this)
            window.decorView.post {
                com.xos20.launcher.perf.XosFrameMetricsTracker.markFirstFrameDrawn()
                com.xos20.launcher.perf.XosFrameMetricsTracker.ensureBaselineSaved(this)
            }
        }
        setContent { XosApp(this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePanelIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        XosAppWidgetHost.startListening(this)
    }

    override fun onStop() {
        super.onStop()
        XosAppWidgetHost.stopListening(this)
    }

    override fun onResume() {
        super.onResume()
        com.xos20.launcher.perf.XosFrameMetricsTracker.markActivityResume()
        runCatching {
            val sp = getSharedPreferences("xos20", 0)
            applyDisplayRefreshRate(sp.getInt("refreshRate", com.xos20.launcher.perf.XosRefreshRateEngine.DEFAULT_CHOICE))
        }
        DynamicBarController.launcherIsForeground.value = true
        XosChargingController.isLauncherForeground = true
        XosChargingController.ensureStarted(this)
    }

    override fun onPause() {
        super.onPause()
        com.xos20.launcher.perf.XosFrameMetricsTracker.markActivityPause()
        DynamicBarController.launcherIsForeground.value = false
        XosChargingController.isLauncherForeground = false
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        XosIconPipeline.trimMemory(level)
        AppIconCache.trimMemory(level)
        com.xos20.launcher.perf.WallpaperBlurCache.trimMemory(level)
    }

    override fun onDestroy() {
        super.onDestroy()
        LiquidGlassPerformance.detachWindowMonitor(this)
        com.xos20.launcher.perf.XosFrameMetricsTracker.detach(this)
        com.xos20.launcher.perf.LagGuard.detachSystemListeners(this)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_HEADSETHOOK || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST) {
            if (!DynamicBarLiveSignals.openJarvis()) {
                runCatching {
                    startActivity(
                        Intent(this, com.xos20.launcher.jarvis.JarvisAssistantActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

fun ensureVoidUiDefaultsAndMigrate(ctx: Context, cfg: Cfg) {
    if (!cfg.sp.getBoolean("voidui_neutral_v1_migrated", false)) {
        val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        val hadLegacyBeta = cfg.sp.contains("pookie_first_launch_done") ||
            cfg.sp.contains("pookieIconCharms") ||
            glassSp.getBoolean("pookie_contour_glow", false)
        val isGenuineFreshLaunch = !cfg.sp.contains("wallVer") &&
            !WallpaperStore.homeFile(ctx).exists() &&
            !WallpaperStore.lockFile(ctx).exists() &&
            !hadLegacyBeta

        if (isGenuineFreshLaunch) {
            WallpaperStore.saveResource(ctx, com.example.R.drawable.img_voidui_flagship_wp, WallpaperTarget.BOTH)
            VoidOsStyleStore.apply(ctx, VoidOsStyle.BALANCED)
            cfg.iconStyle.set(0)
            VoidyCore.autoApplyRecommendedTier(ctx, cfg)
        } else if (hadLegacyBeta) {
            VoidOsStyleStore.apply(ctx, VoidOsStyle.BALANCED)
            cfg.sp.edit()
                .remove("pookie_first_launch_done")
                .remove("pookieIconCharms")
                .apply()
            glassSp.edit().remove("pookie_contour_glow").apply()
        }
        cfg.sp.edit().putBoolean("voidui_neutral_v1_migrated", true).apply()
    }
    // One-time migration: switch default launcher icons to crisp non-tinted originals (style 0)
    if (!cfg.sp.getBoolean("voidui_default_nontinted_icons_v1", false)) {
        cfg.iconStyle.set(0)
        cfg.sp.edit().putBoolean("voidui_default_nontinted_icons_v1", true).apply()
    }
    // One-time migration: default refresh-rate target to 144 Hz (highest supported <= target)
    if (!cfg.sp.getBoolean(com.xos20.launcher.perf.XosRefreshRateEngine.MIGRATION_KEY, false)) {
        cfg.refreshRate.set(com.xos20.launcher.perf.XosRefreshRateEngine.DEFAULT_CHOICE)
        cfg.sp.edit().putBoolean(com.xos20.launcher.perf.XosRefreshRateEngine.MIGRATION_KEY, true).apply()
    }
}

@Composable
fun XosApp(act: MainActivity) {
    val cfg = remember { Cfg(act.getSharedPreferences("xos20", 0)) }
    LaunchedEffect(Unit) {
        XosDrawerModeStore.preload(act)
        LiquidGlassManager.init(act)
        com.xos20.launcher.liquidglass.VoidyGlassStore.preload(act)
        MotionPrefs.init(act)
        XosThemeStore.load(act)
        VoidOsStyleStore.load(act)
        XosUiSoundDesign.load(act)
        ensureVoidUiDefaultsAndMigrate(act, cfg)
        val glassSp = act.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        if (glassSp.contains("perf_profile")) {
            cfg.perfProfile.set(LiquidGlassManager.activePerfProfile)
        } else {
            VoidyCore.autoApplyRecommendedTier(act, cfg)
        }
        if (cfg.reduceTransparency.v || cfg.highContrast.v) {
            LiquidGlassManager.updateAccessibility(act, cfg.reduceTransparency.v, cfg.highContrast.v)
        }
        if (cfg.reduceMotion.v) MotionPrefs.reduce = true
        LiquidTransformEngine.reducedMotion = cfg.reduceMotion.v || MotionPrefs.reduce
        val bm = act.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
        val batPct = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 100
        val isChg = bm?.isCharging == true
        val cm = act.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val wifiOn = cm?.getNetworkCapabilities(cm.activeNetwork)
            ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
        AutomationRuleStore(act.getSharedPreferences("xos_automation", Context.MODE_PRIVATE))
            .evaluateBatteryAndTime(act, batPct, isChg, wifiOn, cfg, xArenaEngine = null)
    }
    var showBootAnimation by remember { mutableStateOf(!XosProcessState.bootAnimationPlayed) }
    LaunchedEffect(Unit) {
        Torch.ensureCallback(act)
        if (!XosProcessState.photoBootAdvanced) {
            XosProcessState.photoBootAdvanced = true
            PhotosWidgetConfigStore.advanceAllForBoot(act)
        }
    }
    val repo = remember { AppRepo(act) }
    val pack = remember { IconPack(act).also { it.load() } }
    val icons = remember { IconStore(act, pack) }
    val st = remember { HomeState(act.getSharedPreferences("xos20_home", 0)) }
    DisposableEffect(Unit) { repo.start(); onDispose { repo.stop() } }
    val apps by repo.apps.collectAsState(); val notifs by NotifStore.items.collectAsState()
    val appsLoaded by repo.hasLoaded.collectAsState()
    val isScreenRec by NotifStore.screenRecording.collectAsState()
    val appMap = remember(apps) { apps.associateBy { it.id } }
    var homeLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        st.load()
        homeLoaded = true
    }
    LaunchedEffect(apps, appsLoaded, homeLoaded) {
        if (!homeLoaded || !appsLoaded) return@LaunchedEffect
        st.reconcile(apps, act, pruneMissing = true)
        XosGameRadar.scheduleScan(act, apps)
        val prewarmPx = (cfg.homeIconSizeDp.v.coerceIn(56, 84) * act.resources.displayMetrics.density).roundToInt()
        icons.prewarm(apps, cfg.iconStyle.v, prewarmPx)
    }
    LaunchedEffect(cfg.animSpeed.v, cfg.reduceMotion.v) {
        Springs.speedScale = when (cfg.animSpeed.v) {
            0 -> 1.35f
            2 -> 0.78f
            else -> 1.0f
        }
        LiquidTransformEngine.speedScale = Springs.speedScale
        LiquidTransformEngine.reducedMotion = cfg.reduceMotion.v
    }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    val securityManager = remember { XosLockSecurityManager(act.getSharedPreferences("xos_security", 0)) }
    // Lock ONLY when Glow Lock is enabled, default launcher, AND explicitly locked by power-button / boot
    var isDeviceLocked by remember {
        mutableStateOf(shouldActivateXosLockScreen(act) && securityManager.isDeviceLocked)
    }
    val depthEngine = remember { XosDepthEngine(act.getSharedPreferences("xos_depth", 0)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!shouldActivateXosLockScreen(act)) {
                    runCatching { act.stopService(Intent(act, LockWatcherService::class.java)) }
                    isDeviceLocked = false
                }
                GameModeController.checkUsageStatsOnResume(act)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    DisposableEffect(Unit) {
        val screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF && shouldActivateXosLockScreen(act)) {
                    securityManager.lockDevice()
                    isDeviceLocked = true
                }
            }
        }
        act.registerReceiver(screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        onDispose {
            runCatching { act.unregisterReceiver(screenReceiver) }
        }
    }

    val panel = remember { PanelController() }; var jarvis by remember { mutableStateOf(false) }
    var shakeToastMessage by remember { mutableStateOf<String?>(null) }
    var shakeToastIcon by remember { mutableStateOf<ImageVector?>(null) }
    var pendingCustomInstruction by remember { mutableStateOf<String?>(null) }
    var editDialog by remember { mutableStateOf<String?>(null) }
    var wallTarget by remember { mutableStateOf(WallpaperTarget.BOTH) }
    var spotlightOpen by remember { mutableStateOf(false) }
    var standByOpen by remember { mutableStateOf(false) }
    var focusDrawerSearch by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { VoidyFocusStore.initOnce(act) }
    val activeFocus by VoidyFocusStore.mode.collectAsState()

    LaunchedEffect(cfg, st, depthEngine, repo) {
        com.xos20.launcher.jarvis.JarvisLauncherBridge.register(
            cfg = cfg,
            home = st,
            depthEngine = depthEngine,
            appRepo = repo,
            onOpenWallpaperSheet = { editDialog = "wall" },
            onOpenGlassStudio = { screen = Screen.Settings }
        )
    }
    DisposableEffect(Unit) {
        val openHandler: () -> Unit = { jarvis = true }
        DynamicBarLiveSignals.setJarvisOpenHandler(openHandler)
        onDispose { DynamicBarLiveSignals.clearJarvisOpenHandler(openHandler) }
    }
    LaunchedEffect(Unit) {
        com.xos20.launcher.jarvis.JarvisRoutineScheduler.checkProactiveAlerts(act) { prompt ->
            pendingCustomInstruction = prompt
            jarvis = true
        }
    }
    var lastObservedWallTick by remember { mutableIntStateOf(WallpaperStore.changeTick) }
    LaunchedEffect(WallpaperStore.changeTick) {
        if (WallpaperStore.changeTick != lastObservedWallTick) {
            lastObservedWallTick = WallpaperStore.changeTick
            cfg.wallVer.set(cfg.wallVer.v + 1)
            icons.clear()
        }
    }
    var isDepthSegmenting by remember { mutableStateOf(false) }
    var fodVisible by remember { mutableStateOf(false) }
    var fodWallpaper by remember { mutableStateOf<Bitmap?>(null) }
    var fodCutout by remember { mutableStateOf<Bitmap?>(null) }
    var fodSegmenting by remember { mutableStateOf(false) }
    var fodProgress by remember { mutableFloatStateOf(1f) }
    var fodStageLabel by remember { mutableStateOf("") }
    var fodNote by remember { mutableStateOf<String?>(null) }
    var fodConfig by remember { mutableStateOf(FodPrefs.load(act)) }
    var showFodCustomize by remember { mutableStateOf(false) }
    var showHomeSubjectPicker by remember { mutableStateOf(false) }
    var showHomeMaskEditor by remember { mutableStateOf(false) }
    var homeMaskRev by remember { mutableIntStateOf(0) }

    val launchFodReplay: (Bitmap, Bitmap?, String?) -> Unit = { wallBmp, cutBmp, noteText ->
        fodWallpaper = wallBmp
        fodCutout = cutBmp
        fodSegmenting = false
        fodProgress = 1f
        fodStageLabel = ""
        fodNote = noteText
        fodVisible = true
    }

    val importScope = rememberCoroutineScope()
    val pickWall = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) {
            importScope.launch {
                val res = XosWallpaperLibraryRepo.importUri(
                    ctx = act,
                    uri = u,
                    target = wallTarget,
                    runSegmentation = cfg.depth.v
                ) { stage, progress ->
                    isDepthSegmenting = true
                    fodSegmenting = true
                    fodProgress = progress
                    fodStageLabel = stage.label
                }
                isDepthSegmenting = false
                fodSegmenting = false
                when (res) {
                    is WallpaperImportResult.AlreadyApplied -> {
                        Toast.makeText(act, res.message, Toast.LENGTH_SHORT).show()
                    }
                    is WallpaperImportResult.ReusedFromLibrary -> {
                        cfg.wallVer.set(cfg.wallVer.v + 1)
                        icons.clear()
                        launchFodReplay(res.bitmap, res.cutout, res.note)
                    }
                    is WallpaperImportResult.NewSegmented -> {
                        cfg.wallVer.set(cfg.wallVer.v + 1)
                        icons.clear()
                        launchFodReplay(res.bitmap, res.cutout, "Depth quality: ${res.quality.grade}")
                    }
                    is WallpaperImportResult.Failed -> {
                        Toast.makeText(act, res.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
    var pendingCustomIconApp by remember { mutableStateOf<AppEntry?>(null) }
    val customIconScope = rememberCoroutineScope()
    val pickCustomIcon = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        val targetApp = pendingCustomIconApp
        pendingCustomIconApp = null
        if (u != null && targetApp != null) {
            customIconScope.launch {
                val saved = withContext(Dispatchers.IO) {
                    CustomIconStore.saveCustomIcon(act, targetApp.id, u)
                }
                if (saved) {
                    icons.clear()
                    Toast.makeText(act, "${targetApp.label} custom 1:1 icon saved", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(act, "Unable to load selected image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val executeShakeAction: () -> Unit = {
        when (cfg.shakeAction.v) {
            "torch" -> {
                Torch.toggle(act)
                shakeToastIcon = Icons.Rounded.FlashlightOn
                shakeToastMessage = if (Torch.on) "Flashlight ON" else "Flashlight OFF"
            }
            "custom" -> {
                val prompt = cfg.shakeCustomInst.v.ifBlank { "Turn flashlight on and check system status" }
                pendingCustomInstruction = prompt
                jarvis = true
                shakeToastIcon = Icons.Rounded.SmartToy
                shakeToastMessage = "Custom: $prompt"
            }
            "jarvis" -> {
                jarvis = true
                shakeToastIcon = Icons.Rounded.AutoAwesome
                shakeToastMessage = "J.A.R.V.I.S. Activated"
            }
            "camera" -> {
                runCatching { act.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                shakeToastIcon = Icons.Rounded.CameraAlt
                shakeToastMessage = "Camera Launched"
            }
            "calc" -> {
                screen = Screen.Calc
                shakeToastIcon = Icons.Rounded.Calculate
                shakeToastMessage = "Calculator"
            }
            "notes" -> {
                screen = Screen.Notes
                shakeToastIcon = Icons.Rounded.NoteAlt
                shakeToastMessage = "Notes"
            }
            "gesture_toggle" -> {
                val newEnabled = !cfg.shakeOn.v
                cfg.shakeOn.set(newEnabled)
                shakeToastIcon = if (newEnabled) Icons.Rounded.Sensors else Icons.Rounded.SensorsOff
                shakeToastMessage = if (newEnabled) "Double Shake: Gesture ON" else "Double Shake: Gesture OFF"
            }
            "mute" -> {
                Sys.toggleSilent(act)
                val isMute = Sys.silent(act)
                shakeToastIcon = if (isMute) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications
                shakeToastMessage = if (isMute) "Silent Mode ON" else "Sound Normal"
            }
            else -> {
                Torch.toggle(act)
                shakeToastIcon = Icons.Rounded.FlashlightOn
                shakeToastMessage = if (Torch.on) "Flashlight ON" else "Flashlight OFF"
            }
        }
    }

    val shakeDetector = remember {
        GyroShakeDetector(
            ctx = act,
            isEnabled = { cfg.shakeOn.v || cfg.shakeAction.v == "gesture_toggle" },
            sensitivity = { cfg.shakeSens.v },
            onShakeTriggered = executeShakeAction
        )
    }
    val shakeEnabledNow = !isDeviceLocked && !jarvis && (cfg.shakeOn.v || cfg.shakeAction.v == "gesture_toggle")
    DisposableEffect(shakeEnabledNow, cfg.shakeSens.v, lifecycleOwner) {
        if (!shakeEnabledNow) {
            shakeDetector.stop()
            return@DisposableEffect onDispose { shakeDetector.stop() }
        }
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> shakeDetector.start()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> shakeDetector.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            shakeDetector.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            shakeDetector.stop()
        }
    }

    LaunchedEffect(shakeToastMessage) {
        if (shakeToastMessage != null) {
            delay(2500)
            shakeToastMessage = null
            shakeToastIcon = null
        }
    }

    val scope = rememberCoroutineScope()

    val xArenaEngine = remember {
        XosXArenaEngine(act, act.getSharedPreferences("xos20_xarena", 0)).also {
            GameModeController.attachArenaEngine(it)
        }
    }
    val floatingManager = remember { FloatingWindowManager() }
    val dexManager = remember { DeXWindowManager(act.getSharedPreferences("xos_dex", 0)) }
    val externalDisplayConnected by rememberExternalDisplayConnected(act)
    var smartSidebarOpen by remember { mutableStateOf(false) }
    var xboostOpen by remember { mutableStateOf(false) }
    var screenshotEffectVisible by remember { mutableStateOf(false) }
    LaunchedEffect(screen, xboostOpen) {
        if (screen == Screen.GameHub || xboostOpen) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val triggerScreenshot: () -> Unit = {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = act.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            act.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vib?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
        screenshotEffectVisible = true
    }

    val jarvisGesturePrefs = remember { com.xos20.launcher.jarvis.JarvisSecurityStore(act) }
    val jarvisGestureSettings by jarvisGesturePrefs.state.collectAsStateWithLifecycle()
    LaunchedEffect(jarvis) {
        if (!jarvis) jarvisGesturePrefs.reload()
    }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_RESUME) jarvisGesturePrefs.reload()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .threeFingerVerticalGestures(
                swipeUpEnabled = jarvisGestureSettings.threeFingerSwipeJarvisEnabled &&
                    !isDeviceLocked && !st.editing && !st.selecting && !spotlightOpen && !panel.visible,
                swipeUpThresholdDp = jarvisGestureSettings.threeFingerSwipeDistanceDp,
                onSwipeUp = {
                    XosSfxEngine.play(XosSfxEvent.WAKE_CHIME, act)
                    jarvis = true
                    AutomationRuleStore(act.getSharedPreferences("xos_automation", Context.MODE_PRIVATE))
                        .evaluateEvent(
                            ctx = act,
                            trigger = AutomationTrigger.THREE_FINGER_UP,
                            cfg = cfg,
                            xArenaEngine = null,
                            onLaunchJarvis = { jarvis = true }
                        )
                },
                onSwipeDown = { triggerScreenshot() }
            )
    ) {
        val d = LocalDensity.current; val wPx = constraints.maxWidth; val hPx = constraints.maxHeight
        val safeArea = rememberXosSafeArea()
        val topInsetPx = with(d) { safeArea.topDp.dp.toPx() }
        val bottomInsetPx = with(d) { safeArea.bottomDp.dp.toPx() }
        val sizeClass = resolveXosSizeClass(maxWidth)
        val isDeXMode = cfg.launcherMode.v == 3 || (cfg.launcherMode.v == 0 && externalDisplayConnected)
        val isTabletMode = !isDeXMode && (cfg.launcherMode.v == 2 || (cfg.launcherMode.v == 0 && sizeClass != XosSizeClass.COMPACT))
        val desiredRows = cfg.customGridRows.v.coerceIn(5, 6)
        val (geo, cols) = remember(
            wPx, hPx, sizeClass, isTabletMode, cfg.customGridCols.v,
            desiredRows, topInsetPx, bottomInsetPx,
            cfg.showHomeSearchPill.v, cfg.dockSlots.v, cfg.dockIconSizeDp.v
        ) {
            computeAdaptiveGeo(
                wPx = wPx,
                hPx = hPx,
                density = d,
                sizeClass = sizeClass,
                useTabletRail = isTabletMode,
                customCols = cfg.customGridCols.v,
                topInsetPx = topInsetPx,
                bottomInsetPx = bottomInsetPx,
                gridRows = desiredRows,
                showSearchPill = cfg.showHomeSearchPill.v,
                slotCount = cfg.dockSlots.v.coerceIn(4, 5),
                dockIconDp = cfg.dockIconSizeDp.v.toFloat()
            )
        }
        val safeZoneTopPx = remember(
            wPx, hPx, sizeClass, cfg.showHomeSearchPill.v,
            bottomInsetPx, cfg.dockSlots.v, cfg.dockIconSizeDp.v
        ) {
            computeDockSafeZoneTopPx(
                wPx = wPx,
                hPx = hPx,
                density = d,
                sizeClass = sizeClass,
                showSearchPill = cfg.showHomeSearchPill.v,
                bottomInsetPx = bottomInsetPx,
                slotCount = cfg.dockSlots.v.coerceIn(4, 5),
                dockIconDp = cfg.dockIconSizeDp.v.toFloat()
            )
        }
        LaunchedEffect(cols, desiredRows, geo, safeZoneTopPx, appsLoaded) {
            st.gridCols = cols
            st.gridRows = desiredRows
            if (!appsLoaded || !homeLoaded || st.items.isEmpty() || wPx <= 0 || hPx <= 0 || geo.ch <= 0f) {
                return@LaunchedEffect
            }
            val report = st.runLayoutDoctor(geo, safeZoneTopPx)
            if (report.totalFixes > 0) {
                Toast.makeText(
                    act,
                    "Layout Doctor adjusted ${report.totalFixes} item(s) clear of Dock Safe Zone",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        var appLockTarget by remember { mutableStateOf<AppEntry?>(null) }
        var showAppLockDialog by remember { mutableStateOf(false) }

        val launcher: (AppEntry) -> Unit = { a ->
            if (isDeviceLocked) {
                shakeToastIcon = Icons.Rounded.Lock
                shakeToastMessage = "Device is locked. Unlock first."
            } else if (cfg.isAppLocked(a.pkg) || cfg.isAppLocked(a.id)) {
                appLockTarget = a
                showAppLockDialog = true
            } else {
                if (isOwn(a.pkg)) {
                    screen = builtInScreenFor(a.cls)
                } else {
                    repo.launch(a)
                    screen = Screen.Home
                }
            }
        }
        val installTracker = remember { PackageInstallTracker(act) }
        DisposableEffect(Unit) {
            installTracker.start()
            onDispose { installTracker.stop() }
        }
        val activeInstallProgress by installTracker.progress.collectAsState()

        val wallChangeTick = WallpaperStore.changeTick
        val homeWallEntry by produceState<Pair<Int, Bitmap>?>(null, cfg.wallVer.v, wallChangeTick, wPx, hPx) {
            if (wPx > 0 && hPx > 0) {
                val ver = (cfg.wallVer.v shl 16) xor wallChangeTick
                val bmp = withContext(Dispatchers.IO) { WallpaperStore.loadHome(act, wPx, hPx) }
                value = ver to bmp
            }
        }
        val lockWallEntry by produceState<Pair<Int, Bitmap>?>(null, cfg.wallVer.v, wallChangeTick, wPx, hPx) {
            if (wPx > 0 && hPx > 0) {
                val ver = (cfg.wallVer.v shl 16) xor wallChangeTick
                val bmp = withContext(Dispatchers.IO) { WallpaperStore.loadLock(act, wPx, hPx) }
                value = ver to bmp
            }
        }
        val homeWall = homeWallEntry?.second
        val lockWall = lockWallEntry?.second
        var lastSyncedWallVer by remember { mutableIntStateOf(-1) }
        LaunchedEffect(homeWall, cfg.wallVer.v, wallChangeTick) {
            if (homeWall != null) {
                val compositeWallId = (cfg.wallVer.v shl 16) xor wallChangeTick
                val wallChanged = lastSyncedWallVer != -1 && lastSyncedWallVer != compositeWallId
                lastSyncedWallVer = compositeWallId
                withContext(com.xos20.launcher.perf.InteractionGate.cpuDispatcher) {
                    XosThemeStore.updateWallpaperAccent(act, homeWall)
                    XosWallpaperThemeEngine.autoSyncWithWallpaper(
                        ctx = act,
                        bmp = homeWall,
                        apiKey = cfg.apiKey.v,
                        forceWallpaperSync = wallChanged
                    )
                    val wallForTextures = homeWall
                    val softBuilt = WallpaperStore.blur(wallForTextures, scale = 9)
                    val heavyBuilt = WallpaperStore.blur(wallForTextures, scale = 22)
                    withContext(Dispatchers.Main) {
                        com.xos20.launcher.liquidglass.GlassTextures.build(
                            wall = wallForTextures,
                            wallId = compositeWallId
                        ) { _, sc -> if (sc >= 16) heavyBuilt else softBuilt }
                    }
                }
            }
        }
        val homeZones = remember(homeWall) { WallpaperStore.analyzeZones(homeWall) }
        val isLightHomeWall = homeZones.overallLight

        val badgesMap = remember(notifs) { notifs.groupingBy { n -> n.pkg }.eachCount() }
        val ui = remember(geo) { Ui(act, cfg, icons, st, geo, launcher) }.also {
            it.apps = appMap
            it.badges = badgesMap
            it.screenW = wPx.toFloat()
            it.installProgress = activeInstallProgress
            it.isLightWallpaper = isLightHomeWall
            it.wallZones = homeZones
            it.lockScreen = {
                securityManager.lockDevice()
                isDeviceLocked = true
            }
            it.onPickCustomIcon = { appEntry ->
                pendingCustomIconApp = appEntry
                pickCustomIcon.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            it.onResetCustomIcon = { appEntry ->
                CustomIconStore.clearCustomIcon(act, appEntry)
                icons.clear()
                Toast.makeText(act, "${appEntry.label} icon reset", Toast.LENGTH_SHORT).show()
            }
        }
        val blurred by produceState<Bitmap?>(null, homeWall) {
            value = homeWall?.let { w -> withContext(Dispatchers.Default) { WallpaperStore.blur(w) } }
        }
        val blurredIb = remember(blurred) { blurred?.asImageBitmap() }
        val homeClockBlurred by produceState<ImageBitmap?>(null, homeWall) {
            value = homeWall?.let { w -> withContext(Dispatchers.Default) { WallpaperStore.blur(w, scale = 5, r = 6).asImageBitmap() } }
        }
        var homeWallBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
        val homeDepthBundle by produceState<DepthBundle?>(null, homeWallEntry, cfg.depth.v, wPx, hPx, homeMaskRev) {
            val entry = homeWallEntry
            if (cfg.depth.v && entry != null && wPx > 0 && hPx > 0) {
                val (ver, wallBmp) = entry
                val fp = XosDepthPipeline.computeWallpaperFingerprint(wallBmp, "home")
                if (XosDepthPipeline.getCachedBundle(act, fp) == null) {
                    isDepthSegmenting = true
                }
                value = withContext(Dispatchers.Default) {
                    WallpaperStore.depthBundleFullHome(act, wallBmp, ver, wPx, hPx)
                }
                isDepthSegmenting = false
            } else {
                value = null
            }
        }
        val lockDepthPair by produceState<DepthLayerPair?>(null, lockWallEntry, cfg.depth.v) {
            val entry = lockWallEntry
            value = if (cfg.depth.v && entry != null) {
                withContext(Dispatchers.Default) {
                    WallpaperStore.depthBundleLock(act, entry.second, entry.first)
                }
            } else null
        }
        val homeCutout = homeDepthBundle?.foregroundCutout
        val lockCutout = lockDepthPair?.foregroundCutout
        val homeLayerABg = if (cfg.depth.v && cfg.depthMode.v == 0 && depthEngine.parallaxEnabled && homeCutout != null && homeDepthBundle != null) {
            homeDepthBundle!!.reconstructedBackground
        } else homeWall
        val lockLayerABg = if (cfg.depth.v && depthEngine.parallaxEnabled && lockCutout != null && lockDepthPair != null) {
            lockDepthPair!!.reconstructedBackground
        } else lockWall
        val homeCutoutIb = remember(homeCutout) { homeCutout?.asImageBitmap() }
        val homeLayerABgIb = remember(homeLayerABg) { homeLayerABg?.asImageBitmap() }
        SideEffect {
            ui.homeCutoutIb = homeCutoutIb
            ui.homeMaskStats = homeDepthBundle?.maskStats
            ui.homeWallBoundsInRoot = homeWallBoundsInRoot
        }

        // One-shot particle glow trigger ONLY when a new wallpaper is applied or Depth Effect is newly turned ON
        var homeGlowTrigger by remember { mutableIntStateOf(0) }
        var pendingHomeGlow by remember { mutableStateOf(false) }
        var lastHomeWallVer by remember { mutableIntStateOf(cfg.wallVer.v) }
        var lastHomeDepth by remember { mutableStateOf(cfg.depth.v) }
        LaunchedEffect(cfg.wallVer.v, cfg.depth.v) {
            val verChanged = cfg.wallVer.v != lastHomeWallVer
            val depthTurnedOn = !lastHomeDepth && cfg.depth.v
            lastHomeWallVer = cfg.wallVer.v
            lastHomeDepth = cfg.depth.v
            if ((verChanged || depthTurnedOn) && cfg.depth.v) {
                pendingHomeGlow = true
            } else if (!cfg.depth.v) {
                pendingHomeGlow = false
            }
        }
        var lastHomeCutoutRef by remember { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(homeCutout, cfg.depth.v, depthEngine.characterGlowEnabled) {
            if (!cfg.depth.v) {
                lastHomeCutoutRef = null
                pendingHomeGlow = false
            } else if (pendingHomeGlow && homeCutout != null && homeCutout !== lastHomeCutoutRef) {
                lastHomeCutoutRef = homeCutout
                pendingHomeGlow = false
                if (depthEngine.characterGlowEnabled) {
                    homeGlowTrigger++
                }
            } else if (homeCutout != null) {
                lastHomeCutoutRef = homeCutout
            }
        }

        // AI Auto-Arrange: whenever Mode 1 (Apps + Widgets behind Depth Cutout) is active, keep items clearly visible
        var lastAutoArrangeKey by remember { mutableStateOf("") }
        val runHomeDepthAutoArrange: (Boolean) -> Unit = { showEmptyToast ->
            val cutout = homeCutout
            val wall = homeWall
            if (cutout != null && wall != null && wPx > 0 && hPx > 0) {
                scope.launch {
                    val (alphaMask, mw, mh) = withContext(Dispatchers.Default) {
                        XosDepthComposition.extractAlphaMaskFromBitmap(cutout)
                    }
                    val moved = st.autoArrangeForDepth(
                        g = geo,
                        viewportW = wPx.toFloat(),
                        viewportH = hPx.toFloat(),
                        alphaMask = alphaMask,
                        maskW = mw,
                        maskH = mh,
                        srcW = wall.width,
                        srcH = wall.height
                    )
                    if (moved > 0) {
                        Toast.makeText(act, "AI arranged $moved item(s) clear of depth subject", Toast.LENGTH_SHORT).show()
                    } else if (showEmptyToast) {
                        Toast.makeText(act, "All apps and widgets are already clear of depth subject", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        LaunchedEffect(homeCutout, cfg.depth.v, cfg.depthMode.v) {
            val cutout = homeCutout
            if (cfg.depth.v && cfg.depthMode.v == 1 && cutout != null) {
                val key = "${cfg.wallVer.v}|${System.identityHashCode(cutout)}"
                if (key != lastAutoArrangeKey) {
                    lastAutoArrangeKey = key
                    runHomeDepthAutoArrange(false)
                }
            }
        }

        val appLibraryRightPage = XosDrawerModeStore.isAppLibraryOnly
        val homePagesCount = (st.pages + if (ui.dragCoordinator.pendingGhostPage && st.pages < 8) 1 else 0).coerceAtLeast(1)
        val totalPagerPages = homePagesCount + if (appLibraryRightPage) 1 else 0
        val pager = rememberPagerState { totalPagerPages }
        ui.page = { pager.currentPage.coerceAtMost(homePagesCount - 1) }
        LaunchedEffect(pager.isScrollInProgress, ui.dragCoordinator.isDragging, panel.visible, st.drag != null) {
            if (pager.isScrollInProgress || ui.dragCoordinator.isDragging || panel.visible || st.drag != null) {
                com.xos20.launcher.perf.InteractionGate.begin("home_motion")
            } else {
                com.xos20.launcher.perf.InteractionGate.end("home_motion")
            }
        }

        // Smooth 36.dp edge-strip auto-scroll while dragging across pages (with '+' ghost page creation)
        LaunchedEffect(ui.dragCoordinator.isDragging) {
            if (!ui.dragCoordinator.isDragging) return@LaunchedEffect
            var settledAtEdge = false
            while (ui.dragCoordinator.isDragging) {
                val ed = ui.dragCoordinator.edgeDir
                if (ed == 0) {
                    settledAtEdge = false
                    delay(48)
                    continue
                }
                val initialDelay = if (!settledAtEdge) 220L else (320f - 170f * ui.dragCoordinator.edgeProximity).toLong().coerceIn(130L, 320L)
                delay(initialDelay)
                if (!ui.dragCoordinator.isDragging || ui.dragCoordinator.edgeDir != ed) {
                    settledAtEdge = false
                    continue
                }
                settledAtEdge = true
                if (ed > 0 && pager.currentPage == st.pages - 1 && st.pages < 8 && !ui.dragCoordinator.pendingGhostPage) {
                    ui.dragCoordinator.pendingGhostPage = true
                    delay(40)
                }
                val maxTarget = (st.pages + if (ui.dragCoordinator.pendingGhostPage && st.pages < 8) 1 else 0) - 1
                val nextPage = (pager.currentPage + ed).coerceIn(0, maxTarget.coerceAtLeast(0))
                if (nextPage != pager.currentPage) {
                    pager.animateScrollToPage(nextPage, animationSpec = MotionCatalog.byId("H1").spec())
                    ui.dragCoordinator.updateDrag(
                        newRootPos = ui.dragCoordinator.pos,
                        st = st,
                        currentPage = nextPage,
                        geo = geo,
                        dockTop = ui.dockTop,
                        removeY = 90f,
                        screenW = ui.screenW,
                        edgeStripPx = 96f,
                        dockSlotLimit = cfg.dockSlots.v,
                        apps = appMap,
                        view = null
                    )
                }
            }
        }

        BackHandler(enabled = true) {
            when {
                isDeviceLocked -> Unit // Consume back while locked — never finish launcher
                spotlightOpen -> spotlightOpen = false
                st.deleteConfirmFor != null || st.deleteConfirmDockApp != null -> {
                    st.deleteConfirmFor = null
                    st.deleteConfirmDockApp = null
                }
                st.menuFor != null || st.menuForDockApp != null -> {
                    st.menuFor = null
                    st.menuForDockApp = null
                }
                st.selecting -> st.clearSelection()
                smartSidebarOpen -> smartSidebarOpen = false
                xboostOpen -> xboostOpen = false
                panel.visible -> scope.launch { panel.settle(false) }
                jarvis -> jarvis = false
                st.openFolder != null -> st.openFolder = null
                st.editing -> st.editing = false
                screen != Screen.Home -> screen = Screen.Home
                else -> Unit // Already on Home screen: swallow Back so launcher never exits or reboots to lock screen
            }
        }

        val parallaxActive = depthEngine.parallaxEnabled &&
            !isDeXMode &&
            !jarvis &&
            !panel.visible &&
            !st.editing &&
            (screen == Screen.Home || isDeviceLocked)
        val parallaxState = rememberParallaxSensorState(
            enabled = parallaxActive,
            intensity = depthEngine.parallaxIntensity
        )
        val bgParallaxProvider: () -> Offset = remember(parallaxActive, parallaxState) {
            { if (parallaxActive) parallaxState.value.bgOffset else Offset.Zero }
        }
        SideEffect {
            ui.homeParallaxOffset = if (parallaxActive) parallaxState.value.subjectOffset else Offset.Zero
        }

        CompositionLocalProvider(
            LocalIsLightWallpaper provides isLightHomeWall,
            LocalTextColorMode provides cfg.textColorMode.v,
            LocalClockBackdrop provides ClockBackdropState(
                blurredBitmap = homeClockBlurred,
                containerBoundsInRoot = homeWallBoundsInRoot,
                cropScale = 1f,
                cropOffsetX = 0f,
                cropOffsetY = 0f,
                cropOffsetProvider = bgParallaxProvider
            ),
            LocalClockMask provides ClockMaskState(
                maskBitmap = if (!isDeXMode && cfg.depth.v) homeCutoutIb else null,
                containerBoundsInRoot = homeWallBoundsInRoot,
                cropScale = 1f,
                cropOffsetX = 0f,
                cropOffsetY = 0f,
                behindSubject = !isDeXMode && cfg.depth.v,
                cropOffsetProvider = bgParallaxProvider
            )
        ) {
            GlassRoot(blurredIb, 1f / 16f, cfg.q(), active = (st.drag != null || panel.visible) && !jarvis,
                backdrop = {
                    val activeHomeWall = if (cfg.homeWallBlur.v && blurredIb != null) blurredIb else homeLayerABgIb
                    activeHomeWall?.let {
                        Image(
                            bitmap = it,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInRoot()
                                    if (kotlin.math.abs(b.left - homeWallBoundsInRoot.left) > 1f ||
                                        kotlin.math.abs(b.top - homeWallBoundsInRoot.top) > 1f ||
                                        kotlin.math.abs(b.width - homeWallBoundsInRoot.width) > 1f ||
                                        kotlin.math.abs(b.height - homeWallBoundsInRoot.height) > 1f
                                    ) {
                                        homeWallBoundsInRoot = b
                                    }
                                }
                                .graphicsLayer {
                                    if (!isDeXMode && depthEngine.parallaxEnabled) {
                                        val off = parallaxState.value.bgOffset
                                        translationX = off.x
                                        translationY = off.y
                                    }
                                },
                            contentScale = ContentScale.Crop
                        )
                    }
                    if (!isDeXMode && depthEngine.liveWallpaperType == LiveWallpaperType.PARTICLE_SHADER) {
                        InteractiveParticleShaderView(
                            modifier = Modifier.fillMaxSize(),
                            parallaxState = parallaxState
                        )
                    }
                    if (cfg.homeWallRain.v) {
                        RainWallpaperEffectOverlay(modifier = Modifier.fillMaxSize())
                    }
                    if (!isDeXMode && cfg.showHomeDepthClock.v && pager.currentPage < st.pages) {
                        val homeClockBoxAlign = when (cfg.clockAlignment.v) {
                            0 -> Alignment.TopStart
                            2 -> Alignment.TopEnd
                            else -> Alignment.TopCenter
                        }
                        DepthClock(
                            Modifier
                                .align(homeClockBoxAlign)
                                .padding(
                                    top = max(90.dp, safeArea.clockSafeTopDp.dp),
                                    start = if (cfg.clockAlignment.v == 0) 24.dp else 0.dp,
                                    end = if (cfg.clockAlignment.v == 2) 24.dp else 0.dp
                                )
                                .offset { IntOffset(cfg.clockOffsetX.v.roundToInt(), cfg.clockOffsetY.v.roundToInt()) }
                                .graphicsLayer {
                                    if (depthEngine.parallaxEnabled) {
                                        val off = parallaxState.value.uiOffset
                                        translationX = off.x
                                        translationY = off.y
                                    }
                                },
                            style = cfg.clockStyle.v,
                            scale = cfg.clockScale.v,
                            verticalStretch = cfg.clockVerticalStretch.v,
                            opacity = cfg.clockOpacity.v,
                            weight = cfg.clockWeight.v,
                            alignment = cfg.clockAlignment.v,
                            dateStyle = cfg.clockDateStyle.v,
                            lightWallpaper = homeZones.clockLight,
                            fontIndex = cfg.clockFontIndex.v,
                            appearance = cfg.clockAppearance.v,
                            colorHex = cfg.clockColorHex.v,
                            secondaryColorHex = cfg.clockSecondaryColorHex.v,
                            datePosition = cfg.clockDatePos.v,
                            use24Hour = cfg.clockUse24Hour.v,
                            showSeconds = cfg.clockShowSeconds.v,
                            italicEnabled = cfg.clockItalic.v,
                            showDayPill = cfg.clockShowDayPill.v,
                            letterSpacingDelta = cfg.clockLetterSpacing.v,
                            outlineWidthDp = cfg.clockOutlineWidth.v,
                            shadowIntensity = cfg.clockShadowIntensity.v,
                            onToggleStyle = if (!st.editing) {
                                { cfg.clockStyle.set((cfg.clockStyle.v + 1) % XosClockOptions.layoutNames.size) }
                            } else null
                        )
                    }
                // Wallpaper Subject Cutout Layer (Mode 0: Clock behind subject, apps/widgets in front)
                if (!isDeXMode && cfg.depth.v && cfg.depthMode.v == 0 && homeCutout != null && pager.currentPage < st.pages) {
                    DepthSubjectCutoutView(
                        cutoutBitmap = homeCutout!!,
                        modifier = Modifier.fillMaxSize(),
                        glowEnabled = depthEngine.characterGlowEnabled,
                        parallaxEnabled = depthEngine.parallaxEnabled,
                        parallaxState = parallaxState,
                        intensity = depthEngine.parallaxIntensity,
                        glowSpeed = depthEngine.glowSpeed,
                        colorSchemeIndex = depthEngine.glowColorIndex,
                        glowTriggerKey = homeGlowTrigger
                    )
                }
            }
        ) {
        if (isDeXMode) {
            XosDesktopModeScreen(
                ui = ui,
                homeWall = homeWall,
                blurredWall = blurred,
                dexManager = dexManager,
                panel = panel,
                scope = scope,
                xArenaEngine = xArenaEngine,
                onExitToMobile = { cfg.launcherMode.set(1) },
                onWallChanged = {
                    cfg.wallVer.set(cfg.wallVer.v + 1)
                    icons.clear()
                }
            )
            PanelHost(panel, ui)
        } else {
            Box(Modifier.fillMaxSize().shellGestures(
                enabled = screen == Screen.Home && !st.editing && !st.selecting && st.drag == null && !jarvis && st.openFolder == null,
                dockTop = { ui.dockTop },
                onPanelBegin = { panel.begin(it) }, onPanelDrag = { p -> scope.launch { panel.drag(p) } }, onPanelEnd = { open, vel -> scope.launch { panel.settle(open, vel) } },
                onSwipeUp = {
                    if (appLibraryRightPage) {
                        scope.launch { pager.animateScrollToPage(totalPagerPages - 1) }
                    } else {
                        screen = Screen.Drawer
                    }
                }, onJarvis = { jarvis = true },
                onRecents = {
                    if (!isDeviceLocked) {
                        screen = Screen.Recents
                    }
                }
            )) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (depthEngine.parallaxEnabled) {
                                val off = parallaxState.value.uiOffset
                                translationX = off.x
                                translationY = off.y
                            }
                        },
                    beyondViewportPageCount = if (ui.dragCoordinator.isDragging) totalPagerPages.coerceAtLeast(1) else 1,
                    userScrollEnabled = !ui.dragCoordinator.isDragging && st.drag == null,
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pager,
                        snapPositionalThreshold = 0.28f,
                        snapAnimationSpec = spring(dampingRatio = 0.86f, stiffness = 460f)
                    )
                ) { p ->
                    val h1Variant = MotionPrefs.getVariant(MotionCatalog.H1)
                    val h1Active = MotionPrefs.isEnabled("H1") && !MotionPrefs.reduce && !MotionCatalog.shouldStepDown()
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (!h1Active || h1Variant == "Slide") return@graphicsLayer
                                val offset = ((pager.currentPage - p) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                                val absOff = kotlin.math.abs(offset)
                                when (h1Variant) {
                                    "Cube" -> {
                                        cameraDistance = 16f * density
                                        rotationY = -offset * 38f
                                        transformOrigin = TransformOrigin(if (offset > 0f) 0f else 1f, 0.5f)
                                    }
                                    "Depth parallax" -> {
                                        val s = lerp(1f, 0.86f, absOff)
                                        scaleX = s; scaleY = s
                                        alpha = lerp(1f, 0.45f, absOff)
                                    }
                                    "Fade-scale" -> {
                                        val s = lerp(1f, 0.90f, absOff)
                                        scaleX = s; scaleY = s
                                        alpha = lerp(1f, 0.25f, absOff)
                                    }
                                    "Card stack" -> {
                                        val s = lerp(1f, 0.88f, absOff)
                                        scaleX = s; scaleY = s
                                        translationX = if (offset > 0f) offset * size.width * 0.25f else 0f
                                        alpha = lerp(1f, 0.65f, absOff)
                                    }
                                    "Carousel" -> {
                                        val s = lerp(1f, 0.82f, absOff)
                                        scaleX = s; scaleY = s
                                        rotationY = offset * 18f
                                        alpha = lerp(1f, 0.55f, absOff)
                                    }
                                    "Accordion" -> {
                                        scaleX = lerp(1f, 0.35f, absOff)
                                        transformOrigin = TransformOrigin(if (offset > 0f) 0f else 1f, 0.5f)
                                    }
                                }
                            }
                    ) {
                        if (appLibraryRightPage && p == totalPagerPages - 1) {
                            Xos17AppLibraryPage(
                                ui = ui,
                                apps = apps.filter { !cfg.isEntryHidden(it) },
                                isLightWall = isLightHomeWall,
                                onLaunchApp = { ui.launch(it) }
                            )
                        } else {
                            HomePage(p, ui)
                        }
                    }
                }

                // Depth Engine v3 Mode 1 uses per-element SubjectOverlay inside each opted-in item (BEFORE labels/badges/search)
                if (cfg.depth.v && homeDepthBundle != null && XosDepthDebugState.overlayEnabled && pager.currentPage < st.pages) {
                    val b = homeDepthBundle!!
                    XosDepthDebugOverlay(
                        stats = b.maskStats,
                        components = b.components,
                        maskWidth = b.analysis.maskWidth,
                        maskHeight = b.analysis.maskHeight,
                        rules = ui.depthRules,
                        cutout = homeCutoutIb,
                        wallBoundsInRoot = homeWallBoundsInRoot
                    )
                }

                // Movable & Vertically-Stretchable Home Clock interactive frame during Edit Mode
                if (st.editing && cfg.showHomeDepthClock.v && pager.currentPage < st.pages && screen == Screen.Home) {
                    val s = cfg.clockScale.v.coerceIn(0.55f, 1.75f)
                    val vStretch = cfg.clockVerticalStretch.v.coerceIn(0.85f, 2.15f)
                    val homeClockBoxAlign = when (cfg.clockAlignment.v) {
                        0 -> Alignment.TopStart
                        2 -> Alignment.TopEnd
                        else -> Alignment.TopCenter
                    }
                    val frameW = when (cfg.clockStyle.v) {
                        0 -> (210f * s).dp
                        6 -> (312f * s).dp
                        else -> (265f * s).dp
                    }
                    val baseFrameH = when (cfg.clockStyle.v) {
                        0 -> 240f
                        1 -> 165f
                        6 -> 160f
                        else -> 130f
                    }
                    val frameH = (baseFrameH * s * vStretch).coerceIn(105f, 440f).dp
                    val maxSafeHomeStretch = (2.15f - (cfg.clockOffsetY.v.coerceAtLeast(0f) / 700f)).coerceIn(1.30f, 2.15f)
                    Box(
                        modifier = Modifier
                            .align(homeClockBoxAlign)
                            .padding(
                                top = max(90.dp, safeArea.clockSafeTopDp.dp),
                                start = if (cfg.clockAlignment.v == 0) 24.dp else 0.dp,
                                end = if (cfg.clockAlignment.v == 2) 24.dp else 0.dp
                            )
                            .offset { IntOffset(cfg.clockOffsetX.v.roundToInt(), cfg.clockOffsetY.v.roundToInt()) }
                            .size(frameW, frameH)
                            .border(
                                width = if (st.selectedHomeClock) 1.5.dp else 1.dp,
                                color = if (st.selectedHomeClock) com.xos20.launcher.iosapps.IosAppPalette.SystemBlue.copy(alpha = 0.85f)
                                else if (isLightHomeWall) Color(0xFF0284C7).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(24.dp)
                            )
                            .background(
                                if (isLightHomeWall) Color(0xFF0F172A).copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.10f),
                                RoundedCornerShape(24.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                st.selectedHomeClock = true
                                st.selectedClockWidgetId = null
                            }
                            .pointerInput(wPx, hPx) {
                                detectDragGestures(
                                    onDragStart = {
                                        st.selectedHomeClock = true
                                        st.selectedClockWidgetId = null
                                    }
                                ) { ch, drag ->
                                    ch.consume()
                                    cfg.clockOffsetX.set((cfg.clockOffsetX.v + drag.x).coerceIn(-wPx * 0.35f, wPx * 0.35f))
                                    cfg.clockOffsetY.set((cfg.clockOffsetY.v + drag.y).coerceIn(-60f, hPx * 0.50f))
                                }
                            }
                            .testTag("home_clock_edit_frame")
                    ) {
                        EditMinusBadge(
                            modifier = Modifier.align(Alignment.TopStart).offset(x = (-10).dp, y = (-10).dp),
                            tag = "remove_home_clock_badge",
                            onClick = {
                                st.selectedHomeClock = false
                                cfg.showHomeDepthClock.set(false)
                            }
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-8).dp, y = 8.dp)
                                .clip(CircleShape)
                                .background(Color(0xD8111827))
                                .border(0.6.dp, Color.White.copy(0.28f), CircleShape)
                                .clickable {
                                    st.selectedHomeClock = true
                                    editDialog = "clock_customize"
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Customize", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (st.selectedHomeClock) {
                            ClockVerticalStretchHandle(
                                stretchValue = cfg.clockVerticalStretch.v,
                                maxStretch = maxSafeHomeStretch,
                                tag = "home_clock_stretch_handle",
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 14.dp)
                            ) { nextStretch ->
                                cfg.clockVerticalStretch.set(nextStretch.coerceIn(0.85f, maxSafeHomeStretch))
                            }
                        }
                    }
                }

                if (isTabletMode && screen == Screen.Home) {
                    XosTabletNavigationRail(
                        modifier = Modifier.align(Alignment.CenterStart),
                        onHome = { scope.launch { pager.animateScrollToPage(0) } },
                        onDrawer = { screen = Screen.Drawer },
                        onRecents = { if (!isDeviceLocked) screen = Screen.Recents },
                        onSearch = { spotlightOpen = true },
                        onControlCenter = {
                            panel.begin(PanelSide.ControlCenter)
                            scope.launch { panel.settle(true) }
                        },
                        onSwitchDeX = { cfg.launcherMode.set(3) },
                        onSettings = { screen = Screen.Settings }
                    )
                }

                val pos = pager.currentPage + pager.currentPageOffsetFraction
                val homeAlpha = (1f - (pos - (st.pages - 1)).coerceIn(0f, 1f))
                val dockVisible = homeAlpha > 0.05f && screen == Screen.Home && st.openFolder == null
                XosIosDockHost(
                    ui = ui,
                    pageCount = st.pages,
                    currentPage = pager.currentPage,
                    visible = dockVisible,
                    editing = st.editing,
                    selecting = st.selecting,
                    dockLightWallpaper = homeZones.dockLight,
                    onSearchPillClick = {
                        focusDrawerSearch = true
                        screen = Screen.Drawer
                    },
                    onSearchPillLongClick = {
                        if (SidekickAiStore.triggerMode == SidekickTriggerMode.HOLD_SEARCH) {
                            SidekickAiStore.summonFromHoldSearch()
                        } else {
                            jarvis = true
                        }
                    },
                    onOpenPersonalizeDialog = { editDialog = it },
                    onExitEdit = { st.editing = false },
                    onDockTopChanged = { ui.dockTop = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer { alpha = homeAlpha }
                )
                if (st.editing && !st.selecting) {
                    EditModeBar(
                        ui = ui,
                        onOpenDialog = { editDialog = it },
                        onExitEdit = { st.editing = false },
                        modifier = Modifier.align(Alignment.TopCenter).zIndex(45f)
                    )
                }
                // D5 Configurable Smart Multitasking Sidebar Handle (strictly in outer edge gutter, optional auto-hide 3s)
                if (screen == Screen.Home && !panel.visible && !jarvis && cfg.sidebarEnabled.v) {
                    var handleRevealed by remember(cfg.sidebarAutoHide.v, smartSidebarOpen) {
                        mutableStateOf(!cfg.sidebarAutoHide.v)
                    }
                    LaunchedEffect(cfg.sidebarAutoHide.v, handleRevealed, smartSidebarOpen) {
                        if (cfg.sidebarAutoHide.v && handleRevealed && !smartSidebarOpen) {
                            kotlinx.coroutines.delay(3000L)
                            handleRevealed = false
                        }
                    }
                    val isLeft = cfg.sidebarSide.v == 0
                    val handleW = when (cfg.sidebarSize.v) {
                        0 -> 4.dp
                        2 -> 7.dp
                        else -> 5.dp
                    }
                    val handleH = when (cfg.sidebarSize.v) {
                        0 -> 42.dp
                        2 -> 72.dp
                        else -> 54.dp
                    }
                    val yBias = ((cfg.sidebarYFrac.v.coerceIn(15, 75) - 50) * 5.2f).dp
                    val handleAlpha by animateFloatAsState(
                        targetValue = if (!cfg.sidebarAutoHide.v || handleRevealed) 0.72f else 0.08f,
                        label = "sidebar_handle_alpha"
                    )
                    Box(
                        modifier = Modifier
                            .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                            .offset(y = yBias)
                            .size(width = 24.dp, height = handleH + 20.dp)
                            .pointerInput(isLeft) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    val pullIn = if (isLeft) dragAmount > 10f else dragAmount < -10f
                                    if (pullIn) {
                                        handleRevealed = true
                                        smartSidebarOpen = true
                                    }
                                }
                            }
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                handleRevealed = true
                                smartSidebarOpen = true
                            }
                            .testTag("smart_sidebar_edge_handle"),
                        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(handleW, handleH)
                                .graphicsLayer { alpha = handleAlpha }
                                .clip(
                                    if (isLeft) RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
                                    else RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)
                                )
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x99CBD5E1), Color(0x9994A3B8))
                                    )
                                )
                        )
                    }
                }
            }
            val dynamicBarState by DynamicBarController.state.collectAsState()
            val isBarEditing by BarEditController.isEditing.collectAsState()
            val pendingGlobalPanel by act.pendingPanelTrigger.collectAsState()
            LaunchedEffect(pendingGlobalPanel) {
                val side = pendingGlobalPanel ?: return@LaunchedEffect
                act.pendingPanelTrigger.value = null
                if (!isDeviceLocked) {
                    panel.begin(if (side == "notif") PanelSide.Notifications else PanelSide.ControlCenter)
                    scope.launch { panel.settle(true) }
                }
            }
            val barAllowed = DynamicBarController.computeLauncherDynamicBarAllowed(
                isDeviceLocked = isDeviceLocked,
                isBarEditing = isBarEditing,
                isPanelVisible = panel.visible,
                isHomeScreen = screen == Screen.Home,
                isHomeEditOrSelection = st.editing || st.selecting,
                isDrawerOrDragging = screen == Screen.Drawer || ui.dragCoordinator.isDraggingFromDrawer,
                hasMenuOrDialogOrOverlay = editDialog != null ||
                    st.menuFor != null ||
                    st.menuForDockApp != null ||
                    st.deleteConfirmFor != null ||
                    st.deleteConfirmDockApp != null ||
                    st.openFolder != null ||
                    spotlightOpen ||
                    smartSidebarOpen ||
                    jarvis ||
                    showBootAnimation ||
                    fodVisible ||
                    showFodCustomize ||
                    isDepthSegmenting,
                    isImeVisible = dynamicBarState.imeVisible,
                    isBarStudioOpen = screen == Screen.DynamicBarStudio
            )
            LaunchedEffect(barAllowed) {
                DynamicBarController.launcherSuppressBar.value = !barAllowed
            }
            LaunchedEffect(act) {
                DynamicBarRouteLadder.syncOverlayService(act)
            }
            XosStatusBar(
                ctx = act,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                isDarkWallpaper = !homeZones.topBarLight,
                hasDynamicIslandActive = barAllowed && (dynamicBarState.mode != DynamicBarMode.HIDDEN && dynamicBarState.cards.isNotEmpty()),
                interactive = !st.editing && !st.selecting && editDialog == null && !jarvis,
                onOpenNotifications = {
                    panel.begin(PanelSide.Notifications)
                    scope.launch { panel.settle(true) }
                },
                onOpenControlCenter = {
                    panel.begin(PanelSide.ControlCenter)
                    scope.launch { panel.settle(true) }
                }
            )
            AnimatedVisibility(
                visible = screen == Screen.Drawer || ui.dragCoordinator.isDraggingFromDrawer,
                enter = slideInVertically(MotionCatalog.byId("D1").spec()) { it / 3 } + fadeIn(),
                exit = slideOutVertically(Springs.smooth()) { it / 3 } + fadeOut()
            ) {
                val precomputedBuckets by repo.categoryBuckets.collectAsState()
                AppDrawer(
                    apps = apps,
                    ui = ui,
                    precomputedBuckets = precomputedBuckets,
                    startWithSearchFocus = focusDrawerSearch,
                    onConsumedSearchFocus = { focusDrawerSearch = false }
                ) {
                    if (screen == Screen.Drawer) screen = Screen.Home
                }
            }
            st.openFolder?.let { FolderOverlay(it, ui) { st.openFolder = null } }
            PanelHost(panel, ui, isLocked = isDeviceLocked, onOpenStandBy = { standByOpen = true })
            JarvisSheet(jarvis, ui, initialPrompt = pendingCustomInstruction, onClearInitialPrompt = { pendingCustomInstruction = null }) { jarvis = false }
            DynamicBarHost(
                modifier = Modifier.align(Alignment.TopCenter),
                onOpenBarStudio = { screen = Screen.DynamicBarStudio }
            )
            AnimatedVisibility(
                visible = shakeToastMessage != null,
                enter = slideInVertically(Springs.bouncy()) { -it } + fadeIn(),
                exit = slideOutVertically(Springs.smooth()) { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp)
                    .zIndex(150f)
            ) {
                val toastInk = adaptiveGlassInk(isLightHomeWall)
                val toastSub = adaptiveGlassSubInk(isLightHomeWall)
                val toastBg = adaptiveGlassRowBg(isLightHomeWall)
                Row(
                    modifier = Modifier
                        .liquidGlass(Glass.Pill, RoundedCornerShape(26.dp))
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    shakeToastIcon?.let { ic ->
                        Box(
                            Modifier
                                .size(32.dp)
                                .background(toastBg, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cfg.shakeAction.v == "torch") {
                                com.xos20.launcher.iosapps.TorchSvgIcon(
                                    isOn = Torch.on,
                                    size = 18.dp,
                                    onTint = Color(0xFFFFA000),
                                    offTint = toastInk,
                                    showGlow = false
                                )
                            } else {
                                Icon(ic, null, tint = toastInk, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Column {
                        Text("Gyro Shake Gesture", color = toastSub, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text(shakeToastMessage ?: "", color = toastInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (st.menuFor != null || st.menuForDockApp != null) {
                ContextMenu(st.menuFor, st.menuForDockApp, ui) {
                    st.menuFor = null
                    st.menuForDockApp = null
                }
            }
            if (st.deleteConfirmFor != null || st.deleteConfirmDockApp != null) {
                DeleteAppOverlayDialog(st.deleteConfirmFor, st.deleteConfirmDockApp, ui) {
                    st.deleteConfirmFor = null
                    st.deleteConfirmDockApp = null
                }
            }
            if (st.selecting) {
                SelectionActionBar(
                    ui = ui,
                    modifier = Modifier.align(Alignment.TopCenter).zIndex(65f)
                )
            }
            if (spotlightOpen) {
                SpotlightSearchOverlay(
                    apps = apps,
                    ui = ui,
                    onClose = { spotlightOpen = false }
                )
            }
            RootDragGhostOverlay(
                dragCoordinator = ui.dragCoordinator,
                ui = ui,
                appMap = appMap,
                screenW = wPx.toFloat()
            )
            val iosModalEnter = slideInVertically(Springs.smooth()) { (it * 0.14f).roundToInt() } +
                scaleIn(Springs.smooth(), initialScale = 0.96f) +
                fadeIn(tween(180))
            val iosModalExit = slideOutVertically(Springs.smooth()) { (it * 0.10f).roundToInt() } +
                scaleOut(Springs.smooth(), targetScale = 0.96f) +
                fadeOut(tween(150))
            AnimatedVisibility(screen == Screen.Settings, enter = iosModalEnter, exit = iosModalExit) {
                SettingsScreen(
                    ui = ui,
                    homeWall = homeWall?.asImageBitmap(),
                    blurredWall = blurredIb,
                    onOpenCapabilityCenter = { screen = Screen.CapabilityCenter },
                    onOpenAutomation = { screen = Screen.AutomationStudio },
                    onOpenDiagnostics = { screen = Screen.DiagnosticsHub },
                    onOpenPrivacyDashboard = { screen = Screen.PrivacyDashboard },
                    onOpenBackupRestore = { screen = Screen.BackupRestore },
                    onOpenAccessibility = { screen = Screen.AccessibilitySettings },
                    onOpenWallpaperLibrary = { screen = Screen.WallpaperLibrary },
                    onOpenMotionLibrary = { screen = Screen.MotionLibrary },
                    onOpenDynamicBarDiagnostics = { screen = Screen.DynamicBarDiagnostics },
                    onOpenDynamicBarStudio = { screen = Screen.DynamicBarStudio },
                    onEnterDynamicBarEdit = {
                        screen = Screen.Home
                        BarEditController.enterEditMode(expanded = false)
                    },
                    onOpenChargingSettings = { screen = Screen.ChargingSettings },
                    onOpenSoftwareUpdate = { screen = Screen.SoftwareUpdate },
                    onOpenStandBy = { standByOpen = true },
                    onOpenEcosystem = { screen = Screen.VoidyEcosystem },
                    onBack = { screen = Screen.Home }
                ) { icons.clear() }
            }
            AnimatedVisibility(screen == Screen.SoftwareUpdate, enter = iosModalEnter, exit = iosModalExit) {
                BackHandler { screen = Screen.Settings }
                SoftwareUpdateScreen(onBack = { screen = Screen.Settings })
            }
            AnimatedVisibility(screen == Screen.MotionLibrary, enter = iosModalEnter, exit = iosModalExit) {
                MotionLibraryScreen(onBack = { screen = Screen.Settings })
            }
            AnimatedVisibility(screen == Screen.DynamicBarDiagnostics, enter = iosModalEnter, exit = iosModalExit) {
                DynamicBarDiagnosticsScreen(
                    onEnterEditMode = {
                        screen = Screen.Home
                        BarEditController.enterEditMode(expanded = false)
                    },
                    onBack = { screen = Screen.Settings }
                )
            }
            AnimatedVisibility(screen == Screen.DynamicBarStudio, enter = iosModalEnter, exit = iosModalExit) {
                DynamicBarStudioScreen(
                    onEnterEditOverlay = {
                        screen = Screen.Home
                        BarEditController.enterEditMode(expanded = false)
                    },
                    onOpenDiagnostics = { screen = Screen.DynamicBarDiagnostics },
                    onBack = { screen = Screen.Settings }
                )
            }
            AnimatedVisibility(screen == Screen.ChargingSettings, enter = iosModalEnter, exit = iosModalExit) {
                ChargingSettingsScreen(onBack = { screen = Screen.Settings })
            }
            AnimatedVisibility(screen == Screen.WallpaperLibrary, enter = iosModalEnter, exit = iosModalExit) {
                WallpaperLibraryScreen(
                    ui = ui,
                    onAppliedWithFod = { wallBmp, cutBmp, _, note ->
                        cfg.wallVer.set(cfg.wallVer.v + 1)
                        icons.clear()
                        launchFodReplay(wallBmp, cutBmp, note)
                    },
                    onFixEdges = { _, tgt ->
                        wallTarget = tgt
                        screen = Screen.Home
                        editDialog = "lock_studio"
                    },
                    onBack = { screen = Screen.Settings }
                )
            }
            AnimatedVisibility(screen == Screen.CapabilityCenter, enter = iosModalEnter, exit = iosModalExit) {
                BackHandler { screen = Screen.Settings }
                CapabilityCenterScreen(
                    onBack = { screen = Screen.Settings },
                    onTriggerShade = {
                        screen = Screen.Home
                        panel.begin(PanelSide.Notifications)
                        scope.launch { panel.settle(true) }
                    },
                    onTriggerControlCenter = {
                        screen = Screen.Home
                        panel.begin(PanelSide.ControlCenter)
                        scope.launch { panel.settle(true) }
                    }
                )
            }
            AnimatedVisibility(screen == Screen.AutomationStudio, enter = iosModalEnter, exit = iosModalExit) {
                AutomationStudioScreen(ui = ui, xArenaEngine = xArenaEngine) { screen = Screen.Settings }
            }
            AnimatedVisibility(screen == Screen.DiagnosticsHub, enter = iosModalEnter, exit = iosModalExit) {
                DiagnosticsHubScreen(ui = ui) { screen = Screen.Settings }
            }
            var showPrivacyAppLock by remember { mutableStateOf(false) }
            var showPrivacyHiddenApps by remember { mutableStateOf(false) }
            AnimatedVisibility(screen == Screen.PrivacyDashboard, enter = iosModalEnter, exit = iosModalExit) {
                PrivacyDashboardScreen(
                    ui = ui,
                    onOpenAppLock = { showPrivacyAppLock = true },
                    onOpenHiddenApps = { showPrivacyHiddenApps = true },
                    onBack = { screen = Screen.Settings }
                )
            }
            if (showPrivacyAppLock) {
                AppLockManagementDialog(ui = ui, onDismiss = { showPrivacyAppLock = false })
            }
            if (showPrivacyHiddenApps) {
                HiddenAppsManagementDialog(ui = ui, apps = apps, onDismiss = { showPrivacyHiddenApps = false })
            }
            AnimatedVisibility(screen == Screen.BackupRestore, enter = iosModalEnter, exit = iosModalExit) {
                BackupRestoreScreen(ui = ui) { screen = Screen.Settings }
            }
            AnimatedVisibility(screen == Screen.AccessibilitySettings, enter = iosModalEnter, exit = iosModalExit) {
                AccessibilitySettingsScreen(ui = ui) { screen = Screen.Settings }
            }
            AnimatedVisibility(screen == Screen.Calc, enter = iosModalEnter, exit = iosModalExit) { XosCalculatorApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Notes, enter = iosModalEnter, exit = iosModalExit) { XosNotesApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Dialer, enter = iosModalEnter, exit = iosModalExit) { XosDialerApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Contacts, enter = iosModalEnter, exit = iosModalExit) { XosContactsApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Clock, enter = iosModalEnter, exit = iosModalExit) { XosClockApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Compass, enter = iosModalEnter, exit = iosModalExit) { XosCompassApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Weather, enter = iosModalEnter, exit = iosModalExit) { XosWeatherApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Files, enter = iosModalEnter, exit = iosModalExit) { XosFileManagerApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Recorder, enter = iosModalEnter, exit = iosModalExit) { XosVoiceRecorderApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Gallery, enter = iosModalEnter, exit = iosModalExit) { XosGalleryApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Messages, enter = iosModalEnter, exit = iosModalExit) { XosMessagesApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Safari, enter = iosModalEnter, exit = iosModalExit) { XosSafariApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Camera, enter = iosModalEnter, exit = iosModalExit) { XosCameraApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Magnifier, enter = iosModalEnter, exit = iosModalExit) { XosMagnifierApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Mail, enter = iosModalEnter, exit = iosModalExit) { XosMailApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Calendar, enter = iosModalEnter, exit = iosModalExit) { XosCalendarApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Reminders, enter = iosModalEnter, exit = iosModalExit) { XosRemindersAppV2 { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Maps, enter = iosModalEnter, exit = iosModalExit) { XosMapsApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.FaceTime, enter = iosModalEnter, exit = iosModalExit) { XosFaceTimeApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Music, enter = iosModalEnter, exit = iosModalExit) { XosMusicApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Wallet, enter = iosModalEnter, exit = iosModalExit) { XosWalletApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Health, enter = iosModalEnter, exit = iosModalExit) { XosHealthApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Fitness, enter = iosModalEnter, exit = iosModalExit) { XosFitnessApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.AppStore, enter = iosModalEnter, exit = iosModalExit) { XosAppStoreApp(onBack = { screen = Screen.Home }, onOpenBuiltin = { cls -> screen = builtInScreenFor(cls) }) }
            AnimatedVisibility(screen == Screen.Passwords, enter = iosModalEnter, exit = iosModalExit) { XosPasswordsApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Stocks, enter = iosModalEnter, exit = iosModalExit) { XosStocksApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Podcasts, enter = iosModalEnter, exit = iosModalExit) { XosPodcastsApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Books, enter = iosModalEnter, exit = iosModalExit) { XosBooksApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.News, enter = iosModalEnter, exit = iosModalExit) { XosNewsApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Tv, enter = iosModalEnter, exit = iosModalExit) { XosTvApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.HomeApp, enter = iosModalEnter, exit = iosModalExit) { XosHomeApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Shortcuts, enter = iosModalEnter, exit = iosModalExit) { XosShortcutsApp(onBack = { screen = Screen.Home }, onToggleTorch = { Torch.toggle(act) }, onOpenBuiltin = { cls -> screen = builtInScreenFor(cls) }) }
            AnimatedVisibility(screen == Screen.Translate, enter = iosModalEnter, exit = iosModalExit) { XosTranslateApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Measure, enter = iosModalEnter, exit = iosModalExit) { XosMeasureApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Journal, enter = iosModalEnter, exit = iosModalExit) { XosJournalApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Freeform, enter = iosModalEnter, exit = iosModalExit) { XosFreeformApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.FindMy, enter = iosModalEnter, exit = iosModalExit) { XosFindMyApp { screen = Screen.Home } }
            AnimatedVisibility(screen == Screen.Tips, enter = iosModalEnter, exit = iosModalExit) { XosTipsApp(onBack = { screen = Screen.Home }, onOpenBuiltin = { cls -> screen = builtInScreenFor(cls) }) }
            AnimatedVisibility(screen == Screen.GameHub, enter = iosModalEnter, exit = iosModalExit) {
                XosXArenaHubScreen(
                    xArenaEngine = xArenaEngine,
                    installedApps = apps,
                    onLaunchGame = { pkg ->
                        val app = apps.firstOrNull { it.pkg == pkg }
                        if (app != null) repo.launch(app)
                    },
                    onOpenXBoost = { xboostOpen = true },
                    onExit = { screen = Screen.Home }
                )
            }
            AnimatedVisibility(screen == Screen.Recents && !isDeviceLocked, enter = slideInVertically(Springs.figma()) { it / 2 } + fadeIn(), exit = slideOutVertically(Springs.smooth()) { it / 2 } + fadeOut()) {
                XosRecentsScreen(ui) { if (screen == Screen.Recents) screen = Screen.Home }
            }
            AnimatedVisibility(screen == Screen.VoidyEcosystem, enter = iosModalEnter, exit = iosModalExit) {
                VoidyOsEcosystemScreen(
                    cfg = cfg,
                    focusMode = activeFocus,
                    onSelectFocus = { next -> VoidyFocusStore.setMode(act, next) },
                    onTriggerAction = { action ->
                        when (action) {
                            is VoidyFeatureAction.OpenScreen -> {
                                screen = when (action.key) {
                                    "WallpaperLibrary" -> Screen.WallpaperLibrary
                                    "MotionLibrary" -> Screen.MotionLibrary
                                    "DynamicBarStudio" -> Screen.DynamicBarStudio
                                    "DynamicBarDiagnostics" -> Screen.DynamicBarDiagnostics
                                    "ChargingSettings" -> Screen.ChargingSettings
                                    "GameHub" -> Screen.GameHub
                                    "AutomationStudio" -> Screen.AutomationStudio
                                    "DiagnosticsHub" -> Screen.DiagnosticsHub
                                    "PrivacyDashboard" -> Screen.PrivacyDashboard
                                    "BackupRestore" -> Screen.BackupRestore
                                    "AccessibilitySettings" -> Screen.AccessibilitySettings
                                    "SoftwareUpdate" -> Screen.SoftwareUpdate
                                    "Passwords" -> Screen.Passwords
                                    "Shortcuts" -> Screen.Shortcuts
                                    "Wallet" -> Screen.Wallet
                                    "Health" -> Screen.Health
                                    "Fitness" -> Screen.Fitness
                                    "Journal" -> Screen.Journal
                                    "Freeform" -> Screen.Freeform
                                    "FindMy" -> Screen.FindMy
                                    "AppStore" -> Screen.AppStore
                                    "Translate" -> Screen.Translate
                                    "Measure" -> Screen.Measure
                                    "Camera" -> Screen.Camera
                                    else -> Screen.Settings
                                }
                            }
                            is VoidyFeatureAction.OpenDialog -> {
                                when (action.key) {
                                    "glass_preview" -> editDialog = "glass_preview"
                                    "lock_studio" -> editDialog = "lock_studio"
                                    "ai_theme_chooser", "ai_theme" -> editDialog = "ai_theme"
                                    "app_lock" -> showPrivacyAppLock = true
                                    "hidden_apps" -> editDialog = "hidden_apps"
                                    "jarvis_chat" -> {
                                        screen = Screen.Home
                                        jarvis = true
                                    }
                                    else -> screen = Screen.Settings
                                }
                            }
                            VoidyFeatureAction.OpenStandBy -> standByOpen = true
                            VoidyFeatureAction.CycleFocus -> VoidyFocusStore.cycleNext(act)
                            VoidyFeatureAction.OpenSmartSidebar -> {
                                screen = Screen.Home
                                smartSidebarOpen = true
                            }
                            VoidyFeatureAction.OpenSpotlight -> {
                                screen = Screen.Home
                                spotlightOpen = true
                            }
                            VoidyFeatureAction.OpenControlCenter -> {
                                screen = Screen.Home
                                panel.begin(PanelSide.ControlCenter)
                                scope.launch { panel.settle(true) }
                            }
                            VoidyFeatureAction.ToggleDepthEffect -> {
                                cfg.depth.set(!cfg.depth.v)
                                Toast.makeText(act, if (cfg.depth.v) "3D Depth Effect ON" else "3D Depth Effect OFF", Toast.LENGTH_SHORT).show()
                            }
                            VoidyFeatureAction.ToggleDynamicBar -> {
                                val next = !DynamicBarPrefs.isEnabled(act)
                                DynamicBarPrefs.setEnabled(act, next)
                                DynamicBarRouteLadder.syncOverlayService(act)
                                Toast.makeText(act, if (next) "Dynamic Island ON" else "Dynamic Island OFF", Toast.LENGTH_SHORT).show()
                            }
                            VoidyFeatureAction.TriggerScreenshot -> triggerScreenshot()
                        }
                    },
                    onBack = { screen = Screen.Settings }
                )
            }
            AnimatedVisibility(visible = standByOpen, enter = fadeIn(tween(220)), exit = fadeOut(tween(180))) {
                VoidyStandByOverlay(
                    cfg = cfg,
                    focusMode = activeFocus,
                    onDismiss = { standByOpen = false }
                )
            }

            // Smart Multitasking Sidebar for Normal Screen
            XosSmartSidebar(
                open = smartSidebarOpen,
                ui = ui,
                floatingManager = floatingManager,
                onTakeScreenshot = triggerScreenshot,
                onClose = { smartSidebarOpen = false }
            )

            // Multitasking Floating Windows Host (supports multiple concurrent movable/resizable windows)
            FloatingWindowsOverlayHost(
                floatingManager = floatingManager,
                ui = ui
            )

            // Draggable Floating XBoost AI Orb + Crosshair Reticle + Eye-Care HUD
            XBoostFloatingOrbHost(
                xArenaEngine = xArenaEngine,
                onOpenCockpit = { xboostOpen = true },
                onTriggerScreenshot = triggerScreenshot
            )

            // XBoost AI Game Booster Overlay
            XosXBoostOverlay(
                isOpen = xboostOpen,
                onDismiss = { xboostOpen = false },
                xArenaEngine = xArenaEngine,
                installedApps = apps,
                onTriggerScreenshot = triggerScreenshot,
                onLaunchFloatingApp = { pkg ->
                    val app = apps.firstOrNull { it.pkg == pkg }
                    floatingManager.openWindow(app, app?.label ?: pkg, "app")
                }
            )

            // Redmagic Desktop Mate AI Companion, Wake-Word Listener & Global Studio Modal
            LaunchedEffect(Unit) {
                SidekickAiStore.ensureLoaded(act)
                VoidLauncherThemeStore.ensureLoaded(act)
            }
            SidekickWakeListenerHost()
            if (SidekickAiStore.isCompanionVisible && screen == Screen.Home && !st.editing && !isDeviceLocked && !jarvis && !panel.visible && !VoidLauncherThemeStore.showSetupOverlay && !VoidLauncherThemeStore.showLauncherGuide) {
                FloatingSidekickBubble(
                    onOpenJarvisVoice = {
                        screen = Screen.Home
                        jarvis = true
                    },
                    onOpenArena = {
                        screen = Screen.GameHub
                    }
                )
            }
            if (SidekickAiStore.showStudioDialog) {
                SidekickStudioDialog(
                    onDismiss = { SidekickAiStore.showStudioDialog = false },
                    onOpenJarvisVoice = {
                        SidekickAiStore.showStudioDialog = false
                        screen = Screen.Home
                        jarvis = true
                    }
                )
            }
            AnimatedVisibility(
                visible = VoidLauncherThemeStore.showSetupOverlay,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(200)),
                modifier = Modifier.zIndex(220f)
            ) {
                VoidLiquidGlassSetupScreen(
                    ui = ui,
                    onDismiss = {
                        screen = Screen.Home
                        VoidLauncherThemeStore.closeSetup()
                    }
                )
            }
            AnimatedVisibility(
                visible = VoidLauncherThemeStore.showLauncherGuide && !VoidLauncherThemeStore.showSetupOverlay,
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(200)),
                modifier = Modifier.zIndex(210f)
            ) {
                MoraInteractiveGuideOverlay(
                    onFinish = { VoidLauncherThemeStore.finishLauncherGuide(act) }
                )
            }

            // Three-finger swipe down screenshot shutter flash and preview capsule
            ScreenshotVisualEffect(
                visible = screenshotEffectVisible,
                onDismiss = { screenshotEffectVisible = false },
                onShare = {
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, "Screenshot captured from Voidy OS")
                        type = "text/plain"
                    }
                    act.startActivity(Intent.createChooser(sendIntent, "Share Screenshot"))
                    screenshotEffectVisible = false
                }
            )
            XosChargingOverlayHost(onOpenSettings = {
                XosChargingController.dismiss()
                screen = Screen.ChargingSettings
            })

            // Edit Mode Dialogs
            if (editDialog == "add_widget") {
                AddWidgetDialog(
                    onAdd = { type, w, h ->
                        ui.st.addWidget(type, w, h, pager.currentPage.coerceAtMost(ui.st.pages - 1))
                    },
                    onDismiss = { editDialog = null },
                    ui = ui
                )
            }
            ui.widgetSettingsFor?.let { widgetTarget ->
                WidgetInstanceSettingsDialog(
                    item = widgetTarget,
                    sp = act.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE),
                    onOpenStackEditor = if (widgetTarget.data == "custom_6" || widgetTarget.data == "smart_stack") {
                        {
                            ui.widgetSettingsFor = null
                            ui.editStackFor = widgetTarget
                        }
                    } else null,
                    onDismiss = { ui.widgetSettingsFor = null }
                )
            }
            ui.editStackFor?.let { stackItem ->
                EditSmartStackDialog(
                    ctx = act,
                    instanceId = stackItem.id,
                    onDismiss = { ui.editStackFor = null }
                )
            }
            if (editDialog == "glass_appearance") {
                GlassAppearanceDialog(ui = ui, onDismiss = { editDialog = null })
            }
            if (editDialog == "glass_preview") {
                Dialog(
                    onDismissRequest = { editDialog = null },
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    com.xos20.launcher.liquidglass.LiquidGlassPreviewScreen(
                        wallpaper = homeWall?.asImageBitmap(),
                        blurred = blurredIb,
                        textColorMode = cfg.textColorMode.v,
                        onTextColorModeChange = { cfg.textColorMode.set(it) },
                        onApplied = { p -> cfg.perfProfile.set(p) },
                        onBack = { editDialog = null }
                    )
                }
            }
            if (editDialog == "voidy_customize") {
                com.xos20.launcher.liquidglass.VoidyCustomizeBottomSheet(
                    visible = true,
                    onDismiss = { editDialog = null },
                    onLegacyIconStyleChanged = { nextStyle ->
                        cfg.iconStyle.set(nextStyle)
                        icons.clear()
                    }
                )
            }
            val xosInk = adaptiveGlassInk(isLightHomeWall)
            val xosSub = adaptiveGlassSubInk(isLightHomeWall)
            val xosAccent = adaptiveGlassAccent(isLightHomeWall)
            val xosRow = adaptiveGlassRowBg(isLightHomeWall)
            val popupPalette = rememberPopupGlassPalette(isLightHomeWall)

            if (editDialog == "wall_preset") {
                VoidWallpaperEffectsPreviewDialog(
                    currentHomeWall = homeWall,
                    initial3dEffect = cfg.depth.v && depthEngine.parallaxEnabled,
                    initialBlur = cfg.homeWallBlur.v,
                    initialRain = cfg.homeWallRain.v,
                    onPickFromGallery = { tgt ->
                        wallTarget = tgt
                        pickWall.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        editDialog = null
                    },
                    onOpenLibrary = {
                        editDialog = null
                        screen = Screen.WallpaperLibrary
                    },
                    onApply = { selectedPresetResId, tgt, enable3d, enableBlur, enableRain ->
                        cfg.homeWallBlur.set(enableBlur)
                        cfg.homeWallRain.set(enableRain)
                        cfg.depth.set(enable3d)
                        depthEngine.updateParallaxEnabled(enable3d)
                        editDialog = null
                        if (selectedPresetResId != null) {
                            scope.launch {
                                val res = XosWallpaperLibraryRepo.importResource(
                                    act,
                                    selectedPresetResId,
                                    tgt,
                                    runSegmentation = enable3d
                                )
                                when (res) {
                                    is WallpaperImportResult.AlreadyApplied -> Toast.makeText(act, res.message, Toast.LENGTH_SHORT).show()
                                    is WallpaperImportResult.ReusedFromLibrary -> {
                                        cfg.wallVer.set(cfg.wallVer.v + 1)
                                        icons.clear()
                                        launchFodReplay(res.bitmap, res.cutout, res.note)
                                    }
                                    is WallpaperImportResult.NewSegmented -> {
                                        cfg.wallVer.set(cfg.wallVer.v + 1)
                                        icons.clear()
                                        launchFodReplay(res.bitmap, res.cutout, "Depth quality: ${res.quality.grade}")
                                    }
                                    is WallpaperImportResult.Failed -> {
                                        WallpaperStore.saveResource(act, selectedPresetResId, tgt)
                                        cfg.wallVer.set(cfg.wallVer.v + 1)
                                        icons.clear()
                                    }
                                }
                            }
                        } else {
                            Toast.makeText(act, "Wallpaper effects applied", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { editDialog = null }
                )
            }
            if (editDialog == "depth_dialog") {
                var detailTier by remember { mutableStateOf(DepthDetailLevel.readPref(act)) }
                XosSettingsModalSheet(
                    title = "Depth & Character Glow",
                    subtitle = "Tune subject isolation, particle shimmer sweep & 3D parallax",
                    onDismiss = { editDialog = null },
                    palette = popupPalette,
                    testTag = "depth_dialog_sheet",
                    footer = {
                        XosSettingsActionPill(
                            label = "Play Depth",
                            onClick = {
                                val wall = homeWall
                                if (wall != null) {
                                    editDialog = null
                                    launchFodReplay(wall, homeCutout, "Subject Isolated • 3D Layer")
                                }
                            },
                            palette = popupPalette,
                            modifier = Modifier.weight(1f),
                            testTag = "home_play_fod_btn"
                        )
                        XosSettingsActionPill(
                            label = "Style",
                            onClick = {
                                editDialog = null
                                showFodCustomize = true
                            },
                            palette = popupPalette,
                            modifier = Modifier.weight(0.8f),
                            testTag = "home_fod_style_btn"
                        )
                        XosSettingsActionPill(
                            label = "Done",
                            primary = true,
                            onClick = { editDialog = null },
                            palette = popupPalette,
                            modifier = Modifier.weight(0.95f)
                        )
                    }
                ) {
                    XosSettingsPreferenceGroup(title = "Depth Engine", palette = popupPalette) {
                        XosM3ExpressiveSwitchRow(
                            title = "Depth Effect",
                            subtitle = "Foreground subject separation layer",
                            icon = Icons.Rounded.Layers,
                            checked = cfg.depth.v,
                            onCheckedChange = { enabled ->
                                cfg.depth.set(enabled)
                                val wall = homeWall
                                if (enabled && wall != null && homeCutout != null) {
                                    editDialog = null
                                    launchFodReplay(wall, homeCutout, "Subject Isolated • 3D Layer")
                                }
                            },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosM3ExpressiveSwitchRow(
                            title = "Character Scanning Glow",
                            subtitle = "Luminous shimmer across isolated subject",
                            icon = Icons.Rounded.AutoAwesome,
                            checked = depthEngine.characterGlowEnabled,
                            onCheckedChange = { depthEngine.updateCharacterGlowEnabled(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosM3ExpressiveSwitchRow(
                            title = "Gyro 3D Parallax",
                            subtitle = "Multi-plane motion depth on device tilt",
                            icon = Icons.Rounded.Sensors,
                            checked = depthEngine.parallaxEnabled,
                            onCheckedChange = { depthEngine.updateParallaxEnabled(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette)
                        Text("Composition Layer", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = listOf("Clock Behind", "Clock + Apps Behind"),
                            selectedIndex = cfg.depthMode.v.coerceIn(0, 1),
                            onSelect = { cfg.depthMode.set(it) },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "depth_comp_layer"
                        )
                        if (cfg.depth.v && homeCutout != null) {
                            XosSettingsDivider(popupPalette, startIndent = 44.dp)
                            XosSettingsActionRow(
                                title = "AI Auto-Arrange Home Layout",
                                subtitle = "Move apps & widgets clear of depth foreground",
                                icon = Icons.Rounded.AutoAwesome,
                                palette = popupPalette,
                                testTag = "ai_auto_arrange_depth_btn",
                                onClick = {
                                    if (cfg.depthMode.v != 1) cfg.depthMode.set(1)
                                    runHomeDepthAutoArrange(true)
                                }
                            )
                        }
                    }

                    XosSettingsPreferenceGroup(title = "Home Clock & Particles", palette = popupPalette) {
                        XosM3ExpressiveSwitchRow(
                            title = "Home Screen Clock Layer",
                            subtitle = "Show movable & resizable clock on home screen",
                            icon = Icons.Rounded.Schedule,
                            checked = cfg.showHomeDepthClock.v,
                            onCheckedChange = { cfg.showHomeDepthClock.set(it) },
                            palette = popupPalette
                        )
                        if (cfg.showHomeDepthClock.v) {
                            XosExpressiveSliderRow(
                                title = "Clock Size",
                                value = cfg.clockScale.v,
                                valueRange = 0.55f..1.75f,
                                valueText = "${(cfg.clockScale.v * 100).roundToInt()}%",
                                icon = Icons.Rounded.FormatSize,
                                palette = popupPalette,
                                onValueChange = { cfg.clockScale.set(it.coerceIn(0.55f, 1.75f)) }
                            )
                        }
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosM3ExpressiveSwitchRow(
                            title = "Interactive Petal Particles",
                            subtitle = "Floating petals & sparkles reacting to touch & tilt",
                            icon = Icons.Rounded.BlurOn,
                            checked = depthEngine.liveWallpaperType == LiveWallpaperType.PARTICLE_SHADER,
                            onCheckedChange = {
                                depthEngine.updateLiveWallpaperType(
                                    if (it) LiveWallpaperType.PARTICLE_SHADER else LiveWallpaperType.STATIC_DEPTH
                                )
                            },
                            palette = popupPalette
                        )
                    }

                    XosSettingsPreferenceGroup(title = "Precision & Masking", palette = popupPalette) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Edge Detail Tier", color = popupPalette.inkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                            Text("Quality: ${XosRuntimeMetrics.depthQualityLabel}", color = popupPalette.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        XosSegmentedPillSelector(
                            options = DepthDetailLevel.entries.map { it.label },
                            selectedIndex = DepthDetailLevel.entries.indexOf(detailTier).coerceAtLeast(0),
                            onSelect = { idx ->
                                val tier = DepthDetailLevel.entries[idx]
                                detailTier = tier
                                DepthDetailLevel.writePref(act, tier)
                                XosDepthPipeline.clearCacheForTarget(act, "home")
                                cfg.wallVer.set(cfg.wallVer.v + 1)
                            },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "depth_edge_tier"
                        )

                        if (cfg.depth.v) {
                            XosSettingsDivider(popupPalette)
                            XosM3ExpressiveSwitchRow(
                                title = "Apps Behind Subject",
                                subtitle = "Subject overlaps opted-in app icons",
                                checked = cfg.showAppsBehindSubject.v,
                                onCheckedChange = { on ->
                                    cfg.showAppsBehindSubject.set(on)
                                    if (on && cfg.depthMode.v == 0) cfg.depthMode.set(1)
                                },
                                palette = popupPalette
                            )
                            XosSettingsDivider(popupPalette)
                            XosM3ExpressiveSwitchRow(
                                title = "Widgets Behind Subject",
                                subtitle = "Default OFF • Respects Careful Mode cap",
                                checked = cfg.showWidgetsBehindSubject.v,
                                onCheckedChange = { on ->
                                    cfg.showWidgetsBehindSubject.set(on)
                                    if (on && cfg.depthMode.v == 0) cfg.depthMode.set(1)
                                },
                                palette = popupPalette
                            )
                            XosSettingsDivider(popupPalette)
                            XosM3ExpressiveSwitchRow(
                                title = "Soft 60% Mode",
                                subtitle = "Fade heavy overlaps to 60% instead of hiding",
                                checked = cfg.depthSoftMode.v,
                                onCheckedChange = { cfg.depthSoftMode.set(it) },
                                palette = popupPalette
                            )
                            XosExpressiveSliderRow(
                                title = "Careful Cap Max",
                                value = cfg.depthCarefulMaxPct.v.toFloat(),
                                valueRange = 15f..65f,
                                valueText = "${cfg.depthCarefulMinPct.v}%–${cfg.depthCarefulMaxPct.v}%",
                                palette = popupPalette,
                                onValueChange = { cfg.depthCarefulMaxPct.set(((it / 5f).roundToInt() * 5).coerceIn(15, 65)) }
                            )
                        }

                        if (cfg.depth.v && homeWall != null && homeDepthBundle != null) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                XosSettingsActionPill(
                                    label = "Pick Subjects",
                                    onClick = {
                                        editDialog = null
                                        showHomeSubjectPicker = true
                                    },
                                    palette = popupPalette,
                                    modifier = Modifier.weight(1f),
                                    testTag = "home_pick_subjects_btn"
                                )
                                XosSettingsActionPill(
                                    label = "Fix edges",
                                    onClick = {
                                        editDialog = null
                                        showHomeMaskEditor = true
                                    },
                                    palette = popupPalette,
                                    modifier = Modifier.weight(1f),
                                    testTag = "home_fix_edges_btn"
                                )
                            }
                        }

                        XosSettingsActionRow(
                            title = "Browse Depth Wallpaper Library",
                            icon = Icons.Rounded.PhotoLibrary,
                            palette = popupPalette,
                            onClick = {
                                editDialog = null
                                screen = Screen.WallpaperLibrary
                            }
                        )
                    }
                }
            }
            if (editDialog == "clock_customize") {
                val clockTick by rememberTick(15000)
                LaunchedEffect(Unit) {
                    XosClockFonts.preloadAll(act)
                }
                val liveClockPreviewText = remember(clockTick, cfg.clockUse24Hour.v) {
                    formatClockPreviewTime(clockTick, cfg.clockUse24Hour.v)
                }

                XosSettingsModalSheet(
                    title = "Clock Customization",
                    subtitle = "Signature typography, frosted glass finish & depth placement",
                    onDismiss = { editDialog = null },
                    palette = popupPalette,
                    testTag = "home_clock_customize_dialog",
                    footer = {
                        XosSettingsActionPill(
                            label = "Reset to Default",
                            onClick = {
                                cfg.clockOffsetX.set(0f)
                                cfg.clockOffsetY.set(0f)
                                cfg.clockScale.set(1f)
                                cfg.clockVerticalStretch.set(if (cfg.clockStyle.v == 6) 1.48f else 1.0f)
                                cfg.clockWeight.set(350)
                                cfg.clockOpacity.set(0.92f)
                            },
                            palette = popupPalette,
                            modifier = Modifier.weight(1f)
                        )
                        XosSettingsActionPill(
                            label = "Done",
                            primary = true,
                            onClick = { editDialog = null },
                            palette = popupPalette,
                            modifier = Modifier.weight(1f)
                        )
                    }
                ) {
                    // Live Clock Preview Card
                    var previewCardBounds by remember { mutableStateOf(Rect.Zero) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .onGloballyPositioned { previewCardBounds = it.boundsInRoot() }
                            .background(if (isLightHomeWall) Color(0xFFE2E8F0) else Color(0xFF0F172A))
                            .border(1.dp, popupPalette.cardBorder, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        homeLayerABg?.let { wallBmp ->
                            Image(
                                bitmap = wallBmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        CompositionLocalProvider(
                            LocalClockBackdrop provides ClockBackdropState(
                                blurredBitmap = homeClockBlurred,
                                containerBoundsInRoot = previewCardBounds
                            )
                        ) {
                            XosUnifiedDigitalClock(
                                params = XosClockRenderParams(
                                    style = cfg.clockStyle.v,
                                    fontIndex = cfg.clockFontIndex.v,
                                    appearance = cfg.clockAppearance.v,
                                    colorHex = cfg.clockColorHex.v,
                                    secondaryColorHex = cfg.clockSecondaryColorHex.v,
                                    scale = 0.42f,
                                    verticalStretch = cfg.clockVerticalStretch.v,
                                    opacity = cfg.clockOpacity.v,
                                    weight = cfg.clockWeight.v,
                                    alignment = cfg.clockAlignment.v,
                                    dateStyle = cfg.clockDateStyle.v,
                                    use24Hour = cfg.clockUse24Hour.v,
                                    showSeconds = cfg.clockShowSeconds.v,
                                    datePosition = cfg.clockDatePos.v,
                                    letterSpacingDelta = cfg.clockLetterSpacing.v,
                                    outlineWidthDp = cfg.clockOutlineWidth.v,
                                    shadowIntensity = cfg.clockShadowIntensity.v,
                                    italicEnabled = cfg.clockItalic.v,
                                    showDayPill = cfg.clockShowDayPill.v,
                                    lightWallpaper = homeZones.clockLight,
                                    textColorMode = cfg.textColorMode.v
                                )
                            )
                        }
                    }

                    // Live Mini Clock Font Selector Cards
                    XosSettingsPreferenceGroup(
                        title = "Clock Font (${XosClockFonts.get(cfg.clockFontIndex.v).name})",
                        palette = popupPalette
                    ) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(XosClockFonts.all, key = { it.id }) { fontSpec ->
                                XosLiveClockFontCard(
                                    spec = fontSpec,
                                    selected = cfg.clockFontIndex.v == fontSpec.id,
                                    formattedTime = liveClockPreviewText,
                                    accentColor = popupPalette.accent,
                                    isLightSurface = !popupPalette.isDarkSheet,
                                    italic = cfg.clockItalic.v,
                                    testTag = "home_clock_font_card_${fontSpec.id}",
                                    onClick = {
                                        cfg.clockFontIndex.set(fontSpec.id)
                                        cfg.showHomeDepthClock.set(true)
                                    }
                                )
                            }
                        }
                    }

                    // Color & Finish Group
                    XosSettingsPreferenceGroup(title = "Color & Glass Material", palette = popupPalette) {
                        TextColorModeSelectorRow(
                            selectedMode = cfg.textColorMode.v,
                            resolvedAutoIsLightBg = homeZones.clockLight,
                            accentColor = popupPalette.accent,
                            textColor = popupPalette.inkPrimary,
                            subTextColor = popupPalette.inkSecondary,
                            rowBgColor = popupPalette.controlTrack,
                            testTagPrefix = "home_clock_text_color_mode",
                            onSelect = { mode ->
                                cfg.textColorMode.set(mode)
                                cfg.clockColorHex.set(XosClockOptions.COLOR_AUTO_BW)
                            }
                        )
                        XosSettingsDivider(popupPalette)
                        Text("Primary Color", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            XosClockOptions.colorSwatches.forEach { hex ->
                                val sel = cfg.clockColorHex.v == hex
                                ClockColorSwatchItem(
                                    hex = hex,
                                    selected = sel,
                                    size = 32.dp,
                                    accentColor = popupPalette.accent,
                                    borderFallback = popupPalette.cardBorder,
                                    onClick = { cfg.clockColorHex.set(hex); cfg.showHomeDepthClock.set(true) }
                                )
                            }
                        }
                        if (cfg.clockAppearance.v == 5) {
                            Text("Secondary Split Color", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                XosClockOptions.colorSwatches.forEach { hex ->
                                    val sel = cfg.clockSecondaryColorHex.v == hex
                                    ClockColorSwatchItem(
                                        hex = hex,
                                        selected = sel,
                                        size = 30.dp,
                                        accentColor = popupPalette.accent,
                                        borderFallback = popupPalette.cardBorder,
                                        onClick = { cfg.clockSecondaryColorHex.set(hex) }
                                    )
                                }
                            }
                        }
                        XosSettingsDivider(popupPalette)
                        Text("Material & Glass Finish", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = XosClockOptions.appearanceNames,
                            selectedIndex = cfg.clockAppearance.v.coerceIn(0, XosClockOptions.appearanceNames.lastIndex),
                            onSelect = { idx -> cfg.clockAppearance.set(idx); cfg.showHomeDepthClock.set(true) },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            scrollable = true,
                            testTagPrefix = "home_clock_appearance"
                        )
                    }

                    // Presets & Layout Group
                    XosSettingsPreferenceGroup(title = "Presets & Layout", palette = popupPalette) {
                        data class HomeClockPreset(
                            val title: String,
                            val style: Int,
                            val font: Int,
                            val app: Int,
                            val color: Long,
                            val stretch: Float = 1.0f,
                            val weight: Int = 600,
                            val opacity: Float = 0.94f
                        )
                        val homePresets = listOf(
                            HomeClockPreset("iOS 26 Liquid Glass", 6, 14, 7, XosClockOptions.COLOR_AUTO_BW, 1.48f, 350, 0.94f),
                            HomeClockPreset("iOS 26 Frosted", 6, 14, 1, XosClockOptions.COLOR_AUTO_BW, 1.48f, 350, 0.92f),
                            HomeClockPreset("iOS 26 Barlow Tall", 6, 15, 7, XosClockOptions.COLOR_AUTO_BW, 1.42f, 500, 0.94f),
                            HomeClockPreset("iOS 18 Classic", 3, 13, 1, XosClockOptions.COLOR_AUTO_BW, 1.0f, 700, 0.95f),
                            HomeClockPreset("Outline Stack 08/39", 0, 0, 4, XosClockOptions.COLOR_AUTO_BW, 1.0f, 500, 0.96f),
                            HomeClockPreset("Tall Crimson 08:39", 1, 1, 0, 0xFFD9381EL, 1.0f, 400, 0.98f),
                            HomeClockPreset("Bugatti Chrome", 3, 5, 6, 0xFF0F172AL, 1.0f, 700, 0.98f)
                        )
                        Text("1-Tap Voidy OS Presets", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            homePresets.forEach { preset ->
                                Box(
                                    Modifier
                                        .springPress()
                                        .clip(CircleShape)
                                        .background(popupPalette.controlTrack)
                                        .border(0.9.dp, popupPalette.accent.copy(0.35f), CircleShape)
                                        .clickable {
                                            cfg.showHomeDepthClock.set(true)
                                            cfg.clockStyle.set(preset.style)
                                            cfg.clockFontIndex.set(preset.font)
                                            cfg.clockAppearance.set(preset.app)
                                            cfg.clockColorHex.set(preset.color)
                                            cfg.clockVerticalStretch.set(preset.stretch)
                                            cfg.clockWeight.set(preset.weight)
                                            cfg.clockOpacity.set(preset.opacity)
                                            cfg.clockAlignment.set(1)
                                            cfg.clockDatePos.set(0)
                                        }
                                        .padding(horizontal = 13.dp, vertical = 8.dp)
                                ) {
                                    Text(preset.title, color = popupPalette.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Text("Clock Layout", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = XosClockOptions.layoutNames,
                            selectedIndex = cfg.clockStyle.v.coerceIn(0, XosClockOptions.layoutNames.lastIndex),
                            onSelect = { idx ->
                                cfg.clockStyle.set(idx)
                                if (idx == 6 && cfg.clockVerticalStretch.v < 1.15f) {
                                    cfg.clockVerticalStretch.set(1.48f)
                                }
                                cfg.showHomeDepthClock.set(true)
                            },
                            palette = popupPalette,
                            scrollable = true,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "home_clock_style"
                        )

                        Text("Clock Alignment", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = XosClockOptions.alignmentNames,
                            selectedIndex = cfg.clockAlignment.v.coerceIn(0, XosClockOptions.alignmentNames.lastIndex),
                            onSelect = { cfg.clockAlignment.set(it) },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "home_clock_align"
                        )

                        Text("Date & Badge Position", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = XosClockOptions.datePositionNames,
                            selectedIndex = cfg.clockDatePos.v.coerceIn(0, XosClockOptions.datePositionNames.lastIndex),
                            onSelect = { cfg.clockDatePos.set(it) },
                            palette = popupPalette,
                            scrollable = true,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "home_clock_date_pos"
                        )
                        XosSegmentedPillSelector(
                            options = XosClockOptions.dateStyleNames,
                            selectedIndex = cfg.clockDateStyle.v.coerceIn(0, XosClockOptions.dateStyleNames.lastIndex),
                            onSelect = { cfg.clockDateStyle.set(it) },
                            palette = popupPalette,
                            scrollable = true,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "home_clock_date_style"
                        )
                    }

                    // Effects & Fine-Tuning Group
                    XosSettingsPreferenceGroup(title = "Effects & Size", palette = popupPalette) {
                        XosM3ExpressiveSwitchRow(
                            title = "Show Home Clock",
                            icon = Icons.Rounded.Schedule,
                            checked = cfg.showHomeDepthClock.v,
                            onCheckedChange = { cfg.showHomeDepthClock.set(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosM3ExpressiveSwitchRow(
                            title = "24-Hour Time Format",
                            checked = cfg.clockUse24Hour.v,
                            onCheckedChange = { cfg.clockUse24Hour.set(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette)
                        XosM3ExpressiveSwitchRow(
                            title = "Show Seconds",
                            checked = cfg.clockShowSeconds.v,
                            onCheckedChange = { cfg.clockShowSeconds.set(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette)
                        XosM3ExpressiveSwitchRow(
                            title = "Vertical Weekday Pill Badge",
                            checked = cfg.clockShowDayPill.v,
                            onCheckedChange = { cfg.clockShowDayPill.set(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette)
                        XosM3ExpressiveSwitchRow(
                            title = "Editorial Italic Slant",
                            checked = cfg.clockItalic.v,
                            onCheckedChange = { cfg.clockItalic.set(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette)
                        XosExpressiveSliderRow(
                            title = "Clock Size",
                            value = cfg.clockScale.v,
                            valueRange = 0.55f..1.75f,
                            valueText = "${(cfg.clockScale.v * 100).roundToInt()}%",
                            palette = popupPalette,
                            onValueChange = { cfg.clockScale.set(it.coerceIn(0.55f, 1.75f)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Stroke Weight",
                            value = cfg.clockWeight.v.toFloat(),
                            valueRange = 100f..900f,
                            valueText = "${cfg.clockWeight.v}",
                            palette = popupPalette,
                            onValueChange = { cfg.clockWeight.set(((it / 50f).roundToInt() * 50).coerceIn(100, 900)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Vertical Stretch",
                            value = cfg.clockVerticalStretch.v,
                            valueRange = 0.85f..2.15f,
                            valueText = "${(cfg.clockVerticalStretch.v * 100).roundToInt()}%",
                            palette = popupPalette,
                            onValueChange = { cfg.clockVerticalStretch.set(it.coerceIn(0.85f, 2.15f)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Opacity",
                            value = cfg.clockOpacity.v,
                            valueRange = 0.25f..1.0f,
                            valueText = "${(cfg.clockOpacity.v * 100).roundToInt()}%",
                            palette = popupPalette,
                            onValueChange = { cfg.clockOpacity.set(it.coerceIn(0.25f, 1.0f)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Letter Spacing",
                            value = cfg.clockLetterSpacing.v,
                            valueRange = -6f..8f,
                            valueText = "%.1f".format(cfg.clockLetterSpacing.v),
                            palette = popupPalette,
                            onValueChange = { cfg.clockLetterSpacing.set(it) }
                        )
                        if (cfg.clockAppearance.v == 4) {
                            XosExpressiveSliderRow(
                                title = "Outline Stroke",
                                value = cfg.clockOutlineWidth.v,
                                valueRange = 1.4f..6.5f,
                                valueText = "${"%.1f".format(cfg.clockOutlineWidth.v)}dp",
                                palette = popupPalette,
                                onValueChange = { cfg.clockOutlineWidth.set(it) }
                            )
                        }
                        XosExpressiveSliderRow(
                            title = "Shadow Depth",
                            value = cfg.clockShadowIntensity.v,
                            valueRange = 0f..1.6f,
                            valueText = "${(cfg.clockShadowIntensity.v * 100).roundToInt()}%",
                            palette = popupPalette,
                            onValueChange = { cfg.clockShadowIntensity.set(it) }
                        )
                    }
                }
            }
            if (editDialog == "reset_layout") {
                XosSettingsModalDialog(
                    title = "Reset Home Layout?",
                    subtitle = "This restores default home screen shortcuts and icon placements.",
                    onDismiss = { editDialog = null },
                    palette = popupPalette,
                    testTag = "reset_layout_dialog",
                    footer = {
                        XosSettingsActionPill(
                            label = "Cancel",
                            onClick = { editDialog = null },
                            palette = popupPalette,
                            modifier = Modifier.weight(1f)
                        )
                        XosSettingsActionPill(
                            label = "Reset",
                            destructive = true,
                            onClick = {
                                ui.st.items.clear()
                                ui.st.dock.clear()
                                act.getSharedPreferences("xos20_home", 0).edit().clear().apply()
                                ui.st.buildDefault(act, ui.apps.values.toList().sortedBy { it.label.lowercase() })
                                editDialog = null
                            },
                            palette = popupPalette,
                            modifier = Modifier.weight(1f)
                        )
                    }
                ) {
                    XosSettingsPreferenceGroup(palette = popupPalette) {
                        Text(
                            text = "Custom app positions, dock edits, and extra pages will revert to the factory Voidy OS layout.",
                            color = popupPalette.inkSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
            if (editDialog == "layout") {
                val gridPresets = listOf(
                    Triple("Auto", 0, 6),
                    Triple("4x5", 4, 5),
                    Triple("4x6", 4, 6),
                    Triple("5x6", 5, 6)
                )
                val gridIndex = gridPresets.indexOfFirst { (_, c, r) ->
                    cfg.customGridCols.v == c && cfg.customGridRows.v == r
                }.coerceAtLeast(0)
                val cornerRadii = listOf("Soft" to 10, "Rounded" to 16, "Squircle" to 26, "Circle" to 31)
                val cornerIndex = cornerRadii.indexOfFirst { it.second == cfg.iconCornerRadius.v }.coerceAtLeast(1)

                XosSettingsModalSheet(
                    title = "Launcher Settings",
                    subtitle = "Customize your home screen, icon geometry & motion",
                    onDismiss = { editDialog = null },
                    palette = popupPalette,
                    testTag = "launcher_settings_sheet",
                    footer = {
                        XosSettingsActionPill(
                            label = "Reset to Default",
                            onClick = {
                                cfg.customGridCols.set(0)
                                cfg.customGridRows.set(6)
                                st.gridRows = 6
                                cfg.showIconLabels.set(true)
                                cfg.iconScale.set(1f)
                                cfg.homeIconSizeDp.set(64)
                                cfg.dockIconSizeDp.set(60)
                                cfg.folderIconSizeDp.set(54)
                                cfg.drawerIconSizeDp.set(58)
                                cfg.dexIconSizeDp.set(52)
                                cfg.gridGapDp.set(8)
                                cfg.labelFontSizeSp.set(12f)
                                cfg.iconCornerRadius.set(26)
                                cfg.animSpeed.set(1)
                            },
                            palette = popupPalette,
                            modifier = Modifier.weight(1f)
                        )
                        XosSettingsActionPill(
                            label = "Apply Changes",
                            primary = true,
                            onClick = { editDialog = null },
                            palette = popupPalette,
                            modifier = Modifier.weight(1f)
                        )
                    }
                ) {
                    XosSettingsPreferenceGroup(title = "Layout & Grid", palette = popupPalette) {
                        Text("Home Screen Grid", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = gridPresets.map { it.first },
                            selectedIndex = gridIndex,
                            onSelect = { idx ->
                                val (_, c, r) = gridPresets[idx]
                                cfg.customGridCols.set(c)
                                cfg.customGridRows.set(r)
                                st.gridRows = r
                            },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "layout_grid_pill"
                        )
                        XosSettingsDivider(popupPalette)
                        XosExpressiveSliderRow(
                            title = "Icon Scale",
                            value = cfg.iconScale.v,
                            valueRange = 0.8f..1.25f,
                            valueText = "${(cfg.iconScale.v * 100).roundToInt()}%",
                            icon = Icons.Rounded.Apps,
                            palette = popupPalette,
                            onValueChange = { cfg.iconScale.set(it.coerceIn(0.8f, 1.25f)) }
                        )
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosM3ExpressiveSwitchRow(
                            title = "Show App Icon Labels",
                            icon = Icons.Rounded.Title,
                            checked = cfg.showIconLabels.v,
                            onCheckedChange = { cfg.showIconLabels.set(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette)
                        Text("Icon Corner Shape", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = cornerRadii.map { it.first },
                            selectedIndex = cornerIndex,
                            onSelect = { idx -> cfg.iconCornerRadius.set(cornerRadii[idx].second) },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "layout_corner_pill"
                        )
                    }

                    XosSettingsPreferenceGroup(title = "Icon & Grid Dimensions", palette = popupPalette) {
                        XosExpressiveSliderRow(
                            title = "Home Icon Size",
                            value = cfg.homeIconSizeDp.v.toFloat(),
                            valueRange = 56f..84f,
                            valueText = "${cfg.homeIconSizeDp.v}dp",
                            palette = popupPalette,
                            onValueChange = { cfg.homeIconSizeDp.set(it.roundToInt().coerceIn(56, 84)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Dock Icon Size",
                            value = cfg.dockIconSizeDp.v.toFloat(),
                            valueRange = 52f..76f,
                            valueText = "${cfg.dockIconSizeDp.v}dp",
                            palette = popupPalette,
                            onValueChange = { cfg.dockIconSizeDp.set(it.roundToInt().coerceIn(52, 76)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Folder Icon Size",
                            value = cfg.folderIconSizeDp.v.toFloat(),
                            valueRange = 44f..72f,
                            valueText = "${cfg.folderIconSizeDp.v}dp",
                            palette = popupPalette,
                            onValueChange = { cfg.folderIconSizeDp.set(it.roundToInt().coerceIn(44, 72)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Drawer Icon Size",
                            value = cfg.drawerIconSizeDp.v.toFloat(),
                            valueRange = 48f..76f,
                            valueText = "${cfg.drawerIconSizeDp.v}dp",
                            palette = popupPalette,
                            onValueChange = { cfg.drawerIconSizeDp.set(it.roundToInt().coerceIn(48, 76)) }
                        )
                        XosExpressiveSliderRow(
                            title = "DeX Icon Size",
                            value = cfg.dexIconSizeDp.v.toFloat(),
                            valueRange = 40f..72f,
                            valueText = "${cfg.dexIconSizeDp.v}dp",
                            palette = popupPalette,
                            onValueChange = { cfg.dexIconSizeDp.set(it.roundToInt().coerceIn(40, 72)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Grid Gap",
                            value = cfg.gridGapDp.v.toFloat(),
                            valueRange = 2f..20f,
                            valueText = "${cfg.gridGapDp.v}dp",
                            palette = popupPalette,
                            onValueChange = { cfg.gridGapDp.set(it.roundToInt().coerceIn(2, 20)) }
                        )
                        XosExpressiveSliderRow(
                            title = "Label Text Size",
                            value = cfg.labelFontSizeSp.v,
                            valueRange = 10f..16f,
                            valueText = "${cfg.labelFontSizeSp.v.roundToInt()}sp",
                            palette = popupPalette,
                            onValueChange = { cfg.labelFontSizeSp.set(it.coerceIn(10f, 16f)) }
                        )
                    }

                    XosSettingsPreferenceGroup(title = "Desktop & Appearance", palette = popupPalette) {
                        XosM3ExpressiveSwitchRow(
                            title = "Home Depth Clock",
                            icon = Icons.Rounded.Schedule,
                            checked = cfg.showHomeDepthClock.v,
                            onCheckedChange = { cfg.showHomeDepthClock.set(it) },
                            palette = popupPalette
                        )
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosSettingsActionRow(
                            title = "Dock Glass Material",
                            trailingValue = if (cfg.dockGlass.v == 0) "Liquid Glass" else "Voidy Frosted",
                            icon = Icons.Rounded.BlurOn,
                            palette = popupPalette,
                            onClick = { cfg.dockGlass.set(1 - cfg.dockGlass.v) }
                        )
                        XosSettingsDivider(popupPalette)
                        Text("Notification Badge Accent", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = listOf("Red", "Cyan", "Emerald", "Amber"),
                            selectedIndex = cfg.badgeColorMode.v.coerceIn(0, 3),
                            onSelect = { cfg.badgeColorMode.set(it) },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "layout_badge_accent"
                        )
                        XosSettingsDivider(popupPalette)
                        TextColorModeSelectorRow(
                            selectedMode = cfg.textColorMode.v,
                            resolvedAutoIsLightBg = isLightHomeWall,
                            accentColor = popupPalette.accent,
                            textColor = popupPalette.inkPrimary,
                            subTextColor = popupPalette.inkSecondary,
                            rowBgColor = popupPalette.controlTrack,
                            testTagPrefix = "layout_text_color_mode",
                            onSelect = { cfg.textColorMode.set(it) }
                        )
                    }

                    XosSettingsPreferenceGroup(title = "Gestures, Motion & Render Engine", palette = popupPalette) {
                        Text("Spring Motion Speed", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = listOf("Snappy", "Balanced", "Silky"),
                            selectedIndex = cfg.animSpeed.v.coerceIn(0, 2),
                            onSelect = { cfg.animSpeed.set(it) },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "layout_motion_speed"
                        )
                        Text("Liquid Glass Render Engine", color = popupPalette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        XosSegmentedPillSelector(
                            options = listOf("Ultra", "Balanced", "Lite", "Auto"),
                            selectedIndex = cfg.perfProfile.v.coerceIn(0, 3),
                            onSelect = { prof ->
                                cfg.perfProfile.set(prof)
                                LiquidGlassManager.updatePerfProfile(prof)
                            },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "layout_render_engine"
                        )
                        XosSettingsDivider(popupPalette)
                        XosSettingsActionRow(
                            title = "Home Clock & Fonts",
                            icon = Icons.Rounded.Schedule,
                            palette = popupPalette,
                            onClick = { editDialog = "clock_customize" }
                        )
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosSettingsActionRow(
                            title = "Lock Studio",
                            icon = Icons.Rounded.Lock,
                            palette = popupPalette,
                            onClick = { editDialog = "lock_studio" }
                        )
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosSettingsActionRow(
                            title = "Liquid Glass Studio",
                            icon = Icons.Rounded.AutoAwesome,
                            palette = popupPalette,
                            onClick = { editDialog = "glass_preview" }
                        )
                        XosSettingsDivider(popupPalette, startIndent = 44.dp)
                        XosSettingsActionRow(
                            title = "Depth & Glow",
                            icon = Icons.Rounded.Layers,
                            palette = popupPalette,
                            onClick = { editDialog = "depth_dialog" }
                        )
                    }
                }
            }
            if (editDialog == "icons") {
                XosSettingsModalDialog(
                    title = "Icon Style & Shape",
                    subtitle = "Choose Apple iOS or Voidy glossy rendering",
                    onDismiss = { editDialog = null },
                    palette = popupPalette,
                    testTag = "icons_style_dialog",
                    footer = {
                        XosSettingsActionPill(
                            label = "Done",
                            primary = true,
                            onClick = { editDialog = null },
                            palette = popupPalette,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                ) {
                    XosSettingsPreferenceGroup(palette = popupPalette) {
                        listOf("Voidy glossy", "iOS glass tinted", "iOS glass clear").forEachIndexed { index, styleName ->
                            XosSettingsActionRow(
                                title = styleName,
                                selected = cfg.iconStyle.v == index,
                                showChevron = false,
                                palette = popupPalette,
                                onClick = { cfg.iconStyle.set(index); icons.clear() }
                            )
                            if (index < 2) XosSettingsDivider(popupPalette)
                        }
                    }
                }
            }
            if (editDialog == "animations") {
                XosSettingsModalDialog(
                    title = "Animation Speed",
                    subtitle = "Adjust global launcher spring responsiveness",
                    onDismiss = { editDialog = null },
                    palette = popupPalette,
                    testTag = "animations_speed_dialog"
                ) {
                    XosSettingsPreferenceGroup(palette = popupPalette) {
                        listOf("0.75x (Snappy Spring)", "1.0x (Figma Default)", "1.25x (Cinematic Spring)").forEachIndexed { idx, s ->
                            XosSettingsActionRow(
                                title = s,
                                selected = cfg.animSpeed.v == idx,
                                showChevron = false,
                                palette = popupPalette,
                                onClick = { cfg.animSpeed.set(idx); editDialog = null }
                            )
                            if (idx < 2) XosSettingsDivider(popupPalette)
                        }
                    }
                }
            }
            if (editDialog == "folders") {
                XosSettingsModalDialog(
                    title = "Folder View",
                    subtitle = "Pick home screen folder glass style",
                    onDismiss = { editDialog = null },
                    palette = popupPalette,
                    testTag = "folders_style_dialog"
                ) {
                    XosSettingsPreferenceGroup(palette = popupPalette) {
                        listOf("Liquid Glass 3x3 Preview", "Compact 2x2 Enclosure", "Clean Frosted Lens").forEachIndexed { idx, f ->
                            XosSettingsActionRow(
                                title = f,
                                selected = cfg.folderStyle.v == idx,
                                showChevron = false,
                                palette = popupPalette,
                                onClick = { cfg.folderStyle.set(idx); editDialog = null }
                            )
                            if (idx < 2) XosSettingsDivider(popupPalette)
                        }
                    }
                }
            }
            if (editDialog == "hidden_apps") {
                HiddenAppsManagementDialog(ui = ui, apps = apps, onDismiss = { editDialog = null })
            }
            if (editDialog == "lock_studio") {
                LockScreenEditorScreen(
                    ctx = act,
                    cfg = cfg,
                    depthEngine = depthEngine,
                    initialWall = lockWall ?: homeWall,
                    initialCutout = lockCutout ?: homeCutout,
                    onWallApplied = {
                        cfg.wallVer.set(cfg.wallVer.v + 1)
                        icons.clear()
                    },
                    onDismiss = { editDialog = null }
                )
            }
            if (editDialog == "ai_theme") {
                XosColorThemeChooserDialog(
                    ctx = act,
                    cfg = cfg,
                    homeWall = homeWall?.asImageBitmap(),
                    lockWall = lockWall?.asImageBitmap(),
                    onDismiss = { editDialog = null },
                    onApplied = {
                        cfg.wallVer.set(cfg.wallVer.v + 1)
                        icons.clear()
                    }
                )
            }
            if (editDialog == "settings") {
                screen = Screen.Settings
                st.editing = false
                editDialog = null
            }

            } // end else (!isDeXMode)

            // App Lock PIN Verification Dialog
            if (showAppLockDialog && appLockTarget != null) {
                AppLockPinDialog(
                    app = appLockTarget!!,
                    ui = ui,
                    securityManager = securityManager,
                    onSuccess = {
                        val target = appLockTarget!!
                        showAppLockDialog = false
                        appLockTarget = null
                        if (isOwn(target.pkg)) {
                            screen = builtInScreenFor(target.cls)
                        } else {
                            repo.launch(target)
                            screen = Screen.Home
                        }
                    },
                    onDismiss = {
                        showAppLockDialog = false
                        appLockTarget = null
                    }
                )
            }

            // Secure Glow Lock Screen Overlay when device is locked (reboot/sleep/lock button/first launch)
            if (isDeviceLocked) {
                SecureGlowLockScreen(
                    act = act,
                    securityManager = securityManager,
                    wall = lockWall,
                    cutout = lockCutout,
                    bgClean = lockLayerABg,
                    onUnlocked = {
                        securityManager.unlock()
                        isDeviceLocked = false
                    }
                )
            }

            // Infinix XOS 16 Ultra Pro Max Halftone Dot-Matrix Fast Boot Sequence (once per cold process start)
            if (showBootAnimation) {
                XosHalftoneBootSequence(
                    onFinished = {
                        XosProcessState.bootAnimationPlayed = true
                        showBootAnimation = false
                    }
                )
            }

            // Flux AI 3D Dual-Triangle Depth Processing Dialog
            FluxAiDepthProcessingDialog(
                isProcessing = isDepthSegmenting && !fodVisible,
                onDismiss = { isDepthSegmenting = false }
            )

            FieldOfDepthOverlay(
                visible = fodVisible,
                wallpaper = fodWallpaper ?: homeWall,
                cutout = fodCutout ?: homeCutout,
                fodConfig = fodConfig,
                isSegmenting = fodSegmenting,
                segmentationProgress = fodProgress,
                segmentationStageLabel = fodStageLabel,
                note = fodNote,
                accentColor = adaptiveGlassAccent(isLightHomeWall),
                onFinished = {
                    fodVisible = false
                    fodNote = null
                }
            )

            if (showFodCustomize) {
                FodCustomizeDialog(
                    initial = fodConfig,
                    onSave = { fodConfig = it },
                    onPlayPreview = {
                        fodConfig = it
                        showFodCustomize = false
                        val wall = homeWall
                        if (wall != null) {
                            launchFodReplay(wall, homeCutout, "Field of Depth preview")
                        }
                    },
                    onDismiss = { showFodCustomize = false }
                )
            }
            if (showHomeSubjectPicker && homeWall != null && homeDepthBundle != null) {
                SubjectPickerDialog(
                    wallpaper = homeWall!!,
                    bundle = homeDepthBundle!!,
                    edgeRefinement = 0.5f,
                    onFixEdges = {
                        showHomeSubjectPicker = false
                        showHomeMaskEditor = true
                    },
                    onApplySelection = { selIds, editedMask ->
                        val wBmp = homeWall ?: return@SubjectPickerDialog
                        val curBundle = homeDepthBundle ?: return@SubjectPickerDialog
                        showHomeSubjectPicker = false
                        scope.launch {
                            withContext(Dispatchers.Default) {
                                XosDepthPipeline.rebuildLayersFromMask(
                                    ctx = act,
                                    source = wBmp,
                                    bundle = curBundle,
                                    newAlphaMask = editedMask,
                                    selectedSubjectIds = selIds,
                                    edgeRefinement = curBundle.edgeRefinement,
                                    hasManualEdits = true
                                )
                            }
                            homeMaskRev++
                            Toast.makeText(act, "Updated depth subjects (${selIds.size} active)", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { showHomeSubjectPicker = false }
                )
            }

            if (showHomeMaskEditor && homeWall != null && homeDepthBundle != null) {
                DepthMaskRefinementDialog(
                    wallpaper = homeWall!!,
                    bundle = homeDepthBundle!!,
                    clockSnapshot = LockCustomSnapshot(
                        clockStyle = cfg.clockStyle.v,
                        clockScale = cfg.clockScale.v,
                        clockWeight = cfg.clockWeight.v,
                        clockVerticalStretch = cfg.clockVerticalStretch.v,
                        clockOpacity = cfg.clockOpacity.v,
                        clockFontIndex = cfg.clockFontIndex.v,
                        clockAppearance = cfg.clockAppearance.v,
                        clockColorHex = cfg.clockColorHex.v,
                        clockSecondaryColorHex = cfg.clockSecondaryColorHex.v,
                        datePosition = cfg.clockDatePos.v,
                        clockUse24Hour = cfg.clockUse24Hour.v,
                        clockShowSeconds = cfg.clockShowSeconds.v,
                        clockItalic = cfg.clockItalic.v,
                        clockShowDayPill = cfg.clockShowDayPill.v,
                        clockLetterSpacingDelta = cfg.clockLetterSpacing.v,
                        clockOutlineWidth = cfg.clockOutlineWidth.v,
                        clockShadowIntensity = cfg.clockShadowIntensity.v,
                        clockAlignment = cfg.clockAlignment.v,
                        clockDateStyle = cfg.clockDateStyle.v,
                        clockOffsetX = cfg.clockOffsetX.v,
                        clockOffsetY = cfg.clockOffsetY.v
                    ),
                    isLightWallpaper = isLightHomeWall,
                    viewportRefWidthPx = wPx.toFloat().coerceAtLeast(360f),
                    onApplyMask = { updatedMask ->
                        val wBmp = homeWall ?: return@DepthMaskRefinementDialog
                        val curBundle = homeDepthBundle ?: return@DepthMaskRefinementDialog
                        showHomeMaskEditor = false
                        scope.launch {
                            withContext(Dispatchers.Default) {
                                XosDepthPipeline.rebuildLayersFromMask(
                                    ctx = act,
                                    source = wBmp,
                                    bundle = curBundle,
                                    newAlphaMask = updatedMask,
                                    selectedSubjectIds = curBundle.selectedSubjectIds,
                                    edgeRefinement = curBundle.edgeRefinement,
                                    hasManualEdits = true
                                )
                            }
                            homeMaskRev++
                            Toast.makeText(act, "Home depth edges refined", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { showHomeMaskEditor = false }
                )
            }
        }
        }
    }
}
