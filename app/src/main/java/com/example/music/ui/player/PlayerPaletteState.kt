package com.example.music.ui.player

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.music.core.model.Song
import com.example.music.ui.theme.AppTheme
import com.example.music.ui.theme.LocalAppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 播放页配色的状态。
 *
 * - [target]：当前歌曲的配色，切歌后只变一次。在组合阶段读它（文字颜色、播放列表抽屉等）。
 * - [current]：过渡中的配色，切歌时 600ms 内从上一首渐变过来。动画期间每帧都在变，
 *   只在绘制阶段（drawBehind 等）或很小的范围里读它，避免整个播放页逐帧重组。
 */
@Stable
class PlayerPaletteState internal constructor(initial: PlayerPalette, resolved: Boolean) {
    var target by mutableStateOf(initial)
        private set
    private var from by mutableStateOf(initial)
    private val progress = Animatable(1f)

    /** 已经拿到过真正的封面配色：之后再变（切歌、切主题）才播渐变动画 */
    internal var resolved = resolved
        private set

    val current: PlayerPalette
        get() {
            val fraction = progress.value
            return if (fraction >= 1f) target else lerpPalette(from, target, fraction)
        }

    internal suspend fun update(palette: PlayerPalette) {
        val animate = resolved
        resolved = true
        if (palette == target && progress.value >= 1f) return
        val now = current
        progress.snapTo(if (animate) 0f else 1f)
        from = now
        target = palette
        if (animate) progress.animateTo(1f, tween(PaletteTransitionMs, easing = FastOutSlowInEasing))
    }
}

/**
 * 按当前歌曲的封面取色。结果按封面缓存，再次打开同一首歌时第一帧就是对的颜色；
 * 第一次取色在播放页淡入期间完成，直接生效，不播渐变。
 */
@Composable
fun rememberPlayerPalette(song: Song): PlayerPaletteState {
    val context = LocalContext.current
    val dark = AppTheme.colors.isDark
    val fallbackAccent = AppTheme.colors.accent
    val artwork = song.artwork
    val state = remember {
        val cached = CoverSeedsCache[artwork]
        PlayerPaletteState(playerPaletteOf(cached?.seeds, fallbackAccent, dark), resolved = cached != null)
    }
    LaunchedEffect(artwork, dark, fallbackAccent) {
        val cached = CoverSeedsCache[artwork]
        val seeds = if (cached != null) {
            cached.seeds
        } else {
            loadCoverSeeds(context, artwork).also { CoverSeedsCache[artwork] = it }
        }
        state.update(playerPaletteOf(seeds, fallbackAccent, dark))
    }
    return state
}

/**
 * 把播放页里的 [AppTheme.colors] 换成封面配色（用目标值，切歌后只重组一次）。
 * 播放列表抽屉、歌词等直接读主题色的组件也就跟着变了。
 */
@Composable
fun PlayerColors(palette: PlayerPaletteState, content: @Composable () -> Unit) {
    val base = AppTheme.colors
    val target = palette.target
    val colors = remember(base, target) {
        base.copy(
            accent = target.accent,
            card = target.sheet,
            label = target.label,
            secondaryLabel = target.secondaryLabel,
            tertiaryLabel = target.tertiaryLabel,
        )
    }
    CompositionLocalProvider(
        LocalAppColors provides colors,
        LocalContentColor provides colors.label,
        content = content,
    )
}

/**
 * 强调色跟着背景一起渐变。只包住用到强调色的一小块（进度条、播放控制），
 * 过渡期间只有这一小块逐帧重组。
 */
@Composable
fun AnimatedAccent(palette: PlayerPaletteState, content: @Composable () -> Unit) {
    val accent = palette.current.accent
    CompositionLocalProvider(LocalAppColors provides AppTheme.colors.copy(accent = accent), content = content)
}

/** 让 Coil 加载一张 64px 的缩略图，用 androidx.palette 取出面积最大和最鲜艳的颜色 */
private suspend fun loadCoverSeeds(context: Context, artwork: Any): CoverSeeds? {
    val request = ImageRequest.Builder(context)
        .data(artwork)
        .size(CoverSampleSize)
        .allowHardware(false)
        .build()
    val drawable = (runCatching { context.imageLoader.execute(request) }.getOrNull() as? SuccessResult)?.drawable
        ?: return null
    return withContext(Dispatchers.Default) {
        runCatching {
            // 不过滤黑白：黑底或白底的封面，背景就应该是中性色
            val palette = Palette.from(drawable.toBitmap()).clearFilters().generate()
            val surface = palette.dominantSwatch?.rgb ?: return@runCatching null
            val accent = listOfNotNull(palette.vibrantSwatch, palette.lightVibrantSwatch, palette.darkVibrantSwatch)
                .ifEmpty { palette.swatches }
                .maxByOrNull { ColorMath.chroma(it.rgb) }
                ?.rgb
            CoverSeeds(surface = surface, accent = accent)
        }.getOrNull()
    }
}

/** 封面种子色的缓存，按封面最多存 [MaxCachedCovers] 张。只在主线程读写。 */
private object CoverSeedsCache {
    /** 包一层，这样"取色失败 / 没有封面"（seeds 为 null）也能缓存下来，不会反复加载 */
    class Entry(val seeds: CoverSeeds?)

    private val entries = object : LinkedHashMap<Any, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, Entry>?) = size > MaxCachedCovers
    }

    operator fun get(artwork: Any): Entry? = entries[artwork]

    operator fun set(artwork: Any, seeds: CoverSeeds?) {
        entries[artwork] = Entry(seeds)
    }
}

private const val PaletteTransitionMs = 600
private const val CoverSampleSize = 64
private const val MaxCachedCovers = 64
