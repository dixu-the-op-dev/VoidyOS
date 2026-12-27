package com.xos20.launcher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.LiquidGlassCodec
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassRowBg
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import org.json.JSONArray
import org.json.JSONObject

object XosBackupRestore {
    const val MAGIC_SCHEMA = "XOS_BACKUP_V1"

    data class RestoreSummary(
        val success: Boolean,
        val message: String,
        val homeItemCount: Int = 0
    )

    fun exportAllJson(ctx: Context, cfg: Cfg, home: HomeState): String {
        home.save()
        val homeSp = ctx.getSharedPreferences("xos20_home", 0)
        val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        val autoStore = AutomationRuleStore(ctx.getSharedPreferences("xos_automation", Context.MODE_PRIVATE))

        val homeObj = JSONObject().apply {
            put("pages", home.pages)
            put("items", JSONArray(homeSp.getString("items", "[]")))
            put("dock", JSONArray(home.dock.toList()))
        }

        val cfgObj = JSONObject().apply {
            put("iconStyle", cfg.iconStyle.v)
            put("dockGlass", cfg.dockGlass.v)
            put("depth", cfg.depth.v)
            put("depthMode", cfg.depthMode.v)
            put("showHomeDepthClock", cfg.showHomeDepthClock.v)
            put("customGridCols", cfg.customGridCols.v)
            put("customGridRows", cfg.customGridRows.v)
            put("animSpeed", cfg.animSpeed.v)
            put("folderStyle", cfg.folderStyle.v)
            put("showIconLabels", cfg.showIconLabels.v)
            put("iconScale", cfg.iconScale.v.toDouble())
            put("iconCornerRadius", cfg.iconCornerRadius.v)
            put("homeIconSizeDp", cfg.homeIconSizeDp.v)
            put("folderIconSizeDp", cfg.folderIconSizeDp.v)
            put("drawerIconSizeDp", cfg.drawerIconSizeDp.v)
            put("dexIconSizeDp", cfg.dexIconSizeDp.v)
            put("gridGapDp", cfg.gridGapDp.v)
            put("labelFontSizeSp", cfg.labelFontSizeSp.v.toDouble())
            put("badgeColorMode", cfg.badgeColorMode.v)
            put("showHomeSearchPill", cfg.showHomeSearchPill.v)
            put("dockSlots", cfg.dockSlots.v)
            put("dockIconSizeDp", cfg.dockIconSizeDp.v)
            put("textColorMode", cfg.textColorMode.v)
            put("reduceTransparency", cfg.reduceTransparency.v)
            put("reduceMotion", cfg.reduceMotion.v)
            put("highContrast", cfg.highContrast.v)
            put("touchTargetBoost", cfg.touchTargetBoost.v)
            put("hapticStrength", cfg.hapticStrength.v)
            put("oneHandedMode", cfg.oneHandedMode.v)
            put("privacyLockRedaction", cfg.privacyLockRedaction.v)
            put("autoRotateWallHours", cfg.autoRotateWallHours.v)
            put("perfProfile", cfg.perfProfile.v)
            put("ccTiles", cfg.ccTiles.v)
        }

        val glassLookJson = LiquidGlassCodec.exportLookJson(
            slots = LiquidGlassManager.slotConfigs.toMap(),
            presetIndex = LiquidGlassManager.activePresetIndex,
            perfProfile = LiquidGlassManager.activePerfProfile,
            thinWhiteRim = glassSp.getBoolean("thin_white_rim", LiquidGlassManager.thinWhiteRimEnabled),
            reduceTransparency = LiquidGlassManager.reduceTransparency,
            increaseContrast = LiquidGlassManager.increaseContrast
        )

        return JSONObject().apply {
            put("schema", MAGIC_SCHEMA)
            put("exportedAtMs", System.currentTimeMillis())
            put("home", homeObj)
            put("cfg", cfgObj)
            put("glassLook", JSONObject(glassLookJson))
            put("automationRules", JSONArray(autoStore.exportJson()))
        }.toString(2)
    }

    fun importAllJson(ctx: Context, rawJson: String, cfg: Cfg, home: HomeState): RestoreSummary {
        return runCatching {
            val root = JSONObject(rawJson.trim())
            if (root.optString("schema") != MAGIC_SCHEMA) {
                return RestoreSummary(false, "Invalid backup format (missing $MAGIC_SCHEMA header)")
            }

            root.optJSONObject("cfg")?.let { c ->
                if (c.has("iconStyle")) cfg.iconStyle.set(c.optInt("iconStyle", 0).coerceIn(0, 2))
                if (c.has("dockGlass")) cfg.dockGlass.set(c.optInt("dockGlass", 0).coerceIn(0, 1))
                if (c.has("depth")) cfg.depth.set(c.optBoolean("depth", true))
                if (c.has("depthMode")) cfg.depthMode.set(c.optInt("depthMode", 0).coerceIn(0, 1))
                if (c.has("showHomeDepthClock")) cfg.showHomeDepthClock.set(c.optBoolean("showHomeDepthClock", false))
                if (c.has("customGridCols")) cfg.customGridCols.set(c.optInt("customGridCols", 0))
                if (c.has("customGridRows")) cfg.customGridRows.set(c.optInt("customGridRows", 6).coerceIn(5, 6))
                if (c.has("animSpeed")) cfg.animSpeed.set(c.optInt("animSpeed", 1).coerceIn(0, 2))
                if (c.has("folderStyle")) cfg.folderStyle.set(c.optInt("folderStyle", 0).coerceIn(0, 2))
                if (c.has("showIconLabels")) cfg.showIconLabels.set(c.optBoolean("showIconLabels", true))
                if (c.has("iconScale")) cfg.iconScale.set(c.optDouble("iconScale", 1.0).toFloat().coerceIn(0.8f, 1.25f))
                if (c.has("iconCornerRadius")) cfg.iconCornerRadius.set(c.optInt("iconCornerRadius", 26).coerceIn(8, 34))
                if (c.has("homeIconSizeDp")) cfg.homeIconSizeDp.set(c.optInt("homeIconSizeDp", 72).coerceIn(56, 84))
                if (c.has("folderIconSizeDp")) cfg.folderIconSizeDp.set(c.optInt("folderIconSizeDp", 56).coerceIn(44, 72))
                if (c.has("drawerIconSizeDp")) cfg.drawerIconSizeDp.set(c.optInt("drawerIconSizeDp", 60).coerceIn(48, 76))
                if (c.has("dexIconSizeDp")) cfg.dexIconSizeDp.set(c.optInt("dexIconSizeDp", 54).coerceIn(40, 72))
                if (c.has("gridGapDp")) cfg.gridGapDp.set(c.optInt("gridGapDp", 8).coerceIn(2, 20))
                if (c.has("labelFontSizeSp")) cfg.labelFontSizeSp.set(c.optDouble("labelFontSizeSp", 12.5).toFloat().coerceIn(10f, 16f))
                if (c.has("badgeColorMode")) cfg.badgeColorMode.set(c.optInt("badgeColorMode", 0).coerceIn(0, 3))
                if (c.has("showHomeSearchPill")) cfg.showHomeSearchPill.set(c.optBoolean("showHomeSearchPill", true))
                if (c.has("dockSlots")) cfg.dockSlots.set(c.optInt("dockSlots", 4).coerceIn(4, 5))
                if (c.has("dockIconSizeDp")) cfg.dockIconSizeDp.set(c.optInt("dockIconSizeDp", 72).coerceIn(52, 82))
                if (c.has("textColorMode")) cfg.textColorMode.set(c.optInt("textColorMode", 0).coerceIn(0, 2))
                if (c.has("reduceTransparency")) cfg.reduceTransparency.set(c.optBoolean("reduceTransparency", false))
                if (c.has("reduceMotion")) cfg.reduceMotion.set(c.optBoolean("reduceMotion", false))
                if (c.has("highContrast")) cfg.highContrast.set(c.optBoolean("highContrast", false))
                if (c.has("touchTargetBoost")) cfg.touchTargetBoost.set(c.optBoolean("touchTargetBoost", false))
                if (c.has("hapticStrength")) cfg.hapticStrength.set(c.optInt("hapticStrength", 1).coerceIn(0, 2))
                if (c.has("oneHandedMode")) cfg.oneHandedMode.set(c.optBoolean("oneHandedMode", false))
                if (c.has("privacyLockRedaction")) cfg.privacyLockRedaction.set(c.optBoolean("privacyLockRedaction", true))
                if (c.has("autoRotateWallHours")) cfg.autoRotateWallHours.set(c.optInt("autoRotateWallHours", 0))
                if (c.has("perfProfile")) cfg.perfProfile.set(c.optInt("perfProfile", 3).coerceIn(0, 3))
                if (c.has("ccTiles")) cfg.ccTiles.set(c.optString("ccTiles", ""))
            }

            var restoredItems = 0
            root.optJSONObject("home")?.let { h ->
                val itemsArr = h.optJSONArray("items")
                val dockArr = h.optJSONArray("dock")
                val homeSp = ctx.getSharedPreferences("xos20_home", 0)
                homeSp.edit().apply {
                    if (itemsArr != null) putString("items", itemsArr.toString())
                    if (dockArr != null) putString("dock", dockArr.toString())
                    putInt("pages", h.optInt("pages", home.pages).coerceIn(1, 8))
                    apply()
                }
                home.load()
                restoredItems = home.items.size
            }

            root.optJSONObject("glassLook")?.let { gObj ->
                LiquidGlassCodec.parseLookJson(gObj.toString())?.let { snap ->
                    val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
                    LiquidGlassManager.restoreSnapshot(snap, context = ctx, sp = glassSp)
                }
            }

            LiquidGlassManager.updateAccessibility(ctx, cfg.reduceTransparency.v, cfg.highContrast.v)
            LiquidTransformEngine.reducedMotion = cfg.reduceMotion.v

            root.optJSONArray("automationRules")?.let { arr ->
                AutomationRuleStore(ctx.getSharedPreferences("xos_automation", Context.MODE_PRIVATE))
                    .importJson(arr.toString())
            }

            RestoreSummary(true, "Restored backup ($restoredItems home items, glass & settings)", restoredItems)
        }.getOrElse {
            RestoreSummary(false, "Backup restore failed: ${it.message ?: "malformed JSON"}")
        }
    }
}

@Composable
fun BackupRestoreScreen(
    ui: Ui,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var previewJson by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf<String?>(null) }

    val exportDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            val data = XosBackupRestore.exportAllJson(ctx, ui.cfg, ui.st)
            previewJson = data
            runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(data.toByteArray(Charsets.UTF_8)) }
                statusText = "Exported backup to file"
            }.onFailure {
                statusText = "Write failed: ${it.message}"
            }
        }
    }

    val importDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                statusText = "Could not read selected file"
            } else {
                val res = XosBackupRestore.importAllJson(ctx, raw, ui.cfg, ui.st)
                previewJson = raw.take(600)
                statusText = res.message
            }
        }
    }

    val glass = LiquidGlassManager.activeConfig
    val isLight = isGlassSurfaceLight(ui.isLightWallpaper, glass)
    val ink = adaptiveGlassInk(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val subInk = adaptiveGlassSubInk(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val accent = adaptiveGlassAccent(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val rowBg = adaptiveGlassRowBg(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)

    PanelSurface(scrim = if (glass.dark) 0.42f else 0.18f, lightFrosted = isLight && !glass.dark, preserveTextColorMode = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(rowBg)
                        .clickable { onBack() }
                        .testTag("backup_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ink, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("Backup & Restore", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Home grid, dock, Liquid Glass & rules (${XosBackupRestore.MAGIC_SCHEMA})", color = subInk, fontSize = 12.sp)
                }
            }

            statusText?.let {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.16f)).padding(10.dp)) {
                    Text(it, color = ink, fontSize = 12.5.sp)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .inAppLiquidGlass(RoundedCornerShape(22.dp), tone = InAppGlassTone.Neutral, darkSurface = !ui.isLightWallpaper)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Backup, null, tint = accent, modifier = Modifier.size(18.dp))
                    Text("Export Configuration", color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("Saves ${ui.st.items.size} home items, ${ui.st.dock.size} dock apps, all 9 glass slots & automation rules.", color = subInk, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent)
                            .clickable { exportDoc.launch("xos20_backup.json") }
                            .testTag("backup_export_file_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Save to File", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(rowBg)
                            .clickable {
                                val data = XosBackupRestore.exportAllJson(ctx, ui.cfg, ui.st)
                                previewJson = data
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("VoidUI Backup", data))
                                statusText = "Copied JSON backup to clipboard"
                            }
                            .testTag("backup_copy_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Rounded.ContentCopy, null, tint = ink, modifier = Modifier.size(16.dp))
                            Text("Copy JSON", color = ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .inAppLiquidGlass(RoundedCornerShape(22.dp), tone = InAppGlassTone.Neutral, darkSurface = !ui.isLightWallpaper)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Restore, null, tint = accent, modifier = Modifier.size(18.dp))
                    Text("Restore Configuration", color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("Validates schema before replacing layout, dock, glass slots or preferences.", color = subInk, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .clickable { importDoc.launch(arrayOf("application/json", "text/*")) }
                            .testTag("backup_import_file_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.FileOpen, null, tint = ink, modifier = Modifier.size(16.dp))
                            Text("Import File", color = ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(rowBg)
                            .clickable {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                                val res = XosBackupRestore.importAllJson(ctx, clipText, ui.cfg, ui.st)
                                statusText = res.message
                            }
                            .testTag("backup_paste_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Restore Clipboard", color = ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (previewJson.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .inAppLiquidGlass(RoundedCornerShape(18.dp), tone = InAppGlassTone.Subtle, darkSurface = !ui.isLightWallpaper)
                        .padding(12.dp)
                ) {
                    Text("Snapshot Preview", color = subInk, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(previewJson.take(500), color = ink, fontSize = 11.sp)
                }
            }
        }
    }
}
