package com.safeband.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeband.core.time.SafeBandClock
import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import com.safeband.domain.repository.HistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class HistoryDateRange {
    TODOS,
    HOY,
    ULTIMOS_7_DIAS,
    ULTIMOS_30_DIAS,
}

data class HistoryUiState(
    val events: List<HistoryEvent> = emptyList(),
    val selectedType: HistoryEventType? = null,
    val selectedRange: HistoryDateRange = HistoryDateRange.TODOS,
    val isLoading: Boolean = true,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: HistoryRepository,
    private val clock: SafeBandClock,
) : ViewModel() {

    private val filters = MutableStateFlow(HistoryFilters())

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HistoryUiState> = filters
        .flatMapLatest { selectedFilters ->
            val bounds = selectedFilters.range.toBounds(clock.nowEpochMillis())
            repository.observeHistory(
                type = selectedFilters.type,
                fromEpochMillis = bounds.fromEpochMillis,
                toEpochMillis = bounds.toEpochMillis,
            ).map { events ->
                HistoryUiState(
                    events = events,
                    selectedType = selectedFilters.type,
                    selectedRange = selectedFilters.range,
                    isLoading = false,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = HistoryUiState(),
        )

    fun setType(type: HistoryEventType?) {
        filters.update { it.copy(type = type) }
    }

    fun setRange(range: HistoryDateRange) {
        filters.update { it.copy(range = range) }
    }
}

private data class HistoryFilters(
    val type: HistoryEventType? = null,
    val range: HistoryDateRange = HistoryDateRange.TODOS,
)

private data class HistoryBounds(
    val fromEpochMillis: Long? = null,
    val toEpochMillis: Long? = null,
)

private fun HistoryDateRange.toBounds(nowEpochMillis: Long): HistoryBounds {
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(nowEpochMillis).atZone(zone).toLocalDate()
    val firstDay = when (this) {
        HistoryDateRange.TODOS -> return HistoryBounds()
        HistoryDateRange.HOY -> today
        HistoryDateRange.ULTIMOS_7_DIAS -> today.minusDays(6)
        HistoryDateRange.ULTIMOS_30_DIAS -> today.minusDays(29)
    }
    val from = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
    val endOfToday = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    return HistoryBounds(fromEpochMillis = from, toEpochMillis = endOfToday)
}
