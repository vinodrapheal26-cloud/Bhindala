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
import com.example.data.model.MusicRoomRecord
import com.example.music.DownloadedMusicTrack
import com.example.music.MusicCategory
import com.example.music.MusicPlaylist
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
        id = "yt_BddP6PYo2gs",
        title = "Kesariya",
        artist = "Arijit Singh",
        artworkUrl = "",
        streamUrl = "yt://BddP6PYo2gs",
        sourceType = MusicSourceType.YOUTUBE,
        durationSec = 268L,
        bitrateKbps = 48,
        liveStream = false,
        addedByName = "Pooja",
        addedByUid = "uid_pooja"
    )

    private val sampleTrack2 = MusicTrack(
        id = "saavn_song_2",
        title = "Apna Bana Le",
        artist = "Arijit Singh, Sachin-Jigar",
        artworkUrl = "",
        streamUrl = "https://aac.saavncdn.com/sample/apna_48.mp4",
        sourceType = MusicSourceType.DIRECT_URL,
        durationSec = 261L,
        bitrateKbps = 48,
        liveStream = false,
        addedByName = "Gourav",
        addedByUid = "uid_gourav"
    )

    @Test
    fun `Spotify studio supports live suggestions, song play, docked player expand, and full controls`() {
        var dataSaverClicks = 0
        var playPauseClicks = 0
        var nextClicks = 0
        var repeatClicks = 0
        var stopClicks = 0
        var joinFriendClicks = 0
        var submittedSuggestion: String? = null
        var playedTrack: MusicTrack? = null

        val uiState = MusicTogetherUiState(
            activeRoom = MusicRoomRecord(
                id = "room_test",
                status = "ACTIVE",
                currentTrackId = sampleTrack1.id,
                currentTrackTitle = sampleTrack1.title,
                currentStreamUrl = sampleTrack1.streamUrl,
                sourceType = "YOUTUBE",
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
            durationMs = 268_000L,
            repeatMode = "ALL",
            dataSaverEnabled = true,
            searchQuery = "Arijit",
            searchSuggestions = listOf("arijit singh hits", "arijit lofi"),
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
                    onSearchSubmit = { submittedSuggestion = it },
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
                    onJoinFriendActiveMusic = { joinFriendClicks++ },
                    onStopSession = { stopClicks++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 0. Switch from YT Music default tab to Search tab
        composeTestRule.onNodeWithTag("music_tab_browse").performClick()
        composeTestRule.waitForIdle()

        // 1. Join Friend Banner + Data Saver + Live Suggestion + Song Result Row
        composeTestRule.onNodeWithTag("music_join_friend_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_join_friend_btn").performClick()
        composeTestRule.onNodeWithTag("music_data_saver_btn").performClick()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_suggestion_0"))
        composeTestRule.onNodeWithTag("music_suggestion_0").performClick()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_result_row_1"))
        composeTestRule.onNodeWithTag("music_result_row_1").performClick()

        // 2. Docked Spotify Now Playing Bar controls + tap to expand Full Player!
        composeTestRule.onNodeWithTag("music_play_pause_btn").performClick()
        composeTestRule.onNodeWithTag("music_next_btn").performClick()
        composeTestRule.onNodeWithTag("music_now_playing_card").performClick()
        composeTestRule.waitForIdle()

        // 3. Full-Screen Spotify Player controls
        composeTestRule.onNodeWithTag("music_full_player").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_repeat_btn").performClick()
        composeTestRule.onNodeWithTag("music_stop_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, joinFriendClicks)
        assertEquals(1, dataSaverClicks)
        assertEquals("arijit singh hits", submittedSuggestion)
        assertEquals(sampleTrack2.id, playedTrack?.id)
        assertEquals(1, playPauseClicks)
        assertEquals(1, nextClicks)
        assertEquals(1, repeatClicks)
        assertEquals(1, stopClicks)
    }

    @Test
    fun `Spotify browse tile opens playlist and Shared Queue tab supports removing songs`() {
        var selectedCat: MusicCategory? = null
        var removedIndex = -1

        val browseState = MusicTogetherUiState(
            currentTrack = sampleTrack1,
            queue = listOf(sampleTrack1, sampleTrack2),
            queueIndex = 0,
            homeTracks = listOf(sampleTrack1, sampleTrack2),
            searchQuery = "",
            dataSaverEnabled = true
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = browseState,
                    isLinked = true,
                    isHindi = false,
                    friendName = "Pooja",
                    onBack = {},
                    onOpenSettings = {},
                    onEnsureCatalogLoaded = {},
                    onSelectCategory = { selectedCat = it },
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
                    onJoinFriendActiveMusic = {},
                    onStopSession = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Search tab & tap colorful Spotify Browse tile (Bollywood)
        composeTestRule.onNodeWithTag("music_tab_browse").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_cat_bollywood"))
        composeTestRule.onNodeWithTag("music_cat_bollywood").performClick()
        composeTestRule.waitForIdle()
        assertEquals(MusicCategory.BOLLYWOOD, selectedCat)

        // Switch to Shared Queue tab and remove item 1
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

    @Test
    fun `Spotify search displays smooth shimmer skeleton while searching and buffering status when connecting`() {
        val loadingState = MusicTogetherUiState(
            currentUserId = "uid_me",
            isLinkedWithFriend = true,
            searchQuery = "kesariya",
            isSearching = true,
            searchResults = emptyList(),
            currentTrack = sampleTrack1,
            isBuffering = true,
            bufferingStatusText = "Switching to fast backup...",
            isPlaying = false
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = loadingState,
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
                    onRemoveFromQueue = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onCycleRepeat = {},
                    onToggleDataSaver = {},
                    onJoinFriendActiveMusic = {},
                    onStopSession = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("music_tab_browse").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_search_shimmer_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_now_playing_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Switching to fast backup...").assertIsDisplayed()
    }

    @Test
    fun `Spotify Library supports Liked Songs, Offline Downloads, and creating custom playlists`() {
        var createdPlaylistName = ""
        var createdShared = false
        var playedPlaylistSize = 0
        var likedTrackId = ""
        var downloadedTrackId = ""

        val customPl = MusicPlaylist(
            id = "pl_study",
            name = "Night Study Vibes",
            emoji = "📚",
            tracks = listOf(sampleTrack1, sampleTrack2),
            isLikedPlaylist = false,
            isSharedWithFriend = true,
            ownerUid = "uid_me",
            ownerName = "Gourav"
        )
        val offlineTrack = DownloadedMusicTrack(
            track = sampleTrack1,
            localFilePath = "/data/user/0/com.aistudio.bhindla.krmvqt/files/music_downloads/kesariya.m4a",
            fileSizeBytes = 3L * 1024L * 1024L,
            downloadedAtMillis = 1_700_000_000_000L
        )
        val libState = MusicTogetherUiState(
            currentUserId = "uid_me",
            isLinkedWithFriend = true,
            currentTrack = sampleTrack2,
            queue = listOf(sampleTrack2),
            isPlaying = true,
            likedTracks = listOf(sampleTrack1),
            customPlaylists = listOf(customPl),
            downloadedTracks = listOf(offlineTrack)
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = libState,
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
                    onRemoveFromQueue = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onCycleRepeat = {},
                    onToggleDataSaver = {},
                    onJoinFriendActiveMusic = {},
                    onStopSession = {},
                    onToggleLikeTrack = { likedTrackId = it.id },
                    onDownloadTrack = { downloadedTrackId = it.id },
                    onCreatePlaylist = { name, _, shared, _ ->
                        createdPlaylistName = name
                        createdShared = shared
                    },
                    onPlayPlaylist = { tracks, _ -> playedPlaylistSize = tracks.size }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Open Library Tab and verify Liked Songs, Offline Downloads, and Custom Playlist cards
        composeTestRule.onNodeWithTag("music_tab_library").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_liked_songs_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_downloads_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_playlist_card_0"))
        composeTestRule.onNodeWithTag("music_playlist_card_0").assertIsDisplayed()

        // 2. Scroll back up, open Create Playlist dialog, enter name, and confirm
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_create_playlist_btn"))
        composeTestRule.onNodeWithTag("music_create_playlist_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_create_playlist_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_playlist_name_input").performTextInput("Exam Lo-Fi")
        composeTestRule.onNodeWithTag("music_playlist_confirm_create_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Exam Lo-Fi", createdPlaylistName)
        assertTrue(createdShared)

        // 3. Open Liked Songs detail and tap Play All
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_liked_songs_card"))
        composeTestRule.onNodeWithTag("music_liked_songs_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_library_play_all_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, playedPlaylistSize)

        // 4. Expand full player and verify Like + Download buttons fire callbacks
        composeTestRule.onNodeWithTag("music_now_playing_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_full_like_btn").performClick()
        composeTestRule.onNodeWithTag("music_full_download_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(sampleTrack2.id, likedTrackId)
        assertEquals(sampleTrack2.id, downloadedTrackId)
    }

    @Test
    fun `YouTube Playlist Import tile sits after English Pop and imports link into Library`() {
        var importedUrl = ""
        var importedCustomName = ""
        var importedShared = false

        val importedPlaylist = MusicPlaylist(
            id = "pl_yt_imported",
            name = "My College Road Trip",
            emoji = "📺",
            tracks = listOf(sampleTrack1, sampleTrack2),
            isLikedPlaylist = false,
            isSharedWithFriend = true,
            ownerUid = "uid_me",
            ownerName = "Gourav"
        )

        val browseState = MusicTogetherUiState(
            currentUserId = "uid_me",
            isLinkedWithFriend = true,
            searchQuery = "",
            customPlaylists = listOf(importedPlaylist)
        )

        composeTestRule.setContent {
            MaterialTheme {
                MusicTogetherStudioContent(
                    music = browseState,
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
                    onRemoveFromQueue = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onCycleRepeat = {},
                    onToggleDataSaver = {},
                    onJoinFriendActiveMusic = {},
                    onStopSession = {},
                    onImportYouTubePlaylist = { url, customName, _, shared, onImported ->
                        importedUrl = url
                        importedCustomName = customName
                        importedShared = shared
                        onImported(importedPlaylist.id)
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Search tab and verify English Pop tile + Import YouTube Playlist card right after it
        composeTestRule.onNodeWithTag("music_tab_browse").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_cat_english"))
        composeTestRule.onNodeWithTag("music_cat_english").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_import_yt_playlist_tile"))
        composeTestRule.onNodeWithTag("music_import_yt_playlist_tile").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Paste YouTube playlist link + optional name inside the dialog and tap Import
        composeTestRule.onNodeWithTag("music_import_yt_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_import_yt_url_input")
            .performTextInput("https://www.youtube.com/playlist?list=PL1234567890abcdef")
        composeTestRule.onNodeWithTag("music_import_yt_name_input")
            .performTextInput("My College Road Trip")
        composeTestRule.onNodeWithTag("music_import_yt_confirm_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals("https://www.youtube.com/playlist?list=PL1234567890abcdef", importedUrl)
        assertEquals("My College Road Trip", importedCustomName)
        assertTrue(importedShared)
        // Automatically jumped to Library -> newly imported Playlist detail view!
        composeTestRule.onNodeWithTag("music_library_play_all_btn").assertIsDisplayed()
    }

    @Test
    fun `YouTube Music connected default tab renders live controls, Join Jam banner, and Like or Queue actions`() {
        var likedId = ""
        var queuedId = ""
        var joinClicked = false

        val ytmState = MusicTogetherUiState(
            activeRoom = MusicRoomRecord(
                id = "room_ytm",
                status = "ACTIVE",
                currentTrackId = sampleTrack1.id,
                currentTrackTitle = sampleTrack1.title,
                currentStreamUrl = sampleTrack1.streamUrl,
                sourceType = "YOUTUBE",
                updatedByUid = "uid_pooja",
                updatedByName = "Pooja"
            ),
            currentUserId = "uid_gourav",
            currentTrack = sampleTrack1,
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
                    onBack = {},
                    onOpenSettings = {},
                    onEnsureCatalogLoaded = {},
                    onSelectCategory = {},
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onPlayTrackNow = {},
                    onAddToQueue = { queuedId = it.id },
                    onPlayQueueIndex = {},
                    onRemoveFromQueue = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onCycleRepeat = {},
                    onToggleDataSaver = {},
                    onJoinFriendActiveMusic = { joinClicked = true },
                    onStopSession = {},
                    onToggleLikeTrack = { likedId = it.id }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("music_tab_ytm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ytm_connected_webview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_join_friend_banner_ytm").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_join_friend_btn_ytm").performClick()
        composeTestRule.onNodeWithTag("ytm_quick_like_btn").performClick()
        composeTestRule.onNodeWithTag("ytm_quick_queue_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(joinClicked)
        assertEquals(sampleTrack1.id, likedId)
        assertEquals(sampleTrack1.id, queuedId)
    }
}
