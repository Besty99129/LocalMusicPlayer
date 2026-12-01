package com.example.music.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.core.model.Song
import com.example.music.ui.common.SongListScreen
import com.example.music.ui.common.actions.PlaylistAddIcon
import com.example.music.ui.common.actions.SongActionContext
import com.example.music.ui.components.ActionSheet
import com.example.music.ui.components.ActionSheetItem
import com.example.music.ui.components.ConfirmDialog
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.ListRow
import com.example.music.ui.components.NameInputDialog
import com.example.music.ui.components.NavIconButton
import com.example.music.ui.components.NavTextButton
import com.example.music.ui.components.SheetTitle
import com.example.music.ui.components.SongRow
import com.example.music.ui.components.bounceClick
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.DestructiveRed
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 歌单详情：播放/随机 + "添加歌曲" + 歌曲列表。
 * 右上角"···"：编辑（拖动排序、移除）、添加歌曲、重命名、删除歌单。
 */
@Composable
fun PlaylistDetailScreen(
    onBack: () -> Unit,
    onAddSongs: (playlistId: Long) -> Unit,
    backLabel: String = stringResource(R.string.category_playlists),
    viewModel: PlaylistDetailViewModel = hiltViewModel(),
) {
    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val name = playlist?.name.orEmpty()
    val currentSongs = songs

    if (editing && currentSongs != null) {
        PlaylistEditor(
            title = name,
            songs = currentSongs,
            onCancel = { editing = false },
            onDone = { ordered, removed ->
                viewModel.saveEdit(ordered, removed)
                editing = false
            },
        )
    } else {
        SongListScreen(
            title = name,
            songs = currentSongs,
            onPlay = viewModel::play,
            onShuffle = viewModel::shuffle,
            onBack = onBack,
            backLabel = backLabel,
            actionContext = SongActionContext.Playlist(viewModel.playlistId),
            navActions = {
                NavIconButton(Icons.Rounded.MoreHoriz, contentDescription = null, onClick = { showMenu = true })
            },
            headerItems = {
                item(key = "__add_songs") {
                    ListRow(
                        title = stringResource(R.string.add_songs),
                        titleColor = AppTheme.colors.accent,
                        onClick = { onAddSongs(viewModel.playlistId) },
                        leading = { PlaylistAddIcon(size = 48.dp) },
                        minHeight = 64.dp,
                    )
                }
            },
            emptyContent = {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = stringResource(R.string.playlist_empty_title),
                    message = stringResource(R.string.playlist_empty_message),
                )
            },
        )
    }

    if (showMenu) {
        ActionSheet(onDismiss = { showMenu = false }) { dismissThen ->
            SheetTitle(name)
            if (!currentSongs.isNullOrEmpty()) {
                ActionSheetItem(Icons.Rounded.SwapVert, stringResource(R.string.edit_playlist), onClick = {
                    dismissThen { editing = true }
                })
            }
            ActionSheetItem(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.add_songs), onClick = {
                dismissThen { onAddSongs(viewModel.playlistId) }
            })
            ActionSheetItem(Icons.Rounded.Edit, stringResource(R.string.rename_playlist), onClick = {
                dismissThen { renaming = true }
            })
            ActionSheetItem(
                Icons.Rounded.Delete,
                stringResource(R.string.delete_playlist),
                destructive = true,
                showDivider = false,
                onClick = { dismissThen { deleting = true } },
            )
        }
    }

    if (renaming) {
        NameInputDialog(
            title = stringResource(R.string.rename_playlist),
            confirmLabel = stringResource(R.string.save),
            initialValue = name,
            onConfirm = {
                renaming = false
                viewModel.rename(it)
            },
            onDismiss = { renaming = false },
        )
    }

    if (deleting) {
        ConfirmDialog(
            message = stringResource(R.string.delete_playlist_confirm, name),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                deleting = false
                viewModel.delete(onDeleted = onBack)
            },
            onDismiss = { deleting = false },
        )
    }
}

/** 编辑模式：拖动右侧把手排序，点击左侧红色按钮移除。点"完成"才保存。 */
@Composable
private fun PlaylistEditor(
    title: String,
    songs: List<Song>,
    onCancel: () -> Unit,
    onDone: (ordered: List<Song>, removed: List<Song>) -> Unit,
) {
    var working by remember(songs) { mutableStateOf(songs) }
    var removed by remember(songs) { mutableStateOf(emptyList<Song>()) }
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        working = working.toMutableList().apply {
            val fromIndex = indexOfFirst { it.id == from.key }
            val toIndex = indexOfFirst { it.id == to.key }
            if (fromIndex >= 0 && toIndex >= 0) add(toIndex, removeAt(fromIndex))
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    BackHandler(onBack = onCancel)

    LargeTitleScreen(
        title = title,
        listState = listState,
        navLeading = { NavTextButton(stringResource(R.string.cancel), onClick = onCancel) },
        actions = {
            NavTextButton(stringResource(R.string.done), bold = true, onClick = { onDone(working, removed) })
        },
    ) {
        item(key = "__hint") {
            Text(
                text = stringResource(R.string.edit_playlist_hint),
                style = AppTheme.typography.footnote,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
        }
        items(working, key = { it.id }) { song ->
            ReorderableItem(reorderState, key = song.id) { isDragging ->
                val elevation by animateDpAsState(if (isDragging) 10.dp else 0.dp, label = "dragElevation")
                SongRow(
                    song = song,
                    subtitle = song.artist,
                    isCurrent = false,
                    showDivider = true,
                    onClick = {},
                    modifier = Modifier.shadow(elevation),
                    leading = {
                        RemoveButton {
                            working = working - song
                            removed = removed + song
                        }
                    },
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = null,
                            tint = AppTheme.colors.tertiaryLabel,
                            modifier = Modifier
                                .draggableHandle(
                                    onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .size(24.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .bounceClick(onClick = onClick)
            .size(24.dp)
            .background(DestructiveRed, CircleShape),
    ) {
        Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}
