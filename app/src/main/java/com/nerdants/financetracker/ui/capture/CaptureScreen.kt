// app/src/main/java/com/nerdants/financetracker/ui/capture/CaptureScreen.kt   (REPLACE)
// Adds the optional "Savings goal" picker. Pass planner.goals from MainScaffold.
package com.nerdants.financetracker.ui.capture

import com.nerdants.financetracker.ui.design.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.domain.finance.quickCategories
import com.nerdants.financetracker.domain.finance.willOverdraw
import com.nerdants.financetracker.ui.components.AddCategoryDialog
import com.nerdants.financetracker.ui.components.ClickableField
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.Validators
import com.nerdants.financetracker.util.toInputString
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(vm: MainViewModel, goals: List<Goal> = emptyList()) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    val editing by vm.editing.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()

    var amount by rememberSaveable { mutableStateOf("") }
    var isIncome by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf("") }
    var accountId by rememberSaveable { mutableStateOf(DEFAULT_ACCOUNT_ID) }
    var goalId by rememberSaveable { mutableStateOf("") }
    var epochDay by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var note by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var loadedEditId by rememberSaveable { mutableStateOf<String?>(null) }
    var showDate by remember { mutableStateOf(false) }
    var showNewCat by remember { mutableStateOf(false) }

    val quick = remember(rows, categories, isIncome) { quickCategories(rows, categories, isIncome) }

    // Pre-fill the form when the user taps a transaction on the dashboard.
    LaunchedEffect(editing?.id) {
        val e = editing
        if (e != null && e.id != loadedEditId) {
            amount = e.amount.toInputString()
            isIncome = e.isIncome
            category = e.category
            accountId = e.effectiveAccountId
            goalId = e.goalId
            epochDay = e.date.toCalendarDate().toEpochDay()
            note = e.note
            submitted = false
            loadedEditId = e.id
        }
    }

    fun resetForm() {
        amount = ""; note = ""; goalId = ""; submitted = false; loadedEditId = null
    }

    val parsed = Validators.amountOrNull(amount)
    val amountErr = if (submitted && parsed == null) "Enter an amount greater than 0" else null
    val catErr = submitted && category.isBlank()
    val date = LocalDate.ofEpochDay(epochDay)

    val selected = summaries.firstOrNull { it.account.id == accountId } ?: summaries.firstOrNull()

    // Balance AFTER this transaction (taking back the old effect when editing a transaction of the same account).
    val projected: Double? = selected?.let { s ->
        var b = s.balance
        editing?.takeIf { it.effectiveAccountId == s.account.id }?.let { old ->
            b += if (old.isExpense) old.amount else -old.amount
        }
        if (parsed != null) b += if (isIncome) parsed else -parsed
        b
    }
    val overdraws = selected != null && willOverdraw(parsed, isIncome, projected, selected.account.accountType.isCredit)

    // A new entry starts with the amount: open the number pad straight away.
    val amountFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { if (vm.editing.value == null) { amountFocus.requestFocus(); keyboard?.show() } }

    Column(Modifier.fillMaxSize().imePadding()) {
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (editing != null) "Edit transaction" else "New transaction", style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFilterChip(selected = !isIncome, onClick = { isIncome = false }, label = { Text("Expense") })
            AppFilterChip(selected = isIncome, onClick = { isIncome = true }, label = { Text("Income") })
        }

        AppTextField(
            value = amount,
            onValueChange = { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) amount = v },
            label = { Text("Amount") }, singleLine = true, isError = amountErr != null,
            supportingText = { amountErr?.let { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().focusRequester(amountFocus)
        )

        CategoryPicker(
            quick = quick, all = categories, selected = category,
            onSelect = { category = it }, onAddNew = { showNewCat = true }, isError = catErr
        )

        // ---- Account / card ----
        DropdownField(
            label = "Account / card",
            value = selected?.account?.name.orEmpty(),
            options = summaries.map { it.account.name },
            onSelect = { name -> summaries.firstOrNull { it.account.name == name }?.let { accountId = it.account.id } }
        )
        if (selected != null) {
            val credit = selected.account.accountType.isCredit
            val label = if (credit && selected.balance < 0) "Owed: ${Money.format(-selected.balance)}"
            else "Balance: ${Money.format(selected.balance)}"
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (overdraws) {
            Text(
                "This will overdraw ${selected?.account?.name} (balance after: ${Money.format(projected!!)}).",
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
            )
        }

        if (goals.isNotEmpty()) {
            val none = "None"
            DropdownField(
                label = if (isIncome) "Take money back from goal (optional)" else "Savings goal (optional)",
                value = goals.firstOrNull { it.id == goalId }?.name ?: none,
                options = listOf(none) + goals.map { it.name },
                onSelect = { name ->
                    goalId = goals.firstOrNull { it.name == name }?.id.orEmpty()
                    if (goalId.isNotEmpty() && category.isBlank()) category = "Savings"
                }
            )
        }

        ClickableField("Date", date.format(DateTimeFormatter.ofPattern("d MMM yyyy")), { showDate = true })

        AppTextField(
            value = note, onValueChange = { if (it.length <= 200) note = it },
            label = { Text("Note (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth()
        )

    }

    // Always visible, also above the keyboard.
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppButton(
            onClick = {
                submitted = true
                if (parsed != null && category.isNotBlank()) {
                    val acc = selected?.account?.id ?: DEFAULT_ACCOUNT_ID
                    val type = if (isIncome) TxType.INCOME else TxType.EXPENSE
                    val e = editing
                    if (e != null) vm.updateTransaction(e.id, parsed, type, category, date, note, acc, goalId)
                    else vm.addTransaction(parsed, type, category, date, note, acc, goalId)
                    resetForm()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text(if (editing != null) "Update" else "Save") }

        if (editing != null) {
            AppOutlinedButton(onClick = { vm.cancelEdit(); resetForm() }, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel edit")
            }
        }
    }
    }

    if (showDate) {
        val st = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let {
                        epochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = st) }
    }

    if (showNewCat) {
        AddCategoryDialog(
            existing = categories,
            onDismiss = { showNewCat = false },
            onConfirm = { name -> vm.addCategory(name); category = name; showNewCat = false }
        )
    }
}
