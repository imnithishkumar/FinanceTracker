// app/src/main/java/com/nerdants/financetracker/ui/accounts/AccountsScreen.kt   (NEW)
package com.nerdants.financetracker.ui.accounts

import com.nerdants.financetracker.ui.design.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.toInputString
import kotlin.math.abs

@Composable
fun AccountsScreen(vm: MainViewModel) {
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    var editTarget by remember { mutableStateOf<Account?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<AccountSummary?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Accounts & cards", style = MaterialTheme.typography.titleLarge)
                AppButton(onClick = { showNew = true }) { Text("Add") }
            }
        }
        items(summaries, key = { it.account.id }) { s ->
            AccountCard(s, onEdit = { editTarget = s.account }, onDelete = { deleteTarget = s })
        }
    }

    if (showNew || editTarget != null) {
        val editing = editTarget
        AccountDialog(
            existing = editing,
            otherNames = summaries.map { it.account }.filter { it.id != editing?.id }.map { it.name },
            onDismiss = { showNew = false; editTarget = null },
            onSave = { name, type, opening ->
                vm.saveAccount(editing?.id, name, type, opening)
                showNew = false; editTarget = null
            }
        )
    }

    deleteTarget?.let { s ->
        DeleteAccountDialog(
            s = s,
            others = summaries.map { it.account }.filter { it.id != s.account.id },
            onDismiss = { deleteTarget = null },
            onConfirm = { moveTo -> vm.deleteAccount(s.account.id, moveTo); deleteTarget = null }
        )
    }
}

@Composable
private fun AccountCard(s: AccountSummary, onEdit: () -> Unit, onDelete: () -> Unit) {
    val type = s.account.accountType
    val negative = s.balance < 0
    val owed = type.isCredit && negative          // credit card: negative balance = amount owed

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.account.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(type.label, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (owed) "Owed" else "Balance", style = MaterialTheme.typography.labelSmall)
                    Text(
                        Money.format(if (owed) -s.balance else s.balance),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        color = if (negative && !owed) MaterialTheme.colorScheme.error else Color.Unspecified
                    )
                }
            }
            if (negative && !owed) {
                Text("Overdrawn", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("Total spent", s.spent)
                Stat("Spent this month", s.spentThisMonth)
                Stat("Received", s.income)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onEdit) { Text("Edit") }
                if (s.account.id != DEFAULT_ACCOUNT_ID) TextButton(onClick = onDelete) { Text("Delete") }
                Spacer(Modifier.weight(1f))
                Text("${s.txCount} transactions", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Double) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(Money.formatWhole(value), fontWeight = FontWeight.SemiBold)
    }
}

private val NAME_REGEX = Regex("^[\\p{L}\\p{N} &'\\-]{1,30}$")

private fun accountNameError(name: String, others: List<String>): String? {
    val n = name.trim()
    return when {
        n.isEmpty() -> "Name is required"
        !NAME_REGEX.matches(n) -> "Use 1-30 letters, numbers, spaces, & ' or -"
        others.any { it.equals(n, ignoreCase = true) } -> "You already have an account with this name"
        else -> null
    }
}

@Composable
private fun AccountDialog(
    existing: Account?,
    otherNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, AccountType, Double) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember { mutableStateOf(existing?.accountType ?: AccountType.BANK) }
    var opening by remember { mutableStateOf(existing?.openingBalance?.let { abs(it).toInputString() } ?: "") }
    var owed by remember { mutableStateOf((existing?.openingBalance ?: 0.0) < 0) }
    var submitted by remember { mutableStateOf(false) }

    val nameErr = if (submitted) accountNameError(name, otherNames) else null
    val openingAbs = if (opening.isBlank()) 0.0 else opening.toDoubleOrNull()
    val openingErr = if (submitted && (openingAbs == null || openingAbs >= 1e12)) "Enter a valid amount" else null

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New account / card" else "Edit account / card") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("Name (e.g. HDFC Credit Card)") }, isError = nameErr != null,
                    supportingText = { nameErr?.let { Text(it) } }
                )
                DropdownField(
                    label = "Type", value = type.label,
                    options = AccountType.entries.map { it.label },
                    onSelect = { l -> type = AccountType.entries.first { it.label == l } }
                )
                AppTextField(
                    value = opening,
                    onValueChange = { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) opening = v },
                    label = { Text("Opening balance") }, singleLine = true, isError = openingErr != null,
                    supportingText = { openingErr?.let { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = owed, onCheckedChange = { owed = it })
                    Text("I owe this amount (e.g. card balance due, overdraft)")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (accountNameError(name, otherNames) == null && openingAbs != null && openingAbs < 1e12) {
                    onSave(name.trim(), type, if (owed) -openingAbs else openingAbs)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DeleteAccountDialog(
    s: AccountSummary,
    others: List<Account>,                       // never empty: the default account is always present
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var moveTo by remember { mutableStateOf(others.firstOrNull { it.id == DEFAULT_ACCOUNT_ID }?.id ?: others.first().id) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${s.account.name}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.txCount == 0) {
                    Text("This account has no transactions.")
                } else {
                    Text("It has ${s.txCount} transactions. They will be moved so your income and spending history stays intact.")
                    DropdownField(
                        label = "Move transactions to",
                        value = others.first { it.id == moveTo }.name,
                        options = others.map { it.name },
                        onSelect = { n -> moveTo = others.first { it.name == n }.id }
                    )
                }
                if (s.account.openingBalance != 0.0) {
                    Text(
                        "Its opening balance (${Money.format(s.account.openingBalance)}) will no longer count towards your total balance.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(moveTo) }) { Text(if (s.txCount == 0) "Delete" else "Move & delete") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
