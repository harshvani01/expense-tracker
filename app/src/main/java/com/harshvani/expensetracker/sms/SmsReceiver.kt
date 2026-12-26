package com.harshvani.expensetracker.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.harshvani.expensetracker.BudgetAlerts
import com.harshvani.expensetracker.ExpenseApp
import com.harshvani.expensetracker.payments.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Runs for every incoming message, even when the app isn't open. */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION || !Source.SMS.isOn(context)) return
        // A long message arrives in several parts.
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent).orEmpty().filterNotNull()
        val first = parts.firstOrNull() ?: return
        val sender = first.displayOriginatingAddress ?: return
        val body = parts.joinToString("") { it.displayMessageBody.orEmpty() }
        val sms = PaymentSms.from(sender, body, time = System.currentTimeMillis(), sentAt = first.timestampMillis) ?: return

        val repository = (context.applicationContext as ExpenseApp).repository
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BudgetAlerts.show(repository.onSmsReceived(sms), context)
            } finally {
                pending.finish()
            }
        }
    }
}
