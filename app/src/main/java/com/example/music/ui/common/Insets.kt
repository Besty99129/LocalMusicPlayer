package com.example.music.ui.common

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 底部标签栏本身的高度（不含系统导航条） */
val TabBarContentHeight: Dp = 60.dp

/** 标签栏下方至少留出的空间，避免全面屏手势条压住文字 */
private val TabBarMinBottomGap: Dp = 8.dp

/**
 * 底部标签栏要避开的系统区域。
 * 有些手机的“全面屏手势”会把 navigationBars 报成 0，这里至少留 8dp，
 * 保证标签文字不会被屏幕圆角或手势条裁掉。
 */
@Composable
fun tabBarBottomInset(): Dp {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutout = WindowInsets.displayCutout.asPaddingValues().calculateBottomPadding()
    return maxOf(nav, cutout, TabBarMinBottomGap)
}
