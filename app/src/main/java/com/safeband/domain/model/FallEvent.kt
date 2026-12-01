package com.safeband.domain.model

enum class FallStatus {
    AWAITING_CONFIRMATION,
    CONFIRMED_OK,
    HELP_REQUESTED,
    ALERT_DISPATCHED,
    ALERT_FAILED,
    CANCELLED_FALSE_ALARM,
}

data class FallEvent(
    val key: String,
    val deviceAddress: String,
    val deviceEventId: Long,
    val detectedAtEpochMillis: Long,
    val timestampEstimated: Boolean,
    val receivedAtEpochMillis: Long,
    val peakAccelerationMilliG: Int,
    val orientationChangeDegrees: Int,
    val inactivitySeconds: Int,
    val algorithmVersion: Int,
    val evidenceFlags: Int,
    val status: FallStatus = FallStatus.AWAITING_CONFIRMATION,
    val confirmationDeadlineEpochMillis: Long? = null,
)

enum class FallAcknowledgement(val protocolValue: Int) {
    CONFIRMED_OK(1),
    HELP_REQUESTED(2),
    FALSE_ALARM(3),
}
