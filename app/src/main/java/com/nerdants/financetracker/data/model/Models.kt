// app/src/main/java/com/nerdants/financetracker/data/model/Models.kt   (REPLACE)
// Includes the earlier contacts edit (Debt.contactId) plus recurring rules, goals and day marks.
package com.nerdants.financetracker.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.nerdants.financetracker.domain.finance.CalendarDate
import com.nerdants.financetracker.domain.finance.CreditCard
import com.nerdants.financetracker.domain.finance.MON_TO_FRI
import com.nerdants.financetracker.domain.finance.TxRow
import java.time.LocalDate
import java.time.YearMonth

/**
 * INCOME / EXPENSE are ordinary entries (counted in income, spending, budgets, charts).
 * DEBT_IN / DEBT_OUT are written by the Debts feature for debts and repayments paid through an
 * account or card. They move that account's balance and show in its history, but are NOT income
 * or spending, so they never appear in budgets, category charts or income/expense totals.
 * TRANSFER is a credit card bill paid from another account: one entry that lowers [Transaction.accountId] and what the
 * card in [Transaction.toAccountId] owes. The purchases were the spending, so paying for them is not counted again.
 */
enum class TxType { INCOME, EXPENSE, DEBT_IN, DEBT_OUT, TRANSFER }

/** Category shown on a card bill payment. */
const val CARD_BILL = "Card bill"

// ---------------------------------------------------------------- Accounts & cards
/** Id of the built-in account. Legacy transactions (no accountId) belong to it. Never stored unless edited. */
const val DEFAULT_ACCOUNT_ID = "default"

enum class AccountType(val label: String, val isCredit: Boolean = false) {
    CASH("Cash"),
    BANK("Bank account"),
    CREDIT_CARD("Credit card", isCredit = true),
    WALLET("Wallet")
}

/** users/{uid}/accounts/{id}. Balance is NOT stored: it is derived (see AccountSummary). */
data class Account(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = AccountType.CASH.name,
    val openingBalance: Double = 0.0,         // may be negative (overdraft / amount owed on a card)
    val creditLimit: Double? = null           // credit cards only
)

val Account.accountType: AccountType
    get() = AccountType.entries.firstOrNull { it.name == type }
        ?: if (type == "DEBIT_CARD") AccountType.BANK else AccountType.CASH      // a debit card only spends from its bank account

val DEFAULT_ACCOUNT = Account(DEFAULT_ACCOUNT_ID, "Default account", AccountType.CASH.name, 0.0)

data class AccountSummary(
    val account: Account,
    val income: Double,
    val spent: Double,
    val spentThisMonth: Double,
    val txCount: Int,
    val debtIn: Double = 0.0,      // money received through debts (borrowed, or repayments received)
    val debtOut: Double = 0.0,     // money paid through debts (lent, or repayments made)
    val billsPaid: Double = 0.0,   // card bills paid FROM this account
    val paidOff: Double = 0.0,     // bill payments received BY this card
    val toGoals: Double = 0.0      // put into savings goals minus taken back out
) {
    val balance: Double get() = account.openingBalance + movement
    /** What this account's entries changed since the opening balance. */
    val movement: Double get() = income + debtIn + paidOff - spent - debtOut - billsPaid - toGoals
    /** Credit cards: what is left of the limit, null while the limit is unknown. */
    val available: Double? get() = CreditCard.available(account.creditLimit, balance)
    val needsLimit: Boolean get() = account.accountType.isCredit && CreditCard.needsLimit(account.creditLimit, balance)
}

/** Balances are DERIVED from the entries. Entries of a deleted/unknown account are shown under the default account. */
fun summarize(accounts: List<Account>, tx: List<Transaction>, month: YearMonth): List<AccountSummary> {
    val known = accounts.map { it.id }.toSet()
    fun idOf(id: String) = if (id in known) id else DEFAULT_ACCOUNT_ID
    val byAccount = tx.groupBy { idOf(it.effectiveAccountId) }
    val payments = tx.filter { it.isTransfer }.groupBy { idOf(it.toAccountId) }
    return accounts.map { a ->
        val list = byAccount[a.id].orEmpty(); val paid = payments[a.id].orEmpty()
        AccountSummary(
            account = a,
            income = list.filter { it.isEarning }.sumOf { it.amount },
            spent = list.filter { it.isSpending }.sumOf { it.amount },
            spentThisMonth = list.filter { it.isSpending && YearMonth.from(it.date.toCalendarDate()) == month }.sumOf { it.amount },
            txCount = list.size + paid.size,
            debtIn = list.filter { it.isDebtIn }.sumOf { it.amount },
            debtOut = list.filter { it.isDebtOut }.sumOf { it.amount },
            billsPaid = list.filter { it.isTransfer }.sumOf { it.amount },
            paidOff = paid.sumOf { it.amount },
            toGoals = list.savedInGoals()
        )
    }
}

/** "Total balance": your own money (cash, bank, wallet). Credit cards are left out, both what you owe and what is left. */
fun List<AccountSummary>.ownMoney(): Double = filter { !it.account.accountType.isCredit }.sumOf { it.balance }

/** What you owe on all credit cards together. */
fun List<AccountSummary>.owedOnCards(): Double =
    filter { it.account.accountType.isCredit }.sumOf { (-it.balance).coerceAtLeast(0.0) }

// ---------------------------------------------------------------- Transactions
/** users/{uid}/transactions/{id} */
data class Transaction(
    @DocumentId val id: String = "",
    val amount: Double = 0.0,
    val type: String = TxType.EXPENSE.name,
    val category: String = "",
    val date: Timestamp = Timestamp.now(),
    val note: String = "",
    val accountId: String = "",               // "" for data created before accounts existed
    val link: String = "",                    // "debt:{id}" / "pay:{id}" for entries owned by the Debts feature
    val recurringId: String = "",             // set on entries generated by a recurring rule
    val goalId: String = "",                  // savings goal this entry is tagged to ("" = none)
    val toAccountId: String = ""              // TRANSFER only: the card that is paid
)

val Transaction.isExpense: Boolean get() = type == TxType.EXPENSE.name
val Transaction.isIncome: Boolean get() = type == TxType.INCOME.name
/** Put into a savings goal (EXPENSE) or taken back out (INCOME): still your money, so neither spending nor earnings. */
val Transaction.isGoalMove: Boolean get() = goalId.isNotBlank() && (isExpense || isIncome)
val Transaction.isSpending: Boolean get() = isExpense && !isGoalMove
val Transaction.isEarning: Boolean get() = isIncome && !isGoalMove
/** Put into goals minus taken back out. */
fun List<Transaction>.savedInGoals(): Double = filter { it.isGoalMove }.sumOf { if (it.isExpense) it.amount else -it.amount }
val Transaction.isDebtIn: Boolean get() = type == TxType.DEBT_IN.name
val Transaction.isDebtOut: Boolean get() = type == TxType.DEBT_OUT.name
val Transaction.isTransfer: Boolean get() = type == TxType.TRANSFER.name
/** Money enters the account (income or debt inflow). */
val Transaction.isInflow: Boolean get() = isIncome || isDebtIn
val Transaction.isDebtLinked: Boolean get() = link.isNotBlank()
/** Lazy migration: old transactions without an account count as the default account. */
val Transaction.effectiveAccountId: String get() = accountId.ifBlank { DEFAULT_ACCOUNT_ID }

/** Calendar date of an entry, debt or repayment. Same result in every time zone. */
fun Timestamp.toCalendarDate(): LocalDate = CalendarDate.fromInstant(toDate().toInstant())

/** Framework-free copy used by the pure logic (search, trends, goals, streaks, import). */
fun Transaction.toRow(): TxRow = TxRow(
    id = id, amount = amount, type = type, category = category, note = note,
    date = date.toCalendarDate(),
    accountId = effectiveAccountId, goalId = goalId, toAccountId = toAccountId,
    automatic = recurringId.isNotBlank() || id.startsWith("imp_"),
    debtLinked = isDebtLinked
)

// ---------------------------------------------------------------- Budgets
/** users/{uid}/budgets/{id}. category == "" means the overall (all categories) budget. */
data class Budget(
    @DocumentId val id: String = "",
    val category: String = "",
    val limit: Double = 0.0
)

data class BudgetStatus(val id: String, val label: String, val limit: Double, val spent: Double) {
    val exceeded: Boolean get() = spent > limit
    val fraction: Float get() = if (limit <= 0) 0f else (spent / limit).toFloat()
}

data class CategorySpend(val category: String, val amount: Double)

/** Income and spending of a period. [saved] went into savings goals and is in neither of them. */
data class Totals(
    val income: Double = 0.0, val expense: Double = 0.0, val saved: Double = 0.0
) {
    val balance: Double get() = income - expense

    companion object {
        fun of(list: List<Transaction>) = Totals(
            income = list.filter { it.isEarning }.sumOf { it.amount },
            expense = list.filter { it.isSpending }.sumOf { it.amount },
            saved = list.savedInGoals()
        )
    }
}

// ---------------------------------------------------------------- Habits
/** users/{uid}/habits/{id} */
data class Habit(
    @DocumentId val id: String = "",
    val name: String = "",
    val createdAt: Timestamp = Timestamp.now()
)

/** users/{uid}/habitLogs/{habitId_yyyy-MM-dd}. One document = "habit done on that day". */
data class HabitLog(
    @DocumentId val id: String = "",
    val habitId: String = "",
    val date: String = ""                     // ISO local date, e.g. 2026-12-21
)

val DEFAULT_CATEGORIES = listOf(
    "Food", "Transport", "Rent", "Utilities", "Shopping",
    "Health", "Entertainment", "Salary", "Savings", "Other"
)

// ---------------------------------------------------------------- Debts
enum class DebtType(val label: String) { BORROWED("Borrowed"), LENT("Lent") }
enum class DebtSource { CASH, ACCOUNT }

enum class DebtStatus(val label: String) {
    PENDING("Pending"), PARTIALLY_PAID("Partially paid"), SETTLED("Settled"), OVERDUE("Overdue")
}

/**
 * users/{uid}/debts/{id}.
 * The account (if any) lives on the linked transaction "debt_{id}", the single source of truth
 * for balances, so account moves/deletes keep working. source == CASH means no linked transaction.
 */
data class Debt(
    @DocumentId val id: String = "",
    val type: String = DebtType.BORROWED.name,
    val counterparty: String = "",
    val amount: Double = 0.0,
    val date: Timestamp = Timestamp.now(),
    val dueDate: Timestamp = Timestamp.now(),
    val note: String = "",
    val source: String = DebtSource.CASH.name,
    val contactId: String = ""              // Room contact id, "" = not linked
)

/** users/{uid}/debtPayments/{id}. Linked transaction id: "pay_{id}". */
data class DebtPayment(
    @DocumentId val id: String = "",
    val debtId: String = "",
    val amount: Double = 0.0,
    val date: Timestamp = Timestamp.now(),
    val note: String = "",
    val source: String = DebtSource.CASH.name
)

val Debt.debtType: DebtType get() = DebtType.entries.firstOrNull { it.name == type } ?: DebtType.BORROWED

/** Derived (never stored): status is calculated from amounts and the due date. */
data class DebtUi(
    val debt: Debt,
    val payments: List<DebtPayment>,
    val paid: Double,
    val status: DebtStatus,
    val daysToDue: Long,                 // negative when overdue
    val accountId: String?,              // from the linked transaction, null = cash
    val paymentAccountIds: Map<String, String?>   // paymentId -> accountId (null = cash)
) {
    val remaining: Double get() = (debt.amount - paid).coerceAtLeast(0.0)
    val type: DebtType get() = debt.debtType
}

data class DebtSummary(val owed: Double = 0.0, val receivable: Double = 0.0) {
    val net: Double get() = receivable - owed     // > 0: others owe you more than you owe
}

enum class DebtFilter(val label: String) {
    ALL("All"), BORROWED("Borrowed"), LENT("Lent"), SETTLED("Settled"), OVERDUE("Overdue")
}

/** Settled when nothing is left; Overdue when unsettled and past due; otherwise Partially paid / Pending. */
fun debtStatus(amount: Double, paid: Double, due: java.time.LocalDate, today: java.time.LocalDate): DebtStatus = when {
    amount - paid <= 0.005 -> DebtStatus.SETTLED
    due.isBefore(today) -> DebtStatus.OVERDUE
    paid > 0.005 -> DebtStatus.PARTIALLY_PAID
    else -> DebtStatus.PENDING
}

// ---------------------------------------------------------------- Recurring rules, goals, day marks
/**
 * users/{uid}/recurring/{id}. Dates are ISO strings (yyyy-MM-dd) so a time-zone change can never shift a due date.
 * [lastGenerated] is the newest occurrence already turned into a transaction ("" = none yet).
 */
data class RecurringRule(
    @DocumentId val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = TxType.EXPENSE.name,   // INCOME or EXPENSE only
    val category: String = "",
    val accountId: String = "",
    val note: String = "",
    val frequency: String = "MONTHLY",
    val startDate: String = "",
    val endDate: String = "",                 // "" = never ends
    val lastGenerated: String = "",
    val active: Boolean = true,
    val remind: Boolean = true,               // notify before each expense occurrence
    val daysMask: Int = MON_TO_FRI,           // CUSTOM_DAYS only: bit 0 = Monday ... bit 6 = Sunday
    val marketDays: Boolean = false           // only on market working days (see RecurringSpec)
)

/** users/{uid}/goals/{id}. Progress is derived from transactions tagged with this goal's id. */
data class Goal(
    @DocumentId val id: String = "",
    val name: String = "",
    val target: Double = 0.0,
    val deadline: String = "",                // "" = no deadline
    val createdOn: String = ""
)

/** users/{uid}/dayMarks/{yyyy-MM-dd}: "I spent nothing this day" (used by the no-spend streak). */
data class DayMark(
    @DocumentId val id: String = "",
    val kind: String = "NO_SPEND",
    val date: String = ""
)
