package com.safeband.domain.usecase

import com.safeband.domain.model.HeartRateReading

enum class HeartRateZone { LOW, NORMAL, HIGH }

/** Requiere lecturas consecutivas y no repite una alerta hasta volver a la zona normal. */
class HeartRateThresholdEvaluator(
    private val requiredConsecutiveReadings: Int = 3,
) {
    private var candidateZone = HeartRateZone.NORMAL
    private var candidateCount = 0
    private var confirmedZone = HeartRateZone.NORMAL

    fun evaluate(
        reading: HeartRateReading,
        minimumBpm: Int,
        maximumBpm: Int,
    ): HeartRateZone? {
        require(minimumBpm < maximumBpm)
        if (!HeartRateReadingValidator.isValid(reading)) {
            resetCandidate()
            return null
        }

        val newZone = when {
            reading.bpm < minimumBpm -> HeartRateZone.LOW
            reading.bpm > maximumBpm -> HeartRateZone.HIGH
            else -> HeartRateZone.NORMAL
        }
        if (newZone == candidateZone) candidateCount++ else {
            candidateZone = newZone
            candidateCount = 1
        }
        if (candidateCount < requiredConsecutiveReadings || confirmedZone == candidateZone) return null

        confirmedZone = candidateZone
        candidateCount = 0
        return confirmedZone.takeIf { it != HeartRateZone.NORMAL }
    }

    private fun resetCandidate() {
        candidateZone = HeartRateZone.NORMAL
        candidateCount = 0
    }
}
