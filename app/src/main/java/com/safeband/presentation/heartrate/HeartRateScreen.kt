package com.safeband.presentation.heartrate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.safeband.R
import com.safeband.domain.model.HeartRateMeasurement
import com.safeband.domain.model.SignalQuality
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val heartRateLocale: Locale = Locale.forLanguageTag("es")
private val measurementDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(heartRateLocale)
private val readingTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM).withLocale(heartRateLocale)

@Composable
fun HeartRateScreen(
    state: HeartRateUiState,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.heart_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
        }

        item {
            CurrentHeartRateCard(state = state)
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.heart_thresholds_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(
                            R.string.heart_thresholds_value,
                            state.minimumHeartRate,
                            state.maximumHeartRate,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    state.currentBpm?.let { bpm ->
                        Text(
                            text = stringResource(
                                when {
                                    bpm < state.minimumHeartRate -> R.string.heart_below_threshold
                                    bpm > state.maximumHeartRate -> R.string.heart_above_threshold
                                    else -> R.string.heart_within_threshold
                                },
                            ),
                            color = if (
                                bpm < state.minimumHeartRate || bpm > state.maximumHeartRate
                            ) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeartRateSummaryCard(
                    label = stringResource(R.string.heart_summary_min),
                    value = state.summary.minimumBpm?.let {
                        stringResource(R.string.heart_summary_value, it)
                    } ?: stringResource(R.string.heart_summary_empty),
                    modifier = Modifier.weight(1f),
                )
                HeartRateSummaryCard(
                    label = stringResource(R.string.heart_summary_max),
                    value = state.summary.maximumBpm?.let {
                        stringResource(R.string.heart_summary_value, it)
                    } ?: stringResource(R.string.heart_summary_empty),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            HeartRateChart(measurements = state.measurements)
        }

        item {
            Text(
                text = stringResource(R.string.heart_history_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp).semantics { heading() },
            )
        }

        if (state.measurements.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.heart_history_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(
                items = state.measurements,
                key = { it.id },
                contentType = { "heart_rate_measurement" },
            ) { measurement ->
                HeartRateMeasurementRow(measurement = measurement)
            }
        }

        item {
            Text(
                text = stringResource(R.string.heart_medical_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun CurrentHeartRateCard(
    state: HeartRateUiState,
    modifier: Modifier = Modifier,
) {
    val reading = state.currentReading
    val statusText = when {
        reading == null -> stringResource(R.string.heart_no_data)
        !state.isCurrentReadingUsable -> stringResource(R.string.heart_unreliable)
        !state.isCurrentReadingFresh -> stringResource(R.string.heart_stale)
        else -> stringResource(R.string.heart_current_valid)
    }
    val statusIcon: ImageVector = when {
        reading?.quality == SignalQuality.SENSOR_ERROR -> Icons.Default.Error
        state.currentBpm != null -> Icons.Default.CheckCircle
        reading == null -> Icons.Default.Info
        else -> Icons.Default.Warning
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(imageVector = Icons.Default.Favorite, contentDescription = null)
                Text(
                    text = stringResource(R.string.heart_current_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = state.currentBpm?.toString()
                        ?: stringResource(R.string.heart_value_unavailable),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.heart_bpm_unit),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = if (state.currentBpm != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(text = statusText, style = MaterialTheme.typography.bodyMedium)
            }
            reading?.let {
                Text(
                    text = stringResource(
                        R.string.heart_quality_label,
                        heartRateQualityLabel(it.quality),
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(
                        R.string.heart_current_timestamp,
                        formatReadingTime(it.receivedAtEpochMillis),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HeartRateSummaryCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun HeartRateMeasurementRow(
    measurement: HeartRateMeasurement,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatMeasurementDate(measurement.measuredAtEpochMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.heart_measurement_value, measurement.bpm),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = stringResource(
                    R.string.heart_quality_label,
                    heartRateQualityLabel(measurement.quality),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    if (measurement.pendingSync) R.string.heart_pending_sync else R.string.heart_synced,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun heartRateQualityLabel(quality: SignalQuality): String = stringResource(
    when (quality) {
        SignalQuality.GOOD -> R.string.heart_quality_good
        SignalQuality.FAIR -> R.string.heart_quality_fair
        SignalQuality.POOR -> R.string.heart_quality_poor
        SignalQuality.NO_CONTACT -> R.string.heart_quality_no_contact
        SignalQuality.SENSOR_ERROR -> R.string.heart_quality_sensor_error
        SignalQuality.UNKNOWN -> R.string.heart_quality_unknown
    },
)

private fun formatMeasurementDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(measurementDateFormatter)

private fun formatReadingTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(readingTimeFormatter)
