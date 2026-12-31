// app/src/main/java/com/nerdants/financetracker/ui/main/MainScaffold.kt   (REPLACE)
// Includes the earlier contacts/habits edits, plus the new Search / Trends / Goals / Recurring / Import sub-sections,
// money habits on the Habits tab, and App lock + reminder settings.
package com.nerdants.financetracker.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nerdants.financetracker.data.model.Totals
import com.nerdants.financetracker.data.model.isDebtLinked
import com.nerdants.financetracker.ui.capture.CaptureScreen
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.Features
import com.nerdants.financetracker.FinanceApp
import com.nerdants.financetracker.data.model.Goal
import com.nerdants.financetracker.domain.finance.Reminders
import com.nerdants.financetracker.domain.security.AppLockPolicy
import com.nerdants.financetracker.security.DeviceAuth
import com.nerdants.financetracker.security.findActivity
import com.nerdants.financetracker.security.rememberAppLock
import com.nerdants.financetracker.ui.contacts.ContactsViewModel
import com.nerdants.financetracker.ui.contactsViewModelFactory
import com.nerdants.financetracker.ui.debts.DebtsHost
import com.nerdants.financetracker.ui.habits.HabitsScreen
import com.nerdants.financetracker.ui.habits.HabitsViewModel
import com.nerdants.financetracker.ui.habitsViewModelFactory
import com.nerdants.financetracker.ui.planner.DashboardHost
import com.nerdants.financetracker.ui.planner.MoneyHabitsCard
import com.nerdants.financetracker.ui.planner.MoneyHost
import com.nerdants.financetracker.ui.planner.PlannerViewModel
import com.nerdants.financetracker.ui.planner.plannerViewModelFactory
import com.nerdants.financetracker.work.ReminderPrefs
import androidx.fragment.app.FragmentActivity
import com.nerdants.financetracker.ui.theme.LocalThemeController
import com.nerdants.financetracker.ui.theme.ThemeMode
import com.nerdants.financetracker.util.Money

private const val TAB_DASHBOARD = 0
private const val TAB_ADD = 1
private const val TAB_ACCOUNTS = 2
private const val TAB_DEBTS = 3
private const val TAB_HABITS = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(vm: MainViewModel, onSignOut: () -> Unit) {
    val ctx = LocalContext.current
    val container = (ctx.applicationContext as FinanceApp).container
    val habitsVm: HabitsViewModel = viewModel(factory = habitsViewModelFactory(container))
    val contactsVm: ContactsViewModel = viewModel(factory = contactsViewModelFactory(container, vm.debtItems))
    val planner: PlannerViewModel = viewModel(factory = plannerViewModelFactory(vm))
    val c = AppDesign.colors
    val cs = MaterialTheme.colorScheme
    val totals by vm.allTotals.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val plannerMessage by planner.message.collectAsStateWithLifecycle()
    val goals by planner.goals.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(TAB_DASHBOARD) }
    var menu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }
    LaunchedEffect(plannerMessage) { plannerMessage?.let { snackbar.showSnackbar(it); planner.clearMessage() } }
    LaunchedEffect(Unit) { habitsVm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(Unit) { contactsVm.messages.collect { snackbar.showSnackbar(it) } }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppBox(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                strong = true
            ) {
                Column {
                    TopAppBar(
                        title = { Text("Finance Tracker") },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent,
                            titleContentColor = cs.onSurface,
                            actionIconContentColor = cs.onSurface
                        ),
                        actions = {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                            MainMenu(
                                expanded = menu, onDismiss = { menu = false },
                                onSettings = { showSettings = true }, onReport = { vm.sendMonthlyReport() }, onSignOut = onSignOut
                            )
                        }
                    )
                    // Money summary is pinned on every finance screen; hidden on the unrelated Habits tab.
                    if (tab != TAB_HABITS) SummaryRow(totals)
                }
            }
        },
        bottomBar = {
            AppBox(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                strong = true
            ) {
                NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
                    val itemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = cs.onPrimaryContainer,
                        selectedTextColor = cs.onSurface,
                        indicatorColor = cs.primaryContainer,          // solid pill
                        unselectedIconColor = cs.onSurfaceVariant,
                        unselectedTextColor = cs.onSurfaceVariant
                    )
                    NavigationBarItem(selected = tab == TAB_DASHBOARD, onClick = { tab = TAB_DASHBOARD }, colors = itemColors,
                        icon = { Icon(Icons.Default.Home, null) }, label = { Text("Dashboard") })
                    NavigationBarItem(selected = tab == TAB_ADD, onClick = { tab = TAB_ADD }, colors = itemColors,
                        icon = { Icon(Icons.Default.Add, null) }, label = { Text("Add") })
                    NavigationBarItem(selected = tab == TAB_ACCOUNTS, onClick = { tab = TAB_ACCOUNTS }, colors = itemColors,
                        icon = { Icon(Icons.Default.AccountBox, null) }, label = { Text("Accounts") })
                    NavigationBarItem(selected = tab == TAB_DEBTS, onClick = { tab = TAB_DEBTS }, colors = itemColors,
                        icon = { Icon(Icons.Default.Person, null) }, label = { Text("Debts") })
                    NavigationBarItem(selected = tab == TAB_HABITS, onClick = { tab = TAB_HABITS }, colors = itemColors,
                        icon = { Icon(Icons.Default.CheckCircle, null) }, label = { Text("Habits") })
                }
            }
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = cs.surfaceContainerHigh,
                    contentColor = cs.onSurface,
                    actionColor = cs.primary
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                TAB_DASHBOARD -> DashboardHost(vm, onEdit = { t ->
                    if (t.isDebtLinked) {
                        // debt entries are managed on the Debts tab so balances and debt records stay in sync
                        vm.postMessage("This entry belongs to a debt. Manage it on the Debts tab.")
                        tab = TAB_DEBTS
                    } else {
                        vm.startEdit(t); tab = TAB_ADD
                    }
                })
                TAB_ADD -> CaptureScreen(vm, goals)
                TAB_ACCOUNTS -> MoneyHost(vm, planner)
                TAB_DEBTS -> DebtsHost(vm, contactsVm)
                else -> Column(Modifier.fillMaxSize()) {
                    MoneyHabitsCard(vm, planner)
                    Box(Modifier.weight(1f)) { HabitsScreen(habitsVm) }
                }
            }
        }
    }

    if (showSettings) SettingsDialog(onDismiss = { showSettings = false })
}

@Composable
internal fun MainMenu(expanded: Boolean, onDismiss: () -> Unit, onSettings: () -> Unit, onReport: () -> Unit, onSignOut: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Settings") }, onClick = { onDismiss(); onSettings() })
        if (Features.CLOUD_FUNCTIONS)
            DropdownMenuItem(text = { Text("Send monthly report") }, onClick = { onDismiss(); onReport() })
        DropdownMenuItem(text = { Text("Sign out") }, onClick = { onDismiss(); onSignOut() })
    }
}

@Composable
private fun SettingsDialog(onDismiss: () -> Unit) {
    val controller = LocalThemeController.current
    val ctx = LocalContext.current
    val activity = ctx.findActivity() as? FragmentActivity
    val lock = rememberAppLock()
    val lockOn by lock.enabled.collectAsStateWithLifecycle()
    val grace by lock.graceSeconds.collectAsStateWithLifecycle()
    val reminders = remember { ReminderPrefs(ctx) }
    var remindOn by remember { mutableStateOf(reminders.enabled) }
    var lead by remember { mutableIntStateOf(reminders.leadDays) }
    var note by remember { mutableStateOf<String?>(null) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Theme", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        AppFilterChip(selected = controller.mode == m, onClick = { controller.updateMode(m) }, label = { Text(m.label) })
                    }
                }

                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Switch(checked = lockOn, onCheckedChange = { want ->
                        if (activity == null) {
                            note = "App lock isn't available on this screen."
                        } else if (!DeviceAuth.isAvailable(ctx)) {
                            note = "Set up a fingerprint, PIN or pattern in your phone's Settings first."
                        } else {
                            // Turning it on or off needs the phone's own check, so a borrowed unlocked app can't switch it off.
                            DeviceAuth.prompt(activity, if (want) "Turn on app lock" else "Turn off app lock", "Confirm it's you",
                                onSuccess = { lock.setEnabled(want); note = null }, onFailure = { note = it })
                        }
                    })
                    Column {
                        Text("App lock", style = MaterialTheme.typography.labelLarge)
                        Text("Ask for fingerprint, face or screen lock when opening the app. Also hides the app in recent apps and blocks screenshots.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (lockOn) {
                    Text("Lock", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLockPolicy.GRACE_OPTIONS.forEach { sec ->
                            AppFilterChip(selected = grace == sec, onClick = { lock.setGrace(sec) },
                                label = { Text(when (sec) { 0 -> "Right away"; 30 -> "30 seconds"; else -> "5 minutes" }) })
                        }
                    }
                }

                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Switch(checked = remindOn, onCheckedChange = { remindOn = it; reminders.enabled = it })
                    Column {
                        Text("Bill and due-date reminders", style = MaterialTheme.typography.labelLarge)
                        Text("Recurring bills and debts that are due. Checked about 09:00 every day and when you open the app.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (remindOn) {
                    Text("Remind me", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Reminders.LEAD_OPTIONS.forEach { d ->
                            AppFilterChip(selected = lead == d, onClick = { lead = d; reminders.leadDays = d },
                                label = { Text(when (d) { 0 -> "On the day"; 1 -> "1 day before"; 7 -> "1 week before"; else -> "$d days before" }) })
                        }
                    }
                }
                note?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun SummaryRow(t: Totals) {
    val c = AppDesign.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryCard("Income", t.income, c.income, c.income, Modifier.weight(1f))
        SummaryCard("Expenses", t.expense, c.expense, c.expense, Modifier.weight(1f))
        val balanceColor = if (t.balance < 0) c.expense else MaterialTheme.colorScheme.onSurface
        SummaryCard("Balance", t.balance, MaterialTheme.colorScheme.primary, balanceColor, Modifier.weight(1f))
    }
}

@Composable
private fun SummaryCard(label: String, value: Double, tint: Color, valueColor: Color, modifier: Modifier) {
    AppCard(modifier, tint = tint) {
        Column(Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Money.formatWhole(value), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, color = valueColor
            )
        }
    }
}
