package com.safeband.domain.usecase

object FallConfirmationPolicy {
    fun deadline(receivedAtEpochMillis: Long, timeoutSeconds: Int): Long {
        require(timeoutSeconds in 10..120)
        return receivedAtEpochMillis + timeoutSeconds * 1_000L
    }

    fun isOverdue(deadlineEpochMillis: Long, nowEpochMillis: Long): Boolean =
        nowEpochMillis >= deadlineEpochMillis
}
