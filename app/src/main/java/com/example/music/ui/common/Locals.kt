package com.example.music.ui.common

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 底部被迷你播放条和标签栏遮住的高度。列表要留出这段空白，最后一行才不会被挡住。 */
val LocalBottomBarPadding = compositionLocalOf<Dp> { 0.dp }

/** 正在播放的歌曲。只在切歌或播放/暂停时变化，列表据此高亮当前歌曲。 */
@Immutable
data class NowPlayingInfo(val songId: Long? = null, val isPlaying: Boolean = false)

val LocalNowPlaying = compositionLocalOf { NowPlayingInfo() }
