package com.example.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.music.R
import com.example.music.app.ApplicationScope
import com.example.music.app.MainActivity
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 后台播放服务：持有 ExoPlayer 和 MediaSession。
 * 通知栏、锁屏、耳机线控、音频焦点都由 Media3 通过 MediaSession 自动处理。
 * 播放状态（队列、进度、模式）也在这里保存，保证 App 界面关闭后依然能记住。
 */
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    @Inject lateinit var stateStore: PlaybackStateStore

    @Inject
    @field:ApplicationScope
    lateinit var appScope: CoroutineScope

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var positionSaver: Job? = null
    private var consecutiveErrors = 0

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(PlayerListener(player))

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity())
            .setCallback(SessionCallback())
            .setBitmapLoader(ArtworkBitmapLoader(this, DataSourceBitmapLoader.Builder(this).build()))
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    /** 用户从最近任务里划掉 App：没在播放就停止服务，正在播放则继续。 */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null) {
            stopSelf()
            return
        }
        savePosition(player)
        if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            savePosition(player)
            player.release()
            release()
        }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun sessionActivity(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    // ---- 状态保存（先在主线程读取 player，再交给 appScope 异步写入） ----

    private fun saveQueue(player: Player) {
        val ids = player.queueSongIds()
        if (ids.isEmpty()) return
        appScope.launch { stateStore.saveQueue(ids) }
    }

    private fun savePosition(player: Player) {
        val id = player.currentMediaItem?.songId ?: return
        val position = player.currentPosition
        appScope.launch { stateStore.savePosition(id, position) }
    }

    private fun saveModes(player: Player) {
        val repeat = playerRepeatModeToModel(player.repeatMode)
        val shuffle = player.shuffleModeEnabled
        appScope.launch { stateStore.saveModes(repeat, shuffle) }
    }

    private fun startPositionSaver(player: Player) {
        positionSaver?.cancel()
        positionSaver = serviceScope.launch {
            while (isActive) {
                delay(POSITION_SAVE_INTERVAL_MS)
                savePosition(player)
            }
        }
    }

    /** 文件被删除或格式不支持：提示后跳到下一首；连续失败 [MAX_CONSECUTIVE_ERRORS] 次就停下。 */
    private fun handleError(player: Player) {
        val title = player.currentMediaItem?.mediaMetadata?.title ?: ""
        Toast.makeText(this, getString(R.string.error_cannot_play, title), Toast.LENGTH_SHORT).show()
        consecutiveErrors++
        if (consecutiveErrors < MAX_CONSECUTIVE_ERRORS && player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.prepare()
            player.play()
        } else {
            consecutiveErrors = 0
        }
    }

    private inner class PlayerListener(private val player: Player) : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) saveQueue(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = savePosition(player)

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                consecutiveErrors = 0
                startPositionSaver(player)
            } else {
                positionSaver?.cancel()
                savePosition(player)
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) = saveModes(player)

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = saveModes(player)

        override fun onPlayerError(error: PlaybackException) = handleError(player)
    }

    /** 把 requestMetadata 里的播放地址还原到 MediaItem 上（见 MediaItems.kt 的说明）。 */
    private class SessionCallback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                val uri = item.requestMetadata.mediaUri
                if (item.localConfiguration == null && uri != null) item.buildUpon().setUri(uri).build() else item
            }
            return Futures.immediateFuture(resolved.toMutableList())
        }
    }

    private companion object {
        const val MAX_CONSECUTIVE_ERRORS = 3
        const val POSITION_SAVE_INTERVAL_MS = 5_000L
    }
}
