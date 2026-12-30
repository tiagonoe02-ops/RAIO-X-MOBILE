package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalRaioXColors

/**
 * Real-time lightweight sparkline chart rendered directly on Canvas.
 */
@Composable
fun LatencySparkline(
    values: List<Double>,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val extra = LocalRaioXColors.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp),
    ) {
        // Horizontal reference lines
        listOf(0.25f, 0.5f, 0.75f).forEach { f ->
            drawLine(
                color = extra.gridLine,
                start = Offset(0f, size.height * f),
                end = Offset(size.width, size.height * f),
                strokeWidth = 1f,
            )
        }
        if (values.size < 2) {
            if (values.size == 1) {
                drawCircle(accent, radius = 5f, center = Offset(size.width / 2f, size.height / 2f))
            }
            return@Canvas
        }
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = (values.maxOrNull() ?: 1.0).coerceAtLeast(minVal + 1.0)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = ((v - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
            val y = size.height - (norm * (size.height - 16f) + 8f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = accent, style = Stroke(width = 3f))
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = ((v - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
            val y = size.height - (norm * (size.height - 16f) + 8f)
            drawCircle(accent, radius = 4f, center = Offset(x, y))
        }
    }
}

@Composable
fun MetricBarRow(
    label: String,
    value: Double,
    maxValue: Double,
    unit: String,
    color: Color,
) {
    val ratio = (value / maxValue.coerceAtLeast(1.0)).toFloat().coerceIn(0.03f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "%.1f %s".format(value, unit),
                style = MaterialTheme.typography.labelMedium,
                color = color,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
        ) {
            drawRoundRect(
                color = color.copy(alpha = 0.16f),
                size = size,
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            drawRoundRect(
                color = color,
                size = Size(size.width * ratio, size.height),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
    }
}
