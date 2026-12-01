package com.example.music.library

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.example.music.core.model.Song

/**
 * 从手机上删除音乐文件。不同系统版本的做法不同：
 * - Android 11+：[createDeleteRequest] 生成系统确认弹窗，用户确认后由系统删除
 * - Android 10：[deleteDirectly]，没有权限时抛出 RecoverableSecurityException，需要用户逐个授权
 * - Android 9 及以下：需要 WRITE_EXTERNAL_STORAGE 权限，然后 [deleteDirectly]
 * 界面上的完整流程见 ui/common/actions/SongDeleter.kt。
 */
object SongFileDeleter {

    @RequiresApi(Build.VERSION_CODES.R)
    fun createDeleteRequest(context: Context, songs: List<Song>): IntentSender =
        MediaStore.createDeleteRequest(context.contentResolver, songs.map { Uri.parse(it.uri) }).intentSender

    /** 删除成功返回 true。Android 10 上没有权限会抛出 SecurityException。 */
    fun deleteDirectly(context: Context, song: Song): Boolean =
        context.contentResolver.delete(Uri.parse(song.uri), null, null) > 0
}
