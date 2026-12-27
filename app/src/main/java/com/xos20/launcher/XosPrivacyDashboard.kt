package com.xos20.launcher

import android.Manifest
import android.app.AppOpsManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPasteOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.adaptiveGlassAccent
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.adaptiveGlassRowBg
import com.xos20.launcher.liquidglass.adaptiveGlassSubInk
import com.xos20.launcher.liquidglass.isGlassSurfaceLight

data class PrivacyAuditItem(
    val id: String,
    val title: String,
    val granted: Boolean,
    val summary: String,
    val settingsIntent: Intent
)

object XosPrivacyAudit {
    fun hasUsageStats(ctx: Context): Boolean = runCatching {
        val aom = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            aom.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            aom.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun audit(ctx: Context): List<PrivacyAuditItem> {
        val pkgUri = Uri.parse("package:${ctx.packageName}")
        val notifOk = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        val overlayOk = Settings.canDrawOverlays(ctx)
        val usageOk = hasUsageStats(ctx)
        val camOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val contactsOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        val locOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val bioReady = BiometricManager.from(ctx).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS

        return listOf(
            PrivacyAuditItem("notif", "Notification Listener", notifOk, "Required for Shade, Badges & Dynamic Bar", Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)),
            PrivacyAuditItem("overlay", "Display Over Apps", overlayOk, "Used for Glow Lock & Dynamic Bar cutout", Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri)),
            PrivacyAuditItem("usage", "App Usage Access", usageOk, "Powers Recents usage sorting", Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)),
            PrivacyAuditItem("bio", "Biometric / Device Credential", bioReady, "App Lock & Lock Screen protection", Intent(Settings.ACTION_SECURITY_SETTINGS)),
            PrivacyAuditItem("camera", "Camera", camOk, "Flashlight hardware & QR shortcut", Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)),
            PrivacyAuditItem("mic", "Microphone", micOk, "Voice Recorder & Jarvis voice input", Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)),
            PrivacyAuditItem("contacts", "Contacts", contactsOk, "Dialer favorites & contact search", Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)),
            PrivacyAuditItem("location", "Approximate Location", locOk, "Local weather widget", Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri))
        )
    }

    fun clearClipboard(ctx: Context) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { cm.clearPrimaryClip() }
        } else {
            runCatching { cm.setPrimaryClip(ClipData.newPlainText("", "")) }
        }
    }
}

@Composable
fun PrivacyDashboardScreen(
    ui: Ui,
    onOpenAppLock: () -> Unit,
    onOpenHiddenApps: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val tick by rememberTick(2000)
    val audits = remember(tick) { XosPrivacyAudit.audit(ctx) }
    var clipClearedMsg by remember { mutableStateOf<String?>(null) }

    val glass = LiquidGlassManager.activeConfig
    val isLight = isGlassSurfaceLight(ui.isLightWallpaper, glass)
    val ink = adaptiveGlassInk(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val subInk = adaptiveGlassSubInk(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val accent = adaptiveGlassAccent(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)
    val rowBg = adaptiveGlassRowBg(ui.isLightWallpaper, glass, ui.cfg.textColorMode.v)

    val lockedCount = ui.cfg.lockedApps.v.split(",").count { it.isNotBlank() }
    val hiddenCount = ui.cfg.hiddenApps.v.split(",").count { it.isNotBlank() }

    PanelSurface(scrim = if (glass.dark) 0.42f else 0.18f, lightFrosted = isLight && !glass.dark, preserveTextColorMode = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(rowBg)
                        .clickable { onBack() }
                        .testTag("privacy_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ink, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("Privacy & Security Hub", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Live permissions, redaction, app lock & clipboard", color = subInk, fontSize = 12.sp)
                }
            }

            clipClearedMsg?.let {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.16f)).padding(10.dp)) {
                    Text(it, color = ink, fontSize = 12.5.sp)
                }
            }

            // Lock Redaction + Clipboard + Quick Vault links
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(Glass.Default, RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Shield, null, tint = accent, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Lock-Screen Notification Redaction", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Hide sensitive notification body when locked", color = subInk, fontSize = 11.5.sp)
                        }
                    }
                    Switch(
                        checked = ui.cfg.privacyLockRedaction.v,
                        onCheckedChange = { ui.cfg.privacyLockRedaction.set(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                        modifier = Modifier.testTag("privacy_redaction_switch")
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(rowBg)
                            .clickable { onOpenAppLock() }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(17.dp))
                        Text("App Lock ($lockedCount)", color = ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(rowBg)
                            .clickable { onOpenHiddenApps() }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, null, tint = accent, modifier = Modifier.size(17.dp))
                        Text("Hidden ($hiddenCount)", color = ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.20f))
                        .clickable {
                            XosPrivacyAudit.clearClipboard(ctx)
                            clipClearedMsg = "Clipboard cleared"
                        }
                        .testTag("privacy_clear_clipboard_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.ContentPasteOff, null, tint = ink, modifier = Modifier.size(17.dp))
                        Text("Clear System Clipboard", color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Text("System Permissions Audit", color = subInk, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(audits, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(Glass.Default, RoundedCornerShape(18.dp))
                            .clickable {
                                runCatching { ctx.startActivity(item.settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(item.title, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(item.summary, color = subInk, fontSize = 11.5.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (item.granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = if (item.granted) "Granted" else "Not granted",
                                tint = if (item.granted) Color(0xFF10B981) else Color(0xFFF59E0B),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                if (item.granted) "Granted" else "Open",
                                color = if (item.granted) Color(0xFF10B981) else accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
