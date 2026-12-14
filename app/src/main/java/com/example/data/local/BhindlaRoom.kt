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

@Database(
    entities = [
        CachedAlarmEntity::class,
        AlarmHistoryEntity::class,
        CachedRecordEntity::class,
        CachedSyllabusEntity::class,
        PendingSyncEntity::class,
        OfflineSnapshotEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class BhindlaDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmLocalDao
    abstract fun cacheDao(): OfflineCacheDao
    abstract fun syllabusDao(): SyllabusLocalDao
    abstract fun pendingSyncDao(): PendingSyncDao
    abstract fun snapshotDao(): OfflineSnapshotDao

    companion object {
        @Volatile
        private var INSTANCE: BhindlaDatabase? = null

        fun getInstance(context: Context): BhindlaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BhindlaDatabase::class.java,
                    "bhindla_offline.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
