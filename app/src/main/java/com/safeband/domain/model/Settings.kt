package com.safeband.domain.model

data class UserSettings(
    val userName: String = "",
    val minimumHeartRate: Int = 50,
    val maximumHeartRate: Int = 120,
    val fallConfirmationSeconds: Int = 30,
    val notificationsEnabled: Boolean = true,
    val smsAlertsEnabled: Boolean = false,
    val pairedDeviceAddress: String? = null,
    val pairedDeviceName: String? = null,
) {
    init {
        require(minimumHeartRate in 30..220)
        require(maximumHeartRate in 30..220)
        require(minimumHeartRate < maximumHeartRate)
        require(fallConfirmationSeconds in 10..120)
    }
}
