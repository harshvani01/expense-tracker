package com.harshvani.expensetracker.data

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
    BILLS("Bills", "🧾"),
    HEALTH("Health", "💊"),
    CASH("Cash withdrawal", "🏧"),
    TRANSFERS("Transfers", "🔁", isSpending = false),
    MISC("Misc", "📦"),
}
