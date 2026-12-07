package com.example.music.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.music.ui.theme.AppTheme

/**
 * 列表行点击：Material 水波纹 + 长按触感。
 * 不再整行变灰，也不再按下缩放（那些是 iOS 的反馈方式）。
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressHighlight(onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    this.combinedClickable(
        interactionSource = interaction,
        indication = LocalIndication.current,
        onLongClick = onLongClick?.let { longClick ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                longClick()
            }
        },
        onClick = onClick,
    )
}

/**
 * Material 水波纹点击。函数名沿用旧代码，但不再做按下缩放和每次点击震动。
 * [pressedScale]、[haptic] 只为兼容原有调用点保留，不再生效。
 */
fun Modifier.bounceClick(
    @Suppress("UNUSED_PARAMETER") pressedScale: Float = 0.86f,
    @Suppress("UNUSED_PARAMETER") haptic: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    this.clickable(
        interactionSource = interaction,
        indication = LocalIndication.current,
        onClick = onClick,
    )
}

/** 列表分割线：从 [startIndent] 开始画到右边缘。 */
@Composable
fun Modifier.bottomDivider(show: Boolean = true, startIndent: Dp = 16.dp): Modifier {
    if (!show) return this
    val color = AppTheme.colors.separator
    return this.drawBehind {
        val y = size.height - 0.5.dp.toPx() / 2
        drawLine(
            color = color,
            start = Offset(startIndent.toPx(), y),
            end = Offset(size.width, y),
            strokeWidth = 0.5.dp.toPx(),
        )
    }
}

@Composable
fun Modifier.topDivider(color: Color = AppTheme.colors.separator): Modifier = this.drawBehind {
    drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), 0.5.dp.toPx())
}
