package com.nerdants.financetracker.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.data.local.AppDatabase
import com.nerdants.financetracker.data.model.Account
import com.nerdants.financetracker.data.model.AccountSummary
import com.nerdants.financetracker.data.model.AccountType
import com.nerdants.financetracker.data.model.Debt
import com.nerdants.financetracker.data.model.DebtStatus
import com.nerdants.financetracker.data.model.DebtUi
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.data.repository.RoomHabitRepository
import com.nerdants.financetracker.domain.finance.Frequency
import com.nerdants.financetracker.domain.finance.RecurringSpec
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.repository.LegacyHabitSource
import com.nerdants.financetracker.domain.repository.LegacyHabits
import com.nerdants.financetracker.domain.repository.ReminderScheduler
import com.nerdants.financetracker.domain.usecase.DeleteHabitUseCase
import com.nerdants.financetracker.domain.usecase.ImportLegacyHabitsUseCase
import com.nerdants.financetracker.domain.usecase.ObserveDashboardUseCase
import com.nerdants.financetracker.domain.usecase.SaveHabitUseCase
import com.nerdants.financetracker.domain.usecase.ToggleCompletionUseCase
import com.nerdants.financetracker.ui.accounts.AccountCard
import com.nerdants.financetracker.ui.accounts.AccountDialog
import com.nerdants.financetracker.ui.accounts.PayCardDialog
import com.nerdants.financetracker.ui.capture.ManageCategoriesDialog
import com.nerdants.financetracker.ui.debts.DebtCard
import com.nerdants.financetracker.ui.habits.HabitsScreen
import com.nerdants.financetracker.ui.habits.HabitsViewModel
import com.nerdants.financetracker.ui.main.MainBottomBar
import com.nerdants.financetracker.ui.planner.MoneyHabitsHeading
import com.nerdants.financetracker.ui.planner.RepeatPicker
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ReviewFixesUiTest {
    @get:Rule val rule = createComposeRule()
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) = rule.setContent {
        FinanceTheme(ThemeController(ctx)) {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) { content() }
        }
    }

    private fun card(opening: Double, limit: Double?) =
        AccountSummary(Account("c", "ICICI", AccountType.CREDIT_CARD.name, opening, limit), 0.0, 0.0, 0.0, 0)

    // ---- credit card
    @Test fun anOldCardOnlyNeedsItsLimit() {
        var saved: Pair<Double, Double?>? = null
        show { AccountDialog(card(13649.61, null), emptyList(), {}, { _, _, opening, limit -> saved = opening to limit }) }
        rule.onNodeWithText("Credit limit").performTextInput("50000")
        rule.onNodeWithText("You owe ₹36,350.39", substring = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Save").performClick()
        assertEquals(-36350.39 to 50000.0, saved)
    }

    @Test fun aCardCannotBeSavedWithoutTheLimit() {
        var saves = 0
        show { AccountDialog(card(13649.61, null), emptyList(), {}, { _, _, _, _ -> saves++ }) }
        rule.onNodeWithText("Save").performClick()
        rule.onNodeWithText("Enter the card's total limit").assertIsDisplayed()
        assertEquals(0, saves)
    }

    @Test fun theCardShowsOwedAndAvailable() {
        show { AccountCard(card(-36350.39, 50000.0), {}, {}) }
        rule.onNodeWithText("₹36,350.39").assertIsDisplayed()
        rule.onNodeWithText("₹13,649.61 available of ₹50,000.00").assertIsDisplayed()
    }

    private val sbi = AccountSummary(Account("sbi", "SBI", AccountType.BANK.name, 40000.0), 0.0, 0.0, 0.0, 0)

    @Test fun payBillStartsWithTheFullAmountAndTheUsualAccount() {
        var paid: Pair<Double, String>? = null
        show { PayCardDialog(card(-36350.39, 50000.0), listOf(card(-36350.39, 50000.0), sbi), "sbi", null, {}, { a, from, _, _ -> paid = a to from }) }
        rule.onNodeWithText("SBI after this: ₹3,649.61").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Still owed on the card: ₹0.00").assertExists()
        rule.onNodeWithText("Save").performClick()
        assertEquals(36350.39 to "sbi", paid)
    }

    @Test fun payingPartOfTheBillShowsWhatIsLeft() {
        show { PayCardDialog(card(-36350.39, 50000.0), listOf(sbi), "sbi", null, {}, { _, _, _, _ -> }) }
        rule.onNodeWithText("Amount paid").performTextReplacement("10000")
        rule.onNodeWithText("Still owed on the card: ₹26,350.39").performScrollTo().assertIsDisplayed()
    }

    @Test fun aSavedPaymentCanBeCorrectedOrDeleted() {
        // The card owes 26,350.39 and SBI holds 30,000 AFTER this payment of 10,000.
        val after = sbi.copy(billsPaid = 10000.0)
        val t = Transaction(id = "b", amount = 10000.0, type = "TRANSFER", accountId = "sbi", toAccountId = "c")
        var deleted = 0
        show { PayCardDialog(card(-26350.39, 50000.0), listOf(after), "sbi", t, {}, { _, _, _, _ -> }, { deleted++ }) }
        rule.onNodeWithText("You owe ₹36,350.39 on ICICI.").assertIsDisplayed()
        rule.onNodeWithText("SBI after this: ₹30,000.00").assertExists()
        rule.onNodeWithText("Delete this payment").performScrollTo().performClick()
        assertEquals(1, deleted)
    }

    @Test fun payBillIsOfferedOnlyWhenSomethingIsOwed() {
        var pays = 0
        var s by mutableStateOf(card(-100.0, 50000.0))
        show { AccountCard(s, {}, {}, { pays++ }) }
        rule.onNodeWithText("Pay bill").performClick()
        assertEquals(1, pays)
        s = card(0.0, 50000.0)
        rule.onNodeWithText("Pay bill").assertDoesNotExist()
    }

    // ---- categories
    @Test fun categoriesCanBeRenamedAndDeleted() {
        var renamed: Pair<String, String>? = null; var deleted: Pair<String, String>? = null
        show {
            ManageCategoriesDialog(listOf("Food", "EMI", "Savings", "Other"), { 2 }, {}, { a, b -> renamed = a to b }, { a, b -> deleted = a to b }, {})
        }
        rule.onNodeWithContentDescription("Delete Savings").assertDoesNotExist()
        rule.onNodeWithContentDescription("Rename EMI").performClick()
        rule.onNodeWithText("Category name").performTextInput("Loan ")
        rule.onNodeWithText("Save").performClick()
        assertEquals("EMI", renamed!!.first); assertTrue(renamed!!.second.contains("Loan"))
        rule.onNodeWithContentDescription("Delete Food").performClick()
        rule.onNodeWithText("2 entries use this category", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Delete").performClick()
        assertEquals("Food" to "Other", deleted)
    }

    @Test fun aLongListKeepsItsButtonsInView() {
        var done = 0
        show { ManageCategoriesDialog(List(40) { "Category $it" } + "Other", { 0 }, {}, { _, _ -> }, { _, _ -> }, { done++ }) }
        rule.onNodeWithText("Add new").assertIsDisplayed()
        rule.onNodeWithText("Done").assertIsDisplayed().performClick()
        assertEquals(1, done)
    }

    // ---- recurring
    @Test fun marketDaysAndWeekdaysCanBeChosen() {
        var spec by mutableStateOf(RecurringSpec(LocalDate.of(2027, 1, 4), Frequency.CUSTOM_DAYS))
        show { RepeatPicker(spec, { spec = it }, showError = true) }
        rule.onNodeWithText("Mon").assertIsSelected()
        listOf("Tue", "Wed", "Fri").forEach { rule.onNodeWithText(it).performClick() }
        assertEquals(0b0001001, spec.daysMask)
        listOf("Mon", "Thu").forEach { rule.onNodeWithText(it).performClick() }
        rule.onNodeWithText("Choose at least one day").assertIsDisplayed()
    }

    // ---- debts
    @Test fun aDebtDueTomorrowSaysSo() {
        show { DebtCard(DebtUi(Debt("d", counterparty = "A", amount = 100.0), emptyList(), 0.0, DebtStatus.PENDING, 1, null, emptyMap()), null, {}, {}, {}, {}) }
        rule.onNodeWithText("Due tomorrow").assertIsDisplayed()
        rule.onNodeWithText("Pending").assertDoesNotExist()
    }

    // ---- large text
    @Test fun theBottomBarKeepsItsWordsAtTheLargestText() {
        var tab by mutableStateOf(0)
        show(2f) { MainBottomBar(tab) { tab = it } }
        listOf("Home", "Add", "Accounts", "Debts", "Habits").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        val oneLine = rule.onNodeWithText("Add").fetchSemanticsNode().size.height
        assertEquals(oneLine, rule.onNodeWithText("Accounts").fetchSemanticsNode().size.height)
        rule.onNodeWithText("Habits").performClick()
        assertEquals(4, tab)
    }

    @Test fun theMoneyHabitsHeadingIsNotSqueezed() {
        show(2f) { Box(Modifier.width(320.dp)) { MoneyHabitsHeading("Logging 3d · No-spend 0d  ▲") {} } }
        val size = rule.onNodeWithText("Money habits", useUnmergedTree = true).fetchSemanticsNode().size
        assertTrue("one line, not a column of letters: $size", size.width > size.height)
    }

    @Test fun habitsStayReachableUnderATallHeader() {
        val repo = RoomHabitRepository(AppDatabase.inMemory(ctx)) { "u" }
        runBlocking { repo.upsertHabit(Habit("h", "Drink water", "check", -1, Schedule.daily(), null, LocalDate.now())) }
        val scheduler = object : ReminderScheduler {
            override fun schedule(habit: Habit) {}
            override fun cancel(habitId: String) {}
            override fun rescheduleAll(habits: List<Habit>) {}
        }
        val none = object : LegacyHabitSource { override suspend fun load() = LegacyHabits(emptyList(), emptyMap()) }
        val vm = HabitsViewModel(
            ObserveDashboardUseCase(repo), SaveHabitUseCase(repo, scheduler), DeleteHabitUseCase(repo, scheduler),
            ToggleCompletionUseCase(repo), ImportLegacyHabitsUseCase(none, repo, scheduler), { true }, {}
        )
        show(2f) { HabitsScreen(vm, header = { Box(Modifier.fillMaxWidth().height(1500.dp)) }) }
        rule.waitUntil(5_000) { rule.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().isNotEmpty() && vm.uiState.value is com.nerdants.financetracker.ui.habits.HabitsUiState.Content }
        rule.onNode(hasScrollToNodeAction() and androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)).performScrollToNode(hasText("Drink water"))
        rule.onNodeWithText("Drink water").assertIsDisplayed()
    }
}
