package com.safeband.domain.repository

import com.safeband.domain.model.EmergencyContact
import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    fun observeContacts(): Flow<List<EmergencyContact>>
    suspend fun contacts(): List<EmergencyContact>
    suspend fun save(contact: EmergencyContact)
    suspend fun delete(id: String)
}
