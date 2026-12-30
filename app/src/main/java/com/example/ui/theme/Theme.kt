package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class RaioXExtraColors(
    val panelElevated: Color,
    val panelStroke: Color,
    val gridLine: Color,
    val statusGood: Color,
    val statusGoodContainer: Color,
    val statusInfo: Color,
    val statusInfoContainer: Color,
    val statusWarn: Color,
    val statusWarnContainer: Color,
    val statusError: Color,
    val statusErrorContainer: Color,
    val isDark: Boolean,
)

private val DarkExtraColors = RaioXExtraColors(
    panelElevated = RaioXPanelElevated,
    panelStroke = RaioXPanelStroke,
    gridLine = RaioXGridLine,
    statusGood = RaioXGreen,
    statusGoodContainer = RaioXGreenDim,
    statusInfo = RaioXCyan,
    statusInfoContainer = RaioXCyanDim,
    statusWarn = RaioXAmber,
    statusWarnContainer = RaioXAmberDim,
    statusError = RaioXRed,
    statusErrorContainer = RaioXRedDim,
    isDark = true,
)

private val LightExtraColors = RaioXExtraColors(
    panelElevated = RaioXLightPanelElevated,
    panelStroke = RaioXLightStroke,
    gridLine = Color(0xFFDCE9E6),
    statusGood = RaioXLightGreen,
    statusGoodContainer = Color(0xFFD0F0E2),
    statusInfo = RaioXLightCyan,
    statusInfoContainer = Color(0xFFCDEEF5),
    statusWarn = RaioXLightAmber,
    statusWarnContainer = Color(0xFFFFEBC7),
    statusError = RaioXLightRed,
    statusErrorContainer = Color(0xFFFFD6DF),
    isDark = false,
)

val LocalRaioXColors = staticCompositionLocalOf { DarkExtraColors }

private val RaioXDarkColorScheme = darkColorScheme(
    primary = RaioXGreen,
    onPrimary = Color(0xFF021A10),
    primaryContainer = RaioXGreenDim,
    onPrimaryContainer = RaioXGreen,
    secondary = RaioXCyan,
    onSecondary = Color(0xFF021A20),
    secondaryContainer = RaioXCyanDim,
    onSecondaryContainer = RaioXCyan,
    tertiary = RaioXAmber,
    onTertiary = Color(0xFF211400),
    tertiaryContainer = RaioXAmberDim,
    onTertiaryContainer = RaioXAmber,
    error = RaioXRed,
    onError = Color(0xFFFFFFFF),
    errorContainer = RaioXRedDim,
    onErrorContainer = RaioXRed,
    background = RaioXBg,
    onBackground = RaioXTextPrimary,
    surface = RaioXPanel,
    onSurface = RaioXTextPrimary,
    surfaceVariant = RaioXPanelElevated,
    onSurfaceVariant = RaioXTextSecondary,
    outline = RaioXPanelStroke,
    outlineVariant = Color(0xFF142228),
)

private val RaioXLightColorScheme = lightColorScheme(
    primary = RaioXLightGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F0E2),
    onPrimaryContainer = Color(0xFF003B24),
    secondary = RaioXLightCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEEF5),
    onSecondaryContainer = Color(0xFF003842),
    tertiary = RaioXLightAmber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBC7),
    onTertiaryContainer = Color(0xFF422700),
    error = RaioXLightRed,
    onError = Color.White,
    errorContainer = Color(0xFFFFD6DF),
    onErrorContainer = Color(0xFF4A0013),
    background = RaioXLightBg,
    onBackground = RaioXLightTextPrimary,
    surface = RaioXLightPanel,
    onSurface = RaioXLightTextPrimary,
    surfaceVariant = RaioXLightPanelElevated,
    onSurfaceVariant = RaioXLightTextSecondary,
    outline = RaioXLightStroke,
    outlineVariant = Color(0xFFD5E3E0),
)

val RaioXShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun RaioXTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) RaioXDarkColorScheme else RaioXLightColorScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalRaioXColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RaioXTypography,
            shapes = RaioXShapes,
            content = content,
        )
    }
}
