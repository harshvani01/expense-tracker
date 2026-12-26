package com.harshvani.expensetracker.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.harshvani.expensetracker.data.Category
import com.harshvani.expensetracker.settings

/** The ways to show what the money was spent on. The app remembers the last one used. */
enum class Projection(val label: String) {
    PIE("Pie chart"),
    BARS("Bars");

    fun remember(context: Context) = context.settings.edit { putString(KEY, name) }

    companion object {
        private const val KEY = "projection"

        fun current(context: Context): Projection = context.settings.getString(KEY, null)?.let(::valueOf) ?: PIE
    }
}

/** How much was spent in a month, and on what. Tapping a category calls [onPick]. */
@Composable
fun SummaryPage(state: ExpensesState, onPick: (Category) -> Unit, header: @Composable () -> Unit, empty: @Composable () -> Unit) {
    val context = LocalContext.current
    var projection by remember { mutableStateOf(Projection.current(context)) }

    // The space at the bottom keeps the last category clear of the Add button.
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp)) {
        item { header() }
        if (state.expenses.isEmpty()) {
            item { empty() }
            return@LazyColumn
        }
        item {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 16.dp)) {
                Text("Spent", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatRupees(state.spentPaise), style = MaterialTheme.typography.displaySmall)
            }
        }
        if (state.spentPaise > 0) {
            item {
                ProjectionPicker(projection) {
                    projection = it
                    it.remember(context)
                }
            }
            if (projection == Projection.PIE) {
                item {
                    PieChart(
                        totals = state.byCategory.filter { it.category.isSpending },
                        colorOf = { it.color(state.categories) },
                        onPick = onPick,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
        items(state.byCategory, key = { it.category }) { total ->
            CategoryRow(total, state, projection) { onPick(total.category) }
        }
    }
}

@Composable
private fun ProjectionPicker(chosen: Projection, onChoose: (Projection) -> Unit) {
    val options = Projection.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
        options.forEachIndexed { index, option ->
            SegmentedButton(option == chosen, { onChoose(option) }, SegmentedButtonDefaults.itemShape(index, options.size)) {
                Text(option.label)
            }
        }
    }
}

@Composable
private fun CategoryRow(total: CategoryTotal, state: ExpensesState, projection: Projection, onClick: () -> Unit) {
    val category = total.category
    val amount = formatRupees(total.amountPaise)
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = "Show only ${category.label}", onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (projection == Projection.PIE) {
            val dot = if (category.isSpending) category.color(state.categories) else Color.Transparent
            Box(Modifier.padding(end = 12.dp).size(12.dp).background(dot, CircleShape))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // The amount moves to its own line if the text is too large for one.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${category.emoji}  ${category.label}")
                Text(
                    if (category.isSpending) "$amount (${formatShare(total.amountPaise, state.spentPaise)})" else amount,
                    Modifier.weight(1f),
                    textAlign = TextAlign.End,
                )
            }
            if (!category.isSpending) {
                Text(
                    "Not counted as spending",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (projection == Projection.BARS) {
                val share = total.amountPaise.toFloat() / state.spentPaise
                LinearProgressIndicator({ share }, Modifier.fillMaxWidth().clearAndSetSemantics {}, drawStopIndicator = {})
            }
        }
    }
}
