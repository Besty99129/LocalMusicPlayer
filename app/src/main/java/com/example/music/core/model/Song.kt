package com.example.music.core.model

/**
 * 一首本地歌曲。
 * 本包只用纯 Kotlin 类型，不依赖 Android，方便以后在 Kotlin Multiplatform 中复用。
 */
data class Song(
    val id: Long,
    /** content:// 播放地址 */
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    /** 所在目录的完整路径，如 /storage/emulated/0/Music/周杰伦 */
    val folderPath: String,
    val folderName: String,
    val fileName: String,
    val mimeType: String,
    val size: Long,
    /** 加入媒体库的时间，秒级时间戳 */
    val dateAdded: Long,
    val titleSortKey: String,
    val artistSortKey: String,
    val folderSortKey: String,
) {
    val artwork: Artwork get() = Artwork(songId = id, albumId = albumId, songUri = uri)
}

/**
 * 封面的定位信息：优先读取歌曲内嵌封面，其次读取专辑封面。
 * [songUri] 是歌曲自身的播放/读取地址（SAF 文档 URI 或 MediaStore URI），
 * 有它时直接读文件里的内嵌封面，不再依赖系统媒体库的 ID。
 */
data class Artwork(val songId: Long, val albumId: Long, val songUri: String? = null)
