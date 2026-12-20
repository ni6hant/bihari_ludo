package com.ni6hant.bihari_ludo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.bihariludo.engine.PlayerColor

// Gotti base colours, exactly as specified by the product owner.
val LudoRed = Color(0xFFFF0000)
val LudoGreen = Color(0xFF00FF00)
val LudoYellow = Color(0xFFFFFF00)
val LudoBlue = Color(0xFF0000FF)

// Accents are derived from the base colours by lightening them for dark
// surfaces (and as the ring/base accent tints in both themes).
private fun Color.lighten(amount: Float): Color = Color(
    red = red + (1f - red) * amount,
    green = green + (1f - green) * amount,
    blue = blue + (1f - blue) * amount,
    alpha = alpha,
)

val LudoRedDark = LudoRed.lighten(0.35f)
val LudoGreenDark = LudoGreen.lighten(0.35f)
val LudoYellowDark = LudoYellow.lighten(0.35f)
val LudoBlueDark = LudoBlue.lighten(0.35f)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF7A2E2E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF3B0909),
    secondary = Color(0xFF2F6B4B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB8F0CE),
    onSecondaryContainer = Color(0xFF0B2B1A),
    tertiary = Color(0xFF7A5900),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE08A),
    onTertiaryContainer = Color(0xFF261A00),
    background = Color(0xFFFFF8F1),
    onBackground = Color(0xFF211A16),
    surface = Color(0xFFFFFBF7),
    onSurface = Color(0xFF211A16),
    surfaceVariant = Color(0xFFF2E4D9),
    onSurfaceVariant = Color(0xFF52443B),
    outline = Color(0xFF86736A),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFFFB4AB),
    onPrimary = Color(0xFF561F1F),
    primaryContainer = Color(0xFF703333),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFF9CD6B1),
    onSecondary = Color(0xFF0A3A20),
    secondaryContainer = Color(0xFF255236),
    onSecondaryContainer = Color(0xFFB8F0CE),
    tertiary = Color(0xFFEBC248),
    onTertiary = Color(0xFF412D00),
    tertiaryContainer = Color(0xFF5C4300),
    onTertiaryContainer = Color(0xFFFFE08A),
    background = Color(0xFF171311),
    onBackground = Color(0xFFEDE0D8),
    surface = Color(0xFF1F1A17),
    onSurface = Color(0xFFEDE0D8),
    surfaceVariant = Color(0xFF52443B),
    onSurfaceVariant = Color(0xFFD7C2B7),
    outline = Color(0xFFA08C80),
)

fun PlayerColor.ludoColor(dark: Boolean): Color = when (this) {
    PlayerColor.RED -> if (dark) LudoRedDark else LudoRed
    PlayerColor.GREEN -> if (dark) LudoGreenDark else LudoGreen
    PlayerColor.YELLOW -> if (dark) LudoYellowDark else LudoYellow
    PlayerColor.BLUE -> if (dark) LudoBlueDark else LudoBlue
}

fun PlayerColor.displayName(): String = when (this) {
    PlayerColor.RED -> "Red"
    PlayerColor.GREEN -> "Green"
    PlayerColor.YELLOW -> "Yellow"
    PlayerColor.BLUE -> "Blue"
}

@Composable
fun BihariLudoTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        content = content,
    )
}
