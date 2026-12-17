package com.example.music.library

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.example.music.core.model.Song

/**
 * 从手机上删除音乐文件。不同来源/系统版本的做法不同：
 * - SAF 文档（用户添加的文件夹）：用 [DocumentsContract.deleteDocument] 直接删（需要目录写权限）
 * - Android 11+ 的 MediaStore 歌曲：[createDeleteRequest] 生成系统确认弹窗，用户确认后由系统删除
 * - Android 10：[deleteDirectly]，没有权限时抛出 RecoverableSecurityException，需要用户逐个授权
 * 界面上的完整流程见 ui/common/actions/SongDeleter.kt。
 */
object SongFileDeleter {

    /** 是否是用户添加目录（SAF 文档）里的歌曲，而不是系统媒体库里的歌曲 */
    fun isDocumentUri(uri: String): Boolean =
        uri.contains("/tree/") || uri.contains("/document/")

    @RequiresApi(Build.VERSION_CODES.R)
    fun createDeleteRequest(context: Context, songs: List<Song>): IntentSender =
        MediaStore.createDeleteRequest(context.contentResolver, songs.map { Uri.parse(it.uri) }).intentSender

    /** 删除成功返回 true。Android 10 上没有权限会抛出 SecurityException。 */
    fun deleteDirectly(context: Context, song: Song): Boolean {
        val uri = Uri.parse(song.uri)
        if (isDocumentUri(song.uri)) {
            runCatching { return DocumentsContract.deleteDocument(context.contentResolver, uri) }
            return context.contentResolver.delete(uri, null, null) > 0
        }
        return context.contentResolver.delete(uri, null, null) > 0
    }
}
