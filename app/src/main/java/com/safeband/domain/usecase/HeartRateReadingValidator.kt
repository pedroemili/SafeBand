package com.safeband.domain.usecase

import com.safeband.domain.model.HeartRateReading

/** Evita persistir o presentar pulsos sin contacto o fuera de un rango sanitario amplio. */
object HeartRateReadingValidator {
    private val plausibleRange = 30..240

    fun isValid(reading: HeartRateReading): Boolean =
        reading.quality.isUsable && reading.bpm in plausibleRange
}
