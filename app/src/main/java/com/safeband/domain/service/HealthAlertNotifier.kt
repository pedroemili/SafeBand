package com.safeband.domain.service

import com.safeband.domain.model.HeartRateReading
import com.safeband.domain.usecase.HeartRateZone

interface HealthAlertNotifier {
    fun heartRateOutOfRange(reading: HeartRateReading, zone: HeartRateZone)
}
