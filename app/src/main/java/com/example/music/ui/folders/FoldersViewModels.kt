package com.example.music.ui.folders

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.core.model.Folder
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
class FoldersViewModel @Inject constructor(
    library: LibraryRepository,
) : ViewModel() {
    val folders: StateFlow<List<Folder>?> =
        library.folders().stateIn(viewModelScope, WhileUiSubscribed, null)
}

@HiltViewModel
class FolderDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    library: LibraryRepository,
    player: PlayerController,
) : SongCollectionViewModel(player) {

    private val folderPath: String = requireNotNull(savedStateHandle.get<String>(RouteArgs.PATH))
    val folderName: String = requireNotNull(savedStateHandle.get<String>(RouteArgs.NAME))

    override val songs: StateFlow<List<Song>?> =
        library.songsOfFolder(folderPath).stateIn(viewModelScope, WhileUiSubscribed, null)
}
