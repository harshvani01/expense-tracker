package com.harshvani.expensetracker.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import java.util.Date

/** The details of an expense, which the user can change. [onSave] is for one that was added by hand. */
@Composable
fun ExpenseDetails(
    expense: Expense,
    categories: List<Category>,
    viewModel: ExpensesViewModel,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit = viewModel::save,
) {
    if (expense.isManual) {
        ManualExpenseSheet(
            expense = expense,
            categories = categories,
            suggestCategory = viewModel::suggestCategory,
            onCreateCategory = viewModel::addCategory,
            onDismiss = onDismiss,
            onSave = onSave,
            onDelete = { viewModel.delete(expense) },
        )
    } else {
        PaymentSheet(
            expense = expense,
            categories = categories,
            onCreateCategory = viewModel::addCategory,
            onDismiss = onDismiss,
            onSave = viewModel::change,
            onDelete = { viewModel.delete(expense) },
        )
    }
}

/** Details of a payment found in an SMS or notification. */
@Composable
private fun PaymentSheet(
    expense: Expense,
    categories: List<Category>,
    onCreateCategory: (Category) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Expense, forWholeMerchant: Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var category by rememberSaveable { mutableStateOf(expense.category) }
    var amount by rememberSaveable { mutableStateOf(amountInput(expense.amountPaise)) }
    var name by rememberSaveable { mutableStateOf(expense.name ?: expense.merchant.orEmpty()) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var forWholeMerchant by rememberSaveable { mutableStateOf(expense.merchant != null) }

    val amountPaise = parseRupees(amount)
    val ownName = name.trim().takeUnless { it.isEmpty() || it == expense.merchant }

    fun save() {
        val changed = expense.withAmount(amountPaise ?: return).copy(name = ownName, category = category)
        // A new amount is about this payment alone. The others keep what the user chose for them.
        val onlyAmount = changed.amountPaise != expense.amountPaise && changed.name == expense.name && category == expense.category
        onSave(changed, forWholeMerchant && !onlyAmount)
    }

    Sheet(onDismiss, onSave = ::save, canSave = amountPaise != null, onDelete = onDelete) {
        if (isEditing) {
            Text("Edit payment", style = MaterialTheme.typography.titleLarge)
            AmountField(amount, { amount = it })
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            )
        } else {
            Row {
                Summary(expense, Modifier.weight(1f))
                IconButton({ isEditing = true }) { Icon(Icons.Filled.Edit, "Change the amount or name") }
            }
        }

        CategoryChips(category, categories, onSelect = { category = it }, onCreate = onCreateCategory)

        if (expense.merchant != null) {
            Row(
                Modifier.fillMaxWidth().toggleable(forWholeMerchant, role = Role.Switch) { forWholeMerchant = it },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val what = if (ownName == null) "this category" else "this name and category"
                Text("Use $what for every payment to ${expense.merchant}", Modifier.weight(1f))
                Switch(forWholeMerchant, onCheckedChange = null)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Text(expense.message, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Summary(expense: Expense, modifier: Modifier) {
    val context = LocalContext.current
    Column(modifier) {
        Text(formatRupees(expense.amountPaise), style = MaterialTheme.typography.headlineMedium)
        Text(expense.title, style = MaterialTheme.typography.titleMedium)
        val date = Date(expense.time)
        Text(
            listOfNotNull(
                DateFormat.getMediumDateFormat(context).format(date),
                DateFormat.getTimeFormat(context).format(date),
                expense.account?.let { "account or card ending $it" },
                expense.reportedPaise?.let { "you paid ${formatRupees(it)}" },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
