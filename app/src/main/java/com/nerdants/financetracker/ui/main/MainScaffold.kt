// app/src/main/java/com/nerdants/financetracker/ui/main/MainScaffold.kt   (REPLACE)
// Includes the earlier contacts/habits edits, plus the new Search / Trends / Goals / Recurring / Import sub-sections,
// money habits on the Habits tab, and App lock + reminder settings.
package com.nerdants.financetracker.ui.main

import androidx.compose.animation.AnimatedVisibility
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.data.model.isDebtLinked
import com.nerdants.financetracker.data.model.isTransfer
import com.nerdants.financetracker.ui.accounts.PayCardDialog
import com.nerdants.financetracker.ui.capture.CaptureScreen
import com.nerdants.financetracker.data.sync.SyncNote
import com.nerdants.financetracker.data.sync.syncNotes
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.util.LoadState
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
import com.nerdants.financetracker.util.CsvExporter
import com.nerdants.financetracker.work.ReminderPrefs
import androidx.fragment.app.FragmentActivity
import com.nerdants.financetracker.ui.theme.LocalThemeController
import com.nerdants.financetracker.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest

private const val TAB_DASHBOARD = 0
private const val TAB_ADD = 1
private const val TAB_ACCOUNTS = 2
private const val TAB_DEBTS = 3
private const val TAB_HABITS = 4
private val TABS = listOf(
    "Home" to Icons.Default.Home, "Add" to Icons.Default.Add, "Accounts" to Icons.Default.AccountBox,
    "Debts" to Icons.Default.Person, "Habits" to Icons.Default.CheckCircle
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScaffold(vm: MainViewModel, onSignOut: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as FinanceApp
    val container = app.container
    val habitsVm: HabitsViewModel = viewModel(factory = habitsViewModelFactory(container))
    val contactsVm: ContactsViewModel = viewModel(factory = contactsViewModelFactory(container, vm.debtItems))
    val planner: PlannerViewModel = viewModel(factory = plannerViewModelFactory(vm))
    val cs = MaterialTheme.colorScheme
    val totalBalance by vm.totalBalance.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val plannerMessage by planner.message.collectAsStateWithLifecycle()
    val goals by planner.goals.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(TAB_DASHBOARD) }
    var menu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var billPayment by remember { mutableStateOf<Transaction?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val load by vm.loadState.collectAsStateWithLifecycle()
    val launchReady = LocalLaunchReady.current
    LaunchedEffect(load) { if (load != LoadState.LOADING) launchReady() }
    val waiting by app.pendingChanges.waiting.collectAsStateWithLifecycle()
    val syncNote by remember { syncNotes(app.network.online, app.pendingChanges.waiting) }.collectAsStateWithLifecycle(SyncNote.None)
    LaunchedEffect(Unit) {
        app.pendingChanges.resume()                        // the count of whoever signed in
        app.network.online.collectLatest { online ->       // people move to the account at the first chance
            if (online) try { container.movePeopleToCloud() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("People", "Not copied to the account yet", e) }
        }
    }
    val deletedBudget by vm.deletedBudget.collectAsStateWithLifecycle()

    // Back goes to the Dashboard first and only then leaves the app. Screens with their own Back step (People) win over this.
    fun open(next: Int) { vm.endEdit(); tab = next }       // an edit never stays open behind another tab
    BackHandler(enabled = tab != TAB_DASHBOARD) { open(TAB_DASHBOARD) }
    val tabStates = rememberSaveableStateHolder()          // keeps scroll position and search text per tab
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }
    LaunchedEffect(deletedBudget) {
        deletedBudget?.let { b ->
            val result = snackbar.showSnackbar("Budget removed", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) vm.undoDeleteBudget(b)
            vm.clearDeletedBudget(b)
        }
    }
    LaunchedEffect(plannerMessage) { plannerMessage?.let { snackbar.showSnackbar(it); planner.clearMessage() } }
    LaunchedEffect(Unit) { habitsVm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(Unit) { contactsVm.messages.collect { snackbar.showSnackbar(it) } }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val backdrop = rememberGlassBackdrop()
    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) { Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            // While an entry is typed the balance makes room, so the category stays in view on a small phone.
            val typing = tab == TAB_ADD && WindowInsets.isImeVisible
            Column(if (typing) Modifier.statusBarsPadding() else Modifier) { AnimatedVisibility(!typing) { Column {
                MainHeader(balance = if (tab == TAB_HABITS) null else totalBalance, load = load) {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                        MainMenu(
                            expanded = menu, onDismiss = { menu = false },
                            onSettings = { showSettings = true }, onExport = { showExport = true },
                            onReport = { vm.sendMonthlyReport() }, onSignOut = { confirmSignOut = true }
                        )
                    }
                }
                SyncLine(syncNote)
            } } }
        },
        bottomBar = {
            MainBottomBar(tab, onSelect = ::open)
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    data,
                    modifier = Modifier.padding(horizontal = 12.dp).panelGlass(RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    containerColor = Color.Transparent,
                    contentColor = cs.onSurface,
                    actionColor = cs.primary
                )
            }
        }
    ) { padding ->
        // The content runs on behind the tab bar, which shows it bent and blurred. LocalBarSpace keeps the end reachable.
        val sides = LocalLayoutDirection.current
        Box(
            Modifier.padding(start = padding.calculateStartPadding(sides), end = padding.calculateEndPadding(sides)).fillMaxSize()
                .glassSource(backdrop).padding(top = padding.calculateTopPadding()).consumeWindowInsets(padding)
        ) { CompositionLocalProvider(LocalBarSpace provides padding.calculateBottomPadding()) {
            tabStates.SaveableStateProvider(tab) { when (tab) {
                TAB_DASHBOARD -> LoadGate(load, vm::retryLoad) { DashboardHost(vm, onEdit = { t ->
                    if (t.isTransfer) billPayment = t
                    else if (t.isDebtLinked) {
                        // debt entries are managed on the Debts tab so balances and debt records stay in sync
                        vm.postMessage("This entry belongs to a debt. Manage it on the Debts tab.")
                        open(TAB_DEBTS)
                    } else {
                        vm.startEdit(t); tab = TAB_ADD
                    }
                }) }
                TAB_ADD -> CaptureScreen(vm, goals, onEditDone = { open(TAB_DASHBOARD) })
                TAB_ACCOUNTS -> LoadGate(load, vm::retryLoad) { MoneyHost(vm, planner) }
                TAB_DEBTS -> LoadGate(load, vm::retryLoad) { DebtsHost(vm, contactsVm) }
                else -> HabitsScreen(habitsVm, header = { MoneyHabitsCard(vm, planner) })
            } }
        } }
    } }

    billPayment?.let { t ->
        val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
        val card = summaries.firstOrNull { it.account.id == t.toAccountId }
        if (card != null) PayCardDialog(
            card, summaries, t.accountId, existing = t, onDismiss = { billPayment = null },
            onSave = { amount, fromId, date, note -> vm.saveCardPayment(t.id, t.toAccountId, fromId, amount, date, note); billPayment = null },
            onDelete = { vm.deleteTransaction(t.id); billPayment = null }
        )
    }
    if (showSettings) SettingsDialog(onDismiss = { showSettings = false })
    if (showExport) {
        val filter by vm.filter.collectAsStateWithLifecycle()
        val rangeTx by vm.rangeTransactions.collectAsStateWithLifecycle()
        ExportDialog(
            period = filter.label(), count = rangeTx.size,
            onShare = { showExport = false; CsvExporter.share(ctx, CsvExporter.build(rangeTx)) },
            onSave = {
                showExport = false
                val csv = CsvExporter.build(rangeTx)
                if (CsvExporter.saveToDownloads(ctx, csv)) vm.postMessage("Saved to Downloads")
                else CsvExporter.share(ctx, csv)          // Android 7-9: use the share sheet
            },
            onDismiss = { showExport = false }
        )
    }
    if (confirmSignOut) SignOutDialog(waiting, onDismiss = { confirmSignOut = false }, onConfirm = { confirmSignOut = false; onSignOut() })
}

/** A floating pill of refracting glass. Labels stay on one line: they grow only a little with the phone's text size. */
@Composable
internal fun MainBottomBar(tab: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 520.dp).fillMaxWidth().floatingGlass(CircleShape, corner = 34.dp).padding(5.dp)) {
            SlidingDropRow(TABS.size, tab, Modifier.fillMaxWidth()) { i, m ->
                val (label, icon) = TABS[i]
                val on = i == tab
                val color = if (on) cs.primary else cs.onSurface
                val source = remember { MutableInteractionSource() }
                Column(
                    m.weight(1f).heightIn(min = 58.dp)
                        .selectable(selected = on, role = Role.Tab, interactionSource = source, indication = null, onClick = { onSelect(i) })
                        .liquidPress(source),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                ) {
                    Icon(icon, null, tint = color)
                    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
                        Text(label, maxLines = 1, softWrap = false, color = color, style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun MainMenu(expanded: Boolean, onDismiss: () -> Unit, onSettings: () -> Unit, onExport: () -> Unit, onReport: () -> Unit, onSignOut: () -> Unit) {
    DropdownMenu(
        expanded = expanded, onDismissRequest = onDismiss, shape = RoundedCornerShape(22.dp), containerColor = AppDesign.colors.menu,
        tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(1.dp, AppDesign.colors.rimLow)
    ) {
        DropdownMenuItem(text = { Text("Settings") }, onClick = { onDismiss(); onSettings() })
        DropdownMenuItem(text = { Text("Export transactions") }, onClick = { onDismiss(); onExport() })
        if (Features.CLOUD_FUNCTIONS)
            DropdownMenuItem(text = { Text("Send monthly report") }, onClick = { onDismiss(); onReport() })
        DropdownMenuItem(text = { Text("Sign out") }, onClick = { onDismiss(); onSignOut() })
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
        fullHeight = true,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Theme", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        AppFilterChip(selected = controller.mode == m, onClick = { controller.updateMode(m) }, label = { Text(m.label) })
                    }
                }
                PalettePicker(controller.palette, controller::updatePalette)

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
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
