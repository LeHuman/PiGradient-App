package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val PiDarkColorScheme = darkColorScheme(
    primary = PiPrimaryBlue,
    onPrimary = PiTextPureWhite,
    primaryContainer = PiElevatedSurface,
    onPrimaryContainer = PiAccentBlue,
    secondary = PiAccentBlue,
    onSecondary = PiBackground,
    secondaryContainer = PiCardSurface,
    onSecondaryContainer = PiTextPrimary,
    tertiary = PiEmerald,
    background = PiBackground,
    onBackground = PiTextPrimary,
    surface = PiCardSurface,
    onSurface = PiTextPrimary,
    surfaceVariant = PiElevatedSurface,
    onSurfaceVariant = PiTextSecondary,
    surfaceContainerLowest = PiPreviewBackdrop,
    surfaceContainerLow = PiBackground,
    surfaceContainer = PiCardSurface,
    surfaceContainerHigh = PiElevatedSurface,
    surfaceContainerHighest = Color(0xFF1E232D),
    outline = PiBorderStrong,
    outlineVariant = PiBorderSubtle,
    error = PiRed,
    onError = PiTextPureWhite,
)

private val PiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun PiGradientTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PiDarkColorScheme,
        typography = Typography,
        shapes = PiShapes,
        content = content,
    )
}

@Composable
fun piFilterChipColors(
    unselectedContainer: Color = PiCardSurface,
    selectedAccent: Color = PiAccentBlue,
    selectedFill: Color = PiPrimaryBlue,
): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = unselectedContainer,
    labelColor = PiTextSecondary,
    selectedContainerColor = selectedFill.copy(alpha = 0.24f),
    selectedLabelColor = selectedAccent,
)

@Composable
fun piFilterChipBorder(
    selected: Boolean,
    enabled: Boolean = true,
    selectedBorderColor: Color = PiAccentBlue,
): BorderStroke = FilterChipDefaults.filterChipBorder(
    enabled = enabled,
    selected = selected,
    borderColor = PiBorderSubtle,
    selectedBorderColor = selectedBorderColor.copy(alpha = 0.5f),
)
