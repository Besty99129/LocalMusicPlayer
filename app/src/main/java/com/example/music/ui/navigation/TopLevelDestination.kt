package com.example.music.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.music.R
import kotlin.reflect.KClass

/**
 * 底部标签栏的标签。
 *
 * 加标签只需两步：
 * 1. 在这里加一项
 * 2. 在 AppNavHost 里注册对应的导航图（例如 searchGraph(navController)）
 * 标签栏 GlassTabBar 和 AppScaffold 都不用改。
 *
 * @param startRoute 该标签的首页；再次点击当前标签时回到这里
 */
enum class TopLevelDestination(
    val graph: Any,
    val graphClass: KClass<*>,
    val startRoute: Any,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    LIBRARY(LibraryGraph, LibraryGraph::class, LibraryHomeRoute, R.string.tab_library, Icons.Rounded.LibraryMusic),
    SEARCH(SearchGraph, SearchGraph::class, SearchHomeRoute, R.string.tab_search, Icons.Rounded.Search),
}
