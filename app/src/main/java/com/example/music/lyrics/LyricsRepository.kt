package com.example.music.lyrics

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.music.core.model.Song
import com.example.music.metadata.MediaTagReader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 歌词来源，按优先级：
 * 1. 歌曲同目录下的同名 `.lrc` 文件（最方便手动修改）
 * 2. 音频文件内嵌的 LYRICS / UNSYNCEDLYRICS / USLT（用户的 FLAC 大部分都有）
 */
@Singleton
class LyricsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Any()
    private val cache = object : LinkedHashMap<Long, Lyrics?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Lyrics?>?): Boolean =
            size > MAX_CACHE
    }

    suspend fun load(song: Song, force: Boolean = false): Lyrics? = withContext(Dispatchers.IO) {
        if (!force) {
            synchronized(lock) {
                if (cache.containsKey(song.id)) return@withContext cache[song.id]
            }
        }
        val result = readLyrics(song)
        synchronized(lock) { cache[song.id] = result }
        result
    }

    fun invalidate(songId: Long) {
        synchronized(lock) { cache.remove(songId) }
    }

    private fun readLyrics(song: Song): Lyrics? {
        val baseName = song.fileName.substringBeforeLast('.').ifBlank { song.fileName }

        val sidecar = readSidecarText(song, baseName) ?: readSidecarFromSaf(song, baseName)
        if (sidecar != null) LrcParser.parse(sidecar)?.let { return it }

        val embedded = runCatching {
            MediaTagReader.read(context, Uri.parse(song.uri))?.lyrics
        }.getOrNull()
        return embedded?.let(LrcParser::parse)
    }

    /**
     * 用户添加的文件夹里的歌曲是 SAF 文档 URI，File() 访问不到。
     * 同一个父目录里找同名的 .lrc（大小写不敏感），通过 DocumentsContract 读出来。
     */
    private fun readSidecarFromSaf(song: Song, baseName: String): String? = runCatching {
        val uri = Uri.parse(song.uri)
        if (!song.uri.contains("/tree/") && !song.uri.contains("/document/")) return@runCatching null
        val docId = DocumentsContract.getDocumentId(uri)
        val parentDocId = docId.substringBeforeLast('/', "")
        if (parentDocId.isEmpty()) return@runCatching null
        val treeDocId = DocumentsContract.getTreeDocumentId(uri)
        val treeUri = DocumentsContract.buildTreeDocumentUri(uri.authority, treeDocId)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        val wanted = "$baseName.lrc".lowercase()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                if (name.lowercase() != wanted) continue
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                val bytes = context.contentResolver.openInputStream(docUri)?.use { it.readBytes() } ?: continue
                return@runCatching decodeText(bytes)
            }
        }
        null
    }.getOrNull()

    private fun readSidecarText(song: Song, baseName: String): String? {
        for (name in listOf("$baseName.lrc", "$baseName.LRC", "$baseName.Lrc")) {
            val file = File(song.folderPath, name)
            runCatching {
                if (file.isFile) return decodeText(file.readBytes())
            }
        }
        return readSidecarFromMediaStore(song, baseName)
    }

    /**
     * Android 10+ 的存储权限只授予媒体文件，直接 File 可能读不到 .lrc；
     * 这里再通过 MediaStore 的文件表找一次（能否成功取决于系统是否索引了 .lrc）。
     */
    private fun readSidecarFromMediaStore(song: Song, baseName: String): String? = runCatching {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.MediaColumns.RELATIVE_PATH)
        }.toTypedArray()
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? COLLATE NOCASE"

        context.contentResolver.query(collection, projection, selection, arrayOf("$baseName.lrc"), null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
            val relativeCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            } else {
                -1
            }
            while (cursor.moveToNext()) {
                val data = if (dataCol >= 0 && !cursor.isNull(dataCol)) cursor.getString(dataCol) else null
                val relative = if (relativeCol >= 0 && !cursor.isNull(relativeCol)) cursor.getString(relativeCol) else null
                val sameFolder = when {
                    !data.isNullOrEmpty() -> data.substringBeforeLast('/') == song.folderPath
                    !relative.isNullOrEmpty() -> song.folderPath.endsWith("/" + relative.trim('/'))
                    else -> false
                }
                if (!sameFolder) continue
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: continue
                return@use decodeText(bytes)
            }
            null
        }
    }.getOrNull()

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        return when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> {
                val strictUtf8 = Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                runCatching { strictUtf8.decode(ByteBuffer.wrap(bytes)).toString() }
                    .getOrElse { String(bytes, Charset.forName("GBK")) }
            }
        }.trimStart('\uFEFF')
    }

    private companion object {
        const val MAX_CACHE = 24
    }
}
