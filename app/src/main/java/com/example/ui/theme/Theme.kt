package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val UvShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun UvAiTheme(
    accentColor: Color = PureWhite,
    secondaryAccent: Color = LiquidChrome,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentColor,
        onPrimary = Color(0xFF050507),
        primaryContainer = Color(0x28FFFFFF),
        onPrimaryContainer = Color.White,
        secondary = secondaryAccent,
        onSecondary = Color(0xFF050507),
        secondaryContainer = Color(0x1EFFFFFF),
        onSecondaryContainer = TextPrimary,
        tertiary = PearlSilver,
        background = VoidBackground,
        onBackground = TextPrimary,
        surface = SurfaceObsidian,
        onSurface = TextPrimary,
        surfaceVariant = Color(0x1AFFFFFF),
        onSurfaceVariant = TextSecondary,
        surfaceContainerLowest = VoidBackground,
        surfaceContainerLow = Color(0xFF0B0B0E),
        surfaceContainer = Color(0xFF141418),
        surfaceContainerHigh = Color(0xFF1D1D22),
        surfaceContainerHighest = Color(0xFF28282F),
        outline = OutlineSubtle,
        outlineVariant = OutlineBright,
        error = Color(0xFFE5E5EA),
        onError = Color(0xFF050507),
        errorContainer = Color(0x2EFFFFFF),
        onErrorContainer = Color.White
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = UvTypography,
        shapes = UvShapes,
        content = content
    )
}
