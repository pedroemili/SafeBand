package com.safeband.domain.usecase

import com.safeband.domain.model.FallEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FallPoliciesTest {
    @Test
    fun `impact alone is not accepted as a fall`() {
        assertFalse(FallEvidencePolicy.hasRequiredEvidence(fall(FallEvidencePolicy.IMPACT)))
    }

    @Test
    fun `impact orientation and inactivity are accepted without mandatory free fall`() {
        val evidence = FallEvidencePolicy.IMPACT or
            FallEvidencePolicy.ORIENTATION_CHANGE or FallEvidencePolicy.INACTIVITY
        assertTrue(FallEvidencePolicy.hasRequiredEvidence(fall(evidence)))
    }

    @Test
    fun `confirmation deadline is deterministic and inclusive`() {
        val deadline = FallConfirmationPolicy.deadline(10_000L, timeoutSeconds = 30)
        assertEquals(40_000L, deadline)
        assertFalse(FallConfirmationPolicy.isOverdue(deadline, 39_999L))
        assertTrue(FallConfirmationPolicy.isOverdue(deadline, 40_000L))
    }

    private fun fall(flags: Int) = FallEvent(
        key = "device:1",
        deviceAddress = "device",
        deviceEventId = 1,
        detectedAtEpochMillis = 1_000L,
        timestampEstimated = false,
        receivedAtEpochMillis = 1_000L,
        peakAccelerationMilliG = 2_500,
        orientationChangeDegrees = 80,
        inactivitySeconds = 20,
        algorithmVersion = 1,
        evidenceFlags = flags,
    )
}
