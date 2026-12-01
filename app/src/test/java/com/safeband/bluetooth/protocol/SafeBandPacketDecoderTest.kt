package com.safeband.bluetooth.protocol

import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.model.SignalQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeBandPacketDecoderTest {
    private val receivedAt = 1_700_000_100_000L

    @Test
    fun `decodifica frecuencia cardiaca little endian`() {
        val reading = decodedOrFail(
            SafeBandPacketDecoder.decodeHeartRate(
                packetOf(0x34, 0x12, 72, 0x00, 1),
                receivedAt,
            ),
        )

        assertEquals(HeartRateReading(72, SignalQuality.GOOD, 0x1234, receivedAt), reading)
    }

    @Test
    fun `mapea todas las calidades sin convertir desconocida en usable`() {
        val expected = listOf(
            SignalQuality.UNKNOWN,
            SignalQuality.GOOD,
            SignalQuality.FAIR,
            SignalQuality.POOR,
            SignalQuality.NO_CONTACT,
            SignalQuality.SENSOR_ERROR,
        )

        expected.forEachIndexed { wireQuality, quality ->
            val reading = decodedOrFail(
                SafeBandPacketDecoder.decodeHeartRate(packetOf(0, 0, 72, 0, wireQuality), receivedAt),
            )
            assertEquals(quality, reading.quality)
        }
        assertFalse(SignalQuality.UNKNOWN.isUsable)
        assertFalse(SignalQuality.NO_CONTACT.isUsable)
        assertFalse(SignalQuality.SENSOR_ERROR.isUsable)
    }

    @Test
    fun `frecuencia admite el rango 0 a 300`() {
        listOf(0, 300).forEach { bpm ->
            val reading = decodedOrFail(
                SafeBandPacketDecoder.decodeHeartRate(
                    packetOf(0, 0, bpm and 0xff, bpm ushr 8, 1),
                    receivedAt,
                ),
            )
            assertEquals(bpm, reading.bpm)
        }
    }

    @Test
    fun `frecuencia conserva bpm cero como senal no contacto no como lectura usable`() {
        val reading = decodedOrFail(
            SafeBandPacketDecoder.decodeHeartRate(packetOf(1, 0, 0, 0, 4), receivedAt),
        )

        assertEquals(0, reading.bpm)
        assertEquals(SignalQuality.NO_CONTACT, reading.quality)
        assertFalse(reading.quality.isUsable)
    }

    @Test
    fun `frecuencia rechaza BPM y calidad fuera de protocolo`() {
        assertNull(SafeBandPacketDecoder.decodeHeartRate(packetOf(0, 0, 0x2d, 0x01, 1), receivedAt))
        assertNull(SafeBandPacketDecoder.decodeHeartRate(packetOf(0, 0, 0xff, 0xff, 1), receivedAt))
        assertNull(SafeBandPacketDecoder.decodeHeartRate(packetOf(0, 0, 72, 0, 6), receivedAt))
        assertNull(SafeBandPacketDecoder.decodeHeartRate(packetOf(0, 0, 72, 0, 0xff), receivedAt))
    }

    @Test
    fun `frecuencia exige exactamente cinco bytes`() {
        listOf(0, 4, 6).forEach { size ->
            assertNull(SafeBandPacketDecoder.decodeHeartRate(ByteArray(size), receivedAt))
        }
    }

    @Test
    fun `decodifica movimiento con signos y unidades del dominio`() {
        val sample = decodedOrFail(
            SafeBandPacketDecoder.decodeMotion(
                packetOf(
                    0x34, 0x12,
                    0xe8, 0x03,
                    0x0c, 0xfe,
                    0x2c, 0xfc,
                    0x96, 0x00,
                    0x1f, 0xff,
                    0x9c, 0xff,
                ),
                receivedAt,
            ),
        )

        assertEquals(0x1234, sample.sequence)
        assertEquals(1.0f, sample.accelerationXG, 0.0001f)
        assertEquals(-0.5f, sample.accelerationYG, 0.0001f)
        assertEquals(-0.98f, sample.accelerationZG, 0.0001f)
        assertEquals(1.5f, sample.angularVelocityXDps, 0.0001f)
        assertEquals(-2.25f, sample.angularVelocityYDps, 0.0001f)
        assertEquals(-1.0f, sample.angularVelocityZDps, 0.0001f)
        assertEquals(receivedAt, sample.receivedAtEpochMillis)
    }

    @Test
    fun `movimiento decodifica el entero con signo minimo`() {
        val packet = ByteArray(14)
        packet[3] = 0x80.toByte()

        val sample = decodedOrFail(SafeBandPacketDecoder.decodeMotion(packet, receivedAt))

        assertEquals(-32.768f, sample.accelerationXG, 0.0001f)
    }

    @Test
    fun `movimiento exige exactamente catorce bytes`() {
        listOf(0, 13, 15).forEach { size ->
            assertNull(SafeBandPacketDecoder.decodeMotion(ByteArray(size), receivedAt))
        }
    }

    @Test
    fun `decodifica estado flags bateria y epoch little endian`() {
        val status = decodedOrFail(
            SafeBandPacketDecoder.decodeDeviceStatus(
                packetOf(1, 0x0b, 85, 0, 0x04, 0x03, 0x02, 0x01),
            ),
        )

        assertEquals(DeviceStatusPacket(
            protocolVersion = 1,
            batteryPercent = 85,
            timeValid = true,
            charging = true,
            sensorFault = false,
            fallDetectionEnabled = true,
            epochSeconds = 0x0102_0304L,
        ), status)
    }

    @Test
    fun `estado decodifica fallo de sensor independientemente de otros flags`() {
        val status = decodedOrFail(
            SafeBandPacketDecoder.decodeDeviceStatus(packetOf(1, 0x04, 0, 0, 0, 0, 0, 0)),
        )

        assertFalse(status.timeValid)
        assertFalse(status.charging)
        assertTrue(status.sensorFault)
        assertFalse(status.fallDetectionEnabled)
        assertEquals(0, status.batteryPercent)
        assertNull(status.epochSeconds)
    }

    @Test
    fun `estado representa bateria y hora desconocidas con null`() {
        val status = decodedOrFail(
            SafeBandPacketDecoder.decodeDeviceStatus(packetOf(1, 0, 255, 0, 0, 0, 0, 0)),
        )

        assertNull(status.batteryPercent)
        assertNull(status.epochSeconds)
    }

    @Test
    fun `estado admite bateria en los limites`() {
        listOf(0, 100).forEach { battery ->
            val status = decodedOrFail(
                SafeBandPacketDecoder.decodeDeviceStatus(packetOf(1, 0, battery, 0, 0, 0, 0, 0)),
            )
            assertEquals(battery, status.batteryPercent)
        }
    }

    @Test
    fun `estado rechaza version bateria o reservado invalidos`() {
        assertNull(SafeBandPacketDecoder.decodeDeviceStatus(packetOf(0, 0, 50, 0, 0, 0, 0, 0)))
        assertNull(SafeBandPacketDecoder.decodeDeviceStatus(packetOf(2, 0, 50, 0, 0, 0, 0, 0)))
        assertNull(SafeBandPacketDecoder.decodeDeviceStatus(packetOf(1, 0, 101, 0, 0, 0, 0, 0)))
        assertNull(SafeBandPacketDecoder.decodeDeviceStatus(packetOf(1, 0, 254, 0, 0, 0, 0, 0)))
        assertNull(SafeBandPacketDecoder.decodeDeviceStatus(packetOf(1, 0, 50, 1, 0, 0, 0, 0)))
    }

    @Test
    fun `estado exige exactamente ocho bytes`() {
        listOf(0, 7, 9).forEach { size ->
            assertNull(SafeBandPacketDecoder.decodeDeviceStatus(ByteArray(size)))
        }
    }

    @Test
    fun `decodifica caida y construye identidad con eventId u32`() {
        val event = decodedOrFail(
            SafeBandPacketDecoder.decodeFallEvent(
                packet = packetOf(
                    0xef, 0xcd, 0xab, 0x89,
                    0x00, 0xf1, 0x53, 0x65,
                    0x92, 0x09,
                    0x57,
                    0x78, 0x00,
                    0x02,
                    0x0f,
                    0x00, 0x00,
                ),
                deviceAddress = DEVICE_ADDRESS,
                receivedAtEpochMillis = receivedAt,
            ),
        )

        assertEquals("$DEVICE_ADDRESS:2309737967", event.key)
        assertEquals(DEVICE_ADDRESS, event.deviceAddress)
        assertEquals(0x89ab_cdefL, event.deviceEventId)
        assertEquals(1_700_000_000_000L, event.detectedAtEpochMillis)
        assertFalse(event.timestampEstimated)
        assertEquals(receivedAt, event.receivedAtEpochMillis)
        assertEquals(2_450, event.peakAccelerationMilliG)
        assertEquals(87, event.orientationChangeDegrees)
        assertEquals(120, event.inactivitySeconds)
        assertEquals(2, event.algorithmVersion)
        assertEquals(0x0f, event.evidenceFlags)
    }

    @Test
    fun `caida con epoch cero estima timestamp desde recepcion`() {
        val event = decodeFallAt(receivedAt, 0L)

        assertEstimatedAtReception(event)
    }

    @Test
    fun `caida demasiado en futuro estima timestamp`() {
        val event = decodeFallAt(receivedAt, (receivedAt + TEN_MINUTES_MILLIS + 1_000L) / 1_000L)

        assertEstimatedAtReception(event)
    }

    @Test
    fun `caida demasiado antigua estima timestamp`() {
        val event = decodeFallAt(receivedAt, (receivedAt - YEAR_MILLIS - 1_000L) / 1_000L)

        assertEstimatedAtReception(event)
    }

    @Test
    fun `caida acepta exactamente los limites de plausibilidad`() {
        val atFutureLimit = decodeFallAt(receivedAt, (receivedAt + TEN_MINUTES_MILLIS) / 1_000L)
        val atPastLimit = decodeFallAt(receivedAt, (receivedAt - YEAR_MILLIS) / 1_000L)

        assertFalse(atFutureLimit.timestampEstimated)
        assertEquals(receivedAt + TEN_MINUTES_MILLIS, atFutureLimit.detectedAtEpochMillis)
        assertFalse(atPastLimit.timestampEstimated)
        assertEquals(receivedAt - YEAR_MILLIS, atPastLimit.detectedAtEpochMillis)
    }

    @Test
    fun `caida exige exactamente diecisiete bytes y reservado cero`() {
        val valid = fallPacket(1_700_000_000L)
        assertNull(SafeBandPacketDecoder.decodeFallEvent(valid.copyOf(16), DEVICE_ADDRESS, receivedAt))
        assertNull(SafeBandPacketDecoder.decodeFallEvent(valid.copyOf(18), DEVICE_ADDRESS, receivedAt))
        val nonZeroReserved = valid.copyOf().also { it[16] = 1 }
        assertNull(SafeBandPacketDecoder.decodeFallEvent(nonZeroReserved, DEVICE_ADDRESS, receivedAt))
    }

    private fun decodeFallAt(receivedAtEpochMillis: Long, eventEpochSeconds: Long): FallEvent =
        decodedOrFail(
            SafeBandPacketDecoder.decodeFallEvent(
                fallPacket(eventEpochSeconds),
                DEVICE_ADDRESS,
                receivedAtEpochMillis,
            ),
        )

    private fun assertEstimatedAtReception(event: FallEvent) {
        assertTrue(event.timestampEstimated)
        assertEquals(receivedAt, event.detectedAtEpochMillis)
        assertEquals(receivedAt, event.receivedAtEpochMillis)
    }

    private fun fallPacket(epochSeconds: Long): ByteArray {
        val packet = packetOf(
            42, 0, 0, 0,
            0, 0, 0, 0,
            0x92, 0x09,
            0x57,
            0x78, 0,
            2,
            0x0f,
            0, 0,
        )
        packet[4] = epochSeconds.toByte()
        packet[5] = (epochSeconds ushr 8).toByte()
        packet[6] = (epochSeconds ushr 16).toByte()
        packet[7] = (epochSeconds ushr 24).toByte()
        return packet
    }

    private fun packetOf(vararg values: Int): ByteArray =
        ByteArray(values.size) { index -> values[index].toByte() }

    private fun <T : Any> decodedOrFail(value: T?): T = value ?: throw AssertionError("Paquete rechazado")

    private companion object {
        const val DEVICE_ADDRESS = "AA:BB:CC:DD:EE:FF"
        const val TEN_MINUTES_MILLIS = 10L * 60L * 1_000L
        const val YEAR_MILLIS = 365L * 24L * 60L * 60L * 1_000L
    }
}
