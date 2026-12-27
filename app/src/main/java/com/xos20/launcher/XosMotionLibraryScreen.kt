package com.xos20.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.liquidGlass
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MotionLibraryScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val view = LocalView.current
    val _mVer = MotionPrefs.version
    var groupByCategory by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var selectedDef by remember { mutableStateOf(MotionCatalog.H1) }
    var previewTrigger by remember { mutableIntStateOf(0) }

    val filterTabs = remember(groupByCategory) {
        if (groupByCategory) {
            listOf("All") + MotionCat.entries.map { it.label }
        } else {
            listOf("All") + MotionCatalog.originGroups()
        }
    }

    LaunchedEffect(groupByCategory) {
        selectedFilter = "All"
    }

    val filteredItems = remember(groupByCategory, selectedFilter, search, _mVer) {
        val q = search.trim()
        MotionCatalog.all.filter { def ->
            val groupMatch = if (selectedFilter == "All") true
            else if (groupByCategory) def.cat.label == selectedFilter
            else MotionCatalog.matchesOriginGroup(def, selectedFilter)
            val searchMatch = q.isEmpty() ||
                def.id.contains(q, ignoreCase = true) ||
                def.name.contains(q, ignoreCase = true) ||
                def.origin.contains(q, ignoreCase = true) ||
                def.where.any { it.contains(q, ignoreCase = true) }
            groupMatch && searchMatch
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070B14), Color(0xFF0E1629), Color(0xFF070B14))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val isTwoPane = maxWidth >= 720.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.09f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .clickable { onBack() }
                            .testTag("motion_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "Animations",
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Motion Library • ${MotionCatalog.all.size} transitions",
                            color = Color(0xFF7DD3FC),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable {
                            MotionCatalog.performHaptic(view, HapticCue.Confirm)
                            MotionPrefs.resetAll()
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.RestartAlt, "Reset motion settings", tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("Reset", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (isTwoPane) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1.15f).fillMaxHeight()) {
                        MotionGlobalControlsBar(
                            search = search,
                            onSearchChange = { search = it },
                            groupByCategory = groupByCategory,
                            onGroupModeChange = { groupByCategory = it },
                            filterTabs = filterTabs,
                            selectedFilter = selectedFilter,
                            onSelectFilter = { selectedFilter = it }
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filteredItems, key = { it.id }) { def ->
                                MotionCatalogCard(
                                    def = def,
                                    selected = selectedDef.id == def.id,
                                    onSelectPreview = {
                                        selectedDef = def
                                        previewTrigger++
                                        MotionCatalog.performHaptic(view, HapticCue.Tick)
                                    }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight()
                            .padding(bottom = 16.dp)
                    ) {
                        MotionPreviewInspectorCard(
                            def = selectedDef,
                            trigger = previewTrigger,
                            onReplay = {
                                previewTrigger++
                                MotionCatalog.performHaptic(view, HapticCue.Tick)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    MotionGlobalControlsBar(
                        search = search,
                        onSearchChange = { search = it },
                        groupByCategory = groupByCategory,
                        onGroupModeChange = { groupByCategory = it },
                        filterTabs = filterTabs,
                        selectedFilter = selectedFilter,
                        onSelectFilter = { selectedFilter = it }
                    )
                    Spacer(Modifier.height(10.dp))
                    MotionPreviewInspectorCard(
                        def = selectedDef,
                        trigger = previewTrigger,
                        compact = true,
                        onReplay = {
                            previewTrigger++
                            MotionCatalog.performHaptic(view, HapticCue.Tick)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredItems, key = { it.id }) { def ->
                            MotionCatalogCard(
                                def = def,
                                selected = selectedDef.id == def.id,
                                onSelectPreview = {
                                    selectedDef = def
                                    previewTrigger++
                                    MotionCatalog.performHaptic(view, HapticCue.Tick)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MotionGlobalControlsBar(
    search: String,
    onSearchChange: (String) -> Unit,
    groupByCategory: Boolean,
    onGroupModeChange: (Boolean) -> Unit,
    filterTabs: List<String>,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit
) {
    val cardCfg = GlassTheme.config(GlassSlot.Card).copy(dark = true, tint = Color(0xFF131D33).copy(alpha = 0.72f))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cardCfg, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, "Search animations", tint = Color.White.copy(0.65f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (search.isEmpty()) {
                        Text("Search L1..M10, style, screen...", color = Color.White.copy(0.45f), fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = search,
                        onValueChange = onSearchChange,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Adaptive status chip
            val steppedDown = MotionCatalog.shouldStepDown()
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (steppedDown) Color(0x33F59E0B) else Color(0x3310B981))
                    .border(0.8.dp, if (steppedDown) Color(0xFFF59E0B) else Color(0xFF10B981), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Bolt, null, tint = if (steppedDown) Color(0xFFFCD34D) else Color(0xFF34D399), modifier = Modifier.size(14.dp))
                Text(
                    if (steppedDown) "Lite" else "120fps",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Reduce motion + Speed + Intensity
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("Reduce motion", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Text("Swaps springs and zooms for calm fades", color = Color.White.copy(0.62f), fontSize = 11.sp)
            }
            Switch(
                checked = MotionPrefs.reduce,
                onCheckedChange = { MotionPrefs.setReduceMotion(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8)),
                modifier = Modifier.testTag("motion_reduce_switch")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Intensity: ${String.format("%.2fx", MotionPrefs.intensity)}", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = MotionPrefs.intensity,
                    onValueChange = { MotionPrefs.updateIntensity(it) },
                    valueRange = 0f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFF38BDF8), activeTrackColor = Color(0xFF38BDF8)),
                    modifier = Modifier.testTag("motion_intensity_slider")
                )
            }
            Column(Modifier.weight(1f)) {
                Text("Speed: ${String.format("%.2fx", MotionPrefs.speed)}", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = MotionPrefs.speed,
                    onValueChange = { MotionPrefs.updateSpeed(it) },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFF818CF8), activeTrackColor = Color(0xFF818CF8)),
                    modifier = Modifier.testTag("motion_speed_slider")
                )
            }
        }

        // Group switcher: By Category | By Style
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(true to "By Category", false to "By Inspired-by Style").forEach { (catMode, label) ->
                val active = groupByCategory == catMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(CircleShape)
                        .background(if (active) Color(0xFF0284C7) else Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, if (active) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable { onGroupModeChange(catMode) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        // Filter pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            filterTabs.forEach { tab ->
                val sel = selectedFilter == tab
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(CircleShape)
                        .background(if (sel) Color.White else Color.White.copy(alpha = 0.08f))
                        .clickable { onSelectFilter(tab) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        tab,
                        color = if (sel) Color(0xFF0F172A) else Color.White.copy(0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotionCatalogCard(
    def: MotionDef,
    selected: Boolean,
    onSelectPreview: () -> Unit
) {
    val _mVer = MotionPrefs.version
    val enabled = MotionPrefs.isEnabled(def.id)
    val activeVariant = MotionPrefs.getVariant(def)
    val assignableSlots = remember(def.id) { MotionCatalog.assignableSlotsFor(def) }
    val cardCfg = GlassTheme.config(GlassSlot.Card).copy(
        dark = true,
        tint = if (selected) Color(0xFF0F2B4C).copy(alpha = 0.85f) else Color(0xFF111A2D).copy(alpha = 0.68f),
        borderTint = if (selected) Color(0xFF38BDF8) else Color.White
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cardCfg, RoundedCornerShape(20.dp))
            .clickable { onSelectPreview() }
            .padding(14.dp)
            .testTag("motion_card_${def.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF38BDF8).copy(alpha = 0.22f))
                    .border(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(def.id, color = Color(0xFF7DD3FC), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Column(Modifier.weight(1f)) {
                Text(def.name, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${def.cat.label} • Inspired by ${def.origin}", color = Color.White.copy(0.68f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0EA5E9).copy(alpha = 0.24f))
                    .border(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.5f), CircleShape)
                    .clickable { onSelectPreview() }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Rounded.PlayArrow, "Preview ${def.id}", tint = Color(0xFF7DD3FC), modifier = Modifier.size(16.dp))
                    Text("Preview", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Switch(
                checked = enabled,
                onCheckedChange = { MotionPrefs.setEnabled(def.id, it) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8))
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            def.where.forEach { place ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(place, color = Color.White.copy(0.75f), fontSize = 10.5.sp)
                }
            }
        }

        if (def.variants.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                def.variants.forEach { v ->
                    val vActive = activeVariant == v
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 32.dp)
                            .clip(CircleShape)
                            .background(if (vActive) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.08f))
                            .clickable {
                                MotionPrefs.setVariant(def.id, v)
                                onSelectPreview()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            v,
                            color = if (vActive) Color(0xFF082F49) else Color.White.copy(0.85f),
                            fontSize = 11.sp,
                            fontWeight = if (vActive) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (assignableSlots.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Tune, null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(14.dp))
                Text("Assign to:", color = Color(0xFF7DD3FC), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                assignableSlots.forEach { slot ->
                    val assigned = MotionPrefs.assignedId(slot) == def.id
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (assigned) Color(0xFF10B981).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, if (assigned) Color(0xFF34D399) else Color.White.copy(0.16f), CircleShape)
                            .clickable {
                                MotionPrefs.assign(slot, def.id)
                                onSelectPreview()
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (assigned) Icon(Icons.Rounded.Check, null, tint = Color(0xFF34D399), modifier = Modifier.size(12.dp))
                        Text(slot.label, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun MotionPreviewInspectorCard(
    def: MotionDef,
    trigger: Int,
    compact: Boolean = false,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val _ver = MotionPrefs.version
    val variantName = MotionPrefs.getVariant(def)
    val anim = remember(def.id, variantName, trigger) { Animatable(0f) }

    LaunchedEffect(def.id, variantName, trigger, MotionPrefs.reduce, MotionPrefs.speed, MotionPrefs.intensity) {
        anim.snapTo(0f)
        anim.animateTo(1f, animationSpec = def.spec())
    }

    val panelCfg = GlassTheme.config(GlassSlot.Panel).copy(dark = true, tint = Color(0xFF0F182D).copy(alpha = 0.80f))
    Column(
        modifier = modifier
            .liquidGlass(panelCfg, RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("${def.id} • ${def.name}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (variantName.isNotBlank()) "Style: $variantName • ${def.origin}" else def.origin,
                    color = Color(0xFF7DD3FC),
                    fontSize = 11.sp
                )
            }
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0284C7))
                    .clickable { onReplay() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("motion_replay_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Animation, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text("Replay", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Interactive live preview canvas reacting to category, variant, speed, reduce motion, and intensity
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 118.dp else 210.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0A1428), Color(0xFF172544), Color(0xFF0B1120))
                    )
                )
                .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .clickable { onReplay() },
            contentAlignment = Alignment.Center
        ) {
            val p = anim.value
            val reduce = MotionPrefs.reduce
            val intens = MotionPrefs.intensity
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val minDim = size.minDimension
                when (def.cat) {
                    MotionCat.Launch, MotionCat.Recents -> {
                        val s = if (reduce) 0.94f + 0.06f * p else (0.28f + 0.72f * p)
                        val r = minDim * 0.34f * s
                        drawRoundRect(
                            color = Color(0xFF38BDF8).copy(alpha = (0.28f + 0.55f * p).coerceIn(0f, 1f)),
                            topLeft = Offset(cx - r * 0.95f, cy - r * 0.68f),
                            size = Size(r * 1.9f, r * 1.36f),
                            cornerRadius = CornerRadius((24f - 10f * p).coerceAtLeast(8f), (24f - 10f * p).coerceAtLeast(8f))
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.55f),
                            topLeft = Offset(cx - r * 0.95f, cy - r * 0.68f),
                            size = Size(r * 1.9f, r * 1.36f),
                            cornerRadius = CornerRadius(14f, 14f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    MotionCat.Home, MotionCat.Drawer -> {
                        val rot = if (def.id == "H3" && !reduce) sin(p * 6f * PI.toFloat()) * 6f * intens else 0f
                        for (i in 0 until 4) {
                            val offset = (i - 1.5f) * minDim * 0.36f
                            val scale = 0.75f + 0.25f * sin((p + i * 0.12f).coerceIn(0f, 1f) * PI.toFloat() * 0.5f)
                            val yShift = if (!reduce) (1f - p) * (i * 12f) else 0f
                            val boxSz = minDim * 0.24f * scale
                            drawRoundRect(
                                color = if (i == 1) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.24f),
                                topLeft = Offset(cx + offset - boxSz * 0.5f + rot, cy - boxSz * 0.5f + yShift),
                                size = Size(boxSz, boxSz),
                                cornerRadius = CornerRadius(14f, 14f)
                            )
                        }
                    }
                    MotionCat.Island, MotionCat.Panels -> {
                        val w = minDim * (0.45f + (if (reduce) 0.1f else 0.78f * p))
                        val h = minDim * (0.20f + 0.18f * p)
                        drawRoundRect(
                            color = Color.Black,
                            topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(h * 0.5f, h * 0.5f)
                        )
                        drawRoundRect(
                            color = Color(0xFF38BDF8).copy(alpha = 0.75f),
                            topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(h * 0.5f, h * 0.5f),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                    MotionCat.Charging, MotionCat.Lock -> {
                        val ringR = minDim * 0.34f
                        drawCircle(
                            color = Color.White.copy(alpha = 0.14f),
                            radius = ringR,
                            center = Offset(cx, cy),
                            style = Stroke(width = 6.dp.toPx())
                        )
                        drawArc(
                            color = Color(0xFF34D399),
                            startAngle = -90f,
                            sweepAngle = 360f * p.coerceIn(0.05f, 1f),
                            useCenter = false,
                            topLeft = Offset(cx - ringR, cy - ringR),
                            size = Size(ringR * 2f, ringR * 2f),
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    MotionCat.Jarvis, MotionCat.Micro -> {
                        val count = if (MotionCatalog.shouldStepDown()) 8 else 16
                        val orbitR = minDim * (0.20f + 0.14f * p)
                        for (i in 0 until count) {
                            val a = (i.toFloat() / count) * 2f * PI.toFloat() + p * 3.14f
                            val px = cx + cos(a) * orbitR
                            val py = cy + sin(a) * orbitR
                            drawCircle(
                                color = if (i % 2 == 0) Color(0xFF38BDF8) else Color.White,
                                radius = 3.2.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }
            Text(
                text = "Tap canvas to replay (${if (MotionPrefs.reduce) "Fade mode" else "${def.stiffness.roundToInt()} stiffness"})",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 10.5.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }

        if (!compact) {
            Text(
                text = "Specs: ${if (def.durationMs > 0) "${def.durationMs}ms tween" else "spring(damping=${def.damping}, stiffness=${def.stiffness.roundToInt()})"} • ${if (def.isHeavy) "Adaptive-guarded" else "Always 120fps light"}",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.5.sp
            )
        }
    }
}
