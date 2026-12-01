package com.safeband.domain.usecase

import com.safeband.core.di.ApplicationScope
import com.safeband.core.time.SafeBandClock
import com.safeband.domain.model.AlertDispatchSummary
import com.safeband.domain.model.ContactDeliveryResult
import com.safeband.domain.model.DeliveryStatus
import com.safeband.domain.model.EmergencyAlert
import com.safeband.domain.model.FallAcknowledgement
import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.FallStatus
import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import com.safeband.domain.repository.BandRepository
import com.safeband.domain.repository.ContactRepository
import com.safeband.domain.repository.EmergencyAlertSender
import com.safeband.domain.repository.FallRepository
import com.safeband.domain.repository.HistoryRepository
import com.safeband.domain.repository.SettingsRepository
import com.safeband.domain.service.FallAlertNotifier
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class FallAlertCoordinator @Inject constructor(
    private val fallRepository: FallRepository,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val contactRepository: ContactRepository,
    private val alertSender: EmergencyAlertSender,
    private val bandRepository: BandRepository,
    private val notifier: FallAlertNotifier,
    private val clock: SafeBandClock,
    @ApplicationScope private val applicationScope: CoroutineScope,
) {
    private val countdownJobs = ConcurrentHashMap<String, Job>()
    private val ingestionMutex = Mutex()
    private val _lastDispatch = MutableStateFlow<AlertDispatchSummary?>(null)
    val lastDispatch: StateFlow<AlertDispatchSummary?> = _lastDispatch.asStateFlow()

    suspend fun onFallDetected(incoming: FallEvent) {
        ingestionMutex.withLock {
            if (fallRepository.find(incoming.key) != null) return
            if (!FallEvidencePolicy.hasRequiredEvidence(incoming)) {
                record(
                    type = HistoryEventType.FALL_REJECTED,
                    at = incoming.receivedAtEpochMillis,
                    referenceId = incoming.key,
                    detail = "Evento sin evidencia de impacto, orientación e inactividad; no se activó la emergencia",
                )
                return
            }
            val timeoutSeconds = settingsRepository.current().fallConfirmationSeconds
            val event = incoming.copy(
                confirmationDeadlineEpochMillis = FallConfirmationPolicy.deadline(
                    receivedAtEpochMillis = clock.nowEpochMillis(),
                    timeoutSeconds = timeoutSeconds,
                ),
            )
            fallRepository.save(event)
            record(
                type = HistoryEventType.FALL_DETECTED,
                at = event.detectedAtEpochMillis,
                referenceId = event.key,
                detail = "Evidencia recibida del ESP32; esperando confirmación",
            )
            if (settingsRepository.current().notificationsEnabled) notifier.fallDetected(event)
            scheduleCountdown(event)
        }
    }

    suspend fun resumePendingAlerts() {
        fallRepository.pending().forEach { event ->
            if (settingsRepository.current().notificationsEnabled) notifier.fallDetected(event)
            scheduleCountdown(event)
        }
    }

    suspend fun confirmOk(eventKey: String) {
        resolveLocally(eventKey, FallStatus.CONFIRMED_OK, FallAcknowledgement.CONFIRMED_OK)
    }

    suspend fun cancelFalseAlarm(eventKey: String) {
        resolveLocally(eventKey, FallStatus.CANCELLED_FALSE_ALARM, FallAcknowledgement.FALSE_ALARM)
    }

    suspend fun requestHelp(eventKey: String): AlertDispatchSummary {
        val event = fallRepository.find(eventKey) ?: return AlertDispatchSummary(eventKey, emptyList())
        countdownJobs.remove(eventKey)?.cancel()
        fallRepository.updateStatus(eventKey, FallStatus.HELP_REQUESTED)
        notifier.dismissFallAlert(eventKey)
        bandRepository.acknowledgeFall(event, FallAcknowledgement.HELP_REQUESTED)
        record(
            type = HistoryEventType.FALL_HELP_REQUESTED,
            at = clock.nowEpochMillis(),
            referenceId = eventKey,
            detail = "Ayuda solicitada por el usuario",
        )
        return dispatch(event, automatic = false)
    }

    fun clearDispatchResult() {
        _lastDispatch.value = null
    }

    private suspend fun resolveLocally(
        eventKey: String,
        status: FallStatus,
        acknowledgement: FallAcknowledgement,
    ) {
        val event = fallRepository.find(eventKey) ?: return
        countdownJobs.remove(eventKey)?.cancel()
        fallRepository.updateStatus(eventKey, status)
        notifier.dismissFallAlert(eventKey)
        val acknowledged = bandRepository.acknowledgeFall(event, acknowledgement)
        record(
            type = HistoryEventType.FALL_CONFIRMED_OK,
            at = clock.nowEpochMillis(),
            referenceId = eventKey,
            detail = if (acknowledged) {
                "Confirmación registrada y enviada a la pulsera"
            } else {
                "Confirmación guardada localmente; la pulsera no confirmó la recepción"
            },
        )
    }

    private fun scheduleCountdown(event: FallEvent) {
        if (countdownJobs.containsKey(event.key)) return
        val deadline = event.confirmationDeadlineEpochMillis ?: return
        val job = applicationScope.launch {
            val remaining = (deadline - clock.nowEpochMillis()).coerceAtLeast(0L)
            delay(remaining)
            val current = fallRepository.find(event.key) ?: return@launch
            if (current.status != FallStatus.AWAITING_CONFIRMATION) return@launch
            fallRepository.updateStatus(event.key, FallStatus.HELP_REQUESTED)
            notifier.dismissFallAlert(event.key)
            record(
                type = HistoryEventType.FALL_ALERT_TIMEOUT,
                at = clock.nowEpochMillis(),
                referenceId = event.key,
                detail = "No hubo confirmación durante el tiempo configurado",
            )
            dispatch(current, automatic = true)
        }
        countdownJobs[event.key] = job
        job.invokeOnCompletion { countdownJobs.remove(event.key, job) }
    }

    private suspend fun dispatch(event: FallEvent, automatic: Boolean): AlertDispatchSummary {
        val settings = settingsRepository.current()
        val contacts = contactRepository.contacts()
        if (!settings.smsAlertsEnabled || contacts.isEmpty()) {
            val reason = if (!settings.smsAlertsEnabled) {
                "Alertas SMS desactivadas o permiso no configurado"
            } else {
                "No hay contactos de emergencia registrados"
            }
            val summary = AlertDispatchSummary(
                alertId = event.key,
                results = contacts.map {
                    ContactDeliveryResult(it.id, DeliveryStatus.NOT_SENT, reason)
                },
            )
            finishDispatch(event.key, summary)
            return summary
        }

        val connection = bandRepository.connection.value
        val telemetry = bandRepository.telemetry.value
        val alert = EmergencyAlert(
            id = UUID.randomUUID().toString(),
            userName = settings.userName.ifBlank { "Usuario SafeBand" },
            type = if (automatic) "Posible caída sin confirmación" else "Solicitud de ayuda por posible caída",
            occurredAtEpochMillis = event.detectedAtEpochMillis,
            bandStatus = connection.status.name,
            lastBatteryPercent = telemetry.batteryPercent,
        )
        val summary = try {
            alertSender.send(alert, contacts)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AlertDispatchSummary(
                alertId = alert.id,
                results = contacts.map {
                    ContactDeliveryResult(
                        contactId = it.id,
                        status = DeliveryStatus.FAILED,
                        detail = error.message ?: "Error desconocido al enviar",
                    )
                },
            )
        }
        finishDispatch(event.key, summary)
        return summary
    }

    private suspend fun finishDispatch(eventKey: String, summary: AlertDispatchSummary) {
        val status = if (summary.anySent) FallStatus.ALERT_DISPATCHED else FallStatus.ALERT_FAILED
        fallRepository.updateStatus(eventKey, status)
        _lastDispatch.value = summary
        val delivered = summary.results.count { it.status == DeliveryStatus.SENT_TO_NETWORK }
        record(
            type = HistoryEventType.EMERGENCY_SMS_RESULT,
            at = clock.nowEpochMillis(),
            referenceId = eventKey,
            detail = if (summary.anySent) {
                "$delivered SMS aceptados por la red; entrega al destinatario no confirmada"
            } else {
                "No se confirmó el envío de ningún SMS"
            },
        )
    }

    private suspend fun record(
        type: HistoryEventType,
        at: Long,
        referenceId: String,
        detail: String,
    ) {
        historyRepository.record(
            HistoryEvent(
                id = UUID.randomUUID().toString(),
                type = type,
                occurredAtEpochMillis = at,
                referenceId = referenceId,
                detail = detail,
            ),
        )
    }
}
