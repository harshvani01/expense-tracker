package com.harshvani.expensetracker.notifications

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.harshvani.expensetracker.Access
import com.harshvani.expensetracker.isSideloaded

object NotificationAccess {

    fun isGranted(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    /** Shows the page where the user can allow it. Android has no dialog for this. */
    fun request(context: Context, open: (Intent) -> Unit) {
        val allApps = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return open(allApps)
        val thisApp = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(context, NotificationReader::class.java).flattenToString(),
        )
        try {
            open(thisApp)
        } catch (_: ActivityNotFoundException) {
            open(allApps)
        }
    }

    /** Works out what a visit to that page led to. */
    fun afterRequest(context: Context): Access = when {
        isGranted(context) -> Access.GRANTED
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && context.isSideloaded() -> Access.RESTRICTED
        else -> Access.NOT_ASKED
    }
}
