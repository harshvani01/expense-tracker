package com.harshvani.expensetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.data.Spending
import com.harshvani.expensetracker.toLocalDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

class MonthTotal(val month: YearMonth, val spentPaise: Long)

/** The spending of twelve months, and how one of them compares to the month before. */
class Trend(private val shown: YearMonth, spending: List<Spending>, private val today: LocalDate) {

    private val byMonth = spending.filter { it.category.isSpending }.groupBy { YearMonth.from(it.time.toLocalDate()) }

    val months: List<MonthTotal> = twelveMonths(shown, today).map { MonthTotal(it, totalOf(it)) }

    /** Of the months that are over and in which something was spent, or null if there are none. */
    val averagePaise: Long? = months.filter { it.month < YearMonth.from(today) && it.spentPaise > 0 }
        .ifEmpty { null }
        ?.let { over -> over.sumOf { it.spentPaise } / over.size }

    /** A month that isn't over is compared to the same days of the one before. */
    private val lastDay = if (shown == YearMonth.from(today)) today.dayOfMonth else 31
    private val before = byMonth[shown.minusMonths(1)].orEmpty().filter { it.time.toLocalDate().dayOfMonth <= lastDay }
    private val beforeByCategory = before.groupBy({ it.category }, { it.amountPaise }).mapValues { it.value.sum() }

    /** How much more was spent than in the month before, or null if there is nothing to compare to. */
    val changePaise: Long? = if (before.isEmpty()) null else totalOf(shown) - before.sumOf { it.amountPaise }

    fun changeOf(total: CategoryTotal): Long? =
        if (before.isEmpty() || !total.category.isSpending) null else total.amountPaise - (beforeByCategory[total.category] ?: 0)

    private fun totalOf(month: YearMonth) = byMonth[month].orEmpty().sumOf { it.amountPaise }

    fun describe(): List<String> = listOfNotNull(
        changePaise?.let { change ->
            val month = shown.minusMonths(1).fullName()
            val time = if (lastDay < 31) "at this point in $month" else "in $month"
            when {
                change > 0 -> "${formatRupees(change)} more than $time"
                change < 0 -> "${formatRupees(-change)} less than $time"
                else -> "As much as $time"
            }
        },
        averagePaise?.let { "On average ${formatRupees(it / 100 * 100)} a month" },
    )

    companion object {
        /** The last twelve months, or the twelve before those and so on, so that they stay the same from one month to the next. */
        fun twelveMonths(shown: YearMonth, today: LocalDate): List<YearMonth> {
            val now = YearMonth.from(today)
            val last = now.minusMonths(ChronoUnit.MONTHS.between(shown, now) / 12 * 12)
            return (11L downTo 0).map(last::minusMonths)
        }
    }
}

/** What was spent in each month, as columns. Tapping one calls [onPick]. */
@Composable
fun TrendChart(months: List<MonthTotal>, shown: YearMonth, onPick: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    val highest = months.maxOf { it.spentPaise }.coerceAtLeast(1)
    Row(modifier.fillMaxWidth().height(200.dp).selectableGroup()) {
        months.forEach { total ->
            val month = total.month
            val isShown = month == shown
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.extraSmall)
                    .selectable(isShown, role = Role.Button) { onPick(month) }
                    .semantics { contentDescription = "${month.label()}: ${formatRupees(total.spentPaise)}" }
                    .padding(horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val color = if (isShown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(total.spentPaise.toFloat() / highest)
                            .background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                    )
                }
                Text(
                    month.initial(),
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isShown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
