package com.eyelog.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TealPrimary = Color(0xFF1F7A6E)
val TealOnPrimary = Color(0xFFFFFFFF)
val TealContainer = Color(0xFFD6F3EC)
val TealOnContainer = Color(0xFF0A3832)

val SoftBackground = Color(0xFFF6FAF8)
val CardSurface = Color(0xFFFFFFFF)
val MutedText = Color(0xFF5A6B66)
val DividerLight = Color(0xFFE3ECE9)

// 0~3 级症状严重度色彩
val Severity0Bg = Color(0xFFEEF2F1)
val Severity0Fg = Color(0xFF6B7B76)

val Severity1Bg = Color(0xFFFFF4CC)
val Severity1Fg = Color(0xFF8C6200)

val Severity2Bg = Color(0xFFFFDEC2)
val Severity2Fg = Color(0xFFB84A00)

val Severity3Bg = Color(0xFFFFD6D6)
val Severity3Fg = Color(0xFFB31B1B)

fun severityBgColor(level: Int): Color = when (level.coerceIn(0, 3)) {
    0 -> Severity0Bg
    1 -> Severity1Bg
    2 -> Severity2Bg
    else -> Severity3Bg
}

fun severityFgColor(level: Int): Color = when (level.coerceIn(0, 3)) {
    0 -> Severity0Fg
    1 -> Severity1Fg
    2 -> Severity2Fg
    else -> Severity3Fg
}

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealContainer,
    onPrimaryContainer = TealOnContainer,
    secondary = Color(0xFF4A6B63),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEEE9),
    onSecondaryContainer = Color(0xFF14352E),
    background = SoftBackground,
    onBackground = Color(0xFF192421),
    surface = CardSurface,
    onSurface = Color(0xFF192421),
    surfaceVariant = Color(0xFFEBF2EF),
    onSurfaceVariant = MutedText,
    outline = Color(0xFFC5D5D0)
)

@Composable
fun EyeLogTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        content = content
    )
}
