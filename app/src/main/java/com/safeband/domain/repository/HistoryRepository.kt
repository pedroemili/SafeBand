package com.safeband.domain.repository

import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeHistory(
        type: HistoryEventType? = null,
        fromEpochMillis: Long? = null,
        toEpochMillis: Long? = null,
    ): Flow<List<HistoryEvent>>

    suspend fun record(event: HistoryEvent)
}
