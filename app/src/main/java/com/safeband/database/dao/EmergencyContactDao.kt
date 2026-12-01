package com.safeband.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.safeband.database.entity.EmergencyContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EmergencyContactDao {
    @Query("SELECT * FROM emergency_contacts ORDER BY isPrimary DESC, createdAtEpochMillis ASC")
    fun observeAll(): Flow<List<EmergencyContactEntity>>

    @Query("SELECT * FROM emergency_contacts ORDER BY isPrimary DESC, createdAtEpochMillis ASC")
    suspend fun all(): List<EmergencyContactEntity>

    @Query("UPDATE emergency_contacts SET isPrimary = 0")
    suspend fun clearPrimary()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(contact: EmergencyContactEntity)

    @Query("DELETE FROM emergency_contacts WHERE id = :id")
    suspend fun delete(id: String)

    @Transaction
    suspend fun save(contact: EmergencyContactEntity) {
        if (contact.isPrimary) clearPrimary()
        upsert(contact)
    }
}
