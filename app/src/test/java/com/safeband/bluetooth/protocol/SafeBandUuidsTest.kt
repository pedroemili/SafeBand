package com.safeband.bluetooth.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class SafeBandUuidsTest {
    @Test
    fun `los UUID coinciden exactamente con SafeBand v1`() {
        assertEquals("3a7e4087-6d21-5c2a-bb17-582237ab4d4d", SafeBandUuids.SERVICE.toString())
        assertEquals("9574314e-a991-53ca-801f-a51fbad9cb25", SafeBandUuids.HEART_RATE.toString())
        assertEquals("c512f632-3fc7-55ff-83e5-861c548fae26", SafeBandUuids.MOTION.toString())
        assertEquals("b17f7d80-b773-5930-b6e4-1e8f480d8ae1", SafeBandUuids.FALL_EVENT.toString())
        assertEquals("78a8f826-6fb2-5b00-88e6-38c574469240", SafeBandUuids.DEVICE_STATUS.toString())
        assertEquals("2260b31d-f4bd-5e6c-b550-230f1d9dc607", SafeBandUuids.CONTROL_POINT.toString())
    }
}
