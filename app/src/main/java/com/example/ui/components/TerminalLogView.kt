package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.SeverityLevel
import com.example.domain.model.TerminalEvent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRaioXColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TerminalLogView(
    events: List<TerminalEvent>,
    maxLines: Int = 8,
    modifier: Modifier = Modifier,
) {
    val extra = LocalRaioXColors.current
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, extra.panelStroke),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extra.panelElevated.copy(alpha = 0.7f), MaterialTheme.shapes.extraSmall)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "TERMINAL // EVENTOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "${events.size} logs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            if (events.isEmpty()) {
                Text(
                    text = "> A aguardar comando de diagnóstico...",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                events.takeLast(maxLines).forEach { ev ->
                    val color = when (ev.severity) {
                        SeverityLevel.OK -> extra.statusGood
                        SeverityLevel.INFO -> extra.statusInfo
                        SeverityLevel.WARNING -> extra.statusWarn
                        SeverityLevel.ERROR -> extra.statusError
                    }
                    Text(
                        text = "[${timeFmt.format(Date(ev.timestampMs))}] ${ev.module}: ${ev.message}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                        ),
                        color = color,
                    )
                }
            }
        }
    }
}
