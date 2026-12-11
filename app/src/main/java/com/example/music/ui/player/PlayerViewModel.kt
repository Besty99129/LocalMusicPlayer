package com.example.music.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.core.model.PlayMode
import com.example.music.core.model.PlaybackState
import com.example.music.lyrics.LyricsRepository
import com.example.music.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 迷你播放条和全屏播放页共用 */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val player: PlayerController,
    private val lyricsRepository: LyricsRepository,
) : ViewModel() {

    val state: StateFlow<PlaybackState> = player.state

    private val _lyrics = MutableStateFlow<LyricsUiState>(LyricsUiState.None)
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()

    init {
        viewModelScope.launch {
            player.state
                .map { it.current }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collectLatest { song ->
                    if (song == null) {
                        _lyrics.value = LyricsUiState.None
                        return@collectLatest
                    }
                    _lyrics.value = LyricsUiState.Loading
                    val parsed = lyricsRepository.load(song)
                    _lyrics.value = if (parsed == null) LyricsUiState.None else LyricsUiState.Ready(parsed)
                }
        }
    }

    /** 用户新放了 .lrc 文件后，可以从歌词页重新读取。 */
    fun reloadLyrics() {
        val song = player.state.value.current ?: return
        lyricsRepository.invalidate(song.id)
        viewModelScope.launch {
            _lyrics.value = LyricsUiState.Loading
            val parsed = lyricsRepository.load(song, force = true)
            _lyrics.value = if (parsed == null) LyricsUiState.None else LyricsUiState.Ready(parsed)
        }
    }

    fun togglePlayPause() = player.togglePlayPause()
    fun next() = player.next()
    fun previous() = player.previous()
    fun seekTo(positionMs: Long) = player.seekTo(positionMs)
    fun cycleRepeatMode() = player.cycleRepeatMode()
    fun toggleShuffle() = player.toggleShuffle()
    fun setPlayMode(mode: PlayMode) = player.setPlayMode(mode)
    fun playAt(index: Int) = player.playAt(index)
}
