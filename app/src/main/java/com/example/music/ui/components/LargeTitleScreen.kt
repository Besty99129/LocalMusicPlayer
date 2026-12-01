package com.example.music.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.music.ui.common.LocalBottomBarPadding
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.glass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

val NavBarHeight: Dp = 44.dp

/**
 * iOS 大标题页面：列表顶部是 34sp 的大标题，往上滑时大标题滚走，
 * 顶栏出现居中的小标题并变成毛玻璃。
 *
 * @param overlay 叠加在列表上的内容，例如右侧的 A–Z 索引条
 */
@Composable
fun LargeTitleScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String? = null,
    navLeading: (@Composable RowScope.() -> Unit)? = null,
    pinnedNavTitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    background: Color = AppTheme.colors.background,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val hazeState = remember { HazeState() }
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val collapseThresholdPx = with(density) { 36.dp.toPx() }
    val collapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > collapseThresholdPx
        }
    }

    Box(modifier.fillMaxSize().background(background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .haze(hazeState),
            contentPadding = PaddingValues(
                top = statusTop + NavBarHeight,
                bottom = LocalBottomBarPadding.current + 24.dp,
            ),
        ) {
            item(key = "__large_title", contentType = "large_title") {
                Text(
                    text = title,
                    style = AppTheme.typography.largeTitle,
                    color = AppTheme.colors.label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp),
                )
            }
            content()
        }

        overlay()

        TopNavBar(
            title = pinnedNavTitle ?: title,
            collapsed = collapsed,
            titleAlwaysVisible = pinnedNavTitle != null,
            hazeState = hazeState,
            statusTop = statusTop,
            onBack = onBack,
            backLabel = backLabel,
            navLeading = navLeading,
            actions = actions,
        )
    }
}

@Composable
private fun TopNavBar(
    title: String,
    collapsed: Boolean,
    titleAlwaysVisible: Boolean,
    hazeState: HazeState,
    statusTop: Dp,
    onBack: (() -> Unit)?,
    backLabel: String?,
    navLeading: (@Composable RowScope.() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = AppTheme.colors
    val titleAlpha by animateFloatAsState(if (collapsed || titleAlwaysVisible) 1f else 0f, label = "navTitle")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (collapsed) Modifier.glass(hazeState).bottomDivider(startIndent = 0.dp) else Modifier)
            .padding(top = statusTop)
            .height(NavBarHeight),
    ) {
        if (navLeading != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp),
                content = navLeading,
            )
        } else if (onBack != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .bounceClick(pressedScale = 0.94f, haptic = false, onClick = onBack)
                    .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
                if (backLabel != null) {
                    Text(
                        text = backLabel,
                        style = AppTheme.typography.body,
                        color = colors.accent,
                        maxLines = 1,
                        modifier = Modifier.widthIn(max = 110.dp),
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Text(
            text = title,
            style = AppTheme.typography.headline,
            color = colors.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 200.dp)
                .alpha(titleAlpha),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
            content = actions,
        )
    }
}

/** 列表里的小节标题，如 "最近添加" */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = AppTheme.typography.title2,
        color = AppTheme.colors.label,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
    )
}

/** A–Z 分组标题 */
@Composable
fun LetterHeader(letter: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.background)
            .padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
    ) {
        Text(letter, style = AppTheme.typography.headline, color = AppTheme.colors.secondaryLabel)
    }
}

@Composable
fun HorizontalSpace(width: Dp) = Spacer(Modifier.width(width))

/** 顶栏上的文字按钮，如"取消""完成""全选" */
@Composable
fun NavTextButton(
    text: String,
    onClick: () -> Unit,
    bold: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    Text(
        text = text,
        style = if (bold) AppTheme.typography.headline else AppTheme.typography.body,
        color = if (enabled) colors.accent else colors.tertiaryLabel,
        maxLines = 1,
        modifier = Modifier
            .then(if (enabled) Modifier.bounceClick(pressedScale = 0.94f, haptic = false, onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** 顶栏上的图标按钮 */
@Composable
fun NavIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = AppTheme.colors.accent,
        modifier = Modifier
            .bounceClick(pressedScale = 0.9f, haptic = false, onClick = onClick)
            .padding(8.dp)
            .size(24.dp),
    )
}
