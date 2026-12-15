package com.example.music.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.music.R
import com.example.music.core.model.PlaybackState
import com.example.music.core.model.Song
import com.example.music.ui.components.ArtworkImage
import com.example.music.ui.components.pressHighlight
import com.example.music.ui.theme.AppTheme
import kotlinx.coroutines.launch

private val PanelShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
private val HandleWidth = 36.dp
private val QueueRowHeight = 58.dp
private val QueueArtworkSize = 42.dp
private val QueueHeaderHeight = 104.dp

/**
 * 当前播放列表抽屉。从底部升起，拖动顶部把手可以下拉收起，点遮罩或返回键也能收起。
 * 列表里点某一首直接切歌（不关闭面板，方便连着挑）。
 */
@Composable
fun QueuePanel(
    visible: Boolean,
    state: PlaybackState,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    val dragOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val scrimInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(visible) {
        if (!visible) dragOffset.snapTo(0f)
    }
    BackHandler(enabled = visible, onBack = onDismiss)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelMaxHeight = maxHeight * 0.64f
        // 面板高度跟着内容走：歌少时不留一大片空白，歌多时封顶到屏幕 64%
        val panelHeight = (QueueHeaderHeight + QueueRowHeight * state.queue.size)
            .coerceIn(200.dp, panelMaxHeight)
        val dismissThreshold = with(LocalDensity.current) { 96.dp.toPx() }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(300)) { full -> full },
            exit = slideOutVertically(tween(240)) { full -> full },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(panelHeight)
                    .graphicsLayer { translationY = dragOffset.value }
                    .background(colors.card, PanelShape)
                    .navigationBarsPadding(),
            ) {
                QueueHeader(
                    count = state.queue.size,
                    dragModifier = Modifier.pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, delta ->
                                scope.launch {
                                    dragOffset.snapTo((dragOffset.value + delta).coerceAtLeast(0f))
                                }
                            },
                            onDragEnd = {
                                if (dragOffset.value > dismissThreshold) {
                                    scope.launch { dragOffset.animateTo(0f, tween(160)) }
                                    onDismiss()
                                } else {
                                    scope.launch { dragOffset.animateTo(0f, spring()) }
                                }
                            },
                            onDragCancel = { scope.launch { dragOffset.animateTo(0f, spring()) } },
                        )
                    },
                )

                if (state.queue.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.queue_empty),
                            style = AppTheme.typography.footnote,
                            color = colors.tertiaryLabel,
                        )
                    }
                } else {
                    val listState = rememberLazyListState()
                    LaunchedEffect(visible, state.index) {
                        if (visible && state.index >= 0) {
                            listState.scrollToItem(state.index.coerceIn(0, state.queue.lastIndex))
                        }
                    }
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(state.queue, key = { _, song -> song.id }) { index, song ->
                            QueueRow(
                                song = song,
                                isCurrent = index == state.index,
                                onClick = { onSelect(index) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueHeader(count: Int, dragModifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = dragModifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
    ) {
        Box(
            Modifier
                .size(width = HandleWidth, height = 4.dp)
                .background(colors.tertiaryLabel.copy(alpha = 0.55f), CircleShape),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.queue_title),
                style = AppTheme.typography.title3,
                color = colors.label,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.queue_count, count),
                style = AppTheme.typography.caption,
                color = colors.tertiaryLabel,
            )
        }
    }
}

@Composable
private fun QueueRow(song: Song, isCurrent: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = QueueRowHeight)
            .pressHighlight(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        ArtworkImage(
            artwork = song.artwork,
            shape = RoundedCornerShape(7.dp),
            placeholderText = song.title,
            modifier = Modifier.size(QueueArtworkSize),
        )
        Spacer(Modifier.width(12.dp))
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = song.title,
                style = AppTheme.typography.subhead,
                color = if (isCurrent) colors.accent else colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = AppTheme.typography.caption,
                color = colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
