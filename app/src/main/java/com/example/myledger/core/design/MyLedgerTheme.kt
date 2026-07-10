package com.example.myledger.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.myledger.domain.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF246B45),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F0DF),
    onPrimaryContainer = Color(0xFF092015),
    secondary = Color(0xFF496179),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6E5F5),
    tertiary = Color(0xFF8A5A1F),
    tertiaryContainer = Color(0xFFFFDDB0),
    background = Color(0xFFF8FAF7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE0E7DF),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF98D6A7),
    onPrimary = Color(0xFF07391F),
    primaryContainer = Color(0xFF145233),
    onPrimaryContainer = Color(0xFFD9F0DF),
    secondary = Color(0xFFB6CCE1),
    tertiary = Color(0xFFE9BE82),
    background = Color(0xFF101411),
    surface = Color(0xFF171C18),
    surfaceVariant = Color(0xFF3F4940),
    error = Color(0xFFFFB4AB),
)

@Composable
fun MyLedgerTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MaterialTheme.typography,
        content = content,
    )
}
