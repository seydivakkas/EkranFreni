package com.ekranfreni.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BrakeRed = Color(0xFFD32F2F)
private val BrakeRedDark = Color(0xFFEF5350)

private val LightColors = lightColorScheme(
    primary = BrakeRed,
    onPrimary = Color.White,
    secondary = Color(0xFF37474F),
    onSecondary = Color.White,
    background = Color(0xFFFAFAFA),
    surface = Color.White
)

private val DarkColors = darkColorScheme(
    primary = BrakeRedDark,
    onPrimary = Color.Black,
    secondary = Color(0xFF90A4AE),
    onSecondary = Color.Black,
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E)
)

@Composable
fun EkranFreniTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
