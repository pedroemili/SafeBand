package com.safeband.domain.model

data class EmergencyContact(
    val id: String = "",
    val name: String,
    val phoneNumber: String,
    val relationship: String,
    val isPrimary: Boolean = false,
)

data class EmergencyAlert(
    val id: String,
    val userName: String,
    val type: String,
    val occurredAtEpochMillis: Long,
    val bandStatus: String,
    val lastBatteryPercent: Int?,
)

enum class DeliveryStatus {
    SENT_TO_NETWORK,
    DELIVERED,
    FAILED,
    NOT_SENT,
    CONFIRMATION_PENDING,
}

data class ContactDeliveryResult(
    val contactId: String,
    val status: DeliveryStatus,
    val detail: String,
)

data class AlertDispatchSummary(
    val alertId: String,
    val results: List<ContactDeliveryResult>,
) {
    val anySent: Boolean get() = results.any {
        it.status == DeliveryStatus.SENT_TO_NETWORK || it.status == DeliveryStatus.DELIVERED
    }
}
