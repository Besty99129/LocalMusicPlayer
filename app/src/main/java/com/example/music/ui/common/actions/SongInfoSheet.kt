package com.example.music.ui.common.actions

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.music.R
import com.example.music.core.model.Song
import com.example.music.core.util.formatDuration
import com.example.music.ui.components.ActionSheet
import com.example.music.ui.components.bottomDivider
import com.example.music.ui.theme.AppTheme
import java.text.DateFormat
import java.util.Date

/** 歌曲信息：格式、大小、时长、位置等 */
@Composable
internal fun SongInfoSheet(song: Song, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val rows = listOf(
        R.string.info_title to song.title,
        R.string.info_artist to song.artist,
        R.string.info_album to song.album,
        R.string.info_duration to formatDuration(song.durationMs),
        R.string.info_format to formatName(song),
        R.string.info_size to Formatter.formatFileSize(context, song.size),
        R.string.info_date_added to DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(song.dateAdded * 1000)),
        R.string.info_location to "${displayFolder(song.folderPath)}/${song.fileName}",
    )
    ActionSheet(onDismiss = onDismiss, header = { SongSheetHeader(song) }) {
        Column(Modifier.padding(top = 4.dp)) {
            rows.forEachIndexed { index, (label, value) ->
                InfoRow(stringResource(label), value, showDivider = index < rows.lastIndex)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, showDivider: Boolean) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .bottomDivider(showDivider, startIndent = 0.dp)
            .padding(vertical = 12.dp),
    ) {
        Text(label, style = AppTheme.typography.body, color = colors.secondaryLabel, modifier = Modifier.width(88.dp))
        Text(value, style = AppTheme.typography.body, color = colors.label, modifier = Modifier.weight(1f))
    }
}

/** SAF 文档的 folderPath 形如 "41217664-...:123/sub"：只显示卷内相对路径 */
private fun displayFolder(path: String): String {
    if (!path.startsWith("/") && ':' in path) return path.substringAfter(':').trimStart('/').ifEmpty { path }
    return path
}

/** audio/mpeg → MP3 等；识别不了就用文件扩展名 */
private fun formatName(song: Song): String {
    val byMime = when (song.mimeType.lowercase()) {
        "audio/mpeg", "audio/mp3" -> "MP3"
        "audio/mp4", "audio/x-m4a", "audio/m4a", "audio/aac", "audio/mp4a-latm" -> "AAC"
        "audio/flac", "audio/x-flac" -> "FLAC"
        "audio/wav", "audio/x-wav", "audio/wave" -> "WAV"
        "audio/ogg", "application/ogg" -> "OGG"
        "audio/opus" -> "Opus"
        else -> null
    }
    return byMime ?: song.fileName.substringAfterLast('.', "").uppercase().ifEmpty { song.mimeType }
}
