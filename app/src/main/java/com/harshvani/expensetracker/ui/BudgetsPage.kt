package com.harshvani.expensetracker.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.harshvani.expensetracker.BudgetAlerts
import com.harshvani.expensetracker.data.BudgetUse
import com.harshvani.expensetracker.data.Category
import java.time.LocalDate
import java.time.YearMonth

/** Where the user sets the budgets. What is typed is saved right away. */
@Composable
fun BudgetsPage(viewModel: ExpensesViewModel, state: ExpensesState, snackbar: SnackbarHostState, onBack: () -> Unit) {
    SubPage("Budgets", snackbar, onBack) {
        AlertSwitch()
        SectionTitle("The most you want to spend in a month")
        val limits = state.budgets.associate { it.category to it.limitPaise }
        (listOf(Category.TOTAL) + state.categories.filter { it.isSpending }).forEach { category ->
            BudgetField(category, limits[category]) { viewModel.setBudget(category, it) }
        }
    }
}

@Composable
private fun BudgetField(category: Category, limitPaise: Long?, onChange: (Long?) -> Unit) {
    var text by rememberSaveable(category) { mutableStateOf(limitPaise?.let(::amountInput).orEmpty()) }
    ListItem(
        leadingContent = { Text(category.emoji) },
        trailingContent = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    if (it.isBlank()) onChange(null) else parseRupees(it)?.let(onChange)
                },
                modifier = Modifier.width(144.dp).semantics { contentDescription = "Budget for ${category.label}" },
                // The end of a list item has small text otherwise.
                textStyle = MaterialTheme.typography.bodyLarge,
                prefix = { Text("₹", style = MaterialTheme.typography.bodyLarge) },
                isError = text.isNotBlank() && parseRupees(text) == null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            )
        },
        colors = rowColors,
    ) {
        Text(category.label)
    }
}

@Composable
private fun AlertSwitch() {
    val activity = checkNotNull(LocalActivity.current)
    var isOn by remember { mutableStateOf(BudgetAlerts.isOn(activity)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        isOn = granted
        // After two refusals, Android no longer asks. Its settings are the only way then.
        if (!granted && !activity.canAskAgain()) activity.openNotificationSettings()
    }
    // The user may have come back from those settings.
    LifecycleResumeEffect(Unit) {
        isOn = BudgetAlerts.isOn(activity)
        onPauseOrDispose {}
    }
    ListItem(
        Modifier.toggleable(isOn, role = Role.Switch) { on ->
            BudgetAlerts.turn(on, activity)
            isOn = BudgetAlerts.isOn(activity)
            when {
                isOn == on -> Unit
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> activity.openNotificationSettings()
            }
        },
        trailingContent = { Switch(isOn, onCheckedChange = null) },
        supportingContent = { Text("When a payment takes you to 80% or 100% of a budget") },
        colors = rowColors,
    ) {
        Text("Notify me")
    }
}

private fun Activity.canAskAgain() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)

private fun Activity.openNotificationSettings() =
    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

/** How much of a budget is used, as a bar and in words. */
@Composable
fun BudgetRow(budget: BudgetUse, month: YearMonth, modifier: Modifier = Modifier) {
    val isOver = budget.leftPaise < 0
    val alarm = MaterialTheme.colorScheme.error
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // The amount moves to its own line if the text is too large for one.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${budget.category.emoji}  ${budget.category.label}")
            Text("${formatRupees(budget.spentPaise)} of ${formatRupees(budget.limitPaise)}", Modifier.weight(1f), textAlign = TextAlign.End)
        }
        LinearProgressIndicator(
            progress = { (budget.spentPaise.toFloat() / budget.limitPaise).coerceAtMost(1f) },
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            color = if (isOver) alarm else ProgressIndicatorDefaults.linearColor,
            drawStopIndicator = {},
        )
        Text(
            budget.whatIsLeft(month, LocalDate.now()),
            style = MaterialTheme.typography.bodySmall,
            color = if (isOver) alarm else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Such as "₹600 left, ₹100 a day". */
fun BudgetUse.whatIsLeft(month: YearMonth, today: LocalDate): String {
    if (leftPaise < 0) return "${formatRupees(-leftPaise)} over"
    val left = "${formatRupees(leftPaise)} left"
    if (month != YearMonth.from(today) || leftPaise == 0L) return left
    val days = month.lengthOfMonth() - today.dayOfMonth + 1
    // Whole rupees are exact enough for this.
    return "$left, ${formatRupees(leftPaise / days / 100 * 100)} a day"
}
