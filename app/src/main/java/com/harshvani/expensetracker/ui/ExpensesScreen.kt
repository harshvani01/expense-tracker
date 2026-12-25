package com.harshvani.expensetracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import com.harshvani.expensetracker.sms.hasServiceSmsPermission
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** The pages about a month. The user swipes between them. */
private enum class Page(val label: String) {
    SUMMARY("Summary"),
    TRANSACTIONS("Transactions"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    viewModel: ExpensesViewModel,
    snackbar: SnackbarHostState,
    sms: SourceState,
    notifications: SourceState,
    onImport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        snapshotFlow { viewModel.justAdded }.filter { it > 0 }.collect { added ->
            viewModel.justAdded = 0
            snackbar.showSnackbar(if (added == 1) "Added 1 payment from your messages" else "Added $added payments from your messages")
        }
    }

    val state = viewModel.state.collectAsStateWithLifecycle().value ?: return
    var filter by rememberSaveable { mutableStateOf<Category?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pickingMonth by rememberSaveable { mutableStateOf(false) }

    fun save(expense: Expense) {
        filter = null
        viewModel.save(expense)
    }

    fun delete(expense: Expense) {
        viewModel.delete(expense)
        scope.launch {
            val result = snackbar.showSnackbar("Expense deleted", "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) viewModel.save(expense)
        }
    }

    if (adding) {
        ManualExpenseSheet(null, viewModel::suggestCategory, onDismiss = { adding = false }, onSave = ::save)
    }
    state.expenses.find { it.id == openId }?.let { expense ->
        if (expense.isManual) {
            ManualExpenseSheet(
                expense = expense,
                suggestCategory = viewModel::suggestCategory,
                onDismiss = { openId = null },
                onSave = ::save,
                onDelete = { delete(expense) },
            )
        } else {
            ExpenseSheet(
                expense = expense,
                onDismiss = { openId = null },
                onSave = { category, forWholeMerchant -> viewModel.setCategory(expense, category, forWholeMerchant) },
                onDelete = { delete(expense) },
            )
        }
    }

    if (pickingMonth) {
        MonthPicker(
            shown = state.month,
            onPick = {
                filter = null
                viewModel.showMonth(it)
                pickingMonth = false
            },
            onDismiss = { pickingMonth = false },
        )
    }

    val sources = listOf(sms, notifications)
    if (!state.hasHistory && sources.none { it.isActive } && sources.any { it.isOn }) {
        Welcome(snackbar, onAdd = { adding = true }, onImport) { sources.filter { it.isOn }.forEach { AccessCard(it) } }
        return
    }

    val pager = rememberPagerState { Page.entries.size }
    fun show(page: Page) {
        scope.launch { pager.animateScrollToPage(page.ordinal) }
    }
    BackHandler(pager.currentPage != Page.SUMMARY.ordinal) { show(Page.SUMMARY) }
    LaunchedEffect(pager) {
        // Back at the summary, the choice of a category is over.
        snapshotFlow { pager.currentPage == Page.SUMMARY.ordinal && !pager.isScrollInProgress }
            .filter { it }
            .collect { filter = null }
    }

    Scaffold(
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = {
                        MonthSwitcher(
                            month = state.month,
                            onChange = {
                                filter = null
                                viewModel.changeMonth(it)
                            },
                            onOpenPicker = { pickingMonth = true },
                        )
                    },
                    // As wide as the button on the other side, which puts the month in the middle of the screen.
                    navigationIcon = { Spacer(Modifier.size(48.dp)) },
                    actions = { IconButton(onOpenSettings) { Icon(Icons.Filled.Settings, "Settings") } },
                )
                PrimaryTabRow(pager.currentPage) {
                    Page.entries.forEach { page ->
                        Tab(
                            selected = page.ordinal == pager.currentPage,
                            onClick = { show(page) },
                            text = { Text(page.label) },
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton({ adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("Add expense", Modifier.padding(start = 8.dp))
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (viewModel.isScanning && viewModel.messagesScanned == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            val empty = @Composable {
                EmptyMonth(state, viewModel.messagesScanned, readsSms = sms.isActive, readsNotifications = notifications.isActive)
            }
            // Shows everything again once the last expense of that category has been deleted.
            val category = filter.takeIf { category -> state.expenses.any { it.category == category } }
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                // The keys make a page start at the top when it shows something else.
                when (Page.entries[page]) {
                    Page.SUMMARY -> key(state.month) {
                        SummaryPage(
                            state = state,
                            onPick = {
                                filter = it
                                show(Page.TRANSACTIONS)
                            },
                            // One at a time, so that the summary stays in view.
                            header = { sources.find { it.needsAccess }?.let { AccessCard(it, onSkip = { it.turn(false) }) } },
                            empty = empty,
                        )
                    }
                    Page.TRANSACTIONS -> key(state.month, category) {
                        TransactionsPage(state, category, onShowAll = { filter = null }, onOpen = { openId = it.id }, empty = empty)
                    }
                }
            }
        }
    }
}

@Composable
private fun Welcome(snackbar: SnackbarHostState, onAdd: () -> Unit, onImport: () -> Unit, choices: @Composable () -> Unit) {
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How should the app find your payments?", style = MaterialTheme.typography.headlineSmall)
                Text("Choose one or both. You can change this later in the settings.")
            }
            choices()
            Column {
                TextButton(onAdd) { Text("Or add expenses by hand") }
                TextButton(onImport) { Text("Used the app before? Import your expenses") }
            }
        }
    }
}

@Composable
private fun EmptyMonth(state: ExpensesState, messagesScanned: Int?, readsSms: Boolean, readsNotifications: Boolean) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        when {
            state.hasHistory -> Text("No payments in ${state.month.label()}.")
            readsSms && messagesScanned == null -> Text("Looking for payments in your messages…")
            readsSms -> {
                Text("No payments found yet. Messages checked: $messagesScanned. New payments will show up here on their own.")
                if (hasServiceSmsPermission) ServiceSmsPrompt()
            }
            readsNotifications -> Text("No payments yet. New ones will show up here on their own.")
            else -> Text("No expenses yet. Add one by hand, or turn on SMS or notifications in the settings.")
        }
    }
}
