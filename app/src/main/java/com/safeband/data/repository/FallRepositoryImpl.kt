package com.safeband.data.repository

import com.safeband.database.dao.FallEventDao
import com.safeband.database.entity.FallEventEntity
import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.FallStatus
import com.safeband.domain.repository.FallRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FallRepositoryImpl @Inject constructor(
    private val dao: FallEventDao,
) : FallRepository {
    override fun observePending(): Flow<FallEvent?> =
        dao.observePending().map { it?.toDomain() }

    override fun observeRecent(limit: Int): Flow<List<FallEvent>> =
        dao.observeRecent(limit).map { events -> events.map(FallEventEntity::toDomain) }

    override suspend fun save(fall: FallEvent) {
        dao.insertIfAbsent(fall.toEntity())
    }

    override suspend fun find(key: String): FallEvent? = dao.find(key)?.toDomain()

    override suspend fun pending(): List<FallEvent> = dao.pending().map(FallEventEntity::toDomain)

    override suspend fun updateStatus(key: String, status: FallStatus) {
        dao.updateStatus(key, status.name)
    }
}

internal fun FallEventEntity.toDomain() = FallEvent(
    key = key,
    deviceAddress = deviceAddress,
    deviceEventId = deviceEventId,
    detectedAtEpochMillis = detectedAtEpochMillis,
    timestampEstimated = timestampEstimated,
    receivedAtEpochMillis = receivedAtEpochMillis,
    peakAccelerationMilliG = peakAccelerationMilliG,
    orientationChangeDegrees = orientationChangeDegrees,
    inactivitySeconds = inactivitySeconds,
    algorithmVersion = algorithmVersion,
    evidenceFlags = evidenceFlags,
    status = FallStatus.entries.find { it.name == status } ?: FallStatus.ALERT_FAILED,
    confirmationDeadlineEpochMillis = confirmationDeadlineEpochMillis,
)

internal fun FallEvent.toEntity() = FallEventEntity(
    key = key,
    deviceAddress = deviceAddress,
    deviceEventId = deviceEventId,
    detectedAtEpochMillis = detectedAtEpochMillis,
    timestampEstimated = timestampEstimated,
    receivedAtEpochMillis = receivedAtEpochMillis,
    peakAccelerationMilliG = peakAccelerationMilliG,
    orientationChangeDegrees = orientationChangeDegrees,
    inactivitySeconds = inactivitySeconds,
    algorithmVersion = algorithmVersion,
    evidenceFlags = evidenceFlags,
    status = status.name,
    confirmationDeadlineEpochMillis = confirmationDeadlineEpochMillis,
)
