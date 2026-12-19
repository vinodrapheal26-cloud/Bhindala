package com.example.music

import com.example.data.local.CachedYouTubeItemEntity
import com.example.data.local.CachedYouTubePlaylistEntity
import com.example.data.local.YouTubeLibraryDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Offline Room cache repository for the user's official YouTube Data API v3 playlists,
 * playlist items, and Liked videos/songs. Strictly scoped per [ownerUid].
 */
class YouTubeLibraryCacheRepository(
    private val dao: YouTubeLibraryDao
) {
    fun observePlaylists(ownerUid: String): Flow<List<SyncedYouTubePlaylist>> =
        dao.observePlaylists(ownerUid).map { rows ->
            rows.map { row ->
                SyncedYouTubePlaylist(
                    id = row.playlistId,
                    title = row.title,
                    thumbnailUrl = row.thumbnailUrl,
                    subtitle = if (row.itemCount > 0) "${row.itemCount} videos" else row.description,
                    itemCount = row.itemCount,
                    isLikedPlaylist = row.isLikedPlaylist
                )
            }
        }

    fun observeItems(ownerUid: String, playlistId: String): Flow<List<YouTubeLibraryItem>> =
        dao.observeItems(ownerUid, playlistId).map { rows ->
            rows.map { row ->
                YouTubeLibraryItem(
                    videoId = row.videoId,
                    title = row.title,
                    channelTitle = row.channelTitle,
                    thumbnailUrl = row.thumbnailUrl,
                    position = row.position
                )
            }
        }

    suspend fun getCachedItems(ownerUid: String, playlistId: String): List<YouTubeLibraryItem> =
        dao.getItems(ownerUid, playlistId).map { row ->
            YouTubeLibraryItem(
                videoId = row.videoId,
                title = row.title,
                channelTitle = row.channelTitle,
                thumbnailUrl = row.thumbnailUrl,
                position = row.position
            )
        }

    suspend fun replacePlaylists(ownerUid: String, playlists: List<SyncedYouTubePlaylist>) {
        val now = System.currentTimeMillis()
        val entities = playlists.map { pl ->
            CachedYouTubePlaylistEntity(
                cacheKey = "${ownerUid}_${pl.id}",
                ownerUid = ownerUid,
                playlistId = pl.id,
                title = pl.title,
                description = pl.subtitle,
                thumbnailUrl = pl.thumbnailUrl,
                itemCount = pl.itemCount,
                isLikedPlaylist = pl.isLikedPlaylist,
                updatedAtMillis = now
            )
        }
        dao.replacePlaylistsForUser(ownerUid, entities)
    }

    suspend fun replaceItems(
        ownerUid: String,
        playlistId: String,
        items: List<YouTubeLibraryItem>
    ) {
        val now = System.currentTimeMillis()
        val entities = items.map { item ->
            CachedYouTubeItemEntity(
                cacheKey = "${ownerUid}_${playlistId}_${item.videoId}",
                ownerUid = ownerUid,
                playlistId = playlistId,
                videoId = item.videoId,
                title = item.title,
                channelTitle = item.channelTitle,
                thumbnailUrl = item.thumbnailUrl,
                position = item.position,
                updatedAtMillis = now
            )
        }
        dao.replaceItemsForPlaylist(ownerUid, playlistId, entities)
    }

    suspend fun clearUserLibrary(ownerUid: String) {
        dao.clearAllItemsForUser(ownerUid)
        dao.clearPlaylistsForUser(ownerUid)
    }
}
