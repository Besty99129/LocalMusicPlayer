package com.example.music.ui.player

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.music.R
import com.example.music.core.model.PlaybackState
import com.example.music.core.model.Song
import com.example.music.lyrics.LyricLine
import com.example.music.lyrics.Lyrics
import com.example.music.ui.components.ArtworkImage
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.math.abs
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.music.core.model.PlayMode
import com.example.music.ui.components.pressHighlight
import com.example.music.ui.theme.AppTheme
import kotlinx.coroutines.launch

/**
 * 全屏播放页。切换使用 Material 的淡入 + 轻微上移，不再有 iOS 的下拉关闭手柄。
 * 向左滑动封面进入歌词页；在歌词页按返回键先回到封面。
 */
@Composable
fun NowPlayingSheet(
    visible: Boolean,
    state: PlaybackState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 12 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 12 },
    ) {
        NowPlayingScreen(state = state, viewModel = viewModel, onDismiss = onDismiss)
    }
}

@Composable
private fun NowPlayingScreen(
    state: PlaybackState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val song = state.current ?: return
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val lyricsState by viewModel.lyrics.collectAsStateWithLifecycle()
    var showQueue by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        if (pagerState.currentPage == 1) {
            scope.launch { pagerState.animateScrollToPage(0) }
        } else {
            onDismiss()
        }
    }
    LightSystemBarIcons()

    Box(Modifier.fillMaxSize()) {
        BlurredArtworkBackground(song)

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 8.dp),
        ) {
            PlayerTopBar(
                song = song,
                page = pagerState.currentPage,
                onBack = {
                    if (pagerState.currentPage == 1) scope.launch { pagerState.animateScrollToPage(0) } else onDismiss()
                },
                onToggleLyrics = {
                    scope.launch {
                        pagerState.animateScrollToPage(if (pagerState.currentPage == 0) 1 else 0)
                    }
                },
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                beyondViewportPageCount = 1,
            ) { page ->
                if (page == 0) {
                    CoverPage(
                        song = song,
                        state = state,
                        viewModel = viewModel,
                        pagerState = pagerState,
                        onOpenQueue = { showQueue = true },
                    )
                } else {
                    LyricsPage(
                        state = state,
                        lyricsState = lyricsState,
                        viewModel = viewModel,
                    )
                }
            }
        }

        QueuePanel(
            visible = showQueue,
            state = state,
            onSelect = { index ->
                viewModel.playAt(index)
                if (!state.isPlaying) viewModel.togglePlayPause()
            },
            onDismiss = { showQueue = false },
        )
    }
}

@Composable
private fun PlayerTopBar(
    song: Song,
    page: Int,
    onBack: () -> Unit,
    onToggleLyrics: () -> Unit,
) {
    val accent = AppTheme.colors.accent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = Color.White,
            )
        }
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        ) {
            Text(
                text = stringResource(if (page == 0) R.string.now_playing else R.string.lyrics),
                style = AppTheme.typography.caption,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
            )
            Text(
                text = song.title,
                style = AppTheme.typography.subhead,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onToggleLyrics, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = stringResource(
                    if (page == 0) R.string.action_show_lyrics else R.string.action_show_cover,
                ),
                tint = if (page == 1) accent else Color.White,
            )
        }
    }
}

@Composable
private fun CoverPage(
    song: Song,
    state: PlaybackState,
    viewModel: PlayerViewModel,
    pagerState: PagerState,
    onOpenQueue: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val horizontalPadding = 28.dp
        val maxArtwork = (maxWidth - horizontalPadding * 2).coerceAtLeast(80.dp)
        // 高度不够时先缩封面，保证小屏 / 横屏也不会把控制按钮挤出屏幕
        val artworkSize = (maxHeight - 278.dp).coerceIn(112.dp, maxArtwork)
        val shape = RoundedCornerShape(18.dp)
        val scrollState = rememberScrollState()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .heightIn(min = maxHeight)
                .padding(horizontal = horizontalPadding, vertical = 8.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ArtworkImage(
                    artwork = song.artwork,
                    shape = shape,
                    placeholderText = song.title,
                    placeholderIconColor = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier
                        .size(artworkSize)
                        .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = song.title,
                    style = AppTheme.typography.title2,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    style = AppTheme.typography.body,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ProgressSlider(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeek = viewModel::seekTo,
                )
                Spacer(Modifier.height(4.dp))
                TransportControls(
                    state = state,
                    viewModel = viewModel,
                    onOpenQueue = onOpenQueue,
                )
                Spacer(Modifier.height(4.dp))
                PageIndicator(
                    pagerState = pagerState,
                    onSelect = { scope.launch { pagerState.animateScrollToPage(it) } },
                )
            }
        }
    }
}

@Composable
private fun TransportControls(
    state: PlaybackState,
    viewModel: PlayerViewModel,
    onOpenQueue: () -> Unit,
) {
    val accent = AppTheme.colors.accent
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        PlayModeButton(mode = state.playMode, onSelect = viewModel::setPlayMode)
        TransportButton(Icons.Rounded.SkipPrevious, stringResource(R.string.action_previous), viewModel::previous)
        FilledIconButton(
            onClick = viewModel::togglePlayPause,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = accent,
                contentColor = Color.White,
            ),
            modifier = Modifier.size(72.dp),
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                modifier = Modifier.size(34.dp),
            )
        }
        TransportButton(Icons.Rounded.SkipNext, stringResource(R.string.action_next), viewModel::next)
        ModeButton(
            icon = QueueMusicIcon,
            description = stringResource(R.string.action_queue),
            active = false,
            onClick = onOpenQueue,
        )
    }
}

private val QueueMusicIcon: androidx.compose.ui.graphics.vector.ImageVector
    get() = Icons.AutoMirrored.Rounded.QueueMusic

/** 播放模式图标：顺序 / 随机 / 单曲循环 */
private fun PlayMode.icon(): androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    PlayMode.SEQUENTIAL -> Icons.AutoMirrored.Rounded.PlaylistPlay
    PlayMode.SHUFFLE -> Icons.Rounded.Shuffle
    PlayMode.REPEAT_ONE -> Icons.Rounded.RepeatOne
}

@Composable
private fun PlayMode.label(): String = stringResource(
    when (this) {
        PlayMode.SEQUENTIAL -> R.string.play_mode_sequential
        PlayMode.SHUFFLE -> R.string.play_mode_shuffle
        PlayMode.REPEAT_ONE -> R.string.play_mode_repeat_one
    },
)

/**
 * 左下角的播放模式按钮。点一下在按钮正上方弹出紧凑菜单（不遮挡中间播放键），
 * 选一项、点外部或按返回键都会收起。
 */
@Composable
private fun PlayModeButton(mode: PlayMode, onSelect: (PlayMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = mode.icon(),
                contentDescription = stringResource(R.string.action_play_mode) + "：" + mode.label(),
                tint = if (mode == PlayMode.SEQUENTIAL) Color.White.copy(alpha = 0.75f) else AppTheme.colors.accent,
                modifier = Modifier.size(24.dp),
            )
        }
        if (expanded) {
            PlayModeMenu(
                current = mode,
                onDismiss = { expanded = false },
                onSelect = {
                    expanded = false
                    if (it != mode) onSelect(it)
                },
            )
        }
    }
}

@Composable
private fun PlayModeMenu(
    current: PlayMode,
    onDismiss: () -> Unit,
    onSelect: (PlayMode) -> Unit,
) {
    val colors = AppTheme.colors
    val density = LocalDensity.current
    val menuWidth = 176.dp
    val menuHeight = 156.dp
    val shape = RoundedCornerShape(14.dp)
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }

    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(
            with(density) { (-6).dp.roundToPx() },
            with(density) { -menuHeight.roundToPx() - 8.dp.roundToPx() },
        ),
        properties = PopupProperties(focusable = true),
        onDismissRequest = onDismiss,
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.9f, animationSpec = tween(170)),
            exit = fadeOut(tween(120)),
        ) {
            Column(
                modifier = Modifier
                    .width(menuWidth)
                    .clip(shape)
                    .background(colors.card.copy(alpha = 0.98f))
                    .border(0.5.dp, colors.separator.copy(alpha = 0.7f), shape)
                    .padding(vertical = 6.dp),
            ) {
                PlayMode.entries.forEach { entry ->
                    PlayModeRow(
                        mode = entry,
                        selected = entry == current,
                        onClick = { onSelect(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayModeRow(mode: PlayMode, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .pressHighlight(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Icon(
            imageVector = mode.icon(),
            contentDescription = null,
            tint = if (selected) colors.accent else colors.secondaryLabel,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = mode.label(),
            style = AppTheme.typography.subhead,
            color = if (selected) colors.accent else colors.label,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(32.dp))
    }
}

@Composable
private fun ModeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) AppTheme.colors.accent else Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun PageIndicator(pagerState: PagerState, onSelect: (Int) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        repeat(2) { index ->
            val selected = pagerState.currentPage == index
            val width by animateDpAsState(if (selected) 18.dp else 6.dp, tween(200), label = "dotWidth")
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clickable { onSelect(index) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            ) {
                Box(
                    Modifier
                        .size(width = width, height = 6.dp)
                        .clip(CircleShape)
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.35f)),
                )
            }
        }
    }
}

@Composable
private fun LyricsPage(
    state: PlaybackState,
    lyricsState: LyricsUiState,
    viewModel: PlayerViewModel,
) {
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (lyricsState) {
                LyricsUiState.Loading -> CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.align(Alignment.Center),
                )
                LyricsUiState.None -> NoLyrics(
                    onReload = viewModel::reloadLyrics,
                    modifier = Modifier.align(Alignment.Center),
                )
                is LyricsUiState.Ready -> SyncedLyrics(
                    lyrics = lyricsState.lyrics,
                    positionMs = state.positionMs,
                    onSeek = viewModel::seekTo,
                )
            }
            EdgeFade(alignTop = true)
            EdgeFade(alignTop = false)
        }
        CompactTransport(state = state, viewModel = viewModel)
    }
}

private const val LyricScrollDurationMs = 520
private const val LyricResumeDelayMs = 4_000L

@Composable
private fun SyncedLyrics(
    lyrics: Lyrics,
    positionMs: Long,
    onSeek: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentTime = lyrics.currentTimestamp(positionMs)
    val currentIndex = lyrics.indexAt(positionMs)
    // 手动滑歌词时暂停跟随，松手后再缓 4 秒回到当前行
    var autoScroll by remember { mutableStateOf(true) }
    var resumeJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    resumeJob?.cancel()
                    autoScroll = false
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    resumeJob?.cancel()
                    resumeJob = scope.launch {
                        delay(LyricResumeDelayMs)
                        autoScroll = true
                    }
                }
            }
        }
    }
    LaunchedEffect(currentIndex, autoScroll) {
        if (autoScroll && currentIndex >= 0) listState.smoothScrollToItem(currentIndex)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val verticalPadding = if (lyrics.synced) {
            (maxHeight / 2 - 24.dp).coerceAtLeast(24.dp)
        } else {
            24.dp
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(lyrics.lines, key = { index, _ -> index }) { index, line ->
                LyricRow(
                    line = line,
                    isCurrent = line.timeMs != null && line.timeMs == currentTime,
                    distance = if (currentIndex >= 0) abs(index - currentIndex) else 0,
                    clickable = line.timeMs != null,
                    onClick = { line.timeMs?.let(onSeek) },
                )
            }
        }
        // 正在翻歌词时给一个"回到当前"的小提示
        AnimatedVisibility(
            visible = !autoScroll,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable {
                        resumeJob?.cancel()
                        autoScroll = true
                        if (currentIndex >= 0) {
                            scope.launch { listState.smoothScrollToItem(currentIndex) }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.lyrics_back_to_current),
                    style = AppTheme.typography.footnote,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
        }
    }
}

/**
 * 平滑滚到某一行：目标不在屏幕上就先按半屏分段滚过去，最后一段缓动收尾。
 * 直接用 animateScrollToItem 长距离跳会很生硬，这里自己控制节奏和缓动曲线。
 */
private suspend fun LazyListState.smoothScrollToItem(index: Int) {
    repeat(10) {
        val info = layoutInfo
        val target = info.visibleItemsInfo.firstOrNull { it.index == index }
        if (target != null) {
            val anchor = info.viewportStartOffset + info.beforeContentPadding
            val delta = target.offset - anchor
            if (abs(delta) <= 1) return
            animateScrollBy(
                delta.toFloat(),
                tween(LyricScrollDurationMs, easing = FastOutSlowInEasing),
            )
            return
        }
        val first = info.visibleItemsInfo.firstOrNull()?.index ?: 0
        val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
        val direction = when {
            index > last -> 1
            index < first -> -1
            else -> return
        }
        animateScrollBy(
            direction * info.viewportSize.height * 0.8f,
            tween(LyricScrollDurationMs / 2, easing = FastOutSlowInEasing),
        )
    }
}

@Composable
private fun LyricRow(
    line: LyricLine,
    isCurrent: Boolean,
    distance: Int,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    // 离当前行越远越淡，视线自然落在中间那一句上
    val targetAlpha = when {
        isCurrent -> 1f
        distance <= 1 -> 0.62f
        distance <= 3 -> 0.42f
        else -> 0.26f
    }
    val color by animateColorAsState(
        targetValue = Color.White.copy(alpha = targetAlpha),
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "lyricColor",
    )
    val size by animateFloatAsState(
        targetValue = if (isCurrent) 19f else 15f,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "lyricSize",
    )
    Text(
        text = line.text,
        color = color,
        fontSize = size.sp,
        lineHeight = (size * 1.45f).sp,
        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
    )
}

@Composable
private fun NoLyrics(onReload: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 40.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.lyrics_empty_title),
            style = AppTheme.typography.title3,
            color = Color.White.copy(alpha = 0.9f),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.lyrics_empty_hint),
            style = AppTheme.typography.footnote,
            color = Color.White.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onReload) {
            Text(stringResource(R.string.lyrics_reload), color = AppTheme.colors.accent)
        }
    }
}

@Composable
private fun CompactTransport(state: PlaybackState, viewModel: PlayerViewModel) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
    ) {
        ProgressSlider(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            onSeek = viewModel::seekTo,
        )
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = viewModel::previous, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.action_previous), tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.size(20.dp))
            FilledIconButton(
                onClick = viewModel::togglePlayPause,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = AppTheme.colors.accent,
                    contentColor = Color.White,
                ),
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.size(20.dp))
            IconButton(onClick = viewModel::next, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, stringResource(R.string.action_next), tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun BoxScope.EdgeFade(alignTop: Boolean) {
    val brush = if (alignTop) {
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent))
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)))
    }
    Box(
        Modifier
            .align(if (alignTop) Alignment.TopCenter else Alignment.BottomCenter)
            .fillMaxWidth()
            .height(48.dp)
            .background(brush),
    )
}

/** 背景：当前封面放大后重度模糊再压暗；没有封面时用歌曲生成的深色渐变。 */
@Composable
private fun BlurredArtworkBackground(song: Song) {
    val context = LocalContext.current
    val base = remember(song.id) {
        Color.hsv(((song.id * 37) % 360).toFloat(), 0.32f, 0.2f)
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(base, Color(0xFF101012)))),
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val request = remember(song.artwork) {
                ImageRequest.Builder(context).data(song.artwork).size(160).crossfade(300).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.5f
                        scaleY = 1.5f
                        alpha = 0.85f
                    }
                    .blur(72.dp, BlurredEdgeTreatment.Unbounded),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.52f),
                            Color.Black.copy(alpha = 0.64f),
                            Color.Black.copy(alpha = 0.86f),
                        ),
                    ),
                ),
        )
    }
}

/** 播放页背景是深色的：显示期间把状态栏、导航栏图标改成白色，关闭后恢复。 */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = controller?.isAppearanceLightStatusBars
        val prevNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null && prevStatus != null && prevNav != null) {
                controller.isAppearanceLightStatusBars = prevStatus
                controller.isAppearanceLightNavigationBars = prevNav
            }
        }
    }
}
