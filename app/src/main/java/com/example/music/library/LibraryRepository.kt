package com.example.music.library

import com.example.music.app.ApplicationScope
import com.example.music.core.model.Artist
import com.example.music.core.model.Folder
import com.example.music.core.model.Song
import com.example.music.core.prefs.SettingsRepository
import com.example.music.library.db.SongDao
import com.example.music.library.db.SongEntity
import com.example.music.library.db.toEntity
import com.example.music.library.db.toModel
import com.example.music.scanner.CustomFolderScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class ScanStatus(
    val isScanning: Boolean = false,
    /** 本次启动后是否已经完成过至少一次扫描 */
    val hasScanned: Boolean = false,
)

/**
 * 媒体库的唯一入口：UI 只从这里读歌曲、艺人、文件夹。
 *
 * 数据来源只有一个：用户在设置/引导页里添加的 SAF 文件夹（[SettingsRepository.scanFolders]）。
 * 没有添加文件夹时媒体库为空，不会去扫描 Download、Music 或整个系统媒体库。
 * 扫描结果同步进 Room 后，各个 Flow 会自动推送更新。
 */
@Singleton
class LibraryRepository @Inject constructor(
    private val dao: SongDao,
    private val folderScanner: CustomFolderScanner,
    private val settings: SettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _scanStatus = MutableStateFlow(ScanStatus())
    val scanStatus: StateFlow<ScanStatus> = _scanStatus.asStateFlow()

    private val refreshMutex = Mutex()
    private var watchJob: Job? = null

    fun songs(): Flow<List<Song>> = dao.observeAll().map { it.map(SongEntity::toModel) }

    fun songCount(): Flow<Int> = dao.observeCount()

    fun recentlyAdded(limit: Int): Flow<List<Song>> =
        dao.observeRecentlyAdded(limit).map { it.map(SongEntity::toModel) }

    fun artists(): Flow<List<Artist>> = dao.observeArtists().map { rows -> rows.map { it.toModel() } }

    fun folders(): Flow<List<Folder>> = dao.observeFolders().map { rows -> rows.map { it.toModel() } }

    fun songsOfArtist(name: String): Flow<List<Song>> =
        dao.observeByArtist(name).map { it.map(SongEntity::toModel) }

    fun songsOfFolder(path: String): Flow<List<Song>> =
        dao.observeByFolder(path).map { it.map(SongEntity::toModel) }

    /** 按给定顺序返回歌曲，已不存在的会被跳过。 */
    suspend fun songsByIds(ids: List<Long>): List<Song> {
        if (ids.isEmpty()) return emptyList()
        val byId = ids.chunked(SongDao.SQL_CHUNK)
            .flatMap { dao.getByIds(it) }
            .associateBy { it.id }
        return ids.mapNotNull { byId[it]?.toModel() }
    }

    /**
     * 启动时调用一次：先扫描已添加的文件夹，之后在扫描文件夹列表、
     * 或「最短时长」设置变化时自动重新扫描。重复调用无副作用。
     */
    fun start() {
        if (watchJob != null) return
        watchJob = scope.launch {
            refresh()
            merge(
                settings.scanFolders.drop(1).map { },
                settings.minDurationSec.drop(1).map { },
            ).collect { refresh() }
        }
    }

    /** 重新扫描用户添加的文件夹并刷新媒体库。 */
    suspend fun rescan() = refresh()

    suspend fun refresh() = refreshMutex.withLock {
        _scanStatus.update { it.copy(isScanning = true) }
        try {
            val folders = settings.scanFolders.first()
            val minSec = settings.minDurationSec.first()
            val existing = dao.getAll().associateBy { it.id }
            val previous = existing.mapValues { it.value.toModel() }

            val scanned = if (folders.isEmpty()) {
                emptyList()
            } else {
                // 只扫「用户添加的文件夹」，不读系统媒体库里其它目录（Download / Music 等）
                folderScanner.scan(folders, minSec * 1000L, previous).map { it.toEntity() }
            }

            val toUpsert = scanned.filter { existing[it.id] != it }
            val scannedIds = scanned.mapTo(HashSet()) { it.id }
            val toDelete = existing.keys.filter { it !in scannedIds }
            if (toUpsert.isNotEmpty() || toDelete.isNotEmpty()) dao.sync(toUpsert, toDelete)
        } catch (_: SecurityException) {
            // 文件夹授权失效/被收回：保留缓存，等用户在引导页或设置里重新添加
        } finally {
            _scanStatus.update { ScanStatus(isScanning = false, hasScanned = true) }
        }
    }
}
