package com.harshvani.expensetracker

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi

/** Whether Android lets the app read messages or notifications. */
enum class Access {
    GRANTED,

    /** Android will ask the user. */
    NOT_ASKED,

    /** Turned off by the user. Android no longer shows the dialog, only Settings can change it. */
    DENIED,

    /**
     * Refused by recent Android versions because the app didn't come from a store. Asking again does
     * nothing until the user taps "Allow restricted settings" on the app info page.
     */
    RESTRICTED,
}

/** Android doesn't tell apps whether they are restricted, only where they were installed from. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun Context.isSideloaded(): Boolean {
    val source = packageManager.getInstallSourceInfo(packageName)
    return source.packageSource == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE ||
        source.packageSource == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE ||
        // Android 15 and later also distrust apps installed over USB.
        source.installingPackageName == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
}

fun Context.openAppInfo() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            // Android 13 and 14 leave out "Allow restricted settings" if they aren't told the app's ID.
            .putExtra("uId", applicationInfo.uid),
    )
}
