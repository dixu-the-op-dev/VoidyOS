package com.xos20.launcher

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Expand
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

private val Context.barPlacementDataStore by preferencesDataStore(name = "xos_bar_placement_ds")

/**
 * Pure Kotlin fractional geometry math for Dynamic Bar placement across screen sizes,
 * orientations, and display cutouts. Independently unit-testable on the JVM.
 */
object BarPlacementGeometry {
    data class WindowOriginResult(
        val leftPx: Int,
        val topPx: Int,
        val clampedFx: Float,
        val clampedFy: Float
    )

    fun computeOriginPx(
        screenWPx: Int,
        screenHPx: Int,
        barWPx: Int,
        barHPx: Int,
        fx: Float,
        fy: Float,
        followCutout: Boolean,
        cutoutCenterPx: Int?,
        cutoutBottomPx: Int,
        isActiveOrExpanded: Boolean,
        marginPx: Int = 12,
        cutoutCenterYPx: Int? = null,
        isExpandedCard: Boolean = false
    ): WindowOriginResult {
        val sw = screenWPx.coerceAtLeast(barWPx + marginPx * 2)
        val sh = screenHPx.coerceAtLeast(barHPx + 16)
        val maxLeft = (sw - barWPx - marginPx).coerceAtLeast(marginPx)
        val maxTop = (sh - barHPx - marginPx).coerceAtLeast(0)

        val rawLeft = if (followCutout && cutoutCenterPx != null) {
            cutoutCenterPx - (barWPx / 2)
        } else {
            (marginPx + fx.coerceIn(0f, 1f) * (maxLeft - marginPx)).roundToInt()
        }
        val left = rawLeft.coerceIn(marginPx, maxLeft)

        val top = if (followCutout && cutoutCenterYPx != null) {
            if (isExpandedCard) {
                // Expand slightly downward from the physical cutout without detaching far below it
                val expandedTop = cutoutCenterYPx - (barHPx * 0.14f).roundToInt()
                expandedTop.coerceIn(0, maxTop)
            } else {
                // Center capsule Y directly ON/OVER the physical camera cutout
                (cutoutCenterYPx - (barHPx / 2)).coerceIn(0, maxTop)
            }
        } else {
            val rawTop = (fy.coerceIn(0f, 1f) * maxTop).roundToInt()
            val minActiveTop = if (isActiveOrExpanded && cutoutBottomPx > 0) {
                cutoutBottomPx + marginPx
            } else {
                0
            }
            rawTop.coerceIn(minActiveTop.coerceAtMost(maxTop), maxTop)
        }

        val effFx = if (maxLeft > marginPx) {
            ((left - marginPx).toFloat() / (maxLeft - marginPx).toFloat()).coerceIn(0f, 1f)
        } else 0.5f
        val effFy = if (maxTop > 0) {
            (top.toFloat() / maxTop.toFloat()).coerceIn(0f, 1f)
        } else 0f

        return WindowOriginResult(left, top, effFx, effFy)
    }

    fun fractionsFromCommit(
        leftPx: Int,
        topPx: Int,
        barWPx: Int,
        barHPx: Int,
        screenWPx: Int,
        screenHPx: Int,
        marginPx: Int = 12
    ): Pair<Float, Float> {
        val maxLeft = (screenWPx - barWPx - marginPx).coerceAtLeast(marginPx + 1)
        val maxTop = (screenHPx - barHPx - marginPx).coerceAtLeast(1)
        val fx = ((leftPx - marginPx).toFloat() / (maxLeft - marginPx).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val fy = (topPx.toFloat() / maxTop.toFloat()).coerceIn(0f, 1f)
        return fx to fy
    }
}

/**
 * Persisted placement and sizing parameters for Dynamic Bar, keyed by (orientation, sizeClass).
 * Uses normalized fractional coordinates (fx, fy in 0..1) alongside dp sizes so rotation
 * and multi-window resizing stay locked inside safe bounds.
 */
@Immutable
data class BarPlacement(
    val xOffsetDp: Float = 0f,              // Offset from horizontal screen center (dp).
    val yDp: Float = 10f,                   // Distance below status bar / top of screen (0..160dp)
    val compactWidthDp: Float = 248f,       // Compact capsule width (90..340dp)
    val compactScale: Float = 1.0f,         // Compact height scale (0.8..1.4f)
    val compactRadiusDp: Float = 28f,       // Compact corner radius (8..36dp)
    val expandedWidthDp: Float = 368f,      // Expanded card width (240..420dp)
    val expandedScale: Float = 1.0f,        // Expanded height scale (0.85..1.3f)
    val expandedRadiusDp: Float = 30f,      // Expanded corner radius (14..38dp)
    val followCutout: Boolean = true,
    val presetName: String = "Cutout-hugging",
    val fx: Float = 0.5f,                   // Normalized X placement fraction (0=left edge, 0.5=center, 1=right edge)
    val fy: Float = 0.015f                  // Normalized Y placement fraction (0=top edge, ~0.015=near status bar)
) {
    fun clamped(maxExpandedW: Float = 440f): BarPlacement = copy(
        yDp = yDp.coerceIn(0f, 160f),
        compactWidthDp = compactWidthDp.coerceIn(90f, 340f),
        compactScale = compactScale.coerceIn(0.8f, 1.4f),
        compactRadiusDp = compactRadiusDp.coerceIn(8f, 36f),
        expandedWidthDp = expandedWidthDp.coerceIn(220f, maxExpandedW.coerceAtLeast(260f)),
        expandedScale = expandedScale.coerceIn(0.85f, 1.3f),
        expandedRadiusDp = expandedRadiusDp.coerceIn(14f, 38f),
        fx = fx.coerceIn(0f, 1f),
        fy = fy.coerceIn(0f, 1f)
    )

    fun toJson(): String = JSONObject().apply {
        put("xOffsetDp", xOffsetDp.toDouble())
        put("yDp", yDp.toDouble())
        put("compactWidthDp", compactWidthDp.toDouble())
        put("compactScale", compactScale.toDouble())
        put("compactRadiusDp", compactRadiusDp.toDouble())
        put("expandedWidthDp", expandedWidthDp.toDouble())
        put("expandedScale", expandedScale.toDouble())
        put("expandedRadiusDp", expandedRadiusDp.toDouble())
        put("followCutout", followCutout)
        put("presetName", presetName)
        put("fx", fx.toDouble())
        put("fy", fy.toDouble())
    }.toString()

    companion object {
        fun fromJson(raw: String): BarPlacement? = runCatching {
            val o = JSONObject(raw)
            BarPlacement(
                xOffsetDp = o.optDouble("xOffsetDp", 0.0).toFloat(),
                yDp = o.optDouble("yDp", 10.0).toFloat(),
                compactWidthDp = o.optDouble("compactWidthDp", 248.0).toFloat(),
                compactScale = o.optDouble("compactScale", 1.0).toFloat(),
                compactRadiusDp = o.optDouble("compactRadiusDp", 28.0).toFloat(),
                expandedWidthDp = o.optDouble("expandedWidthDp", 368.0).toFloat(),
                expandedScale = o.optDouble("expandedScale", 1.0).toFloat(),
                expandedRadiusDp = o.optDouble("expandedRadiusDp", 30.0).toFloat(),
                followCutout = o.optBoolean("followCutout", true),
                presetName = o.optString("presetName", "Cutout-hugging"),
                fx = o.optDouble("fx", 0.5).toFloat(),
                fy = o.optDouble("fy", 0.015).toFloat()
            )
        }.getOrNull()
    }
}

enum class BarPlacementPreset(val label: String) {
    CUTOUT_HUGGING("Cutout-hugging"),
    FLOATING_PILL("Floating pill"),
    TOP_LEFT("Top-left"),
    TOP_RIGHT("Top-right"),
    COMPACT("Compact")
}

object BarPlacementPrefs {
    private const val LEGACY_PREFS = "xos_dynamic_bar_placement"
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<String, BarPlacement>()

    @Volatile
    private var preloaded = false

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun legacySp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)

    fun bucketKey(ctx: Context): String {
        val cfg = ctx.resources.configuration
        val orient = if (cfg.orientation == Configuration.ORIENTATION_LANDSCAPE) "land" else "port"
        val sc = resolveXosSizeClass(cfg.screenWidthDp.dp).name
        return "${orient}_${sc}"
    }

    private fun legacyBucketKey(ctx: Context): String {
        val cfg = ctx.resources.configuration
        val orient = if (cfg.orientation == Configuration.ORIENTATION_LANDSCAPE) "land" else "port"
        val sw = ((cfg.smallestScreenWidthDp.coerceAtLeast(320)) / 60) * 60
        return "${orient}_sw${sw}"
    }

    /**
     * Synchronous DataStore initial load at service start / UI boot so saved (fx, fy)
     * placement is available before the first Dynamic Bar window attaches.
     */
    fun preloadSync(ctx: Context) {
        if (preloaded) return
        val appCtx = ctx.applicationContext
        val prefsSnap: Preferences? = runCatching {
            runBlocking { appCtx.barPlacementDataStore.data.first() }
        }.getOrNull()
        prefsSnap?.asMap()?.forEach { (k, v) ->
            val raw = v as? String ?: return@forEach
            BarPlacement.fromJson(raw)?.let { p ->
                cache[k.name] = p
            }
        }
        preloaded = true
    }

    fun hasPersistedBucket(ctx: Context, bucket: String = bucketKey(ctx)): Boolean {
        preloadSync(ctx)
        return cache.containsKey(bucket) || legacySp(ctx).contains("${legacyBucketKey(ctx)}_yDp")
    }

    fun load(ctx: Context, bucket: String = bucketKey(ctx)): BarPlacement {
        preloadSync(ctx)
        val maxExpW = (ctx.resources.configuration.screenWidthDp.toFloat() - 20f).coerceAtLeast(260f)
        cache[bucket]?.let { return it.clamped(maxExpW) }

        val sp = legacySp(ctx)
        val legacyPrefix = "${legacyBucketKey(ctx)}_"
        if (sp.contains("${legacyPrefix}yDp")) {
            val screenW = ctx.resources.configuration.screenWidthDp.toFloat().coerceAtLeast(320f)
            val screenH = ctx.resources.configuration.screenHeightDp.toFloat().coerceAtLeast(480f)
            val xOff = sp.getFloat("${legacyPrefix}xOffsetDp", 0f)
            val yDp = sp.getFloat("${legacyPrefix}yDp", 10f)
            val cw = sp.getFloat("${legacyPrefix}compactWidthDp", 248f)
            val migrated = BarPlacement(
                xOffsetDp = xOff,
                yDp = yDp,
                compactWidthDp = cw,
                compactScale = sp.getFloat("${legacyPrefix}compactScale", 1.0f),
                compactRadiusDp = sp.getFloat("${legacyPrefix}compactRadiusDp", 28f),
                expandedWidthDp = sp.getFloat("${legacyPrefix}expandedWidthDp", 368f),
                expandedScale = sp.getFloat("${legacyPrefix}expandedScale", 1.0f),
                expandedRadiusDp = sp.getFloat("${legacyPrefix}expandedRadiusDp", 30f),
                followCutout = sp.getBoolean("${legacyPrefix}followCutout", true),
                presetName = sp.getString("${legacyPrefix}presetName", "Cutout-hugging") ?: "Cutout-hugging",
                fx = (0.5f + xOff / (screenW - cw).coerceAtLeast(1f)).coerceIn(0f, 1f),
                fy = (yDp / screenH).coerceIn(0f, 1f)
            ).clamped(maxExpW)
            cache[bucket] = migrated
            save(ctx, migrated, bucket)
            return migrated
        }
        return defaultForCutout(ctx)
    }

    fun save(ctx: Context, placement: BarPlacement, bucket: String = bucketKey(ctx)) {
        val clean = placement.clamped(maxExpandedW = (ctx.resources.configuration.screenWidthDp.toFloat() - 20f).coerceAtLeast(260f))
        cache[bucket] = clean
        _version.value++
        val appCtx = ctx.applicationContext
        val key = stringPreferencesKey(bucket)
        val encoded = clean.toJson()
        ioScope.launch {
            runCatching {
                appCtx.barPlacementDataStore.edit { prefs ->
                    prefs[key] = encoded
                }
            }
        }
    }

    fun reset(ctx: Context, bucket: String = bucketKey(ctx)): BarPlacement {
        val def = defaultForCutout(ctx)
        save(ctx, def, bucket)
        return def
    }

    fun defaultForCutout(ctx: Context): BarPlacement {
        val sw = ctx.resources.configuration.screenWidthDp.toFloat().coerceAtLeast(320f)
        val sh = ctx.resources.configuration.screenHeightDp.toFloat().coerceAtLeast(480f)
        return BarPlacement(
            xOffsetDp = 0f,
            yDp = 8f,
            compactWidthDp = if (sw >= 600f) 280f else 248f,
            compactScale = 1.0f,
            compactRadiusDp = 28f,
            expandedWidthDp = minOf(384f, sw - 28f),
            expandedScale = 1.0f,
            expandedRadiusDp = 30f,
            followCutout = true,
            presetName = "Cutout-hugging",
            fx = 0.5f,
            fy = (8f / sh).coerceIn(0f, 0.25f)
        )
    }

    fun preset(
        preset: BarPlacementPreset,
        screenWidthDp: Float,
        cutoutCenterOffsetFromScreenCenterDp: Float,
        screenHeightDp: Float = 800f
    ): BarPlacement {
        val w = screenWidthDp.coerceAtLeast(320f)
        val h = screenHeightDp.coerceAtLeast(480f)
        val centerFx = (0.5f + cutoutCenterOffsetFromScreenCenterDp / w).coerceIn(0f, 1f)
        return when (preset) {
            BarPlacementPreset.CUTOUT_HUGGING -> BarPlacement(
                xOffsetDp = cutoutCenterOffsetFromScreenCenterDp,
                yDp = 6f,
                compactWidthDp = if (w >= 600f) 276f else 244f,
                compactScale = 0.96f,
                compactRadiusDp = 28f,
                expandedWidthDp = minOf(384f, w - 28f),
                expandedScale = 1.0f,
                expandedRadiusDp = 30f,
                followCutout = true,
                presetName = preset.label,
                fx = centerFx,
                fy = (6f / h).coerceIn(0f, 0.25f)
            )
            BarPlacementPreset.FLOATING_PILL -> BarPlacement(
                xOffsetDp = 0f,
                yDp = 24f,
                compactWidthDp = 264f,
                compactScale = 1.04f,
                compactRadiusDp = 32f,
                expandedWidthDp = minOf(390f, w - 24f),
                expandedScale = 1.04f,
                expandedRadiusDp = 32f,
                followCutout = false,
                presetName = preset.label,
                fx = 0.5f,
                fy = (24f / h).coerceIn(0f, 0.25f)
            )
            BarPlacementPreset.TOP_LEFT -> BarPlacement(
                xOffsetDp = (-(w * 0.5f) + 128f + 12f).coerceAtMost(0f),
                yDp = 12f,
                compactWidthDp = 236f,
                compactScale = 0.96f,
                compactRadiusDp = 24f,
                expandedWidthDp = minOf(352f, w - 32f),
                expandedScale = 0.98f,
                expandedRadiusDp = 26f,
                followCutout = false,
                presetName = preset.label,
                fx = 0.04f,
                fy = (12f / h).coerceIn(0f, 0.25f)
            )
            BarPlacementPreset.TOP_RIGHT -> BarPlacement(
                xOffsetDp = ((w * 0.5f) - 128f - 12f).coerceAtLeast(0f),
                yDp = 12f,
                compactWidthDp = 236f,
                compactScale = 0.96f,
                compactRadiusDp = 24f,
                expandedWidthDp = minOf(352f, w - 32f),
                expandedScale = 0.98f,
                expandedRadiusDp = 26f,
                followCutout = false,
                presetName = preset.label,
                fx = 0.96f,
                fy = (12f / h).coerceIn(0f, 0.25f)
            )
            BarPlacementPreset.COMPACT -> BarPlacement(
                xOffsetDp = cutoutCenterOffsetFromScreenCenterDp,
                yDp = 8f,
                compactWidthDp = 168f,
                compactScale = 0.88f,
                compactRadiusDp = 24f,
                expandedWidthDp = minOf(340f, w - 36f),
                expandedScale = 0.94f,
                expandedRadiusDp = 26f,
                followCutout = true,
                presetName = preset.label,
                fx = centerFx,
                fy = (8f / h).coerceIn(0f, 0.25f)
            )
        }
    }
}

object BarEditController {
    private val _isEditing = MutableStateFlow(false)
    val isEditing: StateFlow<Boolean> = _isEditing.asStateFlow()

    private val _editingExpanded = MutableStateFlow(false)
    val editingExpanded: StateFlow<Boolean> = _editingExpanded.asStateFlow()

    fun enterEditMode(expanded: Boolean = false) {
        _editingExpanded.value = expanded
        _isEditing.value = true
    }

    fun setEditingExpanded(expanded: Boolean) {
        _editingExpanded.value = expanded
    }

    fun exitEditMode() {
        _isEditing.value = false
    }
}

/**
 * Measures the horizontal center of the top camera cutout relative to the screen center (dp).
 * Returns 0f when centered or no top cutout exists.
 */
@Composable
fun rememberCutoutCenterOffsetDp(screenWidthDp: Float): Float {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(view, screenWidthDp, density.density) {
        var offsetDp = 0f
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val topRects = view.rootWindowInsets?.displayCutout?.boundingRects
                ?.filter { it.top <= (48f * density.density).toInt() }
                .orEmpty()
            val primary = topRects.maxByOrNull { it.width() }
            if (primary != null && primary.width() > 0) {
                val centerDp = ((primary.left + primary.right) * 0.5f) / density.density
                offsetDp = centerDp - (screenWidthDp * 0.5f)
            }
        }
        offsetDp
    }
}

/**
 * Interactive Dynamic Bar Edit overlay:
 * - Dotted outline, 4 corner resize handles, pinch-to-resize, horizontal/vertical drag along top (y 0..140dp).
 * - Snap guides for Cutout Center & Screen Center (< 12dp snap + haptic tick).
 * - Separate size controls for Compact capsule and Expanded card + 5 presets + Snap / Reset / Done.
 */
@Composable
fun DynamicBarEditOverlay(
    state: DynamicBarState,
    onDone: () -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val screenW = cfg.screenWidthDp.toFloat().coerceAtLeast(320f)
    val screenH = cfg.screenHeightDp.toFloat().coerceAtLeast(480f)
    val bucket = remember(cfg.orientation, cfg.screenWidthDp) { BarPlacementPrefs.bucketKey(ctx) }
    val placementVer by BarPlacementPrefs.version.collectAsState()
    var draft by remember(bucket, placementVer) { mutableStateOf(BarPlacementPrefs.load(ctx, bucket)) }
    val editingExpanded by BarEditController.editingExpanded.collectAsState()
    val cutoutCenterOffset = rememberCutoutCenterOffsetDp(screenW)

    var showCutoutSnapGuide by remember { mutableStateOf(false) }
    var showScreenSnapGuide by remember { mutableStateOf(false) }
    var lastSnapKind by remember { mutableStateOf("") }

    // Ensure preview uses live active card if available, or a realistic preview card if 0 tasks
    val previewCard = remember(state.cards) {
        state.activeCard ?: BarCard(
            id = "edit_preview",
            sourceKey = "media",
            kind = BarKind.MEDIA,
            priority = 60,
            title = "Midnight Horizon",
            subtitle = "VoidUI Audio • Live Preview",
            isLive = true,
            isPlaying = true,
            progress = 0.42f,
            durationMs = 218_000L,
            positionMs = 91_000L,
            accentColor = Color(0xFF38BDF8),
            primaryActionLabel = "Pause"
        )
    }

    val effectiveWidthDp = if (editingExpanded) draft.expandedWidthDp else draft.compactWidthDp
    val effectiveScale = if (editingExpanded) draft.expandedScale else draft.compactScale
    val effectiveRadiusDp = if (editingExpanded) draft.expandedRadiusDp else draft.compactRadiusDp
    val effectiveCenterOffsetDp = if (draft.followCutout) cutoutCenterOffset else draft.xOffsetDp
    val minXOffset = -(screenW * 0.5f) + (effectiveWidthDp * 0.5f) + 8f
    val maxXOffset = (screenW * 0.5f) - (effectiveWidthDp * 0.5f) - 8f
    val clampedCenterOffsetDp = effectiveCenterOffsetDp.coerceIn(
        minOf(minXOffset, 0f),
        maxOf(maxXOffset, 0f)
    )

    fun applySnappedMove(rawXOffsetDp: Float, rawYDp: Float) {
        val snapThreshold = 12f
        val nextY = rawYDp.coerceIn(0f, 160f)
        val distToCutout = abs(rawXOffsetDp - cutoutCenterOffset)
        val distToScreen = abs(rawXOffsetDp - 0f)
        val snappedX: Float
        val newSnapKind: String
        when {
            distToCutout < snapThreshold && (distToCutout <= distToScreen || abs(cutoutCenterOffset) > 4f) -> {
                snappedX = cutoutCenterOffset
                showCutoutSnapGuide = true
                showScreenSnapGuide = abs(cutoutCenterOffset) < 2f
                newSnapKind = "cutout"
            }
            distToScreen < snapThreshold -> {
                snappedX = 0f
                showScreenSnapGuide = true
                showCutoutSnapGuide = false
                newSnapKind = "screen"
            }
            else -> {
                snappedX = rawXOffsetDp.coerceIn(minOf(minXOffset, 0f), maxOf(maxXOffset, 0f))
                showCutoutSnapGuide = false
                showScreenSnapGuide = false
                newSnapKind = ""
            }
        }
        if (newSnapKind.isNotEmpty() && newSnapKind != lastSnapKind) {
            MotionCatalog.performHaptic(view, HapticCue.Tick)
        }
        lastSnapKind = newSnapKind
        val span = (maxXOffset - minXOffset).coerceAtLeast(1f)
        val nextFx = ((snappedX - minXOffset) / span).coerceIn(0f, 1f)
        val nextFy = (nextY / screenH).coerceIn(0f, 1f)
        draft = draft.copy(
            xOffsetDp = snappedX,
            yDp = nextY,
            followCutout = newSnapKind == "cutout",
            fx = nextFx,
            fy = nextFy
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .zIndex(210f)
            .testTag("dynamic_bar_edit_overlay")
    ) {
        val containerWPx = constraints.maxWidth.toFloat()

        // Vertical Snap Guides (screen center + camera cutout center)
        if (showScreenSnapGuide || showCutoutSnapGuide) {
            Canvas(Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                if (showScreenSnapGuide) {
                    val sx = size.width * 0.5f
                    drawLine(
                        color = Color(0xFF38BDF8).copy(alpha = 0.85f),
                        start = Offset(sx, 0f),
                        end = Offset(sx, 260.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx(),
                        pathEffect = dash
                    )
                }
                if (showCutoutSnapGuide) {
                    val cx = size.width * 0.5f + cutoutCenterOffset.dp.toPx()
                    drawLine(
                        color = Color(0xFF34D399).copy(alpha = 0.90f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, 260.dp.toPx()),
                        strokeWidth = 1.8.dp.toPx(),
                        pathEffect = dash
                    )
                }
            }
        }

        // Editable Live Preview Bar with Dotted Outline + 4 Corner Handles + Drag/Pinch
        val centerOffsetPx = with(density) { clampedCenterOffsetDp.dp.roundToPx() }
        val topOffsetPx = with(density) { draft.yDp.dp.roundToPx() }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .offset { IntOffset(centerOffsetPx, topOffsetPx) }
                .width(effectiveWidthDp.dp)
                .pointerInput(editingExpanded, cutoutCenterOffset, screenW) {
                    detectDragGestures(
                        onDragEnd = {
                            showCutoutSnapGuide = false
                            showScreenSnapGuide = false
                            BarPlacementPrefs.save(ctx, draft, bucket)
                        }
                    ) { change, drag ->
                        change.consume()
                        val dxDp = drag.x / density.density
                        val dyDp = drag.y / density.density
                        applySnappedMove((if (draft.followCutout) cutoutCenterOffset else draft.xOffsetDp) + dxDp, draft.yDp + dyDp)
                    }
                }
                .pointerInput(editingExpanded) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val dxDp = pan.x / density.density
                        val dyDp = pan.y / density.density
                        if (abs(zoom - 1f) > 0.005f) {
                            draft = if (editingExpanded) {
                                draft.copy(
                                    expandedWidthDp = (draft.expandedWidthDp * zoom).coerceIn(220f, screenW - 20f),
                                    expandedScale = (draft.expandedScale * zoom).coerceIn(0.85f, 1.3f)
                                )
                            } else {
                                draft.copy(
                                    compactWidthDp = (draft.compactWidthDp * zoom).coerceIn(90f, 340f),
                                    compactScale = (draft.compactScale * zoom).coerceIn(0.8f, 1.4f)
                                )
                            }
                            BarPlacementPrefs.save(ctx, draft, bucket)
                        } else if (abs(dxDp) > 0.2f || abs(dyDp) > 0.2f) {
                            applySnappedMove((if (draft.followCutout) cutoutCenterOffset else draft.xOffsetDp) + dxDp, draft.yDp + dyDp)
                            BarPlacementPrefs.save(ctx, draft, bucket)
                        }
                    }
                }
        ) {
            if (editingExpanded) {
                DynamicBarExpandedCardPreview(
                    card = previewCard,
                    placement = draft,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                DynamicBarCompactPreview(
                    card = previewCard,
                    placement = draft,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Dotted bounding box
            Canvas(Modifier.matchParentSize()) {
                val rPx = effectiveRadiusDp.dp.toPx()
                drawRoundRect(
                    color = Color(0xFF38BDF8),
                    cornerRadius = CornerRadius(rPx, rPx),
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                )
            }

            // 4 Corner Resize Handles
            val handleAlignments = listOf(
                Alignment.TopStart to (-1f to -1f),
                Alignment.TopEnd to (1f to -1f),
                Alignment.BottomStart to (-1f to 1f),
                Alignment.BottomEnd to (1f to 1f)
            )
            handleAlignments.forEach { (align, signs) ->
                Box(
                    modifier = Modifier
                        .align(align)
                        .size(26.dp)
                        .pointerInput(align, editingExpanded) {
                            detectDragGestures(
                                onDragEnd = { BarPlacementPrefs.save(ctx, draft, bucket) }
                            ) { change, amt ->
                                change.consume()
                                val dwDp = (amt.x / density.density) * signs.first * 1.4f
                                val dhScale = ((amt.y / density.density) * signs.second) / 140f
                                draft = if (editingExpanded) {
                                    draft.copy(
                                        expandedWidthDp = (draft.expandedWidthDp + dwDp).coerceIn(220f, screenW - 20f),
                                        expandedScale = (draft.expandedScale + dhScale).coerceIn(0.85f, 1.3f)
                                    )
                                } else {
                                    draft.copy(
                                        compactWidthDp = (draft.compactWidthDp + dwDp).coerceIn(90f, 340f),
                                        compactScale = (draft.compactScale + dhScale).coerceIn(0.8f, 1.4f)
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF38BDF8))
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                }
            }
        }

        // Bottom Edit Control Sheet
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 22.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xEE101725))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(26.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Toolbar header: Compact/Expanded mode toggle + Snap + Reset + Done
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BarEditToolbarChip(
                        label = if (editingExpanded) "Expanded" else "Compact",
                        icon = Icons.Rounded.Expand,
                        highlighted = true
                    ) {
                        BarEditController.setEditingExpanded(!editingExpanded)
                    }
                    BarEditToolbarChip(
                        label = "Snap",
                        icon = Icons.Rounded.CenterFocusStrong,
                        highlighted = false
                    ) {
                        MotionCatalog.performHaptic(view, HapticCue.Confirm)
                        val snapX = cutoutCenterOffset.coerceIn(minOf(minXOffset, 0f), maxOf(maxXOffset, 0f))
                        val span = (maxXOffset - minXOffset).coerceAtLeast(1f)
                        val snapFx = ((snapX - minXOffset) / span).coerceIn(0f, 1f)
                        draft = draft.copy(
                            xOffsetDp = snapX,
                            followCutout = true,
                            fx = snapFx,
                            fy = (draft.yDp / screenH).coerceIn(0f, 1f)
                        )
                        BarPlacementPrefs.save(ctx, draft, bucket)
                    }
                    BarEditToolbarChip(
                        label = "Reset",
                        icon = Icons.Rounded.Refresh,
                        highlighted = false
                    ) {
                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                        draft = BarPlacementPrefs.reset(ctx, bucket)
                    }
                }
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF38BDF8))
                        .clickable {
                            BarPlacementPrefs.save(ctx, draft, bucket)
                            BarEditController.exitEditMode()
                            onDone()
                        }
                        .padding(horizontal = 16.dp)
                        .testTag("dynamic_bar_edit_done"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Text("Done", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Presets row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BarPlacementPreset.entries.forEach { preset ->
                    val active = draft.presetName == preset.label
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) Color(0xFF38BDF8).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
                            .border(1.dp, if (active) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable {
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                                draft = BarPlacementPrefs.preset(preset, screenW, cutoutCenterOffset, screenH)
                                BarPlacementPrefs.save(ctx, draft, bucket)
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(preset.label, color = Color.White, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }

            // Follow Cutout switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Follow Cutout", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Drag bar at top or pinch/handles to resize • ${if (editingExpanded) "Expanded" else "Compact"} size",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 10.5.sp
                    )
                }
                Switch(
                    checked = draft.followCutout,
                    onCheckedChange = { follow ->
                        draft = draft.copy(
                            followCutout = follow,
                            xOffsetDp = if (follow) cutoutCenterOffset else draft.xOffsetDp
                        )
                        BarPlacementPrefs.save(ctx, draft, bucket)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8))
                )
            }

            // Width / Height Scale / Corner Radius sliders
            EditCompactSlider(
                label = "Width",
                valueText = "${effectiveWidthDp.roundToInt()} dp",
                value = effectiveWidthDp,
                range = if (editingExpanded) 220f..(screenW - 20f).coerceAtLeast(260f) else 90f..340f
            ) { v ->
                draft = if (editingExpanded) draft.copy(expandedWidthDp = v) else draft.copy(compactWidthDp = v)
                BarPlacementPrefs.save(ctx, draft, bucket)
            }
            EditCompactSlider(
                label = "Height Scale",
                valueText = String.format("%.2fx", effectiveScale),
                value = effectiveScale,
                range = if (editingExpanded) 0.85f..1.30f else 0.80f..1.40f
            ) { v ->
                draft = if (editingExpanded) draft.copy(expandedScale = v) else draft.copy(compactScale = v)
                BarPlacementPrefs.save(ctx, draft, bucket)
            }
            EditCompactSlider(
                label = "Corner Radius",
                valueText = "${effectiveRadiusDp.roundToInt()} dp",
                value = effectiveRadiusDp,
                range = if (editingExpanded) 14f..38f else 8f..36f
            ) { v ->
                draft = if (editingExpanded) draft.copy(expandedRadiusDp = v) else draft.copy(compactRadiusDp = v)
                BarPlacementPrefs.save(ctx, draft, bucket)
            }
        }
    }
}

@Composable
private fun BarEditToolbarChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(if (highlighted) Color(0xFF38BDF8).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f))
            .border(1.dp, if (highlighted) Color(0xFF38BDF8).copy(0.65f) else Color.White.copy(0.16f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EditCompactSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White.copy(alpha = 0.82f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = Color(0xFF38BDF8), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFF38BDF8),
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}

@Composable
private fun DynamicBarCompactPreview(
    card: BarCard,
    placement: BarPlacement,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(placement.compactRadiusDp.dp)
    val h = (44f * placement.compactScale).dp
    Box(
        modifier = modifier
            .height(h)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.92f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size((26f * placement.compactScale.coerceIn(0.85f, 1.25f)).dp)
                    .clip(CircleShape)
                    .background(card.accentColor.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(card.accentColor))
            }
            Column(Modifier.weight(1f)) {
                Text(card.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (placement.compactWidthDp >= 150f && card.subtitle.isNotBlank()) {
                    Text(card.subtitle, color = Color.White.copy(0.68f), fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DynamicBarExpandedCardPreview(
    card: BarCard,
    placement: BarPlacement,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(placement.expandedRadiusDp.dp)
    val h = (132f * placement.expandedScale).dp
    Column(
        modifier = modifier
            .height(h)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.94f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(card.accentColor.copy(alpha = 0.26f)),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(14.dp).clip(CircleShape).background(card.accentColor))
            }
            Column(Modifier.weight(1f)) {
                Text(card.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(card.subtitle, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, maxLines = 1)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(card.progress ?: 0.45f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(card.accentColor)
            )
        }
        Text(
            "Drag corner handles to resize expanded card",
            color = Color.White.copy(alpha = 0.56f),
            fontSize = 11.sp
        )
    }
}
