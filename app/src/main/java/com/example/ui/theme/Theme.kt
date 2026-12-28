package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CoachLightColorScheme = lightColorScheme(
    primary = CoachTeal,
    onPrimary = Color.White,
    primaryContainer = CoachTealSoft,
    onPrimaryContainer = CoachTealDark,
    secondary = CoachAmber,
    onSecondary = CoachText,
    secondaryContainer = CoachAmberSoft,
    onSecondaryContainer = CoachText,
    background = CoachBackground,
    onBackground = CoachText,
    surface = CoachSurface,
    onSurface = CoachText,
    surfaceVariant = CoachSurfaceVariant,
    onSurfaceVariant = CoachTextMuted,
    outline = CoachOutline,
    outlineVariant = CoachSurfaceVariant,
    error = CoachAlertRed,
    onError = Color.White,
    errorContainer = CoachAlertRedSoft,
    onErrorContainer = CoachAlertRed,
)

private val CoachShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CoachDonTheme(
    content: @Composable () -> Unit
) {
    // Intentionally light high-contrast palette for outdoor sunlight readability.
    MaterialTheme(
        colorScheme = CoachLightColorScheme,
        typography = Typography,
        shapes = CoachShapes,
        content = content
    )
}
