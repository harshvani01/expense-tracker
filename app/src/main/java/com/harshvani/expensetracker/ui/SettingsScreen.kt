package com.harshvani.expensetracker.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** [onExport] is null if there is nothing to export. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    sources: List<SourceState>,
    snackbar: SnackbarHostState,
    onExport: (() -> Unit)?,
    onImport: () -> Unit,
    onBack: () -> Unit,
) {
    val activity = checkNotNull(LocalActivity.current)
    var theme by remember { mutableStateOf(ThemeChoice.current(activity)) }
    BackHandler(onBack = onBack)

    // Backgrounds of their own would follow a change of theme more slowly than the rest of the page.
    val rowColors = ListItemDefaults.colors(containerColor = Color.Transparent)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            SectionTitle("Read payments from")
            sources.forEach { source ->
                ListItem(
                    Modifier.toggleable(source.isOn, role = Role.Switch, onValueChange = source::turn),
                    trailingContent = { Switch(source.isOn, onCheckedChange = null) },
                    supportingContent = { Text(source.source.description) },
                    colors = rowColors,
                ) {
                    Text(source.source.label)
                }
                if (source.needsAccess) AccessCard(source, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            SectionTitle("Your data")
            ListItem(
                Modifier.clickable(enabled = onExport != null, role = Role.Button) { onExport?.invoke() },
                enabled = onExport != null,
                supportingContent = { Text("Save your expenses to a file before you change phones or uninstall the app") },
                colors = rowColors,
            ) {
                Text("Export")
            }
            ListItem(
                Modifier.clickable(role = Role.Button, onClick = onImport),
                supportingContent = { Text("Bring back the expenses from an exported file") },
                colors = rowColors,
            ) {
                Text("Import")
            }
            SectionTitle("Theme")
            Column(Modifier.selectableGroup()) {
                ThemeChoice.entries.forEach { choice ->
                    ListItem(
                        Modifier.selectable(choice == theme, role = Role.RadioButton) {
                            theme = choice
                            choice.applyTo(activity)
                        },
                        leadingContent = { RadioButton(choice == theme, onClick = null) },
                        colors = rowColors,
                    ) {
                        Text(choice.label)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}
