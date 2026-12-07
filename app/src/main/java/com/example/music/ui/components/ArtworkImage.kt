package com.example.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.music.core.model.Artwork
import com.example.music.ui.theme.AppTheme

/**
 * 封面：先画按歌曲生成的颜色渐变和首字，加载成功后盖上真实封面。
 * 没有内嵌封面的接歌（例如未写标签的 FLAC）也不会再出现一块灰色音符。
 */
@Composable
fun ArtworkImage(
    artwork: Artwork?,
    shape: Shape,
    modifier: Modifier = Modifier,
    placeholderIconColor: Color = AppTheme.colors.tertiaryLabel,
    placeholderText: String? = null,
) {
    val colors = AppTheme.colors
    val letter = placeholderText?.trim()?.firstOrNull()?.toString()
    val seed = artwork?.songId?.toInt() ?: placeholderText?.hashCode() ?: 0
    val brush = placeholderBrush(seed, colors.isDark)

    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(brush),
        contentAlignment = Alignment.Center,
    ) {
        if (letter != null) {
            val size = maxWidth * 0.36f
            Text(
                text = letter,
                color = if (colors.isDark) Color.White.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.26f),
                fontSize = with(LocalDensity.current) { size.toSp() },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = placeholderIconColor,
                modifier = Modifier.fillMaxSize(0.45f),
            )
        }
        if (artwork != null) {
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/** 由歌曲/歌单名生成一组低饱和度的渐变色，作为没有封面时的占位图。 */
private fun placeholderBrush(seed: Int, dark: Boolean): Brush {
    val hue = ((seed * 31) and 0x7fffffff) % 360
    val start = Color.hsv(
        hue.toFloat(),
        if (dark) 0.34f else 0.26f,
        if (dark) 0.34f else 0.92f,
    )
    val end = Color.hsv(
        ((hue + 32) % 360).toFloat(),
        if (dark) 0.42f else 0.34f,
        if (dark) 0.22f else 0.78f,
    )
    return Brush.linearGradient(listOf(start, end))
}
