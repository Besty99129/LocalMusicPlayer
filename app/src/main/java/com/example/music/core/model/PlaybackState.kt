package com.example.music.core.model

enum class RepeatMode { OFF, ALL, ONE }

/**
 * 播放模式。UI 只认这三种，ExoPlayer 的 repeatMode / shuffleModeEnabled 由
 * [PlayerController.setPlayMode] 负责翻译，避免界面上出现「随机 + 单曲循环」这种含混组合。
 */
enum class PlayMode {
    /** 顺序播放：按队列顺序往下走，播完最后一首就停 */
    SEQUENTIAL,

    /** 随机播放：打散顺序，整轮放完停 */
    SHUFFLE,

    /** 单曲循环：当前这一首反复播 */
    REPEAT_ONE,
}

data class PlaybackState(
    val current: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val queue: List<Song> = emptyList(),
    val index: Int = -1,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffle: Boolean = false,
    val playMode: PlayMode = PlayMode.SEQUENTIAL,
)
