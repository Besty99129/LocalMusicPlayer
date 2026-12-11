package com.example.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.music.core.model.PlayMode
import com.example.music.core.model.PlaybackState
import com.example.music.core.model.RepeatMode
import com.example.music.core.model.Song
import com.example.music.library.LibraryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UI 侧的播放入口。界面只和它打交道，不直接接触 ExoPlayer。
 * 内部通过 MediaController 连接后台的 [PlaybackService]。
 *
 * 生命周期：MainActivity 在 onStart 时 [connect]、onStop 时 [disconnect]。
 * 断开期间发出的指令会排队，等下次连上后执行。
 */
@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val library: LibraryRepository,
    private val stateStore: PlaybackStateStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var controllerReady = CompletableDeferred<MediaController>()
    private var connectJob: Job? = null
    private var tickerJob: Job? = null

    /** 当前队列（UI 侧缓存），用于把 mediaId 还原成完整的 Song */
    private var queue: List<Song> = emptyList()
    private var queueById: Map<Long, Song> = emptyMap()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) {
                scope.launch { syncQueueFromPlayer(player) }
            }
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) updateTicker(player)
            if (events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED)) recoverFromEnded(player)
            publish(player)
        }
    }

    /**
     * 兜底：正常情况 ExoPlayer 自己会按 repeat 模式循环，
     * 但个别机型/音频焦点被打断后播到末尾就停在 ENDED，这里手动接上。
     * 单曲循环回本首，其余回队列第一首。
     */
    private fun recoverFromEnded(player: Player) {
        if (player.playbackState != Player.STATE_ENDED || player.mediaItemCount == 0) return
        val target = if (player.repeatMode == Player.REPEAT_MODE_ONE) {
            player.currentMediaItemIndex
        } else {
            0
        }
        player.seekToDefaultPosition(target.coerceIn(0, player.mediaItemCount - 1))
        player.play()
    }

    fun connect() {
        if (connectJob != null) return
        connectJob = scope.launch {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val mc = MediaController.Builder(context, token).buildAsync().await()
            mc.addListener(listener)
            controller = mc
            if (mc.mediaItemCount == 0) restore(mc) else syncQueueFromPlayer(mc)
            publish(mc)
            updateTicker(mc)
            controllerReady.complete(mc)
        }
    }

    fun disconnect() {
        connectJob?.cancel()
        connectJob = null
        tickerJob?.cancel()
        controller?.run {
            removeListener(listener)
            release()
        }
        controller = null
        if (controllerReady.isCompleted) controllerReady = CompletableDeferred()
    }

    // ---- 播放指令 ----

    fun play(songs: List<Song>, startIndex: Int) = command { mc ->
        if (songs.isEmpty()) return@command
        setQueue(songs)
        mc.setMediaItems(songs.map { it.toMediaItem() }, startIndex.coerceIn(songs.indices), 0L)
        ensureListLoop(mc)
        mc.prepare()
        mc.play()
    }

    fun playShuffled(songs: List<Song>) = command { mc ->
        if (songs.isEmpty()) return@command
        setQueue(songs)
        mc.shuffleModeEnabled = true
        mc.setMediaItems(songs.map { it.toMediaItem() }, songs.indices.random(), 0L)
        ensureListLoop(mc)
        mc.prepare()
        mc.play()
    }

    /** 播到队列最后一首后回到第一首接着放，顺序和随机都一样 */
    private fun ensureListLoop(mc: MediaController) {
        if (mc.repeatMode == Player.REPEAT_MODE_OFF) mc.repeatMode = Player.REPEAT_MODE_ALL
    }

    fun togglePlayPause() = command { mc ->
        if (mc.playWhenReady && mc.playbackState != Player.STATE_ENDED && mc.playbackState != Player.STATE_IDLE) {
            mc.pause()
        } else {
            when (mc.playbackState) {
                Player.STATE_IDLE -> mc.prepare()
                // 单曲循环停在末尾时重放本首，其他模式从队列第一首开始
                Player.STATE_ENDED -> mc.seekToDefaultPosition(
                    if (mc.repeatMode == Player.REPEAT_MODE_ONE) mc.currentMediaItemIndex else 0,
                )
            }
            mc.play()
        }
    }

    fun next() = command { it.seekToNext() }

    /** 播放超过 3 秒时回到开头，否则上一首（iOS 的行为，Media3 默认如此） */
    fun previous() = command { it.seekToPrevious() }

    fun seekTo(positionMs: Long) = command { mc ->
        mc.seekTo(positionMs)
        publish(mc)
    }

    fun cycleRepeatMode() = command { mc ->
        val next = when (playerRepeatModeToModel(mc.repeatMode)) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.ALL
        }
        mc.repeatMode = next.toPlayerRepeatMode()
    }

    fun toggleShuffle() = command { mc -> mc.shuffleModeEnabled = !mc.shuffleModeEnabled }

    /**
     * 三种播放模式互斥切换。
     * 顺序 = 不随机、按列表循环（播到最后一首继续从第一首放）；
     * 随机 = 随机 + 整轮循环；单曲循环 = 不动顺序，只循环当前这一首。
     */
    fun setPlayMode(mode: PlayMode) = command { mc ->
        when (mode) {
            PlayMode.SEQUENTIAL -> {
                mc.shuffleModeEnabled = false
                mc.repeatMode = Player.REPEAT_MODE_ALL
            }
            PlayMode.SHUFFLE -> {
                mc.shuffleModeEnabled = true
                mc.repeatMode = Player.REPEAT_MODE_ALL
            }
            PlayMode.REPEAT_ONE -> {
                mc.shuffleModeEnabled = false
                mc.repeatMode = Player.REPEAT_MODE_ONE
            }
        }
    }

    /** 跳到队列里的第 index 首并播放（队列面板里点某一首） */
    fun playAt(index: Int) = command { mc ->
        if (index !in 0 until mc.mediaItemCount) return@command
        mc.seekToDefaultPosition(index)
        if (mc.playbackState == Player.STATE_IDLE) mc.prepare()
        mc.play()
    }

    /** 插到当前歌曲后面；没有在播放时直接开始播放这些歌 */
    fun playNext(songs: List<Song>) = command { mc ->
        if (songs.isEmpty()) return@command
        if (mc.mediaItemCount == 0) {
            setQueue(songs)
            mc.setMediaItems(songs.map { it.toMediaItem() }, 0, 0L)
            mc.prepare()
            mc.play()
            return@command
        }
        queueById = queueById + songs.associateBy { it.id }
        mc.addMediaItems(mc.currentMediaItemIndex + 1, songs.map { it.toMediaItem() })
    }

    /** 把这些歌从播放队列里移除（例如文件已被删除） */
    fun removeFromQueue(songIds: Set<Long>) = command { mc ->
        for (i in mc.mediaItemCount - 1 downTo 0) {
            if (mc.getMediaItemAt(i).songId in songIds) mc.removeMediaItem(i)
        }
    }

    private fun command(block: (MediaController) -> Unit) {
        scope.launch { block(controllerReady.await()) }
    }

    // ---- 内部 ----

    private fun setQueue(songs: List<Song>) {
        queue = songs
        queueById = songs.associateBy { it.id }
    }

    /** 播放器里的队列和本地缓存不一致时（例如恢复、服务端改动），按 mediaId 从媒体库重新取歌曲 */
    private suspend fun syncQueueFromPlayer(player: Player) {
        val ids = player.queueSongIds()
        if (ids == queue.map { it.id }) return
        val missing = ids.filter { it !in queueById }
        val fetched = if (missing.isEmpty()) emptyMap() else library.songsByIds(missing).associateBy { it.id }
        setQueue(ids.mapNotNull { queueById[it] ?: fetched[it] })
        publish(player)
    }

    /** 服务刚启动、播放器是空的：恢复上次的队列和进度，处于暂停状态 */
    private suspend fun restore(mc: MediaController) {
        val saved = stateStore.load() ?: return
        val songs = library.songsByIds(saved.songIds)
        if (songs.isEmpty()) return
        val index = songs.indexOfFirst { it.id == saved.currentSongId }
        setQueue(songs)
        mc.repeatMode = saved.repeatMode.toPlayerRepeatMode()
        mc.shuffleModeEnabled = saved.shuffle
        ensureListLoop(mc)
        if (index >= 0) {
            mc.setMediaItems(songs.map { it.toMediaItem() }, index, saved.positionMs)
        } else {
            mc.setMediaItems(songs.map { it.toMediaItem() }, 0, 0L)
        }
        mc.prepare()
    }

    private fun updateTicker(player: Player) {
        tickerJob?.cancel()
        if (!player.isPlaying) return
        tickerJob = scope.launch {
            while (isActive) {
                publish(player)
                delay(TICK_MS)
            }
        }
    }

    private fun publish(player: Player) {
        val current = player.currentMediaItem?.songId?.let { queueById[it] }
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: current?.durationMs ?: 0L
        val playing = player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED &&
            player.playbackState != Player.STATE_IDLE
        _state.value = PlaybackState(
            current = current,
            isPlaying = playing,
            positionMs = player.currentPosition.coerceIn(0L, duration.coerceAtLeast(0L)),
            durationMs = duration,
            queue = queue,
            index = player.currentMediaItemIndex,
            repeatMode = playerRepeatModeToModel(player.repeatMode),
            shuffle = player.shuffleModeEnabled,
            playMode = when {
                player.repeatMode == Player.REPEAT_MODE_ONE -> PlayMode.REPEAT_ONE
                player.shuffleModeEnabled -> PlayMode.SHUFFLE
                else -> PlayMode.SEQUENTIAL
            },
        )
    }

    private companion object {
        const val TICK_MS = 500L
    }
}
