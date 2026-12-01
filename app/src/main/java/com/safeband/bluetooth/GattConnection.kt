package com.safeband.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import com.safeband.bluetooth.protocol.SafeBandUuids
import java.util.UUID
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Una sesión GATT serializada. Debe cerrarse desde el propietario de la conexión. */
@SuppressLint("MissingPermission")
internal class GattConnection(
    private val context: Context,
    private val device: BluetoothDevice,
) {
    private val _notifications = MutableSharedFlow<CharacteristicNotification>(
        extraBufferCapacity = 256,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )
    val notifications: SharedFlow<CharacteristicNotification> = _notifications.asSharedFlow()
    private val closed = CompletableDeferred<Unit>()
    private val operationMutex = Mutex()
    private var gatt: BluetoothGatt? = null
    private var connectContinuation: CancellableContinuation<Unit>? = null
    private var pendingOperation: PendingOperation? = null
    @Volatile private var connected = false

    suspend fun connect() = withTimeout(CONNECTION_TIMEOUT_MILLIS) {
        suspendCancellableCoroutine { continuation ->
            connectContinuation = continuation
            continuation.invokeOnCancellation { close() }
            val newGatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
            if (newGatt == null) {
                connectContinuation = null
                continuation.resumeWithException(BleException("No se pudo iniciar la conexión GATT"))
            } else {
                gatt = newGatt
            }
        }
    }

    suspend fun discoverServices() = performOperation(OperationType.DISCOVER_SERVICES) { gatt ->
        gatt.discoverServices()
    }

    suspend fun enableNotifications(characteristicUuid: UUID, indicate: Boolean = false) =
        withContext(Dispatchers.Main.immediate) {
            val characteristic = requireCharacteristic(characteristicUuid)
            val currentGatt = requireGatt()
            if (!currentGatt.setCharacteristicNotification(characteristic, true)) {
                throw BleException("Android rechazó la suscripción a $characteristicUuid")
            }
            val descriptor = characteristic.getDescriptor(CLIENT_CHARACTERISTIC_CONFIG)
                ?: throw BleException("Falta CCCD en $characteristicUuid")
            val value = if (indicate) {
                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            } else {
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            }
            performOperation(OperationType.WRITE_DESCRIPTOR, characteristicUuid) {
                writeDescriptor(currentGatt, descriptor, value)
            }
        }

    suspend fun writeCharacteristic(characteristicUuid: UUID, value: ByteArray) {
        val characteristic = requireCharacteristic(characteristicUuid)
        val currentGatt = requireGatt()
        performOperation(OperationType.WRITE_CHARACTERISTIC, characteristicUuid) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                currentGatt.writeCharacteristic(
                    characteristic,
                    value,
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                ) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                characteristic.value = value
                characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                currentGatt.writeCharacteristic(characteristic)
            }
        }
    }

    suspend fun awaitClosed() = closed.await()

    fun close() {
        connected = false
        connectContinuation?.takeIf { it.isActive }?.cancel()
        connectContinuation = null
        failPending(BleException("Conexión GATT cerrada"))
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
        closed.complete(Unit)
    }

    private suspend fun performOperation(
        type: OperationType,
        characteristicUuid: UUID? = null,
        start: (BluetoothGatt) -> Boolean,
    ) {
        operationMutex.lock()
        try {
            withTimeout(OPERATION_TIMEOUT_MILLIS) {
                suspendCancellableCoroutine { continuation ->
            if (pendingOperation != null) {
                continuation.resumeWithException(BleException("Ya hay una operación GATT en curso"))
                return@suspendCancellableCoroutine
            }
            pendingOperation = PendingOperation(type, characteristicUuid, continuation)
            continuation.invokeOnCancellation {
                pendingOperation = null
            }
            val started = runCatching { start(requireGatt()) }.getOrElse {
                pendingOperation = null
                continuation.resumeWithException(it)
                return@suspendCancellableCoroutine
            }
                    if (!started) {
                        pendingOperation = null
                        continuation.resumeWithException(BleException("Android rechazó la operación GATT $type"))
                    }
                }
            }
        } finally {
            operationMutex.unlock()
        }
    }

    private fun requireGatt(): BluetoothGatt =
        gatt ?: throw BleException("No existe una sesión GATT activa")

    private fun requireCharacteristic(uuid: UUID): BluetoothGattCharacteristic {
        val characteristic = requireGatt().getService(SafeBandUuids.SERVICE)
            ?.getCharacteristic(uuid)
            ?: throw BleException("La pulsera no expone la característica $uuid")
        return characteristic
    }

    private fun completePending(
        type: OperationType,
        characteristicUuid: UUID?,
        status: Int,
    ) {
        val operation = pendingOperation ?: return
        if (operation.type != type || operation.characteristicUuid != characteristicUuid) return
        pendingOperation = null
        if (status == BluetoothGatt.GATT_SUCCESS) {
            operation.continuation.resume(Unit)
        } else {
            operation.continuation.resumeWithException(BleException("GATT $type terminó con estado $status"))
        }
    }

    private fun failPending(error: Throwable) {
        val operation = pendingOperation ?: return
        pendingOperation = null
        operation.continuation.takeIf { it.isActive }?.resumeWithException(error)
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connected = true
                    connectContinuation?.takeIf { it.isActive }?.resume(Unit)
                    connectContinuation = null
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    val error = BleException("Pulsera desconectada (estado GATT $status)")
                    connected = false
                    connectContinuation?.takeIf { it.isActive }?.resumeWithException(error)
                    connectContinuation = null
                    failPending(error)
                    closed.complete(Unit)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            completePending(OperationType.DISCOVER_SERVICES, null, status)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            completePending(
                OperationType.WRITE_DESCRIPTOR,
                descriptor.characteristic.uuid,
                status,
            )
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            completePending(OperationType.WRITE_CHARACTERISTIC, characteristic.uuid, status)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            _notifications.tryEmit(CharacteristicNotification(characteristic.uuid, value))
        }

        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                _notifications.tryEmit(CharacteristicNotification(characteristic.uuid, characteristic.value))
            }
        }
    }

    private fun writeDescriptor(
        gatt: BluetoothGatt,
        descriptor: BluetoothGattDescriptor,
        value: ByteArray,
    ): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        gatt.writeDescriptor(descriptor, value) == BluetoothGatt.GATT_SUCCESS
    } else {
        @Suppress("DEPRECATION")
        descriptor.value = value
        @Suppress("DEPRECATION")
        gatt.writeDescriptor(descriptor)
    }

    private data class PendingOperation(
        val type: OperationType,
        val characteristicUuid: UUID?,
        val continuation: CancellableContinuation<Unit>,
    )

    private enum class OperationType { DISCOVER_SERVICES, WRITE_DESCRIPTOR, WRITE_CHARACTERISTIC }

    companion object {
        private const val CONNECTION_TIMEOUT_MILLIS = 15_000L
        private const val OPERATION_TIMEOUT_MILLIS = 10_000L
        private val CLIENT_CHARACTERISTIC_CONFIG: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}

