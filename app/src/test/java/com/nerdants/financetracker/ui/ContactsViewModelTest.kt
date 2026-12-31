// app/src/test/java/com/nerdants/financetracker/ui/ContactsViewModelTest.kt   (NEW)
package com.nerdants.financetracker.ui

import com.nerdants.financetracker.domain.model.ContactDebt
import com.nerdants.financetracker.domain.model.ContactSource
import com.nerdants.financetracker.domain.model.DeviceContact
import com.nerdants.financetracker.domain.model.Direction
import com.nerdants.financetracker.domain.repository.LegacyDebt
import com.nerdants.financetracker.domain.usecase.ContactDraft
import com.nerdants.financetracker.domain.usecase.DeleteContactUseCase
import com.nerdants.financetracker.domain.usecase.DetachFromDeviceUseCase
import com.nerdants.financetracker.domain.usecase.LinkLegacyDebtsUseCase
import com.nerdants.financetracker.domain.usecase.ObserveContactSummariesUseCase
import com.nerdants.financetracker.domain.usecase.SaveContactUseCase
import com.nerdants.financetracker.domain.usecase.SyncDeviceContactsUseCase
import com.nerdants.financetracker.testutil.FakeContactRepository
import com.nerdants.financetracker.testutil.FakeDebtLinks
import com.nerdants.financetracker.testutil.FakeDeviceContacts
import com.nerdants.financetracker.testutil.MainDispatcherRule
import com.nerdants.financetracker.testutil.TODAY
import com.nerdants.financetracker.testutil.testContact
import com.nerdants.financetracker.ui.contacts.ContactsUiState
import com.nerdants.financetracker.ui.contacts.ContactsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ContactsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repo = FakeContactRepository()
    private val links = FakeDebtLinks()
    private val device = FakeDeviceContacts()
    private val debts = MutableStateFlow<List<ContactDebt>>(emptyList())
    private var ids = 0

    private fun newVm() = ContactsViewModel(
        observeSummaries = ObserveContactSummariesUseCase(repo),
        debts = debts,
        saveContact = SaveContactUseCase(repo, now = { 1L }, newId = { "id${++ids}" }),
        deleteContact = DeleteContactUseCase(repo, links),
        syncDevice = SyncDeviceContactsUseCase(repo, device, now = { 5L }),
        detach = DetachFromDeviceUseCase(repo, now = { 6L }),
        linkLegacy = LinkLegacyDebtsUseCase(repo, links, now = { 1L }, newId = { "n${++ids}" }),
        device = device
    )

    private fun TestScope.watch(vm: ContactsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
    }
    private fun TestScope.messages(vm: ContactsViewModel): List<String> {
        val list = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.messages.collect { list += it } }
        return list
    }
    private fun ContactsViewModel.content() = uiState.value as ContactsUiState.Content
    private fun debt(id: String, contact: String, dir: Direction, amount: Double, paid: Double = 0.0) =
        ContactDebt(id, contact, dir, amount, paid, settled = paid >= amount, overdue = false, date = TODAY, dueDate = TODAY.plusDays(5), note = "", payments = emptyList())

    @Test fun noContactsIsAnEmptyListNotAnError() = runTest {
        val vm = newVm(); watch(vm)
        assertTrue(vm.content().allContacts.isEmpty())
    }

    @Test fun listShowsOneNetBalancePerPersonLargestFirst() = runTest {
        repo.upsert(testContact("c1", "Asha")); repo.upsert(testContact("c2", "Ben"))
        debts.value = listOf(
            debt("1", "c1", Direction.LENT, 1000.0, 200.0), debt("2", "c1", Direction.BORROWED, 300.0),
            debt("3", "c2", Direction.BORROWED, 5000.0)
        )
        val vm = newVm(); watch(vm)
        val items = vm.content().items
        assertEquals(listOf("c2", "c1"), items.map { it.contact.id })              // |-5000| is larger than |500|
        assertEquals(500.0, items.first { it.contact.id == "c1" }.net, 0.001)      // 800 receivable - 300 payable
        assertEquals(-5000.0, items.first { it.contact.id == "c2" }.net, 0.001)
    }

    @Test fun searchMatchesNameAndPhoneDigits() = runTest {
        repo.upsert(testContact("c1", "Asha", "98765 43210")); repo.upsert(testContact("c2", "Ben", "99999 11111"))
        val vm = newVm(); watch(vm)
        vm.onQueryChange("ash"); assertEquals(listOf("c1"), vm.content().items.map { it.contact.id })
        vm.onQueryChange("11111"); assertEquals(listOf("c2"), vm.content().items.map { it.contact.id })
        vm.onQueryChange("zzz"); assertTrue(vm.content().items.isEmpty())
        assertEquals(2, vm.content().allContacts.size)                              // the picker still sees everyone
    }

    @Test fun savingADuplicatePhoneNumberReportsItAndStoresNothing() = runTest {
        repo.upsert(testContact("c1", "Asha", "9876543210"))
        val vm = newVm(); watch(vm)
        var result: SaveContactUseCase.Result? = null
        vm.save(ContactDraft(null, "Someone", "+91 98765 43210", "")) { result = it }
        assertTrue(result is SaveContactUseCase.Result.Duplicate)
        assertEquals(1, repo.store.value.size)
    }

    @Test fun savingAnInvalidContactReportsFieldErrors() = runTest {
        val vm = newVm(); watch(vm)
        var result: SaveContactUseCase.Result? = null
        vm.save(ContactDraft(null, "", "abc", "nope")) { result = it }
        val errors = (result as SaveContactUseCase.Result.Invalid).errors
        assertTrue(errors.name != null && errors.phone != null && errors.email != null)
    }

    @Test fun deletingUnlinksDebtsRemovesTheContactAndTellsTheUser() = runTest {
        repo.upsert(testContact("c1", "Asha"))
        val vm = newVm(); watch(vm); val msgs = messages(vm)
        var done = false
        vm.delete("c1") { done = true }
        assertTrue(done); assertEquals(listOf("c1"), links.unlinked)
        assertTrue(vm.content().allContacts.isEmpty())
        assertEquals(listOf("Contact deleted. Its debts were kept."), msgs)
    }

    @Test fun debtsWithoutAContactAreCountedForTheMigrationBanner() = runTest {
        debts.value = listOf(debt("1", "", Direction.LENT, 10.0), debt("2", "", Direction.LENT, 10.0), debt("3", "c1", Direction.LENT, 10.0))
        val vm = newVm(); watch(vm)
        assertEquals(2, vm.content().legacyDebtCount)
    }

    @Test fun organisingExistingDebtsCreatesContactsAndLinksThem() = runTest {
        links.legacy = listOf(LegacyDebt("d1", "Ravi"), LegacyDebt("d2", "ravi"))
        val vm = newVm(); watch(vm); val msgs = messages(vm)
        vm.organiseExistingDebts()
        assertEquals(1, repo.store.value.size); assertEquals(setOf("d1", "d2"), links.linked.keys)
        assertEquals(listOf("Linked 2 debts to 1 new contact(s)"), msgs)
    }

    @Test fun aContactDeletedOnThePhoneIsFlaggedAndKeepsItsData() = runTest {
        repo.upsert(testContact("c1", "Asha", "9876543210").copy(deviceContactId = 4L, deviceLookupKey = "key", source = ContactSource.DEVICE))
        val vm = newVm(); watch(vm)                                                // the phone no longer has "key"
        vm.syncWithDevice()
        assertEquals(1, vm.content().missingOnDevice)
        assertEquals("Asha", repo.getContact("c1")!!.name)

        vm.keepAsManual("c1")
        assertEquals(0, vm.content().missingOnDevice)
        assertEquals(ContactSource.MANUAL, repo.getContact("c1")!!.source)
    }

    @Test fun withoutPermissionNothingIsFlaggedAndPickerSearchIsEmptyOrBlocked() = runTest {
        device.granted = false
        repo.upsert(testContact("c1", "Asha").copy(deviceLookupKey = "key", source = ContactSource.DEVICE))
        val vm = newVm(); watch(vm)
        vm.syncWithDevice()
        assertEquals(0, vm.content().missingOnDevice)
        assertEquals(false, vm.hasContactsPermission())
    }

    @Test fun searchingThePhoneUsesTheDeviceSource() = runTest {
        device.present["k"] = DeviceContact(1L, "k", "Meena", "99999", null)
        val vm = newVm()
        assertEquals(listOf("Meena"), vm.searchDevice("mee").map { it.name })
    }
}
