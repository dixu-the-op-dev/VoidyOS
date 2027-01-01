package com.xos20.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Per-instance configuration for Photos widgets (supports interval slideshow in seconds,
 * "Change on every boot", Crop/Fit scaling, and custom multi-photo collections).
 */
data class PhotoWidgetConfig(
    val instanceId: String,
    val uris: List<String> = emptyList(),
    val intervalSeconds: Int = 0, // 0 = manual / off
    val changeOnBoot: Boolean = false,
    val currentIndex: Int = 0,
    val cropToFill: Boolean = true,
    val cornerRadiusDp: Float = 24f
)

/**
 * Persistent store for Photos widget instances backed by SharedPreferences.
 */
object PhotosWidgetConfigStore {
    private const val PREFS_NAME = "xos_photo_widgets"
    private const val KEY_IDS = "_registered_ids"
    private const val KEY_PREFIX = "cfg_"
    const val DEFAULT_FALLBACK_COUNT = 9

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(ctx: Context, instanceId: String): PhotoWidgetConfig {
        val raw = prefs(ctx).getString("$KEY_PREFIX$instanceId", null)
        if (raw.isNullOrBlank()) return PhotoWidgetConfig(instanceId = instanceId)
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("uris") ?: JSONArray()
            val list = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) {
                val u = arr.optString(i)
                if (u.isNotBlank()) list.add(u)
            }
            PhotoWidgetConfig(
                instanceId = instanceId,
                uris = list,
                intervalSeconds = obj.optInt("intervalSeconds", 0).coerceAtLeast(0),
                changeOnBoot = obj.optBoolean("changeOnBoot", false),
                currentIndex = obj.optInt("currentIndex", 0).coerceAtLeast(0),
                cropToFill = obj.optBoolean("cropToFill", true),
                cornerRadiusDp = obj.optDouble("cornerRadiusDp", 24.0).toFloat().coerceIn(8f, 36f)
            )
        }.getOrElse { PhotoWidgetConfig(instanceId = instanceId) }
    }

    fun save(ctx: Context, config: PhotoWidgetConfig) {
        val sp = prefs(ctx)
        val obj = JSONObject().apply {
            val arr = JSONArray()
            config.uris.forEach { arr.put(it) }
            put("uris", arr)
            put("intervalSeconds", config.intervalSeconds.coerceAtLeast(0))
            put("changeOnBoot", config.changeOnBoot)
            put("currentIndex", config.currentIndex.coerceAtLeast(0))
            put("cropToFill", config.cropToFill)
            put("cornerRadiusDp", config.cornerRadiusDp.coerceIn(8f, 36f).toDouble())
        }
        val ids = sp.getStringSet(KEY_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        ids.add(config.instanceId)
        sp.edit()
            .putString("$KEY_PREFIX${config.instanceId}", obj.toString())
            .putStringSet(KEY_IDS, ids)
            .apply()
        _version.value = _version.value + 1
    }

    fun addPhotos(ctx: Context, instanceId: String, newUris: List<Uri>) {
        if (newUris.isEmpty()) return
        newUris.forEach { uri ->
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        val current = get(ctx, instanceId)
        val merged = (current.uris + newUris.map { it.toString() }).distinct()
        save(ctx, current.copy(uris = merged))
    }

    fun removePhoto(ctx: Context, instanceId: String, uriStr: String) {
        val current = get(ctx, instanceId)
        val filtered = current.uris.filterNot { it == uriStr }
        val nextIdx = if (filtered.isEmpty()) 0 else current.currentIndex % filtered.size
        save(ctx, current.copy(uris = filtered, currentIndex = nextIdx))
    }

    fun clearPhotos(ctx: Context, instanceId: String) {
        val current = get(ctx, instanceId)
        save(ctx, current.copy(uris = emptyList(), currentIndex = 0))
    }

    fun advanceIndex(ctx: Context, instanceId: String, totalPoolSize: Int = DEFAULT_FALLBACK_COUNT): Int {
        val current = get(ctx, instanceId)
        val pool = if (current.uris.isNotEmpty()) current.uris.size else totalPoolSize.coerceAtLeast(1)
        val next = (current.currentIndex + 1) % pool
        save(ctx, current.copy(currentIndex = next))
        return next
    }

    /**
     * Advances the displayed photo index for EVERY Photos widget instance that has
     * "Change on every boot" enabled. Safe to call from BroadcastReceiver or startup.
     */
    fun advanceAllForBoot(ctx: Context, defaultPoolSize: Int = DEFAULT_FALLBACK_COUNT): Int {
        val sp = prefs(ctx)
        val ids = sp.getStringSet(KEY_IDS, emptySet()) ?: return 0
        var advanced = 0
        ids.forEach { id ->
            val cfg = get(ctx, id)
            if (cfg.changeOnBoot) {
                val pool = if (cfg.uris.isNotEmpty()) cfg.uris.size else defaultPoolSize.coerceAtLeast(1)
                save(ctx, cfg.copy(currentIndex = (cfg.currentIndex + 1) % pool))
                advanced++
            }
        }
        return advanced
    }

    fun resetForTest(ctx: Context) {
        prefs(ctx).edit().clear().apply()
        _version.value = _version.value + 1
    }
}

/**
 * Liquid Glass configuration dialog opened on long-pressing any Photos Widget.
 * Lets the user add/remove photos, configure slideshow interval in seconds,
 * toggle "Change on every boot / restart", and choose Crop vs Fit scaling.
 */
@Composable
fun PhotosWidgetConfigDialog(
    instanceId: String,
    fallbackDrawables: List<Int> = emptyList(),
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val initial = remember(ctx, instanceId) { PhotosWidgetConfigStore.get(ctx, instanceId) }
    var uris by remember(instanceId) { mutableStateOf(initial.uris) }
    var intervalText by remember(instanceId) { mutableStateOf(if (initial.intervalSeconds > 0) initial.intervalSeconds.toString() else "0") }
    var changeOnBoot by remember(instanceId) { mutableStateOf(initial.changeOnBoot) }
    var cropToFill by remember(instanceId) { mutableStateOf(initial.cropToFill) }
    var currentIndex by remember(instanceId) { mutableIntStateOf(initial.currentIndex) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { selected ->
        if (selected.isNotEmpty()) {
            selected.forEach { uri ->
                runCatching {
                    ctx.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            uris = (uris + selected.map { it.toString() }).distinct()
        }
    }

    val panelGlass = GlassTheme.config(GlassSlot.Panel)
    val sheetShape = RoundedCornerShape(28.dp)
    val presets = remember { listOf(0 to "Off", 5 to "5s", 10 to "10s", 30 to "30s", 60 to "60s", 300 to "5m") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(sheetShape)
                    .liquidGlass(panelGlass, sheetShape)
                    .background(Color(0xE00F172A), sheetShape)
                    .border(1.dp, Color.White.copy(alpha = 0.22f), sheetShape)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {}
                    )
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFEC4899).copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, "Photos widget settings", tint = Color(0xFFF472B6), modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("Photos Widget Settings", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Slideshow, boot rotation & photo list", color = Color.White.copy(0.60f), fontSize = 11.5.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("photo_cfg_close")) {
                        Icon(Icons.Rounded.Close, "Close", tint = Color.White.copy(0.8f))
                    }
                }

                // Photos Strip + Zero-Permission Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uris.isEmpty()) "Using built-in gallery (${fallbackDrawables.size})" else "Selected Photos (${uris.size})",
                        color = Color.White.copy(0.85f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (uris.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    uris = emptyList()
                                    currentIndex = 0
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, "Clear photos", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                            Text("Clear", color = Color(0xFFF87171), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 74.dp, height = 86.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFEC4899).copy(alpha = 0.20f))
                            .border(1.dp, Color(0xFFF472B6).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .clickable {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .testTag("photo_cfg_add_photos"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.AddPhotoAlternate, "Add photos", tint = Color.White, modifier = Modifier.size(22.dp))
                            Text("Add", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (uris.isNotEmpty()) {
                        uris.forEach { uriStr ->
                            Box(
                                modifier = Modifier
                                    .size(width = 74.dp, height = 86.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, Color.White.copy(0.22f), RoundedCornerShape(14.dp))
                            ) {
                                AsyncImage(
                                    model = Uri.parse(uriStr),
                                    contentDescription = "Selected photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(0.68f))
                                        .clickable {
                                            uris = uris.filterNot { it == uriStr }
                                            if (uris.isEmpty()) currentIndex = 0
                                            else currentIndex %= uris.size
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, "Remove photo", tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    } else {
                        fallbackDrawables.take(6).forEach { resId ->
                            Image(
                                painter = painterResource(id = resId),
                                contentDescription = "Preset photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 74.dp, height = 86.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(0.8.dp, Color.White.copy(0.18f), RoundedCornerShape(14.dp))
                            )
                        }
                    }
                }

                // Interval in Seconds
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Timer, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                        Text("Auto-Change Interval (Seconds)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        val currentSec = intervalText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                        presets.forEach { (sec, label) ->
                            val selected = currentSec == sec
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(if (selected) Color(0xFF38BDF8).copy(0.32f) else Color.White.copy(0.08f))
                                    .border(1.dp, if (selected) Color(0xFF38BDF8) else Color.White.copy(0.16f), CircleShape)
                                    .clickable { intervalText = sec.toString() }
                                    .padding(horizontal = 13.dp, vertical = 8.dp)
                                    .testTag("photo_cfg_interval_$sec"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { raw -> intervalText = raw.filter { it.isDigit() }.take(5) },
                        label = { Text("Custom seconds (0 = Off)", fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color.White.copy(0.22f),
                            focusedLabelColor = Color(0xFF38BDF8),
                            unfocusedLabelColor = Color.White.copy(0.55f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("photo_cfg_interval_input")
                    )
                }

                // Change on Every Boot
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(0.07f))
                        .border(0.8.dp, Color.White.copy(0.14f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(20.dp))
                        Column {
                            Text("Change on every boot", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Automatically picks next photo after restart", color = Color.White.copy(0.58f), fontSize = 11.sp)
                        }
                    }
                    Switch(
                        checked = changeOnBoot,
                        onCheckedChange = { changeOnBoot = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF22C55E)),
                        modifier = Modifier.testTag("photo_cfg_boot_switch")
                    )
                }

                // Scale Mode (Crop vs Fit)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(true to "Fill & Crop", false to "Fit Whole").forEach { (isCrop, label) ->
                        val active = cropToFill == isCrop
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) Color(0xFFEC4899).copy(0.28f) else Color.White.copy(0.07f))
                                .border(1.dp, if (active) Color(0xFFF472B6) else Color.White.copy(0.15f), RoundedCornerShape(12.dp))
                                .clickable { cropToFill = isCrop }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Cancel", color = Color.White.copy(0.85f))
                    }
                    Button(
                        onClick = {
                            val sec = intervalText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                            PhotosWidgetConfigStore.save(
                                ctx,
                                PhotoWidgetConfig(
                                    instanceId = instanceId,
                                    uris = uris,
                                    intervalSeconds = sec,
                                    changeOnBoot = changeOnBoot,
                                    currentIndex = currentIndex,
                                    cropToFill = cropToFill,
                                    cornerRadiusDp = initial.cornerRadiusDp
                                )
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("photo_cfg_save")
                    ) {
                        Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
