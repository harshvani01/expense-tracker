package com.harshvani.expensetracker.sms

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.harshvani.expensetracker.Access
import com.harshvani.expensetracker.isSideloaded
import com.harshvani.expensetracker.openAppInfo

object SmsAccess {
    val PERMISSIONS = arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)

    fun isGranted(context: Context): Boolean =
        PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** Works out what a permission request led to. Android itself only reports "granted" or "denied". */
    fun afterRequest(activity: Activity): Access = when {
        isGranted(activity) -> Access.GRANTED
        PERMISSIONS.any(activity::shouldShowRequestPermissionRationale) -> Access.NOT_ASKED
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && activity.isSideloaded() -> Access.RESTRICTED
        else -> Access.DENIED
    }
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
