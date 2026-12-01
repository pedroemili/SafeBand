package com.safeband.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeband.domain.model.DiscoveredDevice
import com.safeband.domain.model.UserSettings
import com.safeband.domain.repository.BandRepository
import com.safeband.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val bandRepository: BandRepository,
) : ViewModel() {
    val settings: StateFlow<UserSettings> = settingsRepository.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserSettings(),
    )

    private val _devices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val devices = _devices.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning = _scanning.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private var scanJob: Job? = null

    fun startScan() {
        if (_scanning.value) return
        _devices.value = emptyList()
        _scanning.value = true
        scanJob = viewModelScope.launch {
            try {
                withTimeoutOrNull(SCAN_DURATION_MILLIS) {
                    bandRepository.scanDevices().collect { device ->
                        _devices.value = (_devices.value.filterNot { it.address == device.address } + device)
                            .sortedWith(compareByDescending<DiscoveredDevice> { it.advertisesSafeBandService }
                                .thenByDescending { it.rssi })
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _message.value = error.message ?: "No se pudo buscar pulseras"
            } finally {
                _scanning.value = false
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _scanning.value = false
    }

    fun pair(device: DiscoveredDevice) {
        stopScan()
        viewModelScope.launch {
            settingsRepository.pairDevice(device.address, device.name)
            _message.value = "Pulsera vinculada. Se solicitará emparejamiento seguro al conectar."
        }
    }

    fun unpair() {
        viewModelScope.launch {
            bandRepository.stopMonitoring()
            settingsRepository.unpairDevice()
            _message.value = "Pulsera desvinculada"
        }
    }

    fun saveUserName(name: String) = viewModelScope.launch {
        settingsRepository.setUserName(name)
        _message.value = "Datos del usuario guardados"
    }

    fun saveThresholds(minimum: Int, maximum: Int) = viewModelScope.launch {
        runCatching { settingsRepository.setHeartRateThresholds(minimum, maximum) }
            .onSuccess { _message.value = "Umbrales guardados" }
            .onFailure { _message.value = "Usa valores entre 30 y 220; el mínimo debe ser menor" }
    }

    fun setFallTimeout(seconds: Int) = viewModelScope.launch {
        runCatching { settingsRepository.setFallConfirmationSeconds(seconds) }
            .onFailure { _message.value = "El tiempo debe estar entre 10 y 120 segundos" }
    }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setNotificationsEnabled(enabled)
    }

    fun setSmsAlertsEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setSmsAlertsEnabled(enabled)
    }

    fun reportError(text: String) {
        _message.value = text
    }

    fun clearMessage() {
        _message.value = null
    }

    override fun onCleared() {
        stopScan()
        super.onCleared()
    }

    private companion object {
        const val SCAN_DURATION_MILLIS = 20_000L
    }
}
