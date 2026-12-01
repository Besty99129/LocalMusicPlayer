package com.example.music.ui.search

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.core.model.Folder
import com.example.music.core.model.Song
import com.example.music.library.search.SearchResults
import com.example.music.ui.artists.ArtistRow
import com.example.music.ui.common.LocalBottomBarPadding
import com.example.music.ui.common.LocalNowPlaying
import com.example.music.ui.common.actions.SongActionContext
import com.example.music.ui.common.actions.SongActionsSheets
import com.example.music.ui.common.actions.rememberSongActions
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.ListRow
import com.example.music.ui.components.SongRow
import com.example.music.ui.components.bounceClick
import com.example.music.ui.folders.FolderRow
import com.example.music.ui.playlists.PlaylistRow
import com.example.music.ui.theme.AppTheme

/** 每类结果默认显示的条数，超出时显示"显示全部" */
private const val SONGS_PREVIEW = 8
private const val OTHERS_PREVIEW = 4

/**
 * 搜索：本地的歌曲、艺人、歌单、文件夹。支持中文、全拼、拼音首字母。
 * 关键词为空时显示最近搜索。
 */
@Composable
fun SearchScreen(
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenFolder: (Folder) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val recent by viewModel.recentTerms.collectAsStateWithLifecycle()
    val actions = rememberSongActions(SongActionContext.Library)
    val focusManager = LocalFocusManager.current
    // 已展开"显示全部"的分类；换关键词后重置
    var expandedSections by rememberSaveable(query) { mutableStateOf(emptySet<String>()) }
    // 点了某个结果：收起键盘并记入最近搜索
    val open: (() -> Unit) -> Unit = { action ->
        focusManager.clearFocus()
        viewModel.rememberQuery()
        action()
    }

    // 键盘弹出时，列表底部留出键盘高度，最后几项才能滑出来
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    CompositionLocalProvider(LocalBottomBarPadding provides max(LocalBottomBarPadding.current, imeBottom)) {
        LargeTitleScreen(title = stringResource(R.string.search_title)) {
            item(key = "__field") {
                SearchField(
                    value = query,
                    onValueChange = viewModel::onQueryChange,
                    onSearch = viewModel::rememberQuery,
                )
            }

            val current = results
            when {
                query.isBlank() -> recentSection(
                    terms = recent,
                    onPick = viewModel::onQueryChange,
                    onRemove = viewModel::removeRecent,
                    onClear = viewModel::clearRecent,
                )
                current == null -> Unit
                current.isEmpty -> item(key = "__no_result") {
                    EmptyState(
                        icon = Icons.Rounded.SearchOff,
                        title = stringResource(R.string.search_no_result, current.query.trim()),
                        message = stringResource(R.string.search_no_result_hint),
                    )
                }
                else -> resultSections(
                    results = current,
                    onPlay = { index -> open { viewModel.play(current.songs, index) } },
                    onLongPressSong = { song ->
                        focusManager.clearFocus()
                        actions.openMenu(song)
                    },
                    onOpenArtist = { name -> open { onOpenArtist(name) } },
                    onOpenPlaylist = { id -> open { onOpenPlaylist(id) } },
                    onOpenFolder = { folder -> open { onOpenFolder(folder) } },
                    expanded = expandedSections,
                    onExpand = { expandedSections = expandedSections + it },
                )
            }
        }
    }

    SongActionsSheets(actions)
}

private fun LazyListScope.recentSection(
    terms: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    if (terms.isEmpty()) return
    item(key = "__recent_header") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        ) {
            Text(
                stringResource(R.string.search_recent),
                style = AppTheme.typography.title3,
                color = AppTheme.colors.label,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.search_clear),
                style = AppTheme.typography.body,
                color = AppTheme.colors.accent,
                modifier = Modifier
                    .bounceClick(pressedScale = 0.94f, haptic = false, onClick = onClear)
                    .padding(vertical = 6.dp),
            )
        }
    }
    itemsIndexed(terms, key = { _, term -> "__recent_$term" }) { index, term ->
        ListRow(
            title = term,
            onClick = { onPick(term) },
            leading = {
                Icon(Icons.Rounded.History, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(22.dp))
            },
            trailing = {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = null,
                    tint = AppTheme.colors.tertiaryLabel,
                    modifier = Modifier
                        .bounceClick(haptic = false) { onRemove(term) }
                        .padding(6.dp)
                        .size(18.dp),
                )
            },
            showDivider = index < terms.lastIndex,
            minHeight = 48.dp,
        )
    }
}

private fun LazyListScope.resultSections(
    results: SearchResults,
    onPlay: (Int) -> Unit,
    onLongPressSong: (Song) -> Unit,
    expanded: Set<String>,
    onExpand: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenFolder: (Folder) -> Unit,
) {
    expandableSection(
        key = "songs",
        titleRes = R.string.category_songs,
        items = results.songs,
        preview = SONGS_PREVIEW,
        expanded = "songs" in expanded,
        onExpand = { onExpand("songs") },
        itemKey = { it.id },
    ) { index, song, isLast ->
        val nowPlaying = LocalNowPlaying.current
        SongRow(
            song = song,
            subtitle = song.artist,
            isCurrent = song.id == nowPlaying.songId,
            showDivider = !isLast,
            onClick = { onPlay(index) },
            onLongClick = { onLongPressSong(song) },
        )
    }
    expandableSection(
        key = "artists",
        expanded = "artists" in expanded,
        onExpand = { onExpand("artists") },
        titleRes = R.string.category_artists,
        items = results.artists,
        preview = OTHERS_PREVIEW,
        itemKey = { it.name },
    ) { _, artist, isLast ->
        ArtistRow(artist, showDivider = !isLast, onClick = { onOpenArtist(artist.name) })
    }
    expandableSection(
        key = "playlists",
        expanded = "playlists" in expanded,
        onExpand = { onExpand("playlists") },
        titleRes = R.string.category_playlists,
        items = results.playlists,
        preview = OTHERS_PREVIEW,
        itemKey = { it.id },
    ) { _, playlist, isLast ->
        PlaylistRow(playlist, showDivider = !isLast, onClick = { onOpenPlaylist(playlist.id) })
    }
    expandableSection(
        key = "folders",
        expanded = "folders" in expanded,
        onExpand = { onExpand("folders") },
        titleRes = R.string.category_folders,
        items = results.folders,
        preview = OTHERS_PREVIEW,
        itemKey = { it.path },
    ) { _, folder, isLast ->
        FolderRow(folder, showDivider = !isLast, onClick = { onOpenFolder(folder) })
    }
}

/** 一类搜索结果：标题 + 前几条 + "显示全部 N 项" */
private fun <T> LazyListScope.expandableSection(
    key: String,
    titleRes: Int,
    items: List<T>,
    preview: Int,
    expanded: Boolean,
    onExpand: () -> Unit,
    itemKey: (T) -> Any,
    row: @Composable (index: Int, item: T, isLast: Boolean) -> Unit,
) {
    if (items.isEmpty()) return
    val shown = if (expanded) items else items.take(preview)
    val hasMore = !expanded && items.size > preview
    item(key = "__section_$key") {
        Text(
            stringResource(titleRes),
            style = AppTheme.typography.title3,
            color = AppTheme.colors.label,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
        )
    }
    itemsIndexed(shown, key = { _, item -> "${key}_${itemKey(item)}" }) { index, item ->
        row(index, item, index == shown.lastIndex && !hasMore)
    }
    if (hasMore) {
        item(key = "__more_$key") {
            Text(
                text = stringResource(R.string.search_show_all, items.size),
                style = AppTheme.typography.body,
                color = AppTheme.colors.accent,
                modifier = Modifier
                    .bounceClick(pressedScale = 0.96f, haptic = false, onClick = onExpand)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}