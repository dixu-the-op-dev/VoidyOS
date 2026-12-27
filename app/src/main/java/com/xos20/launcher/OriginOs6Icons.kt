package com.xos20.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

/**
 * Custom vector icons crafted to match OriginOS 6 Control Centre silhouettes 1:1.
 * Zero bitmap allocations, crisp at any density and refresh rate.
 */

@Composable
fun OriginMobileDataIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.115f
        val leftX = w * 0.34f
        val rightX = w * 0.66f
        val topY = h * 0.20f
        val botY = h * 0.80f

        // Left shaft pointing DOWN
        drawLine(
            color = tint,
            start = Offset(leftX, topY + sw * 0.3f),
            end = Offset(leftX, botY - sw * 0.5f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        val downHead = Path().apply {
            moveTo(leftX - w * 0.18f, botY - h * 0.19f)
            lineTo(leftX, botY)
            lineTo(leftX + w * 0.18f, botY - h * 0.19f)
        }
        drawPath(
            path = downHead,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Right shaft pointing UP
        drawLine(
            color = tint,
            start = Offset(rightX, botY - sw * 0.3f),
            end = Offset(rightX, topY + sw * 0.5f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        val upHead = Path().apply {
            moveTo(rightX - w * 0.18f, topY + h * 0.19f)
            lineTo(rightX, topY)
            lineTo(rightX + w * 0.18f, topY + h * 0.19f)
        }
        drawPath(
            path = upHead,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun OriginVibrateIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val phoneW = w * 0.38f
        val phoneH = h * 0.68f
        drawRoundRect(
            color = tint,
            topLeft = Offset((w - phoneW) / 2f, (h - phoneH) / 2f),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        val barStroke = w * 0.075f
        // Inner vertical wave bars
        val innerGap = w * 0.12f
        val innerH = h * 0.42f
        drawLine(tint, Offset(innerGap, (h - innerH) / 2f), Offset(innerGap, (h + innerH) / 2f), barStroke, StrokeCap.Round)
        drawLine(tint, Offset(w - innerGap, (h - innerH) / 2f), Offset(w - innerGap, (h + innerH) / 2f), barStroke, StrokeCap.Round)
        // Outer shorter wave bars
        val outerGap = w * 0.22f
        val outerH = h * 0.24f
        drawLine(tint, Offset(w * 0.5f - phoneW * 0.5f - outerGap * 0.52f, (h - outerH) / 2f), Offset(w * 0.5f - phoneW * 0.5f - outerGap * 0.52f, (h + outerH) / 2f), barStroke * 0.85f, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.5f + phoneW * 0.5f + outerGap * 0.52f, (h - outerH) / 2f), Offset(w * 0.5f + phoneW * 0.5f + outerGap * 0.52f, (h + outerH) / 2f), barStroke * 0.85f, StrokeCap.Round)
    }
}

@Composable
fun OriginAutoBrightnessIcon(
    tint: Color,
    size: Dp,
    showAutoLetter: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val ringR = w * 0.245f
            val stroke = w * 0.072f
            drawCircle(
                color = tint,
                radius = ringR,
                center = Offset(cx, cy),
                style = Stroke(width = stroke)
            )
            // 8 clean rounded sun rays radiating outward
            val rayInner = w * 0.35f
            val rayOuter = w * 0.455f
            for (i in 0 until 8) {
                rotate(degrees = i * 45f, pivot = Offset(cx, cy)) {
                    drawLine(
                        color = tint,
                        start = Offset(cx, cy - rayInner),
                        end = Offset(cx, cy - rayOuter),
                        strokeWidth = stroke * 1.05f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        if (showAutoLetter) {
            Text(
                text = "A",
                color = tint,
                fontSize = (size.value * 0.31f).sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = (size.value * 0.31f).sp
            )
        }
    }
}

@Composable
fun OriginCastOutputIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.62f
        val sw = w * 0.085f
        // Center dot
        drawCircle(color = tint, radius = w * 0.08f, center = Offset(cx, cy))
        // Inner radar arc
        val r1 = w * 0.24f
        drawArc(
            color = tint,
            startAngle = 150f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(cx - r1, cy - r1),
            size = Size(r1 * 2f, r1 * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        // Outer radar arc
        val r2 = w * 0.40f
        drawArc(
            color = tint,
            startAngle = 148f,
            sweepAngle = 244f,
            useCenter = false,
            topLeft = Offset(cx - r2, cy - r2),
            size = Size(r2 * 2f, r2 * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun OriginAutoRotateIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val sw = w * 0.07f

        // Tilted rounded phone body
        rotate(degrees = -42f, pivot = Offset(cx, cy)) {
            val pw = w * 0.34f
            val ph = h * 0.56f
            drawRoundRect(
                color = tint,
                topLeft = Offset(cx - pw / 2f, cy - ph / 2f),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
        }

        // Top-right rotation arc
        val r = w * 0.40f
        drawArc(
            color = tint,
            startAngle = 258f,
            sweepAngle = 74f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        // Bottom-left rotation arc
        drawArc(
            color = tint,
            startAngle = 78f,
            sweepAngle = 74f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun OriginHotspotIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.56f
        val sw = w * 0.085f
        drawCircle(color = tint, radius = w * 0.09f, center = Offset(cx, cy))
        val r1 = w * 0.24f
        drawArc(
            color = tint,
            startAngle = 148f,
            sweepAngle = 244f,
            useCenter = false,
            topLeft = Offset(cx - r1, cy - r1),
            size = Size(r1 * 2f, r1 * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        val r2 = w * 0.39f
        drawArc(
            color = tint,
            startAngle = 142f,
            sweepAngle = 256f,
            useCenter = false,
            topLeft = Offset(cx - r2, cy - r2),
            size = Size(r2 * 2f, r2 * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun OriginDeviceHomeIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.095f
        val house = Path().apply {
            moveTo(w * 0.5f, h * 0.16f)
            lineTo(w * 0.18f, h * 0.44f)
            lineTo(w * 0.18f, h * 0.78f)
            quadraticTo(w * 0.18f, h * 0.84f, w * 0.25f, h * 0.84f)
            lineTo(w * 0.75f, h * 0.84f)
            quadraticTo(w * 0.82f, h * 0.84f, w * 0.82f, h * 0.78f)
            lineTo(w * 0.82f, h * 0.44f)
            close()
        }
        drawPath(
            path = house,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Subtle door cutout inside bottom
        val doorW = w * 0.20f
        val doorH = h * 0.26f
        drawRoundRect(
            color = tint,
            topLeft = Offset((w - doorW) / 2f, h * 0.84f - doorH),
            size = Size(doorW, doorH),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            style = Stroke(width = sw * 0.85f)
        )
    }
}

@Composable
fun OriginQuickShareIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cy = h * 0.5f
        val r = h * 0.23f
        val sw = w * 0.095f
        // Left loop open on top-right
        drawArc(
            color = tint,
            startAngle = 42f,
            sweepAngle = 278f,
            useCenter = false,
            topLeft = Offset(w * 0.35f - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        // Right loop open on bottom-left
        drawArc(
            color = tint,
            startAngle = 222f,
            sweepAngle = 278f,
            useCenter = false,
            topLeft = Offset(w * 0.65f - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun OriginCalculatorIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.095f
        val arm = w * 0.135f

        // Top-left: +
        val lx = w * 0.30f
        val ty = h * 0.30f
        drawLine(tint, Offset(lx - arm, ty), Offset(lx + arm, ty), sw, StrokeCap.Round)
        drawLine(tint, Offset(lx, ty - arm), Offset(lx, ty + arm), sw, StrokeCap.Round)

        // Top-right: −
        val rx = w * 0.70f
        drawLine(tint, Offset(rx - arm, ty), Offset(rx + arm, ty), sw, StrokeCap.Round)

        // Bottom-left: ×
        val by = h * 0.70f
        val xArm = arm * 0.80f
        drawLine(tint, Offset(lx - xArm, by - xArm), Offset(lx + xArm, by + xArm), sw, StrokeCap.Round)
        drawLine(tint, Offset(lx + xArm, by - xArm), Offset(lx - xArm, by + xArm), sw, StrokeCap.Round)

        // Bottom-right: =
        val eqGap = h * 0.075f
        drawLine(tint, Offset(rx - arm, by - eqGap), Offset(rx + arm, by - eqGap), sw, StrokeCap.Round)
        drawLine(tint, Offset(rx - arm, by + eqGap), Offset(rx + arm, by + eqGap), sw, StrokeCap.Round)
    }
}

@Composable
fun OriginScanCodeIcon(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.095f
        val pad = w * 0.18f
        val leg = w * 0.18f
        val cr = w * 0.10f

        val tl = Path().apply {
            moveTo(pad, pad + leg)
            lineTo(pad, pad + cr)
            quadraticTo(pad, pad, pad + cr, pad)
            lineTo(pad + leg, pad)
        }
        val tr = Path().apply {
            moveTo(w - pad - leg, pad)
            lineTo(w - pad - cr, pad)
            quadraticTo(w - pad, pad, w - pad, pad + cr)
            lineTo(w - pad, pad + leg)
        }
        val bl = Path().apply {
            moveTo(pad, h - pad - leg)
            lineTo(pad, h - pad - cr)
            quadraticTo(pad, h - pad, pad + cr, h - pad)
            lineTo(pad + leg, h - pad)
        }
        val br = Path().apply {
            moveTo(w - pad - leg, h - pad)
            lineTo(w - pad - cr, h - pad)
            quadraticTo(w - pad, h - pad, w - pad, h - pad - cr)
            lineTo(w - pad, h - pad - leg)
        }
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(tl, tint, style = stroke)
        drawPath(tr, tint, style = stroke)
        drawPath(bl, tint, style = stroke)
        drawPath(br, tint, style = stroke)

        // Center horizontal scan bar
        drawLine(
            color = tint,
            start = Offset(w * 0.30f, h * 0.50f),
            end = Offset(w * 0.70f, h * 0.50f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}
