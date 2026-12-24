package com.harshvani.expensetracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.getSelectedDate
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Form for adding an expense by hand, or for editing one that was. */
@Composable
fun ManualExpenseSheet(
    expense: Expense?,
    suggestCategory: suspend (String) -> Category,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var amount by rememberSaveable {
        mutableStateOf(expense?.let { BigDecimal.valueOf(it.amountPaise, 2).stripTrailingZeros().toPlainString() }.orEmpty())
    }
    var name by rememberSaveable { mutableStateOf(expense?.merchant.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(expense?.time?.toLocalDate() ?: LocalDate.now()) }
    var chosenCategory by rememberSaveable { mutableStateOf(expense?.category) }
    var suggestedCategory by rememberSaveable { mutableStateOf(Category.MISC) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }

    val amountPaise = parseRupees(amount)
    val category = chosenCategory ?: suggestedCategory
    LaunchedEffect(name) { suggestedCategory = suggestCategory(name.trim()) }

    val amountField = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (expense == null) amountField.requestFocus() }

    fun result(amountPaise: Long) = Expense(
        id = expense?.id ?: 0,
        amountPaise = amountPaise,
        merchant = name.trim().ifEmpty { null },
        category = category,
        time = when {
            expense != null && date == expense.time.toLocalDate() -> expense.time
            date == LocalDate.now() -> System.currentTimeMillis()
            else -> date.atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        },
        account = null,
        reference = null,
        message = "",
    )

    Sheet(onDismiss, onSave = { amountPaise?.let { onSave(result(it)) } }, canSave = amountPaise != null, onDelete = onDelete) {
        Text(if (expense == null) "Add expense" else "Edit expense", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            modifier = Modifier.fillMaxWidth().focusRequester(amountField),
            label = { Text("Amount") },
            prefix = { Text("₹") },
            isError = amount.isNotEmpty() && amountPaise == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("What was it for? (optional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Change date") { pickingDate = true }.padding(vertical = 12.dp)) {
            Text("Date", Modifier.weight(1f))
            Text(date.label(), color = MaterialTheme.colorScheme.primary)
        }
        CategoryChips(category, Category.entries.filter { it.isSpending }) { chosenCategory = it }
    }

    if (pickingDate) PastDatePicker(date, onPick = { date = it }, onDismiss = { pickingDate = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PastDatePicker(date: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val today = LocalDate.now()
    val state = rememberDatePickerState(
        initialSelectedDate = date,
        selectableDates = object : SelectableDates {
            private val lastDay = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= lastDay
            override fun isSelectableYear(year: Int) = year <= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({
                state.getSelectedDate()?.let(onPick)
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state)
    }
}
