package com.example.ui.home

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
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.LauncherAppInfo
import com.example.ui.components.SquircleShape
import com.example.ui.components.bounceClick
import com.example.ui.components.glass.LiquidGlassSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Section 10.4 Search Pill
 * 347dp wide, 52dp height, fully rounded, white 92% background, multicolor G mark, mic, lens
 */
@Composable
fun SearchPill(
    onClick: () -> Unit,
    onMic: () -> Unit,
    onLens: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.92f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Original multi-color "G" mark
        Text(
            text = "G",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(
                brush = Brush.sweepGradient(
                    listOf(
                        Color(0xFF4285F4),
                        Color(0xFF34A853),
                        Color(0xFFFBBC05),
                        Color(0xFFEA4335),
                        Color(0xFF4285F4)
                    )
                )
            )
        )
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = "Voice search",
            tint = Color(0xFF4285F4),
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onMic)
        )
        Spacer(Modifier.width(16.dp))
        Icon(
            imageVector = Icons.Outlined.CameraAlt,
            contentDescription = "Google Lens",
            tint = Color(0xFFEA4335),
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onLens)
        )
    }
}

/**
 * "Light" Widget 2x2:
 * Dark glass rounded square with a dot-matrix LED cat pattern and a round power button that truly toggles the torch.
 */
@Composable
fun XosLightWidget(
    isTorchOn: Boolean,
    onToggleTorch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .size(162.dp)
                .clickable { onToggleTorch() },
            cornerRadius = 28.dp,
            glassTint = Color(0x3E121824)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Dot matrix LED Cat pattern
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 44.dp)
                ) {
                    val dotColor = if (isTorchOn) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.45f)
                    val activeColor = if (isTorchOn) Color(0xFF76FF03) else Color.White.copy(alpha = 0.85f)

                    // 12x10 dot matrix grid representation of cat silhouette
                    val catGrid = arrayOf(
                        "  *       *  ",
                        " ***     *** ",
                        "*****   *****",
                        "*************",
                        " *********** ",
                        "  *********  ",
                        "   *******   ",
                        "    *****    "
                    )

                    val cellW = size.width / 13f
                    val cellH = size.height / 9f

                    for (r in catGrid.indices) {
                        val rowStr = catGrid[r]
                        for (c in rowStr.indices) {
                            if (rowStr[c] == '*') {
                                drawCircle(
                                    color = if (r in 1..3 && (c == 2 || c == 10)) activeColor else dotColor,
                                    radius = 2.4.dp.toPx(),
                                    center = Offset((c + 0.5f) * cellW, (r + 0.5f) * cellH)
                                )
                            }
                        }
                    }
                }

                // Power Toggle Button in bottom right
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isTorchOn) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.22f))
                        .clickable { onToggleTorch() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = "Torch Power",
                        tint = if (isTorchOn) Color(0xFF0D1B2A) else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Light",
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

/**
 * "AI Suggestions" Folder-Widget 2x2:
 * 2x2 container (radius 28dp) with 4 usage-ranked real apps, label below.
 * Tapping the card or label opens the full interactive AI Suggestions folder.
 */
@Composable
fun XosAiSuggestionsFolderWidget(
    apps: List<LauncherAppInfo>,
    onAppClick: (LauncherAppInfo) -> Unit,
    onOpenFolder: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val topApps = apps.take(4)
    val squircle = remember { SquircleShape(5f) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .size(162.dp)
                .clickable { onOpenFolder() },
            cornerRadius = 28.dp,
            glassTint = Color(0x351F2433)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    topApps.getOrNull(0)?.let { app ->
                        MiniFolderAppItem(app = app, shape = squircle, onClick = { onAppClick(app) })
                    }
                    topApps.getOrNull(1)?.let { app ->
                        MiniFolderAppItem(app = app, shape = squircle, onClick = { onAppClick(app) })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    topApps.getOrNull(2)?.let { app ->
                        MiniFolderAppItem(app = app, shape = squircle, onClick = { onAppClick(app) })
                    }
                    topApps.getOrNull(3)?.let { app ->
                        MiniFolderAppItem(app = app, shape = squircle, onClick = { onAppClick(app) })
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "AI Suggestions",
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.clickable { onOpenFolder() }
        )
    }
}

@Composable
private fun MiniFolderAppItem(
    app: LauncherAppInfo,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(shape)
            .then(if (!app.isAdaptive) Modifier.background(Color.White) else Modifier.background(Color(0x28FFFFFF)))
            .bounceClick { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (app.iconBitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = app.iconBitmap.asImageBitmap(),
                contentDescription = app.label,
                modifier = Modifier.fillMaxSize(if (!app.isAdaptive) 0.72f else 1f)
            )
        } else {
            Text(
                text = app.label.take(1),
                color = if (!app.isAdaptive) Color(0xFF1E2430) else Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * XOS 16 Page 2 Clock Widgets:
 * [Analog clock widget 2x2][Digital clock widget 2x2]
 */
@Composable
fun XosDualClockRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentTime = Date()
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    val dayFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left: Analog Clock Widget (2x2)
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiquidGlassSurface(
                modifier = Modifier
                    .size(162.dp)
                    .clickable { onClick() },
                cornerRadius = 28.dp,
                glassTint = Color(0x351F2433)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .background(Color(0xF5FFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                            val center = Offset(size.width / 2, size.height / 2)
                            val radius = size.width / 2

                            for (i in 0 until 12) {
                                val angle = Math.toRadians((i * 30).toDouble())
                                val start = Offset(
                                    (center.x + (radius - 6.dp.toPx()) * sin(angle)).toFloat(),
                                    (center.y - (radius - 6.dp.toPx()) * cos(angle)).toFloat()
                                )
                                val end = Offset(
                                    (center.x + radius * sin(angle)).toFloat(),
                                    (center.y - radius * cos(angle)).toFloat()
                                )
                                drawLine(
                                    color = Color(0xFF757575),
                                    start = start,
                                    end = end,
                                    strokeWidth = 1.8.dp.toPx()
                                )
                            }

                            val cal = java.util.Calendar.getInstance()
                            val hour = cal.get(java.util.Calendar.HOUR)
                            val minute = cal.get(java.util.Calendar.MINUTE)

                            val hourAngle = Math.toRadians(((hour + minute / 60f) * 30).toDouble())
                            val hourEnd = Offset(
                                (center.x + (radius * 0.48f) * sin(hourAngle)).toFloat(),
                                (center.y - (radius * 0.48f) * cos(hourAngle)).toFloat()
                            )
                            drawLine(Color(0xFF212121), center, hourEnd, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)

                            val minAngle = Math.toRadians((minute * 6).toDouble())
                            val minEnd = Offset(
                                (center.x + (radius * 0.72f) * sin(minAngle)).toFloat(),
                                (center.y - (radius * 0.72f) * cos(minAngle)).toFloat()
                            )
                            drawLine(Color(0xFF212121), center, minEnd, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)

                            drawCircle(Color(0xFFFF6D00), radius = 3.5.dp.toPx(), center = center)
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Clock",
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Normal
            )
        }

        // Right: Digital Clock Widget (2x2, white rounded-square card, bold condensed black digits, date "Sat, Apr 4")
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(162.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xF0FFFFFF))
                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(28.dp))
                    .clickable { onClick() }
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = dayFormat.format(currentTime),
                        color = Color(0xFF616161),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = timeFormat.format(currentTime),
                        color = Color(0xFF111111),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.5).sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "🌤 24°C",
                        color = Color(0xFF757575),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Clock",
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}

/**
 * Alternate Huge Outlined-Glass Clock ("06:09" from Screenshot 2)
 */
@Composable
fun XosOutlinedClockWidget(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentTime = Date()
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = timeFormat.format(currentTime),
            fontSize = 72.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.88f),
            letterSpacing = (-2).sp
        )
    }
}
