package com.tharun.mymusic.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tharun.mymusic.core.theme.AccentCyan
import com.tharun.mymusic.core.theme.AccentGreen
import com.tharun.mymusic.core.theme.AccentPrimary
import com.tharun.mymusic.core.theme.AccentSecondary
import com.tharun.mymusic.core.theme.LiquidGlassActiveBorder
import com.tharun.mymusic.core.theme.LiquidGlassActiveFill
import com.tharun.mymusic.core.theme.LiquidGlassBorderDark
import com.tharun.mymusic.core.theme.LiquidGlassBorderLight
import com.tharun.mymusic.core.theme.LiquidGlassChromeFillDark
import com.tharun.mymusic.core.theme.LiquidGlassChromeFillLight
import com.tharun.mymusic.core.theme.LiquidGlassFillDark
import com.tharun.mymusic.core.theme.LiquidGlassFillLight
import com.tharun.mymusic.core.theme.LocalIsDarkTheme
import com.tharun.mymusic.core.theme.PrimaryGradient
import com.tharun.mymusic.core.util.TimeUtils
import com.tharun.mymusic.domain.model.AudioSourceProvider
import com.tharun.mymusic.domain.model.Song

private val SongRowShape = RoundedCornerShape(14.dp)
private val MiniPlayerShape = RoundedCornerShape(20.dp)
private val MiniArtShape = RoundedCornerShape(10.dp)
private val BadgeShape = RoundedCornerShape(6.dp)
private val PlaceholderGradient = Brush.linearGradient(listOf(Color(0xFF232933), Color(0xFF14171D)))
private val YouTubeBadgeBg = Color(0xFFFF3B30).copy(alpha = 0.16f)
private val YouTubeBadgeText = Color(0xFFFF6961)
private val SampleBadgeBg = AccentCyan.copy(alpha = 0.16f)
private val LocalBadgeBg = AccentGreen.copy(alpha = 0.16f)

@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(16.dp),
    isActive: Boolean = false,
    isChrome: Boolean = false
): Modifier {
    val isDark = LocalIsDarkTheme.current
    val fillBrush = when {
        isActive -> LiquidGlassActiveFill
        isChrome && isDark -> LiquidGlassChromeFillDark
        isChrome && !isDark -> LiquidGlassChromeFillLight
        isDark -> LiquidGlassFillDark
        else -> LiquidGlassFillLight
    }
    val borderBrush = when {
        isActive -> LiquidGlassActiveBorder
        isDark -> LiquidGlassBorderDark
        else -> LiquidGlassBorderLight
    }
    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(1.dp, borderBrush, shape)
}

fun Modifier.liquidBounceClickable(
    pressedScale: Float = 0.965f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquid_bounce_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
fun AlbumArt(
    uri: String?,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    shape: RoundedCornerShape = SongRowShape
) {
    val context = LocalContext.current
    val targetPx = with(LocalDensity.current) { size.roundToPx() }.coerceAtLeast(64)
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(surfaceColor),
        contentAlignment = Alignment.Center
    ) {
        if (!uri.isNullOrBlank()) {
            val request = remember(uri, targetPx, context) {
                ImageRequest.Builder(context)
                    .data(uri)
                    .size(targetPx)
                    .crossfade(120)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = "Album Artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlaceholderGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = AccentPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(size * 0.45f)
                )
            }
        }
    }
}

@Composable
fun AnimatedPlayingBars(
    modifier: Modifier = Modifier,
    barColor: Color = AccentPrimary,
    isAnimating: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "playing_bars")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = AnimRepeatMode.Reverse
        ),
        label = "bar1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(320, easing = FastOutSlowInEasing),
            repeatMode = AnimRepeatMode.Reverse
        ),
        label = "bar2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(490, easing = FastOutSlowInEasing),
            repeatMode = AnimRepeatMode.Reverse
        ),
        label = "bar3"
    )

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 0..2) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleY = if (!isAnimating) {
                            when (i) {
                                0 -> 0.4f
                                1 -> 0.7f
                                else -> 0.5f
                            }
                        } else {
                            when (i) {
                                0 -> bar1
                                1 -> bar2
                                else -> bar3
                            }
                        }
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
fun SongItemRow(
    song: Song,
    isPlaying: Boolean,
    onSongClick: () -> Unit,
    onFavoriteToggle: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val heartScale by animateFloatAsState(
        targetValue = if (song.isFavorite) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "heart_scale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isPlaying) {
                    Modifier.liquidGlass(shape = SongRowShape, isActive = true)
                } else {
                    Modifier.clip(SongRowShape)
                }
            )
            .liquidBounceClickable(pressedScale = 0.98f, onClick = onSongClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            AlbumArt(uri = song.artworkUri, size = 48.dp, shape = RoundedCornerShape(10.dp))
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedPlayingBars(barColor = AccentPrimary, isAnimating = true)
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isPlaying) AccentPrimary else MaterialTheme.colorScheme.onBackground
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (song.provider) {
                    AudioSourceProvider.YOUTUBE_METADATA -> {
                        ProviderBadge(
                            text = "YouTube",
                            textColor = YouTubeBadgeText,
                            backgroundColor = YouTubeBadgeBg
                        )
                    }
                    AudioSourceProvider.SAMPLE -> {
                        ProviderBadge(
                            text = "Licensed",
                            textColor = AccentCyan,
                            backgroundColor = SampleBadgeBg
                        )
                    }
                    AudioSourceProvider.LOCAL -> {
                        ProviderBadge(
                            text = "Local",
                            textColor = AccentGreen,
                            backgroundColor = LocalBadgeBg
                        )
                    }
                }

                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (song.durationMs > 0) {
                    Text(
                        text = " • ${TimeUtils.formatDurationMs(song.durationMs)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }

        if (onFavoriteToggle != null) {
            IconButton(
                onClick = onFavoriteToggle,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (song.isFavorite) AccentPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = heartScale
                            scaleY = heartScale
                        }
                )
            }
        }
    }
}

@Composable
private fun ProviderBadge(
    text: String,
    textColor: Color,
    backgroundColor: Color
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp
        ),
        modifier = Modifier
            .padding(end = 6.dp)
            .background(backgroundColor, BadgeShape)
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    )
}

@Composable
fun GlowingPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    isBuffering: Boolean = false,
    containerColor: Color? = null,
    iconColor: Color = Color.Black
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.91f
            isPlaying -> 1.03f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "play_btn_scale"
    )
    val bgModifier = if (containerColor != null) {
        Modifier.background(containerColor)
    } else {
        Modifier.background(PrimaryGradient)
    }
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isPlaying) 16.dp else 10.dp,
                shape = CircleShape,
                spotColor = containerColor ?: AccentPrimary,
                ambientColor = containerColor ?: AccentPrimary
            )
            .clip(CircleShape)
            .then(bgModifier)
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isBuffering) {
            CircularProgressIndicator(
                color = iconColor.copy(alpha = 0.85f),
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(size * 0.78f)
            )
        }
        AnimatedContent(
            targetState = isPlaying,
            transitionSpec = {
                (scaleIn(tween(140)) + fadeIn(tween(140))) togetherWith
                    (scaleOut(tween(110)) + fadeOut(tween(110)))
            },
            label = "play_pause_icon"
        ) { playing ->
            Icon(
                imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                tint = iconColor,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun MiniPlayer(
    song: Song?,
    isPlaying: Boolean,
    progressContent: @Composable () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBuffering: Boolean = false,
    onPreviousClick: (() -> Unit)? = null
) {
    if (song == null) return

    var rawDragX by remember(song.id) { mutableFloatStateOf(0f) }
    val smoothDragX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "mini_drag_x"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .graphicsLayer { translationX = smoothDragX }
            .shadow(
                elevation = 14.dp,
                shape = MiniPlayerShape,
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .liquidGlass(shape = MiniPlayerShape, isChrome = true)
            .pointerInput(song.id, onPreviousClick) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            rawDragX < -90f -> onNextClick()
                            rawDragX > 90f -> onPreviousClick?.invoke()
                        }
                        rawDragX = 0f
                    },
                    onDragCancel = { rawDragX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        rawDragX = (rawDragX + dragAmount).coerceIn(-160f, 160f)
                    }
                )
            }
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    AlbumArt(uri = song.artworkUri, size = 42.dp, shape = MiniArtShape)
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(MiniArtShape)
                                .background(Color.Black.copy(alpha = 0.38f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedPlayingBars(barColor = AccentPrimary, isAnimating = true)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(contentAlignment = Alignment.Center) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = AccentPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    IconButton(onClick = onPlayPauseClick, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                IconButton(onClick = onNextClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                progressContent()
            }
        }
    }
}

@Composable
fun MiniPlayerProgressBar(
    progressMs: Long,
    durationMs: Long
) {
    val targetFraction = if (durationMs > 0) {
        (progressMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val progressFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 220),
        label = "mini_progress"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = progressFraction
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(
                    Brush.horizontalGradient(listOf(AccentPrimary, AccentCyan))
                )
        )
    }
}

@Composable
fun CompliantYouTubeDialog(
    song: Song,
    onDismiss: () -> Unit,
    onOpenOfficialApp: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "YouTube Music Discovery",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column {
                Text(
                    text = "“${song.title}” by ${song.artist}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "In compliance with YouTube Terms of Service and API policies, audio extraction and protected playback are not performed. You can listen to this music officially via the YouTube app or website.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onOpenOfficialApp()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open in YouTube")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun EmptyStateView(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.MusicNote
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
fun ErrorStateView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = AccentPrimary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onRetry) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Retry")
        }
    }
}
