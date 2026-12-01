package com.example.music.ui.common

import androidx.lifecycle.ViewModel
import com.example.music.core.model.Song
import com.example.music.playback.PlayerController
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow

/** 展示一组歌曲并能播放的页面共用的 ViewModel（歌曲、艺人详情、文件夹详情）。 */
abstract class SongCollectionViewModel(
    private val player: PlayerController,
) : ViewModel() {

    /** null 表示还在加载 */
    abstract val songs: StateFlow<List<Song>?>

    fun play(index: Int) {
        songs.value?.let { player.play(it, index) }
    }

    fun shuffle() {
        songs.value?.let { player.playShuffled(it) }
    }
}

/** 页面不可见 5 秒后停止收集数据库，旋转屏幕等短暂中断不会重新查询。 */
val WhileUiSubscribed: SharingStarted = SharingStarted.WhileSubscribed(5_000)
