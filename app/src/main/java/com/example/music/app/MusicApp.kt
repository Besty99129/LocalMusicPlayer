package com.example.music.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.music.library.artwork.ArtworkFetcher
import com.example.music.library.artwork.ArtworkKeyer
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MusicApp : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(ArtworkKeyer())
            add(ArtworkFetcher.Factory())
        }
        .crossfade(true)
        .build()
}
