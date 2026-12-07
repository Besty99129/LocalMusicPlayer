package com.example.music.scanner

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.music.R
import com.example.music.core.model.Song
import com.example.music.core.util.FileNameMetadata
import com.example.music.core.util.SortKeys
import com.example.music.core.util.TextRepair
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 从系统媒体库（MediaStore）读取所有音乐。
 * 系统已经为手机上的音频建好了索引，查询很快，不需要自己遍历文件。
 */
@Singleton
class MediaStoreScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * @param previous 上一次的扫描结果，标题、艺人、文件夹名没变时直接复用排序键，避免重复做拼音转换
     */
    suspend fun scan(filter: ScanFilter, previous: Map<Long, Song> = emptyMap()): List<Song> =
        withContext(Dispatchers.IO) {
            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.DATA)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                add(MediaStore.Audio.Media.MIME_TYPE)
                add(MediaStore.Audio.Media.SIZE)
                add(MediaStore.Audio.Media.DATE_ADDED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.Audio.Media.RELATIVE_PATH)
            }.toTypedArray()

            val selection = buildString {
                append("${MediaStore.Audio.Media.IS_MUSIC} != 0")
                append(" AND ${MediaStore.Audio.Media.IS_RINGTONE} = 0")
                append(" AND ${MediaStore.Audio.Media.IS_ALARM} = 0")
                append(" AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0")
                append(" AND ${MediaStore.Audio.Media.DURATION} >= ?")
            }
            val args = arrayOf(filter.minDurationMs.toString())

            context.contentResolver
                .query(collectionUri(), projection, selection, args, null)
                ?.use { cursor -> readAll(cursor, previous) }
                ?: emptyList()
        }

    private fun readAll(c: Cursor, previous: Map<Long, Song>): List<Song> {
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
        val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
        val dateCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            -1
        }

        val unknownArtist = context.getString(R.string.unknown_artist)
        val unknownAlbum = context.getString(R.string.unknown_album)
        val unknownFolder = context.getString(R.string.unknown_folder)
        val rootFolder = context.getString(R.string.root_folder)

        // 先读出所有行，再统一解析文件名。这样可以用“整个曲库里已知的艺人”来判断
        // “传奇-李健”这种没有空格、顺序还不一定的命名。
        val rows = ArrayList<RawRow>(c.count)
        while (c.moveToNext()) {
            rows += RawRow(
                id = c.getLong(idCol),
                fileName = c.getStringOrNull(nameCol).orEmpty(),
                title = c.getStringOrNull(titleCol),
                artist = c.getStringOrNull(artistCol),
                album = c.getStringOrNull(albumCol),
                albumId = c.getLong(albumIdCol),
                durationMs = c.getLong(durationCol),
                data = c.getStringOrNull(dataCol),
                relativePath = if (relCol >= 0) c.getStringOrNull(relCol) else null,
                mimeType = c.getStringOrNull(mimeCol).orEmpty(),
                size = c.getLong(sizeCol),
                dateAdded = c.getLong(dateCol),
            )
        }

        val knownArtists = buildSet {
            rows.forEach { row -> cleanText(row.artist)?.takeUnless { it == unknownArtist }?.let(::add) }
            previous.values.forEach { song -> song.artist.takeUnless { it == unknownArtist }?.let(::add) }
        }

        return rows.map { row ->
            val parsed = FileNameMetadata.parse(row.fileName, knownArtists)
            val rawTitle = cleanText(row.title)
            val rawArtist = cleanText(row.artist)?.takeUnless { it == unknownArtist }
            val baseName = FileNameMetadata.cleanBase(row.fileName)
            val titleLooksLikeFileName = rawTitle == null ||
                rawTitle == baseName ||
                rawTitle == row.fileName ||
                rawTitle == row.fileName.substringBeforeLast('.')

            // 没有艺人标签时（尤其是未写标签的 FLAC），按文件名拆出艺人和歌名
            val useParsedName = rawArtist == null && parsed.artist != null &&
                (titleLooksLikeFileName || rawTitle?.contains(" - ") == true || rawTitle?.contains('-') == true)
            val title = when {
                useParsedName -> parsed.title
                // 有艺人标签、但标题仍是文件名：也能从文件名里去掉艺人
                titleLooksLikeFileName && rawArtist != null && rawArtist == parsed.artist -> parsed.title
                else -> rawTitle ?: parsed.title
            }.ifBlank { row.fileName.substringBeforeLast('.').ifBlank { row.fileName } }
            val artist = when {
                useParsedName -> parsed.artist
                else -> rawArtist ?: parsed.artist
            } ?: unknownArtist
            val album = cleanText(row.album) ?: unknownAlbum

            val folderPath = row.data?.substringBeforeLast('/', "")?.takeIf { it.isNotEmpty() }
                ?: row.relativePath?.trimEnd('/')?.takeIf { it.isNotEmpty() }
                ?: unknownFolder
            val folderName = folderPath.substringAfterLast('/').ifEmpty { rootFolder }

            val prev = previous[row.id]
            Song(
                id = row.id,
                uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, row.id).toString(),
                title = title,
                artist = artist,
                album = album,
                albumId = row.albumId,
                durationMs = row.durationMs,
                folderPath = folderPath,
                folderName = folderName,
                fileName = row.fileName,
                mimeType = row.mimeType,
                size = row.size,
                dateAdded = row.dateAdded,
                titleSortKey = prev?.takeIf { it.title == title }?.titleSortKey ?: SortKeys.of(title),
                artistSortKey = prev?.takeIf { it.artist == artist }?.artistSortKey ?: SortKeys.of(artist),
                folderSortKey = prev?.takeIf { it.folderName == folderName }?.folderSortKey ?: SortKeys.of(folderName),
            )
        }
    }

    /** 媒体库里常见的“没有标签”占位值 */
    private fun cleanText(raw: String?): String? =
        TextRepair.repair(raw)?.takeUnless { it == "未知" || it.equals("unknown", ignoreCase = true) }

    private data class RawRow(
        val id: Long,
        val fileName: String,
        val title: String?,
        val artist: String?,
        val album: String?,
        val albumId: Long,
        val durationMs: Long,
        val data: String?,
        val relativePath: String?,
        val mimeType: String,
        val size: Long,
        val dateAdded: Long,
    )

    private fun collectionUri(): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // 包含内部存储和 SD 卡
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

    private fun Cursor.getStringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)
}
