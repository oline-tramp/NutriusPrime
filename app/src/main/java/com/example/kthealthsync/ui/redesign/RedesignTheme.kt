package com.example.kthealthsync.ui.redesign

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

object RedesignColors {
    val Canvas = Color(0xFF0B0E12)
    val Card = Color(0xFF131820)
    val Elevated = Color(0xFF18202B)
    val Input = Color(0xFF0E131A)
    val Border = Color(0x14FFFFFF) // ~8% subtle hairline
    val BorderStrong = Color(0x26FFFFFF)

    val Mint = Color(0xFF4FF2C8)
    val MintBg = Color(0x1F4FF2C8)
    val MintBorder = Color(0x554FF2C8)

    val TextPrimary = Color(0xFFF3F6FA)
    val TextSecondary = Color(0xFF93A1B4)
    val TextMuted = Color(0xFF637083)

    // Macro & Nutrient Semantic Palette
    val Protein = Color(0xFF5FB3F6)
    val Carbs = Color(0xFFFFCA58)
    val Fat = Color(0xFFFF8866)
    val Fiber = Color(0xFF7FD98A)
    val Water = Color(0xFF4FC3F7)
    val Sugar = Color(0xFFFFB74D)
    val Salt = Color(0xFF94A3B8)
    val Veg = Color(0xFF66BB6A)
    val Fruit = Color(0xFFF48FB1)
    val Supp = Color(0xFFB39DDB)

    val StarGold = Color(0xFFFFC107)
    val Danger = Color(0xFFEF5350)
    val DangerBg = Color(0x29EF5350)
    val Warn = Color(0xFFFFA726)
    val WarnBg = Color(0x26FFA726)
    val Success = Color(0xFF66BB6A)
    val SuccessBg = Color(0x2666BB6A)
    val AiPurple = Color(0xFFB388FF)
    val AiPurpleBg = Color(0x24B388FF)
}

val RedesignDarkColorScheme = darkColorScheme(
    primary = RedesignColors.Mint,
    onPrimary = Color(0xFF061511),
    secondary = RedesignColors.Protein,
    background = RedesignColors.Canvas,
    surface = RedesignColors.Card,
    surfaceVariant = RedesignColors.Elevated,
    onBackground = RedesignColors.TextPrimary,
    onSurface = RedesignColors.TextPrimary,
    onSurfaceVariant = RedesignColors.TextSecondary,
    error = RedesignColors.Danger,
    outline = RedesignColors.BorderStrong
)
