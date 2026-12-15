package com.example.music.ui.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.music.core.util.formatDuration
import com.example.music.ui.theme.AppTheme

/**
 * Material 3 进度条：带可拖动的圆形滑块，拖动时下方时间实时变化。
 * 之前那种"细线拖动变粗"是 iOS 音乐的做法，已经换掉。
 */
@Composable
fun ProgressSlider(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(1L)
    val shown = (dragValue ?: positionMs.toFloat()).coerceIn(0f, duration.toFloat())

    // 切歌时清掉上一次拖动的值，避免新歌的进度条停在旧位置
    LaunchedEffect(durationMs) { dragValue = null }

    Column(modifier.fillMaxWidth()) {
        Slider(
            value = shown,
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                dragValue?.let { onSeek(it.toLong()) }
                dragValue = null
            },
            valueRange = 0f..duration.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = AppTheme.colors.accent,
                activeTrackColor = AppTheme.colors.accent,
                inactiveTrackColor = AppTheme.colors.tertiaryLabel.copy(alpha = 0.45f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = formatDuration(shown.toLong()),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.secondaryLabel,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatDuration(durationMs),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}
