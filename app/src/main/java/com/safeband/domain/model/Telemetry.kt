package com.safeband.domain.model

enum class SignalQuality {
    GOOD,
    FAIR,
    POOR,
    NO_CONTACT,
    SENSOR_ERROR,
    UNKNOWN;

    val isUsable: Boolean get() = this == GOOD || this == FAIR
}

data class HeartRateReading(
    val bpm: Int,
    val quality: SignalQuality,
    val sequence: Int,
    val receivedAtEpochMillis: Long,
)

data class MotionSample(
    val sequence: Int,
    val accelerationXG: Float,
    val accelerationYG: Float,
    val accelerationZG: Float,
    val angularVelocityXDps: Float,
    val angularVelocityYDps: Float,
    val angularVelocityZDps: Float,
    val receivedAtEpochMillis: Long,
)

data class BandTelemetry(
    val heartRate: HeartRateReading? = null,
    val motion: MotionSample? = null,
    val batteryPercent: Int? = null,
    val batteryCharging: Boolean = false,
    val lastSyncEpochMillis: Long? = null,
    val deviceTimeSynchronized: Boolean = false,
    val sensorFault: Boolean = false,
    val fallDetectionEnabled: Boolean? = null,
    val protocolVersion: Int? = null,
)
