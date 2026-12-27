package com.xos20.launcher.iosapps

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private data class CalEvent(val id: String, val dayKey: String, val title: String, val time: String, val colorArgb: Long)

private object IosCalendarStore {
    private const val PREF = "xos_ios_calendar_v1"
    private const val KEY = "events_json"

    fun load(ctx: Context, todayKey: String): List<CalEvent> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null)
        val seed = listOf(
            CalEvent("c1", todayKey, "Design Sync", "10:00 AM", 0xFFFF3B30),
            CalEvent("c2", todayKey, "Coffee Break", "3:30 PM", 0xFF007AFF)
        )
        if (raw.isNullOrBlank()) return seed
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(CalEvent(o.getString("id"), o.getString("day"), o.getString("title"), o.getString("time"), o.optLong("color", 0xFFFF3B30)))
                }
            }
        }.getOrElse { seed }
    }

    fun save(ctx: Context, events: List<CalEvent>) {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id); put("day", e.dayKey); put("title", e.title); put("time", e.time); put("color", e.colorArgb)
            })
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

@Composable
fun XosCalendarApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val cal = remember { Calendar.getInstance() }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val todayDay = cal.get(Calendar.DAY_OF_MONTH)
    var selectedDay by remember { mutableIntStateOf(todayDay) }
    val todayKey = "$year-${month + 1}-$todayDay"
    val selectedKey = "$year-${month + 1}-$selectedDay"

    val events = remember { mutableStateListOf<CalEvent>().apply { addAll(IosCalendarStore.load(ctx, todayKey)) } }
    var showAdd by remember { mutableStateOf(false) }
    var evTitle by remember { mutableStateOf("") }
    var evTime by remember { mutableStateOf("11:00 AM") }

    val monthName = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time) }
    val daysInMonth = remember { cal.getActualMaximum(Calendar.DAY_OF_MONTH) }
    val firstDow = remember {
        val c = Calendar.getInstance().apply { set(year, month, 1) }
        c.get(Calendar.DAY_OF_WEEK) - 1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_calendar_root")
    ) {
        IosLiquidNavBar(
            title = monthName,
            onBack = onBack,
            accentColor = IosAppPalette.SystemRed,
            trailing = {
                IosLiquidCapsuleButton(
                    label = "Add",
                    icon = Icons.Rounded.Add,
                    onClick = { showAdd = true },
                    accentColor = IosAppPalette.SystemRed,
                    primary = true
                )
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(IosAppPalette.LightCard)
                .padding(14.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(d, color = IosAppPalette.LightTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val totalCells = firstDow + daysInMonth
            val rows = (totalCells + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    for (c in 0 until 7) {
                        val dayNum = r * 7 + c - firstDow + 1
                        if (dayNum !in 1..daysInMonth) {
                            Spacer(Modifier.weight(1f).height(38.dp))
                        } else {
                            val isSel = dayNum == selectedDay
                            val isToday = dayNum == todayDay
                            val hasEv = events.any { it.dayKey == "$year-${month + 1}-$dayNum" }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isSel) IosAppPalette.SystemRed else Color.Transparent)
                                    .clickable { selectedDay = dayNum },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    "$dayNum",
                                    color = when {
                                        isSel -> Color.White
                                        isToday -> IosAppPalette.SystemRed
                                        else -> IosAppPalette.LightTextPrimary
                                    },
                                    fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                                if (hasEv) {
                                    Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSel) Color.White else IosAppPalette.SystemRed))
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            "Events on Day $selectedDay",
            color = IosAppPalette.LightTextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )

        val dayEvents = events.filter { it.dayKey == selectedKey }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (dayEvents.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No events scheduled", color = IosAppPalette.LightTextSecondary)
                    }
                }
            } else {
                items(dayEvents, key = { it.id }) { ev ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(4.dp).height(34.dp).clip(CircleShape).background(Color(ev.colorArgb)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(ev.title, fontWeight = FontWeight.SemiBold, color = IosAppPalette.LightTextPrimary, fontSize = 16.sp)
                            Text(ev.time, color = IosAppPalette.LightTextSecondary, fontSize = 13.sp)
                        }
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete event",
                            tint = IosAppPalette.LightTextSecondary,
                            modifier = Modifier.clickable {
                                events.removeAll { it.id == ev.id }
                                IosCalendarStore.save(ctx, events)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = evTitle, onValueChange = { evTitle = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = evTime, onValueChange = { evTime = it }, label = { Text("Time") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (evTitle.isNotBlank()) {
                        events.add(CalEvent("c_${System.currentTimeMillis()}", selectedKey, evTitle.trim(), evTime.trim(), 0xFFFF3B30))
                        IosCalendarStore.save(ctx, events)
                        evTitle = ""; showAdd = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

private data class IosReminderTask(val id: String, val title: String, val bucket: String, val flagged: Boolean, val done: Boolean)

private object IosRemindersV2Store {
    private const val PREF = "xos_ios_reminders_v2"
    private const val KEY = "items_json"

    private fun seed() = listOf(
        IosReminderTask("r1", "Review Liquid Glass motion curves", "Today", true, false),
        IosReminderTask("r2", "Pick up groceries", "Today", false, false),
        IosReminderTask("r3", "Renew Apple Developer membership", "Scheduled", true, false),
        IosReminderTask("r4", "Backup device preferences", "Scheduled", false, true)
    )

    fun load(ctx: Context): List<IosReminderTask> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw.isNullOrBlank()) return seed()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(IosReminderTask(o.getString("id"), o.getString("title"), o.optString("bucket", "Today"), o.optBoolean("flagged", false), o.optBoolean("done", false)))
                }
            }
        }.getOrElse { seed() }
    }

    fun save(ctx: Context, list: List<IosReminderTask>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id); put("title", t.title); put("bucket", t.bucket); put("flagged", t.flagged); put("done", t.done)
            })
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

@Composable
fun XosRemindersAppV2(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val items = remember { mutableStateListOf<IosReminderTask>().apply { addAll(IosRemindersV2Store.load(ctx)) } }
    var filter by remember { mutableStateOf("Today") }
    var showAdd by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_reminders_root")
    ) {
        IosLiquidNavBar(
            title = "Reminders",
            onBack = onBack,
            trailing = {
                IosLiquidCapsuleButton(
                    label = "New Reminder",
                    icon = Icons.Rounded.Add,
                    onClick = { showAdd = true },
                    primary = true
                )
            }
        )

        val todayCount = items.count { it.bucket == "Today" && !it.done }
        val schedCount = items.count { it.bucket == "Scheduled" && !it.done }
        val allCount = items.count { !it.done }
        val flagCount = items.count { it.flagged && !it.done }

        // 2x2 iOS Smart Summary Tiles
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReminderSmartCard("Today", todayCount, IosAppPalette.SystemBlue, Icons.Rounded.CalendarMonth, filter == "Today", Modifier.weight(1f)) { filter = "Today" }
                ReminderSmartCard("Scheduled", schedCount, IosAppPalette.SystemRed, Icons.Rounded.Schedule, filter == "Scheduled", Modifier.weight(1f)) { filter = "Scheduled" }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReminderSmartCard("All", allCount, Color(0xFF1C1C1E), Icons.Rounded.List, filter == "All", Modifier.weight(1f)) { filter = "All" }
                ReminderSmartCard("Flagged", flagCount, IosAppPalette.SystemOrange, Icons.Rounded.Flag, filter == "Flagged", Modifier.weight(1f)) { filter = "Flagged" }
            }
        }

        val visible = items.filter {
            when (filter) {
                "Today" -> it.bucket == "Today"
                "Scheduled" -> it.bucket == "Scheduled"
                "Flagged" -> it.flagged
                else -> true
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(visible, key = { it.id }) { task ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(IosAppPalette.LightCard)
                        .clickable {
                            val idx = items.indexOfFirst { it.id == task.id }
                            if (idx >= 0) {
                                items[idx] = items[idx].copy(done = !items[idx].done)
                                IosRemindersV2Store.save(ctx, items)
                            }
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (task.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Toggle",
                        tint = if (task.done) IosAppPalette.SystemBlue else IosAppPalette.LightTextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        task.title,
                        color = if (task.done) IosAppPalette.LightTextSecondary else IosAppPalette.LightTextPrimary,
                        textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                        fontSize = 15.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (task.flagged) Icon(Icons.Rounded.Flag, contentDescription = null, tint = IosAppPalette.SystemOrange, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Reminder") },
            text = { OutlinedTextField(value = titleInput, onValueChange = { titleInput = it }, label = { Text("Title") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (titleInput.isNotBlank()) {
                        items.add(0, IosReminderTask("r_${System.currentTimeMillis()}", titleInput.trim(), if (filter == "Scheduled") "Scheduled" else "Today", false, false))
                        IosRemindersV2Store.save(ctx, items)
                        titleInput = ""; showAdd = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ReminderSmartCard(
    title: String,
    count: Int,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) color else IosAppPalette.LightCard)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(if (selected) Color.White.copy(alpha = 0.24f) else color),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text("$count", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else IosAppPalette.LightTextPrimary)
        }
        Spacer(Modifier.height(6.dp))
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (selected) Color.White else IosAppPalette.LightTextSecondary)
    }
}

private data class FreeformStroke(val points: List<Offset>, val color: Color, val width: Float)

@Composable
fun XosFreeformApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val strokes = remember { mutableStateListOf<FreeformStroke>() }
    val activePoints = remember { mutableStateListOf<Offset>() }
    var penColor by remember { mutableStateOf(IosAppPalette.SystemBlue) }
    var strokeWidth by remember { mutableFloatStateOf(7f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightCard)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_freeform_root")
    ) {
        IosLiquidNavBar(
            title = "Freeform",
            onBack = onBack,
            trailing = {
                IosLiquidCapsuleButton(
                    label = "Undo",
                    icon = Icons.Rounded.Undo,
                    onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                    primary = false
                )
                IosLiquidCapsuleButton(
                    label = "Clear",
                    onClick = { strokes.clear() },
                    accentColor = IosAppPalette.SystemRed,
                    primary = false
                )
            }
        )

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFFFAFAFC))
                .pointerInput(penColor, strokeWidth) {
                    detectDragGestures(
                        onDragStart = { start ->
                            activePoints.clear()
                            activePoints.add(start)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            activePoints.add(change.position)
                        },
                        onDragEnd = {
                            if (activePoints.isNotEmpty()) {
                                strokes.add(FreeformStroke(activePoints.toList(), penColor, strokeWidth))
                                activePoints.clear()
                            }
                        }
                    )
                }
        ) {
            val step = 36f
            var y = step
            while (y < size.height) {
                var x = step
                while (x < size.width) {
                    drawCircle(Color(0xFFD6D6DC), radius = 1.6f, center = Offset(x, y))
                    x += step
                }
                y += step
            }

            fun drawOne(pts: List<Offset>, c: Color, w: Float) {
                if (pts.size < 2) return
                val p = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                drawPath(p, color = c, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            strokes.forEach { drawOne(it.points, it.color, it.width) }
            drawOne(activePoints, penColor, strokeWidth)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(IosAppPalette.LightGroupedBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(IosAppPalette.SystemBlue, IosAppPalette.SystemGreen, IosAppPalette.SystemOrange, IosAppPalette.SystemRed, IosAppPalette.SystemPurple, Color.Black).forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(if (penColor == c) 3.dp else 0.dp, Color.White, CircleShape)
                            .clickable { penColor = c }
                    )
                }
            }
            IosLiquidGlassSlider(value = strokeWidth, onValueChange = { strokeWidth = it }, valueRange = 3f..20f)
        }
    }
}

/**
 * Pure RFC 6238 HMAC-SHA1 6-digit TOTP generator verified by unit tests.
 */
object TotpGenerator {
    private const val BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun decodeBase32(input: String): ByteArray {
        val cleaned = input.uppercase(Locale.US).filter { it in BASE32 }
        if (cleaned.isEmpty()) return ByteArray(0)
        val out = ArrayList<Byte>((cleaned.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in cleaned) {
            val val5 = BASE32.indexOf(ch)
            buffer = (buffer shl 5) or val5
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }

    fun generateTotp(secretBase32: String, epochSeconds: Long, periodSeconds: Long = 30L): String {
        val key = decodeBase32(secretBase32)
        if (key.isEmpty()) return "000000"
        val counter = epochSeconds / periodSeconds
        val msg = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val hash = mac.doFinal(msg)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val otp = binary % 1_000_000
        return otp.toString().padStart(6, '0')
    }
}

private data class IosCredential(val id: String, val service: String, val user: String, val password: String, val totpSecret: String)

@Composable
fun XosPasswordsApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val creds = remember {
        mutableStateListOf(
            IosCredential("p1", "Apple Account", "alex@icloud.com", "Liquid!Glass26", "JBSWY3DPEHPK3PXP"),
            IosCredential("p2", "GitHub", "alex-dev", "gh_Key94#Xos", "GEZDGNBVGY3TQOJQ"),
            IosCredential("p3", "Studio Wi-Fi", "XOS-Lab-5G", "StudioGlass#2026", "")
        )
    }
    var epochSec by remember { mutableIntStateOf((System.currentTimeMillis() / 1000L).toInt()) }
    var revealId by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var svc by remember { mutableStateOf("") }
    var usr by remember { mutableStateOf("") }
    var pwd by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            epochSec = (System.currentTimeMillis() / 1000L).toInt()
            kotlinx.coroutines.delay(1000)
        }
    }
    val remaining = 30 - (epochSec % 30)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_passwords_root")
    ) {
        IosLiquidNavBar(
            title = "Passwords",
            onBack = onBack,
            trailing = {
                IosLiquidCapsuleButton(label = "Add", icon = Icons.Rounded.Add, onClick = { showAdd = true }, primary = true)
            }
        )

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(IosAppPalette.LightCard).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = IosAppPalette.SystemBlue)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("${creds.size}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("All Passwords", fontSize = 12.sp, color = IosAppPalette.LightTextSecondary)
                }
            }
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(IosAppPalette.LightCard).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = IosAppPalette.SystemGreen)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("${remaining}s", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("2FA Code Window", fontSize = 12.sp, color = IosAppPalette.LightTextSecondary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(creds, key = { it.id }) { c ->
                val revealed = revealId == c.id
                val totp = if (c.totpSecret.isNotBlank()) TotpGenerator.generateTotp(c.totpSecret, epochSec.toLong()) else null
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.service, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(c.user, fontSize = 13.sp, color = IosAppPalette.LightTextSecondary)
                        }
                        Icon(
                            if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle password visibility",
                            tint = IosAppPalette.SystemBlue,
                            modifier = Modifier.clickable { revealId = if (revealed) null else c.id }
                        )
                        Spacer(Modifier.width(12.dp))
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy password",
                            tint = IosAppPalette.SystemBlue,
                            modifier = Modifier.clickable {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("password", c.password))
                                Toast.makeText(ctx, "Copied password for ${c.service}", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    Text(if (revealed) c.password else "••••••••••••", color = IosAppPalette.LightTextPrimary, fontWeight = FontWeight.Medium)
                    if (totp != null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Verification Code: ${totp.take(3)} ${totp.takeLast(3)}", color = IosAppPalette.SystemBlue, fontWeight = FontWeight.Bold)
                            Text("${remaining}s", color = IosAppPalette.LightTextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Save Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = svc, onValueChange = { svc = it }, label = { Text("Website or App") }, singleLine = true)
                    OutlinedTextField(value = usr, onValueChange = { usr = it }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(value = pwd, onValueChange = { pwd = it }, label = { Text("Password") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (svc.isNotBlank() && pwd.isNotBlank()) {
                        creds.add(0, IosCredential("p_${System.currentTimeMillis()}", svc.trim(), usr.trim(), pwd, "JBSWY3DPEHPK3PXP"))
                        svc = ""; usr = ""; pwd = ""; showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

private data class IosShortcutCard(val id: String, val title: String, val subtitle: String, val colorArgb: Long, val actionKey: String)

@Composable
fun XosShortcutsApp(
    onBack: () -> Unit,
    onToggleTorch: () -> Unit = {},
    onOpenBuiltin: (String) -> Unit = {}
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val shortcuts = remember {
        listOf(
            IosShortcutCard("sc1", "Toggle Flashlight", "Hardware torch beam", 0xFFFF9500, "torch"),
            IosShortcutCard("sc2", "Launch Camera", "Quick photo capture", 0xFF007AFF, "camera"),
            IosShortcutCard("sc3", "Open XArena", "Gaming Cockpit & FPS", 0xFFAF52DE, "xarena"),
            IosShortcutCard("sc4", "Launcher Settings", "System & Liquid Glass", 0xFF5856D6, "settings"),
            IosShortcutCard("sc5", "Wi-Fi Settings", "Network quick jump", 0xFF34C759, "wifi"),
            IosShortcutCard("sc6", "Voice Memos", "Start audio studio", 0xFFFF3B30, "recorder")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_shortcuts_root")
    ) {
        IosLiquidNavBar(title = "Shortcuts", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(shortcuts.chunked(2)) { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { sc ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(sc.colorArgb))
                                .clickable {
                                    when (sc.actionKey) {
                                        "torch" -> {
                                            onToggleTorch()
                                            Toast.makeText(ctx, "Toggled Flashlight", Toast.LENGTH_SHORT).show()
                                        }
                                        "wifi" -> runCatching {
                                            ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                        else -> onOpenBuiltin(sc.actionKey)
                                    }
                                }
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                            Text(sc.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(sc.subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
