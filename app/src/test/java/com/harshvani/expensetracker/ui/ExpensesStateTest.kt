package com.harshvani.expensetracker.ui

import com.harshvani.expensetracker.data.Budget
import com.harshvani.expensetracker.data.BudgetUse
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Expense
import com.harshvani.expensetracker.data.Spending
import com.harshvani.expensetracker.startMillis
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ExpensesStateTest {

    private val december = YearMonth.of(2026, 12)
    private val christmas = LocalDate.of(2026, 12, 25)

    private fun expense(rupees: Long, category: Category) = Expense(
        amountPaise = rupees * 100, merchant = null, category = category, time = 0, account = null, reference = null, message = "",
    )

    private fun state(expenses: List<Expense>, budgets: List<Budget> = emptyList()) =
        ExpensesState(december, christmas, expenses, hasHistory = true, categories = emptyList(), budgets, Trend(december, emptyList(), christmas))

    private fun spent(rupees: Long, category: Category, month: YearMonth, day: Int) =
        Spending(month.startMillis() + (day - 1) * 86_400_000L + 43_200_000, rupees * 100, category)

    @Test
    fun `cash withdrawals count as spending, transfers don't`() {
        val state = state(listOf(expense(100, Category.FOOD), expense(2_000, Category.CASH), expense(6_120, Category.TRANSFERS)))
        assertEquals(2_100_00L, state.spentPaise)
        assertEquals(listOf(Category.CASH, Category.FOOD, Category.TRANSFERS), state.byCategory.map { it.category })
    }

    @Test
    fun `budgets warn at 80 and 100 percent, the total leaves out transfers`() {
        val budgets = listOf(Budget(Category.FOOD, 1_000_00), Budget(Category.TOTAL, 1_000_00), Budget(Category.TRAVEL, 500_00))
        fun warnings(food: Long) = state(listOf(expense(food, Category.FOOD), expense(6_120, Category.TRANSFERS)), budgets).budgets
            .map { Triple(it.category, it.spentPaise / 100, it.warning) }
        assertEquals(listOf(Triple(Category.TOTAL, 799L, 0), Triple(Category.FOOD, 799L, 0), Triple(Category.TRAVEL, 0L, 0)), warnings(799))
        assertEquals(listOf(80, 80, 0), warnings(800).map { it.third })
        assertEquals(listOf(100, 100, 0), warnings(1_000).map { it.third })
    }

    @Test
    fun `what is left of a budget is divided by the days left in the current month`() {
        val budget = BudgetUse(Category.FOOD, limitPaise = 1_000_00, spentPaise = 300_00)
        assertEquals("₹700 left, ₹100 a day", budget.whatIsLeft(december, christmas))
        assertEquals("₹700 left, ₹700 a day", budget.whatIsLeft(december, LocalDate.of(2026, 12, 31)))
        assertEquals("₹700 left", budget.whatIsLeft(december.minusMonths(1), christmas))
        assertEquals("₹50 over", BudgetUse(Category.FOOD, 1_000_00, 1_050_00).whatIsLeft(december, christmas))
    }

    @Test
    fun `the current month is compared to the same days of the month before`() {
        val november = december.minusMonths(1)
        val spending = listOf(
            spent(100, Category.FOOD, november, 25), spent(400, Category.FOOD, november, 26), spent(50, Category.TRAVEL, november, 1),
            spent(9_000, Category.TRANSFERS, november, 2), spent(300, Category.FOOD, december, 5),
        )
        val now = Trend(december, spending, christmas)
        assertEquals(150_00L, now.changePaise)
        assertEquals(200_00L, now.changeOf(CategoryTotal(Category.FOOD, 300_00)))
        assertEquals(listOf("₹150 more than at this point in November", "On average ₹550 a month"), now.describe())
        assertEquals(null, Trend(november, spending, christmas).changePaise)
        // Once December is over, all of November counts.
        assertEquals(-250_00L, Trend(december, spending, LocalDate.of(2027, 1, 3)).changePaise)
    }

    @Test
    fun `the twelve months stay the same from one month to the next`() {
        val year = (1..12).map { YearMonth.of(2026, it) }
        assertEquals(year, Trend.twelveMonths(december, christmas))
        assertEquals(year, Trend.twelveMonths(YearMonth.of(2026, 1), christmas))
        assertEquals(year.map { it.minusYears(1) }, Trend.twelveMonths(YearMonth.of(2025, 12), christmas))
    }
}