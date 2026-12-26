package com.example.music.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.music.core.prefs.SettingsRepository
import com.example.music.core.model.PlayMode
import com.example.music.core.model.PlaybackState
import com.example.music.lyrics.LYRIC_OFFSET_DEFAULT_MS
import com.example.music.lyrics.LYRIC_OFFSET_STEP_MS
import com.example.music.lyrics.LyricsRepository
import com.example.music.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 迷你播放条和全屏播放页共用 */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val player: PlayerController,
    private val lyricsRepository: LyricsRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<PlaybackState> = player.state

    private val _lyrics = MutableStateFlow<LyricsUiState>(LyricsUiState.None)
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()

    /** 全局歌词偏移：来自 DataStore，切歌不重置，重启 App 后自动恢复。 */
    val lyricOffsetMs: StateFlow<Int> = settings.lyricOffsetMs
        .stateIn(viewModelScope, SharingStarted.Eagerly, LYRIC_OFFSET_DEFAULT_MS)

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

    /** 歌词快进 0.5s：歌词相对播放进度提前出现。 */
    fun speedUpLyrics() {
        viewModelScope.launch { settings.adjustLyricOffsetMs(LYRIC_OFFSET_STEP_MS) }
    }

    /** 歌词减慢 0.5s：歌词相对播放进度延后出现。 */
    fun slowDownLyrics() {
        viewModelScope.launch { settings.adjustLyricOffsetMs(-LYRIC_OFFSET_STEP_MS) }
    }

    /** 清除手动累计偏移，回到新的归零基准（默认整体提前 0.5s）。 */
    fun resetLyricOffset() {
        viewModelScope.launch { settings.setLyricOffsetMs(LYRIC_OFFSET_DEFAULT_MS) }
    }
}
