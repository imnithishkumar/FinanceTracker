// app/src/main/java/com/nerdants/financetracker/ui/main/MainHeader.kt
package com.nerdants.financetracker.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.util.LoadState
import com.nerdants.financetracker.util.Money

/** Glossy balance card at the top. [balance] == null shows the app name (Habits tab). Grows with the font size. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainHeader(balance: Double?, load: LoadState, actions: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides AppDesign.colors.onAccent) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .glossyAccent(RoundedCornerShape(22.dp))
                .heightIn(min = 64.dp).padding(start = 18.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (balance == null) {
                Text("Finance Tracker", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            } else {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                    Text("Total balance", style = MaterialTheme.typography.labelMedium)
                    Text(
                        when (load) {
                            LoadState.READY -> Money.formatWhole(balance)
                            LoadState.LOADING -> "Loading…"
                            LoadState.ERROR -> "Not available"
                        },
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
                    )
                }
            }
            actions()
        }
    }
}

/** Shown instead of a money screen until its data has arrived. */
@Composable
internal fun LoadGate(load: LoadState, onRetry: () -> Unit, content: @Composable () -> Unit) {
    when (load) {
        LoadState.READY -> content()
        LoadState.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        LoadState.ERROR -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Couldn't load your money data", style = MaterialTheme.typography.titleMedium)
            Text("Check your connection. Nothing has been lost.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            AppButton(onClick = onRetry) { Text("Try again") }
        }
    }
}

@Composable
internal fun SignOutDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign out?") },
        text = { Text("You'll need your email and password to sign in again.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Exports the entries of the period chosen on the Dashboard. */
@Composable
internal fun ExportDialog(period: String, count: Int, onShare: () -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export transactions") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(period, fontWeight = FontWeight.SemiBold)
                Text(
                    if (count == 0) "There are no entries in this period. Choose another period on the Dashboard."
                    else "$count entr${if (count == 1) "y" else "ies"} as a CSV file. To change the period, use the Dashboard."
                )
                AppButton(onClick = onShare, enabled = count > 0, modifier = Modifier.fillMaxWidth()) { Text("Share CSV") }
                AppOutlinedButton(onClick = onSave, enabled = count > 0, modifier = Modifier.fillMaxWidth()) { Text("Save to Downloads") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
