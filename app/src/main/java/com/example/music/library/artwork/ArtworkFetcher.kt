package com.example.music.library.artwork

import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import coil.size.pxOrElse
import com.example.music.core.model.Artwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/** 让 Coil 能直接加载 [Artwork]：AsyncImage(model = song.artwork) */
class ArtworkFetcher(
    private val artwork: Artwork,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val sizePx = maxOf(
            options.size.width.pxOrElse { DEFAULT_SIZE_PX },
            options.size.height.pxOrElse { DEFAULT_SIZE_PX },
        ).coerceIn(MIN_SIZE_PX, MAX_SIZE_PX)

        val bitmap = withContext(Dispatchers.IO) { ArtworkLoader.load(options.context, artwork, sizePx) }
            ?: throw FileNotFoundException("No artwork for song ${artwork.songId}")

        return DrawableResult(
            drawable = bitmap.toDrawable(options.context.resources),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    class Factory : Fetcher.Factory<Artwork> {
        override fun create(data: Artwork, options: Options, imageLoader: ImageLoader): Fetcher =
            ArtworkFetcher(data, options)
    }

    private companion object {
        const val DEFAULT_SIZE_PX = 512
        const val MIN_SIZE_PX = 64
        const val MAX_SIZE_PX = 1024
    }
}

/** 内存缓存的 key */
class ArtworkKeyer : Keyer<Artwork> {
    override fun key(data: Artwork, options: Options): String =
        "artwork:${data.songId}:${data.albumId}:${data.songUri?.hashCode() ?: 0}:${options.size}"
}
