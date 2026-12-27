package com.xos20.launcher

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class CropOverlayPlacement(
    val dstOffset: IntOffset,
    val dstSize: IntSize
)

fun computeCropOverlayPlacement(
    cutoutWidth: Int,
    cutoutHeight: Int,
    wallBoundsInRoot: Rect,
    hostPosInRoot: Offset,
    parallaxOffset: Offset
): CropOverlayPlacement {
    val cutW = cutoutWidth.coerceAtLeast(1).toFloat()
    val cutH = cutoutHeight.coerceAtLeast(1).toFloat()
    val origin = if (wallBoundsInRoot.width > 1f && wallBoundsInRoot.height > 1f) {
        wallBoundsInRoot.topLeft
    } else {
        Offset.Zero
    }
    val viewW = if (wallBoundsInRoot.width > 1f) wallBoundsInRoot.width else cutW
    val viewH = if (wallBoundsInRoot.height > 1f) wallBoundsInRoot.height else cutH
    val cropScale = max(viewW / cutW, viewH / cutH)
    val drawW = (cutW * cropScale).roundToInt().coerceAtLeast(1)
    val drawH = (cutH * cropScale).roundToInt().coerceAtLeast(1)
    val cropLeft = (viewW - drawW) * 0.5f
    val cropTop = (viewH - drawH) * 0.5f
    val dx = (origin.x + cropLeft - hostPosInRoot.x + parallaxOffset.x).roundToInt()
    val dy = (origin.y + cropTop - hostPosInRoot.y + parallaxOffset.y).roundToInt()
    return CropOverlayPlacement(IntOffset(dx, dy), IntSize(drawW, drawH))
}

/**
 * Depth v3 element overlay:
 * Draws ONLY the foreground subject cutout clipped to the element's bounds and strictly
 * BEFORE labels, badges, and counters in composition order (zero offscreen DstOut layers).
 */
@Composable
fun SubjectOverlay(
    cutout: ImageBitmap?,
    stats: MaskStats?,
    rules: DepthRules,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    wallBoundsInRoot: Rect = Rect.Zero,
    parallaxOffset: Offset = Offset.Zero,
    onMeasuredCoverage: ((Float) -> Unit)? = null
) {
    if (!enabled || cutout == null || stats == null) return
    var pos by remember { mutableStateOf(Offset.Zero) }
    var cover by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onGloballyPositioned { c ->
                val p = c.positionInRoot()
                val b = c.boundsInRoot()
                if (abs(p.x - pos.x) > 0.5f || abs(p.y - pos.y) > 0.5f) {
                    pos = p
                }
                val newCover = stats.coverage(b)
                if (abs(newCover - cover) > 0.002f) {
                    cover = newCover
                    onMeasuredCoverage?.invoke(newCover)
                }
            }
            .drawBehind {
                val alpha = rules.subjectAlpha(cover)
                if (alpha <= 0.01f) return@drawBehind
                val placement = computeCropOverlayPlacement(
                    cutoutWidth = cutout.width,
                    cutoutHeight = cutout.height,
                    wallBoundsInRoot = wallBoundsInRoot,
                    hostPosInRoot = pos,
                    parallaxOffset = parallaxOffset
                )
                drawImage(
                    image = cutout,
                    dstOffset = placement.dstOffset,
                    dstSize = placement.dstSize,
                    alpha = alpha,
                    filterQuality = FilterQuality.High
                )
            }
    )
}

@Immutable
data class DepthDebugElementSample(
    val id: String,
    val label: String,
    val boundsInRoot: Rect,
    val coverage: Float,
    val ruleStatus: String
)

/**
 * Interactive Subject Picker Modal for Depth v3:
 * - Outlines and numbers every connected component (Subject #1, Flowers #2, Sky/Clouds #3).
 * - Largest central component starts selected; bottom/side border foreground clutter starts deselected.
 * - Tap components to include/exclude, toggle Far / Subject / Near-Foreground layers,
 *   inspect Quality grade (Excellent/Good/Fair), preview Clock Behind Subject live, or open brush Fix Edges.
 */
@Composable
fun SubjectPickerDialog(
    wallpaper: Bitmap,
    bundle: DepthBundle,
    edgeRefinement: Float,
    onFixEdges: () -> Unit,
    onApplySelection: (selectedIds: Set<Int>, editedMask: FloatArray) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val extracted = remember(bundle.cacheKey, bundle.editedAlphaMask) {
        DepthV3Processor.extractComponents(
            alpha = bundle.analysis.baseAiAlphaMask,
            w = bundle.analysis.maskWidth,
            h = bundle.analysis.maskHeight
        )
    }

    var selectedIds by remember(bundle.cacheKey, extracted) {
        mutableStateOf(
            if (bundle.selectedSubjectIds.isNotEmpty()) {
                bundle.selectedSubjectIds
            } else {
                extracted.components.filter { it.defaultSelected }.map { it.id }.toSet()
                    .ifEmpty { extracted.components.firstOrNull()?.let { setOf(it.id) } ?: emptySet() }
            }
        )
    }
    var includeNearForeground by remember(bundle.cacheKey) {
        mutableStateOf(extracted.components.any { it.layerRole == DepthLayerRole.NEAR_FOREGROUND && it.id in selectedIds })
    }
    var clockBehindPreview by remember { mutableStateOf(true) }

    val previewMask = remember(selectedIds, includeNearForeground, extracted) {
        val activeIds = selectedIds.filterTo(HashSet()) { id ->
            val comp = extracted.components.firstOrNull { it.id == id }
            comp == null || comp.layerRole != DepthLayerRole.NEAR_FOREGROUND || includeNearForeground || comp.isLargest
        }
        if (activeIds.isEmpty()) {
            extracted.filteredAlpha
        } else {
            DepthV3Processor.combineComponentsMask(
                baseAlpha = bundle.analysis.baseAiAlphaMask,
                componentMap = extracted.componentMap,
                selectedIds = activeIds
            )
        }
    }

    val previewCutout = remember(previewMask, edgeRefinement, wallpaper) {
        IntelligentSegmentation.buildLayerPair(
            source = wallpaper,
            alphaMask = previewMask,
            maskW = bundle.analysis.maskWidth,
            maskH = bundle.analysis.maskHeight,
            edgeRefinement = edgeRefinement,
            inpaintBackground = false
        ).foregroundCutout
    }

    val qualityScore = remember(previewMask, selectedIds) {
        DepthQualityEvaluator.evaluate(
            alphaMask = previewMask,
            maskW = bundle.analysis.maskWidth,
            maskH = bundle.analysis.maskHeight,
            componentCount = max(1, selectedIds.size)
        )
    }

    val palette = listOf(
        Color(0xFF00E5FF),
        Color(0xFFF59E0B),
        Color(0xFF34D399),
        Color(0xFFA78BFA),
        Color(0xFFFB7185),
        Color(0xFF38BDF8)
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070B12))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { onDismiss() }
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("Close", color = Color.White, fontSize = 12.5.sp)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Subject Picker", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    val qColor = when (qualityScore.grade) {
                        "Excellent" -> Color(0xFF34D399)
                        "Good" -> Color(0xFF38BDF8)
                        else -> Color(0xFFFBBF24)
                    }
                    Text("Quality: ${qualityScore.grade} (${(qualityScore.score * 100).roundToInt()}%)", color = qColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF00E5FF))
                        .clickable { onApplySelection(selectedIds, previewMask) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("subject_picker_apply_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Apply Subjects", tint = Color.Black, modifier = Modifier.size(16.dp))
                    Text("Apply", color = Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Live wallpaper + outlined components + clock-behind-subject preview
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(9f / 19f, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.2.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
                ) {
                    Image(
                        bitmap = wallpaper.asImageBitmap(),
                        contentDescription = "Wallpaper preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (clockBehindPreview) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 42.dp)
                        ) {
                            Text(
                                text = "09:41",
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Image(
                        bitmap = previewCutout.asImageBitmap(),
                        contentDescription = "Selected subject cutout",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Numbered component bounding outlines
                    val mw = bundle.analysis.maskWidth.coerceAtLeast(1).toFloat()
                    val mh = bundle.analysis.maskHeight.coerceAtLeast(1).toFloat()
                    Canvas(Modifier.fillMaxSize()) {
                        extracted.components.forEachIndexed { idx, comp ->
                            val cColor = palette[idx % palette.size]
                            val isSel = comp.id in selectedIds
                            val l = (comp.minX / mw) * size.width
                            val t = (comp.minY / mh) * size.height
                            val r = (comp.maxX / mw) * size.width
                            val b = (comp.maxY / mh) * size.height
                            drawRect(
                                color = cColor.copy(alpha = if (isSel) 0.92f else 0.40f),
                                topLeft = Offset(l, t),
                                size = Size((r - l).coerceAtLeast(8f), (b - t).coerceAtLeast(8f)),
                                style = Stroke(width = if (isSel) 2.5.dp.toPx() else 1.2.dp.toPx())
                            )
                        }
                    }

                    // Tappable numbered component pills on canvas
                    extracted.components.forEachIndexed { idx, comp ->
                        val cColor = palette[idx % palette.size]
                        val isSel = comp.id in selectedIds
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(
                                    start = ((comp.centroidX * 210f).coerceIn(8f, 180f)).dp,
                                    top = ((comp.centroidY * 420f).coerceIn(12f, 380f)).dp
                                )
                                .clip(CircleShape)
                                .background(if (isSel) cColor else Color.Black.copy(alpha = 0.68f))
                                .border(1.2.dp, cColor, CircleShape)
                                .clickable {
                                    selectedIds = if (isSel) selectedIds - comp.id else selectedIds + comp.id
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("subject_component_pill_${comp.id}")
                        ) {
                            Text(
                                text = "#${comp.id}",
                                color = if (isSel) Color.Black else Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // Connected components chip bar (tap to include/exclude foreground flowers, clouds, etc.)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(extracted.components, key = { it.id }) { comp ->
                    val isSel = comp.id in selectedIds
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSel) Color(0xFF00E5FF).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                            .border(1.dp, if (isSel) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .clickable {
                                selectedIds = if (isSel) selectedIds - comp.id else selectedIds + comp.id
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("subject_chip_${comp.id}")
                    ) {
                        Text(
                            text = "#${comp.id} ${comp.label}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${(comp.areaFraction * 100).roundToInt()}% • ${comp.layerRole.label}",
                            color = if (isSel) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.6f),
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // Bottom toolbar: Near-Foreground toggle, Clock preview, Fix Edges Brush
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                    Column {
                        Text("Near-Foreground Layer", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Flowers/grass stay in front when ON", color = Color.White.copy(0.6f), fontSize = 10.sp)
                    }
                }
                Switch(
                    checked = includeNearForeground,
                    onCheckedChange = { includeNearForeground = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF34D399))
                )
                Spacer(Modifier.size(8.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B).copy(alpha = 0.22f))
                        .border(1.dp, Color(0xFFF59E0B), CircleShape)
                        .clickable { onFixEdges() }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("subject_picker_fix_edges_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Fix edges brush", tint = Color(0xFFF59E0B), modifier = Modifier.size(14.dp))
                    Text("Fix edges", color = Color(0xFFF59E0B), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Diagnostics Depth Debug Overlay drawn over Home Screen when toggled in Diagnostics.
 * Shows component bounding boxes, mask coverage stats, and applied DepthRules on screen.
 */
@Composable
fun XosDepthDebugOverlay(
    stats: MaskStats?,
    components: List<DepthMaskComponent>,
    maskWidth: Int,
    maskHeight: Int,
    rules: DepthRules,
    cutout: ImageBitmap?,
    wallBoundsInRoot: Rect
) {
    if (!XosDepthDebugState.overlayEnabled) return
    val mw = maskWidth.coerceAtLeast(1).toFloat()
    val mh = maskHeight.coerceAtLeast(1).toFloat()

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            cutout?.let { img ->
                val l = if (wallBoundsInRoot.width > 1f) wallBoundsInRoot.left.roundToInt() else 0
                val t = if (wallBoundsInRoot.height > 1f) wallBoundsInRoot.top.roundToInt() else 0
                val w = if (wallBoundsInRoot.width > 1f) wallBoundsInRoot.width.roundToInt() else size.width.roundToInt()
                val h = if (wallBoundsInRoot.height > 1f) wallBoundsInRoot.height.roundToInt() else size.height.roundToInt()
                drawImage(
                    image = img,
                    dstOffset = IntOffset(l, t),
                    dstSize = IntSize(max(1, w), max(1, h)),
                    alpha = 0.34f
                )
            }
            components.forEach { comp ->
                val l = (comp.minX / mw) * size.width
                val t = (comp.minY / mh) * size.height
                val r = (comp.maxX / mw) * size.width
                val b = (comp.maxY / mh) * size.height
                drawRect(
                    color = if (comp.defaultSelected) Color(0xFF10B981) else Color(0xFFF59E0B),
                    topLeft = Offset(l, t),
                    size = Size((r - l).coerceAtLeast(4f), (b - t).coerceAtLeast(4f)),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 8.dp, end = 10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xDD080D16))
                .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                "DEPTH DEBUG v3 (${components.size} comps)",
                color = Color(0xFF00E5FF),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "Mask ${maskWidth}x${maskHeight} • Cap ${(rules.minCover * 100).roundToInt()}–${(rules.maxCover * 100).roundToInt()}% • Soft=${rules.softMode}",
                color = Color.White,
                fontSize = 9.5.sp
            )
            stats?.let { st ->
                val centerCover = (st.coverage(0f, 0f, 1080f, 2400f) * 100f).roundToInt()
                Text("SAT ${st.w}x${st.h} • Frame cover ~${centerCover}%", color = Color(0xFF34D399), fontSize = 9.5.sp)
            }
        }
    }
}
