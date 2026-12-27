package com.example.ui.joyconnect

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.share.JoyConnectService

@Composable
fun JoyConnectBottomSheet(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(1) } // 0: Nearby, 1: iPhone QR, 2: History

    val isSharing by JoyConnectService.isSharingActive.collectAsState()
    val serverUrl by JoyConnectService.serverUrl.collectAsState()
    val sessionToken by JoyConnectService.sessionToken.collectAsState()

    fun toggleServer() {
        val serviceIntent = Intent(context, JoyConnectService::class.java).apply {
            action = if (isSharing) JoyConnectService.ACTION_STOP else JoyConnectService.ACTION_START
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
            .background(Color(0xF0141824))
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = "Joy Connect", tint = Color.Black)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Joy Connect",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Fast Cross-Device Transfer",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp
                        )
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3-Mode Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0x33FFFFFF),
                contentColor = Color(0xFF00E5FF),
                modifier = Modifier.clip(RoundedCornerShape(16.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Nearby Share", fontSize = 12.sp) },
                    icon = { Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("iPhone QR", fontSize = 12.sp) },
                    icon = { Icon(Icons.Default.PhoneIphone, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("History", fontSize = 12.sp) },
                    icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            when (selectedTab) {
                0 -> {
                    // Mode 1: Send to nearby devices
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Discovering Nearby Android Devices...",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Make sure your device has Wi-Fi and Bluetooth turned on.",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, "Shared from Infinix XOS 2.0")
                                    type = "text/plain"
                                }
                                val shareIntent = Intent.createChooser(sendIntent, "Send via Joy Connect / Nearby")
                                shareIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                context.startActivity(shareIntent)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
                        ) {
                            Text("Open Share Sheet", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                1 -> {
                    // Mode 2: Connect with iPhone via QR
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Scan with iPhone Camera",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Opens Safari web portal. No iPhone app required!",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                        )

                        // QR Code Graphic Canvas
                        Box(
                            modifier = Modifier
                                .size(160.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val s = size.width
                                val step = s / 7f

                                // Standard QR corner squares
                                fun drawCorner(x: Float, y: Float) {
                                    drawRect(Color.Black, Offset(x, y), Size(step * 2.2f, step * 2.2f))
                                    drawRect(Color.White, Offset(x + step * 0.4f, y + step * 0.4f), Size(step * 1.4f, step * 1.4f))
                                    drawRect(Color.Black, Offset(x + step * 0.7f, y + step * 0.7f), Size(step * 0.8f, step * 0.8f))
                                }

                                drawCorner(0f, 0f)
                                drawCorner(s - step * 2.2f, 0f)
                                drawCorner(0f, s - step * 2.2f)

                                // Simulated QR data matrix
                                for (i in 1..5) {
                                    for (j in 1..5) {
                                        if ((i * 3 + j * 7) % 2 == 0) {
                                            drawRect(
                                                Color.Black,
                                                Offset(step * i + 4f, step * j + 4f),
                                                Size(step * 0.7f, step * 0.7f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (isSharing && sessionToken.isNotEmpty()) {
                            Text(
                                text = "One-Time Token: $sessionToken",
                                color = Color(0xFF00E5FF),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = serverUrl,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = { toggleServer() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSharing) Color(0xFFFF1744) else Color(0xFF00E5FF)
                            )
                        ) {
                            Text(
                                text = if (isSharing) "Stop Sharing Server" else "Start Sharing Server",
                                color = if (isSharing) Color.White else Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                2 -> {
                    // Mode 3: Transfer History
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Recent Transfers",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TransferHistoryItem("iPhone 15 Pro", "IMG_2026.HEIC", "4.2 MB", "Success")
                        TransferHistoryItem("MacBook Air", "Contract_Draft.pdf", "1.1 MB", "Success")
                        TransferHistoryItem("Nearby Galaxy", "Vacation_Video.mp4", "48 MB", "Success")
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferHistoryItem(device: String, name: String, size: String, status: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x22FFFFFF))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(text = "$device • $size", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
            }
            Text(text = status, color = Color(0xFF00E5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
