package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalRaioXColors

/**
 * Lightweight radiographic grid & subtle top atmospheric glow background.
 * Zero heavy bitmaps — optimized for smooth rendering on modest Android devices.
 */
@Composable
fun RaioXBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val extra = LocalRaioXColors.current
    val bgColor = MaterialTheme.colorScheme.background
    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = if (extra.isDark) 0.08f else 0.04f)
    val cyanGlow = MaterialTheme.colorScheme.secondary.copy(alpha = if (extra.isDark) 0.06f else 0.03f)
    val gridColor = extra.gridLine

    Box(modifier = modifier.fillMaxSize().background(bgColor)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle radial glows
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow, bgColor.copy(alpha = 0f)),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.width * 0.85f,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.14f),
                radius = size.width * 0.85f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cyanGlow, bgColor.copy(alpha = 0f)),
                    center = Offset(size.width * 0.9f, size.height * 0.78f),
                    radius = size.width * 0.65f,
                ),
                center = Offset(size.width * 0.9f, size.height * 0.78f),
                radius = size.width * 0.65f,
            )

            // Crisp technical grid
            val step = 32.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        content()
    }
}
