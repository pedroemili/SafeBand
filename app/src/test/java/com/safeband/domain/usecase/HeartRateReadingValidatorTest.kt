package com.safeband.domain.usecase

import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.model.SignalQuality
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartRateReadingValidatorTest {
    @Test
    fun `rejects unreliable signal even with plausible bpm`() {
        val reading = reading(quality = SignalQuality.NO_CONTACT)
        assertFalse(HeartRateReadingValidator.isValid(reading))
    }

    @Test
    fun `accepts good and fair plausible readings`() {
        assertTrue(HeartRateReadingValidator.isValid(reading(quality = SignalQuality.GOOD)))
        assertTrue(HeartRateReadingValidator.isValid(reading(quality = SignalQuality.FAIR)))
    }

    @Test
    fun `rejects physiologically implausible readings`() {
        assertFalse(HeartRateReadingValidator.isValid(reading(bpm = 0)))
        assertFalse(HeartRateReadingValidator.isValid(reading(bpm = 241)))
    }

    private fun reading(
        bpm: Int = 72,
        quality: SignalQuality = SignalQuality.GOOD,
    ) = HeartRateReading(bpm, quality, sequence = 1, receivedAtEpochMillis = 1_000L)
}
