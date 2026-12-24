package com.harshvani.expensetracker.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import java.util.Date

/** Details of a payment found in an SMS or notification. */
@Composable
fun ExpenseSheet(
    expense: Expense,
    onDismiss: () -> Unit,
    onSave: (Category, forWholeMerchant: Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var category by rememberSaveable { mutableStateOf(expense.category) }
    var forWholeMerchant by rememberSaveable { mutableStateOf(expense.merchant != null) }

    Sheet(onDismiss, onSave = { onSave(category, forWholeMerchant) }, onDelete = onDelete) {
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

        CategoryChips(category, Category.entries) { category = it }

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
    }
}
