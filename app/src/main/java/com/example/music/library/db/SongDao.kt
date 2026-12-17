package com.example.music.library.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SongDao {

    @Query("SELECT * FROM songs ORDER BY titleSortKey")
    abstract fun observeAll(): Flow<List<SongEntity>>

    @Query("SELECT COUNT(*) FROM songs")
    abstract fun observeCount(): Flow<Int>

    @Query("SELECT * FROM songs ORDER BY dateAdded DESC, id DESC LIMIT :limit")
    abstract fun observeRecentlyAdded(limit: Int): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE artist = :artist ORDER BY titleSortKey")
    abstract fun observeByArtist(artist: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE folderPath = :path ORDER BY titleSortKey")
    abstract fun observeByFolder(path: String): Flow<List<SongEntity>>

    // 同一艺人的 artistSortKey 相同；封面取 id 最小的那一行的歌曲地址
    @Query(
        """
        SELECT g.artist AS name, g.songCount AS songCount, g.sortKey AS sortKey,
               g.coverSongId AS coverSongId,
               (SELECT uri FROM songs WHERE id = g.coverSongId) AS coverSongUri
        FROM (
            SELECT artist AS artist, COUNT(*) AS songCount, artistSortKey AS sortKey, MIN(id) AS coverSongId
            FROM songs GROUP BY artist
        ) g ORDER BY g.sortKey
        """,
    )
    abstract fun observeArtists(): Flow<List<ArtistRow>>

    @Query(
        """
        SELECT folderPath AS path, folderName AS name, COUNT(*) AS songCount, folderSortKey AS sortKey
        FROM songs GROUP BY folderPath ORDER BY sortKey, path
        """,
    )
    abstract fun observeFolders(): Flow<List<FolderRow>>

    @Query("SELECT * FROM songs")
    abstract suspend fun getAll(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    abstract suspend fun getByIds(ids: List<Long>): List<SongEntity>

    @Query("SELECT DISTINCT folderPath FROM songs")
    abstract suspend fun getFolderPaths(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun upsertAll(songs: List<SongEntity>)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    protected abstract suspend fun deleteByIds(ids: List<Long>)

    /** 在一个事务里完成增删改，界面只会收到一次更新。 */
    @Transaction
    open suspend fun sync(toUpsert: List<SongEntity>, toDelete: List<Long>) {
        toDelete.chunked(SQL_CHUNK).forEach { deleteByIds(it) }
        toUpsert.chunked(SQL_CHUNK).forEach { upsertAll(it) }
    }

    companion object {
        /** SQLite 单条语句的参数个数有上限，分批处理 */
        const val SQL_CHUNK = 500
    }
}
