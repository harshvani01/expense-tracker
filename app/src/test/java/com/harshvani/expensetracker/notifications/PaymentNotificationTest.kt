package com.harshvani.expensetracker.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentNotificationTest {

    private fun read(app: String, title: String, text: String) = PaymentNotification.from(app, title, text, time = 0)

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
    fun `SMS shown by a messaging app is not read`() {
        val sms = "Rs.250.00 debited from A/c XX1234 on 02-01-27 to SWIGGY. UPI Ref 700212345678"
        assertNull(read("com.google.android.apps.messaging", "VM-HDFCBK-S", sms))
        assertNull(read("com.whatsapp", "HDFC Bank", sms))
    }

    private companion object {
        const val GOOGLE_PAY = "com.google.android.apps.nbu.paisa.user"
    }
}
