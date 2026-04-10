package com.fgomanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Warna bertema FGO – merah gelap sebagai primary, emas sebagai secondary
private val FgoRed = Color(0xFFB71C1C)
private val FgoRedLight = Color(0xFFE53935)
private val FgoGold = Color(0xFFFFD54F)
private val FgoDark = Color(0xFF1A0A0A)
private val FgoSurface = Color(0xFF2C1414)

private val DarkColorScheme = darkColorScheme(
    primary = FgoRedLight,
    onPrimary = Color.White,
    primaryContainer = FgoRed,
    secondary = FgoGold,
    onSecondary = FgoDark,
    background = FgoDark,
    surface = FgoSurface,
    onBackground = Color(0xFFF5E6E6),
    onSurface = Color(0xFFF5E6E6),
)

private val LightColorScheme = lightColorScheme(
    primary = FgoRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFF9E6B00),
    onSecondary = Color.White,
    background = Color(0xFFFFF8F7),
    surface = Color(0xFFFFF0EE),
    onBackground = Color(0xFF1A0A0A),
    onSurface = Color(0xFF1A0A0A),
)

@Composable
fun FgoManagerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(colorScheme = colorScheme, content = content)
}
