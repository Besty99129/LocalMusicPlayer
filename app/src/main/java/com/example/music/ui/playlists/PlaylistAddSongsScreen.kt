package com.example.music.ui.playlists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.NavTextButton
import com.example.music.ui.components.SongRow
import com.example.music.ui.components.bounceClick
import com.example.music.ui.theme.AppTheme

/**
 * 为歌单挑选歌曲：勾选后点"完成"一次性加入；已在歌单里的显示为已勾选、不可点。
 *
 * 列表上方有一行"全选 / 全不选"：几百首歌的时候不用一首首点。
 */
@Composable
fun PlaylistAddSongsScreen(
    onClose: () -> Unit,
    viewModel: PlaylistAddSongsViewModel = hiltViewModel(),
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val existing by viewModel.existing.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(emptySet<Long>()) }

    LargeTitleScreen(
        title = stringResource(R.string.add_songs),
        navLeading = { NavTextButton(stringResource(R.string.cancel), onClick = onClose) },
        actions = {
            NavTextButton(
                text = if (selected.isEmpty()) stringResource(R.string.done) else stringResource(R.string.add_songs_done, selected.size),
                bold = true,
                enabled = selected.isNotEmpty(),
                onClick = { viewModel.add(selected, onDone = onClose) },
            )
        },
    ) {
        val list = songs ?: return@LargeTitleScreen
        if (list.isEmpty()) {
            item { EmptyState(icon = Icons.Rounded.MusicOff, title = stringResource(R.string.empty_list)) }
            return@LargeTitleScreen
        }

        // 可勾选的是"还没在这个歌单里"的歌；已有的那部分不能重复添加
        val selectable = list.mapNotNull { song -> song.id.takeIf { it !in existing } }
        val allSelected = selectable.isNotEmpty() && selected.size == selectable.size

        item(key = "__select_all") {
            SelectAllRow(
                allSelected = allSelected,
                selectedCount = selected.size,
                onToggle = { selected = if (allSelected) emptySet() else selectable.toSet() },
            )
        }

        itemsIndexed(list, key = { _, song -> song.id }) { index, song ->
            val inPlaylist = song.id in existing
            SongRow(
                song = song,
                subtitle = song.artist,
                isCurrent = false,
                showDivider = index < list.lastIndex,
                selected = inPlaylist || song.id in selected,
                enabled = !inPlaylist,
                onClick = { selected = if (song.id in selected) selected - song.id else selected + song.id },
            )
        }
    }
}

/** 列表顶部的「全选 / 全不选」行，右侧显示已选数量 */
@Composable
private fun SelectAllRow(
    allSelected: Boolean,
    selectedCount: Int,
    onToggle: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(pressedScale = 0.98f, haptic = false, onClick = onToggle)
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
    ) {
        Text(
            text = stringResource(if (allSelected) R.string.deselect_all else R.string.select_all),
            style = AppTheme.typography.body,
            color = colors.accent,
        )
        if (selectedCount > 0) {
            Text(
                text = stringResource(R.string.selected_count, selectedCount),
                style = AppTheme.typography.footnote,
                color = colors.secondaryLabel,
            )
        }
    }
}
