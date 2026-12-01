package com.example.music.ui.playlists

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.NavTextButton
import com.example.music.ui.components.SongRow

/** 为歌单挑选歌曲：勾选后点"完成"一次性加入；已在歌单里的显示为已勾选、不可点。 */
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
