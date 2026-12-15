package com.example.music.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * iOS 风格毛玻璃：实时模糊背后的内容 + 半透明着色。
 * Android 12（API 31）以下不支持实时模糊，Haze 会自动改用更不透明的纯色着色。
 */
@Composable
fun glassStyle(): HazeStyle {
    val colors = AppTheme.colors
    return HazeStyle(
        backgroundColor = colors.background,
        tint = HazeTint(colors.glassTint),
        blurRadius = 24.dp,
        noiseFactor = 0f,
        fallbackTint = HazeTint(colors.glassTint.copy(alpha = 0.96f)),
    )
}

/** 在 [state] 对应的内容之上绘制毛玻璃。 */
@Composable
fun Modifier.glass(state: HazeState): Modifier = this.hazeEffect(state = state, style = glassStyle())
