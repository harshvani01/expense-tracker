package com.harshvani.expensetracker.notifications

import com.harshvani.expensetracker.payments.Payment
import com.harshvani.expensetracker.payments.PaymentParser
import com.harshvani.expensetracker.payments.PaymentReport

/** A notification of one of the [PaymentApps] together with the payment found in it. */
class PaymentNotification private constructor(packageName: String, text: String, payment: Payment, time: Long) :
    PaymentReport(packageName, text, payment, time) {

    override val fingerprint = hash("$packageName\n$time\n$text")

    companion object {
        /** For emails, the title is the sender. Shops send receipts too, but the bank reports the same payment. */
        private val BANK = Regex("""bank|\bsbi\b""", RegexOption.IGNORE_CASE)

        fun from(packageName: String, title: String, text: String, time: Long): PaymentNotification? {
            val app = PaymentApps.nameOf(packageName) ?: return null
            val payment = when {
                packageName != PaymentApps.GMAIL -> PaymentParser.parseNotification("$title\n$text")
                BANK.containsMatchIn(title) -> PaymentParser.parseMessage(title, text)
                else -> null
            } ?: return null
            val shownText = listOf(app, title, text).filter(String::isNotBlank).distinct().joinToString("\n")
            // Emails go on long after the payment details.
            return PaymentNotification(packageName, shownText.take(500), payment, time)
        }
    }
}
