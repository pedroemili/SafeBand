package com.safeband.bluetooth.protocol

import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.model.MotionSample
import com.safeband.domain.model.SignalQuality

/** Decodificador estricto de SafeBand v1. Devuelve null ante un paquete inválido. */
object SafeBandPacketDecoder {
    private const val PROTOCOL_VERSION = 1
    private const val HEART_RATE_SIZE = 5
    private const val MOTION_SIZE = 14
    private const val DEVICE_STATUS_SIZE = 8
    private const val FALL_EVENT_SIZE = 17
    private const val MILLIS_PER_SECOND = 1_000L
    private const val MAX_FUTURE_SKEW_MILLIS = 10L * 60L * MILLIS_PER_SECOND
    private const val MAX_PAST_AGE_MILLIS = 365L * 24L * 60L * 60L * MILLIS_PER_SECOND

    fun decodeHeartRate(packet: ByteArray, receivedAtEpochMillis: Long): HeartRateReading? {
        if (packet.size != HEART_RATE_SIZE) return null

        val bpm = packet.readU16(2)
        if (bpm > 300) return null
        val quality = when (packet.readU8(4)) {
            0 -> SignalQuality.UNKNOWN
            1 -> SignalQuality.GOOD
            2 -> SignalQuality.FAIR
            3 -> SignalQuality.POOR
            4 -> SignalQuality.NO_CONTACT
            5 -> SignalQuality.SENSOR_ERROR
            else -> return null
        }

        return HeartRateReading(
            bpm = bpm,
            quality = quality,
            sequence = packet.readU16(0),
            receivedAtEpochMillis = receivedAtEpochMillis,
        )
    }

    fun decodeMotion(packet: ByteArray, receivedAtEpochMillis: Long): MotionSample? {
        if (packet.size != MOTION_SIZE) return null

        return MotionSample(
            sequence = packet.readU16(0),
            accelerationXG = packet.readI16(2) / 1_000f,
            accelerationYG = packet.readI16(4) / 1_000f,
            accelerationZG = packet.readI16(6) / 1_000f,
            angularVelocityXDps = packet.readI16(8) / 100f,
            angularVelocityYDps = packet.readI16(10) / 100f,
            angularVelocityZDps = packet.readI16(12) / 100f,
            receivedAtEpochMillis = receivedAtEpochMillis,
        )
    }

    fun decodeDeviceStatus(packet: ByteArray): DeviceStatusPacket? {
        if (packet.size != DEVICE_STATUS_SIZE) return null
        if (packet.readU8(0) != PROTOCOL_VERSION || packet.readU8(3) != 0) return null

        val battery = packet.readU8(2)
        if (battery !in 0..100 && battery != 255) return null
        val flags = packet.readU8(1)
        val epochSeconds = packet.readU32(4)

        return DeviceStatusPacket(
            protocolVersion = PROTOCOL_VERSION,
            batteryPercent = battery.takeIf { it <= 100 },
            timeValid = flags and 0x01 != 0,
            charging = flags and 0x02 != 0,
            sensorFault = flags and 0x04 != 0,
            fallDetectionEnabled = flags and 0x08 != 0,
            epochSeconds = epochSeconds.takeIf { it != 0L },
        )
    }

    fun decodeFallEvent(
        packet: ByteArray,
        deviceAddress: String,
        receivedAtEpochMillis: Long,
    ): FallEvent? {
        if (packet.size != FALL_EVENT_SIZE || packet.readU16(15) != 0) return null

        val eventId = packet.readU32(0)
        val eventEpochSeconds = packet.readU32(4)
        val eventEpochMillis = eventEpochSeconds * MILLIS_PER_SECOND
        val timestampEstimated = eventEpochSeconds == 0L ||
            !isPlausibleEventTime(eventEpochMillis, receivedAtEpochMillis)

        return FallEvent(
            key = "$deviceAddress:$eventId",
            deviceAddress = deviceAddress,
            deviceEventId = eventId,
            detectedAtEpochMillis = if (timestampEstimated) receivedAtEpochMillis else eventEpochMillis,
            timestampEstimated = timestampEstimated,
            receivedAtEpochMillis = receivedAtEpochMillis,
            peakAccelerationMilliG = packet.readU16(8),
            orientationChangeDegrees = packet.readU8(10),
            inactivitySeconds = packet.readU16(11),
            algorithmVersion = packet.readU8(13),
            evidenceFlags = packet.readU8(14),
        )
    }

    private fun isPlausibleEventTime(eventEpochMillis: Long, receivedAtEpochMillis: Long): Boolean {
        val isFuture = eventEpochMillis > receivedAtEpochMillis
        val distance = if (isFuture) {
            eventEpochMillis - receivedAtEpochMillis
        } else {
            receivedAtEpochMillis - eventEpochMillis
        }
        // Una resta desbordada solo puede proceder de una fecha extrema no plausible.
        if (distance < 0L) return false
        return if (isFuture) distance <= MAX_FUTURE_SKEW_MILLIS else distance <= MAX_PAST_AGE_MILLIS
    }

    private fun ByteArray.readU8(offset: Int): Int = this[offset].toInt() and 0xff

    private fun ByteArray.readU16(offset: Int): Int =
        readU8(offset) or (readU8(offset + 1) shl 8)

    private fun ByteArray.readI16(offset: Int): Int {
        val value = readU16(offset)
        return if (value and 0x8000 != 0) value - 0x1_0000 else value
    }

    private fun ByteArray.readU32(offset: Int): Long =
        (this[offset].toLong() and 0xffL) or
            ((this[offset + 1].toLong() and 0xffL) shl 8) or
            ((this[offset + 2].toLong() and 0xffL) shl 16) or
            ((this[offset + 3].toLong() and 0xffL) shl 24)
}
