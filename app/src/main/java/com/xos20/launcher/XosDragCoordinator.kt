package com.xos20.launcher

import android.content.Context
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

enum class DragPayloadKind {
    APP, FOLDER, WIDGET, SEARCH, DOCK_APP
}

enum class DragSource {
    HOME, DOCK, DRAWER, CATEGORIES, LIBRARY
}

data class DragPayload(
    val kind: DragPayloadKind,
    val id: String,
    val source: DragSource,
    val wDp: Float,
    val hDp: Float,
    val item: HomeItem? = null,
    val app: AppEntry? = null,
    val dockAppId: String? = null,
    val gridW: Int = 1,
    val gridH: Int = 1
) {
    val isFromDrawerFamily: Boolean
        get() = source == DragSource.DRAWER || source == DragSource.CATEGORIES || source == DragSource.LIBRARY
}

sealed interface DragHoverTarget {
    data class EmptySlot(
        val page: Int,
        val col: Int,
        val row: Int,
        val w: Int,
        val h: Int,
        val valid: Boolean
    ) : DragHoverTarget

    data class AppFolderMagnet(val page: Int, val targetItem: HomeItem) : DragHoverTarget
    data class ExistingFolder(val page: Int, val targetFolder: HomeItem) : DragHoverTarget
    data class WidgetStackTarget(val page: Int, val targetWidget: HomeItem) : DragHoverTarget
    data class DockSlot(val index: Int, val valid: Boolean) : DragHoverTarget
    data class NewPageSlot(val page: Int, val col: Int, val row: Int) : DragHoverTarget
    data object RemoveZone : DragHoverTarget
    data object Outside : DragHoverTarget
}

data class DragReturnAnimState(
    val payload: DragPayload,
    val fromPos: Offset,
    val toPos: Offset
)

class DragCoordinator {
    var payload by mutableStateOf<DragPayload?>(null)
    var pos by mutableStateOf(Offset.Zero)
    var sourcePos by mutableStateOf(Offset.Zero)
    var hoveredTarget by mutableStateOf<DragHoverTarget?>(null)
    var edgeDir by mutableIntStateOf(0)
    var edgeProximity by mutableFloatStateOf(0f)
    var pendingGhostPage by mutableStateOf(false)
    var returningGhost by mutableStateOf<DragReturnAnimState?>(null)
    var magnetTargetId by mutableStateOf<String?>(null)

    val isDragging: Boolean get() = payload != null
    val isDraggingFromDrawer: Boolean get() = payload?.isFromDrawerFamily == true

    fun startDrag(
        dragPayload: DragPayload,
        startRootPos: Offset,
        st: HomeState
    ) {
        returningGhost = null
        payload = dragPayload
        pos = startRootPos
        sourcePos = startRootPos
        hoveredTarget = null
        edgeDir = 0
        edgeProximity = 0f
        pendingGhostPage = false
        magnetTargetId = null
        st.drag = DragInfo(
            item = dragPayload.item,
            dockApp = dragPayload.dockAppId,
            pos = startRootPos
        )
    }

    fun updateDrag(
        newRootPos: Offset,
        st: HomeState,
        currentPage: Int,
        geo: Geo,
        dockTop: Float,
        removeY: Float,
        screenW: Float,
        edgeStripPx: Float,
        dockSlotLimit: Int,
        apps: Map<String, AppEntry>,
        view: View?
    ) {
        val active = payload ?: return
        pos = newRootPos
        st.drag = st.drag?.copy(pos = newRootPos)
            ?: DragInfo(active.item, active.dockAppId, newRootPos)

        val marginEdge = edgeStripPx.coerceAtLeast(24f)
        when {
            newRootPos.x < marginEdge -> {
                edgeDir = -1
                edgeProximity = ((marginEdge - newRootPos.x) / marginEdge).coerceIn(0f, 1f)
            }
            newRootPos.x > screenW - marginEdge -> {
                edgeDir = 1
                edgeProximity = ((newRootPos.x - (screenW - marginEdge)) / marginEdge).coerceIn(0f, 1f)
            }
            else -> {
                edgeDir = 0
                edgeProximity = 0f
            }
        }

        val prevTarget = hoveredTarget
        val nextTarget = resolveHoverTarget(
            active = active,
            rootPos = newRootPos,
            st = st,
            page = currentPage,
            g = geo,
            dockTop = dockTop,
            removeY = removeY,
            screenW = screenW,
            dockSlotLimit = dockSlotLimit
        )
        hoveredTarget = nextTarget
        magnetTargetId = when (nextTarget) {
            is DragHoverTarget.AppFolderMagnet -> nextTarget.targetItem.id
            is DragHoverTarget.ExistingFolder -> nextTarget.targetFolder.id
            else -> null
        }

        if (magnetTargetId != null && prevTarget != nextTarget && view != null) {
            MotionCatalog.performHaptic(view, HapticCue.Tick)
        }
    }

    fun resolveHoverTarget(
        active: DragPayload,
        rootPos: Offset,
        st: HomeState,
        page: Int,
        g: Geo,
        dockTop: Float,
        removeY: Float,
        screenW: Float,
        dockSlotLimit: Int
    ): DragHoverTarget {
        if (!active.isFromDrawerFamily && rootPos.y < removeY && active.kind != DragPayloadKind.DOCK_APP) {
            return DragHoverTarget.RemoveZone
        }
        if (active.item != null && !active.isFromDrawerFamily && rootPos.y < removeY) {
            return DragHoverTarget.RemoveZone
        }
        val dragAppId = active.dockAppId
            ?: active.app?.id
            ?: active.item?.takeIf { it.type == IT.APP }?.data

        if (rootPos.y > dockTop && dockTop > 0f) {
            if (dragAppId != null && active.gridW == 1 && active.gridH == 1) {
                val limit = dockSlotLimit.coerceIn(4, 5)
                val validDock = (active.source == DragSource.DOCK) || st.dock.size < limit
                val idx = (rootPos.x / (screenW / limit.toFloat()).coerceAtLeast(1f))
                    .toInt()
                    .coerceIn(0, (st.dock.size).coerceAtMost(limit - 1))
                return DragHoverTarget.DockSlot(idx, validDock)
            }
            return DragHoverTarget.Outside
        }

        val w = active.gridW.coerceAtLeast(1)
        val h = active.gridH.coerceAtLeast(1)
        val cw = g.cw.coerceAtLeast(1f)
        val ch = g.ch.coerceAtLeast(1f)
        val rawCol = ((rootPos.x - g.left) / cw) - (w - 1) * 0.5f
        val rawRow = ((rootPos.y - g.top) / ch) - (h - 1) * 0.5f
        val col = rawCol.toInt().coerceIn(0, (st.gridCols - w).coerceAtLeast(0))
        val row = rawRow.toInt().coerceIn(0, (st.gridRows - h).coerceAtLeast(0))

        if (rootPos.y < g.top - ch * 0.4f && active.isFromDrawerFamily) {
            return DragHoverTarget.Outside
        }

        val isGhostPage = pendingGhostPage && page >= st.pages
        if (isGhostPage) {
            return DragHoverTarget.NewPageSlot(page, col, row)
        }

        val ignoreId = if (active.isFromDrawerFamily) null else active.item?.id
        val occ = st.items.firstOrNull {
            it.id != ignoreId &&
                it.page == page &&
                col in it.col until (it.col + it.w) &&
                row in it.row until (it.row + it.h)
        }

        if (occ != null && dragAppId != null && w == 1 && h == 1) {
            if (occ.type == IT.APP && occ.data != dragAppId) {
                val cellCx = g.left + (occ.col + 0.5f) * cw
                val cellCy = g.top + (occ.row + 0.5f) * ch
                val dist = kotlin.math.hypot(rootPos.x - cellCx, rootPos.y - cellCy)
                if (dist <= cw * 0.44f) {
                    return DragHoverTarget.AppFolderMagnet(page, occ)
                }
            }
            if (occ.type == IT.FOLDER) {
                return DragHoverTarget.ExistingFolder(page, occ)
            }
        }

        if (active.kind == DragPayloadKind.WIDGET && occ != null && occ.type == IT.WIDGET && occ.id != ignoreId) {
            return DragHoverTarget.WidgetStackTarget(page, occ)
        }

        val fitsDirect = st.fits(page, col, row, w, h, ignoreId)
        val canReflow = !fitsDirect && w == 1 && h == 1 && st.canReflowSingleSlot(page, ignoreId)
        return DragHoverTarget.EmptySlot(page, col, row, w, h, valid = fitsDirect || canReflow)
    }

    fun finishDrop(
        st: HomeState,
        page: Int,
        geo: Geo,
        dockTop: Float,
        removeY: Float,
        screenW: Float,
        apps: Map<String, AppEntry>,
        dockSlotLimit: Int,
        ctx: Context,
        view: View?
    ): Boolean {
        val active = payload ?: return false
        val target = resolveHoverTarget(
            active = active,
            rootPos = pos,
            st = st,
            page = page,
            g = geo,
            dockTop = dockTop,
            removeY = removeY,
            screenW = screenW,
            dockSlotLimit = dockSlotLimit
        )
        val releasePos = pos

        fun removeActiveSource() {
            if (active.isFromDrawerFamily) return
            if (active.item != null) st.items.removeAll { it.id == active.item.id }
            if (active.dockAppId != null) st.dock.remove(active.dockAppId)
        }

        val dragAppId = active.dockAppId
            ?: active.app?.id
            ?: active.item?.takeIf { it.type == IT.APP }?.data

        val committed: Boolean = when (target) {
            is DragHoverTarget.RemoveZone -> {
                if (!active.isFromDrawerFamily) {
                    st.pushUndo()
                    removeActiveSource()
                    st.save()
                    true
                } else false
            }

            is DragHoverTarget.DockSlot -> {
                if (!target.valid || dragAppId == null) {
                    false
                } else {
                    st.pushUndo()
                    removeActiveSource()
                    val limit = dockSlotLimit.coerceIn(4, 5)
                    st.dock.add(target.index.coerceIn(0, st.dock.size.coerceAtMost(limit - 1)), dragAppId)
                    st.save()
                    true
                }
            }

            is DragHoverTarget.AppFolderMagnet -> {
                if (dragAppId == null) {
                    false
                } else {
                    st.pushUndo()
                    removeActiveSource()
                    st.items.removeAll { it.id == target.targetItem.id }
                    val kids = listOf(target.targetItem.data, dragAppId).distinct()
                    val folderTitle = suggestFolderName(apps, kids)
                    st.items.add(
                        HomeItem(
                            id = "f:${System.nanoTime()}",
                            type = IT.FOLDER,
                            page = target.page,
                            col = target.targetItem.col,
                            row = target.targetItem.row,
                            w = 1,
                            h = 1,
                            data = folderTitle,
                            kids = kids
                        )
                    )
                    st.save()
                    true
                }
            }

            is DragHoverTarget.ExistingFolder -> {
                if (dragAppId == null) {
                    false
                } else {
                    st.pushUndo()
                    removeActiveSource()
                    val ix = st.items.indexOfFirst { it.id == target.targetFolder.id }
                    if (ix >= 0) {
                        val folder = st.items[ix]
                        val updatedKids = (folder.kids + dragAppId).distinct()
                        st.items[ix] = folder.copy(kids = updatedKids)
                    }
                    st.save()
                    true
                }
            }

            is DragHoverTarget.WidgetStackTarget -> {
                if (active.item?.type == IT.WIDGET) {
                    st.pushUndo()
                    SmartStackStore.createFromDrop(ctx, target.targetWidget.id, target.targetWidget.data, active.item.data)
                    val ix = st.items.indexOfFirst { it.id == target.targetWidget.id }
                    if (ix >= 0) {
                        st.items[ix] = target.targetWidget.copy(data = "custom_6")
                    }
                    removeActiveSource()
                    st.save()
                    true
                } else false
            }

            is DragHoverTarget.NewPageSlot -> {
                if (st.pages < 8) {
                    st.pushUndo()
                    val targetPage = st.pages
                    st.pages++
                    when {
                        active.isFromDrawerFamily && dragAppId != null -> {
                            st.items.add(
                                HomeItem(
                                    id = "a:$dragAppId:${System.nanoTime()}",
                                    type = IT.APP,
                                    page = targetPage,
                                    col = target.col.coerceIn(0, (st.gridCols - 1).coerceAtLeast(0)),
                                    row = target.row.coerceIn(0, (st.gridRows - 1).coerceAtLeast(0)),
                                    w = 1,
                                    h = 1,
                                    data = dragAppId
                                )
                            )
                        }
                        active.item != null -> {
                            val ix = st.items.indexOfFirst { it.id == active.item.id }
                            val placed = active.item.copy(
                                page = targetPage,
                                col = target.col.coerceIn(0, (st.gridCols - active.item.w).coerceAtLeast(0)),
                                row = target.row.coerceIn(0, (st.gridRows - active.item.h).coerceAtLeast(0))
                            )
                            if (ix >= 0) st.items[ix] = placed else st.items.add(placed)
                        }
                        active.dockAppId != null -> {
                            st.dock.remove(active.dockAppId)
                            st.items.add(
                                HomeItem(
                                    id = "a:${active.dockAppId}:${System.nanoTime()}",
                                    type = IT.APP,
                                    page = targetPage,
                                    col = target.col.coerceIn(0, (st.gridCols - 1).coerceAtLeast(0)),
                                    row = target.row.coerceIn(0, (st.gridRows - 1).coerceAtLeast(0)),
                                    w = 1,
                                    h = 1,
                                    data = active.dockAppId
                                )
                            )
                        }
                    }
                    st.save()
                    true
                } else false
            }

            is DragHoverTarget.EmptySlot -> {
                if (!target.valid) {
                    false
                } else {
                    st.pushUndo()
                    val ignoreId = if (active.isFromDrawerFamily) null else active.item?.id
                    val fitsDirect = st.fits(target.page, target.col, target.row, target.w, target.h, ignoreId)
                    if (!fitsDirect && target.w == 1 && target.h == 1) {
                        st.displaceSingleSlotForInsert(target.page, target.col, target.row, ignoreId)
                    }
                    when {
                        active.isFromDrawerFamily && dragAppId != null -> {
                            st.items.add(
                                HomeItem(
                                    id = "a:$dragAppId:${System.nanoTime()}",
                                    type = IT.APP,
                                    page = target.page,
                                    col = target.col,
                                    row = target.row,
                                    w = 1,
                                    h = 1,
                                    data = dragAppId
                                )
                            )
                        }
                        active.item != null -> {
                            val ix = st.items.indexOfFirst { it.id == active.item.id }
                            val moved = active.item.copy(page = target.page, col = target.col, row = target.row)
                            if (ix >= 0) st.items[ix] = moved else st.items.add(moved)
                        }
                        active.dockAppId != null -> {
                            st.dock.remove(active.dockAppId)
                            st.items.add(
                                HomeItem(
                                    id = "a:${active.dockAppId}:${System.nanoTime()}",
                                    type = IT.APP,
                                    page = target.page,
                                    col = target.col,
                                    row = target.row,
                                    w = 1,
                                    h = 1,
                                    data = active.dockAppId
                                )
                            )
                        }
                    }
                    st.save()
                    true
                }
            }

            DragHoverTarget.Outside -> false
        }

        if (!committed) {
            if (view != null && target is DragHoverTarget.EmptySlot && !target.valid) {
                MotionCatalog.performHaptic(view, HapticCue.Warning)
            }
            returningGhost = DragReturnAnimState(
                payload = active,
                fromPos = releasePos,
                toPos = sourcePos
            )
        } else if (view != null) {
            MotionCatalog.performHaptic(view, HapticCue.Confirm)
        }

        clearActiveDrag(st)
        return committed
    }

    fun cancelDrag(st: HomeState) {
        val active = payload ?: return
        returningGhost = DragReturnAnimState(
            payload = active,
            fromPos = pos,
            toPos = sourcePos
        )
        clearActiveDrag(st)
    }

    private fun clearActiveDrag(st: HomeState) {
        payload = null
        hoveredTarget = null
        edgeDir = 0
        edgeProximity = 0f
        pendingGhostPage = false
        magnetTargetId = null
        st.drag = null
    }
}

fun HomeState.canReflowSingleSlot(page: Int, ignoreId: String?): Boolean {
    for (r in 0 until gridRows) {
        for (c in 0 until gridCols) {
            if (fits(page, c, r, 1, 1, ignoreId)) return true
        }
    }
    return false
}

fun HomeState.displaceSingleSlotForInsert(page: Int, col: Int, row: Int, ignoreId: String?) {
    val occupantIdx = items.indexOfFirst {
        it.id != ignoreId && it.page == page && col in it.col until (it.col + it.w) && row in it.row until (it.row + it.h)
    }
    if (occupantIdx < 0) return
    val occ = items[occupantIdx]
    if (occ.w != 1 || occ.h != 1) return

    val candidates = mutableListOf<Pair<Int, Int>>()
    for (r in 0 until gridRows) {
        for (c in 0 until gridCols) {
            if (c == col && r == row) continue
            if (fits(page, c, r, 1, 1, occ.id) && !(c == col && r == row)) {
                val dist = abs(c - col) + abs(r - row)
                candidates.add(c to r)
                if (dist == 1) {
                    items[occupantIdx] = occ.copy(col = c, row = r)
                    return
                }
            }
        }
    }
    val nearest = candidates.minByOrNull { (c, r) -> abs(c - col) + abs(r - row) }
    if (nearest != null) {
        items[occupantIdx] = occ.copy(col = nearest.first, row = nearest.second)
    }
}

fun HomeState.removeEmptyPages(keepAtLeastOne: Boolean = true): Int {
    val emptyPages = (0 until pages).filter { p -> items.none { it.page == p } }
    if (emptyPages.isEmpty()) return 0
    val minPages = if (keepAtLeastOne) 1 else 0
    if (pages <= minPages) return 0
    pushUndo()
    var removed = 0
    val keepPages = (0 until pages).filter { p -> items.any { it.page == p } }.toMutableList()
    if (keepPages.isEmpty()) {
        pages = 1
        save()
        return (pages - 1).coerceAtLeast(0)
    }
    val remap = keepPages.mapIndexed { newIdx, oldIdx -> oldIdx to newIdx }.toMap()
    for (i in items.indices) {
        val item = items[i]
        val mapped = remap[item.page]
        if (mapped != null && mapped != item.page) {
            items[i] = item.copy(page = mapped)
        }
    }
    removed = pages - keepPages.size
    pages = keepPages.size.coerceAtLeast(1)
    save()
    return removed
}

@Composable
fun Modifier.homeCoordinatorDragHandlers(
    ui: Ui,
    dragCoordinator: DragCoordinator,
    coords: () -> LayoutCoordinates?,
    item: HomeItem?,
    dockApp: String?,
    editing: Boolean,
    source: DragSource
): Modifier {
    val view = LocalView.current
    val edgePx = with(LocalDensity.current) { 36.dp.toPx() }
    return pointerInput(editing, item?.id, dockApp, source) {
        if (!editing) return@pointerInput
        var moved = false
        var origin = Offset.Zero
        detectDragGestures(
            onDragStart = { localOffset ->
                val rootBase = coords()?.positionInRoot() ?: Offset.Zero
                origin = rootBase + localOffset
                moved = false
                val payload = when {
                    dockApp != null -> DragPayload(
                        kind = DragPayloadKind.DOCK_APP,
                        id = dockApp,
                        source = DragSource.DOCK,
                        wDp = 64f,
                        hDp = 64f,
                        app = ui.apps[dockApp],
                        dockAppId = dockApp,
                        gridW = 1,
                        gridH = 1
                    )
                    item != null -> DragPayload(
                        kind = when (item.type) {
                            IT.APP -> DragPayloadKind.APP
                            IT.FOLDER -> DragPayloadKind.FOLDER
                            IT.WIDGET -> DragPayloadKind.WIDGET
                            IT.SEARCH -> DragPayloadKind.SEARCH
                        },
                        id = item.id,
                        source = source,
                        wDp = (item.w * 76f),
                        hDp = (item.h * 86f),
                        item = item,
                        app = if (item.type == IT.APP) ui.apps[item.data] else null,
                        gridW = item.w,
                        gridH = item.h
                    )
                    else -> null
                }
                if (payload != null) {
                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                    dragCoordinator.startDrag(payload, origin, ui.st)
                }
            },
            onDrag = { ch: PointerInputChange, dragAmount: Offset ->
                ch.consume()
                val nextPos = dragCoordinator.pos + dragAmount
                if ((nextPos - origin).getDistance() > 14f) moved = true
                dragCoordinator.updateDrag(
                    newRootPos = nextPos,
                    st = ui.st,
                    currentPage = ui.page(),
                    geo = ui.geo,
                    dockTop = ui.dockTop,
                    removeY = 120f,
                    screenW = ui.screenW,
                    edgeStripPx = edgePx,
                    dockSlotLimit = ui.cfg.dockSlots.v,
                    apps = ui.apps,
                    view = view
                )
            },
            onDragEnd = {
                if (!moved) {
                    dragCoordinator.cancelDrag(ui.st)
                } else {
                    dragCoordinator.finishDrop(
                        st = ui.st,
                        page = ui.page(),
                        geo = ui.geo,
                        dockTop = ui.dockTop,
                        removeY = 120f,
                        screenW = ui.screenW,
                        apps = ui.apps,
                        dockSlotLimit = ui.cfg.dockSlots.v,
                        ctx = ui.act,
                        view = view
                    )
                }
            },
            onDragCancel = {
                dragCoordinator.cancelDrag(ui.st)
            }
        )
    }
}

@Composable
fun Modifier.drawerTapAndLongPressDrag(
    app: AppEntry,
    source: DragSource,
    ui: Ui,
    dragCoordinator: DragCoordinator,
    coordsProvider: () -> LayoutCoordinates?,
    onTap: () -> Unit,
    onDragStartRevealHome: () -> Unit,
    onDragFinishCloseDrawer: (committed: Boolean) -> Unit
): Modifier {
    val view = LocalView.current
    val edgePx = with(LocalDensity.current) { 36.dp.toPx() }
    return pointerInput(app.id, source) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val slop = viewConfiguration.touchSlop
            var cancelledByScroll = false
            var liftedEarly = false
            var latestLocalPos = down.position

            val timedOut = withTimeoutOrNull(350L) {
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed) {
                        liftedEarly = true
                        break
                    }
                    latestLocalPos = ch.position
                    if ((ch.position - down.position).getDistance() > slop) {
                        cancelledByScroll = true
                        break
                    }
                }
            }

            if (cancelledByScroll) {
                return@awaitEachGesture
            }
            if (liftedEarly) {
                onTap()
                return@awaitEachGesture
            }

            if (timedOut == null) {
                val rootOrigin = (coordsProvider()?.positionInRoot() ?: Offset.Zero) + latestLocalPos
                MotionCatalog.performHaptic(view, HapticCue.Tick)
                val newItem = HomeItem(
                    id = "a:${app.id}:${System.nanoTime()}",
                    type = IT.APP,
                    page = ui.page(),
                    col = 0,
                    row = 0,
                    w = 1,
                    h = 1,
                    data = app.id
                )
                val payload = DragPayload(
                    kind = DragPayloadKind.APP,
                    id = newItem.id,
                    source = source,
                    wDp = 64f,
                    hDp = 64f,
                    item = newItem,
                    app = app,
                    gridW = 1,
                    gridH = 1
                )
                dragCoordinator.startDrag(payload, rootOrigin, ui.st)
                onDragStartRevealHome()

                var prevLocal = latestLocalPos
                var didFinish = false
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                    if (ch == null || !ch.pressed) {
                        ch?.consume()
                        val committed = dragCoordinator.finishDrop(
                            st = ui.st,
                            page = ui.page(),
                            geo = ui.geo,
                            dockTop = ui.dockTop,
                            removeY = 90f,
                            screenW = ui.screenW,
                            apps = ui.apps,
                            dockSlotLimit = ui.cfg.dockSlots.v,
                            ctx = ui.act,
                            view = view
                        )
                        onDragFinishCloseDrawer(committed)
                        didFinish = true
                        break
                    }
                    val delta = ch.position - prevLocal
                    prevLocal = ch.position
                    ch.consume()
                    dragCoordinator.updateDrag(
                        newRootPos = dragCoordinator.pos + delta,
                        st = ui.st,
                        currentPage = ui.page(),
                        geo = ui.geo,
                        dockTop = ui.dockTop,
                        removeY = 90f,
                        screenW = ui.screenW,
                        edgeStripPx = edgePx,
                        dockSlotLimit = ui.cfg.dockSlots.v,
                        apps = ui.apps,
                        view = view
                    )
                }
                if (!didFinish) {
                    dragCoordinator.cancelDrag(ui.st)
                    onDragFinishCloseDrawer(false)
                }
            }
        }
    }
}

@Composable
fun HomeDragTargetsLayer(
    page: Int,
    ui: Ui,
    dragCoordinator: DragCoordinator
) {
    val active = dragCoordinator.payload ?: return
    val d = LocalDensity.current
    val isGhostPage = dragCoordinator.pendingGhostPage && page >= ui.st.pages

    if (isGhostPage) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 96.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color(0xFF38BDF8).copy(alpha = 0.14f))
                .border(2.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(32.dp))
                .testTag("home_drag_new_page_ghost"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New Page", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Drop to create Page ${page + 1}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        return
    }

    if (active.isFromDrawerFamily) {
        for (r in 0 until ui.st.gridRows) {
            for (c in 0 until ui.st.gridCols) {
                if (ui.st.fits(page, c, r, 1, 1, null)) {
                    val sx = ui.geo.left + c * ui.geo.cw
                    val sy = ui.geo.top + r * ui.geo.ch
                    val sw = with(d) { ui.geo.cw.toDp() }
                    val sh = with(d) { ui.geo.ch.toDp() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(sx.roundToInt(), sy.roundToInt()) }
                            .size(sw, sh)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
                    )
                }
            }
        }
    }

    when (val tgt = dragCoordinator.hoveredTarget) {
        is DragHoverTarget.EmptySlot -> if (tgt.page == page) {
            val sx = ui.geo.left + tgt.col * ui.geo.cw
            val sy = ui.geo.top + tgt.row * ui.geo.ch
            val sw = with(d) { (tgt.w * ui.geo.cw).toDp() }
            val sh = with(d) { (tgt.h * ui.geo.ch).toDp() }
            val strokeColor = if (tgt.valid) Color(0xFF38BDF8) else Color(0xFFFF453A)
            val fillColor = if (tgt.valid) Color(0x2838BDF8) else Color(0x36FF453A)
            val corner = if (tgt.w > 1 || tgt.h > 1) 26.dp else 22.dp
            Box(
                modifier = Modifier
                    .offset { IntOffset(sx.roundToInt(), sy.roundToInt()) }
                    .size(sw, sh)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(corner))
                    .background(fillColor)
                    .border(2.dp, strokeColor, RoundedCornerShape(corner))
                    .testTag(if (tgt.valid) "drag_footprint_valid" else "drag_footprint_invalid")
            ) {
                if (!tgt.valid && (tgt.w > 1 || tgt.h > 1)) {
                    Text(
                        "No space",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(CircleShape)
                            .background(Color(0xCCFF453A))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        is DragHoverTarget.AppFolderMagnet -> if (tgt.page == page) {
            val sx = ui.geo.left + tgt.targetItem.col * ui.geo.cw
            val sy = ui.geo.top + tgt.targetItem.row * ui.geo.ch
            val sw = with(d) { ui.geo.cw.toDp() }
            val sh = with(d) { ui.geo.ch.toDp() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(sx.roundToInt(), sy.roundToInt()) }
                    .size(sw, sh)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0x3338BDF8))
                    .border(2.2.dp, Color.White.copy(alpha = 0.90f), RoundedCornerShape(24.dp))
                    .testTag("folder_magnet_ring")
            )
        }

        is DragHoverTarget.ExistingFolder -> if (tgt.page == page) {
            val sx = ui.geo.left + tgt.targetFolder.col * ui.geo.cw
            val sy = ui.geo.top + tgt.targetFolder.row * ui.geo.ch
            val sw = with(d) { (tgt.targetFolder.w * ui.geo.cw).toDp() }
            val sh = with(d) { (tgt.targetFolder.h * ui.geo.ch).toDp() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(sx.roundToInt(), sy.roundToInt()) }
                    .size(sw, sh)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0x2E38BDF8))
                    .border(2.2.dp, Color(0xFF38BDF8), RoundedCornerShape(26.dp))
            )
        }

        is DragHoverTarget.WidgetStackTarget -> if (tgt.page == page) {
            val sx = ui.geo.left + tgt.targetWidget.col * ui.geo.cw
            val sy = ui.geo.top + tgt.targetWidget.row * ui.geo.ch
            val sw = with(d) { (tgt.targetWidget.w * ui.geo.cw).toDp() }
            val sh = with(d) { (tgt.targetWidget.h * ui.geo.ch).toDp() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(sx.roundToInt(), sy.roundToInt()) }
                    .size(sw, sh)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0x2A38BDF8))
                    .border(2.5.dp, Color(0xFF38BDF8), RoundedCornerShape(28.dp))
            )
        }

        else -> Unit
    }
}

@Composable
fun RootDragGhostOverlay(
    dragCoordinator: DragCoordinator,
    ui: Ui,
    appMap: Map<String, AppEntry>,
    screenW: Float
) {
    val active = dragCoordinator.payload
    val ret = dragCoordinator.returningGhost
    val edgeDir = dragCoordinator.edgeDir

    // Returning spring ghost when drop was cancelled or invalid
    if (active == null && ret != null) {
        val animPos = remember(ret) { Animatable(ret.fromPos, Offset.VectorConverter) }
        LaunchedEffect(ret) {
            animPos.animateTo(ret.toPos, MotionCatalog.byId("H4").spec())
            if (dragCoordinator.returningGhost == ret) {
                dragCoordinator.returningGhost = null
            }
        }
        val ghostApp = ret.payload.app ?: ret.payload.dockAppId?.let { appMap[it] }
            ?: ret.payload.item?.takeIf { it.type == IT.APP }?.let { appMap[it.data] }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(210f)
        ) {
            val halfPx = with(LocalDensity.current) { 34.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset { IntOffset((animPos.value.x - halfPx).roundToInt(), (animPos.value.y - halfPx).roundToInt()) }
                    .graphicsLayer { scaleX = 1.02f; scaleY = 1.02f; alpha = 0.92f }
            ) {
                if (ghostApp != null) {
                    AppGlyph(ghostApp, ui, 62.dp)
                } else {
                    Box(
                        Modifier
                            .size(ret.payload.wDp.coerceIn(56f, 180f).dp, ret.payload.hDp.coerceIn(56f, 150f).dp)
                            .liquidGlass(Glass.Default, RoundedCornerShape(22.dp))
                    )
                }
            }
        }
        return
    }

    if (active == null) return
    val d = LocalDensity.current
    val liftScale by animateFloatAsState(
        targetValue = 1.10f,
        animationSpec = MotionCatalog.byId("H4").spec(),
        label = "drag_lift_h4"
    )
    val pos = dragCoordinator.pos
    val ghostApp = active.app
        ?: active.dockAppId?.let { appMap[it] }
        ?: active.item?.takeIf { it.type == IT.APP }?.let { appMap[it.data] }
    val showRemove = !active.isFromDrawerFamily && active.kind != DragPayloadKind.DOCK_APP && pos.y < 140f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(210f)
    ) {
        // Subtle 36dp edge auto-scroll strip glow
        if (edgeDir != 0) {
            val edgeAlpha = (0.20f + dragCoordinator.edgeProximity * 0.45f).coerceIn(0f, 0.7f)
            Box(
                modifier = Modifier
                    .align(if (edgeDir < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .size(36.dp, 280.dp)
                    .background(
                        Brush.horizontalGradient(
                            if (edgeDir < 0) listOf(Color(0xFF38BDF8).copy(alpha = edgeAlpha), Color.Transparent)
                            else listOf(Color.Transparent, Color(0xFF38BDF8).copy(alpha = edgeAlpha))
                        )
                    )
            )
        }

        // Remove drop pill only for Home items
        if (!active.isFromDrawerFamily && active.kind != DragPayloadKind.DOCK_APP && dragCoordinator.hoveredTarget is DragHoverTarget.RemoveZone) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp)
                    .clip(CircleShape)
                    .background(if (showRemove) Color(0xE6FF453A) else Color(0xB8F0443C))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
                    .testTag("drag_remove_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(18.dp))
                Text("Remove from Home", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        val halfPx = with(d) { 36.dp.toPx() }
        Box(
            modifier = Modifier
                .offset { IntOffset((pos.x - halfPx).roundToInt(), (pos.y - halfPx).roundToInt()) }
                .graphicsLayer {
                    scaleX = liftScale
                    scaleY = liftScale
                    shadowElevation = 18f
                }
        ) {
            if (ghostApp != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppGlyph(ghostApp, ui, 62.dp)
                }
            } else {
                val gw = active.wDp.coerceIn(64f, (screenW * 0.48f)).dp
                val gh = active.hDp.coerceIn(64f, 160f).dp
                Box(
                    Modifier
                        .size(gw, gh)
                        .liquidGlass(Glass.Default, RoundedCornerShape(24.dp))
                        .border(1.4.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        active.item?.data ?: active.kind.name,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
