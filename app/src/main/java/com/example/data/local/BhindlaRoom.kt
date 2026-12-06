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

@Database(
    entities = [CachedAlarmEntity::class, AlarmHistoryEntity::class, CachedRecordEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BhindlaDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmLocalDao
    abstract fun cacheDao(): OfflineCacheDao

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
