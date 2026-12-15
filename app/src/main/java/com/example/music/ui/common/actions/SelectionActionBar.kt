package com.example.music.ui.common.actions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.music.R
import com.example.music.ui.components.bounceClick
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.DestructiveRed

val SelectionBarHeight: Dp = 64.dp
private val BarShape = RoundedCornerShape(14.dp)

/** 多选模式底部的操作栏：下一首播放 / 添加到歌单 / 删除（或从歌单移除） */
@Composable
fun SelectionActionBar(
    selectedCount: Int,
    isPlaylist: Boolean,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val enabled = selectedCount > 0
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SelectionBarHeight)
            .shadow(16.dp, BarShape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.2f))
            .clip(BarShape)
            .background(colors.card)
            .border(0.5.dp, colors.glassBorder, BarShape),
    ) {
        BarButton(Icons.Rounded.SkipNext, stringResource(R.string.action_play_next), enabled, colors.accent, onPlayNext)
        BarButton(
            Icons.AutoMirrored.Rounded.PlaylistAdd,
            stringResource(R.string.action_add_to_playlist).trimEnd('…'),
            enabled,
            colors.accent,
            onAddToPlaylist,
        )
        BarButton(
            icon = if (isPlaylist) Icons.Rounded.PlaylistRemove else Icons.Rounded.Delete,
            label = stringResource(if (isPlaylist) R.string.action_remove_from_playlist else R.string.action_delete_from_device),
            enabled = enabled,
            tint = DestructiveRed,
            onClick = onRemove,
        )
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: String, enabled: Boolean, tint: Color, onClick: () -> Unit) {
    val color = if (enabled) tint else AppTheme.colors.tertiaryLabel
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .then(if (enabled) Modifier.bounceClick(pressedScale = 0.92f, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = AppTheme.typography.tabLabel, color = color)
    }
}
