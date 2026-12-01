package com.example.music.ui.navigation

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.music.R
import com.example.music.ui.artists.ArtistDetailScreen
import com.example.music.ui.folders.FolderDetailScreen
import com.example.music.ui.playlists.PlaylistAddSongsScreen
import com.example.music.ui.playlists.PlaylistDetailScreen
import com.example.music.ui.search.SearchScreen

/** "搜索"标签下的所有页面。详情页复用资料库里的页面。 */
fun NavGraphBuilder.searchGraph(navController: NavController) {
    navigation<SearchGraph>(startDestination = SearchHomeRoute) {
        composable<SearchHomeRoute> {
            SearchScreen(
                onOpenArtist = { name -> navController.navigate(SearchArtistRoute(name)) },
                onOpenPlaylist = { id -> navController.navigate(SearchPlaylistRoute(id)) },
                onOpenFolder = { folder -> navController.navigate(SearchFolderRoute(folder.path, folder.name)) },
            )
        }
        composable<SearchArtistRoute> {
            ArtistDetailScreen(onBack = navController::navigateBack, backLabel = stringResource(R.string.search_title))
        }
        composable<SearchFolderRoute> {
            FolderDetailScreen(onBack = navController::navigateBack, backLabel = stringResource(R.string.search_title))
        }
        composable<SearchPlaylistRoute> {
            PlaylistDetailScreen(
                onBack = navController::navigateBack,
                onAddSongs = { id -> navController.navigate(SearchPlaylistAddSongsRoute(id)) },
                backLabel = stringResource(R.string.search_title),
            )
        }
        composable<SearchPlaylistAddSongsRoute>(
            enterTransition = ModalEnter,
            exitTransition = ModalExitUnder,
            popEnterTransition = ModalPopEnterUnder,
            popExitTransition = ModalPopExit,
        ) {
            PlaylistAddSongsScreen(onClose = navController::navigateBack)
        }
    }
}
