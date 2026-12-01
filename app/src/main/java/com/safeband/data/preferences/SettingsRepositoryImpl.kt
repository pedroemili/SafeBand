package com.safeband.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.safeband.domain.model.UserSettings
import com.safeband.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {
    override val settings: Flow<UserSettings> = dataStore.data.map(::toSettings)

    override suspend fun current(): UserSettings = settings.first()

    override suspend fun setUserName(name: String) {
        dataStore.edit { it[Keys.USER_NAME] = name.trim().take(80) }
    }

    override suspend fun setHeartRateThresholds(minimum: Int, maximum: Int) {
        require(minimum in 30..220 && maximum in 30..220 && minimum < maximum)
        dataStore.edit {
            it[Keys.MIN_HR] = minimum
            it[Keys.MAX_HR] = maximum
        }
    }

    override suspend fun setFallConfirmationSeconds(seconds: Int) {
        require(seconds in 10..120)
        dataStore.edit { it[Keys.FALL_TIMEOUT] = seconds }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    override suspend fun setSmsAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SMS_ALERTS] = enabled }
    }

    override suspend fun pairDevice(address: String, name: String?) {
        require(address.isNotBlank())
        dataStore.edit {
            it[Keys.PAIRED_ADDRESS] = address
            it[Keys.PAIRED_NAME] = name ?: "SafeBand"
        }
    }

    override suspend fun unpairDevice() {
        dataStore.edit {
            it.remove(Keys.PAIRED_ADDRESS)
            it.remove(Keys.PAIRED_NAME)
        }
    }

    private fun toSettings(preferences: Preferences): UserSettings {
        val storedMinimum = preferences[Keys.MIN_HR] ?: 50
        val storedMaximum = preferences[Keys.MAX_HR] ?: 120
        val validThresholds = storedMinimum in 30..220 && storedMaximum in 30..220 &&
            storedMinimum < storedMaximum
        return UserSettings(
            userName = preferences[Keys.USER_NAME].orEmpty(),
            minimumHeartRate = if (validThresholds) storedMinimum else 50,
            maximumHeartRate = if (validThresholds) storedMaximum else 120,
            fallConfirmationSeconds = preferences[Keys.FALL_TIMEOUT] ?: 30,
            notificationsEnabled = preferences[Keys.NOTIFICATIONS] ?: true,
            smsAlertsEnabled = preferences[Keys.SMS_ALERTS] ?: false,
            pairedDeviceAddress = preferences[Keys.PAIRED_ADDRESS],
            pairedDeviceName = preferences[Keys.PAIRED_NAME],
        )
    }

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val MIN_HR = intPreferencesKey("minimum_heart_rate")
        val MAX_HR = intPreferencesKey("maximum_heart_rate")
        val FALL_TIMEOUT = intPreferencesKey("fall_confirmation_seconds")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val SMS_ALERTS = booleanPreferencesKey("sms_alerts_enabled")
        val PAIRED_ADDRESS = stringPreferencesKey("paired_address")
        val PAIRED_NAME = stringPreferencesKey("paired_name")
    }
}
