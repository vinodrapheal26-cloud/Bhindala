package com.example

import com.example.data.model.MusicRoomRecord
import com.example.music.MusicSourceType
import com.example.music.MusicSyncEngine
import com.example.music.MusicTogetherUiState
import com.example.music.MusicTrack
import com.example.music.MusicWebPlaybackCommand
import com.example.music.SyncedYouTubePlaylist
import com.example.music.YTM_HOME_URL
import com.example.music.YTM_PLAYLISTS_URL
import com.example.music.YouTubeDataApiClient
import com.example.music.buildYouTubePlaylistUrl
import com.example.music.buildYouTubeSearchUrl
import com.example.music.buildYouTubeSignInUrl
import com.example.music.buildYouTubeWatchUrl
import com.example.music.encodeSyncedPlaylistsJson
import com.example.music.extractSharedYouTubeUrl
import com.example.music.isAllowedYouTubeMusicHost
import com.example.music.parseDiscoveredPlaylistsJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for Divyadristhi Music Together sync engine, queue codec,
 * low-data bitrate estimator, URL validator, and multi-source ad-free catalog parsers.
 */
class MusicSyncEngineTest {

    @Test
    fun `computeSyncedPositionMs compensates elapsed time while playing`() {
        val synced = MusicSyncEngine.computeSyncedPositionMs(
            basePositionMs = 45_000L,
            updatedAtEpochMs = 1_700_000_000_000L,
            nowEpochMs = 1_700_000_008_500L,
            isPlaying = true,
            durationMs = 240_000L,
            isLiveStream = false
        )
        assertEquals(53_500L, synced)
    }

    @Test
    fun `computeSyncedPositionMs holds exact position while paused and clamps to duration`() {
        val paused = MusicSyncEngine.computeSyncedPositionMs(
            basePositionMs = 62_000L,
            updatedAtEpochMs = 1_700_000_000_000L,
            nowEpochMs = 1_700_000_050_000L,
            isPlaying = false,
            durationMs = 200_000L,
            isLiveStream = false
        )
        assertEquals(62_000L, paused)

        val clamped = MusicSyncEngine.computeSyncedPositionMs(
            basePositionMs = 195_000L,
            updatedAtEpochMs = 1_700_000_000_000L,
            nowEpochMs = 1_700_000_020_000L,
            isPlaying = true,
            durationMs = 200_000L,
            isLiveStream = false
        )
        assertEquals(200_000L, clamped)

        val live = MusicSyncEngine.computeSyncedPositionMs(
            basePositionMs = 15_000L,
            updatedAtEpochMs = 1_700_000_000_000L,
            nowEpochMs = 1_700_000_010_000L,
            isPlaying = true,
            durationMs = 0L,
            isLiveStream = true
        )
        assertEquals(0L, live)
    }

    @Test
    fun `shouldSeekForSync respects tolerance and skips live streams`() {
        assertFalse(MusicSyncEngine.shouldSeekForSync(10_000L, 11_500L, isLiveStream = false))
        assertTrue(MusicSyncEngine.shouldSeekForSync(10_000L, 13_000L, isLiveStream = false))
        assertFalse(MusicSyncEngine.shouldSeekForSync(10_000L, 99_000L, isLiveStream = true))
    }

    @Test
    fun `queue navigation handles OFF, ONE, and ALL repeat modes`() {
        assertEquals(1, MusicSyncEngine.nextTrackIndex(0, 3, "OFF"))
        assertNull(MusicSyncEngine.nextTrackIndex(2, 3, "OFF"))
        assertEquals(0, MusicSyncEngine.nextTrackIndex(2, 3, "ALL"))
        assertEquals(2, MusicSyncEngine.nextTrackIndex(2, 3, "ONE"))
        assertNull(MusicSyncEngine.nextTrackIndex(0, 0, "ALL"))

        // Previous restarts current song if > 4s in, else goes back
        assertEquals(1, MusicSyncEngine.previousTrackIndex(1, 5_500L, 3, "ALL"))
        assertEquals(0, MusicSyncEngine.previousTrackIndex(1, 2_000L, 3, "ALL"))
        assertEquals(2, MusicSyncEngine.previousTrackIndex(0, 1_000L, 3, "ALL"))
        assertEquals(0, MusicSyncEngine.previousTrackIndex(0, 1_000L, 3, "OFF"))

        assertEquals("ONE", MusicSyncEngine.cycleRepeatMode("ALL"))
        assertEquals("OFF", MusicSyncEngine.cycleRepeatMode("ONE"))
        assertEquals("ALL", MusicSyncEngine.cycleRepeatMode("OFF"))
    }

    @Test
    fun `data saver bitrate estimator computes low MB per minute`() {
        val lowData = MusicSyncEngine.estimateDataMbPerMinute(bitrateKbps = 64, dataSaverEnabled = true)
        assertTrue("64kbps should be under 0.5 MB/min, got $lowData", lowData in 0.45..0.50)

        val capped = MusicSyncEngine.estimateDataMbPerMinute(bitrateKbps = 320, dataSaverEnabled = true)
        val hd = MusicSyncEngine.estimateDataMbPerMinute(bitrateKbps = 320, dataSaverEnabled = false)
        assertTrue("Data saver must cap high bitrates", capped < hd)
    }

    @Test
    fun `formatDurationMs formats mmss and hhmmss`() {
        assertEquals("0:00", MusicSyncEngine.formatDurationMs(0L))
        assertEquals("3:05", MusicSyncEngine.formatDurationMs(185_000L))
        assertEquals("1:02:09", MusicSyncEngine.formatDurationMs(3_729_000L))
    }

    @Test
    fun `validateDirectAudioUrl accepts safe http urls and rejects dangerous schemes`() {
        assertEquals(
            "https://example.com/song.mp3",
            MusicSyncEngine.validateDirectAudioUrl("  https://example.com/song.mp3  ")
        )
        assertNull(MusicSyncEngine.validateDirectAudioUrl("javascript:alert(1)"))
        assertNull(MusicSyncEngine.validateDirectAudioUrl("file:///sdcard/song.mp3"))
        assertNull(MusicSyncEngine.validateDirectAudioUrl("content://media/audio/1"))
        assertNull(MusicSyncEngine.validateDirectAudioUrl("https://localhost/no-dot"))
        assertNull(MusicSyncEngine.validateDirectAudioUrl("https://example.com/has space.mp3"))
    }

    @Test
    fun `encodeQueue and decodeQueue round-trip Hindi Unicode and escaped characters`() {
        val original = listOf(
            MusicTrack(
                id = "audius_123",
                title = "तुम ही हो \"Lo-Fi\" \\ Chill",
                artist = "Arijit & Friends",
                artworkUrl = "https://cdn.example.com/art.jpg",
                streamUrl = "https://api.audius.co/v1/tracks/123/stream?app_name=Bhindla",
                sourceType = MusicSourceType.AUDIUS,
                durationSec = 264L,
                bitrateKbps = 96,
                liveStream = false,
                addedByName = "Pooja",
                addedByUid = "uid_pooja"
            ),
            MusicTrack(
                id = "radio_bolly",
                title = "Bollywood Hits FM",
                artist = "Hindi • MP3",
                artworkUrl = "",
                streamUrl = "https://stream.example.com/bollywood.mp3",
                sourceType = MusicSourceType.RADIO,
                durationSec = 0L,
                bitrateKbps = 64,
                liveStream = true,
                addedByName = "Gourav",
                addedByUid = "uid_gourav"
            )
        )

        val json = MusicSyncEngine.encodeQueue(original)
        val decoded = MusicSyncEngine.decodeQueue(json)
        assertEquals(original, decoded)
    }

    @Test
    fun `parseAudiusSearchResponse filters non-streamable tracks and builds stream url`() {
        val payload = """
            {
              "data": [
                {
                  "id": "tr_abc",
                  "title": "Midnight Study Lo-Fi",
                  "duration": 215,
                  "is_streamable": true,
                  "user": { "name": "Lofi Beats" },
                  "artwork": { "150x150": "https://img.audius.co/150.jpg" }
                },
                {
                  "id": "tr_blocked",
                  "title": "Locked Track",
                  "duration": 180,
                  "is_streamable": false,
                  "user": { "name": "Locked" }
                }
              ]
            }
        """.trimIndent()

        val tracks = MusicSyncEngine.parseAudiusSearchResponse(payload, "https://discoveryprovider.audius.co")
        assertEquals(1, tracks.size)
        val t = tracks.first()
        assertEquals("audius_tr_abc", t.id)
        assertEquals("Midnight Study Lo-Fi", t.title)
        assertEquals("Lofi Beats", t.artist)
        assertEquals("https://discoveryprovider.audius.co/v1/tracks/tr_abc/stream?app_name=Bhindla", t.streamUrl)
        assertEquals(215L, t.durationSec)
        assertFalse(t.liveStream)
    }

    @Test
    fun `parseRadioBrowserResponse keeps working HTTPS streams and prioritizes low bitrate in data saver`() {
        val payload = """
            [
              {
                "stationuuid": "st_hi",
                "name": "High Bitrate FM",
                "url_resolved": "https://radio.example.com/hi.mp3",
                "lastcheckok": 1,
                "bitrate": 256,
                "codec": "MP3",
                "tags": "bollywood,hindi",
                "country": "India"
              },
              {
                "stationuuid": "st_low",
                "name": "Bollywood Saver FM",
                "url_resolved": "https://radio.example.com/low.aac",
                "lastcheckok": 1,
                "bitrate": 64,
                "codec": "AAC",
                "tags": "bollywood,romance",
                "country": "India"
              },
              {
                "stationuuid": "st_dead",
                "name": "Offline FM",
                "url_resolved": "https://radio.example.com/dead.mp3",
                "lastcheckok": 0,
                "bitrate": 64
              },
              {
                "stationuuid": "st_http",
                "name": "Insecure HTTP FM",
                "url_resolved": "http://radio.example.com/insecure.mp3",
                "lastcheckok": 1,
                "bitrate": 64
              }
            ]
        """.trimIndent()

        val tracks = MusicSyncEngine.parseRadioBrowserResponse(payload, dataSaverEnabled = true)
        assertEquals(2, tracks.size)
        assertEquals("Bollywood Saver FM", tracks[0].title)
        assertEquals(64, tracks[0].bitrateKbps)
        assertTrue(tracks[0].liveStream)
        assertEquals("High Bitrate FM", tracks[1].title)
    }

    @Test
    fun `parseArchiveSearchResponse and pickBestArchiveAudioFile prefer compact low-data files`() {
        val searchJson = """
            {
              "response": {
                "docs": [
                  {
                    "identifier": "study_flute_2025",
                    "title": "Peaceful Bansuri Flute",
                    "creator": ["Classical India"]
                  }
                ]
              }
            }
        """.trimIndent()
        val results = MusicSyncEngine.parseArchiveSearchResponse(searchJson)
        assertEquals(1, results.size)
        assertEquals("archive://study_flute_2025", results.first().streamUrl)
        assertEquals("Classical India", results.first().artist)

        val filesJson = """
            {
              "result": [
                { "name": "flute hd.mp3", "format": "VBR MP3", "size": "8400000", "length": "05:00" },
                { "name": "flute saver.mp3", "format": "64Kbps MP3", "size": "2400000", "length": "300" }
              ]
            }
        """.trimIndent()
        val saverPick = MusicSyncEngine.pickBestArchiveAudioFile(filesJson, "study_flute_2025", dataSaverEnabled = true)
        assertNotNull(saverPick)
        assertEquals("https://archive.org/download/study_flute_2025/flute%20saver.mp3", saverPick!!.streamUrl)
        assertEquals(300L, saverPick.durationSec)
        assertEquals(64, saverPick.bitrateKbps)

        val hdPick = MusicSyncEngine.pickBestArchiveAudioFile(filesJson, "study_flute_2025", dataSaverEnabled = false)
        assertNotNull(hdPick)
        assertEquals("https://archive.org/download/study_flute_2025/flute%20hd.mp3", hdPick!!.streamUrl)
    }

    @Test
    fun `extractTrackFromRoom maps Firestore MusicRoomRecord cleanly`() {
        val room = MusicRoomRecord(
            id = "room_1",
            currentTrackId = "audius_99",
            currentTrackTitle = "Rainy Campus",
            currentTrackArtist = "Study Club",
            currentStreamUrl = "https://api.audius.co/v1/tracks/99/stream?app_name=Bhindla",
            sourceType = "AUDIUS",
            durationSec = 190L,
            bitrateKbps = 96L,
            liveStream = false,
            updatedByUid = "u1",
            updatedByName = "Gourav"
        )
        val extracted = MusicSyncEngine.extractTrackFromRoom(room)
        assertNotNull(extracted)
        assertEquals("audius_99", extracted!!.id)
        assertEquals(MusicSourceType.AUDIUS, extracted.sourceType)
        assertEquals("Gourav", extracted.addedByName)
    }

    @Test
    fun `extractYouTubeVideoId handles all YouTube and YouTube Music URL formats`() {
        assertEquals("dQw4w9WgXcQ", MusicSyncEngine.extractYouTubeVideoId("yt://dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", MusicSyncEngine.extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RD123"))
        assertEquals("dQw4w9WgXcQ", MusicSyncEngine.extractYouTubeVideoId("https://music.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", MusicSyncEngine.extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?si=abcdef"))
        assertEquals("dQw4w9WgXcQ", MusicSyncEngine.extractYouTubeVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", MusicSyncEngine.extractYouTubeVideoId("https://www.youtube.com/embed/dQw4w9WgXcQ"))
        assertNull(MusicSyncEngine.extractYouTubeVideoId("https://example.com/song.mp3"))
        assertNull(MusicSyncEngine.extractYouTubeVideoId("https://youtube.com/watch?v=tooShort"))
    }

    @Test
    fun `canonicalStreamRef and encodeQueue always persist permanent yt scheme instead of ephemeral CDN url`() {
        val track = MusicTrack(
            id = "yt_BddP6PYo2gs",
            title = "Kesariya",
            artist = "Arijit Singh",
            streamUrl = "https://rr3---sn-example.googlevideo.com/videoplayback?expire=1700000&itag=139",
            sourceType = MusicSourceType.YOUTUBE,
            durationSec = 268L,
            bitrateKbps = 48
        )
        assertEquals("yt://BddP6PYo2gs", MusicSyncEngine.canonicalStreamRef(track))
        val encoded = MusicSyncEngine.encodeQueue(listOf(track))
        assertTrue(encoded.contains("\"streamUrl\":\"yt://BddP6PYo2gs\""))
        val decoded = MusicSyncEngine.decodeQueue(encoded)
        assertEquals(1, decoded.size)
        assertEquals("yt://BddP6PYo2gs", decoded.first().streamUrl)
        assertEquals(MusicSourceType.YOUTUBE, decoded.first().sourceType)
    }

    @Test
    fun `parseYouTubeMusicSearchResponse extracts official songs with artist and duration`() {
        val ytmJson = """
            {
              "contents": {
                "tabbedSearchResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "sectionListRenderer": {
                            "contents": [
                              {
                                "musicShelfRenderer": {
                                  "contents": [
                                    {
                                      "musicResponsiveListItemRenderer": {
                                        "playlistItemData": { "videoId": "BddP6PYo2gs" },
                                        "thumbnail": {
                                          "musicThumbnailRenderer": {
                                            "thumbnail": {
                                              "thumbnails": [
                                                { "url": "https://lh3.googleusercontent.com/art_226" }
                                              ]
                                            }
                                          }
                                        },
                                        "flexColumns": [
                                          {
                                            "musicResponsiveListItemFlexColumnRenderer": {
                                              "text": { "runs": [ { "text": "Kesariya" } ] }
                                            }
                                          },
                                          {
                                            "musicResponsiveListItemFlexColumnRenderer": {
                                              "text": {
                                                "runs": [
                                                  { "text": "Song" },
                                                  { "text": " • " },
                                                  { "text": "Arijit Singh" },
                                                  { "text": " • " },
                                                  { "text": "4:28" }
                                                ]
                                              }
                                            }
                                          }
                                        ]
                                      }
                                    }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val tracks = MusicSyncEngine.parseYouTubeMusicSearchResponse(ytmJson)
        assertEquals(1, tracks.size)
        val t = tracks.first()
        assertEquals("yt_BddP6PYo2gs", t.id)
        assertEquals("Kesariya", t.title)
        assertEquals("Arijit Singh", t.artist)
        assertEquals("yt://BddP6PYo2gs", t.streamUrl)
        assertEquals(268L, t.durationSec)
        assertEquals(MusicSourceType.YOUTUBE, t.sourceType)
    }

    @Test
    fun `parseYouTubeWebSearchResponse extracts regular and slowed reverb music videos`() {
        val webJson = """
            {
              "contents": {
                "twoColumnSearchResultsRenderer": {
                  "primaryContents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "itemSectionRenderer": {
                            "contents": [
                              {
                                "videoRenderer": {
                                  "videoId": "kJQP7kiw5Fk",
                                  "title": { "runs": [ { "text": "Tum Hi Ho (Slowed + Reverb)" } ] },
                                  "ownerText": { "runs": [ { "text": "Lofi Hindi Studio" } ] },
                                  "lengthText": { "simpleText": "5:12" }
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val tracks = MusicSyncEngine.parseYouTubeWebSearchResponse(webJson)
        assertEquals(1, tracks.size)
        assertEquals("yt_kJQP7kiw5Fk", tracks.first().id)
        assertEquals("Tum Hi Ho (Slowed + Reverb)", tracks.first().title)
        assertEquals("Lofi Hindi Studio", tracks.first().artist)
        assertEquals(312L, tracks.first().durationSec)
        assertEquals("yt://kJQP7kiw5Fk", tracks.first().streamUrl)
    }

    @Test
    fun `pickBestYouTubeAudioFormat strictly ignores video streams and respects Data Saver vs HD`() {
        val playerJson = """
            {
              "videoDetails": { "lengthSeconds": "240", "isLive": false },
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 137,
                    "url": "https://rr1.googlevideo.com/video_1080p",
                    "mimeType": "video/mp4; codecs=\"avc1.640028\"",
                    "bitrate": 2500000
                  },
                  {
                    "itag": 140,
                    "url": "https://rr1.googlevideo.com/audio_128k_m4a",
                    "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                    "averageBitrate": 129000,
                    "approxDurationMs": "240000"
                  },
                  {
                    "itag": 139,
                    "url": "https://rr1.googlevideo.com/audio_48k_m4a",
                    "mimeType": "audio/mp4; codecs=\"mp4a.40.5\"",
                    "averageBitrate": 48800,
                    "approxDurationMs": "240000"
                  },
                  {
                    "itag": 251,
                    "url": "https://rr1.googlevideo.com/audio_160k_opus",
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "averageBitrate": 160000,
                    "approxDurationMs": "240000"
                  }
                ]
              }
            }
        """.trimIndent()

        val saver = MusicSyncEngine.pickBestYouTubeAudioFormat(playerJson, dataSaverEnabled = true, userAgent = "VR-UA")
        assertNotNull(saver)
        assertEquals("https://rr1.googlevideo.com/audio_48k_m4a", saver!!.streamUrl)
        assertEquals(48, saver.bitrateKbps)
        assertEquals("VR-UA", saver.userAgent)

        val hd = MusicSyncEngine.pickBestYouTubeAudioFormat(playerJson, dataSaverEnabled = false, userAgent = "VR-UA")
        assertNotNull(hd)
        assertEquals("https://rr1.googlevideo.com/audio_128k_m4a", hd!!.streamUrl)
        assertEquals(129, hd.bitrateKbps)
    }

    @Test
    fun `Piped and Invidious fallback parsers return canonical yt tracks and audio streams`() {
        val pipedSearch = """
            {
              "items": [
                {
                  "url": "/watch?v=9bZkp7q19f0",
                  "title": "Apna Bana Le",
                  "uploaderName": "Zee Music Company",
                  "duration": 261
                }
              ]
            }
        """.trimIndent()
        val pipedTracks = MusicSyncEngine.parsePipedSearchResponse(pipedSearch)
        assertEquals(1, pipedTracks.size)
        assertEquals("yt://9bZkp7q19f0", pipedTracks.first().streamUrl)

        val pipedStreams = """
            {
              "duration": 261,
              "livestream": false,
              "audioStreams": [
                { "url": "https://piped.example.com/a128.m4a", "mimeType": "audio/mp4", "bitrate": 128000 },
                { "url": "https://piped.example.com/a48.m4a", "mimeType": "audio/mp4", "bitrate": 48000 }
              ]
            }
        """.trimIndent()
        val low = MusicSyncEngine.pickBestPipedAudioStream(pipedStreams, dataSaverEnabled = true)
        assertNotNull(low)
        assertEquals("https://piped.example.com/a48.m4a", low!!.streamUrl)
        assertEquals(48, low.bitrateKbps)
    }

    @Test
    fun `parseSuggestQueriesResponse extracts live autocomplete suggestions`() {
        val suggestJson = """["kesar",["kesariya","kesariya lofi","kesariya slowed reverb","kesariya arijit singh"]]"""
        val suggestions = MusicSyncEngine.parseSuggestQueriesResponse(suggestJson)
        assertEquals(
            listOf("kesariya", "kesariya lofi", "kesariya slowed reverb", "kesariya arijit singh"),
            suggestions
        )
    }

    @Test
    fun `decryptJioSaavnMediaUrl and parseJioSaavnSearchResponse produce HD art and Data Saver AAC stream`() {
        // Encrypt a known HTTPS JioSaavn CDN URL using standard DES/ECB/PKCS5Padding key "38346591"
        val rawCdnUrl = "https://aac.saavncdn.com/191/abcd1234_96.mp4"
        val keySpec = javax.crypto.spec.SecretKeySpec("38346591".toByteArray(Charsets.UTF_8), "DES")
        val cipher = javax.crypto.Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, keySpec)
        val encryptedBase64 = java.util.Base64.getEncoder().encodeToString(cipher.doFinal(rawCdnUrl.toByteArray(Charsets.UTF_8)))

        assertEquals(rawCdnUrl, MusicSyncEngine.decryptJioSaavnMediaUrl(encryptedBase64))
        assertEquals(
            "https://aac.saavncdn.com/191/abcd1234_96.mp4",
            MusicSyncEngine.adaptSaavnBitrateUrl(rawCdnUrl, dataSaverEnabled = true)
        )
        assertEquals(
            "https://aac.saavncdn.com/191/abcd1234_160.mp4",
            MusicSyncEngine.adaptSaavnBitrateUrl(rawCdnUrl, dataSaverEnabled = false)
        )

        val saverChain = MusicSyncEngine.buildSaavnCandidateUrls(rawCdnUrl, dataSaverEnabled = true)
        assertEquals(
            listOf(
                "https://aac.saavncdn.com/191/abcd1234_96.mp4" to 96,
                "https://aac.saavncdn.com/191/abcd1234_160.mp4" to 160,
                "https://aac.saavncdn.com/191/abcd1234_48.mp4" to 48
            ),
            saverChain
        )

        val saavnJson = """
            {
              "results": [
                {
                  "id": "song_777",
                  "title": "Kesariya &amp; Friends",
                  "image": "https://c.saavncdn.com/191/Kesariya-150x150.jpg",
                  "more_info": {
                    "duration": "268",
                    "encrypted_media_url": "$encryptedBase64",
                    "artistMap": {
                      "primary_artists": [
                        { "name": "Arijit Singh" },
                        { "name": "Pritam" }
                      ]
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val saverTracks = MusicSyncEngine.parseJioSaavnSearchResponse(saavnJson, dataSaverEnabled = true)
        assertEquals(1, saverTracks.size)
        val t = saverTracks.first()
        assertEquals("saavn_song_777", t.id)
        assertEquals("Kesariya & Friends", t.title)
        assertEquals("Arijit Singh, Pritam", t.artist)
        assertEquals("https://c.saavncdn.com/191/Kesariya-500x500.jpg", t.artworkUrl)
        assertEquals("https://aac.saavncdn.com/191/abcd1234_96.mp4", t.streamUrl)
        assertEquals(96, t.bitrateKbps)
        assertEquals(268L, t.durationSec)
    }

    @Test
    fun `parseSaavnDevSearchResponse and title match helpers work accurately`() {
        val mirrorJson = """
            {
              "data": {
                "results": [
                  {
                    "id": "m_501",
                    "name": "Tum Hi Ho",
                    "duration": 262,
                    "artists": { "primary": [ { "name": "Arijit Singh" } ] },
                    "image": [
                      { "quality": "150x150", "url": "https://c.saavncdn.com/art_150.jpg" },
                      { "quality": "500x500", "url": "https://c.saavncdn.com/art_500.jpg" }
                    ],
                    "downloadUrl": [
                      { "quality": "48kbps", "url": "https://aac.saavncdn.com/tum_48.mp4" },
                      { "quality": "96kbps", "url": "https://aac.saavncdn.com/tum_96.mp4" },
                      { "quality": "160kbps", "url": "https://aac.saavncdn.com/tum_160.mp4" }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val saver = MusicSyncEngine.parseSaavnDevSearchResponse(mirrorJson, dataSaverEnabled = true)
        assertEquals(1, saver.size)
        assertEquals("https://aac.saavncdn.com/tum_96.mp4", saver.first().streamUrl)
        assertEquals("https://c.saavncdn.com/art_500.jpg", saver.first().artworkUrl)

        val hd = MusicSyncEngine.parseSaavnDevSearchResponse(mirrorJson, dataSaverEnabled = false)
        assertEquals("https://aac.saavncdn.com/tum_160.mp4", hd.first().streamUrl)

        assertTrue(MusicSyncEngine.isRemixOrSpecialVersion("Kesariya (Slowed + Reverb) Lo-Fi"))
        assertFalse(MusicSyncEngine.isRemixOrSpecialVersion("Kesariya - Official Video | Brahmastra"))
        assertTrue(MusicSyncEngine.isStrongTitleMatch("Kesariya - Official Video | Brahmastra", "Kesariya"))
        assertFalse(MusicSyncEngine.isStrongTitleMatch("Tum Hi Ho", "Apna Bana Le"))
    }

    @Test
    fun `pickYouTubeAudioCandidates returns ordered multi-candidate backup list`() {
        val playerJson = """
            {
              "playabilityStatus": { "status": "OK" },
              "videoDetails": { "lengthSeconds": "210", "isLive": false },
              "streamingData": {
                "adaptiveFormats": [
                  { "itag": 139, "url": "https://rr1.googlevideo.com/a48", "mimeType": "audio/mp4; codecs=\"mp4a.40.5\"", "averageBitrate": 48000 },
                  { "itag": 140, "url": "https://rr1.googlevideo.com/a128", "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"", "averageBitrate": 128000 },
                  { "itag": 251, "url": "https://rr1.googlevideo.com/a160", "mimeType": "audio/webm; codecs=\"opus\"", "averageBitrate": 160000 }
                ]
              }
            }
        """.trimIndent()

        val candidates = MusicSyncEngine.pickYouTubeAudioCandidates(playerJson, dataSaverEnabled = true, userAgent = "UA")
        assertEquals(3, candidates.size)
        assertEquals("https://rr1.googlevideo.com/a48", candidates[0].streamUrl)
        assertEquals("https://rr1.googlevideo.com/a128", candidates[1].streamUrl)
        assertEquals("https://rr1.googlevideo.com/a160", candidates[2].streamUrl)
    }

    @Test
    fun `encodePlaylistTracks supports up to 100 songs and round-trips cleanly`() {
        val tracks = (1..60).map { i ->
            MusicTrack(
                id = "saavn_pl_$i",
                title = "Study Song #$i",
                artist = "Artist $i",
                streamUrl = "https://aac.saavncdn.com/track_${i}_96.mp4",
                sourceType = MusicSourceType.DIRECT_URL,
                durationSec = 200L + i,
                bitrateKbps = 96
            )
        }
        val encoded = MusicSyncEngine.encodePlaylistTracks(tracks)
        val decoded = MusicSyncEngine.decodeQueue(encoded)
        assertEquals(60, decoded.size)
        assertEquals("saavn_pl_1", decoded.first().id)
        assertEquals("saavn_pl_60", decoded.last().id)
    }

    @Test
    fun `extractYouTubePlaylistId parses standard YouTube, YT Music, watch links, and raw IDs`() {
        assertEquals(
            "PL1234567890abcdef",
            MusicSyncEngine.extractYouTubePlaylistId("https://www.youtube.com/playlist?list=PL1234567890abcdef")
        )
        assertEquals(
            "OLAK5uy_nAbCdEfGhIjKlMnOpQrStUvWxYz",
            MusicSyncEngine.extractYouTubePlaylistId("https://music.youtube.com/playlist?list=OLAK5uy_nAbCdEfGhIjKlMnOpQrStUvWxYz&si=xyz")
        )
        assertEquals(
            "RDCLAK5uy_kBollywoodHits2025",
            MusicSyncEngine.extractYouTubePlaylistId("https://www.youtube.com/watch?v=BddP6PYo2gs&list=RDCLAK5uy_kBollywoodHits2025&index=2")
        )
        assertEquals(
            "PLStudyChill_99",
            MusicSyncEngine.extractYouTubePlaylistId("  PLStudyChill_99  ")
        )
        assertNull(MusicSyncEngine.extractYouTubePlaylistId("https://www.youtube.com/watch?v=BddP6PYo2gs"))
        assertNull(MusicSyncEngine.extractYouTubePlaylistId("javascript:alert(1)"))
        assertNull(MusicSyncEngine.extractYouTubePlaylistId("not a playlist"))
    }

    @Test
    fun `parseYouTubeWebPlaylistResponse extracts title and skips private or deleted videos`() {
        val webPlJson = """
            {
              "metadata": {
                "playlistMetadataRenderer": { "title": "Late Night Hindi Chill" }
              },
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "sectionListRenderer": {
                            "contents": [
                              {
                                "playlistVideoListRenderer": {
                                  "contents": [
                                    {
                                      "playlistVideoRenderer": {
                                        "videoId": "BddP6PYo2gs",
                                        "title": { "runs": [ { "text": "Kesariya" } ] },
                                        "shortBylineText": { "runs": [ { "text": "Sony Music India" } ] },
                                        "lengthSeconds": "268",
                                        "isPlayable": true
                                      }
                                    },
                                    {
                                      "playlistVideoRenderer": {
                                        "videoId": "kJQP7kiw5Fk",
                                        "title": { "simpleText": "[Deleted video]" },
                                        "isPlayable": false
                                      }
                                    },
                                    {
                                      "playlistVideoRenderer": {
                                        "videoId": "9bZkp7q19f0",
                                        "title": { "runs": [ { "text": "Apna Bana Le" } ] },
                                        "shortBylineText": { "runs": [ { "text": "Zee Music Company" } ] },
                                        "lengthText": { "simpleText": "4:21" },
                                        "isPlayable": true
                                      }
                                    }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val imported = MusicSyncEngine.parseYouTubeWebPlaylistResponse(webPlJson, "PLchill123456")
        assertNotNull(imported)
        assertEquals("Late Night Hindi Chill", imported!!.title)
        assertEquals(2, imported.tracks.size)
        assertEquals("yt_BddP6PYo2gs", imported.tracks[0].id)
        assertEquals("yt://BddP6PYo2gs", imported.tracks[0].streamUrl)
        assertEquals(268L, imported.tracks[0].durationSec)
        assertEquals("Apna Bana Le", imported.tracks[1].title)
        assertEquals(261L, imported.tracks[1].durationSec)
    }

    @Test
    fun `parseYouTubeMusicPlaylistResponse, Piped, Invidious, and ytInitialData HTML extractor all parse playlists`() {
        val ytmJson = """
            {
              "header": {
                "musicDetailHeaderRenderer": {
                  "title": { "runs": [ { "text": "Exam Focus Lo-Fi" } ] }
                }
              },
              "contents": {
                "musicPlaylistShelfRenderer": {
                  "contents": [
                    {
                      "musicResponsiveListItemRenderer": {
                        "playlistItemData": { "videoId": "BddP6PYo2gs" },
                        "flexColumns": [
                          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Tum Hi Ho Lofi" } ] } } },
                          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Arijit Singh" }, { "text": " • " }, { "text": "3:45" } ] } } }
                        ]
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val ytmImported = MusicSyncEngine.parseYouTubeMusicPlaylistResponse(ytmJson, "OLAK5uy_test123")
        assertNotNull(ytmImported)
        assertEquals("Exam Focus Lo-Fi", ytmImported!!.title)
        assertEquals(1, ytmImported.tracks.size)
        assertEquals("Tum Hi Ho Lofi", ytmImported.tracks.first().title)
        assertEquals(225L, ytmImported.tracks.first().durationSec)

        val pipedJson = """
            {
              "name": "Road Trip Punjabi",
              "relatedStreams": [
                { "url": "/watch?v=9bZkp7q19f0", "title": "Lover", "uploaderName": "Diljit Dosanjh", "duration": 191 }
              ]
            }
        """.trimIndent()
        val piped = MusicSyncEngine.parsePipedPlaylistResponse(pipedJson, "PLpunjabi12345")
        assertNotNull(piped)
        assertEquals("Road Trip Punjabi", piped!!.title)
        assertEquals("yt://9bZkp7q19f0", piped.tracks.first().streamUrl)

        val invidiousJson = """
            {
              "title": "90s Classics",
              "videos": [
                { "videoId": "kJQP7kiw5Fk", "title": "Pehla Nasha", "author": "Udit Narayan", "lengthSeconds": 290 }
              ]
            }
        """.trimIndent()
        val inv = MusicSyncEngine.parseInvidiousPlaylistResponse(invidiousJson, "PL90s12345678")
        assertNotNull(inv)
        assertEquals("90s Classics", inv!!.title)
        assertEquals(290L, inv.tracks.first().durationSec)

        val html = """<html><script>var ytInitialData = {"metadata":{"title":"Demo {Nested}"}};</script></html>"""
        val extracted = MusicSyncEngine.extractYtInitialDataJson(html)
        assertEquals("""{"metadata":{"title":"Demo {Nested}"}}""", extracted)
    }

    @Test
    fun `findStrictStudioTrackMatch never returns a different song and enforces bidirectional title, duration, and artist match`() {
        // 1. Rejects partial-word false positives ("Tum Se" != "Tum Se Hi", "Love" != "Love Story")
        assertFalse(MusicSyncEngine.isStrongTitleMatch("Tum Se Hi - Jab We Met | Mohit Chauhan", "Tum Se"))
        assertFalse(MusicSyncEngine.isStrongTitleMatch("Love Story - Taylor Swift", "Love"))
        assertFalse(MusicSyncEngine.isStrongTitleMatch("Tera Yaar Hoon Main | Sonu Ke Titu Ki Sweety", "Tera Yaar"))

        // 2. Accepts exact core song title matches (with YouTube pipes/brackets/artist prefixes)
        assertTrue(MusicSyncEngine.isStrongTitleMatch("Kesariya - Official Video | Brahmastra", "Kesariya"))
        assertTrue(MusicSyncEngine.isStrongTitleMatch("Arijit Singh - Tum Hi Ho | Aashiqui 2", "Tum Hi Ho"))
        assertTrue(MusicSyncEngine.isStrongTitleMatch("Apna Bana Le (From \"Bhediya\")", "Apna Bana Le"))

        // 3. Rejects duration mismatch & picks exact artist when two songs share the same title
        val wrongDuration = MusicTrack(
            id = "saavn_short",
            title = "Tum Hi Ho",
            artist = "Random Cover Band",
            streamUrl = "https://aac.saavncdn.com/wrong_96.mp4",
            sourceType = MusicSourceType.DIRECT_URL,
            durationSec = 110L
        )
        val wrongSong = MusicTrack(
            id = "saavn_other",
            title = "Tum Se",
            artist = "Arijit Singh",
            streamUrl = "https://aac.saavncdn.com/tumse_96.mp4",
            sourceType = MusicSourceType.DIRECT_URL,
            durationSec = 262L
        )
        val exactSong = MusicTrack(
            id = "saavn_exact",
            title = "Tum Hi Ho",
            artist = "Arijit Singh",
            streamUrl = "https://aac.saavncdn.com/tumhiho_96.mp4",
            sourceType = MusicSourceType.DIRECT_URL,
            durationSec = 262L
        )

        val matched = MusicSyncEngine.findStrictStudioTrackMatch(
            youtubeTitle = "Tum Hi Ho - Full Video | Aashiqui 2 | Arijit Singh",
            youtubeArtist = "T-Series",
            youtubeDurationSec = 278L,
            candidates = listOf(wrongSong, wrongDuration, exactSong)
        )
        assertNotNull(matched)
        assertEquals("saavn_exact", matched!!.id)

        // 4. Returns null (never guesses a wrong song) if only non-matching tracks exist
        val noMatch = MusicSyncEngine.findStrictStudioTrackMatch(
            youtubeTitle = "Rare Regional College Song XYZ",
            youtubeArtist = "Campus Band",
            youtubeDurationSec = 240L,
            candidates = listOf(wrongSong, exactSong)
        )
        assertNull(noMatch)

        // 5. Never substitutes studio audio for remixes/lofi/unplugged/covers
        val remixBlocked = MusicSyncEngine.findStrictStudioTrackMatch(
            youtubeTitle = "Tum Hi Ho (Slowed + Reverb Lo-Fi)",
            youtubeArtist = "Lofi Studio",
            youtubeDurationSec = 262L,
            candidates = listOf(exactSong)
        )
        assertNull(remixBlocked)
    }

    @Test
    fun `parseYouTubeMusicPlaylistResponse excludes recommended carousel songs`() {
        val ytmWithCarousel = """
            {
              "header": {
                "musicDetailHeaderRenderer": { "title": { "runs": [ { "text": "My Exact Playlist" } ] } }
              },
              "contents": {
                "musicPlaylistShelfRenderer": {
                  "contents": [
                    {
                      "musicResponsiveListItemRenderer": {
                        "playlistItemData": { "videoId": "BddP6PYo2gs" },
                        "flexColumns": [
                          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Kesariya" } ] } } },
                          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Arijit Singh" }, { "text": " • " }, { "text": "4:28" } ] } } }
                        ]
                      }
                    }
                  ]
                },
                "musicCarouselShelfRenderer": {
                  "contents": [
                    {
                      "musicResponsiveListItemRenderer": {
                        "playlistItemData": { "videoId": "kJQP7kiw5Fk" },
                        "flexColumns": [
                          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Unrelated Recommended Song" } ] } } }
                        ]
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val imported = MusicSyncEngine.parseYouTubeMusicPlaylistResponse(ytmWithCarousel, "PLexact12345")
        assertNotNull(imported)
        assertEquals(1, imported!!.tracks.size)
        assertEquals("yt_BddP6PYo2gs", imported.tracks.first().id)
    }

    @Test
    fun `stripBracketedContent handles all bracket styles safely without regex hazards`() {
        assertEquals(
            "Kesariya  ",
            MusicSyncEngine.stripBracketedContent("Kesariya (Official Video) [4K] {HD} 【Brahmastra】").trim() + "  "
        )
        assertEquals(
            "Apna Bana Le",
            MusicSyncEngine.cleanTitleForStudioQuery("Apna Bana Le (From \"Bhediya\") [Full Audio] {2022} 【Lyrics】")
        )
        // Malformed unmatched brackets never crash
        assertEquals("Raatan Lambiyan", MusicSyncEngine.cleanTitleForStudioQuery("Raatan Lambiyan [Unclosed"))
        assertEquals("Raatan Lambiyan Unopened", MusicSyncEngine.cleanTitleForStudioQuery("Raatan Lambiyan } Unopened"))
    }

    @Test
    fun `findStrictStudioTrackMatch rejects short generic titles by different artists`() {
        val wrongArtistShortSong = MusicTrack(
            id = "saavn_dil_other",
            title = "Dil",
            artist = "Kaushik Guddu",
            streamUrl = "https://aac.saavncdn.com/dil_other_96.mp4",
            sourceType = MusicSourceType.DIRECT_URL,
            durationSec = 240L
        )
        val sameArtistShortSong = MusicTrack(
            id = "saavn_dil_shreya",
            title = "Dil",
            artist = "Shreya Ghoshal",
            streamUrl = "https://aac.saavncdn.com/dil_shreya_96.mp4",
            sourceType = MusicSourceType.DIRECT_URL,
            durationSec = 242L
        )

        // When only a different artist's song named "Dil" is returned, MUST return null (never play wrong song!)
        assertNull(
            MusicSyncEngine.findStrictStudioTrackMatch(
                youtubeTitle = "Dil - Official Video | Shreya Ghoshal",
                youtubeArtist = "T-Series",
                youtubeDurationSec = 240L,
                candidates = listOf(wrongArtistShortSong)
            )
        )

        // When the matching artist's "Dil" is present, returns exact song
        val matched = MusicSyncEngine.findStrictStudioTrackMatch(
            youtubeTitle = "Dil - Official Video | Shreya Ghoshal",
            youtubeArtist = "T-Series",
            youtubeDurationSec = 240L,
            candidates = listOf(wrongArtistShortSong, sameArtistShortSong)
        )
        assertNotNull(matched)
        assertEquals("saavn_dil_shreya", matched!!.id)
    }

    @Test
    fun `pickYouTubeAudioCandidates falls back to streamingData formats when adaptiveFormats has no direct audio URL`() {
        val playerJson = """
            {
              "playabilityStatus": { "status": "OK" },
              "videoDetails": { "lengthSeconds": "195", "isLive": false },
              "streamingData": {
                "adaptiveFormats": [
                  { "itag": 140, "signatureCipher": "s=encrypted", "mimeType": "audio/mp4" }
                ],
                "formats": [
                  { "itag": 18, "url": "https://rr1.googlevideo.com/muxed_18.mp4", "mimeType": "video/mp4", "bitrate": 450000 }
                ]
              }
            }
        """.trimIndent()

        val candidates = MusicSyncEngine.pickYouTubeAudioCandidates(playerJson, dataSaverEnabled = true, userAgent = "UA")
        assertEquals(1, candidates.size)
        assertEquals("https://rr1.googlevideo.com/muxed_18.mp4", candidates.first().streamUrl)
        assertEquals(195L, candidates.first().durationSec)
    }

    @Test
    fun `isAllowedYouTubeMusicHost permits YouTube Music and Google auth domains and blocks external domains`() {
        assertTrue(isAllowedYouTubeMusicHost("music.youtube.com"))
        assertTrue(isAllowedYouTubeMusicHost("m.youtube.com"))
        assertTrue(isAllowedYouTubeMusicHost("www.youtube.com"))
        assertTrue(isAllowedYouTubeMusicHost("accounts.google.com"))
        assertTrue(isAllowedYouTubeMusicHost("i.ytimg.com"))
        assertTrue(isAllowedYouTubeMusicHost("lh3.googleusercontent.com"))
        assertFalse(isAllowedYouTubeMusicHost("evil-phish.example.com"))
        assertFalse(isAllowedYouTubeMusicHost("youtube.com.evil.org"))
        assertFalse(isAllowedYouTubeMusicHost(""))
        assertFalse(isAllowedYouTubeMusicHost(null))
    }

    @Test
    fun `MusicTogetherUiState marks web player session active and holds web sync command`() {
        val track = MusicTrack(
            id = "yt_BddP6PYo2gs",
            title = "Kesariya",
            artist = "Arijit Singh",
            streamUrl = "yt://BddP6PYo2gs",
            sourceType = MusicSourceType.YOUTUBE,
            durationSec = 268L
        )
        val cmd = MusicWebPlaybackCommand(
            commandId = 3L,
            videoId = "BddP6PYo2gs",
            shouldPlay = true,
            positionMs = 42_000L,
            seekRequested = true
        )
        val state = MusicTogetherUiState(
            currentTrack = track,
            isWebPlayerMode = true,
            isPlaying = false,
            webPlayerCommand = cmd
        )
        assertTrue(state.hasActiveMusic)
        assertEquals("BddP6PYo2gs", state.webPlayerCommand.videoId)
        assertEquals(42_000L, state.webPlayerCommand.positionMs)
    }

    @Test
    fun `YouTube connected web builders use full mobile YouTube catalog URLs`() {
        assertEquals("https://m.youtube.com/", YTM_HOME_URL)
        assertEquals("https://m.youtube.com/watch?v=BddP6PYo2gs", buildYouTubeWatchUrl("BddP6PYo2gs"))
        assertEquals("https://m.youtube.com/results?search_query=kesariya%20song", buildYouTubeSearchUrl("kesariya song"))
        assertEquals("https://m.youtube.com/playlist?list=LL", buildYouTubePlaylistUrl("LL"))
        assertEquals("https://m.youtube.com/playlist?list=WL", buildYouTubePlaylistUrl("WL"))
        assertEquals("https://m.youtube.com/playlist?list=PL1234567890abcdef", buildYouTubePlaylistUrl("PL1234567890abcdef"))
        assertEquals(YTM_PLAYLISTS_URL, buildYouTubePlaylistUrl("javascript:alert(1)"))
    }

    @Test
    fun `buildYouTubeSignInUrl encodes same Gmail hint safely and omits invalid hints`() {
        val withEmail = buildYouTubeSignInUrl("rahul.verma@gmail.com")
        assertTrue(withEmail.startsWith("https://accounts.google.com/ServiceLogin?service=youtube"))
        assertTrue(withEmail.contains("Email=rahul.verma%40gmail.com"))
        assertTrue(withEmail.contains("continue=https%3A%2F%2Fm.youtube.com%2Ffeed%2Flibrary"))

        val withBadEmail = buildYouTubeSignInUrl("not an email\n<script>")
        assertFalse(withBadEmail.contains("Email="))
    }

    @Test
    fun `extractSharedYouTubeUrl parses official YouTube app share text and rejects unsafe links`() {
        assertEquals(
            "https://m.youtube.com/watch?v=BddP6PYo2gs",
            extractSharedYouTubeUrl("Kesariya - Brahmastra\nhttps://youtu.be/BddP6PYo2gs?si=abc123")
        )
        assertEquals(
            "https://m.youtube.com/watch?v=9bZkp7q19f0",
            extractSharedYouTubeUrl("Watch this https://www.youtube.com/watch?v=9bZkp7q19f0&feature=share")
        )
        assertEquals(
            "https://m.youtube.com/playlist?list=PL1234567890abcdef",
            extractSharedYouTubeUrl("Check out my playlist:\nhttps://youtube.com/playlist?list=PL1234567890abcdef&si=test")
        )
        assertNull(extractSharedYouTubeUrl("https://evil.example.com/watch?v=BddP6PYo2gs"))
        assertNull(extractSharedYouTubeUrl("javascript:alert(1)"))
        assertNull(extractSharedYouTubeUrl("just plain chat message"))
    }

    @Test
    fun `parseDiscoveredPlaylistsJson round-trips valid playlists and strips unsafe ids and thumbnails`() {
        val input = listOf(
            SyncedYouTubePlaylist(
                id = "PLabc1234567890",
                title = "Road Trip \"Hindi\" Mix",
                thumbnailUrl = "https://i.ytimg.com/vi/BddP6PYo2gs/hqdefault.jpg",
                subtitle = "24 videos"
            ),
            SyncedYouTubePlaylist(
                id = "LL",
                title = "Liked Videos",
                thumbnailUrl = "http://insecure.example.com/thumb.jpg",
                subtitle = "Saved"
            )
        )
        val encoded = encodeSyncedPlaylistsJson(input)
        val parsed = parseDiscoveredPlaylistsJson(encoded)
        assertEquals(2, parsed.size)
        assertEquals("PLabc1234567890", parsed[0].id)
        assertEquals("Road Trip \"Hindi\" Mix", parsed[0].title)
        assertEquals("https://i.ytimg.com/vi/BddP6PYo2gs/hqdefault.jpg", parsed[0].thumbnailUrl)
        assertEquals("LL", parsed[1].id)
        assertEquals("", parsed[1].thumbnailUrl)

        val malicious = """[
            {"id":"javascript:alert(1)","title":"Bad","thumbnailUrl":"https://i.ytimg.com/a.jpg"},
            {"id":"PLok1234567890","title":"Valid List","thumbnailUrl":"https://evil.example.com/tracker.png"}
        ]"""
        val filtered = parseDiscoveredPlaylistsJson(malicious)
        assertEquals(1, filtered.size)
        assertEquals("PLok1234567890", filtered[0].id)
        assertEquals("", filtered[0].thumbnailUrl)
    }

    @Test
    fun `YouTubeDataApiClient parses playlists, playlist items, liked videos, and API error reasons cleanly`() {
        val playlistsJson = """
            {
              "kind": "youtube#playlistListResponse",
              "items": [
                {
                  "id": "PLreal1234567890",
                  "snippet": {
                    "title": "Evening \"Chai\" Mix",
                    "description": "Soft Hindi songs",
                    "thumbnails": {
                      "high": { "url": "https://i.ytimg.com/vi/BddP6PYo2gs/hqdefault.jpg" }
                    }
                  },
                  "contentDetails": { "itemCount": 24 }
                },
                {
                  "id": "bad;id",
                  "snippet": { "title": "Invalid" }
                },
                {
                  "id": "PLuntrustedThumb01",
                  "snippet": {
                    "title": "Safe Title",
                    "thumbnails": {
                      "high": { "url": "https://tracker.evil.example/pixel.png" }
                    }
                  },
                  "contentDetails": { "itemCount": 3 }
                }
              ]
            }
        """.trimIndent()
        val playlists = YouTubeDataApiClient.parsePlaylistsApiResponse(playlistsJson)
        assertEquals(2, playlists.size)
        assertEquals("PLreal1234567890", playlists[0].id)
        assertEquals("Evening \"Chai\" Mix", playlists[0].title)
        assertEquals(24, playlists[0].itemCount)
        assertEquals("24 videos", playlists[0].subtitle)
        assertEquals("https://i.ytimg.com/vi/BddP6PYo2gs/hqdefault.jpg", playlists[0].thumbnailUrl)
        assertEquals("PLuntrustedThumb01", playlists[1].id)
        assertEquals("", playlists[1].thumbnailUrl)

        val itemsJson = """
            {
              "items": [
                {
                  "snippet": {
                    "title": "Kesariya",
                    "videoOwnerChannelTitle": "Sony Music India",
                    "position": 1,
                    "resourceId": { "videoId": "BddP6PYo2gs" },
                    "thumbnails": { "medium": { "url": "https://i.ytimg.com/vi/BddP6PYo2gs/mqdefault.jpg" } }
                  },
                  "contentDetails": { "videoId": "BddP6PYo2gs" }
                },
                {
                  "snippet": {
                    "title": "Deleted video",
                    "position": 2,
                    "resourceId": { "videoId": "9bZkp7q19f0" }
                  }
                },
                {
                  "snippet": {
                    "title": "Private video",
                    "position": 3,
                    "resourceId": { "videoId": "kJQP7kiw5Fk" }
                  }
                },
                {
                  "snippet": {
                    "title": "Apna Bana Le",
                    "channelTitle": "Zee Music Company",
                    "position": 0,
                    "resourceId": { "videoId": "ElZfdU54Cp8" }
                  }
                }
              ]
            }
        """.trimIndent()
        val items = YouTubeDataApiClient.parsePlaylistItemsApiResponse(itemsJson)
        assertEquals(2, items.size)
        assertEquals("ElZfdU54Cp8", items[0].videoId)
        assertEquals("Apna Bana Le", items[0].title)
        assertEquals("BddP6PYo2gs", items[1].videoId)
        assertEquals("Sony Music India", items[1].channelTitle)

        val likedJson = """
            {
              "items": [
                {
                  "id": "BddP6PYo2gs",
                  "snippet": {
                    "title": "Kesariya - Official",
                    "channelTitle": "Sony Music India",
                    "thumbnails": { "high": { "url": "https://i.ytimg.com/vi/BddP6PYo2gs/hqdefault.jpg" } }
                  }
                }
              ]
            }
        """.trimIndent()
        val liked = YouTubeDataApiClient.parseLikedVideosApiResponse(likedJson)
        assertEquals(1, liked.size)
        assertEquals("BddP6PYo2gs", liked[0].videoId)
        assertEquals("Kesariya - Official", liked[0].title)

        val quotaErr = """
            {
              "error": {
                "code": 403,
                "message": "The request cannot be completed because you have exceeded your quota.",
                "errors": [ { "reason": "quotaExceeded" } ]
              }
            }
        """.trimIndent()
        assertEquals("quotaExceeded", YouTubeDataApiClient.parseApiErrorReason(quotaErr))
        assertTrue(YouTubeDataApiClient.friendlyForbiddenMessage("quotaExceeded", "").contains("quota", ignoreCase = true))
        assertTrue(YouTubeDataApiClient.friendlyForbiddenMessage("accessNotConfigured", "").contains("Google Cloud Console"))
        assertTrue(YouTubeDataApiClient.friendlyForbiddenMessage("insufficientPermissions", "").contains("permission", ignoreCase = true))
    }
}
