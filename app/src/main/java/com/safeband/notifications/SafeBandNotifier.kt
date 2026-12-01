package com.safeband.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.safeband.R
import com.safeband.domain.model.FallEvent
import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.service.FallAlertNotifier
import com.safeband.domain.service.HealthAlertNotifier
import com.safeband.domain.usecase.HeartRateZone
import com.safeband.presentation.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SafeBandNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) : FallAlertNotifier, HealthAlertNotifier {
    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    MONITORING_CHANNEL,
                    context.getString(R.string.notification_channel_monitoring),
                    NotificationManager.IMPORTANCE_LOW,
                ),
                NotificationChannel(
                    EMERGENCY_CHANNEL,
                    context.getString(R.string.notification_channel_emergency),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.notification_channel_emergency_description)
                    enableVibration(true)
                },
            ),
        )
    }

    fun monitoringNotification(content: String) = NotificationCompat.Builder(context, MONITORING_CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(context.getString(R.string.app_name))
        .setContentText(content)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(mainPendingIntent(null))
        .build()

    fun updateMonitoring(content: String) {
        if (!canNotify()) return
        NotificationManagerCompat.from(context).notify(
            MONITORING_NOTIFICATION_ID,
            monitoringNotification(content),
        )
    }

    override fun fallDetected(event: FallEvent) {
        if (!canNotify()) return
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(event.detectedAtEpochMillis))
        val notification = NotificationCompat.Builder(context, EMERGENCY_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.fall_notification_title))
            .setContentText(context.getString(R.string.fall_notification_content, time))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(event.key))
            .build()
        NotificationManagerCompat.from(context).notify(fallNotificationId(event.key), notification)
    }

    override fun dismissFallAlert(eventKey: String) {
        NotificationManagerCompat.from(context).cancel(fallNotificationId(eventKey))
    }

    override fun heartRateOutOfRange(reading: HeartRateReading, zone: HeartRateZone) {
        if (!canNotify()) return
        val title = if (zone == HeartRateZone.HIGH) {
            R.string.heart_rate_high_notification
        } else {
            R.string.heart_rate_low_notification
        }
        val notification = NotificationCompat.Builder(context, EMERGENCY_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(title))
            .setContentText(context.getString(R.string.heart_rate_notification_content, reading.bpm))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(null))
            .build()
        NotificationManagerCompat.from(context).notify(HEART_RATE_NOTIFICATION_ID, notification)
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun mainPendingIntent(fallKey: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            fallKey?.let { putExtra(MainActivity.EXTRA_FALL_KEY, it) }
        }
        return PendingIntent.getActivity(
            context,
            fallKey?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun fallNotificationId(key: String) = FALL_NOTIFICATION_BASE + (key.hashCode() and 0x0FFF)

    companion object {
        const val MONITORING_NOTIFICATION_ID = 1
        private const val MONITORING_CHANNEL = "safeband_monitoring"
        private const val EMERGENCY_CHANNEL = "safeband_emergency"
        private const val HEART_RATE_NOTIFICATION_ID = 2
        private const val FALL_NOTIFICATION_BASE = 100
    }
}
