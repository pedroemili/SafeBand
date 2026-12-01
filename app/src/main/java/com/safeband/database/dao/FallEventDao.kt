package com.safeband.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.safeband.database.entity.FallEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FallEventDao {
    @Query("SELECT * FROM fall_events WHERE status = 'AWAITING_CONFIRMATION' ORDER BY receivedAtEpochMillis DESC LIMIT 1")
    fun observePending(): Flow<FallEventEntity?>

    @Query("SELECT * FROM fall_events ORDER BY detectedAtEpochMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<FallEventEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(fall: FallEventEntity): Long

    @Query("SELECT * FROM fall_events WHERE `key` = :key")
    suspend fun find(key: String): FallEventEntity?

    @Query("SELECT * FROM fall_events WHERE status = 'AWAITING_CONFIRMATION' ORDER BY receivedAtEpochMillis ASC")
    suspend fun pending(): List<FallEventEntity>

    @Query("UPDATE fall_events SET status = :status WHERE `key` = :key")
    suspend fun updateStatus(key: String, status: String)
}
