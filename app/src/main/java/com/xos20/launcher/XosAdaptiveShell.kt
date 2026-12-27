package com.xos20.launcher

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

enum class XosSizeClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

fun resolveXosSizeClass(maxWidthDp: Dp): XosSizeClass = when {
    maxWidthDp >= 840.dp -> XosSizeClass.EXPANDED
    maxWidthDp >= 600.dp -> XosSizeClass.MEDIUM
    else -> XosSizeClass.COMPACT
}

@Composable
fun rememberExternalDisplayConnected(ctx: Context): State<Boolean> {
    val state = remember {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        mutableStateOf((dm?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)?.isNotEmpty() == true) || ((dm?.displays?.size ?: 1) > 1))
    }
    DisposableEffect(ctx) {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            private fun refresh() {
                val displays = dm?.displays ?: emptyArray()
                state.value = displays.any { it.displayId != Display.DEFAULT_DISPLAY }
            }
            override fun onDisplayAdded(displayId: Int) = refresh()
            override fun onDisplayRemoved(displayId: Int) = refresh()
            override fun onDisplayChanged(displayId: Int) = refresh()
        }
        dm?.registerDisplayListener(listener, null)
        onDispose { dm?.unregisterDisplayListener(listener) }
    }
    return state
}

/**
 * Computes the Y coordinate (px) where the Dock Safe Zone begins (above Page Indicator,
 * Search Pill, and Dock) so desktop grid items never overlap bottom navigation/search chrome.
 */
fun computeDockSafeZoneTopPx(
    wPx: Int,
    hPx: Int,
    density: Density,
    sizeClass: XosSizeClass,
    showSearchPill: Boolean = true,
    bottomInsetPx: Float = 0f,
    slotCount: Int = 4,
    dockIconDp: Float = 58f
): Float = with(density) {
    val isLandscape = wPx > hPx
    val wDp = (wPx / this.density).coerceAtLeast(320f)
    val hDp = (hPx / this.density).coerceAtLeast(360f)
    val metrics = computeIosDockMetrics(
        screenWidthDp = wDp,
        screenHeightDp = hDp,
        slotCount = slotCount,
        baseIconDp = dockIconDp,
        isLandscape = isLandscape
    )
    val dockBottomPadPx = 10.dp.toPx()
    val dockHPx = metrics.dockHeight.toPx()
    val indicatorHPx = 18.dp.toPx()
    val clearMarginPx = 16.dp.toPx()
    val searchBlockPx = if (showSearchPill) {
        max(48.dp.toPx(), metrics.searchPillHeight.toPx()) +
            metrics.searchAboveDockGap.toPx() +
            metrics.dotsAboveSearchGap.toPx()
    } else {
        metrics.searchAboveDockGap.toPx()
    }
    val totalReservePx = dockHPx + searchBlockPx + indicatorHPx + clearMarginPx + dockBottomPadPx +
        bottomInsetPx.coerceAtLeast(0f)
    (hPx - totalReservePx).coerceAtLeast(hPx * 0.45f)
}

fun computeAdaptiveGeo(
    wPx: Int,
    hPx: Int,
    density: Density,
    sizeClass: XosSizeClass,
    useTabletRail: Boolean,
    customCols: Int = 0,
    topInsetPx: Float = 0f,
    bottomInsetPx: Float = 0f,
    gridRows: Int = 6,
    showSearchPill: Boolean = true,
    slotCount: Int = 4,
    dockIconDp: Float = 58f
): Pair<Geo, Int> {
    return with(density) {
        val isLandscape = wPx > hPx
        val cols = if (customCols in 3..6) {
            customCols
        } else {
            when {
                sizeClass == XosSizeClass.EXPANDED -> 6
                sizeClass == XosSizeClass.MEDIUM -> 5
                else -> 4
            }
        }
        val railReserve = if (useTabletRail) 84.dp.toPx() else 0f
        val availGridW = (wPx - railReserve).coerceAtLeast(320f)
        val maxGridW = when (sizeClass) {
            XosSizeClass.EXPANDED -> min(availGridW * 0.90f, 960.dp.toPx())
            XosSizeClass.MEDIUM -> min(availGridW * 0.92f, 720.dp.toPx())
            XosSizeClass.COMPACT -> min(availGridW, 540.dp.toPx())
        }
        val hMargin = railReserve + ((availGridW - maxGridW) / 2f).coerceAtLeast(18.dp.toPx())
        val hDp = (hPx / this.density).coerceAtLeast(360f)
        val baseTopPad = when {
            sizeClass != XosSizeClass.COMPACT -> 64.dp.toPx()
            isLandscape -> 36.dp.toPx()
            hDp <= 680f -> 68.dp.toPx()
            else -> 92.dp.toPx()
        }
        val topPad = max(baseTopPad, if (topInsetPx > 0f) topInsetPx + 12.dp.toPx() else 0f)
        val safeZoneTopPx = computeDockSafeZoneTopPx(
            wPx = wPx,
            hPx = hPx,
            density = density,
            sizeClass = sizeClass,
            showSearchPill = showSearchPill,
            bottomInsetPx = bottomInsetPx,
            slotCount = slotCount,
            dockIconDp = dockIconDp
        )
        val rows = gridRows.coerceIn(4, 6)
        val availH = (safeZoneTopPx - topPad).coerceAtLeast(rows * 52.dp.toPx())
        val cellH = min(availH / rows.toFloat(), 112.dp.toPx())
        val cellW = (wPx - hMargin - ((availGridW - maxGridW) / 2f).coerceAtLeast(18.dp.toPx())) / cols.toFloat()
        Geo(cellW.coerceAtLeast(60f), cellH, hMargin, topPad) to cols
    }
}

@Composable
fun XosTabletNavigationRail(
    modifier: Modifier = Modifier,
    onHome: () -> Unit,
    onDrawer: () -> Unit,
    onRecents: () -> Unit,
    onSearch: () -> Unit,
    onControlCenter: () -> Unit,
    onSwitchDeX: () -> Unit,
    onSettings: () -> Unit
) {
    val ink = com.xos20.launcher.liquidglass.adaptiveGlassInk(
        com.xos20.launcher.liquidglass.LocalIsLightWallpaper.current,
        com.xos20.launcher.liquidglass.LiquidGlassManager.activeConfig,
        com.xos20.launcher.liquidglass.LocalTextColorMode.current
    )
    Column(
        modifier = modifier
            .width(74.dp)
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 10.dp, top = 56.dp, bottom = 20.dp)
            .liquidGlass(Glass.XosFrosted, RoundedCornerShape(28.dp))
            .padding(vertical = 14.dp)
            .testTag("tablet_navigation_rail"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TabletRailButton(Icons.Rounded.Home, "Home", active = true, tint = ink, onClick = onHome)
            TabletRailButton(Icons.Rounded.Apps, "Apps", tint = ink, onClick = onDrawer)
            TabletRailButton(Icons.Rounded.Search, "Search", tint = ink, onClick = onSearch)
            TabletRailButton(Icons.Rounded.GridView, "Recents", tint = ink, onClick = onRecents)
            TabletRailButton(Icons.Rounded.Tune, "Controls", tint = ink, onClick = onControlCenter)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TabletRailButton(
                icon = Icons.Rounded.DesktopWindows,
                label = "DeX",
                tint = if (ink == Color.White) Color(0xFF38BDF8) else Color(0xFF0284C7),
                labelColor = ink,
                onClick = onSwitchDeX
            )
            TabletRailButton(Icons.Rounded.Settings, "Settings", tint = ink, onClick = onSettings)
        }
    }
}

@Composable
private fun TabletRailButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    tint: Color = Color.White,
    labelColor: Color = tint,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) Color(0xFF0A84FF).copy(0.28f) else Color.Transparent)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.size(2.dp))
        Text(label, color = labelColor.copy(0.86f), fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
    }
}

data class ContextMenuPlacement(
    val xPx: Float,
    val yPx: Float,
    val clampedWidthPx: Float,
    val clampedHeightPx: Float,
    val transformOriginX: Float,
    val transformOriginY: Float
)

/**
 * Pure-JVM layout calculator guaranteeing long-press ContextMenu stays strictly within safe screen boundaries
 * on phones, foldables, and tablets while anchoring its iOS spring pop-in toward the pressed icon/tile.
 */
fun computeBoundedContextMenuPlacement(
    anchorPosPx: Offset,
    anchorSizePx: Size,
    screenWidthPx: Float,
    screenHeightPx: Float,
    menuSizePx: IntSize,
    fallbackWidthPx: Float,
    fallbackMaxHeightPx: Float,
    safeTopPx: Float,
    safeBottomPx: Float,
    sideMarginPx: Float,
    gapPx: Float
): ContextMenuPlacement {
    val safeW = (screenWidthPx - sideMarginPx * 2f).coerceAtLeast(160f)
    val menuW = (if (menuSizePx.width > 0) menuSizePx.width.toFloat() else fallbackWidthPx).coerceAtMost(safeW)
    val safeTop = safeTopPx.coerceIn(0f, (screenHeightPx - 120f).coerceAtLeast(0f))
    val safeBottom = safeBottomPx.coerceIn(safeTop + 120f, screenHeightPx)
    val safeAvailH = (safeBottom - safeTop).coerceAtLeast(120f)
    val menuH = (if (menuSizePx.height > 0) menuSizePx.height.toFloat() else fallbackMaxHeightPx)
        .coerceIn(60f, min(fallbackMaxHeightPx, safeAvailH))

    val anchorW = if (anchorSizePx.width > 0f) anchorSizePx.width else fallbackWidthPx * 0.36f
    val anchorH = if (anchorSizePx.height > 0f) anchorSizePx.height else gapPx * 6f
    val anchorCenterX = (anchorPosPx.x + anchorW * 0.5f).coerceIn(sideMarginPx, (screenWidthPx - sideMarginPx).coerceAtLeast(sideMarginPx))

    val minX = sideMarginPx
    val maxX = (screenWidthPx - sideMarginPx - menuW).coerceAtLeast(minX)
    val x = (anchorCenterX - menuW * 0.42f).coerceIn(minX, maxX)

    val spaceAbove = anchorPosPx.y - gapPx - safeTop
    val spaceBelow = safeBottom - (anchorPosPx.y + anchorH + gapPx)
    val preferAbove = anchorPosPx.y > screenHeightPx * 0.44f || (spaceAbove >= menuH && spaceBelow < menuH)

    val minY = safeTop
    val maxY = (safeBottom - menuH).coerceAtLeast(minY)
    val rawY = if (preferAbove) {
        if (spaceAbove >= menuH || spaceAbove >= spaceBelow) {
            anchorPosPx.y - menuH - gapPx
        } else {
            anchorPosPx.y + anchorH + gapPx
        }
    } else {
        if (spaceBelow >= menuH || spaceBelow >= spaceAbove) {
            anchorPosPx.y + anchorH + gapPx
        } else {
            anchorPosPx.y - menuH - gapPx
        }
    }
    val y = rawY.coerceIn(minY, maxY)

    val originX = ((anchorCenterX - x) / menuW.coerceAtLeast(1f)).coerceIn(0.12f, 0.88f)
    val originY = if (y + menuH * 0.5f <= anchorPosPx.y + anchorH * 0.5f) 0.94f else 0.06f

    return ContextMenuPlacement(
        xPx = x,
        yPx = y,
        clampedWidthPx = menuW,
        clampedHeightPx = menuH,
        transformOriginX = originX,
        transformOriginY = originY
    )
}

