package com.example.music.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.example.music.core.model.RepeatMode
import com.example.music.core.model.Song
import com.example.music.library.artwork.ArtworkLoader

/**
 * Song → Media3 MediaItem。
 * 通过 MediaController 发给后台服务时，MediaItem 里的播放地址会被丢弃，
 * 所以把地址同时放进 requestMetadata，由服务端的 onAddMediaItems 还原。
 */
fun Song.toMediaItem(): MediaItem {
    val playUri = Uri.parse(uri)
    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(playUri)
        .setRequestMetadata(
            MediaItem.RequestMetadata.Builder().setMediaUri(playUri).build(),
        )
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(ArtworkLoader.toUri(artwork))
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build(),
        )
        .build()
}

val MediaItem.songId: Long? get() = mediaId.toLongOrNull()

fun RepeatMode.toPlayerRepeatMode(): Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
}

fun playerRepeatModeToModel(mode: Int): RepeatMode = when (mode) {
    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
    else -> RepeatMode.OFF
}

/** 当前队列里所有歌曲的 ID，按播放列表顺序 */
fun Player.queueSongIds(): List<Long> = (0 until mediaItemCount).mapNotNull { getMediaItemAt(it).songId }
