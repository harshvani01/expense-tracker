package com.harshvani.expensetracker.data

enum class Category(
    val label: String,
    val emoji: String,
    /**
     * False for money that only moves around: card bills, whose purchases are already listed, and
     * cash withdrawals, whose purchases are added by hand.
     */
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
    CASH("Cash withdrawn", "🏧", isSpending = false),
    TRANSFERS("Transfers", "🔁", isSpending = false),
    MISC("Misc", "📦"),
}
