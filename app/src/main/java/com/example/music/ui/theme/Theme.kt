package com.example.music.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import com.example.music.core.prefs.AccentColor

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current

    val typography: AppTypography
        @Composable @ReadOnlyComposable get() = LocalAppTypography.current
}

@Composable
fun MusicTheme(
    darkTheme: Boolean,
    accent: AccentColor = AccentColor.PINK,
    content: @Composable () -> Unit,
) {
    val colors = remember(darkTheme, accent) {
        (if (darkTheme) DarkColors else LightColors).copy(accent = accent.color(darkTheme))
    }
    // Material 组件只用到少量颜色，样式基本都由 AppTheme 控制
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            background = colors.background,
            surface = colors.card,
            onBackground = colors.label,
            onSurface = colors.label,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            background = colors.background,
            surface = colors.card,
            onBackground = colors.label,
            onSurface = colors.label,
        )
    }
    CompositionLocalProvider(
        LocalAppColors provides colors,
        LocalAppTypography provides DefaultTypography,
    ) {
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(
                LocalContentColor provides colors.label,
                LocalTextStyle provides DefaultTypography.body,
                content = content,
            )
        }
    }
}
