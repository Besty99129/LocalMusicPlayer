package com.example.music.ui.artists

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.core.model.Artist
import com.example.music.core.util.SortKeys
import com.example.music.ui.common.SongListScreen
import com.example.music.ui.components.AlphabetIndexBar
import com.example.music.ui.components.ArtworkImage
import com.example.music.ui.components.Chevron
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.ListRow
import kotlinx.coroutines.launch

@Composable
fun ArtistsScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    viewModel: ArtistsViewModel = hiltViewModel(),
) {
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // 字母 → 该字母第一个艺人在列表中的位置（列表第 0 项是大标题）
    val letterPositions = remember(artists) {
        buildMap {
            artists.orEmpty().forEachIndexed { i, artist ->
                putIfAbsent(SortKeys.section(artist.sortKey), i + 1)
            }
        }
    }

    LargeTitleScreen(
        title = stringResource(R.string.category_artists),
        onBack = onBack,
        backLabel = stringResource(R.string.library_title),
        listState = listState,
        overlay = {
            AlphabetIndexBar(
                letters = letterPositions.keys.toList(),
                onSelect = { letter -> letterPositions[letter]?.let { scope.launch { listState.scrollToItem(it) } } },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp),
            )
        },
    ) {
        val list = artists ?: return@LargeTitleScreen
        if (list.isEmpty()) {
            item { EmptyState(icon = Icons.Rounded.MicOff, title = stringResource(R.string.empty_list)) }
            return@LargeTitleScreen
        }
        itemsIndexed(list, key = { _, artist -> artist.name }) { index, artist ->
            ArtistRow(artist, showDivider = index < list.lastIndex, onClick = { onOpenArtist(artist.name) })
        }
    }
}

/** 艺人行：圆形头像 + 名称 + 歌曲数。艺人列表和搜索结果共用。 */
@Composable
fun ArtistRow(artist: Artist, showDivider: Boolean, onClick: () -> Unit) {
    ListRow(
        title = artist.name,
        subtitle = pluralStringResource(R.plurals.song_count, artist.songCount, artist.songCount),
        onClick = onClick,
        leading = {
            ArtworkImage(
                artwork = artist.artwork,
                shape = CircleShape,
                placeholderText = artist.name,
                modifier = Modifier.size(48.dp),
            )
        },
        trailing = { Chevron() },
        showDivider = showDivider,
        minHeight = 64.dp,
    )
}

@Composable
fun ArtistDetailScreen(
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.category_artists),
    viewModel: ArtistDetailViewModel = hiltViewModel(),
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    SongListScreen(
        title = viewModel.artistName,
        songs = songs,
        onPlay = viewModel::play,
        onShuffle = viewModel::shuffle,
        onBack = onBack,
        backLabel = backLabel,
        subtitleOf = { it.album },
    )
}
