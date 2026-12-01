package com.safeband.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class BondManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissions: BluetoothPermissions,
) {
    @SuppressLint("MissingPermission")
    suspend fun ensureBonded(device: BluetoothDevice): Boolean {
        permissions.requireConnectPermission()
        if (device.bondState == BluetoothDevice.BOND_BONDED) return true

        return withTimeoutOrNull(BOND_TIMEOUT_MILLIS) {
            suspendCancellableCoroutine { continuation ->
                val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(receiverContext: Context?, intent: Intent?) {
                        val changedDevice = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            intent?.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent?.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        } ?: return
                        if (changedDevice.address != device.address) return
                        when (changedDevice.bondState) {
                            BluetoothDevice.BOND_BONDED -> finish(true)
                            BluetoothDevice.BOND_NONE -> finish(false)
                        }
                    }

                    private fun finish(result: Boolean) {
                        runCatching { context.unregisterReceiver(this) }
                        if (continuation.isActive) continuation.resume(result)
                    }
                }
                ContextCompat.registerReceiver(
                    context,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                continuation.invokeOnCancellation {
                    runCatching { context.unregisterReceiver(receiver) }
                }
                if (device.bondState == BluetoothDevice.BOND_NONE && !device.createBond()) {
                    runCatching { context.unregisterReceiver(receiver) }
                    if (continuation.isActive) continuation.resume(false)
                }
            }
        } == true
    }

    private companion object {
        const val BOND_TIMEOUT_MILLIS = 60_000L
    }
}
