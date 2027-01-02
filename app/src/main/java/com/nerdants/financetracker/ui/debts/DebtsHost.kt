// app/src/main/java/com/nerdants/financetracker/ui/debts/DebtsHost.kt   (NEW)
package com.nerdants.financetracker.ui.debts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.ui.contacts.ContactsViewModel
import com.nerdants.financetracker.ui.contacts.PeopleScreen
import com.nerdants.financetracker.ui.design.GlassSections
import com.nerdants.financetracker.ui.main.MainViewModel

/** The Debts tab now has two sections: the debt list and the people list. */
@Composable
fun DebtsHost(vm: MainViewModel, contactsVm: ContactsViewModel) {
    var section by rememberSaveable { mutableIntStateOf(0) }            // 0 = Debts, 1 = People
    var presetContactId by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        GlassSections(listOf("Debts", "People"), section, { section = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Box(Modifier.weight(1f)) {
            if (section == 0) {
                DebtsScreen(vm, contactsVm, presetContactId, onPresetConsumed = { presetContactId = null })
            } else {
                PeopleScreen(contactsVm, onAddDebt = { id -> presetContactId = id; section = 0 })
            }
        }
    }
}
