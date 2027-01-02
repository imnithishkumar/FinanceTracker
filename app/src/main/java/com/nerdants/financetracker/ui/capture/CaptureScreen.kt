// app/src/main/java/com/nerdants/financetracker/ui/capture/CaptureScreen.kt   (REPLACE)
// Adds the optional "Savings goal" picker. Pass planner.goals from MainScaffold.
package com.nerdants.financetracker.ui.capture

import com.nerdants.financetracker.ui.design.*

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.domain.finance.EntryForm
import com.nerdants.financetracker.domain.finance.quickCategories
import com.nerdants.financetracker.domain.finance.willOverdraw
import com.nerdants.financetracker.ui.components.AddCategoryDialog
import com.nerdants.financetracker.ui.components.ClickableField
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.Validators
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun CaptureScreen(vm: MainViewModel, goals: List<Goal> = emptyList(), onEditDone: () -> Unit = {}) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    val editing by vm.editing.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()

    val startAccountId by vm.startAccountId.collectAsStateWithLifecycle()
    val form by vm.form.collectAsStateWithLifecycle()
    fun change(f: EntryForm) = vm.changeForm(f)
    val amount = form.amount; val isIncome = form.isIncome; val category = form.category; val goalId = form.goalId
    val submitted = form.submitted
    val date = form.date ?: LocalDate.now()
    var showDate by remember { mutableStateOf(false) }
    var showNewCat by remember { mutableStateOf(false) }
    var manageCats by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val quick = remember(rows, categories, isIncome) { quickCategories(rows, categories, isIncome) }

    val parsed = Validators.amountOrNull(amount)
    val amountErr = if (submitted && parsed == null) "Enter an amount greater than 0" else null
    val catErr = submitted && category.isBlank()

    val selected = summaries.firstOrNull { it.account.id == form.accountId.ifEmpty { startAccountId } } ?: summaries.firstOrNull()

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
    val typing = WindowInsets.isImeVisible
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    val categoryView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { if (vm.editing.value == null) { amountFocus.requestFocus(); keyboard?.show() } }

    Column(Modifier.fillMaxSize().padding(bottom = LocalBarSpace.current).imePadding()) {
    Column(
        Modifier.weight(1f).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!typing) Text(if (editing != null) "Edit transaction" else "New transaction", style = MaterialTheme.typography.titleLarge)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFilterChip(selected = !isIncome, onClick = { change(form.copy(isIncome = false)) }, label = { Text("Expense") })
            AppFilterChip(selected = isIncome, onClick = { change(form.copy(isIncome = true)) }, label = { Text("Income") })
        }

        AppTextField(
            value = amount,
            onValueChange = { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) change(form.copy(amount = v)) },
            label = { Text("Amount") }, singleLine = true, isError = amountErr != null,
            supportingText = amountErr?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().focusRequester(amountFocus)
        )

        Box(Modifier.bringIntoViewRequester(categoryView)) { CategoryPicker(
            quick = quick, all = categories, selected = category,
            onSelect = { change(form.copy(category = it)) }, onAddNew = { showNewCat = true }, isError = catErr, onManage = { manageCats = true }
        ) }

        // ---- Account / card ----
        DropdownField(
            label = "Account / card",
            value = selected?.account?.name.orEmpty(),
            options = summaries.map { it.account.name },
            onSelect = { name -> summaries.firstOrNull { it.account.name == name }?.let { change(form.copy(accountId = it.account.id)) } }
        )
        if (selected != null) {
            val credit = selected.account.accountType.isCredit
            val left = selected.available
            val label = when {
                credit && left != null && left < -0.005 -> "Over limit by ${Money.format(-left)} · You owe ${Money.format(-selected.balance)}"
                credit && left != null -> "Available: ${Money.format(left)} · You owe ${Money.format((-selected.balance).coerceAtLeast(0.0))}"
                credit && selected.balance < 0 -> "Owed: ${Money.format(-selected.balance)}"
                else -> "Balance: ${Money.format(selected.balance)}"
            }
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
                    val id = goals.firstOrNull { it.name == name }?.id.orEmpty()
                    change(form.copy(goalId = id, category = if (id.isNotEmpty() && category.isBlank()) "Savings" else category))
                }
            )
        }

        ClickableField("Date", date.format(DateTimeFormatter.ofPattern("d MMM yyyy")), { showDate = true })

        AppTextField(
            value = form.note, onValueChange = { if (it.length <= 200) change(form.copy(note = it)) },
            label = { Text("Note (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth()
        )

    }

    // Always visible, also above the keyboard.
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppButton(
            onClick = {
                if (!submitted) change(form.copy(submitted = true))
                // Show the first thing that is missing.
                if (parsed == null) { amountFocus.requestFocus(); scope.launch { scroll.animateScrollTo(0) } }
                else if (category.isBlank()) { focus.clearFocus(); scope.launch { categoryView.bringIntoView() } }
                if (parsed != null && category.isNotBlank()) {
                    val acc = selected?.account?.id ?: DEFAULT_ACCOUNT_ID
                    val type = if (isIncome) TxType.INCOME else TxType.EXPENSE
                    val e = editing
                    if (e != null) { vm.updateTransaction(e.id, parsed, type, category, date, form.note, acc, goalId); onEditDone() }
                    else vm.addTransaction(parsed, type, category, date, form.note, acc, goalId)
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text(if (editing != null) "Update" else "Save") }

        if (editing != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppOutlinedButton(onClick = { vm.endEdit(); onEditDone() }, modifier = Modifier.weight(1f)) { Text("Cancel") }
                AppOutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f)) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    }

    if (confirmDelete) editing?.let { t ->
        AppAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete transaction?") },
            text = { Text("${t.category} · ${Money.format(t.amount)}") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteTransaction(t.id); onEditDone() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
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
                        change(form.copy(date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()))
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
            onConfirm = { name -> vm.addCategory(name); change(form.copy(category = name)); showNewCat = false }
        )
    }

    if (manageCats) {
        ManageCategoriesDialog(
            categories = categories, uses = vm::categoryUses, onAdd = vm::addCategory,
            onRename = vm::renameCategory, onDelete = vm::deleteCategory, onDismiss = { manageCats = false }
        )
    }
}
