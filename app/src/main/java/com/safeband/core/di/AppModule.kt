package com.safeband.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.safeband.core.time.SafeBandClock
import com.safeband.core.time.SystemSafeBandClock
import com.safeband.database.SafeBandDatabase
import com.safeband.database.dao.EmergencyContactDao
import com.safeband.database.dao.FallEventDao
import com.safeband.database.dao.HeartRateDao
import com.safeband.database.dao.HistoryEventDao
import com.safeband.bluetooth.AndroidBandRepository
import com.safeband.data.preferences.SettingsRepositoryImpl
import com.safeband.data.repository.ContactRepositoryImpl
import com.safeband.data.repository.ConnectivityRepositoryImpl
import com.safeband.data.repository.FallRepositoryImpl
import com.safeband.data.repository.HealthRepositoryImpl
import com.safeband.data.repository.HistoryRepositoryImpl
import com.safeband.data.sms.SmsEmergencyAlertSender
import com.safeband.domain.repository.BandRepository
import com.safeband.domain.repository.ConnectivityRepository
import com.safeband.domain.repository.ContactRepository
import com.safeband.domain.repository.EmergencyAlertSender
import com.safeband.domain.repository.FallRepository
import com.safeband.domain.repository.HealthRepository
import com.safeband.domain.repository.HistoryRepository
import com.safeband.domain.repository.SettingsRepository
import com.safeband.domain.service.FallAlertNotifier
import com.safeband.domain.service.HealthAlertNotifier
import com.safeband.notifications.SafeBandNotifier
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

private val Context.safeBandDataStore: DataStore<Preferences> by preferencesDataStore(name = "safeband_settings")

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.safeBandDataStore

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SafeBandDatabase =
        androidx.room.Room.databaseBuilder(context, SafeBandDatabase::class.java, "safeband.db").build()

    @Provides fun provideHeartRateDao(database: SafeBandDatabase): HeartRateDao = database.heartRateDao()
    @Provides fun provideFallEventDao(database: SafeBandDatabase): FallEventDao = database.fallEventDao()
    @Provides fun provideHistoryEventDao(database: SafeBandDatabase): HistoryEventDao = database.historyEventDao()
    @Provides fun provideContactDao(database: SafeBandDatabase): EmergencyContactDao = database.emergencyContactDao()

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides @IoDispatcher fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
    @Provides @DefaultDispatcher fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun bindBand(repository: AndroidBandRepository): BandRepository
    @Binds @Singleton abstract fun bindClock(clock: SystemSafeBandClock): SafeBandClock
    @Binds @Singleton abstract fun bindSettings(repository: SettingsRepositoryImpl): SettingsRepository
    @Binds @Singleton abstract fun bindHealth(repository: HealthRepositoryImpl): HealthRepository
    @Binds @Singleton abstract fun bindFalls(repository: FallRepositoryImpl): FallRepository
    @Binds @Singleton abstract fun bindContacts(repository: ContactRepositoryImpl): ContactRepository
    @Binds @Singleton abstract fun bindHistory(repository: HistoryRepositoryImpl): HistoryRepository
    @Binds @Singleton abstract fun bindConnectivity(repository: ConnectivityRepositoryImpl): ConnectivityRepository
    @Binds @Singleton abstract fun bindAlertSender(sender: SmsEmergencyAlertSender): EmergencyAlertSender
    @Binds @Singleton abstract fun bindFallNotifier(notifier: SafeBandNotifier): FallAlertNotifier
    @Binds @Singleton abstract fun bindHealthNotifier(notifier: SafeBandNotifier): HealthAlertNotifier
}
