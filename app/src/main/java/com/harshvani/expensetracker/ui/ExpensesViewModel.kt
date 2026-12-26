package com.harshvani.expensetracker.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harshvani.expensetracker.AppLock
import com.harshvani.expensetracker.AutoBackup
import com.harshvani.expensetracker.ExpenseApp
import com.harshvani.expensetracker.data.Backup
import com.harshvani.expensetracker.data.Budget
import com.harshvani.expensetracker.data.BudgetUse
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import com.harshvani.expensetracker.data.toTable
import com.harshvani.expensetracker.openForReplacing
import com.harshvani.expensetracker.sms.scanInbox
import com.harshvani.expensetracker.startMillis
import com.harshvani.expensetracker.toLocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import kotlin.time.Duration.Companion.minutes

/** Something to tell the user. [isOver] is false while the app is still working on it. */
class Message(val text: String, val isOver: Boolean = true, val undo: (() -> Unit)? = null)

class CategoryTotal(val category: Category, val amountPaise: Long)

class ExpensesState(
    val month: YearMonth,
    val today: LocalDate,
    val expenses: List<Expense>,
    /** Whether any month has expenses. */
    val hasHistory: Boolean,
    /** Everything the user can choose from. */
    val categories: List<Category>,
    budgets: List<Budget>,
    val trend: Trend,
) {
    val spentPaise: Long = expenses.filter { it.category.isSpending }.sumOf { it.amountPaise }

    val byCategory: List<CategoryTotal> = expenses.groupBy { it.category }
        .map { (category, items) -> CategoryTotal(category, items.sumOf { it.amountPaise }) }
        .sortedWith(compareByDescending<CategoryTotal> { it.category.isSpending }.thenByDescending { it.amountPaise })

    val budgets: List<BudgetUse> = BudgetUse.of(budgets, byCategory.associate { it.category to it.amountPaise })
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExpensesViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = (app as ExpenseApp).repository
    private val today = MutableStateFlow(LocalDate.now())
    private val month = MutableStateFlow(YearMonth.now())

    /** Null until the first read from the database completes. */
    val state: StateFlow<ExpensesState?> = combine(month, today, ::Pair)
        .flatMapLatest { (month, today) ->
            val year = Trend.twelveMonths(month, today)
            combine(
                expensesIn(month),
                repository.hasExpenses,
                repository.categories,
                repository.budgets,
                // Starts a month earlier, which the first of the twelve is compared to.
                repository.observeSpending(year.first().minusMonths(1).startMillis(), year.last().plusMonths(1).startMillis()),
            ) { expenses, hasHistory, categories, budgets, spending ->
                ExpensesState(month, today, expenses, hasHistory, categories, budgets, Trend(month, spending, today))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val searchText = MutableStateFlow("")

    /** The expenses of all months that match the last [search], or null if there is nothing to search for. */
    val found: StateFlow<List<Expense>?> = searchText
        .flatMapLatest { if (it.isBlank()) flowOf(null) else repository.search(it.trim(), parseRupees(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var isScanning by mutableStateOf(false)
        private set

    /** Null until the inbox has been scanned. */
    var messagesScanned by mutableStateOf<Int?>(null)
        private set

    /** Number of expenses that scans have added since the user was last told. */
    var justAdded by mutableIntStateOf(0)

    /** Null once the user has been told. */
    var message by mutableStateOf<Message?>(null)

    var isLocked by mutableStateOf(AppLock.isOn(app))
    private var leftAt: Long? = null

    fun onLeave() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun onReturn() {
        // Someone who was only away for a moment, for example to choose a file, doesn't have to unlock the app again.
        val wasAway = leftAt?.let { SystemClock.elapsedRealtime() - it > 1.minutes.inWholeMilliseconds } != false
        isLocked = AppLock.isOn(getApplication()) && (isLocked || wasAway)

        backupStatus = AutoBackup.status(getApplication())
        if (wasAway) catchUpWithBackup()

        // The app can stay in memory for weeks. Someone who was looking at the current month wants to see the new one.
        val now = LocalDate.now()
        if (month.value == YearMonth.from(today.value)) month.value = YearMonth.from(now)
        today.value = now
    }

    fun expense(id: Long?): Flow<Expense?> = if (id == null) flowOf(null) else repository.observe(id)

    private fun expensesIn(month: YearMonth) = repository.observe(month.startMillis(), month.plusMonths(1).startMillis())

    fun search(text: String) {
        searchText.value = text
    }

    fun changeMonth(by: Long) = showMonth(month.value.plusMonths(by))

    fun showMonth(chosen: YearMonth) {
        month.value = minOf(chosen, YearMonth.now())
    }

    fun addMissedPayments() {
        if (isScanning) return
        isScanning = true
        viewModelScope.launch {
            try {
                val scan = withContext(Dispatchers.IO) { scanInbox(getApplication()) }
                justAdded += repository.addMissedFrom(scan.payments)
                messagesScanned = scan.messageCount
            } finally {
                isScanning = false
            }
        }
    }

    fun change(expense: Expense, categoryForAll: Boolean, nameForAll: Boolean) {
        viewModelScope.launch { repository.change(expense, categoryForAll, nameForAll) }
    }

    fun addCategory(category: Category) {
        viewModelScope.launch { repository.addCategory(category) }
    }

    fun changeCategory(old: Category, new: Category) {
        viewModelScope.launch { repository.changeCategory(old, new) }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch { repository.deleteCategory(category) }
    }

    /** An amount of null means no limit. */
    fun setBudget(category: Category, amountPaise: Long?) {
        viewModelScope.launch { repository.setBudget(category, amountPaise) }
    }

    /** Saves an expense and shows the month it belongs to. */
    fun save(expense: Expense) {
        viewModelScope.launch {
            repository.save(expense)
            month.value = YearMonth.from(expense.time.toLocalDate())
        }
    }

    fun delete(expense: Expense) {
        viewModelScope.launch {
            repository.delete(expense)
            message = Message("Expense deleted") { save(expense) }
        }
    }

    suspend fun suggestCategory(name: String): Category = repository.suggestCategory(name)

    fun export(file: Uri) = tell("Exporting…", ifFailed = "Couldn't save the file. Try a different folder.") {
        val backup = repository.export()
        withContext(Dispatchers.IO) { resolver.openForReplacing(file).use(backup::write) }
        "Exported ${countExpenses(backup.visibleCount)}. The file includes your bank messages, so keep it private."
    }

    /** Exports a table for Excel or Google Sheets, which can't be imported again. */
    fun exportTable(file: Uri) = tell("Exporting…", ifFailed = "Couldn't save the file. Try a different folder.") {
        val backup = repository.export()
        val table = backup.expenses.toTable()
        withContext(Dispatchers.IO) { resolver.openForReplacing(file).use { it.write(table.toByteArray()) } }
        "Exported ${countExpenses(backup.visibleCount)}."
    }

    /** Whether the automatic backup is on and works, or null if it's off. */
    var backupStatus by mutableStateOf(AutoBackup.status(app))
        private set

    fun startBackup(file: Uri) = tell("Saving…", ifFailed = "That place can't be kept up to date. Choose a different one.") {
        AutoBackup.start(file, getApplication())
        val isSaved = AutoBackup.run(getApplication())
        // Better off than on without working.
        if (!isSaved) AutoBackup.stop(getApplication())
        backupStatus = AutoBackup.status(getApplication())
        if (isSaved) "Saved. From now on, the app updates this file every day." else "Couldn't save the file. Try a different folder."
    }

    fun stopBackup() {
        AutoBackup.stop(getApplication())
        backupStatus = null
    }

    /** The daily job may have failed, or not run, for example because the phone was off. */
    private fun catchUpWithBackup() {
        viewModelScope.launch {
            if (AutoBackup.isDue(getApplication())) {
                if (!AutoBackup.run(getApplication())) message = Message("The automatic backup didn't work. Check it in the settings.")
                backupStatus = AutoBackup.status(getApplication())
            }
        }
    }

    fun import(file: Uri) = tell(
        "Importing…",
        ifFailed = "Couldn't import that file. Choose one that was exported from Expense Tracker, and check that the app is up to date.",
    ) {
        val input = withContext(Dispatchers.IO) { runCatching { resolver.openInputStream(file) }.getOrNull() }
            ?: return@tell "Couldn't open that file. If it's in the cloud, check your internet connection."
        val backup = withContext(Dispatchers.IO) { input.use(Backup::read) }
        val result = repository.import(backup)
        // Without this, someone who comes back after a while would only see an empty month.
        if (expensesIn(month.value).first().isEmpty()) {
            backup.expenses.filterNot { it.isDeleted }.maxOfOrNull { it.time }?.let { showMonth(YearMonth.from(it.toLocalDate())) }
        }
        when {
            result.alreadyHere == 0 -> "Added ${countExpenses(result.added)}."
            result.added == 0 -> "Nothing to add. Everything in that file is already here."
            else -> "Added ${countExpenses(result.added)}. Already here: ${result.alreadyHere}."
        }
    }

    /** Does something with a file and keeps [message] up to date. */
    private fun tell(running: String, ifFailed: String, action: suspend () -> String) {
        viewModelScope.launch {
            message = Message(running, isOver = false)
            val result = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Files can come from other apps, such as Google Drive, and those fail in all kinds of ways.
                ifFailed
            }
            message = Message(result)
        }
    }

    private val resolver get() = getApplication<Application>().contentResolver
}
