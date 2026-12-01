package com.example.music.ui.songs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.ui.common.SongListScreen

@Composable
fun SongsScreen(
    onBack: () -> Unit,
    viewModel: SongsViewModel = hiltViewModel(),
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    SongListScreen(
        title = stringResource(R.string.category_songs),
        songs = songs,
        onPlay = viewModel::play,
        onShuffle = viewModel::shuffle,
        onBack = onBack,
        backLabel = stringResource(R.string.library_title),
        showIndex = true,
    )
}
