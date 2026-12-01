package com.safeband.domain.repository

import com.safeband.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun current(): UserSettings
    suspend fun setUserName(name: String)
    suspend fun setHeartRateThresholds(minimum: Int, maximum: Int)
    suspend fun setFallConfirmationSeconds(seconds: Int)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    suspend fun setSmsAlertsEnabled(enabled: Boolean)
    suspend fun pairDevice(address: String, name: String?)
    suspend fun unpairDevice()
}
