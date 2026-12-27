package com.example.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.LauncherPreferences
import com.example.ui.components.glass.LiquidGlassSurface
import kotlinx.coroutines.launch

@Composable
fun XOSSettingsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenFeatureCenter: () -> Unit = {},
    onOpenCapabilityCenter: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { LauncherPreferences(context) }

    val selectedWallpaper by prefs.selectedWallpaperFlow.collectAsState(initial = "wp_tanjiro_clean")
    val islandEnabled by prefs.dynamicIslandEnabledFlow.collectAsState(initial = true)
    val apiKey by prefs.folaxApiKeyFlow.collectAsState(initial = "")

    var inputApiKey by remember(apiKey) { mutableStateOf(apiKey) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0E14))
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "XOS 2.0 Settings",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Personalization, Wallpapers & Dynamic Island",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 1000+ Feature Center Banner
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenFeatureCenter() },
                cornerRadius = 22.dp,
                glassTint = Color(0x3500E5FF)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00E5FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(text = "Feature Center (1000+)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(text = "Explore & toggle all implemented features", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                        }
                    }
                    Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Wallpaper Overlay Bypass Section
            SettingsSectionHeader(title = "Wallpaper Overlay (Enterprise/Gov Bypass)", icon = Icons.Default.Wallpaper)
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                glassTint = Color(0x251F2433)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Overlay Wallpaper System",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Renders directly inside the launcher to bypass restricted or locked WallpaperService policies on enterprise or government devices.",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
                    )

                    WallpaperOptionItem(
                        title = "Tanjiro Kamado (Clean Anime Forest)",
                        sub = "Clean anime background, zero icons/widgets (Default)",
                        isSelected = selectedWallpaper == "wp_tanjiro_clean",
                        onClick = { scope.launch { prefs.setSelectedWallpaper("wp_tanjiro_clean") } }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    WallpaperOptionItem(
                        title = "Aurora Deep Nebula",
                        sub = "Futuristic deep violet and cyan glass aura",
                        isSelected = selectedWallpaper == "wp_aurora_nebula",
                        onClick = { scope.launch { prefs.setSelectedWallpaper("wp_aurora_nebula") } }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    WallpaperOptionItem(
                        title = "Mountain Sunset Glow",
                        sub = "Dramatic crimson mountain ridge",
                        isSelected = selectedWallpaper == "wp_mountain_sunset",
                        onClick = { scope.launch { prefs.setSelectedWallpaper("wp_mountain_sunset") } }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    WallpaperOptionItem(
                        title = "Bronze Flowing Ribbon",
                        sub = "Warm metallic architectural curves",
                        isSelected = selectedWallpaper == "wp_bronze_ribbon",
                        onClick = { scope.launch { prefs.setSelectedWallpaper("wp_bronze_ribbon") } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Dynamic Island & Dynamic Bubble Section
            SettingsSectionHeader(title = "Dynamic Island & Dynamic Bubble", icon = Icons.Default.Smartphone)
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                glassTint = Color(0x251F2433)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Dynamic Island Active", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = "Top-center live activity pill with spring morphing", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                        }
                        Switch(
                            checked = islandEnabled,
                            onCheckedChange = { scope.launch { prefs.setDynamicIslandEnabled(it) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00E5FF), checkedTrackColor = Color(0xFF0072FF))
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Includes detached auxiliary Dynamic Bubble that tracks concurrent background activities (FastCharge 60%, media playback visualizer).",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Icon Customization Section
            SettingsSectionHeader(title = "Icon Style & Shape", icon = Icons.Default.ColorLens)
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                glassTint = Color(0x251F2433)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "Icon Shape Language", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = "Currently set to Rounded Rectangle", color = Color(0xFF00E5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF00E5FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(
                        text = "Ready to load custom XOS icon packs in next update.",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // J.A.R.V.I.S. AI & Gemini API Key
            SettingsSectionHeader(title = "J.A.R.V.I.S. Tactical AI Assistant", icon = Icons.Default.Key)
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                glassTint = Color(0x251F2433)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "J.A.R.V.I.S. Neural Core (Gemini API)",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Unlocks advanced neural reasoning, live web intelligence, and tactical analysis in J.A.R.V.I.S.",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = inputApiKey,
                        onValueChange = { inputApiKey = it },
                        placeholder = { Text("Enter Gemini API key for J.A.R.V.I.S. Uplink", color = Color.White.copy(alpha = 0.4f)) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0x20FFFFFF),
                            unfocusedContainerColor = Color(0x10FFFFFF),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { scope.launch { prefs.setFolaxApiKey(inputApiKey) } },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Key", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Gestures & Panel Testing Entry Points
            SettingsSectionHeader(title = "Top-Corner Gestures & Panels", icon = Icons.Default.PhoneAndroid)
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                glassTint = Color(0x251F2433)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Edge-Drag Trigger Zones",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Swipe down in top 15%: Left half opens Notification Panel; Right half opens Liquid Glass Control Center.",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onBack() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x3500E5FF))
                        ) {
                            Text("Test on Home", color = Color(0xFF00E5FF), fontSize = 12.sp)
                        }
                        Button(
                            onClick = { onOpenFeatureCenter() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x35FFFFFF))
                        ) {
                            Text("Feature Center", color = Color.White, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { onOpenCapabilityCenter() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x3500E5FF))
                    ) {
                        Text("Open Capability Center & Self-Test", color = Color(0xFF00E5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Default Launcher Helper
            SettingsSectionHeader(title = "System Launcher Integration", icon = Icons.Default.Home)
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                glassTint = Color(0x251F2433)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "Set XOS 2.0 as Default Home", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(text = "Opens Android Home App Settings", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                            } catch (_: Exception) {}
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x33FFFFFF))
                    ) {
                        Text("Open Settings", color = Color.White, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

@Composable
private fun WallpaperOptionItem(
    title: String,
    sub: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) Color(0x3500E5FF) else Color(0x15FFFFFF))
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (isSelected) Color(0xFF00E5FF) else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = sub,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
