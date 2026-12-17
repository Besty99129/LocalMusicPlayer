package com.example.music.library.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 自建歌单 */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

/**
 * 歌单里的歌曲。同一首歌在一个歌单里只出现一次；position 决定顺序。
 * 歌曲从手机上删除后，这里的记录会保留（查询时通过 JOIN songs 自动隐藏），文件恢复后又会出现。
 */
@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    indices = [Index("playlistId", "position"), Index("songId")],
)
data class PlaylistSongEntity(
    val playlistId: Long,
    val songId: Long,
    val position: Int,
)

/** 歌单列表查询结果 */
data class PlaylistRow(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val songCount: Int,
    val coverSongId: Long?,
    val coverAlbumId: Long?,
    /** 封面歌曲的读取地址（SAF 文档 URI 等），用来直接读内嵌封面 */
    val coverSongUri: String?,
)
