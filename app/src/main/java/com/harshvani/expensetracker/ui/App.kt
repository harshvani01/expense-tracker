package com.harshvani.expensetracker.ui

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import java.time.LocalDate

/** The two pages of the app: the expenses and the settings. */
@Composable
fun App(viewModel: ExpensesViewModel = viewModel()) {
    val activity = checkNotNull(LocalActivity.current)
    val sms = rememberSmsState(activity)
    val notifications = rememberNotificationState(activity)

    // Also runs when the user returns from Android's settings, so a change made there shows up straight away.
    LifecycleResumeEffect(sms.isOn) {
        sms.refresh()
        notifications.refresh()
        if (sms.isActive) viewModel.addMissedPayments()
        onPauseOrDispose {}
    }

    val snackbar = remember { SnackbarHostState() }
    val message = viewModel.message
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        // Most files are done before there is any need to say so.
        if (!message.isResult) delay(500)
        snackbar.showSnackbar(message.text, duration = if (message.isResult) SnackbarDuration.Long else SnackbarDuration.Indefinite)
        viewModel.message = null
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
        file?.let(viewModel::export)
    }
    val export = { exporter.launch("expense-tracker-${LocalDate.now()}.json") }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file -> file?.let(viewModel::import) }
    // All kinds of files, because older phones and some apps don't know the type of an exported one.
    val import = { importer.launch(arrayOf("*/*")) }

    var inSettings by rememberSaveable { mutableStateOf(false) }
    // Remembers things like the scroll position of the page that isn't showing.
    val pages = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = inSettings,
        transitionSpec = {
            // The settings slide in over the expenses, and out again.
            val enter = slideInHorizontally { if (targetState) it else -it / 4 }
            val exit = slideOutHorizontally { if (targetState) -it / 4 else it }
            (enter togetherWith exit).apply { targetContentZIndex = if (targetState) 1f else 0f }
        },
    ) { settings ->
        pages.SaveableStateProvider(settings) {
            if (settings) {
                SettingsScreen(
                    sources = listOf(sms, notifications),
                    snackbar = snackbar,
                    onExport = export.takeIf { state?.hasHistory == true },
                    onImport = import,
                    onBack = { inSettings = false },
                )
            } else {
                ExpensesScreen(viewModel, snackbar, sms, notifications, onImport = import, onOpenSettings = { inSettings = true })
            }
        }
    }
}
