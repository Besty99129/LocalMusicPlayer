package com.example.music.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.core.model.Song
import com.example.music.ui.common.LocalNowPlaying
import com.example.music.ui.common.actions.SongActionContext
import com.example.music.ui.common.actions.SongActionsSheets
import com.example.music.ui.common.actions.rememberSongActions
import com.example.music.ui.components.ArtworkImage
import com.example.music.ui.components.Chevron
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.ListRow
import com.example.music.ui.components.LoadingState
import com.example.music.ui.components.NavIconButton
import com.example.music.ui.components.pressHighlight
import com.example.music.ui.theme.AppTheme

private val RecentCardWidth = 112.dp

@Composable
fun LibraryScreen(
    onOpen: (route: Any) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val recent by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
    val actions = rememberSongActions(SongActionContext.Library)
    val colors = AppTheme.colors

    LargeTitleScreen(
        title = stringResource(R.string.library_title),
        actions = {
            NavIconButton(Icons.Rounded.Settings, stringResource(R.string.settings), onClick = onOpenSettings)
        },
    ) {
        val categories = LibraryCategory.entries
        itemsIndexed(categories, key = { _, c -> c.name }) { index, category ->
            ListRow(
                title = stringResource(category.labelRes),
                onClick = { onOpen(category.route) },
                leading = {
                    Icon(category.icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
                },
                trailing = { Chevron() },
                showDivider = index < categories.lastIndex,
                minHeight = 54.dp,
                modifier = Modifier.padding(end = 4.dp),
            )
        }

        val count = songCount ?: return@LargeTitleScreen
        when {
            count == 0 && (scanStatus.isScanning || !scanStatus.hasScanned) -> item(key = "__scanning") {
                LoadingState(stringResource(R.string.scanning))
            }
            count == 0 -> item(key = "__empty") {
                EmptyState(
                    icon = Icons.Rounded.LibraryMusic,
                    title = stringResource(R.string.empty_title),
                    message = stringResource(R.string.empty_message),
                    actionLabel = stringResource(R.string.rescan),
                    onAction = viewModel::rescan,
                )
            }
            recent.isNotEmpty() -> item(key = "__recent") {
                RecentlyAdded(
                    songs = recent,
                    onPlay = viewModel::playRecent,
                    onLongPress = actions::openMenu,
                )
            }
        }
    }

    SongActionsSheets(actions)
}

/** "最近添加"：一排可横向滑动的小卡片 */
@Composable
private fun RecentlyAdded(songs: List<Song>, onPlay: (Int) -> Unit, onLongPress: (Song) -> Unit) {
    val nowPlaying = LocalNowPlaying.current
    val colors = AppTheme.colors
    Column(Modifier.padding(top = 24.dp)) {
        Text(
            text = stringResource(R.string.recently_added),
            style = AppTheme.typography.title3,
            color = colors.label,
            modifier = Modifier.padding(start = 16.dp, bottom = 10.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                val isCurrent = song.id == nowPlaying.songId
                Column(
                    Modifier
                        .width(RecentCardWidth)
                        .pressHighlight(onLongClick = { onLongPress(song) }, onClick = { onPlay(index) }),
                ) {
                    ArtworkImage(
                        artwork = song.artwork,
                        shape = RoundedCornerShape(8.dp),
                        placeholderText = song.title,
                        modifier = Modifier.size(RecentCardWidth),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = song.title,
                        style = AppTheme.typography.footnote,
                        color = if (isCurrent) colors.accent else colors.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artist,
                        style = AppTheme.typography.footnote,
                        color = colors.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
