package com.harshvani.expensetracker.notifications

import android.app.Notification
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.harshvani.expensetracker.BudgetAlerts
import com.harshvani.expensetracker.ExpenseApp
import com.harshvani.expensetracker.payments.Source
import com.harshvani.expensetracker.settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.days

/** Runs for every notification on the phone once the user allows it, even when the app isn't open. */
class NotificationReader : NotificationListenerService() {

    private val onSettingsChanged = OnSharedPreferenceChangeListener { _, _ -> readShowing() }

    override fun onListenerConnected() {
        settings.registerOnSharedPreferenceChangeListener(onSettingsChanged)
        readShowing()
    }

    override fun onListenerDisconnected() = settings.unregisterOnSharedPreferenceChangeListener(onSettingsChanged)

    override fun onNotificationPosted(notification: StatusBarNotification) = read(notification)

    /** Catches up on notifications that arrived while this was switched off, or while Android had stopped the app. */
    private fun readShowing() {
        activeNotifications?.sortedBy { it.postTime }?.forEach(::read)
    }

    private fun read(posted: StatusBarNotification) {
        // This comes first so that the contents of other apps' notifications are never looked at.
        val appName = AppChoice.nameIfRead(posted.packageName, this)
        if (appName == null || !Source.NOTIFICATIONS.isOn(this)) return

        val notification = posted.notification
        // A summary only repeats other notifications, and an ongoing one is about something unfinished.
        if (notification.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) return
        // An app that the user added can show SMS or chats after all.
        if (!PaymentApps.isKnown(posted.packageName) && notification.isMessage()) return

        // Apps set this to the time of the event, which stays the same if they show the notification again.
        val time = notification.`when`.takeIf { it in posted.postTime - 1.days.inWholeMilliseconds..posted.postTime }
            ?: posted.postTime
        val payment = PaymentNotification.from(posted.packageName, appName, notification.title(), notification.text(), time) ?: return

        val repository = (application as ExpenseApp).repository
        CoroutineScope(Dispatchers.IO).launch { BudgetAlerts.show(repository.onNotification(payment), applicationContext) }
    }

    private fun Notification.isMessage() = category == Notification.CATEGORY_MESSAGE || extras.containsKey(Notification.EXTRA_MESSAGES)

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()

    private fun Notification.text(): String {
        val collapsed = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val expanded = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        return if (collapsed in expanded) expanded else "$collapsed\n$expanded".trim()
    }
}
