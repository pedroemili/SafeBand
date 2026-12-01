package com.safeband.domain.model

data class HeartRateMeasurement(
    val id: Long = 0,
    val deviceAddress: String,
    val bpm: Int,
    val quality: SignalQuality,
    val sequence: Int,
    val measuredAtEpochMillis: Long,
    val receivedAtEpochMillis: Long,
    val pendingSync: Boolean = true,
)

data class HeartRateSummary(
    val minimumBpm: Int? = null,
    val maximumBpm: Int? = null,
    val count: Long = 0,
)
