package com.example.music.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost

private const val PUSH_MS = 300
private const val MODAL_MS = 300
private const val TAB_FADE_MS = 180

private typealias Enter = AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition
private typealias Exit = AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition

/** 从底部弹出的页面（如"添加歌曲"）：Material 的纵向进入/退出 */
internal val ModalEnter: Enter = { fadeIn(tween(MODAL_MS)) + slideInVertically(tween(MODAL_MS, easing = FastOutSlowInEasing)) { it / 3 } }
internal val ModalExitUnder: Exit = { fadeOut(tween(MODAL_MS)) }
internal val ModalPopEnterUnder: Enter = { fadeIn(tween(MODAL_MS)) }
internal val ModalPopExit: Exit = { fadeOut(tween(MODAL_MS)) + slideOutVertically(tween(MODAL_MS, easing = FastOutSlowInEasing)) { it / 3 } }

/** 两个页面是否属于不同的底部标签（切换标签时用淡入淡出，而不是左右推入） */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean {
    val from = TopLevelDestination.entries.firstOrNull { it.isSelected(initialState.destination) }
    val to = TopLevelDestination.entries.firstOrNull { it.isSelected(targetState.destination) }
    return from != to
}

/** Material 的 forward/backward 页面切换：轻微平移 + 淡入淡出，不做 iOS 的整页视差。 */
@Composable
fun AppNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.entries.first().graph,
        modifier = modifier,
        enterTransition = {
            if (isTabSwitch()) {
                fadeIn(tween(TAB_FADE_MS))
            } else {
                fadeIn(tween(PUSH_MS)) + slideInHorizontally(tween(PUSH_MS, easing = FastOutSlowInEasing)) { it / 12 }
            }
        },
        exitTransition = {
            if (isTabSwitch()) {
                fadeOut(tween(TAB_FADE_MS))
            } else {
                fadeOut(tween(PUSH_MS / 2)) + slideOutHorizontally(tween(PUSH_MS, easing = FastOutSlowInEasing)) { -it / 12 }
            }
        },
        popEnterTransition = {
            if (isTabSwitch()) {
                fadeIn(tween(TAB_FADE_MS))
            } else {
                fadeIn(tween(PUSH_MS)) + slideInHorizontally(tween(PUSH_MS, easing = FastOutSlowInEasing)) { -it / 12 }
            }
        },
        popExitTransition = {
            if (isTabSwitch()) {
                fadeOut(tween(TAB_FADE_MS))
            } else {
                fadeOut(tween(PUSH_MS / 2)) + slideOutHorizontally(tween(PUSH_MS, easing = FastOutSlowInEasing)) { it / 12 }
            }
        },
    ) {
        libraryGraph(navController)
        searchGraph(navController)
        // 以后新增的标签在这里注册导航图
    }
}

/**
 * 切换底部标签：保留每个标签各自的页面栈。
 * 再次点击当前标签时回到该标签首页（Android 底部导航的通用行为）。
 */
fun NavController.navigateToTab(destination: TopLevelDestination) {
    if (destination.isSelected(currentDestination)) {
        popBackStack(destination.startRoute, inclusive = false)
        return
    }
    navigate(destination.graph) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** 返回上一页。页面切换动画进行中时忽略，避免连点导致退到空白页。 */
fun NavController.navigateBack() {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) popBackStack()
}

fun TopLevelDestination.isSelected(current: NavDestination?): Boolean =
    current?.hierarchy?.any { it.hasRoute(graphClass) } == true
