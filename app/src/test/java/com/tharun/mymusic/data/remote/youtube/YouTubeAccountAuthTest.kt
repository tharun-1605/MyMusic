package com.tharun.mymusic.data.remote.youtube

import com.tharun.mymusic.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeAccountAuthTest {

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.IO
        override val default: CoroutineDispatcher = Dispatchers.Default
        override val unconfined: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun `hasValidSessionCookie validates SAPISID and session cookies`() {
        assertTrue(YouTubeAccountAuthHelper.hasValidSessionCookie("SID=abc; SAPISID=xyz123; HSID=111"))
        assertTrue(YouTubeAccountAuthHelper.hasValidSessionCookie("__Secure-3PAPISID=xyz123; __Secure-3PSID=abc"))
        assertFalse(YouTubeAccountAuthHelper.hasValidSessionCookie("VISITOR_INFO1_LIVE=onlyvisitor"))
        assertFalse(YouTubeAccountAuthHelper.hasValidSessionCookie(""))
    }

    @Test
    fun `buildSapisidHash produces valid SAPISIDHASH format`() {
        val header = YouTubeAccountAuthHelper.buildSapisidHash(
            sapisid = "test_sapisid",
            origin = "https://music.youtube.com",
            timestampSeconds = 1700000000L
        )
        assertTrue(header.startsWith("SAPISIDHASH 1700000000_"))
        val hexPart = header.substringAfter("_")
        assertEquals(40, hexPart.length)
        assertTrue(hexPart.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `parseAccountMenu extracts account name, handle, avatar, and visitorData`() {
        val client = YouTubeMusicInnerTubeClient(OkHttpClient(), testDispatchers)
        val json = """
            {
              "responseContext": { "visitorData": "Cgtabcdef" },
              "actions": [
                {
                  "openPopupAction": {
                    "popup": {
                      "multiPageMenuRenderer": {
                        "header": {
                          "activeAccountHeaderRenderer": {
                            "accountName": { "runs": [{ "text": "Tharun Music" }] },
                            "channelHandle": { "runs": [{ "text": "@tharun" }] },
                            "accountPhoto": {
                              "thumbnails": [
                                { "url": "https://yt3.ggpht.com/small.jpg" },
                                { "url": "https://yt3.ggpht.com/large.jpg" }
                              ]
                            }
                          }
                        }
                      }
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val account = client.parseAccountMenu(json, "SID=1; SAPISID=2")
        assertNotNull(account)
        assertTrue(account!!.isLinked)
        assertEquals("Tharun Music", account.accountName)
        assertEquals("@tharun", account.accountHandle)
        assertEquals("https://yt3.ggpht.com/large.jpg", account.avatarUrl)
        assertEquals("Cgtabcdef", account.visitorData)
    }

    @Test
    fun `parseBrowseSongs extracts both list items and two-row cards while filtering invalid items`() {
        val client = YouTubeMusicInnerTubeClient(OkHttpClient(), testDispatchers)
        val json = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [
                            {
                              "musicCarouselShelfRenderer": {
                                "contents": [
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": { "runs": [{ "text": "Midnight City" }] },
                                      "subtitle": { "runs": [{ "text": "Song" }, { "text": " • " }, { "text": "M83" }] },
                                      "navigationEndpoint": { "watchEndpoint": { "videoId": "dX3k_QDnzHE" } },
                                      "thumbnailRenderer": {
                                        "musicThumbnailRenderer": {
                                          "thumbnail": { "thumbnails": [{ "url": "https://img.youtube.com/1.jpg" }] }
                                        }
                                      }
                                    }
                                  },
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": { "runs": [{ "text": "Album Only Without Watch" }] },
                                      "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_123" } }
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicShelfRenderer": {
                                "contents": [
                                  {
                                    "musicResponsiveListItemRenderer": {
                                      "flexColumns": [
                                        { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Kun Faya Kun" }] } } },
                                        { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "A.R. Rahman" }, { "text": " • " }, { "text": "7:53" }] } } }
                                      ],
                                      "playlistItemData": { "videoId": "T94PHkuydcw" },
                                      "thumbnail": {
                                        "musicThumbnailRenderer": {
                                          "thumbnail": { "thumbnails": [{ "url": "https://img.youtube.com/2.jpg" }] }
                                        }
                                      }
                                    }
                                  }
                                ]
                              }
                            }
                          ]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val songs = client.parseBrowseSongs(json)
        assertEquals(2, songs.size)
        assertEquals("yt_dX3k_QDnzHE", songs[0].id)
        assertEquals("Midnight City", songs[0].title)
        assertEquals("M83", songs[0].artist)
        assertEquals("yt_T94PHkuydcw", songs[1].id)
        assertEquals("Kun Faya Kun", songs[1].title)
        assertEquals("A.R. Rahman", songs[1].artist)
        assertEquals(473000L, songs[1].durationMs)
    }

    @Test
    fun `parseAccountPlaylists extracts valid playlists and skips create button and episodes`() {
        val client = YouTubeMusicInnerTubeClient(OkHttpClient(), testDispatchers)
        val json = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "gridRenderer": {
                              "items": [
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": { "runs": [{ "text": "New playlist" }] },
                                    "navigationEndpoint": { "createPlaylistEndpoint": {} }
                                  }
                                },
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": { "runs": [{ "text": "Liked Music" }] },
                                    "subtitle": { "runs": [{ "text": "Auto playlist" }, { "text": " • " }, { "text": "42 songs" }] },
                                    "navigationEndpoint": { "browseEndpoint": { "browseId": "VLLM" } },
                                    "thumbnailRenderer": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": { "thumbnails": [{ "url": "https://img.youtube.com/lm.jpg" }] }
                                      }
                                    }
                                  }
                                },
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": { "runs": [{ "text": "Workout Mix" }] },
                                    "subtitle": { "runs": [{ "text": "Tharun" }, { "text": " • " }, { "text": "18 tracks" }] },
                                    "navigationEndpoint": { "browseEndpoint": { "browseId": "VLPL12345" } },
                                    "thumbnailRenderer": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": { "thumbnails": [{ "url": "https://img.youtube.com/wm.jpg" }] }
                                      }
                                    }
                                  }
                                },
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": { "runs": [{ "text": "Episodes for Later" }] },
                                    "navigationEndpoint": { "browseEndpoint": { "browseId": "VLSE" } }
                                  }
                                }
                              ]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val playlists = client.parseAccountPlaylists(json)
        assertEquals(2, playlists.size)

        assertEquals("VLLM", playlists[0].browseId)
        assertEquals("LM", playlists[0].playlistId)
        assertEquals("Liked Music", playlists[0].name)
        assertEquals(42, playlists[0].songCount)
        assertEquals("https://img.youtube.com/lm.jpg", playlists[0].artworkUri)

        assertEquals("VLPL12345", playlists[1].browseId)
        assertEquals("PL12345", playlists[1].playlistId)
        assertEquals("Workout Mix", playlists[1].name)
        assertEquals(18, playlists[1].songCount)
        assertEquals("Tharun • 18 tracks", playlists[1].description)
    }
}
