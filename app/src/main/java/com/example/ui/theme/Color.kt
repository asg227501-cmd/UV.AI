package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Pure Black & White iPhone Liquid Glass Palette
val VoidBackground = Color(0xFF040406)
val SurfaceObsidian = Color(0xFF0C0C10)
val SurfaceElevated = Color(0x1FFFFFFF)   // Frosted white glass layer
val SurfaceHighest = Color(0x2EFFFFFF)    // Stronger frosted glass pill
val SurfaceGlass = Color(0x18FFFFFF)
val OutlineSubtle = Color(0x28FFFFFF)     // Specular hairline rim
val OutlineBright = Color(0x66FFFFFF)     // Crisp top-lit glass edge

val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFD2D2DA)
val TextMuted = Color(0xFF8C8C96)

// Monochrome Silver & White Accents
val PureWhite = Color(0xFFFFFFFF)
val PearlSilver = Color(0xFFE4E4EC)
val LiquidChrome = Color(0xFFB5B5C2)
val GraphiteMist = Color(0xFF5C5C66)

// Monochrome semantic status tokens (kept crisp within B&W luxury aesthetic)
val StatusSuccess = Color(0xFFF5F5F7)
val StatusWarning = Color(0xFFD1D1D6)
val StatusError = Color(0xFFE5E5EA)
val StatusInfo = Color(0xFFC7C7CC)

// Curated monochrome & silver glass tint options for characters
val AccentColorOptions = listOf(
    0xFFFFFFFFL to "Pure White",
    0xFFE5E5EAL to "Pearl",
    0xFFD1D1D6L to "Silver",
    0xFFA1A1AAL to "Chrome",
    0xFF71717AL to "Smoke",
    0xFFF4F4F5L to "Frost",
    0xFFE4E4E7L to "Titanium",
    0xFFCBD5E1L to "Quartz"
)
