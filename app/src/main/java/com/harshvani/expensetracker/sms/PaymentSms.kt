package com.harshvani.expensetracker.sms

import android.content.Context
import android.provider.Telephony
import com.harshvani.expensetracker.payments.Payment
import com.harshvani.expensetracker.payments.PaymentParser
import com.harshvani.expensetracker.payments.PaymentReport
import kotlin.time.Duration.Companion.days

/** A bank message together with the payment found in it. */
class PaymentSms private constructor(body: String, payment: Payment, time: Long, sentAt: Long) :
    PaymentReport(SMS, body, payment, time, sentAt) {

    /** Spacing is ignored because SMS apps don't all store it the same way. */
    override val fingerprint = hash(body.trim().replace(WHITESPACE, " "))

    companion object {
        private val WHITESPACE = Regex("""\s+""")

        fun from(sender: String, body: String, time: Long, sentAt: Long = time): PaymentSms? {
            val payment = PaymentParser.parseMessage(sender, body) ?: return null
            // The network sets this time, and not always correctly.
            val isPlausible = sentAt in time - 1.days.inWholeMilliseconds..time
            return PaymentSms(body, payment, time, if (isPlausible) sentAt else time)
        }
    }
}

class InboxScan(val messageCount: Int, val payments: List<PaymentSms>)

fun scanInbox(context: Context): InboxScan {
    var count = 0
    val payments = mutableListOf<PaymentSms>()
    val columns = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.DATE_SENT)
    context.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI, columns, null, null, "${Telephony.Sms.DATE} ASC")
        ?.use { cursor ->
            count = cursor.count
            while (cursor.moveToNext()) {
                val sender = cursor.getString(0) ?: continue
                val body = cursor.getString(1) ?: continue
                PaymentSms.from(sender, body, time = cursor.getLong(2), sentAt = cursor.getLong(3))?.let(payments::add)
            }
        }
    return InboxScan(count, payments)
}
