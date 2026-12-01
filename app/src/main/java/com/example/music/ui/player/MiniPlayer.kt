package com.example.music.ui.player

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.music.R
import com.example.music.core.model.Song
import com.example.music.ui.components.ArtworkImage
import com.example.music.ui.components.bounceClick
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.glass
import dev.chrisbanes.haze.HazeState

val MiniPlayerHeight: Dp = 60.dp
private val MiniPlayerShape = RoundedCornerShape(14.dp)

/** 悬浮在标签栏上方的毛玻璃迷你播放条，点击展开全屏播放页。 */
@Composable
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    hazeState: HazeState,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(MiniPlayerHeight)
            .shadow(16.dp, MiniPlayerShape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.2f))
            .clip(MiniPlayerShape)
            .glass(hazeState)
            .border(0.5.dp, colors.glassBorder, MiniPlayerShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onOpen)
            .padding(horizontal = 8.dp),
    ) {
        ArtworkImage(
            artwork = song.artwork,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.size(44.dp),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = song.title,
                style = AppTheme.typography.subhead,
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = AppTheme.typography.footnote,
                color = colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
            tint = colors.label,
            modifier = Modifier
                .bounceClick(onClick = onTogglePlay)
                .padding(8.dp)
                .size(30.dp),
        )
        Icon(
            imageVector = Icons.Rounded.FastForward,
            contentDescription = stringResource(R.string.action_next),
            tint = colors.label,
            modifier = Modifier
                .bounceClick(onClick = onNext)
                .padding(8.dp)
                .size(28.dp),
        )
    }
}
