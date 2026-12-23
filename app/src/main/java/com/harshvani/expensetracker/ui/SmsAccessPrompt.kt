package com.harshvani.expensetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.harshvani.expensetracker.sms.SmsAccess
import com.harshvani.expensetracker.sms.openAppInfo
import com.harshvani.expensetracker.sms.openServiceSmsPermission

/** Explains why SMS access is missing and what will fix it. The steps differ depending on who said no. */
@Composable
fun SmsAccessPrompt(access: SmsAccess, onRequest: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    when (access) {
        SmsAccess.GRANTED -> Unit

        SmsAccess.NOT_ASKED -> Prompt(
            title = "Let the app read your bank messages",
            text = "It finds the payments in them and saves each one as an expense. " +
                "Everything stays on this phone. The app has no internet access.",
            modifier = modifier,
        ) {
            Button(onRequest) { Text("Allow SMS access") }
        }

        SmsAccess.RESTRICTED -> Prompt(
            title = "Android blocked SMS access",
            text = "It does this to apps that don't come from the Play Store. You only need to unblock it once:",
            steps = listOf(
                "Tap Open app info below.",
                "Tap ⋮ in the top corner, then Allow restricted settings. Skip this step if you don't see it.",
                "Tap Permissions, then SMS, then Allow.",
                "Come back here.",
            ),
            modifier = modifier,
        ) {
            Button(context::openAppInfo) { Text("Open app info") }
            TextButton(onRequest) { Text("Try again") }
        }

        SmsAccess.DENIED -> Prompt(
            title = "SMS access is turned off",
            text = "The app can't find your payments without it. To turn it on:",
            steps = listOf(
                "Tap Open app info below.",
                "Tap Permissions, then SMS, then Allow.",
                "Come back here.",
            ),
            modifier = modifier,
        ) {
            Button(context::openAppInfo) { Text("Open app info") }
            TextButton(onRequest) { Text("Try again") }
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
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons() }
    }
}
