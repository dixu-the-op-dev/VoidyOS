package com.xos20.launcher

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.xos20.launcher.liquidglass.GlassQuality
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance

enum class MotionCat(val label: String) {
    Launch("Launch & Window"),
    Home("Home"),
    Drawer("Drawer & Library"),
    Panels("Panels & Shade"),
    Island("Dynamic Bar"),
    Lock("Lock & Wallpaper"),
    Charging("Charging"),
    Recents("Recents"),
    Jarvis("Jarvis"),
    Micro("Micro-Interactions")
}

enum class HapticCue {
    Tick, Confirm, Warning
}

data class MotionDef(
    val id: String,
    val name: String,
    val cat: MotionCat,
    val origin: String,
    val where: List<String>,
    val damping: Float = 0.72f,
    val stiffness: Float = 420f,
    val durationMs: Int = 0,
    val variants: List<String> = emptyList(),
    val isHeavy: Boolean = false
)

enum class MotionAssignSlot(val key: String, val label: String, val eligibleIds: List<String>) {
    HOME_SWIPE("home_swipe", "Home Page Swipe", listOf("H1", "H2", "H11")),
    APP_LAUNCH("app_launch", "App Open Style", listOf("L1", "L7", "L4", "L3")),
    APP_CLOSE("app_close", "App Close Style", listOf("L2", "L10", "L5", "L3")),
    FOLDER_OPEN("folder_open", "Folder Open/Close", listOf("H7", "L4", "L9")),
    RECENTS_CLOSE("recents_close", "Recents Dismiss", listOf("R1", "L10", "R2")),
    PANEL_PULL("panel_pull", "Control Center Pull", listOf("P1", "L8", "L6")),
    ISLAND_MORPH("island_morph", "Dynamic Bar Morph", listOf("B1", "B4", "B2")),
    DRAWER_OPEN("drawer_open", "Drawer Transition", listOf("D1", "L6", "L3")),
    CHARGING_STYLE("charging_style", "Charging Animation", listOf("C1", "C2", "C3", "C4", "C5", "C6", "C7", "C8"))
}

object MotionPrefs {
    private const val PREFS = "xos_motion_prefs"

    var reduce by mutableStateOf(false)
    var intensity by mutableFloatStateOf(1f)
    var speed by mutableFloatStateOf(1f)
    var version by mutableIntStateOf(0)
        private set

    val off = mutableStateMapOf<String, Boolean>()
    val variant = mutableStateMapOf<String, String>()
    val assignments = mutableStateMapOf<String, String>()

    @Volatile
    private var appSp: SharedPreferences? = null

    fun init(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        appSp = sp
        reduce = sp.getBoolean("reduce_motion", false)
        intensity = sp.getFloat("intensity", 1f).coerceIn(0f, 1.5f)
        speed = sp.getFloat("speed", 1f).coerceIn(0.5f, 2f)

        off.clear()
        variant.clear()
        assignments.clear()

        MotionCatalog.all.forEach { def ->
            if (sp.getBoolean("off_${def.id}", false)) {
                off[def.id] = true
            }
            val savedVar = sp.getString("var_${def.id}", null)
            if (!savedVar.isNullOrBlank() && savedVar in def.variants) {
                variant[def.id] = savedVar
            } else if (def.variants.isNotEmpty()) {
                variant[def.id] = def.variants.first()
            }
        }

        MotionAssignSlot.entries.forEach { slot ->
            val saved = sp.getString("assign_${slot.key}", slot.eligibleIds.first()) ?: slot.eligibleIds.first()
            assignments[slot.key] = saved
        }
        Springs.speedScale = speed
        version++
    }

    fun setReduceMotion(v: Boolean) {
        reduce = v
        appSp?.edit()?.putBoolean("reduce_motion", v)?.apply()
        version++
    }

    fun updateIntensity(v: Float) {
        intensity = v.coerceIn(0f, 1.5f)
        appSp?.edit()?.putFloat("intensity", intensity)?.apply()
        version++
    }

    fun updateSpeed(v: Float) {
        speed = v.coerceIn(0.5f, 2f)
        Springs.speedScale = speed
        appSp?.edit()?.putFloat("speed", speed)?.apply()
        version++
    }

    fun setEnabled(id: String, enabled: Boolean) {
        if (enabled) off.remove(id) else off[id] = true
        appSp?.edit()?.putBoolean("off_$id", !enabled)?.apply()
        version++
    }

    fun isEnabled(id: String): Boolean = !(off[id] ?: false)

    fun setVariant(id: String, value: String) {
        variant[id] = value
        appSp?.edit()?.putString("var_$id", value)?.apply()
        version++
    }

    fun getVariant(def: MotionDef): String =
        variant[def.id] ?: def.variants.firstOrNull().orEmpty()

    fun assign(slot: MotionAssignSlot, motionId: String) {
        assignments[slot.key] = motionId
        appSp?.edit()?.putString("assign_${slot.key}", motionId)?.apply()
        version++
    }

    fun assignedId(slot: MotionAssignSlot): String =
        assignments[slot.key] ?: slot.eligibleIds.first()

    fun resetAll() {
        reduce = false
        intensity = 1f
        speed = 1f
        Springs.speedScale = 1f
        off.clear()
        variant.clear()
        assignments.clear()
        MotionCatalog.all.forEach { def ->
            if (def.variants.isNotEmpty()) variant[def.id] = def.variants.first()
        }
        MotionAssignSlot.entries.forEach { slot ->
            assignments[slot.key] = slot.eligibleIds.first()
        }
        appSp?.edit()?.clear()?.apply()
        version++
    }
}

fun <T> MotionDef.spec(adaptiveStepDown: Boolean = MotionCatalog.shouldStepDown()): FiniteAnimationSpec<T> {
    val speed = MotionPrefs.speed.coerceIn(0.5f, 2.0f)
    val enabled = MotionPrefs.isEnabled(id)
    if (!enabled) {
        return tween(durationMillis = 1)
    }
    if (MotionPrefs.reduce) {
        return tween(durationMillis = (120f / speed).toInt().coerceIn(50, 260), easing = FastOutSlowInEasing)
    }
    if (adaptiveStepDown && isHeavy) {
        return tween(durationMillis = (180f / speed).toInt().coerceIn(80, 320), easing = FastOutSlowInEasing)
    }
    val effectiveIntensity = MotionPrefs.intensity.coerceIn(0f, 1.5f)
    if (durationMs > 0) {
        return tween(durationMillis = (durationMs / speed).toInt().coerceIn(60, 1200), easing = FastOutSlowInEasing)
    }
    val tunedDamping = if (adaptiveStepDown) {
        damping.coerceAtLeast(0.84f)
    } else {
        // Higher intensity allows slightly livelier overshoot; lower intensity flattens toward critical damping
        val delta = 1f - damping
        (1f - delta * effectiveIntensity.coerceIn(0.25f, 1.35f)).coerceIn(0.42f, 0.98f)
    }
    val tunedStiffness = (stiffness * speed).coerceIn(120f, 1400f)
    return spring(dampingRatio = tunedDamping, stiffness = tunedStiffness)
}

fun Modifier.pressScale(down: Boolean, def: MotionDef = MotionCatalog.H8): Modifier = composed {
    val factor = if (MotionPrefs.reduce || !MotionPrefs.isEnabled(def.id)) 0f else MotionPrefs.intensity
    val target = if (down) 1f - 0.08f * factor else 1f
    val s by animateFloatAsState(
        targetValue = target,
        animationSpec = def.spec(),
        label = "motion_press_${def.id}"
    )
    graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

object MotionCatalog {

    // LAUNCH & WINDOW (L1–L10)
    val L1 = MotionDef("L1", "Icon-zoom launch", MotionCat.Launch, "iOS", listOf("Home", "Dock", "Folders", "Drawer", "App Library"), damping = 0.78f, stiffness = 360f, variants = listOf("Classic Zoom", "Crisp Snappy", "Elastic Bloom"), isHeavy = true)
    val L2 = MotionDef("L2", "Zoom-close to icon", MotionCat.Launch, "iOS", listOf("Close App", "Return Home"), damping = 0.80f, stiffness = 400f, variants = listOf("Direct Target", "Soft Glide"))
    val L3 = MotionDef("L3", "Fade-through", MotionCat.Launch, "Material", listOf("Launcher Screens", "Settings"), durationMs = 240, variants = listOf("92% Scale", "Pure Crossfade"))
    val L4 = MotionDef("L4", "Container transform", MotionCat.Launch, "Material", listOf("Widgets", "Notifications", "Folders", "App Library"), damping = 0.76f, stiffness = 380f, variants = listOf("Arc Morph", "Linear Morph"), isHeavy = true)
    val L5 = MotionDef("L5", "Predictive back", MotionCat.Launch, "Android", listOf("Every Screen", "Sheets"), damping = 0.82f, stiffness = 460f, variants = listOf("90% Card Shrink", "Edge Reveal"))
    val L6 = MotionDef("L6", "Shared axis X / Y / Z", MotionCat.Launch, "Material", listOf("Settings Sub-pages", "Glass Studio"), durationMs = 260, variants = listOf("Axis X", "Axis Y", "Axis Z"))
    val L7 = MotionDef("L7", "Window morph with blur", MotionCat.Launch, "HyperOS / ColorOS", listOf("App Launch", "Drawer Launch"), damping = 0.74f, stiffness = 340f, variants = listOf("Blur Bloom", "Plate Carry"), isHeavy = true)
    val L8 = MotionDef("L8", "Push with parallax", MotionCat.Launch, "iOS", listOf("Settings", "Jarvis Sub-screens"), damping = 0.85f, stiffness = 400f, variants = listOf("30% Parallax", "Flat Push"))
    val L9 = MotionDef("L9", "Pop-from-centre", MotionCat.Launch, "Windows / macOS", listOf("Dialogs", "Alerts", "Mini Panels"), damping = 0.72f, stiffness = 440f, variants = listOf("90% Pop", "Glass Blur Pop"))
    val L10 = MotionDef("L10", "Genie curve", MotionCat.Launch, "macOS", listOf("Recents Dismiss", "App Minimize"), durationMs = 340, variants = listOf("Classic Genie", "Quick Funnel"), isHeavy = true)

    // HOME (H1–H14)
    val H1 = MotionDef("H1", "Page swipe styles", MotionCat.Home, "Android / MIUI / ColorOS / HyperOS", listOf("Home Pager"), damping = 0.80f, stiffness = 380f, variants = listOf("Slide", "Cube", "Depth parallax", "Fade-scale", "Card stack", "Carousel", "Accordion"), isHeavy = true)
    val H2 = MotionDef("H2", "Rubber-band overscroll", MotionCat.Home, "iOS", listOf("Home Pager", "Drawer", "Lists"), damping = 0.68f, stiffness = 320f, variants = listOf("Elastic", "Tight"))
    val H3 = MotionDef("H3", "Jiggle in edit mode", MotionCat.Home, "iOS", listOf("Home Icons", "Dock", "Folders"), damping = 0.60f, stiffness = 340f, variants = listOf("Classic Phase", "Subtle Tilt"))
    val H4 = MotionDef("H4", "Lift on drag", MotionCat.Home, "iOS / Pixel", listOf("Home", "Drawer", "Dock"), damping = 0.68f, stiffness = 460f, variants = listOf("1.10x Shadow", "1.14x Glow"))
    val H5 = MotionDef("H5", "Spring reflow", MotionCat.Home, "iOS / ColorOS", listOf("Home Grid", "Dock", "Control Center Edit"), damping = 0.70f, stiffness = 390f, variants = listOf("Fluid Slide", "Snappy Swap"))
    val H6 = MotionDef("H6", "Folder magnet", MotionCat.Home, "iOS", listOf("Home Drop-on-App"), damping = 0.62f, stiffness = 360f, variants = listOf("Pulse Ring", "Scale Bloom"))
    val H7 = MotionDef("H7", "Folder open/close zoom", MotionCat.Home, "iOS / XOS", listOf("Home Folder Overlay"), damping = 0.74f, stiffness = 370f, variants = listOf("Tile Zoom + Blur", "Bounce Reveal"), isHeavy = true)
    val H8 = MotionDef("H8", "Press scale 0.92", MotionCat.Home, "All Systems", listOf("Icons", "Cards", "Buttons", "Pills"), damping = 0.64f, stiffness = 450f, variants = listOf("0.92 + Rim Shift", "0.94 Crisp"))
    val H9 = MotionDef("H9", "Icon entrance wave", MotionCat.Home, "Samsung / Xiaomi", listOf("Unlock", "Return Home"), damping = 0.72f, stiffness = 390f, variants = listOf("12ms Cascade", "Center Out"), isHeavy = true)
    val H10 = MotionDef("H10", "Dock rise & magnification", MotionCat.Home, "iOS / macOS", listOf("Home Dock"), damping = 0.64f, stiffness = 350f, variants = listOf("Bounce + Magnify", "Bounce Only"))
    val H11 = MotionDef("H11", "Page-indicator morph", MotionCat.Home, "iOS / Material", listOf("Home Pager Dots"), damping = 0.70f, stiffness = 410f, variants = listOf("Elastic Worm", "Pill Stretch"))
    val H12 = MotionDef("H12", "Widget pop-in & resize", MotionCat.Home, "iOS / Material", listOf("Home Widgets"), damping = 0.66f, stiffness = 380f, variants = listOf("Elastic Pop", "Crisp Fit"))
    val H13 = MotionDef("H13", "Wallpaper parallax & zoom", MotionCat.Home, "iOS / HyperOS", listOf("Home Backdrop", "Drawer"), damping = 0.85f, stiffness = 260f, variants = listOf("Gyro + 1.08x Zoom", "Static Subtle"), isHeavy = true)
    val H14 = MotionDef("H14", "Pinch-to-edit zoom-out", MotionCat.Home, "XOS / iOS", listOf("Home Canvas"), damping = 0.75f, stiffness = 360f, variants = listOf("0.88x Frame", "0.82x Deck"))

    // DRAWER AND APP LIBRARY (D1–D7)
    val D1 = MotionDef("D1", "Drawer slide-up blur + cascade", MotionCat.Drawer, "Pixel / Samsung", listOf("App Drawer"), damping = 0.76f, stiffness = 360f, variants = listOf("Blur Slide + Cascade", "Direct Slide"), isHeavy = true)
    val D2 = MotionDef("D2", "Drawer-to-home drag fade", MotionCat.Drawer, "ColorOS / One UI", listOf("Drawer", "Categories", "App Library"), damping = 0.78f, stiffness = 400f, variants = listOf("15% Fade + 12% Drop", "Quick Reveal"))
    val D3 = MotionDef("D3", "Alphabet-index bubble", MotionCat.Drawer, "iOS Contacts", listOf("A-Z Index Rail"), damping = 0.62f, stiffness = 480f, variants = listOf("Glass Bubble", "Compact Tag"))
    val D4 = MotionDef("D4", "Mode pill thumb slide", MotionCat.Drawer, "ColorOS", listOf("Drawer / Categories / Library"), damping = 0.70f, stiffness = 430f, variants = listOf("Elastic Thumb", "Snappy Pill"))
    val D5 = MotionDef("D5", "Category card transform", MotionCat.Drawer, "iOS App Library", listOf("App Library Categories"), damping = 0.76f, stiffness = 380f, variants = listOf("Expanded Grid", "Layered Blur"), isHeavy = true)
    val D6 = MotionDef("D6", "Search focus expand", MotionCat.Drawer, "iOS / Pixel", listOf("Universal Search", "Drawer Search"), damping = 0.74f, stiffness = 420f, variants = listOf("Stagger Results", "Instant Filter"))
    val D7 = MotionDef("D7", "Edge scroll scale & fade", MotionCat.Drawer, "XOS / HyperOS", listOf("Drawer Grid", "Settings Lists"), durationMs = 140, variants = listOf("Smooth Vignette", "Subtle Fade"))

    // PANELS AND NOTIFICATIONS (P1–P9)
    val P1 = MotionDef("P1", "Control Center pull & stagger", MotionCat.Panels, "iOS / HyperOS", listOf("Control Center"), damping = 0.74f, stiffness = 380f, variants = listOf("20ms Stagger", "Unified Bloom"), isHeavy = true)
    val P2 = MotionDef("P2", "Tile toggle radial sweep", MotionCat.Panels, "iOS / HyperOS", listOf("Control Center Tiles", "Wide Pills"), damping = 0.66f, stiffness = 440f, variants = listOf("Center Fill Sweep", "Instant Flip"))
    val P3 = MotionDef("P3", "Slider touch expand + overshoot", MotionCat.Panels, "iOS", listOf("Brightness Slider", "Volume Slider"), damping = 0.60f, stiffness = 420f, variants = listOf("6% Grow + Elastic", "Firm Track"))
    val P4 = MotionDef("P4", "Tile long-press mini panel", MotionCat.Panels, "iOS", listOf("Bluetooth", "Wi-Fi", "Mobile Data", "Ringer"), damping = 0.70f, stiffness = 410f, variants = listOf("Pop From Tile", "Sheet Expand"), isHeavy = true)
    val P5 = MotionDef("P5", "Notification swipe-dismiss", MotionCat.Panels, "Android / iOS", listOf("Notification Shade"), damping = 0.72f, stiffness = 420f, variants = listOf("Elastic Stretch", "Clean Slide"))
    val P6 = MotionDef("P6", "Notification stack fan-out", MotionCat.Panels, "iOS", listOf("Grouped Notifications"), damping = 0.74f, stiffness = 380f, variants = listOf("Fan Cascade", "Accordion"))
    val P7 = MotionDef("P7", "Heads-up slide-down bounce", MotionCat.Panels, "Android", listOf("Banners", "Top Alerts"), damping = 0.64f, stiffness = 360f, variants = listOf("Spring Drop", "Crisp Slide"))
    val P8 = MotionDef("P8", "Clear-all cascade sweep", MotionCat.Panels, "Samsung / ColorOS", listOf("Notification Shade"), durationMs = 280, variants = listOf("Cascade Fly", "Fade Out"), isHeavy = true)
    val P9 = MotionDef("P9", "Control Center edit jiggle & snap", MotionCat.Panels, "iOS", listOf("Control Center Edit"), damping = 0.68f, stiffness = 400f, variants = listOf("Jiggle + Snap", "Snap Only"))

    // DYNAMIC BAR (B1–B7)
    val B1 = MotionDef("B1", "Metaball liquid morph", MotionCat.Island, "iOS Dynamic Island", listOf("Dynamic Bar Capsule <-> Card"), damping = 0.66f, stiffness = 360f, variants = listOf("Liquid Viscous", "Crisp Spring"), isHeavy = true)
    val B2 = MotionDef("B2", "Split and merge activities", MotionCat.Island, "iOS", listOf("Dual Live Tasks"), damping = 0.68f, stiffness = 380f, variants = listOf("Detached Bubble", "Twin Badge"), isHeavy = true)
    val B3 = MotionDef("B3", "Cutout breathing glow", MotionCat.Island, "HyperOS / ColorOS", listOf("Camera Cutout Ring"), durationMs = 1400, variants = listOf("Soft Pulse", "Dual Halo"))
    val B4 = MotionDef("B4", "Expand/collapse overshoot", MotionCat.Island, "iOS / XOS", listOf("Dynamic Bar Stage"), damping = 0.58f, stiffness = 330f, variants = listOf("Elastic Overshoot", "Calm Smooth"))
    val B5 = MotionDef("B5", "Edge-light perimeter sweep", MotionCat.Island, "Samsung Edge Lighting", listOf("Incoming Events", "Alerts"), durationMs = 900, variants = listOf("Accent Perimeter", "Glow Wash"), isHeavy = true)
    val B6 = MotionDef("B6", "Cancel shrink into cross", MotionCat.Island, "XOS", listOf("Dynamic Bar Dismiss"), damping = 0.74f, stiffness = 460f, variants = listOf("Shrink To Cross", "Fade Collapse"))
    val B7 = MotionDef("B7", "Deck card fly-off rotation", MotionCat.Island, "XOS / iOS", listOf("Dynamic Bar Card Deck"), damping = 0.72f, stiffness = 400f, variants = listOf("Tilt Fly-Off", "Linear Flip"))

    // LOCK AND WALLPAPER (K1–K7)
    val K1 = MotionDef("K1", "Variable clock weight/width", MotionCat.Lock, "iOS", listOf("Lock Screen", "Depth Clock"), damping = 0.78f, stiffness = 340f, variants = listOf("Weight Shift", "Crisp Swap"))
    val K2 = MotionDef("K2", "Depth clock parallax", MotionCat.Lock, "iOS / XOS", listOf("Subject Behind Clock"), damping = 0.84f, stiffness = 280f, variants = listOf("Layered Subject", "Flat Depth"), isHeavy = true)
    val K3 = MotionDef("K3", "Field of Depth FX", MotionCat.Lock, "XOS", listOf("Wallpaper Apply", "Lock Preview"), durationMs = 1200, variants = listOf("Haze + Particles", "Quick Reveal"), isHeavy = true)
    val K4 = MotionDef("K4", "Wallpaper blur ripple swap", MotionCat.Lock, "XOS / ColorOS", listOf("Wallpaper Studio"), durationMs = 520, variants = listOf("Radial Ripple", "Cross Dissolve"), isHeavy = true)
    val K5 = MotionDef("K5", "Unlock reveal rise", MotionCat.Lock, "iOS", listOf("Lock -> Home Transition"), damping = 0.76f, stiffness = 360f, variants = listOf("Blur Rise", "QuickFade"))
    val K6 = MotionDef("K6", "Aqua water-drop ripple", MotionCat.Lock, "ColorOS Aquamorphic", listOf("Wallpaper Touch", "Lock Touch"), durationMs = 640, variants = listOf("Refractive Drop", "Glow Ring"), isHeavy = true)
    val K7 = MotionDef("K7", "Authentication check morph", MotionCat.Lock, "Pixel / Samsung", listOf("PIN", "Biometric"), damping = 0.68f, stiffness = 440f, variants = listOf("Trim Check", "Particle Unlock"))

    // CHARGING (C1–C9)
    val C1 = MotionDef("C1", "Ring Pulse", MotionCat.Charging, "XOS", listOf("Charging Overlay"), durationMs = 2500, variants = listOf("Breathing Ring", "Dual Orbit"))
    val C2 = MotionDef("C2", "Liquid Fill", MotionCat.Charging, "XOS Aquamorphic", listOf("Charging Overlay"), durationMs = 2500, variants = listOf("Twin Wave", "Gentle Swell"), isHeavy = true)
    val C3 = MotionDef("C3", "Edge Glow", MotionCat.Charging, "Samsung Edge", listOf("Charging Overlay"), durationMs = 2500, variants = listOf("Full Loop", "Dual Sides"), isHeavy = true)
    val C4 = MotionDef("C4", "Lightning Arc", MotionCat.Charging, "XOS Hyper", listOf("Charging Overlay"), durationMs = 2500, variants = listOf("Plasma Arcs", "Core Spark"), isHeavy = true)
    val C5 = MotionDef("C5", "Dot-Matrix", MotionCat.Charging, "Nothing", listOf("Charging Overlay"), durationMs = 2500, variants = listOf("Matrix Assemble", "Retro Grid"))
    val C6 = MotionDef("C6", "Orb Charge", MotionCat.Charging, "XOS Jarvis", listOf("Charging Overlay"), durationMs = 2500, variants = listOf("Particle Ring", "Blue Nebula"), isHeavy = true)
    val C7 = MotionDef("C7", "Bubble Rise", MotionCat.Charging, "XOS Glass", listOf("Charging Overlay"), durationMs = 2500, variants = listOf("Glass Pearls", "Soft Fizz"), isHeavy = true)
    val C8 = MotionDef("C8", "Minimal Pill", MotionCat.Charging, "iOS", listOf("Charging Overlay", "Dynamic Bar"), damping = 0.68f, stiffness = 380f, variants = listOf("Top Drop Pill", "Silent Dot"))
    val C9 = MotionDef("C9", "Charge events & badges", MotionCat.Charging, "XOS", listOf("Unplug", "100% Shimmer", "Mode Badge"), damping = 0.64f, stiffness = 390f, variants = listOf("Full Suite", "Minimal Haptic"))

    // RECENTS (R1–R4)
    val R1 = MotionDef("R1", "Carousel tilt & fling", MotionCat.Recents, "iOS / Pixel", listOf("Recents"), damping = 0.74f, stiffness = 370f, variants = listOf("Depth Tilt", "Flat Deck"))
    val R2 = MotionDef("R2", "Close-all cascade", MotionCat.Recents, "Samsung / ColorOS", listOf("Recents Clear All"), durationMs = 300, variants = listOf("Stagger Sweep", "Quick Collapse"), isHeavy = true)
    val R3 = MotionDef("R3", "Quick-switch gesture slide", MotionCat.Recents, "iOS", listOf("Gesture Bar"), damping = 0.78f, stiffness = 450f, variants = listOf("Arc Glide", "Linear"))
    val R4 = MotionDef("R4", "Split-view & freeform pop", MotionCat.Recents, "One UI / HyperOS", listOf("Floating Windows", "Split Divider"), damping = 0.70f, stiffness = 390f, variants = listOf("Spring Snap", "Crisp Resize"))

    // JARVIS (J1–J6)
    val J1 = MotionDef("J1", "Particle orb states", MotionCat.Jarvis, "XOS Jarvis", listOf("Orb Console", "Floating Bubble"), damping = 0.66f, stiffness = 360f, variants = listOf("3D Sphere", "Low-Power Ring"), isHeavy = true)
    val J2 = MotionDef("J2", "Listening edge glow", MotionCat.Jarvis, "Siri", listOf("Screen Border While Listening"), durationMs = 1200, variants = listOf("Blue Nebula", "Dual Arc"), isHeavy = true)
    val J3 = MotionDef("J3", "Streaming word spring", MotionCat.Jarvis, "ChatGPT / Claude", listOf("Jarvis Console"), durationMs = 180, variants = listOf("Word Spring + Caret", "Smooth Fade"))
    val J4 = MotionDef("J4", "Thinking shimmer", MotionCat.Jarvis, "Material / ChatGPT", listOf("Jarvis Thinking Skeleton"), durationMs = 1100, variants = listOf("Liquid Highlight", "Pulse Bars"))
    val J5 = MotionDef("J5", "Tool-step check path", MotionCat.Jarvis, "Material", listOf("Agent Action Timeline"), durationMs = 280, variants = listOf("Path Trim", "Instant Check"))
    val J6 = MotionDef("J6", "Voice waveform morph", MotionCat.Jarvis, "iOS / Jarvis", listOf("Voice Bar"), damping = 0.64f, stiffness = 400f, variants = listOf("Organic Bars", "Flat Line"))

    // MICRO-INTERACTIONS (M1–M10)
    val M1 = MotionDef("M1", "Press ripple & haptic", MotionCat.Micro, "Material", listOf("Buttons", "List Rows"), damping = 0.70f, stiffness = 460f, variants = listOf("Glass Ripple + Tick", "Ripple Only"))
    val M2 = MotionDef("M2", "Springy toggle switch", MotionCat.Micro, "iOS / Material", listOf("Settings", "Control Center", "Studio"), damping = 0.60f, stiffness = 420f, variants = listOf("Thumb Stretch", "Classic Glide"))
    val M3 = MotionDef("M3", "Success & error path", MotionCat.Micro, "Material / iOS", listOf("Dialogs", "PIN Lock", "Apply"), durationMs = 320, variants = listOf("Trim + Shake", "Badge Fade"))
    val M4 = MotionDef("M4", "Skeleton shimmer", MotionCat.Micro, "Material", listOf("Widgets", "Async Lists", "Search"), durationMs = 1200, variants = listOf("Diagonal Sweep", "Pulse"))
    val M5 = MotionDef("M5", "Number roll & badge pop", MotionCat.Micro, "iOS", listOf("Clocks", "Notification Badges"), damping = 0.62f, stiffness = 440f, variants = listOf("Vertical Roll + Pop", "Crossfade"))
    val M6 = MotionDef("M6", "Bottom sheet rubber band", MotionCat.Micro, "iOS / Material", listOf("Studio Sheet", "Menus", "Pickers"), damping = 0.72f, stiffness = 370f, variants = listOf("Rubber Band + Scale Back", "Flat Sheet"))
    val M7 = MotionDef("M7", "Context menu touch pop", MotionCat.Micro, "iOS", listOf("App Long-Press", "Icon Context"), damping = 0.68f, stiffness = 440f, variants = listOf("Blur Scale Pop", "Quick Menu"))
    val M8 = MotionDef("M8", "Glass toast & snackbar", MotionCat.Micro, "XOS / iOS", listOf("Apply Toast", "System Alerts"), damping = 0.70f, stiffness = 410f, variants = listOf("Top Pill Drop", "Bottom Toast"))
    val M9 = MotionDef("M9", "Keyboard IME slide", MotionCat.Micro, "Android / iOS", listOf("Composer", "Universal Search", "Settings"), damping = 0.82f, stiffness = 440f, variants = listOf("Synchronized IME", "Simple Slide"))
    val M10 = MotionDef("M10", "Orbiting dot loader", MotionCat.Micro, "XOS Jarvis", listOf("Loading States", "AI Inference"), durationMs = 950, variants = listOf("Orbit Ring", "Dual Dot"))

    val all: List<MotionDef> = listOf(
        L1, L2, L3, L4, L5, L6, L7, L8, L9, L10,
        H1, H2, H3, H4, H5, H6, H7, H8, H9, H10, H11, H12, H13, H14,
        D1, D2, D3, D4, D5, D6, D7,
        P1, P2, P3, P4, P5, P6, P7, P8, P9,
        B1, B2, B3, B4, B5, B6, B7,
        K1, K2, K3, K4, K5, K6, K7,
        C1, C2, C3, C4, C5, C6, C7, C8, C9,
        R1, R2, R3, R4,
        J1, J2, J3, J4, J5, J6,
        M1, M2, M3, M4, M5, M6, M7, M8, M9, M10
    )

    private val byIdMap: Map<String, MotionDef> = all.associateBy { it.id }

    fun find(id: String): MotionDef = byIdMap[id] ?: L3

    fun byId(id: String): MotionDef = find(id)

    fun byCategory(): Map<MotionCat, List<MotionDef>> =
        MotionCat.entries.associateWith { c -> all.filter { it.cat == c } }

    fun originGroups(): List<String> = listOf(
        "iOS",
        "Material",
        "HyperOS / ColorOS",
        "Pixel / Samsung",
        "XOS",
        "macOS / Windows",
        "Nothing / Siri"
    )

    fun matchesOriginGroup(def: MotionDef, group: String): Boolean {
        val o = def.origin.lowercase()
        return when (group) {
            "iOS" -> "ios" in o || "all systems" in o
            "Material" -> "material" in o || "android" in o || "all systems" in o
            "HyperOS / ColorOS" -> "hyperos" in o || "coloros" in o || "miui" in o || "xiaomi" in o
            "Pixel / Samsung" -> "pixel" in o || "samsung" in o || "one ui" in o
            "XOS" -> "xos" in o || "all systems" in o
            "macOS / Windows" -> "macos" in o || "windows" in o
            "Nothing / Siri" -> "nothing" in o || "siri" in o || "chatgpt" in o
            else -> true
        }
    }

    fun shouldStepDown(): Boolean {
        val q = LiquidGlassPerformance.quality(LiquidGlassManager.activePerfProfile)
        return q == GlassQuality.Low || (LiquidGlassPerformance.adaptiveEnabled && LiquidGlassPerformance.measuredFps in 1..48)
    }

    fun performHaptic(view: View?, cue: HapticCue) {
        if (view == null) return
        val constant = when (cue) {
            HapticCue.Tick -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) HapticFeedbackConstants.KEYBOARD_TAP else HapticFeedbackConstants.CLOCK_TICK
            HapticCue.Confirm -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
            HapticCue.Warning -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        }
        runCatching { view.performHapticFeedback(constant) }
    }

    fun assignableSlotsFor(def: MotionDef): List<MotionAssignSlot> =
        MotionAssignSlot.entries.filter { def.id in it.eligibleIds }
}
