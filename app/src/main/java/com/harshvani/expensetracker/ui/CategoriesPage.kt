package com.harshvani.expensetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.harshvani.expensetracker.data.Category

/** Android 8 has all of these. The ones of the app's own categories are left out. */
private val EMOJIS = (
    "🏠 🛋️ 👶 🎓 📚 🐶 🎁 🎉 💇 💄 👕 💪 ⚽ ☕ 🍺 🍰 🚗 🏍️ ⛽ 🔧 💡 💻 📱 📷 🎮 🎵 🌱 🌍 🙏 ❤️ 👪 💍 💼 🏦 💰 ⭐"
    ).split(' ')

/** All categories. The user can add some, and change or delete those. */
@Composable
fun CategoriesPage(viewModel: ExpensesViewModel, categories: List<Category>, snackbar: SnackbarHostState, onBack: () -> Unit) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var changing by rememberSaveable { mutableStateOf<Category?>(null) }
    val (own, standard) = categories.partition { it.isOwn }

    if (creating) {
        CategoryDialog(null, categories, onDismiss = { creating = false }, onSave = viewModel::addCategory)
    }
    changing?.let { category ->
        CategoryDialog(
            category = category,
            taken = categories - category,
            onDismiss = { changing = null },
            onSave = { viewModel.changeCategory(category, it) },
            onDelete = { viewModel.deleteCategory(category) },
        )
    }

    SubPage("Categories", snackbar, onBack) {
        SectionTitle("Yours")
        own.forEach { category ->
            ListItem(
                Modifier.clickable(role = Role.Button) { changing = category },
                leadingContent = { Text(category.emoji) },
                colors = rowColors,
            ) {
                Text(category.label)
            }
        }
        if (own.isEmpty()) {
            Text("Add your own for anything the others don't cover, such as Rent, Kids or Gifts.", Modifier.padding(horizontal = 16.dp))
        }
        FilledTonalButton({ creating = true }, Modifier.padding(16.dp)) { Text("Add a category") }
        SectionTitle("Built in")
        standard.forEach { category ->
            ListItem(leadingContent = { Text(category.emoji) }, colors = rowColors) { Text(category.label) }
        }
    }
}

/** Asks for the name and emoji of a category. [category] is the one to change, or null for a new one. */
@Composable
fun CategoryDialog(
    category: Category?,
    taken: List<Category>,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var text by rememberSaveable { mutableStateOf(category?.label.orEmpty()) }
    var emoji by rememberSaveable { mutableStateOf(category?.emoji ?: EMOJIS.first()) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    val label = text.trim()
    val isTaken = taken.any { it.label.equals(label, ignoreCase = true) }

    fun closeThen(action: () -> Unit) {
        onDismiss()
        action()
    }

    if (confirmingDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Delete ${category?.label}?") },
            text = { Text("Its expenses are kept and move to Misc.") },
            confirmButton = {
                TextButton({ closeThen(onDelete) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        // Together with the properties, this keeps the buttons above the keyboard.
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text(if (category == null) "New category" else "Change category") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(24) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Name") },
                    isError = isTaken,
                    supportingText = if (isTaken) ({ Text("There is already a category with this name.") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                FlowRow(Modifier.selectableGroup()) {
                    EMOJIS.forEach {
                        val background = if (it == emoji) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(background)
                                .selectable(it == emoji, role = Role.RadioButton) { emoji = it },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(it, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ closeThen { onSave(Category(label, emoji)) } }, enabled = label.isNotEmpty() && !isTaken) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton({ confirmingDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onDismiss) { Text("Cancel") }
            }
        },
    )
}
