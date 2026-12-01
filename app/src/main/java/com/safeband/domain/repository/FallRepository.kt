package com.safeband.domain.repository

import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.FallStatus
import kotlinx.coroutines.flow.Flow

interface FallRepository {
    fun observePending(): Flow<FallEvent?>
    fun observeRecent(limit: Int = 50): Flow<List<FallEvent>>
    suspend fun save(fall: FallEvent)
    suspend fun find(key: String): FallEvent?
    suspend fun pending(): List<FallEvent>
    suspend fun updateStatus(key: String, status: FallStatus)
}
