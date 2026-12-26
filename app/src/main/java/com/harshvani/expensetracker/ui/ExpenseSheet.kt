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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import java.util.Date

/** The details of the expense with that [id], if there is one, for the user to change. [onSave] is for one that was added by hand. */
@Composable
fun OpenExpense(
    id: Long?,
    categories: List<Category>,
    viewModel: ExpensesViewModel,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit = viewModel::save,
) {
    // Not taken from the list below it, which can change to another month or lose this expense to a new name.
    val found by remember(id) { viewModel.expense(id) }.collectAsStateWithLifecycle(null)
    val expense = found?.takeIf { it.id == id } ?: return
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
            suggestCategory = viewModel::suggestCategory,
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
    suggestCategory: suspend (String) -> Category,
    onCreateCategory: (Category) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Expense, categoryForAll: Boolean, nameForAll: Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var chosenCategory by rememberSaveable { mutableStateOf<Category?>(null) }
    var suggestedCategory by rememberSaveable { mutableStateOf<Category?>(null) }
    // Null until the user types something, because a second message about the payment can change it while this is open.
    var typedAmount by rememberSaveable { mutableStateOf<String?>(null) }
    var typedName by rememberSaveable { mutableStateOf<String?>(null) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var categoryForAll by rememberSaveable { mutableStateOf(expense.merchant != null) }
    // Nobody wants to see a UPI ID again, but another name for a shop is often just about one payment.
    val isUpiId = expense.merchant?.let { '@' in it || it.count(Char::isDigit) > 3 } == true
    var nameForAll by rememberSaveable { mutableStateOf(isUpiId) }

    val amount = typedAmount ?: amountInput(expense.amountPaise)
    val name = typedName ?: expense.name ?: expense.merchant.orEmpty()
    val ownName = if (typedName == null) expense.name else name.trim().takeUnless { it.isEmpty() || it == expense.merchant }
    val hasNewName = ownName != expense.name
    // A new name may tell what an unknown shop sells.
    LaunchedEffect(ownName) {
        suggestedCategory = if (hasNewName && ownName != null && expense.category == Category.MISC) suggestCategory(ownName) else null
    }
    val category = chosenCategory ?: suggestedCategory ?: expense.category
    // Null if the amount can't be read. Not a function, because Compose would keep using the values it had at first.
    val changed = parseRupees(amount)?.let { expense.withAmount(it).copy(name = ownName, category = category) }
    // Changing only the name or amount leaves the categories of the other payments alone.
    val isAboutCategory = category != expense.category || changed == expense

    Sheet(
        onDismiss = onDismiss,
        onSave = { changed?.let { onSave(it, categoryForAll && isAboutCategory, nameForAll && hasNewName) } },
        canSave = changed != null,
        onDelete = onDelete,
    ) {
        if (isEditing) {
            Text("Edit payment", style = MaterialTheme.typography.titleLarge)
            AmountField(amount, { typedAmount = it })
            OutlinedTextField(
                value = name,
                onValueChange = { typedName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            )
            if (hasNewName && expense.merchant != null) {
                SwitchRow("Use this name for every payment to ${expense.merchant}", nameForAll) { nameForAll = it }
            }
        } else {
            Summary(expense, onEdit = { isEditing = true })
        }

        CategoryChips(category, categories, onSelect = { chosenCategory = it }, onCreate = onCreateCategory)

        if (expense.merchant != null) {
            val shop = expense.name.takeIf { isUpiId } ?: expense.merchant
            SwitchRow("Use this category for every payment to $shop", categoryForAll) { categoryForAll = it }
        }

        Card(Modifier.fillMaxWidth()) {
            Text(expense.message, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SwitchRow(text: String, isOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(isOn, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text, Modifier.weight(1f))
        Switch(isOn, onCheckedChange = null)
    }
}

@Composable
private fun Summary(expense: Expense, onEdit: () -> Unit) {
    val context = LocalContext.current
    Column {
        Row {
            Column(Modifier.weight(1f)) {
                Text(formatRupees(expense.amountPaise), style = MaterialTheme.typography.headlineMedium)
                Text(expense.title, style = MaterialTheme.typography.titleMedium)
            }
            IconButton(onEdit) { Icon(Icons.Filled.Edit, "Change the amount or name") }
        }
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
