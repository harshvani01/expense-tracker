package com.harshvani.expensetracker.ui

import android.text.format.DateUtils
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.harshvani.expensetracker.AppLock
import com.harshvani.expensetracker.AutoBackup

@Composable
fun SettingsScreen(
    sources: List<SourceState>,
    snackbar: SnackbarHostState,
    hasExpenses: Boolean,
    backupStatus: AutoBackup.Status?,
    onTurnBackup: (Boolean) -> Unit,
    onExport: () -> Unit,
    onExportTable: () -> Unit,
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
        Row("Apps to read", "Whose notifications are read. You can add others") { onOpen(Screen.APPS) }
        SectionTitle("Your spending")
        Row("Categories", "Add your own, or change them") { onOpen(Screen.CATEGORIES) }
        Row("Budgets", "Limits for the month, and alerts") { onOpen(Screen.BUDGETS) }
        SectionTitle("Your data")
        BackupSwitch(backupStatus, enabled = hasExpenses || backupStatus != null, onTurnBackup)
        Row("Export", "Save your expenses to a file before you change phones or uninstall the app", hasExpenses, onExport)
        Row("Import", "Bring back the expenses from an exported file", onClick = onImport)
        Row("Export for Excel or Google Sheets", "A table of all expenses, which can't be imported again", hasExpenses, onExportTable)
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
        SectionTitle("About")
        Row("Privacy policy", "What the app reads, and where it keeps it") { onOpen(Screen.PRIVACY_POLICY) }
        Row("Open source licences", "The software this app is built with") { onOpen(Screen.LICENCES) }
        ListItem(
            supportingContent = { Text(activity.packageManager.getPackageInfo(activity.packageName, 0).versionName.orEmpty()) },
            colors = rowColors,
        ) {
            Text("Version")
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

@Composable
private fun BackupSwitch(status: AutoBackup.Status?, enabled: Boolean, onTurn: (Boolean) -> Unit) {
    val context = LocalContext.current
    ListItem(
        Modifier.toggleable(status != null, enabled = enabled, role = Role.Switch, onValueChange = onTurn),
        enabled = enabled,
        trailingContent = { Switch(status != null, onCheckedChange = null, enabled = enabled) },
        supportingContent = {
            val savedAt = status?.let { DateUtils.getRelativeDateTimeString(context, it.savedAt, DateUtils.MINUTE_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0) }
            when {
                status == null -> Text("Save everything to a file every day, for example in Google Drive")
                status.isLastCopy -> Text(
                    "The app lost its data, so this file is no longer updated. Import it to get your expenses back, " +
                        "then turn this off and on. Last saved: $savedAt",
                    color = MaterialTheme.colorScheme.error,
                )
                status.hasFailed -> Text(
                    "It stopped working. Turn it off and on to choose another file. Last saved: $savedAt",
                    color = MaterialTheme.colorScheme.error,
                )
                else -> Text("Every day. Last saved: $savedAt")
            }
        },
        colors = rowColors,
    ) {
        Text("Automatic backup")
    }
}

@Composable
private fun Row(title: String, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    ListItem(
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        enabled = enabled,
        supportingContent = { Text(description) },
        colors = rowColors,
    ) {
        Text(title)
    }
}
