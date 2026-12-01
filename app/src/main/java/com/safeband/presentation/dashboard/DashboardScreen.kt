package com.safeband.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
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
import com.safeband.domain.model.ConnectionStatus
import com.safeband.domain.model.SignalQuality
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val spanishLocale: Locale = Locale.forLanguageTag("es")
private val dashboardDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(spanishLocale)
private val dashboardTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm:ss", spanishLocale)
private val dashboardSyncFormatter: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(spanishLocale)

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onConfirmOk: (String) -> Unit,
    onCancelFalseAlarm: (String) -> Unit,
    onRequestHelp: (String) -> Unit,
    onClearDispatchResult: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.dashboard_title),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.dashboard_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatDashboardDate(state.nowEpochMillis),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = formatDashboardTime(state.nowEpochMillis),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            item {
                DashboardSection(
                    title = stringResource(R.string.dashboard_connection_title),
                    icon = Icons.Default.Bluetooth,
                ) {
                    val connectionText = when (state.connection.status) {
                        ConnectionStatus.CONNECTED -> stringResource(R.string.dashboard_connected)
                        ConnectionStatus.DISCONNECTED -> stringResource(R.string.dashboard_disconnected)
                        ConnectionStatus.CONNECTING -> stringResource(R.string.dashboard_connecting)
                        ConnectionStatus.RECONNECTING -> stringResource(R.string.dashboard_reconnecting)
                    }
                    Text(
                        text = connectionText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = state.connection.deviceName
                            ?: stringResource(R.string.dashboard_device_unknown),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    state.connection.lastError?.takeIf { it.isNotBlank() }?.let { error ->
                        Text(
                            text = stringResource(R.string.dashboard_connection_error, error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    state.telemetry.batteryPercent?.let { battery ->
                        HorizontalDivider()
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (state.telemetry.batteryCharging) {
                                    Icons.Default.BatteryChargingFull
                                } else {
                                    Icons.Default.BatteryFull
                                },
                                contentDescription = null,
                            )
                            Text(
                                text = stringResource(R.string.dashboard_battery),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (state.telemetry.batteryCharging) {
                                    stringResource(
                                        R.string.dashboard_battery_value_charging,
                                        battery,
                                    )
                                } else {
                                    stringResource(R.string.dashboard_battery_value, battery)
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = stringResource(R.string.dashboard_last_sync_title))
                        Text(
                            text = state.telemetry.lastSyncEpochMillis?.let(::formatDashboardSync)
                                ?: stringResource(R.string.dashboard_last_sync_never),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                DashboardSection(
                    title = stringResource(R.string.dashboard_heart_rate_title),
                    icon = Icons.Default.Favorite,
                ) {
                    val reading = state.telemetry.heartRate
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = state.currentBpm?.toString()
                                ?: stringResource(R.string.dashboard_value_unavailable),
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.dashboard_bpm_unit),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    reading?.let {
                        Text(
                            text = stringResource(
                                R.string.dashboard_hr_quality,
                                dashboardQualityLabel(it.quality),
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    val explanation = when {
                        reading == null -> stringResource(R.string.dashboard_hr_no_data)
                        !state.isHeartRateUsable -> stringResource(R.string.dashboard_hr_unreliable)
                        !state.isHeartRateFresh -> stringResource(R.string.dashboard_hr_stale)
                        else -> null
                    }
                    explanation?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                DashboardSection(
                    title = stringResource(R.string.dashboard_internet_title),
                    icon = if (state.isInternetAvailable) Icons.Default.Cloud else Icons.Default.CloudOff,
                ) {
                    Text(
                        text = stringResource(
                            if (state.isInternetAvailable) {
                                R.string.dashboard_internet_available
                            } else {
                                R.string.dashboard_internet_unavailable
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            item {
                val sensorFault = state.telemetry.sensorFault
                DashboardSection(
                    title = stringResource(R.string.dashboard_fall_title),
                    icon = when {
                        sensorFault -> Icons.Default.Error
                        state.telemetry.fallDetectionEnabled == true -> Icons.Default.CheckCircle
                        else -> Icons.Default.Warning
                    },
                ) {
                    Text(
                        text = when {
                            sensorFault -> stringResource(R.string.dashboard_fall_sensor_fault)
                            state.telemetry.fallDetectionEnabled == true -> {
                                stringResource(R.string.dashboard_fall_enabled)
                            }
                            state.telemetry.fallDetectionEnabled == false -> {
                                stringResource(R.string.dashboard_fall_disabled)
                            }
                            else -> stringResource(R.string.dashboard_fall_unknown)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.dashboard_medical_disclaimer),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        FallEmergencyDialog(
            pendingFall = state.pendingFall,
            dispatchResult = state.lastDispatch,
            remainingSeconds = state.fallRemainingSeconds,
            timeoutSeconds = state.fallConfirmationSeconds,
            onConfirmOk = onConfirmOk,
            onCancelFalseAlarm = onCancelFalseAlarm,
            onRequestHelp = onRequestHelp,
            onDismissDispatchResult = onClearDispatchResult,
        )
    }
}

@Composable
private fun DashboardSection(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(imageVector = icon, contentDescription = null)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            content()
        }
    }
}

@Composable
private fun dashboardQualityLabel(quality: SignalQuality): String = stringResource(
    when (quality) {
        SignalQuality.GOOD -> R.string.dashboard_quality_good
        SignalQuality.FAIR -> R.string.dashboard_quality_fair
        SignalQuality.POOR -> R.string.dashboard_quality_poor
        SignalQuality.NO_CONTACT -> R.string.dashboard_quality_no_contact
        SignalQuality.SENSOR_ERROR -> R.string.dashboard_quality_sensor_error
        SignalQuality.UNKNOWN -> R.string.dashboard_quality_unknown
    },
)

private fun formatDashboardDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(dashboardDateFormatter)

private fun formatDashboardTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(dashboardTimeFormatter)

private fun formatDashboardSync(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(dashboardSyncFormatter)
