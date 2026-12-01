package com.safeband.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "history_events",
    indices = [Index("occurredAtEpochMillis"), Index("type")],
)
data class HistoryEventEntity(
    @PrimaryKey val id: String,
    val type: String,
    val occurredAtEpochMillis: Long,
    val referenceId: String?,
    val detail: String,
    val pendingSync: Boolean = true,
)
