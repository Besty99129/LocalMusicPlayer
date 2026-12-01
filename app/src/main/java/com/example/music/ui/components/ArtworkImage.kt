package com.example.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.music.core.model.Artwork
import com.example.music.ui.theme.AppTheme

/** 封面：先画灰色渐变和音符占位，加载成功后盖上真实封面。 */
@Composable
fun ArtworkImage(
    artwork: Artwork?,
    shape: Shape,
    modifier: Modifier = Modifier,
    placeholderIconColor: Color = AppTheme.colors.tertiaryLabel,
) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(colors.artworkPlaceholder)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = placeholderIconColor,
            modifier = Modifier.fillMaxSize(0.45f),
        )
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
