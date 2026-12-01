package com.safeband.bluetooth

import java.util.UUID

data class CharacteristicNotification(
    val characteristicUuid: UUID,
    val value: ByteArray,
) {
    override fun equals(other: Any?): Boolean = other is CharacteristicNotification &&
        characteristicUuid == other.characteristicUuid && value.contentEquals(other.value)

    override fun hashCode(): Int = 31 * characteristicUuid.hashCode() + value.contentHashCode()
}
