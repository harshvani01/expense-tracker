package com.harshvani.expensetracker

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.core.content.edit

/** Keeps others who hold the phone from seeing the expenses. It uses the fingerprint, face or PIN that unlocks the phone. */
object AppLock {

    private const val KEY = "app_lock"

    /** False if the phone itself has no lock. */
    fun isAvailable(context: Context): Boolean = context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    fun isOn(context: Context): Boolean = context.settings.getBoolean(KEY, false) && isAvailable(context)

    fun turn(on: Boolean, activity: Activity) {
        activity.settings.edit { putBoolean(KEY, on) }
        hideInRecents(activity)
    }

    /** Without this, the list of recent apps shows a picture of the expenses. */
    fun hideInRecents(activity: Activity) {
        val hide = isOn(activity)
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> activity.setRecentsScreenshotEnabled(!hide)
            hide -> activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else -> activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
