// app/src/main/java/com/nerdants/financetracker/ui/main/MainHeader.kt
package com.nerdants.financetracker.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.data.sync.SyncNote
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.util.LoadState
import com.nerdants.financetracker.util.Money

/** The balance stands directly on the lights, as the largest text of the app. [balance] == null shows the app name (Habits tab). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainHeader(balance: Double?, load: LoadState, actions: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .heightIn(min = 72.dp).padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (balance == null) {
            Text("Finance Tracker", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        } else {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text("Total balance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when (load) {
                        LoadState.READY -> Money.formatWhole(balance)
                        LoadState.LOADING -> "Loading…"
                        LoadState.ERROR -> "Not available"
                    },
                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Bold
                )
            }
        }
        Box(Modifier.size(48.dp).glass(CircleShape), contentAlignment = Alignment.Center) { actions() }
    }
}

/** One quiet line under the balance, only while something is worth knowing. Screen readers hear it when it changes. */
@Composable
internal fun SyncLine(note: SyncNote) {
    var last by remember { mutableStateOf(note) }                    // keeps the words while the line folds away
    if (note != SyncNote.None) last = note
    AnimatedVisibility(note != SyncNote.None) {
        val c = AppDesign.colors
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp).glass(RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (last) {
                is SyncNote.Uploading -> CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                SyncNote.Saved -> Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = c.income)
                else -> Box(Modifier.size(10.dp).background(c.warning, CircleShape))
            }
            Text(last.text, style = MaterialTheme.typography.bodyMedium, color = c.text)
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

/** [waiting]: changes that are not in the account yet. Firestore keeps them for this user, so signing in again sends them. */
@Composable
internal fun SignOutDialog(waiting: Int = 0, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign out?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (waiting > 0) Text(
                    "${SyncNote.changes(waiting)} not uploaded yet. Connect to the internet first if you can. Otherwise they stay on this phone " +
                        "and upload after you sign in here again. Uninstalling the app or clearing its data would lose them.",
                    color = AppDesign.colors.warning
                )
                Text("You'll need your email and password to sign in again.")
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(if (waiting > 0) "Sign out anyway" else "Sign out") } },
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
