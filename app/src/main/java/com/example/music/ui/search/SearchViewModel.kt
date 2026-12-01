package com.example.music.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.core.model.Artist
import com.example.music.core.model.Folder
import com.example.music.core.model.Playlist
import com.example.music.core.model.Song
import com.example.music.core.prefs.SearchHistoryRepository
import com.example.music.library.LibraryRepository
import com.example.music.library.PlaylistRepository
import com.example.music.library.search.LocalSearch
import com.example.music.library.search.SearchResults
import com.example.music.playback.PlayerController
import com.example.music.ui.common.WhileUiSubscribed
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    library: LibraryRepository,
    playlistRepo: PlaylistRepository,
    private val history: SearchHistoryRepository,
    private val player: PlayerController,
) : ViewModel() {

    val query: StateFlow<String> = savedStateHandle.getStateFlow(KEY_QUERY, "")

    val recentTerms: StateFlow<List<String>> =
        history.terms.stateIn(viewModelScope, WhileUiSubscribed, emptyList())

    private val sources = combine(
        library.songs(),
        library.artists(),
        playlistRepo.playlists(),
        library.folders(),
    ) { songs, artists, playlists, folders -> Sources(songs, artists, playlists, folders) }

    /** null 表示关键词为空（显示最近搜索） */
    @OptIn(FlowPreview::class)
    val results: StateFlow<SearchResults?> =
        combine(query.debounce(DEBOUNCE_MS), sources) { q, src ->
            if (q.isBlank()) null else LocalSearch.search(q, src.songs, src.artists, src.playlists, src.folders)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, WhileUiSubscribed, null)

    fun onQueryChange(value: String) {
        savedStateHandle[KEY_QUERY] = value
    }

    /** 按下键盘上的"搜索"，或点了某个结果：记入最近搜索 */
    fun rememberQuery() {
        val q = query.value
        if (q.isNotBlank()) viewModelScope.launch { history.add(q) }
    }

    fun removeRecent(term: String) {
        viewModelScope.launch { history.remove(term) }
    }

    fun clearRecent() {
        viewModelScope.launch { history.clear() }
    }

    fun play(songs: List<Song>, index: Int) {
        rememberQuery()
        player.play(songs, index)
    }

    private data class Sources(
        val songs: List<Song>,
        val artists: List<Artist>,
        val playlists: List<Playlist>,
        val folders: List<Folder>,
    )

    private companion object {
        const val KEY_QUERY = "query"
        const val DEBOUNCE_MS = 150L
    }
}
