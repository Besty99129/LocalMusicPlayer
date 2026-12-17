package com.example.music.scanner

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import com.example.music.R
import com.example.music.core.model.Song
import com.example.music.core.util.FileNameMetadata
import com.example.music.core.util.SortKeys
import com.example.music.core.util.TextRepair
import com.example.music.metadata.MediaTagReader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 扫描用户添加的 SAF 文件夹，直接生成歌曲列表。
 *
 * 不再依赖系统 MediaStore / 绝对路径：用户用系统文件选择器授权目录后，
 * App 拿到树 URI 权限，用 DocumentsContract 递归遍历音频文档，
 * 播放地址就是文档自身的 content:// URI。
 * 这样内部分区、SD 卡、MuMu 共享卷等 MediaStore 索引不到（或没有可拼的绝对路径）的目录也能扫描和播放。
 */
@Singleton
class CustomFolderScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * 遍历所有已添加的目录并返回歌曲。
     * @param minDurationMs 短于这个时长的音频会被忽略
     * @param previous 上一次扫描的歌曲，用于复用排序键，避免重复做拼音转换
     */
    suspend fun scan(
        treeUris: List<String>,
        minDurationMs: Long,
        previous: Map<Long, Song> = emptyMap(),
    ): List<Song> = withContext(Dispatchers.IO) {
        if (treeUris.isEmpty()) return@withContext emptyList()

        val unknownArtist = context.getString(R.string.unknown_artist)
        val unknownAlbum = context.getString(R.string.unknown_album)
        val rootFolder = context.getString(R.string.root_folder)

        // 同一首歌可能被「根目录 + 子目录」重复覆盖，按文档 URI 去重
        val result = LinkedHashMap<String, Song>()
        for (raw in treeUris.distinct()) {
            val treeUri = runCatching { Uri.parse(raw) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            for (doc in listAudioDocs(treeUri, rootDocId, result.size)) {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, doc.docId)
                val uriStr = docUri.toString()
                if (uriStr in result) continue

                val meta = readMetadata(docUri)
                if (meta.durationMs in 1 until minDurationMs) continue

                val parsed = FileNameMetadata.parse(doc.fileName)
                val title = clean(meta.title)
                    ?: parsed.title.ifBlank { doc.fileName.substringBeforeLast('.').ifBlank { doc.fileName } }
                val artist = clean(meta.artist) ?: clean(parsed.artist) ?: unknownArtist
                val album = clean(meta.album) ?: unknownAlbum

                val volume = doc.docId.substringBefore(':', "").ifEmpty { "content" }
                val relative = doc.docId.substringAfter(':', "").trim('/')
                val parentRel = relative.substringBeforeLast('/', "")
                val folderPath = "$volume:$parentRel"
                val folderName = parentRel.substringAfterLast('/').ifEmpty { rootFolder }
                val id = stableId(uriStr)
                val prev = previous[id]
                val dateAdded = if (doc.lastModified > 0) doc.lastModified / 1000 else System.currentTimeMillis() / 1000

                result[uriStr] = Song(
                    id = id,
                    uri = uriStr,
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = -1L,
                    durationMs = meta.durationMs,
                    folderPath = folderPath,
                    folderName = folderName,
                    fileName = doc.fileName,
                    mimeType = doc.mime.ifBlank { "audio/*" },
                    size = doc.size,
                    dateAdded = dateAdded,
                    titleSortKey = prev?.takeIf { it.title == title }?.titleSortKey ?: SortKeys.of(title),
                    artistSortKey = prev?.takeIf { it.artist == artist }?.artistSortKey ?: SortKeys.of(artist),
                    folderSortKey = prev?.takeIf { it.folderName == folderName }?.folderSortKey ?: SortKeys.of(folderName),
                )
            }
        }
        result.values.toList()
    }

    private data class DocEntry(
        val docId: String,
        val fileName: String,
        val mime: String,
        val size: Long,
        val lastModified: Long,
    )

    private data class Meta(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val durationMs: Long = 0L,
    )

    /** 递归列出树 URI 下的音频文档 */
    private fun listAudioDocs(treeUri: Uri, rootDocId: String, alreadyFound: Int): List<DocEntry> {
        val result = ArrayList<DocEntry>()
        val pending = ArrayDeque<String>()
        pending.add(rootDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        while (pending.isNotEmpty() && alreadyFound + result.size < MAX_FILES) {
            val dirDocId = pending.removeFirst()
            val childrenUri = runCatching {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId)
            }.getOrNull() ?: continue
            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                    while (c.moveToNext() && alreadyFound + result.size < MAX_FILES) {
                        val docId = c.getString(0) ?: continue
                        val name = c.getString(1).orEmpty()
                        val mime = c.getString(2).orEmpty()
                        val size = if (c.isNull(3)) 0L else c.getLong(3)
                        val modified = if (c.isNull(4)) 0L else c.getLong(4)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (pending.size < MAX_DIRS) pending.add(docId)
                        } else if (isAudio(name, mime)) {
                            result += DocEntry(docId, name, mime, size, modified)
                        }
                    }
                }
            }
        }
        return result
    }

    private fun isAudio(name: String, mime: String): Boolean {
        if (mime.startsWith("audio/")) return true
        return name.substringAfterLast('.', "").lowercase() in AUDIO_EXTENSIONS
    }

    private fun readMetadata(uri: Uri): Meta {
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var duration = 0L
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            // 读不出来就靠后面的标签读取 / 文件名猜
        } finally {
            runCatching { mmr.release() }
        }
        if (title.isNullOrBlank() || artist.isNullOrBlank() || album.isNullOrBlank()) {
            runCatching { MediaTagReader.read(context, uri) }.getOrNull()?.let { tags ->
                if (title.isNullOrBlank()) title = tags.title
                if (artist.isNullOrBlank()) artist = tags.artist
                if (album.isNullOrBlank()) album = tags.album
            }
        }
        return Meta(title, artist, album, duration)
    }

    private fun clean(raw: String?): String? =
        TextRepair.repair(raw)?.takeUnless { it == "未知" || it.equals("unknown", ignoreCase = true) }

    /** 文档 URI → 稳定的歌曲 ID（FNV-1a 64 位，取正数） */
    private fun stableId(key: String): Long {
        var hash = 0xcbf29ce484222325uL
        for (b in key.toByteArray(Charsets.UTF_8)) {
            hash = (hash xor b.toUByte().toULong()) * 0x100000001b3uL
        }
        val positive = (hash and 0x7fffffffffffffffuL).toLong()
        return if (positive == 0L) 1L else positive
    }

    companion object {
        val AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "m4a", "aac", "wav", "wave", "ogg", "oga", "opus",
            "wma", "ape", "aiff", "aif", "alac", "mka", "dsf", "dff",
        )
        const val MAX_FILES = 5000
        private const val MAX_DIRS = 2000
    }
}

/**
 * 保存系统文件选择器授予的目录权限（重启后仍然有效）。
 * 优先申请读写（删除歌曲需要写权限）；提供方只给只读时退回只读。
 */
fun persistTreePermission(context: Context, uri: Uri) {
    val resolver = context.contentResolver
    val readWrite = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    val readOnly = Intent.FLAG_GRANT_READ_URI_PERMISSION
    runCatching { resolver.takePersistableUriPermission(uri, readWrite) }
        .onFailure { runCatching { resolver.takePersistableUriPermission(uri, readOnly) } }
}
