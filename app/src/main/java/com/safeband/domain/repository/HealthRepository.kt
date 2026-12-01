package com.safeband.domain.repository

import com.safeband.domain.model.HeartRateMeasurement
import com.safeband.domain.model.HeartRateSummary
import kotlinx.coroutines.flow.Flow

interface HealthRepository {
    fun observeMeasurements(limit: Int = 200): Flow<List<HeartRateMeasurement>>
    fun observeSummary(): Flow<HeartRateSummary>
    suspend fun save(measurement: HeartRateMeasurement)
    suspend fun pendingMeasurements(): List<HeartRateMeasurement>
    suspend fun markMeasurementsSynced(ids: List<Long>)
}
