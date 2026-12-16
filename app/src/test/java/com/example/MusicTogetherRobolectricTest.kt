package com.example

import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.MusicRoomRecord
import com.example.music.MusicSourceType
import com.example.music.MusicTogetherForegroundService
import com.example.music.MusicTogetherUiState
import com.example.music.MusicTrack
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
    fun `YouTube Music only screen renders live WebView, Join Jam banner, Stop button, and NO extra tabs`() {
        var backClicked = false
        var joinClicked = false
        var stopClicked = false

        val ytmState = MusicTogetherUiState(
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
                    music = ytmState,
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

        // Pure YouTube Music stage & header controls exist
        composeTestRule.onNodeWithTag("ytm_connected_webview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ytm_web_back_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ytm_web_home_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_join_friend_banner_ytm").assertIsDisplayed()

        // Old Spotify / Explore / Library / Queue tabs are completely removed
        composeTestRule.onNodeWithTag("music_tab_browse").assertDoesNotExist()
        composeTestRule.onNodeWithTag("music_tab_playlists").assertDoesNotExist()
        composeTestRule.onNodeWithTag("music_tab_library").assertDoesNotExist()
        composeTestRule.onNodeWithTag("music_tab_queue").assertDoesNotExist()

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
    fun `solo YouTube Music screen shows Reload button and clickable Link Friend header pill`() {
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
    fun `global mini player bar renders active YouTube Music track and dispatches all actions`() {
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
    fun `MusicTogetherForegroundService handles web keep-alive and lock-screen transport events cleanly`() {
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
        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_STOP), 0, 5)
        controller.destroy()

        MusicTogetherForegroundService.onTransportTogglePlayPause = null
        MusicTogetherForegroundService.onTransportNext = null
        MusicTogetherForegroundService.onTransportPrev = null
        MusicTogetherForegroundService.onTransportSeekTo = null
        MusicTogetherForegroundService.onTransportStop = null

        assertEquals(listOf("toggle", "next", "prev", "stop"), events)
        assertFalse(MusicTogetherForegroundService.playbackState.value.isPlaying)
        assertFalse(MusicTogetherForegroundService.playbackState.value.serviceRunning)
    }
}
