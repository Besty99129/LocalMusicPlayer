package com.example.music.ui.player

import android.app.Activity
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.music.R
import com.example.music.core.model.PlaybackState
import com.example.music.core.model.Song
import com.example.music.core.util.formatDuration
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
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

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
        val lyricsState by viewModel.lyrics.collectAsStateWithLifecycle()
        val actions = remember(viewModel) {
            NowPlayingActions(
                onTogglePlay = viewModel::togglePlayPause,
                onPrevious = viewModel::previous,
                onNext = viewModel::next,
                onSeek = viewModel::seekTo,
                onPlayModeChange = viewModel::setPlayMode,
                onPlayAt = viewModel::playAt,
                onReloadLyrics = viewModel::reloadLyrics,
            )
        }
        NowPlayingContent(
            state = state,
            lyricsState = lyricsState,
            actions = actions,
            onDismiss = onDismiss,
            isClosing = !visible,
        )
    }
}

/** 播放页上的所有操作。单独抽出来，预览和截图测试就不用依赖 ViewModel。 */
@Stable
class NowPlayingActions(
    val onTogglePlay: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onPlayModeChange: (PlayMode) -> Unit = {},
    val onPlayAt: (Int) -> Unit = {},
    val onReloadLyrics: () -> Unit = {},
)

/**
 * 播放页内容（封面页 + 歌词页 + 播放列表抽屉）。
 *
 * @param isClosing 已经调用过 [onDismiss]、正在播放关闭动画
 * @param initialPage 0 为封面页，1 为歌词页
 * @param previewInsets 只给预览和截图测试用，模拟状态栏、导航栏的高度；正式运行时为 null，取系统的实际值
 */
@Composable
fun NowPlayingContent(
    state: PlaybackState,
    lyricsState: LyricsUiState,
    actions: NowPlayingActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isClosing: Boolean = false,
    initialPage: Int = 0,
    previewInsets: PaddingValues? = null,
) {
    val song = state.current ?: return
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { 2 })
    val scope = rememberCoroutineScope()
    var showQueue by rememberSaveable { mutableStateOf(false) }

    // 返回手势的进度（0~1）和起手的边缘。Android 14+ 开着全面屏手势时会一路收到进度；
    // 更低版本或三键导航只会直接收到"完成"，行为和以前一样。
    val backProgress = remember { Animatable(0f) }
    var backFromLeft by remember { mutableStateOf(true) }
    LaunchedEffect(isClosing) {
        // 关闭动画没播完又被重新打开时，把缩小的状态还原
        if (!isClosing && backProgress.value != 0f) backProgress.snapTo(0f)
    }
    PredictiveBackHandler { events ->
        if (isClosing) {
            // 关闭动画还在播时又按了返回：和以前一样吞掉，不传给下面的页面（否则连按两下会直接退出 App）
            events.collect {}
            return@PredictiveBackHandler
        }
        // 歌词页：往封面页方向拖一点，松手回封面；封面页：整页跟手缩小，松手关闭
        val fromLyrics = pagerState.currentPage == 1
        try {
            events.collect { event ->
                if (fromLyrics) {
                    pagerState.scrollToPage(1, -LyricsBackPeek * event.progress)
                } else {
                    backFromLeft = event.swipeEdge == BackEventCompat.EDGE_LEFT
                    backProgress.snapTo(event.progress)
                }
            }
            if (fromLyrics) {
                scope.launch { pagerState.animateScrollToPage(0) }
            } else {
                onDismiss()
            }
        } catch (e: CancellationException) {
            scope.launch {
                if (fromLyrics) pagerState.animateScrollToPage(1) else backProgress.animateTo(0f, spring())
            }
            throw e
        }
    }
    LightSystemBarIcons()

    Box(modifier.fillMaxSize()) {
        // 播放页缩小后露出后面的页面，盖一层随进度加深的暗色
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    val progress = BackEasing.transform(backProgress.value)
                    if (progress > 0f) drawRect(Color.Black.copy(alpha = BackScrimAlpha * progress))
                },
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = BackEasing.transform(backProgress.value)
                    if (progress > 0f) {
                        val scale = 1f - (1f - BackMinScale) * progress
                        scaleX = scale
                        scaleY = scale
                        translationX = (if (backFromLeft) 1f else -1f) * BackShift.toPx() * progress
                        shape = RoundedCornerShape(BackCornerRadius * progress)
                        clip = true
                    }
                },
        ) {
            BlurredArtworkBackground(song)

            Column(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (previewInsets != null) {
                            Modifier.padding(previewInsets)
                        } else {
                            Modifier
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        },
                    ),
            ) {
                PlayerTopBar(
                    song = song,
                    page = pagerState.currentPage,
                    onBack = onDismiss,
                    onToggleLyrics = {
                        scope.launch {
                            pagerState.animateScrollToPage(if (pagerState.currentPage == 0) 1 else 0)
                        }
                    },
                )

                // Pager 直接铺到屏幕底部，底部控制层是浮在它上面的，
                // 这样歌词能一直延伸到进度条底下，不会出现一条"分界带"。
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
                            actions = actions,
                            pagerState = pagerState,
                            onOpenQueue = { showQueue = true },
                        )
                    } else {
                        // 歌词页就是纯歌词：不放进度条和按钮，滑到这里只剩文字
                        LyricsPage(
                            state = state,
                            lyricsState = lyricsState,
                            actions = actions,
                        )
                    }
                }
            }

            QueuePanel(
                visible = showQueue,
                state = state,
                onSelect = { index ->
                    actions.onPlayAt(index)
                    if (!state.isPlaying) actions.onTogglePlay()
                },
                onDismiss = { showQueue = false },
            )
        }
    }
}

/** 返回手势：缩到 90%、往手指方向偏 16dp、四角变圆；后面的页面盖 32% 的暗色 */
private const val BackMinScale = 0.9f
private val BackShift = 16.dp
private val BackCornerRadius = 28.dp
private const val BackScrimAlpha = 0.32f

/** 和 Material 3 的返回手势用同一条缓动曲线：起手快、越往后越慢 */
private val BackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/** 歌词页往回滑时，往封面页方向最多拖出 30% */
private const val LyricsBackPeek = 0.3f

@Composable
private fun PlayerTopBar(
    song: Song,
    page: Int,
    onBack: () -> Unit,
    onToggleLyrics: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp),
    ) {
        // 收起播放页（和 QQ 音乐 / Apple Music 一致：左上角是向下箭头，不是返回箭头）
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.action_collapse),
                tint = colors.label,
                modifier = Modifier.size(28.dp),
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
                color = colors.secondaryLabel,
                maxLines = 1,
            )
            Text(
                text = song.title,
                style = AppTheme.typography.subhead,
                color = colors.label,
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
                tint = if (page == 1) colors.accent else colors.secondaryLabel,
            )
        }
    }
}

/**
 * 封面页：封面面板 →（歌名、歌手）→ 控制面板。
 *
 * 封面单独一块玻璃面板（四周内边距相等，像装裱），歌名和歌手放在两块面板之间的
 * 背景上，下面那块控制面板做得更紧凑一些。
 *
 * 排版先量下半部分的实际高度，封面只用剩下的空间（见 [PortraitCoverLayout]）；
 * 横屏时改成左右两栏（见 [LandscapeCoverLayout]）。任何尺寸都不会裁掉内容。
 */
@Composable
private fun CoverPage(
    song: Song,
    state: PlaybackState,
    actions: NowPlayingActions,
    pagerState: PagerState,
    onOpenQueue: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val colors = AppTheme.colors
    val tint = rememberArtworkTint(song)
    val panelShape = RoundedCornerShape(22.dp)
    val brush = Brush.verticalGradient(
        if (colors.isDark) {
            listOf(tint.copy(alpha = 0.46f), tint.copy(alpha = 0.16f))
        } else {
            // 浅色：白玻璃打底，下半截带一点封面色，否则整块惨白、和背景分不出边界
            listOf(Color.White.copy(alpha = 0.62f), tint.copy(alpha = 0.34f))
        },
    )

    val artworkShape = RoundedCornerShape(14.dp)

    val cover: @Composable () -> Unit = {
        // 封面：单独一块面板，四周内边距完全相同；边长由外层排版决定
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassPanel(brush, panelShape)
                .padding(CoverPanelPadding),
        ) {
            ArtworkImage(
                artwork = song.artwork,
                shape = artworkShape,
                placeholderText = song.title,
                placeholderIconColor = colors.secondaryLabel,
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(10.dp, artworkShape, ambientColor = Color.Black, spotColor = Color.Black),
            )
        }
    }
    val titleAndControls: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = song.title,
                style = AppTheme.typography.title2,
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = song.artist,
                style = AppTheme.typography.body,
                color = colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(18.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(brush, panelShape)
                    .padding(horizontal = 10.dp, vertical = 12.dp),
            ) {
                ProgressSlider(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeek = actions.onSeek,
                )
                TransportControls(
                    state = state,
                    actions = actions,
                    onOpenQueue = onOpenQueue,
                    compact = true,
                )
                PageIndicator(
                    pagerState = pagerState,
                    onSelect = { scope.launch { pagerState.animateScrollToPage(it) } },
                )
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            LandscapeCoverLayout(width = maxWidth, height = maxHeight, cover = cover, info = titleAndControls)
        } else {
            PortraitCoverLayout(viewportHeight = maxHeight, cover = cover, info = titleAndControls)
        }
    }
}

private val CoverPagePadding = 8.dp
private val CoverPanelPadding = 6.dp
private val MinCoverSize = 120.dp
private val CoverMinTopGap = 4.dp
private val CoverMinMiddleGap = 12.dp
private const val CoverSlot = "cover"
private const val InfoSlot = "info"

/**
 * 竖屏：先按实际高度量出歌名和控制面板，剩下的高度才给封面（正方形）。
 * 宽度先到顶时，多出来的高度按 1:2 分到封面上方和下方；
 * 屏幕太矮、剩下的空间不够 [MinCoverSize] 时，封面保持最小尺寸，整页改成可以上下滚动。
 */
@Composable
private fun PortraitCoverLayout(
    viewportHeight: Dp,
    cover: @Composable () -> Unit,
    info: @Composable () -> Unit,
) {
    Layout(
        content = {
            Box(Modifier.layoutId(CoverSlot)) { cover() }
            Box(Modifier.layoutId(InfoSlot)) { info() }
        },
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CoverPagePadding),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val viewport = viewportHeight.roundToPx()
        val infoPlaceable = measurables.first { it.layoutId == InfoSlot }
            .measure(Constraints(minWidth = width, maxWidth = width))
        val minTop = CoverMinTopGap.roundToPx()
        val minMiddle = CoverMinMiddleGap.roundToPx()
        val room = viewport - infoPlaceable.height - minTop - minMiddle
        val side = minOf(width, room).coerceAtLeast(minOf(MinCoverSize.roundToPx(), width))
        val coverPlaceable = measurables.first { it.layoutId == CoverSlot }
            .measure(Constraints.fixed(side, side))

        val height = maxOf(viewport, side + infoPlaceable.height + minTop + minMiddle)
        val extra = height - side - infoPlaceable.height
        val top = (extra / 3).coerceIn(minTop, (extra - minMiddle).coerceAtLeast(minTop))
        layout(width, height) {
            coverPlaceable.place((width - side) / 2, top)
            infoPlaceable.place(0, height - infoPlaceable.height)
        }
    }
}

/** 横屏（宽大于高）：左边封面，右边歌名和控制面板；右边放不下时可以上下滚动 */
@Composable
private fun LandscapeCoverLayout(
    width: Dp,
    height: Dp,
    cover: @Composable () -> Unit,
    info: @Composable () -> Unit,
) {
    val side = minOf(height - CoverPagePadding * 2, width * 0.42f).coerceAtLeast(MinCoverSize.coerceAtMost(height))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Box(Modifier.size(side)) { cover() }
        Spacer(Modifier.width(20.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = height),
            ) { info() }
        }
    }
}

/** 半透明面板：底色来自封面主色，外圈一层很淡的描边，看着像玻璃而不是纯色块 */
@Composable
private fun Modifier.glassPanel(brush: Brush, shape: Shape): Modifier {
    val border = if (AppTheme.colors.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.11f)
    }
    return this
        .clip(shape)
        .background(brush)
        .border(0.5.dp, border, shape)
}

/**
 * 取封面主色：让 Coil 加载一张 24x24 的缩略图，逐像素求平均。
 * 失败或没有封面时退回一个中性深灰，不至于闪一下纯黑。
 */
@Composable
private fun rememberArtworkTint(song: Song): Color {
    val context = LocalContext.current
    var tint by remember(song.id) { mutableStateOf(Color(0xFF2E2E33)) }
    LaunchedEffect(song.artwork) {
        val artwork = song.artwork ?: return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(artwork)
            .size(24)
            .allowHardware(false)
            .build()
        val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
        val drawable = (result as? SuccessResult)?.drawable ?: return@LaunchedEffect
        val bitmap = runCatching { drawable.toBitmap(24, 24) }.getOrNull() ?: return@LaunchedEffect
        tint = averageColor(bitmap)
    }
    return tint
}

private fun averageColor(bitmap: Bitmap): Color {
    var red = 0L
    var green = 0L
    var blue = 0L
    var count = 0
    for (y in 0 until bitmap.height) {
        for (x in 0 until bitmap.width) {
            val pixel = bitmap.getPixel(x, y)
            red += (pixel shr 16) and 0xFF
            green += (pixel shr 8) and 0xFF
            blue += pixel and 0xFF
            count++
        }
    }
    if (count == 0) return Color(0xFF2E2E33)
    return Color((red / count).toInt(), (green / count).toInt(), (blue / count).toInt())
}

@Composable
private fun TransportControls(
    state: PlaybackState,
    actions: NowPlayingActions,
    onOpenQueue: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val accent = AppTheme.colors.accent
    val playSize = if (compact) 58.dp else 72.dp
    val playIcon = if (compact) 28.dp else 34.dp
    val sideIcon = if (compact) 22.dp else 24.dp
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        PlayModeButton(mode = state.playMode, onSelect = actions.onPlayModeChange, iconSize = sideIcon)
        TransportButton(Icons.Rounded.SkipPrevious, stringResource(R.string.action_previous), actions.onPrevious, sideIcon)
        FilledIconButton(
            onClick = actions.onTogglePlay,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = accent,
                contentColor = Color.White,
            ),
            modifier = Modifier.size(playSize),
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                modifier = Modifier.size(playIcon),
            )
        }
        TransportButton(Icons.Rounded.SkipNext, stringResource(R.string.action_next), actions.onNext, sideIcon)
        ModeButton(
            icon = QueueMusicIcon,
            description = stringResource(R.string.action_queue),
            active = false,
            onClick = onOpenQueue,
            iconSize = sideIcon,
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
private fun PlayModeButton(
    mode: PlayMode,
    onSelect: (PlayMode) -> Unit,
    iconSize: Dp = 24.dp,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = mode.icon(),
                contentDescription = stringResource(R.string.action_play_mode) + "：" + mode.label(),
                tint = if (mode == PlayMode.SEQUENTIAL) AppTheme.colors.secondaryLabel else AppTheme.colors.accent,
                modifier = Modifier.size(iconSize),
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
    val shape = RoundedCornerShape(14.dp)
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    // 按菜单实际量出来的高度放在按钮正上方：字体调大后菜单变高，也不会盖住按钮
    val positionProvider = remember(density) {
        AboveAnchorPositionProvider(
            startShiftPx = with(density) { 6.dp.roundToPx() },
            gapPx = with(density) { 8.dp.roundToPx() },
        )
    }

    Popup(
        popupPositionProvider = positionProvider,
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

/** 把弹出菜单放在锚点（按钮）正上方，左边略微外扩；超出窗口时往里收 */
private class AboveAnchorPositionProvider(
    private val startShiftPx: Int,
    private val gapPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val x = (anchorBounds.left - startShiftPx).coerceIn(0, maxX)
        val y = (anchorBounds.top - gapPx - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

@Composable
private fun PlayModeRow(mode: PlayMode, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .pressHighlight(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 4.dp),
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
    iconSize: Dp = 24.dp,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(icon, contentDescription = description, tint = AppTheme.colors.label, modifier = Modifier.size(iconSize + 4.dp))
    }
}

@Composable
private fun ModeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
    iconSize: Dp = 24.dp,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
            modifier = Modifier.size(iconSize),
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
                        .background(if (selected) AppTheme.colors.label else AppTheme.colors.tertiaryLabel),
                )
            }
        }
    }
}

/**
 * 歌词页：歌词 + 底部一条极简进度条。
 *
 * 列表上下留白对称（顶部让出顶栏高度，底部让出同高的进度条区），
 * 所以歌词不会顶到屏幕上沿、也不会铺到屏幕最底下。
 */
@Composable
private fun LyricsPage(
    state: PlaybackState,
    lyricsState: LyricsUiState,
    actions: NowPlayingActions,
) {
    // 歌词页的进度条做成一枚悬浮的深色毛玻璃卡片：模糊它背后的歌词
    val hazeState = remember { HazeState() }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = LyricsBottomBarHeight)
                .haze(hazeState),
        ) {
            when (lyricsState) {
                LyricsUiState.Loading -> CircularProgressIndicator(
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.align(Alignment.Center),
                )
                LyricsUiState.None -> NoLyrics(
                    onReload = actions.onReloadLyrics,
                    modifier = Modifier.align(Alignment.Center),
                )
                is LyricsUiState.Ready -> SyncedLyrics(
                    lyrics = lyricsState.lyrics,
                    positionMs = state.positionMs,
                    onSeek = actions.onSeek,
                    bottomInset = LyricsBottomBarHeight,
                )
            }
            EdgeFade(alignTop = true)
        }

        MiniProgressCard(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            onSeek = actions.onSeek,
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

/** 歌词列表要给底部浮层让出的高度 */
private val LyricsBottomBarHeight = 96.dp

/** 深色毛玻璃：背景是黑色 + 一层很淡的白色着色，模糊半径和主题玻璃一致 */
@Composable
private fun darkGlassStyle(): HazeStyle = HazeStyle(
    backgroundColor = if (AppTheme.colors.isDark) Color.Black else Color.White,
    tint = HazeTint(if (AppTheme.colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.55f)),
    blurRadius = 24.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(if (AppTheme.colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.62f)),
)

/**
 * 悬浮的深色毛玻璃进度条卡片：细线 + 两端时间，拖动即 seek。
 * 样式和数据库底部的迷你播放条同一套语言（圆角 + 模糊 + 半透明描边 + 投影）。
 */
@Composable
private fun MiniProgressCard(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val played = if (dragging) dragFraction else (positionMs.toFloat() / safeDuration).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                14.dp,
                shape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f),
            )
            .clip(shape)
            .hazeChild(state = hazeState, style = darkGlassStyle())
            .border(0.5.dp, if (AppTheme.colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        val colors = AppTheme.colors
        val trackColor = if (colors.isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.14f)
        val playedColor = colors.label
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(18.dp)
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            onSeek((dragFraction * safeDuration).toLong())
                            dragging = false
                        },
                        onDragCancel = { dragging = false },
                    )
                },
        ) {
            val trackHeight = 3.dp.toPx()
            val y = (size.height - trackHeight) / 2f
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, y),
                size = Size(size.width, trackHeight),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = playedColor,
                topLeft = Offset(0f, y),
                size = Size(size.width * played, trackHeight),
                cornerRadius = radius,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = formatDuration((played * safeDuration).toLong()),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.secondaryLabel,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatDuration(durationMs),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

private const val LyricScrollDurationMs = 520
private const val LyricResumeDelayMs = 4_000L

@Composable
private fun SyncedLyrics(
    lyrics: Lyrics,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    bottomInset: Dp,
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
        // 可见区域已经扣掉底部进度条，当前行落在它的正中偏下一点
        val visible = (maxHeight - bottomInset).coerceAtLeast(80.dp)
        val verticalPadding = if (lyrics.synced) {
            (visible / 2 + 8.dp).coerceAtLeast(24.dp)
        } else {
            24.dp
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = verticalPadding),
            // 非当前行按 22sp 排版再缩小，自带上下留白，所以行间距比以前小
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    color = AppTheme.colors.label,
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

/** 歌词基色：深色模式白字，浅色模式用主题主文字色 */
@Composable
private fun lyricBaseColor(): Color =
    if (AppTheme.colors.isDark) Color.White else AppTheme.colors.label

/**
 * 一行歌词。当前行放大加粗明显跳出，越远越淡，视线自然落在中间那句上。
 *
 * 所有行都按当前行的字号排版，其他行只在绘制时缩小（graphicsLayer）：
 * 换到下一句时只播缩放和透明度动画，不用逐帧重新排版，列表里各行的高度也不会跟着跳。
 */
@Composable
private fun LyricRow(
    line: LyricLine,
    isCurrent: Boolean,
    distance: Int,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    val targetScale = when {
        isCurrent -> 1f
        distance <= 1 -> NearLyricScale
        else -> FarLyricScale
    }
    val targetAlpha = when {
        isCurrent -> 1f
        distance <= 1 -> 0.58f
        distance <= 3 -> 0.38f
        else -> 0.22f
    }
    // 这两个值只在 graphicsLayer 里读取，动画进行时不会触发重组
    val lineScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "lyricScale",
    )
    val lineAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "lyricAlpha",
    )
    Text(
        text = line.text,
        color = lyricBaseColor(),
        fontSize = LyricFontSize,
        lineHeight = LyricLineHeight,
        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp)
            .graphicsLayer {
                scaleX = lineScale
                scaleY = lineScale
                alpha = lineAlpha
                // 文字本身不重叠，直接按透明度绘制，省掉每行一块离屏缓冲
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
    )
}

private val LyricFontSize = 22.sp
private val LyricLineHeight = 31.sp

/** 非当前行的视觉字号：相邻行约 15.5sp，更远的约 14.5sp（和以前一致） */
private const val NearLyricScale = 15.5f / 22f
private const val FarLyricScale = 14.5f / 22f

@Composable
private fun NoLyrics(onReload: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 40.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = null,
            tint = AppTheme.colors.tertiaryLabel,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.lyrics_empty_title),
            style = AppTheme.typography.title3,
            color = AppTheme.colors.label,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.lyrics_empty_hint),
            style = AppTheme.typography.footnote,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onReload) {
            Text(stringResource(R.string.lyrics_reload), color = AppTheme.colors.accent)
        }
    }
}

@Composable
private fun BoxScope.EdgeFade(alignTop: Boolean) {
    // 渐变要跟着主题走：深色用黑、浅色用白，否则浅色主题下顶部会糊一条脏灰边
    val shade = if (AppTheme.colors.isDark) Color.Black else Color.White
    val brush = if (alignTop) {
        Brush.verticalGradient(listOf(shade.copy(alpha = 0.42f), Color.Transparent))
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, shade.copy(alpha = 0.42f)))
    }
    Box(
        Modifier
            .align(if (alignTop) Alignment.TopCenter else Alignment.BottomCenter)
            .fillMaxWidth()
            .height(56.dp)
            .background(brush),
    )
}

/**
 * 背景：当前封面放大后重度模糊，再按主题压暗或提亮。
 * 深色模式压暗成黑底，浅色模式提亮成米白底 —— 播放页的背景会跟着主题走，不再是永远的深色。
 */
@Composable
private fun BlurredArtworkBackground(song: Song) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val dark = colors.isDark
    val base = remember(song.id, dark) {
        Color.hsv(
            ((song.id * 37) % 360).toFloat(),
            if (dark) 0.32f else 0.16f,
            if (dark) 0.2f else 0.95f,
        )
    }
    val bottom = if (dark) Color(0xFF101012) else colors.background
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(base, bottom))),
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
                        alpha = if (dark) 0.85f else 0.28f
                    }
                    .blur(72.dp, BlurredEdgeTreatment.Unbounded),
            )
        }
        val scrim = if (dark) {
            listOf(
                Color.Black.copy(alpha = 0.52f),
                Color.Black.copy(alpha = 0.64f),
                Color.Black.copy(alpha = 0.86f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.66f),
                Color.White.copy(alpha = 0.80f),
                Color.White.copy(alpha = 0.94f),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(scrim)),
        )
    }
}

/** 播放页背景跟随主题：深色用白图标，浅色用深图标 */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    val dark = AppTheme.colors.isDark
    DisposableEffect(view, dark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = controller?.isAppearanceLightStatusBars
        val prevNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !dark
        controller?.isAppearanceLightNavigationBars = !dark
        onDispose {
            if (controller != null && prevStatus != null && prevNav != null) {
                controller.isAppearanceLightStatusBars = prevStatus
                controller.isAppearanceLightNavigationBars = prevNav
            }
        }
    }
}
