package com.example.music.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.music.ui.theme.AppTheme

/** iOS 风格的点击反馈：按下时整行变灰，没有 Android 的水波纹。可选长按（带触感）。 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressHighlight(onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val highlight = AppTheme.colors.fill
    val haptic = LocalHapticFeedback.current
    this
        .background(if (pressed) highlight else Color.Transparent)
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            onLongClick = onLongClick?.let { longClick ->
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    longClick()
                }
            },
            onClick = onClick,
        )
}

/** 按下时轻微缩小、松开后弹回，并带轻触感。用于播放控制按钮。 */
fun Modifier.bounceClick(
    pressedScale: Float = 0.86f,
    haptic: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bounce",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = interaction, indication = null) {
            if (haptic) hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** iOS 的缩进分割线：从 [startIndent] 开始画到右边缘。 */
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
