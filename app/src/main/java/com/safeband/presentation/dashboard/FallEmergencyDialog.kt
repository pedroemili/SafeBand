package com.safeband.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.safeband.R
import com.safeband.domain.model.AlertDispatchSummary
import com.safeband.domain.model.DeliveryStatus
import com.safeband.domain.model.FallEvent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val fallTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm:ss", Locale.forLanguageTag("es"))

@Composable
fun FallEmergencyDialog(
    pendingFall: FallEvent?,
    dispatchResult: AlertDispatchSummary?,
    remainingSeconds: Int?,
    timeoutSeconds: Int,
    onConfirmOk: (String) -> Unit,
    onCancelFalseAlarm: (String) -> Unit,
    onRequestHelp: (String) -> Unit,
    onDismissDispatchResult: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        pendingFall != null -> PendingFallDialog(
            fall = pendingFall,
            remainingSeconds = remainingSeconds,
            timeoutSeconds = timeoutSeconds,
            onConfirmOk = onConfirmOk,
            onCancelFalseAlarm = onCancelFalseAlarm,
            onRequestHelp = onRequestHelp,
            modifier = modifier,
        )
        dispatchResult != null -> DispatchResultDialog(
            result = dispatchResult,
            onDismiss = onDismissDispatchResult,
            modifier = modifier,
        )
    }
}

@Composable
private fun PendingFallDialog(
    fall: FallEvent,
    remainingSeconds: Int?,
    timeoutSeconds: Int,
    onConfirmOk: (String) -> Unit,
    onCancelFalseAlarm: (String) -> Unit,
    onRequestHelp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = {},
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            Text(
                text = stringResource(R.string.fall_emergency_title),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.fall_emergency_message))
                Text(
                    text = stringResource(
                        R.string.fall_detected_at,
                        formatFallTime(fall.detectedAtEpochMillis),
                    ),
                    fontWeight = FontWeight.SemiBold,
                )
                if (fall.timestampEstimated) {
                    Text(
                        text = stringResource(R.string.fall_time_estimated),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(stringResource(R.string.fall_timeout))
                Text(stringResource(R.string.fall_timeout_configured, timeoutSeconds))
                Text(
                    text = remainingSeconds?.let { stringResource(R.string.fall_remaining, it) }
                        ?: stringResource(R.string.fall_remaining_unavailable),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { onConfirmOk(fall.key) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.fall_confirm_ok),
                        textAlign = TextAlign.Center,
                    )
                }
                Button(
                    onClick = { onRequestHelp(fall.key) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.fall_request_help),
                        textAlign = TextAlign.Center,
                    )
                }
                OutlinedButton(
                    onClick = { onCancelFalseAlarm(fall.key) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.fall_false_alarm),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    )
}

@Composable
private fun DispatchResultDialog(
    result: AlertDispatchSummary,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val acceptedByNetwork = result.results.any { it.status == DeliveryStatus.SENT_TO_NETWORK }
    val delivered = result.results.any { it.status == DeliveryStatus.DELIVERED }
    val confirmationPending = result.results.any { it.status == DeliveryStatus.CONFIRMATION_PENDING }
    val title = when {
        acceptedByNetwork -> stringResource(R.string.fall_dispatch_network_title)
        delivered -> stringResource(R.string.fall_dispatch_delivered_title)
        confirmationPending -> stringResource(R.string.fall_dispatch_unknown_title)
        else -> stringResource(R.string.fall_dispatch_failed_title)
    }
    val message = when {
        acceptedByNetwork -> stringResource(R.string.fall_dispatch_network_message)
        delivered -> stringResource(R.string.fall_dispatch_delivered_message)
        confirmationPending -> stringResource(R.string.fall_dispatch_unknown_message)
        else -> stringResource(R.string.fall_dispatch_failed_message)
    }

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (acceptedByNetwork || delivered) {
                    Icons.Default.CheckCircle
                } else {
                    Icons.Default.Error
                },
                contentDescription = null,
                tint = if (acceptedByNetwork || delivered) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.fall_dispatch_close))
            }
        },
    )
}

private fun formatFallTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(fallTimeFormatter)
