package com.safeband.domain.usecase

import com.safeband.domain.model.HeartRateMeasurement
import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import com.safeband.domain.repository.HealthRepository
import com.safeband.domain.repository.HistoryRepository
import com.safeband.domain.repository.SettingsRepository
import com.safeband.domain.service.HealthAlertNotifier
import java.util.UUID
import javax.inject.Inject

class ProcessHeartRateReading @Inject constructor(
    private val healthRepository: HealthRepository,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val healthAlertNotifier: HealthAlertNotifier,
) {
    private val thresholdEvaluator = HeartRateThresholdEvaluator()

    suspend operator fun invoke(deviceAddress: String, reading: HeartRateReading) {
        if (!HeartRateReadingValidator.isValid(reading)) return
        healthRepository.save(
            HeartRateMeasurement(
                deviceAddress = deviceAddress,
                bpm = reading.bpm,
                quality = reading.quality,
                sequence = reading.sequence,
                measuredAtEpochMillis = reading.receivedAtEpochMillis,
                receivedAtEpochMillis = reading.receivedAtEpochMillis,
            ),
        )

        val settings = settingsRepository.current()
        val alert = thresholdEvaluator.evaluate(
            reading = reading,
            minimumBpm = settings.minimumHeartRate,
            maximumBpm = settings.maximumHeartRate,
        ) ?: return
        val type = if (alert == HeartRateZone.HIGH) {
            HistoryEventType.HEART_RATE_HIGH
        } else {
            HistoryEventType.HEART_RATE_LOW
        }
        historyRepository.record(
            HistoryEvent(
                id = UUID.randomUUID().toString(),
                type = type,
                occurredAtEpochMillis = reading.receivedAtEpochMillis,
                detail = "${reading.bpm} BPM tras $REQUIRED_CONFIRMATION_READINGS lecturas consecutivas",
            ),
        )
        if (settings.notificationsEnabled) healthAlertNotifier.heartRateOutOfRange(reading, alert)
    }

    private companion object {
        const val REQUIRED_CONFIRMATION_READINGS = 3
    }
}
