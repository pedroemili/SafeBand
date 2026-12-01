package com.safeband.domain.model

enum class HistoryEventType {
    FALL_DETECTED,
    FALL_REJECTED,
    FALL_CONFIRMED_OK,
    FALL_HELP_REQUESTED,
    FALL_ALERT_TIMEOUT,
    HEART_RATE_HIGH,
    HEART_RATE_LOW,
    BAND_DISCONNECTED,
    BAND_CONNECTED,
    MEASUREMENT_RECORDED,
    EMERGENCY_SMS_RESULT,
}

data class HistoryEvent(
    val id: String,
    val type: HistoryEventType,
    val occurredAtEpochMillis: Long,
    val referenceId: String? = null,
    val detail: String = "",
)
