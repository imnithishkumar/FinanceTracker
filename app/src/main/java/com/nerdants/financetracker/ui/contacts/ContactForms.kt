// app/src/main/java/com/nerdants/financetracker/ui/contacts/ContactForms.kt   (NEW)
package com.nerdants.financetracker.ui.contacts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.domain.contacts.ContactErrors
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.DeviceContact
import com.nerdants.financetracker.domain.usecase.ContactDraft
import com.nerdants.financetracker.domain.usecase.SaveContactUseCase
import com.nerdants.financetracker.ui.design.AppAlertDialog
import com.nerdants.financetracker.ui.design.AppOutlinedButton
import com.nerdants.financetracker.ui.design.AppTextField
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Searchable list of the phone's contacts. Only shown after READ_CONTACTS was granted. */
@Composable
fun DeviceContactPickerDialog(vm: ContactsViewModel, onPick: (DeviceContact) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<DeviceContact>?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(query) {
        results = null
        delay(250)                                  // wait for the user to stop typing
        results = vm.searchDevice(query)
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose from your contacts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Search by name or number") }, modifier = Modifier.fillMaxWidth()
                )
                val list = results
                when {
                    list == null -> CircularProgressIndicator(Modifier.padding(16.dp))
                    list.isEmpty() -> Text("No contacts found. You can close this and type the details instead.")
                    else -> list.forEach { c ->
                        Column(
                            Modifier.fillMaxWidth().clickable {
                                scope.launch { onPick(vm.loadDevice(c.contactId) ?: c) }     // load() adds the email
                            }.padding(vertical = 8.dp)
                        ) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge)
                            Text(c.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/**
 * Create or edit a contact. Importing from the phone is optional: when permission is refused the
 * user simply keeps typing. [onSaved] receives the stored contact (also when the user chooses an
 * existing duplicate), so callers such as the debt form can select it right away.
 */
@Composable
fun ContactFormDialog(
    vm: ContactsViewModel,
    initial: Contact?,
    onDismiss: () -> Unit,
    onSaved: (Contact) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var deviceId by remember { mutableStateOf(initial?.deviceContactId) }
    var lookupKey by remember { mutableStateOf(initial?.deviceLookupKey) }
    var errors by remember { mutableStateOf(ContactErrors()) }
    var duplicate by remember { mutableStateOf<Contact?>(null) }
    var startFlow by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }

    ContactsPermissionFlow(active = startFlow) { granted ->
        startFlow = false
        if (granted) showPicker = true else hint = "Contacts access was not granted. Type the details below instead."
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New contact" else "Edit contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppOutlinedButton(onClick = { hint = null; startFlow = true }) { Text("Import from phone contacts") }
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                AppTextField(
                    value = name, onValueChange = { if (it.length <= 40) name = it; errors = errors.copy(name = null) },
                    singleLine = true, label = { Text("Name") }, isError = errors.name != null,
                    supportingText = { errors.name?.let { Text(it) } }, modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = phone, onValueChange = { if (it.length <= 20) phone = it; errors = errors.copy(phone = null); duplicate = null },
                    singleLine = true, label = { Text("Phone (optional)") }, isError = errors.phone != null,
                    supportingText = { errors.phone?.let { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = email, onValueChange = { if (it.length <= 60) email = it; errors = errors.copy(email = null) },
                    singleLine = true, label = { Text("Email (optional)") }, isError = errors.email != null,
                    supportingText = { errors.email?.let { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
                )
                duplicate?.let { d ->
                    Text("${d.name} already uses this number.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { onSaved(d) }) { Text("Use ${d.name}") }
                }
                if (lookupKey != null) {
                    Text("Linked to a phone contact.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { deviceId = null; lookupKey = null }) { Text("Unlink from phone contact") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.save(ContactDraft(initial?.id, name, phone, email, deviceId, lookupKey)) { result ->
                    when (result) {
                        is SaveContactUseCase.Result.Saved -> onSaved(result.contact)
                        is SaveContactUseCase.Result.Invalid -> errors = result.errors
                        is SaveContactUseCase.Result.Duplicate -> duplicate = result.existing
                    }
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showPicker) {
        DeviceContactPickerDialog(
            vm = vm,
            onPick = { c ->
                name = c.name.take(40); phone = c.phone; email = c.email.orEmpty()
                deviceId = c.contactId; lookupKey = c.lookupKey.ifBlank { null }
                errors = ContactErrors(); duplicate = null; showPicker = false
            },
            onDismiss = { showPicker = false }
        )
    }
}
