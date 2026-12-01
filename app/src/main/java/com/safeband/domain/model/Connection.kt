package com.safeband.domain.model

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
}

data class BandConnection(
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val deviceAddress: String? = null,
    val deviceName: String? = null,
    val lastError: String? = null,
)

data class DiscoveredDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
    val bonded: Boolean,
    val advertisesSafeBandService: Boolean,
)
