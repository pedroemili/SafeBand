package com.safeband.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import com.safeband.bluetooth.protocol.SafeBandControlPointEncoder
import com.safeband.bluetooth.protocol.SafeBandPacketDecoder
import com.safeband.bluetooth.protocol.SafeBandUuids
import com.safeband.core.di.ApplicationScope
import com.safeband.core.time.SafeBandClock
import com.safeband.domain.model.BandConnection
import com.safeband.domain.model.BandTelemetry
import com.safeband.domain.model.ConnectionStatus
import com.safeband.domain.model.DiscoveredDevice
import com.safeband.domain.model.FallAcknowledgement
import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import com.safeband.domain.repository.BandRepository
import com.safeband.domain.repository.HistoryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose

@Singleton
@SuppressLint("MissingPermission")
class AndroidBandRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val permissions: BluetoothPermissions,
    private val bondManager: BondManager,
    private val historyRepository: HistoryRepository,
    private val clock: SafeBandClock,
) : BandRepository {
    private val bluetoothAdapter: BluetoothAdapter? =
        context.getSystemService(BluetoothManager::class.java)?.adapter
    private val _connection = MutableStateFlow(BandConnection())
    override val connection: StateFlow<BandConnection> = _connection.asStateFlow()
    private val _telemetry = MutableStateFlow(BandTelemetry())
    override val telemetry: StateFlow<BandTelemetry> = _telemetry.asStateFlow()
    private val _heartRateReadings = MutableSharedFlow<HeartRateReading>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val heartRateReadings: SharedFlow<HeartRateReading> = _heartRateReadings.asSharedFlow()
    private val _fallEvents = MutableSharedFlow<FallEvent>(extraBufferCapacity = 16)
    override val fallEvents: SharedFlow<FallEvent> = _fallEvents.asSharedFlow()

    private val monitorLock = Any()
    private var monitoringJob: Job? = null
    private var activeConnection: GattConnection? = null
    private var monitoredAddress: String? = null

    override fun scanDevices(): Flow<DiscoveredDevice> = callbackFlow {
        permissions.requireScanPermission()
        permissions.requireConnectPermission()
        val adapter = bluetoothAdapter ?: throw BleException("Este teléfono no dispone de Bluetooth")
        if (!adapter.isEnabled) throw BleException("Bluetooth está desactivado")
        val scanner = adapter.bluetoothLeScanner ?: throw BleException("No se pudo acceder al escáner BLE")
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val advertisesSafeBand = result.scanRecord?.serviceUuids.orEmpty()
                    .any { it.uuid == SafeBandUuids.SERVICE }
                trySend(
                    DiscoveredDevice(
                        address = result.device.address,
                        name = result.device.name,
                        rssi = result.rssi,
                        bonded = result.device.bondState == BluetoothDevice.BOND_BONDED,
                        advertisesSafeBandService = advertisesSafeBand,
                    ),
                )
            }

            override fun onScanFailed(errorCode: Int) {
                close(BleException("La búsqueda BLE falló con código $errorCode"))
            }
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_BALANCED)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
            .build()
        scanner.startScan(null, settings, callback)
        awaitClose { runCatching { scanner.stopScan(callback) } }
    }

    override fun startMonitoring(address: String, deviceName: String?) {
        synchronized(monitorLock) {
            if (monitoredAddress == address && monitoringJob?.isActive == true) return
            stopMonitoringLocked()
            monitoredAddress = address
            _connection.value = BandConnection(
                status = ConnectionStatus.CONNECTING,
                deviceAddress = address,
                deviceName = deviceName,
            )
            monitoringJob = applicationScope.launch { monitorLoop(address, deviceName) }
        }
    }

    override fun stopMonitoring() {
        synchronized(monitorLock) { stopMonitoringLocked() }
    }

    override suspend fun acknowledgeFall(
        event: FallEvent,
        acknowledgement: FallAcknowledgement,
    ): Boolean {
        val session = activeConnection ?: return false
        return try {
            session.writeCharacteristic(
                SafeBandUuids.CONTROL_POINT,
                SafeBandControlPointEncoder.encodeAckFall(event.deviceEventId, acknowledgement),
            )
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private fun stopMonitoringLocked() {
        monitoringJob?.cancel()
        monitoringJob = null
        activeConnection?.close()
        activeConnection = null
        monitoredAddress = null
        _connection.value = BandConnection(status = ConnectionStatus.DISCONNECTED)
        _telemetry.value = BandTelemetry(lastSyncEpochMillis = _telemetry.value.lastSyncEpochMillis)
    }

    private suspend fun monitorLoop(address: String, deviceName: String?) {
        var attempt = 0
        var connectedOnce = false
        while (currentCoroutineContext().isActive) {
            var session: GattConnection? = null
            try {
                _connection.value = BandConnection(
                    status = if (attempt == 0 && !connectedOnce) {
                        ConnectionStatus.CONNECTING
                    } else {
                        ConnectionStatus.RECONNECTING
                    },
                    deviceAddress = address,
                    deviceName = deviceName,
                )
                permissions.requireConnectPermission()
                val adapter = bluetoothAdapter ?: throw BleException("Bluetooth no está disponible")
                if (!adapter.isEnabled) throw BleException("Bluetooth está desactivado")
                val device = adapter.getRemoteDevice(address)
                if (!bondManager.ensureBonded(device)) {
                    throw BleException("No se completó el emparejamiento seguro")
                }
                val currentSession = GattConnection(context, device)
                session = currentSession
                activeConnection = currentSession
                currentSession.connect()
                currentSession.discoverServices()
                currentSession.enableNotifications(SafeBandUuids.DEVICE_STATUS)
                currentSession.enableNotifications(SafeBandUuids.HEART_RATE)
                currentSession.enableNotifications(SafeBandUuids.MOTION)
                currentSession.enableNotifications(SafeBandUuids.FALL_EVENT, indicate = true)
                currentSession.writeCharacteristic(
                    SafeBandUuids.CONTROL_POINT,
                    SafeBandControlPointEncoder.encodeSetTime(clock.nowEpochMillis() / 1_000L),
                )
                connectedOnce = true
                _connection.value = BandConnection(
                    status = ConnectionStatus.CONNECTED,
                    deviceAddress = address,
                    deviceName = deviceName,
                )
                recordConnectionEvent(HistoryEventType.BAND_CONNECTED, address, "Conexión BLE segura establecida")
                kotlinx.coroutines.coroutineScope {
                    val collector = launch {
                        currentSession.notifications.collect { notification ->
                            handleNotification(notification, address)
                        }
                    }
                    try {
                        currentSession.awaitClosed()
                    } finally {
                        collector.cancelAndJoin()
                    }
                }
                throw BleException("La pulsera cerró la conexión")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (connectedOnce) {
                    recordConnectionEvent(HistoryEventType.BAND_DISCONNECTED, address, error.message ?: "Conexión perdida")
                    connectedOnce = false
                }
                _connection.value = BandConnection(
                    status = ConnectionStatus.RECONNECTING,
                    deviceAddress = address,
                    deviceName = deviceName,
                    lastError = error.message,
                )
            } finally {
                session?.close()
                if (activeConnection === session) activeConnection = null
            }
            if (!currentCoroutineContext().isActive) break
            val backoff = backoffMillis(attempt)
            attempt = (attempt + 1).coerceAtMost(MAX_BACKOFF_EXPONENT)
            delay(backoff)
        }
    }

    private suspend fun handleNotification(notification: CharacteristicNotification, address: String) {
        val now = clock.nowEpochMillis()
        when (notification.characteristicUuid) {
            SafeBandUuids.HEART_RATE -> {
                SafeBandPacketDecoder.decodeHeartRate(notification.value, now)?.let { reading ->
                    _telemetry.update { it.copy(heartRate = reading, lastSyncEpochMillis = now) }
                    _heartRateReadings.emit(reading)
                }
            }
            SafeBandUuids.MOTION -> {
                SafeBandPacketDecoder.decodeMotion(notification.value, now)?.let { sample ->
                    _telemetry.update { it.copy(motion = sample, lastSyncEpochMillis = now) }
                }
            }
            SafeBandUuids.DEVICE_STATUS -> {
                SafeBandPacketDecoder.decodeDeviceStatus(notification.value)?.let { status ->
                    _telemetry.update {
                        it.copy(
                            batteryPercent = status.batteryPercent,
                            batteryCharging = status.charging,
                            deviceTimeSynchronized = status.timeValid && status.epochSeconds != null,
                            sensorFault = status.sensorFault,
                            fallDetectionEnabled = status.fallDetectionEnabled,
                            protocolVersion = status.protocolVersion,
                            lastSyncEpochMillis = now,
                        )
                    }
                }
            }
            SafeBandUuids.FALL_EVENT -> {
                SafeBandPacketDecoder.decodeFallEvent(notification.value, address, now)?.let { event ->
                    _telemetry.update { it.copy(lastSyncEpochMillis = now) }
                    _fallEvents.emit(event)
                }
            }
        }
    }

    private suspend fun recordConnectionEvent(type: HistoryEventType, address: String, detail: String) {
        historyRepository.record(
            HistoryEvent(
                id = UUID.randomUUID().toString(),
                type = type,
                occurredAtEpochMillis = clock.nowEpochMillis(),
                referenceId = address,
                detail = detail,
            ),
        )
    }

    private fun backoffMillis(attempt: Int): Long {
        val cappedAttempt = attempt.coerceIn(0, MAX_BACKOFF_EXPONENT)
        return (BASE_BACKOFF_MILLIS * (1L shl cappedAttempt)).coerceAtMost(MAX_BACKOFF_MILLIS)
    }

    private companion object {
        const val BASE_BACKOFF_MILLIS = 1_000L
        const val MAX_BACKOFF_MILLIS = 30_000L
        const val MAX_BACKOFF_EXPONENT = 5
    }
}
