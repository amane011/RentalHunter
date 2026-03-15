package com.rentalhunter.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color


// Core blacks & surfaces
val Black        = Color(0xFF000000)
val Surface      = Color(0xFF111111)   // sidebar / detail panel
val Card         = Color(0xFF1A1A1A)   // card background
val SurfaceVar   = Color(0xFF242424)   // selected / hover state
val Outline      = Color(0xFF2C2C2C)   // dividers, subtle borders

val Green        = Color(0xFF06C167)
val GreenDim     = Color(0xFF048A49)   // pressed / deeper state

// Text hierarchy
val TextPrimary  = Color(0xFFFFFFFF)
val TextSecond   = Color(0xFFAAAAAA)
val TextMuted    = Color(0xFF666666)

// Semantic status colors
val TrustedGreen     = Color(0xFF06C167)   // matches brand green
val CautionAmber     = Color(0xFFF6C244)
val SuspiciousRed    = Color(0xFFEF4444)
val UnknownGray      = Color(0xFF666666)

// Legacy alias kept so other files compile unchanged
val CardBackground   = Card

val DarkColorScheme = darkColorScheme(
    primary             = Green,
    onPrimary           = Black,
    primaryContainer    = GreenDim,
    onPrimaryContainer  = TextPrimary,

    secondary           = Color(0xFF276EF1),
    onSecondary         = TextPrimary,

    background          = Black,
    onBackground        = TextPrimary,

    surface             = Surface,
    surfaceVariant      = SurfaceVar,
    onSurface           = TextPrimary,
    onSurfaceVariant    = TextSecond,

    outline             = Outline,
    outlineVariant      = Color(0xFF1E1E1E),

    error               = SuspiciousRed,
    onError             = TextPrimary,
)
