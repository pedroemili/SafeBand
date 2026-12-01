package com.safeband.domain.repository

import com.safeband.domain.model.BandConnection
import com.safeband.domain.model.BandTelemetry
import com.safeband.domain.model.DiscoveredDevice
import com.safeband.domain.model.FallAcknowledgement
import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.HeartRateReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface BandRepository {
    val connection: StateFlow<BandConnection>
    val telemetry: StateFlow<BandTelemetry>
    val heartRateReadings: SharedFlow<HeartRateReading>
    val fallEvents: SharedFlow<FallEvent>

    fun scanDevices(): Flow<DiscoveredDevice>
    fun startMonitoring(address: String, deviceName: String?)
    fun stopMonitoring()
    suspend fun acknowledgeFall(event: FallEvent, acknowledgement: FallAcknowledgement): Boolean
}
