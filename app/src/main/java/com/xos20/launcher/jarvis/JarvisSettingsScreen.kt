package com.xos20.launcher.jarvis

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.SidekickAiStore
import com.xos20.launcher.SidekickAvatar
import com.xos20.launcher.SidekickAvatarPortrait
import com.xos20.launcher.XosSfxEngine
import com.xos20.launcher.XosSfxEvent
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.inAppLiquidGlass

@Composable
fun JarvisSettingsScreen(
    settings: JarvisSettingsState,
    securityStore: JarvisSecurityStore,
    isDefaultAssistant: Boolean,
    createAssistantIntent: () -> Intent,
    discoveredModels: List<GroqModel> = emptyList(),
    connectionTestStatus: String? = null,
    isTestingConnection: Boolean = false,
    onTestGroqConnection: () -> Unit = {},
    onOpenModels: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onToggleWakeWord: (Boolean) -> Unit = { securityStore.updateWakeWord(it) },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { XosSfxEngine.initOnce(context) }
    val scroll = rememberScrollState()

    var groqVisible by remember { mutableStateOf(false) }
    var geminiVisible by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var assistantHeld by remember(isDefaultAssistant) { mutableStateOf(isDefaultAssistant) }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(android.app.role.RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_ASSISTANT)) {
                assistantHeld = rm.isRoleHeld(android.app.role.RoleManager.ROLE_ASSISTANT)
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = JarvisColors.AccentBlue,
        unfocusedBorderColor = JarvisColors.SurfaceBorder,
        focusedTextColor = JarvisColors.TextPrimary,
        unfocusedTextColor = JarvisColors.TextPrimary,
        focusedLabelColor = JarvisColors.TextSecondary,
        unfocusedLabelColor = JarvisColors.TextSecondary,
        cursorColor = JarvisColors.AccentBlue,
        focusedContainerColor = JarvisColors.GlassTint,
        unfocusedContainerColor = JarvisColors.GlassTint
    )

    val cardModifier = Modifier
        .fillMaxWidth()
        .inAppLiquidGlass(RoundedCornerShape(18.dp), tone = InAppGlassTone.Neutral, accentColor = JarvisColors.AccentBlue)
        .padding(16.dp)

    JarvisHudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("jarvis_settings_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JarvisColors.TextPrimary)
                }
                Text(
                    text = "J.A.R.V.I.S. // SETTINGS",
                    color = JarvisColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                IconButton(onClick = { securityStore.updateSystemPrompt(DEFAULT_JARVIS_SYSTEM_PROMPT) }) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Reset Prompt", tint = JarvisColors.TextPrimary)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card 1: DEFAULT HOME ASSISTANT
                Column(
                    modifier = cardModifier,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(JarvisColors.AccentPrimary, JarvisColors.AccentBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.SmartToy, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("DEFAULT HOME ASSISTANT", color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text(
                            if (assistantHeld) "Jarvis is active as your Digital Assistant" else "Set Jarvis to handle home button / assist gesture",
                            color = JarvisColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (assistantHeld) JarvisColors.SuccessGreen.copy(0.20f) else JarvisColors.WarningAmber.copy(0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (assistantHeld) "Active" else "Inactive",
                            color = if (assistantHeld) JarvisColors.SuccessGreen else JarvisColors.WarningAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Button(
                    onClick = {
                        runCatching { roleLauncher.launch(createAssistantIntent()) }.onFailure {
                            runCatching { context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("set_default_assistant_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.AccentPrimary)
                ) {
                    Text(
                        text = if (assistantHeld) "Manage Default Digital Assistant" else "Set Jarvis as Default Assistant",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                }
            }

            // Card 1B: SIDEKICK AI AVATARS (3D Anime Girl, Roblox Front/Back, Jarvis Orb)
            LaunchedEffect(Unit) { SidekickAiStore.ensureLoaded(context) }
            Column(
                modifier = cardModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("SIDEKICK AI AVATARS", color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text("Pick Nova 3D, your Roblox avatar, or Jarvis Orb", color = JarvisColors.TextSecondary, fontSize = 12.sp)
                    }
                    Text(
                        "Studio",
                        color = JarvisColors.AccentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { SidekickAiStore.showStudioDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("jarvis_open_sidekick_studio")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SidekickAvatar.entries.forEach { avatar ->
                        val selected = SidekickAiStore.selectedAvatar == avatar
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) avatar.accentColor.copy(alpha = 0.22f)
                                    else Color(0xFF151926)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) avatar.accentColor else JarvisColors.SurfaceBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { SidekickAiStore.selectAvatar(context, avatar) }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                                .testTag("jarvis_sidekick_${avatar.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SidekickAvatarPortrait(
                                avatar = avatar,
                                size = 46.dp,
                                mood = SidekickAiStore.currentMood,
                                flippedToBack = selected && SidekickAiStore.flippedToBack,
                                showRing = selected,
                                animate3d = selected
                            )
                            Text(
                                text = avatar.displayName,
                                color = if (selected) Color.White else JarvisColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Card 2: AI ENGINES & GROQ DYNAMIC DISCOVERY
            Column(
                modifier = cardModifier,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(JarvisColors.AccentPrimary),
                        contentAlignment = Alignment.Center
                    ) { Text("AI", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                    Column(Modifier.weight(1f)) {
                        Text("GROQ & AI ENGINES", color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text(
                            if (settings.encryptionBacked) "Keys encrypted • Live /models discovery" else "Configure API Keys & Routing",
                            color = JarvisColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.Security, contentDescription = "Encrypted", tint = JarvisColors.SuccessGreen, modifier = Modifier.size(18.dp))
                }

                OutlinedTextField(
                    value = settings.groqApiKey,
                    onValueChange = { securityStore.updateGroqApiKey(it) },
                    label = { Text("Groq API Key") },
                    singleLine = true,
                    visualTransformation = if (groqVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { groqVisible = !groqVisible }) {
                            Icon(
                                if (groqVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle Groq key visibility",
                                tint = JarvisColors.TextSecondary
                            )
                        }
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("groq_key_input")
                )

                // Test Connection + Models + Diagnostics quick row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onTestGroqConnection,
                        enabled = !isTestingConnection,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.AccentBlue.copy(alpha = 0.28f)),
                        modifier = Modifier.weight(1f).testTag("test_groq_connection_btn")
                    ) {
                        if (isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = JarvisColors.AccentCyan)
                        } else {
                            Text("Test Connection", color = JarvisColors.AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Button(
                        onClick = onOpenModels,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.SurfaceElevated),
                        modifier = Modifier.weight(1f).testTag("open_models_btn")
                    ) {
                        Text("Models (${discoveredModels.size})", color = JarvisColors.TextPrimary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onOpenDiagnostics,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.SurfaceElevated),
                        modifier = Modifier.testTag("open_diagnostics_btn")
                    ) {
                        Text("Diag", color = JarvisColors.TextPrimary, fontSize = 12.sp)
                    }
                }

                connectionTestStatus?.takeIf { it.isNotBlank() }?.let { status ->
                    val ok = status.startsWith("Connected", ignoreCase = true) || status.contains("active", ignoreCase = true)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (ok) JarvisColors.SuccessGreen.copy(0.14f) else JarvisColors.ErrorRed.copy(0.15f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            null,
                            tint = if (ok) JarvisColors.SuccessGreen else JarvisColors.ErrorRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(status, color = JarvisColors.TextPrimary, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = settings.geminiApiKey,
                    onValueChange = { securityStore.updateGeminiApiKey(it) },
                    label = { Text("Gemini 4 Hydrogen Key (Optional)") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(18.dp)) },
                    visualTransformation = if (geminiVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { geminiVisible = !geminiVisible }) {
                            Icon(
                                if (geminiVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle Gemini key visibility",
                                tint = JarvisColors.TextSecondary
                            )
                        }
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("gemini_key_input")
                )

                // Routing Engine Dropdown (uses dynamically discovered models, zero hardcoded Groq IDs)
                Box {
                    val activeModelDisplay = when (settings.preferredEngine) {
                        JarvisEngine.AUTO -> "Auto (Jarvis Dynamic Router)"
                        JarvisEngine.GROQ_FAST -> settings.groqModelId.ifBlank { "Groq Auto-Ranked" }
                        JarvisEngine.GEMINI_HYDROGEN -> settings.geminiModelId
                    }
                    OutlinedTextField(
                        value = activeModelDisplay,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Routing Mode") },
                        trailingIcon = {
                            IconButton(onClick = { modelMenuExpanded = true }) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Choose Routing", tint = JarvisColors.TextPrimary)
                            }
                        },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().clickable { modelMenuExpanded = true }
                    )
                    DropdownMenu(
                        expanded = modelMenuExpanded,
                        onDismissRequest = { modelMenuExpanded = false },
                        containerColor = JarvisColors.SurfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Auto (Groq Dynamic + Gemini Fallback)", color = JarvisColors.TextPrimary) },
                            onClick = {
                                securityStore.updatePreferredEngine(JarvisEngine.AUTO)
                                modelMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Groq Dynamic Only (Auto-Ranked)", color = JarvisColors.TextPrimary) },
                            onClick = {
                                securityStore.updateGroqModelId("")
                                securityStore.updatePreferredEngine(JarvisEngine.GROQ_FAST)
                                modelMenuExpanded = false
                            }
                        )
                        discoveredModels.filter { it.kind == ModelKind.CHAT }.take(10).forEach { m ->
                            DropdownMenuItem(
                                text = { Text("Groq: ${m.id}", color = JarvisColors.TextPrimary) },
                                onClick = {
                                    securityStore.updateGroqModelId(m.id)
                                    securityStore.updatePreferredEngine(JarvisEngine.GROQ_FAST)
                                    modelMenuExpanded = false
                                }
                            )
                        }
                        JarvisSecurityStore.GEMINI_MODEL_PRESETS.forEach { (id, label) ->
                            DropdownMenuItem(
                                text = { Text(label, color = JarvisColors.TextPrimary) },
                                onClick = {
                                    securityStore.updateGeminiModelId(id)
                                    securityStore.updatePreferredEngine(JarvisEngine.GEMINI_HYDROGEN)
                                    modelMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = settings.imageModelId,
                    onValueChange = { securityStore.updateImageModelId(it) },
                    label = { Text("Image Generation Model (Gemini / Imagen)") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Card 3: TONY STARK PERSONA & VOICE LOOP
            Column(
                modifier = cardModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.RecordVoiceOver, null, tint = JarvisColors.AccentBlue, modifier = Modifier.size(24.dp))
                    Column {
                        Text("PERSONA, VOICE & HUD SFX", color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text("Calm wit, barge-in TTS, wake word & HUD chimes", color = JarvisColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = settings.userHonorific,
                    onValueChange = {
                        securityStore.updatePersona(it, settings.conciseVoiceReplies, settings.autoSpeakReplies, settings.speechRate)
                    },
                    label = { Text("User Honorific / Name (e.g. sir, ma'am, Tony)") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("jarvis_honorific_input")
                )
                PluginToggleRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    label = "Auto-Speak Replies (Barge-In Enabled)",
                    checked = settings.autoSpeakReplies,
                    tag = "toggle_auto_speak"
                ) { v -> securityStore.updatePersona(settings.userHonorific, settings.conciseVoiceReplies, v, settings.speechRate) }

                PluginToggleRow(
                    icon = Icons.Rounded.Tune,
                    label = "Concise Voice Responses",
                    checked = settings.conciseVoiceReplies,
                    tag = "toggle_concise_voice"
                ) { v -> securityStore.updatePersona(settings.userHonorific, v, settings.autoSpeakReplies, settings.speechRate) }

                PluginToggleRow(
                    icon = Icons.Rounded.Hearing,
                    label = "Wake Word (\"Hey Jarvis\", \"Hi Jarvis\", or \"Jarvis\")",
                    checked = settings.wakeWordEnabled,
                    tag = "toggle_wake_word"
                ) { v -> onToggleWakeWord(v) }

                PluginToggleRow(
                    icon = Icons.Rounded.SwipeUp,
                    label = "3-Finger Swipe Up to Open Jarvis",
                    checked = settings.threeFingerSwipeJarvisEnabled,
                    tag = "toggle_three_finger_jarvis"
                ) { v -> securityStore.updateThreeFingerGesture(v, settings.threeFingerSwipeDistanceDp) }

                Text(
                    "Active across Voidy OS Home & Launcher (conflict-free vs 3-finger swipe down screenshot). Set Jarvis as Default Digital Assistant for global trigger inside other apps.",
                    color = JarvisColors.TextSecondary,
                    fontSize = 11.sp
                )

                if (settings.threeFingerSwipeJarvisEnabled) {
                    Column {
                        Text(
                            "3-Finger Swipe Distance: ${settings.threeFingerSwipeDistanceDp.toInt()} dp",
                            color = JarvisColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Slider(
                            value = settings.threeFingerSwipeDistanceDp,
                            onValueChange = { securityStore.updateThreeFingerGesture(true, it) },
                            valueRange = 40f..90f,
                            colors = SliderDefaults.colors(
                                thumbColor = JarvisColors.AccentCyan,
                                activeTrackColor = JarvisColors.AccentCyan
                            ),
                            modifier = Modifier.testTag("three_finger_distance_slider")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Voice Profile (Active: ${settings.voiceName})",
                        color = JarvisColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JarvisSecurityStore.VOICE_PRESETS.forEach { (id, label, defaultPitch) ->
                            val selected = settings.voiceName.equals(id, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) JarvisColors.AccentBlue.copy(alpha = 0.28f)
                                        else Color(0xFF1E2434)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) JarvisColors.AccentCyan else JarvisColors.SurfaceBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { securityStore.updateVoiceProfile(id, defaultPitch) }
                                    .padding(horizontal = 8.dp, vertical = 9.dp)
                                    .testTag("voice_preset_$id"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) JarvisColors.AccentCyan else JarvisColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Column {
                    Text(
                        "Voice Pitch (${if (settings.voicePitch <= 0.82f) "Deep Male" else if (settings.voicePitch <= 0.94f) "Baritone" else "Standard"}): ${"%.2f".format(settings.voicePitch)}x",
                        color = JarvisColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = settings.voicePitch,
                        onValueChange = {
                            securityStore.updateVoiceProfile(settings.voiceName, it)
                        },
                        valueRange = 0.58f..1.15f,
                        colors = SliderDefaults.colors(
                            thumbColor = JarvisColors.AccentCyan,
                            activeTrackColor = JarvisColors.AccentCyan
                        )
                    )
                }

                Column {
                    Text(
                        "TTS Speech Rate: ${"%.2f".format(settings.speechRate)}x",
                        color = JarvisColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = settings.speechRate,
                        onValueChange = {
                            securityStore.updatePersona(settings.userHonorific, settings.conciseVoiceReplies, settings.autoSpeakReplies, it)
                        },
                        valueRange = 0.75f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = JarvisColors.GlowBlue,
                            activeTrackColor = JarvisColors.AccentPrimary,
                            inactiveTrackColor = JarvisColors.SurfaceElevated
                        )
                    )
                }

                PluginToggleRow(
                    icon = Icons.Rounded.VolumeUp,
                    label = "Procedural HUD Sound Effects",
                    checked = XosSfxEngine.enabledState,
                    tag = "toggle_sfx_enabled"
                ) { v ->
                    XosSfxEngine.setEnabled(context, v)
                    if (v) XosSfxEngine.play(XosSfxEvent.WAKE_CHIME, context)
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val langOptions = listOf(
                        "auto" to "Auto",
                        "en" to "English",
                        "hi" to "Hindi",
                        "hinglish" to "Hinglish"
                    )
                    Text(
                        "Speech Language (Whisper + Live Transcript)",
                        color = JarvisColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        langOptions.forEach { (id, label) ->
                            val selected = settings.speechLanguage.equals(id, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) JarvisColors.AccentBlue.copy(alpha = 0.28f) else Color(0xFF1E2434))
                                    .border(1.dp, if (selected) JarvisColors.AccentCyan else JarvisColors.SurfaceBorder, RoundedCornerShape(10.dp))
                                    .clickable { securityStore.updateSpeechLanguage(id) }
                                    .padding(horizontal = 6.dp, vertical = 9.dp)
                                    .testTag("speech_lang_$id"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) JarvisColors.AccentCyan else JarvisColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                PluginToggleRow(
                    icon = Icons.Rounded.Tune,
                    label = "Reduced Motion (Accessibility)",
                    checked = settings.reducedMotion,
                    tag = "toggle_reduced_motion"
                ) { v -> securityStore.updateReducedMotion(v) }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "HUD SFX Volume: ${(XosSfxEngine.volumeState * 100).toInt()}%",
                            color = JarvisColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Text(
                            "Preview Chime",
                            color = JarvisColors.AccentBlue,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { XosSfxEngine.play(XosSfxEvent.WAKE_CHIME, context) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Slider(
                        value = XosSfxEngine.volumeState,
                        onValueChange = { XosSfxEngine.setVolume(context, it) },
                        onValueChangeFinished = { XosSfxEngine.play(XosSfxEvent.LISTEN_PING, context) },
                        valueRange = 0f..1f,
                        enabled = XosSfxEngine.enabledState,
                        colors = SliderDefaults.colors(
                            thumbColor = JarvisColors.GlowBlue,
                            activeTrackColor = JarvisColors.AccentPrimary,
                            inactiveTrackColor = JarvisColors.SurfaceElevated
                        ),
                        modifier = Modifier.testTag("sfx_volume_slider")
                    )
                }
            }

            // Card 4: CONTEXT PRIVACY GATES
            Column(
                modifier = cardModifier,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.PrivacyTip, null, tint = JarvisColors.SuccessGreen, modifier = Modifier.size(24.dp))
                    Column {
                        Text("CONTEXT & PRIVACY GATES", color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text("Control which live signals Jarvis reads per prompt", color = JarvisColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                PluginToggleRow(Icons.Rounded.Memory, "Screen Content (Accessibility)", settings.contextPrivacy.shareScreen, "priv_screen") { v ->
                    securityStore.updateContextPrivacy { it.copy(shareScreen = v) }
                }
                PluginToggleRow(Icons.Rounded.Apps, "Clipboard Preview", settings.contextPrivacy.shareClipboard, "priv_clipboard") { v ->
                    securityStore.updateContextPrivacy { it.copy(shareClipboard = v) }
                }
                PluginToggleRow(Icons.Rounded.VideoFile, "Playing Media Track", settings.contextPrivacy.shareMedia, "priv_media") { v ->
                    securityStore.updateContextPrivacy { it.copy(shareMedia = v) }
                }
                PluginToggleRow(Icons.Rounded.Public, "Notifications Summary", settings.contextPrivacy.shareNotifications, "priv_notifs") { v ->
                    securityStore.updateContextPrivacy { it.copy(shareNotifications = v) }
                }
                PluginToggleRow(Icons.Rounded.Public, "Coarse Location", settings.contextPrivacy.shareLocation, "priv_location") { v ->
                    securityStore.updateContextPrivacy { it.copy(shareLocation = v) }
                }
                PluginToggleRow(Icons.Rounded.Apps, "Contacts Lookup", settings.contextPrivacy.shareContacts, "priv_contacts") { v ->
                    securityStore.updateContextPrivacy { it.copy(shareContacts = v) }
                }
            }

            // Card 5: PLUGINS & SKILLS (preserved testTags!)
            Column(
                modifier = cardModifier,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = JarvisColors.AccentBlue, modifier = Modifier.size(28.dp))
                    Column {
                        Text("PLUGINS & SKILLS", color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text("Manage active device tools & studio runners", color = JarvisColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                PluginToggleRow(Icons.Rounded.Apps, "App Launcher", settings.plugins.appLauncher, "plugin_app_launcher") { v ->
                    securityStore.updatePluginConfig { it.copy(appLauncher = v) }
                }
                PluginToggleRow(Icons.Rounded.Public, "Web Browser", settings.plugins.webBrowser, "plugin_web_browser") { v ->
                    securityStore.updatePluginConfig { it.copy(webBrowser = v) }
                }
                PluginToggleRow(Icons.Rounded.Palette, "Image Generation", settings.plugins.imageGen, "plugin_image_gen") { v ->
                    securityStore.updatePluginConfig { it.copy(imageGen = v) }
                }
                PluginToggleRow(Icons.Rounded.VideoFile, "FFmpeg Video", settings.plugins.ffmpegVideo, "plugin_ffmpeg") { v ->
                    securityStore.updatePluginConfig { it.copy(ffmpegVideo = v) }
                }
                PluginToggleRow(Icons.Rounded.Code, "Code WebView Runner", settings.plugins.codeWebView, "plugin_code_webview") { v ->
                    securityStore.updatePluginConfig { it.copy(codeWebView = v) }
                }
            }

            // Card 6: Custom System Prompt Addendum
            Column(
                modifier = cardModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("JARVIS CUSTOM PROMPT", color = JarvisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable { securityStore.updateSystemPrompt(DEFAULT_JARVIS_SYSTEM_PROMPT) }
                    ) {
                        Icon(Icons.Rounded.RestartAlt, null, tint = JarvisColors.AccentBlue, modifier = Modifier.size(16.dp))
                        Text("Reset", color = JarvisColors.AccentBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedTextField(
                    value = settings.systemPrompt,
                    onValueChange = { securityStore.updateSystemPrompt(it) },
                    minLines = 3,
                    maxLines = 6,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PluginToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = JarvisColors.AccentBlue, modifier = Modifier.size(20.dp))
            Text(label, color = JarvisColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = JarvisColors.TextPrimary,
                checkedTrackColor = JarvisColors.AccentPrimary,
                uncheckedThumbColor = JarvisColors.TextSecondary,
                uncheckedTrackColor = JarvisColors.BgDeep.copy(alpha = 0.72f),
                uncheckedBorderColor = JarvisColors.SurfaceBorder
            )
        )
    }
}
