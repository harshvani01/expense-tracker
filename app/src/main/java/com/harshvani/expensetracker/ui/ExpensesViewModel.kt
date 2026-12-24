package com.harshvani.expensetracker.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harshvani.expensetracker.ExpenseApp
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import com.harshvani.expensetracker.sms.scanInbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

class CategoryTotal(val category: Category, val amountPaise: Long)

class ExpensesState(
    val month: YearMonth,
    val expenses: List<Expense>,
    /** Whether any month has expenses. */
    val hasHistory: Boolean,
) {
    val spentPaise: Long = expenses.filter { it.category.isSpending }.sumOf { it.amountPaise }

    val byCategory: List<CategoryTotal> = expenses.groupBy { it.category }
        .map { (category, items) -> CategoryTotal(category, items.sumOf { it.amountPaise }) }
        .sortedWith(compareByDescending<CategoryTotal> { it.category.isSpending }.thenByDescending { it.amountPaise })
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExpensesViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = (app as ExpenseApp).repository
    private val month = MutableStateFlow(YearMonth.now())

    /** Null until the first read from the database completes. */
    val state: StateFlow<ExpensesState?> = month
        .flatMapLatest { month ->
            repository.observe(month.startMillis(), month.plusMonths(1).startMillis()).map { month to it }
        }
        .combine(repository.hasExpenses) { (month, expenses), hasHistory -> ExpensesState(month, expenses, hasHistory) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var isScanning by mutableStateOf(false)
        private set

    /** Null until the inbox has been scanned. */
    var messagesScanned by mutableStateOf<Int?>(null)
        private set

    /** Number of expenses that scans have added since the user was last told. */
    var justAdded by mutableIntStateOf(0)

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

    fun setCategory(expense: Expense, category: Category, forWholeMerchant: Boolean) {
        viewModelScope.launch { repository.setCategory(expense, category, forWholeMerchant) }
    }

    /** Saves an expense and shows the month it belongs to. */
    fun save(expense: Expense) {
        viewModelScope.launch {
            repository.save(expense)
            month.value = YearMonth.from(expense.time.toLocalDate())
        }
    }

    fun delete(expense: Expense) {
        viewModelScope.launch { repository.delete(expense) }
    }

    suspend fun suggestCategory(name: String): Category = repository.suggestCategory(name)
}
