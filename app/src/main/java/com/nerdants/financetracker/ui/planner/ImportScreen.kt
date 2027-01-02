// app/src/main/java/com/nerdants/financetracker/ui/planner/ImportScreen.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import com.nerdants.financetracker.util.plural
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.DEFAULT_ACCOUNT_ID
import com.nerdants.financetracker.domain.finance.DateOrder
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money

private const val NONE = "(none)"

/** Import a bank or card statement exported as CSV. Nothing is written until the user confirms the preview. */
@Composable
fun ImportScreen(vm: MainViewModel, importVm: ImportViewModel, onFinished: () -> Unit) {
    val s by importVm.state.collectAsStateWithLifecycle()
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val c = AppDesign.colors

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = runCatching {
                ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur ->
                    if (cur.moveToFirst()) cur.getString(0) else null
                }
            }.getOrNull() ?: "statement.csv"
            importVm.load(uri, name)
        }
    }
    val mimeTypes = arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/csv", "application/vnd.ms-excel", "application/octet-stream")

    val newCount = s.candidates.count { !it.alreadyImported }
    val dupCount = s.candidates.count { it.alreadyImported }
    val possible = s.candidates.count { it.possibleDuplicate && !it.alreadyImported }
    val headerOptions = listOf(NONE) + s.headers.mapIndexed { i, h -> "${i + 1}: ${h.ifBlank { "(blank)" }}" }
    fun label(idx: Int?) = idx?.let { headerOptions.getOrNull(it + 1) } ?: NONE
    fun pick(field: String): (String) -> Unit = { choice -> importVm.setColumn(field, headerOptions.indexOf(choice).takeIf { it > 0 }?.minus(1)) }
    var showErrors by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (s.done != null) {
            item {
                AppCard(Modifier.fillMaxWidth(), tint = c.income) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Imported ${s.done} entries", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (s.queuedOffline) Text("The server didn't answer yet (you may be offline). The entries are saved on this phone and will sync when you're back online.")
                        else Text("They now appear in Transactions and in your balances.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppButton(onClick = { importVm.reset(); onFinished() }) { Text("Done") }
                            AppOutlinedButton(onClick = { importVm.reset() }) { Text("Import another file") }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Import a bank statement", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Download a CSV statement from your bank's website or app (usually under Statements or Download), then choose the file here. " +
                            "You review everything before it is saved. Importing the same file twice does not create duplicates.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DropdownField("Import into account", summaries.firstOrNull { it.account.id == s.accountId }?.account?.name ?: "Default account",
                        summaries.map { it.account.name }, { n -> summaries.firstOrNull { it.account.name == n }?.let { importVm.setAccount(it.account.id) } })
                    AppButton(onClick = { picker.launch(mimeTypes) }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (s.loaded) "Choose a different file" else "Choose CSV file")
                    }
                    if (s.busy) Text("Working…")
                    s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }

        if (s.loaded) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Columns in ${s.fileName}", style = MaterialTheme.typography.titleMedium)
                        Text("Check that each column was found correctly.", style = MaterialTheme.typography.bodySmall)
                        DropdownField("Date", label(s.map.date), headerOptions, pick("date"))
                        DropdownField("Description", label(s.map.description), headerOptions, pick("description"))
                        DropdownField("Debit / withdrawal (money out)", label(s.map.debit), headerOptions, pick("debit"))
                        DropdownField("Credit / deposit (money in)", label(s.map.credit), headerOptions, pick("credit"))
                        DropdownField("Amount (if one column)", label(s.map.amount), headerOptions, pick("amount"))
                        DropdownField("Dr/Cr or type column", label(s.map.type), headerOptions, pick("type"))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppFilterChip(s.dateOrder == DateOrder.DAY_FIRST, { importVm.setDateOrder(DateOrder.DAY_FIRST) }, { Text("Day / Month") })
                            AppFilterChip(s.dateOrder == DateOrder.MONTH_FIRST, { importVm.setDateOrder(DateOrder.MONTH_FIRST) }, { Text("Month / Day") })
                        }
                        if (s.ambiguousDates) Text("Dates like 03/04/2025 can be read two ways. Check the preview, and switch the order above if they look wrong.",
                            color = c.warning, style = MaterialTheme.typography.bodySmall)
                        if (s.map.amount != null && s.map.debit == null && s.map.credit == null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(s.invertSign, { importVm.setInvert(it) })
                                Text("Positive amounts are spending (credit card statements)", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        if (s.loaded && s.candidates.isEmpty() && !s.busy && s.error == null) {
            item { EmptyState("No usable rows", "Pick the Date column and either Debit and Credit, or Amount.") }
        }

        if (s.candidates.isNotEmpty()) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Preview", style = MaterialTheme.typography.titleMedium)
                        Text("$newCount new · $dupCount already imported" + (if (possible > 0) " · $possible may duplicate something you typed" else ""))
                        if (s.rowErrors.isNotEmpty()) {
                            TextButton(onClick = { showErrors = !showErrors }) { Text("${plural(s.rowErrors.size, "row")} skipped (tap to ${if (showErrors) "hide" else "see why"})") }
                            if (showErrors) s.rowErrors.take(20).forEach { Text("Line ${it.line}: ${it.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppOutlinedButton(onClick = { importVm.selectAllNew(true) }) { Text("Select all new") }
                            AppOutlinedButton(onClick = { importVm.selectAllNew(false) }) { Text("Select none") }
                        }
                        AppButton(
                            onClick = { importVm.commit() }, enabled = s.selected.isNotEmpty() && !s.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (s.busy) "Importing…" else "Import ${s.selected.size} entries") }
                    }
                }
            }
            items(s.candidates, key = { it.id }) { cand ->
                val checked = cand.id in s.selected
                val category = s.categoryOverrides[cand.id] ?: cand.category
                AppCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { importVm.toggle(cand.id) }.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked, null)
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(cand.row.description.ifBlank { "(no description)" }, maxLines = 2, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(cand.row.date.pretty(), category,
                                    if (cand.alreadyImported) "Already imported" else if (cand.possibleDuplicate) "May duplicate an entry" else null).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (cand.alreadyImported || cand.possibleDuplicate) c.warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text((if (cand.row.isExpense) "−" else "+") + Money.format(cand.row.amount),
                            color = if (cand.row.isExpense) c.expense else c.income, fontWeight = FontWeight.SemiBold)
                    }
                    if (checked) {
                        Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
                            DropdownField("Category", category, categories, { importVm.setCategory(cand.id, it) })
                        }
                    }
                }
            }
        }
    }
}
