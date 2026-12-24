package com.harshvani.expensetracker.payments

import android.content.Context
import androidx.core.content.edit
import com.harshvani.expensetracker.settings

/** Where the app looks for payments. The user can turn each one on or off. */
enum class Source(val label: String, private val key: String) {
    SMS("Bank SMS", "read_sms"),
    NOTIFICATIONS("Payment notifications", "read_notifications");

    fun isOn(context: Context): Boolean = context.settings.getBoolean(key, true)

    fun turn(on: Boolean, context: Context) = context.settings.edit { putBoolean(key, on) }
}
