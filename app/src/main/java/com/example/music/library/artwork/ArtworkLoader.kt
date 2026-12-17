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
import com.example.music.metadata.EmbeddedArtwork

/**
 * 读取封面。界面（Coil）和通知栏/锁屏（Media3）共用这一套逻辑。
 * 顺序：歌曲自身地址里的内嵌封面 → （兼容旧数据）系统缩略图 → 专辑封面。
 * 用户的 FLAC 有的大文件 MediaStore 取不到缩略图，这里直接读 FLAC 的 PICTURE 块兜底。
 */
object ArtworkLoader {

    private const val SCHEME = "musicart"
    private const val AUTHORITY = "artwork"
    private const val PARAM_SONG = "song"
    private const val PARAM_ALBUM = "album"
    private const val PARAM_URI = "uri"
    private val ALBUM_ART_BASE: Uri = Uri.parse("content://media/external/audio/albumart")

    fun load(context: Context, artwork: Artwork, sizePx: Int): Bitmap? {
        val ownUri = artwork.songUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (ownUri != null) {
            // SAF 文档 / 任意歌曲地址：不需要系统媒体库，直接读文件里内嵌的封面
            runCatching { EmbeddedArtwork.load(context, ownUri, sizePx) }.getOrNull()?.let { return it }
        } else {
            // 兼容没有 songUri 的旧调用：走 MediaStore 歌曲缩略图 + 内嵌封面
            val mediaUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, artwork.songId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    context.contentResolver.loadThumbnail(mediaUri, Size(sizePx, sizePx), null)
                }.getOrNull()?.let { return it }
            }
            runCatching { EmbeddedArtwork.load(context, mediaUri, sizePx) }.getOrNull()?.let { return it }
        }
        if (artwork.albumId <= 0) return null
        return runCatching { loadAlbumArt(context, artwork.albumId, sizePx) }.getOrNull()
    }

    /** 把封面信息编码成 Uri，用于 MediaMetadata.artworkUri（会跨进程传给通知栏和锁屏）。 */
    fun toUri(artwork: Artwork): Uri = Uri.Builder()
        .scheme(SCHEME)
        .authority(AUTHORITY)
        .appendQueryParameter(PARAM_SONG, artwork.songId.toString())
        .appendQueryParameter(PARAM_ALBUM, artwork.albumId.toString())
        .appendQueryParameter(PARAM_URI, artwork.songUri.orEmpty())
        .build()

    fun fromUri(uri: Uri): Artwork? {
        if (uri.scheme != SCHEME || uri.authority != AUTHORITY) return null
        val songId = uri.getQueryParameter(PARAM_SONG)?.toLongOrNull() ?: return null
        val albumId = uri.getQueryParameter(PARAM_ALBUM)?.toLongOrNull() ?: return null
        val songUri = uri.getQueryParameter(PARAM_URI)?.takeIf { it.isNotBlank() }
        return Artwork(songId, albumId, songUri)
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
