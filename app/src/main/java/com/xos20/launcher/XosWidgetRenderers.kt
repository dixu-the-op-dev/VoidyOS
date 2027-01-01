package com.xos20.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.ui.platform.testTag
import com.xos20.launcher.liquidglass.LiquidGlassManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import coil.compose.AsyncImage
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Distinct per-template widget renderers across all 10 categories (200+ widget IDs).
 * Adapts layout automatically using BoxWithConstraints for 2x1, 2x2, 4x1, 4x2, and resized spans.
 */

@Composable
private fun widgetFg(): Color = LocalContentColor.current

@Composable
private fun widgetSubFg(alpha: Float = 0.72f): Color {
    val fg = LocalContentColor.current
    return if (fg == Color.White) Color.White.copy(alpha = alpha) else Color(0xFF334155).copy(alpha = (alpha + 0.16f).coerceAtMost(0.95f))
}

@Composable
private fun widgetTrackFg(): Color {
    val fg = LocalContentColor.current
    return if (fg == Color.White) Color.White.copy(alpha = 0.20f) else Color(0xFF0F172A).copy(alpha = 0.14f)
}

@Composable
private fun widgetAccentFg(onLightBg: Color, onDarkBg: Color = onLightBg): Color =
    if (LocalContentColor.current == Color.White) onDarkBg else onLightBg

@Composable
internal fun RenderClockVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    ctx: Context? = null,
    instanceId: String = "",
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    val storeVer = WidgetInstanceStore.version
    val instCfg = remember(ctx, instanceId, storeVer) {
        if (ctx != null && instanceId.isNotBlank()) WidgetInstanceStore.get(ctx, instanceId)
        else WidgetInstanceConfig(instanceId)
    }
    val needsSecondsTick = idx in listOf(1, 7, 8, 9, 10, 15, 16, 18, 20, 21) || idx !in listOf(0, 2, 3, 4, 5, 6, 11, 12, 13, 14, 17, 22)
    val now by rememberTick(if (needsSecondsTick) 1000L else 15_000L)
    val cal = remember(now, instCfg.timeZoneId) {
        val tz = if (instCfg.timeZoneId.isNotBlank()) TimeZone.getTimeZone(instCfg.timeZoneId) else TimeZone.getDefault()
        Calendar.getInstance(tz).apply { timeInMillis = now }
    }
    val rawHour = if (instCfg.use24Hour) cal.get(Calendar.HOUR_OF_DAY) else cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    val hh = "%02d".format(rawHour)
    val mm = "%02d".format(cal.get(Calendar.MINUTE))
    val ss = "%02d".format(cal.get(Calendar.SECOND))
    val dateStr = remember(now / 60000, instCfg.timeZoneId) {
        val fmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        if (instCfg.timeZoneId.isNotBlank()) fmt.timeZone = TimeZone.getTimeZone(instCfg.timeZoneId)
        fmt.format(Date(now))
    }
    val customAccent = remember(instCfg.accentHex) {
        if (instCfg.accentHex != 0L) Color(instCfg.accentHex) else Color(0xFF38BDF8)
    }
    val fg = widgetFg()
    val subFg = widgetSubFg()
    val trackFg = widgetTrackFg()
    val cyanAccent = widgetAccentFg(Color(0xFF0284C7), Color(0xFF38BDF8))
    val resolvedCustomAccent = if (instCfg.accentHex != 0L) customAccent else cyanAccent

    when (idx) {
        2 -> AnalogClockWidget(instanceId = instanceId, templateId = template?.id ?: "clock_2") // Minimal Analog Clock
        3 -> { // Large Typography Clock
            BoxWithConstraints(
                modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = resolvedCustomAccent).padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                val bigSize = if (maxWidth > 220.dp && maxHeight > 110.dp) 52.sp else 32.sp
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$hh:$mm", color = fg, fontSize = bigSize, fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
                    Text((instCfg.customTitle.ifBlank { dateStr }).uppercase(), color = resolvedCustomAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                }
            }
        }
        4, 5, 19 -> { // World / Dual Timezone / Multi-City GMT Clock
            val cities = remember(now / 60000) {
                val fmt = { tz: String ->
                    SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone(tz) }.format(Date(now))
                }
                listOf("London" to fmt("Europe/London"), "New York" to fmt("America/New_York"), "Tokyo" to fmt("Asia/Tokyo"))
            }
            val worldTint = widgetAccentFg(Color(0xFF1D4ED8), Color(0xFF93C5FD))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = worldTint).padding(14.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(template?.name ?: "World Clock", color = worldTint, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Icon(Icons.Rounded.Public, null, tint = worldTint, modifier = Modifier.size(16.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        cities.take(if (idx == 5) 2 else 3).forEach { (city, t) ->
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(city, color = subFg, fontSize = 10.sp, maxLines = 1)
                                Text(t, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
        6 -> { // Flip Clock Classic
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = fg.copy(0.45f)).padding(12.dp), contentAlignment = Alignment.Center) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(hh, mm).forEach { unit ->
                        Box(
                            Modifier.weight(1f).aspectRatio(0.95f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF141820)).border(1.dp, Color.White.copy(0.2f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black.copy(0.7f)))
                            Text(unit, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
        7 -> { // Gradient Theme Clock
            val palette = VoidLauncherThemeStore.activePalette
            val gCols = if (fg == Color.White) listOf(palette.accent, palette.rim.copy(alpha = 0.85f)) else listOf(palette.accentOnLight, Color(0xFF475569))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = palette.rim).padding(14.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "$hh:$mm",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = androidx.compose.ui.text.TextStyle(
                            brush = Brush.linearGradient(gCols)
                        )
                    )
                    Text(":$ss  •  $dateStr", color = subFg, fontSize = 11.sp)
                }
            }
        }
        9, 20 -> { // Compact Capsule / Zenith Minimalist Time (2x1 or 4x1)
            val palette = VoidLauncherThemeStore.activePalette
            val pulseCol = widgetAccentFg(palette.accentOnLight, palette.accent)
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = pulseCol).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("$hh:$mm", color = fg, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(dateStr, color = subFg, fontSize = 11.sp)
                    }
                    Text("+$ss s", color = pulseCol, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }
        11 -> { // Alarm Summary Widget
            var alarmOn by remember { mutableStateOf(true) }
            val alarmTint = widgetAccentFg(Color(0xFFD97706), Color(0xFFFFAB40))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = alarmTint).clickable { alarmOn = !alarmOn }.padding(12.dp)) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("07:00 AM", color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(if (alarmOn) "Weekdays • Active" else "Alarm Muted", color = if (alarmOn) alarmTint else subFg, fontSize = 10.5.sp)
                    }
                    Icon(if (alarmOn) Icons.Rounded.AlarmOn else Icons.Rounded.AlarmOff, null, tint = if (alarmOn) alarmTint else subFg, modifier = Modifier.size(24.dp))
                }
            }
        }
        12 -> { // Precision Interactive Stopwatch
            var running by remember { mutableStateOf(false) }
            var elapsedMs by remember { mutableStateOf(0L) }
            LaunchedEffect(running) {
                var last = System.currentTimeMillis()
                while (running) {
                    delay(80)
                    val cur = System.currentTimeMillis()
                    elapsedMs += (cur - last)
                    last = cur
                }
            }
            val secs = (elapsedMs / 1000) % 60
            val mins = (elapsedMs / 60000) % 60
            val tenths = (elapsedMs % 1000) / 100
            val swAccent = widgetAccentFg(Color(0xFF0284C7), Color(0xFF22D3EE))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = swAccent).padding(12.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("STOPWATCH", color = swAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("%02d:%02d.%d".format(mins, secs, tenths), color = fg, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.clip(CircleShape).background(if (running) Color(0xFFFF9100) else Color(0xFF00E676)).clickable { running = !running }.padding(horizontal = 12.dp, vertical = 4.dp)) {
                            Text(if (running) "Pause" else "Start", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.clip(CircleShape).background(trackFg).clickable { running = false; elapsedMs = 0L }.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("Reset", color = fg, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        13 -> { // Countdown Timer
            var remainingSec by remember { mutableIntStateOf(300) }
            var running by remember { mutableStateOf(false) }
            LaunchedEffect(running) {
                while (running && remainingSec > 0) {
                    delay(1000)
                    remainingSec--
                    if (remainingSec == 0) running = false
                }
            }
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = Color(0xFFFF7043)).padding(12.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TIMER", color = widgetAccentFg(Color(0xFFEA580C), Color(0xFFFF7043)), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("%02d:%02d".format(remainingSec / 60, remainingSec % 60), color = fg, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.clip(CircleShape).background(Color(0xFFFF7043)).clickable { running = !running }.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text(if (running) "Stop" else "Go", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.clip(CircleShape).background(trackFg).clickable { remainingSec += 60 }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text("+1m", color = fg, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        14 -> { // Clock + Weather Combo
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = cyanAccent).padding(14.dp)) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("$hh:$mm", color = fg, fontSize = 36.sp, fontWeight = FontWeight.Black)
                        Text(dateStr, color = subFg, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Icon(Icons.Rounded.WbSunny, null, tint = widgetAccentFg(Color(0xFFD97706), Color(0xFFFFD54F)), modifier = Modifier.size(28.dp))
                        Text("24°C • Clear", color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        16 -> { // Binary Matrix Clock
            val hVal = cal.get(Calendar.HOUR_OF_DAY)
            val mVal = cal.get(Calendar.MINUTE)
            val sVal = cal.get(Calendar.SECOND)
            val binAccent = widgetAccentFg(Color(0xFF059669), Color(0xFF00E676))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = binAccent).padding(12.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BINARY • $hh:$mm:$ss", color = binAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    listOf(hVal, mVal, sVal).forEach { num ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (bit in 5 downTo 0) {
                                val lit = ((num shr bit) and 1) == 1
                                Box(Modifier.size(13.dp).clip(CircleShape).background(if (lit) binAccent else trackFg))
                            }
                        }
                    }
                    Text("H / M / S BITS", color = subFg, fontSize = 9.sp)
                }
            }
        }
        17 -> { // Retro Nixie Tube Clock
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = Color(0xFFFF6D00)).padding(12.dp), contentAlignment = Alignment.Center) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    "$hh$mm".forEachIndexed { idxCh, ch ->
                        Box(
                            Modifier.width(34.dp).height(50.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1A0F0A)).border(1.dp, Color(0xFFFF6D00).copy(0.55f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(ch.toString(), color = Color(0xFFFF9E40), fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        if (idxCh == 1) Text(":", color = widgetAccentFg(Color(0xFFEA580C), Color(0xFFFF9E40)), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        22 -> { // iOS 26 Oversized Translucent Home Widget
            val resolvedColor = if (instCfg.accentHex == 0L) XosClockOptions.COLOR_AUTO_BW else instCfg.accentHex
            val lightBg = fg != Color.White
            val boxAlign = when (instCfg.clockAlignment) {
                0 -> Alignment.CenterStart
                2 -> Alignment.CenterEnd
                else -> Alignment.Center
            }
            BoxWithConstraints(
                modifier
                    .fillMaxSize()
                    .widgetMaterialSurface(material, 28.dp, rimAccent = resolvedCustomAccent)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = boxAlign
            ) {
                val baseFitScale = minOf(maxWidth.value / 285f, maxHeight.value / 215f).coerceIn(0.45f, 1.30f)
                val maxSafeWidgetStretch = (maxHeight.value / (140f * baseFitScale)).coerceIn(0.90f, 2.05f)
                val effectiveStretch = instCfg.clockVerticalStretch.coerceIn(0.85f, maxSafeWidgetStretch)
                XosUnifiedDigitalClock(
                    params = XosClockRenderParams(
                        style = 6,
                        fontIndex = instCfg.clockFontIndex,
                        appearance = instCfg.clockAppearance,
                        colorHex = resolvedColor,
                        scale = baseFitScale,
                        verticalStretch = effectiveStretch,
                        opacity = instCfg.clockOpacity,
                        weight = instCfg.clockWeight,
                        alignment = instCfg.clockAlignment,
                        dateStyle = instCfg.clockDateStyle,
                        use24Hour = instCfg.use24Hour,
                        datePosition = if (instCfg.clockShowDate) 0 else 3,
                        lightWallpaper = lightBg
                    ),
                    timeMillis = now
                )
            }
        }
        else -> { // Distinct Glass Clocks (1, 8, 10, 15, 18, 21)
            val defaultAccent = if (fg == Color.White) {
                listOf(Color(0xFF00E5FF), Color(0xFF818CF8), Color(0xFF34D399), Color(0xFFF472B6), Color(0xFFFBBF24))[idx % 5]
            } else {
                listOf(Color(0xFF0284C7), Color(0xFF4F46E5), Color(0xFF059669), Color(0xFFDB2777), Color(0xFFD97706))[idx % 5]
            }
            val accent = if (instCfg.accentHex != 0L) customAccent else defaultAccent
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = accent).padding(14.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(instCfg.customTitle.ifBlank { template?.name ?: "XOS Clock" }, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.Schedule, null, tint = accent, modifier = Modifier.size(16.dp))
                    }
                    Text("$hh:$mm:$ss", color = fg, fontSize = 25.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text(dateStr, color = subFg, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
internal fun RenderCalendarVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    val now by rememberTick(60000)
    val cal = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val monthName = remember(now) { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(now)) }
    val fg = widgetFg()
    val subFg = widgetSubFg()

    when (idx) {
        0 -> { // Monthly Calendar Grid
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = Color(0xFFFF5252)).padding(10.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(monthName.uppercase(), color = Color(0xFFEF4444), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    val startDay = (today - 6).coerceAtLeast(1)
                    val showDays = (startDay..minOf(daysInMonth, startDay + 13)).toList()
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        showDays.chunked(7).forEach { week ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                week.forEach { d ->
                                    val isToday = d == today
                                    Box(
                                        Modifier.size(19.dp).clip(CircleShape).background(if (isToday) Color(0xFFFF5252) else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("$d", color = if (isToday) Color.White else fg, fontSize = 10.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        6, 7, 8, 17 -> { // Interactive Checklist / Habit Tracker
            val checks = remember { mutableStateListOf(true, false, true, false) }
            val labels = remember(idx) {
                when (idx) {
                    8 -> listOf("Hydrate 2L", "Workout", "Read 20m", "Sleep 8h")
                    17 -> listOf("Morning Sync", "Code Review", "Build Check", "Ship")
                    else -> listOf("Review PR", "Deep Focus", "Gym Session", "Backup")
                }
            }
            val checkAccent = widgetAccentFg(Color(0xFF059669), Color(0xFF34D399))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = checkAccent).padding(12.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(template?.name ?: "Checklist", color = checkAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    labels.take(3).forEachIndexed { i, title ->
                        val done = checks[i]
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { checks[i] = !checks[i] }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (done) checkAccent else subFg, modifier = Modifier.size(15.dp))
                            Text(title, color = if (done) subFg else fg, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        9, 10 -> { // Pomodoro / Study Timer
            var secLeft by remember { mutableIntStateOf(25 * 60) }
            var active by remember { mutableStateOf(false) }
            LaunchedEffect(active) {
                while (active && secLeft > 0) { delay(1000); secLeft-- }
            }
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = Color(0xFFF43F5E)).padding(12.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (idx == 9) "POMODORO" else "STUDY SESSION", color = widgetAccentFg(Color(0xFFE11D48), Color(0xFFFB7185)), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("%02d:%02d".format(secLeft / 60, secLeft % 60), color = fg, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                    Box(Modifier.clip(CircleShape).background(Color(0xFFF43F5E)).clickable { active = !active }.padding(horizontal = 14.dp, vertical = 4.dp)) {
                        Text(if (active) "Pause" else "Focus", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        else -> {
            val accent = if (fg == Color.White) {
                listOf(Color(0xFFFF5252), Color(0xFF38BDF8), Color(0xFF10B981), Color(0xFFA855F7))[idx % 4]
            } else {
                listOf(Color(0xFFDC2626), Color(0xFF0284C7), Color(0xFF059669), Color(0xFF7C3AED))[idx % 4]
            }
            val weekday = SimpleDateFormat("EEE", Locale.getDefault()).format(Date(now)).uppercase()
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = accent).padding(12.dp)) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(template?.name ?: "Calendar", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("$weekday $today", color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(monthName, color = subFg, fontSize = 11.sp)
                    }
                    Icon(Icons.Rounded.EventAvailable, null, tint = accent, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

@Composable
internal fun RenderWeatherVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    val fg = widgetFg()
    val subFg = widgetSubFg()
    val trackFg = widgetTrackFg()
    val accent = when {
        idx == 9 -> widgetAccentFg(Color(0xFF16A34A), Color(0xFF22C55E))
        idx == 11 -> widgetAccentFg(Color(0xFF7C3AED), Color(0xFFC084FC))
        idx == 7 || idx == 8 -> widgetAccentFg(Color(0xFFD97706), Color(0xFFFBBF24))
        else -> widgetAccentFg(Color(0xFF0284C7), Color(0xFF38BDF8))
    }
    Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = accent).padding(13.dp)) {
        when (idx) {
            1, 2 -> { // Hourly or 7-Day Forecast
                val slots = if (idx == 1) listOf("Now" to "24°", "1P" to "26°", "3P" to "27°", "6P" to "23°")
                else listOf("Mon" to "25°", "Tue" to "27°", "Wed" to "23°", "Thu" to "22°", "Fri" to "26°")
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(template?.name ?: "Forecast", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        slots.forEach { (lbl, tmp) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(lbl, color = subFg, fontSize = 10.sp)
                                Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                                Text(tmp, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            9 -> { // Air Quality Index (AQI)
                val aqiCol = widgetAccentFg(Color(0xFF16A34A), Color(0xFF4ADE80))
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AQI", color = aqiCol, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("GOOD", color = aqiCol, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("28", color = fg, fontSize = 32.sp, fontWeight = FontWeight.Black)
                    LinearProgressIndicator(progress = { 0.22f }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = aqiCol, trackColor = trackFg)
                    Text("PM2.5 • Clean outdoor air", color = subFg, fontSize = 10.sp)
                }
            }
            11 -> { // Moon Phase Canvas
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("WAXING GIBBOUS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Canvas(Modifier.size(54.dp)) {
                        drawCircle(Color(0xFF334155))
                        drawCircle(Color(0xFFFDE68A), radius = size.minDimension * 0.42f)
                        drawCircle(Color(0xFF1E293B), radius = size.minDimension * 0.36f, center = Offset(center.x - size.width * 0.22f, center.y))
                    }
                    Text("Illumination 78%", color = subFg, fontSize = 11.sp)
                }
            }
            5, 7 -> { // Rain Probability / UV Gauge
                val pct = if (idx == 5) 0.15f else 0.62f
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (idx == 5) "Rain Chance" else "UV Index", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Icon(if (idx == 5) Icons.Rounded.WaterDrop else Icons.Rounded.WbSunny, null, tint = accent, modifier = Modifier.size(18.dp))
                    }
                    Text(if (idx == 5) "15%" else "6 HIGH", color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = accent, trackColor = trackFg)
                }
            }
            else -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(template?.name ?: "Weather", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("24°C", color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        when (idx) {
                            6 -> "Wind 14 km/h NW • Gusts 21 km/h"
                            8 -> "Sunrise 06:14 AM • Sunset 06:08 PM"
                            13 -> "Pressure 1016 hPa • Steady"
                            else -> "Sunny & Clear • H: 28° L: 19°"
                        },
                        color = subFg,
                        fontSize = 11.5.sp,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
internal fun RenderSystemVariant(
    ctx: Context,
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    ui: Ui,
    instanceId: String = "",
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    val storeVer = WidgetInstanceStore.version
    val instCfg = remember(ctx, instanceId, storeVer) {
        if (instanceId.isNotBlank()) WidgetInstanceStore.get(ctx, instanceId)
        else WidgetInstanceConfig(instanceId)
    }
    val fg = widgetFg()
    val subFg = widgetSubFg()
    val trackFg = widgetTrackFg()
    val tick by rememberTick(10_000L)
    val bm = remember { ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager }
    val batLevel = remember(tick) { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 82 }
    val stat = remember(tick) { StatFs(Environment.getDataDirectory().path) }
    val freeGb = stat.availableBytes / (1024f * 1024f * 1024f)
    val totalGb = stat.totalBytes / (1024f * 1024f * 1024f)
    val am = remember { ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }
    val memInfo = remember(tick) { ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) } }
    val availRamGb = memInfo.availMem / (1024f * 1024f * 1024f)
    val totalRamGb = (memInfo.totalMem / (1024f * 1024f * 1024f)).coerceAtLeast(1f)

    when (idx) {
        0, 1, 2 -> { // Battery Ring / Bar / Health
            val greenCol = widgetAccentFg(Color(0xFF059669), Color(0xFF00E676))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = greenCol).padding(13.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BatteryChargingFull, null, tint = greenCol, modifier = Modifier.size(22.dp))
                        Text("$batLevel%", color = greenCol, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    }
                    LinearProgressIndicator(progress = { (batLevel / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = greenCol, trackColor = trackFg)
                    Text(if (idx == 2) "Battery Health: Good • 34°C" else (template?.name ?: "Battery"), color = subFg, fontSize = 10.5.sp, maxLines = 1)
                }
            }
        }
        3, 18 -> { // Storage Monitor
            val usedFrac = (1f - freeGb / totalGb.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val blueCol = widgetAccentFg(Color(0xFF0284C7), Color(0xFF38BDF8))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = blueCol).padding(13.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Icon(Icons.Rounded.Storage, null, tint = blueCol, modifier = Modifier.size(22.dp))
                        Text("%.1f GB free".format(freeGb), color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress = { usedFrac }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = blueCol, trackColor = trackFg)
                    Text("Total %.0f GB Internal".format(totalGb), color = subFg, fontSize = 10.5.sp)
                }
            }
        }
        4, 19 -> { // RAM Usage & Cleaner
            val usedRamFrac = (1f - availRamGb / totalRamGb).coerceIn(0f, 1f)
            val palette = VoidLauncherThemeStore.activePalette
            val cyanCol = widgetAccentFg(palette.accentOnLight, palette.accent)
            Box(
                modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = cyanCol).clickable {
                    System.gc()
                    android.widget.Toast.makeText(ctx, "Memory optimized • %.1f GB free".format(availRamGb), android.widget.Toast.LENGTH_SHORT).show()
                }.padding(13.dp)
            ) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Icon(Icons.Rounded.Memory, null, tint = cyanCol, modifier = Modifier.size(22.dp))
                        Text("%.1f/%.1f GB".format(availRamGb, totalRamGb), color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress = { usedRamFrac }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = cyanCol, trackColor = trackFg)
                    Text("Tap to boost RAM (${(usedRamFrac * 100).roundToInt()}% used)", color = subFg, fontSize = 10.5.sp, maxLines = 1)
                }
            }
        }
        14 -> { // Interactive Brightness Slider Capsule
            var bri by remember { mutableFloatStateOf(runCatching { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.6f)) }
            val sunCol = widgetAccentFg(Color(0xFFD97706), Color(0xFFFFD600))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = sunCol).padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.BrightnessMedium, null, tint = sunCol, modifier = Modifier.size(20.dp))
                    Slider(
                        value = bri,
                        onValueChange = {
                            bri = it
                            if (Settings.System.canWrite(ctx)) Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (it * 255).toInt().coerceIn(1, 255))
                            else ui.act.window.attributes = ui.act.window.attributes.also { a -> a.screenBrightness = it.coerceIn(0.02f, 1f) }
                        },
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = fg, activeTrackColor = sunCol)
                    )
                }
            }
        }
        15 -> { // Interactive Volume Slider Capsule
            val audio = remember { ctx.getSystemService(AudioManager::class.java) }
            val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
            var vol by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVol.toFloat()) }
            val volCol = widgetAccentFg(com.xos20.launcher.iosapps.IosAppPalette.SystemBlue, com.xos20.launcher.iosapps.IosAppPalette.SystemBlue)
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = volCol).padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.VolumeUp, null, tint = volCol, modifier = Modifier.size(20.dp))
                    Slider(
                        value = vol,
                        onValueChange = {
                            vol = it
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVol).roundToInt(), 0)
                        },
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = fg, activeTrackColor = volCol)
                    )
                }
            }
        }
        16 -> { // Flashlight Quick Toggle
            val onCol = widgetAccentFg(Color(0xFFD97706), Color(0xFFFFD54F))
            Box(
                modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = if (Torch.on) onCol else fg.copy(0.45f)).clickable { Torch.toggle(ctx) }.padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Flashlight", color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(if (Torch.on) "ON" else "OFF", color = if (Torch.on) onCol else subFg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    com.xos20.launcher.iosapps.TorchSvgIcon(
                        isOn = Torch.on,
                        size = 26.dp,
                        onTint = onCol,
                        offTint = fg,
                        beamColor = onCol
                    )
                }
            }
        }
        12 -> { // Display Refresh Rate (Hz) switcher
            val dispRate = remember(tick) { DisplayHardwareInfo.get(ctx).currentRefreshRate }
            val rateCol = widgetAccentFg(Color(0xFF7C3AED), Color(0xFFA855F7))
            Box(
                modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = rateCol).clickable {
                    val next = (ui.cfg.refreshRate.v + 1) % 5
                    ui.cfg.refreshRate.set(next)
                    ui.act.applyDisplayRefreshRate(next)
                }.padding(12.dp)
            ) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("$dispRate Hz", color = fg, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("Tap to cycle rate", color = subFg, fontSize = 10.sp)
                    }
                    Icon(Icons.Rounded.Speed, null, tint = rateCol, modifier = Modifier.size(24.dp))
                }
            }
        }
        22 -> { // 1x1 One-Tap Lock Screen Widget
            val lockAccent = if (instCfg.accentHex != 0L) Color(instCfg.accentHex) else widgetAccentFg(com.xos20.launcher.iosapps.IosAppPalette.SystemBlue, com.xos20.launcher.iosapps.IosAppPalette.SystemBlue)
            Box(
                modifier
                    .fillMaxSize()
                    .widgetMaterialSurface(material, 22.dp, rimAccent = lockAccent)
                    .clickable { ui.lockScreen() }
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(lockAccent.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Lock Screen", tint = fg, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = instCfg.customTitle.ifBlank { "Lock" },
                        color = fg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
        else -> {
            val cm = remember { ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
            val netCaps = remember(tick) { cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) } }
            val online = netCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val sysCol = widgetAccentFg(Color(0xFF059669), Color(0xFF00E676))
            Box(modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = sysCol).padding(12.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(instCfg.customTitle.ifBlank { template?.name ?: "System Telemetry" }, color = sysCol, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                        Icon(if (online) Icons.Rounded.Wifi else Icons.Rounded.DevicesOther, null, tint = sysCol, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        when (idx) {
                            5, 17 -> "${Runtime.getRuntime().availableProcessors()} Cores • %.1f GB Free".format(availRamGb)
                            6 -> "${android.os.Build.MODEL} • Android ${android.os.Build.VERSION.RELEASE}"
                            7, 8, 9, 20 -> if (online) "Connected • Active" else "Offline"
                            else -> "Battery $batLevel% • RAM %.1f GB".format(availRamGb)
                        },
                        color = fg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
internal fun RenderMusicVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    ui: Ui,
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    val ctx = ui.act
    val notifs by NotifStore.items.collectAsState()
    val dynState by DynamicBarController.state.collectAsState()
    val liveMedia = remember(dynState) {
        dynState.cards.firstOrNull { it.kind == BarKind.MEDIA }
    }
    val track = notifs.firstOrNull { it.transport }
    val isPlaying = liveMedia?.isPlaying ?: (track != null)
    val trackTitle = liveMedia?.title?.ifBlank { null } ?: track?.title ?: "Ready to Play"
    val trackSubtitle = liveMedia?.subtitle?.ifBlank { null } ?: track?.text?.ifBlank { null } ?: "Tap Play or open Media"
    val albumArt = liveMedia?.artwork ?: track?.albumArt

    val spin by if (isPlaying && (idx == 2 || idx == 10)) {
        val inf = rememberInfiniteTransition(label = "vinyl")
        inf.animateFloat(0f, 360f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "spin")
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val fg = widgetFg()
    val subFg = widgetSubFg()
    val musicAccent = widgetAccentFg(Color(0xFFE11D48), Color(0xFFFA233B))

    Box(
        modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, rimAccent = musicAccent)
            .clickable { liveMedia?.onOpen?.invoke() }
            .padding(12.dp)
    ) {
        when (idx) {
            2 -> { // Vinyl Rotating Album Art
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(64.dp).graphicsLayer { rotationZ = spin }.clip(CircleShape).background(Color(0xFF141820)).border(2.dp, musicAccent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (albumArt != null) {
                            Image(
                                bitmap = albumArt.asImageBitmap(),
                                contentDescription = "Album art",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Box(Modifier.size(18.dp).clip(CircleShape).background(musicAccent))
                        }
                    }
                    Text(trackTitle, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            10 -> { // Music Waveform Visualizer
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(trackTitle, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.fillMaxWidth().height(24.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                        listOf(0.4f, 0.8f, 0.55f, 0.95f, 0.7f, 0.45f, 0.85f, 0.6f, 0.9f, 0.5f).forEachIndexed { i, h ->
                            val frac = (0.3f + 0.65f * kotlin.math.abs(sin((spin / 30f + i).toDouble()).toFloat())) * h
                            Box(Modifier.width(6.dp).fillMaxHeight(frac).clip(CircleShape).background(musicAccent))
                        }
                    }
                }
            }
            else -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(musicAccent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (albumArt != null) {
                                Image(
                                    bitmap = albumArt.asImageBitmap(),
                                    contentDescription = "Album art",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.MusicNote, null, tint = musicAccent, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(trackTitle, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(trackSubtitle, color = subFg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.GraphicEq, null, tint = musicAccent, modifier = Modifier.size(18.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            "Previous",
                            tint = fg,
                            modifier = Modifier.size(22.dp).clickable {
                                liveMedia?.prevAction?.invoke() ?: Sys.media(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                            }
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(musicAccent.copy(alpha = 0.20f))
                                .clickable {
                                    liveMedia?.onPrimaryAction?.invoke() ?: Sys.media(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                if (isPlaying) "Pause" else "Play",
                                tint = musicAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Icon(
                            Icons.Rounded.SkipNext,
                            "Next",
                            tint = fg,
                            modifier = Modifier.size(22.dp).clickable {
                                liveMedia?.nextAction?.invoke() ?: Sys.media(ctx, KeyEvent.KEYCODE_MEDIA_NEXT)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RenderCommunicationVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    ui: Ui,
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    val fg = widgetFg()
    val commAccent = widgetAccentFg(Color(0xFF0284C7), Color(0xFF00B0FF))
    Box(
        modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = commAccent).clickable {
            when (idx) {
                4, 8, 9, 10, 17 -> ui.act.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                11 -> ui.act.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_EMAIL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                else -> ui.launch(AppEntry(OWN, "dialer", "Phone", -1, 0))
            }
        }.padding(12.dp)
    ) {
        when (idx) {
            0 -> { // Favorite Contacts Avatars
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text("Favorite Contacts", color = commAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        listOf("Mom" to Color(0xFFEC4899), "Alex" to Color(0xFF3B82F6), "Dev" to Color(0xFF10B981), "Sam" to Color(0xFFF59E0B)).forEach { (name, col) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(col), contentAlignment = Alignment.Center) {
                                    Text(name.first().toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(name, color = fg, fontSize = 9.5.sp)
                            }
                        }
                    }
                }
            }
            else -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(template?.name ?: "Connect", color = commAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                        Icon(if (idx in listOf(4, 8, 9, 10, 17)) Icons.Rounded.Message else Icons.Rounded.Call, null, tint = commAccent, modifier = Modifier.size(18.dp))
                    }
                    Text("Tap to open", color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun RenderNoteVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    ui: Ui,
    instanceId: String = "",
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    val storeVer = WidgetInstanceStore.version
    val instCfg = remember(ui.act, instanceId, storeVer) {
        if (instanceId.isNotBlank()) WidgetInstanceStore.get(ui.act, instanceId)
        else WidgetInstanceConfig(instanceId)
    }
    val fg = widgetFg()
    val subFg = widgetSubFg(0.84f)
    val noteAccent = if (instCfg.accentHex != 0L) Color(instCfg.accentHex) else widgetAccentFg(Color(0xFFD97706), Color(0xFFFFAB40))
    val checked = remember { mutableStateListOf(false, true, false) }
    var count by remember { mutableIntStateOf(12) }
    Box(
        modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = noteAccent).clickable {
            if (idx == 14) count++ else ui.launch(AppEntry(OWN, "notes", "Notes", -1, 0))
        }.padding(12.dp)
    ) {
        when (idx) {
            2, 6 -> { // Grocery / Goal Checklist
                val rows = if (idx == 2) listOf("Coffee Beans", "Avocados", "Oat Milk") else listOf("Standup 10AM", "Finish Feature", "Run 5km")
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(instCfg.customTitle.ifBlank { template?.name ?: "List" }, color = noteAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    rows.forEachIndexed { i, t ->
                        Row(Modifier.clickable { checked[i] = !checked[i] }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(if (checked[i]) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (checked[i]) widgetAccentFg(Color(0xFF059669), Color(0xFF00E676)) else subFg, modifier = Modifier.size(14.dp))
                            Text(t, color = fg, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }
                }
            }
            14 -> { // Workout Reps Counter
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(instCfg.customTitle.ifBlank { "REPS COUNTER" }, color = noteAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("$count reps", color = fg, fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("+1", color = noteAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            else -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(instCfg.customTitle.ifBlank { template?.name ?: "Note" }, color = noteAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.NoteAlt, null, tint = noteAccent, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        instCfg.noteText.ifBlank { "Tap to open Notes & Reminders" },
                        color = subFg,
                        fontSize = 11.5.sp,
                        maxLines = 3
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RenderPhotoVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    ui: Ui,
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: ""),
    instanceId: String = template?.id ?: "photo_$idx"
) {
    val ctx = ui.act
    val cfgVer by PhotosWidgetConfigStore.version.collectAsState()
    val cfg = remember(ctx, instanceId, cfgVer) { PhotosWidgetConfigStore.get(ctx, instanceId) }
    var showConfig by remember { mutableStateOf(false) }

    val drawables = remember {
        listOf(
            com.example.R.drawable.img_voidui_flagship_wp,
            com.example.R.drawable.wp_bugatti_bolide_default,
            com.example.R.drawable.img_bugatti_white_wp,
            com.example.R.drawable.wp_tanjiro_clean,
            com.example.R.drawable.wp_giyu_overlook,
            com.example.R.drawable.wp_mountain_sunset,
            com.example.R.drawable.wp_anime_forest,
            com.example.R.drawable.wp_aurora_nebula,
            com.example.R.drawable.wp_bronze_ribbon
        )
    }
    val poolSize = if (cfg.uris.isNotEmpty()) cfg.uris.size else drawables.size
    var photoIdx by remember(instanceId, idx, cfg.currentIndex, poolSize) {
        mutableIntStateOf((if (cfg.uris.isNotEmpty() || cfg.currentIndex > 0) cfg.currentIndex else idx) % poolSize.coerceAtLeast(1))
    }

    LaunchedEffect(instanceId, cfg.intervalSeconds, poolSize) {
        if (cfg.intervalSeconds > 0 && poolSize > 1) {
            val waitMs = (cfg.intervalSeconds.toLong() * 1000L).coerceAtLeast(1000L)
            while (true) {
                delay(waitMs)
                photoIdx = (photoIdx + 1) % poolSize
            }
        }
    }

    val contentScale = if (cfg.cropToFill) ContentScale.Crop else ContentScale.Fit

    Box(
        modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, cfg.cornerRadiusDp.dp, rimAccent = Color(0xFFF43F5E))
            .combinedClickable(
                onClick = {
                    if (idx == 5 && cfg.uris.isEmpty()) {
                        runCatching { ui.act.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    } else if (poolSize > 1) {
                        photoIdx = (photoIdx + 1) % poolSize
                    }
                },
                onLongClick = { showConfig = true }
            )
    ) {
        if (cfg.uris.isNotEmpty()) {
            AsyncImage(
                model = Uri.parse(cfg.uris[photoIdx % cfg.uris.size]),
                contentDescription = template?.name ?: "Photo",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = drawables[photoIdx % drawables.size]),
                contentDescription = template?.name ?: "Photo",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        }
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.68f))))
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val label = buildString {
                append(template?.name ?: "Gallery")
                if (cfg.intervalSeconds > 0) append(" • ${cfg.intervalSeconds}s")
                if (cfg.changeOnBoot) append(" • Boot")
            }
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(0.22f))
                    .clickable { showConfig = true }
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text("⚙", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showConfig) {
        PhotosWidgetConfigDialog(
            instanceId = instanceId,
            fallbackDrawables = drawables,
            onDismiss = { showConfig = false }
        )
    }
}

@Composable
internal fun RenderGamingVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    ui: Ui,
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    val tick by rememberTick(10_000L)
    val fps = remember(tick) { DisplayHardwareInfo.get(ui.act).currentRefreshRate }
    val cm = remember { ui.act.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    val online = remember(tick) {
        cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
    var dndActive by remember { mutableStateOf(false) }
    val fg = widgetFg()
    val palette = VoidLauncherThemeStore.activePalette
    val gameAccent = widgetAccentFg(palette.accentOnLight, palette.accent)

    Box(
        modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = gameAccent).clickable {
            if (idx == 9) dndActive = !dndActive else ui.launch(AppEntry(OWN, "xarena", "XArena", -1, 0))
        }.padding(12.dp)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(template?.name ?: "XArena", color = gameAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.SportsEsports, null, tint = gameAccent, modifier = Modifier.size(18.dp))
            }
            Text(
                when (idx) {
                    2 -> "$fps Hz Display Live"
                    9 -> if (dndActive) "DND Immunity ON" else "DND Immunity OFF"
                    10 -> if (online) "Online • $fps Hz" else "Offline"
                    else -> "XArena Ready • $fps Hz"
                },
                color = fg,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun RenderSmartVariant(
    idx: Int,
    template: WidgetTemplate?,
    modifier: Modifier,
    ui: Ui,
    instanceId: String = "",
    material: WidgetMaterial = WidgetCatalog.defaultMaterialFor(template?.id ?: "")
) {
    if (idx == 0) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            SearchPill(ui.act, instanceId = instanceId, templateId = template?.id ?: "custom_0")
        }
        return
    }
    if (idx == 1) {
        AiSuggestionsWidget(ui, instanceId = instanceId, templateId = template?.id ?: "custom_1")
        return
    }
    var steps by remember { mutableIntStateOf(6420) }
    var waterMl by remember { mutableIntStateOf(1250) }
    val fg = widgetFg()
    val subFg = widgetSubFg()
    val trackFg = widgetTrackFg()
    val palette = VoidLauncherThemeStore.activePalette
    val smartAccent = widgetAccentFg(palette.accentOnLight, palette.accent)

    Box(
        modifier.fillMaxSize().widgetMaterialSurface(material, 24.dp, rimAccent = smartAccent).clickable {
            when (idx) {
                13 -> steps += 250
                14 -> waterMl += 250
                19 -> runCatching { ui.act.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                20 -> ui.launch(AppEntry(OWN, "compass", "Compass", -1, 0))
                else -> ui.launch(AppEntry(OWN, "settings", "Settings", -1, 0))
            }
        }.padding(12.dp)
    ) {
        when (idx) {
            13 -> { // Step Tracker Fitness Ring
                val stepCol = widgetAccentFg(Color(0xFF059669), Color(0xFF34D399))
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text("STEPS TODAY", color = stepCol, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("$steps", color = fg, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    LinearProgressIndicator(progress = { (steps / 10000f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = stepCol, trackColor = trackFg)
                    Text("Goal 10,000 • Tap +250", color = subFg, fontSize = 10.sp)
                }
            }
            14 -> { // Water Intake
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Water Intake", color = smartAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("${waterMl} ml / 2500 ml", color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("+250", color = smartAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            else -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(template?.name ?: "Smart Card", color = smartAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.AutoAwesome, null, tint = smartAccent, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        when (idx) {
                            3 -> "Build things worth keeping."
                            16 -> "BTC  \$92,410  +2.4%"
                            17 -> "1 USD = 84.30 INR"
                            20 -> "Heading 342° NNW"
                            else -> template?.description ?: "XOS Smart Utility"
                        },
                        color = fg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

/**
 * Voidy Pulse: glanceable home-screen system/AI telemetry pill showing live battery,
 * free RAM, Voidy Core Smart Glass Tier, and active Focus / Dynamic Bar / Jarvis state.
 */
@Composable
internal fun VoidyPulsePillWidget(
    ui: Ui,
    modifier: Modifier = Modifier,
    material: WidgetMaterial = WidgetMaterial.SOLID
) {
    val ctx = ui.act
    val tick by rememberTick(15_000L)
    val focusMode by VoidyFocusStore.mode.collectAsState()
    val barState by DynamicBarController.state.collectAsState()
    val tier = remember(ui.cfg.perfProfile.v) { SmartGlassTier.fromProfile(ui.cfg.perfProfile.v) }
    val osStyle = VoidOsStyleStore.current

    val pulseStats = remember(tick, ctx) {
        val intent = runCatching {
            ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val pct = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else {
            val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 100
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val freeRamMb = VoidyCore.resolveAvailRamMb(ctx)
        Triple(pct, charging, freeRamMb)
    }

    val fg = rememberWidgetInk(material)
    val subFg = widgetSubFg(0.72f)
    val palette = VoidLauncherThemeStore.activePalette
    val accent = palette.accent
    val statusText = when {
        barState.activeCard != null -> barState.activeCard!!.title
        focusMode != VoidyFocusMode.OFF -> "${focusMode.label} Focus"
        else -> "Voidy OS • Ready"
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(
                material = material,
                cornerRadius = 24.dp,
                rimAccent = palette.rim,
                solidTop = palette.solidTop,
                solidBottom = palette.solidBottom
            )
            .clickable { ui.launch(AppEntry(OWN, "diagnostics", "Diagnostics", -1, 0)) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("voidy_pulse_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "VoidUI Pulse",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "VoidUI • ${osStyle.label} • ${tier.label}",
                    color = fg,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    color = subFg,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (pulseStats.third > 0L) {
                Text(
                    text = "${pulseStats.third} MB",
                    color = Color(0xFF7AD7F0),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(fg.copy(alpha = 0.08f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (pulseStats.second) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = "Battery",
                    tint = if (pulseStats.second) Color(0xFF4ADE80) else fg,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${pulseStats.first}%",
                    color = fg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }
        }
    }
}
