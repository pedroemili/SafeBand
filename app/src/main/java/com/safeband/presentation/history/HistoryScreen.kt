package com.safeband.presentation.history

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationImportant
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safeband.R
import com.safeband.domain.model.HistoryEvent
import com.safeband.domain.model.HistoryEventType
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryRoute(
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(
        state = state,
        onTypeSelected = viewModel::setType,
        onRangeSelected = viewModel::setRange,
        modifier = modifier,
    )
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onTypeSelected: (HistoryEventType?) -> Unit,
    onRangeSelected: (HistoryDateRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .fillMaxHeight(),
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                        .semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.history_filter_type),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryFilterChip(
                        selected = state.selectedType == null,
                        label = stringResource(R.string.history_all_types),
                        onClick = { onTypeSelected(null) },
                    )
                    HistoryEventType.entries.forEach { type ->
                        HistoryFilterChip(
                            selected = state.selectedType == type,
                            label = stringResource(type.labelRes()),
                            onClick = { onTypeSelected(type) },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.history_filter_range),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryDateRange.entries.forEach { range ->
                        HistoryFilterChip(
                            selected = state.selectedRange == range,
                            label = stringResource(range.labelRes()),
                            onClick = { onRangeSelected(range) },
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 8.dp,
                        end = 16.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        state.isLoading -> item(key = "history_loading") {
                            HistoryLoading()
                        }

                        state.events.isEmpty() -> item(key = "history_empty") {
                            HistoryEmpty(
                                filtered = state.selectedType != null ||
                                    state.selectedRange != HistoryDateRange.TODOS,
                            )
                        }

                        else -> items(
                            items = state.events,
                            key = HistoryEvent::id,
                            contentType = { "history_event" },
                        ) { event ->
                            HistoryEventItem(event = event)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, maxLines = 1) },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
private fun HistoryLoading() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(text = stringResource(R.string.history_loading))
    }
}

@Composable
private fun HistoryEmpty(filtered: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Default.History,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.history_empty_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(
                if (filtered) R.string.history_empty_filtered else R.string.history_empty_all,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryEventItem(
    event: HistoryEvent,
    modifier: Modifier = Modifier,
) {
    val typeLabel = stringResource(event.type.labelRes())
    val formattedDate = remember(event.occurredAtEpochMillis) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(event.occurredAtEpochMillis))
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = event.type.imageVector(),
                contentDescription = null,
                tint = event.type.iconTint(),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(28.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (event.detail.isNotBlank()) {
                    Text(
                        text = event.detail,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@StringRes
private fun HistoryEventType.labelRes(): Int = when (this) {
    HistoryEventType.FALL_DETECTED -> R.string.history_type_fall_detected
    HistoryEventType.FALL_REJECTED -> R.string.history_type_fall_rejected
    HistoryEventType.FALL_CONFIRMED_OK -> R.string.history_type_fall_confirmed_ok
    HistoryEventType.FALL_HELP_REQUESTED -> R.string.history_type_fall_help_requested
    HistoryEventType.FALL_ALERT_TIMEOUT -> R.string.history_type_fall_alert_timeout
    HistoryEventType.HEART_RATE_HIGH -> R.string.history_type_heart_rate_high
    HistoryEventType.HEART_RATE_LOW -> R.string.history_type_heart_rate_low
    HistoryEventType.BAND_DISCONNECTED -> R.string.history_type_band_disconnected
    HistoryEventType.BAND_CONNECTED -> R.string.history_type_band_connected
    HistoryEventType.MEASUREMENT_RECORDED -> R.string.history_type_measurement_recorded
    HistoryEventType.EMERGENCY_SMS_RESULT -> R.string.history_type_emergency_sms_result
}

@StringRes
private fun HistoryDateRange.labelRes(): Int = when (this) {
    HistoryDateRange.TODOS -> R.string.history_range_all
    HistoryDateRange.HOY -> R.string.history_range_today
    HistoryDateRange.ULTIMOS_7_DIAS -> R.string.history_range_last_7_days
    HistoryDateRange.ULTIMOS_30_DIAS -> R.string.history_range_last_30_days
}

private fun HistoryEventType.imageVector(): ImageVector = when (this) {
    HistoryEventType.FALL_DETECTED -> Icons.Default.Warning
    HistoryEventType.FALL_REJECTED -> Icons.Default.Cancel
    HistoryEventType.FALL_CONFIRMED_OK -> Icons.Default.CheckCircle
    HistoryEventType.FALL_HELP_REQUESTED -> Icons.Default.NotificationImportant
    HistoryEventType.FALL_ALERT_TIMEOUT -> Icons.Default.Timer
    HistoryEventType.HEART_RATE_HIGH -> Icons.Default.Favorite
    HistoryEventType.HEART_RATE_LOW -> Icons.Default.FavoriteBorder
    HistoryEventType.BAND_DISCONNECTED -> Icons.Default.BluetoothDisabled
    HistoryEventType.BAND_CONNECTED -> Icons.Default.BluetoothConnected
    HistoryEventType.MEASUREMENT_RECORDED -> Icons.Default.FavoriteBorder
    HistoryEventType.EMERGENCY_SMS_RESULT -> Icons.Default.Sms
}

@Composable
private fun HistoryEventType.iconTint() = when (this) {
    HistoryEventType.FALL_DETECTED,
    HistoryEventType.FALL_HELP_REQUESTED,
    HistoryEventType.FALL_ALERT_TIMEOUT,
    HistoryEventType.HEART_RATE_HIGH,
    HistoryEventType.HEART_RATE_LOW,
    -> MaterialTheme.colorScheme.error

    HistoryEventType.FALL_REJECTED,
    HistoryEventType.FALL_CONFIRMED_OK,
    HistoryEventType.BAND_CONNECTED,
    HistoryEventType.MEASUREMENT_RECORDED,
    -> MaterialTheme.colorScheme.primary

    HistoryEventType.BAND_DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    HistoryEventType.EMERGENCY_SMS_RESULT -> MaterialTheme.colorScheme.tertiary
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun HistoryScreenPreview() {
    MaterialTheme {
        HistoryScreen(
            state = HistoryUiState(
                events = listOf(
                    HistoryEvent(
                        id = "preview-help",
                        type = HistoryEventType.FALL_HELP_REQUESTED,
                        occurredAtEpochMillis = 1_730_000_000_000L,
                        detail = stringResource(R.string.history_preview_help_detail),
                    ),
                    HistoryEvent(
                        id = "preview-band",
                        type = HistoryEventType.BAND_CONNECTED,
                        occurredAtEpochMillis = 1_729_999_000_000L,
                        detail = stringResource(R.string.history_preview_band_detail),
                    ),
                ),
                isLoading = false,
            ),
            onTypeSelected = {},
            onRangeSelected = {},
        )
    }
}
