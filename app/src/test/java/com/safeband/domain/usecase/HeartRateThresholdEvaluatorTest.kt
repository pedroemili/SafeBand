package com.safeband.domain.usecase

import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.model.SignalQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeartRateThresholdEvaluatorTest {
    private val evaluator = HeartRateThresholdEvaluator(requiredConsecutiveReadings = 3)

    @Test
    fun `does not alert on isolated high reading`() {
        assertNull(evaluator.evaluate(reading(150), 50, 120))
        assertNull(evaluator.evaluate(reading(80), 50, 120))
        assertNull(evaluator.evaluate(reading(150), 50, 120))
    }

    @Test
    fun `alerts once after consecutive readings and rearms after normal zone`() {
        assertNull(evaluator.evaluate(reading(150), 50, 120))
        assertNull(evaluator.evaluate(reading(151), 50, 120))
        assertEquals(HeartRateZone.HIGH, evaluator.evaluate(reading(152), 50, 120))
        assertNull(evaluator.evaluate(reading(153), 50, 120))

        repeat(3) { assertNull(evaluator.evaluate(reading(80), 50, 120)) }
        repeat(2) { assertNull(evaluator.evaluate(reading(45), 50, 120)) }
        assertEquals(HeartRateZone.LOW, evaluator.evaluate(reading(45), 50, 120))
    }

    private fun reading(bpm: Int) = HeartRateReading(
        bpm = bpm,
        quality = SignalQuality.GOOD,
        sequence = 1,
        receivedAtEpochMillis = 1_000L,
    )
}
