package com.harshvani.expensetracker.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import java.io.Serializable
import java.time.LocalDate

enum class Screen { EXPENSES, SEARCH, SETTINGS, APPS, CATEGORIES, BUDGETS, PRIVACY_POLICY, LICENCES }

/**
 * A page that is open. The [id] tells it apart from the last time the same one was open, so that it starts afresh.
 * Unlike the hash code of [screen], it's still the same after Android restarts the app, which saved state depends on.
 */
private data class OpenPage(val screen: Screen, val id: Long = System.nanoTime()) : Serializable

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
        if (!message.isOver) delay(500)
        val result = snackbar.showSnackbar(
            message = message.text,
            actionLabel = if (message.undo != null) "Undo" else null,
            duration = if (message.isOver) SnackbarDuration.Long else SnackbarDuration.Indefinite,
        )
        viewModel.message = null
        if (result == SnackbarResult.ActionPerformed) message.undo?.invoke()
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
        file?.let(viewModel::export)
    }
    val export = { exporter.launch("expense-tracker-${LocalDate.now()}.json") }
    val tableExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { file ->
        file?.let(viewModel::exportTable)
    }
    val exportTable = { tableExporter.launch("expenses-${LocalDate.now()}.csv") }
    val backupStarter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
        file?.let(viewModel::startBackup)
    }
    val turnBackup = { on: Boolean -> if (on) backupStarter.launch("expense-tracker-backup.json") else viewModel.stopBackup() }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file -> file?.let(viewModel::import) }
    // All kinds of files, because older phones and some apps don't know the type of an exported one.
    val import = { importer.launch(arrayOf("*/*")) }

    // The page that is showing and those it was opened from.
    var open by rememberSaveable { mutableStateOf(listOf(OpenPage(Screen.EXPENSES))) }
    // Remembers things like the scroll position of the pages that something else was opened from.
    val pages = rememberSaveableStateHolder()
    // While a page slides in or out, the one being left can still take a second tap.
    val goTo = { screen: Screen -> if (open.last().screen != screen) open = open + OpenPage(screen) }
    val goBack = {
        if (open.size > 1) {
            pages.removeState(open.last().id)
            open = open.dropLast(1)
        }
    }
    LifecycleStartEffect(viewModel) {
        viewModel.onReturn()
        onStopOrDispose { viewModel.onLeave() }
    }
    if (viewModel.isLocked) {
        LockScreen(onUnlock = { viewModel.isLocked = false })
        return
    }
    AnimatedContent(
        targetState = open,
        transitionSpec = {
            // A page slides in over the one it was opened from, and out again.
            val isOpening = targetState.size > initialState.size
            val enter = slideInHorizontally { if (isOpening) it else -it / 4 }
            val exit = slideOutHorizontally { if (isOpening) -it / 4 else it }
            (enter togetherWith exit).apply { targetContentZIndex = targetState.size.toFloat() }
        },
        contentKey = { it.last().id },
    ) { shown ->
        val page = shown.last()
        BackHandler(enabled = open.size > 1 && page.id == open.last().id, onBack = goBack)
        pages.SaveableStateProvider(page.id) {
            when (page.screen) {
                Screen.EXPENSES -> ExpensesScreen(
                    viewModel = viewModel,
                    snackbar = snackbar,
                    sms = sms,
                    notifications = notifications,
                    onImport = import,
                    onOpen = goTo,
                )
                Screen.SEARCH -> SearchPage(viewModel, state?.categories.orEmpty(), snackbar, goBack)
                Screen.SETTINGS -> SettingsScreen(
                    sources = listOf(sms, notifications),
                    snackbar = snackbar,
                    hasExpenses = state?.hasHistory == true,
                    backupStatus = viewModel.backupStatus,
                    onTurnBackup = turnBackup,
                    onExport = export,
                    onExportTable = exportTable,
                    onImport = import,
                    onOpen = goTo,
                    onBack = goBack,
                )
                Screen.APPS -> AppsPage(snackbar, goBack)
                Screen.CATEGORIES -> CategoriesPage(viewModel, state?.categories.orEmpty(), snackbar, goBack)
                Screen.BUDGETS -> state?.let { BudgetsPage(viewModel, it, snackbar, goBack) }
                Screen.PRIVACY_POLICY -> TextPage("privacy-policy.md", snackbar, goBack)
                Screen.LICENCES -> TextPage("licences.md", snackbar, goBack)
            }
        }
    }
}
