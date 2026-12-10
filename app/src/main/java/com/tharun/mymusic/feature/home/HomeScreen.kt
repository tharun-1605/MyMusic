package com.tharun.mymusic.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tharun.mymusic.core.theme.AccentPrimary
import com.tharun.mymusic.core.theme.GlowGradient
import com.tharun.mymusic.core.theme.LiquidAmbientBackdropDark
import com.tharun.mymusic.core.theme.LiquidAmbientBackdropLight
import com.tharun.mymusic.core.theme.LocalIsDarkTheme
import com.tharun.mymusic.core.ui.AlbumArt
import com.tharun.mymusic.core.ui.ErrorStateView
import com.tharun.mymusic.core.ui.SongItemRow
import com.tharun.mymusic.core.ui.liquidBounceClickable
import com.tharun.mymusic.core.ui.liquidGlass
import com.tharun.mymusic.domain.model.Playlist

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onPlaylistClick: (Long) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentPlayingSongId: String? = null
) {
    val state by viewModel.uiState.collectAsState()
    var selectedHomeFilter by remember { mutableStateOf("All") }
    val isDark = LocalIsDarkTheme.current
    val backdrop = if (isDark) LiquidAmbientBackdropDark else LiquidAmbientBackdropLight

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdrop)
    ) {
        Box(
            modifier = Modifier
                .size(280.dp)
                .align(Alignment.TopEnd)
                .background(GlowGradient)
        )
        when (val s = state) {
            is HomeUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentPrimary)
                }
            }
            is HomeUiState.Error -> {
                ErrorStateView(
                    message = s.message,
                    onRetry = { viewModel.loadHomeData() },
                    modifier = Modifier.fillMaxSize()
                )
            }
            is HomeUiState.Success -> {
                val data = s.data
                val recentTop6 = remember(data.recentlyPlayed) { data.recentlyPlayed.take(6) }
                val quickPlaylists = remember(data.featuredPlaylists) { data.featuredPlaylists.take(6) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    // Spotify-style Top Header Bar with Profile Avatar + Filter Pills + Settings
                    item(key = "header", contentType = "header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(AccentPrimary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "M",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = Color.Black,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        )
                                    }

                                    listOf("All", "Music", "Playlists").forEach { chip ->
                                        val isSelected = selectedHomeFilter == chip
                                        Box(
                                            modifier = Modifier
                                                .then(
                                                    if (isSelected) {
                                                        Modifier
                                                            .clip(CircleShape)
                                                            .background(AccentPrimary)
                                                    } else {
                                                        Modifier.liquidGlass(shape = CircleShape)
                                                    }
                                                )
                                                .liquidBounceClickable(pressedScale = 0.94f) {
                                                    selectedHomeFilter = chip
                                                }
                                        ) {
                                            Text(
                                                text = chip,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onBackground,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .liquidGlass(shape = CircleShape)
                                        .liquidBounceClickable(pressedScale = 0.92f, onClick = onSettingsClick)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "Settings",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(9.dp).size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = data.greeting,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    // Spotify Signature 2-Column Quick-Access Grid
                    if (quickPlaylists.isNotEmpty() && selectedHomeFilter != "Music") {
                        item(key = "quick_grid", contentType = "quick_grid") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                quickPlaylists.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { playlist ->
                                            QuickAccessTile(
                                                title = playlist.name,
                                                artworkUri = playlist.artworkUri,
                                                onClick = { onPlaylistClick(playlist.id) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Featured Playlists Carousel ("Made for you")
                    if (data.featuredPlaylists.isNotEmpty() && selectedHomeFilter != "Music") {
                        item(key = "featured_playlists_section", contentType = "playlist_section") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                                Text(
                                    text = "Made for you",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(
                                        items = data.featuredPlaylists,
                                        key = { "featured_${it.id}_${it.name}" },
                                        contentType = { "playlist_card" }
                                    ) { playlist ->
                                        FeaturedPlaylistCard(
                                            playlist = playlist,
                                            onClick = { onPlaylistClick(playlist.id) },
                                            onPlayClick = { viewModel.playPlaylist(playlist) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Jump Back In (Recently Played Horizontal Square Cards)
                    if (recentTop6.isNotEmpty() && selectedHomeFilter != "Playlists") {
                        item(key = "recently_played_section", contentType = "recent_carousel") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 22.dp)) {
                                Text(
                                    text = "Jump back in",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(
                                        items = recentTop6,
                                        key = { "recent_card_${it.id}" },
                                        contentType = { "recent_card" }
                                    ) { song ->
                                        val isPlaying = song.id == currentPlayingSongId
                                        Column(
                                            modifier = Modifier
                                                .width(138.dp)
                                                .liquidGlass(shape = RoundedCornerShape(12.dp))
                                                .liquidBounceClickable(pressedScale = 0.96f) {
                                                    viewModel.playSong(song, data.recentlyPlayed)
                                                }
                                                .padding(8.dp)
                                        ) {
                                            AlbumArt(
                                                uri = song.artworkUri,
                                                size = 122.dp,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = song.title,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isPlaying) AccentPrimary else MaterialTheme.colorScheme.onBackground
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = song.artist,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Discover / Recommended Tracks
                    if (selectedHomeFilter != "Playlists") {
                        item(key = "discover_header", contentType = "section_header") {
                            Spacer(modifier = Modifier.height(22.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = data.recommendationsTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                if (data.discoverSongs.isNotEmpty()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = AccentPrimary,
                                        onClick = {
                                            val shuffled = data.discoverSongs.shuffled()
                                            viewModel.playSong(shuffled.first(), shuffled)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Shuffle,
                                                contentDescription = "Shuffle Discover",
                                                tint = Color.Black,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Shuffle",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = Color.Black,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        items(
                            items = data.discoverSongs,
                            key = { "discover_${it.id}" },
                            contentType = { "song_row" }
                        ) { song ->
                            SongItemRow(
                                song = song,
                                isPlaying = song.id == currentPlayingSongId,
                                onSongClick = {
                                    viewModel.playSong(song, data.discoverSongs)
                                },
                                onFavoriteToggle = { viewModel.toggleFavorite(song) },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private val FeaturedCardShape = RoundedCornerShape(8.dp)
private val FeaturedArtShape = RoundedCornerShape(6.dp)

@Composable
private fun QuickAccessTile(
    title: String,
    artworkUri: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(58.dp)
            .liquidGlass(shape = RoundedCornerShape(10.dp))
            .liquidBounceClickable(pressedScale = 0.96f, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArt(
            uri = artworkUri,
            size = 58.dp,
            shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                lineHeight = 16.sp
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 8.dp)
        )
    }
}

@Composable
fun FeaturedPlaylistCard(
    playlist: Playlist,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(164.dp)
            .liquidGlass(shape = RoundedCornerShape(14.dp))
            .liquidBounceClickable(pressedScale = 0.96f, onClick = onClick)
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .clip(RoundedCornerShape(10.dp))
        ) {
            AlbumArt(
                uri = playlist.artworkUri,
                size = 144.dp,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(10.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.40f))
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .padding(8.dp)
                    .size(40.dp)
                    .shadow(8.dp, CircleShape, spotColor = Color.Black)
                    .clip(CircleShape)
                    .background(AccentPrimary)
                    .align(Alignment.BottomEnd)
                    .clickable(onClick = onPlayClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = playlist.description ?: "${playlist.songCount} songs",
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
