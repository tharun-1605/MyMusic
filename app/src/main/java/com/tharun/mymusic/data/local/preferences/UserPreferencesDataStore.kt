package com.tharun.mymusic.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tharun.mymusic.core.theme.ThemeMode
import com.tharun.mymusic.domain.model.EqualizerConfig
import com.tharun.mymusic.domain.model.EqualizerPreset
import com.tharun.mymusic.domain.model.YouTubeAccount
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mymusic_preferences")

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.dataStore
    private val json = Json { ignoreUnknownKeys = true }

    object PreferencesKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val EQUALIZER_ENABLED = booleanPreferencesKey("equalizer_enabled")
        val EQUALIZER_PRESET = stringPreferencesKey("equalizer_preset")
        val EQUALIZER_BASS = intPreferencesKey("equalizer_bass")
        val EQUALIZER_VIRTUALIZER = intPreferencesKey("equalizer_virtualizer")
        val EQUALIZER_BANDS = stringPreferencesKey("equalizer_bands")
        val YOUTUBE_API_KEY = stringPreferencesKey("youtube_api_key")
        val LAST_PLAYED_SONG_ID = stringPreferencesKey("last_played_song_id")
        val LAST_PLAYED_POSITION = longPreferencesKey("last_played_position")
        val YT_ACCOUNT_LINKED = booleanPreferencesKey("yt_account_linked")
        val YT_ACCOUNT_NAME = stringPreferencesKey("yt_account_name")
        val YT_ACCOUNT_HANDLE = stringPreferencesKey("yt_account_handle")
        val YT_ACCOUNT_AVATAR = stringPreferencesKey("yt_account_avatar")
        val YT_ACCOUNT_COOKIE = stringPreferencesKey("yt_account_cookie")
        val YT_ACCOUNT_VISITOR_DATA = stringPreferencesKey("yt_account_visitor_data")
        val YT_SYNCED_PLAYLISTS_MAP = stringPreferencesKey("yt_synced_playlists_map")
    }

    val themeMode: Flow<ThemeMode> = dataStore.data.map { preferences ->
        val modeStr = preferences[PreferencesKeys.THEME_MODE] ?: ThemeMode.DARK.name
        try {
            ThemeMode.valueOf(modeStr)
        } catch (_: Exception) {
            ThemeMode.DARK
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_MODE] = mode.name
        }
    }

    val equalizerConfig: Flow<EqualizerConfig> = dataStore.data.map { preferences ->
        val isEnabled = preferences[PreferencesKeys.EQUALIZER_ENABLED] ?: false
        val presetStr = preferences[PreferencesKeys.EQUALIZER_PRESET] ?: EqualizerPreset.NORMAL.name
        val preset = try {
            EqualizerPreset.valueOf(presetStr)
        } catch (_: Exception) {
            EqualizerPreset.NORMAL
        }
        val bass = preferences[PreferencesKeys.EQUALIZER_BASS] ?: 0
        val virt = preferences[PreferencesKeys.EQUALIZER_VIRTUALIZER] ?: 0
        val bandsJson = preferences[PreferencesKeys.EQUALIZER_BANDS]
        val bandsMap: Map<Int, Int> = if (!bandsJson.isNullOrBlank()) {
            try {
                json.decodeFromString<Map<Int, Int>>(bandsJson)
            } catch (_: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }

        EqualizerConfig(
            isEnabled = isEnabled,
            preset = preset,
            bassBoostLevel = bass,
            virtualizerLevel = virt,
            bandLevels = bandsMap
        )
    }

    suspend fun saveEqualizerConfig(config: EqualizerConfig) {
        val bandsJson = json.encodeToString(config.bandLevels)
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.EQUALIZER_ENABLED] = config.isEnabled
            preferences[PreferencesKeys.EQUALIZER_PRESET] = config.preset.name
            preferences[PreferencesKeys.EQUALIZER_BASS] = config.bassBoostLevel
            preferences[PreferencesKeys.EQUALIZER_VIRTUALIZER] = config.virtualizerLevel
            preferences[PreferencesKeys.EQUALIZER_BANDS] = bandsJson
        }
    }

    val youtubeApiKey: Flow<String> = dataStore.data.map { preferences ->
        preferences[PreferencesKeys.YOUTUBE_API_KEY] ?: ""
    }

    suspend fun setYoutubeApiKey(key: String) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.YOUTUBE_API_KEY] = key
        }
    }

    val lastPlayedSongId: Flow<String?> = dataStore.data.map { preferences ->
        preferences[PreferencesKeys.LAST_PLAYED_SONG_ID]
    }

    val lastPlayedPosition: Flow<Long> = dataStore.data.map { preferences ->
        preferences[PreferencesKeys.LAST_PLAYED_POSITION] ?: 0L
    }

    suspend fun saveLastPlayedState(songId: String, positionMs: Long) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_PLAYED_SONG_ID] = songId
            preferences[PreferencesKeys.LAST_PLAYED_POSITION] = positionMs
        }
    }

    val youtubeAccount: Flow<YouTubeAccount> = dataStore.data.map { preferences ->
        val cookie = preferences[PreferencesKeys.YT_ACCOUNT_COOKIE] ?: ""
        val isLinked = (preferences[PreferencesKeys.YT_ACCOUNT_LINKED] ?: false) && cookie.isNotBlank()
        YouTubeAccount(
            isLinked = isLinked,
            accountName = preferences[PreferencesKeys.YT_ACCOUNT_NAME] ?: "",
            accountHandle = preferences[PreferencesKeys.YT_ACCOUNT_HANDLE] ?: "",
            avatarUrl = preferences[PreferencesKeys.YT_ACCOUNT_AVATAR]?.takeIf { it.isNotBlank() },
            cookie = cookie,
            visitorData = preferences[PreferencesKeys.YT_ACCOUNT_VISITOR_DATA] ?: ""
        )
    }

    suspend fun saveYouTubeAccount(account: YouTubeAccount) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.YT_ACCOUNT_LINKED] = account.isLinked && account.cookie.isNotBlank()
            preferences[PreferencesKeys.YT_ACCOUNT_NAME] = account.accountName
            preferences[PreferencesKeys.YT_ACCOUNT_HANDLE] = account.accountHandle
            preferences[PreferencesKeys.YT_ACCOUNT_AVATAR] = account.avatarUrl ?: ""
            preferences[PreferencesKeys.YT_ACCOUNT_COOKIE] = account.cookie
            preferences[PreferencesKeys.YT_ACCOUNT_VISITOR_DATA] = account.visitorData
        }
    }

    suspend fun clearYouTubeAccount() {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.YT_ACCOUNT_LINKED] = false
            preferences[PreferencesKeys.YT_ACCOUNT_NAME] = ""
            preferences[PreferencesKeys.YT_ACCOUNT_HANDLE] = ""
            preferences[PreferencesKeys.YT_ACCOUNT_AVATAR] = ""
            preferences[PreferencesKeys.YT_ACCOUNT_COOKIE] = ""
            preferences[PreferencesKeys.YT_ACCOUNT_VISITOR_DATA] = ""
        }
    }

    suspend fun getYouTubePlaylistMap(): Map<String, Long> {
        val raw = dataStore.data.first()[PreferencesKeys.YT_SYNCED_PLAYLISTS_MAP]
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString<Map<String, Long>>(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun saveYouTubePlaylistMap(map: Map<String, Long>) {
        val raw = json.encodeToString(map)
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.YT_SYNCED_PLAYLISTS_MAP] = raw
        }
    }

    suspend fun clearYouTubePlaylistMap() {
        dataStore.edit { preferences ->
            preferences.remove(PreferencesKeys.YT_SYNCED_PLAYLISTS_MAP)
        }
    }
}
