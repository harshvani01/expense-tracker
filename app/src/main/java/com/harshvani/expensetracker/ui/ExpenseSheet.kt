package com.harshvani.expensetracker.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import kotlinx.coroutines.launch
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseSheet(
    expense: Expense,
    onDismiss: () -> Unit,
    onSave: (Category, forWholeMerchant: Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var category by remember(expense.id) { mutableStateOf(expense.category) }
    var forWholeMerchant by remember(expense.id) { mutableStateOf(expense.merchant != null) }

    fun closeAfter(action: () -> Unit) {
        action()
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(onDismiss, sheetState = sheetState) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text(formatRupees(expense.amountPaise), style = MaterialTheme.typography.headlineMedium)
                Text(expense.title, style = MaterialTheme.typography.titleMedium)
                val date = Date(expense.time)
                Text(
                    listOfNotNull(
                        DateFormat.getMediumDateFormat(context).format(date),
                        DateFormat.getTimeFormat(context).format(date),
                        expense.account?.let { "account or card ending $it" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach {
                    FilterChip(it == category, { category = it }, { Text("${it.emoji} ${it.label}") })
                }
            }

            if (expense.merchant != null) {
                Row(
                    Modifier.fillMaxWidth().toggleable(forWholeMerchant, role = Role.Switch) { forWholeMerchant = it },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Use this category for every payment to ${expense.merchant}", Modifier.weight(1f))
                    Switch(forWholeMerchant, onCheckedChange = null)
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Text(expense.message, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({ closeAfter(onDelete) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                Button({ closeAfter { onSave(category, forWholeMerchant) } }) { Text("Save") }
            }
        }
    }
}
