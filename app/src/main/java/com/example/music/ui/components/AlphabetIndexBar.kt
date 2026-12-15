package com.example.music.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.music.ui.theme.AppTheme

/**
 * 右侧 A–Z 快速索引条：点按或上下滑动跳到对应字母。
 * 高度限制在 [modifier] 给出的区域里（调用方让开顶栏和底栏）：屏幕矮、字母多时自动压缩间距。
 * 字母大小按 dp 固定，不跟随系统字体放大（iOS 的索引条也是这样），否则大字体下会挤成一团。
 */
@Composable
fun AlphabetIndexBar(
    letters: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (letters.size < 2) return
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    var lastLetter by remember { mutableStateOf<String?>(null) }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(24.dp)
            .fillMaxHeight(),
    ) {
        val cellHeight = minOf(MaxCellHeight, maxHeight / letters.size)
        val fontSize = with(density) { (LetterSize * (cellHeight / MaxCellHeight).coerceAtLeast(0.7f)).toSp() }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .pointerInput(letters) {
                    fun select(y: Float) {
                        val index = (y / size.height * letters.size).toInt().coerceIn(letters.indices)
                        val letter = letters[index]
                        if (letter != lastLetter) {
                            lastLetter = letter
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnSelect(letter)
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        select(down.position.y)
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (change.pressed) {
                                change.consume()
                                select(change.position.y)
                            }
                        } while (change.pressed)
                        lastLetter = null
                    }
                },
        ) {
            letters.forEach { letter ->
                Text(
                    text = letter,
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.accent,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .height(cellHeight)
                        .wrapContentHeight()
                        .padding(horizontal = 4.dp),
                )
            }
        }
    }
}

private val MaxCellHeight = 16.dp
private val LetterSize = 11.dp
