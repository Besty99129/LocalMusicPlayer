package com.example.music.ui.library

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.music.R
import com.example.music.ui.navigation.ArtistsRoute
import com.example.music.ui.navigation.FoldersRoute
import com.example.music.ui.navigation.PlaylistsRoute
import com.example.music.ui.navigation.SongsRoute

/**
 * 资料库首页的分类入口。以后加"专辑"等，在这里加一项、再在 LibraryGraph 注册对应页面即可。
 */
enum class LibraryCategory(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val route: Any,
) {
    PLAYLISTS(R.string.category_playlists, Icons.AutoMirrored.Rounded.QueueMusic, PlaylistsRoute),
    SONGS(R.string.category_songs, Icons.Rounded.MusicNote, SongsRoute),
    ARTISTS(R.string.category_artists, Icons.Rounded.Person, ArtistsRoute),
    FOLDERS(R.string.category_folders, Icons.Rounded.Folder, FoldersRoute),
}
