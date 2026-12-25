package com.topikvideo.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Тёмная палитра TopikVideo (Material 3). */
private val TopikDarkColorScheme = darkColorScheme(
    primary = TopikColors.Accent,
    onPrimary = TopikColors.AccentOn,
    primaryContainer = Color(0xFF4A2A0C),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFF7FD1C8),
    onSecondary = Color(0xFF06201E),
    background = TopikColors.Background,
    onBackground = TopikColors.TextPrimary,
    surface = TopikColors.Card,
    onSurface = TopikColors.TextPrimary,
    surfaceVariant = Color(0xFF23262E),
    onSurfaceVariant = Color(0xFFB3B8C2),
    outline = TopikColors.Outline,
    error = TopikColors.Error,
    onError = Color(0xFF2A0505),
)

@Composable
fun TopikTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TopikDarkColorScheme) {
        CompositionLocalProvider(LocalContentColor provides TopikColors.TextPrimary) {
            Box(Modifier.fillMaxSize().background(TopikColors.Background)) { content() }
        }
    }
}

/** Горизонтальные поля экрана: шире на TV и планшетах, уже на телефонах. */
@Composable
fun screenPadding(): Dp = if (LocalConfiguration.current.screenWidthDp < 600) 16.dp else 48.dp
