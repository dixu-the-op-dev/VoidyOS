package com.xos20.launcher.liquidglass

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xos20.launcher.WidgetAppearanceSpec
import com.xos20.launcher.WidgetCatalog
import com.xos20.launcher.WidgetInstanceStore
import com.xos20.launcher.WidgetMaterial
import com.xos20.launcher.XosGlassModalDialog
import com.xos20.launcher.interactiveRimGlow
import com.xos20.launcher.xosBouncyPress
import com.xos20.launcher.xosPixelSweep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val WIDGET_KIND_STUDIO_LIST: List<Pair<String, String>> = listOf(
    "ai" to "AI Suggestions (Default Glass)",
    "custom_6" to "Smart Stack Backing (Default Glass)",
    "sys_0" to "Batteries (Default Glass)",
    "weather_0" to "Weather",
    "cal_0" to "Calendar",
    "clock_0" to "Clock",
    "photo_0" to "Photos",
    "music_0" to "Music",
    "note_0" to "Notes",
    "note_1" to "Reminders",
    "custom_24" to "Maps",
    "custom_18" to "Stocks",
    "custom_13" to "Fitness",
    "sys_22" to "Screen Time",
    "custom_7" to "Shortcuts",
    "comm_0" to "Contacts",
    "custom_20" to "Compass",
    "custom_0" to "Search",
    "custom_15" to "Sleep",
    "custom_2" to "News",
    "music_4" to "Podcasts",
    "comm_3" to "Mail",
    "sys_15" to "Files",
    "custom_5" to "Journal"
)

private val WIDGET_COLOR_SWATCHES = listOf(
    0xFF1C1C1EL to "Charcoal",
    0xFF000000L to "True Black",
    0xFF007AFFL to "iOS Blue",
    0xFF6352C7L to "Pixel Iris",
    0xFF14532DL to "Forest",
    0xFF7C2D12L to "Ember",
    0xFF581C87L to "Violet",
    0xFFF8FAFC.toLong() to "Crisp Light"
)

@Composable
fun StudioWidgetsTab(
    onStatusToast: (String) -> Unit
) {
    val ctx = LocalContext.current
    val widgetVer = WidgetInstanceStore.version
    val savedInstances = remember(widgetVer) { WidgetInstanceStore.listSavedInstances(ctx) }
    var byInstance by remember { mutableStateOf(false) }
    var selectedKindId by remember { mutableStateOf(WIDGET_KIND_STUDIO_LIST.first().first) }
    var selectedInstanceId by remember(savedInstances) {
        mutableStateOf(savedInstances.firstOrNull()?.instanceId ?: "")
    }

    val currentSpec = remember(widgetVer, byInstance, selectedKindId, selectedInstanceId) {
        if (byInstance && selectedInstanceId.isNotBlank()) {
            val inst = WidgetInstanceStore.get(ctx, selectedInstanceId)
            val mat = inst.material ?: WidgetCatalog.defaultMaterialFor(selectedKindId)
            WidgetAppearanceSpec(
                material = mat,
                solidColorArgb = inst.solidColorArgb,
                gradientEndArgb = inst.gradientEndArgb,
                useGradient = inst.useGradient,
                cornerRadiusDp = inst.cornerRadiusDp,
                shadowDp = inst.shadowDp
            )
        } else {
            WidgetInstanceStore.getKindAppearance(ctx, selectedKindId) ?: WidgetAppearanceSpec(
                material = WidgetInstanceStore.getKindMaterial(ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE), selectedKindId)
                    ?: WidgetCatalog.defaultMaterialFor(selectedKindId)
            )
        }
    }

    fun updateCurrentSpec(updated: WidgetAppearanceSpec) {
        if (byInstance && selectedInstanceId.isNotBlank()) {
            val inst = WidgetInstanceStore.get(ctx, selectedInstanceId)
            val sp = ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE)
            WidgetInstanceStore.save(
                sp,
                inst.copy(
                    material = updated.material,
                    solidColorArgb = updated.solidColorArgb,
                    gradientEndArgb = updated.gradientEndArgb,
                    useGradient = updated.useGradient,
                    cornerRadiusDp = updated.cornerRadiusDp,
                    shadowDp = updated.shadowDp
                )
            )
        } else {
            WidgetInstanceStore.setKindAppearance(ctx, selectedKindId, updated)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Widget Surface Customizer", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        Text(
            "All widgets default to Solid except AI Suggestions, Smart Stack backing, and Batteries. Customize per kind or placed instance.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 11.sp
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "By Widget Kind", true to "By Instance (${savedInstances.size})").forEach { (instMode, lbl) ->
                val sel = byInstance == instMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) Color(0xFF007AFF) else Color.White.copy(0.08f))
                        .border(1.dp, if (sel) Color(0xFF93C5FD) else Color.White.copy(0.14f), RoundedCornerShape(10.dp))
                        .clickable { byInstance = instMode }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, color = Color.White, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        if (!byInstance) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WIDGET_KIND_STUDIO_LIST.forEach { (id, label) ->
                    val sel = id == selectedKindId
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) Color(0xFF6352C7) else Color.White.copy(0.08f))
                            .border(1.dp, if (sel) Color(0xFF007AFF) else Color.White.copy(0.14f), CircleShape)
                            .clickable { selectedKindId = id }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        } else if (savedInstances.isEmpty()) {
            Text(
                "No placed widget instances have custom settings yet. Edit any widget on your Home Screen or switch to By Widget Kind.",
                color = Color.White.copy(0.62f),
                fontSize = 11.5.sp,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedInstances.forEach { inst ->
                    val sel = inst.instanceId == selectedInstanceId
                    val title = inst.customTitle.ifBlank { inst.instanceId }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) Color(0xFF6352C7) else Color.White.copy(0.08f))
                            .clickable { selectedInstanceId = inst.instanceId }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(title, color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        }

        // 4 Widget Material Modes (Solid, Liquid Glass, Translucent, Automatic)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetMaterial.entries.chunked(2).forEach { rowMats ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowMats.forEach { mat ->
                        val active = currentSpec.material == mat
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) Color(0xFF007AFF).copy(0.32f) else Color.White.copy(0.08f))
                                .border(1.dp, if (active) Color(0xFF007AFF) else Color.White.copy(0.14f), RoundedCornerShape(12.dp))
                                .clickable { updateCurrentSpec(currentSpec.copy(material = mat)) }
                                .padding(vertical = 9.dp)
                                .testTag("widget_material_${mat.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                mat.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (currentSpec.material == WidgetMaterial.SOLID) {
            StudioSwitchRow(
                title = "Use Vertical Gradient",
                subtitle = "Blend top solid tint into bottom gradient color",
                checked = currentSpec.useGradient,
                onCheckedChange = { updateCurrentSpec(currentSpec.copy(useGradient = it)) }
            )
            Text("Solid / Primary Color", color = Color.White.copy(0.78f), fontSize = 11.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WIDGET_COLOR_SWATCHES.forEach { (hex, _) ->
                    val col = Color(hex.toInt())
                    val sel = currentSpec.solidColorArgb == hex
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(if (sel) 2.5.dp else 1.dp, if (sel) Color(0xFF007AFF) else Color.White.copy(0.45f), CircleShape)
                            .clickable { updateCurrentSpec(currentSpec.copy(solidColorArgb = hex)) }
                    )
                }
            }
            if (currentSpec.useGradient) {
                Text("Gradient End Color", color = Color.White.copy(0.78f), fontSize = 11.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WIDGET_COLOR_SWATCHES.forEach { (hex, _) ->
                        val col = Color(hex.toInt())
                        val sel = currentSpec.gradientEndArgb == hex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(if (sel) 2.5.dp else 1.dp, if (sel) Color(0xFF007AFF) else Color.White.copy(0.45f), CircleShape)
                                .clickable { updateCurrentSpec(currentSpec.copy(gradientEndArgb = hex)) }
                        )
                    }
                }
            }
        }

        NumericParamSlider(
            label = if (currentSpec.cornerRadiusDp < 0f) "Widget Corner Radius (Auto)" else "Widget Corner Radius",
            value = if (currentSpec.cornerRadiusDp < 0f) 24f else currentSpec.cornerRadiusDp,
            range = 0f..40f,
            unit = "dp",
            decimals = 0
        ) {
            updateCurrentSpec(currentSpec.copy(cornerRadiusDp = it))
        }
        NumericParamSlider(
            label = if (currentSpec.shadowDp < 0f) "Widget Shadow (Auto)" else "Widget Shadow",
            value = if (currentSpec.shadowDp < 0f) 8f else currentSpec.shadowDp,
            range = 0f..24f,
            unit = "dp",
            decimals = 0
        ) {
            updateCurrentSpec(currentSpec.copy(shadowDp = it))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = {
                if (!byInstance) {
                    WidgetInstanceStore.setKindAppearance(ctx, selectedKindId, null)
                } else if (selectedInstanceId.isNotBlank()) {
                    val inst = WidgetInstanceStore.get(ctx, selectedInstanceId)
                    WidgetInstanceStore.save(
                        ctx.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE),
                        inst.copy(material = null, solidColorArgb = 0L, gradientEndArgb = 0L, useGradient = true, cornerRadiusDp = -1f, shadowDp = -1f)
                    )
                }
                onStatusToast("Widget style reset to factory default")
            }) {
                Text("Reset Widget Style", color = Color(0xFF007AFF), fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun StudioPresetsTab(
    draftSlots: Map<GlassSlot, LiquidGlassConfig>,
    selectedSlot: GlassSlot,
    selectedPresetIndex: Int,
    onSelectBuiltInPreset: (Int) -> Unit,
    onLoadLookSnapshot: (GlassLookSnapshot) -> Unit,
    onLoadCustomPresetConfig: (LiquidGlassConfig) -> Unit,
    onStatusToast: (String) -> Unit
) {
    val ctx = LocalContext.current
    val customPresets = LiquidGlassManager.customPresets
    var newPresetName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<CustomGlassPreset?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var pasteCodeInput by remember { mutableStateOf("") }

    val currentSnap = remember(draftSlots, selectedSlot, selectedPresetIndex) {
        GlassLookSnapshot(
            slots = draftSlots,
            activeConfig = draftSlots[selectedSlot] ?: LiquidGlassPresets.xosAdaptive,
            presetIndex = selectedPresetIndex,
            perfProfile = LiquidGlassManager.activePerfProfile,
            thinWhiteRim = LiquidGlassManager.thinWhiteRimEnabled,
            reduceTransparency = LiquidGlassManager.reduceTransparency,
            increaseContrast = LiquidGlassManager.increaseContrast
        )
    }

    val exportSafLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                val json = LiquidGlassCodec.exportLookJson(
                    slots = draftSlots,
                    presetIndex = selectedPresetIndex,
                    perfProfile = LiquidGlassManager.activePerfProfile,
                    thinWhiteRim = LiquidGlassManager.thinWhiteRimEnabled,
                    reduceTransparency = LiquidGlassManager.reduceTransparency,
                    increaseContrast = LiquidGlassManager.increaseContrast
                )
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                onStatusToast("Exported Liquid Glass look JSON")
            }.onFailure { onStatusToast("Export failed: ${it.message}") }
        }
    }

    val importSafLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val parsed = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { LiquidGlassCodec.parseLookCode(it) }
            if (parsed != null) {
                onLoadLookSnapshot(parsed)
                onStatusToast("Imported look into Studio draft")
            } else {
                onStatusToast("Invalid Liquid Glass JSON file")
            }
        }
    }

    val scope = rememberCoroutineScope()
    var presetImgBusy by remember { mutableStateOf(false) }
    val presetImageToGlassLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            presetImgBusy = true
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= 28) {
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, _, _ ->
                                dec.isMutableRequired = true
                            }
                        } else {
                            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        }
                    }.getOrNull()
                }
                val base = draftSlots[selectedSlot] ?: LiquidGlassPresets.iosOriginal
                val res = ImageToLiquidGlassEngine.replicateWithAiOrBitmap(ctx, bmp, base)
                val updatedMap = draftSlots.toMutableMap()
                GlassSlot.entries.forEach { slot ->
                    if (slot != GlassSlot.DynamicBar) {
                        updatedMap[slot] = slot.defaultConfig(res.config)
                    }
                }
                onLoadLookSnapshot(currentSnap.copy(slots = updatedMap, activeConfig = res.config))
                presetImgBusy = false
                onStatusToast("${res.detectedMode} replicated (${res.summary})")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .xosBouncyPress()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF007AFF).copy(alpha = 0.22f))
                .border(1.dp, Color(0xFF007AFF).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .interactiveRimGlow(RoundedCornerShape(14.dp), glowColor = Color(0xFF007AFF), baseRimAlpha = 0.45f)
                .clickable(enabled = !presetImgBusy) {
                    presetImageToGlassLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("studio_presets_image_to_lg_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AutoFixHigh, null, tint = Color(0xFF007AFF), modifier = Modifier.size(20.dp))
                Column {
                    Text("AI Image -> Liquid Glass", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Text("Upload any screenshot to replicate its exact glass look", color = Color.White.copy(0.70f), fontSize = 10.5.sp)
                }
            }
            Text(if (presetImgBusy) "..." else "Pick Image", color = Color(0xFF007AFF), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }

        Text("Built-in Material Presets (${LiquidGlassPresets.all.size})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        LiquidGlassPresets.all.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (name, _) ->
                    val idx = LiquidGlassPresets.all.indexOfFirst { it.first == name }
                    val sel = idx == selectedPresetIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) Color(0xFF007AFF).copy(0.30f) else Color.White.copy(0.07f))
                            .border(1.dp, if (sel) Color(0xFF007AFF) else Color.White.copy(0.14f), RoundedCornerShape(12.dp))
                            .clickable { onSelectBuiltInPreset(idx) }
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Text(
                            if (idx == LiquidGlassPresets.DEFAULT_PRESET_INDEX) "$name (Default)" else name,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

        Text("My Custom Presets", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newPresetName,
                onValueChange = { newPresetName = it },
                placeholder = { Text("Preset name...", color = Color.White.copy(0.45f), fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF007AFF),
                    unfocusedBorderColor = Color.White.copy(0.20f)
                )
            )
            Button(
                onClick = {
                    val cfg = draftSlots[selectedSlot] ?: LiquidGlassPresets.xosAdaptive
                    val saved = LiquidGlassManager.saveCustomPreset(ctx, newPresetName, cfg)
                    newPresetName = ""
                    onStatusToast("Saved preset \"${saved.name}\"")
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF)),
                modifier = Modifier.testTag("studio_save_preset_btn")
            ) {
                Text("Save", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        customPresets.forEach { preset ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(0.07f))
                    .border(1.dp, Color.White.copy(0.14f), RoundedCornerShape(12.dp))
                    .clickable {
                        onLoadCustomPresetConfig(preset.config)
                        onStatusToast("Loaded \"${preset.name}\"")
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(preset.name, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Blur ${preset.config.blurDp.roundToInt()}dp • Ref ${preset.config.strengthDp.roundToInt()}dp", color = Color.White.copy(0.55f), fontSize = 10.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = {
                        LiquidGlassManager.duplicateCustomPreset(ctx, preset.id)
                        onStatusToast("Duplicated preset")
                    }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.ContentCopy, "Duplicate", tint = Color.White.copy(0.8f), modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = {
                        renameTarget = preset
                        renameDraft = preset.name
                    }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Edit, "Rename", tint = Color(0xFF007AFF), modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = {
                        LiquidGlassManager.deleteCustomPreset(ctx, preset.id)
                        onStatusToast("Deleted preset")
                    }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Delete, "Delete", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

        Text("Share, Export & Import Look", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val json = LiquidGlassCodec.exportLookJson(
                        slots = draftSlots,
                        presetIndex = selectedPresetIndex,
                        perfProfile = LiquidGlassManager.activePerfProfile,
                        thinWhiteRim = LiquidGlassManager.thinWhiteRimEnabled,
                        reduceTransparency = LiquidGlassManager.reduceTransparency,
                        increaseContrast = LiquidGlassManager.increaseContrast
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "VoidUI Liquid Glass Look")
                        putExtra(Intent.EXTRA_TEXT, json)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    ctx.startActivity(Intent.createChooser(shareIntent, "Share Glass Look"))
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Share, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Share", color = Color.White, fontSize = 11.5.sp)
            }
            OutlinedButton(
                onClick = { exportSafLauncher.launch("xos_liquid_glass_look.json") },
                modifier = Modifier.weight(1f)
            ) {
                Text("Save File", color = Color.White, fontSize = 11.5.sp)
            }
            OutlinedButton(
                onClick = { importSafLauncher.launch(arrayOf("application/json", "text/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Import", color = Color(0xFF007AFF), fontSize = 11.5.sp)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = pasteCodeInput,
                onValueChange = { pasteCodeInput = it },
                placeholder = { Text("Paste XOSLG2:... code or JSON", color = Color.White.copy(0.45f), fontSize = 11.5.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF007AFF),
                    unfocusedBorderColor = Color.White.copy(0.18f)
                )
            )
            TextButton(onClick = {
                val code = LiquidGlassCodec.exportLookCode(currentSnap)
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("VoidUI Glass Look Code", code))
                pasteCodeInput = code
                onStatusToast("Look code copied to clipboard")
            }) {
                Text("Copy", color = Color(0xFF007AFF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = {
                val parsed = LiquidGlassCodec.parseLookCode(pasteCodeInput)
                if (parsed != null) {
                    onLoadLookSnapshot(parsed)
                    onStatusToast("Loaded look from code")
                } else {
                    onStatusToast("Invalid look code or JSON")
                }
            }) {
                Text("Load", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    renameTarget?.let { target ->
        XosGlassModalDialog(
            onDismiss = { renameTarget = null },
            accentColor = Color(0xFF007AFF)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Rename Preset", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF007AFF),
                        unfocusedBorderColor = Color.White.copy(0.24f)
                    )
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = Color.White.copy(0.7f)) }
                    Button(onClick = {
                        LiquidGlassManager.renameCustomPreset(ctx, target.id, renameDraft)
                        renameTarget = null
                    }) { Text("Save") }
                }
            }
        }
    }
}

@Composable
fun StudioCheckTab(
    selectedSlot: GlassSlot,
    draftSlots: Map<GlassSlot, LiquidGlassConfig>,
    previewBackdropBitmap: Bitmap?,
    previewBackdropLuminance: Float,
    profile: Int,
    onSelectProfile: (Int) -> Unit,
    onUpdateSlotConfig: (GlassSlot, LiquidGlassConfig) -> Unit,
    onStatusToast: (String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val perf = LiquidGlassPerformance.snapshot(profile)
    val reports = remember(draftSlots, previewBackdropLuminance) {
        GlassSlot.entries.map { slot ->
            val cfg = draftSlots[slot] ?: slot.defaultConfig()
            LiquidGlassSmartHelpers.evaluateContrast(slot, cfg, previewBackdropLuminance)
        }
    }
    var jarvisPrompt by remember { mutableStateOf("") }
    var jarvisGenerating by remember { mutableStateOf(false) }
    var refBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var refResult by remember { mutableStateOf<ImageGlassAnalysisResult?>(null) }
    var refAnalyzing by remember { mutableStateOf(false) }

    val imageReplicatorLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            refAnalyzing = true
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= 28) {
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, _, _ ->
                                dec.isMutableRequired = true
                            }
                        } else {
                            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        }
                    }.getOrNull()
                }
                refBitmap = bmp
                val base = draftSlots[selectedSlot] ?: LiquidGlassPresets.iosOriginal
                val res = ImageToLiquidGlassEngine.replicateWithAiOrBitmap(ctx, bmp, base)
                refResult = res
                refAnalyzing = false
                onUpdateSlotConfig(selectedSlot, res.config)
                onStatusToast("Matched ${res.detectedMode} into ${selectedSlot.label}")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 0. AI Image -> Liquid Glass Replicator
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF007AFF).copy(alpha = 0.16f))
                .border(1.dp, Color(0xFF007AFF).copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .interactiveRimGlow(RoundedCornerShape(16.dp), glowColor = Color(0xFF007AFF), baseRimAlpha = 0.45f)
                .xosPixelSweep(triggerKey = refResult, accentColor = Color(0xFF007AFF))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.AutoFixHigh, null, tint = Color(0xFF007AFF), modifier = Modifier.size(20.dp))
                    Column {
                        Text("AI Image -> Liquid Glass Generator", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Replicate optical blur, frost, rim & tint from any photo", color = Color.White.copy(0.68f), fontSize = 10.5.sp)
                    }
                }
                Button(
                    enabled = !refAnalyzing,
                    onClick = {
                        imageReplicatorLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.xosBouncyPress().testTag("studio_image_to_lg_btn")
                ) {
                    Text(if (refAnalyzing) "Scanning..." else "Upload Image", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            refResult?.let { res ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.34f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    refBitmap?.takeIf { !it.isRecycled }?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Reference glass image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, Color.White.copy(0.35f), RoundedCornerShape(10.dp))
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(res.config.tint.copy(alpha = 1f))
                                    .border(0.7.dp, Color.White, CircleShape)
                            )
                            Text(res.detectedMode, color = Color(0xFF93C5FD), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(res.summary, color = Color.White.copy(0.82f), fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (res.usedCloudVision) "Gemini Vision + Optical DNA (${(res.confidenceScore * 100).roundToInt()}%)" else "On-device Optical DNA (${res.extractedPaletteHex})",
                            color = Color(0xFF34D399),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onUpdateSlotConfig(selectedSlot, res.config)
                            onStatusToast("Applied replicated glass to ${selectedSlot.label}")
                        },
                        modifier = Modifier.weight(1f).xosBouncyPress(),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text("Apply Slot", color = Color(0xFF93C5FD), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            GlassSlot.entries.forEach { slot ->
                                if (slot != GlassSlot.DynamicBar) {
                                    onUpdateSlotConfig(slot, slot.defaultConfig(res.config))
                                }
                            }
                            onStatusToast("Replicated across all glass surfaces (tap Apply All to save)")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF)),
                        modifier = Modifier.weight(1f).xosBouncyPress().testTag("studio_image_to_lg_apply_all"),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text("Match All", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val saved = LiquidGlassManager.saveCustomPreset(ctx, "AI ${res.detectedMode.take(15)}", res.config)
                            onStatusToast("Saved \"${saved.name}\"")
                        },
                        modifier = Modifier.weight(1f).xosBouncyPress(),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text("Save Preset", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 1. Match Wallpaper
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF007AFF).copy(alpha = 0.18f))
                .border(1.dp, Color(0xFF007AFF).copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .clickable {
                    val cur = draftSlots[selectedSlot] ?: selectedSlot.defaultConfig()
                    val matched = LiquidGlassSmartHelpers.deriveFromWallpaper(previewBackdropBitmap, cur)
                    onUpdateSlotConfig(selectedSlot, matched)
                    onStatusToast("Matched ${selectedSlot.label} tint & saturation to wallpaper")
                }
                .padding(12.dp)
                .testTag("studio_match_wallpaper_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Palette, null, tint = Color(0xFF007AFF), modifier = Modifier.size(22.dp))
                Column {
                    Text("Match Wallpaper", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Extract wallpaper palette & luminance into ${selectedSlot.label}", color = Color.White.copy(0.68f), fontSize = 11.sp)
                }
            }
            Text("Match", color = Color(0xFF007AFF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        // 2. Jarvis Look
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(0.06f))
                .border(1.dp, Color.White.copy(0.14f), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF6352C7), modifier = Modifier.size(18.dp))
                Text("Jarvis Look", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = jarvisPrompt,
                    onValueChange = { jarvisPrompt = it },
                    placeholder = { Text("e.g. frosted arc-reactor cyan night glass", color = Color.White.copy(0.45f), fontSize = 11.5.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF6352C7),
                        unfocusedBorderColor = Color.White.copy(0.18f)
                    )
                )
                Button(
                    enabled = jarvisPrompt.isNotBlank() && !jarvisGenerating,
                    onClick = {
                        jarvisGenerating = true
                        scope.launch {
                            val base = draftSlots[selectedSlot] ?: selectedSlot.defaultConfig()
                            val store = com.xos20.launcher.jarvis.JarvisSecurityStore(ctx)
                            val key = store.current.groqApiKey
                            var aiParsed: LiquidGlassConfig? = null
                            if (key.isNotBlank()) {
                                val repo = com.xos20.launcher.jarvis.ModelRepository(ctx)
                                val router = com.xos20.launcher.jarvis.ModelRouter(repo)
                                val sys = org.json.JSONObject()
                                    .put("role", "system")
                                    .put("content", "Return ONLY compact JSON with keys blurDp, bevelDp, strengthDp, chroma, saturation, rimAlpha, rimDp, specAlpha, opacity, tintArgb, dark for a Jetpack Compose Liquid Glass look.")
                                val usr = org.json.JSONObject()
                                    .put("role", "user")
                                    .put("content", "Style: $jarvisPrompt (slot=${selectedSlot.label}, darkBackdrop=${previewBackdropLuminance < 0.4f})")
                                val sb = StringBuilder()
                                runCatching {
                                    router.streamWithFallback(
                                        apiKey = key,
                                        role = com.xos20.launcher.jarvis.GroqRole.FAST,
                                        messages = org.json.JSONArray().put(sys).put(usr),
                                        tools = null,
                                        temperature = 0.3,
                                        maxTokens = 260
                                    ).collect { ev ->
                                        if (ev is com.xos20.launcher.jarvis.RouterChatEvent.Token) sb.append(ev.delta)
                                    }
                                    aiParsed = LiquidGlassSmartHelpers.tryParseJsonFromAi(sb.toString(), base)
                                }
                            }
                            val resolved = aiParsed ?: LiquidGlassSmartHelpers.parsePromptToConfig(jarvisPrompt, base)
                            onUpdateSlotConfig(selectedSlot, resolved)
                            jarvisGenerating = false
                            onStatusToast(
                                if (aiParsed != null) "Jarvis AI styled ${selectedSlot.label}" else "Jarvis styled ${selectedSlot.label}"
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6352C7)),
                    modifier = Modifier.testTag("studio_jarvis_look_btn")
                ) {
                    Text(if (jarvisGenerating) "..." else "Create", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 3. Contrast Check (WCAG >= 4.5:1)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(0.06f))
                .border(1.dp, Color.White.copy(0.14f), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Contrast Check (WCAG AA >= 4.5:1)", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                val failing = reports.filter { !it.passesAa && it.slot != GlassSlot.DynamicBar }
                if (failing.isNotEmpty()) {
                    Text(
                        "Auto-fix (${failing.size})",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFFBBF24))
                            .clickable {
                                failing.forEach { rep ->
                                    val cur = draftSlots[rep.slot] ?: rep.slot.defaultConfig()
                                    onUpdateSlotConfig(rep.slot, LiquidGlassSmartHelpers.autoFixForContrast(cur, rep.backdropLuminance))
                                }
                                onStatusToast("Fixed ${failing.size} low-contrast glass slots")
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("studio_contrast_autofix_btn")
                    )
                }
            }
            reports.forEach { rep ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(rep.slot.label, color = Color.White.copy(0.85f), fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                    Text(
                        String.format(java.util.Locale.US, "%.1f:1", rep.contrastRatio),
                        color = if (rep.passesAa) Color(0xFF34D399) else Color(0xFFFBBF24),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    if (rep.passesAa) {
                        Text("AA Pass", color = Color(0xFF34D399), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(
                            "Fix",
                            color = Color(0xFF007AFF),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                val cur = draftSlots[rep.slot] ?: rep.slot.defaultConfig()
                                onUpdateSlotConfig(rep.slot, LiquidGlassSmartHelpers.autoFixForContrast(cur, rep.backdropLuminance))
                            }
                        )
                    }
                }
            }
        }

        // 4. Performance Meter
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(0.06f))
                .border(1.dp, Color.White.copy(0.14f), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Performance Meter", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Optimize for Device",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF007AFF))
                        .clickable {
                            val chosen = LiquidGlassPerformance.optimizeForDevice(ctx)
                            onSelectProfile(chosen)
                            onStatusToast("Optimized glass profile for this device")
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("studio_optimize_device_btn")
                )
            }
            Text("Route: ${perf.activeRoute}", color = Color(0xFF93C5FD), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Measured: ${perf.measuredFps} fps (${String.format(java.util.Locale.US, "%.1f", perf.avgFrameMs)} ms) • Active lenses: ${perf.activeLensCount}/${perf.maxLensCap}",
                color = Color.White.copy(0.75f),
                fontSize = 11.sp
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Ultra", "Balanced", "Lite", "Adaptive").forEachIndexed { idx, lbl ->
                    val sel = profile == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) Color(0xFF007AFF) else Color.White.copy(0.08f))
                            .clickable { onSelectProfile(idx) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = Color.White, fontSize = 10.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}
