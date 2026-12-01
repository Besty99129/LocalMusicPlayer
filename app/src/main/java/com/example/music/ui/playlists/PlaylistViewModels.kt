package com.example.music.ui.playlists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.core.model.Playlist
import com.example.music.core.model.Song
import com.example.music.library.LibraryRepository
import com.example.music.library.PlaylistRepository
import com.example.music.playback.PlayerController
import com.example.music.ui.common.SongCollectionViewModel
import com.example.music.ui.common.WhileUiSubscribed
import com.example.music.ui.navigation.RouteArgs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val repo: PlaylistRepository,
    private val player: PlayerController,
) : ViewModel() {

    val playlists: StateFlow<List<Playlist>?> =
        repo.playlists().stateIn(viewModelScope, WhileUiSubscribed, null)

    fun create(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch { onCreated(repo.create(name)) }
    }

    fun rename(playlist: Playlist, name: String) {
        viewModelScope.launch { repo.rename(playlist.id, name) }
    }

    fun delete(playlist: Playlist) {
        viewModelScope.launch { repo.delete(playlist.id) }
    }

    fun play(playlist: Playlist) {
        viewModelScope.launch {
            val songs = repo.songsOfOnce(playlist.id)
            if (songs.isNotEmpty()) player.play(songs, 0)
        }
    }
}

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: PlaylistRepository,
    player: PlayerController,
) : SongCollectionViewModel(player) {

    val playlistId: Long = requireNotNull(savedStateHandle.get<Long>(RouteArgs.ID))

    /** 歌单被删除后变为 null */
    val playlist: StateFlow<Playlist?> =
        repo.playlist(playlistId).stateIn(viewModelScope, WhileUiSubscribed, null)

    override val songs: StateFlow<List<Song>?> =
        repo.songsOf(playlistId).stateIn(viewModelScope, WhileUiSubscribed, null)

    fun rename(name: String) {
        viewModelScope.launch { repo.rename(playlistId, name) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repo.delete(playlistId)
            onDeleted()
        }
    }

    /** 保存编辑：新的顺序 + 被移除的歌曲 */
    fun saveEdit(ordered: List<Song>, removed: Collection<Song>) {
        viewModelScope.launch {
            repo.applyEdit(playlistId, ordered.map { it.id }, removed.map { it.id })
        }
    }
}

@HiltViewModel
class PlaylistAddSongsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    library: LibraryRepository,
    private val repo: PlaylistRepository,
) : ViewModel() {

    private val playlistId: Long = requireNotNull(savedStateHandle.get<Long>(RouteArgs.ID))

    val songs: StateFlow<List<Song>?> = library.songs().stateIn(viewModelScope, WhileUiSubscribed, null)

    /** 已在歌单里的歌曲，界面上显示为已勾选且不可点 */
    val existing: StateFlow<Set<Long>> =
        repo.songIdsOf(playlistId).stateIn(viewModelScope, WhileUiSubscribed, emptySet())

    /** 按列表顺序加入歌单 */
    fun add(selectedIds: Set<Long>, onDone: () -> Unit) {
        val ordered = songs.value.orEmpty().filter { it.id in selectedIds }.map { it.id }
        viewModelScope.launch {
            repo.addSongs(playlistId, ordered)
            onDone()
        }
    }
}
