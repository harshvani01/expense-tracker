package com.harshvani.expensetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.data.Category
import kotlinx.coroutines.launch

/** A bottom sheet with a Save button and, if [onDelete] is given, a Delete button. Both close it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    canSave: Boolean = true,
    onDelete: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var closing by remember { mutableStateOf(false) }

    fun closeThen(action: () -> Unit) {
        // A second tap while the sheet slides away must not save twice.
        if (closing) return
        closing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }

    ModalBottomSheet(onDismiss, sheetState = sheetState) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
        // Outside the scrolling part, so the buttons stay visible above the keyboard.
        Row(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
            if (onDelete != null) {
                TextButton({ closeThen(onDelete) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.weight(1f))
            Button({ closeThen(onSave) }, enabled = canSave) { Text("Save") }
        }
    }
}

/** A choice of [options], and a way to add a category to them. */
@Composable
fun CategoryChips(selected: Category, options: List<Category>, onSelect: (Category) -> Unit, onCreate: (Category) -> Unit) {
    var creating by rememberSaveable { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach {
            FilterChip(it == selected, { onSelect(it) }, { Text("${it.emoji} ${it.label}") })
        }
        AssistChip({ creating = true }, { Text("New") }, leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) })
    }
    if (creating) {
        CategoryDialog(null, options, onDismiss = { creating = false }, onSave = {
            onCreate(it)
            onSelect(it)
        })
    }
}

@Composable
fun AmountField(text: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text("Amount") },
        prefix = { Text("₹") },
        isError = text.isNotEmpty() && parseRupees(text) == null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
    )
}
