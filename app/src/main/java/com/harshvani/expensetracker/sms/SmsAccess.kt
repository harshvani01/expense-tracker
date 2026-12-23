package com.harshvani.expensetracker.sms

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

enum class SmsAccess {
    GRANTED,

    /** Android will show its permission dialog if asked. */
    NOT_ASKED,

    /** Turned off by the user. Android no longer shows the dialog, only Settings can change it. */
    DENIED,

    /**
     * Refused by Android 15 or later because the app didn't come from a store. Asking again does
     * nothing until the user taps "Allow restricted settings" on the app info page.
     */
    RESTRICTED;

    companion object {
        val PERMISSIONS = arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)

        fun isGranted(context: Context): Boolean =
            PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

        /** Works out what a permission request led to. Android itself only reports "granted" or "denied". */
        fun afterRequest(activity: Activity): SmsAccess = when {
            isGranted(activity) -> GRANTED
            PERMISSIONS.any(activity::shouldShowRequestPermissionRationale) -> NOT_ASKED
            isSideloaded(activity) -> RESTRICTED
            else -> DENIED
        }

        /** Android doesn't tell apps whether they are restricted, only where they were installed from. */
        private fun isSideloaded(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return false
            val source = context.packageManager.getInstallSourceInfo(context.packageName)
            return source.installingPackageName == null ||
                source.packageSource == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE ||
                source.packageSource == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE
        }
    }
}

fun Context.openAppInfo() {
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
}

/**
 * Xiaomi, Redmi and POCO phones hide messages from businesses behind a second permission,
 * "Service SMS", that apps can neither request nor check.
 */
val hasServiceSmsPermission: Boolean = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)

fun Context.openServiceSmsPermission() {
    val editor = Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", packageName)
    try {
        startActivity(editor)
    } catch (_: ActivityNotFoundException) {
        openAppInfo()
    }
}
