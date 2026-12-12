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
import com.example.music.scanner.MediaStoreObserver
import com.example.music.scanner.MediaStoreScanner
import com.example.music.scanner.ScanFilter
import com.example.music.scanner.SystemMediaScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class ScanStatus(
    val isScanning: Boolean = false,
    /** 本次启动后是否已经完成过至少一次扫描 */
    val hasScanned: Boolean = false,
)

/**
 * 媒体库的唯一入口：UI 只从这里读歌曲、艺人、文件夹。
 * 数据来自 Room 缓存，扫描结果同步进 Room 后，各个 Flow 会自动推送更新。
 */
@Singleton
class LibraryRepository @Inject constructor(
    private val dao: SongDao,
    private val scanner: MediaStoreScanner,
    private val observer: MediaStoreObserver,
    private val systemScanner: SystemMediaScanner,
    private val customFolderScanner: CustomFolderScanner,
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
     * 获得存储权限后调用一次：先扫描一遍，之后在媒体库变化、
     * 或"最短时长"设置变化时自动刷新。重复调用无副作用。
     */
    fun start() {
        if (watchJob != null) return
        watchJob = scope.launch {
            // 用户自建的文件夹先喂给系统媒体库，否则 MediaStore 里根本没有这些歌
            indexCustomFolders()
            refresh()
            merge(
                observer.changes(),
                settings.minDurationSec.drop(1).map { },
            ).collect { refresh() }
        }
    }

    /**
     * 把用户指定的文件夹里的音频文件交给系统媒体扫描器。
     * 收录是异步的，收录完成后 MediaStoreObserver 会触发 [refresh]。
     */
    suspend fun indexCustomFolders(): Int {
        val folders = settings.scanFolders.first()
        if (folders.isEmpty()) return 0
        _scanStatus.update { it.copy(isScanning = true) }
        val count = runCatching { customFolderScanner.index(folders) }.getOrDefault(0)
        _scanStatus.update { it.copy(isScanning = false) }
        return count
    }

    /** 计算用户指定文件夹里有多少个音频文件（不写入媒体库，仅用于设置页提示） */
    suspend fun countInScanFolders(): Int = withContext(Dispatchers.IO) {
        val folders = settings.scanFolders.first()
        if (folders.isEmpty()) 0 else customFolderScanner.countAudioFiles(folders)
    }

    /** 让系统重新索引存储，再刷新媒体库。 */
    suspend fun rescan() {
        _scanStatus.update { it.copy(isScanning = true) }
        val customFolders = settings.scanFolders.first()
        if (customFolders.isNotEmpty()) {
            runCatching { customFolderScanner.index(customFolders) }
        }
        systemScanner.requestScan(customFolders + dao.getFolderPaths())
        refresh()
    }

    suspend fun refresh() = refreshMutex.withLock {
        _scanStatus.update { it.copy(isScanning = true) }
        try {
            val minSec = settings.minDurationSec.first()
            val existing = dao.getAll().associateBy { it.id }
            val previous = existing.mapValues { it.value.toModel() }

            val scanned = scanner.scan(ScanFilter(minDurationMs = minSec * 1000L), previous)
                .map { it.toEntity() }

            val toUpsert = scanned.filter { existing[it.id] != it }
            val scannedIds = scanned.mapTo(HashSet()) { it.id }
            val toDelete = existing.keys.filter { it !in scannedIds }
            if (toUpsert.isNotEmpty() || toDelete.isNotEmpty()) dao.sync(toUpsert, toDelete)
        } catch (_: SecurityException) {
            // 权限被收回：保留缓存，等用户重新授权
        } finally {
            _scanStatus.update { ScanStatus(isScanning = false, hasScanned = true) }
        }
    }
}
