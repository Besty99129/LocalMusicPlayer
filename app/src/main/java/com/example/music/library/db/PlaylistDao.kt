package com.example.music.library.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PlaylistDao {

    @Query("$PLAYLIST_SELECT ORDER BY p.createdAt DESC, p.id DESC")
    abstract fun observePlaylists(): Flow<List<PlaylistRow>>

    @Query("$PLAYLIST_SELECT WHERE p.id = :id")
    abstract fun observePlaylist(id: Long): Flow<PlaylistRow?>

    @Query(
        """
        SELECT s.* FROM playlist_songs ps JOIN songs s ON s.id = ps.songId
        WHERE ps.playlistId = :playlistId ORDER BY ps.position
        """,
    )
    abstract fun observeSongs(playlistId: Long): Flow<List<SongEntity>>

    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position")
    abstract suspend fun songIds(playlistId: Long): List<Long>

    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId")
    abstract fun observeSongIds(playlistId: Long): Flow<List<Long>>

    @Insert
    abstract suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    protected abstract suspend fun deletePlaylistRow(id: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    protected abstract suspend fun clearSongs(playlistId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = :playlistId")
    protected abstract suspend fun maxPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertSongs(rows: List<PlaylistSongEntity>)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId IN (:songIds)")
    protected abstract suspend fun deleteSongs(playlistId: Long, songIds: List<Long>)

    @Transaction
    open suspend fun deletePlaylist(id: Long) {
        clearSongs(id)
        deletePlaylistRow(id)
    }

    /** 追加到歌单末尾，已在歌单里的会跳过。返回实际新增的数量。 */
    @Transaction
    open suspend fun addSongs(playlistId: Long, songIds: List<Long>): Int {
        val existing = songIds(playlistId).toHashSet()
        val toAdd = songIds.distinct().filter { it !in existing }
        if (toAdd.isEmpty()) return 0
        val start = maxPosition(playlistId) + 1
        toAdd.mapIndexed { i, id -> PlaylistSongEntity(playlistId, id, start + i) }
            .chunked(SongDao.SQL_CHUNK)
            .forEach { insertSongs(it) }
        return toAdd.size
    }

    @Transaction
    open suspend fun removeSongs(playlistId: Long, songIds: List<Long>) {
        songIds.chunked(SongDao.SQL_CHUNK).forEach { deleteSongs(playlistId, it) }
    }

    /**
     * 保存编辑结果：[ordered] 是界面上可见歌曲的新顺序，[removed] 是被移除的。
     * 当前不在手机上的歌曲（界面看不到）保持在末尾，不会丢失。
     */
    @Transaction
    open suspend fun applyEdit(playlistId: Long, ordered: List<Long>, removed: Collection<Long>) {
        val removedSet = removed.toHashSet()
        val orderedSet = ordered.toHashSet()
        val hidden = songIds(playlistId).filter { it !in orderedSet && it !in removedSet }
        clearSongs(playlistId)
        (ordered + hidden).mapIndexed { i, id -> PlaylistSongEntity(playlistId, id, i) }
            .chunked(SongDao.SQL_CHUNK)
            .forEach { insertSongs(it) }
    }

    private companion object {
        /** 歌单 + 可见歌曲数 + 第一首歌（作为封面） */
        const val PLAYLIST_SELECT = """
            SELECT p.id AS id, p.name AS name, p.createdAt AS createdAt,
              (SELECT COUNT(*) FROM playlist_songs ps JOIN songs s ON s.id = ps.songId
                 WHERE ps.playlistId = p.id) AS songCount,
              (SELECT s.id FROM playlist_songs ps JOIN songs s ON s.id = ps.songId
                 WHERE ps.playlistId = p.id ORDER BY ps.position LIMIT 1) AS coverSongId,
              (SELECT s.albumId FROM playlist_songs ps JOIN songs s ON s.id = ps.songId
                 WHERE ps.playlistId = p.id ORDER BY ps.position LIMIT 1) AS coverAlbumId,
              (SELECT s.uri FROM playlist_songs ps JOIN songs s ON s.id = ps.songId
                 WHERE ps.playlistId = p.id ORDER BY ps.position LIMIT 1) AS coverSongUri
            FROM playlists p
        """
    }
}
