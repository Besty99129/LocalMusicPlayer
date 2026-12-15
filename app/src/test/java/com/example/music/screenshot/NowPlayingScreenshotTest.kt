package com.example.music.screenshot

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import com.example.music.core.model.Artwork
import com.example.music.core.model.PlaybackState
import com.example.music.core.model.Song
import com.example.music.core.prefs.AccentColor
import com.example.music.lyrics.LyricLine
import com.example.music.lyrics.Lyrics
import com.example.music.ui.player.LyricsUiState
import com.example.music.ui.player.NowPlayingActions
import com.example.music.ui.player.NowPlayingContent
import com.example.music.ui.theme.MusicTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 播放页多尺寸截图。平时的单元测试不跑它，只在执行 Roborazzi 任务时运行：
 *   scripts\build.ps1 recordRoborazziDebug   生成 / 更新 app/screenshots/ 下的基准图
 *   scripts\build.ps1 verifyRoborazziDebug   和基准图对比，有差异就失败
 *
 * 封面是代码画的渐变色块；状态栏、导航栏的高度用 previewInsets 模拟。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class NowPlayingScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun fakeCovers() {
        val context = compose.activity
        Coil.setImageLoader(
            ImageLoader.Builder(context)
                .components { add(CoverInterceptor(COVERS)) }
                .interceptorDispatcher(Dispatchers.Main.immediate)
                .dispatcher(Dispatchers.Main.immediate)
                .build(),
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun phone_360x640_light() = capture("360x640_light", WARM, dark = false, insets = bars(top = 24))

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun phone_360x640_dark() = capture("360x640_dark", WARM, dark = true, insets = bars(top = 24))

    @Test
    @Config(qualifiers = "w393dp-h873dp-port-440dpi")
    fun phone_393x873_light() = capture("393x873_light", BLUE, dark = false, insets = bars(top = 36, bottom = 16))

    @Test
    @Config(qualifiers = "w393dp-h873dp-port-440dpi")
    fun phone_393x873_dark() = capture("393x873_dark", BLUE, dark = true, insets = bars(top = 36, bottom = 16))

    @Test
    @Config(qualifiers = "w411dp-h914dp-port-420dpi")
    fun pixel_411x914_dark() = capture("411x914_dark", GREEN, dark = true, insets = bars(top = 48, bottom = 24))

    @Test
    @Config(qualifiers = "w873dp-h393dp-land-440dpi")
    fun landscape_873x393_dark() = capture("873x393_landscape_dark", WARM, dark = true, insets = bars(top = 24))

    @Test
    @Config(qualifiers = "w393dp-h873dp-port-440dpi")
    fun font_1_3x_light() = capture("393x873_font1.3_light", NO_COVER, dark = false, fontScale = 1.3f, insets = bars(top = 36, bottom = 16))

    @Test
    @Config(qualifiers = "w393dp-h873dp-port-440dpi")
    fun font_2x_dark() = capture("393x873_font2.0_dark", BLUE, dark = true, fontScale = 2f, insets = bars(top = 36, bottom = 16))

    @Test
    @Config(qualifiers = "w393dp-h873dp-port-440dpi")
    fun lyrics_393x873_dark() = capture("393x873_lyrics_dark", WARM, dark = true, page = 1, insets = bars(top = 36, bottom = 16))

    private fun capture(
        name: String,
        song: Song,
        dark: Boolean,
        fontScale: Float = 1f,
        page: Int = 0,
        insets: PaddingValues,
    ) {
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                MusicTheme(darkTheme = dark, accent = AccentColor.PINK) {
                    NowPlayingContent(
                        state = stateOf(song),
                        lyricsState = LyricsUiState.Ready(SAMPLE_LYRICS),
                        actions = NowPlayingActions(),
                        onDismiss = {},
                        initialPage = page,
                        previewInsets = insets,
                    )
                }
            }
        }
        // 取色在后台线程算，等它回到主线程、颜色动画走完再截
        repeat(3) {
            compose.waitForIdle()
            Thread.sleep(200)
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "screenshots/now_playing_$name.png",
            roborazziOptions = RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = 0.5)),
        )
    }

    private fun bars(top: Int, bottom: Int = 0) = PaddingValues(top = top.dp, bottom = bottom.dp)

    private fun stateOf(song: Song) = PlaybackState(
        current = song,
        isPlaying = true,
        positionMs = 64_000,
        durationMs = 220_000,
        queue = listOf(WARM, BLUE, GREEN, NO_COVER),
        index = listOf(WARM, BLUE, GREEN, NO_COVER).indexOf(song),
    )

    /** 所有封面请求都在这里直接返回色块；没有色块的歌曲返回失败，界面显示占位图 */
    private class CoverInterceptor(private val covers: Map<Long, Bitmap>) : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
            val request = chain.request
            val bitmap = (request.data as? Artwork)?.let { covers[it.songId] }
                ?: return ErrorResult(null, request, IllegalStateException("no cover"))
            return SuccessResult(
                drawable = BitmapDrawable(request.context.resources, bitmap),
                request = request,
                dataSource = DataSource.MEMORY,
            )
        }
    }

    private companion object {
        val WARM = song(1, "到此为止", "徐佳莹")
        val BLUE = song(2, "晴天（Live 版）", "周杰伦")
        val GREEN = song(3, "Old Town Road (Remix) feat. Billy Ray Cyrus", "Lil Nas X")
        val NO_COVER = song(4, "夜曲", "周杰伦")

        val COVERS: Map<Long, Bitmap> by lazy {
            mapOf(
                WARM.id to cover(0xFFFFB74D.toInt(), 0xFFD84315.toInt(), 0xFF4E1A0B.toInt()),
                BLUE.id to cover(0xFF4FC3F7.toInt(), 0xFF1565C0.toInt(), 0xFF0B1E3F.toInt()),
                GREEN.id to cover(0xFFD4E157.toInt(), 0xFF2E7D32.toInt(), 0xFF0F2E12.toInt()),
            )
        }

        val SAMPLE_LYRICS = Lyrics(
            synced = true,
            lines = listOf(
                "作词：葛大为", "作曲：徐佳莹", "自甘堕落再一次", "把推理发挥极致",
                "我们经得起几次诚实", "到此为止", "不再追问谁对谁错", "Let it go, let it be",
                "让回忆停在最美的时候", "到此为止",
            ).mapIndexed { index, text -> LyricLine(index * 12_000L, text) },
        )

        fun song(id: Long, title: String, artist: String) = Song(
            id = id,
            uri = "content://media/external/audio/media/$id",
            title = title,
            artist = artist,
            album = "示例专辑",
            albumId = id,
            durationMs = 220_000,
            folderPath = "/storage/emulated/0/Music",
            folderName = "Music",
            fileName = "$artist - $title.flac",
            mimeType = "audio/flac",
            size = 30_000_000,
            dateAdded = 0,
            titleSortKey = title,
            artistSortKey = artist,
            folderSortKey = "music",
        )

        fun cover(vararg colors: Int): Bitmap {
            val size = 256f
            val bitmap = Bitmap.createBitmap(size.toInt(), size.toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 0f, size, size, colors, null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, size, size, paint)
            paint.shader = RadialGradient(
                size * 0.7f, size * 0.3f, size * 0.35f,
                intArrayOf(0x66FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(size * 0.7f, size * 0.3f, size * 0.35f, paint)
            return bitmap
        }
    }
}
