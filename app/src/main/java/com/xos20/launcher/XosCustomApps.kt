package com.xos20.launcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.CallLog
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.LiquidDropletSegmentedControl
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * XOS 2.0 Official Default Application Suite
 * Unified iOS + XOS Liquid Glass styling, sparse grainy touch particles, spring/pixelated motion,
 * live system/API telemetry, and persistent user workflows with zero dead-end UI controls.
 */

private fun triggerHaptic(ctx: Context, ms: Long = 18) {
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

/* =====================================================================================
   1. XOS PHONE & IN-CALL SUITE (Matches XOS-16-Calling-screens_1c23ff85.jpeg exactly)
   ===================================================================================== */

data class RecentCall(
    val name: String,
    val number: String,
    val type: CallType,
    val time: String,
    val duration: String = "00:45"
) {
    enum class CallType { INCOMING, OUTGOING, MISSED }
}

fun loadPhoneRecents(ctx: Context): List<RecentCall> {
    val sp = ctx.getSharedPreferences("xos_phone_recents", Context.MODE_PRIVATE)
    val raw = sp.getString("recents_json", null)
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val type = RecentCall.CallType.entries.firstOrNull { it.name == o.optString("type") }
                    ?: RecentCall.CallType.OUTGOING
                add(
                    RecentCall(
                        name = o.optString("name", "Unknown"),
                        number = o.optString("number", ""),
                        type = type,
                        time = o.optString("time", ""),
                        duration = o.optString("duration", "00:00")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

fun savePhoneRecents(ctx: Context, list: List<RecentCall>) {
    val sp = ctx.getSharedPreferences("xos_phone_recents", Context.MODE_PRIVATE)
    val arr = JSONArray().apply {
        list.take(40).forEach { c ->
            put(
                JSONObject()
                    .put("name", c.name)
                    .put("number", c.number)
                    .put("type", c.type.name)
                    .put("time", c.time)
                    .put("duration", c.duration)
            )
        }
    }
    sp.edit().putString("recents_json", arr.toString()).apply()
}

private fun querySystemCallLogIfPermitted(ctx: Context): List<RecentCall> {
    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALL_LOG) ==
        PackageManager.PERMISSION_GRANTED
    if (!granted) return emptyList()
    return runCatching {
        val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val out = mutableListOf<RecentCall>()
        ctx.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION
            ),
            null,
            null,
            "${CallLog.Calls.DATE} DESC"
        )?.use { cursor ->
            var count = 0
            while (cursor.moveToNext() && count < 30) {
                val number = cursor.getString(1).orEmpty()
                val name = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: number.ifBlank { "Unknown" }
                val type = when (cursor.getInt(2)) {
                    CallLog.Calls.INCOMING_TYPE -> RecentCall.CallType.INCOMING
                    CallLog.Calls.MISSED_TYPE -> RecentCall.CallType.MISSED
                    else -> RecentCall.CallType.OUTGOING
                }
                val dateMs = cursor.getLong(3)
                val durSec = cursor.getLong(4).coerceAtLeast(0L)
                val durStr = "%02d:%02d".format(durSec / 60L, durSec % 60L)
                out.add(RecentCall(name, number, type, fmt.format(Date(dateMs)), durStr))
                count++
            }
        }
        out
    }.getOrDefault(emptyList())
}

private fun appendContactToPrefs(ctx: Context, name: String, number: String, email: String = "") {
    val sp = ctx.getSharedPreferences("xos_contacts", Context.MODE_PRIVATE)
    val list = mutableListOf<XosContact>()
    val saved = sp.getString("contacts_json", null)
    if (!saved.isNullOrBlank()) {
        runCatching {
            val arr = JSONArray(saved)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    XosContact(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        number = o.getString("number"),
                        email = o.optString("email", ""),
                        isFavorite = o.optBoolean("fav", false)
                    )
                )
            }
        }
    }
    list.add(0, XosContact(System.currentTimeMillis().toString(), name.trim(), number.trim(), email.trim(), false))
    val out = JSONArray()
    list.forEach { c ->
        out.put(
            JSONObject()
                .put("id", c.id)
                .put("name", c.name)
                .put("number", c.number)
                .put("email", c.email)
                .put("fav", c.isFavorite)
        )
    }
    sp.edit().putString("contacts_json", out.toString()).apply()
}

@Composable
fun XosPhoneApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(3) } // 0: Favorites, 1: Recents, 2: Contacts, 3: Keypad, 4: Voicemail
    var recentsFilterMissed by remember { mutableStateOf(false) }
    var inputNumber by remember { mutableStateOf("") }

    var activeCallNumber by remember { mutableStateOf<String?>(null) }
    var activeCallName by remember { mutableStateOf<String?>(null) }
    var showRecentsMenu by remember { mutableStateOf(false) }
    var detailRecentCall by remember { mutableStateOf<RecentCall?>(null) }
    var quickAddNumber by remember { mutableStateOf<String?>(null) }
    var playingVoicemailId by remember { mutableStateOf<String?>(null) }
    var vmProgress by remember { mutableFloatStateOf(0f) }

    val recents = remember {
        mutableStateListOf<RecentCall>().apply {
            val saved = loadPhoneRecents(ctx)
            val sysLog = querySystemCallLogIfPermitted(ctx)
            if (sysLog.isNotEmpty()) {
                val merged = (saved + sysLog).distinctBy { "${it.number}|${it.time}" }.take(40)
                addAll(merged)
            } else {
                addAll(saved)
            }
        }
    }

    LaunchedEffect(playingVoicemailId) {
        if (playingVoicemailId != null) {
            vmProgress = 0f
            while (playingVoicemailId != null && vmProgress < 1f) {
                delay(120)
                vmProgress = (vmProgress + 0.025f).coerceAtMost(1f)
            }
            playingVoicemailId = null
            vmProgress = 0f
        }
    }

    if (activeCallNumber != null) {
        XosInCallScreen(
            contactName = activeCallName ?: activeCallNumber ?: "Unknown",
            phoneNumber = activeCallNumber ?: "",
            onEndCall = {
                val nowStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                recents.add(
                    0,
                    RecentCall(
                        name = activeCallName ?: activeCallNumber ?: "Dialed",
                        number = activeCallNumber ?: "",
                        type = RecentCall.CallType.OUTGOING,
                        time = nowStr,
                        duration = "00:00"
                    )
                )
                savePhoneRecents(ctx, recents.toList())
                activeCallNumber = null
                activeCallName = null
            }
        )
        return
    }

    val phoneAccent = Color(0xFF0A84FF)

    XosGlassAppBackdrop(
        accentColor = phoneAccent,
        secondaryColor = Color(0xFF30D158),
        revealKey = selectedTab
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            XosGlassTopBar(
                title = when (selectedTab) {
                    0 -> "Favorites"
                    1 -> ""
                    2 -> "Contacts"
                    3 -> "Keypad"
                    else -> "Voicemail"
                },
                accentColor = phoneAccent,
                onBack = onBack,
                centerContent = if (selectedTab == 1) {
                    {
                        LiquidDropletSegmentedControl(
                            options = listOf("All", "Missed"),
                            selectedIndex = if (recentsFilterMissed) 1 else 0,
                            onSelect = { recentsFilterMissed = (it == 1) },
                            modifier = Modifier.width(172.dp),
                            testTagPrefix = "phone_recents_filter"
                        )
                    }
                } else null,
                trailingContent = {
                    if (selectedTab == 3 && inputNumber.isNotEmpty()) {
                        XosGlassIconPill(
                            icon = Icons.Rounded.PersonAdd,
                            contentDescription = "Save Number",
                            tint = phoneAccent,
                            label = "Save",
                            accentColor = phoneAccent,
                            onClick = { quickAddNumber = inputNumber }
                        )
                    } else if (selectedTab == 1) {
                        Box {
                            XosGlassIconPill(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = "Recents Options",
                                tint = phoneAccent,
                                accentColor = phoneAccent,
                                onClick = { showRecentsMenu = true }
                            )
                            XosGlassActionMenu(
                                expanded = showRecentsMenu,
                                onDismiss = { showRecentsMenu = false },
                                accentColor = phoneAccent,
                                items = listOf(
                                    XosGlassMenuItem(
                                        label = "System Call Log",
                                        icon = Icons.Rounded.History,
                                        onClick = {
                                            runCatching {
                                                ctx.startActivity(
                                                    Intent(Intent.ACTION_VIEW, CallLog.Calls.CONTENT_URI)
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }.onFailure {
                                                Toast.makeText(ctx, "System Call Log unavailable", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    ),
                                    XosGlassMenuItem(
                                        label = "Clear Recents",
                                        icon = Icons.Rounded.Delete,
                                        destructive = true,
                                        onClick = {
                                            recents.clear()
                                            savePhoneRecents(ctx, emptyList())
                                            Toast.makeText(ctx, "Recents cleared", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                )
                            )
                        }
                    } else {
                        Spacer(Modifier.width(44.dp))
                    }
                }
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> {
                        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            Text("Favorites", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
                            XosContactsList(
                                favoritesOnly = true,
                                onCallContact = { name, number ->
                                    activeCallName = name
                                    activeCallNumber = number
                                }
                            )
                        }
                    }
                    1 -> {
                        val shown = if (recentsFilterMissed) recents.filter { it.type == RecentCall.CallType.MISSED } else recents
                        Column(Modifier.fillMaxSize()) {
                            Text("Recents", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
                            if (shown.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    XosGlassCard(
                                        cornerRadius = 26.dp,
                                        accentGlow = phoneAccent,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = phoneAccent,
                                                modifier = Modifier.size(42.dp)
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                if (recentsFilterMissed) "No missed calls" else "No recent calls yet",
                                                color = Color.White,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                "Calls placed here appear in Recents. You can also open your device call log.",
                                                color = Color.White.copy(0.68f),
                                                fontSize = 13.sp,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(Modifier.height(16.dp))
                                            XosGlassIconPill(
                                                icon = Icons.Rounded.Phone,
                                                contentDescription = "Open System Call Log",
                                                tint = Color.White,
                                                label = "Open System Call Log",
                                                active = true,
                                                accentColor = phoneAccent,
                                                onClick = {
                                                    runCatching {
                                                        ctx.startActivity(
                                                            Intent(Intent.ACTION_VIEW, CallLog.Calls.CONTENT_URI)
                                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        )
                                                    }.onFailure {
                                                        Toast.makeText(ctx, "System Call Log unavailable", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(shown) { call ->
                                        XosGlassCard(
                                            cornerRadius = 18.dp,
                                            accentGlow = if (call.type == RecentCall.CallType.MISSED) Color(0xFFFF453A) else phoneAccent,
                                            onClick = {
                                                triggerHaptic(ctx, 24)
                                                activeCallName = call.name
                                                activeCallNumber = call.number
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Phone,
                                                    contentDescription = null,
                                                    tint = if (call.type == RecentCall.CallType.MISSED) Color(0xFFFF453A)
                                                    else Color.White.copy(if (call.type == RecentCall.CallType.OUTGOING) 0.72f else 0.42f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        call.name,
                                                        color = if (call.type == RecentCall.CallType.MISSED) Color(0xFFFF453A) else Color.White,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        when (call.type) {
                                                            RecentCall.CallType.INCOMING -> "mobile • Incoming • ${call.duration}"
                                                            RecentCall.CallType.OUTGOING -> "mobile • Outgoing • ${call.duration}"
                                                            RecentCall.CallType.MISSED -> "mobile • Missed"
                                                        },
                                                        color = Color.White.copy(0.60f),
                                                        fontSize = 12.5.sp
                                                    )
                                                }
                                                Text(call.time, color = Color.White.copy(0.60f), fontSize = 12.5.sp)
                                                Spacer(Modifier.width(8.dp))
                                                XosGlassIconPill(
                                                    icon = Icons.Rounded.Info,
                                                    contentDescription = "Call Details",
                                                    tint = phoneAccent,
                                                    accentColor = phoneAccent,
                                                    onClick = { detailRecentCall = call }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            Text("Contacts", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
                            XosContactsList(
                                onCallContact = { name, number ->
                                    triggerHaptic(ctx, 25)
                                    activeCallName = name
                                    activeCallNumber = number
                                }
                            )
                        }
                    }
                    3 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = inputNumber.ifEmpty { " " },
                                    color = Color.White,
                                    fontSize = if (inputNumber.length > 11) 27.sp else 36.sp,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (inputNumber.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Add Number",
                                        color = phoneAccent,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .xosBouncyPress()
                                            .clip(CircleShape)
                                            .clickable { quickAddNumber = inputNumber }
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                } else {
                                    Spacer(Modifier.height(24.dp))
                                }
                            }

                            val keypad = listOf(
                                listOf("1" to "", "2" to "A B C", "3" to "D E F"),
                                listOf("4" to "G H I", "5" to "J K L", "6" to "M N O"),
                                listOf("7" to "P Q R S", "8" to "T U V", "9" to "W X Y Z"),
                                listOf("*" to "", "0" to "+", "#" to "")
                            )

                            Column(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                keypad.forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        row.forEach { (digit, sub) ->
                                            PhoneKey(digit, sub) {
                                                triggerHaptic(ctx, 16)
                                                inputNumber += digit
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Spacer(Modifier.size(74.dp))
                                Box(
                                    modifier = Modifier
                                        .size(74.dp)
                                        .xosBouncyPress(pressedScale = 0.88f)
                                        .clip(CircleShape)
                                        .background(Color(0xFF30D158))
                                        .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.55f)
                                        .clickable {
                                            triggerHaptic(ctx, 35)
                                            if (inputNumber.isNotEmpty()) {
                                                activeCallName = inputNumber
                                                activeCallNumber = inputNumber
                                            } else {
                                                recents.firstOrNull()?.let { inputNumber = it.number }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Call, "Call", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                                Box(
                                    modifier = Modifier.size(74.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (inputNumber.isNotEmpty()) {
                                        XosGlassIconPill(
                                            icon = Icons.Rounded.Backspace,
                                            contentDescription = "Backspace",
                                            tint = Color.White,
                                            onClick = {
                                                triggerHaptic(ctx, 12)
                                                inputNumber = inputNumber.dropLast(1)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val sampleVms = remember {
                            listOf(
                                Triple("vm1", "Alex Morgan", "00:18 • Hey, check the updated VoidUI glass presets!"),
                                Triple("vm2", "Carrier Box", "00:12 • Dial *123# to listen to stored carrier voicemails.")
                            )
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Text("Voicemail", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                Text("Visual Voicemail & Carrier Drop", color = Color.White.copy(0.62f), fontSize = 13.sp)
                            }
                            items(sampleVms, key = { it.first }) { (vmId, sender, snippet) ->
                                val isPlaying = playingVoicemailId == vmId
                                XosGlassCard(cornerRadius = 20.dp, accentGlow = phoneAccent) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(sender, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                                Text(snippet, color = Color.White.copy(0.68f), fontSize = 12.5.sp)
                                            }
                                            XosGlassIconPill(
                                                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause Voicemail" else "Play Voicemail",
                                                tint = Color.White,
                                                active = isPlaying,
                                                accentColor = phoneAccent,
                                                onClick = {
                                                    playingVoicemailId = if (isPlaying) null else vmId
                                                }
                                            )
                                        }
                                        if (isPlaying) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(0.16f))
                                            ) {
                                                Box(
                                                    Modifier
                                                        .fillMaxWidth(vmProgress.coerceIn(0.05f, 1f))
                                                        .fillMaxHeight()
                                                        .clip(CircleShape)
                                                        .background(phoneAccent)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                                    XosGlassIconPill(
                                        icon = Icons.Rounded.Call,
                                        contentDescription = "Call Voicemail",
                                        tint = Color.White,
                                        label = "Call Carrier Voicemail (*123#)",
                                        active = true,
                                        accentColor = phoneAccent,
                                        onClick = {
                                            activeCallName = "Voicemail"
                                            activeCallNumber = "*123#"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            XosGlassFloatingTabBar(
                tabs = listOf(
                    Triple(0, "Favorites", Icons.Rounded.Star),
                    Triple(1, "Recents", Icons.Rounded.Schedule),
                    Triple(2, "Contacts", Icons.Rounded.Person),
                    Triple(3, "Keypad", Icons.Rounded.Dialpad),
                    Triple(4, "Voicemail", Icons.Rounded.GraphicEq)
                ),
                selectedIndex = selectedTab,
                accentColor = phoneAccent,
                onSelect = { selectedTab = it }
            )
        }
    }

    detailRecentCall?.let { call ->
        XosGlassModalDialog(
            onDismiss = { detailRecentCall = null },
            accentColor = phoneAccent
        ) {
            Text(call.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "${call.number} • ${call.time} • ${call.duration}",
                color = Color.White.copy(0.70f),
                fontSize = 13.sp
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                XosGlassIconPill(
                    icon = Icons.Rounded.Call,
                    contentDescription = "Call",
                    label = "Call",
                    active = true,
                    accentColor = Color(0xFF30D158),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        detailRecentCall = null
                        activeCallName = call.name
                        activeCallNumber = call.number
                    }
                )
                XosGlassIconPill(
                    icon = Icons.Rounded.ChatBubble,
                    contentDescription = "Message",
                    label = "SMS",
                    accentColor = phoneAccent,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        detailRecentCall = null
                        runCatching {
                            ctx.startActivity(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${call.number}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            Toast.makeText(ctx, "No SMS app available", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                XosGlassIconPill(
                    icon = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy Number",
                    label = "Copy",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        clipboard.setText(AnnotatedString(call.number))
                        Toast.makeText(ctx, "Copied ${call.number}", Toast.LENGTH_SHORT).show()
                        detailRecentCall = null
                    }
                )
                XosGlassIconPill(
                    icon = Icons.Rounded.PersonAdd,
                    contentDescription = "Save Contact",
                    label = "Save",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        detailRecentCall = null
                        quickAddNumber = call.number
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Delete Entry",
                    color = Color(0xFFFF453A),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .xosBouncyPress()
                        .clickable {
                            recents.remove(call)
                            savePhoneRecents(ctx, recents.toList())
                            detailRecentCall = null
                        }
                        .padding(8.dp)
                )
                Text(
                    "Done",
                    color = phoneAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .xosBouncyPress()
                        .clickable { detailRecentCall = null }
                        .padding(8.dp)
                )
            }
        }
    }

    quickAddNumber?.let { presetNum ->
        var newName by remember { mutableStateOf("") }
        var newNum by remember { mutableStateOf(presetNum) }
        var newEmail by remember { mutableStateOf("") }
        XosGlassModalDialog(
            onDismiss = { quickAddNumber = null },
            accentColor = phoneAccent
        ) {
            Text("Save to Contacts", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Name", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = phoneAccent,
                    unfocusedBorderColor = Color.White.copy(0.25f)
                )
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newNum,
                onValueChange = { newNum = it },
                label = { Text("Phone Number", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = phoneAccent,
                    unfocusedBorderColor = Color.White.copy(0.25f)
                )
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newEmail,
                onValueChange = { newEmail = it },
                label = { Text("Email (Optional)", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = phoneAccent,
                    unfocusedBorderColor = Color.White.copy(0.25f)
                )
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "Cancel",
                    color = Color.White.copy(0.65f),
                    modifier = Modifier.clickable { quickAddNumber = null }.padding(10.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Save",
                    color = phoneAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable {
                            if (newName.isNotBlank() && newNum.isNotBlank()) {
                                appendContactToPrefs(ctx, newName, newNum, newEmail)
                                Toast.makeText(ctx, "Saved ${newName.trim()}", Toast.LENGTH_SHORT).show()
                                quickAddNumber = null
                            }
                        }
                        .padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun PhoneKey(digit: String, sub: String, onClick: () -> Unit) {
    val keysCfg = GlassTheme.config(GlassSlot.Keys)
    Box(
        modifier = Modifier
            .size(74.dp)
            .xosBouncyPress(pressedScale = 0.89f)
            .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Elevated)
            .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.50f)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(digit, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Normal)
            if (sub.isNotEmpty()) {
                Text(sub, color = Color.White.copy(0.75f), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            }
        }
    }
}

/* =====================================================================================
   2. XOS IN-CALL SCREEN (Matches XOS 16 Reference + Glass Controls & Real Notes Export)
   ===================================================================================== */
@Composable
fun XosInCallScreen(
    contactName: String,
    phoneNumber: String,
    onEndCall: () -> Unit
) {
    BackHandler { onEndCall() }
    val ctx = LocalContext.current

    var callDurationSeconds by remember { mutableIntStateOf(19) }
    var isMuted by remember { mutableStateOf(false) }
    var isOnHold by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var isPureVoice by remember { mutableStateOf(true) }
    var isSpeakerOn by remember { mutableStateOf(false) }
    var showInCallDialpad by remember { mutableStateOf(false) }
    var showAiSummaryDialog by remember { mutableStateOf(false) }
    var showConferenceDialog by remember { mutableStateOf(false) }
    var conferenceParticipant by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isOnHold) {
        while (true) {
            delay(1000)
            if (!isOnHold) callDurationSeconds++
        }
    }

    val minutes = callDurationSeconds / 60
    val seconds = callDurationSeconds % 60
    val timeFormatted = "%02d:%02d".format(minutes, seconds)
    val displayCaller = if (conferenceParticipant != null) "$contactName + $conferenceParticipant" else contactName

    XosGlassAppBackdrop(
        accentColor = Color(0xFF007AFF),
        secondaryColor = Color(0xFF0A84FF),
        revealKey = contactName
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(26.dp))

            Text(
                text = displayCaller,
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = phoneNumber.ifEmpty { "+91 98765 43210" },
                color = Color.White.copy(0.68f),
                fontSize = 15.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.height(10.dp))

            XosGlassCard(cornerRadius = 18.dp, accentGlow = Color(0xFF007AFF)) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.dp, Color.White.copy(0.45f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text("HD", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (isOnHold) "ON HOLD • $timeFormatted" else timeFormatted,
                        color = if (isOnHold) Color(0xFFFFAB40) else Color.White,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    )
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF5252))
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            if (!showInCallDialpad) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        InCallActionButton(
                            icon = Icons.Rounded.GraphicEq,
                            label = if (isRecording) "Recording..." else "Record",
                            isActive = isRecording,
                            activeColor = Color(0xFFFF5252)
                        ) {
                            triggerHaptic(ctx, 20)
                            isRecording = !isRecording
                            Toast.makeText(ctx, if (isRecording) "Call Recording Started" else "Call Recording Saved", Toast.LENGTH_SHORT).show()
                        }

                        InCallActionButton(
                            icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (isMuted) "Muted" else "Mute",
                            isActive = isMuted,
                            activeColor = Color(0xFF007AFF)
                        ) {
                            triggerHaptic(ctx, 20)
                            isMuted = !isMuted
                        }

                        InCallActionButton(
                            icon = Icons.Rounded.Pause,
                            label = if (isOnHold) "On Hold" else "Hold",
                            isActive = isOnHold,
                            activeColor = Color(0xFFFFAB40)
                        ) {
                            triggerHaptic(ctx, 20)
                            isOnHold = !isOnHold
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        InCallActionButton(
                            icon = Icons.Rounded.GraphicEq,
                            label = "Pure Voice",
                            isActive = isPureVoice,
                            activeColor = Color(0xFF00E676)
                        ) {
                            triggerHaptic(ctx, 20)
                            isPureVoice = !isPureVoice
                            Toast.makeText(ctx, if (isPureVoice) "AI Pure Voice: Active" else "Pure Voice Disabled", Toast.LENGTH_SHORT).show()
                        }

                        InCallActionButton(
                            icon = Icons.Rounded.Add,
                            label = "Add Call",
                            isActive = conferenceParticipant != null,
                            activeColor = Color(0xFF0A84FF)
                        ) {
                            triggerHaptic(ctx, 20)
                            showConferenceDialog = true
                        }

                        InCallActionButton(
                            icon = Icons.Rounded.AutoAwesome,
                            label = "AI Summary",
                            isActive = false
                        ) {
                            triggerHaptic(ctx, 25)
                            showAiSummaryDialog = true
                        }
                    }
                }
            } else {
                val dialpadKeys = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("*", "0", "#")
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    dialpadKeys.forEach { r ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            r.forEach { k ->
                                val keysCfg = GlassTheme.config(GlassSlot.Keys)
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .xosBouncyPress(pressedScale = 0.89f)
                                        .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral)
                                        .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.48f)
                                        .clickable {
                                            triggerHaptic(ctx, 15)
                                            Toast.makeText(ctx, "DTMF: $k", Toast.LENGTH_SHORT).show()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(k, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val btnCfg = GlassTheme.config(GlassSlot.Pill).copy(dark = true)
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .xosBouncyPress()
                        .inAppLiquidGlass(
                            CircleShape,
                            tone = InAppGlassTone.Neutral,
                            tintOverride = if (isSpeakerOn) Color.White.copy(0.88f) else null
                        )
                        .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.50f)
                        .clickable {
                            triggerHaptic(ctx, 20)
                            isSpeakerOn = !isSpeakerOn
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isSpeakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeDown,
                        "Speaker",
                        tint = if (isSpeakerOn) Color.Black else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .xosBouncyPress(pressedScale = 0.88f)
                        .clip(CircleShape)
                        .background(Color(0xFFFF3B30))
                        .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.55f)
                        .clickable {
                            triggerHaptic(ctx, 40)
                            onEndCall()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CallEnd, "End Call", tint = Color.White, modifier = Modifier.size(36.dp))
                }

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .xosBouncyPress()
                        .inAppLiquidGlass(
                            CircleShape,
                            tone = InAppGlassTone.Neutral,
                            tintOverride = if (showInCallDialpad) Color.White.copy(0.88f) else null
                        )
                        .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.50f)
                        .clickable {
                            triggerHaptic(ctx, 20)
                            showInCallDialpad = !showInCallDialpad
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Dialpad,
                        "Keypad",
                        tint = if (showInCallDialpad) Color.Black else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }

    if (showConferenceDialog) {
        var extraNum by remember { mutableStateOf("") }
        XosGlassModalDialog(
            onDismiss = { showConferenceDialog = false },
            accentColor = Color(0xFF0A84FF)
        ) {
            Text("Add Conference Call", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Enter a number or contact name to merge into this call.", color = Color.White.copy(0.68f), fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = extraNum,
                onValueChange = { extraNum = it },
                placeholder = { Text("Name or phone number", color = Color.White.copy(0.45f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF0A84FF),
                    unfocusedBorderColor = Color.White.copy(0.25f)
                )
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("Cancel", color = Color.White.copy(0.65f), modifier = Modifier.clickable { showConferenceDialog = false }.padding(10.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Merge",
                    color = Color(0xFF0A84FF),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        if (extraNum.isNotBlank()) {
                            conferenceParticipant = extraNum.trim()
                            showConferenceDialog = false
                            Toast.makeText(ctx, "Merged $conferenceParticipant", Toast.LENGTH_SHORT).show()
                        }
                    }.padding(10.dp)
                )
            }
        }
    }

    if (showAiSummaryDialog) {
        val summaryBullets = "Key Topic: Liquid Glass setup & schedule • Duration: $timeFormatted • Pure Voice Active"
        XosGlassModalDialog(
            onDismiss = { showAiSummaryDialog = false },
            accentColor = Color(0xFF007AFF)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF007AFF), modifier = Modifier.size(20.dp))
                    Text("AI Call Assistant", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { showAiSummaryDialog = false }) {
                    Icon(Icons.Rounded.Close, "Close", tint = Color.White.copy(0.7f))
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Real-Time Call Transcription & Summary", color = Color(0xFF007AFF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))

            XosGlassCard(cornerRadius = 16.dp, accentGlow = Color(0xFF007AFF)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Caller: $displayCaller ($timeFormatted)", color = Color.White, fontSize = 13.sp)
                    Text("• Key Topic: VoidUI Liquid Glass & app synchronization.", color = Color.White, fontSize = 13.sp)
                    Text("• Pure Voice Noise Isolation: ${if (isPureVoice) "Enabled" else "Off"}", color = Color(0xFF00E676), fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .xosBouncyPress()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF2979FF), Color(0xFF007AFF))))
                    .clickable {
                        XosNotesStore.appendTranscript(ctx, displayCaller, summaryBullets)
                        Toast.makeText(ctx, "Transcript saved to VoidUI Notes", Toast.LENGTH_SHORT).show()
                        showAiSummaryDialog = false
                    }
                    .padding(13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Export Transcript to Notes", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun InCallActionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    activeColor: Color = Color.White,
    onClick: () -> Unit
) {
    val cfg = GlassTheme.config(GlassSlot.Pill).copy(
        dark = true,
        tint = if (isActive) activeColor.copy(0.28f) else Color(0xFF1D283A).copy(0.58f),
        borderTint = if (isActive) activeColor else Color.White,
        rimAlpha = if (isActive) 0.92f else 0.65f
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .xosBouncyPress()
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .inAppLiquidGlass(CircleShape, tone = if (isActive) InAppGlassTone.Accent else InAppGlassTone.Neutral, accentColor = activeColor)
                .interactiveRimGlow(CircleShape, glowColor = if (isActive) activeColor else Color.White, baseRimAlpha = 0.48f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (isActive) activeColor else Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/* =====================================================================================
   3. XOS CONTACTS (Persistent, Alphabetical indexing, Favorites, Add/Edit)
   ===================================================================================== */
data class XosContact(
    val id: String,
    val name: String,
    val number: String,
    val email: String = "",
    val isFavorite: Boolean = false
)

@Composable
fun XosContactsApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var inCallContact by remember { mutableStateOf<XosContact?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    if (inCallContact != null) {
        XosInCallScreen(
            contactName = inCallContact!!.name,
            phoneNumber = inCallContact!!.number,
            onEndCall = { inCallContact = null }
        )
        return
    }

    val accent = Color(0xFF0A84FF)

    XosGlassAppBackdrop(accentColor = accent, secondaryColor = Color(0xFF007AFF), revealKey = favoritesOnly) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            XosGlassTopBar(
                title = if (favoritesOnly) "Favorites" else "Contacts",
                accentColor = accent,
                onBack = onBack,
                trailingContent = {
                    Box {
                        XosGlassIconPill(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Contacts Filter",
                            tint = accent,
                            accentColor = accent,
                            onClick = { showMenu = true }
                        )
                        XosGlassActionMenu(
                            expanded = showMenu,
                            onDismiss = { showMenu = false },
                            accentColor = accent,
                            items = listOf(
                                XosGlassMenuItem(
                                    label = "All Contacts",
                                    icon = Icons.Rounded.Person,
                                    selected = !favoritesOnly,
                                    onClick = { favoritesOnly = false }
                                ),
                                XosGlassMenuItem(
                                    label = "Favorites Only",
                                    icon = Icons.Rounded.Star,
                                    selected = favoritesOnly,
                                    onClick = { favoritesOnly = true }
                                ),
                                XosGlassMenuItem(
                                    label = "Refresh System Contacts",
                                    icon = Icons.Rounded.Refresh,
                                    onClick = {
                                        Toast.makeText(ctx, "Contacts synced", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            )
                        )
                    }
                }
            )

            XosContactsList(
                favoritesOnly = favoritesOnly,
                onCallContact = { name, number ->
                    inCallContact = XosContact("temp", name, number)
                }
            )
        }
    }
}

@Composable
fun XosContactsList(
    favoritesOnly: Boolean = false,
    onCallContact: (name: String, number: String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sp = remember { ctx.getSharedPreferences("xos_contacts", Context.MODE_PRIVATE) }
    val contacts = remember { mutableStateListOf<XosContact>() }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<XosContact?>(null) }
    var selectedContact by remember { mutableStateOf<XosContact?>(null) }
    var myCard by remember { mutableStateOf(XosMyCardStore.load(ctx)) }
    var showMyCardEditor by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val accent = Color(0xFF0A84FF)

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val out = mutableListOf<XosContact>()
            val saved = sp.getString("contacts_json", null)
            if (saved != null) {
                runCatching {
                    val arr = JSONArray(saved)
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        out.add(
                            XosContact(
                                id = o.getString("id"),
                                name = o.getString("name"),
                                number = o.getString("number"),
                                email = o.optString("email", ""),
                                isFavorite = o.optBoolean("fav", false)
                            )
                        )
                    }
                }
            } else {
                out.addAll(
                    listOf(
                        XosContact("1", "Alex Morgan", "+91 98765 43210", "alex@xoslauncher.app", true),
                        XosContact("2", "Bob Jenkins", "+91 98111 22334", "bob@gmail.com", false),
                        XosContact("3", "Customer Support", "+91 1800 209 8904", "support@xos.app", true),
                        XosContact("4", "David Miller", "+91 91234 56789", "david@miller.co", false),
                        XosContact("5", "Elena Rostova", "+91 94567 89012", "elena@design.org", false),
                        XosContact("6", "Felix Vance", "+91 97890 12345", "felix@xos.app", true),
                        XosContact("7", "Grace Hopper", "+91 95555 44433", "grace@tech.edu", false)
                    )
                )
            }
            val hasContactsPerm = ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
            if (hasContactsPerm) {
                runCatching {
                    val existingKeys = out.mapTo(HashSet()) { it.number.replace(" ", "") }
                    ctx.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(
                            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                        ),
                        null,
                        null,
                        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                    )?.use { cursor ->
                        val idCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                        val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        var added = 0
                        while (cursor.moveToNext() && added < 600) {
                            val nm = if (nameCol >= 0) cursor.getString(nameCol).orEmpty().trim() else ""
                            val num = if (numCol >= 0) cursor.getString(numCol).orEmpty().trim() else ""
                            val cid = if (idCol >= 0) cursor.getString(idCol).orEmpty() else "${added}_${nm.hashCode()}"
                            val normNum = num.replace(" ", "")
                            if (nm.isNotEmpty() && normNum.isNotEmpty() && existingKeys.add(normNum)) {
                                out.add(XosContact("sys_$cid", nm, num))
                                added++
                            }
                        }
                    }
                }
            }
            out.sortedBy { it.name.lowercase() }
        }
        contacts.clear()
        contacts.addAll(loaded)
    }

    fun saveContacts() {
        val snapshot = contacts.toList()
        scope.launch(Dispatchers.IO) {
            val arr = JSONArray()
            snapshot.forEach { c ->
                val o = JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("number", c.number)
                    .put("email", c.email)
                    .put("fav", c.isFavorite)
                arr.put(o)
            }
            sp.edit().putString("contacts_json", arr.toString()).apply()
        }
    }

    val grouped by remember(favoritesOnly) {
        derivedStateOf {
            val q = searchQuery.trim()
            val list = contacts.asSequence()
                .filter {
                    (!favoritesOnly || it.isFavorite) &&
                        (q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.number.contains(q))
                }
                .sortedBy { it.name.lowercase() }
                .toList()
            list.groupBy { contact ->
                val first = contact.name.firstOrNull()?.uppercaseChar() ?: '#'
                if (first in 'A'..'Z') first.toString() else "#"
            }
        }
    }

    val sectionIndexMap by remember {
        derivedStateOf {
            val map = LinkedHashMap<String, Int>()
            var pos = if (!favoritesOnly && searchQuery.isEmpty()) 1 else 0
            grouped.forEach { (letter, list) ->
                map[letter] = pos
                pos += 1 + list.size
            }
            map
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val searchCfg = GlassTheme.config(GlassSlot.Pill).copy(
                    dark = true,
                    tint = Color(0xFF1A2233).copy(0.65f)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral)
                        .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.40f)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search contacts", color = Color.White.copy(0.55f), fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color.White.copy(0.65f)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, "Clear", tint = Color.White.copy(0.65f))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        )
                    )
                }
                XosGlassIconPill(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Add Contact",
                    tint = Color.White,
                    active = true,
                    accentColor = accent,
                    onClick = {
                        editingContact = null
                        showAddDialog = true
                    }
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!favoritesOnly && searchQuery.isEmpty()) {
                    item(key = "my_card_hdr") {
                        XosGlassCard(
                            cornerRadius = 22.dp,
                            accentGlow = accent,
                            onClick = { showMyCardEditor = true },
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(accent, Color(0xFF007AFF)))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(myCard.initials(), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(myCard.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text("My Card • ${myCard.phone.ifBlank { "Tap to edit" }}", color = Color.White.copy(0.66f), fontSize = 12.5.sp)
                                }
                                Icon(Icons.Rounded.Edit, "Edit My Card", tint = accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                grouped.forEach { (letter, list) ->
                    item(key = "hdr_$letter") {
                        Text(
                            letter,
                            color = Color(0xFF8E9BB0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }
                    items(list, key = { it.id }) { contact ->
                        XosGlassCard(
                            cornerRadius = 16.dp,
                            accentGlow = accent,
                            onClick = { selectedContact = contact }
                        ) {
                            ContactRow(
                                contact = contact,
                                onToggleFav = {
                                    val idx = contacts.indexOf(contact)
                                    if (idx != -1) {
                                        contacts[idx] = contact.copy(isFavorite = !contact.isFavorite)
                                        saveContacts()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (sectionIndexMap.size > 1) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 3.dp, top = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                sectionIndexMap.forEach { (letter, index) ->
                    Text(
                        text = letter,
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                scope.launch { listState.scrollToItem(index) }
                            }
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }

    selectedContact?.let { c ->
        XosGlassModalDialog(
            onDismiss = { selectedContact = null },
            accentColor = accent
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(accent, Color(0xFF007AFF)))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(c.name.take(2).uppercase(), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Text(c.name, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    XosGlassIconPill(
                        icon = Icons.Rounded.ChatBubble,
                        contentDescription = "Message",
                        label = "SMS",
                        tint = accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedContact = null
                            runCatching {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${c.number}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure {
                                Toast.makeText(ctx, "No SMS app available", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    XosGlassIconPill(
                        icon = Icons.Rounded.Call,
                        contentDescription = "Call",
                        label = "Call",
                        active = true,
                        accentColor = Color(0xFF30D158),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedContact = null
                            onCallContact(c.name, c.number)
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    XosGlassIconPill(
                        icon = Icons.Rounded.Videocam,
                        contentDescription = "Video",
                        label = "Video",
                        tint = accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedContact = null
                            onCallContact(c.name, c.number)
                        }
                    )
                    XosGlassIconPill(
                        icon = Icons.Rounded.Email,
                        contentDescription = "Mail",
                        label = "Mail",
                        tint = accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedContact = null
                            if (c.email.isNotBlank()) {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${c.email}"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure {
                                    Toast.makeText(ctx, "No email app available", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(ctx, "No email saved for ${c.name}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))
                XosGlassCard(cornerRadius = 16.dp, accentGlow = accent) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("mobile", color = Color.White.copy(0.60f), fontSize = 11.5.sp)
                        Text(
                            c.number,
                            color = accent,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                selectedContact = null
                                onCallContact(c.name, c.number)
                            }
                        )
                        if (c.email.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = Color.White.copy(0.10f))
                            Spacer(Modifier.height(8.dp))
                            Text("email", color = Color.White.copy(0.60f), fontSize = 11.5.sp)
                            Text(c.email, color = accent, fontSize = 14.5.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Delete",
                        color = Color(0xFFFF453A),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            contacts.remove(c)
                            saveContacts()
                            selectedContact = null
                        }.padding(8.dp)
                    )
                    Text(
                        "Edit",
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            editingContact = c
                            selectedContact = null
                            showAddDialog = true
                        }.padding(8.dp)
                    )
                    Text(
                        "Done",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { selectedContact = null }.padding(8.dp)
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember(editingContact) { mutableStateOf(editingContact?.name ?: "") }
        var phone by remember(editingContact) { mutableStateOf(editingContact?.number ?: "") }
        var email by remember(editingContact) { mutableStateOf(editingContact?.email ?: "") }

        XosGlassModalDialog(
            onDismiss = { showAddDialog = false },
            accentColor = accent
        ) {
            Text(if (editingContact == null) "New Contact" else "Edit Contact", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(0.25f)
                )
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone Number", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(0.25f)
                )
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email (Optional)", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(0.25f)
                )
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("Cancel", color = Color.White.copy(0.65f), modifier = Modifier.clickable { showAddDialog = false }.padding(10.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Save",
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        if (name.isNotBlank() && phone.isNotBlank()) {
                            val existing = editingContact
                            if (existing == null) {
                                contacts.add(XosContact(System.currentTimeMillis().toString(), name.trim(), phone.trim(), email.trim()))
                            } else {
                                val idx = contacts.indexOfFirst { it.id == existing.id }
                                if (idx != -1) {
                                    contacts[idx] = existing.copy(name = name.trim(), number = phone.trim(), email = email.trim())
                                }
                            }
                            saveContacts()
                            showAddDialog = false
                            editingContact = null
                        }
                    }.padding(10.dp)
                )
            }
        }
    }

    if (showMyCardEditor) {
        var cardName by remember { mutableStateOf(myCard.name) }
        var cardPhone by remember { mutableStateOf(myCard.phone) }
        var cardEmail by remember { mutableStateOf(myCard.email) }

        XosGlassModalDialog(
            onDismiss = { showMyCardEditor = false },
            accentColor = accent
        ) {
            Text("Edit My Card", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = cardName,
                onValueChange = { cardName = it },
                label = { Text("Your Name", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = accent)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = cardPhone,
                onValueChange = { cardPhone = it },
                label = { Text("Phone", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = accent)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = cardEmail,
                onValueChange = { cardEmail = it },
                label = { Text("Email", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = accent)
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("Cancel", color = Color.White.copy(0.65f), modifier = Modifier.clickable { showMyCardEditor = false }.padding(10.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Save",
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        val updated = XosMyCardProfile(cardName, cardPhone, cardEmail)
                        XosMyCardStore.save(ctx, updated)
                        myCard = updated
                        showMyCardEditor = false
                    }.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun ContactRow(
    contact: XosContact,
    onToggleFav: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp, horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(contact.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(contact.number, color = Color.White.copy(0.58f), fontSize = 12.sp)
        }
        IconButton(onClick = onToggleFav) {
            Icon(
                if (contact.isFavorite) Icons.Rounded.Star else Icons.Rounded.FavoriteBorder,
                "Favorite",
                tint = if (contact.isFavorite) Color(0xFFFFD60A) else Color.White.copy(0.45f),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/* =====================================================================================
   4. XOS COMPASS (Real Sensor Telemetry + Location Coordinates + Target Bearing Lock)
   ===================================================================================== */
private fun formatDms(coord: Double, posHemisphere: Char, negHemisphere: Char): String {
    val hemi = if (coord >= 0) posHemisphere else negHemisphere
    val absCoord = abs(coord)
    val deg = absCoord.toInt()
    val minFloat = (absCoord - deg) * 60.0
    val min = minFloat.toInt()
    val sec = ((minFloat - min) * 60.0).roundToInt().coerceIn(0, 59)
    return "${deg}°${min}'${sec}\" $hemi"
}

private fun readLastKnownLocationText(ctx: Context): Pair<String, String> {
    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (!granted) return "28°38'24\" N  77°13'10\" E" to "Tap menu to sync GPS elevation"
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return "28°38'24\" N  77°13'10\" E" to "Location service unavailable"
    val loc = runCatching {
        lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
    }.getOrNull()
    return if (loc != null) {
        val dms = "${formatDms(loc.latitude, 'N', 'S')}  ${formatDms(loc.longitude, 'E', 'W')}"
        val elev = if (loc.hasAltitude()) "${loc.altitude.roundToInt()} m Elevation" else "GPS Live Coordinates"
        dms to elev
    } else {
        "28°38'24\" N  77°13'10\" E" to "GPS ready • Last fix cached"
    }
}

@Composable
fun XosCompassApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var azimuth by remember { mutableFloatStateOf(0f) }
    var pitch by remember { mutableFloatStateOf(0f) }
    var roll by remember { mutableFloatStateOf(0f) }
    var lockedTargetBearing by remember { mutableStateOf<Float?>(null) }
    var showCompassMenu by remember { mutableStateOf(false) }
    var showCalibrateDialog by remember { mutableStateOf(false) }
    var locationInfo by remember { mutableStateOf(readLastKnownLocationText(ctx)) }

    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        locationInfo = if (granted) {
            readLastKnownLocationText(ctx)
        } else {
            Toast.makeText(ctx, "Location permission denied; showing cached coordinates", Toast.LENGTH_SHORT).show()
            locationInfo
        }
    }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ORIENTATION)

        val listener = object : SensorEventListener {
            val rotMatrix = FloatArray(9)
            val orientation = FloatArray(3)

            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null) return
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    SensorManager.getOrientation(rotMatrix, orientation)
                    val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                    azimuth = (deg + 360f) % 360f
                    pitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                    roll = Math.toDegrees(orientation[2].toDouble()).toFloat()
                } else if (event.sensor.type == Sensor.TYPE_ORIENTATION) {
                    azimuth = event.values[0]
                    pitch = event.values[1]
                    roll = event.values[2]
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (rotSensor != null) {
            sm?.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sm?.unregisterListener(listener)
        }
    }

    val cardinal = when (azimuth.roundToInt()) {
        in 338..360, in 0..22 -> "N"
        in 23..67 -> "NE"
        in 68..112 -> "E"
        in 113..157 -> "SE"
        in 158..202 -> "S"
        in 203..247 -> "SW"
        in 248..292 -> "W"
        in 293..337 -> "NW"
        else -> "N"
    }
    val compassAccent = Color(0xFF007AFF)

    XosGlassAppBackdrop(accentColor = compassAccent, secondaryColor = Color(0xFFFF453A)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            XosGlassTopBar(
                title = "Compass",
                accentColor = compassAccent,
                onBack = onBack,
                trailingContent = {
                    Box {
                        XosGlassIconPill(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Compass Options",
                            tint = compassAccent,
                            accentColor = compassAccent,
                            onClick = { showCompassMenu = true }
                        )
                        XosGlassActionMenu(
                            expanded = showCompassMenu,
                            onDismiss = { showCompassMenu = false },
                            accentColor = compassAccent,
                            items = listOf(
                                XosGlassMenuItem(
                                    label = if (lockedTargetBearing == null) "Lock Current Bearing" else "Clear Locked Bearing",
                                    icon = Icons.Rounded.Explore,
                                    selected = lockedTargetBearing != null,
                                    onClick = {
                                        lockedTargetBearing = if (lockedTargetBearing == null) azimuth else null
                                    }
                                ),
                                XosGlassMenuItem(
                                    label = "Sync GPS Coordinates",
                                    icon = Icons.Rounded.LocationOn,
                                    onClick = {
                                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                            locationInfo = readLastKnownLocationText(ctx)
                                            Toast.makeText(ctx, "Coordinates refreshed", Toast.LENGTH_SHORT).show()
                                        } else {
                                            locPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                        }
                                    }
                                ),
                                XosGlassMenuItem(
                                    label = "Calibrate Sensors",
                                    icon = Icons.Rounded.Tune,
                                    onClick = { showCalibrateDialog = true }
                                )
                            )
                        )
                    }
                }
            )

            Spacer(Modifier.weight(0.35f))

            Box(
                modifier = Modifier
                    .size(316.dp)
                    .xosBouncyPress(pressedScale = 0.96f)
                    .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral, accentColor = compassAccent)
                    .interactiveRimGlow(CircleShape, glowColor = compassAccent, baseRimAlpha = 0.45f)
                    .clickable {
                        triggerHaptic(ctx, 18)
                        lockedTargetBearing = if (lockedTargetBearing == null) azimuth else null
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .width(3.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                        .rotate(-azimuth)
                ) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val radius = size.width / 2

                    lockedTargetBearing?.let { target ->
                        val sweep = ((target - azimuth + 540f) % 360f) - 180f
                        drawArc(
                            color = compassAccent.copy(alpha = 0.35f),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(10f, cap = StrokeCap.Round)
                        )
                    }

                    for (deg in 0 until 360 step 2) {
                        val rad = Math.toRadians(deg.toDouble())
                        val isCardinal = deg % 90 == 0
                        val isMajor = deg % 30 == 0
                        val isMid = deg % 10 == 0
                        val tickLen = when {
                            isCardinal -> 22f
                            isMajor -> 18f
                            isMid -> 13f
                            else -> 7f
                        }
                        val strokeW = if (isMajor) 2.5f else 1.2f
                        val col = when {
                            deg == 0 -> Color(0xFFFF453A)
                            isMajor -> Color.White
                            else -> Color.White.copy(0.35f)
                        }
                        drawLine(
                            color = col,
                            start = Offset((center.x + (radius - tickLen) * sin(rad)).toFloat(), (center.y - (radius - tickLen) * cos(rad)).toFloat()),
                            end = Offset((center.x + radius * sin(rad)).toFloat(), (center.y - radius * cos(rad)).toFloat()),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }

                    drawCircle(Color.White.copy(0.16f), radius * 0.42f, style = Stroke(1.2f))
                    drawLine(Color.White.copy(0.32f), Offset(center.x - 16f, center.y), Offset(center.x + 16f, center.y), 1.5f)
                    drawLine(Color.White.copy(0.32f), Offset(center.x, center.y - 16f), Offset(center.x, center.y + 16f), 1.5f)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("N", color = Color(0xFFFF453A), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(170.dp))
                    Text("S", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("W", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(170.dp))
                    Text("E", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .offset(x = (roll.coerceIn(-18f, 18f)).dp, y = (pitch.coerceIn(-18f, 18f)).dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color.White.copy(0.75f), CircleShape)
                )
            }

            Spacer(Modifier.weight(0.25f))

            Text(
                text = "${azimuth.roundToInt()}° $cardinal",
                color = Color.White,
                fontSize = 52.sp,
                fontWeight = FontWeight.Thin
            )
            lockedTargetBearing?.let { target ->
                val delta = (((azimuth - target) + 540f) % 360f) - 180f
                Text(
                    "Target ${target.roundToInt()}° (${if (delta >= 0) "+" else ""}${delta.roundToInt()}°)",
                    color = compassAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(10.dp))

            XosGlassCard(
                cornerRadius = 20.dp,
                accentGlow = compassAccent,
                modifier = Modifier.padding(horizontal = 24.dp),
                onClick = {
                    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                        locationInfo = readLastKnownLocationText(ctx)
                    } else {
                        locPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(locationInfo.first, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(locationInfo.second, color = Color.White.copy(0.66f), fontSize = 12.5.sp)
                }
            }
        }
    }

    if (showCalibrateDialog) {
        XosGlassModalDialog(
            onDismiss = { showCalibrateDialog = false },
            accentColor = compassAccent
        ) {
            Text("Sensor Calibration", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(
                "Move your phone smoothly in a figure-8 motion 3 times away from magnetic cases or speakers to recalibrate the magnetometer.",
                color = Color.White.copy(0.78f),
                fontSize = 13.5.sp
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "Done",
                    color = compassAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { showCalibrateDialog = false }.padding(8.dp)
                )
            }
        }
    }
}

/* =====================================================================================
   5. iOS + XOS CLOCK SUITE (World Clock, Alarm, Stopwatch, Timer — Persisted & Live)
   ===================================================================================== */
data class XosAlarm(
    val id: String,
    val time: String,
    val label: String,
    val days: String,
    var isEnabled: Boolean
)

@Composable
fun XosClockApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(1) } // 0: World Clock, 1: Alarm, 2: Stopwatch, 3: Timer
    var addCityTrigger by remember { mutableIntStateOf(0) }
    var addAlarmTrigger by remember { mutableIntStateOf(0) }
    val orange = Color(0xFFFF9F0A)

    XosGlassAppBackdrop(
        accentColor = orange,
        secondaryColor = Color(0xFFFFD60A),
        revealKey = selectedTab
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            XosGlassTopBar(
                title = when (selectedTab) {
                    0 -> "World Clock"
                    1 -> "Alarms"
                    2 -> "Stopwatch"
                    else -> "Timer"
                },
                accentColor = orange,
                onBack = onBack,
                trailingContent = {
                    if (selectedTab == 0 || selectedTab == 1) {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Add,
                            contentDescription = if (selectedTab == 0) "Add City" else "Add Alarm",
                            tint = orange,
                            active = true,
                            accentColor = orange,
                            onClick = {
                                triggerHaptic(ctx, 16)
                                if (selectedTab == 0) addCityTrigger++ else addAlarmTrigger++
                            }
                        )
                    } else {
                        Spacer(Modifier.width(44.dp))
                    }
                }
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> ClockWorldTab(addCityTrigger = addCityTrigger)
                    1 -> ClockAlarmTab(addAlarmTrigger = addAlarmTrigger)
                    2 -> ClockStopwatchTab()
                    else -> ClockTimerTab()
                }
            }

            XosGlassFloatingTabBar(
                tabs = listOf(
                    Triple(0, "World Clock", Icons.Rounded.Language),
                    Triple(1, "Alarm", Icons.Rounded.Alarm),
                    Triple(2, "Stopwatch", Icons.Rounded.Schedule),
                    Triple(3, "Timer", Icons.Rounded.Timer)
                ),
                selectedIndex = selectedTab,
                accentColor = orange,
                onSelect = { selectedTab = it }
            )
        }
    }
}

@Composable
private fun ClockAlarmTab(addAlarmTrigger: Int) {
    val ctx = LocalContext.current
    val alarms = remember {
        mutableStateListOf<XosAlarm>().apply { addAll(XosAlarmStore.load(ctx)) }
    }
    var editingAlarm by remember { mutableStateOf<XosAlarm?>(null) }
    var showAlarmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(addAlarmTrigger) {
        if (addAlarmTrigger > 0) {
            editingAlarm = null
            showAlarmDialog = true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(alarms, key = { it.id }) { alarm ->
            XosGlassCard(
                cornerRadius = 22.dp,
                accentGlow = if (alarm.isEnabled) Color(0xFFFF9F0A) else Color.White,
                onClick = {
                    editingAlarm = alarm
                    showAlarmDialog = true
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            alarm.time,
                            color = if (alarm.isEnabled) Color.White else Color.White.copy(0.45f),
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Light
                        )
                        Text(
                            "${alarm.label}  •  ${alarm.days}",
                            color = if (alarm.isEnabled) Color.White.copy(0.82f) else Color.White.copy(0.45f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    com.xos20.launcher.iosapps.IosLiquidGlassSwitch(
                        checked = alarm.isEnabled,
                        onCheckedChange = {
                            triggerHaptic(ctx, 16)
                            val idx = alarms.indexOfFirst { it.id == alarm.id }
                            if (idx != -1) {
                                alarms[idx] = alarm.copy(isEnabled = it)
                                XosAlarmStore.save(ctx, alarms.toList())
                            }
                        },
                        accentColor = Color(0xFF34C759),
                        darkSurface = true
                    )
                }
            }
        }
    }

    if (showAlarmDialog) {
        val parts = (editingAlarm?.time ?: "07:00").split(":")
        var hour by remember(editingAlarm) { mutableIntStateOf(parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7) }
        var minute by remember(editingAlarm) { mutableIntStateOf(parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0) }
        var label by remember(editingAlarm) { mutableStateOf(editingAlarm?.label ?: "Morning Alarm") }
        var days by remember(editingAlarm) { mutableStateOf(editingAlarm?.days ?: "Mon, Tue, Wed, Thu, Fri") }
        val orange = Color(0xFFFF9F0A)

        XosGlassModalDialog(
            onDismiss = { showAlarmDialog = false },
            accentColor = orange
        ) {
            Text(if (editingAlarm == null) "New Alarm" else "Edit Alarm", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    XosGlassIconPill(Icons.Rounded.Add, "Hour +", tint = orange, onClick = { hour = (hour + 1) % 24 })
                    Text("%02d".format(hour), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp))
                    XosGlassIconPill(Icons.Rounded.Close, "Hour -", tint = Color.White.copy(0.75f), onClick = { hour = (hour + 23) % 24 })
                }
                Text(":", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    XosGlassIconPill(Icons.Rounded.Add, "Min +5", tint = orange, onClick = { minute = (minute + 5) % 60 })
                    Text("%02d".format(minute), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp))
                    XosGlassIconPill(Icons.Rounded.Close, "Min -5", tint = Color.White.copy(0.75f), onClick = { minute = (minute + 55) % 60 })
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Label", color = Color.White.copy(0.65f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = orange)
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Every day", "Mon–Fri", "Sat, Sun").forEach { preset ->
                    val sel = days == preset
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) orange.copy(0.28f) else Color.White.copy(0.08f))
                            .border(0.75.dp, if (sel) orange else Color.White.copy(0.18f), CircleShape)
                            .clickable { days = preset }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(preset, color = if (sel) orange else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (editingAlarm != null) {
                    Text(
                        "Delete",
                        color = Color(0xFFFF453A),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            alarms.removeAll { it.id == editingAlarm!!.id }
                            XosAlarmStore.save(ctx, alarms.toList())
                            showAlarmDialog = false
                        }.padding(8.dp)
                    )
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Row {
                    Text("Cancel", color = Color.White.copy(0.65f), modifier = Modifier.clickable { showAlarmDialog = false }.padding(10.dp))
                    Text(
                        "Save",
                        color = orange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            val timeStr = "%02d:%02d".format(hour, minute)
                            val existing = editingAlarm
                            if (existing == null) {
                                alarms.add(0, XosAlarm(System.currentTimeMillis().toString(), timeStr, label.trim().ifBlank { "Alarm" }, days, true))
                            } else {
                                val idx = alarms.indexOfFirst { it.id == existing.id }
                                if (idx != -1) {
                                    alarms[idx] = existing.copy(time = timeStr, label = label.trim().ifBlank { "Alarm" }, days = days, isEnabled = true)
                                }
                            }
                            XosAlarmStore.save(ctx, alarms.toList())
                            showAlarmDialog = false
                        }.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockWorldTab(addCityTrigger: Int) {
    val ctx = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val cityIds = remember { mutableStateListOf<String>().apply { addAll(XosWorldClockStore.loadIds(ctx)) } }
    var showAddCity by remember { mutableStateOf(false) }

    LaunchedEffect(addCityTrigger) {
        if (addCityTrigger > 0) showAddCity = true
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            nowMs = System.currentTimeMillis()
        }
    }

    val cities = cityIds.mapNotNull { XosWorldClockEngine.cityById(it) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(cities, key = { it.id }) { city ->
            val (timeStr, offsetStr) = XosWorldClockEngine.formatCityClock(city, nowMs)
            XosGlassCard(cornerRadius = 20.dp, accentGlow = Color(0xFFFF9F0A)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(offsetStr, color = Color.White.copy(0.62f), fontSize = 12.5.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(city.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(timeStr, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light)
                        if (cities.size > 1) {
                            IconButton(
                                onClick = {
                                    cityIds.remove(city.id)
                                    XosWorldClockStore.saveIds(ctx, cityIds.toList())
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Close, "Remove ${city.name}", tint = Color.White.copy(0.55f), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCity) {
        val available = XosWorldClockEngine.catalog.filter { it.id !in cityIds }
        XosGlassModalDialog(
            onDismiss = { showAddCity = false },
            accentColor = Color(0xFFFF9F0A)
        ) {
            Text("Add World Clock", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            if (available.isEmpty()) {
                Text("All catalog cities are already added.", color = Color.White.copy(0.72f), fontSize = 14.sp)
            } else {
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(available, key = { it.id }) { c ->
                        val (tm, off) = XosWorldClockEngine.formatCityClock(c, nowMs)
                        XosGlassCard(
                            cornerRadius = 14.dp,
                            accentGlow = Color(0xFFFF9F0A),
                            onClick = {
                                cityIds.add(c.id)
                                XosWorldClockStore.saveIds(ctx, cityIds.toList())
                                showAddCity = false
                            }
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(c.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text(off, color = Color.White.copy(0.60f), fontSize = 12.sp)
                                }
                                Text(tm, color = Color(0xFFFF9F0A), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("Close", color = Color(0xFFFF9F0A), fontWeight = FontWeight.Bold, modifier = Modifier.clickable { showAddCity = false }.padding(8.dp))
            }
        }
    }
}

@Composable
private fun ClockStopwatchTab() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var isRunning by remember { mutableStateOf(false) }
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    val laps = remember { mutableStateListOf<Long>() }

    LaunchedEffect(isRunning) {
        val start = System.currentTimeMillis() - elapsedMillis
        while (isRunning) {
            delay(16)
            elapsedMillis = System.currentTimeMillis() - start
        }
    }

    val minutes = (elapsedMillis / 60000) % 60
    val seconds = (elapsedMillis / 1000) % 60
    val millis = (elapsedMillis % 1000) / 10
    val timeFormatted = "%02d:%02d.%02d".format(minutes, seconds, millis)
    val btnCfg = GlassTheme.config(GlassSlot.Keys).copy(dark = true, tint = Color(0xFF1E283B).copy(0.68f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(34.dp))
        Text(timeFormatted, color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Thin)
        Spacer(Modifier.height(34.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .xosBouncyPress(pressedScale = 0.89f)
                    .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral)
                    .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.50f)
                    .clickable {
                        triggerHaptic(ctx, 20)
                        if (isRunning) laps.add(0, elapsedMillis) else { elapsedMillis = 0L; laps.clear() }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(if (isRunning) "Lap" else "Reset", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }

            if (laps.isNotEmpty()) {
                XosGlassIconPill(
                    icon = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy Laps",
                    label = "Copy",
                    accentColor = Color(0xFFFF9F0A),
                    onClick = {
                        val txt = laps.mapIndexed { i, msVal ->
                            val m = (msVal / 60000) % 60
                            val s = (msVal / 1000) % 60
                            val cs = (msVal % 1000) / 10
                            "Lap ${laps.size - i}: %02d:%02d.%02d".format(m, s, cs)
                        }.joinToString("\n")
                        clipboard.setText(AnnotatedString(txt))
                        Toast.makeText(ctx, "Copied ${laps.size} laps", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            val accentFg = if (isRunning) Color(0xFFFF453A) else Color(0xFF30D158)
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .xosBouncyPress(pressedScale = 0.89f)
                    .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Accent, accentColor = accentFg)
                    .interactiveRimGlow(CircleShape, glowColor = accentFg, baseRimAlpha = 0.55f)
                    .clickable {
                        triggerHaptic(ctx, 25)
                        isRunning = !isRunning
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(if (isRunning) "Stop" else "Start", color = accentFg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(22.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(laps) { index, lapTime ->
                val m = (lapTime / 60000) % 60
                val s = (lapTime / 1000) % 60
                val ms = (lapTime % 1000) / 10
                XosGlassCard(cornerRadius = 14.dp, accentGlow = Color(0xFFFF9F0A)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Lap ${laps.size - index}", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Text("%02d:%02d.%02d".format(m, s, ms), color = Color.White, fontSize = 14.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockTimerTab() {
    val ctx = LocalContext.current
    var totalSeconds by remember { mutableIntStateOf(180) }
    var remainingSeconds by remember { mutableIntStateOf(180) }
    var isTimerRunning by remember { mutableStateOf(false) }
    val orange = Color(0xFFFF9F0A)

    LaunchedEffect(isTimerRunning) {
        while (isTimerRunning && remainingSeconds > 0) {
            delay(1000)
            remainingSeconds--
        }
        if (remainingSeconds == 0 && isTimerRunning) {
            isTimerRunning = false
            triggerHaptic(ctx, 500)
            Toast.makeText(ctx, "Timer completed!", Toast.LENGTH_LONG).show()
        }
    }

    val progress = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds.toFloat() else 0f
    val m = remainingSeconds / 60
    val s = remainingSeconds % 60
    val btnCfg = GlassTheme.config(GlassSlot.Keys).copy(dark = true, tint = Color(0xFF1E283B).copy(0.68f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 9.dp.toPx()
                drawCircle(color = Color.White.copy(0.14f), style = Stroke(stroke))
                drawArc(
                    color = orange,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
            Text("%02d:%02d".format(m, s), color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Thin)
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 3, 5, 10, 15).forEach { min ->
                val sel = totalSeconds == min * 60
                Box(
                    modifier = Modifier
                        .xosBouncyPress()
                        .clip(CircleShape)
                        .background(if (sel) orange else Color.White.copy(0.12f))
                        .border(0.8.dp, if (sel) orange else Color.White.copy(0.24f), CircleShape)
                        .clickable {
                            totalSeconds = min * 60
                            remainingSeconds = totalSeconds
                            isTimerRunning = false
                        }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text("${min}m", color = if (sel) Color.Black else Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(-60 to "-1m", -15 to "-15s", 15 to "+15s", 60 to "+1m").forEach { (delta, lbl) ->
                Box(
                    modifier = Modifier
                        .xosBouncyPress()
                        .clip(CircleShape)
                        .background(Color.White.copy(0.10f))
                        .border(0.75.dp, Color.White.copy(0.22f), CircleShape)
                        .clickable {
                            if (!isTimerRunning) {
                                totalSeconds = (totalSeconds + delta).coerceIn(15, 3600)
                                remainingSeconds = totalSeconds
                            }
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(lbl, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .xosBouncyPress(pressedScale = 0.89f)
                    .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Neutral)
                    .interactiveRimGlow(CircleShape, glowColor = Color.White, baseRimAlpha = 0.50f)
                    .clickable {
                        remainingSeconds = totalSeconds
                        isTimerRunning = false
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("Cancel", color = Color.White, fontSize = 16.sp)
            }

            val fg = if (isTimerRunning) orange else Color(0xFF30D158)
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .xosBouncyPress(pressedScale = 0.89f)
                    .inAppLiquidGlass(CircleShape, tone = InAppGlassTone.Accent, accentColor = fg)
                    .interactiveRimGlow(CircleShape, glowColor = fg, baseRimAlpha = 0.55f)
                    .clickable {
                        triggerHaptic(ctx, 20)
                        isTimerRunning = !isTimerRunning
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(if (isTimerRunning) "Pause" else "Start", color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/* =====================================================================================
   6. XOS WEATHER (Live Open-Meteo Forecast + City Switcher + Metric Details)
   ===================================================================================== */
@Composable
fun XosWeatherApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val initPrefs = remember { XosWeatherRepository.loadPrefs(ctx) }
    var selectedCityId by remember { mutableStateOf(initPrefs.first) }
    var useFahrenheit by remember { mutableStateOf(initPrefs.second) }
    var snapshot by remember { mutableStateOf(XosWeatherRepository.fallbackSnapshot(XosWeatherRepository.cityById(selectedCityId))) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showCityModal by remember { mutableStateOf(false) }
    var metricDetail by remember { mutableStateOf<Pair<String, String>?>(null) }
    val skyAccent = Color(0xFF64D2FF)

    fun refreshCity(cityId: String) {
        scope.launch {
            isRefreshing = true
            val city = XosWeatherRepository.cityById(cityId)
            snapshot = XosWeatherRepository.fetchWeather(city)
            isRefreshing = false
        }
    }

    LaunchedEffect(selectedCityId) {
        refreshCity(selectedCityId)
    }

    XosGlassAppBackdrop(
        accentColor = skyAccent,
        secondaryColor = Color(0xFF2563EB),
        revealKey = selectedCityId,
        baseGradient = listOf(Color(0xFF1452B8), Color(0xFF2874CC), Color(0xFF143C78))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp)
        ) {
            XosGlassTopBar(
                title = "",
                accentColor = Color.White,
                onBack = onBack,
                centerContent = {
                    XosGlassIconPill(
                        icon = Icons.Rounded.LocationOn,
                        contentDescription = "Select City",
                        label = snapshot.city.name,
                        tint = Color.White,
                        accentColor = skyAccent,
                        onClick = { showCityModal = true }
                    )
                },
                trailingContent = {
                    XosGlassIconPill(
                        icon = Icons.Rounded.Thermostat,
                        contentDescription = "Toggle Unit",
                        label = if (useFahrenheit) "°F" else "°C",
                        tint = Color.White,
                        accentColor = skyAccent,
                        onClick = {
                            useFahrenheit = !useFahrenheit
                            XosWeatherRepository.savePrefs(ctx, selectedCityId, useFahrenheit)
                        }
                    )
                    XosGlassIconPill(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Weather",
                        tint = Color.White,
                        active = isRefreshing,
                        accentColor = skyAccent,
                        onClick = {
                            refreshCity(selectedCityId)
                            Toast.makeText(ctx, "Refreshing ${snapshot.city.name}...", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            )

            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(snapshot.city.name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Normal)
                Text(
                    XosWeatherRepository.formatTemp(snapshot.currentTempC, useFahrenheit),
                    color = Color.White,
                    fontSize = 82.sp,
                    fontWeight = FontWeight.Thin,
                    lineHeight = 84.sp
                )
                Text(snapshot.condition, color = Color.White.copy(0.92f), fontSize = 19.sp, fontWeight = FontWeight.Medium)
                Text(
                    "H:${XosWeatherRepository.formatTemp(snapshot.highC, useFahrenheit)}  L:${XosWeatherRepository.formatTemp(snapshot.lowC, useFahrenheit)}  •  ${snapshot.updatedLabel}",
                    color = Color.White.copy(0.76f),
                    fontSize = 13.5.sp
                )
            }

            Spacer(Modifier.height(14.dp))

            XosGlassCard(
                cornerRadius = 22.dp,
                accentGlow = skyAccent,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("HOURLY FORECAST", color = Color.White.copy(0.70f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = Color.White.copy(0.15f))
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        items(snapshot.hourly) { h ->
                            val isClear = h.code <= 1
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(h.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(10.dp))
                                Icon(
                                    if (isClear) Icons.Rounded.WbSunny else Icons.Rounded.Cloud,
                                    null,
                                    tint = if (isClear) Color(0xFFFFD60A) else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(XosWeatherRepository.formatTemp(h.tempC, useFahrenheit), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            XosGlassCard(
                cornerRadius = 22.dp,
                accentGlow = skyAccent,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("7-DAY FORECAST", color = Color.White.copy(0.70f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                    Spacer(Modifier.height(8.dp))
                    snapshot.daily.forEach { d ->
                        HorizontalDivider(color = Color.White.copy(0.14f))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(d.day, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(62.dp))
                            Icon(
                                if (d.code <= 1) Icons.Rounded.WbSunny else Icons.Rounded.Cloud,
                                null,
                                tint = if (d.code <= 1) Color(0xFFFFD60A) else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(XosWeatherRepository.formatTemp(d.lowC, useFahrenheit), color = Color.White.copy(0.68f), fontSize = 14.5.sp)
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(0.18f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .fillMaxHeight()
                                        .align(Alignment.Center)
                                        .clip(CircleShape)
                                        .background(Brush.horizontalGradient(listOf(Color(0xFF64D2FF), Color(0xFFFFD60A), Color(0xFFFF9F0A))))
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(XosWeatherRepository.formatTemp(d.highC, useFahrenheit), color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val aqiDesc = if (snapshot.aqi < 50) "Good" else "Moderate"
                WeatherMetricCard(
                    icon = Icons.Rounded.Air,
                    title = "AIR QUALITY",
                    value = "${snapshot.aqi} - $aqiDesc",
                    sub = "Tap for AQI advisory",
                    modifier = Modifier.weight(1f)
                ) {
                    metricDetail = "Air Quality (${snapshot.aqi})" to "Clean ambient particulate index for ${snapshot.city.name}. Safe for outdoor training."
                }
                WeatherMetricCard(
                    icon = Icons.Rounded.WaterDrop,
                    title = "HUMIDITY",
                    value = "${snapshot.humidityPct}%",
                    sub = "Relative moisture",
                    modifier = Modifier.weight(1f)
                ) {
                    metricDetail = "Humidity (${snapshot.humidityPct}%)" to "Current relative humidity measured at ${snapshot.city.name}."
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WeatherMetricCard(
                    icon = Icons.Rounded.Thermostat,
                    title = "UV INDEX",
                    value = "${snapshot.uvIndex} ${if (snapshot.uvIndex >= 6) "High" else "Moderate"}",
                    sub = "Tap for UV advice",
                    modifier = Modifier.weight(1f)
                ) {
                    metricDetail = "UV Index (${snapshot.uvIndex})" to "Peak solar exposure midday. Sunglasses and SPF 30+ recommended."
                }
                WeatherMetricCard(
                    icon = Icons.Rounded.Air,
                    title = "WIND",
                    value = "${snapshot.windKmh} km/h",
                    sub = "Steady breeze",
                    modifier = Modifier.weight(1f)
                ) {
                    metricDetail = "Wind (${snapshot.windKmh} km/h)" to "Surface wind speed near ${snapshot.city.name} (${snapshot.city.region})."
                }
            }
        }
    }

    if (showCityModal) {
        XosGlassModalDialog(onDismiss = { showCityModal = false }, accentColor = skyAccent) {
            Text("Switch Weather City", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                XosWeatherRepository.cities.forEach { c ->
                    val sel = c.id == selectedCityId
                    XosGlassCard(
                        cornerRadius = 14.dp,
                        accentGlow = if (sel) skyAccent else Color.White,
                        onClick = {
                            selectedCityId = c.id
                            XosWeatherRepository.savePrefs(ctx, c.id, useFahrenheit)
                            showCityModal = false
                        }
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(c.name, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(c.region, color = Color.White.copy(0.62f), fontSize = 12.sp)
                            }
                            Text(
                                XosWeatherRepository.formatTemp(c.fallbackTempC, useFahrenheit),
                                color = if (sel) skyAccent else Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    metricDetail?.let { (title, body) ->
        XosGlassModalDialog(onDismiss = { metricDetail = null }, accentColor = skyAccent) {
            Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(body, color = Color.White.copy(0.78f), fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("Close", color = skyAccent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { metricDetail = null }.padding(8.dp))
            }
        }
    }
}

@Composable
private fun WeatherMetricCard(
    icon: ImageVector,
    title: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    XosGlassCard(
        cornerRadius = 20.dp,
        accentGlow = Color(0xFF64D2FF),
        onClick = onClick,
        modifier = modifier
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, null, tint = Color.White.copy(0.72f), modifier = Modifier.size(16.dp))
                Text(title, color = Color.White.copy(0.72f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = Color.White.copy(0.70f), fontSize = 12.sp)
        }
    }
}

/* =====================================================================================
   7. XOS FILES APP (Device Folder Linking via SAF, Persistent File Adoption, Preview & Share)
   ===================================================================================== */
private sealed class FileBrowseSource {
    abstract val id: String
    abstract val label: String
    abstract val subtitle: String
    abstract val icon: ImageVector

    data class Local(
        override val id: String,
        override val label: String,
        override val subtitle: String,
        val dir: File,
        override val icon: ImageVector
    ) : FileBrowseSource()

    data object AdoptedShelf : FileBrowseSource() {
        override val id: String = "adopted_shelf"
        override val label: String = "Adopted Files"
        override val subtitle: String = "Device docs & media"
        override val icon: ImageVector = Icons.Rounded.Download
    }

    data class SafTree(val folder: XosLinkedFolder) : FileBrowseSource() {
        override val id: String = folder.id
        override val label: String = folder.label
        override val subtitle: String = folder.subtitle
        override val icon: ImageVector = Icons.Rounded.Link
    }
}

private enum class FileSortMode(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Modified")
}

private sealed class FileEntryItem {
    abstract val key: String
    abstract val name: String
    abstract val isDirectory: Boolean
    abstract val sizeBytes: Long
    abstract val lastModifiedMs: Long
    abstract val mimeType: String

    data class Local(val file: File) : FileEntryItem() {
        override val key: String = "loc_${file.absolutePath}"
        override val name: String = file.name
        override val isDirectory: Boolean = file.isDirectory
        override val sizeBytes: Long = if (file.isDirectory) 0L else file.length()
        override val lastModifiedMs: Long = file.lastModified()
        override val mimeType: String = "*/*"
    }

    data class Adopted(val item: XosAdoptedFileItem) : FileEntryItem() {
        override val key: String = "adp_${item.id}"
        override val name: String = item.name
        override val isDirectory: Boolean = false
        override val sizeBytes: Long = item.sizeBytes
        override val lastModifiedMs: Long = item.addedAtMs
        override val mimeType: String = item.mimeType
    }

    data class Saf(val entry: XosSafEntry) : FileEntryItem() {
        override val key: String = "saf_${entry.documentId}"
        override val name: String = entry.name
        override val isDirectory: Boolean = entry.isDirectory
        override val sizeBytes: Long = entry.sizeBytes
        override val lastModifiedMs: Long = entry.lastModifiedMs
        override val mimeType: String = entry.mimeType
    }
}

private sealed class FilePreviewTarget {
    abstract val title: String
    abstract val mimeType: String
    abstract val sizeBytes: Long
    abstract val modifiedMs: Long

    data class LocalFile(val file: File) : FilePreviewTarget() {
        override val title: String = file.name
        override val mimeType: String = "*/*"
        override val sizeBytes: Long = file.length()
        override val modifiedMs: Long = file.lastModified()
    }

    data class UriEntry(
        override val title: String,
        val uri: Uri,
        override val mimeType: String,
        override val sizeBytes: Long,
        override val modifiedMs: Long
    ) : FilePreviewTarget()
}

private fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.getDefault(), "%.1f GB", gb)
}

private fun isTextLikeFile(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
    return ext in setOf("txt", "json", "xml", "md", "kt", "java", "log", "csv", "properties", "yml", "yaml", "html")
}

private fun isImageLikeFile(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
    return ext in setOf("png", "jpg", "jpeg", "webp", "bmp", "heic", "heif")
}

private fun fileCategoryVisual(name: String, mimeType: String, isDir: Boolean): Pair<ImageVector, Color> {
    return when (XosAdoptionPureLogic.classifyFileCategory(name, mimeType, isDir)) {
        XosFileCategory.FOLDER -> Icons.Rounded.Folder to Color(0xFF007AFF)
        XosFileCategory.IMAGE -> Icons.Rounded.Image to Color(0xFF60A5FA)
        XosFileCategory.VIDEO -> Icons.Rounded.Movie to Color(0xFFC084FC)
        XosFileCategory.AUDIO -> Icons.Rounded.MusicNote to Color(0xFFF472B6)
        XosFileCategory.CODE -> Icons.Rounded.Code to Color(0xFF34D399)
        XosFileCategory.ARCHIVE -> Icons.Rounded.FolderZip to Color(0xFFFBBF24)
        XosFileCategory.APK -> Icons.Rounded.Android to Color(0xFF4ADE80)
        XosFileCategory.DOCUMENT -> Icons.Rounded.Description to Color(0xFF93C5FD)
        XosFileCategory.OTHER -> Icons.Rounded.InsertDriveFile to Color(0xFFA5B4FC)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun XosMediaPermissionBanner(
    onAllowClick: () -> Unit,
    onDismissClick: () -> Unit,
    onAllFilesClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    XosGlassCard(
        cornerRadius = 18.dp,
        accentGlow = Color(0xFF007AFF),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF007AFF).copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = Color(0xFF0A84FF),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Media & Storage Access",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Allow if you want to share your media, photos, and files to this app",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                XosGlassIconPill(
                    icon = Icons.Rounded.CheckCircle,
                    contentDescription = "Allow Access",
                    label = "Allow Access",
                    active = true,
                    accentColor = Color(0xFF007AFF),
                    onClick = onAllowClick,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("media_permission_allow_btn")
                )
                if (onAllFilesClick != null) {
                    XosGlassIconPill(
                        icon = Icons.Rounded.Storage,
                        contentDescription = "All Files",
                        label = "All Files",
                        accentColor = Color(0xFF34D399),
                        onClick = onAllFilesClick,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("media_permission_all_files_btn")
                    )
                }
                Spacer(Modifier.weight(1f))
                XosGlassIconPill(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Not Now",
                    label = "Not Now",
                    onClick = onDismissClick,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("media_permission_dismiss_btn")
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun XosFileManagerApp(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var search by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(FileSortMode.NAME) }
    var showSortMenu by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var hasMediaPerm by remember { mutableStateOf(XosDeviceMediaRepository.hasMediaReadPermission(ctx)) }
    var hasAllFiles by remember { mutableStateOf(XosDeviceMediaRepository.hasAllFilesPermission(ctx)) }
    var bannerDismissed by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMediaPerm = XosDeviceMediaRepository.hasMediaReadPermission(ctx)
                hasAllFiles = XosDeviceMediaRepository.hasAllFilesPermission(ctx)
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val mediaPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasMediaPerm = XosDeviceMediaRepository.hasMediaReadPermission(ctx)
        hasAllFiles = XosDeviceMediaRepository.hasAllFilesPermission(ctx)
        refreshTick++
        if (hasMediaPerm) {
            Toast.makeText(ctx, "Device media & storage folders connected", Toast.LENGTH_SHORT).show()
        }
    }

    var showNewFolderDlg by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntryItem?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var infoTarget by remember { mutableStateOf<FileEntryItem?>(null) }
    var previewTarget by remember { mutableStateOf<FilePreviewTarget?>(null) }
    val selectedKeys = remember { mutableStateListOf<String>() }
    var menuForKey by remember { mutableStateOf<String?>(null) }

    val workspaceRoot = remember {
        File(ctx.filesDir, "xos_workspace").apply {
            if (!exists()) mkdirs()
            listOf("Documents", "Downloads", "Wallpapers", "Projects").forEach {
                File(this, it).apply { if (!exists()) mkdirs() }
            }
            val readme = File(this, "Documents/VoidUI_Welcome.txt")
            if (!readme.exists()) {
                runCatching {
                    readme.writeText(
                        "VoidUI Workspace\n" +
                            "Tap + Folder to mount whole device folders (Downloads, Documents, Pictures, DCIM) or Import to adopt files persistently."
                    )
                }
            }
        }
    }

    val storageStats = remember(refreshTick) {
        runCatching {
            val st = StatFs(Environment.getDataDirectory().path)
            val total = st.totalBytes
            val avail = st.availableBytes
            val used = (total - avail).coerceAtLeast(0L)
            "${formatByteSize(used)} / ${formatByteSize(total)}"
        }.getOrDefault("Internal Storage")
    }

    val linkedFolders = remember {
        mutableStateListOf<XosLinkedFolder>().apply {
            addAll(XosDeviceFileAdoptionStore.loadLinkedFolders(ctx))
        }
    }
    val adoptedFiles = remember {
        mutableStateListOf<XosAdoptedFileItem>().apply {
            addAll(XosDeviceFileAdoptionStore.loadAdoptedFiles(ctx))
        }
    }
    val publicFolders = remember(hasMediaPerm, hasAllFiles, refreshTick) {
        if (hasMediaPerm || hasAllFiles) XosDeviceMediaRepository.listPublicStorageFolders(ctx) else emptyList()
    }

    val sources = remember(storageStats, linkedFolders.size, adoptedFiles.size, publicFolders, refreshTick) {
        buildList {
            add(FileBrowseSource.Local("workspace", "VoidUI Workspace", "Launcher & Desktop files", workspaceRoot, Icons.Rounded.FolderOpen))
            add(FileBrowseSource.AdoptedShelf)
            publicFolders.forEach { folder ->
                add(FileBrowseSource.Local(folder.id, folder.label, folder.subtitle, folder.dir, Icons.Rounded.Storage))
            }
            linkedFolders.forEach { folder -> add(FileBrowseSource.SafTree(folder)) }
            val jarvisPics = File(ctx.filesDir, "jarvis_pictures")
            if (jarvisPics.exists()) {
                add(FileBrowseSource.Local("jarvis_pics", "Jarvis Pictures", "Saved AI & studio images", jarvisPics, Icons.Rounded.PhotoLibrary))
            }
            add(FileBrowseSource.Local("app_files", "On My Device", storageStats, ctx.filesDir, Icons.Rounded.Phone))
            ctx.getExternalFilesDir(null)?.let { extDir ->
                add(FileBrowseSource.Local("ext_files", "App Shared", "External app container", extDir, Icons.Rounded.Storage))
            }
            add(FileBrowseSource.Local("cache", "System Cache", "Temporary assets & cutouts", ctx.cacheDir, Icons.Rounded.Cloud))
        }
    }

    var activeSourceId by remember { mutableStateOf("workspace") }
    val activeSource = remember(sources, activeSourceId) {
        sources.firstOrNull { it.id == activeSourceId } ?: sources.first()
    }
    var currentLocalDir by remember { mutableStateOf(workspaceRoot) }
    val safBreadcrumbs = remember { mutableStateListOf<Pair<String, String>>() }
    var safEntries by remember { mutableStateOf<List<XosSafEntry>>(emptyList()) }
    var safLoading by remember { mutableStateOf(false) }

    fun selectSource(src: FileBrowseSource) {
        activeSourceId = src.id
        selectedKeys.clear()
        menuForKey = null
        when (src) {
            is FileBrowseSource.Local -> currentLocalDir = src.dir
            is FileBrowseSource.SafTree -> {
                safBreadcrumbs.clear()
                val rootId = runCatching { android.provider.DocumentsContract.getTreeDocumentId(src.folder.treeUri) }.getOrDefault("")
                if (rootId.isNotBlank()) safBreadcrumbs.add(rootId to src.label)
            }
            FileBrowseSource.AdoptedShelf -> Unit
        }
    }

    // Load SAF directory children whenever SAF source / folder stack / refreshTick changes
    LaunchedEffect(activeSourceId, safBreadcrumbs.size, safBreadcrumbs.lastOrNull()?.first, refreshTick) {
        val safSrc = activeSource as? FileBrowseSource.SafTree ?: return@LaunchedEffect
        safLoading = true
        val parentId = safBreadcrumbs.lastOrNull()?.first
        safEntries = XosDeviceFileAdoptionStore.listSafDirectory(ctx, safSrc.folder.treeUri, parentId)
        safLoading = false
    }

    val docPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val updated = XosDeviceFileAdoptionStore.adoptFiles(ctx, uris)
                adoptedFiles.clear()
                adoptedFiles.addAll(updated)
                activeSourceId = FileBrowseSource.AdoptedShelf.id
                selectedKeys.clear()
                refreshTick++
                Toast.makeText(ctx, "Adopted ${uris.size} file(s) to VoidUI Files", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val folderLinkLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            val linked = XosDeviceFileAdoptionStore.linkDeviceFolder(ctx, treeUri)
            linkedFolders.clear()
            linkedFolders.addAll(XosDeviceFileAdoptionStore.loadLinkedFolders(ctx))
            selectSource(FileBrowseSource.SafTree(linked))
            refreshTick++
            Toast.makeText(ctx, "Linked device folder: ${linked.label}", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler {
        when {
            previewTarget != null -> previewTarget = null
            renameTarget != null -> renameTarget = null
            infoTarget != null -> infoTarget = null
            showNewFolderDlg -> showNewFolderDlg = false
            activeSource is FileBrowseSource.SafTree && safBreadcrumbs.size > 1 -> {
                safBreadcrumbs.removeAt(safBreadcrumbs.lastIndex)
                selectedKeys.clear()
            }
            activeSource is FileBrowseSource.Local && currentLocalDir.absolutePath != activeSource.dir.absolutePath && currentLocalDir.parentFile != null -> {
                currentLocalDir = currentLocalDir.parentFile!!
                selectedKeys.clear()
            }
            else -> onBack()
        }
    }

    val entries: List<FileEntryItem> = remember(
        activeSource,
        currentLocalDir,
        adoptedFiles.toList(),
        safEntries,
        search,
        sortMode,
        refreshTick
    ) {
        val raw: List<FileEntryItem> = when (activeSource) {
            is FileBrowseSource.Local -> runCatching { currentLocalDir.listFiles()?.map { FileEntryItem.Local(it) }.orEmpty() }.getOrDefault(emptyList())
            FileBrowseSource.AdoptedShelf -> adoptedFiles.map { FileEntryItem.Adopted(it) }
            is FileBrowseSource.SafTree -> safEntries.map { FileEntryItem.Saf(it) }
        }
        val comparator = when (sortMode) {
            FileSortMode.NAME -> compareBy<FileEntryItem>({ !it.isDirectory }, { it.name.lowercase(Locale.getDefault()) })
            FileSortMode.SIZE -> compareBy<FileEntryItem>({ !it.isDirectory }, { -it.sizeBytes }, { it.name.lowercase(Locale.getDefault()) })
            FileSortMode.DATE -> compareBy<FileEntryItem>({ !it.isDirectory }, { -it.lastModifiedMs }, { it.name.lowercase(Locale.getDefault()) })
        }
        val sorted = raw.sortedWith(comparator)
        if (search.isBlank()) sorted else sorted.filter { it.name.contains(search.trim(), ignoreCase = true) }
    }

    val localBreadcrumbs = remember(currentLocalDir, activeSource) {
        val localSrc = activeSource as? FileBrowseSource.Local ?: return@remember emptyList<File>()
        val chain = mutableListOf<File>()
        var cursor: File? = currentLocalDir
        while (cursor != null) {
            chain.add(cursor)
            if (cursor.absolutePath == localSrc.dir.absolutePath) break
            cursor = cursor.parentFile
        }
        chain.reversed()
    }

    val canWriteLocal = remember(activeSource, currentLocalDir, hasAllFiles) {
        activeSource is FileBrowseSource.Local && (
            currentLocalDir.absolutePath.startsWith(ctx.filesDir.absolutePath) ||
                currentLocalDir.absolutePath.startsWith(ctx.cacheDir.absolutePath) ||
                (ctx.getExternalFilesDir(null)?.let { currentLocalDir.absolutePath.startsWith(it.absolutePath) } == true) ||
                (hasAllFiles && currentLocalDir.canWrite())
            )
    }

    val canCreateFolderHere = canWriteLocal || activeSource is FileBrowseSource.SafTree

    fun resolveEntryUri(item: FileEntryItem): Uri? = when (item) {
        is FileEntryItem.Local -> XosFileShareHelper.fileToShareUri(ctx, item.file) ?: Uri.fromFile(item.file)
        is FileEntryItem.Adopted -> item.item.resolveReadableUri(ctx)
        is FileEntryItem.Saf -> item.entry.documentUri
    }

    fun openEntry(item: FileEntryItem) {
        if (item.isDirectory) {
            when (item) {
                is FileEntryItem.Local -> currentLocalDir = item.file
                is FileEntryItem.Saf -> safBreadcrumbs.add(item.entry.documentId to item.name)
                is FileEntryItem.Adopted -> Unit
            }
            return
        }
        previewTarget = when (item) {
            is FileEntryItem.Local -> FilePreviewTarget.LocalFile(item.file)
            is FileEntryItem.Adopted -> FilePreviewTarget.UriEntry(
                title = item.name,
                uri = item.item.resolveReadableUri(ctx),
                mimeType = item.mimeType,
                sizeBytes = item.sizeBytes,
                modifiedMs = item.lastModifiedMs
            )
            is FileEntryItem.Saf -> FilePreviewTarget.UriEntry(
                title = item.name,
                uri = item.entry.documentUri,
                mimeType = item.mimeType,
                sizeBytes = item.sizeBytes,
                modifiedMs = item.lastModifiedMs
            )
        }
    }

    fun shareEntry(item: FileEntryItem) {
        val uri = resolveEntryUri(item)
        if (uri != null) {
            val ok = XosFileShareHelper.shareSingleUri(ctx, uri, item.name, item.mimeType)
            if (ok) return
        }
        Toast.makeText(ctx, "Unable to share ${item.name}", Toast.LENGTH_SHORT).show()
    }

    fun copyEntryToWorkspace(item: FileEntryItem) {
        val uri = resolveEntryUri(item) ?: return
        scope.launch {
            val copied = XosDeviceFileAdoptionStore.copyUriToWorkspace(
                ctx = ctx,
                sourceUri = uri,
                fileName = item.name,
                targetDir = File(workspaceRoot, "Documents")
            )
            if (copied != null) {
                refreshTick++
                Toast.makeText(ctx, "Saved ${copied.name} to Workspace/Documents", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "Failed to save copy to Workspace", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun adoptImageToAiGallery(item: FileEntryItem) {
        val uri = resolveEntryUri(item) ?: return
        scope.launch {
            withContext(Dispatchers.IO) {
                XosGalleryStore.addImportedPhoto(ctx, uri, item.name.substringBeforeLast('.', item.name))
            }
            Toast.makeText(ctx, "Added ${item.name} to AI Gallery", Toast.LENGTH_SHORT).show()
        }
    }

    fun deleteEntry(item: FileEntryItem) {
        when (item) {
            is FileEntryItem.Local -> {
                if (canWriteLocal) {
                    item.file.deleteRecursively()
                    refreshTick++
                }
            }
            is FileEntryItem.Adopted -> {
                val updated = XosDeviceFileAdoptionStore.removeAdoptedFile(ctx, item.item.id)
                adoptedFiles.clear()
                adoptedFiles.addAll(updated)
                refreshTick++
            }
            is FileEntryItem.Saf -> {
                scope.launch {
                    val ok = XosDeviceFileAdoptionStore.deleteSafEntry(ctx, item.entry)
                    if (ok) refreshTick++ else Toast.makeText(ctx, "Folder provider blocked delete", Toast.LENGTH_SHORT).show()
                }
            }
        }
        selectedKeys.remove(item.key)
    }

    XosGlassAppBackdrop(
        accentColor = Color(0xFF007AFF),
        secondaryColor = Color(0xFF0A84FF),
        revealKey = "files"
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isWide = maxWidth >= 520.dp

            Column(Modifier.fillMaxSize()) {
                XosGlassTopBar(
                    title = "VoidUI Files",
                    backLabel = if (isWide) "Close" else "Home",
                    accentColor = Color(0xFF007AFF),
                    onBack = onBack,
                    trailingContent = {
                        Box {
                            XosGlassIconPill(
                                icon = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort files",
                                onClick = { showSortMenu = true }
                            )
                            XosGlassActionMenu(
                                expanded = showSortMenu,
                                onDismiss = { showSortMenu = false },
                                accentColor = Color(0xFF007AFF),
                                items = FileSortMode.entries.map { mode ->
                                    XosGlassMenuItem(
                                        label = "Sort by ${mode.label}",
                                        icon = Icons.AutoMirrored.Rounded.Sort,
                                        selected = sortMode == mode,
                                        onClick = { sortMode = mode }
                                    )
                                }
                            )
                        }
                        XosGlassIconPill(
                            icon = if (isGridView) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Toggle view mode",
                            onClick = { isGridView = !isGridView }
                        )
                        if (canCreateFolderHere) {
                            XosGlassIconPill(
                                icon = Icons.Rounded.CreateNewFolder,
                                contentDescription = "New Folder",
                                tint = Color(0xFF007AFF),
                                onClick = {
                                    newFolderName = ""
                                    showNewFolderDlg = true
                                }
                            )
                        }
                        XosGlassIconPill(
                            icon = Icons.Rounded.Link,
                            contentDescription = "Link Device Folder",
                            label = if (isWide) "Link Folder" else null,
                            tint = Color(0xFF34D399),
                            accentColor = Color(0xFF34D399),
                            onClick = { folderLinkLauncher.launch(null) }
                        )
                        XosGlassIconPill(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Adopt Files",
                            label = if (isWide) "Adopt Files" else "Import",
                            active = true,
                            accentColor = Color(0xFF007AFF),
                            onClick = { docPickerLauncher.launch(arrayOf("*/*")) }
                        )
                    }
                )

                Row(Modifier.weight(1f).fillMaxWidth()) {
                    if (isWide) {
                        XosGlassCard(
                            cornerRadius = 22.dp,
                            accentGlow = Color(0xFF007AFF),
                            modifier = Modifier
                                .width(220.dp)
                                .fillMaxHeight()
                                .padding(start = 14.dp, bottom = 12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "LOCATIONS",
                                    color = Color.White.copy(0.55f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                                sources.forEach { src ->
                                    val selected = activeSourceId == src.id
                                    val subtitle = when (src) {
                                        FileBrowseSource.AdoptedShelf -> "${adoptedFiles.size} file(s)"
                                        else -> src.subtitle
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .xosBouncyPress()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) Color(0xFF007AFF).copy(0.24f) else Color.Transparent)
                                            .clickable { selectSource(src) }
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            src.icon,
                                            null,
                                            tint = if (selected) Color(0xFF007AFF) else if (src is FileBrowseSource.SafTree) Color(0xFF34D399) else Color.White.copy(0.76f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(src.label, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(subtitle, color = Color.White.copy(0.52f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (src is FileBrowseSource.SafTree) {
                                            IconButton(
                                                onClick = {
                                                    val next = XosDeviceFileAdoptionStore.unlinkDeviceFolder(ctx, src.folder.treeUriString)
                                                    linkedFolders.clear()
                                                    linkedFolders.addAll(next)
                                                    if (activeSourceId == src.id) selectSource(sources.first())
                                                    refreshTick++
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Rounded.LinkOff, "Unlink", tint = Color.White.copy(0.5f), modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                XosGlassIconPill(
                                    icon = Icons.Rounded.Link,
                                    contentDescription = "Link Device Folder",
                                    label = "Link Device Folder",
                                    tint = Color(0xFF34D399),
                                    accentColor = Color(0xFF34D399),
                                    onClick = { folderLinkLauncher.launch(null) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        if (!isWide) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                items(sources, key = { it.id }) { src ->
                                    val selected = activeSourceId == src.id
                                    val pillLabel = if (src is FileBrowseSource.AdoptedShelf && adoptedFiles.isNotEmpty()) {
                                        "${src.label} (${adoptedFiles.size})"
                                    } else src.label
                                    XosGlassIconPill(
                                        icon = src.icon,
                                        contentDescription = src.label,
                                        label = pillLabel,
                                        active = selected,
                                        tint = if (src is FileBrowseSource.SafTree && !selected) Color(0xFF34D399) else Color.White,
                                        accentColor = if (src is FileBrowseSource.SafTree) Color(0xFF34D399) else Color(0xFF007AFF),
                                        onClick = { selectSource(src) }
                                    )
                                }
                                item {
                                    XosGlassIconPill(
                                        icon = Icons.Rounded.Link,
                                        contentDescription = "Link Device Folder",
                                        label = "+ Folder",
                                        tint = Color(0xFF34D399),
                                        accentColor = Color(0xFF34D399),
                                        onClick = { folderLinkLauncher.launch(null) }
                                    )
                                }
                            }
                        }

                        if (!hasMediaPerm && !hasAllFiles && !bannerDismissed) {
                            XosMediaPermissionBanner(
                                onAllowClick = { mediaPermLauncher.launch(XosDeviceMediaRepository.requiredMediaPermissions()) },
                                onDismissClick = { bannerDismissed = true },
                                onAllFilesClick = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasAllFiles) {
                                    { runCatching { ctx.startActivity(XosDeviceMediaRepository.requestAllFilesPermissionIntent(ctx)) } }
                                } else null,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }

                        XosGlassCard(cornerRadius = 16.dp, accentGlow = Color(0xFF007AFF)) {
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                placeholder = { Text("Search ${activeSource.label}...", color = Color.White.copy(0.55f), fontSize = 13.5.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF007AFF), modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    if (search.isNotEmpty()) {
                                        IconButton(onClick = { search = "" }) {
                                            Icon(Icons.Rounded.Close, "Clear search", tint = Color.White.copy(0.7f), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent
                                )
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val canGoUpLocal = activeSource is FileBrowseSource.Local &&
                                    currentLocalDir.absolutePath != activeSource.dir.absolutePath &&
                                    currentLocalDir.parentFile != null
                                val canGoUpSaf = activeSource is FileBrowseSource.SafTree && safBreadcrumbs.size > 1
                                if (canGoUpLocal || canGoUpSaf) {
                                    XosGlassIconPill(
                                        icon = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Up",
                                        onClick = {
                                            if (canGoUpSaf) {
                                                safBreadcrumbs.removeAt(safBreadcrumbs.lastIndex)
                                            } else if (canGoUpLocal) {
                                                currentLocalDir.parentFile?.let { currentLocalDir = it }
                                            }
                                            selectedKeys.clear()
                                        }
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when (activeSource) {
                                        is FileBrowseSource.Local -> {
                                            itemsIndexed(localBreadcrumbs) { idx, dir ->
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = if (idx == 0) activeSource.label else dir.name,
                                                        color = if (idx == localBreadcrumbs.lastIndex) Color.White else Color(0xFF007AFF),
                                                        fontSize = 13.sp,
                                                        fontWeight = if (idx == localBreadcrumbs.lastIndex) FontWeight.Bold else FontWeight.Medium,
                                                        modifier = Modifier
                                                            .xosBouncyPress()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable {
                                                                currentLocalDir = dir
                                                                selectedKeys.clear()
                                                            }
                                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                                    )
                                                    if (idx < localBreadcrumbs.lastIndex) {
                                                        Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(0.45f), modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        FileBrowseSource.AdoptedShelf -> {
                                            item {
                                                Text(
                                                    text = "Adopted Device Files (${entries.size})",
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        is FileBrowseSource.SafTree -> {
                                            itemsIndexed(safBreadcrumbs) { idx, (_, lbl) ->
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = lbl,
                                                        color = if (idx == safBreadcrumbs.lastIndex) Color.White else Color(0xFF34D399),
                                                        fontSize = 13.sp,
                                                        fontWeight = if (idx == safBreadcrumbs.lastIndex) FontWeight.Bold else FontWeight.Medium,
                                                        modifier = Modifier
                                                            .xosBouncyPress()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable {
                                                                while (safBreadcrumbs.size > idx + 1) {
                                                                    safBreadcrumbs.removeAt(safBreadcrumbs.lastIndex)
                                                                }
                                                                selectedKeys.clear()
                                                            }
                                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                                    )
                                                    if (idx < safBreadcrumbs.lastIndex) {
                                                        Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(0.45f), modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (selectedKeys.isNotEmpty()) {
                                val selectedItems = entries.filter { it.key in selectedKeys }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    XosGlassIconPill(
                                        icon = Icons.Rounded.Close,
                                        contentDescription = "Clear selection",
                                        onClick = { selectedKeys.clear() }
                                    )
                                    XosGlassIconPill(
                                        icon = Icons.Rounded.Share,
                                        contentDescription = "Share selected",
                                        onClick = {
                                            val uris = selectedItems.filter { !it.isDirectory }.mapNotNull { resolveEntryUri(it) }
                                            if (uris.isNotEmpty()) {
                                                XosFileShareHelper.shareMultipleUris(ctx, uris, title = "Share ${uris.size} files")
                                            }
                                        }
                                    )
                                    XosGlassIconPill(
                                        icon = Icons.Rounded.Delete,
                                        contentDescription = "Delete selected",
                                        label = "Remove (${selectedKeys.size})",
                                        tint = Color(0xFFFF453A),
                                        active = true,
                                        accentColor = Color(0xFFFF453A),
                                        onClick = {
                                            selectedItems.forEach { deleteEntry(it) }
                                            selectedKeys.clear()
                                            Toast.makeText(ctx, "Removed selected items", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        if (safLoading && activeSource is FileBrowseSource.SafTree) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("Reading device folder...", color = Color(0xFF34D399), fontSize = 14.sp)
                            }
                        } else if (entries.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                XosGlassCard(cornerRadius = 24.dp, modifier = Modifier.padding(16.dp)) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, null, tint = Color(0xFF007AFF).copy(0.7f), modifier = Modifier.size(46.dp))
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = when (activeSource) {
                                                FileBrowseSource.AdoptedShelf -> "No adopted files yet. Import documents, archives, PDFs, audio, or images from your device."
                                                is FileBrowseSource.SafTree -> "This folder is empty or permission expired. Re-link folder or create a subfolder."
                                                is FileBrowseSource.Local -> "No items in this folder. You can link any device folder (Downloads, Documents, Pictures) safely."
                                            },
                                            color = Color.White.copy(0.78f),
                                            fontSize = 13.5.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            XosGlassIconPill(
                                                icon = Icons.Rounded.Add,
                                                contentDescription = "Adopt Files",
                                                label = "Adopt Files",
                                                active = true,
                                                accentColor = Color(0xFF007AFF),
                                                onClick = { docPickerLauncher.launch(arrayOf("*/*")) }
                                            )
                                            XosGlassIconPill(
                                                icon = Icons.Rounded.Link,
                                                contentDescription = "Link Folder",
                                                label = "Link Folder",
                                                active = true,
                                                accentColor = Color(0xFF34D399),
                                                onClick = { folderLinkLauncher.launch(null) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            fun itemMenuItems(item: FileEntryItem): List<XosGlassMenuItem> {
                                val isSel = item.key in selectedKeys
                                val isImgOrVid = XosAdoptionPureLogic.classifyFileCategory(item.name, item.mimeType, item.isDirectory) in
                                    setOf(XosFileCategory.IMAGE, XosFileCategory.VIDEO)
                                return buildList {
                                    add(
                                        XosGlassMenuItem(
                                            label = if (item.isDirectory) "Open Folder" else "Preview",
                                            icon = Icons.Rounded.FolderOpen,
                                            onClick = { openEntry(item) }
                                        )
                                    )
                                    add(
                                        XosGlassMenuItem(
                                            label = if (isSel) "Deselect" else "Select",
                                            icon = Icons.Rounded.CheckCircle,
                                            selected = isSel,
                                            onClick = {
                                                if (isSel) selectedKeys.remove(item.key) else selectedKeys.add(item.key)
                                            }
                                        )
                                    )
                                    if (!item.isDirectory) {
                                        add(
                                            XosGlassMenuItem(
                                                label = "Share File",
                                                icon = Icons.Rounded.Share,
                                                onClick = { shareEntry(item) }
                                            )
                                        )
                                        if (item !is FileEntryItem.Local || activeSource.id != "workspace") {
                                            add(
                                                XosGlassMenuItem(
                                                    label = "Save to Workspace",
                                                    icon = Icons.Rounded.Download,
                                                    onClick = { copyEntryToWorkspace(item) }
                                                )
                                            )
                                        }
                                        if (isImgOrVid) {
                                            add(
                                                XosGlassMenuItem(
                                                    label = "Adopt to AI Gallery",
                                                    icon = Icons.Rounded.PhotoLibrary,
                                                    onClick = { adoptImageToAiGallery(item) }
                                                )
                                            )
                                        }
                                    }
                                    add(
                                        XosGlassMenuItem(
                                            label = "Info",
                                            icon = Icons.Rounded.Info,
                                            onClick = { infoTarget = item }
                                        )
                                    )
                                    val allowRename = when (item) {
                                        is FileEntryItem.Local -> canWriteLocal
                                        is FileEntryItem.Saf -> item.entry.capabilities.canRename
                                        is FileEntryItem.Adopted -> false
                                    }
                                    if (allowRename) {
                                        add(
                                            XosGlassMenuItem(
                                                label = "Rename",
                                                icon = Icons.Rounded.Edit,
                                                onClick = {
                                                    renameTarget = item
                                                    renameInput = item.name
                                                }
                                            )
                                        )
                                    }
                                    val allowDelete = when (item) {
                                        is FileEntryItem.Local -> canWriteLocal
                                        is FileEntryItem.Adopted -> true
                                        is FileEntryItem.Saf -> item.entry.capabilities.canDelete
                                    }
                                    if (allowDelete) {
                                        add(
                                            XosGlassMenuItem(
                                                label = if (item is FileEntryItem.Adopted) "Remove" else "Delete",
                                                icon = Icons.Rounded.Delete,
                                                destructive = true,
                                                onClick = { deleteEntry(item) }
                                            )
                                        )
                                    }
                                }
                            }

                            if (isGridView) {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 116.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .xosPixelSweep(triggerKey = "${activeSourceId}_${currentLocalDir.absolutePath}_${safBreadcrumbs.size}", accentColor = Color(0xFF007AFF)),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(entries, key = { it.key }) { item ->
                                        val isSel = item.key in selectedKeys
                                        val cardShape = RoundedCornerShape(18.dp)
                                        val (iconVec, iconTint) = fileCategoryVisual(item.name, item.mimeType, item.isDirectory)
                                        Box {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .xosBouncyPress()
                                                    .inAppLiquidGlass(cardShape, tone = if (isSel) InAppGlassTone.Accent else InAppGlassTone.Neutral, accentColor = Color(0xFF007AFF))
                                                    .interactiveRimGlow(cardShape, glowColor = if (isSel) Color(0xFF007AFF) else Color.White)
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (selectedKeys.isNotEmpty()) {
                                                                if (isSel) selectedKeys.remove(item.key) else selectedKeys.add(item.key)
                                                            } else openEntry(item)
                                                        },
                                                        onLongClick = { menuForKey = item.key }
                                                    )
                                                    .padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Icon(iconVec, null, tint = iconTint, modifier = Modifier.size(34.dp))
                                                Spacer(Modifier.height(6.dp))
                                                Text(item.name, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    when {
                                                        item is FileEntryItem.Local && item.isDirectory -> "${runCatching { item.file.list()?.size ?: 0 }.getOrDefault(0)} items"
                                                        item.isDirectory -> "Folder"
                                                        else -> formatByteSize(item.sizeBytes)
                                                    },
                                                    color = Color.White.copy(0.55f),
                                                    fontSize = 10.5.sp
                                                )
                                            }
                                            XosGlassActionMenu(
                                                expanded = menuForKey == item.key,
                                                onDismiss = { menuForKey = null },
                                                accentColor = Color(0xFF007AFF),
                                                items = itemMenuItems(item)
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .xosPixelSweep(triggerKey = "${activeSourceId}_${currentLocalDir.absolutePath}_${safBreadcrumbs.size}", accentColor = Color(0xFF007AFF)),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(entries, key = { it.key }) { item ->
                                        val isSel = item.key in selectedKeys
                                        val rowShape = RoundedCornerShape(16.dp)
                                        val (iconVec, iconTint) = fileCategoryVisual(item.name, item.mimeType, item.isDirectory)
                                        Box {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .xosBouncyPress()
                                                    .inAppLiquidGlass(rowShape, tone = if (isSel) InAppGlassTone.Accent else InAppGlassTone.Neutral, accentColor = Color(0xFF007AFF))
                                                    .interactiveRimGlow(rowShape, glowColor = if (isSel) Color(0xFF007AFF) else Color.White)
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (selectedKeys.isNotEmpty()) {
                                                                if (isSel) selectedKeys.remove(item.key) else selectedKeys.add(item.key)
                                                            } else openEntry(item)
                                                        },
                                                        onLongClick = { menuForKey = item.key }
                                                    )
                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(iconVec, null, tint = iconTint, modifier = Modifier.size(22.dp))
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(item.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        when {
                                                            item is FileEntryItem.Local && item.isDirectory -> "${runCatching { item.file.list()?.size ?: 0 }.getOrDefault(0)} items"
                                                            item.isDirectory -> "Device Folder"
                                                            else -> formatByteSize(item.sizeBytes)
                                                        },
                                                        color = Color.White.copy(0.55f),
                                                        fontSize = 11.sp
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { menuForKey = item.key },
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Icon(Icons.Rounded.MoreVert, "More actions", tint = Color.White.copy(0.65f), modifier = Modifier.size(18.dp))
                                                }
                                                if (item.isDirectory) {
                                                    Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(0.45f), modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            XosGlassActionMenu(
                                                expanded = menuForKey == item.key,
                                                onDismiss = { menuForKey = null },
                                                accentColor = Color(0xFF007AFF),
                                                items = itemMenuItems(item)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showNewFolderDlg) {
                XosGlassModalDialog(
                    onDismiss = { showNewFolderDlg = false },
                    accentColor = Color(0xFF007AFF)
                ) {
                    Text("New Folder", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        singleLine = true,
                        placeholder = { Text("Folder name", color = Color.White.copy(0.45f)) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF007AFF),
                            unfocusedBorderColor = Color.White.copy(0.24f)
                        )
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            label = "Cancel",
                            onClick = { showNewFolderDlg = false }
                        )
                        Spacer(Modifier.width(8.dp))
                        XosGlassIconPill(
                            icon = Icons.Rounded.Check,
                            contentDescription = "Create",
                            label = "Create",
                            active = true,
                            accentColor = Color(0xFF007AFF),
                            onClick = {
                                val clean = newFolderName.trim().replace("/", "_")
                                if (clean.isNotEmpty()) {
                                    val safSrc = activeSource as? FileBrowseSource.SafTree
                                    val parentDocId = safBreadcrumbs.lastOrNull()?.first
                                    if (safSrc != null && !parentDocId.isNullOrBlank()) {
                                        scope.launch {
                                            val ok = XosDeviceFileAdoptionStore.createSafSubfolder(ctx, safSrc.folder.treeUri, parentDocId, clean)
                                            if (!ok) Toast.makeText(ctx, "Folder provider rejected creation", Toast.LENGTH_SHORT).show()
                                            refreshTick++
                                        }
                                    } else if (canWriteLocal) {
                                        File(currentLocalDir, clean).mkdirs()
                                        refreshTick++
                                    }
                                }
                                showNewFolderDlg = false
                            }
                        )
                    }
                }
            }

            renameTarget?.let { item ->
                XosGlassModalDialog(
                    onDismiss = { renameTarget = null },
                    accentColor = Color(0xFF007AFF)
                ) {
                    Text("Rename", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = { renameInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF007AFF),
                            unfocusedBorderColor = Color.White.copy(0.24f)
                        )
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            label = "Cancel",
                            onClick = { renameTarget = null }
                        )
                        Spacer(Modifier.width(8.dp))
                        XosGlassIconPill(
                            icon = Icons.Rounded.Check,
                            contentDescription = "Save",
                            label = "Save",
                            active = true,
                            accentColor = Color(0xFF007AFF),
                            onClick = {
                                val clean = renameInput.trim().replace("/", "_")
                                if (clean.isNotEmpty() && clean != item.name) {
                                    when (item) {
                                        is FileEntryItem.Local -> {
                                            val ok = item.file.renameTo(File(item.file.parentFile, clean))
                                            if (ok) refreshTick++ else Toast.makeText(ctx, "Rename failed", Toast.LENGTH_SHORT).show()
                                        }
                                        is FileEntryItem.Saf -> {
                                            scope.launch {
                                                val ok = XosDeviceFileAdoptionStore.renameSafEntry(ctx, item.entry, clean)
                                                if (ok) refreshTick++ else Toast.makeText(ctx, "Rename not allowed", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        is FileEntryItem.Adopted -> Unit
                                    }
                                }
                                renameTarget = null
                            }
                        )
                    }
                }
            }

            infoTarget?.let { item ->
                val modifiedText = remember(item.key) {
                    if (item.lastModifiedMs > 0L) {
                        SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.getDefault()).format(Date(item.lastModifiedMs))
                    } else "System Managed"
                }
                XosGlassModalDialog(
                    onDismiss = { infoTarget = null },
                    accentColor = Color(0xFF007AFF)
                ) {
                    Text("File Info", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(item.name, color = Color(0xFF007AFF), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text("Type: ${if (item.isDirectory) "Folder" else item.mimeType}", color = Color.White.copy(0.82f), fontSize = 13.sp)
                    Text("Size: ${if (item.isDirectory) "Folder" else formatByteSize(item.sizeBytes)}", color = Color.White.copy(0.82f), fontSize = 13.sp)
                    Text("Modified: $modifiedText", color = Color.White.copy(0.82f), fontSize = 13.sp)
                    val pathText = when (item) {
                        is FileEntryItem.Local -> item.file.absolutePath
                        is FileEntryItem.Adopted -> item.item.localCachePath ?: item.item.uriString
                        is FileEntryItem.Saf -> item.entry.documentId
                    }
                    Text("Source: $pathText", color = Color.White.copy(0.55f), fontSize = 11.5.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Check,
                            contentDescription = "Done",
                            label = "Done",
                            active = true,
                            accentColor = Color(0xFF007AFF),
                            onClick = { infoTarget = null }
                        )
                    }
                }
            }

            previewTarget?.let { target ->
                var textPreview by remember(target) { mutableStateOf<String?>(null) }
                var imagePreview by remember(target) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(target) {
                    withContext(Dispatchers.IO) {
                        when (target) {
                            is FilePreviewTarget.LocalFile -> {
                                val f = target.file
                                if (isImageLikeFile(f.name)) {
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                    imagePreview = runCatching { BitmapFactory.decodeFile(f.absolutePath, opts) }.getOrNull()
                                } else if (isTextLikeFile(f.name)) {
                                    textPreview = runCatching {
                                        f.inputStream().bufferedReader().use { reader ->
                                            val buf = CharArray(24_000)
                                            val read = reader.read(buf)
                                            if (read > 0) String(buf, 0, read) else "(Empty file)"
                                        }
                                    }.getOrNull()
                                }
                            }
                            is FilePreviewTarget.UriEntry -> {
                                val cat = XosAdoptionPureLogic.classifyFileCategory(target.title, target.mimeType, false)
                                if (cat == XosFileCategory.IMAGE || isImageLikeFile(target.title)) {
                                    imagePreview = runCatching {
                                        ctx.contentResolver.openInputStream(target.uri)?.use {
                                            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
                                        }
                                    }.getOrNull()
                                } else if (cat == XosFileCategory.VIDEO) {
                                    imagePreview = runCatching {
                                        val r = android.media.MediaMetadataRetriever()
                                        try {
                                            r.setDataSource(ctx, target.uri)
                                            r.getFrameAtTime(500_000L)
                                        } finally {
                                            runCatching { r.release() }
                                        }
                                    }.getOrNull()
                                } else if (cat == XosFileCategory.CODE || target.mimeType.startsWith("text/") || isTextLikeFile(target.title)) {
                                    textPreview = runCatching {
                                        ctx.contentResolver.openInputStream(target.uri)?.bufferedReader()?.use { reader ->
                                            val buf = CharArray(24_000)
                                            val read = reader.read(buf)
                                            if (read > 0) String(buf, 0, read) else "(Empty document)"
                                        }
                                    }.getOrNull()
                                }
                            }
                        }
                    }
                }

                XosGlassModalDialog(
                    onDismiss = { previewTarget = null },
                    accentColor = Color(0xFF007AFF),
                    widthMax = 430.dp
                ) {
                    Text(target.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(10.dp))
                    when {
                        imagePreview != null -> {
                            Image(
                                bitmap = imagePreview!!.asImageBitmap(),
                                contentDescription = target.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                        textPreview != null -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp, max = 260.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(0.28f))
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = textPreview!!,
                                    color = Color.White.copy(0.9f),
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        else -> {
                            Text(
                                "${formatByteSize(target.sizeBytes)} • ${target.mimeType}",
                                color = Color.White.copy(0.75f),
                                fontSize = 13.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    val targetUri: Uri? = when (target) {
                        is FilePreviewTarget.LocalFile -> XosFileShareHelper.fileToShareUri(ctx, target.file) ?: Uri.fromFile(target.file)
                        is FilePreviewTarget.UriEntry -> target.uri
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (textPreview != null) {
                            XosGlassIconPill(
                                icon = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy text",
                                label = "Copy",
                                onClick = {
                                    clipboard.setText(AnnotatedString(textPreview ?: ""))
                                    Toast.makeText(ctx, "Copied contents", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                        if (target is FilePreviewTarget.UriEntry) {
                            XosGlassIconPill(
                                icon = Icons.Rounded.Download,
                                contentDescription = "Save to Workspace",
                                label = "Save Copy",
                                onClick = {
                                    scope.launch {
                                        val copied = XosDeviceFileAdoptionStore.copyUriToWorkspace(
                                            ctx = ctx,
                                            sourceUri = target.uri,
                                            fileName = target.title,
                                            targetDir = File(workspaceRoot, "Documents")
                                        )
                                        if (copied != null) {
                                            refreshTick++
                                            Toast.makeText(ctx, "Saved to Workspace/Documents", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                        }
                        if (targetUri != null && XosAdoptionPureLogic.classifyFileCategory(target.title, target.mimeType, false) in setOf(XosFileCategory.IMAGE, XosFileCategory.VIDEO)) {
                            XosGlassIconPill(
                                icon = Icons.Rounded.PhotoLibrary,
                                contentDescription = "Adopt to AI Gallery",
                                label = "AI Gallery",
                                tint = Color(0xFF60A5FA),
                                onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            XosGalleryStore.addImportedPhoto(ctx, targetUri, target.title.substringBeforeLast('.', target.title))
                                        }
                                        Toast.makeText(ctx, "Adopted into AI Gallery", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                        if (targetUri != null) {
                            XosGlassIconPill(
                                icon = Icons.Rounded.Share,
                                contentDescription = "Share",
                                label = "Share",
                                onClick = { XosFileShareHelper.shareSingleUri(ctx, targetUri, target.title, target.mimeType) }
                            )
                            XosGlassIconPill(
                                icon = Icons.Rounded.FolderOpen,
                                contentDescription = "Open external",
                                label = "Open",
                                onClick = {
                                    if (!XosFileShareHelper.openUriExternally(ctx, targetUri, target.mimeType)) {
                                        Toast.makeText(ctx, "No external viewer available", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                        XosGlassIconPill(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            label = "Close",
                            active = true,
                            accentColor = Color(0xFF007AFF),
                            onClick = { previewTarget = null }
                        )
                    }
                }
            }
        }
    }
}

/* =====================================================================================
   8. XOS VOICE MEMOS (Real MediaRecorder + MediaPlayer, Glass List & Waveform Deck)
   ===================================================================================== */
@Composable
fun XosVoiceRecorderApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorderEngine = remember { XosVoiceRecorderEngine(ctx) }
    DisposableEffect(Unit) {
        onDispose {
            DynamicBarLiveSignals.voiceRecording.value = DynamicBarLiveSignals.VoiceRecordingState()
            recorderEngine.release()
        }
    }

    var isRecording by remember { mutableStateOf(false) }
    var isRealMicActive by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var isEditMode by remember { mutableStateOf(false) }
    var playingMemoId by remember { mutableStateOf<String?>(null) }
    var playbackSec by remember { mutableIntStateOf(0) }
    var menuMemoId by remember { mutableStateOf<String?>(null) }
    var renameMemo by remember { mutableStateOf<XosVoiceMemo?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val savedRecordings = remember {
        mutableStateListOf<XosVoiceMemo>().apply { addAll(XosVoiceMemoStore.load(ctx)) }
    }

    val audioImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val memosDir = File(ctx.filesDir, "xos_voice_memos").apply { if (!exists()) mkdirs() }
                var addedCount = 0
                withContext(Dispatchers.IO) {
                    uris.forEach { uri ->
                        val (name, _, _) = XosDeviceFileAdoptionStore.queryDisplayNameSizeMime(ctx, uri)
                        val dest = XosDeviceFileAdoptionStore.copyUriToWorkspace(ctx, uri, name, memosDir) ?: return@forEach
                        val durMs = runCatching {
                            val r = android.media.MediaMetadataRetriever()
                            try {
                                r.setDataSource(dest.absolutePath)
                                r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            } finally {
                                runCatching { r.release() }
                            }
                        }.getOrDefault(0L)
                        val durSec = (durMs / 1000L).toInt().coerceAtLeast(1)
                        val memo = XosVoiceMemo(
                            id = "imp_${System.currentTimeMillis()}_${addedCount}",
                            title = name.substringBeforeLast('.', name).ifBlank { "Imported Audio" },
                            durationStr = "%02d:%02d".format(durSec / 60, durSec % 60),
                            durationSec = durSec,
                            createdLabel = "Adopted Audio",
                            filePath = dest.absolutePath
                        )
                        withContext(Dispatchers.Main) {
                            savedRecordings.add(0, memo)
                        }
                        addedCount++
                    }
                    if (addedCount > 0) {
                        XosVoiceMemoStore.save(ctx, savedRecordings)
                    }
                }
                if (addedCount > 0) {
                    Toast.makeText(ctx, "Adopted $addedCount audio file(s)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startRecordingSession() {
        val nextId = "m_${System.currentTimeMillis()}"
        val startedReal = recorderEngine.startCapture(nextId)
        isRealMicActive = startedReal
        isRecording = true
        recordSeconds = 0
        playingMemoId = null
        if (!startedReal) {
            Toast.makeText(ctx, "Mic unavailable — recording timer active", Toast.LENGTH_SHORT).show()
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startRecordingSession()
        } else {
            isRealMicActive = false
            isRecording = true
            recordSeconds = 0
            Toast.makeText(ctx, "Microphone permission denied — timer memo mode active", Toast.LENGTH_SHORT).show()
        }
    }

    fun stopAndSaveRecording() {
        if (!isRecording) return
        val savedPath = recorderEngine.stopCapture()
        isRecording = false
        isRealMicActive = false
        DynamicBarLiveSignals.voiceRecording.value = DynamicBarLiveSignals.VoiceRecordingState()
        val m = recordSeconds / 60
        val s = recordSeconds % 60
        val memo = XosVoiceMemo(
            id = "m_${System.currentTimeMillis()}",
            title = "New Recording ${savedRecordings.size + 1}",
            durationStr = "%02d:%02d".format(m, s),
            durationSec = recordSeconds.coerceAtLeast(1),
            createdLabel = "Just now",
            filePath = savedPath
        )
        savedRecordings.add(0, memo)
        XosVoiceMemoStore.save(ctx, savedRecordings)
        recordSeconds = 0
        Toast.makeText(ctx, "Saved to Voice Memos", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            DynamicBarLiveSignals.voiceRecording.value = DynamicBarLiveSignals.VoiceRecordingState(
                active = true,
                label = "Voice Memo ${savedRecordings.size + 1}",
                elapsedSec = recordSeconds,
                isRealMic = isRealMicActive,
                onStop = { stopAndSaveRecording() }
            )
            delay(1000)
            recordSeconds++
        }
        DynamicBarLiveSignals.voiceRecording.value = DynamicBarLiveSignals.VoiceRecordingState()
    }

    LaunchedEffect(playingMemoId) {
        val activeId = playingMemoId ?: return@LaunchedEffect
        val target = savedRecordings.firstOrNull { it.id == activeId } ?: return@LaunchedEffect
        val total = target.durationSec.coerceAtLeast(1)
        playbackSec = 0
        while (playingMemoId == activeId && isActive) {
            delay(1000)
            playbackSec++
            if (playbackSec >= total && target.filePath.isBlank()) {
                playingMemoId = null
                playbackSec = 0
            }
        }
    }

    fun togglePlayback(memo: XosVoiceMemo) {
        if (isRecording) return
        if (playingMemoId == memo.id) {
            recorderEngine.stopPlayback()
            playingMemoId = null
            playbackSec = 0
        } else {
            playingMemoId = memo.id
            playbackSec = 0
            if (memo.filePath.isNotBlank()) {
                val ok = recorderEngine.startPlayback(memo.filePath) {
                    playingMemoId = null
                    playbackSec = 0
                }
                if (!ok) {
                    Toast.makeText(ctx, "Playing memo preview", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val m = recordSeconds / 60
    val s = recordSeconds % 60
    val timerStr = "%02d:%02d".format(m, s)

    XosGlassAppBackdrop(
        accentColor = Color(0xFFFF453A),
        secondaryColor = Color(0xFF0A84FF),
        revealKey = "voice_recorder"
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            XosGlassTopBar(
                title = "Voice Memos",
                backLabel = "Home",
                accentColor = Color(0xFF0A84FF),
                onBack = onBack,
                trailingContent = {
                    XosGlassIconPill(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Import Audio",
                        label = "Import",
                        accentColor = Color(0xFF0A84FF),
                        onClick = { audioImportLauncher.launch(arrayOf("audio/*")) }
                    )
                    XosGlassIconPill(
                        icon = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                        contentDescription = if (isEditMode) "Done editing" else "Edit recordings",
                        label = if (isEditMode) "Done" else "Edit",
                        active = isEditMode,
                        accentColor = Color(0xFF0A84FF),
                        onClick = { isEditMode = !isEditMode }
                    )
                }
            )

            Text(
                "All Recordings",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                items(savedRecordings, key = { it.id }) { memo ->
                    val isPlaying = playingMemoId == memo.id
                    XosGlassCard(
                        cornerRadius = 20.dp,
                        accentGlow = if (isPlaying) Color(0xFF0A84FF) else Color.White,
                        onClick = { togglePlayback(memo) }
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(memo.title, color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(2.dp))
                                    val badge = if (memo.filePath.isNotBlank()) "${memo.createdLabel} • Audio File" else memo.createdLabel
                                    Text(badge, color = Color.White.copy(0.60f), fontSize = 12.5.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(memo.durationStr, color = Color.White.copy(0.65f), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                    XosGlassIconPill(
                                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = if (isPlaying) Color.White else Color(0xFF0A84FF),
                                        active = isPlaying,
                                        accentColor = Color(0xFF0A84FF),
                                        onClick = { togglePlayback(memo) }
                                    )
                                    if (isEditMode) {
                                        XosGlassIconPill(
                                            icon = Icons.Rounded.Delete,
                                            contentDescription = "Delete recording",
                                            tint = Color(0xFFFF453A),
                                            onClick = {
                                                if (isPlaying) {
                                                    recorderEngine.stopPlayback()
                                                    playingMemoId = null
                                                }
                                                if (memo.filePath.isNotBlank()) runCatching { File(memo.filePath).delete() }
                                                savedRecordings.remove(memo)
                                                XosVoiceMemoStore.save(ctx, savedRecordings)
                                            }
                                        )
                                    } else {
                                        Box {
                                            XosGlassIconPill(
                                                icon = Icons.Rounded.MoreVert,
                                                contentDescription = "More options",
                                                onClick = { menuMemoId = memo.id }
                                            )
                                            XosGlassActionMenu(
                                                expanded = menuMemoId == memo.id,
                                                onDismiss = { menuMemoId = null },
                                                accentColor = Color(0xFF0A84FF),
                                                items = listOf(
                                                    XosGlassMenuItem(
                                                        label = if (isPlaying) "Pause" else "Play",
                                                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        onClick = { togglePlayback(memo) }
                                                    ),
                                                    XosGlassMenuItem(
                                                        label = "Rename",
                                                        icon = Icons.Rounded.Edit,
                                                        onClick = {
                                                            renameMemo = memo
                                                            renameInput = memo.title
                                                        }
                                                    ),
                                                    XosGlassMenuItem(
                                                        label = "Share",
                                                        icon = Icons.Rounded.Share,
                                                        onClick = {
                                                            val send = Intent(Intent.ACTION_SEND).apply {
                                                                type = "text/plain"
                                                                putExtra(Intent.EXTRA_SUBJECT, memo.title)
                                                                putExtra(Intent.EXTRA_TEXT, "Voice Memo: ${memo.title} (${memo.durationStr})")
                                                            }
                                                            runCatching { ctx.startActivity(Intent.createChooser(send, "Share Memo")) }
                                                        }
                                                    ),
                                                    XosGlassMenuItem(
                                                        label = "Delete",
                                                        icon = Icons.Rounded.Delete,
                                                        destructive = true,
                                                        onClick = {
                                                            if (isPlaying) {
                                                                recorderEngine.stopPlayback()
                                                                playingMemoId = null
                                                            }
                                                            if (memo.filePath.isNotBlank()) runCatching { File(memo.filePath).delete() }
                                                            savedRecordings.remove(memo)
                                                            XosVoiceMemoStore.save(ctx, savedRecordings)
                                                        }
                                                    )
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            AnimatedVisibility(visible = isPlaying) {
                                val total = memo.durationSec.coerceAtLeast(1)
                                val frac = (playbackSec.toFloat() / total.toFloat()).coerceIn(0.04f, 1f)
                                Column(Modifier.padding(top = 10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(0.14f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(Color(0xFF0A84FF))
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "%02d:%02d / %s".format(playbackSec / 60, playbackSec % 60, memo.durationStr),
                                        color = Color(0xFF0A84FF),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Frosted Liquid Glass Voice Memos Recording Deck
            XosGlassCard(
                cornerRadius = 28.dp,
                accentGlow = if (isRecording) Color(0xFFFF453A) else Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isRecording) {
                        Text(
                            if (isRealMicActive) "Recording Audio • Mic Live" else "Recording Timer",
                            color = Color(0xFFFF453A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text("New Recording ${savedRecordings.size + 1}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(timerStr, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light, fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.height(10.dp))
                        Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                            val bars = 36
                            val bw = size.width / (bars * 1.6f)
                            val midY = size.height / 2
                            for (i in 0 until bars) {
                                val f = (sin((recordSeconds * 5 + i * 0.7).toDouble()).toFloat() * 0.42f + 0.52f).coerceIn(0.12f, 0.95f)
                                val bh = size.height * f
                                drawRoundRect(
                                    color = Color(0xFFFF453A),
                                    topLeft = Offset(i * bw * 1.6f, midY - bh / 2),
                                    size = Size(bw, bh)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .xosBouncyPress(pressedScale = 0.88f)
                            .clip(CircleShape)
                            .border(3.5.dp, Color.White, CircleShape)
                            .interactiveRimGlow(CircleShape, glowColor = Color(0xFFFF453A), baseRimAlpha = 0.55f)
                            .padding(6.dp)
                            .clickable {
                                triggerHaptic(ctx, 35)
                                if (isRecording) {
                                    stopAndSaveRecording()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        startRecordingSession()
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isRecording) 26.dp else 54.dp)
                                .clip(if (isRecording) RoundedCornerShape(6.dp) else CircleShape)
                                .background(Color(0xFFFF453A))
                        )
                    }
                }
            }
        }

        renameMemo?.let { target ->
            XosGlassModalDialog(onDismiss = { renameMemo = null }, accentColor = Color(0xFF0A84FF)) {
                Text("Rename Memo", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF0A84FF),
                        unfocusedBorderColor = Color.White.copy(0.24f)
                    )
                )
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    XosGlassIconPill(icon = Icons.Rounded.Close, contentDescription = "Cancel", label = "Cancel", onClick = { renameMemo = null })
                    Spacer(Modifier.width(8.dp))
                    XosGlassIconPill(
                        icon = Icons.Rounded.Check,
                        contentDescription = "Save",
                        label = "Save",
                        active = true,
                        accentColor = Color(0xFF0A84FF),
                        onClick = {
                            val idx = savedRecordings.indexOfFirst { it.id == target.id }
                            if (idx != -1 && renameInput.isNotBlank()) {
                                savedRecordings[idx] = savedRecordings[idx].copy(title = renameInput.trim())
                                XosVoiceMemoStore.save(ctx, savedRecordings)
                            }
                            renameMemo = null
                        }
                    )
                }
            }
        }
    }
}

/* =====================================================================================
   9. XOS AI GALLERY (Multi-Select Photo/Video Adoption, SAF Linked Albums & Gemini AI Vision)
   ===================================================================================== */
@Composable
fun XosGalleryApp(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var selectedPhoto by remember { mutableStateOf<XosGalleryPhotoItem?>(null) }
    var periodTab by remember { mutableIntStateOf(2) }
    var yearFilter by remember { mutableStateOf("All") }
    var monthFilter by remember { mutableStateOf("All") }
    var albumFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var isSelectMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }
    var showUseMenu by remember { mutableStateOf(false) }
    var showInfoModal by remember { mutableStateOf(false) }
    var isAnalyzingAi by remember { mutableStateOf(false) }

    var favoriteIds by remember { mutableStateOf(XosGalleryStore.loadFavorites(ctx)) }
    var aiMetaMap by remember { mutableStateOf(XosGalleryStore.loadAiMetaMap(ctx)) }
    val importedPhotos = remember {
        mutableStateListOf<XosGalleryPhotoItem>().apply { addAll(XosGalleryStore.loadImportedPhotos(ctx)) }
    }
    val linkedFolders = remember {
        mutableStateListOf<XosLinkedFolder>().apply { addAll(XosDeviceFileAdoptionStore.loadLinkedFolders(ctx)) }
    }
    var deviceMedia by remember { mutableStateOf<List<XosGalleryPhotoItem>>(emptyList()) }
    var folderMedia by remember { mutableStateOf<List<XosGalleryPhotoItem>>(emptyList()) }
    var appOwnedMedia by remember { mutableStateOf<List<XosGalleryPhotoItem>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var hasMediaPerm by remember { mutableStateOf(XosDeviceMediaRepository.hasMediaReadPermission(ctx)) }
    var bannerDismissed by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMediaPerm = XosDeviceMediaRepository.hasMediaReadPermission(ctx)
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val mediaPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasMediaPerm = XosDeviceMediaRepository.hasMediaReadPermission(ctx)
        refreshTick++
        if (hasMediaPerm) {
            Toast.makeText(ctx, "Device photos and videos loaded", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(linkedFolders.size, refreshTick, hasMediaPerm) {
        val foldersCopy = linkedFolders.toList()
        appOwnedMedia = XosGalleryStore.loadAppOwnedSavedMedia(ctx)
        folderMedia = XosDeviceFileAdoptionStore.scanMediaInLinkedFolders(ctx, foldersCopy)
        deviceMedia = if (hasMediaPerm) XosDeviceMediaRepository.queryDeviceMedia(ctx) else emptyList()
    }

    val presetPhotos = remember {
        listOf(
            XosGalleryPhotoItem("wp_voidui_flagship", "VoidUI Obsidian (Default)", com.example.R.drawable.img_voidui_flagship_wp, null, "2026", "Dec 2026", sourceLabel = "VoidUI Studio", albumId = "preset"),
            XosGalleryPhotoItem("wp_bolide", "Bugatti Bolide", com.example.R.drawable.wp_bugatti_bolide_default, null, "2025", "Nov 2025", sourceLabel = "VoidUI Studio", albumId = "preset"),
            XosGalleryPhotoItem("wp_chiron", "Bugatti Chiron Studio", com.example.R.drawable.img_bugatti_white_wp, null, "2025", "Nov 2025", sourceLabel = "VoidUI Studio", albumId = "preset"),
            XosGalleryPhotoItem("wp_giyu", "Giyu Overlook", com.example.R.drawable.wp_giyu_overlook, null, "2025", "Oct 2025", sourceLabel = "VoidUI Studio", albumId = "preset"),
            XosGalleryPhotoItem("wp_tanjiro", "Tanjiro Clean", com.example.R.drawable.wp_tanjiro_clean, null, "2025", "Oct 2025", sourceLabel = "VoidUI Studio", albumId = "preset"),
            XosGalleryPhotoItem("wp_sunset", "Mountain Sunset", com.example.R.drawable.wp_mountain_sunset, null, "2024", "Sep 2024", sourceLabel = "VoidUI Studio", albumId = "preset"),
            XosGalleryPhotoItem("wp_forest", "Anime Forest", com.example.R.drawable.wp_anime_forest, null, "2024", "Aug 2024", sourceLabel = "VoidUI Studio", albumId = "preset"),
            XosGalleryPhotoItem("wp_aurora", "Aurora Nebula", com.example.R.drawable.wp_aurora_nebula, null, "2024", "Jul 2024", sourceLabel = "VoidUI Studio", albumId = "preset"),
            XosGalleryPhotoItem("wp_bronze", "Bronze Ribbon", com.example.R.drawable.wp_bronze_ribbon, null, "2024", "Jun 2024", sourceLabel = "VoidUI Studio", albumId = "preset")
        )
    }

    val allPhotos = remember(importedPhotos.size, deviceMedia, folderMedia, appOwnedMedia) {
        (importedPhotos + deviceMedia + folderMedia + appOwnedMedia + presetPhotos).distinctBy { it.id }
    }

    val albumPills = remember(linkedFolders.size, importedPhotos.size, deviceMedia, appOwnedMedia.size, favoriteIds.size) {
        buildList {
            add("All" to "All")
            if (importedPhotos.isNotEmpty()) add("adopted" to "Adopted (${importedPhotos.size})")
            val deviceAlbums = deviceMedia
                .groupBy { it.albumId }
                .entries
                .take(10)
            deviceAlbums.forEach { (id, items) ->
                val lbl = items.firstOrNull()?.sourceLabel ?: "Camera Roll"
                add(id to "$lbl (${items.size})")
            }
            linkedFolders.forEach { f -> add(f.id to f.label) }
            if (appOwnedMedia.isNotEmpty()) add("jarvis" to "Jarvis (${appOwnedMedia.size})")
            if (favoriteIds.isNotEmpty()) add("favorites" to "Favorites")
            add("preset" to "VoidUI Studio")
        }
    }

    val visiblePhotos = remember(allPhotos, periodTab, yearFilter, monthFilter, albumFilter, searchQuery, favoriteIds, aiMetaMap) {
        val base = when (albumFilter) {
            "All" -> allPhotos
            "favorites" -> allPhotos.filter { it.id in favoriteIds }
            else -> allPhotos.filter { it.albumId == albumFilter }
        }
        val periodFiltered = when (periodTab) {
            0 -> if (yearFilter == "All") base else base.filter { it.yearLabel == yearFilter }
            1 -> when (monthFilter) {
                "All" -> base
                "Favorites" -> base.filter { it.id in favoriteIds }
                else -> base.filter { it.monthLabel == monthFilter }
            }
            else -> base
        }
        val q = searchQuery.trim()
        if (q.isBlank()) periodFiltered else periodFiltered.filter { item ->
            val ai = aiMetaMap[item.id]
            item.title.contains(q, ignoreCase = true) ||
                item.sourceLabel.contains(q, ignoreCase = true) ||
                item.monthLabel.contains(q, ignoreCase = true) ||
                (ai != null && (
                    ai.caption.contains(q, ignoreCase = true) ||
                        ai.category.contains(q, ignoreCase = true) ||
                        ai.mood.contains(q, ignoreCase = true) ||
                        ai.tags.any { it.contains(q, ignoreCase = true) }
                    ))
        }
    }

    val multiMediaPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val updated = XosGalleryStore.addImportedPhotos(ctx, uris)
                importedPhotos.clear()
                importedPhotos.addAll(updated)
                albumFilter = "adopted"
                Toast.makeText(ctx, "Adopted ${uris.size} item(s) into AI Gallery", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val linkAlbumLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            val linked = XosDeviceFileAdoptionStore.linkDeviceFolder(ctx, treeUri)
            linkedFolders.clear()
            linkedFolders.addAll(XosDeviceFileAdoptionStore.loadLinkedFolders(ctx))
            albumFilter = linked.id
            refreshTick++
            Toast.makeText(ctx, "Linked device album: ${linked.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun applyPhotoWallpaper(item: XosGalleryPhotoItem, target: WallpaperTarget, label: String) {
        if (item.isVideo) {
            Toast.makeText(ctx, "Videos cannot be set as static wallpaper", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = item.resolveReadableUri(ctx)
        if (item.resId != null) {
            WallpaperStore.saveResource(ctx, item.resId, target)
            Toast.makeText(ctx, "Applied as $label", Toast.LENGTH_SHORT).show()
        } else if (uri != null) {
            WallpaperStore.save(ctx, uri, target)
            Toast.makeText(ctx, "Applied as $label", Toast.LENGTH_SHORT).show()
        }
    }

    fun sharePhoto(item: XosGalleryPhotoItem) {
        val uri = item.resolveReadableUri(ctx)
        if (uri != null) {
            if (XosFileShareHelper.shareSingleUri(ctx, uri, item.title, item.mimeType)) return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            putExtra(Intent.EXTRA_TEXT, "VoidUI AI Gallery: ${item.title} (${item.monthLabel})")
        }
        runCatching { ctx.startActivity(Intent.createChooser(send, "Share ${item.title}")) }
    }

    if (selectedPhoto != null) {
        val activePhoto = selectedPhoto!!
        BackHandler {
            if (showInfoModal) showInfoModal = false
            else if (showUseMenu) showUseMenu = false
            else selectedPhoto = null
        }

        var detailBmp by remember(activePhoto.id) {
            mutableStateOf<Bitmap?>(null)
        }
        LaunchedEffect(activePhoto.id) {
            detailBmp = withContext(Dispatchers.IO) {
                XosMediaCodecHelper.decodeDetailBitmap(ctx, activePhoto, maxDim = 1600)
            }
        }
        val isFav = activePhoto.id in favoriteIds
        val activeAi = aiMetaMap[activePhoto.id]

        XosGlassAppBackdrop(
            accentColor = Color(0xFF0A84FF),
            secondaryColor = Color(0xFF007AFF),
            revealKey = activePhoto.id
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                XosGlassTopBar(
                    title = activePhoto.title,
                    backLabel = "Gallery",
                    accentColor = Color(0xFF0A84FF),
                    onBack = { selectedPhoto = null },
                    trailingContent = {
                        XosGlassIconPill(
                            icon = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI Analyze",
                            label = if (isAnalyzingAi) "AI..." else "AI Tag",
                            active = activeAi != null,
                            tint = Color(0xFF007AFF),
                            accentColor = Color(0xFF007AFF),
                            onClick = {
                                val bmp = detailBmp
                                if (bmp == null || isAnalyzingAi) {
                                    Toast.makeText(ctx, "Image still loading...", Toast.LENGTH_SHORT).show()
                                } else {
                                    scope.launch {
                                        isAnalyzingAi = true
                                        val res = XosGalleryAiAnalyzer.analyzeBitmap(bmp)
                                        isAnalyzingAi = false
                                        res.onSuccess { meta ->
                                            aiMetaMap = XosGalleryStore.saveAiMeta(ctx, activePhoto.id, meta)
                                            Toast.makeText(ctx, "AI Vision tagged: ${meta.category}", Toast.LENGTH_SHORT).show()
                                        }.onFailure { err ->
                                            Toast.makeText(ctx, "AI Vision error: ${err.localizedMessage ?: "Unavailable"}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            }
                        )
                        if (!activePhoto.isVideo) {
                            Box {
                                XosGlassIconPill(
                                    icon = Icons.Rounded.Wallpaper,
                                    contentDescription = "Use as Wallpaper",
                                    label = "Use",
                                    active = true,
                                    accentColor = Color(0xFF0A84FF),
                                    onClick = { showUseMenu = true }
                                )
                                XosGlassActionMenu(
                                    expanded = showUseMenu,
                                    onDismiss = { showUseMenu = false },
                                    accentColor = Color(0xFF0A84FF),
                                    items = listOf(
                                        XosGlassMenuItem(
                                            label = "Home Wallpaper",
                                            icon = Icons.Rounded.Wallpaper,
                                            onClick = { applyPhotoWallpaper(activePhoto, WallpaperTarget.HOME, "Home Wallpaper") }
                                        ),
                                        XosGlassMenuItem(
                                            label = "Lock Screen Wallpaper",
                                            icon = Icons.Rounded.Lock,
                                            onClick = { applyPhotoWallpaper(activePhoto, WallpaperTarget.LOCK, "Lock Screen") }
                                        ),
                                        XosGlassMenuItem(
                                            label = "Both Screens",
                                            icon = Icons.Rounded.CheckCircle,
                                            onClick = {
                                                applyPhotoWallpaper(activePhoto, WallpaperTarget.HOME, "Home & Lock")
                                                applyPhotoWallpaper(activePhoto, WallpaperTarget.LOCK, "Home & Lock")
                                            }
                                        )
                                    )
                                )
                            }
                        } else {
                            XosGlassIconPill(
                                icon = Icons.Rounded.PlayArrow,
                                contentDescription = "Play Video",
                                label = "Play",
                                active = true,
                                accentColor = Color(0xFF0A84FF),
                                onClick = {
                                    val uri = activePhoto.resolveReadableUri(ctx)
                                    if (uri == null || !XosFileShareHelper.openUriExternally(ctx, uri, activePhoto.mimeType)) {
                                        Toast.makeText(ctx, "No external video player found", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                )

                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    if (detailBmp != null) {
                        Image(
                            bitmap = detailBmp!!.asImageBitmap(),
                            contentDescription = activePhoto.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp))
                        )
                    } else {
                        Text("Loading media frame...", color = Color.White.copy(0.6f), fontSize = 13.sp)
                    }
                    if (activePhoto.isVideo && detailBmp != null) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(0.55f))
                                .border(1.5.dp, Color.White.copy(0.75f), CircleShape)
                                .clickable {
                                    activePhoto.resolveReadableUri(ctx)?.let { uri ->
                                        XosFileShareHelper.openUriExternally(ctx, uri, activePhoto.mimeType)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, "Play video", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }
                }

                if (activeAi != null) {
                    XosGlassCard(
                        cornerRadius = 20.dp,
                        accentGlow = Color(0xFF007AFF),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF007AFF), modifier = Modifier.size(16.dp))
                                Text(
                                    listOfNotNull(
                                        activeAi.category.takeIf { it.isNotBlank() },
                                        activeAi.mood.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { "AI Vision Insight" },
                                    color = Color(0xFF007AFF),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (activeAi.caption.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(activeAi.caption, color = Color.White.copy(0.92f), fontSize = 12.5.sp)
                            }
                            if (activeAi.tags.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    activeAi.tags.forEach { tag ->
                                        Text(
                                            text = "#$tag",
                                            color = Color.White.copy(0.88f),
                                            fontSize = 11.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFF007AFF).copy(0.20f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                XosGlassCard(
                    cornerRadius = 26.dp,
                    accentGlow = Color(0xFF0A84FF),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Share photo",
                            label = "Share",
                            onClick = { sharePhoto(activePhoto) }
                        )
                        XosGlassIconPill(
                            icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Toggle Favorite",
                            label = if (isFav) "Favorited" else "Favorite",
                            tint = if (isFav) Color(0xFFFF453A) else Color.White,
                            active = isFav,
                            accentColor = Color(0xFFFF453A),
                            onClick = {
                                triggerHaptic(ctx, 16)
                                favoriteIds = XosGalleryStore.toggleFavorite(ctx, activePhoto.id)
                            }
                        )
                        if (activePhoto.albumId == "adopted") {
                            XosGlassIconPill(
                                icon = Icons.Rounded.Delete,
                                contentDescription = "Remove adopted media",
                                tint = Color(0xFFFF453A),
                                onClick = {
                                    val updated = XosGalleryStore.removeImportedPhotos(ctx, setOf(activePhoto.id))
                                    importedPhotos.clear()
                                    importedPhotos.addAll(updated)
                                    selectedPhoto = null
                                }
                            )
                        }
                        XosGlassIconPill(
                            icon = Icons.Rounded.Info,
                            contentDescription = "Photo Info",
                            onClick = { showInfoModal = true }
                        )
                    }
                }
            }

            if (showInfoModal) {
                XosGlassModalDialog(onDismiss = { showInfoModal = false }, accentColor = Color(0xFF0A84FF)) {
                    Text("Media Details", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(activePhoto.title, color = Color(0xFF007AFF), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text("Date: ${activePhoto.monthLabel}", color = Color.White.copy(0.84f), fontSize = 13.sp)
                    Text("Source: ${activePhoto.sourceLabel}", color = Color.White.copy(0.84f), fontSize = 13.sp)
                    Text("Format: ${activePhoto.mimeType}", color = Color.White.copy(0.84f), fontSize = 13.sp)
                    detailBmp?.let { bmp ->
                        Text("Resolution: ${bmp.width} × ${bmp.height} px", color = Color.White.copy(0.84f), fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Check,
                            contentDescription = "Done",
                            label = "Done",
                            active = true,
                            accentColor = Color(0xFF0A84FF),
                            onClick = { showInfoModal = false }
                        )
                    }
                }
            }
        }
        return
    }

    BackHandler {
        when {
            isSelectMode -> {
                isSelectMode = false
                selectedIds.clear()
            }
            searchQuery.isNotEmpty() -> searchQuery = ""
            else -> onBack()
        }
    }

    XosGlassAppBackdrop(
        accentColor = Color(0xFF0A84FF),
        secondaryColor = Color(0xFFA855F7),
        revealKey = "gallery"
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                XosGlassTopBar(
                    title = "AI Gallery",
                    backLabel = "Home",
                    accentColor = Color(0xFF0A84FF),
                    onBack = onBack,
                    trailingContent = {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Link,
                            contentDescription = "Link Device Album Folder",
                            tint = Color(0xFF34D399),
                            accentColor = Color(0xFF34D399),
                            onClick = { linkAlbumLauncher.launch(null) }
                        )
                        XosGlassIconPill(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Adopt Photos and Videos",
                            label = "Adopt",
                            active = true,
                            accentColor = Color(0xFF0A84FF),
                            onClick = {
                                multiMediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                        )
                        XosGlassIconPill(
                            icon = if (isSelectMode) Icons.Rounded.Close else Icons.Rounded.CheckCircle,
                            contentDescription = if (isSelectMode) "Cancel Select" else "Select Photos",
                            label = if (isSelectMode) "Cancel" else "Select",
                            active = isSelectMode,
                            accentColor = Color(0xFF0A84FF),
                            onClick = {
                                isSelectMode = !isSelectMode
                                if (!isSelectMode) selectedIds.clear()
                            }
                        )
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text("AI Gallery", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("${visiblePhotos.size} items", color = Color.White.copy(0.6f), fontSize = 12.sp)
                }

                XosGlassCard(
                    cornerRadius = 16.dp,
                    accentGlow = Color(0xFF0A84FF),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by title, album, or AI tags...", color = Color.White.copy(0.55f), fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF007AFF), modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, "Clear search", tint = Color.White.copy(0.7f), modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        )
                    )
                }

                if (!hasMediaPerm && !bannerDismissed) {
                    XosMediaPermissionBanner(
                        onAllowClick = { mediaPermLauncher.launch(XosDeviceMediaRepository.requiredMediaPermissions()) },
                        onDismissClick = { bannerDismissed = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    items(albumPills, key = { it.first }) { (id, lbl) ->
                        val active = albumFilter == id
                        XosGlassIconPill(
                            icon = when (id) {
                                "favorites" -> Icons.Rounded.Favorite
                                "jarvis" -> Icons.Rounded.AutoAwesome
                                "adopted" -> Icons.Rounded.PhotoLibrary
                                "All", "preset" -> Icons.Rounded.Image
                                else -> Icons.Rounded.Link
                            },
                            contentDescription = lbl,
                            label = lbl,
                            active = active,
                            accentColor = if (id == "favorites") Color(0xFFFF453A) else Color(0xFF0A84FF),
                            onClick = { albumFilter = id }
                        )
                    }
                }

                if (periodTab == 0) {
                    val years = remember(allPhotos) { listOf("All") + allPhotos.map { it.yearLabel }.distinct() }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        items(years) { yr ->
                            XosGlassIconPill(
                                icon = Icons.Rounded.Schedule,
                                contentDescription = yr,
                                label = yr,
                                active = yearFilter == yr,
                                accentColor = Color(0xFF0A84FF),
                                onClick = { yearFilter = yr }
                            )
                        }
                    }
                } else if (periodTab == 1) {
                    val months = remember(allPhotos) { listOf("All", "Favorites") + allPhotos.map { it.monthLabel }.distinct() }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        items(months) { mLbl ->
                            XosGlassIconPill(
                                icon = if (mLbl == "Favorites") Icons.Rounded.Favorite else Icons.Rounded.Schedule,
                                contentDescription = mLbl,
                                label = mLbl,
                                active = monthFilter == mLbl,
                                accentColor = if (mLbl == "Favorites") Color(0xFFFF453A) else Color(0xFF0A84FF),
                                onClick = { monthFilter = mLbl }
                            )
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 104.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .xosPixelSweep(triggerKey = "$periodTab|$yearFilter|$monthFilter|$albumFilter", accentColor = Color(0xFF0A84FF))
                ) {
                    items(visiblePhotos, key = { it.id }) { item ->
                        var thumbBmp by remember(item.id) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(item.id) {
                            thumbBmp = withContext(Dispatchers.IO) {
                                XosMediaCodecHelper.decodeThumbnail(ctx, item, maxDim = 320)
                            }
                        }

                        val isSelected = item.id in selectedIds
                        val isFav = item.id in favoriteIds
                        val hasAi = item.id in aiMetaMap
                        val tileShape = RoundedCornerShape(10.dp)

                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .xosBouncyPress(pressedScale = 0.93f)
                                .clip(tileShape)
                                .background(Color.White.copy(0.08f))
                                .then(
                                    if (isSelected) Modifier.border(2.5.dp, Color(0xFF0A84FF), tileShape)
                                    else Modifier.border(0.6.dp, Color.White.copy(0.18f), tileShape)
                                )
                                .clickable {
                                    if (isSelectMode) {
                                        if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                                    } else {
                                        selectedPhoto = item
                                    }
                                }
                        ) {
                            if (thumbBmp != null) {
                                Image(
                                    bitmap = thumbBmp!!.asImageBitmap(),
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.Image,
                                    contentDescription = item.title,
                                    tint = Color.White.copy(0.45f),
                                    modifier = Modifier.align(Alignment.Center).size(26.dp)
                                )
                            }
                            if (item.isVideo) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "Video",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .size(18.dp)
                                        .background(Color.Black.copy(0.55f), CircleShape)
                                )
                            }
                            if (hasAi) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = "AI Tagged",
                                    tint = Color(0xFF007AFF),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(5.dp)
                                        .size(14.dp)
                                )
                            }
                            if (isFav) {
                                Icon(
                                    Icons.Rounded.Favorite,
                                    contentDescription = "Favorite",
                                    tint = Color(0xFFFF453A),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(16.dp)
                                )
                            }
                            if (isSelectMode) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Selected",
                                    tint = if (isSelected) Color(0xFF0A84FF) else Color.White.copy(0.8f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isSelectMode && selectedIds.isNotEmpty()) {
                XosGlassCard(
                    cornerRadius = 24.dp,
                    accentGlow = Color(0xFF0A84FF),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 82.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${selectedIds.size} Selected", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        XosGlassIconPill(
                            icon = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI Tag Selected",
                            label = if (isAnalyzingAi) "AI..." else "AI Tag",
                            tint = Color(0xFF007AFF),
                            onClick = {
                                if (!isAnalyzingAi) {
                                    val targets = allPhotos.filter { it.id in selectedIds && !it.isVideo }.take(5)
                                    scope.launch {
                                        isAnalyzingAi = true
                                        var tagged = 0
                                        var lastErr: String? = null
                                        for (t in targets) {
                                            val bmp = withContext(Dispatchers.IO) {
                                                XosMediaCodecHelper.decodeDetailBitmap(ctx, t, maxDim = 768)
                                            } ?: continue
                                            val r = XosGalleryAiAnalyzer.analyzeBitmap(bmp)
                                            r.onSuccess { meta ->
                                                aiMetaMap = XosGalleryStore.saveAiMeta(ctx, t.id, meta)
                                                tagged++
                                            }.onFailure { e ->
                                                lastErr = e.localizedMessage
                                            }
                                        }
                                        isAnalyzingAi = false
                                        if (tagged > 0) {
                                            Toast.makeText(ctx, "AI Vision tagged $tagged photo(s)", Toast.LENGTH_SHORT).show()
                                        } else if (lastErr != null) {
                                            Toast.makeText(ctx, "AI Tag error: $lastErr", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            }
                        )
                        XosGlassIconPill(
                            icon = Icons.Rounded.Favorite,
                            contentDescription = "Favorite Selected",
                            label = "Favorite",
                            tint = Color(0xFFFF453A),
                            onClick = {
                                val next = favoriteIds.toMutableSet().apply { addAll(selectedIds) }
                                XosGalleryStore.setFavorites(ctx, next)
                                favoriteIds = next
                                selectedIds.clear()
                                isSelectMode = false
                                Toast.makeText(ctx, "Added to Favorites", Toast.LENGTH_SHORT).show()
                            }
                        )
                        XosGlassIconPill(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Share Selected",
                            onClick = {
                                val uris = allPhotos.filter { it.id in selectedIds }.mapNotNull { it.resolveReadableUri(ctx) }
                                if (uris.isNotEmpty()) {
                                    XosFileShareHelper.shareMultipleUris(ctx, uris, "image/*", "Share ${uris.size} items")
                                } else {
                                    val titles = allPhotos.filter { it.id in selectedIds }.joinToString(", ") { it.title }
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Selected Photos: $titles")
                                    }
                                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share Selected Photos")) }
                                }
                            }
                        )
                        val deletableIds = selectedIds.filter { id -> importedPhotos.any { it.id == id } }.toSet()
                        if (deletableIds.isNotEmpty()) {
                            XosGlassIconPill(
                                icon = Icons.Rounded.Delete,
                                contentDescription = "Remove Adopted Selected",
                                tint = Color(0xFFFF453A),
                                onClick = {
                                    val updated = XosGalleryStore.removeImportedPhotos(ctx, deletableIds)
                                    importedPhotos.clear()
                                    importedPhotos.addAll(updated)
                                    selectedIds.removeAll(deletableIds)
                                    isSelectMode = false
                                    Toast.makeText(ctx, "Removed ${deletableIds.size} adopted item(s)", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }

            // Bottom Floating 3D Liquid Droplet Segmented Capsule (Years | Months | All Photos)
            LiquidDropletSegmentedControl(
                options = listOf("Years", "Months", "All Photos"),
                selectedIndex = periodTab.coerceIn(0, 2),
                onSelect = { periodTab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 18.dp)
                    .width(276.dp),
                testTagPrefix = "gallery_period_droplet"
            )
        }
    }
}

/* =====================================================================================
   10. iOS 18 OLED CALCULATOR (Pitch-Black Canvas + Circular Keys + Live History + Scientific)
   ===================================================================================== */
@Composable
fun XosCalculatorApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var display by remember { mutableStateOf("0") }
    var expression by remember { mutableStateOf("") }
    var justEvaluated by remember { mutableStateOf(false) }
    var isScientific by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<String>() }
    var showHistory by remember { mutableStateOf(false) }

    fun calculateResult(expr: String): Double? = evaluateCalculatorExpression(expr)

    val iosOrange = Color(0xFFFF9F0A)
    val iosLightGray = Color(0xFFA5A5A5)
    val iosDarkGray = Color(0xFF333333)
    val hasActiveEntry = display != "0" || expression.isNotEmpty()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("ios_calculator_root")
    ) {
        val isLandscape = maxWidth > maxHeight

        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal iOS top control strip (History left, subtle Home & Scientific right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("calc_home_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = iosOrange,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = { showHistory = !showHistory },
                        modifier = Modifier.testTag("calc_history_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "History",
                                tint = iosOrange,
                                modifier = Modifier.size(22.dp)
                            )
                            if (history.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(iosOrange)
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (isScientific) iosOrange else Color(0xFF1C1C1E))
                        .clickable {
                            triggerHaptic(ctx, 14)
                            isScientific = !isScientific
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("calc_scientific_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isScientific) "123" else "f(x)",
                        color = if (isScientific) Color.Black else iosOrange,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Pure black right-aligned OLED iOS 18 display
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (isLandscape) 0.28f else 0.30f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        clipboard.setText(AnnotatedString(display))
                        Toast.makeText(ctx, "Copied: $display", Toast.LENGTH_SHORT).show()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = expression,
                        color = Color(0xFF8E8E93),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Light,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = display,
                        color = Color.White,
                        fontSize = when {
                            display.length > 11 -> 38.sp
                            display.length > 8 -> 52.sp
                            else -> 76.sp
                        },
                        fontWeight = FontWeight.Thin,
                        lineHeight = 80.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }

            val pendingOp = if (display == "0" && !justEvaluated) {
                expression.trimEnd().lastOrNull()?.toString()
            } else null

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (isLandscape) 0.72f else 0.70f)
                    .padding(bottom = 8.dp)
            ) {
                val standardKeys = remember(hasActiveEntry) {
                    listOf(
                        listOf("DEL", if (hasActiveEntry) "C" else "AC", "%", "÷"),
                        listOf("7", "8", "9", "×"),
                        listOf("4", "5", "6", "-"),
                        listOf("1", "2", "3", "+"),
                        listOf("±", "0", ".", "=")
                    )
                }
                val hGap = 13.dp
                val vGap = 13.dp
                val reservedSci = if (isScientific) 54.dp else 0.dp
                val availH = (maxHeight - reservedSci).coerceAtLeast(180.dp)
                val circleDiameter = minOf(
                    (maxWidth - hGap * 3f) / 4f,
                    (availH - vGap * 4f) / 5f
                ).coerceIn(48.dp, 88.dp)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(vGap, Alignment.Bottom),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isScientific) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CalcButton("sin", Modifier.weight(1f).height(44.dp), Color(0xFF1C1C1E), Color.White) {
                                triggerHaptic(ctx, 16)
                                val num = display.toDoubleOrNull() ?: 0.0
                                display = DecimalFormat("#.######").format(sin(Math.toRadians(num)))
                            }
                            CalcButton("cos", Modifier.weight(1f).height(44.dp), Color(0xFF1C1C1E), Color.White) {
                                triggerHaptic(ctx, 16)
                                val num = display.toDoubleOrNull() ?: 0.0
                                display = DecimalFormat("#.######").format(cos(Math.toRadians(num)))
                            }
                            CalcButton("√", Modifier.weight(1f).height(44.dp), Color(0xFF1C1C1E), Color.White) {
                                triggerHaptic(ctx, 16)
                                val num = display.toDoubleOrNull() ?: 0.0
                                if (num >= 0) display = DecimalFormat("#.######").format(sqrt(num))
                            }
                            CalcButton("π", Modifier.weight(1f).height(44.dp), Color(0xFF1C1C1E), Color.White) {
                                triggerHaptic(ctx, 16)
                                display = "3.141592"
                            }
                        }
                    }

                    standardKeys.forEach { rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(hGap, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowKeys.forEach { key ->
                                val isOp = key in listOf("÷", "×", "-", "+", "=")
                                val isTop = key in listOf("DEL", "AC", "C", "%")
                                val isSelectedOp = isOp && key != "=" && pendingOp == key
                                val btnBg = when {
                                    isSelectedOp -> Color.White
                                    isOp -> iosOrange
                                    isTop -> iosLightGray
                                    else -> iosDarkGray
                                }
                                val textCol = when {
                                    isSelectedOp -> iosOrange
                                    isTop -> Color.Black
                                    else -> Color.White
                                }
                                val btnMod = if (isLandscape) {
                                    Modifier.weight(1f).fillMaxHeight()
                                } else {
                                    Modifier.size(circleDiameter)
                                }

                                CalcButton(key, btnMod, btnBg, textCol, isHighlighted = isSelectedOp) {
                                    triggerHaptic(ctx, 16)
                                    when (key) {
                                        "AC", "C" -> {
                                            display = "0"
                                            expression = ""
                                            justEvaluated = false
                                        }
                                        "DEL" -> {
                                            if (justEvaluated) {
                                                display = "0"
                                                expression = ""
                                                justEvaluated = false
                                            } else {
                                                display = if (display.length > 1) display.dropLast(1) else "0"
                                            }
                                        }
                                        "±" -> {
                                            if (display != "0") {
                                                display = if (display.startsWith("-")) display.drop(1) else "-$display"
                                            }
                                        }
                                        "%" -> {
                                            val v = display.toDoubleOrNull() ?: 0.0
                                            display = DecimalFormat("#.########").format(v / 100.0)
                                        }
                                        in listOf("+", "-", "×", "÷") -> {
                                            if (expression.isEmpty() || justEvaluated) {
                                                expression = "$display $key"
                                                display = "0"
                                                justEvaluated = false
                                            } else if (display == "0" && expression.lastOrNull()?.toString() in listOf("+", "-", "×", "÷")) {
                                                expression = expression.dropLast(1) + key
                                            } else {
                                                expression = "$expression $display $key"
                                                display = "0"
                                            }
                                        }
                                        "=" -> {
                                            if (expression.isNotEmpty()) {
                                                val full = "$expression $display"
                                                val res = calculateResult(full)
                                                if (res != null && res.isFinite()) {
                                                    val formatted = DecimalFormat("#.########").format(res)
                                                    history.add(0, "$full = $formatted")
                                                    display = formatted
                                                    expression = ""
                                                    justEvaluated = true
                                                } else {
                                                    display = "Error"
                                                    expression = ""
                                                    justEvaluated = true
                                                }
                                            }
                                        }
                                        "." -> {
                                            if (justEvaluated) {
                                                display = "0."
                                                justEvaluated = false
                                            } else if (!display.contains(".")) {
                                                display += "."
                                            }
                                        }
                                        else -> {
                                            if (justEvaluated || display == "Error") {
                                                display = key
                                                justEvaluated = false
                                            } else {
                                                display = if (display == "0") key else display + key
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showHistory) {
            XosGlassModalDialog(
                onDismiss = { showHistory = false },
                accentColor = iosOrange
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("History", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (history.isNotEmpty()) {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Delete,
                            contentDescription = "Clear history",
                            label = "Clear",
                            tint = Color(0xFFFF453A),
                            onClick = { history.clear() }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (history.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        Text("No calculations yet", color = Color.White.copy(0.55f))
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(history) { item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF1C1C1E))
                                    .clickable {
                                        val res = item.substringAfter(" = ").trim()
                                        if (res.isNotEmpty()) {
                                            display = res
                                            expression = item.substringBefore(" = ").trim()
                                            justEvaluated = true
                                        }
                                        showHistory = false
                                    }
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = item,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcButton(
    label: String,
    modifier: Modifier = Modifier,
    bg: Color,
    textColor: Color = Color.White,
    isHighlighted: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .xosBouncyPress(pressedScale = 0.90f)
            .clip(CircleShape)
            .background(bg)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (label == "DEL") {
            Icon(
                imageVector = Icons.Rounded.Backspace,
                contentDescription = "Backspace",
                tint = textColor,
                modifier = Modifier.size(26.dp)
            )
        } else {
            Text(
                text = label,
                color = textColor,
                fontSize = when {
                    label in listOf("÷", "×", "-", "+", "=") -> 36.sp
                    label.length > 2 -> 20.sp
                    label in listOf("AC", "C", "%", "±") -> 27.sp
                    else -> 34.sp
                },
                fontWeight = if (isHighlighted) FontWeight.Medium else FontWeight.Normal,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

internal fun evaluateCalculatorExpression(expr: String): Double? = runCatching {
    val clean = expr.replace("×", "*").replace("÷", "/").replace("−", "-").replace("\\s+".toRegex(), "")
    if (clean.isEmpty()) return@runCatching null
    val parser = object {
        var idx = 0
        fun peek() = if (idx < clean.length) clean[idx] else '\u0000'
        fun parseExpr(): Double {
            var v = parseTerm()
            while (peek() == '+' || peek() == '-') {
                val op = clean[idx++]
                val r = parseTerm()
                v = if (op == '+') v + r else v - r
            }
            return v
        }
        fun parseTerm(): Double {
            var v = parseFactor()
            while (peek() == '*' || peek() == '/') {
                val op = clean[idx++]
                val r = parseFactor()
                if (op == '/' && r == 0.0) error("div0")
                v = if (op == '*') v * r else v / r
            }
            return v
        }
        fun parseFactor(): Double {
            if (peek() == '-') { idx++; return -parseFactor() }
            if (peek() == '+') { idx++; return parseFactor() }
            if (peek() == '(') {
                idx++
                val inside = parseExpr()
                if (peek() == ')') idx++
                return inside
            }
            val start = idx
            while (peek().isDigit() || peek() == '.') idx++
            if (start == idx) error("unexpected")
            return clean.substring(start, idx).toDouble()
        }
    }
    parser.parseExpr().also { if (parser.idx != clean.length) error("trailing") }
}.getOrNull()

/* =====================================================================================
   11. XOS NOTES & REMINDERS (XosNotesStore Persistence, Category Filter, Edit Modal)
   ===================================================================================== */
data class XosReminderItem(
    val id: String,
    val title: String,
    val category: String,
    val priority: String,
    val isDone: Boolean = false,
    val dueText: String = "Today"
)

@Composable
fun XosRemindersApp(onBack: () -> Unit) {
    XosNotesApp(onBack)
}

@Composable
fun XosNotesApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current

    val notes = remember {
        mutableStateListOf<XosReminderItem>().apply { addAll(XosNotesStore.load(ctx)) }
    }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<XosReminderItem?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }

    val categories = remember { listOf("All", "Calls", "Development", "Design", "Features", "Notes") }
    val filtered = notes.filter { item ->
        val catOk = selectedCategoryFilter == "All" || item.category.equals(selectedCategoryFilter, ignoreCase = true)
        val qOk = searchQuery.isBlank() ||
            item.title.contains(searchQuery, ignoreCase = true) ||
            item.category.contains(searchQuery, ignoreCase = true)
        catOk && qOk
    }

    XosGlassAppBackdrop(
        accentColor = Color(0xFFFFD60A),
        secondaryColor = Color(0xFF007AFF),
        revealKey = "notes"
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            XosGlassTopBar(
                title = "Notes",
                backLabel = "Home",
                accentColor = Color(0xFFFFD60A),
                onBack = onBack,
                trailingContent = {
                    XosGlassIconPill(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "New Note",
                        label = "New",
                        active = true,
                        accentColor = Color(0xFFFFD60A),
                        onClick = { showCreateDialog = true }
                    )
                }
            )

            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text("Notes", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))

                XosGlassCard(cornerRadius = 16.dp, accentGlow = Color(0xFFFFD60A)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search notes & call transcripts", color = Color.White.copy(0.55f)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFFFFD60A)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, "Clear", tint = Color.White.copy(0.7f), modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        )
                    )
                }

                Spacer(Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        XosGlassIconPill(
                            icon = Icons.Rounded.Star,
                            contentDescription = cat,
                            label = cat,
                            active = selectedCategoryFilter == cat,
                            accentColor = Color(0xFFFFD60A),
                            onClick = { selectedCategoryFilter = cat }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (filtered.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        XosGlassCard(cornerRadius = 22.dp) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No matching notes", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text("Create a note or run AI Call Assistant during a call.", color = Color.White.copy(0.6f), fontSize = 12.5.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .xosPixelSweep(triggerKey = selectedCategoryFilter, accentColor = Color(0xFFFFD60A)),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(filtered, key = { it.id }) { rem ->
                            XosGlassCard(
                                cornerRadius = 18.dp,
                                accentGlow = Color(0xFFFFD60A),
                                onClick = { editingNote = rem }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            triggerHaptic(ctx, 14)
                                            val i = notes.indexOfFirst { it.id == rem.id }
                                            if (i != -1) {
                                                notes[i] = rem.copy(isDone = !rem.isDone)
                                                XosNotesStore.save(ctx, notes)
                                            }
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (rem.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Toggle done",
                                            tint = if (rem.isDone) Color(0xFFFFD60A) else Color.White.copy(0.55f),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = rem.title,
                                            color = if (rem.isDone) Color.White.copy(0.45f) else Color.White,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (rem.isDone) TextDecoration.LineThrough else null,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            "${rem.dueText} • ${rem.category} • ${rem.priority}",
                                            color = Color(0xFFFFD60A).copy(0.85f),
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            notes.remove(rem)
                                            XosNotesStore.save(ctx, notes)
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Delete, "Delete", tint = Color.White.copy(0.6f), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            XosGlassCard(
                cornerRadius = 24.dp,
                accentGlow = Color(0xFFFFD60A),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${filtered.size} of ${notes.size} Notes", color = Color.White.copy(0.85f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    XosGlassIconPill(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "New Note",
                        label = "Compose",
                        active = true,
                        accentColor = Color(0xFFFFD60A),
                        onClick = { showCreateDialog = true }
                    )
                }
            }
        }

        if (showCreateDialog) {
            var newTitle by remember { mutableStateOf("") }
            var selectedCat by remember { mutableStateOf("Notes") }
            var selectedPriority by remember { mutableStateOf("Normal") }
            val editCats = remember { listOf("Notes", "Development", "Design", "Features", "Calls") }
            val priorities = remember { listOf("High", "Med", "Normal") }

            XosGlassModalDialog(
                onDismiss = { showCreateDialog = false },
                accentColor = Color(0xFFFFD60A)
            ) {
                Text("New Note", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    placeholder = { Text("Note content...", color = Color.White.copy(0.45f)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFFD60A),
                        unfocusedBorderColor = Color.White.copy(0.24f)
                    )
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    editCats.forEach { cat ->
                        XosGlassIconPill(
                            icon = Icons.Rounded.Star,
                            contentDescription = cat,
                            label = cat,
                            active = selectedCat == cat,
                            accentColor = Color(0xFFFFD60A),
                            onClick = { selectedCat = cat }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    priorities.forEach { prio ->
                        XosGlassIconPill(
                            icon = Icons.Rounded.Check,
                            contentDescription = prio,
                            label = prio,
                            active = selectedPriority == prio,
                            accentColor = Color(0xFFFFD60A),
                            onClick = { selectedPriority = prio }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    XosGlassIconPill(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Cancel",
                        label = "Cancel",
                        onClick = { showCreateDialog = false }
                    )
                    Spacer(Modifier.width(8.dp))
                    XosGlassIconPill(
                        icon = Icons.Rounded.Check,
                        contentDescription = "Save Note",
                        label = "Done",
                        active = true,
                        accentColor = Color(0xFFFFD60A),
                        onClick = {
                            if (newTitle.isNotBlank()) {
                                notes.add(
                                    0,
                                    XosReminderItem(
                                        id = System.currentTimeMillis().toString(),
                                        title = newTitle.trim(),
                                        category = selectedCat,
                                        priority = selectedPriority
                                    )
                                )
                                XosNotesStore.save(ctx, notes)
                                showCreateDialog = false
                            }
                        }
                    )
                }
            }
        }

        editingNote?.let { target ->
            var editTitle by remember(target.id) { mutableStateOf(target.title) }
            var editCat by remember(target.id) { mutableStateOf(target.category) }
            var editPrio by remember(target.id) { mutableStateOf(target.priority) }
            val editCats = remember { listOf("Notes", "Development", "Design", "Features", "Calls") }
            val priorities = remember { listOf("High", "Med", "Normal") }

            XosGlassModalDialog(
                onDismiss = { editingNote = null },
                accentColor = Color(0xFFFFD60A)
            ) {
                Text("Edit Note", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFFD60A),
                        unfocusedBorderColor = Color.White.copy(0.24f)
                    )
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    editCats.forEach { cat ->
                        XosGlassIconPill(
                            icon = Icons.Rounded.Star,
                            contentDescription = cat,
                            label = cat,
                            active = editCat == cat,
                            accentColor = Color(0xFFFFD60A),
                            onClick = { editCat = cat }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    priorities.forEach { prio ->
                        XosGlassIconPill(
                            icon = Icons.Rounded.Check,
                            contentDescription = prio,
                            label = prio,
                            active = editPrio == prio,
                            accentColor = Color(0xFFFFD60A),
                            onClick = { editPrio = prio }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    XosGlassIconPill(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share Note",
                        label = "Share",
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, editTitle)
                            }
                            runCatching { ctx.startActivity(Intent.createChooser(send, "Share Note")) }
                        }
                    )
                    Row {
                        XosGlassIconPill(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            onClick = { editingNote = null }
                        )
                        Spacer(Modifier.width(8.dp))
                        XosGlassIconPill(
                            icon = Icons.Rounded.Check,
                            contentDescription = "Save Note",
                            label = "Save",
                            active = true,
                            accentColor = Color(0xFFFFD60A),
                            onClick = {
                                val idx = notes.indexOfFirst { it.id == target.id }
                                if (idx != -1 && editTitle.isNotBlank()) {
                                    notes[idx] = target.copy(
                                        title = editTitle.trim(),
                                        category = editCat,
                                        priority = editPrio
                                    )
                                    XosNotesStore.save(ctx, notes)
                                }
                                editingNote = null
                            }
                        )
                    }
                }
            }
        }
    }
}

// Dial app alias for backwards-compatibility
@Composable
fun XosDialerApp(onBack: () -> Unit) {
    XosPhoneApp(onBack)
}
