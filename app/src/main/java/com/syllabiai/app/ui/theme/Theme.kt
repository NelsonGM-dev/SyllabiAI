package com.syllabiai.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ClassroomBlue = Color(0xFF1A73E8)
private val ClassroomGreen = Color(0xFF1E8E3E)
private val ClassroomSurface = Color(0xFFF8FAFD)

private val LightColors = lightColorScheme(
    primary = ClassroomBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E3FC),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = ClassroomGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCEEAD6),
    onSecondaryContainer = Color(0xFF072711),
    background = ClassroomSurface,
    surface = Color.White,
    surfaceVariant = Color(0xFFF1F3F4)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF81C995),
    onSecondary = Color(0xFF0A3818),
    background = Color(0xFF111318),
    surface = Color(0xFF1B1D22),
    surfaceVariant = Color(0xFF282A30)
)

@Composable
fun SyllabiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
