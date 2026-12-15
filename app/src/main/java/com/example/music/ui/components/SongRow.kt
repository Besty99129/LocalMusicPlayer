package com.example.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.music.core.model.Song
import com.example.music.ui.theme.AppTheme

private val ArtworkSize = 48.dp
private val RowStart = 16.dp
private val RowMinHeight = 64.dp

/**
 * 歌曲行：圆角小封面 + 标题 + 副标题；正在播放的歌曲用主色高亮。
 *
 * @param selected 多选模式下是否选中；为 null 表示不在多选模式
 * @param enabled 为 false 时变灰且不可点（例如"添加歌曲"页里已在歌单中的歌）
 * @param leading 封面左侧的额外内容（例如编辑歌单时的移除按钮）
 * @param trailing 替换右侧默认内容（例如编辑歌单时的拖动把手）
 */
@Composable
fun SongRow(
    song: Song,
    subtitle: String,
    isCurrent: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .background(colors.background)
            .then(if (enabled) Modifier.pressHighlight(onLongClick = onLongClick, onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.4f),
    ) {
        AnimatedVisibility(
            visible = selected != null,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
        ) {
            SelectionCheck(
                checked = selected == true,
                modifier = Modifier.padding(start = RowStart),
            )
        }
        if (leading != null) {
            Box(Modifier.padding(start = RowStart)) { leading() }
        }
        ArtworkImage(
            artwork = song.artwork,
            shape = RoundedCornerShape(6.dp),
            placeholderText = song.title,
            modifier = Modifier
                .padding(start = RowStart)
                .size(ArtworkSize),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = RowMinHeight)
                .padding(start = 12.dp)
                .bottomDivider(showDivider, startIndent = 0.dp),
        ) {
            // 字体调大时两行文字会超过 64dp，这里的上下留白保证行高跟着撑开
            Column(
                Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    text = song.title,
                    style = AppTheme.typography.body,
                    color = if (isCurrent) colors.accent else colors.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = AppTheme.typography.subhead,
                    color = colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when {
                trailing != null -> trailing()
                isCurrent && selected == null -> Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(20.dp),
                )
                else -> HorizontalSpace(16.dp)
            }
        }
    }
}

/** 多选用的圆形勾选框：选中时主色实心 + 白色对勾 */
@Composable
fun SelectionCheck(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (checked) colors.accent else Color.Transparent)
            .then(if (checked) Modifier else Modifier.border(1.5.dp, colors.tertiaryLabel, CircleShape)),
    ) {
        if (checked) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}
