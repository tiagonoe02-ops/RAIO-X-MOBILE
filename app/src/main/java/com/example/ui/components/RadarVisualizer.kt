package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRaioXColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated X-ray radar sweep displaying live scan progress or last Radiografia score.
 */
@Composable
fun RadarVisualizer(
    isScanning: Boolean,
    progress: Float,
    isConnected: Boolean,
    centerScore: Int?,
    centerLabel: String,
    modifier: Modifier = Modifier,
) {
    val extra = LocalRaioXColors.current
    val primary = if (isConnected) MaterialTheme.colorScheme.primary else extra.statusError
    val cyan = MaterialTheme.colorScheme.secondary
    val ringColor = extra.panelStroke
    val desc = stringResource(R.string.cd_radar_visualizer)

    val transition = rememberInfiniteTransition(label = "radar")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 1800 else 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 1100 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(maxWidth = 240.dp, maxHeight = 240.dp)
            .aspectRatio(1f)
            .semantics { contentDescription = desc },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = (size.minDimension / 2f) * 0.9f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Concentric range rings
            listOf(0.32f, 0.56f, 0.78f, 1.0f).forEach { factor ->
                drawCircle(
                    color = if (factor == 1.0f) primary.copy(alpha = 0.45f) else ringColor,
                    radius = radius * factor,
                    center = center,
                    style = Stroke(width = if (factor == 1.0f) 2.2f else 1.2f),
                )
            }

            // Crosshair reticle lines
            drawLine(ringColor, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1f)
            drawLine(ringColor, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 1f)

            // Tick marks around outer ring
            for (deg in 0 until 360 step 30) {
                val rad = Math.toRadians(deg.toDouble())
                val inner = radius * 0.93f
                drawLine(
                    color = primary.copy(alpha = 0.45f),
                    start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat()),
                    end = Offset(center.x + (cos(rad) * radius).toFloat(), center.y + (sin(rad) * radius).toFloat()),
                    strokeWidth = 1.6f,
                )
            }

            // Expanding pulse wave
            drawCircle(
                color = primary.copy(alpha = (1f - pulse) * if (isScanning) 0.42f else 0.18f),
                radius = radius * pulse,
                center = center,
                style = Stroke(width = if (isScanning) 3f else 1.8f),
            )

            // Rotating radar sweep sector
            rotate(degrees = sweepAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.76f to Color.Transparent,
                        0.96f to primary.copy(alpha = if (isScanning) 0.36f else 0.18f),
                        1.0f to primary.copy(alpha = if (isScanning) 0.68f else 0.35f),
                        center = center,
                    ),
                    startAngle = -65f,
                    sweepAngle = 65f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                )
                drawLine(
                    color = primary.copy(alpha = if (isScanning) 0.9f else 0.55f),
                    start = center,
                    end = Offset(center.x + radius, center.y),
                    strokeWidth = 2.4f,
                )
            }

            // Progress arc when scanning
            if (isScanning && progress > 0f) {
                drawArc(
                    color = cyan,
                    startAngle = -90f,
                    sweepAngle = progress.coerceIn(0f, 1f) * 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius - 6f, center.y - radius - 6f),
                    size = Size((radius + 6f) * 2f, (radius + 6f) * 2f),
                    style = Stroke(width = 4f),
                )
            }

            // Signal blips representing active diagnostic nodes
            if (isConnected) {
                val blips = listOf(0.55f to 42.0, 0.76f to 165.0, 0.44f to 285.0)
                blips.forEach { (rf, deg) ->
                    val rad = Math.toRadians(deg)
                    val pt = Offset(
                        center.x + (cos(rad) * radius * rf).toFloat(),
                        center.y + (sin(rad) * radius * rf).toFloat(),
                    )
                    drawCircle(color = cyan.copy(alpha = 0.35f), radius = 8f, center = pt)
                    drawCircle(color = cyan, radius = 3.5f, center = pt)
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isScanning) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = cyan,
                )
                Text(
                    text = "A DIGITALIZAR",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                )
            } else {
                Text(
                    text = centerScore?.toString() ?: if (isConnected) "ON" else "OFF",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = primary,
                )
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
