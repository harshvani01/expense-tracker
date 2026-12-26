package com.harshvani.expensetracker.notifications

import android.content.ComponentName
import android.content.IntentFilter
import android.provider.Telephony
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AppChoiceTest {

    private val context = RuntimeEnvironment.getApplication()

    private fun nameIfRead(packageName: String) = AppChoice.nameIfRead(packageName, context)

    @Test
    fun `known apps can be turned off, others can be turned on`() {
        assertEquals("PhonePe", nameIfRead("com.phonepe.app"))
        assertEquals(null, nameIfRead("com.newbank"))
        AppChoice.turn(false, "com.phonepe.app", context)
        AppChoice.turn(true, "com.newbank", context)
        assertEquals(null, nameIfRead("com.phonepe.app"))
        assertEquals("com.newbank", nameIfRead("com.newbank"))
        AppChoice.turn(true, "com.phonepe.app", context)
        AppChoice.turn(false, "com.newbank", context)
        assertEquals("PhonePe", nameIfRead("com.phonepe.app"))
        assertEquals(null, nameIfRead("com.newbank"))
    }

    @Test
    fun `apps that show SMS or chats are never read`() {
        val smsReceiver = ComponentName("com.sms", "com.sms.Receiver")
        shadowOf(context.packageManager).apply {
            addReceiverIfNotPresent(smsReceiver)
            addIntentFilterForReceiver(smsReceiver, IntentFilter(Telephony.Sms.Intents.SMS_DELIVER_ACTION))
        }
        for (app in listOf("com.sms", "com.whatsapp")) {
            AppChoice.turn(true, app, context)
            assertEquals(null, nameIfRead(app))
        }
    }
}
