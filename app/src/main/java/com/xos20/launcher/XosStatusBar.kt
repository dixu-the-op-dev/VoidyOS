package com.xos20.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs

/**
 * Custom XOS-inspired Status Bar.
 * Features time, battery level & charging state, cellular/Wi-Fi telemetry, punch-hole awareness,
 * and live notification badge indicators.
 * Supports swiping left/right to open Control Center or Notification Shade.
 */
@Composable
fun XosStatusBar(
    ctx: Context,
    modifier: Modifier = Modifier,
    isDarkWallpaper: Boolean = true,
    hasDynamicIslandActive: Boolean = false,
    interactive: Boolean = true,
    onOpenNotifications: (() -> Unit)? = null,
    onOpenControlCenter: (() -> Unit)? = null
) {
    val now by rememberTick(15_000)
    val timeStr = remember(now) {
        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(now))
    }

    var batteryPct by remember { mutableIntStateOf(85) }
    var isCharging by remember { mutableStateOf(false) }

    DisposableEffect(ctx) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level != -1 && scale != -1) {
                    batteryPct = (level * 100 / scale.toFloat()).toInt()
                }
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                             status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ctx.registerReceiver(receiver, filter)
        onDispose { ctx.unregisterReceiver(receiver) }
    }

    // Event-driven Wi-Fi and Cellular Connectivity Status (zero per-second Binder IPC)
    val cm = remember { ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    var isWifi by remember { mutableStateOf(false) }
    var isCellular by remember { mutableStateOf(false) }

    DisposableEffect(cm) {
        fun updateCaps(caps: NetworkCapabilities?) {
            isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        }
        updateCaps(cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) })
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateCaps(cm?.getNetworkCapabilities(network))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                updateCaps(networkCapabilities)
            }

            override fun onLost(network: Network) {
                updateCaps(cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) })
            }
        }
        val registered = runCatching {
            cm?.registerDefaultNetworkCallback(callback)
            true
        }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching { cm?.unregisterNetworkCallback(callback) }
            }
        }
    }

    val textMode = com.xos20.launcher.liquidglass.LocalTextColorMode.current
    val contentColor = com.xos20.launcher.liquidglass.resolveAutoBlackWhiteInk(!isDarkWallpaper, textMode)
    val notifs by NotifStore.items.collectAsState()
    val islandScale by animateFloatAsState(
        targetValue = if (hasDynamicIslandActive) 0.94f else 1f,
        animationSpec = tween(260),
        label = "status_island_scale"
    )
    val dotAlpha by animateFloatAsState(
        targetValue = if (hasDynamicIslandActive) 0.45f else 1f,
        animationSpec = tween(260),
        label = "status_dot_alpha"
    )

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var startX by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableFloatStateOf(1080f) }
    val safeArea = rememberXosSafeArea()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(30.dp)
            .onGloballyPositioned { widthPx = it.size.width.toFloat() }
            .then(
                if (interactive) {
                    Modifier.pointerInput(interactive) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                startX = offset.x
                                dragX = 0f
                                dragY = 0f
                            },
                            onDragEnd = {
                                if (dragY > 20f) {
                                    if (startX < widthPx / 2f) {
                                        onOpenNotifications?.invoke()
                                    } else {
                                        onOpenControlCenter?.invoke()
                                    }
                                } else if (abs(dragX) > 40f) {
                                    if (dragX < 0) {
                                        onOpenControlCenter?.invoke()
                                    } else {
                                        onOpenNotifications?.invoke()
                                    }
                                }
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            dragX += dragAmount.x
                            dragY += dragAmount.y
                        }
                    }
                } else {
                    Modifier
                }
            )
            .padding(
                start = maxOf(22.dp, safeArea.startDp.dp + 12.dp),
                end = maxOf(22.dp, safeArea.endDp.dp + 12.dp)
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left side: Clock & Notification indicators
        Row(
            modifier = Modifier
                .graphicsLayer { scaleX = islandScale; scaleY = islandScale }
                .then(if (interactive) Modifier.clickable { onOpenNotifications?.invoke() } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = timeStr,
                color = contentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp
            )

            // Notification indicator dots / badges
            AnimatedVisibility(visible = notifs.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier.graphicsLayer { alpha = dotAlpha },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(minOf(3, notifs.size)) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(contentColor.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }

        // Center cutout margin (spacer to prevent overlapping punch-hole camera / Dynamic Bar)
        Spacer(Modifier.weight(1f))

        // Right side: Network telemetry, Wi-Fi, Signal & Battery
        Row(
            modifier = Modifier
                .graphicsLayer { scaleX = islandScale; scaleY = islandScale }
                .then(if (interactive) Modifier.clickable { onOpenControlCenter?.invoke() } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = isCellular, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    text = "5G",
                    color = contentColor.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Cellular signal
            Icon(
                Icons.Rounded.SignalCellularAlt,
                contentDescription = "Cellular Signal",
                tint = contentColor.copy(alpha = if (isCellular) 0.95f else 0.45f),
                modifier = Modifier.size(16.dp)
            )

            // Wi-Fi indicator
            AnimatedVisibility(visible = isWifi, enter = fadeIn(), exit = fadeOut()) {
                Icon(
                    Icons.Rounded.Wifi,
                    contentDescription = "Wi-Fi Connected",
                    tint = contentColor.copy(alpha = 0.95f),
                    modifier = Modifier.size(16.dp)
                )
            }

            // Battery Capsule
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "$batteryPct%",
                    color = contentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                // Custom Battery icon with fill level
                Box(
                    modifier = Modifier
                        .size(22.dp, 12.dp)
                        .clip(RoundedCornerShape(3.dp))
                ) {
                    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                        val strokeW = 1.dp.toPx()
                        drawRoundRect(
                            color = contentColor.copy(alpha = 0.8f),
                            size = Size(size.width - 2.5.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                            style = Stroke(width = strokeW)
                        )
                        // Battery tip
                        drawRoundRect(
                            color = contentColor.copy(alpha = 0.8f),
                            topLeft = Offset(size.width - 1.5.dp.toPx(), size.height * 0.28f),
                            size = Size(1.5.dp.toPx(), size.height * 0.44f),
                            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                        )
                        // Fill inside
                        val fillW = ((size.width - 4.dp.toPx()) * (batteryPct / 100f)).coerceIn(0f, size.width - 4.dp.toPx())
                        val fillColor = if (batteryPct <= 15) Color(0xFFFF5252) else if (isCharging) Color(0xFF00E676) else contentColor
                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                            size = Size(fillW, size.height - 3.dp.toPx()),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                        )
                    }
                }

                if (isCharging) {
                    Icon(
                        Icons.Rounded.Bolt,
                        contentDescription = "Charging",
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
