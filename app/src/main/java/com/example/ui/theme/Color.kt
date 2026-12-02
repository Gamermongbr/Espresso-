package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class NocturneThemeMode {
    STUDIO_DARK,
    OLED_BLACK
}

// Brand Accents
val NocturneViolet = Color(0xFF8C6BFF)
val NocturneVioletBright = Color(0xFFA78BFF)
val NocturneVioletDeep = Color(0xFF5D3FD3)
val NocturneEmerald = Color(0xFF2CEAA3)
val NocturneCyan = Color(0xFF38D9F5)
val NocturneRose = Color(0xFFFF5C87)
val NocturneAmber = Color(0xFFFFB84D)

// Studio Dark (Normal Rich Dark Mode)
val StudioBackground = Color(0xFF0C0E15)
val StudioSurface = Color(0xFF131621)
val StudioSurfaceContainer = Color(0xFF1A1E2C)
val StudioSurfaceHigh = Color(0xFF222738)
val StudioBorder = Color(0xFF2B3146)
val StudioTextPrimary = Color(0xFFF3F5FA)
val StudioTextSecondary = Color(0xFF9AA3BA)
val StudioTextMuted = Color(0xFF69728A)

// True OLED Black (Pure Pixel-Off Dark Mode)
val OledBackground = Color(0xFF000000)
val OledSurface = Color(0xFF000000)
val OledSurfaceContainer = Color(0xFF07070A)
val OledSurfaceHigh = Color(0xFF0E0E14)
val OledBorder = Color(0xFF1D1D26)
val OledTextPrimary = Color(0xFFFFFFFF)
val OledTextSecondary = Color(0xFF9898A6)
val OledTextMuted = Color(0xFF5D5D6B)
