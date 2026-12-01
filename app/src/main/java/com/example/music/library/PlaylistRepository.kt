package com.example.music.library

import com.example.music.core.model.Playlist
import com.example.music.core.model.Song
import com.example.music.library.db.PlaylistDao
import com.example.music.library.db.PlaylistEntity
import com.example.music.library.db.SongEntity
import com.example.music.library.db.toModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 自建歌单的增删改查。 */
@Singleton
class PlaylistRepository @Inject constructor(
    private val dao: PlaylistDao,
) {
    fun playlists(): Flow<List<Playlist>> = dao.observePlaylists().map { rows -> rows.map { it.toModel() } }

    fun playlist(id: Long): Flow<Playlist?> = dao.observePlaylist(id).map { it?.toModel() }

    fun songsOf(playlistId: Long): Flow<List<Song>> =
        dao.observeSongs(playlistId).map { it.map(SongEntity::toModel) }

    suspend fun songsOfOnce(playlistId: Long): List<Song> = songsOf(playlistId).first()

    /** 歌单里所有歌曲的 ID（包括暂时不在手机上的），用于"添加歌曲"页标记已添加 */
    fun songIdsOf(playlistId: Long): Flow<Set<Long>> = dao.observeSongIds(playlistId).map { it.toSet() }

    /** 返回新歌单的 ID */
    suspend fun create(name: String): Long =
        dao.insertPlaylist(PlaylistEntity(name = name.trim(), createdAt = System.currentTimeMillis()))

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim())

    suspend fun delete(id: Long) = dao.deletePlaylist(id)

    /** 返回实际新增的数量（已在歌单里的会跳过） */
    suspend fun addSongs(playlistId: Long, songIds: List<Long>): Int = dao.addSongs(playlistId, songIds)

    suspend fun removeSongs(playlistId: Long, songIds: List<Long>) = dao.removeSongs(playlistId, songIds)

    suspend fun applyEdit(playlistId: Long, ordered: List<Long>, removed: Collection<Long>) =
        dao.applyEdit(playlistId, ordered, removed)
}
