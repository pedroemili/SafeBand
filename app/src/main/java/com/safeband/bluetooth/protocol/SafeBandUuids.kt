package com.safeband.bluetooth.protocol

import java.util.UUID

/** UUIDs del servicio GATT propio de SafeBand. */
object SafeBandUuids {
    val SERVICE: UUID = UUID.fromString("3a7e4087-6d21-5c2a-bb17-582237ab4d4d")
    val HEART_RATE: UUID = UUID.fromString("9574314e-a991-53ca-801f-a51fbad9cb25")
    val MOTION: UUID = UUID.fromString("c512f632-3fc7-55ff-83e5-861c548fae26")
    val FALL_EVENT: UUID = UUID.fromString("b17f7d80-b773-5930-b6e4-1e8f480d8ae1")
    val DEVICE_STATUS: UUID = UUID.fromString("78a8f826-6fb2-5b00-88e6-38c574469240")
    val CONTROL_POINT: UUID = UUID.fromString("2260b31d-f4bd-5e6c-b550-230f1d9dc607")
}
