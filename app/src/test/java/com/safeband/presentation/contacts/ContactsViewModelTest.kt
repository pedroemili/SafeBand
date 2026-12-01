package com.safeband.presentation.contacts

import com.safeband.domain.model.EmergencyContact
import com.safeband.domain.repository.ContactRepository
import com.safeband.presentation.PresentationDispatcherRule
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ContactsViewModelTest {
    @get:Rule
    val dispatcherRule = PresentationDispatcherRule()

    @Test
    fun `blank name is rejected`() = runTest(dispatcherRule.dispatcher) {
        val repository = FakeContactRepository()
        val viewModel = ContactsViewModel(repository)
        backgroundScope.launch { viewModel.uiState.collect() }

        assertFalse(viewModel.saveContact(validContact().copy(name = "  ")))
        advanceUntilIdle()

        assertEquals(ContactError.NAME_REQUIRED, viewModel.uiState.value.error)
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun `phone with fewer than seven digits is rejected`() = runTest(dispatcherRule.dispatcher) {
        val repository = FakeContactRepository()
        val viewModel = ContactsViewModel(repository)
        backgroundScope.launch { viewModel.uiState.collect() }

        assertFalse(viewModel.saveContact(validContact().copy(phoneNumber = "12-34-56")))
        advanceUntilIdle()

        assertEquals(ContactError.PHONE_INVALID, viewModel.uiState.value.error)
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun `blank relationship is rejected`() = runTest(dispatcherRule.dispatcher) {
        val repository = FakeContactRepository()
        val viewModel = ContactsViewModel(repository)
        backgroundScope.launch { viewModel.uiState.collect() }

        assertFalse(viewModel.saveContact(validContact().copy(relationship = " ")))
        advanceUntilIdle()

        assertEquals(ContactError.RELATIONSHIP_REQUIRED, viewModel.uiState.value.error)
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun `valid contact is trimmed and saved with its original id`() =
        runTest(dispatcherRule.dispatcher) {
            val repository = FakeContactRepository()
            val viewModel = ContactsViewModel(repository)
            backgroundScope.launch { viewModel.uiState.collect() }
            val contact = validContact().copy(
                name = "  Contact name  ",
                phoneNumber = "  12 34-567  ",
                relationship = "  Family  ",
            )

            assertTrue(viewModel.saveContact(contact))
            advanceUntilIdle()

            assertEquals(
                contact.copy(
                    name = "Contact name",
                    phoneNumber = "12 34-567",
                    relationship = "Family",
                ),
                repository.saved.single(),
            )
        }

    @Test
    fun `save and delete failures are exposed`() = runTest(dispatcherRule.dispatcher) {
        val repository = FakeContactRepository()
        val viewModel = ContactsViewModel(repository)
        backgroundScope.launch { viewModel.uiState.collect() }

        repository.saveFailure = IOException("save failed")
        assertTrue(viewModel.saveContact(validContact()))
        advanceUntilIdle()
        assertEquals(ContactError.SAVE_FAILED, viewModel.uiState.value.error)

        repository.deleteFailure = IOException("delete failed")
        viewModel.deleteContact("contact-id")
        advanceUntilIdle()
        assertEquals(ContactError.DELETE_FAILED, viewModel.uiState.value.error)
    }

    @Test
    fun `delete delegates to the repository`() = runTest(dispatcherRule.dispatcher) {
        val repository = FakeContactRepository()
        val viewModel = ContactsViewModel(repository)

        viewModel.deleteContact("contact-id")
        advanceUntilIdle()

        assertEquals(listOf("contact-id"), repository.deleted)
    }

    private fun validContact() = EmergencyContact(
        id = "contact-id",
        name = "Contact",
        phoneNumber = "1234567",
        relationship = "Family",
        isPrimary = true,
    )

    private class FakeContactRepository : ContactRepository {
        private val source = MutableStateFlow<List<EmergencyContact>>(emptyList())
        val saved = mutableListOf<EmergencyContact>()
        val deleted = mutableListOf<String>()
        var saveFailure: IOException? = null
        var deleteFailure: IOException? = null

        override fun observeContacts(): Flow<List<EmergencyContact>> = source

        override suspend fun contacts(): List<EmergencyContact> = source.value

        override suspend fun save(contact: EmergencyContact) {
            saveFailure?.let { throw it }
            saved += contact
            source.value = source.value.filterNot { it.id == contact.id } + contact
        }

        override suspend fun delete(id: String) {
            deleteFailure?.let { throw it }
            deleted += id
            source.value = source.value.filterNot { it.id == id }
        }
    }
}
