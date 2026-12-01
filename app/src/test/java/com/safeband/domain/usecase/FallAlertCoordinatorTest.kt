package com.safeband.domain.usecase

import com.safeband.core.time.SafeBandClock
import com.safeband.domain.model.AlertDispatchSummary
import com.safeband.domain.model.BandConnection
import com.safeband.domain.model.BandTelemetry
import com.safeband.domain.model.ContactDeliveryResult
import com.safeband.domain.model.DeliveryStatus
import com.safeband.domain.model.DiscoveredDevice
import com.safeband.domain.model.EmergencyAlert
import com.safeband.domain.model.EmergencyContact
import com.safeband.domain.model.FallAcknowledgement
import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.FallStatus
import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import com.safeband.domain.model.UserSettings
import com.safeband.domain.repository.BandRepository
import com.safeband.domain.repository.ContactRepository
import com.safeband.domain.repository.EmergencyAlertSender
import com.safeband.domain.repository.FallRepository
import com.safeband.domain.repository.HistoryRepository
import com.safeband.domain.repository.SettingsRepository
import com.safeband.domain.service.FallAlertNotifier
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FallAlertCoordinatorTest {
    @Test
    fun `timeout sends alert once and duplicate does not restart countdown`() = runTest {
        val fixture = Fixture(testScheduler)
        val coordinator = fixture.coordinator(backgroundScope)
        val event = fallEvent()

        coordinator.onFallDetected(event)
        advanceTimeBy(20_000)
        runCurrent()
        coordinator.onFallDetected(event)
        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(1, fixture.alertSender.calls)
        assertEquals(FallStatus.ALERT_DISPATCHED, fixture.fallRepository.find(event.key)?.status)
    }

    @Test
    fun `confirmation cancels automatic dispatch and acknowledges firmware`() = runTest {
        val fixture = Fixture(testScheduler)
        val coordinator = fixture.coordinator(backgroundScope)
        val event = fallEvent()
        coordinator.onFallDetected(event)
        advanceTimeBy(5_000)
        runCurrent()

        coordinator.confirmOk(event.key)
        advanceTimeBy(60_000)
        runCurrent()

        assertEquals(0, fixture.alertSender.calls)
        assertEquals(FallStatus.CONFIRMED_OK, fixture.fallRepository.find(event.key)?.status)
        assertEquals(listOf(FallAcknowledgement.CONFIRMED_OK), fixture.bandRepository.acknowledgements)
    }

    @Test
    fun `event without required evidence is rejected`() = runTest {
        val fixture = Fixture(testScheduler)
        val coordinator = fixture.coordinator(backgroundScope)
        val event = fallEvent(evidence = FallEvidencePolicy.IMPACT)

        coordinator.onFallDetected(event)

        assertEquals(null, fixture.fallRepository.find(event.key))
        assertEquals(0, fixture.notifier.count)
        assertTrue(fixture.historyRepository.events.single().type == HistoryEventType.FALL_REJECTED)
    }

    private class Fixture(private val scheduler: TestCoroutineScheduler) {
        val fallRepository = FakeFallRepository()
        val historyRepository = FakeHistoryRepository()
        val alertSender = FakeAlertSender()
        val bandRepository = FakeBandRepository()
        val notifier = FakeFallNotifier()
        private val settingsRepository = FakeSettingsRepository()
        private val contactRepository = FakeContactRepository()
        private val clock = object : SafeBandClock {
            override fun nowEpochMillis(): Long = scheduler.currentTime
        }

        fun coordinator(scope: kotlinx.coroutines.CoroutineScope): FallAlertCoordinator {
            return FallAlertCoordinator(
                fallRepository = fallRepository,
                historyRepository = historyRepository,
                settingsRepository = settingsRepository,
                contactRepository = contactRepository,
                alertSender = alertSender,
                bandRepository = bandRepository,
                notifier = notifier,
                clock = clock,
                applicationScope = scope,
            )
        }
    }

    private class FakeFallRepository : FallRepository {
        private val values = mutableMapOf<String, FallEvent>()
        private val pendingFlow = MutableStateFlow<FallEvent?>(null)
        override fun observePending(): Flow<FallEvent?> = pendingFlow
        override fun observeRecent(limit: Int): Flow<List<FallEvent>> = flowOf(values.values.toList())
        override suspend fun save(fall: FallEvent) {
            values[fall.key] = fall
            pendingFlow.value = fall
        }
        override suspend fun find(key: String): FallEvent? = values[key]
        override suspend fun pending(): List<FallEvent> = values.values.filter {
            it.status == FallStatus.AWAITING_CONFIRMATION
        }
        override suspend fun updateStatus(key: String, status: FallStatus) {
            values[key] = values.getValue(key).copy(status = status)
            pendingFlow.value = pending()
        }
    }

    private class FakeHistoryRepository : HistoryRepository {
        val events = mutableListOf<HistoryEvent>()
        override fun observeHistory(
            type: HistoryEventType?,
            fromEpochMillis: Long?,
            toEpochMillis: Long?,
        ): Flow<List<HistoryEvent>> = flowOf(events.toList())
        override suspend fun record(event: HistoryEvent) {
            events += event
        }
    }

    private class FakeSettingsRepository : SettingsRepository {
        private val state = MutableStateFlow(UserSettings(userName = "Prueba", smsAlertsEnabled = true))
        override val settings: Flow<UserSettings> = state
        override suspend fun current(): UserSettings = state.value
        override suspend fun setUserName(name: String) = Unit
        override suspend fun setHeartRateThresholds(minimum: Int, maximum: Int) = Unit
        override suspend fun setFallConfirmationSeconds(seconds: Int) = Unit
        override suspend fun setNotificationsEnabled(enabled: Boolean) = Unit
        override suspend fun setSmsAlertsEnabled(enabled: Boolean) = Unit
        override suspend fun pairDevice(address: String, name: String?) = Unit
        override suspend fun unpairDevice() = Unit
    }

    private class FakeContactRepository : ContactRepository {
        private val contact = EmergencyContact("1", "Familiar", "+34123456789", "Hija", true)
        override fun observeContacts(): Flow<List<EmergencyContact>> = flowOf(listOf(contact))
        override suspend fun contacts(): List<EmergencyContact> = listOf(contact)
        override suspend fun save(contact: EmergencyContact) = Unit
        override suspend fun delete(id: String) = Unit
    }

    private class FakeAlertSender : EmergencyAlertSender {
        var calls = 0
        override suspend fun send(
            alert: EmergencyAlert,
            contacts: List<EmergencyContact>,
        ): AlertDispatchSummary {
            calls++
            return AlertDispatchSummary(
                alert.id,
                contacts.map { ContactDeliveryResult(it.id, DeliveryStatus.SENT_TO_NETWORK, "Prueba") },
            )
        }
    }

    private class FakeBandRepository : BandRepository {
        val acknowledgements = mutableListOf<FallAcknowledgement>()
        override val connection = MutableStateFlow(BandConnection())
        override val telemetry = MutableStateFlow(BandTelemetry())
        override val heartRateReadings: SharedFlow<HeartRateReading> = MutableSharedFlow()
        override val fallEvents: SharedFlow<FallEvent> = MutableSharedFlow()
        override fun scanDevices(): Flow<DiscoveredDevice> = emptyFlow()
        override fun startMonitoring(address: String, deviceName: String?) = Unit
        override fun stopMonitoring() = Unit
        override suspend fun acknowledgeFall(
            event: FallEvent,
            acknowledgement: FallAcknowledgement,
        ): Boolean {
            acknowledgements += acknowledgement
            return true
        }
    }

    private class FakeFallNotifier : FallAlertNotifier {
        var count = 0
        override fun fallDetected(event: FallEvent) {
            count++
        }
        override fun dismissFallAlert(eventKey: String) = Unit
    }

    private companion object {
        fun fallEvent(
            evidence: Int = FallEvidencePolicy.IMPACT or
                FallEvidencePolicy.ORIENTATION_CHANGE or FallEvidencePolicy.INACTIVITY,
        ) = FallEvent(
            key = "device:1",
            deviceAddress = "device",
            deviceEventId = 1,
            detectedAtEpochMillis = 1_000L,
            timestampEstimated = false,
            receivedAtEpochMillis = 1_000L,
            peakAccelerationMilliG = 2_500,
            orientationChangeDegrees = 80,
            inactivitySeconds = 20,
            algorithmVersion = 1,
            evidenceFlags = evidence,
        )
    }
}
