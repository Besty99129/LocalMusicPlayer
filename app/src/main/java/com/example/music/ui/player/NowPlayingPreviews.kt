package com.example.music.ui.player

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.music.core.model.PlaybackState
import com.example.music.core.model.Song
import com.example.music.core.prefs.AccentColor
import com.example.music.lyrics.LyricLine
import com.example.music.lyrics.Lyrics
import com.example.music.ui.theme.MusicTheme

/**
 * 播放页的多尺寸预览：在 Android Studio 里一次看完常见屏幕和大字体下的效果。
 * 同样的尺寸也在 NowPlayingScreenshotTest 里出截图。
 */
@Preview(name = "360×640（16:9）", device = "spec:width=360dp,height=640dp,dpi=480")
@Preview(name = "393×873（20:9）", device = "spec:width=393dp,height=873dp,dpi=440")
@Preview(name = "411×914（Pixel）", device = "spec:width=411dp,height=914dp,dpi=420")
@Preview(name = "横屏 873×393", device = "spec:width=873dp,height=393dp,dpi=440")
@Preview(name = "字体 1.3 倍", device = "spec:width=393dp,height=873dp,dpi=440", fontScale = 1.3f)
@Preview(name = "字体 2 倍", device = "spec:width=393dp,height=873dp,dpi=440", fontScale = 2f)
private annotation class PlayerSizePreviews

@PlayerSizePreviews
@Composable
private fun NowPlayingLightPreview() = PlayerPreview(dark = false)

@PlayerSizePreviews
@Composable
private fun NowPlayingDarkPreview() = PlayerPreview(dark = true)

@Preview(name = "歌词页", device = "spec:width=393dp,height=873dp,dpi=440")
@Composable
private fun LyricsPagePreview() = PlayerPreview(dark = true, page = 1)

@Composable
private fun PlayerPreview(dark: Boolean, page: Int = 0) {
    MusicTheme(darkTheme = dark, accent = AccentColor.PINK) {
        NowPlayingContent(
            state = PreviewState,
            lyricsState = LyricsUiState.Ready(PreviewLyrics),
            actions = NowPlayingActions(),
            onDismiss = {},
            initialPage = page,
            previewInsets = PaddingValues(top = 36.dp, bottom = 16.dp),
        )
    }
}

private val PreviewSong = Song(
    id = 1,
    uri = "content://media/external/audio/media/1",
    title = "到此为止",
    artist = "徐佳莹",
    album = "心里学",
    albumId = 1,
    durationMs = 220_000,
    folderPath = "/storage/emulated/0/Music",
    folderName = "Music",
    fileName = "徐佳莹 - 到此为止.flac",
    mimeType = "audio/flac",
    size = 30_000_000,
    dateAdded = 0,
    titleSortKey = "daociweizhi",
    artistSortKey = "xujiaying",
    folderSortKey = "music",
)

private val PreviewState = PlaybackState(
    current = PreviewSong,
    isPlaying = true,
    positionMs = 64_000,
    durationMs = 220_000,
    queue = listOf(PreviewSong),
    index = 0,
)

private val PreviewLyrics = Lyrics(
    synced = true,
    lines = listOf("作词：葛大为", "作曲：徐佳莹", "自甘堕落再一次", "把推理发挥极致", "我们经得起几次诚实", "到此为止")
        .mapIndexed { index, text -> LyricLine(index * 12_000L, text) },
)
