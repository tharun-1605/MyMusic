package com.tharun.mymusic.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tharun.mymusic.core.theme.AccentCyan
import com.tharun.mymusic.core.theme.AccentGreen
import com.tharun.mymusic.core.theme.AccentPrimary
import com.tharun.mymusic.core.theme.AccentTertiary
import com.tharun.mymusic.core.theme.GlowGradient
import com.tharun.mymusic.core.theme.LiquidAmbientBackdropDark
import com.tharun.mymusic.core.theme.LiquidAmbientBackdropLight
import com.tharun.mymusic.core.theme.LocalIsDarkTheme
import com.tharun.mymusic.core.ui.AlbumArt
import com.tharun.mymusic.core.ui.EmptyStateView
import com.tharun.mymusic.core.ui.GlowingPlayButton
import com.tharun.mymusic.core.ui.liquidBounceClickable
import com.tharun.mymusic.core.ui.liquidGlass
import com.tharun.mymusic.core.util.TimeUtils
import com.tharun.mymusic.domain.model.AudioSourceProvider
import com.tharun.mymusic.domain.model.PlaybackState
import com.tharun.mymusic.domain.model.RepeatMode
import com.tharun.mymusic.domain.model.Song
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private data class NowPlayingStaticState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isShuffleEnabled: Boolean = false,
    val queueSize: Int = 0
)

private data class NowPlayingProgressState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    viewModel: PlayerViewModel,
    onBackClick: () -> Unit,
    onLyricsClick: (String) -> Unit,
    onEqualizerClick: () -> Unit,
    onQueueClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by remember(viewModel) {
        viewModel.playbackState
            .map {
                NowPlayingStaticState(
                    currentSong = it.currentSong,
                    isPlaying = it.isPlaying,
                    isBuffering = it.isBuffering,
                    repeatMode = it.repeatMode,
                    isShuffleEnabled = it.isShuffleEnabled,
                    queueSize = it.queue.size
                )
            }
            .distinctUntilChanged()
    }.collectAsState(
        initial = viewModel.playbackState.value.let {
            NowPlayingStaticState(
                currentSong = it.currentSong,
                isPlaying = it.isPlaying,
                isBuffering = it.isBuffering,
                repeatMode = it.repeatMode,
                isShuffleEnabled = it.isShuffleEnabled,
                queueSize = it.queue.size
            )
        }
    )
    val song = state.currentSong

    if (song == null) {
        Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.padding(16.dp).align(Alignment.TopStart)
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Close")
            }
            EmptyStateView(
                message = "No track currently playing",
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }

    val isDark = LocalIsDarkTheme.current
    val backdrop = if (isDark) LiquidAmbientBackdropDark else LiquidAmbientBackdropLight

    val artworkScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artwork_scale"
    )

    var seekFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(650)
            seekFeedback = null
        }
    }

    var verticalDragOffset by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = verticalDragOffset,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "drag_dismiss_y"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdrop)
    ) {
        Box(
            modifier = Modifier
                .size(340.dp)
                .align(Alignment.TopCenter)
                .background(GlowGradient)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = animatedDragY * 0.45f }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (verticalDragOffset > 140f) {
                                onBackClick()
                            }
                            verticalDragOffset = 0f
                        },
                        onDragCancel = { verticalDragOffset = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (dragAmount > 0f || verticalDragOffset > 0f) {
                                verticalDragOffset = (verticalDragOffset + dragAmount).coerceAtLeast(0f)
                            }
                        }
                    )
                }
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
        // Drag handle pill + Top Header
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .liquidGlass(shape = CircleShape)
                        .liquidBounceClickable(pressedScale = 0.9f, onClick = onBackClick)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Collapse",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(8.dp).size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "PLAYING FROM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Text(
                        text = song.album.ifEmpty { "MyMusic Library" },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .liquidGlass(shape = CircleShape)
                        .liquidBounceClickable(pressedScale = 0.9f, onClick = onEqualizerClick)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Equalizer",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(9.dp).size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Large Center Artwork with liquid glass rim, GPU scale, and double-tap ±10s seek
        Box(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = artworkScale
                    scaleY = artworkScale
                }
                .shadow(
                    elevation = if (state.isPlaying) 22.dp else 10.dp,
                    shape = RoundedCornerShape(18.dp),
                    spotColor = AccentPrimary.copy(alpha = 0.35f),
                    ambientColor = Color.Black
                )
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .pointerInput(song.id) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val currentPos = viewModel.playbackState.value.currentPositionMs
                            val maxDur = viewModel.playbackState.value.durationMs
                                .coerceAtLeast(song.durationMs)
                            if (offset.x < size.width / 2f) {
                                viewModel.seekTo((currentPos - 10_000L).coerceAtLeast(0L))
                                seekFeedback = "-10s"
                            } else {
                                val target = if (maxDur > 0L) {
                                    (currentPos + 10_000L).coerceAtMost(maxDur)
                                } else {
                                    currentPos + 10_000L
                                }
                                viewModel.seekTo(target)
                                seekFeedback = "+10s"
                            }
                        }
                    )
                }
        ) {
            AlbumArt(
                uri = song.artworkUri,
                modifier = Modifier.fillMaxSize(),
                size = 320.dp,
                shape = RoundedCornerShape(18.dp)
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = seekFeedback != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (seekFeedback == "-10s") Icons.Default.Replay10 else Icons.Default.Forward10,
                            contentDescription = seekFeedback,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = seekFeedback.orEmpty(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Title & Artist + Source Pill + Favorite Action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (sourceLabel, sourceColor) = when (song.provider) {
                        AudioSourceProvider.YOUTUBE_METADATA -> "YouTube" to AccentPrimary
                        AudioSourceProvider.LOCAL -> "Local" to AccentGreen
                        AudioSourceProvider.SAMPLE -> "Licensed" to AccentCyan
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = sourceColor.copy(alpha = 0.16f),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = sourceColor,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = { viewModel.toggleFavorite(song) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (song.isFavorite) AccentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Progress Slider & Timestamps (isolated so 500ms position ticks don't recompose artwork/shadows)
        NowPlayingProgressSection(
            playbackStateFlow = viewModel.playbackState,
            fallbackDurationMs = song.durationMs,
            onSeek = { viewModel.seekTo(it) }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Playback Controls Row (Spotify-style: White Play button + green active dots)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { viewModel.toggleShuffle() }) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.isShuffleEnabled) AccentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
                if (state.isShuffleEnabled) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(AccentPrimary)
                    )
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            IconButton(onClick = { viewModel.previous() }, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Previous",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(38.dp)
                )
            }

            GlowingPlayButton(
                isPlaying = state.isPlaying,
                onClick = { viewModel.togglePlayPause() },
                size = 68.dp,
                isBuffering = state.isBuffering,
                containerColor = MaterialTheme.colorScheme.onBackground,
                iconColor = MaterialTheme.colorScheme.background
            )

            IconButton(onClick = { viewModel.next() }, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(38.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { viewModel.toggleRepeat() }) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (state.repeatMode != RepeatMode.OFF) AccentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
                if (state.repeatMode != RepeatMode.OFF) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(AccentPrimary)
                    )
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Liquid Glass Lyrics Card + Queue Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1.35f)
                    .liquidGlass(shape = RoundedCornerShape(16.dp), isActive = true)
                    .liquidBounceClickable(pressedScale = 0.96f) {
                        onLyricsClick(song.id)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Subtitles,
                            contentDescription = "Lyrics",
                            tint = AccentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Lyrics",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Text(
                        text = "OPEN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = AccentPrimary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlass(shape = RoundedCornerShape(16.dp))
                    .liquidBounceClickable(pressedScale = 0.96f, onClick = onQueueClick)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.QueueMusic,
                        contentDescription = "Queue",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Queue (${state.queueSize})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun NowPlayingProgressSection(
    playbackStateFlow: StateFlow<PlaybackState>,
    fallbackDurationMs: Long,
    onSeek: (Long) -> Unit
) {
    val progress by remember(playbackStateFlow) {
        playbackStateFlow
            .map { NowPlayingProgressState(it.currentPositionMs, it.durationMs) }
            .distinctUntilChanged()
    }.collectAsState(
        initial = playbackStateFlow.value.let {
            NowPlayingProgressState(it.currentPositionMs, it.durationMs)
        }
    )

    var isUserSeeking by remember { mutableStateOf(false) }
    var seekPositionSlider by remember { mutableFloatStateOf(0f) }

    val currentPosition = if (isUserSeeking) seekPositionSlider.toLong() else progress.positionMs
    val totalDuration = progress.durationMs.coerceAtLeast(fallbackDurationMs)

    Column(modifier = Modifier.fillMaxWidth()) {
        val maxRange = (if (totalDuration > 0L) totalDuration.toFloat() else 1f).coerceAtLeast(1f)
        val sliderValue = currentPosition.toFloat().coerceIn(0f, maxRange)

        Slider(
            value = sliderValue,
            onValueChange = {
                isUserSeeking = true
                seekPositionSlider = it
            },
            onValueChangeFinished = {
                onSeek(seekPositionSlider.toLong())
                isUserSeeking = false
            },
            valueRange = 0f..maxRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.onBackground,
                activeTrackColor = MaterialTheme.colorScheme.onBackground,
                inactiveTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = TimeUtils.formatDurationMs(currentPosition),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Text(
                text = TimeUtils.formatDurationMs(totalDuration),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
