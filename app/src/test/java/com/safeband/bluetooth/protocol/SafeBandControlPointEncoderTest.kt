package com.safeband.bluetooth.protocol

import com.safeband.domain.model.FallAcknowledgement
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SafeBandControlPointEncoderTest {
    @Test
    fun `SET_TIME usa opcode y epoch little endian`() {
        val command = SafeBandControlPointEncoder.encodeSetTime(1_700_000_000L)

        assertArrayEquals(packetOf(0x01, 0x00, 0xf1, 0x53, 0x65), command)
    }

    @Test
    fun `SET_TIME admite el maximo u32`() {
        val command = SafeBandControlPointEncoder.encodeSetTime(0xffff_ffffL)

        assertArrayEquals(packetOf(0x01, 0xff, 0xff, 0xff, 0xff), command)
    }

    @Test
    fun `SET_TIME rechaza valores fuera de u32`() {
        assertThrows(IllegalArgumentException::class.java) {
            SafeBandControlPointEncoder.encodeSetTime(-1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SafeBandControlPointEncoder.encodeSetTime(0x1_0000_0000L)
        }
    }

    @Test
    fun `ACK_FALL codifica eventId little endian y confirmacion`() {
        val command = SafeBandControlPointEncoder.encodeAckFall(
            eventId = 0x89ab_cdefL,
            acknowledgement = FallAcknowledgement.CONFIRMED_OK,
        )

        assertArrayEquals(packetOf(0x02, 0xef, 0xcd, 0xab, 0x89, 0x01), command)
    }

    @Test
    fun `ACK_FALL conserva todos los acknowledgements del dominio`() {
        val expected = mapOf(
            FallAcknowledgement.CONFIRMED_OK to 1,
            FallAcknowledgement.HELP_REQUESTED to 2,
            FallAcknowledgement.FALSE_ALARM to 3,
        )

        expected.forEach { (acknowledgement, protocolValue) ->
            val command = SafeBandControlPointEncoder.encodeAckFall(42L, acknowledgement)
            assertArrayEquals(packetOf(0x02, 42, 0, 0, 0, protocolValue), command)
        }
    }

    @Test
    fun `ACK_FALL rechaza eventId fuera de u32`() {
        assertThrows(IllegalArgumentException::class.java) {
            SafeBandControlPointEncoder.encodeAckFall(-1L, FallAcknowledgement.FALSE_ALARM)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SafeBandControlPointEncoder.encodeAckFall(
                0x1_0000_0000L,
                FallAcknowledgement.HELP_REQUESTED,
            )
        }
    }

    private fun packetOf(vararg values: Int): ByteArray =
        ByteArray(values.size) { index -> values[index].toByte() }
}
