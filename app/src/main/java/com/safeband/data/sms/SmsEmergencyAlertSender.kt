package com.safeband.data.sms

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.safeband.domain.model.AlertDispatchSummary
import com.safeband.domain.model.ContactDeliveryResult
import com.safeband.domain.model.DeliveryStatus
import com.safeband.domain.model.EmergencyAlert
import com.safeband.domain.model.EmergencyContact
import com.safeband.domain.repository.EmergencyAlertSender
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** SMS directo: SENT_TO_NETWORK significa aceptado por la red, nunca entrega al contacto. */
class SmsEmergencyAlertSender @Inject constructor(
    @ApplicationContext private val context: Context,
) : EmergencyAlertSender {
    override suspend fun send(
        alert: EmergencyAlert,
        contacts: List<EmergencyContact>,
    ): AlertDispatchSummary {
        val message = buildMessage(alert)
        val results = contacts.map { contact -> sendToContact(contact, message) }
        return AlertDispatchSummary(alert.id, results)
    }

    @SuppressLint("MissingPermission")
    private suspend fun sendToContact(contact: EmergencyContact, message: String): ContactDeliveryResult {
        if (!hasSmsCapability()) {
            return ContactDeliveryResult(
                contact.id,
                DeliveryStatus.NOT_SENT,
                "El dispositivo no tiene permiso SMS o no dispone de SMS móvil",
            )
        }
        val telephony = context.getSystemService(TelephonyManager::class.java)
        if (telephony?.simState == TelephonyManager.SIM_STATE_ABSENT) {
            return ContactDeliveryResult(contact.id, DeliveryStatus.NOT_SENT, "No hay una SIM disponible")
        }

        return try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(message)
            val accepted = sendParts(smsManager, contact.phoneNumber, parts)
            when (accepted) {
                true -> ContactDeliveryResult(
                    contact.id,
                    DeliveryStatus.SENT_TO_NETWORK,
                    "SMS aceptado por la red; entrega no confirmada",
                )
                false -> ContactDeliveryResult(
                    contact.id,
                    DeliveryStatus.FAILED,
                    "La red o el sistema rechazó el SMS",
                )
                null -> ContactDeliveryResult(
                    contact.id,
                    DeliveryStatus.CONFIRMATION_PENDING,
                    "No llegó la confirmación del sistema dentro del plazo",
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            ContactDeliveryResult(
                contact.id,
                DeliveryStatus.FAILED,
                error.message ?: "Error del servicio SMS",
            )
        }
    }

    private suspend fun sendParts(
        manager: SmsManager,
        phoneNumber: String,
        parts: ArrayList<String>,
    ): Boolean? = withTimeoutOrNull(SMS_RESULT_TIMEOUT_MILLIS) {
        suspendCancellableCoroutine { continuation ->
            val action = "com.safeband.SMS_SENT.${UUID.randomUUID()}"
            val remaining = AtomicInteger(parts.size)
            val failed = AtomicBoolean(false)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(receiverContext: Context?, intent: Intent?) {
                    if (resultCode != Activity.RESULT_OK) failed.set(true)
                    if (remaining.decrementAndGet() == 0 && continuation.isActive) {
                        continuation.resume(!failed.get())
                    }
                }
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(action),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            fun unregister() = runCatching { context.unregisterReceiver(receiver) }
            continuation.invokeOnCancellation { unregister() }
            val sentIntents = ArrayList<PendingIntent>(parts.size)
            repeat(parts.size) { index ->
                sentIntents.add(
                    PendingIntent.getBroadcast(
                        context,
                        (action.hashCode() + index) and Int.MAX_VALUE,
                        Intent(action).setPackage(context.packageName),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            runCatching {
                manager.sendMultipartTextMessage(phoneNumber, null, parts, sentIntents, null)
            }.onFailure {
                unregister()
                if (continuation.isActive) continuation.resumeWith(Result.failure(it))
            }
        }
    }

    private fun hasSmsCapability(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    private fun buildMessage(alert: EmergencyAlert): String {
        val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(alert.occurredAtEpochMillis))
        val battery = alert.lastBatteryPercent?.let { "$it%" } ?: "no disponible"
        return "SAFEBAND: ${alert.type}. Usuario: ${alert.userName}. Fecha: $time. " +
            "Pulsera: ${alert.bandStatus}. Batería: $battery. Contacta con la persona para verificar su estado."
    }

    private companion object {
        const val SMS_RESULT_TIMEOUT_MILLIS = 30_000L
    }
}
