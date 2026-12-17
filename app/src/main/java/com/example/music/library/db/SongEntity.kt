package com.example.music.library.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "songs",
    indices = [
        Index("artist"),
        Index("folderPath"),
        Index("titleSortKey"),
        Index("dateAdded"),
    ],
)
data class SongEntity(
    @PrimaryKey val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val folderPath: String,
    val folderName: String,
    val fileName: String,
    val mimeType: String,
    val size: Long,
    val dateAdded: Long,
    val titleSortKey: String,
    val artistSortKey: String,
    val folderSortKey: String,
)

/** 艺人聚合查询结果 */
data class ArtistRow(
    val name: String,
    val songCount: Int,
    val sortKey: String,
    val coverSongId: Long,
    /** 封面歌曲的读取地址（SAF 文档 URI 等），用来直接读内嵌封面 */
    val coverSongUri: String?,
)

/** 文件夹聚合查询结果 */
data class FolderRow(
    val path: String,
    val name: String,
    val songCount: Int,
    val sortKey: String,
)
