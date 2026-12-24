package com.harshvani.expensetracker.payments

import java.security.MessageDigest

/** A message or notification about a payment. One payment can be reported several times. */
abstract class PaymentReport(
    /** [SMS], or the package name of the app that showed the notification. */
    val reporter: String,
    val text: String,
    val payment: Payment,
    /** When it reached this phone. */
    val time: Long,
    /** When it was sent, which is earlier than [time] if the phone had no signal. */
    val sentAt: Long = time,
) {
    /** The same whenever Android hands over the same message or notification again. */
    abstract val fingerprint: String

    companion object {
        const val SMS = "sms"

        fun hash(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).toHexString()
    }
}
