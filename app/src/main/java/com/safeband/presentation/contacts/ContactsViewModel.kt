package com.safeband.presentation.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeband.domain.model.EmergencyContact
import com.safeband.domain.repository.ContactRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ContactError {
    NAME_REQUIRED,
    PHONE_INVALID,
    RELATIONSHIP_REQUIRED,
    SAVE_FAILED,
    DELETE_FAILED,
}

data class ContactsUiState(
    val contacts: List<EmergencyContact> = emptyList(),
    val isLoading: Boolean = true,
    val error: ContactError? = null,
)

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val repository: ContactRepository,
) : ViewModel() {

    private val operationError = MutableStateFlow<ContactError?>(null)

    val uiState: StateFlow<ContactsUiState> = combine(
        repository.observeContacts(),
        operationError,
    ) { contacts, error ->
        ContactsUiState(
            contacts = contacts,
            isLoading = false,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = ContactsUiState(),
    )

    /**
     * Returns false when the form is invalid. A valid contact is handed to the repository
     * asynchronously; the repository assigns an id when [EmergencyContact.id] is blank.
     */
    fun saveContact(contact: EmergencyContact): Boolean {
        val validationError = when {
            contact.name.isBlank() -> ContactError.NAME_REQUIRED
            contact.phoneNumber.count { it.isDigit() } < MIN_PHONE_DIGITS -> ContactError.PHONE_INVALID
            contact.relationship.isBlank() -> ContactError.RELATIONSHIP_REQUIRED
            else -> null
        }
        if (validationError != null) {
            operationError.value = validationError
            return false
        }

        operationError.value = null
        val sanitizedContact = contact.copy(
            name = contact.name.trim(),
            phoneNumber = contact.phoneNumber.trim(),
            relationship = contact.relationship.trim(),
        )
        viewModelScope.launch {
            runContactOperation(ContactError.SAVE_FAILED) {
                repository.save(sanitizedContact)
            }
        }
        return true
    }

    fun deleteContact(id: String) {
        operationError.value = null
        viewModelScope.launch {
            runContactOperation(ContactError.DELETE_FAILED) {
                repository.delete(id)
            }
        }
    }

    fun clearError() {
        operationError.value = null
    }

    private suspend fun runContactOperation(
        failure: ContactError,
        operation: suspend () -> Unit,
    ) {
        try {
            operation()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            operationError.value = failure
        }
    }

    private companion object {
        const val MIN_PHONE_DIGITS = 7
    }
}
