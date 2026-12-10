package com.tharun.mymusic.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.98f),
                        tonalElevation = 0.dp
                    ) {
                        Screen.bottomNavItems.forEach { screen ->
                            val selected = currentRoute == screen.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (currentRoute != screen.route) {
                                        navController.navigate(screen.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    screen.icon?.let {
                                        Icon(imageVector = it, contentDescription = screen.title)
                                    }
                                },
                                label = { Text(screen.title) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onBackground,
                                    selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    indicatorColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Splash.route,
            enterTransition = { fadeIn(animationSpec = tween(180)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(180)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) },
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

            composable(Screen.NowPlaying.route) {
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

            composable(Screen.Queue.route) {
                QueueScreen(
                    viewModel = playerViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.Lyrics.route,
                arguments = listOf(navArgument("songId") { type = NavType.StringType })
            ) {
                val lyricsViewModel: LyricsViewModel = hiltViewModel()
                LyricsScreen(
                    viewModel = lyricsViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.Equalizer.route) {
                val equalizerViewModel: EqualizerViewModel = hiltViewModel()
                EqualizerScreen(
                    viewModel = equalizerViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.PlaylistDetail.route,
                arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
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
