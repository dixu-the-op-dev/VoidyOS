package com.xos20.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class SmartStackData(
    val instanceId: String,
    val widgetTypes: List<String> = listOf("weather_0", "cal_0", "note_1", "sys_0"),
    val smartRotate: Boolean = true
)

object SmartStackStore {
    var version by mutableIntStateOf(0)
        private set

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE)

    fun get(ctx: Context, instanceId: String): SmartStackData =
        get(sp(ctx), instanceId)

    fun get(sp: SharedPreferences, instanceId: String): SmartStackData {
        val raw = sp.getString("smart_stacks_map", null) ?: return SmartStackData(instanceId)
        return runCatching {
            val root = JSONObject(raw)
            val obj = root.optJSONObject(instanceId) ?: return SmartStackData(instanceId)
            val arr = obj.optJSONArray("widgets")
            val list = if (arr != null && arr.length() > 0) {
                List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
            } else {
                listOf("weather_0", "cal_0", "note_1", "sys_0")
            }
            SmartStackData(
                instanceId = instanceId,
                widgetTypes = list,
                smartRotate = obj.optBoolean("smartRotate", true)
            )
        }.getOrDefault(SmartStackData(instanceId))
    }

    fun save(ctx: Context, data: SmartStackData) = save(sp(ctx), data)

    fun save(sp: SharedPreferences, data: SmartStackData) {
        val root = runCatching { JSONObject(sp.getString("smart_stacks_map", "{}") ?: "{}") }.getOrDefault(JSONObject())
        val obj = JSONObject()
            .put("smartRotate", data.smartRotate)
            .put("widgets", JSONArray(data.widgetTypes.distinct().ifEmpty { listOf("weather_0", "cal_0") }))
        root.put(data.instanceId, obj)
        sp.edit().putString("smart_stacks_map", root.toString()).apply()
        version++
    }

    fun createFromDrop(ctx: Context, targetInstanceId: String, firstType: String, droppedType: String) {
        val existing = if (firstType == "custom_6" || firstType == "smart_stack") {
            get(ctx, targetInstanceId).widgetTypes
        } else {
            listOf(firstType)
        }
        val merged = (existing + droppedType).distinct()
        save(ctx, SmartStackData(instanceId = targetInstanceId, widgetTypes = merged, smartRotate = true))
    }

    fun bestIndexForContext(
        widgets: List<String>,
        hourOfDay: Int,
        isMediaPlaying: Boolean,
        hasActiveTimer: Boolean
    ): Int {
        if (widgets.isEmpty()) return 0
        var bestIdx = 0
        var bestScore = Int.MIN_VALUE
        widgets.forEachIndexed { idx, w ->
            var score = widgets.size - idx
            if (isMediaPlaying && (w.startsWith("music") || w == "music_4")) score += 100
            if (hasActiveTimer && (w.startsWith("clock") || w == "solid_clock")) score += 90
            when (hourOfDay) {
                in 5..10 -> when {
                    w.startsWith("weather") -> score += 50
                    w.startsWith("cal") -> score += 45
                    w == "custom_2" -> score += 35
                }
                in 11..16 -> when {
                    w.startsWith("cal") -> score += 50
                    w == "note_1" -> score += 45
                    w == "comm_3" -> score += 40
                    w == "custom_18" -> score += 35
                }
                in 17..20 -> when {
                    w == "custom_13" -> score += 50
                    w.startsWith("music") -> score += 40
                    w.startsWith("photo") -> score += 35
                }
                else -> when {
                    w == "custom_15" -> score += 55
                    w == "custom_5" -> score += 45
                    w.startsWith("clock") -> score += 35
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestIdx = idx
            }
        }
        return bestIdx
    }
}

@Composable
fun SmartStackWidget(
    ui: Ui,
    instanceId: String,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    val ver = SmartStackStore.version
    val stackData = remember(instanceId, ver) { SmartStackStore.get(ctx, instanceId) }
    val widgets = stackData.widgetTypes.ifEmpty { listOf("weather_0", "cal_0") }

    val dynState by DynamicBarController.state.collectAsState()
    val isMediaPlaying = remember(dynState) { dynState.cards.any { it.kind == BarKind.MEDIA && it.isPlaying } }
    val hasActiveTimer = remember(dynState) { dynState.cards.any { it.kind == BarKind.TIMER && it.isLive } }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { widgets.size })

    LaunchedEffect(stackData.smartRotate, widgets.size, isMediaPlaying, hasActiveTimer) {
        if (stackData.smartRotate && widgets.size > 1) {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val bestIdx = SmartStackStore.bestIndexForContext(widgets, hour, isMediaPlaying, hasActiveTimer)
            if (bestIdx in widgets.indices && bestIdx != pagerState.currentPage && !pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage(bestIdx)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, Color(0xFF38BDF8))
            .testTag("smart_stack_$instanceId")
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { pageIdx ->
            val childType = widgets[pageIdx]
            Box(Modifier.fillMaxSize().padding(2.dp)) {
                UniversalWidgetRenderer(
                    type = childType,
                    modifier = Modifier.fillMaxSize(),
                    ui = ui,
                    instanceId = "${instanceId}_slot_$childType"
                )
            }
        }

        // Right-edge pagination dots
        if (widgets.size > 1) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 3.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                repeat(widgets.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(if (active) 10.dp else 4.dp)
                            .clip(CircleShape)
                            .background(if (active) Color.White else Color.White.copy(alpha = 0.42f))
                    )
                }
            }
        }
    }
}

@Composable
fun EditSmartStackDialog(
    ctx: Context,
    instanceId: String,
    onDismiss: () -> Unit
) {
    val ver = SmartStackStore.version
    val data = remember(instanceId, ver) { SmartStackStore.get(ctx, instanceId) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(520.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF0E131E))
                .border(1.dp, Color.White.copy(0.18f), RoundedCornerShape(26.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Edit Smart Stack", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Swipe vertically on Home to cycle widgets", color = Color(0xFF38BDF8), fontSize = 11.sp)
                }
                Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(22.dp).clickable { onDismiss() })
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(0.06f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Smart Rotate", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Automatically surfaces timely widgets by context", color = Color.White.copy(0.62f), fontSize = 11.sp)
                }
                Switch(
                    checked = data.smartRotate,
                    onCheckedChange = { SmartStackStore.save(ctx, data.copy(smartRotate = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF00E5FF))
                )
            }

            Text("IN THIS STACK (${data.widgetTypes.size})", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(data.widgetTypes) { idx, typeId ->
                    val name = XosCore28Catalog.entries.firstOrNull { it.id == typeId }?.title
                        ?: WidgetCatalog.find(typeId)?.name
                        ?: typeId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(0.08f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (idx > 0) {
                                Icon(Icons.Rounded.ArrowUpward, "Move up", tint = Color.White.copy(0.8f), modifier = Modifier.size(18.dp).clickable {
                                    val copy = data.widgetTypes.toMutableList()
                                    val item = copy.removeAt(idx)
                                    copy.add(idx - 1, item)
                                    SmartStackStore.save(ctx, data.copy(widgetTypes = copy))
                                })
                            }
                            if (idx < data.widgetTypes.lastIndex) {
                                Icon(Icons.Rounded.ArrowDownward, "Move down", tint = Color.White.copy(0.8f), modifier = Modifier.size(18.dp).clickable {
                                    val copy = data.widgetTypes.toMutableList()
                                    val item = copy.removeAt(idx)
                                    copy.add(idx + 1, item)
                                    SmartStackStore.save(ctx, data.copy(widgetTypes = copy))
                                })
                            }
                            if (data.widgetTypes.size > 2) {
                                Icon(Icons.Rounded.Delete, "Remove", tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp).clickable {
                                    SmartStackStore.save(ctx, data.copy(widgetTypes = data.widgetTypes - typeId))
                                })
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text("ADD TO STACK", color = Color.White.copy(0.65f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                val available = XosCore28Catalog.entries.filter { it.id !in data.widgetTypes && it.id != "custom_6" }
                itemsIndexed(available) { _, spec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(0.04f))
                            .clickable {
                                SmartStackStore.save(ctx, data.copy(widgetTypes = data.widgetTypes + spec.id))
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(spec.icon, null, tint = spec.accent, modifier = Modifier.size(18.dp))
                            Text(spec.title, color = Color.White, fontSize = 13.sp)
                        }
                        Icon(Icons.Rounded.Add, "Add", tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
