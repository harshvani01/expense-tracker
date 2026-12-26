package com.harshvani.expensetracker.ui

import android.text.format.DateFormat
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import com.harshvani.expensetracker.toLocalDate
import java.util.Date

/** The expenses of a month by day, or only those of one category if [filter] is given. */
@Composable
fun TransactionsPage(
    state: ExpensesState,
    filter: Category?,
    onShowAll: () -> Unit,
    onOpen: (Expense) -> Unit,
    empty: @Composable () -> Unit,
) {
    val shown = remember(state, filter) { state.expenses.filter { filter == null || it.category == filter } }

    // The space at the bottom keeps the last expense clear of the Add button.
    LazyColumn(Modifier.fillMaxSize().limitWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
        if (state.expenses.isEmpty()) {
            item { empty() }
            return@LazyColumn
        }
        if (filter != null) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Only ${filter.label}: ${formatRupees(shown.sumOf { it.amountPaise })}",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onShowAll) { Text("Show all") }
                }
            }
        }
        expensesByDay(shown, onOpen)
    }
}

fun LazyListScope.expensesByDay(expenses: List<Expense>, onOpen: (Expense) -> Unit) {
    expenses.groupBy { it.time.toLocalDate() }.forEach { (day, ofDay) ->
        item(key = day.toEpochDay()) {
            Text(
                day.label(),
                Modifier.padding(start = 8.dp, top = 24.dp, bottom = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(ofDay, key = { "expense-${it.id}" }) { ExpenseRow(it) { onOpen(it) } }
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
    get() = name ?: merchant ?: when {
        category == Category.CASH -> "Cash withdrawal"
        isManual -> category.label
        else -> "Payment"
    }
