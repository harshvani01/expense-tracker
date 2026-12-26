package com.harshvani.expensetracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** The most that the user wants to spend in a month on a category, or in total. */
@Entity(tableName = "budgets")
data class Budget(@PrimaryKey val category: Category, val amountPaise: Long)

/** How much of a budget was spent in a month. */
class BudgetUse(val category: Category, val limitPaise: Long, val spentPaise: Long) {

    val leftPaise get() = limitPaise - spentPaise

    /** The highest of the [WARNINGS] that was reached, in percent, or 0. */
    val warning: Int get() = WARNINGS.lastOrNull { spentPaise * 100 >= limitPaise * it } ?: 0

    companion object {
        private val WARNINGS = listOf(80, 100)

        /** Compares budgets with what was spent on each category. The total comes first, then those with the least left. */
        fun of(budgets: List<Budget>, spent: Map<Category, Long>): List<BudgetUse> {
            val total = spent.filterKeys { it.isSpending }.values.sum()
            return budgets
                .map { BudgetUse(it.category, it.amountPaise, if (it.category == Category.TOTAL) total else spent[it.category] ?: 0) }
                .sortedWith(compareBy<BudgetUse> { it.category != Category.TOTAL }.thenByDescending { it.spentPaise.toDouble() / it.limitPaise })
        }
    }
}
