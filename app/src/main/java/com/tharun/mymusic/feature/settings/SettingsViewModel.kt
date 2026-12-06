package com.tharun.mymusic.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tharun.mymusic.BuildConfig
import com.tharun.mymusic.core.theme.ThemeMode
import com.tharun.mymusic.data.remote.discovery.YouTubeDiscoveryProvider
import com.tharun.mymusic.data.remote.youtube.YouTubeAccountAuthHelper
import com.tharun.mymusic.data.repository.PlaylistRepositoryImpl
import com.tharun.mymusic.data.repository.SongRepositoryImpl
import com.tharun.mymusic.domain.model.YouTubeAccount
import com.tharun.mymusic.domain.repository.MusicDiscoveryRepository
import com.tharun.mymusic.domain.repository.RecentlyPlayedRepository
import com.tharun.mymusic.domain.repository.SearchHistoryRepository
import com.tharun.mymusic.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val youtubeApiKey: String = "",
    val hasBuildConfigKey: Boolean = BuildConfig.YOUTUBE_API_KEY.isNotBlank(),
    val youtubeAccount: YouTubeAccount = YouTubeAccount(),
    val isSyncingAccount: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
    private val recentlyPlayedRepository: RecentlyPlayedRepository,
    private val songRepository: SongRepositoryImpl,
    private val playlistRepository: PlaylistRepositoryImpl,
    private val youTubeDiscoveryProvider: YouTubeDiscoveryProvider,
    private val musicDiscoveryRepository: MusicDiscoveryRepository
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    private val _isSyncingAccount = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.themeMode,
        preferencesRepository.youtubeApiKey,
        preferencesRepository.youtubeAccount,
        _isSyncingAccount,
        _message
    ) { theme, apiKey, account, isSyncing, msg ->
        SettingsUiState(
            themeMode = theme,
            youtubeApiKey = apiKey,
            hasBuildConfigKey = BuildConfig.YOUTUBE_API_KEY.isNotBlank(),
            youtubeAccount = account,
            isSyncingAccount = isSyncing,
            message = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun saveYouTubeApiKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.setYoutubeApiKey(key.trim())
            _message.value = "YouTube API key updated successfully"
        }
    }

    fun linkYouTubeAccount(cookie: String, visitorData: String = "") {
        val cleanCookie = cookie.trim()
        if (cleanCookie.isBlank()) {
            _message.value = "No YouTube session cookie found. Please sign in first."
            return
        }

        viewModelScope.launch {
            _isSyncingAccount.value = true
            try {
                val fetched = youTubeDiscoveryProvider.fetchAccountInfo(cleanCookie, visitorData.trim())
                val account = when {
                    fetched != null -> fetched
                    YouTubeAccountAuthHelper.hasValidSessionCookie(cleanCookie) -> YouTubeAccount(
                        isLinked = true,
                        accountName = "YouTube Music Account",
                        accountHandle = "Linked session",
                        cookie = cleanCookie,
                        visitorData = visitorData.trim()
                    )
                    else -> null
                }

                if (account == null) {
                    _message.value = "Could not verify YouTube sign-in. Please complete login and try again."
                    return@launch
                }

                preferencesRepository.saveYouTubeAccount(account)
                val syncedCount = musicDiscoveryRepository.syncYouTubeAccountData()
                _message.value = if (syncedCount > 0) {
                    "Linked ${account.accountName} • Synced $syncedCount personalized tracks"
                } else {
                    "Linked ${account.accountName} • Recommendations will match your taste"
                }
            } catch (e: Exception) {
                _message.value = "Failed to link YouTube account: ${e.message ?: "Unknown error"}"
            } finally {
                _isSyncingAccount.value = false
            }
        }
    }

    fun syncYouTubeAccount() {
        viewModelScope.launch {
            _isSyncingAccount.value = true
            try {
                val syncedCount = musicDiscoveryRepository.syncYouTubeAccountData()
                _message.value = if (syncedCount > 0) {
                    "Synced $syncedCount tracks from your YouTube history & taste"
                } else {
                    "YouTube taste refreshed"
                }
            } catch (e: Exception) {
                _message.value = "Sync failed: ${e.message ?: "Check network connection"}"
            } finally {
                _isSyncingAccount.value = false
            }
        }
    }

    fun unlinkYouTubeAccount() {
        viewModelScope.launch {
            musicDiscoveryRepository.clearYouTubeSyncedPlaylists()
            preferencesRepository.clearYouTubeAccount()
            _message.value = "YouTube account unlinked"
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            searchHistoryRepository.clearSearchHistory()
            _message.value = "Search history cleared"
        }
    }

    fun clearRecentlyPlayed() {
        viewModelScope.launch {
            recentlyPlayedRepository.clearHistory()
            _message.value = "Playback history cleared"
        }
    }

    fun reseedSampleData() {
        viewModelScope.launch {
            songRepository.seedSampleCatalogIfEmpty()
            playlistRepository.seedSamplePlaylistsIfEmpty()
            _message.value = "Sample catalog reloaded"
        }
    }

    fun dismissMessage() {
        _message.value = null
    }
}
