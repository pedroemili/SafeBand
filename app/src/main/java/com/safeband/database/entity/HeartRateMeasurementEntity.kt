package com.safeband.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "heart_rate_measurements",
    indices = [Index("measuredAtEpochMillis"), Index("pendingSync")],
)
data class HeartRateMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceAddress: String,
    val bpm: Int,
    val quality: String,
    val sequence: Int,
    val measuredAtEpochMillis: Long,
    val receivedAtEpochMillis: Long,
    val pendingSync: Boolean = true,
)
