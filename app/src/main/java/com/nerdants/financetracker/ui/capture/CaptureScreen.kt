// app/src/main/java/com/nerdants/financetracker/ui/capture/CaptureScreen.kt
package com.nerdants.financetracker.ui.capture

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.TxType
import com.nerdants.financetracker.ui.components.AddCategoryDialog
import com.nerdants.financetracker.ui.components.ClickableField
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Validators
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(vm: MainViewModel) {
    val categories by vm.categories.collectAsStateWithLifecycle()

    var amount by rememberSaveable { mutableStateOf("") }
    var isIncome by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf("") }
    var epochDay by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var note by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showNewCat by remember { mutableStateOf(false) }

    val parsed = Validators.amountOrNull(amount)
    val amountErr = if (submitted && parsed == null) "Enter an amount greater than 0" else null
    val catErr = submitted && category.isBlank()
    val date = LocalDate.ofEpochDay(epochDay)

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("New transaction", style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !isIncome, onClick = { isIncome = false }, label = { Text("Expense") })
            FilterChip(selected = isIncome, onClick = { isIncome = true }, label = { Text("Income") })
        }

        OutlinedTextField(
            value = amount,
            onValueChange = { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) amount = v },
            label = { Text("Amount") }, singleLine = true, isError = amountErr != null,
            supportingText = { amountErr?.let { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        DropdownField(
            label = "Category", value = category, options = categories,
            onSelect = { category = it }, isError = catErr,
            onAddNew = { showNewCat = true }
        )
        if (catErr) Text("Choose a category", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        ClickableField("Date", date.format(DateTimeFormatter.ofPattern("d MMM yyyy")), { showDate = true })

        OutlinedTextField(
            value = note, onValueChange = { if (it.length <= 200) note = it },
            label = { Text("Note (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                submitted = true
                if (parsed != null && category.isNotBlank()) {
                    vm.addTransaction(parsed, if (isIncome) TxType.INCOME else TxType.EXPENSE, category, date, note)
                    amount = ""; note = ""; submitted = false
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Save") }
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
