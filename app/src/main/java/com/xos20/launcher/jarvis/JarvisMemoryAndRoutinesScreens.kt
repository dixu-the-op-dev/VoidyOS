package com.xos20.launcher.jarvis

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.liquidGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JarvisMemoryLogsScreen(
    memories: List<JarvisMemoryEntity>,
    logs: List<JarvisLogEntity>,
    onRememberFact: (String, String, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Memories, 1 = Action Logs
    var showAddDialog by remember { mutableStateOf(false) }
    var draftKey by remember { mutableStateOf("") }
    var draftVal by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm:ss", Locale.US) }

    JarvisHudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("jarvis_memory_logs_screen")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JarvisColors.TextPrimary)
                }
                Text("MEMORY & LOGS", color = JarvisColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                if (tab == 0) {
                    IconButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("memory_add_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Memory", tint = JarvisColors.AccentBlue)
                    }
                } else {
                    IconButton(onClick = onClearLogs) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Clear Logs", tint = JarvisColors.TextSecondary)
                    }
                }
            }

            // Tabs
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(0 to "Memories (${memories.size})", 1 to "Tool Logs (${logs.size})").forEach { (idx, label) ->
                    val active = tab == idx
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .liquidGlass(Glass.Jarvis, CircleShape)
                            .background(if (active) JarvisColors.AccentPrimary.copy(0.32f) else JarvisColors.GlassTint)
                            .border(1.dp, if (active) JarvisColors.AccentBlue else JarvisColors.SurfaceBorder, CircleShape)
                            .clickable { tab = idx }
                            .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (idx == 0) Icons.Rounded.Psychology else Icons.Rounded.History,
                        null,
                        tint = if (active) JarvisColors.AccentCyan else JarvisColors.TextSecondary,
                        modifier = Modifier.size(16.dp).padding(end = 4.dp)
                    )
                    Text(
                        label,
                        color = if (active) JarvisColors.TextPrimary else JarvisColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (tab == 0) {
                if (memories.isEmpty()) {
                    item {
                        EmptyMemoryCard(
                            title = "No Saved Facts Yet",
                            subtitle = "Tell Jarvis \"remember my desk light IP is...\" or tap + to add a persistent preference."
                        )
                    }
                } else {
                    items(memories, key = { it.id }) { mem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .liquidGlass(Glass.Jarvis, RoundedCornerShape(16.dp))
                                .background(JarvisColors.GlassTint)
                                .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(mem.factKey, color = JarvisColors.AccentCyan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Text(mem.factValue, color = JarvisColors.TextPrimary, fontSize = 14.sp)
                                Text(
                                    "${mem.category} • ${fmt.format(Date(mem.updatedAt))}",
                                    color = JarvisColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete Memory", tint = JarvisColors.TextSecondary)
                            }
                        }
                    }
                }
            } else {
                if (logs.isEmpty()) {
                    item {
                        EmptyMemoryCard(
                            title = "No Tool Executions Logged",
                            subtitle = "Every tool call, approval decision, and routine run appears here for inspection."
                        )
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .liquidGlass(Glass.Jarvis, RoundedCornerShape(16.dp))
                                .background(JarvisColors.GlassTint)
                                .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                if (log.success && log.approved) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                null,
                                tint = if (log.success && log.approved) JarvisColors.SuccessGreen else JarvisColors.WarningAmber,
                                modifier = Modifier.size(18.dp).padding(top = 2.dp)
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.toolName, color = JarvisColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text(log.riskLevel, color = JarvisColors.AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                                Text(log.resultSummary, color = JarvisColors.TextSecondary, fontSize = 12.sp)
                                if (log.argsSummary.isNotBlank() && log.argsSummary != "{}") {
                                    Text(log.argsSummary, color = JarvisColors.TextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Text(fmt.format(Date(log.timestamp)), color = JarvisColors.TextMuted, fontSize = 10.5.sp)
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = JarvisColors.SurfaceElevated,
            title = { Text("Save Memory Fact", color = JarvisColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftKey,
                        onValueChange = { draftKey = it },
                        label = { Text("Key (e.g. Home City)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = draftVal,
                        onValueChange = { draftVal = it },
                        label = { Text("Fact Value") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (draftKey.isNotBlank() && draftVal.isNotBlank()) {
                            onRememberFact(draftKey, draftVal, "user")
                            draftKey = ""
                            draftVal = ""
                            showAddDialog = false
                        }
                    }
                ) { Text("Save", color = JarvisColors.AccentCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = JarvisColors.TextSecondary) }
            }
        )
    }
}

@Composable
fun JarvisRoutinesScreen(
    routines: List<JarvisRoutineEntity>,
    onRunRoutine: (JarvisRoutineEntity) -> Unit,
    onToggleSchedule: (JarvisRoutineEntity, Boolean) -> Unit,
    onBack: () -> Unit
) {
    JarvisHudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("jarvis_routines_screen")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JarvisColors.TextPrimary)
                }
                Text("STARK PROTOCOLS", color = JarvisColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.size(48.dp))
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(routines, key = { it.id }) { routine ->
                    val stepCount = remember(routine.stepsJson) { JarvisRoutineRunner.parseSteps(routine.stepsJson).size }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .liquidGlass(Glass.Jarvis, RoundedCornerShape(18.dp))
                            .background(JarvisColors.GlassTint)
                            .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = JarvisColors.AccentCyan, modifier = Modifier.size(20.dp))
                            Column {
                                Text(routine.name, color = JarvisColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    if (routine.triggerType == "daily_time" && routine.scheduleHour >= 0) {
                                        "Daily at %02d:%02d • $stepCount steps".format(routine.scheduleHour, routine.scheduleMinute.coerceAtLeast(0))
                                    } else {
                                        "On-demand • $stepCount steps"
                                    },
                                    color = JarvisColors.AccentCyan,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Button(
                            onClick = { onRunRoutine(routine) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.AccentPrimary)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("Run", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Text(routine.description, color = JarvisColors.TextSecondary, fontSize = 12.5.sp)

                    if (routine.triggerType == "daily_time") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Schedule, null, tint = JarvisColors.TextSecondary, modifier = Modifier.size(16.dp))
                                Text("AlarmManager Daily Schedule", color = JarvisColors.TextSecondary, fontSize = 12.sp)
                            }
                            Switch(
                                checked = routine.enabled,
                                onCheckedChange = { onToggleSchedule(routine, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = JarvisColors.TextPrimary,
                                    checkedTrackColor = JarvisColors.AccentPrimary,
                                    uncheckedTrackColor = JarvisColors.BgDeep.copy(alpha = 0.72f),
                                    uncheckedBorderColor = JarvisColors.SurfaceBorder
                                )
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        }
    }
}

@Composable
private fun EmptyMemoryCard(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .liquidGlass(Glass.Jarvis, RoundedCornerShape(18.dp))
            .background(JarvisColors.GlassTint)
            .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(18.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = JarvisColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = JarvisColors.TextSecondary, fontSize = 12.5.sp)
    }
}
