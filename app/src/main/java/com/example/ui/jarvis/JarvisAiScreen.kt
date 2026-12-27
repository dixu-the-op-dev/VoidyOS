package com.example.ui.jarvis

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.FolaxChatMessage
import com.example.system.ai.JarvisAiService
import com.example.ui.components.bounceClick
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * J.A.R.V.I.S. (Just A Rather Very Intelligent System) Flagship Screen.
 * Replaces Folax with Tony Stark's iconic AI intelligence system:
 * - Animated Holographic Arc Reactor Core (rotational segmented rings, energy pulsing, particle emitter)
 * - Real-time Stark Tactical Telemetry (Battery, RAM, Storage, Overdrive protocols)
 * - Prompt bar with Mic voice comms & instant device protocol execution
 * - Elegant British butler voice persona ("At your service, sir.")
 */
@Composable
fun JarvisAiScreen(
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val jarvisService = remember { JarvisAiService(context) }
    val isThinking by jarvisService.isThinking.collectAsState()

    var inputText by remember { mutableStateOf("") }
    val chatMessages = remember { mutableStateListOf<FolaxChatMessage>() }
    val listState = rememberLazyListState()

    // Arc Reactor rotation & pulse animations
    val infiniteTransition = rememberInfiniteTransition(label = "arc_reactor")
    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_rot"
    )
    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_rot"
    )
    val corePulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    // Initial greeting if list is empty
    LaunchedEffect(Unit) {
        if (chatMessages.isEmpty()) {
            chatMessages.add(
                FolaxChatMessage(
                    role = "assistant",
                    content = "Good day, sir. J.A.R.V.I.S. is online, all systems nominal. How may I be of service to you today?"
                )
            )
        }
    }

    fun submitCommand(text: String) {
        if (text.isBlank()) return
        val userMsg = FolaxChatMessage(role = "user", content = text)
        chatMessages.add(userMsg)
        inputText = ""

        scope.launch {
            listState.animateScrollToItem((chatMessages.size - 1).coerceAtLeast(0))
            val result = jarvisService.sendMessage(text) {}
            chatMessages.add(result)
            listState.animateScrollToItem((chatMessages.size - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF040810),
                        Color(0xFF0A1120),
                        Color(0xFF060B14)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // 1. TOP BAR: Stark HUD Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0x1800E5FF), CircleShape)
                        .border(1.dp, Color(0x4000E5FF), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color(0xFF00E5FF)
                    )
                }

                // Center: Mode Selector
                Row(
                    modifier = Modifier
                        .background(Color(0x2200E5FF), RoundedCornerShape(20.dp))
                        .border(1.dp, Color(0x4000E5FF), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFF00E5FF), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "J.A.R.V.I.S. MARK-85",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Right: Online telemetry badge
                Row(
                    modifier = Modifier
                        .background(Color(0x2200E676), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0x6000E676), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(Color(0xFF00E676), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ACTIVE",
                        color = Color(0xFF00E676),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
            }

            // 2. SCROLLABLE BODY: Arc Reactor & Conversations
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ARC REACTOR HOLOGRAPHIC HERO
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Holographic Arc Reactor Canvas
                        Box(
                            modifier = Modifier
                                .size(170.dp)
                                .bounceClick {
                                    submitCommand("Check system telemetry and diagnostics")
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            ArcReactorCanvas(
                                outerRotation = outerRotation,
                                innerRotation = innerRotation,
                                corePulse = if (isThinking) corePulse * 1.25f else corePulse,
                                isThinking = isThinking
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "J.A.R.V.I.S.",
                            color = Color(0xFF00E5FF),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 3.sp
                        )

                        Text(
                            text = "JUST A RATHER VERY INTELLIGENT SYSTEM",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.5.sp
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Telemetry Pill
                        Text(
                            text = "[ STARK HUD: ONLINE • PROTOCOL: NOMINAL • SECURITY: ARMORED ]",
                            color = Color(0xFF7DD3FC),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp,
                            modifier = Modifier
                                .background(Color(0x1800E5FF), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // QUICK PROTOCOL ACTION BUTTONS
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "TACTICAL PROTOCOLS",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                StarkProtocolChip(
                                    icon = Icons.Default.Analytics,
                                    label = "Diagnostics",
                                    color = Color(0xFF00E5FF),
                                    onClick = { submitCommand("Run full system diagnostics and battery telemetry") }
                                )
                            }
                            item {
                                StarkProtocolChip(
                                    icon = Icons.Default.FlashlightOn,
                                    label = "Protocol Lumos",
                                    color = Color(0xFFFFD700),
                                    onClick = { submitCommand("Toggle flashlight torch illumination") }
                                )
                            }
                            item {
                                StarkProtocolChip(
                                    icon = Icons.Default.Bolt,
                                    label = "Overdrive",
                                    color = Color(0xFFFF5252),
                                    onClick = { submitCommand("Engage Arc Reactor Overdrive and HyperCharge") }
                                )
                            }
                            item {
                                StarkProtocolChip(
                                    icon = Icons.Default.VolumeOff,
                                    label = "Stealth Mode",
                                    color = Color(0xFFB388FF),
                                    onClick = { submitCommand("Mute audio and activate stealth mode") }
                                )
                            }
                            item {
                                StarkProtocolChip(
                                    icon = Icons.Default.Security,
                                    label = "Defense Matrix",
                                    color = Color(0xFF69F0AE),
                                    onClick = { submitCommand("Who are you, Jarvis?") }
                                )
                            }
                        }
                    }
                }

                // CONVERSATION STREAM
                items(chatMessages) { message ->
                    JarvisMessageBubble(message = message)
                }

                if (isThinking) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color(0xFF00E5FF),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Calibrating neural matrix, sir...",
                                color = Color(0xFF00E5FF).copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // 3. BOTTOM COMMAND INPUT BAR
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F1A2E), RoundedCornerShape(28.dp))
                        .border(1.dp, Color(0x5500E5FF), RoundedCornerShape(28.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Arc reactor small icon
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0x2200E5FF), CircleShape)
                            .border(1.dp, Color(0x6600E5FF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Jarvis Core",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "Give an order, sir...",
                                color = Color.White.copy(alpha = 0.45f),
                                fontSize = 14.sp
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitCommand(inputText) })
                    )

                    // Mic voice comms button
                    IconButton(
                        onClick = {
                            submitCommand("Jarvis, report status and confirm comms are live.")
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0x2200E5FF), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Comms",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Execute Send button
                    IconButton(
                        onClick = { submitCommand(inputText) },
                        modifier = Modifier
                            .size(38.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF00E5FF), Color(0xFF0091EA))
                                ),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Transmit",
                            tint = Color(0xFF040810),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated Arc Reactor Canvas with rotating outer cog segments,
 * counter-rotating gold containment nodes, and pulsing cyan energy core.
 */
@Composable
private fun ArcReactorCanvas(
    outerRotation: Float,
    innerRotation: Float,
    corePulse: Float,
    isThinking: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension / 2f - 4.dp.toPx()

        // 1. Outer cyan glow ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x4000E5FF), Color.Transparent),
                center = center,
                radius = maxRadius
            ),
            radius = maxRadius,
            center = center
        )

        // 2. Rotating outer segmented ring
        rotate(outerRotation, pivot = center) {
            val segments = 12
            for (i in 0 until segments) {
                val startAngle = i * (360f / segments)
                drawArc(
                    color = Color(0xFF00E5FF).copy(alpha = if (i % 2 == 0) 0.9f else 0.4f),
                    startAngle = startAngle,
                    sweepAngle = 18f,
                    useCenter = false,
                    topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                    size = Size(maxRadius * 2, maxRadius * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // 3. Middle gold coil nodes (counter-rotating)
        val middleRadius = maxRadius * 0.72f
        drawCircle(
            color = Color(0x3300E5FF),
            radius = middleRadius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx())
        )

        rotate(innerRotation, pivot = center) {
            val coils = 10
            for (i in 0 until coils) {
                val angleRad = Math.toRadians((i * (360.0 / coils)).toDouble())
                val nodeX = center.x + (middleRadius * cos(angleRad)).toFloat()
                val nodeY = center.y + (middleRadius * sin(angleRad)).toFloat()

                // Gold node
                drawCircle(
                    color = Color(0xFFFFD700),
                    radius = 3.5.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
                // Cyan connection tick
                drawLine(
                    color = Color(0x9900E5FF),
                    start = Offset(nodeX, nodeY),
                    end = center,
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        // 4. Central Energy Core
        val coreRadius = (maxRadius * 0.44f) * corePulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    Color(0xFF00E5FF),
                    Color(0xFF0091EA),
                    Color(0x000A192F)
                ),
                center = center,
                radius = coreRadius
            ),
            radius = coreRadius,
            center = center
        )

        // Inner triangular arc glyph
        val triRadius = coreRadius * 0.6f
        val path = Path().apply {
            val a1 = Math.toRadians(-90.0)
            val a2 = Math.toRadians(30.0)
            val a3 = Math.toRadians(150.0)
            moveTo(center.x + (triRadius * cos(a1)).toFloat(), center.y + (triRadius * sin(a1)).toFloat())
            lineTo(center.x + (triRadius * cos(a2)).toFloat(), center.y + (triRadius * sin(a2)).toFloat())
            lineTo(center.x + (triRadius * cos(a3)).toFloat(), center.y + (triRadius * sin(a3)).toFloat())
            close()
        }
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.9f),
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

/**
 * Stark Tactical Protocol Chip Button.
 */
@Composable
private fun StarkProtocolChip(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .background(Color(0xFF0E1726), RoundedCornerShape(20.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Chat bubble styled with Stark holographic telemetry formatting.
 */
@Composable
private fun JarvisMessageBubble(message: FolaxChatMessage) {
    val isUser = message.role == "user"

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
        ) {
            if (!isUser) {
                // J.A.R.V.I.S. Avatar
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(Color(0x2200E5FF), CircleShape)
                        .border(1.dp, Color(0xFF00E5FF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "J.A.R.V.I.S.",
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 18.dp
                        )
                    )
                    .background(
                        if (isUser) Color(0xFF1E293B) else Color(0xFF0C1422)
                    )
                    .border(
                        1.dp,
                        if (isUser) Color(0x33FFFFFF) else Color(0x5500E5FF),
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 18.dp
                        )
                    )
                    .padding(14.dp)
            ) {
                Column {
                    if (!isUser) {
                        Text(
                            text = "J.A.R.V.I.S.",
                            color = Color(0xFF00E5FF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    Text(
                        text = message.content,
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}
