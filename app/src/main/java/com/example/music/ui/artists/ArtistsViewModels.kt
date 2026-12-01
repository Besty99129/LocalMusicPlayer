package com.example.music.ui.artists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.core.model.Artist
import com.example.music.core.model.Song
import com.example.music.library.LibraryRepository
import com.example.music.playback.PlayerController
import com.example.music.ui.common.SongCollectionViewModel
import com.example.music.ui.common.WhileUiSubscribed
import com.example.music.ui.navigation.RouteArgs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ArtistsViewModel @Inject constructor(
    library: LibraryRepository,
) : ViewModel() {
    val artists: StateFlow<List<Artist>?> =
        library.artists().stateIn(viewModelScope, WhileUiSubscribed, null)
}

@HiltViewModel
class ArtistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    library: LibraryRepository,
    player: PlayerController,
) : SongCollectionViewModel(player) {

    val artistName: String = requireNotNull(savedStateHandle.get<String>(RouteArgs.NAME))

    override val songs: StateFlow<List<Song>?> =
        library.songsOfArtist(artistName).stateIn(viewModelScope, WhileUiSubscribed, null)
}
