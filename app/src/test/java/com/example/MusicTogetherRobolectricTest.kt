package com.example

import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.model.MusicRoomRecord
import com.example.music.MusicSourceType
import com.example.music.MusicTogetherForegroundService
import com.example.music.MusicTogetherUiState
import com.example.music.MusicTrack
import com.example.music.SyncedYouTubePlaylist
import com.example.music.YOUTUBE_LIKED_PLAYLIST_ID
import com.example.music.YouTubeAccountSyncState
import com.example.music.YouTubeLibraryItem
import com.example.music.YouTubeMusicWebHost
import com.example.ui.screens.GlobalMusicMiniPlayerBar
import com.example.ui.screens.MusicTogetherStudioContent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MusicTogetherRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleTrack = MusicTrack(
        id = "yt_BddP6PYo2gs",
        title = "Kesariya",
        artist = "Arijit Singh",
        artworkUrl = "",
        streamUrl = "yt://BddP6PYo2gs",
        sourceType = MusicSourceType.YOUTUBE,
        durationSec = 268L,
        bitrateKbps = 128,
        liveStream = false,
        addedByName = "Pooja",
        addedByUid = "uid_pooja"
    )

    @After
    fun tearDown() {
        YouTubeMusicWebHost.destroy()
    }

    @Test
    fun `YouTube and Music studio renders live WebView, Join Jam banner, Stop button, and mode toggle`() {
        var backClicked = false
        var joinClicked = false
        var stopClicked = false

        val ytState = MusicTogetherUiState(
            activeRoom = MusicRoomRecord(
                id = "room_ytm",
                status = "ACTIVE",
                currentTrackId = sampleTrack.id,
                currentTrackTitle = sampleTrack.title,
                currentStreamUrl = sampleTrack.streamUrl,
                sourceType = "YOUTUBE",
                updatedByUid = "uid_pooja",
                updatedByName = "Pooja"
            ),
            currentUserId = "uid_gourav",
            currentTrack = sampleTrack,
            isWebPlayerMode = true,
            isPlaying = false,
            lastActionByName = "Pooja",
            lastActionByUid = "uid_pooja"
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = ytState,
                    isLinked = true,
                    isHindi = false,
                    friendName = "Pooja",
                    onBack = { backClicked = true },
                    onOpenSettings = {},
                    onJoinFriendActiveMusic = { joinClicked = true },
                    onStopSession = { stopClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Live full YouTube stage & mode switcher controls exist
        composeTestRule.onNodeWithTag("ytm_connected_webview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_mode_video_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_mode_feel_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ytm_web_back_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ytm_web_home_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_join_friend_banner_ytm").assertIsDisplayed()

        // Interactions dispatch cleanly
        composeTestRule.onNodeWithTag("music_join_friend_btn_ytm").performClick()
        composeTestRule.onNodeWithTag("music_stop_btn").performClick()
        composeTestRule.onNodeWithTag("divya_music_back_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(joinClicked)
        assertTrue(stopClicked)
        assertTrue(backClicked)
    }

    @Test
    fun `Music Feel mode renders audio player controls, seek buttons, and YouTube search without stopping playback`() {
        var toggled = false
        var nextClicked = false
        var prevClicked = false
        val seekTargets = mutableListOf<Long>()
        var searchedQuery = ""

        val activeState = MusicTogetherUiState(
            currentUserId = "uid_gourav",
            currentTrack = sampleTrack,
            isPlaying = true,
            isWebPlayerMode = true,
            currentPositionMs = 45_000L,
            durationMs = 268_000L,
            isLinkedWithFriend = true
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = activeState,
                    isLinked = true,
                    isHindi = false,
                    friendName = "Pooja",
                    onBack = {},
                    onOpenSettings = {},
                    onJoinFriendActiveMusic = {},
                    onStopSession = {},
                    onTogglePlayPause = { toggled = true },
                    onSeekTo = { seekTargets.add(it) },
                    onSkipNext = { nextClicked = true },
                    onSkipPrevious = { prevClicked = true },
                    onSearchQuery = { searchedQuery = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch into Music Feel mode
        composeTestRule.onNodeWithTag("music_mode_feel_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("music_feel_stage").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kesariya").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Arijit Singh").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("music_feel_play_pause_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("music_feel_rewind_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("music_feel_forward_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("music_feel_prev_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("music_feel_next_btn").performScrollTo().performClick()

        // Search directly from Music Feel stage jumps back to YouTube search results
        composeTestRule.onNodeWithTag("yt_music_feel_search_input").performScrollTo().performTextInput("Tum Hi Ho")
        composeTestRule.onNodeWithTag("yt_music_feel_search_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue(toggled)
        assertTrue(prevClicked)
        assertTrue(nextClicked)
        assertEquals(listOf(35_000L, 55_000L), seekTargets)
        assertEquals("Tum Hi Ho", searchedQuery)
    }

    @Test
    fun `solo YouTube screen shows Reload button and clickable Link Friend header pill`() {
        var openSettingsClicked = false

        val idleState = MusicTogetherUiState(
            currentUserId = "uid_gourav",
            isLinkedWithFriend = false,
            isPlaying = false,
            isWebPlayerMode = false
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = idleState,
                    isLinked = false,
                    isHindi = false,
                    friendName = "Friend",
                    onBack = {},
                    onOpenSettings = { openSettingsClicked = true },
                    onJoinFriendActiveMusic = {},
                    onStopSession = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ytm_connected_webview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ytm_web_reload_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_link_friend_pill").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(openSettingsClicked)
    }

    @Test
    fun `global mini player bar renders active background track and dispatches all actions`() {
        var opened = false
        var toggled = false
        var skipped = false
        var stopped = false

        val activeState = MusicTogetherUiState(
            currentTrack = sampleTrack,
            isPlaying = true,
            isWebPlayerMode = true,
            isBackgroundServiceActive = true
        )

        composeTestRule.setContent {
            MaterialTheme {
                GlobalMusicMiniPlayerBar(
                    music = activeState,
                    isHindi = false,
                    onOpenMusicTogether = { opened = true },
                    onTogglePlayPause = { toggled = true },
                    onSkipNext = { skipped = true },
                    onStop = { stopped = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Kesariya").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("mini_music_play_pause_btn").performClick()
        composeTestRule.onNodeWithTag("mini_music_next_btn").performClick()
        composeTestRule.onNodeWithTag("mini_music_stop_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(opened)
        assertTrue(toggled)
        assertTrue(skipped)
        assertTrue(stopped)
    }

    @Test
    fun `MusicTogetherForegroundService handles web keep-alive, seek, and lock-screen transport events cleanly`() {
        val events = mutableListOf<String>()
        MusicTogetherForegroundService.onTransportTogglePlayPause = { events.add("toggle") }
        MusicTogetherForegroundService.onTransportNext = { events.add("next") }
        MusicTogetherForegroundService.onTransportPrev = { events.add("prev") }
        MusicTogetherForegroundService.onTransportSeekTo = { pos -> events.add("seek:$pos") }
        MusicTogetherForegroundService.onTransportStop = { events.add("stop") }

        val controller = Robolectric.buildService(MusicTogetherForegroundService::class.java).create()
        val service = controller.get()

        val keepAliveIntent = Intent(MusicTogetherForegroundService.ACTION_KEEP_ALIVE_WEB_PLAYER).apply {
            putExtra(MusicTogetherForegroundService.EXTRA_TRACK_ID, sampleTrack.id)
            putExtra(MusicTogetherForegroundService.EXTRA_TITLE, sampleTrack.title)
            putExtra(MusicTogetherForegroundService.EXTRA_ARTIST, sampleTrack.artist)
            putExtra(MusicTogetherForegroundService.EXTRA_AUTO_PLAY, true)
            putExtra(MusicTogetherForegroundService.EXTRA_START_POS_MS, 15_000L)
            putExtra(MusicTogetherForegroundService.EXTRA_DURATION_MS, 268_000L)
        }
        service.onStartCommand(keepAliveIntent, 0, 1)
        assertTrue(MusicTogetherForegroundService.playbackState.value.isWebKeepAlive)
        assertTrue(MusicTogetherForegroundService.playbackState.value.isPlaying)
        assertEquals("Kesariya", MusicTogetherForegroundService.playbackState.value.title)

        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_TOGGLE_PLAY_PAUSE), 0, 2)
        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_NEXT), 0, 3)
        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_PREV), 0, 4)
        service.onStartCommand(
            Intent(MusicTogetherForegroundService.ACTION_SEEK).apply {
                putExtra(MusicTogetherForegroundService.EXTRA_SEEK_POS_MS, 42_000L)
            },
            0,
            5
        )
        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_STOP), 0, 6)
        controller.destroy()

        MusicTogetherForegroundService.onTransportTogglePlayPause = null
        MusicTogetherForegroundService.onTransportNext = null
        MusicTogetherForegroundService.onTransportPrev = null
        MusicTogetherForegroundService.onTransportSeekTo = null
        MusicTogetherForegroundService.onTransportStop = null

        assertEquals(listOf("toggle", "next", "prev", "seek:42000", "stop"), events)
        assertFalse(MusicTogetherForegroundService.playbackState.value.isPlaying)
        assertFalse(MusicTogetherForegroundService.playbackState.value.serviceRunning)
    }

    @Test
    fun `My Library tab displays connected OAuth status, error banner, liked songs, and saved playlists`() {
        val clickedActions = mutableListOf<String>()
        val syncedPlaylist = SyncedYouTubePlaylist(
            id = "PLabc1234567890",
            title = "Evening Arijit Mix",
            thumbnailUrl = "https://i.ytimg.com/vi/BddP6PYo2gs/hqdefault.jpg",
            subtitle = "18 videos",
            itemCount = 18
        )
        val state = MusicTogetherUiState(
            currentUserId = "u1",
            isLinkedWithFriend = true,
            youTubeAccountSync = YouTubeAccountSyncState(
                signedIn = true,
                hasOAuthAccess = true,
                accountName = "Rahul",
                firebaseEmail = "rahul@gmail.com",
                isUsingOfflineCache = true,
                errorMessage = "YouTube Data API daily quota reached. Showing cached library."
            ),
            syncedYouTubePlaylists = listOf(syncedPlaylist)
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = state,
                    isLinked = true,
                    isHindi = false,
                    friendName = "Priya",
                    onBack = {},
                    onOpenSettings = {},
                    onJoinFriendActiveMusic = {},
                    onStopSession = {},
                    onConnectOrSyncYouTubeLibrary = { clickedActions.add("sync") },
                    onDisconnectYouTubeLibrary = { clickedActions.add("disconnect") },
                    onOpenSyncedPlaylist = { id, title -> clickedActions.add("playlist:$id:$title") },
                    onOpenYouTubeSection = { url -> clickedActions.add("section:$url") }
                )
            }
        }

        // Open My Library tab
        composeTestRule.onNodeWithTag("music_mode_library_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("yt_library_account_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("rahul@gmail.com").assertIsDisplayed()
        composeTestRule.onNodeWithTag("yt_library_error_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("yt_section_liked_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("yt_synced_playlist_card_PLabc1234567890").performScrollTo().assertIsDisplayed()

        // Tap Sync Now -> triggers callback and stays on Library tab
        composeTestRule.onNodeWithTag("yt_sync_library_btn").performScrollTo().performClick()
        assertTrue(clickedActions.contains("sync"))

        // Tap Disconnect -> triggers callback
        composeTestRule.onNodeWithTag("yt_disconnect_account_btn").performScrollTo().performClick()
        assertTrue(clickedActions.contains("disconnect"))

        // Tap Liked Songs -> opens LL drill-down via official API / Room cache
        composeTestRule.onNodeWithTag("yt_section_liked_btn").performScrollTo().performClick()
        assertTrue(clickedActions.any { it.startsWith("playlist:$YOUTUBE_LIKED_PLAYLIST_ID:") })

        // Tap saved playlist -> opens playlist items drill-down
        composeTestRule.onNodeWithTag("yt_synced_playlist_card_PLabc1234567890").performScrollTo().performClick()
        assertTrue(clickedActions.contains("playlist:PLabc1234567890:Evening Arijit Mix"))
    }

    @Test
    fun `My Library drill-down displays cached playlist items and plays tapped video`() {
        var playedVideoId = ""
        var backClosed = false
        val item = YouTubeLibraryItem(
            videoId = "BddP6PYo2gs",
            title = "Kesariya Official",
            channelTitle = "Sony Music India",
            thumbnailUrl = "https://i.ytimg.com/vi/BddP6PYo2gs/hqdefault.jpg",
            position = 0
        )
        val state = MusicTogetherUiState(
            currentUserId = "u1",
            youTubeAccountSync = YouTubeAccountSyncState(
                signedIn = true,
                hasOAuthAccess = false,
                isUsingOfflineCache = true,
                selectedPlaylistId = "PLabc1234567890",
                selectedPlaylistTitle = "Road Trip Hits",
                selectedPlaylistItems = listOf(item)
            )
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = state,
                    isLinked = false,
                    isHindi = false,
                    friendName = "Friend",
                    onBack = {},
                    onOpenSettings = {},
                    onJoinFriendActiveMusic = {},
                    onStopSession = {},
                    onCloseSelectedPlaylist = { backClosed = true },
                    onPlayLibraryItem = { playedVideoId = it.videoId }
                )
            }
        }

        composeTestRule.onNodeWithTag("music_mode_library_btn").performClick()
        composeTestRule.onNodeWithText("Road Trip Hits").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kesariya Official").assertIsDisplayed()
        composeTestRule.onNodeWithTag("yt_playlist_items_back_btn").performClick()
        assertTrue(backClosed)

        composeTestRule.onNodeWithTag("yt_library_item_BddP6PYo2gs").performClick()
        assertEquals("BddP6PYo2gs", playedVideoId)
    }

    @Test
    fun `My Library drill-down error banner provides Retry and Open in YouTube Tab fallbacks`() {
        var retriedPlaylist = ""
        var openedSectionUrl = ""

        val state = MusicTogetherUiState(
            currentUserId = "u1",
            youTubeAccountSync = YouTubeAccountSyncState(
                signedIn = true,
                hasOAuthAccess = false,
                selectedPlaylistId = YOUTUBE_LIKED_PLAYLIST_ID,
                selectedPlaylistTitle = "Liked Songs & Videos",
                selectedPlaylistItems = emptyList(),
                itemsErrorMessage = "OAuth SHA-1 or YouTube Data API v3 is not configured in Google Cloud Console (code 10)."
            )
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = state,
                    isLinked = false,
                    isHindi = false,
                    friendName = "Friend",
                    onBack = {},
                    onOpenSettings = {},
                    onJoinFriendActiveMusic = {},
                    onStopSession = {},
                    onOpenSyncedPlaylist = { id, _ -> retriedPlaylist = id },
                    onOpenYouTubeSection = { url -> openedSectionUrl = url }
                )
            }
        }

        composeTestRule.onNodeWithTag("music_mode_library_btn").performClick()
        composeTestRule.onNodeWithTag("yt_playlist_items_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("yt_playlist_items_retry_btn").assertIsDisplayed().performClick()
        assertEquals(YOUTUBE_LIKED_PLAYLIST_ID, retriedPlaylist)

        composeTestRule.onNodeWithTag("yt_playlist_items_open_web_btn").assertIsDisplayed().performClick()
        assertEquals("https://m.youtube.com/playlist?list=LL", openedSectionUrl)
    }
}
