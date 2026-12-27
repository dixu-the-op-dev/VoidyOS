package com.example.ui.home

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.LauncherAppInfo
import com.example.ui.components.SquircleShape

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    apps: List<LauncherAppInfo>,
    onAppClick: (LauncherAppInfo) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenClock: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenFolax: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEditMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 3 })
    var contextMenuApp by remember { mutableStateOf<LauncherAppInfo?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }

    fun toggleTorch() {
        try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull() ?: return
            val nextState = !isTorchOn
            cameraManager.setTorchMode(cameraId, nextState)
            isTorchOn = nextState
        } catch (_: Exception) {
            isTorchOn = !isTorchOn
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Horizontal Multi-Page Pager (3 pages)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (page) {
                        0 -> {
                            // Page 1 (Section 3 Reference Geometry)
                            // Row 1: [Light widget 2x2][AI Suggestions folder-widget 2x2]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                XosLightWidget(
                                    isTorchOn = isTorchOn,
                                    onToggleTorch = { toggleTorch() }
                                )
                                XosAiSuggestionsFolderWidget(
                                    apps = apps,
                                    onAppClick = onAppClick
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Search Pill
                            SearchPill(
                                onClick = onOpenSearch,
                                onMic = onOpenFolax,
                                onLens = onOpenSearch,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Grid of primary installed apps in squircle
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(apps.take(8), key = { it.packageName + it.activityName }) { app ->
                                    HomeIcon(
                                        app = app,
                                        onClick = { onAppClick(app) },
                                        onLongClick = { contextMenuApp = app }
                                    )
                                }
                            }
                        }
                        1 -> {
                            // Page 2: Dual Clock Widgets + Search + Apps
                            XosDualClockRow(
                                onClick = onOpenClock,
                                modifier = Modifier.padding(top = 10.dp)
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            SearchPill(
                                onClick = onOpenSearch,
                                onMic = onOpenFolax,
                                onLens = onOpenSearch,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(apps.drop(8).take(12), key = { it.packageName + it.activityName }) { app ->
                                    HomeIcon(
                                        app = app,
                                        onClick = { onAppClick(app) },
                                        onLongClick = { contextMenuApp = app }
                                    )
                                }
                            }
                        }
                        2 -> {
                            // Page 3: Alternate Huge Outlined Clock ("06:09") + user apps + wallpaper
                            XosOutlinedClockWidget(
                                onClick = onOpenClock,
                                modifier = Modifier.padding(top = 8.dp)
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(apps.drop(20).take(8), key = { it.packageName + it.activityName }) { app ->
                                    HomeIcon(
                                        app = app,
                                        onClick = { onAppClick(app) },
                                        onLongClick = { contextMenuApp = app }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Page Indicator (Section 10.4: "≡" glyph + dots)
            PageIndicator(
                count = 3,
                current = pagerState.currentPage,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // XOS Dock (Section 10.4: 375dp wide max, 91dp high, 32dp radius, 4 squircle icons)
            XosDock(
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                DockSquircleIcon(
                    icon = Icons.Default.Phone,
                    label = "Phone",
                    backgroundColor = Color(0xFF22C55E),
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_DIAL).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                        } catch (_: Exception) {}
                    }
                )

                DockSquircleIcon(
                    icon = Icons.Default.Chat,
                    label = "Messages",
                    badge = 2,
                    backgroundColor = Color(0xFF3B82F6),
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_APP_MESSAGING)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }
                )

                DockSquircleIcon(
                    icon = Icons.Default.Language,
                    label = "Chrome",
                    backgroundColor = Color(0xFF00E5FF),
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }
                )

                DockSquircleIcon(
                    icon = Icons.Default.CameraAlt,
                    label = "Camera",
                    backgroundColor = Color(0xFF64748B),
                    onClick = {
                        try {
                            context.startActivity(Intent("android.media.action.IMAGE_CAPTURE").apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }
                )
            }
        }

        // Context Menu Dropdown
        contextMenuApp?.let { app ->
            DropdownMenu(
                expanded = true,
                onDismissRequest = { contextMenuApp = null },
                modifier = Modifier.background(Color(0xE61E2430))
            ) {
                DropdownMenuItem(
                    text = { Text("App Info", color = Color.White) },
                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = Color.White) },
                    onClick = {
                        contextMenuApp = null
                        try {
                            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", app.packageName, null)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {}
                    }
                )
                DropdownMenuItem(
                    text = { Text("Uninstall", color = Color(0xFFFF5252)) },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF5252)) },
                    onClick = {
                        contextMenuApp = null
                        try {
                            val intent = Intent(Intent.ACTION_DELETE).apply {
                                data = Uri.fromParts("package", app.packageName, null)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {}
                    }
                )
                DropdownMenuItem(
                    text = { Text("Share App", color = Color.White) },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = Color.White) },
                    onClick = {
                        contextMenuApp = null
                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, "Check out ${app.label} on Google Play: https://play.google.com/store/apps/details?id=${app.packageName}")
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share ${app.label}").apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                    }
                )
            }
        }
    }
}

/**
 * Section 10.3 Squircle XOS App Icon with Legacy Plate Rule
 */
@Composable
fun XosIcon(
    bitmap: ImageBitmap?,
    fallbackText: String,
    needsPlate: Boolean,
    size: Dp = 62.dp,
    modifier: Modifier = Modifier
) {
    val shape = remember { SquircleShape(5f) }
    Box(
        modifier
            .size(size)
            .shadow(4.dp, shape, clip = false)
            .clip(shape)
            .then(if (needsPlate) Modifier.background(Color.White) else Modifier.background(Color(0x28FFFFFF))),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(if (needsPlate) 0.70f else 1f)
            )
        } else {
            Text(
                text = fallbackText.take(1),
                color = if (needsPlate) Color(0xFF1E2430) else Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Section 10.3 CountBadge (19dp high red pill with 11sp bold text)
 */
@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier
            .defaultMinSize(minWidth = 19.dp, minHeight = 19.dp)
            .background(Color(0xFFF0443C), CircleShape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 99) "99+" else "$count",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Section 10.3 HomeIcon Composable
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeIcon(
    app: LauncherAppInfo,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(80.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            XosIcon(
                bitmap = app.iconBitmap?.asImageBitmap(),
                fallbackText = app.label,
                needsPlate = !app.isAdaptive,
                size = 62.dp
            )
            CountBadge(
                count = app.notificationBadgeCount,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = app.label,
            color = Color.White,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(shadow = Shadow(Color.Black.copy(0.35f), Offset(0f, 2f), 6f))
        )
    }
}

/**
 * Section 10.4 PageIndicator
 */
@Composable
fun PageIndicator(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(width = 9.dp, height = 7.dp)) {
            val w = size.width
            drawLine(Color.White.copy(0.7f), Offset(0f, 1.dp.toPx()), Offset(w, 1.dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(Color.White.copy(0.7f), Offset(0f, 6.dp.toPx()), Offset(w, 6.dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
        }
        repeat(count) { i ->
            val active = i == current
            Box(
                Modifier.size(if (active) 7.dp else 5.dp)
                    .background(Color.White.copy(if (active) 1f else 0.45f), CircleShape)
            )
        }
    }
}

/**
 * Section 10.4 XOS Dock Container
 */
@Composable
fun XosDock(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(32.dp)
    Row(
        modifier = modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 375.dp)
            .height(91.dp)
            .clip(shape)
            .background(Color.White.copy(0.18f))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(0.35f), Color.White.copy(0.08f))),
                shape
            ),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun DockSquircleIcon(
    icon: ImageVector,
    label: String,
    backgroundColor: Color,
    badge: Int = 0,
    onClick: () -> Unit
) {
    val shape = remember { SquircleShape(5f) }
    Box(
        modifier = Modifier
            .size(62.dp)
            .shadow(4.dp, shape, clip = false)
            .clip(shape)
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(30.dp)
        )
        if (badge > 0) {
            CountBadge(
                count = badge,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
            )
        }
    }
}
