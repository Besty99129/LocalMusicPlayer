package com.example.music.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.music.ui.components.bounceClick
import com.example.music.ui.components.topDivider
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.glass
import dev.chrisbanes.haze.HazeState

val TabBarHeight: Dp = 50.dp

/** 毛玻璃底部标签栏。标签列表来自 [TopLevelDestination]，加标签时这里不用改。 */
@Composable
fun GlassTabBar(
    hazeState: HazeState,
    isSelected: (TopLevelDestination) -> Boolean,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = modifier
            .fillMaxWidth()
            .glass(hazeState)
            .topDivider()
            .padding(bottom = navBottom)
            .height(TabBarHeight),
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = isSelected(destination)
            val tint = if (selected) colors.accent else colors.tabInactive
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .bounceClick(pressedScale = 0.92f, haptic = false) { onSelect(destination) }
                    .padding(top = 6.dp),
            ) {
                Icon(destination.icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
                Text(stringResource(destination.labelRes), style = AppTheme.typography.tabLabel, color = tint)
            }
        }
    }
}
