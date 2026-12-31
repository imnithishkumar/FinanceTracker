// app/src/test/java/com/nerdants/financetracker/domain/UseCasesTest.kt   (NEW)
package com.nerdants.financetracker.domain

import com.nerdants.financetracker.domain.model.ContactSource
import com.nerdants.financetracker.domain.model.DeviceContact
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.repository.LegacyDebt
import com.nerdants.financetracker.domain.repository.LegacyHabits
import com.nerdants.financetracker.domain.usecase.ContactDraft
import com.nerdants.financetracker.domain.usecase.DeleteContactUseCase
import com.nerdants.financetracker.domain.usecase.DeleteHabitUseCase
import com.nerdants.financetracker.domain.usecase.DetachFromDeviceUseCase
import com.nerdants.financetracker.domain.usecase.HabitDraft
import com.nerdants.financetracker.domain.usecase.ImportLegacyHabitsUseCase
import com.nerdants.financetracker.domain.usecase.LinkLegacyDebtsUseCase
import com.nerdants.financetracker.domain.usecase.SaveContactUseCase
import com.nerdants.financetracker.domain.usecase.SaveHabitUseCase
import com.nerdants.financetracker.domain.usecase.SyncDeviceContactsUseCase
import com.nerdants.financetracker.domain.usecase.ToggleCompletionUseCase
import com.nerdants.financetracker.testutil.FakeContactRepository
import com.nerdants.financetracker.testutil.FakeDebtLinks
import com.nerdants.financetracker.testutil.FakeDeviceContacts
import com.nerdants.financetracker.testutil.FakeHabitRepository
import com.nerdants.financetracker.testutil.FakeLegacyHabits
import com.nerdants.financetracker.testutil.FakeReminderScheduler
import com.nerdants.financetracker.testutil.TODAY
import com.nerdants.financetracker.testutil.testContact
import com.nerdants.financetracker.testutil.testHabit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactUseCasesTest {
    private val repo = FakeContactRepository()
    private var n = 0
    private val save = SaveContactUseCase(repo, now = { 100L }, newId = { "id${++n}" })

    @Test fun savesTrimmedAndNormalised() = runTest {
        val r = save(ContactDraft(null, " Asha ", "98765 43210", ""))
        assertTrue(r is SaveContactUseCase.Result.Saved)
        assertEquals("Asha" to "9876543210", repo.store.value.single().let { it.name to it.phone })
    }

    @Test fun samePhoneNumberIsRejectedAsDuplicate() = runTest {
        save(ContactDraft(null, "Asha", "98765 43210", ""))
        val r = save(ContactDraft(null, "Asha K", "+91 98765-43210", ""))
        assertTrue(r is SaveContactUseCase.Result.Duplicate)
        assertEquals(1, repo.store.value.size)
    }

    @Test fun editingTheSameContactIsNotADuplicateAndKeepsCreatedAt() = runTest {
        save(ContactDraft(null, "Asha", "9876543210", ""))
        val id = repo.store.value.single().id
        assertTrue(save(ContactDraft(id, "Asha Kumar", "9876543210", "asha@x.com")) is SaveContactUseCase.Result.Saved)
        assertEquals(100L, repo.store.value.single().createdAt)
    }

    @Test fun invalidInputIsReportedNotSaved() = runTest {
        assertTrue(save(ContactDraft(null, "", "", "")) is SaveContactUseCase.Result.Invalid)
        assertTrue(repo.store.value.isEmpty())
    }

    @Test fun deletingUnlinksDebtsFirstAndRemovesTheContact() = runTest {
        repo.upsert(testContact("c1", "Asha"))
        val links = FakeDebtLinks()
        DeleteContactUseCase(repo, links)("c1")
        assertTrue(repo.store.value.isEmpty()); assertEquals(listOf("c1"), links.unlinked)
    }

    @Test fun deviceSyncFlagsMissingContactsAndKeepsOurCopy() = runTest {
        repo.upsert(testContact("x", "Dev", "999999").copy(deviceContactId = 5L, deviceLookupKey = "k1", source = ContactSource.DEVICE))
        repo.upsert(testContact("y", "Gone", "888888").copy(deviceContactId = 6L, deviceLookupKey = "k2", source = ContactSource.DEVICE))
        val device = FakeDeviceContacts(true, mutableMapOf("k1" to DeviceContact(7L, "k1", "Dev", "999999", null)))
        assertEquals(1, SyncDeviceContactsUseCase(repo, device, now = { 500L })())
        assertTrue(repo.getContact("y")!!.deviceMissing)
        assertEquals("Gone", repo.getContact("y")!!.name)
        assertEquals(7L, repo.getContact("x")!!.deviceContactId)                // refreshed id
    }

    @Test fun deviceSyncDoesNothingWithoutPermission() = runTest {
        repo.upsert(testContact("y", "Gone").copy(deviceLookupKey = "k2", source = ContactSource.DEVICE))
        assertEquals(0, SyncDeviceContactsUseCase(repo, FakeDeviceContacts(granted = false))())
        assertFalse(repo.getContact("y")!!.deviceMissing)
    }

    @Test fun detachTurnsItIntoAManualContact() = runTest {
        repo.upsert(testContact("y", "Gone").copy(deviceContactId = 6L, deviceLookupKey = "k2", source = ContactSource.DEVICE, deviceMissing = true))
        DetachFromDeviceUseCase(repo, now = { 9L })("y")
        val c = repo.getContact("y")!!
        assertEquals(ContactSource.MANUAL, c.source); assertEquals(null, c.deviceLookupKey); assertFalse(c.deviceMissing)
    }

    @Test fun legacyDebtsAreGroupedByNameIgnoringCaseAndSpacing() = runTest {
        var m = 0
        val links = FakeDebtLinks(listOf(LegacyDebt("d1", "Ravi"), LegacyDebt("d2", " ravi  "), LegacyDebt("d3", "Meena"), LegacyDebt("d4", "  ")))
        val r = LinkLegacyDebtsUseCase(repo, links, now = { 1L }, newId = { "n${++m}" })()
        assertEquals(2, r.contactsCreated); assertEquals(3, r.debtsLinked)
        assertEquals(links.linked["d1"], links.linked["d2"]); assertNotEquals(links.linked["d1"], links.linked["d3"])
    }

    @Test fun legacyMigrationReusesAnExistingContactAndIsANoOpWhenEmpty() = runTest {
        repo.upsert(testContact("c9", "Ravi"))
        val r = LinkLegacyDebtsUseCase(repo, FakeDebtLinks(listOf(LegacyDebt("d9", "RAVI"))))()
        assertEquals(0, r.contactsCreated); assertEquals(1, repo.store.value.size)
        assertEquals(0, LinkLegacyDebtsUseCase(repo, FakeDebtLinks())().debtsLinked)
    }
}

class HabitUseCasesTest {
    private val repo = FakeHabitRepository()
    private val scheduler = FakeReminderScheduler()
    private val save = SaveHabitUseCase(repo, scheduler, today = { TODAY }, newId = { "new1" })

    private fun draft(name: String = "Read", schedule: Schedule = Schedule.daily(), reminder: Int? = null, id: String? = null) =
        HabitDraft(id, name, "star", 0, schedule, reminder)

    @Test fun savesAndSchedulesTheReminder() = runTest {
        val r = save(draft(reminder = 480))
        assertTrue(r is SaveHabitUseCase.Result.Saved)
        assertEquals(listOf("new1"), scheduler.scheduled); assertEquals(TODAY, repo.habits.value.single().createdOn)
    }

    @Test fun removingTheReminderCancelsIt() = runTest {
        save(draft(reminder = 480))
        save(draft(id = "new1", reminder = null))
        assertEquals(listOf("new1"), scheduler.cancelled)
    }

    @Test fun rejectsEmptyNameNoDaysAndBadReminder() = runTest {
        assertEquals("Enter a name", (save(draft(name = " ")) as SaveHabitUseCase.Result.Invalid).nameError)
        assertEquals("Pick at least one day", (save(draft(schedule = Schedule.customDays(emptySet()))) as SaveHabitUseCase.Result.Invalid).scheduleError)
        assertEquals("Invalid reminder time", (save(draft(reminder = 2000)) as SaveHabitUseCase.Result.Invalid).scheduleError)
        assertTrue(repo.habits.value.isEmpty())
    }

    @Test fun editingKeepsCreatedOn() = runTest {
        repo.upsertHabit(testHabit("h1", created = TODAY.minusDays(30)))
        save(draft(id = "h1", name = "Run"))
        assertEquals(TODAY.minusDays(30), repo.getHabit("h1")!!.createdOn)
    }

    @Test fun deletingRemovesCompletionsAndCancelsReminder() = runTest {
        repo.upsertHabit(testHabit("h1")); repo.setCompleted("h1", TODAY, true)
        DeleteHabitUseCase(repo, scheduler)("h1")
        assertTrue(repo.habits.value.isEmpty()); assertTrue(repo.completions.value["h1"].isNullOrEmpty())
        assertEquals(listOf("h1"), scheduler.cancelled)
    }

    @Test fun togglingAddsAndRemovesButNeverForTheFuture() = runTest {
        repo.upsertHabit(testHabit("h1"))
        val toggle = ToggleCompletionUseCase(repo, today = { TODAY })
        assertTrue(toggle("h1", TODAY, true)); assertEquals(setOf(TODAY), repo.completions.value["h1"])
        assertTrue(toggle("h1", TODAY, true))                                         // ticking twice is harmless
        assertEquals(1, repo.completions.value["h1"]!!.size)
        assertTrue(toggle("h1", TODAY, false)); assertTrue(repo.completions.value["h1"].orEmpty().isEmpty())
        assertFalse(toggle("h1", TODAY.plusDays(1), true))
    }

    @Test fun legacyImportCopiesOnlyWhatIsMissingAndNeverDeletes() = runTest {
        val old = Habit("f1", "Water", "check", 0, Schedule.daily(), null, TODAY.minusDays(9))
        val source = FakeLegacyHabits(LegacyHabits(listOf(old), mapOf("f1" to setOf(TODAY.minusDays(1), TODAY))))
        val useCase = ImportLegacyHabitsUseCase(source, repo, scheduler)
        assertEquals(ImportLegacyHabitsUseCase.Result(found = 1, added = 1), useCase())
        assertEquals(2, repo.completions.value["f1"]!!.size)
        assertEquals(ImportLegacyHabitsUseCase.Result(found = 1, added = 0), useCase())       // second run adds nothing
        assertEquals(1, repo.habits.value.size)
        assertEquals(ImportLegacyHabitsUseCase.Result(0, 0), ImportLegacyHabitsUseCase(FakeLegacyHabits(), repo, scheduler)())
    }
}
