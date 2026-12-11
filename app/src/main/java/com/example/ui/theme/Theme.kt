package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ledgerColors = lightColorScheme(
    primary = Color(0xFF205C49), onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EBDF), onPrimaryContainer = Color(0xFF163D31),
    secondary = Color(0xFF596C61), secondaryContainer = Color(0xFFE2EDE4),
    onSecondaryContainer = Color(0xFF233E31), tertiary = Color(0xFF92542B),
    background = Color(0xFFF6F5EF), surface = Color(0xFFFFFEFA),
    surfaceContainer = Color(0xFFF1F1E9), surfaceVariant = Color(0xFFE5E9DF),
    onBackground = Color(0xFF192E26), onSurface = Color(0xFF192E26), outlineVariant = Color(0xFFD4DCD1)
)

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ledgerColors, typography = Typography, content = content)
}
