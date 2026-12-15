package com.example.music.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.music.ui.common.TabBarContentHeight
import com.example.music.ui.common.tabBarBottomInset
import com.example.music.ui.components.bounceClick
import com.example.music.ui.components.topDivider
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.glass
import dev.chrisbanes.haze.HazeState

/**
 * 毛玻璃底部标签栏。标签列表来自 [TopLevelDestination]，加标签时这里不用改。
 * 底部使用系统导航栏 inset，并至少留 8dp，全面屏手势条不会压住标签文字。
 */
@Composable
fun GlassTabBar(
    hazeState: HazeState,
    isSelected: (TopLevelDestination) -> Boolean,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val bottomInset = tabBarBottomInset()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glass(hazeState)
            .topDivider(),
    ) {
        // 每个标签至少 60dp 高；系统字体调大时跟着文字撑高，标签文字不会被裁掉
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = isSelected(destination)
                val tint = if (selected) colors.accent else colors.tabInactive
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = TabBarContentHeight)
                        .bounceClick(haptic = false) { onSelect(destination) }
                        .padding(top = 8.dp, bottom = 4.dp),
                ) {
                    Icon(destination.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(destination.labelRes),
                        style = AppTheme.typography.tabLabel.copy(lineHeight = 14.sp),
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(bottomInset))
    }
}
