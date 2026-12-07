package com.example.music.metadata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

/** 读取歌曲文件里内嵌的封面（FLAC 的 PICTURE、MP3 的 APIC）。 */
object EmbeddedArtwork {

    fun load(context: Context, songUri: Uri, sizePx: Int): Bitmap? {
        val bytes = readPicture(context, songUri) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= sizePx && bounds.outHeight / (sample * 2) >= sizePx) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun readPicture(context: Context, songUri: Uri): ByteArray? =
        runCatching {
            context.contentResolver.openInputStream(songUri)?.use { input ->
                MediaTagReader.read(input, withArtwork = true)?.picture
            }
        }.getOrNull()
}
