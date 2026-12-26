package com.harshvani.expensetracker.notifications

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.edit
import com.harshvani.expensetracker.settings

class InstalledApp(val packageName: String, val name: String, val isKnown: Boolean, val isRead: Boolean)

/** Which apps are read: the [PaymentApps], unless the user turned them off, and others that the user turned on. */
object AppChoice {

    private const val TURNED_OFF = "apps_off"
    private const val TURNED_ON = "apps_on"

    /** People write about payments that aren't the user's. Not all of these say that they are social apps. */
    private val CHAT_APPS = setOf(
        "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.thoughtcrime.securesms", "com.facebook.orca",
    )


    /** The name of an app whose notifications are read, or null if they must not be looked at. */
    fun nameIfRead(packageName: String, context: Context): String? {
        val known = PaymentApps.nameOf(packageName)
        return when {
            known != null -> known.takeUnless { packageName in context.settings.chosen(TURNED_OFF) }
            packageName !in context.settings.chosen(TURNED_ON) || packageName in messagingApps(context) -> null
            else -> context.packageManager.nameOf(packageName)
        }
    }

    fun turn(on: Boolean, packageName: String, context: Context) {
        val isKnown = PaymentApps.isKnown(packageName)
        val key = if (isKnown) TURNED_OFF else TURNED_ON
        val chosen = context.settings.chosen(key)
        // The set of known apps lists the ones that are off, the other set those that are on.
        context.settings.edit { putStringSet(key, if (on == isKnown) chosen - packageName else chosen + packageName) }
    }

    /** All apps on this phone that can be read, by name. */
    fun installed(context: Context): List<InstalledApp> {
        val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val messagingApps = messagingApps(context)
        return context.packageManager.queryIntentActivities(launchable, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { PaymentApps.isKnown(it.packageName) || (it.packageName !in messagingApps && it.category != ApplicationInfo.CATEGORY_SOCIAL) }
            .filter { it.packageName != context.packageName }
            .map {
                val name = PaymentApps.nameOf(it.packageName) ?: context.packageManager.nameOf(it.packageName)
                InstalledApp(it.packageName, name, PaymentApps.isKnown(it.packageName), isRead = nameIfRead(it.packageName, context) != null)
            }
            .sortedBy { it.name.lowercase() }
    }

    /** Google Play doesn't allow getting SMS through notifications, so every app that can show SMS is left out. */
    private fun messagingApps(context: Context): Set<String> {
        val incomingSms = Intent(Telephony.Sms.Intents.SMS_DELIVER_ACTION)
        return CHAT_APPS + context.packageManager.queryBroadcastReceivers(incomingSms, 0).map { it.activityInfo.packageName }
    }

    private fun SharedPreferences.chosen(key: String): Set<String> = getStringSet(key, null).orEmpty()

    private fun PackageManager.nameOf(packageName: String): String = try {
        getApplicationInfo(packageName, 0).loadLabel(this).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }
}
