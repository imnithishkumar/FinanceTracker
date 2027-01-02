package com.nerdants.financetracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.data.model.Account
import com.nerdants.financetracker.data.model.AccountSummary
import com.nerdants.financetracker.data.model.AccountType
import com.nerdants.financetracker.data.model.BudgetStatus
import com.nerdants.financetracker.data.model.Debt
import com.nerdants.financetracker.data.model.DebtStatus
import com.nerdants.financetracker.data.model.DebtUi
import com.nerdants.financetracker.ui.accounts.AccountCard
import com.nerdants.financetracker.ui.dashboard.BudgetDialog
import com.nerdants.financetracker.ui.dashboard.BudgetRow
import com.nerdants.financetracker.ui.debts.DebtCard
import com.nerdants.financetracker.ui.design.AmountRow
import com.nerdants.financetracker.ui.design.SideOrBelow
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController
import com.nerdants.financetracker.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiReviewFixesTest {
    @get:Rule val rule = createComposeRule()

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) = rule.setContent {
        FinanceTheme(ThemeController(ApplicationProvider.getApplicationContext())) {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) { Box(Modifier.width(300.dp)) { content() } }
        }
    }
    private fun box(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot()

    @Composable private fun Figures() = AmountRow(Modifier.fillMaxWidth()) {
        listOf("Total" to "₹15,000", "Paid" to "₹5,000", "Left to receive" to "₹10,000").forEach { (l, v) -> Column { Text(l); Text(v) } }
    }

    @Test fun figuresShareALineWhenTheyFit() {
        show { Figures() }
        assertEquals(box("₹15,000").top, box("₹10,000").top)
    }

    @Test fun figuresNeverTouchAtTheLargestText() {
        show(2f) { Figures() }
        val a = box("₹15,000"); val b = box("₹5,000")
        assertTrue("a gap of 12 dp or a line of its own: $a $b", b.top >= a.bottom || b.left - a.right >= 12.dp)
        assertTrue(box("Left to receive").top >= b.bottom)
    }

    @Test fun aLongNameMovesTheAmountBelowInsteadOfSplitting() {
        show(2f) { SideOrBelow(side = { Text("₹10,000") }) { Text("Venkata Subramanian") } }
        assertTrue(box("₹10,000").top >= box("Venkata Subramanian").bottom)
    }

    @Test fun aCardOverItsLimitSaysSo() {
        show { AccountCard(AccountSummary(Account("c", "ICICI", AccountType.CREDIT_CARD.name, -58000.39, 50000.0), 0.0, 0.0, 0.0, 1), {}, {}) }
        rule.onNodeWithText("Over limit by ₹8,000.39 (limit ₹50,000)").assertIsDisplayed()
        rule.onNodeWithText("1 transaction").assertIsDisplayed()
    }

    @Test fun aBudgetOpensAndCanBeChangedOrRemoved() {
        val food = BudgetStatus("b", "Food", 100.0, 40.0)
        var opened = 0; var saved: Pair<String?, Double>? = null; var removed: BudgetStatus? = null
        show { Column { BudgetRow(food) { opened++ }; BudgetDialog(listOf("Food"), food, {}, { c, l -> saved = c to l }, { removed = it }) } }
        rule.onNodeWithText("100").performTextReplacement("250")
        rule.onNodeWithText("Save").performClick()
        assertEquals("Food" to 250.0, saved)
        rule.onNodeWithText("Remove budget").performClick()
        assertEquals(food, removed)
    }

    @Test fun anEmptyHistoryIsNotOffered() {
        show { DebtCard(DebtUi(Debt("d", counterparty = "A", amount = 100.0), emptyList(), 0.0, DebtStatus.OVERDUE, -1, null, emptyMap()), null, {}, {}, {}, {}) }
        rule.onNodeWithText("History", substring = true).assertDoesNotExist()
        rule.onNodeWithText("1 day overdue", substring = true).assertIsDisplayed()
    }

    @Test fun paiseAreShownOnlyWhenThereAreAny() {
        assertEquals("₹12,000", Money.format(12000.0)); assertEquals("₹36,350.39", Money.format(36350.39))
        assertEquals("₹0.50", Money.format(0.5)); assertEquals("₹0", Money.format(-0.001)); assertEquals("₹0", Money.formatWhole(-0.2))
    }
}
