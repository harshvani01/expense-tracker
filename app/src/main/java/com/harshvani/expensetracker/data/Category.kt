package com.harshvani.expensetracker.data

import android.os.Build
import java.io.Serializable

/** What an expense was for: one of the app's own categories, or one that the user made. */
data class Category(
    val label: String,
    val emoji: String,
    /** Identifies one of the app's own. Null if the user made it. */
    private val key: String? = null,
    /** False for money that only moves around, such as paying a card bill whose purchases are already listed. */
    val isSpending: Boolean = true,
) : Serializable {

    val isOwn get() = key == null

    /** How it is stored: "FOOD" if it's one of the app's own, or "🏠 Rent" if the user made it. */
    val stored get() = key ?: "$emoji $label"

    companion object {
        val FOOD = Category("Food", "🍔", "FOOD")
        val GROCERIES = Category("Groceries", "🛒", "GROCERIES")
        val SHOPPING = Category("Shopping", "🛍️", "SHOPPING")
        val ENTERTAINMENT = Category("Entertainment", "🎬", "ENTERTAINMENT")
        val TRANSPORT = Category("Transport", "🚕", "TRANSPORT")
        val TRAVEL = Category("Travel", "✈️", "TRAVEL")

        // Android 8 doesn't have the receipt.
        val BILLS = Category("Bills", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) "🧾" else "📄", "BILLS")
        val HEALTH = Category("Health", "💊", "HEALTH")
        val CASH = Category("Cash withdrawal", "🏧", "CASH")
        val TRANSFERS = Category("Transfers", "🔁", "TRANSFERS", isSpending = false)
        val MISC = Category("Misc", "📦", "MISC")

        /** Stands for all spending in budgets. Expenses can't have it. */
        val TOTAL = Category("All spending", "💰", "TOTAL")

        private val STANDARD = listOf(FOOD, GROCERIES, SHOPPING, ENTERTAINMENT, TRANSPORT, TRAVEL, BILLS, HEALTH, CASH, TRANSFERS, MISC)
        private val BY_KEY = (STANDARD + TOTAL).associateBy { it.key }

        /** All categories in the order they are offered. Misc comes last, for when nothing else fits. */
        fun allWith(own: List<Category>): List<Category> = STANDARD - MISC + own + MISC

        fun fromStored(text: String): Category =
            BY_KEY[text] ?: Category(label = text.substringAfter(' '), emoji = text.substringBefore(' '))
    }
}
