package com.harshvani.expensetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.YearMonth

/** The month between two arrows. Tapping it opens the [MonthPicker]. */
@Composable
fun MonthSwitcher(month: YearMonth, onChange: (by: Long) -> Unit, onOpenPicker: () -> Unit) {
    // Just as wide for every month, so that the arrows don't move when going through them.
    Row(Modifier.widthIn(max = 320.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onChange(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
        FilledTonalButton(onOpenPicker, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp)) {
            val style = MaterialTheme.typography.titleLarge
            Text(month.label(), maxLines = 1, style = style, autoSize = TextAutoSize.StepBased(maxFontSize = style.fontSize))
        }
        IconButton({ onChange(1) }, enabled = month < YearMonth.now()) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
        }
    }
}

/** A dialog with the months of a year. Tapping the year shows a choice of years instead. */
@Composable
fun MonthPicker(shown: YearMonth, onPick: (YearMonth) -> Unit, onDismiss: () -> Unit) {
    val now = YearMonth.now()
    var year by rememberSaveable { mutableIntStateOf(shown.year) }
    var choosingYear by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ year-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous year") }
                FilledTonalButton({ choosingYear = !choosingYear }, Modifier.weight(1f)) {
                    Text("$year", style = MaterialTheme.typography.titleLarge)
                }
                IconButton({ year++ }, enabled = year < now.year) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next year")
                }
            }
        },
        text = {
            if (choosingYear) {
                Grid((now.year - 11..now.year).toList(), chosen = year, current = now.year, label = Int::toString) {
                    year = it
                    choosingYear = false
                }
            } else {
                Grid(
                    options = (1..12).map { YearMonth.of(year, it) },
                    chosen = shown,
                    current = now,
                    label = YearMonth::shortLabel,
                    description = YearMonth::label,
                    onPick = onPick,
                )
            }
        },
        confirmButton = { TextButton({ onPick(now) }) { Text("This month") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Rows of three buttons. The [current] one has an outline, and anything after it is in the future. */
@Composable
private fun <T : Comparable<T>> Grid(
    options: List<T>,
    chosen: T,
    current: T,
    label: (T) -> String,
    description: (T) -> String = label,
    onPick: (T) -> Unit,
) {
    // Scrolls because the rows don't all fit when the phone is held sideways.
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
                    val modifier = Modifier.weight(1f).semantics { selected = option == chosen }
                    val padding = PaddingValues(0.dp)
                    val colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    val pick = { onPick(option) }
                    val text = @Composable {
                        Text(label(option), Modifier.clearAndSetSemantics { contentDescription = description(option) })
                    }
                    when (option) {
                        chosen -> Button(pick, modifier, contentPadding = padding) { text() }
                        current -> OutlinedButton(pick, modifier, colors = colors, contentPadding = padding) { text() }
                        else -> TextButton(pick, modifier, option < current, colors = colors, contentPadding = padding) { text() }
                    }
                }
            }
        }
    }
}
