package com.example.music.scanner

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * 请求系统重新索引存储空间。
 * 刚拷进手机的文件，系统可能还没收录到媒体库里，手动"重新扫描"时调用。
 */
@Singleton
class SystemMediaScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * 只等待一小段时间：系统扫描整个存储可能比较久，
     * 之后新收录的歌曲会通过 [MediaStoreObserver] 自动刷新出来。
     */
    suspend fun requestScan(extraPaths: Collection<String> = emptyList()) {
        @Suppress("DEPRECATION")
        val root = Environment.getExternalStorageDirectory().absolutePath
        val paths = (listOf(root) + extraPaths).distinct()
        withTimeoutOrNull(WAIT_MS) {
            suspendCancellableCoroutine { cont ->
                val remaining = AtomicInteger(paths.size)
                MediaScannerConnection.scanFile(context, paths.toTypedArray(), null) { _, _ ->
                    if (remaining.decrementAndGet() == 0 && cont.isActive) cont.resume(Unit)
                }
            }
        }
    }

    private companion object {
        const val WAIT_MS = 5_000L
    }
}
