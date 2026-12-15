package com.example

import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.music.MusicCategory
import com.example.music.MusicSourceType
import com.example.music.MusicTogetherForegroundService
import com.example.music.MusicTogetherUiState
import com.example.music.MusicTrack
import com.example.ui.screens.GlobalMusicMiniPlayerBar
import com.example.ui.screens.MusicTogetherStudioContent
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

    private val sampleTrack1 = MusicTrack(
        id = "audius_101",
        title = "Campus Rain Lo-Fi",
        artist = "Midnight Study Beats",
        artworkUrl = "",
        streamUrl = "https://api.audius.co/v1/tracks/101/stream?app_name=Bhindla",
        sourceType = MusicSourceType.AUDIUS,
        durationSec = 210L,
        bitrateKbps = 64,
        liveStream = false,
        addedByName = "Pooja",
        addedByUid = "uid_pooja"
    )

    private val sampleTrack2 = MusicTrack(
        id = "radio_202",
        title = "Bollywood Non-Stop FM",
        artist = "Hindi • AAC",
        artworkUrl = "",
        streamUrl = "https://stream.example.com/bollywood.aac",
        sourceType = MusicSourceType.RADIO,
        durationSec = 0L,
        bitrateKbps = 64,
        liveStream = true,
        addedByName = "Gourav",
        addedByUid = "uid_gourav"
    )

    @Test
    fun `studio UI supports search, data saver, join friend banner, and transport controls`() {
        var dataSaverClicks = 0
        var playPauseClicks = 0
        var nextClicks = 0
        var repeatClicks = 0
        var stopClicks = 0
        var joinFriendClicks = 0
        var searched = false
        var playedTrack: MusicTrack? = null

        val uiState = MusicTogetherUiState(
            activeRoom = com.example.data.model.MusicRoomRecord(
                id = "room_test",
                status = "ACTIVE",
                currentTrackId = sampleTrack1.id,
                currentTrackTitle = sampleTrack1.title,
                currentStreamUrl = sampleTrack1.streamUrl,
                updatedByUid = "uid_pooja",
                updatedByName = "Pooja"
            ),
            currentUserId = "uid_gourav",
            currentTrack = sampleTrack1,
            queue = listOf(sampleTrack1, sampleTrack2),
            queueIndex = 0,
            isPlaying = false,
            isBuffering = false,
            lastActionByName = "Pooja",
            lastActionByUid = "uid_pooja",
            currentPositionMs = 45_000L,
            durationMs = 210_000L,
            repeatMode = "ALL",
            dataSaverEnabled = true,
            searchQuery = "Arijit",
            searchResults = listOf(sampleTrack1, sampleTrack2)
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = uiState,
                    isLinked = true,
                    isHindi = false,
                    friendName = "Pooja",
                    onBack = {},
                    onOpenSettings = {},
                    onEnsureCatalogLoaded = {},
                    onSelectCategory = {},
                    onSearchQueryChange = {},
                    onSearchSubmit = { searched = true },
                    onPlayTrackNow = { playedTrack = it },
                    onAddToQueue = {},
                    onPlayQueueIndex = {},
                    onRemoveFromQueue = {},
                    onTogglePlayPause = { playPauseClicks++ },
                    onSeekTo = {},
                    onSkipNext = { nextClicks++ },
                    onSkipPrevious = {},
                    onCycleRepeat = { repeatClicks++ },
                    onToggleDataSaver = { dataSaverClicks++ },
                    onPlayDirectLink = { _, _ -> },
                    onJoinFriendActiveMusic = { joinFriendClicks++ },
                    onStopSession = { stopClicks++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("music_now_playing_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_join_friend_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_join_friend_btn").performClick()
        composeTestRule.onNodeWithTag("music_data_saver_btn").performClick()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_play_pause_btn"))
        composeTestRule.onNodeWithTag("music_play_pause_btn").performClick()
        composeTestRule.onNodeWithTag("music_next_btn").performClick()
        composeTestRule.onNodeWithTag("music_repeat_btn").performClick()
        composeTestRule.onNodeWithTag("music_stop_btn").performClick()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_search_btn"))
        composeTestRule.onNodeWithTag("music_search_btn").performClick()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_result_row_1"))
        composeTestRule.onNodeWithTag("music_result_row_1").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, joinFriendClicks)
        assertEquals(1, dataSaverClicks)
        assertEquals(1, playPauseClicks)
        assertEquals(1, nextClicks)
        assertEquals(1, repeatClicks)
        assertEquals(1, stopClicks)
        assertTrue(searched)
        assertEquals(sampleTrack2.id, playedTrack?.id)
    }

    @Test
    fun `studio UI switches to shared queue and direct audio link flows`() {
        var removedIndex = -1
        var directUrlCaptured = ""
        var directTitleCaptured = ""

        val directLinkState = MusicTogetherUiState(
            currentTrack = sampleTrack1,
            queue = listOf(sampleTrack1, sampleTrack2),
            queueIndex = 0,
            selectedCategory = MusicCategory.DIRECT_LINK,
            dataSaverEnabled = true
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = directLinkState,
                    isLinked = true,
                    isHindi = false,
                    friendName = "Pooja",
                    onBack = {},
                    onOpenSettings = {},
                    onEnsureCatalogLoaded = {},
                    onSelectCategory = {},
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onPlayTrackNow = {},
                    onAddToQueue = {},
                    onPlayQueueIndex = {},
                    onRemoveFromQueue = { removedIndex = it },
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onCycleRepeat = {},
                    onToggleDataSaver = {},
                    onPlayDirectLink = { url, title ->
                        directUrlCaptured = url
                        directTitleCaptured = title
                    },
                    onJoinFriendActiveMusic = {},
                    onStopSession = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Test Direct Audio Link entry & submit
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_direct_link_card"))
        composeTestRule.onNodeWithTag("music_direct_url_input").performTextInput("https://cdn.example.com/hindi.mp3")
        composeTestRule.onNodeWithTag("music_direct_title_input").performTextInput("Exam Motivation Mix")
        composeTestRule.onNodeWithTag("music_direct_play_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals("https://cdn.example.com/hindi.mp3", directUrlCaptured)
        assertEquals("Exam Motivation Mix", directTitleCaptured)

        // Switch to Shared Queue tab and remove item 1
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_tab_queue"))
        composeTestRule.onNodeWithTag("music_tab_queue").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_queue_row_1"))
        composeTestRule.onNodeWithTag("music_queue_remove_1").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, removedIndex)
    }

    @Test
    fun `global mini player bar renders active track and dispatches actions`() {
        var opened = false
        var toggled = false
        var skipped = false
        var stopped = false

        val activeState = MusicTogetherUiState(
            currentTrack = sampleTrack1,
            queue = listOf(sampleTrack1, sampleTrack2),
            isPlaying = true,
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

        composeTestRule.onNodeWithText("Campus Rain Lo-Fi").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_music_play_pause_btn").performClick()
        composeTestRule.onNodeWithTag("mini_music_next_btn").performClick()
        composeTestRule.onNodeWithTag("mini_music_stop_btn").performClick()
        composeTestRule.onNodeWithTag("global_music_mini_bar").performClick()
        composeTestRule.waitForIdle()

        assertTrue(opened)
        assertTrue(toggled)
        assertTrue(skipped)
        assertTrue(stopped)
    }

    @Test
    fun `MusicTogetherForegroundService dispatches lock-screen transport events and stops cleanly`() {
        val events = mutableListOf<String>()
        MusicTogetherForegroundService.onTransportTogglePlayPause = { events.add("toggle") }
        MusicTogetherForegroundService.onTransportNext = { events.add("next") }
        MusicTogetherForegroundService.onTransportPrev = { events.add("prev") }
        MusicTogetherForegroundService.onTransportSeekTo = { pos -> events.add("seek:$pos") }
        MusicTogetherForegroundService.onTransportStop = { events.add("stop") }
        MusicTogetherForegroundService.onTrackCompleted = { events.add("complete") }

        val controller = Robolectric.buildService(MusicTogetherForegroundService::class.java).create()
        val service = controller.get()

        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_TOGGLE_PLAY_PAUSE), 0, 1)
        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_NEXT), 0, 2)
        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_PREV), 0, 3)
        service.onStartCommand(Intent(MusicTogetherForegroundService.ACTION_STOP), 0, 4)
        controller.destroy()

        MusicTogetherForegroundService.onTransportTogglePlayPause = null
        MusicTogetherForegroundService.onTransportNext = null
        MusicTogetherForegroundService.onTransportPrev = null
        MusicTogetherForegroundService.onTransportSeekTo = null
        MusicTogetherForegroundService.onTransportStop = null
        MusicTogetherForegroundService.onTrackCompleted = null

        assertEquals(listOf("toggle", "next", "prev", "stop"), events)
        assertFalse(MusicTogetherForegroundService.playbackState.value.isPlaying)
        assertFalse(MusicTogetherForegroundService.playbackState.value.serviceRunning)
    }
}
