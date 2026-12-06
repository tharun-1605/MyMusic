package com.tharun.mymusic.feature.settings

import app.cash.turbine.test
import com.tharun.mymusic.core.theme.ThemeMode
import com.tharun.mymusic.data.remote.discovery.YouTubeDiscoveryProvider
import com.tharun.mymusic.data.repository.PlaylistRepositoryImpl
import com.tharun.mymusic.data.repository.SongRepositoryImpl
import com.tharun.mymusic.domain.model.YouTubeAccount
import com.tharun.mymusic.domain.repository.MusicDiscoveryRepository
import com.tharun.mymusic.domain.repository.RecentlyPlayedRepository
import com.tharun.mymusic.domain.repository.SearchHistoryRepository
import com.tharun.mymusic.domain.repository.UserPreferencesRepository
import com.tharun.mymusic.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val preferencesRepo = mockk<UserPreferencesRepository>(relaxed = true)
    private val searchHistoryRepo = mockk<SearchHistoryRepository>(relaxed = true)
    private val recentlyPlayedRepo = mockk<RecentlyPlayedRepository>(relaxed = true)
    private val songRepo = mockk<SongRepositoryImpl>(relaxed = true)
    private val playlistRepo = mockk<PlaylistRepositoryImpl>(relaxed = true)
    private val ytDiscoveryProvider = mockk<YouTubeDiscoveryProvider>(relaxed = true)
    private val musicDiscoveryRepo = mockk<MusicDiscoveryRepository>(relaxed = true)

    private val accountFlow = MutableStateFlow(YouTubeAccount())

    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        every { preferencesRepo.themeMode } returns flowOf(ThemeMode.DARK)
        every { preferencesRepo.youtubeApiKey } returns flowOf("")
        every { preferencesRepo.youtubeAccount } returns accountFlow

        viewModel = SettingsViewModel(
            preferencesRepository = preferencesRepo,
            searchHistoryRepository = searchHistoryRepo,
            recentlyPlayedRepository = recentlyPlayedRepo,
            songRepository = songRepo,
            playlistRepository = playlistRepo,
            youTubeDiscoveryProvider = ytDiscoveryProvider,
            musicDiscoveryRepository = musicDiscoveryRepo
        )
    }

    @Test
    fun `linkYouTubeAccount fetches profile, persists account, and syncs taste`() = runTest {
        val fetched = YouTubeAccount(
            isLinked = true,
            accountName = "Tharun",
            accountHandle = "@tharun",
            cookie = "SID=1; SAPISID=2"
        )
        coEvery { ytDiscoveryProvider.fetchAccountInfo("SID=1; SAPISID=2", "") } returns fetched
        coEvery { musicDiscoveryRepo.syncYouTubeAccountData() } returns 12

        viewModel.uiState.test {
            awaitItem() // initial
            viewModel.linkYouTubeAccount("SID=1; SAPISID=2")
            val updated = expectMostRecentItem()
            coVerify(exactly = 1) { preferencesRepo.saveYouTubeAccount(fetched) }
            coVerify(exactly = 1) { musicDiscoveryRepo.syncYouTubeAccountData() }
            assertTrue(updated.message?.contains("Linked Tharun") == true)
        }
    }

    @Test
    fun `linkYouTubeAccount rejects blank cookie`() = runTest {
        viewModel.uiState.test {
            awaitItem() // initial
            viewModel.linkYouTubeAccount("   ")
            val updated = expectMostRecentItem()
            coVerify(exactly = 0) { preferencesRepo.saveYouTubeAccount(any()) }
            assertTrue(updated.message?.contains("No YouTube session cookie") == true)
        }
    }

    @Test
    fun `unlinkYouTubeAccount clears persisted account`() = runTest {
        accountFlow.value = YouTubeAccount(isLinked = true, accountName = "Tharun", cookie = "SID=1; SAPISID=2")

        viewModel.uiState.test {
            awaitItem()
            viewModel.unlinkYouTubeAccount()
            val updated = expectMostRecentItem()
            coVerify(exactly = 1) { musicDiscoveryRepo.clearYouTubeSyncedPlaylists() }
            coVerify(exactly = 1) { preferencesRepo.clearYouTubeAccount() }
            assertEquals("YouTube account unlinked", updated.message)
        }
    }

    @Test
    fun `uiState reflects linked YouTubeAccount updates`() = runTest {
        viewModel.uiState.test {
            val initial = awaitItem()
            assertFalse(initial.youtubeAccount.isLinked)

            accountFlow.value = YouTubeAccount(
                isLinked = true,
                accountName = "Tharun",
                cookie = "SID=1; SAPISID=2"
            )
            val updated = awaitItem()
            assertTrue(updated.youtubeAccount.isLinked)
            assertEquals("Tharun", updated.youtubeAccount.accountName)
        }
    }
}
