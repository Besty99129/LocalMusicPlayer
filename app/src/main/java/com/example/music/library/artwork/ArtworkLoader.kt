package com.example.music.library.artwork

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import com.example.music.core.model.Artwork

/**
 * 读取封面。界面（Coil）和通知栏/锁屏（Media3）共用这一套逻辑。
 * - Android 10+：读取歌曲文件的缩略图（包含内嵌封面），失败再读专辑封面
 * - Android 9 及以下：读取专辑封面
 */
object ArtworkLoader {

    private const val SCHEME = "musicart"
    private const val AUTHORITY = "artwork"
    private const val PARAM_SONG = "song"
    private const val PARAM_ALBUM = "album"
    private val ALBUM_ART_BASE: Uri = Uri.parse("content://media/external/audio/albumart")

    fun load(context: Context, artwork: Artwork, sizePx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val songUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, artwork.songId)
            runCatching {
                return context.contentResolver.loadThumbnail(songUri, Size(sizePx, sizePx), null)
            }
        }
        return runCatching { loadAlbumArt(context, artwork.albumId, sizePx) }.getOrNull()
    }

    /** 把封面信息编码成 Uri，用于 MediaMetadata.artworkUri（会跨进程传给通知栏和锁屏）。 */
    fun toUri(artwork: Artwork): Uri = Uri.Builder()
        .scheme(SCHEME)
        .authority(AUTHORITY)
        .appendQueryParameter(PARAM_SONG, artwork.songId.toString())
        .appendQueryParameter(PARAM_ALBUM, artwork.albumId.toString())
        .build()

    fun fromUri(uri: Uri): Artwork? {
        if (uri.scheme != SCHEME || uri.authority != AUTHORITY) return null
        val songId = uri.getQueryParameter(PARAM_SONG)?.toLongOrNull() ?: return null
        val albumId = uri.getQueryParameter(PARAM_ALBUM)?.toLongOrNull() ?: return null
        return Artwork(songId, albumId)
    }

    private fun loadAlbumArt(context: Context, albumId: Long, sizePx: Int): Bitmap? {
        val uri = ContentUris.withAppendedId(ALBUM_ART_BASE, albumId)
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= sizePx && bounds.outHeight / (sample * 2) >= sizePx) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}
