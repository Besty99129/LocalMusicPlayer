package com.example.music.ui.playlists

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.core.model.Playlist
import com.example.music.ui.common.actions.PlaylistAddIcon
import com.example.music.ui.components.ActionSheet
import com.example.music.ui.components.ActionSheetItem
import com.example.music.ui.components.ArtworkImage
import com.example.music.ui.components.Chevron
import com.example.music.ui.components.ConfirmDialog
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.ListRow
import com.example.music.ui.components.NameInputDialog
import com.example.music.ui.components.SheetTitle
import com.example.music.ui.theme.AppTheme

/** 歌单行：封面 + 名称 + 歌曲数。歌单列表和搜索结果共用。 */
@Composable
fun PlaylistRow(
    playlist: Playlist,
    showDivider: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    ListRow(
        title = playlist.name,
        subtitle = pluralStringResource(R.plurals.song_count, playlist.songCount, playlist.songCount),
        onClick = onClick,
        onLongClick = onLongClick,
        leading = {
            ArtworkImage(
                artwork = playlist.artwork,
                shape = RoundedCornerShape(6.dp),
                placeholderText = playlist.name,
                modifier = Modifier.size(56.dp),
            )
        },
        trailing = { Chevron() },
        showDivider = showDivider,
        minHeight = 72.dp,
    )
}

/** 歌单列表：顶部"新建歌单"，下面是所有歌单；长按歌单可播放、重命名、删除。 */
@Composable
fun PlaylistsScreen(
    onBack: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Playlist?>(null) }
    var renaming by remember { mutableStateOf<Playlist?>(null) }
    var deleting by remember { mutableStateOf<Playlist?>(null) }

    LargeTitleScreen(
        title = stringResource(R.string.category_playlists),
        onBack = onBack,
        backLabel = stringResource(R.string.library_title),
    ) {
        val list = playlists ?: return@LargeTitleScreen
        item(key = "__new") {
            ListRow(
                title = stringResource(R.string.new_playlist),
                titleColor = AppTheme.colors.accent,
                onClick = { creating = true },
                leading = { PlaylistAddIcon(size = 56.dp) },
                showDivider = list.isNotEmpty(),
                minHeight = 72.dp,
            )
        }
        if (list.isEmpty()) {
            item(key = "__empty") {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = stringResource(R.string.playlists_empty_title),
                    message = stringResource(R.string.playlists_empty_message),
                )
            }
        }
        itemsIndexed(list, key = { _, p -> p.id }) { index, playlist ->
            PlaylistRow(
                playlist = playlist,
                showDivider = index < list.lastIndex,
                onClick = { onOpenPlaylist(playlist.id) },
                onLongClick = { menuFor = playlist },
            )
        }
    }

    if (creating) {
        NameInputDialog(
            title = stringResource(R.string.new_playlist_title),
            confirmLabel = stringResource(R.string.create),
            onConfirm = { name ->
                creating = false
                viewModel.create(name, onCreated = onOpenPlaylist)
            },
            onDismiss = { creating = false },
        )
    }

    menuFor?.let { playlist ->
        ActionSheet(onDismiss = { menuFor = null }) { dismissThen ->
            SheetTitle(playlist.name)
            ActionSheetItem(Icons.Rounded.PlayArrow, stringResource(R.string.play), onClick = {
                dismissThen { viewModel.play(playlist) }
            })
            ActionSheetItem(Icons.Rounded.Edit, stringResource(R.string.rename_playlist), onClick = {
                dismissThen { renaming = playlist }
            })
            ActionSheetItem(
                Icons.Rounded.Delete,
                stringResource(R.string.delete_playlist),
                destructive = true,
                showDivider = false,
                onClick = { dismissThen { deleting = playlist } },
            )
        }
    }

    renaming?.let { playlist ->
        NameInputDialog(
            title = stringResource(R.string.rename_playlist),
            confirmLabel = stringResource(R.string.save),
            initialValue = playlist.name,
            onConfirm = { name ->
                renaming = null
                viewModel.rename(playlist, name)
            },
            onDismiss = { renaming = null },
        )
    }

    deleting?.let { playlist ->
        ConfirmDialog(
            message = stringResource(R.string.delete_playlist_confirm, playlist.name),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                deleting = null
                viewModel.delete(playlist)
            },
            onDismiss = { deleting = null },
        )
    }
}
