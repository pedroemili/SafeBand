package com.safeband.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.safeband.database.dao.EmergencyContactDao
import com.safeband.database.dao.FallEventDao
import com.safeband.database.dao.HeartRateDao
import com.safeband.database.dao.HistoryEventDao
import com.safeband.database.entity.EmergencyContactEntity
import com.safeband.database.entity.FallEventEntity
import com.safeband.database.entity.HeartRateMeasurementEntity
import com.safeband.database.entity.HistoryEventEntity

@Database(
    entities = [
        HeartRateMeasurementEntity::class,
        FallEventEntity::class,
        HistoryEventEntity::class,
        EmergencyContactEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class SafeBandDatabase : RoomDatabase() {
    abstract fun heartRateDao(): HeartRateDao
    abstract fun fallEventDao(): FallEventDao
    abstract fun historyEventDao(): HistoryEventDao
    abstract fun emergencyContactDao(): EmergencyContactDao
}
