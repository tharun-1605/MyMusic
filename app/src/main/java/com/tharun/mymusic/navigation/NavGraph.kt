package com.tharun.mymusic.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tharun.mymusic.core.theme.AccentPrimary
import com.tharun.mymusic.core.ui.MiniPlayer
import com.tharun.mymusic.core.ui.MiniPlayerProgressBar
import com.tharun.mymusic.core.ui.liquidGlass
import com.tharun.mymusic.data.repository.PlaylistRepositoryImpl
import com.tharun.mymusic.data.repository.SongRepositoryImpl
import com.tharun.mymusic.domain.model.Song
import com.tharun.mymusic.feature.equalizer.EqualizerScreen
import com.tharun.mymusic.feature.equalizer.EqualizerViewModel
import com.tharun.mymusic.feature.home.HomeScreen
import com.tharun.mymusic.feature.home.HomeViewModel
import com.tharun.mymusic.feature.library.LibraryScreen
import com.tharun.mymusic.feature.library.LibraryViewModel
import com.tharun.mymusic.feature.lyrics.LyricsScreen
import com.tharun.mymusic.feature.lyrics.LyricsViewModel
import com.tharun.mymusic.feature.player.NowPlayingScreen
import com.tharun.mymusic.feature.player.PlayerViewModel
import com.tharun.mymusic.feature.player.QueueScreen
import com.tharun.mymusic.feature.playlists.PlaylistDetailScreen
import com.tharun.mymusic.feature.playlists.PlaylistDetailViewModel
import com.tharun.mymusic.feature.search.SearchScreen
import com.tharun.mymusic.feature.search.SearchViewModel
import com.tharun.mymusic.feature.settings.SettingsScreen
import com.tharun.mymusic.feature.settings.SettingsViewModel
import com.tharun.mymusic.feature.splash.SplashScreen
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private data class MiniPlayerHeaderState(
    val song: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false
)

private data class MiniPlayerProgressState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Composable
fun MainAppScaffold(
    songRepository: SongRepositoryImpl,
    playlistRepository: PlaylistRepositoryImpl,
    navController: NavHostController = rememberNavController(),
    playerViewModel: PlayerViewModel = hiltViewModel()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val currentPlayingSongId by remember(playerViewModel) {
        playerViewModel.playbackState
            .map { it.currentSong?.id }
            .distinctUntilChanged()
    }.collectAsState(initial = null)
    val hasActiveSong = currentPlayingSongId != null

    val isTopLevelDestination = remember(currentRoute) {
        Screen.bottomNavItems.any { it.route == currentRoute }
    }
    val showMiniPlayer = hasActiveSong && currentRoute != Screen.NowPlaying.route && currentRoute != Screen.Splash.route

    Scaffold(
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                MiniPlayerBar(
                    visible = showMiniPlayer,
                    playerViewModel = playerViewModel,
                    onClick = { navController.navigate(Screen.NowPlaying.route) }
                )

                if (isTopLevelDestination) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .shadow(
                                elevation = 12.dp,
                                shape = RoundedCornerShape(24.dp),
                                spotColor = Color.Black.copy(alpha = 0.6f)
                            )
                            .liquidGlass(shape = RoundedCornerShape(24.dp), isChrome = true)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Screen.bottomNavItems.forEach { screen ->
                            val selected = currentRoute == screen.route
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.12f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "nav_icon_scale"
                            )
                            val interactionSource = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .then(
                                        if (selected) {
                                            Modifier.background(AccentPrimary.copy(alpha = 0.14f))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null
                                    ) {
                                        if (currentRoute != screen.route) {
                                            navController.navigate(screen.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                screen.icon?.let {
                                    Icon(
                                        imageVector = it,
                                        contentDescription = screen.title,
                                        tint = if (selected) AccentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                    )
                                }
                                Text(
                                    text = screen.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Splash.route,
            enterTransition = {
                fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.985f, animationSpec = tween(180, easing = FastOutSlowInEasing))
            },
            exitTransition = {
                fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
            },
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Splash.route) {
                SplashScreen(
                    songRepository = songRepository,
                    playlistRepository = playlistRepository,
                    onNavigateToHome = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.Home.route) {
                val homeViewModel: HomeViewModel = hiltViewModel()
                HomeScreen(
                    viewModel = homeViewModel,
                    onPlaylistClick = { playlistId ->
                        navController.navigate(Screen.PlaylistDetail.createRoute(playlistId))
                    },
                    onSettingsClick = {
                        navController.navigate(Screen.Settings.route)
                    },
                    currentPlayingSongId = currentPlayingSongId
                )
            }

            composable(Screen.Search.route) {
                val searchViewModel: SearchViewModel = hiltViewModel()
                SearchScreen(
                    viewModel = searchViewModel,
                    currentPlayingSongId = currentPlayingSongId
                )
            }

            composable(Screen.Library.route) {
                val libraryViewModel: LibraryViewModel = hiltViewModel()
                LibraryScreen(
                    viewModel = libraryViewModel,
                    onPlaylistClick = { playlistId ->
                        navController.navigate(Screen.PlaylistDetail.createRoute(playlistId))
                    },
                    currentPlayingSongId = currentPlayingSongId
                )
            }

            composable(Screen.Settings.route) {
                val settingsViewModel: SettingsViewModel = hiltViewModel()
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onEqualizerClick = { navController.navigate(Screen.Equalizer.route) }
                )
            }

            composable(
                route = Screen.NowPlaying.route,
                enterTransition = {
                    slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 2 } +
                        fadeIn(tween(220))
                },
                exitTransition = {
                    fadeOut(tween(150))
                },
                popExitTransition = {
                    slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } +
                        fadeOut(tween(180))
                }
            ) {
                NowPlayingScreen(
                    viewModel = playerViewModel,
                    onBackClick = { navController.popBackStack() },
                    onLyricsClick = { songId ->
                        navController.navigate(Screen.Lyrics.createRoute(songId))
                    },
                    onEqualizerClick = {
                        navController.navigate(Screen.Equalizer.route)
                    },
                    onQueueClick = {
                        navController.navigate(Screen.Queue.route)
                    }
                )
            }

            composable(
                route = Screen.Queue.route,
                enterTransition = {
                    slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 5 } + fadeIn(tween(180))
                },
                popExitTransition = {
                    slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } + fadeOut(tween(160))
                }
            ) {
                QueueScreen(
                    viewModel = playerViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.Lyrics.route,
                arguments = listOf(navArgument("songId") { type = NavType.StringType }),
                enterTransition = {
                    slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(200))
                },
                popExitTransition = {
                    slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(160))
                }
            ) {
                val lyricsViewModel: LyricsViewModel = hiltViewModel()
                LyricsScreen(
                    viewModel = lyricsViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.Equalizer.route,
                enterTransition = {
                    slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 5 } + fadeIn(tween(180))
                },
                popExitTransition = {
                    slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } + fadeOut(tween(160))
                }
            ) {
                val equalizerViewModel: EqualizerViewModel = hiltViewModel()
                EqualizerScreen(
                    viewModel = equalizerViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.PlaylistDetail.route,
                arguments = listOf(navArgument("playlistId") { type = NavType.LongType }),
                enterTransition = {
                    slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 5 } + fadeIn(tween(180))
                },
                popExitTransition = {
                    slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } + fadeOut(tween(160))
                }
            ) {
                val playlistDetailViewModel: PlaylistDetailViewModel = hiltViewModel()
                PlaylistDetailScreen(
                    viewModel = playlistDetailViewModel,
                    onBackClick = { navController.popBackStack() },
                    currentPlayingSongId = currentPlayingSongId
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    visible: Boolean,
    playerViewModel: PlayerViewModel,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(180)),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(150))
    ) {
        val headerState by remember(playerViewModel) {
            playerViewModel.playbackState
                .map {
                    MiniPlayerHeaderState(
                        song = it.currentSong,
                        isPlaying = it.isPlaying,
                        isBuffering = it.isBuffering
                    )
                }
                .distinctUntilChanged()
        }.collectAsState(initial = MiniPlayerHeaderState())

        MiniPlayer(
            song = headerState.song,
            isPlaying = headerState.isPlaying,
            isBuffering = headerState.isBuffering,
            progressContent = {
                val progress by remember(playerViewModel) {
                    playerViewModel.playbackState
                        .map { MiniPlayerProgressState(it.currentPositionMs, it.durationMs) }
                        .distinctUntilChanged()
                }.collectAsState(initial = MiniPlayerProgressState())

                MiniPlayerProgressBar(
                    progressMs = progress.positionMs,
                    durationMs = progress.durationMs
                )
            },
            onPlayPauseClick = { playerViewModel.togglePlayPause() },
            onNextClick = { playerViewModel.next() },
            onPreviousClick = { playerViewModel.previous() },
            onClick = onClick
        )
    }
}
