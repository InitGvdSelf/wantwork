package com.example.wantwork.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFFFF5A5A),
    secondary = Color(0xFFFFB3B3),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF7A7A),
    secondary = Color(0xFFFFC1C1),
)

@Composable
fun WWTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}