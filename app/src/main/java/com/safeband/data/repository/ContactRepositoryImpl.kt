package com.safeband.data.repository

import com.safeband.core.time.SafeBandClock
import com.safeband.database.dao.EmergencyContactDao
import com.safeband.database.entity.EmergencyContactEntity
import com.safeband.domain.model.EmergencyContact
import com.safeband.domain.repository.ContactRepository
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ContactRepositoryImpl @Inject constructor(
    private val dao: EmergencyContactDao,
    private val clock: SafeBandClock,
) : ContactRepository {
    override fun observeContacts(): Flow<List<EmergencyContact>> =
        dao.observeAll().map { contacts -> contacts.map(EmergencyContactEntity::toDomain) }

    override suspend fun contacts(): List<EmergencyContact> = dao.all().map(EmergencyContactEntity::toDomain)

    override suspend fun save(contact: EmergencyContact) {
        dao.save(
            EmergencyContactEntity(
                id = contact.id.ifBlank { UUID.randomUUID().toString() },
                name = contact.name.trim(),
                phoneNumber = contact.phoneNumber.filter { it.isDigit() || it == '+' },
                relationship = contact.relationship.trim(),
                isPrimary = contact.isPrimary,
                createdAtEpochMillis = clock.nowEpochMillis(),
            ),
        )
    }

    override suspend fun delete(id: String) = dao.delete(id)
}

internal fun EmergencyContactEntity.toDomain() = EmergencyContact(
    id = id,
    name = name,
    phoneNumber = phoneNumber,
    relationship = relationship,
    isPrimary = isPrimary,
)
