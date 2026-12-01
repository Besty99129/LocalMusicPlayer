package com.example.music.ui.songs

import androidx.lifecycle.viewModelScope
import com.example.music.core.model.Song
import com.example.music.library.LibraryRepository
import com.example.music.playback.PlayerController
import com.example.music.ui.common.SongCollectionViewModel
import com.example.music.ui.common.WhileUiSubscribed
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SongsViewModel @Inject constructor(
    library: LibraryRepository,
    player: PlayerController,
) : SongCollectionViewModel(player) {

    override val songs: StateFlow<List<Song>?> =
        library.songs().stateIn(viewModelScope, WhileUiSubscribed, null)
}
