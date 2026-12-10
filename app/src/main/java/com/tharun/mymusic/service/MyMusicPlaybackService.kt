package com.tharun.mymusic.service

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media.utils.MediaConstants
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.tharun.mymusic.MainActivity
import com.tharun.mymusic.MyMusicApp
import com.tharun.mymusic.R
import com.tharun.mymusic.data.local.dao.FavoriteDao
import com.tharun.mymusic.data.local.dao.PlaylistDao
import com.tharun.mymusic.data.local.dao.RecentlyPlayedDao
import com.tharun.mymusic.data.local.dao.SongDao
import com.tharun.mymusic.data.local.entity.FavoriteEntity
import com.tharun.mymusic.data.local.entity.RecentlyPlayedEntity
import com.tharun.mymusic.data.local.entity.SongEntity
import com.tharun.mymusic.data.local.preferences.UserPreferencesDataStore
import com.tharun.mymusic.data.remote.sample.SamplePermittedCatalog
import com.tharun.mymusic.data.remote.stream.YouTubeStreamResolver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import javax.inject.Inject

@AndroidEntryPoint
class MyMusicPlaybackService : MediaLibraryService() {

    @Inject lateinit var audioEffectController: AudioEffectController
    @Inject lateinit var preferencesDataStore: UserPreferencesDataStore
    @Inject lateinit var songDao: SongDao
    @Inject lateinit var favoriteDao: FavoriteDao
    @Inject lateinit var playlistDao: PlaylistDao
    @Inject lateinit var recentlyPlayedDao: RecentlyPlayedDao
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var streamResolver: YouTubeStreamResolver

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private lateinit var becomingNoisyReceiver: BecomingNoisyReceiver
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @Volatile
    private var currentSongIsFavorite: Boolean = false

    companion object {
        const val ROOT_ID = "root_music"
        const val FOLDER_FAVORITES = "folder_favorites"
        const val FOLDER_PLAYLISTS = "folder_playlists"
        const val FOLDER_RECENT = "folder_recent"
        const val FOLDER_DISCOVER = "folder_discover"
        const val FOLDER_LIBRARY = "folder_library"
        private const val PLAYLIST_PREFIX = "playlist_"
        private const val ACTION_TOGGLE_FAVORITE = "com.tharun.mymusic.ACTION_TOGGLE_FAVORITE"
        private const val ACTION_TOGGLE_SHUFFLE = "com.tharun.mymusic.ACTION_TOGGLE_SHUFFLE"
        private val COMMAND_TOGGLE_FAVORITE = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
        private val COMMAND_TOGGLE_SHUFFLE = SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY)
        private const val DEFAULT_FALLBACK_AUDIO = SamplePermittedCatalog.DEFAULT_FALLBACK_AUDIO
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        try {
            val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(MyMusicApp.PLAYBACK_CHANNEL_ID)
                .setChannelName(R.string.playback_channel_name)
                .build()
            notificationProvider.setSmallIcon(R.drawable.ic_music_note)
            setMediaNotificationProvider(notificationProvider)
        } catch (e: Throwable) {
            Log.e("MyMusicPlaybackService", "Failed to setup notification provider", e)
        }

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val okHttpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
        val dataSourceFactory = DefaultDataSource.Factory(this, okHttpDataSourceFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory)

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        becomingNoisyReceiver = BecomingNoisyReceiver(this) {
            try {
                player.pause()
            } catch (_: Throwable) {}
        }
        becomingNoisyReceiver.register()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val songId = mediaItem?.mediaId
                if (songId != null) {
                    serviceScope.launch(Dispatchers.IO) {
                        try {
                            recentlyPlayedDao.insertRecentlyPlayed(RecentlyPlayedEntity(songId = songId))
                            preferencesDataStore.saveLastPlayedState(songId, 0L)
                            currentSongIsFavorite = favoriteDao.isFavoriteSync(songId)
                            withContext(Dispatchers.Main) {
                                refreshCustomLayout()
                            }
                        } catch (e: Throwable) {
                            Log.e("MyMusicPlaybackService", "Failed to record recently played", e)
                        }
                    }
                } else {
                    currentSongIsFavorite = false
                    refreshCustomLayout()
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                refreshCustomLayout()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    initEqualizerEffects()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("MyMusicPlaybackService", "ExoPlayer playback error: ${error.errorCodeName}", error)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) {
                    player.currentMediaItem?.mediaId?.let { songId ->
                        serviceScope.launch(Dispatchers.IO) {
                            try {
                                preferencesDataStore.saveLastPlayedState(songId, player.currentPosition)
                            } catch (e: Throwable) {
                                Log.e("MyMusicPlaybackService", "Failed to save last played state", e)
                            }
                        }
                    }
                }
            }
        })

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, LibrarySessionCallback())
            .setSessionActivity(pendingIntent)
            .setCustomLayout(buildCustomLayout())
            .build()
    }

    @OptIn(UnstableApi::class)
    private fun buildCustomLayout(): ImmutableList<CommandButton> {
        val shuffleEnabled = if (::player.isInitialized) player.shuffleModeEnabled else false
        val favoriteButton = CommandButton.Builder()
            .setDisplayName(if (currentSongIsFavorite) "Remove from Favorites" else "Add to Favorites")
            .setIconResId(if (currentSongIsFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
            .setSessionCommand(COMMAND_TOGGLE_FAVORITE)
            .build()
        val shuffleButton = CommandButton.Builder()
            .setDisplayName(if (shuffleEnabled) "Shuffle On" else "Shuffle Off")
            .setIconResId(if (shuffleEnabled) R.drawable.ic_shuffle_active else R.drawable.ic_shuffle)
            .setSessionCommand(COMMAND_TOGGLE_SHUFFLE)
            .build()
        return ImmutableList.of(favoriteButton, shuffleButton)
    }

    private fun refreshCustomLayout() {
        try {
            mediaLibrarySession?.setCustomLayout(buildCustomLayout())
        } catch (e: Throwable) {
            Log.w("MyMusicPlaybackService", "Failed to update Android Auto custom layout", e)
        }
    }

    private fun initEqualizerEffects() {
        serviceScope.launch {
            try {
                val audioSessionId = player.audioSessionId
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                    val config = preferencesDataStore.equalizerConfig.first()
                    audioEffectController.initEffects(audioSessionId, config)
                }
            } catch (e: Throwable) {
                Log.e("MyMusicPlaybackService", "Failed to init equalizer effects", e)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onDestroy() {
        try {
            becomingNoisyReceiver.unregister()
        } catch (_: Throwable) {}

        try {
            audioEffectController.release()
        } catch (_: Throwable) {}

        try {
            mediaLibrarySession?.run {
                player.release()
                release()
                mediaLibrarySession = null
            }
        } catch (_: Throwable) {}

        serviceScope.cancel()
        super.onDestroy()
    }

    private inner class LibrarySessionCallback : MediaLibrarySession.Callback {

        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                .buildUpon()
                .add(COMMAND_TOGGLE_FAVORITE)
                .add(COMMAND_TOGGLE_SHUFFLE)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setCustomLayout(buildCustomLayout())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                ACTION_TOGGLE_FAVORITE -> {
                    val songId = player.currentMediaItem?.mediaId
                    if (songId.isNullOrBlank()) {
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE))
                    } else {
                        val future = SettableFuture.create<SessionResult>()
                        serviceScope.launch(Dispatchers.IO) {
                            try {
                                val currentlyFav = favoriteDao.isFavoriteSync(songId)
                                if (currentlyFav) {
                                    favoriteDao.deleteFavorite(songId)
                                } else {
                                    favoriteDao.insertFavorite(FavoriteEntity(songId = songId))
                                }
                                currentSongIsFavorite = !currentlyFav
                                withContext(Dispatchers.Main) {
                                    refreshCustomLayout()
                                }
                                future.set(SessionResult(SessionResult.RESULT_SUCCESS))
                            } catch (e: Throwable) {
                                future.set(SessionResult(SessionResult.RESULT_ERROR_UNKNOWN))
                            }
                        }
                        future
                    }
                }
                ACTION_TOGGLE_SHUFFLE -> {
                    player.shuffleModeEnabled = !player.shuffleModeEnabled
                    refreshCustomLayout()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                else -> super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootExtras = Bundle().apply {
                params?.extras?.let { putAll(it) }
                putBoolean(MediaConstants.BROWSER_SERVICE_EXTRAS_KEY_SEARCH_SUPPORTED, true)
                putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
                putInt(
                    MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM
                )
                putInt(
                    MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                )
            }
            val rootParams = LibraryParams.Builder()
                .setExtras(rootExtras)
                .setRecent(params?.isRecent ?: false)
                .setOffline(params?.isOffline ?: false)
                .setSuggested(params?.isSuggested ?: false)
                .build()

            val rootItem = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("MyMusic")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, rootParams))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return when {
                parentId == ROOT_ID -> {
                    val rootFolders = listOf(
                        createFolderItem(
                            id = FOLDER_DISCOVER,
                            title = "Discover & Mixes",
                            subtitle = "Curated & trending tracks",
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                            useGridForPlayable = false
                        ),
                        createFolderItem(
                            id = FOLDER_FAVORITES,
                            title = "Liked Songs",
                            subtitle = "Your favorite tracks",
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                            useGridForPlayable = false
                        ),
                        createFolderItem(
                            id = FOLDER_RECENT,
                            title = "Recently Played",
                            subtitle = "Jump back in",
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                            useGridForPlayable = false
                        ),
                        createFolderItem(
                            id = FOLDER_PLAYLISTS,
                            title = "Playlists",
                            subtitle = "Your mixes & playlists",
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                            useGridForChildren = true
                        ),
                        createFolderItem(
                            id = FOLDER_LIBRARY,
                            title = "All Songs",
                            subtitle = "Library & local audio",
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                            useGridForPlayable = false
                        )
                    )
                    Futures.immediateFuture(
                        LibraryResult.ofItemList(ImmutableList.copyOf(paginate(rootFolders, page, pageSize)), params)
                    )
                }
                parentId == FOLDER_DISCOVER -> {
                    val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                    serviceScope.launch(Dispatchers.IO) {
                        try {
                            val dbSongs = songDao.getAllSongs().first()
                            val sampleItems = SamplePermittedCatalog.sampleSongs.map { song ->
                                createPlayableItem(
                                    id = song.id,
                                    title = song.title,
                                    artist = song.artist,
                                    album = song.album,
                                    artworkUri = song.artworkUri,
                                    mediaUri = song.mediaUri
                                )
                            }
                            val extraItems = dbSongs
                                .filter { entity -> SamplePermittedCatalog.sampleSongs.none { it.id == entity.id } }
                                .take(25)
                                .map { it.toPlayableMediaItem() }
                            val combined = paginate(sampleItems + extraItems, page, pageSize)
                            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(combined), params))
                        } catch (_: Throwable) {
                            val fallback = SamplePermittedCatalog.sampleSongs.map { song ->
                                createPlayableItem(
                                    id = song.id,
                                    title = song.title,
                                    artist = song.artist,
                                    album = song.album,
                                    artworkUri = song.artworkUri,
                                    mediaUri = song.mediaUri
                                )
                            }
                            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paginate(fallback, page, pageSize)), params))
                        }
                    }
                    future
                }
                parentId == FOLDER_FAVORITES -> {
                    val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                    serviceScope.launch(Dispatchers.IO) {
                        try {
                            val favorites = favoriteDao.getFavoriteSongs().first()
                            val items = paginate(favorites.map { it.toPlayableMediaItem() }, page, pageSize)
                            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                        } catch (_: Throwable) {
                            future.set(LibraryResult.ofItemList(ImmutableList.of(), params))
                        }
                    }
                    future
                }
                parentId == FOLDER_RECENT -> {
                    val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                    serviceScope.launch(Dispatchers.IO) {
                        try {
                            val recent = recentlyPlayedDao.getRecentlyPlayed(30).first()
                            val items = paginate(recent.map { it.toPlayableMediaItem() }, page, pageSize)
                            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                        } catch (_: Throwable) {
                            future.set(LibraryResult.ofItemList(ImmutableList.of(), params))
                        }
                    }
                    future
                }
                parentId == FOLDER_PLAYLISTS -> {
                    val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                    serviceScope.launch(Dispatchers.IO) {
                        try {
                            val playlists = playlistDao.getAllPlaylistsSync()
                            val items = playlists.map { playlist ->
                                val count = playlistDao.getPlaylistSongCountSync(playlist.id)
                                createFolderItem(
                                    id = "$PLAYLIST_PREFIX${playlist.id}",
                                    title = playlist.name,
                                    subtitle = playlist.description?.takeIf { it.isNotBlank() } ?: "$count tracks",
                                    artworkUri = playlist.artworkUri,
                                    mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                    useGridForChildren = false
                                )
                            }
                            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paginate(items, page, pageSize)), params))
                        } catch (_: Throwable) {
                            future.set(LibraryResult.ofItemList(ImmutableList.of(), params))
                        }
                    }
                    future
                }
                parentId == FOLDER_LIBRARY -> {
                    val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                    serviceScope.launch(Dispatchers.IO) {
                        try {
                            val allSongs = songDao.getAllSongs().first()
                            val items = paginate(allSongs.map { it.toPlayableMediaItem() }, page, pageSize)
                            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                        } catch (_: Throwable) {
                            future.set(LibraryResult.ofItemList(ImmutableList.of(), params))
                        }
                    }
                    future
                }
                parentId.startsWith(PLAYLIST_PREFIX) -> {
                    val playlistId = parentId.removePrefix(PLAYLIST_PREFIX).toLongOrNull()
                    if (playlistId == null) {
                        Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params))
                    } else {
                        val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                        serviceScope.launch(Dispatchers.IO) {
                            try {
                                val songs = playlistDao.getSongsForPlaylist(playlistId).first()
                                val items = paginate(songs.map { it.toPlayableMediaItem() }, page, pageSize)
                                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                            } catch (_: Throwable) {
                                future.set(LibraryResult.ofItemList(ImmutableList.of(), params))
                            }
                        }
                        future
                    }
                }
                else -> {
                    Futures.immediateFuture(
                        LibraryResult.ofItemList(ImmutableList.of(), params)
                    )
                }
            }
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val sampleMatch = SamplePermittedCatalog.sampleSongs.find { it.id == mediaId }
            if (sampleMatch != null) {
                return Futures.immediateFuture(
                    LibraryResult.ofItem(
                        createPlayableItem(
                            id = sampleMatch.id,
                            title = sampleMatch.title,
                            artist = sampleMatch.artist,
                            album = sampleMatch.album,
                            artworkUri = sampleMatch.artworkUri,
                            mediaUri = sampleMatch.mediaUri
                        ),
                        null
                    )
                )
            }
            val future = SettableFuture.create<LibraryResult<MediaItem>>()
            serviceScope.launch(Dispatchers.IO) {
                try {
                    val entity = songDao.getSongByIdSync(mediaId)
                    if (entity != null) {
                        future.set(LibraryResult.ofItem(entity.toPlayableMediaItem(), null))
                    } else {
                        future.set(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
                    }
                } catch (_: Throwable) {
                    future.set(LibraryResult.ofError(LibraryResult.RESULT_ERROR_UNKNOWN))
                }
            }
            return future
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            serviceScope.launch(Dispatchers.IO) {
                val results = searchAutoCatalog(query)
                withContext(Dispatchers.Main) {
                    session.notifySearchResultChanged(browser, query, results.size, params)
                }
            }
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch(Dispatchers.IO) {
                try {
                    val results = paginate(searchAutoCatalog(query), page, pageSize)
                    future.set(LibraryResult.ofItemList(ImmutableList.copyOf(results), params))
                } catch (_: Throwable) {
                    future.set(LibraryResult.ofItemList(ImmutableList.of(), params))
                }
            }
            return future
        }

        override fun onAddMediaItems(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>
        ): ListenableFuture<List<MediaItem>> {
            if (mediaItems.none { needsAsyncResolution(it) }) {
                return Futures.immediateFuture(mediaItems.map { resolveMediaItemUri(it) })
            }
            val future = SettableFuture.create<List<MediaItem>>()
            serviceScope.launch(Dispatchers.IO) {
                try {
                    val updated = mediaItems.map { resolveMediaItemUriAsync(it) }
                    future.set(updated)
                } catch (_: Throwable) {
                    future.set(mediaItems)
                }
            }
            return future
        }

        override fun onSetMediaItems(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            if (mediaItems.none { needsAsyncResolution(it) }) {
                val updatedItems = mediaItems.map { resolveMediaItemUri(it) }
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(updatedItems, startIndex, startPositionMs)
                )
            }
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch(Dispatchers.IO) {
                try {
                    val updatedItems = mediaItems.mapIndexed { idx, item ->
                        // Resolve active starting track immediately off main thread; others quickly
                        if (idx == startIndex) resolveMediaItemUriAsync(item) else resolveMediaItemUri(item)
                    }
                    future.set(MediaSession.MediaItemsWithStartPosition(updatedItems, startIndex, startPositionMs))
                } catch (_: Throwable) {
                    future.set(MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs))
                }
            }
            return future
        }

        private fun needsAsyncResolution(item: MediaItem): Boolean {
            val requestedUri = item.requestMetadata.mediaUri ?: item.localConfiguration?.uri
            val uriStr = requestedUri?.toString().orEmpty()
            val hasDirectStream = uriStr.contains("googlevideo.com") ||
                uriStr.startsWith("content://") ||
                uriStr.startsWith("file://")
            return !hasDirectStream && item.mediaId.startsWith("yt_")
        }

        private suspend fun resolveMediaItemUriAsync(item: MediaItem): MediaItem {
            if (!needsAsyncResolution(item)) {
                return resolveMediaItemUri(item)
            }
            val vId = item.mediaId.removePrefix("yt_")
            val stream = streamResolver.resolveAudioStream(vId)
            val finalUri = Uri.parse(stream)
            return item.buildUpon()
                .setUri(finalUri)
                .setRequestMetadata(
                    item.requestMetadata.buildUpon()
                        .setMediaUri(finalUri)
                        .build()
                )
                .build()
        }

        private fun resolveMediaItemUri(item: MediaItem): MediaItem {
            val requestedUri = item.requestMetadata.mediaUri
                ?: item.localConfiguration?.uri

            val finalUri: Uri = when {
                requestedUri != null && requestedUri.toString().isNotBlank() &&
                        (requestedUri.toString().startsWith("http") || requestedUri.toString().startsWith("content") || requestedUri.toString().startsWith("file")) -> requestedUri
                item.mediaId.startsWith("yt_") -> {
                    val vId = item.mediaId.removePrefix("yt_")
                    val stream = streamResolver.getQuickAudioStream(vId)
                    Uri.parse(stream)
                }
                else -> {
                    val stream = SamplePermittedCatalog.getAudioStreamForId(item.mediaId)
                    Uri.parse(stream)
                }
            }

            return item.buildUpon()
                .setUri(finalUri)
                .setRequestMetadata(
                    item.requestMetadata.buildUpon()
                        .setMediaUri(finalUri)
                        .build()
                )
                .build()
        }

        private suspend fun searchAutoCatalog(query: String): List<MediaItem> {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return emptyList()
            val dbMatches = try {
                songDao.searchSongs(trimmed).map { it.toPlayableMediaItem() }
            } catch (_: Throwable) {
                emptyList()
            }
            val sampleMatches = SamplePermittedCatalog.sampleSongs
                .filter {
                    it.title.contains(trimmed, ignoreCase = true) ||
                        it.artist.contains(trimmed, ignoreCase = true) ||
                        it.album.contains(trimmed, ignoreCase = true)
                }
                .map { song ->
                    createPlayableItem(
                        id = song.id,
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        artworkUri = song.artworkUri,
                        mediaUri = song.mediaUri
                    )
                }
            return (dbMatches + sampleMatches).distinctBy { it.mediaId }
        }

        private fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
            if (page < 0 || pageSize <= 0) return items
            val fromIndex = (page * pageSize).coerceAtMost(items.size)
            val toIndex = ((page + 1) * pageSize).coerceAtMost(items.size)
            return items.subList(fromIndex, toIndex)
        }
    }

    private fun SongEntity.toPlayableMediaItem(): MediaItem {
        return createPlayableItem(
            id = id,
            title = title,
            artist = artist,
            album = album,
            artworkUri = artworkUri,
            mediaUri = mediaUri
        )
    }

    private fun createFolderItem(
        id: String,
        title: String,
        subtitle: String? = null,
        artworkUri: String? = null,
        mediaType: Int = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
        useGridForChildren: Boolean = false,
        useGridForPlayable: Boolean = false
    ): MediaItem {
        val extras = Bundle().apply {
            putInt(
                MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                if (useGridForChildren) {
                    MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                } else {
                    MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                }
            )
            putInt(
                MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                if (useGridForPlayable) {
                    MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                } else {
                    MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                }
            )
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setArtworkUri(artworkUri?.let { Uri.parse(it) })
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(mediaType)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    private fun createPlayableItem(
        id: String,
        title: String,
        artist: String,
        album: String,
        artworkUri: String?,
        mediaUri: String?
    ): MediaItem {
        val parsedMediaUri = mediaUri?.let { Uri.parse(it) }
            ?: Uri.parse(DEFAULT_FALLBACK_AUDIO)

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri?.let { Uri.parse(it) })
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(metadata)
            .setUri(parsedMediaUri)
            .setRequestMetadata(
                MediaItem.RequestMetadata.Builder()
                    .setMediaUri(parsedMediaUri)
                    .build()
            )
            .build()
    }
}
