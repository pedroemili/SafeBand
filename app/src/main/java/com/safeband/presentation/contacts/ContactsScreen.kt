package com.safeband.presentation.contacts

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safeband.R
import com.safeband.domain.model.EmergencyContact

@Composable
fun ContactsRoute(
    modifier: Modifier = Modifier,
    viewModel: ContactsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ContactsScreen(
        state = state,
        onSaveContact = viewModel::saveContact,
        onDeleteContact = viewModel::deleteContact,
        onClearError = viewModel::clearError,
        modifier = modifier,
    )
}

@Composable
fun ContactsScreen(
    state: ContactsUiState,
    onSaveContact: (EmergencyContact) -> Boolean,
    onDeleteContact: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editor by remember { mutableStateOf<ContactEditor?>(null) }
    var contactPendingDeletion by remember { mutableStateOf<EmergencyContact?>(null) }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    onClearError()
                    editor = ContactEditor()
                },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                    )
                },
                text = { Text(text = stringResource(R.string.contacts_add)) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .fillMaxHeight(),
            ) {
                Text(
                    text = stringResource(R.string.contacts_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                        .semantics { heading() },
                )
                state.error?.let { error ->
                    ContactErrorBanner(
                        error = error,
                        onDismiss = onClearError,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(modifier = Modifier.size(12.dp))
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 8.dp,
                        end = 16.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        state.isLoading -> item(key = "contacts_loading") {
                            ContactsLoading()
                        }

                        state.contacts.isEmpty() -> item(key = "contacts_empty") {
                            ContactsEmpty()
                        }

                        else -> items(
                            items = state.contacts,
                            key = EmergencyContact::id,
                            contentType = { "emergency_contact" },
                        ) { contact ->
                            ContactItem(
                                contact = contact,
                                onEdit = {
                                    onClearError()
                                    editor = ContactEditor(contact)
                                },
                                onDelete = {
                                    onClearError()
                                    contactPendingDeletion = contact
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    editor?.let { currentEditor ->
        ContactEditorDialog(
            editor = currentEditor,
            error = state.error,
            onEditorChange = { updatedEditor ->
                editor = updatedEditor
                if (state.error != null) onClearError()
            },
            onDismiss = {
                editor = null
                onClearError()
            },
            onConfirm = {
                if (onSaveContact(currentEditor.toContact())) {
                    editor = null
                }
            },
        )
    }

    contactPendingDeletion?.let { contact ->
        AlertDialog(
            onDismissRequest = { contactPendingDeletion = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                )
            },
            title = { Text(text = stringResource(R.string.contacts_delete_title)) },
            text = {
                Text(
                    text = stringResource(R.string.contacts_delete_message, contact.name),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteContact(contact.id)
                        contactPendingDeletion = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(text = stringResource(R.string.contacts_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { contactPendingDeletion = null }) {
                    Text(text = stringResource(R.string.contacts_cancel))
                }
            },
        )
    }
}

@Composable
private fun ContactsLoading() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(text = stringResource(R.string.contacts_loading))
    }
}

@Composable
private fun ContactsEmpty() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Group,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.contacts_empty_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.contacts_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ContactErrorBanner(
    error: ContactError,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
            )
            Text(
                text = stringResource(error.messageRes()),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.contacts_dismiss_error))
            }
        }
    }
}

@Composable
private fun ContactItem(
    contact: EmergencyContact,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val editDescription = stringResource(R.string.contacts_edit_named, contact.name)
    val deleteDescription = stringResource(R.string.contacts_delete_named, contact.name)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleLarge,
            )
            if (contact.isPrimary) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.contacts_primary),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Text(
                text = contact.relationship,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = contact.phoneNumber,
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = editDescription },
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.contacts_edit))
                }
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = deleteDescription },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.contacts_delete))
                }
            }
        }
    }
}

@Composable
private fun ContactEditorDialog(
    editor: ContactEditor,
    error: ContactError?,
    onEditorChange: (ContactEditor) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (editor.id.isBlank()) R.string.contacts_add_title else R.string.contacts_edit_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = editor.name,
                    onValueChange = { onEditorChange(editor.copy(name = it)) },
                    label = { Text(text = stringResource(R.string.contacts_name)) },
                    isError = error == ContactError.NAME_REQUIRED,
                    supportingText = if (error == ContactError.NAME_REQUIRED) {
                        { Text(text = stringResource(R.string.contacts_error_name_required)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = editor.phoneNumber,
                    onValueChange = { onEditorChange(editor.copy(phoneNumber = it)) },
                    label = { Text(text = stringResource(R.string.contacts_phone)) },
                    isError = error == ContactError.PHONE_INVALID,
                    supportingText = {
                        Text(
                            text = stringResource(
                                if (error == ContactError.PHONE_INVALID) {
                                    R.string.contacts_error_phone_invalid
                                } else {
                                    R.string.contacts_phone_support
                                },
                            ),
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = editor.relationship,
                    onValueChange = { onEditorChange(editor.copy(relationship = it)) },
                    label = { Text(text = stringResource(R.string.contacts_relationship)) },
                    isError = error == ContactError.RELATIONSHIP_REQUIRED,
                    supportingText = if (error == ContactError.RELATIONSHIP_REQUIRED) {
                        { Text(text = stringResource(R.string.contacts_error_relationship_required)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .toggleable(
                            value = editor.isPrimary,
                            role = Role.Switch,
                            onValueChange = { isPrimary ->
                                onEditorChange(editor.copy(isPrimary = isPrimary))
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.contacts_primary_switch),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = editor.isPrimary,
                        onCheckedChange = null,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.contacts_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.contacts_cancel))
            }
        },
    )
}

private data class ContactEditor(
    val id: String = "",
    val name: String = "",
    val phoneNumber: String = "",
    val relationship: String = "",
    val isPrimary: Boolean = false,
) {
    constructor(contact: EmergencyContact) : this(
        id = contact.id,
        name = contact.name,
        phoneNumber = contact.phoneNumber,
        relationship = contact.relationship,
        isPrimary = contact.isPrimary,
    )

    fun toContact(): EmergencyContact = EmergencyContact(
        id = id,
        name = name,
        phoneNumber = phoneNumber,
        relationship = relationship,
        isPrimary = isPrimary,
    )
}

@StringRes
private fun ContactError.messageRes(): Int = when (this) {
    ContactError.NAME_REQUIRED -> R.string.contacts_error_name_required
    ContactError.PHONE_INVALID -> R.string.contacts_error_phone_invalid
    ContactError.RELATIONSHIP_REQUIRED -> R.string.contacts_error_relationship_required
    ContactError.SAVE_FAILED -> R.string.contacts_error_save
    ContactError.DELETE_FAILED -> R.string.contacts_error_delete
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun ContactsScreenPreview() {
    MaterialTheme {
        ContactsScreen(
            state = ContactsUiState(
                contacts = listOf(
                    EmergencyContact(
                        id = "preview-ana",
                        name = stringResource(R.string.contacts_preview_name_ana),
                        phoneNumber = "+34 600 123 456",
                        relationship = stringResource(R.string.contacts_preview_relationship_ana),
                        isPrimary = true,
                    ),
                    EmergencyContact(
                        id = "preview-luis",
                        name = stringResource(R.string.contacts_preview_name_luis),
                        phoneNumber = "+34 611 222 333",
                        relationship = stringResource(R.string.contacts_preview_relationship_luis),
                    ),
                ),
                isLoading = false,
            ),
            onSaveContact = { true },
            onDeleteContact = {},
            onClearError = {},
        )
    }
}
