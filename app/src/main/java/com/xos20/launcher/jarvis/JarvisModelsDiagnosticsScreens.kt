package com.xos20.launcher.jarvis

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.liquidGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JarvisModelsScreen(
    repoState: ModelRepositoryState,
    testingModelId: String?,
    testResults: Map<String, ModelTestResult>,
    onRefreshModels: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPinRole: (GroqRole, String?) -> Unit,
    onTestModel: (String) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onBack: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(GroqRole.BRAIN) }

    val filteredModels = remember(repoState.models, search) {
        val q = search.trim().lowercase(Locale.US)
        if (q.isEmpty()) repoState.models
        else repoState.models.filter { it.id.lowercase(Locale.US).contains(q) || it.ownedBy.lowercase(Locale.US).contains(q) }
    }
    val grouped = remember(filteredModels) {
        ModelKind.entries.mapNotNull { kind ->
            val list = filteredModels.filter { it.kind == kind }
            if (list.isEmpty()) null else kind to list
        }
    }

    JarvisHudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("jarvis_models_screen")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("models_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JarvisColors.TextPrimary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("GROQ MODELS", color = JarvisColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(
                        text = "${repoState.models.size} active discovered",
                        color = JarvisColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            Row {
                IconButton(onClick = onOpenDiagnostics, modifier = Modifier.testTag("models_diag_btn")) {
                    Icon(Icons.Rounded.Code, contentDescription = "Diagnostics", tint = JarvisColors.AccentCyan)
                }
                IconButton(onClick = onRefreshModels, modifier = Modifier.testTag("models_refresh_btn")) {
                    if (repoState.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = JarvisColors.AccentCyan)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh /models", tint = JarvisColors.TextPrimary)
                    }
                }
            }
        }

        repoState.lastFetchError?.takeIf { it.isNotBlank() }?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(JarvisColors.ErrorRed.copy(alpha = 0.16f))
                    .border(1.dp, JarvisColors.ErrorRed.copy(0.45f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = JarvisColors.ErrorRed, modifier = Modifier.size(18.dp))
                Text(err, color = JarvisColors.TextPrimary, fontSize = 12.sp)
            }
        }

        // Role Routing Selector Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .liquidGlass(Glass.Jarvis, RoundedCornerShape(16.dp))
                .background(JarvisColors.GlassTint)
                .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("ROLE ASSIGNMENTS (AUTO OR PINNED)", color = JarvisColors.TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GroqRole.entries.forEach { role ->
                    val active = role == selectedRole
                    val pinned = repoState.pinnedRoles[role]
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) JarvisColors.AccentPrimary.copy(0.28f) else JarvisColors.SurfaceElevated)
                            .border(1.dp, if (active) JarvisColors.AccentBlue else JarvisColors.SurfaceBorder, CircleShape)
                            .clickable { selectedRole = role }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (pinned != null) "${role.label} *" else role.label,
                            color = if (active) JarvisColors.AccentCyan else JarvisColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            val currentAuto = ModelRepository.rankForRole(
                selectedRole,
                repoState.models,
                repoState.favoriteIds,
                repoState.noToolsIds,
                repoState.latencyEmaMs
            ).firstOrNull()?.id ?: if (selectedRole == GroqRole.VOICE) "Android TextToSpeech (Local)" else "None discovered"
            val pinnedForRole = repoState.pinnedRoles[selectedRole]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(selectedRole.subtitle, color = JarvisColors.TextSecondary, fontSize = 11.5.sp)
                    Text(
                        text = pinnedForRole?.let { "Pinned: $it" } ?: "Auto-ranked: $currentAuto",
                        color = JarvisColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (pinnedForRole != null) {
                    Text(
                        "Reset Auto",
                        color = JarvisColors.AccentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onPinRole(selectedRole, null) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Search input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(42.dp)
                .clip(CircleShape)
                .liquidGlass(Glass.Jarvis, CircleShape)
                .background(JarvisColors.GlassTint)
                .border(1.dp, JarvisColors.SurfaceBorder, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Search, null, tint = JarvisColors.TextSecondary, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f)) {
                if (search.isEmpty()) Text("Filter discovered Groq models...", color = JarvisColors.TextMuted, fontSize = 13.5.sp)
                BasicTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    textStyle = TextStyle(color = JarvisColors.TextPrimary, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(JarvisColors.AccentCyan),
                    modifier = Modifier.fillMaxWidth().testTag("models_search_input")
                )
            }
        }

        if (grouped.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No active Groq models cached", color = JarvisColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Add your Groq API key in Settings & tap Refresh", color = JarvisColors.TextSecondary, fontSize = 12.5.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                grouped.forEach { (kind, list) ->
                    item(key = "hdr_${kind.name}") {
                        Text(
                            text = "${kind.label.uppercase(Locale.US)} (${list.size})",
                            color = JarvisColors.AccentCyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(list, key = { it.id }) { model ->
                        val isFav = model.id in repoState.favoriteIds
                        val isPinnedForSelected = repoState.pinnedRoles[selectedRole] == model.id
                        val ema = repoState.latencyEmaMs[model.id]
                        val testRes = testResults[model.id]
                        val isTesting = testingModelId == model.id

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .liquidGlass(Glass.Jarvis, RoundedCornerShape(16.dp))
                                .background(JarvisColors.GlassTint)
                                .border(
                                    1.dp,
                                    if (isPinnedForSelected) JarvisColors.AccentBlue else JarvisColors.SurfaceBorder,
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = model.id,
                                        color = JarvisColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = model.ownedBy.ifBlank { "Groq" },
                                        color = JarvisColors.TextSecondary,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onToggleFavorite(model.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "Favorite Model",
                                            tint = if (isFav) JarvisColors.WarningAmber else JarvisColors.TextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (isTesting) Color(0xFF1E293B) else JarvisColors.AccentBlue.copy(0.22f))
                                            .border(1.dp, JarvisColors.AccentBlue.copy(0.55f), CircleShape)
                                            .clickable(enabled = !isTesting) { onTestModel(model.id) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (isTesting) {
                                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp, color = JarvisColors.AccentCyan)
                                                Text("Testing", color = JarvisColors.TextPrimary, fontSize = 11.sp)
                                            } else {
                                                Icon(Icons.Rounded.PlayArrow, null, tint = JarvisColors.AccentCyan, modifier = Modifier.size(13.dp))
                                                Text("Test", color = JarvisColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ModelBadge("Ctx ${model.contextBadge}", JarvisColors.TextSecondary, Color(0xFF1F2637))
                                if (model.supportsTools && model.id !in repoState.noToolsIds) {
                                    ModelBadge("Tools", JarvisColors.SuccessGreen, JarvisColors.SuccessGreen.copy(0.14f))
                                } else if (model.kind == ModelKind.CHAT) {
                                    ModelBadge("No Tools", JarvisColors.WarningAmber, JarvisColors.WarningAmber.copy(0.14f))
                                }
                                if (model.supportsVision) {
                                    ModelBadge("Vision", JarvisColors.AccentCyan, JarvisColors.AccentCyan.copy(0.14f))
                                }
                                if (model.supportsReasoning) {
                                    ModelBadge("Reasoning", JarvisColors.GlowBlue, JarvisColors.GlowBlue.copy(0.14f))
                                }
                                if (ema != null && ema > 0) {
                                    ModelBadge("${ema}ms EMA", Color(0xFF38BDF8), Color(0xFF38BDF8).copy(0.14f))
                                }
                                // Pin for selected role chip
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isPinnedForSelected) JarvisColors.AccentCyan.copy(0.24f) else Color(0xFF1E2434))
                                        .clickable {
                                            onPinRole(selectedRole, if (isPinnedForSelected) null else model.id)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (isPinnedForSelected) "Pinned to ${selectedRole.label}" else "Use as ${selectedRole.label}",
                                        color = if (isPinnedForSelected) JarvisColors.AccentCyan else JarvisColors.TextPrimary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            testRes?.let { r ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (r.success) JarvisColors.SuccessGreen.copy(0.12f) else JarvisColors.ErrorRed.copy(0.14f))
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        if (r.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                        null,
                                        tint = if (r.success) JarvisColors.SuccessGreen else JarvisColors.ErrorRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (r.success) "Passed in ${r.latencyMs}ms: ${r.responsePreview}" else "Failed: ${r.error}",
                                        color = JarvisColors.TextPrimary,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
        }
    }
}

@Composable
private fun ModelBadge(text: String, fg: Color, bg: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun JarvisDiagnosticsScreen(
    snapshot: GroqDiagnosticsSnapshot,
    onRefreshDiagnostics: () -> Unit,
    onBack: () -> Unit
) {
    var showRawJson by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val dateFmt = remember { SimpleDateFormat("MMM dd HH:mm:ss", Locale.US) }

    JarvisHudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("jarvis_diagnostics_screen")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("diag_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JarvisColors.TextPrimary)
                }
                Text("GROQ DIAGNOSTICS", color = JarvisColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                IconButton(onClick = onRefreshDiagnostics) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Diagnostics", tint = JarvisColors.AccentBlue)
                }
            }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Connection & Fetch Summary
            DiagCard("ENDPOINT & DISCOVERY") {
                DiagRow("Base URL", snapshot.baseUrl)
                DiagRow("API Key", if (!snapshot.keyConfigured) "Missing" else if (snapshot.keyValid) "Configured & Valid" else "Rejected (401)")
                DiagRow(
                    "Last /models Fetch",
                    if (snapshot.lastModelsFetchMs > 0L) dateFmt.format(Date(snapshot.lastModelsFetchMs)) else "Never"
                )
                DiagRow("Active Models", "${snapshot.activeModelCount}")
            }

            // Active Role Models
            DiagCard("ACTIVE ROLE RESOLUTION") {
                snapshot.activeRoleModels.forEach { (role, id) ->
                    DiagRow(role.label, id)
                }
            }

            // Last HTTP Error
            snapshot.lastHttpError?.let { err ->
                DiagCard("LAST HTTP ERROR") {
                    DiagRow("Status", "${err.statusCode} (${err.modelId})")
                    DiagRow("Time", fmt.format(Date(err.timestampMs)))
                    Text(err.message, color = JarvisColors.ErrorRed, fontSize = 12.sp)
                }
            }

            // Rate Limit Headers
            snapshot.lastRateLimits?.let { rl ->
                DiagCard("LAST RATE-LIMIT HEADERS") {
                    DiagRow("Requests", "${rl.remainingRequests.ifBlank { "?" }} / ${rl.limitRequests.ifBlank { "?" }} (reset ${rl.resetRequests.ifBlank { "-" }})")
                    DiagRow("Tokens", "${rl.remainingTokens.ifBlank { "?" }} / ${rl.limitTokens.ifBlank { "?" }} (reset ${rl.resetTokens.ifBlank { "-" }})")
                    if (rl.retryAfterSeconds > 0) DiagRow("Retry-After", "${rl.retryAfterSeconds}s")
                }
            }

            // Recent 20 Requests Table
            DiagCard("RECENT REQUESTS (${snapshot.recentRequests.size}/20)") {
                if (snapshot.recentRequests.isEmpty()) {
                    Text("No requests recorded in this session yet.", color = JarvisColors.TextSecondary, fontSize = 12.sp)
                } else {
                    snapshot.recentRequests.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1A2030))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${entry.role} • ${entry.modelId}",
                                    color = JarvisColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${fmt.format(Date(entry.timestampMs))} • ${entry.promptTokens}+${entry.completionTokens} tok ${if (entry.note.isNotBlank()) "• ${entry.note}" else ""}",
                                    color = JarvisColors.TextSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${entry.statusCode} • ${entry.latencyMs}ms",
                                color = if (entry.success) JarvisColors.SuccessGreen else JarvisColors.ErrorRed,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Expandable Raw JSON viewer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .liquidGlass(Glass.Jarvis, RoundedCornerShape(16.dp))
                    .background(JarvisColors.GlassTint)
                    .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
                    .clickable { showRawJson = !showRawJson }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("RAW /MODELS JSON", color = JarvisColors.AccentBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = JarvisColors.TextSecondary)
                }
                AnimatedVisibility(visible = showRawJson) {
                    Text(
                        text = snapshot.rawModelsJson.ifBlank { "{}" },
                        color = JarvisColors.TextSecondary,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

@Composable
private fun DiagCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .liquidGlass(Glass.Jarvis, RoundedCornerShape(16.dp))
            .background(JarvisColors.GlassTint)
            .border(1.dp, JarvisColors.SurfaceBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = JarvisColors.AccentBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        content()
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, color = JarvisColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
        Text(value, color = JarvisColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
