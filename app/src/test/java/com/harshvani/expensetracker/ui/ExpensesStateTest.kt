package com.harshvani.expensetracker.ui

import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class ExpensesStateTest {

    private fun expense(rupees: Long, category: Category) = Expense(
        amountPaise = rupees * 100, merchant = null, category = category, time = 0, account = null, reference = null, message = "",
    )

    @Test
    fun `cash withdrawals count as spending, transfers don't`() {
        val expenses = listOf(expense(100, Category.FOOD), expense(2_000, Category.CASH), expense(6_120, Category.TRANSFERS))
        val state = ExpensesState(YearMonth.of(2026, 12), expenses, hasHistory = true, categories = emptyList())
        assertEquals(2_100_00L, state.spentPaise)
        assertEquals(listOf(Category.CASH, Category.FOOD, Category.TRANSFERS), state.byCategory.map { it.category })
    }
}