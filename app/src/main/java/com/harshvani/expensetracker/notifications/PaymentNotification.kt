package com.harshvani.expensetracker.notifications

import com.harshvani.expensetracker.payments.Payment
import com.harshvani.expensetracker.payments.PaymentParser
import com.harshvani.expensetracker.payments.PaymentReport

/** A notification of a payment, bank or mail app together with the payment found in it. */
class PaymentNotification private constructor(packageName: String, text: String, payment: Payment, time: Long) :
    PaymentReport(packageName, text, payment, time) {

    override val fingerprint = hash("$packageName\n$time\n$text")

    companion object {
        /** For emails, the title is the sender. Shops send receipts too, but the bank reports the same payment. */
        private val BANK = Regex("""bank|\bsbi\b""", RegexOption.IGNORE_CASE)

        fun from(packageName: String, appName: String, title: String, text: String, time: Long): PaymentNotification? {
            val payment = when {
                !PaymentApps.isMailApp(packageName) -> PaymentParser.parseNotification("$title\n$text")
                BANK.containsMatchIn(title) -> PaymentParser.parseMessage(title, text)
                else -> null
            } ?: return null
            val shownText = listOf(appName, title, text).filter(String::isNotBlank).distinct().joinToString("\n")
            // Emails go on long after the payment details.
            return PaymentNotification(packageName, shownText.take(500), payment, time)
        }
    }
}
