package com.turbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object TurboColors {
    val Bg = Color(0xFF050608)
    val Charcoal = Color(0xFF0B0D14)
    val Surface = Color(0xFF11141F)
    val SurfaceElevated = Color(0xFF191D2D)
    val BorderSubtle = Color(0x1FFFFFFF)

    val NeonPurple = Color(0xFFA855F7)
    val NeonPurpleBright = Color(0xFFC084FC)
    val NeonRed = Color(0xFFFF2E54)
    val Cyan = Color(0xFF22D3EE)
    val Emerald = Color(0xFF22C55E)
    val Amber = Color(0xFFF59E0B)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
    val TextDim = Color(0xFF64748B)
}

val TurboColorScheme = darkColorScheme(
    primary = TurboColors.NeonPurple,
    onPrimary = Color.White,
    secondary = TurboColors.NeonRed,
    onSecondary = Color.White,
    tertiary = TurboColors.Cyan,
    background = TurboColors.Bg,
    onBackground = TurboColors.TextPrimary,
    surface = TurboColors.Surface,
    onSurface = TurboColors.TextPrimary,
    surfaceVariant = TurboColors.SurfaceElevated,
    onSurfaceVariant = TurboColors.TextMuted,
    error = TurboColors.NeonRed
)

@Composable
fun TurboXLogo(modifier: Modifier = Modifier, size: Dp = 36.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Subtle outer neon glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    TurboColors.NeonPurple.copy(alpha = 0.35f),
                    TurboColors.NeonRed.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = Offset(w * 0.5f, h * 0.5f)
        )

        // Hexagonal gaming shield
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.24f)
            lineTo(w * 0.84f, h * 0.72f)
            lineTo(w * 0.50f, h * 0.94f)
            lineTo(w * 0.16f, h * 0.72f)
            lineTo(w * 0.10f, h * 0.24f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.linearGradient(
                listOf(TurboColors.SurfaceElevated, TurboColors.Charcoal)
            )
        )
        drawPath(
            path = shield,
            brush = Brush.linearGradient(
                listOf(TurboColors.NeonPurpleBright, TurboColors.NeonRed)
            ),
            style = Stroke(width = w * 0.065f, join = StrokeJoin.Round)
        )

        // Sharp turbo bolt inside emblem
        val bolt = Path().apply {
            moveTo(w * 0.56f, h * 0.22f)
            lineTo(w * 0.34f, h * 0.53f)
            lineTo(w * 0.50f, h * 0.53f)
            lineTo(w * 0.43f, h * 0.79f)
            lineTo(w * 0.67f, h * 0.46f)
            lineTo(w * 0.51f, h * 0.46f)
            close()
        }
        drawPath(
            path = bolt,
            brush = Brush.linearGradient(
                listOf(TurboColors.Cyan, TurboColors.NeonPurpleBright, TurboColors.NeonRed)
            ),
            style = Stroke(width = w * 0.04f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = bolt,
            brush = Brush.linearGradient(
                listOf(Color.White, TurboColors.NeonPurpleBright)
            )
        )
    }
}

@Composable
fun TurboCard(
    title: String? = null,
    accent: Color = TurboColors.NeonPurple,
    trailingBadge: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = TurboColors.Surface),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    accent.copy(alpha = 0.45f),
                    TurboColors.BorderSubtle
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (title != null || trailingBadge != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (title != null) {
                        Text(
                            text = title.uppercase(),
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (trailingBadge != null) {
                        NeonTag(text = trailingBadge, color = accent)
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun NeonTag(text: String, color: Color = TurboColors.NeonPurple) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun MetricRow(
    label: String,
    value: String,
    valueColor: Color = TurboColors.TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TurboColors.TextMuted,
            fontSize = 12.5.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
fun NeonProgressBar(
    progress: Float,
    startColor: Color = TurboColors.NeonPurple,
    endColor: Color = TurboColors.NeonRed
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(TurboColors.SurfaceElevated)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(7.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.horizontalGradient(listOf(startColor, endColor)))
        )
    }
}
