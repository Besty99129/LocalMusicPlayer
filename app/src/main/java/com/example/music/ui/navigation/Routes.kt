package com.example.music.ui.navigation

import kotlinx.serialization.Serializable

// 类型安全路由。每个底部标签对应一个嵌套导航图（Graph），图里是该标签下的各个页面。

/** "资料库"标签的导航图 */
@Serializable data object LibraryGraph

@Serializable data object LibraryHomeRoute

@Serializable data object SongsRoute

@Serializable data object ArtistsRoute

@Serializable data class ArtistDetailRoute(val name: String)

@Serializable data object FoldersRoute

@Serializable data class FolderDetailRoute(val path: String, val name: String)

@Serializable data object SettingsRoute

@Serializable data object PlaylistsRoute

@Serializable data class PlaylistDetailRoute(val id: Long)

@Serializable data class PlaylistAddSongsRoute(val id: Long)

// ---- "搜索"标签 ----
// 详情页复用资料库里的页面；属性名与资料库路由保持一致（见 RouteArgs）

@Serializable data object SearchGraph

@Serializable data object SearchHomeRoute

@Serializable data class SearchArtistRoute(val name: String)

@Serializable data class SearchFolderRoute(val path: String, val name: String)

@Serializable data class SearchPlaylistRoute(val id: Long)

@Serializable data class SearchPlaylistAddSongsRoute(val id: Long)
