package com.harshvani.expensetracker

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.harshvani.expensetracker.data.BudgetUse
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.ui.formatRupees

/** Notifications about budgets that are nearly or completely used up. */
object BudgetAlerts {

    private const val KEY = "budget_alerts"
    private const val CHANNEL = "budgets"

    /** Whether the user wants them and Android allows them. */
    fun isOn(context: Context): Boolean =
        context.settings.getBoolean(KEY, true) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun turn(on: Boolean, context: Context) = context.settings.edit { putBoolean(KEY, on) }

    // isOn checks the permission.
    @SuppressLint("MissingPermission")
    fun show(budgets: List<BudgetUse>, context: Context) {
        if (budgets.isEmpty() || !isOn(context)) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT).setName("Budgets").build(),
        )
        // The same as tapping the app's icon. Any other intent would open a second copy of the app.
        val intent = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val openApp = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        for (budget in budgets) {
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(budget.title())
                .setContentText("${formatRupees(budget.spentPaise)} of ${formatRupees(budget.limitPaise)} spent this month")
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
            // The ID makes a later warning about the same budget replace this one.
            manager.notify(budget.category.stored.hashCode(), notification)
        }
    }

    private fun BudgetUse.title(): String {
        val name = if (category == Category.TOTAL) "monthly budget" else "${category.label} budget"
        return if (warning == 100) "Your $name is used up" else "$warning% of your $name is used"
    }
}
