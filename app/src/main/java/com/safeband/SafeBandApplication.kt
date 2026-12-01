package com.safeband

import android.app.Application
import com.safeband.notifications.SafeBandNotifier
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SafeBandApplication : Application() {
    @Inject lateinit var notifier: SafeBandNotifier

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
    }
}
