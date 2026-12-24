package com.harshvani.expensetracker.data

import androidx.room.Room
import com.harshvani.expensetracker.sms.PaymentSms
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ExpenseRepositoryTest {

    private val database = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), ExpenseDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val repository = ExpenseRepository(database)

    @After
    fun close() = database.close()

    private fun sms(body: String, time: Long = NOON) = checkNotNull(PaymentSms.from("VM-MYBANK-S", body, time)) { body }

    private fun expenses() = runBlocking { repository.observe(0, Long.MAX_VALUE).first() }

    @Test
    fun `a message seen on arrival and in the inbox is one expense`() = runBlocking {
        repository.onSmsReceived(sms(UPI))
        // The SMS app may store it later and with different spacing.
        assertEquals(0, repository.addMissedFrom(listOf(sms(UPI.replace(". ", ".\n"), NOON + 90_000))))
        assertEquals(1, expenses().size)
    }

    @Test
    fun `inbox scan can overtake the arrival of the same message`() = runBlocking {
        assertEquals(1, repository.addMissedFrom(listOf(sms(CARD))))
        repository.onSmsReceived(sms(CARD))
        assertEquals(1, expenses().size)
    }

    @Test
    fun `two purchases with identical messages are both kept`() = runBlocking {
        repository.onSmsReceived(sms(CARD))
        // The second one was missed on arrival.
        val inbox = listOf(sms(CARD), sms(CARD, NOON + 60_000))
        assertEquals(1, repository.addMissedFrom(inbox))
        assertEquals(0, repository.addMissedFrom(inbox))
        assertEquals(listOf(NOON + 60_000, NOON), expenses().map { it.time })
    }

    @Test
    fun `a message delivered twice by the network is one expense`() = runBlocking {
        repository.onSmsReceived(sms(UPI))
        repository.onSmsReceived(sms(UPI, NOON + 5_000))
        assertEquals(1, expenses().size)
    }

    @Test
    fun `second message about the same payment is merged, whichever comes first`() = runBlocking {
        repository.onSmsReceived(sms(BARE))
        repository.onSmsReceived(sms(UPI, NOON + 5_000))
        assertEquals(listOf("SWIGGY" to Category.FOOD), expenses().map { it.merchant to it.category })

        repository.onSmsReceived(sms(UPI.replace("612345678901", "612345678902"), NOON + 3_600_000))
        repository.onSmsReceived(sms(BARE.replace("5,000.00", "4,750.00"), NOON + 3_605_000))
        assertEquals(2, expenses().size)
    }

    @Test
    fun `equal payments with different references are both kept`() = runBlocking {
        repository.onSmsReceived(sms(UPI))
        repository.onSmsReceived(sms(UPI.replace("612345678901", "612345678902"), NOON + 60_000))
        assertEquals(2, expenses().size)
    }

    @Test
    fun `deleted expense does not come back with the next scan`() = runBlocking {
        repository.addMissedFrom(listOf(sms(UPI)))
        repository.delete(expenses().single())
        assertEquals(0, repository.addMissedFrom(listOf(sms(UPI))))
        assertEquals(0, expenses().size)
    }

    @Test
    fun `category chosen for a shop applies to its past and future payments`() = runBlocking {
        repository.onSmsReceived(sms(CARD))
        repository.onSmsReceived(sms(CARD.replace("40", "55")))
        repository.setCategory(expenses().first(), Category.HEALTH, forWholeMerchant = true)
        repository.onSmsReceived(sms(CARD.replace("40", "70").replace("NEW SHOP", "New Shop")))
        assertEquals(List(3) { Category.HEALTH }, expenses().map { it.category })
    }

    @Test
    fun `category chosen for one payment leaves the others alone`() = runBlocking {
        repository.onSmsReceived(sms(CARD))
        repository.onSmsReceived(sms(CARD.replace("40", "55"), NOON + 60_000))
        repository.setCategory(expenses().first(), Category.HEALTH, forWholeMerchant = false)
        assertEquals(listOf(Category.HEALTH, Category.MISC), expenses().map { it.category })
    }

    @Test
    fun `expense added by hand is not merged with an SMS for the same amount`() = runBlocking {
        repository.save(byHand(250_00, "Lunch"))
        repository.onSmsReceived(sms(BARE))
        assertEquals(2, expenses().size)
    }

    @Test
    fun `editing an expense replaces it, and undoing a delete brings it back once`() = runBlocking {
        repository.save(byHand(100_00, "Auto"))
        repository.save(expenses().single().copy(amountPaise = 120_00))
        assertEquals(listOf(120_00L), expenses().map { it.amountPaise })

        val deleted = expenses().single()
        repository.delete(deleted)
        repository.save(deleted)
        assertEquals(listOf(deleted), expenses())
    }

    @Test
    fun `suggested category prefers what the user chose before over keywords`() = runBlocking {
        assertEquals(Category.FOOD, repository.suggestCategory("Lunch"))
        assertEquals(Category.MISC, repository.suggestCategory("Maid"))

        repository.save(byHand(500_00, "Maid", Category.BILLS))
        assertEquals(Category.BILLS, repository.suggestCategory("maid"))

        repository.setCategory(expenses().single(), Category.HEALTH, forWholeMerchant = true)
        assertEquals(Category.HEALTH, repository.suggestCategory("maid"))
    }

    @Test
    fun `transfers are never suggested for an expense added by hand`() = runBlocking {
        assertEquals(Category.MISC, repository.suggestCategory("Zerodha"))
    }

    private fun byHand(amountPaise: Long, name: String, category: Category = Category.MISC) = Expense(
        amountPaise = amountPaise, merchant = name, category = category, time = NOON, account = null, reference = null, message = "",
    )

    private companion object {
        const val NOON = 1_797_834_600_000L
        const val UPI = "Dear UPI user A/C X1234 debited by 250.0 on date 21Dec26 trf to SWIGGY Refno 612345678901. If not u? call 1800111109. -SBI"
        const val BARE = "Dear Customer, Your A/C XXXXX1234 has a debit by transfer of Rs 250.00 on 21/12/26. Avl Bal Rs 5,000.00.-SBI"
        const val CARD = "Rs.40.00 spent on your SBI Credit Card ending 1234 at NEW SHOP on 21/12/26. Trxn. not done by you?"
    }
}
