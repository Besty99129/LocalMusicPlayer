package com.example.music.scanner

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * 用户自建文件夹的收录。
 *
 * 系统媒体库（MediaStore）只收录它自己扫过的目录。用户新建一个文件夹把歌拷进去之后，
 * 那个目录往往不在媒体库里 —— 而 Android 11+ 又拦住了用 File API 直接遍历目录
 * （READ_MEDIA_AUDIO 只允许通过 MediaStore 访问音频，不给列目录），
 * 所以这里走 SAF：用户用系统文件选择器授权一个目录，App 拿到树 URI 后用
 * DocumentsContract 遍历，再把文件路径交给系统媒体扫描器收录。
 *
 * 收录之后，播放、歌词、封面、数据库全部复用现有链路，只有数据来源这一次是特殊的。
 */
@Singleton
class CustomFolderScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /** 用户选中的目录里有多少个可识别的音频文件 */
    fun countAudioFiles(treeUris: List<String>): Int = listAudioFiles(treeUris).size

    /**
     * 把这些目录下的音频文件全部交给系统媒体扫描器，返回提交的文件数。
     * 扫描是异步的，收录结果会在稍后由 [MediaStoreObserver] 推出。
     */
    suspend fun index(treeUris: List<String>): Int = withContext(Dispatchers.IO) {
        val files = listAudioFiles(treeUris)
        if (files.isEmpty()) return@withContext 0
        withTimeoutOrNull(WAIT_MS) {
            suspendCancellableCoroutine { cont ->
                val remaining = AtomicInteger(files.size)
                MediaScannerConnection.scanFile(context, files.toTypedArray(), null) { _, _ ->
                    if (remaining.decrementAndGet() == 0 && cont.isActive) cont.resume(Unit)
                }
            }
        }
        files.size
    }

    /** 递归找出目录下的音频文件，返回绝对路径（交给 MediaScanner 用） */
    fun listAudioFiles(treeUris: List<String>): List<String> {
        val result = ArrayList<String>()
        for (raw in treeUris) {
            val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: continue
            // 快路径：Android 10 及以下、或给了"所有文件访问"权限时能直接列目录
            val fromFile = runCatching { listViaFileSystem(uri) }.getOrDefault(emptyList())
            if (fromFile.isNotEmpty()) {
                result += fromFile
            } else {
                // 常规路径：通过 SAF 树 URI 遍历（Android 11+ 只有这条路）
                result += runCatching { listViaDocuments(uri) }.getOrDefault(emptyList())
            }
            if (result.size >= MAX_FILES) break
        }
        return result.take(MAX_FILES).distinct()
    }

    /** 树 URI 对应的绝对路径（走这个分支需要能列目录的权限） */
    private fun listViaFileSystem(treeUri: Uri): List<String> {
        val absolute = treeUriToAbsolutePath(treeUri) ?: return emptyList()
        val dir = File(absolute)
        if (!dir.isDirectory) return emptyList()
        val files = ArrayList<String>()
        dir.walkTopDown()
            .onEnter { it.name != "Android" }
            .filter { it.isFile && it.extension.lowercase() in AUDIO_EXTENSIONS }
            .take(MAX_FILES)
            .forEach { files += it.absolutePath }
        return files
    }

    /** 用 DocumentsContract 遍历 SAF 选中的目录 */
    private fun listViaDocuments(treeUri: Uri): List<String> {
        val result = ArrayList<String>()
        val pending = ArrayDeque<Uri>()
        pending.add(treeUri)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        while (pending.isNotEmpty() && result.size < MAX_FILES) {
            val dirUri = pending.removeFirst()
            val dirDocId = runCatching { DocumentsContract.getDocumentId(dirUri) }.getOrNull() ?: continue
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(dirUri, dirDocId)
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext() && result.size < MAX_FILES) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1).orEmpty()
                    val mime = cursor.getString(2).orEmpty()
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        pending.add(DocumentsContract.buildDocumentUriUsingTree(dirUri, docId))
                    } else if (name.substringAfterLast('.', "").lowercase() in AUDIO_EXTENSIONS) {
                        documentIdToAbsolutePath(docId)?.let { result += it }
                    }
                }
            }
        }
        return result
    }

    /** content://...tree/primary%3AMyMusic → /storage/emulated/0/MyMusic */
    fun treeUriToAbsolutePath(treeUri: Uri): String? {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        return documentIdToAbsolutePath(docId)
    }

    /** primary:MyMusic/foo.flac → /storage/emulated/0/MyMusic/foo.flac */
    private fun documentIdToAbsolutePath(docId: String): String? {
        val parts = docId.split(':', limit = 2)
        val volume = parts.firstOrNull().orEmpty()
        if (volume.isEmpty()) return null
        val relative = parts.getOrNull(1).orEmpty()
        @Suppress("DEPRECATION")
        val base = when (volume) {
            "primary" -> Environment.getExternalStorageDirectory()
            else -> File("/storage/$volume")
        }
        return File(base, relative).absolutePath
    }

    private companion object {
        val AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "m4a", "aac", "wav", "wave", "ogg", "oga", "opus",
            "wma", "ape", "aiff", "aif", "alac", "mka", "dsf", "dff",
        )

        /** 一次最多提交多少个文件：太多会让系统扫描器排队很久 */
        const val MAX_FILES = 3000

        /** 等系统扫描回调的上限；超时也继续往下走，剩下的靠 MediaStoreObserver 增量刷新 */
        const val WAIT_MS = 30_000L
    }
}
