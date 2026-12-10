package com.tharun.mymusic.feature.search

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tharun.mymusic.core.model.UiState
import com.tharun.mymusic.core.theme.AccentPrimary
import com.tharun.mymusic.core.theme.LiquidAmbientBackdropDark
import com.tharun.mymusic.core.theme.LiquidAmbientBackdropLight
import com.tharun.mymusic.core.theme.LocalIsDarkTheme
import com.tharun.mymusic.core.ui.EmptyStateView
import com.tharun.mymusic.core.ui.ErrorStateView
import com.tharun.mymusic.core.ui.SongItemRow
import com.tharun.mymusic.core.ui.liquidBounceClickable
import com.tharun.mymusic.core.ui.liquidGlass
import com.tharun.mymusic.domain.model.AudioSourceProvider

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    modifier: Modifier = Modifier,
    currentPlayingSongId: String? = null
) {
    val query by viewModel.searchQuery.collectAsState()
    val filter by viewModel.selectedFilter.collectAsState()
    val resultState by viewModel.searchResultState.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()

    val isDark = LocalIsDarkTheme.current
    val backdrop = if (isDark) LiquidAmbientBackdropDark else LiquidAmbientBackdropLight

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backdrop)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Search",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Frosted Liquid Glass Search Input Field
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.onQueryChange(it) },
            placeholder = {
                Text(
                    text = "What do you want to listen to?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            },
            trailingIcon = {
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    IconButton(onClick = { viewModel.onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                cursorColor = AccentPrimary,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(16.dp), isChrome = true)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Liquid Glass Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchFilter.entries.forEach { f ->
                val isSelected = filter == f
                val label = when (f) {
                    SearchFilter.ALL -> "All"
                    SearchFilter.PLAYABLE_ONLY -> "Playable Tracks"
                    SearchFilter.YOUTUBE_DISCOVERY -> "YouTube Discovery"
                }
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
                            viewModel.onFilterChange(f)
                        }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onBackground,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (val s = resultState) {
            is UiState.Idle -> {
                val browseCategories = remember {
                    listOf(
                        "Pop" to Color(0xFFE8115B),
                        "Chill" to Color(0xFF1E3264),
                        "Workout" to Color(0xFF0D73EC),
                        "Classical" to Color(0xFF8D67AB),
                        "Lo-Fi" to Color(0xFF148A08),
                        "Electronic" to Color(0xFFE13300)
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    if (recentSearches.isNotEmpty()) {
                        item(key = "recent_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                TextButton(onClick = { viewModel.clearSearchHistory() }) {
                                    Text("Clear", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        items(
                            items = recentSearches.take(5),
                            key = { "recent_query_$it" },
                            contentType = { "recent_query" }
                        ) { recentQuery ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.onSearchSubmit(recentQuery) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = recentQuery,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.deleteRecentSearch(recentQuery) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Remove",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "browse_header") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Browse all",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    items(
                        items = browseCategories.chunked(2),
                        key = { pair -> "browse_${pair.first().first}" }
                    ) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (title, cardColor) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    cardColor.copy(alpha = 0.88f),
                                                    cardColor.copy(alpha = 0.62f)
                                                )
                                            )
                                        )
                                        .border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.25f),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .liquidBounceClickable(pressedScale = 0.95f) {
                                            viewModel.onSearchSubmit(title)
                                        }
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.align(Alignment.TopStart)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.25f),
                                        modifier = Modifier
                                            .size(44.dp)
                                            .align(Alignment.BottomEnd)
                                            .rotate(18f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentPrimary)
                }
            }
            is UiState.Empty -> {
                EmptyStateView(message = s.message, modifier = Modifier.fillMaxSize())
            }
            is UiState.Error -> {
                ErrorStateView(
                    message = s.message,
                    onRetry = { viewModel.onSearchSubmit(query) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            is UiState.Success -> {
                val allSongs = s.data.songs
                val filteredSongs = remember(allSongs, filter) {
                    when (filter) {
                        SearchFilter.ALL -> allSongs
                        SearchFilter.PLAYABLE_ONLY -> allSongs.filter { it.isPlayable }
                        SearchFilter.YOUTUBE_DISCOVERY -> allSongs.filter { it.provider == AudioSourceProvider.YOUTUBE_METADATA }
                    }
                }

                if (filteredSongs.isEmpty()) {
                    EmptyStateView(
                        message = "No songs matching filter \"${filter.name}\"",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 120.dp)
                    ) {
                        items(
                            items = filteredSongs,
                            key = { it.id },
                            contentType = { "song_row" }
                        ) { song ->
                            SongItemRow(
                                song = song,
                                isPlaying = song.id == currentPlayingSongId,
                                onSongClick = {
                                    viewModel.playSong(song)
                                },
                                onFavoriteToggle = { viewModel.toggleFavorite(song) }
                            )
                        }
                    }
                }
            }
        }
    }
}
