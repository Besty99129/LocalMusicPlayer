package com.example.music.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.core.model.Song
import com.example.music.library.LibraryRepository
import com.example.music.library.ScanStatus
import com.example.music.playback.PlayerController
import com.example.music.ui.common.WhileUiSubscribed
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val player: PlayerController,
) : ViewModel() {

    val recentlyAdded: StateFlow<List<Song>> =
        library.recentlyAdded(RECENT_LIMIT).stateIn(viewModelScope, WhileUiSubscribed, emptyList())

    val songCount: StateFlow<Int?> =
        library.songCount().stateIn(viewModelScope, WhileUiSubscribed, null)

    val scanStatus: StateFlow<ScanStatus> = library.scanStatus

    fun playRecent(index: Int) = player.play(recentlyAdded.value, index)

    fun rescan() {
        viewModelScope.launch { library.rescan() }
    }

    private companion object {
        const val RECENT_LIMIT = 12
    }
}
