package com.example.music.ui.common.actions

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.R
import com.example.music.core.model.Playlist
import com.example.music.core.model.Song
import com.example.music.library.LibraryRepository
import com.example.music.library.PlaylistRepository
import com.example.music.playback.PlayerController
import com.example.music.ui.common.WhileUiSubscribed
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 长按菜单、多选操作背后的逻辑。各个歌曲列表页共用。 */
@HiltViewModel
class SongActionsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val player: PlayerController,
    private val playlistRepo: PlaylistRepository,
    private val library: LibraryRepository,
) : ViewModel() {

    val playlists: StateFlow<List<Playlist>> =
        playlistRepo.playlists().stateIn(viewModelScope, WhileUiSubscribed, emptyList())

    fun playNext(songs: List<Song>) {
        if (songs.isEmpty()) return
        player.playNext(songs)
        toast(
            if (songs.size == 1) context.getString(R.string.toast_play_next)
            else context.getString(R.string.toast_play_next_count, songs.size),
        )
    }

    fun addToPlaylist(playlist: Playlist, songs: List<Song>) {
        viewModelScope.launch {
            val added = playlistRepo.addSongs(playlist.id, songs.map { it.id })
            toastAdded(added, playlist.name)
        }
    }

    fun createPlaylistAndAdd(name: String, songs: List<Song>) {
        viewModelScope.launch {
            val id = playlistRepo.create(name)
            if (songs.isNotEmpty()) toastAdded(playlistRepo.addSongs(id, songs.map { it.id }), name.trim())
        }
    }

    fun removeFromPlaylist(playlistId: Long, songs: List<Song>) {
        viewModelScope.launch {
            playlistRepo.removeSongs(playlistId, songs.map { it.id })
            toast(context.getString(R.string.toast_removed_from_playlist, songs.size))
        }
    }

    /** 文件已被系统删除：从播放队列里去掉，并立即刷新媒体库 */
    fun onDeletedFromDevice(songs: List<Song>) {
        player.removeFromQueue(songs.mapTo(HashSet()) { it.id })
        viewModelScope.launch { library.refresh() }
        toast(context.getString(R.string.toast_deleted, songs.size))
    }

    private fun toastAdded(added: Int, playlistName: String) = toast(
        if (added > 0) context.getString(R.string.toast_added_to_playlist, added, playlistName)
        else context.getString(R.string.toast_already_in_playlist, playlistName),
    )

    private fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}
