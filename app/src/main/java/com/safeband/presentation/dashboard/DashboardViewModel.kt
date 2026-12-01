package com.safeband.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeband.core.time.SafeBandClock
import com.safeband.domain.model.AlertDispatchSummary
import com.safeband.domain.model.BandConnection
import com.safeband.domain.model.BandTelemetry
import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.UserSettings
import com.safeband.domain.repository.BandRepository
import com.safeband.domain.repository.ConnectivityRepository
import com.safeband.domain.repository.FallRepository
import com.safeband.domain.repository.SettingsRepository
import com.safeband.domain.usecase.FallAlertCoordinator
import com.safeband.domain.usecase.HeartRateReadingValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val HEART_RATE_FRESHNESS_MILLIS = 10_000L

private data class DashboardSource(
    val connection: BandConnection,
    val telemetry: BandTelemetry,
    val settings: UserSettings,
    val isInternetAvailable: Boolean,
)

data class DashboardUiState(
    val nowEpochMillis: Long,
    val connection: BandConnection = BandConnection(),
    val telemetry: BandTelemetry = BandTelemetry(),
    val isInternetAvailable: Boolean = false,
    val currentBpm: Int? = null,
    val isHeartRateUsable: Boolean = false,
    val isHeartRateFresh: Boolean = false,
    val pendingFall: FallEvent? = null,
    val fallConfirmationSeconds: Int = 30,
    val fallRemainingSeconds: Int? = null,
    val lastDispatch: AlertDispatchSummary? = null,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    bandRepository: BandRepository,
    settingsRepository: SettingsRepository,
    connectivityRepository: ConnectivityRepository,
    fallRepository: FallRepository,
    private val fallAlertCoordinator: FallAlertCoordinator,
    private val clock: SafeBandClock,
) : ViewModel() {
    private val source = combine(
        bandRepository.connection,
        bandRepository.telemetry,
        settingsRepository.settings,
        connectivityRepository.isInternetAvailable,
    ) { connection, telemetry, settings, isInternetAvailable ->
        DashboardSource(connection, telemetry, settings, isInternetAvailable)
    }

    private val ticker = flow {
        while (true) {
            emit(clock.nowEpochMillis())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        source,
        fallRepository.observePending(),
        fallAlertCoordinator.lastDispatch,
        ticker,
    ) { source, pendingFall, lastDispatch, nowEpochMillis ->
        val reading = source.telemetry.heartRate
        val isUsable = reading?.let(HeartRateReadingValidator::isValid) == true
        val isFresh = reading?.let {
            val age = nowEpochMillis - it.receivedAtEpochMillis
            age >= 0L && age < HEART_RATE_FRESHNESS_MILLIS
        } == true
        val remainingSeconds = pendingFall?.confirmationDeadlineEpochMillis?.let { deadline ->
            (((deadline - nowEpochMillis).coerceAtLeast(0L) + 999L) / 1_000L)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
        }

        DashboardUiState(
            nowEpochMillis = nowEpochMillis,
            connection = source.connection,
            telemetry = source.telemetry,
            isInternetAvailable = source.isInternetAvailable,
            currentBpm = reading?.bpm?.takeIf { isUsable && isFresh },
            isHeartRateUsable = isUsable,
            isHeartRateFresh = isFresh,
            pendingFall = pendingFall,
            fallConfirmationSeconds = source.settings.fallConfirmationSeconds,
            fallRemainingSeconds = remainingSeconds,
            lastDispatch = lastDispatch,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState(nowEpochMillis = clock.nowEpochMillis()),
    )

    fun confirmOk(eventKey: String) {
        viewModelScope.launch { fallAlertCoordinator.confirmOk(eventKey) }
    }

    fun cancelFalseAlarm(eventKey: String) {
        viewModelScope.launch { fallAlertCoordinator.cancelFalseAlarm(eventKey) }
    }

    fun requestHelp(eventKey: String) {
        viewModelScope.launch { fallAlertCoordinator.requestHelp(eventKey) }
    }

    fun clearDispatchResult() {
        fallAlertCoordinator.clearDispatchResult()
    }
}
