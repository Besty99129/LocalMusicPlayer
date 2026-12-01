package com.example.music.ui.player

import androidx.lifecycle.ViewModel
import com.example.music.core.model.PlaybackState
import com.example.music.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** 迷你播放条和全屏播放页共用 */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val player: PlayerController,
) : ViewModel() {

    val state: StateFlow<PlaybackState> = player.state

    fun togglePlayPause() = player.togglePlayPause()
    fun next() = player.next()
    fun previous() = player.previous()
    fun seekTo(positionMs: Long) = player.seekTo(positionMs)
    fun cycleRepeatMode() = player.cycleRepeatMode()
    fun toggleShuffle() = player.toggleShuffle()
}
