package com.example.music.ui.folders

import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.R
import com.example.music.core.model.Folder
import com.example.music.ui.common.SongListScreen
import com.example.music.ui.components.Chevron
import com.example.music.ui.components.EmptyState
import com.example.music.ui.components.LargeTitleScreen
import com.example.music.ui.components.ListRow
import com.example.music.ui.components.NavIconButton
import com.example.music.ui.theme.AppTheme

@Composable
fun FoldersScreen(
    onBack: () -> Unit,
    onOpenFolder: (Folder) -> Unit,
    viewModel: FoldersViewModel = hiltViewModel(),
) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()

    LargeTitleScreen(
        title = stringResource(R.string.category_folders),
        onBack = onBack,
        backLabel = stringResource(R.string.library_title),
    ) {
        val list = folders ?: return@LargeTitleScreen
        if (list.isEmpty()) {
            item { EmptyState(icon = Icons.Rounded.FolderOff, title = stringResource(R.string.empty_list)) }
            return@LargeTitleScreen
        }
        itemsIndexed(list, key = { _, folder -> folder.path }) { index, folder ->
            FolderRow(folder, showDivider = index < list.lastIndex, onClick = { onOpenFolder(folder) })
        }
    }
}

/** 文件夹行：图标 + 名称 + 路径 + 歌曲数。文件夹列表和搜索结果共用。 */
@Composable
fun FolderRow(folder: Folder, showDivider: Boolean, onClick: () -> Unit) {
    ListRow(
        title = folder.name,
        subtitle = displayPath(folder.path, stringResource(R.string.internal_storage)),
        onClick = onClick,
        leading = { FolderIcon() },
        trailing = {
            Text(
                text = pluralStringResource(R.plurals.song_count, folder.songCount, folder.songCount),
                style = AppTheme.typography.subhead,
                color = AppTheme.colors.secondaryLabel,
            )
            Chevron()
        },
        showDivider = showDivider,
        minHeight = 64.dp,
    )
}

@Composable
private fun FolderIcon() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AppTheme.colors.accent.copy(alpha = 0.12f)),
    ) {
        Icon(Icons.Rounded.Folder, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(28.dp))
    }
}

/** /storage/emulated/0/Music/周杰伦 → 内部存储/Music/周杰伦 */
private fun displayPath(path: String, internalStorageLabel: String): String {
    // SAF 文档的 folderPath 形如 "41217664-...:123/sub"：只显示卷内相对路径
    if (!path.startsWith("/") && ':' in path) {
        val relative = path.substringAfter(':').trimStart('/')
        return relative.ifEmpty { path }
    }
    @Suppress("DEPRECATION")
    val root = Environment.getExternalStorageDirectory().absolutePath
    return if (path.startsWith(root)) internalStorageLabel + path.removePrefix(root) else path
}

@Composable
fun FolderDetailScreen(
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.category_folders),
    viewModel: FolderDetailViewModel = hiltViewModel(),
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()

    // 提到这里持有，是为了在顶栏放一个「批量操作」按钮直接进入多选模式
    // （不进去之前，长按歌曲菜单里的"多选"仍然可用）
    val selection = rememberSaveable { mutableStateOf<Set<Long>?>(null) }
    val selecting = selection.value != null

    SongListScreen(
        title = viewModel.folderName,
        songs = songs,
        onPlay = viewModel::play,
        onShuffle = viewModel::shuffle,
        onBack = onBack,
        backLabel = backLabel,
        selectionState = selection,
        navActions = {
            if (!selecting && !songs.isNullOrEmpty()) {
                NavIconButton(
                    icon = Icons.Rounded.Checklist,
                    contentDescription = stringResource(R.string.folder_batch_select),
                    onClick = { selection.value = emptySet() },
                )
            }
        },
    )
}
