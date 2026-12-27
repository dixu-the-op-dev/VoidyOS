package com.example.ui.controlcenter

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.glass.LiquidGlassCard
import com.example.ui.components.glass.LiquidGlassTile
import com.example.ui.components.glass.LiquidGlassVerticalSlider

@Composable
fun LiquidGlassControlCenter(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {},
    onOpenJoyConnect: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val cameraManager = remember { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }

    var isWifiOn by remember { mutableStateOf(false) }
    var isDataOn by remember { mutableStateOf(true) }
    var isBtOn by remember { mutableStateOf(true) }
    var isAirplaneOn by remember { mutableStateOf(false) }
    var isFlashlightOn by remember { mutableStateOf(false) }
    var isDndOn by remember { mutableStateOf(false) }
    var isRotationLocked by remember { mutableStateOf(false) }
    var isDarkMode by remember { mutableStateOf(true) }

    var brightnessLevel by remember { mutableFloatStateOf(0.75f) }
    var volumeLevel by remember {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
        val currVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
        mutableFloatStateOf((currVol / maxVol).coerceIn(0f, 1f))
    }

    fun toggleFlashlight() {
        try {
            val cameraId = cameraManager.cameraIdList.firstOrNull()
            if (cameraId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                isFlashlightOn = !isFlashlightOn
                cameraManager.setTorchMode(cameraId, isFlashlightOn)
            }
        } catch (_: Exception) {}
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xD80B0E14))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Status Metrics & Edit/Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Airtel 5G • 0.03 KB/s",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                }
            }

            // Row 1: Wi-Fi and Cellular Data Capsules
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Wi-Fi Capsule
                LiquidGlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp)
                        .clickable {
                            isWifiOn = !isWifiOn
                            try {
                                context.startActivity(Intent(Settings.Panel.ACTION_WIFI).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                            } catch (_: Exception) {
                                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                            }
                        },
                    isActive = isWifiOn,
                    activeColor = Color(0xFF2979FF)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isWifiOn) Color.White.copy(alpha = 0.25f) else Color(0x30FFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.Wifi, contentDescription = "Wi-Fi", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Wi-Fi",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isWifiOn) "Home 5G" else "Off",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Cellular Data Capsule
                LiquidGlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp)
                        .clickable {
                            isDataOn = !isDataOn
                            try {
                                context.startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                            } catch (_: Exception) {}
                        },
                    isActive = isDataOn,
                    activeColor = Color(0xFFFF334B)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF334B)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.SwapVert, contentDescription = "Data", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Airtel",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "1.97 GB used",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Row 2: Media Player Card & Dual Vertical Sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Media Player Card
                LiquidGlassCard(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(180.dp),
                    cornerRadius = 28.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(imageVector = Icons.Default.MusicNote, contentDescription = "Music", tint = Color.White.copy(alpha = 0.6f))
                            Icon(imageVector = Icons.Default.GraphicEq, contentDescription = "AirPlay", tint = Color.White.copy(alpha = 0.6f))
                        }
                        Column {
                            Text(text = "Not Playing", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(text = "XOS Sound Studio", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.SkipPrevious, contentDescription = "Prev", tint = Color.White)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Play", tint = Color.White)
                            }
                            Icon(imageVector = Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White)
                        }
                    }
                }

                // Brightness Slider
                LiquidGlassVerticalSlider(
                    value = brightnessLevel,
                    onValueChange = { brightnessLevel = it },
                    icon = Icons.Outlined.BrightnessHigh,
                    contentDescription = "Brightness",
                    accentColor = Color.White
                )

                // Volume Slider
                LiquidGlassVerticalSlider(
                    value = volumeLevel,
                    onValueChange = {
                        volumeLevel = it
                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVol).toInt(), 0)
                    },
                    icon = Icons.Default.VolumeUp,
                    contentDescription = "Volume",
                    accentColor = Color.White
                )
            }

            // Row 3: Joy Connect Pill + Bluetooth + Airplane
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Joy Connect Capsule
                LiquidGlassCard(
                    modifier = Modifier
                        .weight(1.5f)
                        .height(64.dp)
                        .clickable { onOpenJoyConnect() },
                    cornerRadius = 24.dp,
                    isActive = true,
                    activeColor = Color(0x3500E5FF)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFF0072FF)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.WifiTethering, contentDescription = "Joy Connect", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Joy Connect",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Bluetooth
                LiquidGlassTile(
                    icon = Icons.Default.Bluetooth,
                    contentDescription = "Bluetooth",
                    isActive = isBtOn,
                    activeColor = Color.White,
                    activeIconColor = Color(0xFF2979FF),
                    modifier = Modifier
                        .size(64.dp)
                        .clickable {
                            isBtOn = !isBtOn
                            try { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) {}
                        }
                )

                // Airplane
                LiquidGlassTile(
                    icon = Icons.Default.AirplanemodeActive,
                    contentDescription = "Airplane",
                    isActive = isAirplaneOn,
                    activeColor = Color(0xFFFF9100),
                    activeIconColor = Color.White,
                    modifier = Modifier
                        .size(64.dp)
                        .clickable {
                            isAirplaneOn = !isAirplaneOn
                            try { context.startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) {}
                        }
                )
            }

            // Quick Action Circular Buttons Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    LiquidGlassTile(
                        icon = Icons.Default.FlashlightOn,
                        contentDescription = "Flashlight",
                        isActive = isFlashlightOn,
                        activeColor = Color.White,
                        activeIconColor = Color(0xFF1E212B),
                        modifier = Modifier.clickable { toggleFlashlight() }
                    )
                }
                item {
                    LiquidGlassTile(
                        icon = Icons.Default.Notifications,
                        contentDescription = "DND",
                        isActive = isDndOn,
                        activeColor = Color.White,
                        activeIconColor = Color(0xFF2979FF),
                        modifier = Modifier.clickable { isDndOn = !isDndOn }
                    )
                }
                item {
                    LiquidGlassTile(
                        icon = Icons.Default.LocationOn,
                        contentDescription = "Location",
                        isActive = true,
                        activeColor = Color.White,
                        activeIconColor = Color(0xFF2979FF),
                        modifier = Modifier.clickable {
                            try { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) {}
                        }
                    )
                }
                item {
                    LiquidGlassTile(
                        icon = Icons.Default.ScreenRotation,
                        contentDescription = "Rotation Lock",
                        isActive = isRotationLocked,
                        activeColor = Color.White,
                        activeIconColor = Color(0xFFFF1744),
                        modifier = Modifier.clickable { isRotationLocked = !isRotationLocked }
                    )
                }
                item {
                    LiquidGlassTile(
                        icon = Icons.Default.DarkMode,
                        contentDescription = "Dark Mode",
                        isActive = isDarkMode,
                        activeColor = Color.White,
                        activeIconColor = Color(0xFF1E212B),
                        modifier = Modifier.clickable { isDarkMode = !isDarkMode }
                    )
                }
                item {
                    LiquidGlassTile(
                        icon = Icons.Default.BatterySaver,
                        contentDescription = "Battery Saver",
                        isActive = false,
                        modifier = Modifier.clickable {
                            try { context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) {}
                        }
                    )
                }
                item {
                    LiquidGlassTile(
                        icon = Icons.Default.QrCodeScanner,
                        contentDescription = "QR Scanner",
                        isActive = false,
                        modifier = Modifier.clickable { onOpenJoyConnect() }
                    )
                }
                item {
                    LiquidGlassTile(
                        icon = Icons.Default.VolumeUp,
                        contentDescription = "Sound Profile",
                        isActive = true,
                        activeColor = Color.White,
                        activeIconColor = Color(0xFF2979FF),
                        modifier = Modifier.clickable {
                            val nextMode = when (audioManager.ringerMode) {
                                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                                else -> AudioManager.RINGER_MODE_NORMAL
                            }
                            audioManager.ringerMode = nextMode
                        }
                    )
                }
            }
        }
    }
}
