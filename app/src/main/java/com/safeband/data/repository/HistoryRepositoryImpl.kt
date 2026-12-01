package com.safeband.data.repository

import com.safeband.database.dao.HeartRateDao
import com.safeband.database.dao.HistoryEventDao
import com.safeband.database.entity.HistoryEventEntity
import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import com.safeband.domain.repository.HistoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class HistoryRepositoryImpl @Inject constructor(
    private val historyDao: HistoryEventDao,
    private val heartRateDao: HeartRateDao,
) : HistoryRepository {
    override fun observeHistory(
        type: HistoryEventType?,
        fromEpochMillis: Long?,
        toEpochMillis: Long?,
    ): Flow<List<HistoryEvent>> = combine(
        historyDao.observeRecent(),
        heartRateDao.observeRecent(500),
    ) { events, measurements ->
        val measurementEvents = measurements.map {
            HistoryEvent(
                id = "measurement:${it.id}",
                type = HistoryEventType.MEASUREMENT_RECORDED,
                occurredAtEpochMillis = it.measuredAtEpochMillis,
                referenceId = it.id.toString(),
                detail = "${it.bpm} BPM",
            )
        }
        (events.map(HistoryEventEntity::toDomain) + measurementEvents)
            .asSequence()
            .filter { type == null || it.type == type }
            .filter { fromEpochMillis == null || it.occurredAtEpochMillis >= fromEpochMillis }
            .filter { toEpochMillis == null || it.occurredAtEpochMillis <= toEpochMillis }
            .sortedByDescending { it.occurredAtEpochMillis }
            .take(1000)
            .toList()
    }

    override suspend fun record(event: HistoryEvent) {
        historyDao.insert(
            HistoryEventEntity(
                id = event.id,
                type = event.type.name,
                occurredAtEpochMillis = event.occurredAtEpochMillis,
                referenceId = event.referenceId,
                detail = event.detail,
            ),
        )
    }
}

internal fun HistoryEventEntity.toDomain() = HistoryEvent(
    id = id,
    type = HistoryEventType.entries.find { it.name == type } ?: HistoryEventType.EMERGENCY_SMS_RESULT,
    occurredAtEpochMillis = occurredAtEpochMillis,
    referenceId = referenceId,
    detail = detail,
)
