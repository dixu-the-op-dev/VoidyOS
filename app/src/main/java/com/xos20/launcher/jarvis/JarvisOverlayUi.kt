package com.xos20.launcher.jarvis

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.RuntimeShader
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val SIRI_EDGE_WAVE_AGSL = """
uniform float2 uSize;
uniform float uTime;
uniform float uAudio;
uniform float uFadeIn;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uSize, float2(1.0));
    float2 p = uv - 0.5;
    float edgeX = min(uv.x, 1.0 - uv.x);
    float edgeY = min(uv.y, 1.0 - uv.y);
    float edgeDist = min(edgeX, edgeY);

    float waveA = sin(uv.x * 11.0 + uTime * 2.6) * cos(uv.y * 9.0 - uTime * 2.1);
    float waveB = sin((uv.x + uv.y) * 14.0 - uTime * 3.4);
    float ripple = (waveA * 0.55 + waveB * 0.45) * (0.008 + uAudio * 0.014);

    float thickness = 0.036 + uAudio * 0.022 + ripple;
    float glow = smoothstep(thickness * 1.9, 0.0, edgeDist);
    float core = smoothstep(thickness * 0.45, 0.0, edgeDist);

    float angle = atan(p.y, p.x) + uTime * 1.15;
    half3 cyan = half3(0.56, 0.76, 1.0);
    half3 blue = half3(0.18, 0.48, 1.0);
    half3 navyGlow = half3(0.36, 0.66, 1.0);

    float mix1 = 0.5 + 0.5 * sin(angle * 2.0);
    float mix2 = 0.5 + 0.5 * cos(angle * 3.0 - uTime * 1.6);
    half3 col = mix(blue, navyGlow, mix1);
    col = mix(col, cyan, mix2 * 0.65);

    float alpha = clamp((glow * 0.72 + core * 0.95) * uFadeIn, 0.0, 1.0);
    return half4(col * alpha + half3(core * 0.35 * uFadeIn), alpha);
}
"""

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JarvisEdgeGlowOverlay(
    statusText: String,
    rmsNormalized: Float,
    isMicMuted: Boolean,
    isListening: Boolean,
    voiceState: JarvisVoiceState = if (isListening) JarvisVoiceState.LISTENING else JarvisVoiceState.IDLE,
    pendingConfirmation: PendingToolConfirmation? = null,
    activeSteps: List<JarvisStepChip> = emptyList(),
    transcriptWords: List<TWord> = emptyList(),
    reducedMotion: Boolean = false,
    actingStripText: String? = null,
    liveRouteLabel: String = "",
    wakeTrigger: Int = 0,
    isDismissing: Boolean = false,
    hasError: Boolean = false,
    onConfirmTool: (Boolean) -> Unit = {},
    onToggleMute: () -> Unit,
    onPushToTalkChange: (Boolean) -> Unit = {},
    onInterruptStop: () -> Unit,
    onSwitchToKeyboard: () -> Unit,
    onClose: () -> Unit,
    onStartVoiceIfPermitted: () -> Unit
) {
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartVoiceIfPermitted()
    }

    val edgeIntro = remember { Animatable(0f) }
    val scrimRise = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        edgeIntro.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 420f))
        delay(240L)
        scrimRise.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 420f))
        val hasAudioPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPerm) {
            onStartVoiceIfPermitted()
        } else {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val smoothRms by animateFloatAsState(
        targetValue = rmsNormalized.coerceIn(0.05f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "jarvis_rms"
    )

    val inf = rememberInfiniteTransition(label = "jarvis_edge_inf")
    val waveTime by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat() * 4f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "jarvis_wave_t"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() }
            .testTag("jarvis_home_overlay")
    ) {
        val progress = scrimRise.value
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress }
                .background(
                    Brush.verticalGradient(
                        0.00f to JarvisColors.BgDeep.copy(alpha = 0.28f * progress),
                        0.38f to JarvisColors.BgDeep.copy(alpha = 0.45f * progress),
                        0.56f to JarvisColors.BgMid.copy(alpha = 0.88f * progress),
                        1.00f to JarvisColors.BgDeep.copy(alpha = 0.96f * progress)
                    )
                )
        )

        PerimeterEdgeWaveGlow(
            waveTime = waveTime,
            audioLevel = smoothRms,
            introAlpha = edgeIntro.value,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = progress
                    translationY = (1f - progress) * 90f
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(visible = pendingConfirmation != null) {
                pendingConfirmation?.let { conf ->
                    OverlayConfirmationBanner(conf = conf, onDecision = onConfirmTool)
                    Spacer(Modifier.height(12.dp))
                }
            }

            if (activeSteps.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    activeSteps.takeLast(4).forEach { step ->
                        Box(
                            modifier = Modifier
                                .liquidGlass(Glass.Jarvis, CircleShape)
                                .background(JarvisColors.GlassTint, CircleShape)
                                .border(1.dp, JarvisColors.SurfaceBorder, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(step.label, color = JarvisColors.GlowBlue, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            val orbMotion = remember(voiceState, activeSteps, hasError) {
                resolveOrbMotionState(voiceState, activeSteps, hasError)
            }
            val runningTools = remember(activeSteps) {
                activeSteps.count { it.status == "running" }
            }

            JarvisOrb(
                size = 200.dp,
                motionState = orbMotion,
                rmsNormalized = smoothRms,
                isMicMuted = isMicMuted,
                activeToolCount = runningTools,
                wakeTrigger = wakeTrigger,
                isDismissing = isDismissing,
                showHalo = true,
                enableWakeTextMorph = true,
                testTagName = "overlay_jarvis_orb",
                onTap = {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) onToggleMute() else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onDoubleTap = onSwitchToKeyboard,
                onPushToTalkChange = onPushToTalkChange
            )

            Spacer(Modifier.height(14.dp))

            if (!actingStripText.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .liquidGlass(Glass.Jarvis, CircleShape)
                        .background(JarvisColors.AccentPrimary.copy(alpha = 0.24f), CircleShape)
                        .border(1.dp, JarvisColors.GlowBlue.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = actingStripText,
                        color = JarvisColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Stop",
                        color = JarvisColors.ErrorRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onInterruptStop)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            if (transcriptWords.isNotEmpty()) {
                LiveTranscript(
                    words = transcriptWords,
                    isListening = isListening,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                )
            } else {
                Text(
                    text = statusText.ifBlank { "At your service." },
                    color = if (hasError) JarvisColors.ErrorRed else JarvisColors.TextPrimary,
                    fontSize = if (hasError) 15.sp else 20.sp,
                    fontWeight = if (hasError) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            LiveWaveformBar(
                rmsNormalized = smoothRms,
                active = isListening || voiceState == JarvisVoiceState.SPEAKING,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OverlayCircleButton(
                    icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (isMicMuted) "Unmute Mic" else "Mute Mic",
                    highlighted = isMicMuted,
                    tag = "overlay_mute_btn",
                    onClick = onToggleMute
                )
                OverlayCircleButton(
                    icon = Icons.Rounded.Stop,
                    contentDescription = "Interrupt or Stop",
                    highlighted = false,
                    tag = "overlay_stop_btn",
                    onClick = onInterruptStop
                )
                OverlayCircleButton(
                    icon = Icons.Rounded.Keyboard,
                    contentDescription = "Switch to Keyboard",
                    highlighted = false,
                    tag = "overlay_keyboard_btn",
                    onClick = onSwitchToKeyboard
                )
                OverlayCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close Jarvis Overlay",
                    highlighted = false,
                    tag = "overlay_close_btn",
                    onClick = onClose
                )
            }
        }
    }
}

@Composable
private fun OverlayConfirmationBanner(
    conf: PendingToolConfirmation,
    onDecision: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(Glass.Jarvis, RoundedCornerShape(16.dp))
            .background(JarvisColors.GlassTint, RoundedCornerShape(16.dp))
            .border(1.dp, JarvisColors.WarningAmber.copy(0.65f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Shield, null, tint = JarvisColors.WarningAmber, modifier = Modifier.size(18.dp))
            Text("${conf.risk.label}: ${conf.previewTitle}", color = JarvisColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
        Text(conf.previewDetails, color = JarvisColors.TextSecondary, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { onDecision(false) },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                border = BorderStroke(1.dp, JarvisColors.ErrorRed.copy(alpha = 0.65f))
            ) { Text("Deny", color = JarvisColors.ErrorRed, fontWeight = FontWeight.SemiBold) }
            Button(
                onClick = { onDecision(true) },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.AccentPrimary)
            ) { Text("Approve", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun OverlayCircleButton(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val bgColor = if (highlighted) JarvisColors.AccentPrimary.copy(alpha = 0.42f) else JarvisColors.GlassTint
    val rimColor = if (highlighted) JarvisColors.GlowBlue else JarvisColors.SurfaceBorder
    Box(
        modifier = Modifier
            .size(56.dp)
            .shadow(10.dp, CircleShape, ambientColor = JarvisColors.AccentBlue.copy(0.35f))
            .liquidGlass(Glass.Jarvis, CircleShape)
            .background(bgColor, CircleShape)
            .border(1.1.dp, rimColor, CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = JarvisColors.TextPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun PerimeterEdgeWaveGlow(
    waveTime: Float,
    audioLevel: Float,
    introAlpha: Float,
    modifier: Modifier = Modifier
) {
    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SIRI_EDGE_WAVE_AGSL) }.getOrNull()
        } else null
    }

    Canvas(modifier = modifier) {
        if (introAlpha <= 0.01f) return@Canvas
        val cornerPx = 34.dp.toPx()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            shader.setFloatUniform("uSize", size.width, size.height)
            shader.setFloatUniform("uTime", waveTime)
            shader.setFloatUniform("uAudio", audioLevel)
            shader.setFloatUniform("uFadeIn", introAlpha)
            drawRect(brush = ShaderBrush(shader))
        }

        val rotX = cos(waveTime * 0.7f) * size.width * 0.25f
        val rotY = sin(waveTime * 0.55f) * size.height * 0.25f
        val haloBrush = Brush.linearGradient(
            colors = listOf(
                JarvisColors.GlowBlue.copy(alpha = (0.78f + audioLevel * 0.2f) * introAlpha),
                JarvisColors.AccentPrimary.copy(alpha = 0.88f * introAlpha),
                JarvisColors.AccentBlue.copy(alpha = 0.90f * introAlpha),
                JarvisColors.GlowBlue.copy(alpha = 0.82f * introAlpha)
            ),
            start = Offset(rotX, rotY),
            end = Offset(size.width - rotX, size.height - rotY)
        )

        val outerStrokeWidth = (18.dp.toPx() + audioLevel * 12.dp.toPx())
        drawRoundRect(
            brush = haloBrush,
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = outerStrokeWidth),
            alpha = 0.28f * introAlpha
        )
        drawRoundRect(
            brush = haloBrush,
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = 4.5.dp.toPx() + audioLevel * 2.5.dp.toPx()),
            alpha = 0.92f * introAlpha
        )
    }
}

/**
 * Compatibility wrapper delegating to the 3D White Fibonacci Particle [JarvisOrb].
 */
@Composable
fun JarvisEnergyOrb(
    size: Dp,
    rmsNormalized: Float,
    isActive: Boolean,
    showConcentricRings: Boolean,
    modifier: Modifier = Modifier,
    voiceState: JarvisVoiceState = if (isActive) JarvisVoiceState.LISTENING else JarvisVoiceState.IDLE,
    onClick: (() -> Unit)? = null
) {
    JarvisOrb(
        size = size,
        motionState = resolveOrbMotionState(voiceState),
        rmsNormalized = rmsNormalized,
        modifier = modifier,
        showHalo = showConcentricRings,
        enableWakeTextMorph = false,
        onTap = onClick
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JarvisFullVoiceOverlay(
    statusText: String,
    rmsNormalized: Float,
    isMicMuted: Boolean,
    isListening: Boolean,
    voiceState: JarvisVoiceState = if (isListening) JarvisVoiceState.LISTENING else JarvisVoiceState.IDLE,
    pendingConfirmation: PendingToolConfirmation? = null,
    activeSteps: List<JarvisStepChip> = emptyList(),
    transcriptWords: List<TWord> = emptyList(),
    reducedMotion: Boolean = false,
    actingStripText: String? = null,
    liveRouteLabel: String = "",
    wakeTrigger: Int = 0,
    isDismissing: Boolean = false,
    hasError: Boolean = false,
    onConfirmTool: (Boolean) -> Unit = {},
    onToggleMute: () -> Unit,
    onPushToTalkChange: (Boolean) -> Unit = {},
    onInterruptStop: () -> Unit,
    onCloseToChat: () -> Unit,
    onStartVoiceIfPermitted: () -> Unit
) {
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartVoiceIfPermitted()
    }

    LaunchedEffect(Unit) {
        val hasAudioPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPerm) onStartVoiceIfPermitted() else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val smoothRms by animateFloatAsState(
        targetValue = rmsNormalized.coerceIn(0.06f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "voice_full_rms"
    )
    val motionState = remember(voiceState, activeSteps, hasError) {
        resolveOrbMotionState(voiceState, activeSteps, hasError)
    }
    val runningTools = remember(activeSteps) {
        activeSteps.count { it.status == "running" }
    }

    JarvisHudBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .testTag("jarvis_full_voice"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when (voiceState) {
                        JarvisVoiceState.LISTENING -> "J.A.R.V.I.S. // LISTENING"
                        JarvisVoiceState.TRANSCRIBING -> "J.A.R.V.I.S. // WHISPER STT"
                        JarvisVoiceState.THINKING -> "J.A.R.V.I.S. // ANALYZING"
                        JarvisVoiceState.SPEAKING -> "J.A.R.V.I.S. // SPEAKING"
                        JarvisVoiceState.IDLE -> "J.A.R.V.I.S. // STANDBY"
                    },
                    color = JarvisColors.AccentBlue,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                if (activeSteps.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeSteps.takeLast(4).forEach { s ->
                            Box(
                                modifier = Modifier
                                    .liquidGlass(Glass.Jarvis, CircleShape)
                                    .background(JarvisColors.GlassTint, CircleShape)
                                    .border(1.dp, JarvisColors.SurfaceBorder, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(s.label, color = JarvisColors.TextPrimary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            JarvisOrb(
                size = 260.dp,
                motionState = motionState,
                rmsNormalized = smoothRms,
                isMicMuted = isMicMuted,
                activeToolCount = runningTools,
                wakeTrigger = wakeTrigger,
                isDismissing = isDismissing,
                showHalo = true,
                enableWakeTextMorph = true,
                testTagName = "jarvis_full_voice_orb",
                onTap = onToggleMute,
                onDoubleTap = onCloseToChat,
                onPushToTalkChange = onPushToTalkChange
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AnimatedVisibility(visible = !actingStripText.isNullOrBlank()) {
                    actingStripText?.let { strip ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(Glass.Jarvis, CircleShape)
                                .background(JarvisColors.AccentPrimary.copy(alpha = 0.25f), CircleShape)
                                .border(1.dp, JarvisColors.GlowBlue.copy(alpha = 0.55f), CircleShape)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strip,
                                color = JarvisColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Stop",
                                color = JarvisColors.ErrorRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onInterruptStop)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("voice_acting_stop_btn")
                            )
                        }
                    }
                }
                AnimatedVisibility(visible = pendingConfirmation != null) {
                    pendingConfirmation?.let { conf ->
                        OverlayConfirmationBanner(conf = conf, onDecision = onConfirmTool)
                    }
                }
                if (transcriptWords.isNotEmpty()) {
                    LiveTranscript(
                        words = transcriptWords,
                        isListening = isListening,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    )
                } else {
                    Text(
                        text = statusText.ifBlank { "Listening..." },
                        color = if (hasError) JarvisColors.ErrorRed else JarvisColors.TextPrimary,
                        fontSize = if (hasError) 16.sp else 20.sp,
                        lineHeight = 24.sp,
                        fontWeight = if (hasError) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                LiveWaveformBar(
                    rmsNormalized = smoothRms,
                    active = isListening || voiceState == JarvisVoiceState.SPEAKING,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                if (liveRouteLabel.isNotBlank()) {
                    Text(
                        text = liveRouteLabel,
                        color = JarvisColors.TextMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceLabeledActionButton(
                    icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    label = if (isMicMuted) "Unmute" else "Mute Mic",
                    onClick = onToggleMute
                )
                VoiceLabeledActionButton(
                    icon = Icons.Rounded.Stop,
                    label = "Interrupt/Stop",
                    onClick = onInterruptStop
                )
                VoiceLabeledActionButton(
                    icon = Icons.Rounded.Close,
                    label = "Console",
                    onClick = onCloseToChat
                )
            }
        }
    }
}

@Composable
private fun VoiceLabeledActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .liquidGlass(Glass.Jarvis, CircleShape)
                .background(JarvisColors.GlassTint, CircleShape)
                .border(1.dp, JarvisColors.SurfaceBorder, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = JarvisColors.TextPrimary,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(label, color = JarvisColors.TextSecondary, fontSize = 12.5.sp)
    }
}
