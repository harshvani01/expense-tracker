package com.harshvani.expensetracker.ui

import android.app.Activity
import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harshvani.expensetracker.Access
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import com.harshvani.expensetracker.notifications.NotificationAccess
import com.harshvani.expensetracker.payments.Source
import com.harshvani.expensetracker.sms.SmsAccess
import com.harshvani.expensetracker.sms.hasServiceSmsPermission
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.Date

/** A place the app looks for payments: whether the user wants it to, and whether Android allows it. */
private class SourceState(val source: Source, private val activity: Activity, access: MutableState<Access>) {
    var isOn by mutableStateOf(source.isOn(activity))
        private set
    var access by access

    val isActive get() = isOn && access == Access.GRANTED
    val needsAccess get() = isOn && access != Access.GRANTED

    fun turn(on: Boolean) {
        source.turn(on, activity)
        isOn = on
    }

    /** Notices changes the user made in Android's settings. */
    fun refresh() {
        if (source.isGranted(activity)) access = Access.GRANTED else if (access == Access.GRANTED) access = Access.NOT_ASKED
    }
}

private fun Source.isGranted(activity: Activity): Boolean = when (this) {
    Source.SMS -> SmsAccess.isGranted(activity)
    Source.NOTIFICATIONS -> NotificationAccess.isGranted(activity)
}

@Composable
private fun rememberSourceState(source: Source, activity: Activity): SourceState {
    val access = rememberSaveable { mutableStateOf(if (source.isGranted(activity)) Access.GRANTED else Access.NOT_ASKED) }
    return remember { SourceState(source, activity, access) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(viewModel: ExpensesViewModel = viewModel()) {
    val activity = checkNotNull(LocalActivity.current)
    val sms = rememberSourceState(Source.SMS, activity)
    val notifications = rememberSourceState(Source.NOTIFICATIONS, activity)

    val smsRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        sms.access = SmsAccess.afterRequest(activity)
    }
    val notificationRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        notifications.access = NotificationAccess.afterRequest(activity)
    }
    val requestSms = { smsRequest.launch(SmsAccess.PERMISSIONS) }
    val requestNotifications = { NotificationAccess.request(activity) { notificationRequest.launch(it) } }

    // Also runs when the user returns from Settings, so a change made there shows up straight away.
    LifecycleResumeEffect(sms.isOn) {
        sms.refresh()
        notifications.refresh()
        if (sms.isActive) viewModel.addMissedPayments()
        onPauseOrDispose {}
    }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(viewModel.justAdded) {
        val added = viewModel.justAdded
        if (added > 0) {
            snackbar.showSnackbar(if (added == 1) "Added 1 payment from your messages" else "Added $added payments from your messages")
            viewModel.justAdded = 0
        }
    }

    val state = viewModel.state.collectAsStateWithLifecycle().value ?: return
    var filter by rememberSaveable { mutableStateOf<Category?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }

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

    if (!state.hasHistory && !sms.isActive && !notifications.isActive && (sms.isOn || notifications.isOn)) {
        Welcome(onAdd = { adding = true }) {
            if (sms.isOn) Card(Modifier.fillMaxWidth()) { SmsAccessPrompt(sms.access, requestSms, Modifier.padding(16.dp)) }
            if (notifications.isOn) {
                Card(Modifier.fillMaxWidth()) {
                    NotificationAccessPrompt(notifications.access, requestNotifications, Modifier.padding(16.dp))
                }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(state.month.label()) },
                navigationIcon = {
                    IconButton({ filter = null; viewModel.changeMonth(-1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month")
                    }
                },
                actions = {
                    IconButton({ filter = null; viewModel.changeMonth(1) }, enabled = state.month < YearMonth.now()) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
                    }
                    Menu(activity, listOf(sms, notifications)) { source ->
                        source.turn(!source.isOn)
                        // The prompt for it is at the top of the list.
                        if (source.needsAccess) scope.launch { listState.animateScrollToItem(0) }
                    }
                },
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
                listState = listState,
                // Shows everything again once the last expense of that category has been deleted.
                filter = filter.takeIf { category -> state.expenses.any { it.category == category } },
                onFilter = { filter = it },
                onOpen = { openId = it.id },
                header = {
                    // One at a time, so that the expenses stay in view.
                    if (sms.needsAccess) {
                        Card(Modifier.fillMaxWidth()) {
                            SmsAccessPrompt(sms.access, requestSms, Modifier.padding(16.dp), onSkip = { sms.turn(false) })
                        }
                    } else if (notifications.needsAccess) {
                        Card(Modifier.fillMaxWidth()) {
                            NotificationAccessPrompt(
                                access = notifications.access,
                                onRequest = requestNotifications,
                                modifier = Modifier.padding(16.dp),
                                onSkip = { notifications.turn(false) },
                            )
                        }
                    }
                },
                empty = { EmptyMonth(state, viewModel.messagesScanned, readsSms = sms.isActive, readsNotifications = notifications.isActive) },
            )
        }
    }
}

@Composable
private fun Menu(activity: Activity, sources: List<SourceState>, onToggle: (SourceState) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<ThemeChoice?>(null) }

    // Changing the theme can restart the activity. If the menu is still closing at that moment, older
    // Android versions leave its invisible window on top, so wait until the app has the focus back.
    val window = LocalWindowInfo.current
    LaunchedEffect(chosen) {
        val choice = chosen ?: return@LaunchedEffect
        snapshotFlow { window.isWindowFocused }.first { it }
        choice.applyTo(activity)
    }

    Box {
        IconButton({ open = true }) { Icon(Icons.Filled.MoreVert, "Menu") }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            MenuTitle("Read payments from")
            sources.forEach { source ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(source.source.label)
                            if (source.needsAccess) Text("Needs access", style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    onClick = {
                        onToggle(source)
                        if (source.needsAccess) open = false
                    },
                    modifier = Modifier.semantics {
                        role = Role.Switch
                        toggleableState = ToggleableState(source.isOn)
                    },
                    trailingIcon = { Switch(source.isOn, onCheckedChange = null) },
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            MenuTitle("Theme")
            val current = ThemeChoice.current(activity)
            ThemeChoice.entries.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice.label) },
                    onClick = {
                        open = false
                        chosen = choice
                    },
                    trailingIcon = { if (choice == current) Icon(Icons.Filled.Check, "Selected") },
                )
            }
        }
    }
}

@Composable
private fun MenuTitle(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
                Text("Choose one or both. You can change this later in the ⋮ menu.")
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
            else -> Text("No expenses yet. Add one by hand, or let the app find your payments in the ⋮ menu.")
        }
    }
}

@Composable
private fun ExpenseList(
    state: ExpensesState,
    listState: LazyListState,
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
    LazyColumn(Modifier.fillMaxSize(), listState, PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp)) {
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
