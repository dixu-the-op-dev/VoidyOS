package com.xos20.launcher.jarvis

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
fun JarvisDrawerContent(
    threads: List<JarvisThreadEntity>,
    activeThreadId: String,
    pinnedThreadIds: Set<String> = emptySet(),
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectThread: (String) -> Unit,
    onTogglePinThread: (String) -> Unit = {},
    onRenameThread: (String, String) -> Unit,
    onDeleteThread: (String) -> Unit,
    onOpenVideoStudio: () -> Unit,
    onOpenCodeStudio: () -> Unit,
    onOpenModels: () -> Unit = {},
    onOpenMemory: () -> Unit = {},
    onOpenRoutines: () -> Unit = {},
    onOpenCapabilities: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var studioMenuOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<JarvisThreadEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    val grouped = remember(threads, pinnedThreadIds) { groupThreadsByDate(threads, pinnedThreadIds) }

    ModalDrawerSheet(
        modifier = Modifier.width(305.dp),
        drawerContainerColor = JarvisColors.BgMid,
        drawerContentColor = JarvisColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "J.A.R.V.I.S.",
                    color = JarvisColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                IconButton(onClick = onCloseDrawer, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Drawer", tint = JarvisColors.TextPrimary)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(JarvisColors.GlassTint)
                    .border(1.dp, JarvisColors.SurfaceBorder, CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = JarvisColors.TextSecondary, modifier = Modifier.size(18.dp))
                Box(Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Search Chats...", color = JarvisColors.TextSecondary, fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(color = JarvisColors.TextPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(JarvisColors.AccentBlue),
                        modifier = Modifier.fillMaxWidth().testTag("drawer_search_input")
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    onNewChat()
                    onCloseDrawer()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(46.dp)
                    .testTag("drawer_new_chat_btn"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.AccentPrimary)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("New Chat", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Quick Access Modules
            DrawerQuickRow(Icons.Rounded.Memory, "Groq Models & Routing", "drawer_models_btn") {
                onOpenModels()
                onCloseDrawer()
            }
            DrawerQuickRow(Icons.Rounded.Psychology, "Memory & Action Logs", "drawer_memory_btn") {
                onOpenMemory()
                onCloseDrawer()
            }
            DrawerQuickRow(Icons.Rounded.Schedule, "Stark Protocols & Routines", "drawer_routines_btn") {
                onOpenRoutines()
                onCloseDrawer()
            }
            DrawerQuickRow(Icons.Rounded.Shield, "Capabilities Route Ladder", "drawer_capabilities_btn") {
                onOpenCapabilities()
                onCloseDrawer()
            }
            DrawerQuickRow(Icons.Rounded.Tune, "Groq Diagnostics", "drawer_diag_btn") {
                onOpenDiagnostics()
                onCloseDrawer()
            }

            Box {
                DrawerQuickRow(Icons.Rounded.Devices, "Media & Code Studio", "drawer_studio_btn") {
                    studioMenuOpen = true
                }
                DropdownMenu(
                    expanded = studioMenuOpen,
                    onDismissRequest = { studioMenuOpen = false },
                    containerColor = JarvisColors.SurfaceElevated
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.VideoLibrary, null, tint = JarvisColors.AccentCyan) },
                        text = { Text("FFmpeg Video Studio", color = JarvisColors.TextPrimary) },
                        onClick = {
                            studioMenuOpen = false
                            onOpenVideoStudio()
                            onCloseDrawer()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Code, null, tint = JarvisColors.AccentBlue) },
                        text = { Text("Code & Preview Studio", color = JarvisColors.TextPrimary) },
                        onClick = {
                            studioMenuOpen = false
                            onOpenCodeStudio()
                            onCloseDrawer()
                        }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                grouped.forEach { (sectionLabel, itemsInSection) ->
                    item(key = "hdr_$sectionLabel") {
                        Text(
                            text = sectionLabel.uppercase(),
                            color = JarvisColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    items(itemsInSection, key = { it.id }) { thread ->
                        DrawerThreadRow(
                            thread = thread,
                            selected = thread.id == activeThreadId,
                            pinned = thread.id in pinnedThreadIds,
                            onClick = {
                                onSelectThread(thread.id)
                                onCloseDrawer()
                            },
                            onTogglePin = { onTogglePinThread(thread.id) },
                            onRequestRename = {
                                renameTarget = thread
                                renameText = thread.title
                            },
                            onDelete = { onDeleteThread(thread.id) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(JarvisColors.SurfaceBubbleAssistant)
                    .border(0.5.dp, JarvisColors.SurfaceBorder)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(JarvisColors.AccentPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("J", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Column {
                        Text("J.A.R.V.I.S.", color = JarvisColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(JarvisColors.SuccessGreen))
                            Text("Online", color = JarvisColors.TextSecondary, fontSize = 11.5.sp)
                        }
                    }
                }
                IconButton(
                    onClick = {
                        onOpenSettings()
                        onCloseDrawer()
                    }
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Jarvis Settings", tint = JarvisColors.TextPrimary)
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = JarvisColors.SurfaceElevated,
            title = { Text("Rename Chat", color = JarvisColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Thread Title") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameThread(target.id, renameText)
                        renameTarget = null
                    }
                ) {
                    Text("Save", color = JarvisColors.AccentCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = JarvisColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun DrawerQuickRow(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = JarvisColors.AccentCyan, modifier = Modifier.size(19.dp))
        Text(label, color = JarvisColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DrawerThreadRow(
    thread: JarvisThreadEntity,
    selected: Boolean,
    pinned: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) JarvisColors.SurfaceElevated else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) JarvisColors.SurfaceBorder else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Chat thread ${thread.title}" }
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Rounded.ChatBubbleOutline,
            contentDescription = null,
            tint = if (pinned) JarvisColors.GlowBlue else if (selected) JarvisColors.AccentCyan else JarvisColors.TextSecondary,
            modifier = Modifier.size(17.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = thread.title,
                color = JarvisColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val modelTag = thread.perConversationModelId?.takeIf { it.isNotBlank() }
            if (modelTag != null) {
                Text(
                    text = modelTag,
                    color = JarvisColors.TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Thread Options", tint = JarvisColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = JarvisColors.SurfaceElevated
            ) {
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.PushPin, null, tint = JarvisColors.GlowBlue) },
                    text = { Text(if (pinned) "Unpin" else "Pin chat", color = JarvisColors.TextPrimary) },
                    onClick = {
                        menuOpen = false
                        onTogglePin()
                    }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null, tint = JarvisColors.TextPrimary) },
                    text = { Text("Rename", color = JarvisColors.TextPrimary) },
                    onClick = {
                        menuOpen = false
                        onRequestRename()
                    }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = JarvisColors.ErrorRed) },
                    text = { Text("Delete", color = JarvisColors.ErrorRed) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}

private fun groupThreadsByDate(
    threads: List<JarvisThreadEntity>,
    pinnedIds: Set<String>
): List<Pair<String, List<JarvisThreadEntity>>> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStart = cal.timeInMillis
    val yesterdayStart = todayStart - 86_400_000L
    val sevenDaysStart = todayStart - 7L * 86_400_000L

    val pinned = mutableListOf<JarvisThreadEntity>()
    val today = mutableListOf<JarvisThreadEntity>()
    val yesterday = mutableListOf<JarvisThreadEntity>()
    val lastSevenDays = mutableListOf<JarvisThreadEntity>()
    val older = mutableListOf<JarvisThreadEntity>()

    threads.forEach { t ->
        when {
            t.id in pinnedIds -> pinned.add(t)
            t.updatedAt >= todayStart -> today.add(t)
            t.updatedAt >= yesterdayStart -> yesterday.add(t)
            t.updatedAt >= sevenDaysStart -> lastSevenDays.add(t)
            else -> older.add(t)
        }
    }
    return buildList {
        if (pinned.isNotEmpty()) add("Pinned" to pinned)
        if (today.isNotEmpty()) add("Today" to today)
        if (yesterday.isNotEmpty()) add("Yesterday" to yesterday)
        if (lastSevenDays.isNotEmpty()) add("Last 7 Days" to lastSevenDays)
        if (older.isNotEmpty()) add("Older" to older)
    }
}
