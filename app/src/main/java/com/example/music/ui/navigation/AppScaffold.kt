package com.example.music.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.music.ui.common.LocalBottomBarPadding
import com.example.music.ui.common.LocalNowPlaying
import com.example.music.ui.common.NowPlayingInfo
import com.example.music.ui.common.TabBarContentHeight
import com.example.music.ui.common.tabBarBottomInset
import com.example.music.ui.player.MiniPlayer
import com.example.music.ui.player.MiniPlayerHeight
import com.example.music.ui.player.NowPlayingArtworkKey
import com.example.music.ui.player.NowPlayingSheet
import com.example.music.ui.player.NowPlayingTransitionMs
import com.example.music.ui.player.PlayerViewModel
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.update.UpdateDialogHost
import com.example.music.ui.update.UpdateViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private val MiniPlayerGap = 8.dp

/**
 * App 的外层框架：
 * - 内容区：各标签的导航图
 * - 底部：迷你播放条（有歌曲时）+ 毛玻璃标签栏，进入任何子页面都在
 * - 最上层：全屏播放页
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppScaffold(
    playerViewModel: PlayerViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val hazeState = remember { HazeState() }
    val state by playerViewModel.state.collectAsStateWithLifecycle()
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }

    val current = state.current
    val nowPlaying = remember(current?.id, state.isPlaying) { NowPlayingInfo(current?.id, state.isPlaying) }
    val bottomInset = tabBarBottomInset()
    val estimatedBottomPadding = TabBarContentHeight + bottomInset +
        if (current != null) MiniPlayerHeight + MiniPlayerGap * 2 else 0.dp
    // 迷你播放条和标签栏都只有最小高度，系统字体调大后会变高，所以再取一次实测高度
    val density = LocalDensity.current
    var measuredBottomBar by remember { mutableStateOf(0.dp) }
    val bottomPadding = maxOf(estimatedBottomPadding, measuredBottomBar)

    CompositionLocalProvider(
        LocalBottomBarPadding provides bottomPadding,
        LocalNowPlaying provides nowPlaying,
    ) {
        // 共享元素过渡：迷你播放条的封面和播放页的封面是同一个元素，展开 / 收起时在两处之间飞过去
        SharedTransitionLayout(
            Modifier
                .fillMaxSize()
                .background(AppTheme.colors.background),
        ) {
            val sharedTransitionScope = this
            Box(Modifier.fillMaxSize()) {
                AppNavHost(
                    navController = navController,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState),
                )

                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { measuredBottomBar = with(density) { it.height.toDp() } },
                ) {
                    AnimatedVisibility(
                        // 播放页展开时先把迷你播放条收起来（它在全屏播放页下面，看不到）：
                        // 它的封面由共享元素飞进播放页，迷你播放条本身作为"离开方"参与过渡；
                        // 否则一直可见的迷你播放条会被共享元素状态机当成目标，飞行就不会发生
                        visible = current != null && !showNowPlaying,
                        enter = slideInVertically(tween(NowPlayingTransitionMs, easing = FastOutSlowInEasing)) { it } +
                            fadeIn(tween(NowPlayingTransitionMs, easing = FastOutSlowInEasing)),
                        exit = slideOutVertically(tween(NowPlayingTransitionMs, easing = FastOutSlowInEasing)) { it } +
                            fadeOut(tween(NowPlayingTransitionMs, easing = FastOutSlowInEasing)),
                    ) {
                        if (current != null) {
                            val miniVisibilityScope = this
                            MiniPlayer(
                                song = current,
                                isPlaying = state.isPlaying,
                                hazeState = hazeState,
                                onOpen = { showNowPlaying = true },
                                onTogglePlay = playerViewModel::togglePlayPause,
                                onNext = playerViewModel::next,
                                artworkModifier = with(sharedTransitionScope) {
                                    Modifier.sharedElement(
                                        sharedContentState = rememberSharedContentState(NowPlayingArtworkKey),
                                        animatedVisibilityScope = miniVisibilityScope,
                                    )
                                },
                                modifier = Modifier.padding(horizontal = MiniPlayerGap, vertical = MiniPlayerGap),
                            )
                        }
                    }
                    GlassTabBar(
                        hazeState = hazeState,
                        isSelected = { it.isSelected(backStackEntry?.destination) },
                        onSelect = { navController.navigateToTab(it) },
                    )
                }

                NowPlayingSheet(
                    visible = showNowPlaying && current != null,
                    state = state,
                    viewModel = playerViewModel,
                    onDismiss = { showNowPlaying = false },
                    sharedTransitionScope = sharedTransitionScope,
                )

                UpdateDialogHost(updateViewModel)
            }
        }
    }

    // 打开 App 时检查一次新版本（12 小时内只查一次）
    LaunchedEffect(Unit) { updateViewModel.autoCheck() }
}
