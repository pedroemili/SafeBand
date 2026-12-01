package com.safeband.bluetooth

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.safeband.domain.model.ConnectionStatus
import com.safeband.domain.repository.BandRepository
import com.safeband.domain.repository.SettingsRepository
import com.safeband.domain.usecase.FallAlertCoordinator
import com.safeband.domain.usecase.ProcessHeartRateReading
import com.safeband.notifications.SafeBandNotifier
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BandMonitoringService : Service() {
    @Inject lateinit var bandRepository: BandRepository
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var processHeartRateReading: ProcessHeartRateReading
    @Inject lateinit var fallAlertCoordinator: FallAlertCoordinator
    @Inject lateinit var notifier: SafeBandNotifier

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitoringJob: kotlinx.coroutines.Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startMonitoringForeground()
        if (monitoringJob == null) {
            monitoringJob = serviceScope.launch {
                val settings = settingsRepository.current()
                val address = settings.pairedDeviceAddress
                if (address == null) {
                    stopSelf()
                    return@launch
                }
                launch {
                    bandRepository.heartRateReadings.collect { reading ->
                        processHeartRateReading(address, reading)
                    }
                }
                launch {
                    bandRepository.fallEvents.collect(fallAlertCoordinator::onFallDetected)
                }
                launch {
                    bandRepository.connection.collectLatest { connection ->
                        val content = when (connection.status) {
                            ConnectionStatus.CONNECTED -> "Pulsera conectada"
                            ConnectionStatus.CONNECTING -> "Conectando con la pulsera"
                            ConnectionStatus.RECONNECTING -> "Reconectando con la pulsera"
                            ConnectionStatus.DISCONNECTED -> "Pulsera desconectada"
                        }
                        notifier.updateMonitoring(content)
                    }
                }
                fallAlertCoordinator.resumePendingAlerts()
                bandRepository.startMonitoring(address, settings.pairedDeviceName)
                awaitCancellation()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        bandRepository.stopMonitoring()
        monitoringJob?.cancel()
        monitoringJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startMonitoringForeground() {
        notifier.createChannels()
        val notification = notifier.monitoringNotification("Preparando monitorización local")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                SafeBandNotifier.MONITORING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
            )
        } else {
            startForeground(SafeBandNotifier.MONITORING_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, BandMonitoringService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BandMonitoringService::class.java))
        }
    }
}
