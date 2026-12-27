package com.xos20.launcher

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Rect
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xos20.launcher.liquidglass.LiquidGlassManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class SnapZone {
    NONE,
    LEFT_HALF,
    RIGHT_HALF,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    MAXIMIZED
}

enum class ResizeEdge {
    RIGHT,
    BOTTOM,
    BOTTOM_RIGHT,
    LEFT,
    TOP,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT
}

data class DeXWindowState(
    val id: String,
    val appId: String,
    val pkg: String,
    val cls: String,
    val title: String,
    val xDp: Float,
    val yDp: Float,
    val wDp: Float,
    val hDp: Float,
    val isMinimized: Boolean = false,
    val snapZone: SnapZone = SnapZone.NONE,
    val isCompleteFullscreen: Boolean = false,
    val zIndex: Int = 1,
    val workspace: Int = 0,
    val restoreX: Float = xDp,
    val restoreY: Float = yDp,
    val restoreW: Float = wDp,
    val restoreH: Float = hDp
)

data class DeXShortcut(
    val id: String,
    val appId: String,
    val label: String,
    val col: Int,
    val row: Int,
    val workspace: Int = 0
)

/**
 * Pure state & persistence engine for XOS DeX Desktop Mode.
 * Manages multi-window focus/z-order, resize, edge/quarter snap, minimization,
 * complete immersive full-screen, virtual desktops (0..2), UI scale, and desktop shortcuts.
 */
class DeXWindowManager(private val sp: SharedPreferences? = null) {
    val windows = mutableStateListOf<DeXWindowState>()
    val shortcuts = mutableStateListOf<DeXShortcut>()
    val selectedShortcutIds = mutableStateListOf<String>()

    var activeWorkspace by mutableIntStateOf(0)
    var focusedWindowId by mutableStateOf<String?>(null)
    var desktopWidthDp by mutableFloatStateOf(1280f)
    var desktopHeightDp by mutableFloatStateOf(720f)
    var dexUiScale by mutableFloatStateOf(0.78f)

    var showStartMenu by mutableStateOf(false)
    var showSystemTray by mutableStateOf(false)
    var showAltTab by mutableStateOf(false)
    var altTabIndex by mutableIntStateOf(0)

    var onSfxEvent: ((XosSfxEvent) -> Unit)? = null

    private var topZ = 10

    init {
        load()
    }

    fun setUiScale(scale: Float) {
        dexUiScale = scale.coerceIn(0.65f, 1.0f)
        save()
    }

    fun setViewport(wDp: Float, hDp: Float) {
        if (wDp > 100f && hDp > 100f) {
            desktopWidthDp = wDp
            desktopHeightDp = hDp
        }
    }

    fun seedDefaultShortcuts(apps: List<AppEntry>) {
        if (shortcuts.isNotEmpty() || apps.isEmpty()) return
        val preferred = listOf("files", "settings", "notes", "calc", "gallery", "weather", "clock", "xarena")
        val selected = mutableListOf<AppEntry>()
        preferred.forEach { cls ->
            apps.firstOrNull { isOwn(it.pkg) && it.cls == cls }?.let { selected.add(it) }
        }
        apps.filter { it !in selected }.take((10 - selected.size).coerceAtLeast(0)).forEach { selected.add(it) }
        selected.forEachIndexed { idx, app ->
            val col = idx / 5
            val row = idx % 5
            shortcuts.add(DeXShortcut("ds:${app.id}", app.id, app.label, col, row, workspace = 0))
        }
        save()
    }

    fun workspaceWindows(ws: Int = activeWorkspace): List<DeXWindowState> =
        windows.filter { it.workspace == ws }

    fun openAppWindow(app: AppEntry): DeXWindowState {
        val existing = windows.firstOrNull { it.appId == app.id && it.workspace == activeWorkspace }
        if (existing != null) {
            focusWindow(existing.id)
            showStartMenu = false
            return windows.first { it.id == existing.id }
        }
        val wsCount = workspaceWindows(activeWorkspace).size
        val isPortraitCompact = desktopWidthDp < 560f
        val defaultW = if (isPortraitCompact) {
            (desktopWidthDp * 0.90f).coerceIn(280f, (desktopWidthDp - 16f).coerceAtLeast(280f))
        } else {
            (desktopWidthDp * 0.56f).coerceIn(360f, 680f)
        }
        val defaultH = if (isPortraitCompact) {
            (desktopHeightDp * 0.52f).coerceIn(240f, 440f)
        } else {
            (desktopHeightDp * 0.66f).coerceIn(280f, 520f)
        }
        val startX = if (isPortraitCompact) {
            ((desktopWidthDp - defaultW) / 2f + (wsCount % 3) * 8f).coerceIn(8f, (desktopWidthDp - defaultW - 8f).coerceAtLeast(8f))
        } else {
            (48f + (wsCount % 5) * 30f).coerceIn(12f, (desktopWidthDp - defaultW - 12f).coerceAtLeast(12f))
        }
        val startY = (20f + (wsCount % 4) * 26f).coerceIn(8f, (desktopHeightDp - defaultH - 80f).coerceAtLeast(8f))
        val win = DeXWindowState(
            id = "win:${app.id}:${System.nanoTime()}",
            appId = app.id,
            pkg = app.pkg,
            cls = app.cls,
            title = app.label,
            xDp = startX,
            yDp = startY,
            wDp = defaultW,
            hDp = defaultH,
            isMinimized = false,
            snapZone = SnapZone.NONE,
            zIndex = ++topZ,
            workspace = activeWorkspace
        )
        windows.add(win)
        focusedWindowId = win.id
        showStartMenu = false
        onSfxEvent?.invoke(XosSfxEvent.DEX_WINDOW_OPEN)
        save()
        return win
    }

    fun focusWindow(id: String) {
        val ix = windows.indexOfFirst { it.id == id }
        if (ix < 0) return
        val cur = windows[ix]
        windows[ix] = cur.copy(isMinimized = false, zIndex = ++topZ)
        activeWorkspace = cur.workspace
        focusedWindowId = id
        save()
    }

    fun minimizeWindow(id: String) {
        val ix = windows.indexOfFirst { it.id == id }
        if (ix < 0) return
        windows[ix] = windows[ix].copy(isMinimized = true, isCompleteFullscreen = false)
        if (focusedWindowId == id) {
            focusedWindowId = workspaceWindows(activeWorkspace)
                .filter { !it.isMinimized }
                .maxByOrNull { it.zIndex }
                ?.id
        }
        save()
    }

    fun closeWindow(id: String) {
        val removed = windows.removeAll { it.id == id }
        if (focusedWindowId == id) {
            focusedWindowId = workspaceWindows(activeWorkspace)
                .filter { !it.isMinimized }
                .maxByOrNull { it.zIndex }
                ?.id
        }
        if (removed) onSfxEvent?.invoke(XosSfxEvent.DEX_WINDOW_CLOSE)
        save()
    }

    fun moveWindow(id: String, dxDp: Float, dyDp: Float) {
        val ix = windows.indexOfFirst { it.id == id }
        if (ix < 0) return
        val cur = windows[ix]
        val baseW = if (cur.snapZone != SnapZone.NONE) cur.restoreW else cur.wDp
        val baseH = if (cur.snapZone != SnapZone.NONE) cur.restoreH else cur.hDp
        val maxX = (desktopWidthDp - 120f).coerceAtLeast(40f)
        val maxY = (desktopHeightDp - 110f).coerceAtLeast(40f)
        val nx = (cur.xDp + dxDp).coerceIn(-baseW + 120f, maxX)
        val ny = (cur.yDp + dyDp).coerceIn(0f, maxY)
        windows[ix] = cur.copy(
            xDp = nx,
            yDp = ny,
            wDp = baseW,
            hDp = baseH,
            snapZone = SnapZone.NONE,
            zIndex = ++topZ
        )
        focusedWindowId = id
    }

    fun commitMove() {
        save()
    }

    fun resizeWindow(id: String, edge: ResizeEdge, dxDp: Float, dyDp: Float) {
        val ix = windows.indexOfFirst { it.id == id }
        if (ix < 0) return
        val cur = windows[ix]
        val minW = 300f
        val minH = 220f
        val maxW = (desktopWidthDp - 16f).coerceAtLeast(minW)
        val maxH = (desktopHeightDp - 84f).coerceAtLeast(minH)

        var x = cur.xDp
        var y = cur.yDp
        var w = cur.wDp
        var h = cur.hDp

        when (edge) {
            ResizeEdge.RIGHT -> {
                w = (w + dxDp).coerceIn(minW, maxW - x.coerceAtLeast(0f))
            }
            ResizeEdge.BOTTOM -> {
                h = (h + dyDp).coerceIn(minH, maxH - y.coerceAtLeast(0f))
            }
            ResizeEdge.BOTTOM_RIGHT -> {
                w = (w + dxDp).coerceIn(minW, maxW - x.coerceAtLeast(0f))
                h = (h + dyDp).coerceIn(minH, maxH - y.coerceAtLeast(0f))
            }
            ResizeEdge.LEFT -> {
                val newW = (w - dxDp).coerceIn(minW, maxW)
                x += (w - newW)
                w = newW
            }
            ResizeEdge.TOP -> {
                val newH = (h - dyDp).coerceIn(minH, maxH)
                y = (y + (h - newH)).coerceAtLeast(0f)
                h = newH
            }
            ResizeEdge.TOP_LEFT -> {
                val newW = (w - dxDp).coerceIn(minW, maxW)
                x += (w - newW)
                w = newW
                val newH = (h - dyDp).coerceIn(minH, maxH)
                y = (y + (h - newH)).coerceAtLeast(0f)
                h = newH
            }
            ResizeEdge.TOP_RIGHT -> {
                w = (w + dxDp).coerceIn(minW, maxW - x.coerceAtLeast(0f))
                val newH = (h - dyDp).coerceIn(minH, maxH)
                y = (y + (h - newH)).coerceAtLeast(0f)
                h = newH
            }
            ResizeEdge.BOTTOM_LEFT -> {
                val newW = (w - dxDp).coerceIn(minW, maxW)
                x += (w - newW)
                w = newW
                h = (h + dyDp).coerceIn(minH, maxH - y.coerceAtLeast(0f))
            }
        }

        windows[ix] = cur.copy(
            xDp = x,
            yDp = y,
            wDp = w,
            hDp = h,
            snapZone = SnapZone.NONE,
            restoreX = x,
            restoreY = y,
            restoreW = w,
            restoreH = h,
            zIndex = ++topZ
        )
        focusedWindowId = id
    }

    fun toggleMaximize(id: String) {
        val ix = windows.indexOfFirst { it.id == id }
        if (ix < 0) return
        val cur = windows[ix]
        if (cur.snapZone == SnapZone.MAXIMIZED) {
            snapWindow(id, SnapZone.NONE)
        } else {
            snapWindow(id, SnapZone.MAXIMIZED)
        }
    }

    fun toggleCompleteFullscreen(id: String) {
        val ix = windows.indexOfFirst { it.id == id }
        if (ix < 0) return
        val cur = windows[ix]
        val enterFullscreen = !cur.isCompleteFullscreen
        for (i in windows.indices) {
            val w = windows[i]
            if (w.id == id) {
                windows[i] = w.copy(
                    isCompleteFullscreen = enterFullscreen,
                    isMinimized = false,
                    zIndex = ++topZ
                )
            } else if (w.workspace == cur.workspace && w.isCompleteFullscreen) {
                windows[i] = w.copy(isCompleteFullscreen = false)
            }
        }
        activeWorkspace = cur.workspace
        focusedWindowId = id
        showStartMenu = false
        showSystemTray = false
        showAltTab = false
        onSfxEvent?.invoke(if (enterFullscreen) XosSfxEvent.DEX_FULLSCREEN else XosSfxEvent.DEX_WINDOW_SNAP)
        save()
    }

    fun exitCompleteFullscreen() {
        var changed = false
        for (i in windows.indices) {
            if (windows[i].isCompleteFullscreen) {
                windows[i] = windows[i].copy(isCompleteFullscreen = false)
                changed = true
            }
        }
        if (changed) {
            onSfxEvent?.invoke(XosSfxEvent.DEX_WINDOW_SNAP)
            save()
        }
    }

    fun snapWindow(id: String, zone: SnapZone) {
        val ix = windows.indexOfFirst { it.id == id }
        if (ix < 0) return
        val cur = windows[ix]
        val availW = (desktopWidthDp - 16f).coerceAtLeast(320f)
        val availH = (desktopHeightDp - 88f).coerceAtLeast(240f)
        val rx = if (cur.snapZone == SnapZone.NONE) cur.xDp else cur.restoreX
        val ry = if (cur.snapZone == SnapZone.NONE) cur.yDp else cur.restoreY
        val rw = if (cur.snapZone == SnapZone.NONE) cur.wDp else cur.restoreW
        val rh = if (cur.snapZone == SnapZone.NONE) cur.hDp else cur.restoreH

        val next = when (zone) {
            SnapZone.NONE -> cur.copy(
                xDp = rx, yDp = ry, wDp = rw, hDp = rh,
                snapZone = SnapZone.NONE, zIndex = ++topZ
            )
            SnapZone.MAXIMIZED -> cur.copy(
                xDp = 8f, yDp = 6f, wDp = availW, hDp = availH,
                snapZone = SnapZone.MAXIMIZED,
                restoreX = rx, restoreY = ry, restoreW = rw, restoreH = rh, zIndex = ++topZ
            )
            SnapZone.LEFT_HALF -> cur.copy(
                xDp = 8f, yDp = 6f, wDp = (availW / 2f) - 4f, hDp = availH,
                snapZone = SnapZone.LEFT_HALF,
                restoreX = rx, restoreY = ry, restoreW = rw, restoreH = rh, zIndex = ++topZ
            )
            SnapZone.RIGHT_HALF -> cur.copy(
                xDp = 8f + (availW / 2f) + 4f, yDp = 6f, wDp = (availW / 2f) - 4f, hDp = availH,
                snapZone = SnapZone.RIGHT_HALF,
                restoreX = rx, restoreY = ry, restoreW = rw, restoreH = rh, zIndex = ++topZ
            )
            SnapZone.TOP_LEFT -> cur.copy(
                xDp = 8f, yDp = 6f, wDp = (availW / 2f) - 4f, hDp = (availH / 2f) - 4f,
                snapZone = SnapZone.TOP_LEFT,
                restoreX = rx, restoreY = ry, restoreW = rw, restoreH = rh, zIndex = ++topZ
            )
            SnapZone.TOP_RIGHT -> cur.copy(
                xDp = 8f + (availW / 2f) + 4f, yDp = 6f, wDp = (availW / 2f) - 4f, hDp = (availH / 2f) - 4f,
                snapZone = SnapZone.TOP_RIGHT,
                restoreX = rx, restoreY = ry, restoreW = rw, restoreH = rh, zIndex = ++topZ
            )
            SnapZone.BOTTOM_LEFT -> cur.copy(
                xDp = 8f, yDp = 6f + (availH / 2f) + 4f, wDp = (availW / 2f) - 4f, hDp = (availH / 2f) - 4f,
                snapZone = SnapZone.BOTTOM_LEFT,
                restoreX = rx, restoreY = ry, restoreW = rw, restoreH = rh, zIndex = ++topZ
            )
            SnapZone.BOTTOM_RIGHT -> cur.copy(
                xDp = 8f + (availW / 2f) + 4f, yDp = 6f + (availH / 2f) + 4f, wDp = (availW / 2f) - 4f, hDp = (availH / 2f) - 4f,
                snapZone = SnapZone.BOTTOM_RIGHT,
                restoreX = rx, restoreY = ry, restoreW = rw, restoreH = rh, zIndex = ++topZ
            )
        }
        windows[ix] = next.copy(isMinimized = false, isCompleteFullscreen = false)
        focusedWindowId = id
        onSfxEvent?.invoke(XosSfxEvent.DEX_WINDOW_SNAP)
        save()
    }

    fun switchWorkspace(idx: Int) {
        activeWorkspace = idx.coerceIn(0, 2)
        focusedWindowId = workspaceWindows(activeWorkspace)
            .filter { !it.isMinimized }
            .maxByOrNull { it.zIndex }
            ?.id
        save()
    }

    fun moveShortcut(id: String, col: Int, row: Int) {
        val ix = shortcuts.indexOfFirst { it.id == id }
        if (ix < 0) return
        shortcuts[ix] = shortcuts[ix].copy(col = col.coerceIn(0, 10), row = row.coerceIn(0, 5))
        save()
    }

    fun sortShortcutsAlphabetically() {
        val ws = activeWorkspace
        val wsList = shortcuts.filter { it.workspace == ws }.sortedBy { it.label.lowercase(Locale.getDefault()) }
        val others = shortcuts.filter { it.workspace != ws }
        shortcuts.clear()
        shortcuts.addAll(others)
        wsList.forEachIndexed { idx, sc ->
            shortcuts.add(sc.copy(col = idx / 5, row = idx % 5))
        }
        save()
    }

    fun cycleAltTab() {
        val openList = workspaceWindows(activeWorkspace).sortedByDescending { it.zIndex }
        if (openList.isEmpty()) return
        if (!showAltTab) {
            showAltTab = true
            altTabIndex = if (openList.size > 1) 1 else 0
        } else {
            altTabIndex = (altTabIndex + 1) % openList.size
        }
        openList.getOrNull(altTabIndex)?.let { focusWindow(it.id) }
    }

    fun save() {
        val prefs = sp ?: return
        val wa = JSONArray()
        windows.forEach { w ->
            wa.put(
                JSONObject()
                    .put("id", w.id)
                    .put("appId", w.appId)
                    .put("pkg", w.pkg)
                    .put("cls", w.cls)
                    .put("title", w.title)
                    .put("x", w.xDp.toDouble())
                    .put("y", w.yDp.toDouble())
                    .put("w", w.wDp.toDouble())
                    .put("h", w.hDp.toDouble())
                    .put("min", w.isMinimized)
                    .put("snap", w.snapZone.name)
                    .put("cfs", w.isCompleteFullscreen)
                    .put("z", w.zIndex)
                    .put("ws", w.workspace)
                    .put("rx", w.restoreX.toDouble())
                    .put("ry", w.restoreY.toDouble())
                    .put("rw", w.restoreW.toDouble())
                    .put("rh", w.restoreH.toDouble())
            )
        }
        val sa = JSONArray()
        shortcuts.forEach { s ->
            sa.put(
                JSONObject()
                    .put("id", s.id)
                    .put("appId", s.appId)
                    .put("label", s.label)
                    .put("col", s.col)
                    .put("row", s.row)
                    .put("ws", s.workspace)
            )
        }
        prefs.edit()
            .putString("dex_windows", wa.toString())
            .putString("dex_shortcuts", sa.toString())
            .putInt("dex_ws", activeWorkspace)
            .putFloat("dex_scale", dexUiScale)
            .apply()
    }

    fun load() {
        val prefs = sp ?: return
        activeWorkspace = prefs.getInt("dex_ws", 0).coerceIn(0, 2)
        dexUiScale = prefs.getFloat("dex_scale", 0.78f).coerceIn(0.65f, 1.0f)
        runCatching {
            val wStr = prefs.getString("dex_windows", null)
            if (!wStr.isNullOrBlank()) {
                val wa = JSONArray(wStr)
                windows.clear()
                for (i in 0 until wa.length()) {
                    val o = wa.getJSONObject(i)
                    val z = o.getInt("z")
                    topZ = maxOf(topZ, z)
                    windows.add(
                        DeXWindowState(
                            id = o.getString("id"),
                            appId = o.getString("appId"),
                            pkg = o.getString("pkg"),
                            cls = o.getString("cls"),
                            title = o.getString("title"),
                            xDp = o.getDouble("x").toFloat(),
                            yDp = o.getDouble("y").toFloat(),
                            wDp = o.getDouble("w").toFloat(),
                            hDp = o.getDouble("h").toFloat(),
                            isMinimized = o.optBoolean("min", false),
                            snapZone = runCatching { SnapZone.valueOf(o.optString("snap", "NONE")) }.getOrDefault(SnapZone.NONE),
                            isCompleteFullscreen = o.optBoolean("cfs", false),
                            zIndex = z,
                            workspace = o.optInt("ws", 0),
                            restoreX = o.optDouble("rx", o.getDouble("x")).toFloat(),
                            restoreY = o.optDouble("ry", o.getDouble("y")).toFloat(),
                            restoreW = o.optDouble("rw", o.getDouble("w")).toFloat(),
                            restoreH = o.optDouble("rh", o.getDouble("h")).toFloat()
                        )
                    )
                }
            }
            val sStr = prefs.getString("dex_shortcuts", null)
            if (!sStr.isNullOrBlank()) {
                val sa = JSONArray(sStr)
                shortcuts.clear()
                for (i in 0 until sa.length()) {
                    val o = sa.getJSONObject(i)
                    shortcuts.add(
                        DeXShortcut(
                            id = o.getString("id"),
                            appId = o.getString("appId"),
                            label = o.getString("label"),
                            col = o.getInt("col"),
                            row = o.getInt("row"),
                            workspace = o.optInt("ws", 0)
                        )
                    )
                }
            }
        }
    }
}

fun launchExternalAppInFreeformBounds(ctx: Context, app: AppEntry, boundsDp: Rect) {
    val launchIntent = ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
    } ?: return
    val opts = ActivityOptions.makeBasic()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        opts.setLaunchBounds(boundsDp)
    }
    runCatching {
        ctx.startActivity(launchIntent, opts.toBundle())
    }.onFailure {
        runCatching { ctx.startActivity(launchIntent) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun XosDesktopModeScreen(
    ui: Ui,
    homeWall: Bitmap?,
    blurredWall: Bitmap?,
    dexManager: DeXWindowManager,
    panel: PanelController,
    scope: CoroutineScope,
    xArenaEngine: XosXArenaEngine,
    onExitToMobile: () -> Unit,
    onWallChanged: () -> Unit
) {
    val ctx = ui.act
    val appsList = remember(ui.apps) { ui.apps.values.sortedBy { it.label.lowercase(Locale.getDefault()) } }
    LaunchedEffect(appsList) {
        dexManager.seedDefaultShortcuts(appsList)
    }
    LaunchedEffect(ctx) {
        XosSfxEngine.initOnce(ctx)
    }
    DisposableEffect(dexManager, ctx) {
        dexManager.onSfxEvent = { ev -> XosSfxEngine.play(ev, ctx) }
        onDispose { dexManager.onSfxEvent = null }
    }

    val notifs by NotifStore.items.collectAsState()
    val nowTick by rememberTick(15000)
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, dexManager.dexUiScale) {
        Density(
            density = baseDensity.density * dexManager.dexUiScale,
            fontScale = baseDensity.fontScale * dexManager.dexUiScale
        )
    }

    var desktopContextPos by remember { mutableStateOf<Offset?>(null) }
    var desktopContextShortcut by remember { mutableStateOf<DeXShortcut?>(null) }
    var activeSnapPreview by remember { mutableStateOf<SnapZone?>(null) }

    val visibleWindows = dexManager.workspaceWindows(dexManager.activeWorkspace)
        .filter { !it.isMinimized }
        .sortedBy { it.zIndex }
    val fullscreenWin = visibleWindows.firstOrNull { it.isCompleteFullscreen }

    if (fullscreenWin != null) {
        BackHandler { dexManager.exitCompleteFullscreen() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F1A))
            .onPreviewKeyEvent { keyEv ->
                if (keyEv.type == KeyEventType.KeyDown) {
                    when {
                        keyEv.key == Key.Tab && keyEv.isAltPressed -> {
                            dexManager.cycleAltTab()
                            true
                        }
                        keyEv.key == Key.Spacebar && (keyEv.isCtrlPressed || keyEv.isMetaPressed) -> {
                            dexManager.showStartMenu = !dexManager.showStartMenu
                            true
                        }
                        keyEv.key == Key.Escape -> {
                            when {
                                fullscreenWin != null -> dexManager.exitCompleteFullscreen()
                                dexManager.showAltTab -> dexManager.showAltTab = false
                                dexManager.showStartMenu -> dexManager.showStartMenu = false
                                dexManager.showSystemTray -> dexManager.showSystemTray = false
                                desktopContextPos != null -> desktopContextPos = null
                                else -> return@onPreviewKeyEvent false
                            }
                            true
                        }
                        (keyEv.key == Key.F4 && keyEv.isAltPressed) || (keyEv.key == Key.W && keyEv.isCtrlPressed) -> {
                            dexManager.focusedWindowId?.let { dexManager.closeWindow(it) }
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .testTag("xos_dex_desktop_root")
    ) {
        // 1. Desktop Wallpaper Layer (always at native display size)
        if (homeWall != null) {
            Image(
                bitmap = homeWall.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x420A101D),
                            Color(0x280D1526),
                            Color(0x5A070B14)
                        )
                    )
                )
        )

        CompositionLocalProvider(LocalDensity provides scaledDensity) {
            val density = LocalDensity.current
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val totalWDp = maxWidth.value
                val totalHDp = maxHeight.value

                LaunchedEffect(totalWDp, totalHDp) {
                    dexManager.setViewport(totalWDp, (totalHDp - 38f).coerceAtLeast(240f))
                }

                if (fullscreenWin != null) {
                    var showExitHint by remember(fullscreenWin.id) { mutableStateOf(true) }
                    LaunchedEffect(fullscreenWin.id) {
                        showExitHint = true
                        delay(2500L)
                        showExitHint = false
                    }
                    var swipeAccumDp by remember { mutableFloatStateOf(0f) }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0F1A))
                            .testTag("dex_complete_fullscreen_${fullscreenWin.cls}")
                    ) {
                        DeXWindowContent(
                            win = fullscreenWin,
                            ui = ui,
                            homeWall = homeWall,
                            blurredWall = blurredWall,
                            xArenaEngine = xArenaEngine,
                            dexManager = dexManager,
                            onWallChanged = onWallChanged,
                            onLaunchExternalFreeform = { app ->
                                val bounds = with(density) {
                                    Rect(0, 0, totalWDp.dp.roundToPx(), totalHDp.dp.roundToPx())
                                }
                                launchExternalAppInFreeformBounds(ctx, app, bounds)
                            },
                            onClose = { dexManager.exitCompleteFullscreen() }
                        )

                        // Top-edge swipe-down gesture zone + discreet exit hint pill
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(42.dp)
                                .pointerInput(fullscreenWin.id) {
                                    detectDragGestures(
                                        onDragStart = { swipeAccumDp = 0f },
                                        onDrag = { ch, d ->
                                            ch.consume()
                                            swipeAccumDp += with(density) { d.y.toDp().value }
                                            if (swipeAccumDp >= 26f) {
                                                dexManager.exitCompleteFullscreen()
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(width = 48.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.45f))
                                    .clickable { showExitHint = !showExitHint }
                            )
                        }

                        AnimatedVisibility(
                            visible = showExitHint,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 18.dp)
                                .zIndex(50f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xD80A1428))
                                    .border(1.dp, Color(0xFF5CA8FF).copy(alpha = 0.45f), CircleShape)
                                    .clickable { dexManager.exitCompleteFullscreen() }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.FullscreenExit, null, tint = Color(0xFF5CA8FF), modifier = Modifier.size(16.dp))
                                Text(
                                    "Swipe down or press Esc to exit",
                                    color = Color(0xFFE6F0FF),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // 2. Top DeX Menu & Workspace Strip
            DeXTopStatusBar(
                dexManager = dexManager,
                nowTick = nowTick,
                notifCount = notifs.size,
                batteryPct = remember(nowTick) {
                    ctx.getSystemService(BatteryManager::class.java)
                        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 92
                },
                onOpenNotifications = {
                    panel.begin(PanelSide.Notifications)
                    scope.launch { panel.settle(true) }
                },
                onOpenControlCenter = {
                    panel.begin(PanelSide.ControlCenter)
                    scope.launch { panel.settle(true) }
                },
                onSwitchBarStyle = {
                    ui.cfg.dexBarStyle.set(1 - ui.cfg.dexBarStyle.v)
                },
                onExitDeX = onExitToMobile
            )

            // 3. Interactive Desktop Canvas (Shortcuts + Floating Windows + Context Menus + Flyouts)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                                    desktopContextShortcut = null
                                    desktopContextPos = ev.changes.firstOrNull()?.position ?: Offset(200f, 200f)
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                dexManager.selectedShortcutIds.clear()
                                dexManager.showStartMenu = false
                                dexManager.showSystemTray = false
                                dexManager.showAltTab = false
                            },
                            onLongPress = { pos ->
                                desktopContextShortcut = null
                                desktopContextPos = pos
                            }
                        )
                    }
            ) {
                // 3a. Desktop Shortcuts Grid
                val wsShortcuts = dexManager.shortcuts.filter { it.workspace == dexManager.activeWorkspace }
                val dexIconDp = ui.cfg.dexIconSizeDp.v.coerceIn(36, 72)
                val cellWDp = (dexIconDp + 38).coerceAtLeast(92).toFloat()
                val cellHDp = (dexIconDp + 44).coerceAtLeast(96).toFloat()
                val shortcutWidthDp = (dexIconDp + 24).coerceAtLeast(84).dp
                wsShortcuts.forEach { sc ->
                    val app = ui.apps[sc.appId]
                    if (app != null && !ui.cfg.isEntryHidden(app)) {
                        key(sc.id) {
                            var dragOffset by remember { mutableStateOf(Offset.Zero) }
                            val selected = sc.id in dexManager.selectedShortcutIds
                            Column(
                                modifier = Modifier
                                    .offset(
                                        x = (16f + sc.col * cellWDp).dp,
                                        y = (14f + sc.row * cellHDp).dp
                                    )
                                    .offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) }
                                    .width(shortcutWidthDp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) Color(0xFF0A84FF).copy(alpha = 0.34f)
                                        else Color.Transparent
                                    )
                                    .border(
                                        width = if (selected) 1.dp else 0.dp,
                                        color = if (selected) Color(0xFF38BDF8) else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .pointerInput(sc.id) {
                                        detectDragGestures(
                                            onDragEnd = {
                                                val cwPx = with(density) { cellWDp.dp.toPx() }
                                                val chPx = with(density) { cellHDp.dp.toPx() }
                                                val dCol = (dragOffset.x / cwPx).roundToInt()
                                                val dRow = (dragOffset.y / chPx).roundToInt()
                                                dexManager.moveShortcut(sc.id, sc.col + dCol, sc.row + dRow)
                                                dragOffset = Offset.Zero
                                            },
                                            onDragCancel = { dragOffset = Offset.Zero }
                                        ) { ch, d ->
                                            ch.consume()
                                            dragOffset += d
                                        }
                                    }
                                    .combinedClickable(
                                        onClick = {
                                            dexManager.selectedShortcutIds.clear()
                                            dexManager.selectedShortcutIds.add(sc.id)
                                            dexManager.openAppWindow(app)
                                        },
                                        onLongClick = {
                                            desktopContextShortcut = sc
                                            desktopContextPos = with(density) {
                                                Offset((28f + sc.col * cellWDp).dp.toPx(), (40f + sc.row * cellHDp).dp.toPx())
                                            }
                                        }
                                    )
                                    .padding(6.dp)
                                    .testTag("dex_shortcut_${app.cls}"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppGlyph(app, ui, dexIconDp.dp)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = sc.label,
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis,
                                    style = LabelShadow
                                )
                            }
                        }
                    }
                }

                // 3b. Live Snap Preview Overlay when dragging window to screen edge
                activeSnapPreview?.let { zone ->
                    val availW = (totalWDp - 16f).coerceAtLeast(320f)
                    val availH = (totalHDp - 126f).coerceAtLeast(240f)
                    val (px, py, pw, ph) = when (zone) {
                        SnapZone.LEFT_HALF -> listOf(8f, 6f, availW / 2f - 4f, availH)
                        SnapZone.RIGHT_HALF -> listOf(8f + availW / 2f + 4f, 6f, availW / 2f - 4f, availH)
                        SnapZone.MAXIMIZED -> listOf(8f, 6f, availW, availH)
                        else -> listOf(8f, 6f, availW / 2f, availH)
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = px.dp, y = py.dp)
                            .size(pw.dp, ph.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0x3838BDF8))
                            .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(20.dp))
                            .zIndex(998f)
                    )
                }

                // 3c. Active Floating & Snapped Application Windows (Z-ordered)
                visibleWindows.forEach { win ->
                    key(win.id) {
                        val isFocused = dexManager.focusedWindowId == win.id
                        DeXFloatingWindowFrame(
                            win = win,
                            isFocused = isFocused,
                            ui = ui,
                            homeWall = homeWall,
                            blurredWall = blurredWall,
                            xArenaEngine = xArenaEngine,
                            dexManager = dexManager,
                            onSnapPreview = { activeSnapPreview = it },
                            onWallChanged = onWallChanged,
                            onLaunchExternalFreeform = { app ->
                                val bounds = with(density) {
                                    Rect(
                                        win.xDp.dp.roundToPx(),
                                        (win.yDp + 44f).dp.roundToPx(),
                                        (win.xDp + win.wDp).dp.roundToPx(),
                                        (win.yDp + win.hDp).dp.roundToPx()
                                    )
                                }
                                launchExternalAppInFreeformBounds(ctx, app, bounds)
                            }
                        )
                    }
                }

                // 3d. Desktop & Shortcut Context Menu
                desktopContextPos?.let { pos ->
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(pos.x.roundToInt().coerceIn(8, 600), pos.y.roundToInt().coerceIn(8, 400)) }
                            .zIndex(1000f)
                    ) {
                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = {
                                desktopContextPos = null
                                desktopContextShortcut = null
                            }
                        ) {
                            desktopContextShortcut?.let { sc ->
                                val app = ui.apps[sc.appId]
                                DropdownMenuItem(
                                    text = { Text("Open ${sc.label}") },
                                    onClick = {
                                        app?.let { dexManager.openAppWindow(it) }
                                        desktopContextPos = null
                                        desktopContextShortcut = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Remove Shortcut") },
                                    onClick = {
                                        dexManager.shortcuts.removeAll { it.id == sc.id }
                                        dexManager.save()
                                        desktopContextPos = null
                                        desktopContextShortcut = null
                                    }
                                )
                                HorizontalDivider()
                            }
                            DropdownMenuItem(
                                text = { Text("Sort Desktop Icons A–Z") },
                                leadingIcon = { Icon(Icons.Rounded.SortByAlpha, null) },
                                onClick = {
                                    dexManager.sortShortcutsAlphabetically()
                                    desktopContextPos = null
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (ui.cfg.dexBarStyle.v == 0) "Switch to Windows Taskbar" else "Switch to macOS Liquid Dock") },
                                leadingIcon = { Icon(Icons.Rounded.Dock, null) },
                                onClick = {
                                    ui.cfg.dexBarStyle.set(1 - ui.cfg.dexBarStyle.v)
                                    desktopContextPos = null
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Desktop & Wallpaper Settings") },
                                leadingIcon = { Icon(Icons.Rounded.Wallpaper, null) },
                                onClick = {
                                    ui.apps.values.firstOrNull { isOwn(it.pkg) && it.cls == "settings" }?.let {
                                        dexManager.openAppWindow(it)
                                    }
                                    desktopContextPos = null
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Exit VoidUI DeX to Mobile") },
                                leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, null) },
                                onClick = {
                                    desktopContextPos = null
                                    onExitToMobile()
                                }
                            )
                        }
                    }
                }

                // 3e. Start / App Launcher Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = dexManager.showStartMenu,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp, bottom = 12.dp)
                        .zIndex(1100f)
                ) {
                    DeXStartLauncherCard(
                        apps = appsList.filter { !ui.cfg.isEntryHidden(it) },
                        ui = ui,
                        dexManager = dexManager,
                        onClose = { dexManager.showStartMenu = false }
                    )
                }

                // 3f. Expandable Windows-Style System Tray & Quick Controls Flyout
                androidx.compose.animation.AnimatedVisibility(
                    visible = dexManager.showSystemTray,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp)
                        .zIndex(1100f)
                ) {
                    DeXSystemTrayFlyout(
                        ui = ui,
                        dexManager = dexManager,
                        onOpenControlCenter = {
                            dexManager.showSystemTray = false
                            panel.begin(PanelSide.ControlCenter)
                            scope.launch { panel.settle(true) }
                        },
                        onOpenSettings = {
                            dexManager.showSystemTray = false
                            ui.apps.values.firstOrNull { isOwn(it.pkg) && it.cls == "settings" }?.let {
                                dexManager.openAppWindow(it)
                            }
                        }
                    )
                }

                // 3g. Alt+Tab Window Switcher Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = dexManager.showAltTab && dexManager.workspaceWindows(dexManager.activeWorkspace).isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center).zIndex(1200f)
                ) {
                    val wsWins = dexManager.workspaceWindows(dexManager.activeWorkspace).sortedByDescending { it.zIndex }
                    Row(
                        modifier = Modifier
                            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(24.dp))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        wsWins.forEachIndexed { idx, w ->
                            val active = idx == dexManager.altTabIndex
                            val app = ui.apps[w.appId]
                            Column(
                                modifier = Modifier
                                    .width(96.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (active) Color(0xFF0A84FF).copy(0.38f) else Color.White.copy(0.08f))
                                    .border(1.5.dp, if (active) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(16.dp))
                                    .clickable {
                                        dexManager.focusWindow(w.id)
                                        dexManager.showAltTab = false
                                    }
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (app != null) AppGlyph(app, ui, 44.dp) else Icon(Icons.Rounded.DesktopWindows, null, tint = Color.White, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(w.title, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 4. Bottom Workspace Bar (macOS Liquid Dock OR Windows-Style Taskbar)
            if (ui.cfg.dexBarStyle.v == 0) {
                DeXMacOsLiquidDock(
                    ui = ui,
                    apps = appsList,
                    dexManager = dexManager,
                    onToggleBarStyle = { ui.cfg.dexBarStyle.set(1) }
                )
            } else {
                DeXWindowsTaskbar(
                    ui = ui,
                    apps = appsList,
                    dexManager = dexManager,
                    nowTick = nowTick,
                    notifCount = notifs.size
                )
            }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeXTopStatusBar(
    dexManager: DeXWindowManager,
    nowTick: Long,
    notifCount: Int,
    batteryPct: Int,
    onOpenNotifications: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onSwitchBarStyle: () -> Unit,
    onExitDeX: () -> Unit
) {
    val focusedWin = dexManager.windows.firstOrNull { it.id == dexManager.focusedWindowId && !it.isMinimized }
    val activeTitle = focusedWin?.title ?: "Finder"
    val compactPortrait = dexManager.desktopWidthDp < 560f
    val timeText = remember(nowTick, compactPortrait) {
        SimpleDateFormat(if (compactPortrait) "h:mm" else "EEE MMM d  h:mm a", Locale.getDefault()).format(Date(nowTick))
    }
    var windowMenuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(0.dp))
            .background(Color(0x52090E18))
            .padding(horizontal = if (compactPortrait) 8.dp else 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: macOS-style System Menu + Focused App Menu + Window Quick Menu + Spaces D1..D3
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactPortrait) 6.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(0.12f))
                    .clickable { dexManager.showStartMenu = !dexManager.showStartMenu }
                    .padding(horizontal = if (compactPortrait) 7.dp else 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.LaptopMac, contentDescription = "VoidUI DeX Menu", tint = Color.White, modifier = Modifier.size(14.dp))
                Text(if (compactPortrait) "DeX" else "VoidUI", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }

            Text(
                activeTitle,
                color = Color.White,
                fontSize = if (compactPortrait) 11.5.sp else 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = if (compactPortrait) 78.dp else 150.dp)
            )

            if (focusedWin != null) {
                Box {
                    Text(
                        "Window",
                        color = Color.White.copy(0.84f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { windowMenuOpen = true }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    DropdownMenu(expanded = windowMenuOpen, onDismissRequest = { windowMenuOpen = false }) {
                        DropdownMenuItem(text = { Text("Tile Left") }, onClick = { dexManager.snapWindow(focusedWin.id, SnapZone.LEFT_HALF); windowMenuOpen = false })
                        DropdownMenuItem(text = { Text("Tile Right") }, onClick = { dexManager.snapWindow(focusedWin.id, SnapZone.RIGHT_HALF); windowMenuOpen = false })
                        DropdownMenuItem(text = { Text("Zoom / Maximize") }, onClick = { dexManager.toggleMaximize(focusedWin.id); windowMenuOpen = false })
                        DropdownMenuItem(text = { Text("Enter Fullscreen") }, onClick = { dexManager.toggleCompleteFullscreen(focusedWin.id); windowMenuOpen = false })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Minimize") }, onClick = { dexManager.minimizeWindow(focusedWin.id); windowMenuOpen = false })
                        DropdownMenuItem(text = { Text("Close Window") }, onClick = { dexManager.closeWindow(focusedWin.id); windowMenuOpen = false })
                    }
                }
            }

            // macOS Spaces (D1 / D2 / D3)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(0.10f))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                for (ws in 0..2) {
                    val sel = dexManager.activeWorkspace == ws
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) Color.White.copy(0.26f) else Color.Transparent)
                            .clickable { dexManager.switchWorkspace(ws) }
                            .padding(horizontal = if (compactPortrait) 5.dp else 7.dp, vertical = 2.dp)
                            .testTag("dex_workspace_$ws")
                    ) {
                        Text("D${ws + 1}", color = if (sel) Color.White else Color.White.copy(0.65f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Right: Scale Chip + Bar Style Switch + Exit DeX + Control Center + Clock
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compactPortrait) 4.dp else 8.dp)) {
            var scaleMenuOpen by remember { mutableStateOf(false) }
            Box {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(0.12f))
                        .clickable { scaleMenuOpen = true }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .testTag("dex_scale_chip")
                ) {
                    Text(
                        "${(dexManager.dexUiScale * 100).roundToInt()}%",
                        color = Color(0xFF7DD3FC),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                DropdownMenu(expanded = scaleMenuOpen, onDismissRequest = { scaleMenuOpen = false }) {
                    listOf(
                        0.70f to "70% (Ultra Dense)",
                        0.78f to "78% (Default DeX)",
                        0.85f to "85% (Balanced)",
                        1.00f to "100% (Native)"
                    ).forEach { (valScale, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                dexManager.setUiScale(valScale)
                                scaleMenuOpen = false
                            }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(0.12f))
                    .clickable { onSwitchBarStyle() }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("dex_switch_bar_style")
            ) {
                Icon(Icons.Rounded.Dock, contentDescription = "Switch Dock or Taskbar", tint = Color.White.copy(0.92f), modifier = Modifier.size(14.dp))
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x40FF5F56))
                    .clickable { onExitDeX() }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("dex_exit_to_mobile"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Rounded.PhoneAndroid, contentDescription = "Return to Phone Mode", tint = Color(0xFFFF8A80), modifier = Modifier.size(12.dp))
                if (!compactPortrait) {
                    Text("Mobile", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenNotifications() }
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Rounded.Notifications, contentDescription = "Notifications", tint = Color.White.copy(0.9f), modifier = Modifier.size(14.dp))
                if (notifCount > 0) {
                    Text("$notifCount", color = Color(0xFF7DD3FC), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenControlCenter() }
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!compactPortrait) {
                    Icon(Icons.Rounded.Wifi, contentDescription = "Wi-Fi", tint = Color.White.copy(0.92f), modifier = Modifier.size(14.dp))
                }
                Icon(Icons.Rounded.BatteryChargingFull, contentDescription = "Battery", tint = Color(0xFF34D399), modifier = Modifier.size(13.dp))
                Text("$batteryPct%", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                Text(timeText, color = Color.White.copy(0.92f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DeXFloatingWindowFrame(
    win: DeXWindowState,
    isFocused: Boolean,
    ui: Ui,
    homeWall: Bitmap?,
    blurredWall: Bitmap?,
    xArenaEngine: XosXArenaEngine,
    dexManager: DeXWindowManager,
    onSnapPreview: (SnapZone?) -> Unit,
    onWallChanged: () -> Unit,
    onLaunchExternalFreeform: (AppEntry) -> Unit
) {
    val density = LocalDensity.current
    var snapMenuOpen by remember { mutableStateOf(false) }

    val windowShape = RoundedCornerShape(20.dp)

    val osAccent = VoidOsStyleStore.current.primaryColor
    val borderColors = remember(isFocused, osAccent) {
        when {
            isFocused -> listOf(Color.White.copy(0.68f), osAccent.copy(0.46f))
            else -> listOf(Color.White.copy(0.32f), Color.White.copy(0.10f))
        }
    }

    Box(
        modifier = Modifier
            .offset(x = win.xDp.dp, y = win.yDp.dp)
            .size(win.wDp.dp, win.hDp.dp)
            .zIndex(win.zIndex.toFloat())
            .shadow(
                elevation = if (isFocused) 26.dp else 10.dp,
                shape = windowShape,
                ambientColor = Color.Black.copy(0.45f),
                spotColor = Color.Black.copy(0.55f)
            )
            .liquidGlass(Glass.XosFrosted, windowShape)
            .background(Color(if (isFocused) 0x560E1626 else 0x400A101B))
            .border(
                width = if (isFocused) 1.dp else 0.85.dp,
                brush = Brush.linearGradient(borderColors),
                shape = windowShape
            )
            .pointerInput(win.id) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Press && !isFocused) {
                            dexManager.focusWindow(win.id)
                        }
                    }
                }
            }
            .testTag("dex_window_${win.cls}")
    ) {
        Column(Modifier.fillMaxSize()) {
            // Translucent macOS Titlebar with LEFT traffic lights, CENTERED title, and RIGHT snap/fullscreen controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(if (isFocused) 0.16f else 0.08f),
                                Color.White.copy(0.03f)
                            )
                        )
                    )
                    .pointerInput(win.id) {
                        var accumX = 0f
                        var accumY = 0f
                        detectDragGestures(
                            onDragStart = {
                                dexManager.focusWindow(win.id)
                                accumX = 0f
                                accumY = 0f
                            },
                            onDrag = { ch, drag ->
                                ch.consume()
                                val dxDp = with(density) { drag.x.toDp().value }
                                val dyDp = with(density) { drag.y.toDp().value }
                                dexManager.moveWindow(win.id, dxDp, dyDp)
                                val updated = dexManager.windows.firstOrNull { it.id == win.id }
                                if (updated != null) {
                                    val zone = when {
                                        updated.yDp <= 4f && accumY < -10f -> SnapZone.MAXIMIZED
                                        updated.xDp <= 8f -> SnapZone.LEFT_HALF
                                        updated.xDp + updated.wDp >= dexManager.desktopWidthDp - 8f -> SnapZone.RIGHT_HALF
                                        else -> null
                                    }
                                    onSnapPreview(zone)
                                }
                                accumX += dxDp
                                accumY += dyDp
                            },
                            onDragEnd = {
                                val updated = dexManager.windows.firstOrNull { it.id == win.id }
                                if (updated != null) {
                                    when {
                                        updated.xDp <= 8f -> dexManager.snapWindow(win.id, SnapZone.LEFT_HALF)
                                        updated.xDp + updated.wDp >= dexManager.desktopWidthDp - 8f -> dexManager.snapWindow(win.id, SnapZone.RIGHT_HALF)
                                        updated.yDp <= 2f && accumY < -16f -> dexManager.snapWindow(win.id, SnapZone.MAXIMIZED)
                                        else -> dexManager.commitMove()
                                    }
                                }
                                onSnapPreview(null)
                            },
                            onDragCancel = { onSnapPreview(null) }
                        )
                    }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT: Authentic macOS Traffic Lights (Red Close, Yellow Minimize, Green Maximize/Zoom)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { dexManager.closeWindow(win.id) }
                            .testTag("dex_close_${win.cls}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (isFocused) Color(0xFFFF5F56) else Color.White.copy(0.26f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isFocused) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFF4C0002), modifier = Modifier.size(9.dp))
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { dexManager.minimizeWindow(win.id) }
                            .testTag("dex_min_${win.cls}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (isFocused) Color(0xFFFFBD2E) else Color.White.copy(0.26f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isFocused) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Minimize", tint = Color(0xFF5A3E00), modifier = Modifier.size(9.dp))
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { dexManager.toggleMaximize(win.id) }
                            .testTag("dex_max_${win.cls}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (isFocused) Color(0xFF28C940) else Color.White.copy(0.26f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isFocused) {
                                Icon(Icons.Rounded.CropSquare, contentDescription = "Maximize", tint = Color(0xFF004D0F), modifier = Modifier.size(8.dp))
                            }
                        }
                    }
                }

                // CENTER: App Glyph + Window Title
                Row(
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    ui.apps[win.appId]?.let { app ->
                        AppGlyph(app, ui, 18.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        win.title,
                        color = if (isFocused) Color.White else Color.White.copy(0.72f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // RIGHT: Snap Tiling Menu & Immersive Complete Fullscreen
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(0.12f))
                                .clickable { snapMenuOpen = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ViewQuilt, contentDescription = "Snap Window", tint = Color.White.copy(0.90f), modifier = Modifier.size(13.dp))
                        }
                        DropdownMenu(expanded = snapMenuOpen, onDismissRequest = { snapMenuOpen = false }) {
                            DropdownMenuItem(text = { Text("Tile Left Half") }, onClick = { dexManager.snapWindow(win.id, SnapZone.LEFT_HALF); snapMenuOpen = false })
                            DropdownMenuItem(text = { Text("Tile Right Half") }, onClick = { dexManager.snapWindow(win.id, SnapZone.RIGHT_HALF); snapMenuOpen = false })
                            DropdownMenuItem(text = { Text("Snap Top-Left") }, onClick = { dexManager.snapWindow(win.id, SnapZone.TOP_LEFT); snapMenuOpen = false })
                            DropdownMenuItem(text = { Text("Snap Top-Right") }, onClick = { dexManager.snapWindow(win.id, SnapZone.TOP_RIGHT); snapMenuOpen = false })
                            DropdownMenuItem(text = { Text("Snap Bottom-Left") }, onClick = { dexManager.snapWindow(win.id, SnapZone.BOTTOM_LEFT); snapMenuOpen = false })
                            DropdownMenuItem(text = { Text("Snap Bottom-Right") }, onClick = { dexManager.snapWindow(win.id, SnapZone.BOTTOM_RIGHT); snapMenuOpen = false })
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Fullscreen, null) },
                                text = { Text("Complete Fullscreen") },
                                onClick = { dexManager.toggleCompleteFullscreen(win.id); snapMenuOpen = false }
                            )
                            DropdownMenuItem(text = { Text("Restore Float") }, onClick = { dexManager.snapWindow(win.id, SnapZone.NONE); snapMenuOpen = false })
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A84FF).copy(0.75f))
                            .clickable { dexManager.toggleCompleteFullscreen(win.id) }
                            .testTag("dex_full_${win.cls}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Complete Fullscreen", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(0.12f))

            // Window Body: Live Embedded Built-in App or External Android Freeform Host
            Box(Modifier.weight(1f).fillMaxWidth()) {
                DeXWindowContent(
                    win = win,
                    ui = ui,
                    homeWall = homeWall,
                    blurredWall = blurredWall,
                    xArenaEngine = xArenaEngine,
                    dexManager = dexManager,
                    onWallChanged = onWallChanged,
                    onLaunchExternalFreeform = onLaunchExternalFreeform,
                    onClose = { dexManager.closeWindow(win.id) }
                )
            }
        }

        // Right edge resize strip
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(12.dp)
                .fillMaxHeight()
                .pointerInput(win.id) {
                    detectDragGestures { ch, d ->
                        ch.consume()
                        dexManager.resizeWindow(
                            win.id,
                            ResizeEdge.RIGHT,
                            with(density) { d.x.toDp().value },
                            0f
                        )
                    }
                }
        )
        // Bottom edge resize strip
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .height(12.dp)
                .fillMaxWidth()
                .pointerInput(win.id) {
                    detectDragGestures { ch, d ->
                        ch.consume()
                        dexManager.resizeWindow(
                            win.id,
                            ResizeEdge.BOTTOM,
                            0f,
                            with(density) { d.y.toDp().value }
                        )
                    }
                }
        )
        // Bottom-right corner resize handle
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(22.dp)
                .pointerInput(win.id) {
                    detectDragGestures { ch, d ->
                        ch.consume()
                        dexManager.resizeWindow(
                            win.id,
                            ResizeEdge.BOTTOM_RIGHT,
                            with(density) { d.x.toDp().value },
                            with(density) { d.y.toDp().value }
                        )
                    }
                },
            contentAlignment = Alignment.BottomEnd
        ) {
            Box(
                modifier = Modifier
                    .padding(4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF38BDF8).copy(0.75f))
            )
        }
    }
}

@Composable
private fun DeXWindowContent(
    win: DeXWindowState,
    ui: Ui,
    homeWall: Bitmap?,
    blurredWall: Bitmap?,
    xArenaEngine: XosXArenaEngine,
    dexManager: DeXWindowManager,
    onWallChanged: () -> Unit,
    onLaunchExternalFreeform: (AppEntry) -> Unit,
    onClose: () -> Unit
) {
    if (isOwn(win.pkg)) {
        when (win.cls) {
            "calc" -> XosCalculatorApp(onClose)
            "notes" -> XosRemindersApp(onClose)
            "dialer" -> XosDialerApp(onClose)
            "contacts" -> XosContactsApp(onClose)
            "clock" -> XosClockApp(onClose)
            "compass" -> XosCompassApp(onClose)
            "weather" -> XosWeatherApp(onClose)
            "files" -> XosFileManagerApp(onClose)
            "recorder" -> XosVoiceRecorderApp(onClose)
            "gallery" -> XosGalleryApp(onClose)
            "settings" -> SettingsScreen(
                ui = ui,
                homeWall = homeWall?.asImageBitmap(),
                blurredWall = blurredWall?.asImageBitmap(),
                onBack = onClose,
                onWallChanged = onWallChanged
            )
            "xarena" -> XArenaEsportsScreen(
                xArenaEngine = xArenaEngine,
                installedApps = ui.apps.values.toList(),
                onLaunchGame = { pkg -> ui.apps.values.firstOrNull { it.pkg == pkg }?.let { dexManager.openAppWindow(it) } },
                onOpenXBoost = { Toast.makeText(ui.act, "XBoost active in Desktop Window", Toast.LENGTH_SHORT).show() },
                onExitEsports = onClose
            )
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(win.title, color = Color.White, fontSize = 18.sp)
            }
        }
    } else {
        val app = ui.apps[win.appId]
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x360C121E))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (app != null) {
                AppGlyph(app, ui, 76.dp)
            }
            Spacer(Modifier.height(14.dp))
            Text(win.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(win.pkg, color = Color.White.copy(0.55f), fontSize = 12.sp)
            Spacer(Modifier.height(18.dp))
            Text(
                "Android apps run in OEM Freeform Multi-Window bounds when supported by your device firmware.",
                color = Color.White.copy(0.75f),
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0A84FF))
                        .clickable { if (app != null) onLaunchExternalFreeform(app) }
                        .padding(horizontal = 18.dp, vertical = 11.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.OpenInNew, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Launch Freeform Window", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeXMacOsLiquidDock(
    ui: Ui,
    apps: List<AppEntry>,
    dexManager: DeXWindowManager,
    onToggleBarStyle: () -> Unit
) {
    val wsWins = dexManager.workspaceWindows(dexManager.activeWorkspace)
    val pinnedCls = listOf("files", "settings", "notes", "calc", "gallery", "weather")
    val pinnedApps = remember(apps) {
        pinnedCls.mapNotNull { cls -> apps.firstOrNull { isOwn(it.pkg) && it.cls == cls } }
    }
    val compactPortrait = dexManager.desktopWidthDp < 560f
    val configuredDexDp = ui.cfg.dexIconSizeDp.v.coerceIn(36, 72)
    val iconSize = if (compactPortrait) (configuredDexDp - 14).coerceIn(30, 54).dp else configuredDexDp.dp

    val dockBorderBrush = remember {
        Brush.verticalGradient(listOf(Color.White.copy(0.34f), Color.White.copy(0.16f)))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .liquidGlass(Glass.IosDock, RoundedCornerShape(26.dp))
                .border(0.85.dp, dockBorderBrush, RoundedCornerShape(26.dp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = if (compactPortrait) 10.dp else 14.dp, vertical = 7.dp)
                .testTag("dex_macos_dock"),
            horizontalArrangement = Arrangement.spacedBy(if (compactPortrait) 7.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App Launcher button
            DeXDockIconButton(
                label = "Apps",
                active = dexManager.showStartMenu,
                onClick = { dexManager.showStartMenu = !dexManager.showStartMenu }
            ) {
                Box(
                    Modifier.size(iconSize).clip(RoundedCornerShape(11.dp)).background(Color(0xFF0A84FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Apps, "All Apps", tint = Color.White, modifier = Modifier.size(if (compactPortrait) 19.dp else 24.dp))
                }
            }

            // Pinned desktop dock apps
            pinnedApps.forEach { app ->
                val runningWin = wsWins.firstOrNull { it.appId == app.id }
                DeXDockIconButton(
                    label = app.label,
                    active = runningWin != null,
                    focused = runningWin?.id == dexManager.focusedWindowId && runningWin?.isMinimized == false,
                    onClick = {
                        if (runningWin != null) dexManager.focusWindow(runningWin.id)
                        else dexManager.openAppWindow(app)
                    }
                ) {
                    AppGlyph(app, ui, iconSize)
                }
            }

            // Extra open non-pinned windows
            wsWins.filter { w -> pinnedApps.none { it.id == w.appId } }.forEach { w ->
                val app = ui.apps[w.appId]
                DeXDockIconButton(
                    label = w.title,
                    active = true,
                    focused = w.id == dexManager.focusedWindowId && !w.isMinimized,
                    onClick = { dexManager.focusWindow(w.id) }
                ) {
                    if (app != null) AppGlyph(app, ui, iconSize)
                    else Icon(Icons.Rounded.DesktopWindows, null, tint = Color.White, modifier = Modifier.size(iconSize - 4.dp))
                }
            }

            // Divider + Bar Style Switcher
            Box(Modifier.width(1.dp).height(26.dp).background(Color.White.copy(0.25f)))
            DeXDockIconButton(
                label = "Taskbar",
                active = false,
                onClick = onToggleBarStyle
            ) {
                Box(
                    Modifier.size(iconSize).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.LaptopMac, "Switch to Taskbar", tint = Color.White, modifier = Modifier.size(if (compactPortrait) 18.dp else 22.dp))
                }
            }
        }
    }
}

@Composable
private fun DeXDockIconButton(
    label: String,
    active: Boolean,
    focused: Boolean = false,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    var hovered by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (hovered) 1.22f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "dock_mag"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        when (ev.type) {
                            PointerEventType.Enter -> hovered = true
                            PointerEventType.Exit -> hovered = false
                            else -> {}
                        }
                    }
                }
            }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
    ) {
        iconContent()
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(width = if (focused) 12.dp else 5.dp, height = 4.dp)
                .clip(CircleShape)
                .background(
                    when {
                        focused -> VoidOsStyleStore.current.primaryColor
                        active -> Color.White.copy(0.82f)
                        else -> Color.Transparent
                    }
                )
        )
    }
}

@Composable
private fun DeXWindowsTaskbar(
    ui: Ui,
    apps: List<AppEntry>,
    dexManager: DeXWindowManager,
    nowTick: Long,
    notifCount: Int
) {
    val wsWins = dexManager.workspaceWindows(dexManager.activeWorkspace)
    val timeStr = remember(nowTick) { SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nowTick)) }
    val dateStr = remember(nowTick) { SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(nowTick)) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(Color(0xCC0D131F))
            .border(0.6.dp, Color.White.copy(0.18f))
            .padding(horizontal = 12.dp)
            .testTag("dex_windows_taskbar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Start Button + Scrollable Running/Pinned Window Pills
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (dexManager.showStartMenu) Color(0xFF0A84FF) else Color.White.copy(0.12f))
                    .clickable { dexManager.showStartMenu = !dexManager.showStartMenu }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("dex_start_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Apps, "Start", tint = Color.White, modifier = Modifier.size(18.dp))
                Text("Start", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }

            // Running & Pinned Taskbar Buttons
            wsWins.forEach { win ->
                val focused = win.id == dexManager.focusedWindowId && !win.isMinimized
                val app = ui.apps[win.appId]
                Row(
                    modifier = Modifier
                        .widthIn(max = 148.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (focused) Color(0xFF0A84FF).copy(0.32f) else Color.White.copy(0.09f))
                        .border(1.dp, if (focused) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable {
                            if (focused) dexManager.minimizeWindow(win.id)
                            else dexManager.focusWindow(win.id)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (app != null) AppGlyph(app, ui, 22.dp)
                    Text(win.title, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Right: Expandable System Tray + Notifications + Date/Time
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (dexManager.showSystemTray) Color(0xFF0A84FF).copy(0.28f) else Color.White.copy(0.08f))
                .clickable { dexManager.showSystemTray = !dexManager.showSystemTray }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("dex_system_tray_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color.White.copy(0.75f), modifier = Modifier.size(16.dp))
            Icon(Icons.Rounded.Wifi, null, tint = Color.White, modifier = Modifier.size(15.dp))
            Icon(Icons.Rounded.VolumeUp, null, tint = Color.White, modifier = Modifier.size(15.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(timeStr, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(dateStr, color = Color.White.copy(0.72f), fontSize = 9.5.sp)
            }
            if (notifCount > 0) {
                Box(
                    Modifier.size(18.dp).clip(CircleShape).background(Color(0xFF38BDF8)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$notifCount", color = Color(0xFF0A0F1A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DeXStartLauncherCard(
    apps: List<AppEntry>,
    ui: Ui,
    dexManager: DeXWindowManager,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .widthIn(min = 320.dp, max = 520.dp)
            .height(420.dp)
            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("VoidUI DeX Applications", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.Close, "Close Launcher", tint = Color.White.copy(0.75f), modifier = Modifier.size(20.dp).clickable { onClose() })
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search apps for Desktop window...", color = Color.White.copy(0.55f), fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color.White.copy(0.65f)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF38BDF8),
                unfocusedBorderColor = Color.White.copy(0.18f),
                focusedContainerColor = Color.White.copy(0.08f),
                unfocusedContainerColor = Color.White.copy(0.08f)
            )
        )
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 84.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { app ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { dexManager.openAppWindow(app) }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppGlyph(app, ui, 44.dp)
                    Spacer(Modifier.height(5.dp))
                    Text(app.label, color = Color.White, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DeXSystemTrayFlyout(
    ui: Ui,
    dexManager: DeXWindowManager,
    onOpenControlCenter: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val c = ui.act
    val am = remember { c.getSystemService(AudioManager::class.java) }
    var vol by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC) / am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1).toFloat()) }
    var bri by remember { mutableFloatStateOf(runCatching { Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.6f)) }

    Column(
        modifier = Modifier
            .width(300.dp)
            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("System Tray", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Tune, "Full Control Center", tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp).clickable { onOpenControlCenter() })
                Icon(Icons.Rounded.Settings, "Settings", tint = Color.White.copy(0.85f), modifier = Modifier.size(18.dp).clickable { onOpenSettings() })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val wifiOn = Sys.wifi(c)
            val btOn = Sys.bt(c)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (wifiOn) Color(0xFF0A84FF).copy(0.45f) else Color.White.copy(0.10f))
                    .clickable { Sys.panel(c, Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Wifi, null, tint = Color.White, modifier = Modifier.size(17.dp))
                Text("Wi-Fi", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (btOn) Color(0xFF0A84FF).copy(0.45f) else Color.White.copy(0.10f))
                    .clickable { Sys.open(c, Settings.ACTION_BLUETOOTH_SETTINGS) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Bluetooth, null, tint = Color.White, modifier = Modifier.size(17.dp))
                Text("Bluetooth", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Desktop UI Scale (${(dexManager.dexUiScale * 100).roundToInt()}%)", color = Color.White.copy(0.78f), fontSize = 11.5.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.70f, 0.78f, 0.85f, 1.00f).forEach { s ->
                    val sel = kotlin.math.abs(dexManager.dexUiScale - s) < 0.02f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) Color(0xFF2F7BFF) else Color.White.copy(0.12f))
                            .clickable { dexManager.setUiScale(s) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${(s * 100).roundToInt()}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Column {
            Text("Brightness", color = Color.White.copy(0.78f), fontSize = 11.5.sp)
            Slider(
                value = bri,
                onValueChange = {
                    bri = it
                    if (Settings.System.canWrite(c)) {
                        Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (it * 255).toInt().coerceIn(1, 255))
                    } else {
                        c.window.attributes = c.window.attributes.also { a -> a.screenBrightness = it.coerceIn(0.02f, 1f) }
                    }
                },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFFFFD54F))
            )
        }
        Column {
            Text("Volume", color = Color.White.copy(0.78f), fontSize = 11.5.sp)
            Slider(
                value = vol,
                onValueChange = {
                    vol = it
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, (it * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt(), 0)
                },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF38BDF8))
            )
        }
    }
}
