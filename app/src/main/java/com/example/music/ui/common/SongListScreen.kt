package com.example.music.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.music.R
import com.example.music.core.model.Song
import com.example.music.core.util.SortKeys
import com.example.music.ui.common.actions.SelectionActionBar
import com.example.music.ui.common.actions.SelectionBarHeight
import com.example.music.ui.common.actions.SongActionContext
import com.example.music.ui.common.actions.SongActionsSheets
import com.example.music.ui.common.actions.rememberSongActions
import com.example.music.ui.components.AlphabetIndexBar
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.LetterHeader
import com.example.music.ui.components.NavBarHeight
import com.example.music.ui.components.NavTextButton
import com.example.music.ui.components.PlayShuffleButtons
import com.example.music.ui.components.SongRow
import kotlinx.coroutines.launch

/** 按字母分组后的一段歌曲；index 是歌曲在整个列表中的位置，用来决定从哪首开始播放 */
private data class LetterSection(val letter: String, val songs: List<IndexedValue<Song>>)

/** 列表顶部固定的两项：大标题、播放/随机按钮 */
private const val FIXED_ITEMS = 2

/**
 * 歌曲列表页模板：大标题 + 播放/随机按钮 + 歌曲列表，支持长按菜单和多选。
 *
 * @param showIndex 是否按拼音首字母分组，并显示右侧 A–Z 索引条（不要和 [headerItems] 同时用）
 * @param actionContext 决定"删除"的含义：从手机删除，或从歌单移除
 * @param navActions 顶栏右侧的额外按钮（非多选模式下显示）
 * @param selectionState 由调用方持有的多选状态；传进来之后，调用方可以在顶栏放一个按钮，
 *                       把它的值设成空集合就能直接进入多选模式（标题右侧的"批量操作"）。
 *                       不传则由页面自己管理（长按菜单里的"多选"照旧可用）。
 * @param headerItems 插在按钮和歌曲之间的内容，例如歌单的"添加歌曲"
 * @param emptyContent 列表为空时显示的内容
 */
@Composable
fun SongListScreen(
    title: String,
    songs: List<Song>?,
    onPlay: (index: Int) -> Unit,
    onShuffle: () -> Unit,
    onBack: () -> Unit,
    backLabel: String,
    subtitleOf: (Song) -> String = { it.artist },
    showIndex: Boolean = false,
    actionContext: SongActionContext = SongActionContext.Library,
    navActions: @Composable RowScope.() -> Unit = {},
    selectionState: MutableState<Set<Long>?>? = null,
    headerItems: LazyListScope.() -> Unit = {},
    emptyContent: @Composable () -> Unit = {
        EmptyState(icon = Icons.Rounded.MusicOff, title = stringResource(R.string.empty_list))
    },
) {
    val nowPlaying = LocalNowPlaying.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // 多选模式：null 表示未进入；否则为已选中的歌曲 ID
    val internalSelection = rememberSaveable { mutableStateOf<Set<Long>?>(null) }
    var selection by (selectionState ?: internalSelection)
    val selecting = selection != null
    val actions = rememberSongActions(actionContext, onSelect = { song -> selection = setOf(song.id) })
    BackHandler(enabled = selecting) { selection = null }

    val selectedSongs = remember(songs, selection) {
        val ids = selection.orEmpty()
        songs.orEmpty().filter { it.id in ids }
    }

    val sections = remember(songs, showIndex) {
        if (songs == null || !showIndex) {
            emptyList()
        } else {
            songs.withIndex()
                .groupBy { SortKeys.section(it.value.titleSortKey) }
                .map { (letter, items) -> LetterSection(letter, items) }
        }
    }
    val letterPositions = remember(sections) {
        var position = FIXED_ITEMS
        sections.associate { section ->
            (section.letter to position).also { position += 1 + section.songs.size }
        }
    }

    val onRowClick: (Int, Song) -> Unit = { index, song ->
        val current = selection
        if (current != null) {
            selection = if (song.id in current) current - song.id else current + song.id
        } else {
            onPlay(index)
        }
    }
    val onRowLongClick: (Song) -> Unit = { song -> if (!selecting) actions.openMenu(song) }

    val baseBottomPadding = LocalBottomBarPadding.current
    CompositionLocalProvider(
        LocalBottomBarPadding provides if (selecting) baseBottomPadding + SelectionBarHeight + 16.dp else baseBottomPadding,
    ) {
        LargeTitleScreen(
            title = title,
            onBack = onBack,
            backLabel = backLabel,
            listState = listState,
            pinnedNavTitle = selection?.let { stringResource(R.string.selected_count, selectedSongs.size) },
            navLeading = if (selecting) {
                { NavTextButton(stringResource(R.string.cancel), onClick = { selection = null }) }
            } else {
                null
            },
            actions = {
                if (selecting) {
                    val all = songs.orEmpty()
                    val allSelected = all.isNotEmpty() && selectedSongs.size == all.size
                    NavTextButton(
                        text = stringResource(if (allSelected) R.string.deselect_all else R.string.select_all),
                        onClick = { selection = if (allSelected) emptySet() else all.mapTo(HashSet()) { it.id } },
                    )
                } else {
                    navActions()
                }
            },
            overlay = {
                if (showIndex && !selecting) {
                    // 只占顶栏和底栏之间的可见区域，避免被迷你播放条和标签栏盖住
                    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    AlphabetIndexBar(
                        letters = sections.map { it.letter },
                        onSelect = { letter ->
                            letterPositions[letter]?.let { scope.launch { listState.scrollToItem(it) } }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = statusTop + NavBarHeight, bottom = baseBottomPadding, end = 2.dp),
                    )
                }
                AnimatedVisibility(
                    visible = selecting,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 8.dp, end = 8.dp, bottom = baseBottomPadding + 8.dp),
                ) {
                    SelectionActionBar(
                        selectedCount = selectedSongs.size,
                        isPlaylist = actions.isPlaylist,
                        onPlayNext = {
                            actions.playNext(selectedSongs)
                            selection = null
                        },
                        onAddToPlaylist = {
                            actions.addToPlaylist(selectedSongs)
                            selection = null
                        },
                        onRemove = {
                            actions.remove(selectedSongs)
                            selection = null
                        },
                    )
                }
            },
        ) {
            when {
                songs == null -> Unit
                songs.isEmpty() -> {
                    headerItems()
                    item(key = "__empty") { emptyContent() }
                }
                else -> {
                    // 多选模式下把"播放/随机播放"收起来，和市面 App 的行为一致
                    if (!selecting) {
                        item(key = "__buttons", contentType = "buttons") {
                            PlayShuffleButtons(onPlay = { onPlay(0) }, onShuffle = onShuffle)
                        }
                    }
                    headerItems()
                    if (showIndex) {
                        sections.forEach { section ->
                            item(key = "__header_${section.letter}", contentType = "header") {
                                LetterHeader(section.letter)
                            }
                            items(section.songs, key = { it.value.id }, contentType = { "song" }) { (index, song) ->
                                SongRow(
                                    song = song,
                                    subtitle = subtitleOf(song),
                                    isCurrent = song.id == nowPlaying.songId,
                                    showDivider = true,
                                    selected = selection?.let { song.id in it },
                                    onClick = { onRowClick(index, song) },
                                    onLongClick = { onRowLongClick(song) },
                                    // 右侧有 A–Z 索引条，给正在播放图标留出空间
                                    modifier = Modifier.padding(end = 22.dp),
                                )
                            }
                        }
                    } else {
                        itemsIndexed(songs, key = { _, song -> song.id }, contentType = { _, _ -> "song" }) { index, song ->
                            SongRow(
                                song = song,
                                subtitle = subtitleOf(song),
                                isCurrent = song.id == nowPlaying.songId,
                                showDivider = index < songs.lastIndex,
                                selected = selection?.let { song.id in it },
                                onClick = { onRowClick(index, song) },
                                onLongClick = { onRowLongClick(song) },
                            )
                        }
                    }
                }
            }
        }
    }

    SongActionsSheets(actions)
}
