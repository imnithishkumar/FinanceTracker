// app/src/main/java/com/example/financetracker/ui/main/MainScaffold.kt
package com.nerdants.financetracker.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.Totals
import com.nerdants.financetracker.ui.capture.CaptureScreen
import com.nerdants.financetracker.ui.dashboard.DashboardScreen
import com.nerdants.financetracker.util.Money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(vm: MainViewModel, onSignOut: () -> Unit) {
    val totals by vm.allTotals.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
    }

    // Android 13+ runtime permission for budget notifications
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        topBar = {
            // Shared top app bar: summary cards stay pinned on EVERY screen
            Column {
                TopAppBar(
                    title = { Text("Finance Tracker") },
                    actions = {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Send monthly report") },
                                onClick = { menu = false; vm.sendMonthlyReport() })
                            DropdownMenuItem(text = { Text("Sign out") },
                                onClick = { menu = false; onSignOut() })
                        }
                    }
                )
                SummaryRow(totals)
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Home, null) }, label = { Text("Dashboard") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Add, null) }, label = { Text("Add") })
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (tab == 0) DashboardScreen(vm) else CaptureScreen(vm)
        }
    }
}

@Composable
private fun SummaryRow(t: Totals) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryCard("Income", t.income, MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
        SummaryCard("Expenses", t.expense, MaterialTheme.colorScheme.errorContainer, Modifier.weight(1f))
        SummaryCard("Balance", t.balance, MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f),
            valueColor = if (t.balance < 0) MaterialTheme.colorScheme.error else Color.Unspecified)
    }
}

@Composable
private fun SummaryCard(
    label: String, value: Double, container: Color, modifier: Modifier,
    valueColor: Color = Color.Unspecified
) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                Money.formatWhole(value), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, color = valueColor
            )
        }
    }
}
