package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_alarms")
data class CachedAlarmEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val label: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean,
    val repeatDaysCsv: String, // e.g., "1,2,3,4,5"
    val soundUri: String,
    val soundName: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "alarm_history")
data class AlarmHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alarmId: String,
    val label: String,
    val status: String, // TRIGGERED, SNOOZED, DISMISSED
    val timestampLabel: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_records")
data class CachedRecordEntity(
    @PrimaryKey val cacheKey: String, // "${collection}_${docId}"
    val collectionName: String,
    val docId: String,
    val userId: String,
    val recordDate: String,
    val summaryText: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/** Full offline cache of College Syllabus subjects so students can read & check off sub-units 100% offline. */
@Entity(tableName = "cached_syllabus")
data class CachedSyllabusEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val authorName: String,
    val sharedSpaceId: String,
    val sharingPermission: String,
    val sharedViewerUidsCsv: String,
    val recordDate: String,
    val subjectName: String,
    val paperCode: String,
    val examDate: String,
    val unitsJson: String,
    val totalSubUnits: Long,
    val completedSubUnits: Long,
    val sourceType: String,
    val planningScope: String,
    val privateOnly: Boolean,
    val pendingSync: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/** Local offline-first write queue flushed automatically to Firestore whenever connectivity returns. */
@Entity(tableName = "pending_sync_queue")
data class PendingSyncEntity(
    @PrimaryKey val queueKey: String, // "${collectionName}_${docId}"
    val userId: String,
    val collectionName: String,
    val docId: String,
    val operation: String, // SET, UPDATE, DELETE
    val payloadJson: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val retryCount: Int = 0
)

/** Local offline snapshot store for Schedules, To-Do tasks, and Health logs. */
@Entity(tableName = "offline_snapshots")
data class OfflineSnapshotEntity(
    @PrimaryKey val snapshotKey: String, // "${userId}_${collectionName}_${docId}"
    val userId: String,
    val collectionName: String,
    val docId: String,
    val recordDate: String,
    val payloadJson: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/** Local offline-first cache of Liked Songs & Custom Playlists for instant access even without internet. */
@Entity(tableName = "cached_music_playlists")
data class CachedMusicPlaylistEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val authorName: String,
    val sharedSpaceId: String,
    val sharingPermission: String,
    val sharedViewerUidsCsv: String,
    val playlistName: String,
    val emoji: String,
    val isLikedPlaylist: Boolean,
    val tracksJson: String,
    val trackCount: Int,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/** Metadata for songs downloaded into app-private storage (`filesDir/music_downloads`) for 100% offline playback. */
@Entity(tableName = "downloaded_music_tracks")
data class DownloadedTrackEntity(
    @PrimaryKey val trackId: String,
    val userId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val canonicalStreamRef: String,
    val sourceType: String,
    val durationSec: Long,
    val bitrateKbps: Int,
    val localFilePath: String,
    val fileSizeBytes: Long,
    val downloadedAtMillis: Long = System.currentTimeMillis()
)

/** Offline Room cache of the user's real YouTube Data API v3 playlists (`playlists.list?mine=true`). */
@Entity(tableName = "cached_youtube_playlists")
data class CachedYouTubePlaylistEntity(
    @PrimaryKey val cacheKey: String, // "${ownerUid}_${playlistId}"
    val ownerUid: String,
    val playlistId: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val itemCount: Int,
    val isLikedPlaylist: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/** Offline Room cache of YouTube playlist items (`playlistItems.list`) and liked videos (`videos.list?myRating=like`). */
@Entity(tableName = "cached_youtube_items")
data class CachedYouTubeItemEntity(
    @PrimaryKey val cacheKey: String, // "${ownerUid}_${playlistId}_${videoId}"
    val ownerUid: String,
    val playlistId: String, // "LL" for liked videos
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val position: Int,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Per-date Habit Tracker cell state for My Schedule monthly grid.
 * Keyed by (ownerUid, scheduleId, dateIso) so Personal and Common completion states
 * are always tracked independently per user and previous months are preserved forever.
 */
@Entity(
    tableName = "habit_logs",
    primaryKeys = ["ownerUid", "scheduleId", "dateIso"]
)
data class HabitLogEntity(
    val ownerUid: String,
    val scheduleId: String,
    val dateIso: String, // YYYY-MM-DD
    val status: String, // COMPLETED, NOT_COMPLETED, NOT_MARKED
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Routine timing / metadata version history.
 * Allows editing a routine effective from Today, a Selected Date, or Next Month
 * without overwriting historical records.
 */
@Entity(tableName = "routine_versions")
data class RoutineVersionEntity(
    @PrimaryKey val id: String,
    val scheduleId: String,
    val userId: String,
    val effectiveFromDate: String, // YYYY-MM-DD inclusive
    val title: String,
    val startTime: String,
    val endTime: String,
    val repeatDaysCsv: String, // empty = daily or use schedule repeatDays
    val active: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Interactive subtasks / milestones inside Monthly Goals (both My Schedule & My To-Do).
 */
@Entity(tableName = "goal_subtasks")
data class GoalSubtaskEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val goalOwnerUid: String,
    val title: String,
    val completed: Boolean = false,
    val orderIndex: Int = 0,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface AlarmLocalDao {
    @Query("SELECT * FROM cached_alarms WHERE enabled = 1")
    suspend fun getAllEnabledAlarms(): List<CachedAlarmEntity>

    @Query("SELECT * FROM cached_alarms WHERE id = :alarmId LIMIT 1")
    suspend fun getAlarmById(alarmId: String): CachedAlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarms(alarms: List<CachedAlarmEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarm(alarm: CachedAlarmEntity)

    @Query("DELETE FROM cached_alarms WHERE id = :alarmId")
    suspend fun deleteAlarmById(alarmId: String)

    @Query("DELETE FROM cached_alarms WHERE userId = :userId")
    suspend fun deleteAlarmsForUser(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: AlarmHistoryEntity)

    @Query("SELECT * FROM alarm_history ORDER BY createdAtMillis DESC LIMIT 50")
    fun observeHistory(): Flow<List<AlarmHistoryEntity>>

    @Query("DELETE FROM alarm_history")
    suspend fun clearHistory()
}

@Dao
interface OfflineCacheDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<CachedRecordEntity>)

    @Query("SELECT COUNT(*) FROM cached_records WHERE userId = :userId")
    fun observeCachedCount(userId: String): Flow<Int>

    @Query("DELETE FROM cached_records WHERE userId = :userId")
    suspend fun clearUserCache(userId: String)
}

@Dao
interface SyllabusLocalDao {
    @Query("SELECT * FROM cached_syllabus WHERE userId = :userId OR planningScope = 'COMMON' OR sharedViewerUidsCsv LIKE '%' || :userId || '%' ORDER BY updatedAtMillis DESC")
    fun observeForUser(userId: String): Flow<List<CachedSyllabusEntity>>

    @Query("SELECT * FROM cached_syllabus WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CachedSyllabusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedSyllabusEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CachedSyllabusEntity>)

    @Query("DELETE FROM cached_syllabus WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM cached_syllabus WHERE userId = :userId")
    suspend fun clearForUser(userId: String)
}

@Dao
interface PendingSyncDao {
    @Query("SELECT * FROM pending_sync_queue WHERE userId = :userId ORDER BY createdAtMillis ASC")
    suspend fun getPendingForUser(userId: String): List<PendingSyncEntity>

    @Query("SELECT COUNT(*) FROM pending_sync_queue WHERE userId = :userId")
    fun observePendingCount(userId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: PendingSyncEntity)

    @Query("DELETE FROM pending_sync_queue WHERE queueKey = :queueKey")
    suspend fun remove(queueKey: String)

    @Query("UPDATE pending_sync_queue SET retryCount = retryCount + 1 WHERE queueKey = :queueKey")
    suspend fun incrementRetry(queueKey: String)

    @Query("DELETE FROM pending_sync_queue WHERE userId = :userId")
    suspend fun clearForUser(userId: String)
}

@Dao
interface OfflineSnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: OfflineSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<OfflineSnapshotEntity>)

    @Query("DELETE FROM offline_snapshots WHERE userId = :userId AND collectionName = :collectionName AND docId = :docId")
    suspend fun deleteOne(userId: String, collectionName: String, docId: String)

    @Query("SELECT COUNT(*) FROM offline_snapshots WHERE userId = :userId")
    fun observeSnapshotCount(userId: String): Flow<Int>

    @Query("DELETE FROM offline_snapshots WHERE userId = :userId")
    suspend fun clearForUser(userId: String)
}

@Dao
interface MusicPlaylistLocalDao {
    @Query("SELECT * FROM cached_music_playlists WHERE userId = :userId OR sharedViewerUidsCsv LIKE '%' || :userId || '%' ORDER BY isLikedPlaylist DESC, updatedAtMillis DESC")
    fun observeForUser(userId: String): Flow<List<CachedMusicPlaylistEntity>>

    @Query("SELECT * FROM cached_music_playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getById(playlistId: String): CachedMusicPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedMusicPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CachedMusicPlaylistEntity>)

    @Query("DELETE FROM cached_music_playlists WHERE id = :playlistId")
    suspend fun deleteById(playlistId: String)
}

@Dao
interface DownloadedTrackDao {
    @Query("SELECT * FROM downloaded_music_tracks WHERE userId = :userId ORDER BY downloadedAtMillis DESC")
    fun observeForUser(userId: String): Flow<List<DownloadedTrackEntity>>

    @Query("SELECT * FROM downloaded_music_tracks WHERE trackId = :trackId LIMIT 1")
    suspend fun getByTrackId(trackId: String): DownloadedTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadedTrackEntity)

    @Query("DELETE FROM downloaded_music_tracks WHERE trackId = :trackId")
    suspend fun deleteByTrackId(trackId: String)
}

@Dao
interface YouTubeLibraryDao {
    @Query("SELECT * FROM cached_youtube_playlists WHERE ownerUid = :ownerUid ORDER BY isLikedPlaylist DESC, updatedAtMillis DESC")
    fun observePlaylists(ownerUid: String): Flow<List<CachedYouTubePlaylistEntity>>

    @Query("SELECT * FROM cached_youtube_items WHERE ownerUid = :ownerUid AND playlistId = :playlistId ORDER BY position ASC")
    fun observeItems(ownerUid: String, playlistId: String): Flow<List<CachedYouTubeItemEntity>>

    @Query("SELECT * FROM cached_youtube_items WHERE ownerUid = :ownerUid AND playlistId = :playlistId ORDER BY position ASC")
    suspend fun getItems(ownerUid: String, playlistId: String): List<CachedYouTubeItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylists(playlists: List<CachedYouTubePlaylistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<CachedYouTubeItemEntity>)

    @Query("DELETE FROM cached_youtube_playlists WHERE ownerUid = :ownerUid")
    suspend fun clearPlaylistsForUser(ownerUid: String)

    @Query("DELETE FROM cached_youtube_items WHERE ownerUid = :ownerUid AND playlistId = :playlistId")
    suspend fun clearItemsForPlaylist(ownerUid: String, playlistId: String)

    @Query("DELETE FROM cached_youtube_items WHERE ownerUid = :ownerUid")
    suspend fun clearAllItemsForUser(ownerUid: String)

    @Transaction
    suspend fun replacePlaylistsForUser(ownerUid: String, playlists: List<CachedYouTubePlaylistEntity>) {
        clearPlaylistsForUser(ownerUid)
        if (playlists.isNotEmpty()) {
            upsertPlaylists(playlists)
        }
    }

    @Transaction
    suspend fun replaceItemsForPlaylist(
        ownerUid: String,
        playlistId: String,
        items: List<CachedYouTubeItemEntity>
    ) {
        clearItemsForPlaylist(ownerUid, playlistId)
        if (items.isNotEmpty()) {
            upsertItems(items)
        }
    }
}

@Dao
interface HabitLogDao {
    @Query("SELECT * FROM habit_logs WHERE ownerUid IN (:ownerUids) AND dateIso BETWEEN :startDate AND :endDate")
    fun observeRange(ownerUids: List<String>, startDate: String, endDate: String): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs WHERE ownerUid = :ownerUid ORDER BY dateIso DESC")
    fun observeForOwner(ownerUid: String): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs ORDER BY dateIso DESC")
    fun observeAll(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs WHERE ownerUid = :ownerUid AND scheduleId = :scheduleId AND dateIso = :dateIso LIMIT 1")
    suspend fun getOne(ownerUid: String, scheduleId: String, dateIso: String): HabitLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: HabitLogEntity)

    @Query("DELETE FROM habit_logs WHERE ownerUid = :ownerUid AND scheduleId = :scheduleId AND dateIso = :dateIso")
    suspend fun deleteOne(ownerUid: String, scheduleId: String, dateIso: String)

    @Query("DELETE FROM habit_logs WHERE scheduleId = :scheduleId")
    suspend fun deleteForSchedule(scheduleId: String)
}

@Dao
interface RoutineVersionDao {
    @Query("SELECT * FROM routine_versions ORDER BY effectiveFromDate ASC, createdAtMillis ASC")
    fun observeAll(): Flow<List<RoutineVersionEntity>>

    @Query("SELECT * FROM routine_versions WHERE scheduleId = :scheduleId ORDER BY effectiveFromDate ASC, createdAtMillis ASC")
    suspend fun getForSchedule(scheduleId: String): List<RoutineVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(version: RoutineVersionEntity)

    @Query("DELETE FROM routine_versions WHERE scheduleId = :scheduleId")
    suspend fun deleteForSchedule(scheduleId: String)
}

@Dao
interface GoalSubtaskDao {
    @Query("SELECT * FROM goal_subtasks ORDER BY orderIndex ASC, updatedAtMillis ASC")
    fun observeAll(): Flow<List<GoalSubtaskEntity>>

    @Query("SELECT * FROM goal_subtasks WHERE goalId = :goalId ORDER BY orderIndex ASC, updatedAtMillis ASC")
    suspend fun getForGoal(goalId: String): List<GoalSubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(subtask: GoalSubtaskEntity)

    @Query("DELETE FROM goal_subtasks WHERE id = :subtaskId")
    suspend fun deleteById(subtaskId: String)

    @Query("DELETE FROM goal_subtasks WHERE goalId = :goalId")
    suspend fun deleteForGoal(goalId: String)
}

@Database(
    entities = [
        CachedAlarmEntity::class,
        AlarmHistoryEntity::class,
        CachedRecordEntity::class,
        CachedSyllabusEntity::class,
        PendingSyncEntity::class,
        OfflineSnapshotEntity::class,
        CachedMusicPlaylistEntity::class,
        DownloadedTrackEntity::class,
        CachedYouTubePlaylistEntity::class,
        CachedYouTubeItemEntity::class,
        HabitLogEntity::class,
        RoutineVersionEntity::class,
        GoalSubtaskEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class BhindlaDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmLocalDao
    abstract fun cacheDao(): OfflineCacheDao
    abstract fun syllabusDao(): SyllabusLocalDao
    abstract fun pendingSyncDao(): PendingSyncDao
    abstract fun snapshotDao(): OfflineSnapshotDao
    abstract fun musicPlaylistDao(): MusicPlaylistLocalDao
    abstract fun downloadedTrackDao(): DownloadedTrackDao
    abstract fun youTubeLibraryDao(): YouTubeLibraryDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun routineVersionDao(): RoutineVersionDao
    abstract fun goalSubtaskDao(): GoalSubtaskDao

    companion object {
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `habit_logs` (
                        `ownerUid` TEXT NOT NULL,
                        `scheduleId` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`ownerUid`, `scheduleId`, `dateIso`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_versions` (
                        `id` TEXT NOT NULL,
                        `scheduleId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `effectiveFromDate` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `endTime` TEXT NOT NULL,
                        `repeatDaysCsv` TEXT NOT NULL,
                        `active` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_subtasks` (
                        `id` TEXT NOT NULL,
                        `goalId` TEXT NOT NULL,
                        `goalOwnerUid` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: BhindlaDatabase? = null

        fun getInstance(context: Context): BhindlaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BhindlaDatabase::class.java,
                    "bhindla_offline.db"
                ).addMigrations(MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
