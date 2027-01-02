// app/src/main/java/com/nerdants/financetracker/ui/accounts/PayCardDialog.kt
package com.nerdants.financetracker.ui.accounts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.data.model.AccountSummary
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.data.model.accountType
import com.nerdants.financetracker.data.model.toCalendarDate
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.ui.planner.DateField
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.Validators
import com.nerdants.financetracker.util.toInputString
import java.time.LocalDate

/** Moves money from a cash, bank or wallet account to a credit card. [existing] is a payment being corrected. */
@Composable
internal fun PayCardDialog(
    card: AccountSummary, accounts: List<AccountSummary>, startAccountId: String, existing: Transaction?,
    onDismiss: () -> Unit, onSave: (amount: Double, fromId: String, date: LocalDate, note: String) -> Unit, onDelete: (() -> Unit)? = null
) {
    val sources = accounts.filter { !it.account.accountType.isCredit && it.account.id != card.account.id }
    val owed = (-card.balance + (existing?.amount ?: 0.0)).coerceAtLeast(0.0)          // before this payment
    var amount by remember { mutableStateOf((existing?.amount ?: owed.takeIf { it > 0 })?.toInputString().orEmpty()) }
    var fromId by remember { mutableStateOf(existing?.accountId ?: startAccountId) }
    var date by remember { mutableStateOf(existing?.date?.toCalendarDate() ?: LocalDate.now()) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var submitted by remember { mutableStateOf(false) }
    val from = sources.firstOrNull { it.account.id == fromId } ?: sources.firstOrNull()
    val parsed = Validators.amountOrNull(amount)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Pay ${card.account.name} bill" else "Card bill payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("You owe ${Money.format(owed)} on ${card.account.name}.")
                AppTextField(
                    amount, { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) amount = v },
                    singleLine = true, label = { Text("Amount paid") }, isError = submitted && parsed == null,
                    supportingText = if (submitted && parsed == null) { { Text("Enter an amount greater than 0") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                )
                DropdownField("Paid from", from?.account?.name.orEmpty(), sources.map { it.account.name },
                    { n -> sources.firstOrNull { it.account.name == n }?.let { fromId = it.account.id } })
                if (from == null) Text("Add a cash or bank account first.", color = MaterialTheme.colorScheme.error)
                DateField("Date", date, { it?.let { d -> date = d } })
                AppTextField(note, { note = it.take(200) }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
                if (parsed != null && from != null) {
                    val before = from.balance + if (existing?.accountId == from.account.id) existing.amount else 0.0
                    val left = before - parsed
                    val rest = owed - parsed
                    Text("${from.account.name} after this: ${Money.format(left)}",
                        color = if (left < -0.005) MaterialTheme.colorScheme.error else muted, style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (rest < -0.005) "That is ${Money.format(-rest)} more than you owe." else "Still owed on the card: ${Money.format(rest.coerceAtLeast(0.0))}",
                        color = muted, style = MaterialTheme.typography.bodySmall
                    )
                }
                Text("This moves money and is not counted as spending. Your purchases on the card already were.",
                    color = muted, style = MaterialTheme.typography.bodySmall)
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete this payment", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (parsed != null && from != null) onSave(parsed, from.account.id, date, note)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
