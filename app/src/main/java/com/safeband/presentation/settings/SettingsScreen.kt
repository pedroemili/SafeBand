package com.safeband.presentation.settings

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safeband.R
import com.safeband.bluetooth.BluetoothPermissions
import com.safeband.domain.model.DiscoveredDevice

@Composable
fun SettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmUnpair by rememberSaveable { mutableStateOf(false) }

    val enableBluetooth = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.startScan() else {
            viewModel.reportError("Bluetooth sigue desactivado")
        }
    }
    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val bluetoothGranted = grants.filterKeys { it != Manifest.permission.POST_NOTIFICATIONS }
            .values.all { it }
        if (bluetoothGranted) {
            enableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } else {
            viewModel.reportError("Concede los permisos Bluetooth para buscar la pulsera")
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> viewModel.setNotificationsEnabled(granted) }
    val smsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.setSmsAlertsEnabled(granted)
        if (!granted) viewModel.reportError("No se activaron las alertas SMS sin permiso")
    }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier.fillMaxSize()) {
        SettingsScreen(
            settings = settings,
            devices = devices,
            scanning = scanning,
            onScan = {
                val permissions = BluetoothPermissions.runtimePermissions()
                permissionsLauncher.launch(permissions)
            },
            onStopScan = viewModel::stopScan,
            onPair = viewModel::pair,
            onUnpair = { confirmUnpair = true },
            onSaveName = viewModel::saveUserName,
            onSaveThresholds = viewModel::saveThresholds,
            onSaveTimeout = viewModel::setFallTimeout,
            onNotifications = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.setNotificationsEnabled(enabled)
                }
            },
            onSmsAlerts = { enabled ->
                if (enabled) smsPermission.launch(Manifest.permission.SEND_SMS) else {
                    viewModel.setSmsAlertsEnabled(false)
                }
            },
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (confirmUnpair) {
        AlertDialog(
            onDismissRequest = { confirmUnpair = false },
            title = { Text(stringResource(R.string.settings_unpair_title)) },
            text = { Text(stringResource(R.string.settings_unpair_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmUnpair = false
                    viewModel.unpair()
                }) { Text(stringResource(R.string.settings_unpair)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnpair = false }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            },
        )
    }
}

@Composable
fun SettingsScreen(
    settings: com.safeband.domain.model.UserSettings,
    devices: List<DiscoveredDevice>,
    scanning: Boolean,
    onScan: () -> Unit,
    onStopScan: () -> Unit,
    onPair: (DiscoveredDevice) -> Unit,
    onUnpair: () -> Unit,
    onSaveName: (String) -> Unit,
    onSaveThresholds: (Int, Int) -> Unit,
    onSaveTimeout: (Int) -> Unit,
    onNotifications: (Boolean) -> Unit,
    onSmsAlerts: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by rememberSaveable { mutableStateOf(settings.userName) }
    var minimum by rememberSaveable { mutableStateOf(settings.minimumHeartRate.toString()) }
    var maximum by rememberSaveable { mutableStateOf(settings.maximumHeartRate.toString()) }
    var timeout by rememberSaveable { mutableStateOf(settings.fallConfirmationSeconds.toString()) }
    LaunchedEffect(settings.userName) { name = settings.userName }
    LaunchedEffect(settings.minimumHeartRate, settings.maximumHeartRate) {
        minimum = settings.minimumHeartRate.toString()
        maximum = settings.maximumHeartRate.toString()
    }
    LaunchedEffect(settings.fallConfirmationSeconds) { timeout = settings.fallConfirmationSeconds.toString() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        }
        item {
            SettingsCard(stringResource(R.string.settings_profile)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.settings_user_name)) },
                    singleLine = true,
                )
                Button(
                    onClick = { onSaveName(name) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.settings_save_profile)) }
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_band)) {
                if (settings.pairedDeviceAddress == null) {
                    Text(stringResource(R.string.settings_no_band))
                } else {
                    Text(settings.pairedDeviceName ?: "SafeBand", style = MaterialTheme.typography.titleMedium)
                    Text(settings.pairedDeviceAddress, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = onUnpair,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_unpair))
                    }
                }
                HorizontalDivider()
                if (scanning) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator()
                        Spacer(Modifier.width(16.dp))
                        Text(stringResource(R.string.settings_scanning))
                    }
                    OutlinedButton(onClick = onStopScan) { Text(stringResource(R.string.settings_stop_scan)) }
                } else {
                    FilledTonalButton(
                        onClick = onScan,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Icon(Icons.Outlined.Bluetooth, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_scan))
                    }
                }
                Text(stringResource(R.string.settings_connected_service), style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(devices, key = DiscoveredDevice::address) { device ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(device.name ?: "Dispositivo BLE", style = MaterialTheme.typography.titleMedium)
                        Text(device.address)
                        Text("RSSI ${device.rssi} dBm" + if (device.bonded) " · Emparejado" else "")
                    }
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = { onPair(device) }) { Text(stringResource(R.string.settings_pair)) }
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_thresholds)) {
                Text(stringResource(R.string.settings_threshold_hint), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = minimum,
                        onValueChange = { minimum = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.settings_min_hr)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = maximum,
                        onValueChange = { maximum = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.settings_max_hr)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
                Button(
                    onClick = {
                        val min = minimum.toIntOrNull()
                        val max = maximum.toIntOrNull()
                        if (min != null && max != null) onSaveThresholds(min, max)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.settings_save_thresholds)) }
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_fall_timeout)) {
                Text(stringResource(R.string.settings_timeout_hint), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = timeout,
                    onValueChange = { timeout = it.filter(Char::isDigit).take(3) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.settings_timeout_seconds)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                Button(
                    onClick = { timeout.toIntOrNull()?.let(onSaveTimeout) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.settings_save_timeout)) }
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_notifications)) {
                SettingSwitch(
                    title = stringResource(R.string.settings_notifications),
                    description = stringResource(R.string.settings_notifications_hint),
                    checked = settings.notificationsEnabled,
                    onCheckedChange = onNotifications,
                )
                SettingSwitch(
                    title = stringResource(R.string.settings_sms),
                    description = stringResource(R.string.settings_sms_hint),
                    checked = settings.smsAlertsEnabled,
                    onCheckedChange = onSmsAlerts,
                )
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_privacy)) {
                Text(stringResource(R.string.settings_offline))
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.settings_medical_disclaimer),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
