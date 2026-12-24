package com.harshvani.expensetracker.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel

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
                SettingsScreen(listOf(sms, notifications), onBack = { inSettings = false })
            } else {
                ExpensesScreen(viewModel, sms, notifications, onOpenSettings = { inSettings = true })
            }
        }
    }
}
