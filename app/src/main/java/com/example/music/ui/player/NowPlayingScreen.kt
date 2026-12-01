package com.example.music.ui.player

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.music.R
import com.example.music.core.model.Artwork
import com.example.music.core.model.PlaybackState
import com.example.music.core.model.RepeatMode
import com.example.music.ui.components.ArtworkImage
import com.example.music.ui.components.bounceClick
import com.example.music.ui.theme.AppTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 全屏播放页的弹出/收起容器：从底部滑出，下拉或按返回键收起。 */
@Composable
fun NowPlayingSheet(
    visible: Boolean,
    state: PlaybackState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(spring(dampingRatio = 0.9f, stiffness = 380f)) { it },
        exit = slideOutVertically(tween(300)) { it },
    ) {
        NowPlayingScreen(state = state, viewModel = viewModel, onDismiss = onDismiss)
    }
}

@Composable
private fun NowPlayingScreen(
    state: PlaybackState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val song = state.current ?: return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragOffset = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 140.dp.toPx() }

    BackHandler(onBack = onDismiss)
    LightSystemBarIcons()

    val cornerRadius by animateDpAsState(if (dragOffset.value > 0f) 28.dp else 0.dp, label = "sheetCorner")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffset.value.roundToInt()) }
            .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (dragOffset.value > dismissThresholdPx) onDismiss() else dragOffset.animateTo(0f, spring())
                        }
                    },
                    onDragCancel = { scope.launch { dragOffset.animateTo(0f, spring()) } },
                ) { change, dragAmount ->
                    change.consume()
                    scope.launch { dragOffset.snapTo((dragOffset.value + dragAmount).coerceAtLeast(0f)) }
                }
            },
    ) {
        BlurredArtworkBackground(song.artwork)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
        ) {
            Grabber(onClick = onDismiss)
            Spacer(Modifier.weight(1f))
            BreathingArtwork(artwork = song.artwork, isPlaying = state.isPlaying)
            Spacer(Modifier.weight(1f))

            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = song.title,
                    style = AppTheme.typography.title3,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = AppTheme.typography.title3.copy(fontWeight = AppTheme.typography.body.fontWeight),
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(20.dp))
            ProgressSlider(
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                onSeek = viewModel::seekTo,
            )

            Spacer(Modifier.weight(0.6f))
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ControlButton(Icons.Rounded.FastRewind, stringResource(R.string.action_previous), 46.dp, viewModel::previous)
                ControlButton(
                    icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    description = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                    size = 64.dp,
                    onClick = viewModel::togglePlayPause,
                )
                ControlButton(Icons.Rounded.FastForward, stringResource(R.string.action_next), 46.dp, viewModel::next)
            }
            Spacer(Modifier.weight(0.6f))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
            ) {
                ModeToggle(
                    icon = Icons.Rounded.Shuffle,
                    description = stringResource(R.string.action_shuffle),
                    active = state.shuffle,
                    onClick = viewModel::toggleShuffle,
                )
                ModeToggle(
                    icon = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    description = stringResource(R.string.action_repeat),
                    active = state.repeatMode != RepeatMode.OFF,
                    onClick = viewModel::cycleRepeatMode,
                )
            }
        }
    }
}

/** 背景：当前封面放大后重度模糊再压暗，形成随歌曲变化的流动色彩（需要 Android 12+）。 */
@Composable
private fun BlurredArtworkBackground(artwork: Artwork) {
    val context = LocalContext.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF2A2A2E)),
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val request = remember(artwork) {
                ImageRequest.Builder(context).data(artwork).size(160).crossfade(600).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.6f
                        scaleY = 1.6f
                    }
                    .blur(80.dp, BlurredEdgeTreatment.Unbounded),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.5f)))),
        )
    }
}

/** 封面：播放时放大并加深阴影，暂停时缩小（iOS 音乐的标志性动效）。 */
@Composable
private fun BreathingArtwork(artwork: Artwork, isPlaying: Boolean) {
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.78f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow),
        label = "artworkScale",
    )
    val shape = RoundedCornerShape(12.dp)
    ArtworkImage(
        artwork = artwork,
        shape = shape,
        placeholderIconColor = Color.White.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(if (isPlaying) 32.dp else 12.dp, shape, ambientColor = Color.Black, spotColor = Color.Black),
    )
}

@Composable
private fun Grabber(onClick: () -> Unit) {
    Box(
        Modifier
            .padding(top = 10.dp, bottom = 4.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(8.dp),
    ) {
        Box(
            Modifier
                .size(width = 38.dp, height = 5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun ControlButton(icon: ImageVector, description: String, size: Dp, onClick: () -> Unit) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = Color.White,
        modifier = Modifier
            .bounceClick(pressedScale = 0.8f, onClick = onClick)
            .padding(8.dp)
            .size(size),
    )
}

@Composable
private fun ModeToggle(icon: ImageVector, description: String, active: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .bounceClick(onClick = onClick)
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color.White.copy(alpha = 0.25f) else Color.Transparent),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) Color.White else Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 播放页背景是深色的：显示期间把状态栏、导航栏图标改成白色，关闭后恢复。 */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = controller?.isAppearanceLightStatusBars
        val prevNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null && prevStatus != null && prevNav != null) {
                controller.isAppearanceLightStatusBars = prevStatus
                controller.isAppearanceLightNavigationBars = prevNav
            }
        }
    }
}
