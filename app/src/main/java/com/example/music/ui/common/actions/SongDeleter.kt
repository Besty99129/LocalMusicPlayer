package com.example.music.ui.common.actions

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.example.music.R
import com.example.music.core.model.Song
import com.example.music.library.SongFileDeleter
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.DestructiveRed

/**
 * 从手机删除歌曲文件的完整界面流程。
 * - Android 11+：直接弹出系统确认框（系统自己会确认，不再重复确认）
 * - Android 10 及以下：先弹出我们的确认框，再逐个删除；Android 10 上遇到无权限的文件会请求用户授权
 */
@Stable
class SongDeleter internal constructor(private val flow: DeleteFlow) {
    internal var pendingConfirm by mutableStateOf<List<Song>?>(null)

    fun delete(songs: List<Song>) {
        if (songs.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) flow.start(songs) else pendingConfirm = songs
    }

    internal fun confirm() {
        val songs = pendingConfirm ?: return
        pendingConfirm = null
        flow.start(songs)
    }
}

@Composable
fun rememberSongDeleter(onDeleted: (List<Song>) -> Unit): SongDeleter {
    val context = LocalContext.current
    val currentOnDeleted by rememberUpdatedState(onDeleted)
    val flow = remember { DeleteFlow(context) }
    flow.onDeleted = { currentOnDeleted(it) }

    flow.intentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        flow.onIntentResult(it.resultCode == Activity.RESULT_OK)
    }
    flow.permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        flow.onPermissionResult(it)
    }
    return remember(flow) { SongDeleter(flow) }
}

/** Android 10 及以下的二次确认框 */
@Composable
internal fun DeleteConfirmDialog(deleter: SongDeleter) {
    val songs = deleter.pendingConfirm ?: return
    val colors = AppTheme.colors
    AlertDialog(
        onDismissRequest = { deleter.pendingConfirm = null },
        containerColor = colors.card,
        title = { Text(stringResource(R.string.delete_confirm_title), style = AppTheme.typography.headline, color = colors.label) },
        text = {
            Text(
                stringResource(R.string.delete_confirm_message, songs.size),
                style = AppTheme.typography.subhead,
                color = colors.secondaryLabel,
            )
        },
        confirmButton = {
            TextButton(onClick = deleter::confirm) {
                Text(stringResource(R.string.delete), color = DestructiveRed, style = AppTheme.typography.headline)
            }
        },
        dismissButton = {
            TextButton(onClick = { deleter.pendingConfirm = null }) {
                Text(stringResource(R.string.cancel), color = colors.accent, style = AppTheme.typography.body)
            }
        },
    )
}

internal class DeleteFlow(private val context: Context) {
    var onDeleted: (List<Song>) -> Unit = {}
    lateinit var intentLauncher: ActivityResultLauncher<IntentSenderRequest>
    lateinit var permissionLauncher: ActivityResultLauncher<String>

    private var remaining: List<Song> = emptyList()
    private val done = mutableListOf<Song>()

    fun start(songs: List<Song>) {
        remaining = emptyList()
        done.clear()

        // SAF 文档（用户添加的文件夹）不走 MediaStore 的确认框，有目录写权限就直接删
        val safSongs = songs.filter { SongFileDeleter.isDocumentUri(it.uri) }
        safSongs.forEach { song ->
            runCatching { if (SongFileDeleter.deleteDirectly(context, song)) done += song }
        }
        val mediaSongs = songs.filterNot { SongFileDeleter.isDocumentUri(it.uri) }
        if (mediaSongs.isEmpty()) {
            finish(done.toList())
            return
        }
        remaining = mediaSongs
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> runCatching {
                val sender = SongFileDeleter.createDeleteRequest(context, mediaSongs)
                intentLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }.onFailure { finish(done.toList()) }

            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && !hasWritePermission() ->
                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)

            else -> continueLegacy()
        }
    }

    fun onIntentResult(ok: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (ok) finish(done.toList() + remaining) else finish(done.toList())
        } else {
            // Android 10：用户授权了一个文件，继续删剩下的
            if (ok) continueLegacy() else finish(done.toList())
        }
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) continueLegacy() else reset()
    }

    private fun continueLegacy() {
        val queue = remaining.toMutableList()
        while (queue.isNotEmpty()) {
            val song = queue.first()
            try {
                if (SongFileDeleter.deleteDirectly(context, song)) done += song
                queue.removeAt(0)
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    remaining = queue
                    intentLauncher.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
                    return
                }
                queue.removeAt(0)
            }
        }
        finish(done.toList())
    }

    private fun finish(deleted: List<Song>) {
        reset()
        if (deleted.isNotEmpty()) onDeleted(deleted)
    }

    private fun reset() {
        remaining = emptyList()
        done.clear()
    }

    private fun hasWritePermission() = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
    ) == PackageManager.PERMISSION_GRANTED
}
