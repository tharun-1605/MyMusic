package com.tharun.mymusic.data.remote.youtube

import android.util.Log
import com.tharun.mymusic.core.dispatchers.DispatcherProvider
import com.tharun.mymusic.data.local.preferences.UserPreferencesDataStore
import com.tharun.mymusic.data.remote.youtube.YouTubeAccountAuthHelper.applyYouTubeAuth
import com.tharun.mymusic.domain.model.Album
import com.tharun.mymusic.domain.model.Artist
import com.tharun.mymusic.domain.model.AudioSourceProvider
import com.tharun.mymusic.domain.model.SearchResult
import com.tharun.mymusic.domain.model.Song
import com.tharun.mymusic.domain.model.YouTubeAccount
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeMusicInnerTubeClient(
    private val okHttpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider
) {
    data class YouTubePlaylistInfo(
        val browseId: String,
        val playlistId: String,
        val name: String,
        val description: String?,
        val artworkUri: String?,
        val songCount: Int
    )
    private var preferencesDataStore: UserPreferencesDataStore? = null

    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        dispatchers: DispatcherProvider,
        preferencesDataStore: UserPreferencesDataStore
    ) : this(okHttpClient, dispatchers) {
        this.preferencesDataStore = preferencesDataStore
    }

    companion object {
        private const val SEARCH_URL = "https://music.youtube.com/youtubei/v1/search"
        private const val NEXT_URL = "https://music.youtube.com/youtubei/v1/next"
        private const val BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse"
        private const val ACCOUNT_MENU_URL = "https://music.youtube.com/youtubei/v1/account/account_menu"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val SONGS_ONLY_PARAMS = "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }

    private suspend fun getLinkedAccount(): YouTubeAccount? {
        return try {
            preferencesDataStore?.youtubeAccount?.firstOrNull()?.takeIf { it.isLinked && it.cookie.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun buildWebRemixContext(visitorData: String = ""): JSONObject {
        return JSONObject().apply {
            put("client", JSONObject().apply {
                put("clientName", "WEB_REMIX")
                put("clientVersion", "1.20240101.01.00")
                put("hl", "en")
                put("gl", "US")
                if (visitorData.isNotBlank()) {
                    put("visitorData", visitorData)
                }
            })
        }
    }

    suspend fun search(query: String): SearchResult = withContext(dispatchers.io) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext SearchResult(query = q)

        try {
            val account = getLinkedAccount()
            val payload = JSONObject().apply {
                put("context", buildWebRemixContext(account?.visitorData.orEmpty()))
                put("query", q)
                put("params", SONGS_ONLY_PARAMS)
            }

            val requestBuilder = Request.Builder()
                .url(SEARCH_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", USER_AGENT)
                .header("Referer", "https://music.youtube.com/")

            if (account != null) {
                requestBuilder.applyYouTubeAuth(account.cookie, account.visitorData)
            }

            val response = okHttpClient.newCall(requestBuilder.build()).execute()
            if (!response.isSuccessful) {
                return@withContext SearchResult(query = q)
            }

            val responseBody = response.body?.string() ?: return@withContext SearchResult(query = q)
            parseSearchResult(responseBody, q)
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error searching YouTube Music", e)
            SearchResult(query = q)
        }
    }

    suspend fun getTrending(): List<Song> = withContext(dispatchers.io) {
        try {
            val res = search("Top Music Hits")
            res.songs.ifEmpty {
                val res2 = search("Trending Music Hits")
                res2.songs.ifEmpty {
                    search("Popular Music Hits").songs
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getRelatedSongs(videoId: String): List<Song> = withContext(dispatchers.io) {
        val cleanId = videoId.trim().removePrefix("yt_")
        if (cleanId.isBlank()) return@withContext emptyList()

        try {
            val account = getLinkedAccount()
            val payload = JSONObject().apply {
                put("context", buildWebRemixContext(account?.visitorData.orEmpty()))
                put("videoId", cleanId)
                put("playlistId", "RDAMVM$cleanId")
                put("isAudioOnly", true)
            }

            val requestBuilder = Request.Builder()
                .url(NEXT_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", USER_AGENT)
                .header("Referer", "https://music.youtube.com/")

            if (account != null) {
                requestBuilder.applyYouTubeAuth(account.cookie, account.visitorData)
            }

            val response = okHttpClient.newCall(requestBuilder.build()).execute()
            if (!response.isSuccessful) return@withContext emptyList()

            val responseBody = response.body?.string() ?: return@withContext emptyList()
            parseRelatedSongs(responseBody, cleanId)
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error fetching related songs for $videoId", e)
            emptyList()
        }
    }

    suspend fun fetchAccountInfo(cookie: String, visitorData: String = ""): YouTubeAccount? = withContext(dispatchers.io) {
        if (cookie.isBlank()) return@withContext null
        try {
            val payload = JSONObject().apply {
                put("context", buildWebRemixContext(visitorData))
                put("deviceTheme", "DEVICE_THEME_SELECTED")
            }

            val request = Request.Builder()
                .url(ACCOUNT_MENU_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", USER_AGENT)
                .header("Referer", "https://music.youtube.com/")
                .applyYouTubeAuth(cookie, visitorData)
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) return@withContext null

            val body = response.body?.string() ?: return@withContext null
            parseAccountMenu(body, cookie, visitorData)
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error fetching YouTube account menu", e)
            null
        }
    }

    suspend fun getAccountHomeRecommendations(
        cookieOverride: String? = null,
        visitorDataOverride: String? = null
    ): List<Song> = browseAccountSongs("FEmusic_home", cookieOverride, visitorDataOverride)

    suspend fun getAccountHistory(
        cookieOverride: String? = null,
        visitorDataOverride: String? = null
    ): List<Song> = browseAccountSongs("FEmusic_history", cookieOverride, visitorDataOverride)

    suspend fun getAccountLikedSongs(
        cookieOverride: String? = null,
        visitorDataOverride: String? = null
    ): List<Song> = browseAccountSongs("FEmusic_liked_videos", cookieOverride, visitorDataOverride)

    suspend fun getAccountPlaylists(
        cookieOverride: String? = null,
        visitorDataOverride: String? = null
    ): List<YouTubePlaylistInfo> {
        val libraryPlaylists = browseAccountPlaylists("FEmusic_liked_playlists", cookieOverride, visitorDataOverride)
        if (libraryPlaylists.isNotEmpty()) {
            return libraryPlaylists
        }
        return browseAccountPlaylists("FEmusic_home", cookieOverride, visitorDataOverride)
    }

    suspend fun getPlaylistSongs(
        browseIdOrPlaylistId: String,
        cookieOverride: String? = null,
        visitorDataOverride: String? = null
    ): List<Song> {
        val clean = browseIdOrPlaylistId.trim()
        if (clean.isBlank()) return emptyList()
        val browseId = if (clean.startsWith("VL") || clean.startsWith("FE")) clean else "VL$clean"
        val songs = browseAccountSongs(browseId, cookieOverride, visitorDataOverride)
        if (songs.isEmpty() && browseId == "VLLM") {
            return getAccountLikedSongs(cookieOverride, visitorDataOverride)
        }
        return songs
    }

    private suspend fun browseAccountPlaylists(
        browseId: String,
        cookieOverride: String? = null,
        visitorDataOverride: String? = null
    ): List<YouTubePlaylistInfo> = withContext(dispatchers.io) {
        val account = getLinkedAccount()
        val cookie = cookieOverride?.takeIf { it.isNotBlank() } ?: account?.cookie.orEmpty()
        val visitorData = visitorDataOverride?.takeIf { it.isNotBlank() } ?: account?.visitorData.orEmpty()
        if (cookie.isBlank()) return@withContext emptyList()

        try {
            val payload = JSONObject().apply {
                put("context", buildWebRemixContext(visitorData))
                put("browseId", browseId)
            }

            val request = Request.Builder()
                .url(BROWSE_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", USER_AGENT)
                .header("Referer", "https://music.youtube.com/")
                .applyYouTubeAuth(cookie, visitorData)
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) return@withContext emptyList()

            val responseBody = response.body?.string() ?: return@withContext emptyList()
            parseAccountPlaylists(responseBody)
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error browsing playlists $browseId", e)
            emptyList()
        }
    }

    private suspend fun browseAccountSongs(
        browseId: String,
        cookieOverride: String? = null,
        visitorDataOverride: String? = null
    ): List<Song> = withContext(dispatchers.io) {
        val account = getLinkedAccount()
        val cookie = cookieOverride?.takeIf { it.isNotBlank() } ?: account?.cookie.orEmpty()
        val visitorData = visitorDataOverride?.takeIf { it.isNotBlank() } ?: account?.visitorData.orEmpty()
        if (cookie.isBlank()) return@withContext emptyList()

        try {
            val payload = JSONObject().apply {
                put("context", buildWebRemixContext(visitorData))
                put("browseId", browseId)
            }

            val request = Request.Builder()
                .url(BROWSE_URL)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("User-Agent", USER_AGENT)
                .header("Referer", "https://music.youtube.com/")
                .applyYouTubeAuth(cookie, visitorData)
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) return@withContext emptyList()

            val responseBody = response.body?.string() ?: return@withContext emptyList()
            parseBrowseSongs(responseBody)
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error browsing $browseId", e)
            emptyList()
        }
    }

    internal fun parseAccountMenu(jsonStr: String, cookie: String, visitorData: String = ""): YouTubeAccount? {
        return try {
            val root = JSONObject(jsonStr)
            val resolvedVisitorData = root.optJSONObject("responseContext")
                ?.optString("visitorData")
                ?.takeIf { it.isNotBlank() }
                ?: visitorData

            val actions = root.optJSONArray("actions") ?: return null
            for (i in 0 until actions.length()) {
                val header = actions.optJSONObject(i)
                    ?.optJSONObject("openPopupAction")
                    ?.optJSONObject("popup")
                    ?.optJSONObject("multiPageMenuRenderer")
                    ?.optJSONObject("header")
                    ?.optJSONObject("activeAccountHeaderRenderer") ?: continue

                val name = joinRuns(header.optJSONObject("accountName")?.optJSONArray("runs"))
                val handle = joinRuns(header.optJSONObject("channelHandle")?.optJSONArray("runs"))
                    .ifBlank { joinRuns(header.optJSONObject("email")?.optJSONArray("runs")) }

                val thumbs = header.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")
                val avatarUrl = if (thumbs != null && thumbs.length() > 0) {
                    thumbs.getJSONObject(thumbs.length() - 1).optString("url").takeIf { it.isNotBlank() }
                } else null

                if (name.isNotBlank() || handle.isNotBlank()) {
                    return YouTubeAccount(
                        isLinked = true,
                        accountName = name.ifBlank { "YouTube Account" },
                        accountHandle = handle,
                        avatarUrl = avatarUrl,
                        cookie = cookie,
                        visitorData = resolvedVisitorData
                    )
                }
            }
            null
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error parsing account menu", e)
            null
        }
    }

    internal fun parseAccountPlaylists(jsonStr: String): List<YouTubePlaylistInfo> {
        val playlists = mutableListOf<YouTubePlaylistInfo>()
        try {
            val root = JSONObject(jsonStr)
            collectPlaylistsFromJson(root, playlists)
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error parsing account playlists", e)
        }
        return playlists.distinctBy { it.browseId }
    }

    private fun collectPlaylistsFromJson(node: Any?, out: MutableList<YouTubePlaylistInfo>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicTwoRowItemRenderer")) {
                    parseTwoRowPlaylist(node.getJSONObject("musicTwoRowItemRenderer"))
                        ?.let { out.add(it) }
                }
                if (node.has("musicResponsiveListItemRenderer")) {
                    parseResponsiveListPlaylist(node.getJSONObject("musicResponsiveListItemRenderer"))
                        ?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "musicTwoRowItemRenderer" && key != "musicResponsiveListItemRenderer") {
                        collectPlaylistsFromJson(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectPlaylistsFromJson(node.opt(i), out)
                }
            }
        }
    }

    private fun parseTwoRowPlaylist(item: JSONObject): YouTubePlaylistInfo? {
        val nav = item.optJSONObject("navigationEndpoint")
        if (nav?.has("createPlaylistEndpoint") == true || nav?.has("playlistEditorEndpoint") == true) {
            return null
        }

        val browseId = nav?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty().trim()
        val overlayNav = item.optJSONObject("thumbnailOverlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")

        val playlistId = overlayNav?.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: overlayNav?.optJSONObject("watchEndpoint")?.optString("playlistId")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: browseId.removePrefix("VL").takeIf { browseId.startsWith("VL") }
            ?: ""

        if (browseId == "VLSE" || playlistId == "SE") return null
        val isPlaylist = browseId.startsWith("VL") || playlistId.isNotBlank()
        if (!isPlaylist) return null

        val effectiveBrowseId = if (browseId.startsWith("VL")) browseId else "VL$playlistId"
        val title = decodeHtmlEntities(joinRuns(item.optJSONObject("title")?.optJSONArray("runs")).trim())
        if (title.isBlank() || title.equals("New playlist", ignoreCase = true)) return null

        val subtitleRuns = mutableListOf<String>()
        item.optJSONObject("subtitle")?.optJSONArray("runs")?.let { runs ->
            for (i in 0 until runs.length()) {
                val text = runs.getJSONObject(i).optString("text").trim()
                if (text.isNotEmpty() && text != "•") {
                    subtitleRuns.add(text)
                }
            }
        }

        val songCount = extractSongCountFromRuns(subtitleRuns)
        val description = subtitleRuns.joinToString(" • ").takeIf { it.isNotBlank() }

        val thumbs = item.optJSONObject("thumbnailRenderer")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val artworkUri = if (thumbs != null && thumbs.length() > 0) {
            thumbs.getJSONObject(thumbs.length() - 1).optString("url").takeIf { it.isNotBlank() }
        } else null

        return YouTubePlaylistInfo(
            browseId = effectiveBrowseId,
            playlistId = playlistId.ifBlank { effectiveBrowseId.removePrefix("VL") },
            name = title,
            description = description,
            artworkUri = artworkUri,
            songCount = songCount
        )
    }

    private fun parseResponsiveListPlaylist(mrlir: JSONObject): YouTubePlaylistInfo? {
        val browseId = mrlir.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            .orEmpty()
            .trim()
        if (!browseId.startsWith("VL") || browseId == "VLSE") return null

        val flexCols = mrlir.optJSONArray("flexColumns") ?: return null
        if (flexCols.length() == 0) return null

        val title = decodeHtmlEntities(extractText(flexCols.getJSONObject(0)).trim())
        if (title.isBlank()) return null

        val descRuns = if (flexCols.length() > 1) {
            extractRuns(flexCols.getJSONObject(1)).filter { it != "•" && it.isNotBlank() }
        } else emptyList()

        val songCount = extractSongCountFromRuns(descRuns)
        val description = descRuns.joinToString(" • ").takeIf { it.isNotBlank() }

        val thumbUrl = mrlir.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?.let { thumbs ->
                if (thumbs.length() > 0) {
                    thumbs.getJSONObject(thumbs.length() - 1).optString("url").takeIf { it.isNotBlank() }
                } else null
            }

        return YouTubePlaylistInfo(
            browseId = browseId,
            playlistId = browseId.removePrefix("VL"),
            name = title,
            description = description,
            artworkUri = thumbUrl,
            songCount = songCount
        )
    }

    private fun extractSongCountFromRuns(runs: List<String>): Int {
        val regex = Regex("(\\d+)\\s*(?:song|track)", RegexOption.IGNORE_CASE)
        for (run in runs) {
            val match = regex.find(run)
            if (match != null) {
                return match.groupValues[1].toIntOrNull() ?: 0
            }
        }
        return 0
    }

    internal fun parseBrowseSongs(jsonStr: String): List<Song> {
        val songs = mutableListOf<Song>()
        try {
            val root = JSONObject(jsonStr)
            collectSongsFromJson(root, songs)
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error parsing browse songs", e)
        }
        return songs.distinctBy { it.id }
    }

    private fun collectSongsFromJson(node: Any?, out: MutableList<Song>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer")) {
                    parseResponsiveListItem(node.getJSONObject("musicResponsiveListItemRenderer"), fallbackArtist = "YouTube Music")
                        ?.let { out.add(it) }
                }
                if (node.has("musicTwoRowItemRenderer")) {
                    parseTwoRowItem(node.getJSONObject("musicTwoRowItemRenderer"))
                        ?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "musicResponsiveListItemRenderer" && key != "musicTwoRowItemRenderer") {
                        collectSongsFromJson(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectSongsFromJson(node.opt(i), out)
                }
            }
        }
    }

    private fun parseTwoRowItem(item: JSONObject): Song? {
        val navWatch = item.optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint")
        val overlayWatch = item.optJSONObject("thumbnailOverlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchEndpoint")

        val videoId = navWatch?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: overlayWatch?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: return null

        val title = joinRuns(item.optJSONObject("title")?.optJSONArray("runs")).trim()
        if (title.isBlank()) return null

        val subtitleRuns = mutableListOf<String>()
        item.optJSONObject("subtitle")?.optJSONArray("runs")?.let { runs ->
            for (i in 0 until runs.length()) {
                val text = runs.getJSONObject(i).optString("text").trim()
                if (text.isNotEmpty() && text != "•") {
                    subtitleRuns.add(text)
                }
            }
        }

        val first = subtitleRuns.firstOrNull() ?: ""
        val artist = if (first.equals("Song", ignoreCase = true) || first.equals("Video", ignoreCase = true)) {
            subtitleRuns.getOrNull(1) ?: "YouTube Music"
        } else {
            first.ifBlank { "YouTube Music" }
        }

        val thumbs = item.optJSONObject("thumbnailRenderer")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val artworkUri = if (thumbs != null && thumbs.length() > 0) {
            thumbs.getJSONObject(thumbs.length() - 1).optString("url").takeIf { it.isNotBlank() }
        } else null

        val cleanTitle = decodeHtmlEntities(title)
        return Song(
            id = "yt_$videoId",
            title = cleanTitle,
            artist = artist,
            album = "YouTube Music",
            artworkUri = artworkUri,
            mediaUri = null,
            durationMs = 0L,
            isPlayable = true,
            provider = AudioSourceProvider.YOUTUBE_METADATA,
            youtubeVideoId = videoId
        )
    }

    private fun parseResponsiveListItem(mrlir: JSONObject, fallbackArtist: String): Song? {
        val flexCols = mrlir.optJSONArray("flexColumns") ?: return null
        if (flexCols.length() == 0) return null

        val title = extractText(flexCols.getJSONObject(0))
        if (title.isBlank()) return null

        val descRuns = if (flexCols.length() > 1) {
            extractRuns(flexCols.getJSONObject(1))
        } else emptyList()

        var artistName = ""
        var albumName = "YouTube Music"
        var durationMs = 0L

        val cleanRuns = descRuns.filter { it != "•" && it.isNotBlank() }
        val firstText = cleanRuns.getOrNull(0) ?: ""
        val isSongType = firstText.equals("Song", ignoreCase = true) || firstText.equals("Video", ignoreCase = true)

        if (isSongType) {
            artistName = cleanRuns.getOrNull(1) ?: fallbackArtist
            if (cleanRuns.size > 2) {
                val last = cleanRuns.last()
                if (last.contains(":")) {
                    durationMs = parseDuration(last)
                    if (cleanRuns.size > 3) {
                        albumName = cleanRuns[2]
                    }
                } else {
                    albumName = cleanRuns[2]
                }
            }
        } else {
            artistName = firstText.ifBlank { fallbackArtist }
            val last = cleanRuns.lastOrNull()
            if (last != null && last.contains(":")) {
                durationMs = parseDuration(last)
            }
        }

        var videoId = mrlir.optJSONObject("playlistItemData")?.optString("videoId")
        if (videoId.isNullOrBlank()) {
            videoId = mrlir.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
        }
        if (videoId.isNullOrBlank()) {
            videoId = mrlir.optJSONObject("navigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
        }

        if (videoId.isNullOrBlank() || durationMs > 1200000L) return null

        val thumbUrl = mrlir.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?.let { thumbs ->
                if (thumbs.length() > 0) {
                    thumbs.getJSONObject(thumbs.length() - 1).optString("url")
                } else null
            }

        return Song(
            id = "yt_$videoId",
            title = decodeHtmlEntities(title),
            artist = artistName.ifBlank { "YouTube Music" },
            album = albumName,
            artworkUri = thumbUrl,
            mediaUri = null,
            durationMs = durationMs,
            isPlayable = true,
            provider = AudioSourceProvider.YOUTUBE_METADATA,
            youtubeVideoId = videoId
        )
    }

    private fun parseRelatedSongs(jsonStr: String, seedVideoId: String): List<Song> {
        val songs = mutableListOf<Song>()
        try {
            val root = JSONObject(jsonStr)
            val tabs = root.optJSONObject("contents")
                ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
                ?.optJSONObject("tabbedRenderer")
                ?.optJSONObject("watchNextTabbedResultsRenderer")
                ?.optJSONArray("tabs") ?: return emptyList()

            for (t in 0 until tabs.length()) {
                val tab = tabs.getJSONObject(t).optJSONObject("tabRenderer") ?: continue
                val queueRenderer = tab.optJSONObject("content")?.optJSONObject("musicQueueRenderer") ?: continue
                val items = queueRenderer.optJSONObject("content")
                    ?.optJSONObject("playlistPanelRenderer")
                    ?.optJSONArray("contents") ?: continue

                for (i in 0 until items.length()) {
                    val renderer = items.getJSONObject(i).optJSONObject("playlistPanelVideoRenderer") ?: continue
                    val vId = renderer.optString("videoId")
                    if (vId.isNullOrBlank() || vId == seedVideoId) continue

                    val title = joinRuns(renderer.optJSONObject("title")?.optJSONArray("runs")).ifBlank { "Unknown Title" }
                    val artistRuns = renderer.optJSONObject("shortBylineText")?.optJSONArray("runs")
                        ?: renderer.optJSONObject("longBylineText")?.optJSONArray("runs")
                    val artist = joinRuns(artistRuns).ifBlank { "YouTube Music" }

                    val lengthStr = renderer.optJSONObject("lengthText")
                        ?.optJSONArray("runs")
                        ?.optJSONObject(0)
                        ?.optString("text") ?: ""
                    val durationMs = parseDuration(lengthStr)

                    val thumbs = renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                    val artworkUri = if (thumbs != null && thumbs.length() > 0) {
                        thumbs.getJSONObject(thumbs.length() - 1).optString("url")
                    } else null

                    songs.add(
                        Song(
                            id = "yt_$vId",
                            title = decodeHtmlEntities(title),
                            artist = artist,
                            album = "YouTube Music",
                            artworkUri = artworkUri,
                            mediaUri = null,
                            durationMs = durationMs,
                            isPlayable = true,
                            provider = AudioSourceProvider.YOUTUBE_METADATA,
                            youtubeVideoId = vId
                        )
                    )
                }
            }
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error parsing related songs", e)
        }
        return songs.distinctBy { it.id }
    }

    private fun parseSearchResult(jsonStr: String, query: String): SearchResult {
        val songs = mutableListOf<Song>()

        try {
            val root = JSONObject(jsonStr)
            val tabs = root.optJSONObject("contents")
                ?.optJSONObject("tabbedSearchResultsRenderer")
                ?.optJSONArray("tabs") ?: return SearchResult(query = query)

            if (tabs.length() == 0) return SearchResult(query = query)
            val sections = tabs.getJSONObject(0)
                .optJSONObject("tabRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents") ?: return SearchResult(query = query)

            for (s in 0 until sections.length()) {
                val sec = sections.getJSONObject(s)
                val items = mutableListOf<JSONObject>()

                if (sec.has("musicShelfRenderer")) {
                    val shelf = sec.getJSONObject("musicShelfRenderer")
                    val shelfItems = shelf.optJSONArray("contents")
                    if (shelfItems != null) {
                        for (j in 0 until shelfItems.length()) {
                            items.add(shelfItems.getJSONObject(j))
                        }
                    }
                }
                if (sec.has("musicCardShelfRenderer")) {
                    val cardShelf = sec.getJSONObject("musicCardShelfRenderer")
                    val contents = cardShelf.optJSONArray("contents")
                    if (contents != null) {
                        for (i in 0 until contents.length()) {
                            items.add(contents.getJSONObject(i))
                        }
                    }
                }
                if (sec.has("itemSectionRenderer")) {
                    val itemSec = sec.getJSONObject("itemSectionRenderer")
                    val secContents = itemSec.optJSONArray("contents")
                    if (secContents != null) {
                        for (i in 0 until secContents.length()) {
                            val c = secContents.getJSONObject(i)
                            if (c.has("musicShelfRenderer")) {
                                val shelf = c.getJSONObject("musicShelfRenderer")
                                val shelfItems = shelf.optJSONArray("contents")
                                if (shelfItems != null) {
                                    for (j in 0 until shelfItems.length()) {
                                        items.add(shelfItems.getJSONObject(j))
                                    }
                                }
                            } else if (c.has("musicResponsiveListItemRenderer")) {
                                items.add(c)
                            }
                        }
                    }
                }

                for (item in items) {
                    val mrlir = item.optJSONObject("musicResponsiveListItemRenderer") ?: continue
                    parseResponsiveListItem(mrlir, fallbackArtist = query)?.let { songs.add(it) }
                }
            }

            val distinctSongs = songs.distinctBy { it.id }
            val distinctArtists = distinctSongs.map { it.artist }.distinct().map {
                Artist(id = "yt_artist_$it", name = it, imageUrl = null)
            }
            val distinctAlbums = distinctSongs.map { it.album }.filter { it.isNotBlank() }.distinct().map {
                Album(id = "yt_album_$it", title = it, artist = "", artworkUri = null)
            }

            return SearchResult(
                songs = distinctSongs,
                artists = distinctArtists,
                albums = distinctAlbums,
                query = query
            )
        } catch (e: Exception) {
            safeLog("InnerTubeClient", "Error parsing search result", e)
            return SearchResult(query = query)
        }
    }

    private fun joinRuns(runs: JSONArray?): String {
        if (runs == null || runs.length() == 0) return ""
        val sb = StringBuilder()
        for (r in 0 until runs.length()) {
            sb.append(runs.getJSONObject(r).optString("text"))
        }
        return sb.toString().trim()
    }

    private fun extractText(col: JSONObject): String {
        val runs = col.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs") ?: return ""
        return joinRuns(runs)
    }

    private fun extractRuns(col: JSONObject): List<String> {
        val runs = col.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs") ?: return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until runs.length()) {
            val text = runs.getJSONObject(i).optString("text").trim()
            if (text.isNotEmpty()) {
                list.add(text)
            }
        }
        return list
    }

    private fun decodeHtmlEntities(input: String): String {
        return input.replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
    }

    private fun parseDuration(timeStr: String): Long {
        val parts = timeStr.split(":")
        return try {
            when (parts.size) {
                2 -> (parts[0].toLong() * 60 + parts[1].toLong()) * 1000L
                3 -> (parts[0].toLong() * 3600 + parts[1].toLong() * 60 + parts[2].toLong()) * 1000L
                else -> 0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    private fun safeLog(tag: String, message: String, throwable: Throwable? = null) {
        try {
            if (throwable != null) {
                Log.e(tag, message, throwable)
            } else {
                Log.e(tag, message)
            }
        } catch (_: Throwable) {
            // Avoid crashing in local unit tests where Log is not mocked
        }
    }
}
