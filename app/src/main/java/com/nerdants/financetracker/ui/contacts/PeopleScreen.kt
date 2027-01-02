// app/src/main/java/com/nerdants/financetracker/ui/contacts/PeopleScreen.kt   (NEW)
package com.nerdants.financetracker.ui.contacts

import com.nerdants.financetracker.ui.design.SideOrBelow
import com.nerdants.financetracker.ui.design.AmountRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.ContactDebt
import com.nerdants.financetracker.domain.model.ContactSummary
import com.nerdants.financetracker.domain.model.Direction
import androidx.compose.ui.platform.LocalDensity
import com.nerdants.financetracker.ui.components.LARGE_TEXT
import com.nerdants.financetracker.ui.design.AppAlertDialog
import com.nerdants.financetracker.ui.design.AppButton
import com.nerdants.financetracker.ui.design.screenPadding
import com.nerdants.financetracker.ui.design.AppCard
import com.nerdants.financetracker.ui.design.AppDesign
import com.nerdants.financetracker.ui.design.AppOutlinedButton
import com.nerdants.financetracker.ui.design.AppTextField
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.plural
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy")

@Composable
fun PeopleScreen(vm: ContactsViewModel, onAddDebt: (contactId: String) -> Unit) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var formFor by remember { mutableStateOf<Contact?>(null) }
    var showForm by remember { mutableStateOf(false) }

    // detect contacts that were deleted from the phone since last time (does nothing without permission)
    LaunchedEffect(Unit) { vm.syncWithDevice() }
    BackHandler(enabled = selectedId != null) { selectedId = null }

    when (val s = state) {
        ContactsUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is ContactsUiState.Error -> Column(
            Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Couldn't load your contacts", style = MaterialTheme.typography.titleMedium)
            Text(s.message, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            AppButton(onClick = vm::retry) { Text("Try again") }
        }
        is ContactsUiState.Content -> {
            val selected = s.summaries.firstOrNull { it.contact.id == selectedId }
            if (selectedId != null && selected == null) LaunchedEffect(selectedId) { selectedId = null }   // it was deleted
            if (selected != null) {
                ContactDetail(
                    summary = selected, vm = vm,
                    onBack = { selectedId = null },
                    onEdit = { formFor = selected.contact; showForm = true },
                    onAddDebt = { onAddDebt(selected.contact.id) }
                )
            } else {
                ContactList(s, vm, onOpen = { selectedId = it }, onAdd = { formFor = null; showForm = true })
            }
        }
    }

    if (showForm) {
        ContactFormDialog(
            vm = vm, initial = formFor,
            onDismiss = { showForm = false },
            onSaved = { saved -> showForm = false; if (formFor == null) selectedId = saved.id }
        )
    }
}

@Composable
private fun ContactList(s: ContactsUiState.Content, vm: ContactsViewModel, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("People", style = MaterialTheme.typography.titleLarge)
                AppButton(onClick = onAdd) { Text("Add person") }
            }
        }
        if (s.legacyDebtCount > 0) {
            item {
                AppCard(Modifier.fillMaxWidth(), tint = cs.primary) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(plural(s.legacyDebtCount, "debt is", "debts are") + " not linked to a person yet", fontWeight = FontWeight.SemiBold)
                        Text("Organise by name to see one balance per person. Nothing is renamed or deleted.", style = MaterialTheme.typography.bodySmall)
                        AppOutlinedButton(onClick = vm::organiseExistingDebts) { Text("Organise by name") }
                    }
                }
            }
        }
        if (s.missingOnDevice > 0) {
            item {
                Text(
                    plural(s.missingOnDevice, "contact was", "contacts were") + " removed from your phone. Their details and debts are still here.",
                    style = MaterialTheme.typography.bodySmall, color = AppDesign.colors.warning
                )
            }
        }
        if (s.allContacts.isNotEmpty()) {
            item {
                AppTextField(
                    value = s.query, onValueChange = vm::onQueryChange, singleLine = true,
                    label = { Text("Search people") }, modifier = Modifier.fillMaxWidth()
                )
            }
        }
        when {
            s.allContacts.isEmpty() -> item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No people yet", style = MaterialTheme.typography.titleMedium)
                        Text("Add the people you lend money to or borrow from. Each person gets one balance and a full history.")
                        AppButton(onClick = onAdd) { Text("Add your first person") }
                    }
                }
            }
            s.items.isEmpty() -> item { Text("No one matches \"${s.query}\".", color = cs.onSurfaceVariant) }
            else -> items(s.items, key = { it.contact.id }) { ContactRow(it, onClick = { onOpen(it.contact.id) }) }
        }
    }
}

@Composable
private fun ContactRow(s: ContactSummary, onClick: () -> Unit) {
    val c = s.contact
    AppCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        SideOrBelow(Modifier.fillMaxWidth().padding(14.dp), side = { NetLabel(s.net) }) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(c.name)
            Column {
                Text(c.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    buildString {
                        append(c.phone.ifBlank { "No phone" })
                        if (c.deviceMissing) append(" · not in phone contacts")
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } }
    }
}

@Composable
private fun Avatar(name: String) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "?" },
            color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold
        )
    }
}

/** Colour is never the only signal: the wording says who owes whom. */
@Composable
private fun NetLabel(net: Double) {
    val c = AppDesign.colors
    when {
        net > 0.005 -> Column {
            Text("Owes you", style = MaterialTheme.typography.labelSmall)
            Text(Money.format(net), color = c.income, fontWeight = FontWeight.Bold)
        }
        net < -0.005 -> Column {
            Text("You owe", style = MaterialTheme.typography.labelSmall)
            Text(Money.format(abs(net)), color = c.expense, fontWeight = FontWeight.Bold)
        }
        else -> Text("Settled", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContactDetail(
    summary: ContactSummary, vm: ContactsViewModel,
    onBack: () -> Unit, onEdit: () -> Unit, onAddDebt: () -> Unit
) {
    val c = summary.contact
    val cs = MaterialTheme.colorScheme
    var confirmDelete by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TextButton(onClick = onBack) { Text("‹ People") } }

        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(c.name)
                        Column {
                            Text(c.name, style = if (LocalDensity.current.fontScale >= LARGE_TEXT) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                            if (c.phone.isNotBlank()) Text(c.phone, style = MaterialTheme.typography.bodyMedium)
                            c.email?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                        }
                    }
                    NetLabel(summary.net)
                    AmountRow(Modifier.fillMaxWidth(), columns = 2) {
                        Stat("Total lent", summary.totalLent)
                        Stat("Total borrowed", summary.totalBorrowed)
                        Stat("Still owed to you", summary.receivable)
                        Stat("Still owed by you", summary.payable)
                    }
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(onClick = onAddDebt) { Text("Add debt") }
                AppOutlinedButton(onClick = onEdit) { Text("Edit") }
                AppOutlinedButton(onClick = { confirmDelete = true }) { Text("Delete") }
            }
        }

        if (c.deviceMissing) {
            item {
                AppCard(Modifier.fillMaxWidth(), tint = AppDesign.colors.warning) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Removed from your phone contacts", fontWeight = FontWeight.SemiBold)
                        Text(
                            "This person was deleted from the phone's contact list. Their name, number and debts are still saved here.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        AppOutlinedButton(onClick = { vm.keepAsManual(c.id) }) { Text("Keep as a manual contact") }
                    }
                }
            }
        }

        item { Text("History", style = MaterialTheme.typography.titleMedium) }
        if (summary.debts.isEmpty()) {
            item { Text("No debts with ${c.name} yet.", color = cs.onSurfaceVariant) }
        } else {
            items(summary.debts, key = { it.debtId }) { DebtBlock(it) }
        }
    }

    if (confirmDelete) {
        AppAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${c.name}?") },
            text = {
                Text(
                    if (summary.debts.isEmpty()) "This person will be removed."
                    else "Debts with them (${summary.debts.size}) are kept in your Debts list under this name, " +
                        "but are no longer grouped under a person. No amounts change."
                )
            },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(c.id, onDone = onBack) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Stat(label: String, value: Double) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(Money.format(value), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DebtBlock(d: ContactDebt) {
    val colors = AppDesign.colors
    val cs = MaterialTheme.colorScheme
    val (status, statusColor) = when {
        d.settled -> "Settled" to colors.accentText
        d.overdue -> "Overdue" to colors.expense
        d.paid > 0.005 -> "Partially paid" to colors.warning
        else -> "Pending" to cs.onSurfaceVariant
    }
    AppCard(Modifier.fillMaxWidth(), tint = if (d.overdue) cs.error else null) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (d.direction == Direction.LENT) "You lent" else "You borrowed", fontWeight = FontWeight.Bold)
                Text(status, color = statusColor, fontWeight = FontWeight.SemiBold)
            }
            Text("${Money.format(d.amount)} on ${d.date.format(DATE)}")
            AmountRow(Modifier.fillMaxWidth(), columns = 2) {
                Stat("Paid", d.paid)
                Stat("Remaining", d.remaining)
            }
            Text(
                "Due ${d.dueDate.format(DATE)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (d.overdue) colors.expense else cs.onSurfaceVariant
            )
            if (d.note.isNotBlank()) Text(d.note, style = MaterialTheme.typography.bodySmall)
            Text("Payments", style = MaterialTheme.typography.labelLarge)
            if (d.payments.isEmpty()) {
                Text("No payments yet", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            } else {
                d.payments.forEach { p ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            p.date.format(DATE) + if (p.note.isNotBlank()) " · ${p.note}" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(Money.format(p.amount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
