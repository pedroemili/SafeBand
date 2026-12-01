package com.safeband.bluetooth.protocol

import com.safeband.domain.model.FallAcknowledgement

private const val MAX_U32 = 0xffff_ffffL

/** Estado recibido en la característica Device Status. */
data class DeviceStatusPacket(
    val protocolVersion: Int,
    val batteryPercent: Int?,
    val timeValid: Boolean,
    val charging: Boolean,
    val sensorFault: Boolean,
    val fallDetectionEnabled: Boolean,
    val epochSeconds: Long?,
)

/** Codifica los comandos de Control Point; no depende de Android. */
object SafeBandControlPointEncoder {
    const val OPCODE_SET_TIME: Int = 1
    const val OPCODE_ACK_FALL: Int = 2

    fun encodeSetTime(epochSeconds: Long): ByteArray {
        requireU32(epochSeconds, "epochSeconds")
        val command = ByteArray(5)
        command[0] = OPCODE_SET_TIME.toByte()
        command.writeU32(1, epochSeconds)
        return command
    }

    fun encodeAckFall(eventId: Long, acknowledgement: FallAcknowledgement): ByteArray {
        requireU32(eventId, "eventId")
        val command = ByteArray(6)
        command[0] = OPCODE_ACK_FALL.toByte()
        command.writeU32(1, eventId)
        command[5] = acknowledgement.protocolValue.toByte()
        return command
    }

    private fun requireU32(value: Long, name: String) {
        require(value in 0..MAX_U32) { "$name debe estar entre 0 y $MAX_U32" }
    }

    private fun ByteArray.writeU32(offset: Int, value: Long) {
        this[offset] = value.toByte()
        this[offset + 1] = (value ushr 8).toByte()
        this[offset + 2] = (value ushr 16).toByte()
        this[offset + 3] = (value ushr 24).toByte()
    }
}
