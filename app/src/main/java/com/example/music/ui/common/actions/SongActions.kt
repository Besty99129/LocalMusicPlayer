package com.example.music.ui.common.actions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.core.model.Playlist
import com.example.music.core.model.Song
import com.example.music.ui.components.ActionSheet
import com.example.music.ui.components.ActionSheetItem
import com.example.music.ui.components.ArtworkImage
import com.example.music.ui.components.ListRow
import com.example.music.ui.components.NameInputDialog
import com.example.music.ui.components.SheetTitle
import com.example.music.ui.theme.AppTheme

/**
 * 一个页面里所有歌曲操作的入口和弹窗状态。
 *
 * 用法：
 * ```
 * val actions = rememberSongActions(SongActionContext.Library, onSelect = { ... })
 * SongRow(onLongClick = { actions.openMenu(song) })
 * SongActionsSheets(actions)   // 渲染长按菜单、选择歌单、歌曲信息等弹窗
 * ```
 */
@Stable
class SongActions internal constructor(
    val context: SongActionContext,
    internal val viewModel: SongActionsViewModel,
    internal val deleter: SongDeleter,
) {
    internal var menuSong by mutableStateOf<Song?>(null)
    internal var pickPlaylistFor by mutableStateOf<List<Song>?>(null)
    internal var newPlaylistFor by mutableStateOf<List<Song>?>(null)
    internal var infoSong by mutableStateOf<Song?>(null)

    /** 长按菜单里"多选"的处理；为 null 时菜单不显示"多选" */
    internal var onSelect: ((Song) -> Unit)? = null

    fun openMenu(song: Song) {
        menuSong = song
    }

    fun playNext(songs: List<Song>) = viewModel.playNext(songs)

    fun addToPlaylist(songs: List<Song>) {
        if (songs.isNotEmpty()) pickPlaylistFor = songs
    }

    fun showInfo(song: Song) {
        infoSong = song
    }

    /** 按场景删除：歌单里是"从歌单移除"，其他地方是"从手机删除" */
    fun remove(songs: List<Song>) {
        if (songs.isEmpty()) return
        when (context) {
            SongActionContext.Library -> deleter.delete(songs)
            is SongActionContext.Playlist -> viewModel.removeFromPlaylist(context.playlistId, songs)
        }
    }

    val isPlaylist: Boolean get() = context is SongActionContext.Playlist
}

@Composable
fun rememberSongActions(
    context: SongActionContext,
    onSelect: ((Song) -> Unit)? = null,
): SongActions {
    val viewModel: SongActionsViewModel = hiltViewModel()
    val deleter = rememberSongDeleter(onDeleted = viewModel::onDeletedFromDevice)
    val actions = remember(context, viewModel, deleter) { SongActions(context, viewModel, deleter) }
    actions.onSelect = onSelect
    return actions
}

/** 渲染 [SongActions] 相关的所有弹窗 */
@Composable
fun SongActionsSheets(actions: SongActions) {
    actions.menuSong?.let { song -> SongMenuSheet(actions, song) }
    actions.pickPlaylistFor?.let { songs -> PickPlaylistSheet(actions, songs) }
    actions.newPlaylistFor?.let { songs ->
        NameInputDialog(
            title = stringResource(R.string.new_playlist_title),
            confirmLabel = stringResource(R.string.create),
            onConfirm = { name ->
                actions.newPlaylistFor = null
                actions.viewModel.createPlaylistAndAdd(name, songs)
            },
            onDismiss = { actions.newPlaylistFor = null },
        )
    }
    actions.infoSong?.let { song -> SongInfoSheet(song, onDismiss = { actions.infoSong = null }) }
    DeleteConfirmDialog(actions.deleter)
}

/** 长按菜单 */
@Composable
private fun SongMenuSheet(actions: SongActions, song: Song) {
    val onSelect = actions.onSelect
    ActionSheet(
        onDismiss = { actions.menuSong = null },
        header = { SongSheetHeader(song) },
    ) { dismissThen ->
        ActionSheetItem(Icons.Rounded.SkipNext, stringResource(R.string.action_play_next), onClick = {
            dismissThen { actions.playNext(listOf(song)) }
        })
        ActionSheetItem(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.action_add_to_playlist), onClick = {
            dismissThen { actions.addToPlaylist(listOf(song)) }
        })
        ActionSheetItem(Icons.Rounded.Info, stringResource(R.string.action_song_info), onClick = {
            dismissThen { actions.showInfo(song) }
        })
        if (onSelect != null) {
            ActionSheetItem(Icons.Rounded.CheckCircleOutline, stringResource(R.string.action_select), onClick = {
                dismissThen { onSelect(song) }
            })
        }
        ActionSheetItem(
            icon = if (actions.isPlaylist) Icons.Rounded.PlaylistRemove else Icons.Rounded.Delete,
            label = stringResource(
                if (actions.isPlaylist) R.string.action_remove_from_playlist else R.string.action_delete_from_device,
            ),
            destructive = true,
            showDivider = false,
            onClick = { dismissThen { actions.remove(listOf(song)) } },
        )
    }
}

/** 选择要加入的歌单 */
@Composable
private fun PickPlaylistSheet(actions: SongActions, songs: List<Song>) {
    val playlists by actions.viewModel.playlists.collectAsStateWithLifecycle()
    val colors = AppTheme.colors
    ActionSheet(onDismiss = { actions.pickPlaylistFor = null }) { dismissThen ->
        SheetTitle(stringResource(R.string.action_add_to_playlist).trimEnd('…'))
        LazyColumn(Modifier.heightIn(max = 460.dp)) {
            item(key = "__new") {
                ListRow(
                    title = stringResource(R.string.new_playlist),
                    titleColor = colors.accent,
                    onClick = { dismissThen { actions.newPlaylistFor = songs } },
                    leading = { PlaylistAddIcon() },
                    showDivider = playlists.isNotEmpty(),
                    minHeight = 60.dp,
                )
            }
            items(playlists, key = { it.id }) { playlist ->
                PlaylistPickRow(playlist, showDivider = playlist != playlists.last()) {
                    dismissThen { actions.viewModel.addToPlaylist(playlist, songs) }
                }
            }
        }
    }
}

@Composable
private fun PlaylistPickRow(playlist: Playlist, showDivider: Boolean, onClick: () -> Unit) {
    ListRow(
        title = playlist.name,
        subtitle = pluralStringResource(R.plurals.song_count, playlist.songCount, playlist.songCount),
        onClick = onClick,
        leading = {
            ArtworkImage(
                artwork = playlist.artwork,
                shape = RoundedCornerShape(6.dp),
                placeholderText = playlist.name,
                modifier = Modifier.size(44.dp),
            )
        },
        showDivider = showDivider,
        minHeight = 60.dp,
    )
}

/** "新建歌单"前面的加号图标 */
@Composable
fun PlaylistAddIcon(size: Dp = 44.dp) {
    val colors = AppTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.fill),
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent, modifier = Modifier.size(size * 0.55f))
    }
}

/** 操作表顶部的歌曲信息 */
@Composable
internal fun SongSheetHeader(song: Song) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
    ) {
        ArtworkImage(
            artwork = song.artwork,
            shape = RoundedCornerShape(8.dp),
            placeholderText = song.title,
            modifier = Modifier.size(52.dp),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(song.title, style = AppTheme.typography.headline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = AppTheme.typography.subhead, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
