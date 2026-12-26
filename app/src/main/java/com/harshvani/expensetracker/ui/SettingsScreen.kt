package com.harshvani.expensetracker.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.harshvani.expensetracker.AppLock

/** [onExport] is null if there is nothing to export. */
@Composable
fun SettingsScreen(
    sources: List<SourceState>,
    snackbar: SnackbarHostState,
    onExport: (() -> Unit)?,
    onImport: () -> Unit,
    onOpen: (Screen) -> Unit,
    onBack: () -> Unit,
) {
    val activity = checkNotNull(LocalActivity.current)
    var theme by remember { mutableStateOf(ThemeChoice.current(activity)) }

    SubPage("Settings", snackbar, onBack) {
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
        SectionTitle("Your spending")
        Row("Categories", "Add your own, or change them") { onOpen(Screen.CATEGORIES) }
        Row("Budgets", "Limits for the month, and alerts") { onOpen(Screen.BUDGETS) }
        SectionTitle("Your data")
        Row("Export", "Save your expenses to a file before you change phones or uninstall the app", onExport)
        Row("Import", "Bring back the expenses from an exported file", onImport)
        SectionTitle("Privacy")
        LockSwitch()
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

@Composable
private fun LockSwitch() {
    val activity = checkNotNull(LocalActivity.current)
    var isAvailable by remember { mutableStateOf(AppLock.isAvailable(activity)) }
    var isOn by remember { mutableStateOf(AppLock.isOn(activity)) }
    // The user may have come back from setting up a screen lock.
    LifecycleResumeEffect(Unit) {
        isAvailable = AppLock.isAvailable(activity)
        isOn = AppLock.isOn(activity)
        onPauseOrDispose {}
    }
    ListItem(
        Modifier.toggleable(isOn, enabled = isAvailable, role = Role.Switch) {
            AppLock.turn(it, activity)
            isOn = it
        },
        enabled = isAvailable,
        trailingContent = { Switch(isOn, onCheckedChange = null, enabled = isAvailable) },
        supportingContent = {
            Text(if (isAvailable) "Open it with the fingerprint, face or PIN of your phone" else "Set up a screen lock on your phone first")
        },
        colors = rowColors,
    ) {
        Text("Lock the app")
    }
}

/** Something to tap. It's greyed out if [onClick] is null. */
@Composable
private fun Row(title: String, description: String, onClick: (() -> Unit)?) {
    ListItem(
        Modifier.clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() },
        enabled = onClick != null,
        supportingContent = { Text(description) },
        colors = rowColors,
    ) {
        Text(title)
    }
}
