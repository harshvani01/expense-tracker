package com.harshvani.expensetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.Access
import com.harshvani.expensetracker.openAppInfo
import com.harshvani.expensetracker.payments.Source
import com.harshvani.expensetracker.sms.openServiceSmsPermission

/** Explains why access is missing and what will fix it. Has a "Not now" button if [onSkip] is given. */
@Composable
fun AccessCard(source: SourceState, modifier: Modifier = Modifier, onSkip: (() -> Unit)? = null) {
    Card(modifier.fillMaxWidth()) {
        val padding = Modifier.padding(16.dp)
        when (source.source) {
            Source.SMS -> SmsAccessPrompt(source.access, source.request, padding, onSkip)
            Source.NOTIFICATIONS -> NotificationAccessPrompt(source.access, source.request, padding, onSkip)
        }
    }
}

/** The steps differ depending on who said no. */
@Composable
private fun SmsAccessPrompt(access: Access, onRequest: () -> Unit, modifier: Modifier, onSkip: (() -> Unit)?) {
    val context = LocalContext.current
    when (access) {
        Access.GRANTED -> Unit

        Access.NOT_ASKED -> Prompt(
            title = "Read bank SMS",
            text = "Finds the payments in your bank's messages, old and new, and saves each one as an expense, " +
                "even when the app is closed. Nothing leaves this phone.",
            modifier = modifier,
            onSkip = onSkip,
        ) {
            Button(onRequest) { Text("Allow SMS access") }
        }

        Access.RESTRICTED -> Prompt(
            title = "Android blocked SMS access",
            text = "It does this to apps that don't come from the Play Store. You only need to unblock it once:",
            steps = listOf(
                "Tap Open app info below.",
                "Tap ⋮ in the top corner, then Allow restricted settings. Skip this step if you don't see it.",
                "Tap Permissions, then SMS, then Allow.",
                "Come back here.",
            ),
            modifier = modifier,
            onSkip = onSkip,
        ) {
            Button(context::openAppInfo) { Text("Open app info") }
            TextButton(onRequest) { Text("Try again") }
        }

        Access.DENIED -> Prompt(
            title = "SMS access is turned off",
            text = "To turn it on:",
            steps = listOf(
                "Tap Open app info below.",
                "Tap Permissions, then SMS, then Allow.",
                "Come back here.",
            ),
            modifier = modifier,
            onSkip = onSkip,
        ) {
            Button(context::openAppInfo) { Text("Open app info") }
            TextButton(onRequest) { Text("Try again") }
        }
    }
}

/** Android has a settings page for this instead of a dialog. */
@Composable
private fun NotificationAccessPrompt(access: Access, onRequest: () -> Unit, modifier: Modifier, onSkip: (() -> Unit)?) {
    val context = LocalContext.current
    when (access) {
        Access.GRANTED -> Unit

        Access.NOT_ASKED, Access.DENIED -> Prompt(
            title = "Read payment notifications",
            text = "Many banks no longer send an SMS for small UPI payments. The app can find them in notifications from " +
                "payment apps, bank apps and bank emails in Gmail, even when it's closed. It ignores all other notifications, " +
                "and nothing leaves this phone.",
            modifier = modifier,
            onSkip = onSkip,
        ) {
            Button(onRequest) { Text("Allow notification access") }
        }

        Access.RESTRICTED -> Prompt(
            title = "Notification access is still off",
            text = "If Android didn't let you turn it on, that's because the app doesn't come from the Play Store. " +
                "You only need to unblock it once:",
            steps = listOf(
                "Tap Open app info below.",
                "Tap ⋮ in the top corner, then Allow restricted settings.",
                "Come back here and tap Allow notification access.",
            ),
            modifier = modifier,
            onSkip = onSkip,
        ) {
            Button(context::openAppInfo) { Text("Open app info") }
            TextButton(onRequest) { Text("Allow notification access") }
        }
    }
}

@Composable
fun ServiceSmsPrompt(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Prompt(
        title = "Expecting to see payments?",
        text = "Xiaomi, Redmi and POCO phones hide bank messages behind one more permission. " +
            "Open the permission list, allow Service SMS (it may be called Notification SMS), then come back here.",
        modifier = modifier,
    ) {
        Button(context::openServiceSmsPermission) { Text("Open permissions") }
    }
}

@Composable
private fun Prompt(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    steps: List<String> = emptyList(),
    onSkip: (() -> Unit)? = null,
    buttons: @Composable () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(text, style = MaterialTheme.typography.bodyLarge)
        steps.forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${index + 1}.", style = MaterialTheme.typography.bodyLarge)
                Text(step, style = MaterialTheme.typography.bodyLarge)
            }
        }
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            buttons()
            if (onSkip != null) TextButton(onSkip) { Text("Not now") }
        }
    }
}
