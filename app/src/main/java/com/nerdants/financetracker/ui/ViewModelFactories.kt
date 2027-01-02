// app/src/main/java/com/nerdants/financetracker/ui/ViewModelFactories.kt   (NEW)
package com.nerdants.financetracker.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nerdants.financetracker.AppContainer
import com.nerdants.financetracker.data.model.DebtUi
import com.nerdants.financetracker.ui.contacts.ContactsViewModel
import com.nerdants.financetracker.ui.contacts.toContactDebt
import com.nerdants.financetracker.ui.habits.HabitsViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

fun habitsViewModelFactory(c: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        HabitsViewModel(
            observeDashboard = c.observeDashboard,
            saveHabit = c.saveHabit,
            deleteHabit = c.deleteHabit,
            toggleCompletion = c.toggleCompletion,
            importLegacy = c.importLegacyHabits,
            legacyImported = c::legacyHabitsImported,
            markLegacyImported = c::markLegacyHabitsImported,
            moveToCloud = c::moveHabitsToCloud
        )
    }
}

/** [debtItems] is MainViewModel.debtItems: debts stay in Firestore and are joined to Room contacts here. */
fun contactsViewModelFactory(c: AppContainer, debtItems: Flow<List<DebtUi>>): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        ContactsViewModel(
            observeSummaries = c.observeContactSummaries,
            debts = debtItems.map { list -> list.map { it.toContactDebt() } },
            saveContact = c.saveContact,
            deleteContact = c.deleteContact,
            syncDevice = c.syncDeviceContacts,
            detach = c.detachFromDevice,
            linkLegacy = c.linkLegacyDebts,
            device = c.deviceContacts
        )
    }
}
