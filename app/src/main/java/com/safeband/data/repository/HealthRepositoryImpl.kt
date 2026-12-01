package com.safeband.data.repository

import com.safeband.database.dao.HeartRateDao
import com.safeband.database.entity.HeartRateMeasurementEntity
import com.safeband.domain.model.HeartRateMeasurement
import com.safeband.domain.model.HeartRateSummary
import com.safeband.domain.model.SignalQuality
import com.safeband.domain.repository.HealthRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HealthRepositoryImpl @Inject constructor(
    private val dao: HeartRateDao,
) : HealthRepository {
    override fun observeMeasurements(limit: Int): Flow<List<HeartRateMeasurement>> =
        dao.observeRecent(limit).map { entities -> entities.map(HeartRateMeasurementEntity::toDomain) }

    override fun observeSummary(): Flow<HeartRateSummary> = dao.observeSummary().map {
        HeartRateSummary(it.minimumBpm, it.maximumBpm, it.count)
    }

    override suspend fun save(measurement: HeartRateMeasurement) {
        dao.insert(measurement.toEntity())
    }

    override suspend fun pendingMeasurements(): List<HeartRateMeasurement> =
        dao.pending().map(HeartRateMeasurementEntity::toDomain)

    override suspend fun markMeasurementsSynced(ids: List<Long>) {
        if (ids.isNotEmpty()) dao.markSynced(ids)
    }
}

internal fun HeartRateMeasurementEntity.toDomain() = HeartRateMeasurement(
    id = id,
    deviceAddress = deviceAddress,
    bpm = bpm,
    quality = SignalQuality.entries.find { it.name == quality } ?: SignalQuality.UNKNOWN,
    sequence = sequence,
    measuredAtEpochMillis = measuredAtEpochMillis,
    receivedAtEpochMillis = receivedAtEpochMillis,
    pendingSync = pendingSync,
)

internal fun HeartRateMeasurement.toEntity() = HeartRateMeasurementEntity(
    id = id,
    deviceAddress = deviceAddress,
    bpm = bpm,
    quality = quality.name,
    sequence = sequence,
    measuredAtEpochMillis = measuredAtEpochMillis,
    receivedAtEpochMillis = receivedAtEpochMillis,
    pendingSync = pendingSync,
)
