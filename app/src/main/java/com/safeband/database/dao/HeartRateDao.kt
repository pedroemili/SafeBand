package com.safeband.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.safeband.database.entity.HeartRateMeasurementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HeartRateDao {
    @Query("SELECT * FROM heart_rate_measurements ORDER BY measuredAtEpochMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<HeartRateMeasurementEntity>>

    @Query("SELECT MIN(bpm) AS minimumBpm, MAX(bpm) AS maximumBpm, COUNT(*) AS count FROM heart_rate_measurements")
    fun observeSummary(): Flow<HeartRateSummaryProjection>

    @Insert
    suspend fun insert(measurement: HeartRateMeasurementEntity): Long

    @Query("SELECT * FROM heart_rate_measurements WHERE pendingSync = 1 ORDER BY measuredAtEpochMillis ASC LIMIT 500")
    suspend fun pending(): List<HeartRateMeasurementEntity>

    @Query("UPDATE heart_rate_measurements SET pendingSync = 0 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)
}

data class HeartRateSummaryProjection(
    val minimumBpm: Int?,
    val maximumBpm: Int?,
    val count: Long,
)
