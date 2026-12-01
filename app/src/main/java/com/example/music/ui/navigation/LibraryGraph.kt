package com.example.music.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.music.ui.artists.ArtistDetailScreen
import com.example.music.ui.artists.ArtistsScreen
import com.example.music.ui.folders.FolderDetailScreen
import com.example.music.ui.folders.FoldersScreen
import com.example.music.ui.library.LibraryScreen
import com.example.music.ui.playlists.PlaylistAddSongsScreen
import com.example.music.ui.playlists.PlaylistDetailScreen
import com.example.music.ui.playlists.PlaylistsScreen
import com.example.music.ui.settings.SettingsScreen
import com.example.music.ui.songs.SongsScreen

/** "资料库"标签下的所有页面 */
fun NavGraphBuilder.libraryGraph(navController: NavController) {
    navigation<LibraryGraph>(startDestination = LibraryHomeRoute) {
        composable<LibraryHomeRoute> {
            LibraryScreen(
                onOpen = { route -> navController.navigate(route) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }
        composable<PlaylistsRoute> {
            PlaylistsScreen(
                onBack = navController::navigateBack,
                onOpenPlaylist = { id -> navController.navigate(PlaylistDetailRoute(id)) },
            )
        }
        composable<PlaylistDetailRoute> {
            PlaylistDetailScreen(
                onBack = navController::navigateBack,
                onAddSongs = { id -> navController.navigate(PlaylistAddSongsRoute(id)) },
            )
        }
        // "添加歌曲"像 iOS 那样从底部弹出
        composable<PlaylistAddSongsRoute>(
            enterTransition = ModalEnter,
            exitTransition = ModalExitUnder,
            popEnterTransition = ModalPopEnterUnder,
            popExitTransition = ModalPopExit,
        ) {
            PlaylistAddSongsScreen(onClose = navController::navigateBack)
        }
        composable<SongsRoute> {
            SongsScreen(onBack = navController::navigateBack)
        }
        composable<ArtistsRoute> {
            ArtistsScreen(
                onBack = navController::navigateBack,
                onOpenArtist = { name -> navController.navigate(ArtistDetailRoute(name)) },
            )
        }
        composable<ArtistDetailRoute> {
            ArtistDetailScreen(onBack = navController::navigateBack)
        }
        composable<FoldersRoute> {
            FoldersScreen(
                onBack = navController::navigateBack,
                onOpenFolder = { folder -> navController.navigate(FolderDetailRoute(folder.path, folder.name)) },
            )
        }
        composable<FolderDetailRoute> {
            FolderDetailScreen(onBack = navController::navigateBack)
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = navController::navigateBack)
        }
    }
}
