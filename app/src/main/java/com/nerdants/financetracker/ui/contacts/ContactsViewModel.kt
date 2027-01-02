// app/src/main/java/com/nerdants/financetracker/ui/contacts/ContactsViewModel.kt   (NEW)
package com.nerdants.financetracker.ui.contacts

import com.nerdants.financetracker.util.plural
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nerdants.financetracker.domain.contacts.phoneKey
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.ContactDebt
import com.nerdants.financetracker.domain.model.ContactSummary
import com.nerdants.financetracker.domain.model.DeviceContact
import com.nerdants.financetracker.domain.repository.DeviceContactsSource
import com.nerdants.financetracker.domain.usecase.ContactDraft
import com.nerdants.financetracker.domain.usecase.DeleteContactUseCase
import com.nerdants.financetracker.domain.usecase.DetachFromDeviceUseCase
import com.nerdants.financetracker.domain.usecase.LinkLegacyDebtsUseCase
import com.nerdants.financetracker.domain.usecase.ObserveContactSummariesUseCase
import com.nerdants.financetracker.domain.usecase.SaveContactUseCase
import com.nerdants.financetracker.domain.usecase.SyncDeviceContactsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ContactsUiState {
    data object Loading : ContactsUiState
    data class Content(
        val items: List<ContactSummary>,        // filtered by the search box
        val allContacts: List<Contact>,         // unfiltered, for pickers
        val summaries: List<ContactSummary>,    // unfiltered, for the detail screen
        val legacyDebtCount: Int,               // debts that still have no contact
        val missingOnDevice: Int,
        val query: String
    ) : ContactsUiState
    data class Error(val message: String) : ContactsUiState
}

class ContactsViewModel(
    observeSummaries: ObserveContactSummariesUseCase,
    debts: Flow<List<ContactDebt>>,
    private val saveContact: SaveContactUseCase,
    private val deleteContact: DeleteContactUseCase,
    private val syncDevice: SyncDeviceContactsUseCase,
    private val detach: DetachFromDeviceUseCase,
    private val linkLegacy: LinkLegacyDebtsUseCase,
    private val device: DeviceContactsSource
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val retryTick = MutableStateFlow(0)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ContactsUiState> = retryTick
        .flatMapLatest {
            combine(observeSummaries(debts), debts, query) { summaries, allDebts, q ->
                ContactsUiState.Content(
                    items = summaries.filter { matches(it.contact, q) },
                    allContacts = summaries.map { it.contact }.sortedBy { it.name.lowercase() },
                    summaries = summaries,
                    legacyDebtCount = allDebts.count { it.contactId.isBlank() },
                    missingOnDevice = summaries.count { it.contact.deviceMissing },
                    query = q
                )
            }
                .map<ContactsUiState.Content, ContactsUiState> { it }
                .onStart { emit(ContactsUiState.Loading) }
                .catch { emit(ContactsUiState.Error(it.message ?: "Could not load contacts")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactsUiState.Loading)

    fun onQueryChange(q: String) { query.value = q }
    fun retry() { retryTick.value += 1 }

    private fun matches(c: Contact, q: String): Boolean {
        val t = q.trim()
        if (t.isEmpty()) return true
        val digits = t.filter { it.isDigit() }
        return c.name.contains(t, ignoreCase = true) ||
            (digits.length >= 3 && phoneKey(c.phone).contains(digits)) ||
            (c.email?.contains(t, ignoreCase = true) == true)
    }

    fun save(draft: ContactDraft, onResult: (SaveContactUseCase.Result) -> Unit) = launchSafely {
        val result = saveContact(draft)
        if (result is SaveContactUseCase.Result.Saved) _messages.tryEmit("Contact saved")
        onResult(result)
    }

    fun delete(id: String, onDone: () -> Unit = {}) = launchSafely {
        deleteContact(id)
        _messages.tryEmit("Contact deleted. Its debts were kept.")
        onDone()
    }

    fun keepAsManual(id: String) = launchSafely { detach(id); _messages.tryEmit("Kept as a manual contact") }

    /** Checks linked phone contacts (needs READ_CONTACTS; does nothing without it). */
    fun syncWithDevice() = launchSafely { syncDevice() }

    fun organiseExistingDebts() = launchSafely {
        val r = linkLegacy()
        _messages.tryEmit(
            if (r.debtsLinked == 0) "Nothing to organise"
            else "Linked ${plural(r.debtsLinked, "debt")} to ${plural(r.contactsCreated, "new person", "new people")}"
        )
    }

    fun hasContactsPermission() = device.hasPermission()
    suspend fun searchDevice(query: String): List<DeviceContact> = device.search(query)
    suspend fun loadDevice(contactId: Long): DeviceContact? = device.load(contactId)

    private fun launchSafely(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _messages.tryEmit(e.message ?: "Something went wrong")
        }
    }
}
