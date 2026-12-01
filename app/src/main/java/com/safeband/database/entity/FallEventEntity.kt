package com.safeband.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "fall_events",
    indices = [Index("detectedAtEpochMillis"), Index("status")],
)
data class FallEventEntity(
    @PrimaryKey val key: String,
    val deviceAddress: String,
    val deviceEventId: Long,
    val detectedAtEpochMillis: Long,
    val timestampEstimated: Boolean,
    val receivedAtEpochMillis: Long,
    val peakAccelerationMilliG: Int,
    val orientationChangeDegrees: Int,
    val inactivitySeconds: Int,
    val algorithmVersion: Int,
    val evidenceFlags: Int,
    val status: String,
    val confirmationDeadlineEpochMillis: Long?,
)
