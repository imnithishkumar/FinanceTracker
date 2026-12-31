// app/src/test/java/com/nerdants/financetracker/ui/HabitsViewModelTest.kt   (NEW)
package com.nerdants.financetracker.ui

import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.repository.LegacyHabits
import com.nerdants.financetracker.domain.usecase.DeleteHabitUseCase
import com.nerdants.financetracker.domain.usecase.HabitDraft
import com.nerdants.financetracker.domain.usecase.ImportLegacyHabitsUseCase
import com.nerdants.financetracker.domain.usecase.ObserveDashboardUseCase
import com.nerdants.financetracker.domain.usecase.SaveHabitUseCase
import com.nerdants.financetracker.domain.usecase.ToggleCompletionUseCase
import com.nerdants.financetracker.testutil.FakeHabitRepository
import com.nerdants.financetracker.testutil.FakeLegacyHabits
import com.nerdants.financetracker.testutil.FakeReminderScheduler
import com.nerdants.financetracker.testutil.MainDispatcherRule
import com.nerdants.financetracker.testutil.TODAY
import com.nerdants.financetracker.testutil.testHabit
import com.nerdants.financetracker.ui.habits.HabitsUiState
import com.nerdants.financetracker.ui.habits.HabitsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HabitsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repo = FakeHabitRepository()
    private val scheduler = FakeReminderScheduler()
    private val legacy = FakeLegacyHabits()
    private var imported = false
    private var now: LocalDate = TODAY

    private fun newVm() = HabitsViewModel(
        observeDashboard = ObserveDashboardUseCase(repo),
        saveHabit = SaveHabitUseCase(repo, scheduler, today = { TODAY }, newId = { "new1" }),
        deleteHabit = DeleteHabitUseCase(repo, scheduler),
        toggleCompletion = ToggleCompletionUseCase(repo, today = { now }),
        importLegacy = ImportLegacyHabitsUseCase(legacy, repo, scheduler),
        legacyImported = { imported },
        markLegacyImported = { imported = true },
        clock = { now }
    )

    /** uiState uses WhileSubscribed, so something has to collect it. */
    private fun TestScope.watch(vm: HabitsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
    }
    private fun HabitsViewModel.content() = (uiState.value as HabitsUiState.Content).data

    @Test fun emptyDatabaseShowsAnEmptyDashboardNotAnError() = runTest {
        val vm = newVm(); watch(vm)
        assertTrue(vm.content().items.isEmpty())
        assertEquals(0f, vm.content().progress, 0f)
    }

    @Test fun togglingUpdatesProgressAndUndoes() = runTest {
        repo.upsertHabit(testHabit("h1")); repo.upsertHabit(testHabit("h2"))
        val vm = newVm(); watch(vm)
        vm.toggle("h1", true)
        assertEquals(1, vm.content().doneOnDay); assertEquals(2, vm.content().dueOnDay)
        assertEquals(0.5f, vm.content().progress, 0f)
        vm.toggle("h1", false)
        assertEquals(0, vm.content().doneOnDay)
    }

    @Test fun canTickAnEarlierDayButNotAFutureOne() = runTest {
        repo.upsertHabit(testHabit("h1"))
        val vm = newVm(); watch(vm)
        val messages = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.messages.collect { messages += it } }

        vm.selectDate(TODAY.minusDays(2)); vm.toggle("h1", true)
        assertEquals(setOf(TODAY.minusDays(2)), repo.completions.value["h1"])
        assertEquals(TODAY.minusDays(2), vm.content().focusDate)

        vm.selectDate(TODAY.plusDays(1))
        assertEquals(TODAY.minusDays(2), vm.selectedDate.value)                    // focus did not move
        assertEquals(listOf("You can't complete a habit for a future day"), messages)
    }

    @Test fun savingAnInvalidHabitReturnsTheErrorAndStoresNothing() = runTest {
        val vm = newVm(); watch(vm)
        var result: SaveHabitUseCase.Result? = null
        vm.save(HabitDraft(null, "", "star", 0, Schedule.daily(), null)) { result = it }
        assertEquals("Enter a name", (result as SaveHabitUseCase.Result.Invalid).nameError)
        assertTrue(repo.habits.value.isEmpty())
    }

    @Test fun savingAValidHabitAppearsOnTheDashboardAndSchedulesItsReminder() = runTest {
        val vm = newVm(); watch(vm)
        var result: SaveHabitUseCase.Result? = null
        vm.save(HabitDraft(null, "Meditate", "heart", 0, Schedule.weekly(3), 450)) { result = it }
        assertTrue(result is SaveHabitUseCase.Result.Saved)
        assertEquals("Meditate", vm.content().items.single().habit.name)
        assertEquals(3, vm.content().items.single().weekTarget)
        assertEquals(listOf("new1"), scheduler.scheduled)
    }

    @Test fun deletingRemovesTheHabitAndItsReminder() = runTest {
        repo.upsertHabit(testHabit("h1", reminder = 480))
        val vm = newVm(); watch(vm)
        vm.delete("h1")
        assertTrue(vm.content().items.isEmpty()); assertEquals(listOf("h1"), scheduler.cancelled)
    }

    @Test fun aFailingDatabaseShowsAnErrorAndRetryRecovers() = runTest {
        repo.failObserving = true
        val vm = newVm(); watch(vm)
        assertTrue(vm.uiState.value is HabitsUiState.Error)
        repo.failObserving = false
        vm.retry()
        assertTrue(vm.uiState.value is HabitsUiState.Content)
    }

    @Test fun oldFirestoreHabitsAreImportedOnceAndTheFlagIsSet() = runTest {
        legacy.data = LegacyHabits(listOf(Habit("f1", "Water", "check", 0, Schedule.daily(), null, TODAY.minusDays(5))), mapOf("f1" to setOf(TODAY)))
        val vm = newVm(); watch(vm)
        assertTrue(imported); assertEquals("Water", vm.content().items.single().habit.name)
        assertTrue(vm.content().items.single().completed)

        val loadsBefore = legacy.loads
        newVm()                                                                    // flag set: no second import
        assertEquals(loadsBefore, legacy.loads)
    }

    @Test fun anEmptyLegacyStoreDoesNotSetTheFlagSoItIsRetriedLater() = runTest {
        val vm = newVm(); watch(vm)
        assertFalse(imported)
    }

    @Test fun focusFollowsTodayAcrossMidnight() = runTest {
        repo.upsertHabit(testHabit("h1"))
        val vm = newVm(); watch(vm)
        now = TODAY.plusDays(1)
        vm.refreshToday()
        assertEquals(TODAY.plusDays(1), vm.content().today); assertEquals(TODAY.plusDays(1), vm.content().focusDate)
    }

    @Test fun anEarlierFocusStaysPutAcrossMidnight() = runTest {
        val vm = newVm(); watch(vm)
        vm.selectDate(TODAY.minusDays(3))
        now = TODAY.plusDays(1); vm.refreshToday()
        assertEquals(TODAY.minusDays(3), vm.content().focusDate)
    }

    @Test fun monthNavigationStopsAtTheCurrentMonth() = runTest {
        val vm = newVm(); watch(vm)
        vm.shiftMonth(1)
        assertEquals(TODAY.withDayOfMonth(1), vm.content().monthStart)
        vm.shiftMonth(-1)
        assertEquals(TODAY.withDayOfMonth(1).minusMonths(1), vm.content().monthStart)
    }
}
