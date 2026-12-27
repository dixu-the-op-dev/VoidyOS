package com.xos20.launcher

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive Manual Subject Mask Refinement Modal for XOS 2.0 Lock Studio.
 * Allows painting missing foreground details (hair, spoilers, mirrors, tires) or erasing
 * background leakage with accurate inverse-crop pointer mapping, Undo/Redo, and Reset to AI.
 */
@Composable
fun DepthMaskRefinementDialog(
    wallpaper: Bitmap,
    bundle: DepthBundle,
    clockSnapshot: LockCustomSnapshot,
    isLightWallpaper: Boolean,
    viewportRefWidthPx: Float,
    onApplyMask: (FloatArray) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val session = remember(bundle.cacheKey) {
        MaskBrushEditSession(
            maskWidth = bundle.analysis.maskWidth,
            maskHeight = bundle.analysis.maskHeight,
            baseAiMask = bundle.analysis.baseAiAlphaMask,
            initialMask = bundle.editedAlphaMask
        )
    }

    var addSubjectMode by remember { mutableStateOf(true) }
    var brushRadiusNorm by remember { mutableFloatStateOf(0.055f) } // ~5.5% of mask long edge
    var showClockPreview by remember { mutableStateOf(true) }
    var maskRevision by remember { mutableIntStateOf(0) }
    var activeCursor by remember { mutableStateOf<Offset?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    val overlayBitmap = remember(maskRevision, bundle.cacheKey) {
        session.buildOverlayBitmap(tintColorArgb = 0x8C00E5FF.toInt())
    }

    val liveCutoutPreview = remember(maskRevision, showClockPreview, bundle.cacheKey) {
        if (showClockPreview) {
            IntelligentSegmentation.buildLayerPair(
                source = wallpaper,
                alphaMask = session.snapshotFloatMask(),
                maskW = session.maskWidth,
                maskH = session.maskHeight,
                edgeRefinement = clockSnapshot.depthEdgeRefinement,
                inpaintBackground = false
            ).foregroundCutout
        } else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060911))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Action Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { onDismiss() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Cancel", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }

                    Text("Refine Subject Mask", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Color(0xFF00E5FF), Color(0xFF2979FF))))
                            .clickable { onApplyMask(session.snapshotFloatMask()) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("mask_editor_apply_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "Save Mask", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Apply", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Undo / Redo / Reset / Clock Preview Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (session.undo()) maskRevision++
                            },
                            enabled = session.canUndo,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (session.canUndo) 0.12f else 0.04f))
                                .testTag("mask_editor_undo_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo stroke",
                                tint = if (session.canUndo) Color.White else Color.White.copy(0.32f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (session.redo()) maskRevision++
                            },
                            enabled = session.canRedo,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (session.canRedo) 0.12f else 0.04f))
                                .testTag("mask_editor_redo_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Redo,
                                contentDescription = "Redo stroke",
                                tint = if (session.canRedo) Color.White else Color.White.copy(0.32f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(0.10f))
                                .clickable {
                                    session.resetToAiMask()
                                    maskRevision++
                                }
                                .padding(horizontal = 12.dp)
                                .testTag("mask_editor_reset_btn"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset to AI Mask", tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                            Text("Reset AI", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(if (showClockPreview) Color(0xFF00E5FF).copy(0.22f) else Color.White.copy(0.10f))
                            .border(1.dp, if (showClockPreview) Color(0xFF00E5FF) else Color.White.copy(0.16f), CircleShape)
                            .clickable { showClockPreview = !showClockPreview }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = "Toggle Live Depth Clock", tint = if (showClockPreview) Color(0xFF00E5FF) else Color.White, modifier = Modifier.size(15.dp))
                        Text(if (showClockPreview) "Clock Depth" else "Mask Only", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Interactive Painting Canvas Synchronized With Wallpaper Crop/Scale
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val safeRefW = viewportRefWidthPx.coerceAtLeast(360f)
                    val previewScaleRatio = if (canvasSize.width > 1) canvasSize.width / safeRefW else 0.50f
                    val mappedCropOffsetX = clockSnapshot.cropOffsetX * previewScaleRatio
                    val mappedCropOffsetY = clockSnapshot.cropOffsetY * previewScaleRatio

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 18.5f, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(30.dp))
                            .background(Color.Black)
                            .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(30.dp))
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(
                                addSubjectMode,
                                brushRadiusNorm,
                                clockSnapshot.cropScale,
                                mappedCropOffsetX,
                                mappedCropOffsetY,
                                wallpaper.width,
                                wallpaper.height
                            ) {
                                detectTapGestures { offset ->
                                    val mapped = XosDepthComposition.viewPointToBitmapNorm(
                                        vx = offset.x,
                                        vy = offset.y,
                                        viewW = size.width.toFloat(),
                                        viewH = size.height.toFloat(),
                                        bmpW = wallpaper.width,
                                        bmpH = wallpaper.height,
                                        cropScale = clockSnapshot.cropScale,
                                        cropOffsetX = mappedCropOffsetX,
                                        cropOffsetY = mappedCropOffsetY
                                    )
                                    if (mapped != null) {
                                        session.beginStroke()
                                        session.paintPoint(mapped.first, mapped.second, brushRadiusNorm, addSubjectMode)
                                        maskRevision++
                                    }
                                }
                            }
                            .pointerInput(
                                addSubjectMode,
                                brushRadiusNorm,
                                clockSnapshot.cropScale,
                                mappedCropOffsetX,
                                mappedCropOffsetY,
                                wallpaper.width,
                                wallpaper.height
                            ) {
                                var prevNorm: Pair<Float, Float>? = null
                                detectDragGestures(
                                    onDragStart = { start ->
                                        session.beginStroke()
                                        activeCursor = start
                                        val mapped = XosDepthComposition.viewPointToBitmapNorm(
                                            vx = start.x,
                                            vy = start.y,
                                            viewW = size.width.toFloat(),
                                            viewH = size.height.toFloat(),
                                            bmpW = wallpaper.width,
                                            bmpH = wallpaper.height,
                                            cropScale = clockSnapshot.cropScale,
                                            cropOffsetX = mappedCropOffsetX,
                                            cropOffsetY = mappedCropOffsetY
                                        )
                                        prevNorm = mapped
                                        if (mapped != null) {
                                            session.paintPoint(mapped.first, mapped.second, brushRadiusNorm, addSubjectMode)
                                            maskRevision++
                                        }
                                    },
                                    onDragEnd = {
                                        activeCursor = null
                                        prevNorm = null
                                    },
                                    onDragCancel = {
                                        activeCursor = null
                                        prevNorm = null
                                    }
                                ) { change, _ ->
                                    change.consume()
                                    val pt = change.position
                                    activeCursor = pt
                                    val mapped = XosDepthComposition.viewPointToBitmapNorm(
                                        vx = pt.x,
                                        vy = pt.y,
                                        viewW = size.width.toFloat(),
                                        viewH = size.height.toFloat(),
                                        bmpW = wallpaper.width,
                                        bmpH = wallpaper.height,
                                        cropScale = clockSnapshot.cropScale,
                                        cropOffsetX = mappedCropOffsetX,
                                        cropOffsetY = mappedCropOffsetY
                                    )
                                    if (mapped != null) {
                                        val from = prevNorm ?: mapped
                                        session.paintSegment(
                                            from.first,
                                            from.second,
                                            mapped.first,
                                            mapped.second,
                                            brushRadiusNorm,
                                            addSubjectMode
                                        )
                                        prevNorm = mapped
                                        maskRevision++
                                    }
                                }
                            }
                    ) {
                        // Layer A: Base Wallpaper
                        Image(
                            bitmap = wallpaper.asImageBitmap(),
                            contentDescription = "Mask Editor Wallpaper",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = clockSnapshot.cropScale
                                    scaleY = clockSnapshot.cropScale
                                    translationX = mappedCropOffsetX
                                    translationY = mappedCropOffsetY
                                }
                        )

                        // Optional Clock behind live cutout to verify exact edge alignment
                        if (showClockPreview) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = (58f * previewScaleRatio).dp)
                                    .offset {
                                        IntOffset(
                                            (clockSnapshot.clockOffsetX * previewScaleRatio).roundToInt(),
                                            (clockSnapshot.clockOffsetY * previewScaleRatio).roundToInt()
                                        )
                                    }
                                    .graphicsLayer {
                                        scaleX = previewScaleRatio.coerceIn(0.38f, 1.0f)
                                        scaleY = previewScaleRatio.coerceIn(0.38f, 1.0f)
                                    }
                            ) {
                                StyledLockClock(snapshot = clockSnapshot, lightWallpaper = isLightWallpaper)
                            }
                        }

                        // Cutout or Luminous Cyan Mask Overlay synced identically to wallpaper crop
                        val displayOverlay = liveCutoutPreview ?: overlayBitmap
                        Image(
                            bitmap = displayOverlay.asImageBitmap(),
                            contentDescription = "Subject Mask Overlay",
                            contentScale = ContentScale.Crop,
                            alpha = if (showClockPreview) 1f else 0.92f,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = clockSnapshot.cropScale
                                    scaleY = clockSnapshot.cropScale
                                    translationX = mappedCropOffsetX
                                    translationY = mappedCropOffsetY
                                }
                        )

                        if (showClockPreview) {
                            // Subtle tint overlay around subject mask silhouette so brush region remains clear
                            Image(
                                bitmap = overlayBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alpha = 0.28f,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = clockSnapshot.cropScale
                                        scaleY = clockSnapshot.cropScale
                                        translationX = mappedCropOffsetX
                                        translationY = mappedCropOffsetY
                                    }
                            )
                        }

                        // Live Brush Ring Cursor
                        val cur = activeCursor
                        if (cur != null) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val rPx = brushRadiusNorm * max(size.width, size.height) * clockSnapshot.cropScale
                                drawCircle(
                                    color = if (addSubjectMode) Color(0xFF00E5FF) else Color(0xFFFF4081),
                                    radius = rPx,
                                    center = cur,
                                    style = Stroke(width = 3f)
                                )
                            }
                        }
                    }
                }

                // Bottom Brush Mode & Size Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                        .background(Color(0xFF101726))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (addSubjectMode) Color(0xFF00E5FF).copy(0.24f) else Color.White.copy(0.08f))
                                .border(1.dp, if (addSubjectMode) Color(0xFF00E5FF) else Color.White.copy(0.14f), RoundedCornerShape(14.dp))
                                .clickable { addSubjectMode = true }
                                .testTag("mask_editor_add_btn"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Brush, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Add Subject", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (!addSubjectMode) Color(0xFFFF4081).copy(0.24f) else Color.White.copy(0.08f))
                                .border(1.dp, if (!addSubjectMode) Color(0xFFFF4081) else Color.White.copy(0.14f), RoundedCornerShape(14.dp))
                                .clickable { addSubjectMode = false }
                                .testTag("mask_editor_erase_btn"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.LayersClear, contentDescription = null, tint = Color(0xFFFF4081), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Remove Subject", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Brush Size (${(brushRadiusNorm * 1000).roundToInt()}px)",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.width(118.dp)
                        )
                        Slider(
                            value = brushRadiusNorm,
                            onValueChange = { brushRadiusNorm = it },
                            valueRange = 0.015f..0.14f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = if (addSubjectMode) Color(0xFF00E5FF) else Color(0xFFFF4081),
                                activeTrackColor = if (addSubjectMode) Color(0xFF00E5FF) else Color(0xFFFF4081)
                            )
                        )
                    }
                }
            }
        }
    }
}
