package com.example.music.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.music.library.artwork.ArtworkFetcher
import com.example.music.library.artwork.ArtworkKeyer
import com.example.music.update.RemoteConfigStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent

@HiltAndroidApp
class MusicApp : Application(), ImageLoaderFactory {

    /** Application 里用 Hilt 取实例的入口 */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootEntryPoint {
        fun remoteConfigStore(): RemoteConfigStore
    }

    override fun onCreate() {
        super.onCreate()
        // 启动时在后台拉一次远程配置（下载镜像、阈值、规则包），失败就继续用上次缓存
        EntryPointAccessors.fromApplication(this, BootEntryPoint::class.java)
            .remoteConfigStore()
            .refreshIfStale()
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(ArtworkKeyer())
            add(ArtworkFetcher.Factory())
        }
        .crossfade(true)
        .build()
}
