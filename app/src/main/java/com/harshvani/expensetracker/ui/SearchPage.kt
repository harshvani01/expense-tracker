package com.harshvani.expensetracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harshvani.expensetracker.data.Category

/** Finds expenses of all months. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchPage(viewModel: ExpensesViewModel, categories: List<Category>, snackbar: SnackbarHostState, onBack: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    val found by viewModel.found.collectAsStateWithLifecycle()
    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler(onBack = onBack)
    LaunchedEffect(text) { viewModel.search(text) }
    LaunchedEffect(Unit) { if (text.isEmpty()) field.requestFocus() }

    found?.find { it.id == openId }?.let { ExpenseDetails(it, categories, viewModel, onDismiss = { openId = null }) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    TextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth().focusRequester(field),
                        placeholder = { Text("Name, amount or category") },
                        trailingIcon = if (text.isEmpty()) null else ({ IconButton({ text = "" }) { Icon(Icons.Filled.Clear, "Clear") } }),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val expenses = found ?: return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).imePadding().limitWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item {
                Text(
                    if (expenses.isEmpty()) "Nothing found." else "${countExpenses(expenses.size)}, ${formatRupees(expenses.sumOf { it.amountPaise })}",
                    Modifier.padding(start = 8.dp, top = 16.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            expensesByDay(expenses) {
                keyboard?.hide()
                openId = it.id
            }
        }
    }
}
