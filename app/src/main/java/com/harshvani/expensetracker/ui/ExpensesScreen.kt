package com.harshvani.expensetracker.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import com.harshvani.expensetracker.sms.hasServiceSmsPermission
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(viewModel: ExpensesViewModel, sms: SourceState, notifications: SourceState, onOpenSettings: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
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
        Welcome(onAdd = { adding = true }) { sources.filter { it.isOn }.forEach { AccessCard(it) } }
        return
    }

    Scaffold(
        topBar = {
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
            ExpenseList(
                state = state,
                // Shows everything again once the last expense of that category has been deleted.
                filter = filter.takeIf { category -> state.expenses.any { it.category == category } },
                onFilter = { filter = it },
                onOpen = { openId = it.id },
                header = {
                    // One at a time, so that the expenses stay in view.
                    sources.find { it.needsAccess }?.let { AccessCard(it, onSkip = { it.turn(false) }) }
                },
                empty = { EmptyMonth(state, viewModel.messagesScanned, readsSms = sms.isActive, readsNotifications = notifications.isActive) },
            )
        }
    }
}

@Composable
private fun Welcome(onAdd: () -> Unit, choices: @Composable () -> Unit) {
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How should the app find your payments?", style = MaterialTheme.typography.headlineSmall)
                Text("Choose one or both. You can change this later in the settings.")
            }
            choices()
            TextButton(onAdd) { Text("Or add expenses by hand") }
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

@Composable
private fun ExpenseList(
    state: ExpensesState,
    filter: Category?,
    onFilter: (Category?) -> Unit,
    onOpen: (Expense) -> Unit,
    header: @Composable () -> Unit,
    empty: @Composable () -> Unit,
) {
    val days = remember(state, filter) {
        state.expenses.filter { filter == null || it.category == filter }.groupBy { it.time.toLocalDate() }
    }
    // The space at the bottom keeps the last expense clear of the Add button.
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp)) {
        item { header() }
        if (state.expenses.isEmpty()) {
            item { empty() }
            return@LazyColumn
        }
        item {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 16.dp)) {
                Text("Spent", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatRupees(state.spentPaise), style = MaterialTheme.typography.displaySmall)
            }
        }
        items(state.byCategory, key = { it.category }) { total ->
            val selected = total.category == filter
            CategoryRow(total, state.spentPaise, selected) { onFilter(if (selected) null else total.category) }
        }
        if (filter != null) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Only ${filter.label}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton({ onFilter(null) }) { Text("Show all") }
                }
            }
        }
        days.forEach { (day, expenses) ->
            item(key = day.toEpochDay()) {
                Text(
                    day.label(),
                    Modifier.padding(start = 8.dp, top = 24.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(expenses, key = { "expense-${it.id}" }) { ExpenseRow(it) { onOpen(it) } }
        }
    }
}

@Composable
private fun CategoryRow(total: CategoryTotal, spentPaise: Long, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(background)
            .clickable(onClickLabel = if (selected) "Show all" else "Show only ${total.category.label}", onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row {
            Text("${total.category.emoji}  ${total.category.label}", Modifier.weight(1f))
            Text(formatRupees(total.amountPaise))
        }
        if (total.category.isSpending) {
            val share = total.amountPaise.toFloat() / spentPaise
            LinearProgressIndicator({ share }, Modifier.fillMaxWidth().clearAndSetSemantics {}, drawStopIndicator = {})
        } else {
            Text(
                "Not counted as spending",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onClick: () -> Unit) {
    val context = LocalContext.current
    val detail = if (expense.isManual) "Added by hand" else DateFormat.getTimeFormat(context).format(Date(expense.time))
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(expense.category.emoji, Modifier.clearAndSetSemantics {})
        }
        Column(Modifier.weight(1f)) {
            Text(expense.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${expense.category.label} · $detail",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            formatRupees(expense.amountPaise),
            style = MaterialTheme.typography.titleMedium,
            color = if (expense.category.isSpending) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

val Expense.title: String
    get() = merchant ?: when {
        category == Category.CASH -> "Cash withdrawal"
        isManual -> category.label
        else -> "Payment"
    }
