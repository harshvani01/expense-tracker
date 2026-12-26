package com.harshvani.expensetracker.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.notifications.AppChoice
import com.harshvani.expensetracker.notifications.InstalledApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where the user chooses the apps whose notifications are read. */
@Composable
fun AppsPage(snackbar: SnackbarHostState, onBack: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<InstalledApp>?>(null) { value = withContext(Dispatchers.IO) { AppChoice.installed(context) } }

    SubPageFrame("Apps to read", snackbar, onBack) { padding ->
        val (known, others) = (apps ?: return@SubPageFrame).partition { it.isKnown }
        LazyColumn(Modifier.fillMaxSize().padding(padding).limitWidth()) {
            item { SectionTitle("Payment, bank and mail apps on this phone") }
            if (known.isEmpty()) {
                item { Text("None that the app knows. If you use one, look for it below.", Modifier.padding(horizontal = 16.dp)) }
            }
            items(known, key = { it.packageName }) { AppSwitch(it) }
            item { SectionTitle("Other apps") }
            item {
                Text(
                    "Turn on your bank or payment app if it's missing above. Messaging apps can't be read.",
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
            items(others, key = { it.packageName }) { AppSwitch(it) }
        }
    }
}

@Composable
private fun AppSwitch(app: InstalledApp) {
    val context = LocalContext.current
    var isOn by rememberSaveable { mutableStateOf(app.isRead) }
    ListItem(
        Modifier.toggleable(isOn, role = Role.Switch) {
            isOn = it
            AppChoice.turn(it, app.packageName, context)
        },
        trailingContent = { Switch(isOn, onCheckedChange = null) },
        colors = rowColors,
    ) {
        Text(app.name)
    }
}
