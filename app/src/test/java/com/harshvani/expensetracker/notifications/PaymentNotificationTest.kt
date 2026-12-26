package com.harshvani.expensetracker.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentNotificationTest {

    private fun read(app: String, title: String, text: String) =
        PaymentNotification.from(app, PaymentApps.nameOf(app) ?: "Other app", title, text, time = 0)

    @Test
    fun `text shown to the user names the app once`() {
        assertEquals("Google Pay\nYou paid ₹250 to Swiggy", read(GOOGLE_PAY, "Google Pay", "You paid ₹250 to Swiggy")?.text)
        assertEquals("Google Pay\nPayment successful\n₹250 paid to Swiggy", read(GOOGLE_PAY, "Payment successful", "₹250 paid to Swiggy")?.text)
    }

    @Test
    fun `only bank emails are read`() {
        val email = "Transaction alert\nDear Customer, Rs.250.00 is debited from your account ending 1234 towards VPA swiggy@icici (SWIGGY) on 02-01-27."
        assertEquals(250_00L, read(PaymentApps.GMAIL, "HDFC Bank InstaAlerts", email)?.payment?.amountPaise)
        assertEquals(250_00L, read(PaymentApps.GMAIL, "alerts@axis.bank.in", email)?.payment?.amountPaise)
        assertNull(read(PaymentApps.GMAIL, "Swiggy", email))
    }

    @Test
    fun `an app that the user added is read like a payment app`() {
        assertEquals("Other app\nPaid ₹250 to Swiggy", read("com.newbank", "Paid ₹250 to Swiggy", "")?.text)
        assertNull(read("com.newbank", "Rahul", "sent ₹250 to you"))
    }

    private companion object {
        const val GOOGLE_PAY = "com.google.android.apps.nbu.paisa.user"
    }
}
