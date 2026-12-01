package com.example.music.ui.navigation

/**
 * 详情页参数名。资料库和搜索两个标签各有一套路由（如 ArtistDetailRoute / SearchArtistRoute），
 * 它们的属性名相同，ViewModel 按这些名字从 SavedStateHandle 读取，就能两边共用同一个页面。
 */
object RouteArgs {
    const val NAME = "name"
    const val PATH = "path"
    const val ID = "id"
}
