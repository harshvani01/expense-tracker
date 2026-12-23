package com.harshvani.expensetracker.sms

import android.content.Context
import android.provider.Telephony
import java.security.MessageDigest

/** A bank message together with the payment found in it. */
class PaymentSms(val body: String, val time: Long, val payment: Payment) {

    /** Identifies the text. Spacing is ignored because SMS apps don't all store it the same way. */
    val fingerprint: String = MessageDigest.getInstance("SHA-256")
        .digest(body.trim().replace(WHITESPACE, " ").toByteArray())
        .toHexString()

    companion object {
        private val WHITESPACE = Regex("""\s+""")

        fun from(sender: String, body: String, time: Long): PaymentSms? =
            SmsParser.parse(sender, body)?.let { PaymentSms(body, time, it) }
    }
}

class InboxScan(val messageCount: Int, val payments: List<PaymentSms>)

fun scanInbox(context: Context): InboxScan {
    var count = 0
    val payments = mutableListOf<PaymentSms>()
    val columns = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
    context.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI, columns, null, null, "${Telephony.Sms.DATE} ASC")
        ?.use { cursor ->
            count = cursor.count
            while (cursor.moveToNext()) {
                val sender = cursor.getString(0) ?: continue
                val body = cursor.getString(1) ?: continue
                PaymentSms.from(sender, body, cursor.getLong(2))?.let(payments::add)
            }
        }
    return InboxScan(count, payments)
}
