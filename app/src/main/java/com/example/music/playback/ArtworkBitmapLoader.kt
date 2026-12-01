package com.example.music.playback

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.example.music.library.artwork.ArtworkLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.ListeningExecutorService
import com.google.common.util.concurrent.MoreExecutors
import java.io.FileNotFoundException
import java.util.concurrent.Executors

/** 通知栏和锁屏的封面加载：识别 musicart:// 地址，其余交给 Media3 默认实现。 */
@UnstableApi
class ArtworkBitmapLoader(
    private val context: Context,
    private val fallback: BitmapLoader,
) : BitmapLoader {

    private val executor: ListeningExecutorService =
        MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    override fun supportsMimeType(mimeType: String): Boolean = fallback.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = fallback.decodeBitmap(data)

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val artwork = ArtworkLoader.fromUri(uri) ?: return fallback.loadBitmap(uri)
        return executor.submit<Bitmap> {
            ArtworkLoader.load(context, artwork, SIZE_PX)
                ?: throw FileNotFoundException("No artwork for song ${artwork.songId}")
        }
    }

    private companion object {
        const val SIZE_PX = 512
    }
}
