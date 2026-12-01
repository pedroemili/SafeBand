package com.safeband.presentation.history

import com.safeband.core.time.SafeBandClock
import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import com.safeband.domain.repository.HistoryRepository
import com.safeband.presentation.PresentationDispatcherRule
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @get:Rule
    val dispatcherRule = PresentationDispatcherRule()

    @Test
    fun `all filters request the complete history`() = runTest(dispatcherRule.dispatcher) {
        val repository = FakeHistoryRepository()
        val viewModel = HistoryViewModel(repository, FixedClock(NOW))
        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        assertEquals(HistoryRequest(), repository.requests.single())
    }

    @Test
    fun `type and calendar date ranges are forwarded to the repository`() =
        runTest(dispatcherRule.dispatcher) {
            val repository = FakeHistoryRepository()
            val viewModel = HistoryViewModel(repository, FixedClock(NOW))
            backgroundScope.launch { viewModel.uiState.collect() }
            advanceUntilIdle()

            viewModel.setType(HistoryEventType.FALL_DETECTED)
            advanceUntilIdle()
            assertEquals(HistoryEventType.FALL_DETECTED, repository.requests.last().type)

            mapOf(
                HistoryDateRange.HOY to 0L,
                HistoryDateRange.ULTIMOS_7_DIAS to 6L,
                HistoryDateRange.ULTIMOS_30_DIAS to 29L,
            ).forEach { (range, daysBeforeToday) ->
                viewModel.setRange(range)
                advanceUntilIdle()

                val zone = ZoneId.systemDefault()
                val today = Instant.ofEpochMilli(NOW).atZone(zone).toLocalDate()
                val expectedFrom = today.minusDays(daysBeforeToday)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
                val expectedTo = today.plusDays(1)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli() - 1
                val request = repository.requests.last()
                assertEquals(expectedFrom, request.fromEpochMillis)
                assertEquals(expectedTo, request.toEpochMillis)
            }
        }

    @Test
    fun `repository events are exposed in the UI state`() = runTest(dispatcherRule.dispatcher) {
        val repository = FakeHistoryRepository()
        val viewModel = HistoryViewModel(repository, FixedClock(NOW))
        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()
        val event = HistoryEvent(
            id = "event-1",
            type = HistoryEventType.BAND_CONNECTED,
            occurredAtEpochMillis = NOW,
        )

        repository.source.value = listOf(event)
        advanceUntilIdle()

        assertEquals(listOf(event), viewModel.uiState.value.events)
        assertEquals(false, viewModel.uiState.value.isLoading)
    }

    private class FixedClock(private val now: Long) : SafeBandClock {
        override fun nowEpochMillis(): Long = now
    }

    private data class HistoryRequest(
        val type: HistoryEventType? = null,
        val fromEpochMillis: Long? = null,
        val toEpochMillis: Long? = null,
    )

    private class FakeHistoryRepository : HistoryRepository {
        val source = MutableStateFlow<List<HistoryEvent>>(emptyList())
        val requests = mutableListOf<HistoryRequest>()

        override fun observeHistory(
            type: HistoryEventType?,
            fromEpochMillis: Long?,
            toEpochMillis: Long?,
        ): Flow<List<HistoryEvent>> {
            requests += HistoryRequest(type, fromEpochMillis, toEpochMillis)
            return source
        }

        override suspend fun record(event: HistoryEvent) = Unit
    }

    private companion object {
        const val NOW = 1_762_000_000_000L
    }
}
