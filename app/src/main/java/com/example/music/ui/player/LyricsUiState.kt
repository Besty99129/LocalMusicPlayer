package com.example.music.ui.player

import com.example.music.lyrics.Lyrics

sealed interface LyricsUiState {
    data object Loading : LyricsUiState
    data object None : LyricsUiState
    data class Ready(val lyrics: Lyrics) : LyricsUiState
}
