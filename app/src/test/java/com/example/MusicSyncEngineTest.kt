package com.example

import com.example.data.model.MusicRoomRecord
import com.example.music.MusicSourceType
import com.example.music.MusicSyncEngine
import com.example.music.MusicTrack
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
}
