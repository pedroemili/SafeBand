package com.safeband.core.time

import javax.inject.Inject

interface SafeBandClock {
    fun nowEpochMillis(): Long
}

class SystemSafeBandClock @Inject constructor() : SafeBandClock {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()
}
