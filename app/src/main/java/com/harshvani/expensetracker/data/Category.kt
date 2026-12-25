package com.harshvani.expensetracker.data

import android.os.Build

enum class Category(
    val label: String,
    val emoji: String,
    /** False for money that only moves around, such as paying a card bill whose purchases are already listed. */
    val isSpending: Boolean = true,
) {
    FOOD("Food", "🍔"),
    GROCERIES("Groceries", "🛒"),
    SHOPPING("Shopping", "🛍️"),
    ENTERTAINMENT("Entertainment", "🎬"),
    TRANSPORT("Transport", "🚕"),
    TRAVEL("Travel", "✈️"),
    // Android 8 doesn't have the receipt.
    BILLS("Bills", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) "🧾" else "📄"),
    HEALTH("Health", "💊"),
    CASH("Cash withdrawal", "🏧"),
    TRANSFERS("Transfers", "🔁", isSpending = false),
    MISC("Misc", "📦"),
}
