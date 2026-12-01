package com.safeband.presentation.heartrate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeband.core.time.SafeBandClock
import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.model.HeartRateMeasurement
import com.safeband.domain.model.HeartRateSummary
import com.safeband.domain.repository.BandRepository
import com.safeband.domain.repository.HealthRepository
import com.safeband.domain.repository.SettingsRepository
import com.safeband.domain.usecase.HeartRateReadingValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

private const val HEART_RATE_FRESHNESS_MILLIS = 10_000L

data class HeartRateUiState(
    val nowEpochMillis: Long,
    val currentReading: HeartRateReading? = null,
    val currentBpm: Int? = null,
    val isCurrentReadingUsable: Boolean = false,
    val isCurrentReadingFresh: Boolean = false,
    val minimumHeartRate: Int = 50,
    val maximumHeartRate: Int = 120,
    val summary: HeartRateSummary = HeartRateSummary(),
    val measurements: List<HeartRateMeasurement> = emptyList(),
)

@HiltViewModel
class HeartRateViewModel @Inject constructor(
    bandRepository: BandRepository,
    healthRepository: HealthRepository,
    settingsRepository: SettingsRepository,
    clock: SafeBandClock,
) : ViewModel() {
    private val ticker = flow {
        while (true) {
            emit(clock.nowEpochMillis())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<HeartRateUiState> = combine(
        bandRepository.telemetry,
        healthRepository.observeMeasurements(100),
        healthRepository.observeSummary(),
        settingsRepository.settings,
        ticker,
    ) { telemetry, measurements, summary, settings, nowEpochMillis ->
        val reading = telemetry.heartRate
        val isUsable = reading?.let(HeartRateReadingValidator::isValid) == true
        val isFresh = reading?.let {
            val age = nowEpochMillis - it.receivedAtEpochMillis
            age >= 0L && age < HEART_RATE_FRESHNESS_MILLIS
        } == true

        HeartRateUiState(
            nowEpochMillis = nowEpochMillis,
            currentReading = reading,
            currentBpm = reading?.bpm?.takeIf { isUsable && isFresh },
            isCurrentReadingUsable = isUsable,
            isCurrentReadingFresh = isFresh,
            minimumHeartRate = settings.minimumHeartRate,
            maximumHeartRate = settings.maximumHeartRate,
            summary = summary,
            measurements = measurements.sortedByDescending { it.measuredAtEpochMillis },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HeartRateUiState(nowEpochMillis = clock.nowEpochMillis()),
    )
}
