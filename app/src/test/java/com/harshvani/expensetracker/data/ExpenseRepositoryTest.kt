package com.harshvani.expensetracker.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.harshvani.expensetracker.notifications.PaymentApps
import com.harshvani.expensetracker.notifications.PaymentNotification
import com.harshvani.expensetracker.payments.PaymentReport
import com.harshvani.expensetracker.sms.PaymentSms
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ExpenseRepositoryTest {

    private val databases = mutableListOf<ExpenseDatabase>()
    private val database = newDatabase()
    private val repository = ExpenseRepository(database)

    private fun newDatabase() = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), ExpenseDatabase::class.java)
        .allowMainThreadQueries()
        .build()
        .also(databases::add)

    @After
    fun close() = databases.forEach { it.close() }

    private fun sms(body: String, time: Long = NOON, sentAt: Long = time) =
        checkNotNull(PaymentSms.from("VM-MYBANK-S", body, time, sentAt)) { body }

    private fun notification(text: String, time: Long = NOON, app: String = GOOGLE_PAY) =
        checkNotNull(PaymentNotification.from(app, checkNotNull(PaymentApps.nameOf(app)), if (app == PaymentApps.GMAIL) "HDFC Bank" else "", text, time)) { text }

    private suspend fun receive(vararg reports: PaymentReport) = reports.forEach {
        if (it is PaymentSms) repository.onSmsReceived(it) else repository.onNotification(it as PaymentNotification)
    }

    private fun <T> List<T>.permutations(): List<List<T>> =
        if (isEmpty()) listOf(emptyList()) else flatMap { first -> (this - first).permutations().map { listOf(first) + it } }

    private fun expenses(repository: ExpenseRepository = this.repository) =
        runBlocking { repository.observe(0, Long.MAX_VALUE).first() }

    private suspend fun setCategory(expense: Expense, category: Category, forWholeMerchant: Boolean) =
        repository.change(expense.copy(category = category), categoryForAll = forWholeMerchant)

    private suspend fun exportedFile() = ByteArrayOutputStream().also { repository.export().write(it) }.toByteArray()

    private suspend fun ExpenseRepository.import(file: ByteArray) =
        import(Backup.read(file.inputStream())).let { it.added to it.alreadyHere }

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
        setCategory(expenses().first(), Category.HEALTH, forWholeMerchant = true)
        repository.onSmsReceived(sms(CARD.replace("40", "70").replace("NEW SHOP", "New Shop")))
        assertEquals(List(3) { Category.HEALTH }, expenses().map { it.category })
    }

    @Test
    fun `category chosen for one payment leaves the others alone`() = runBlocking {
        repository.onSmsReceived(sms(CARD))
        repository.onSmsReceived(sms(CARD.replace("40", "55"), NOON + 60_000))
        setCategory(expenses().first(), Category.HEALTH, forWholeMerchant = false)
        assertEquals(listOf(Category.HEALTH, Category.MISC), expenses().map { it.category })
    }

    @Test
    fun `name chosen for a shop applies to its past and future payments`() = runBlocking {
        repository.onSmsReceived(sms(CARD))
        repository.onSmsReceived(sms(CARD.replace("40", "55")))
        repository.change(expenses().first().copy(name = "Milk"), categoryForAll = false, nameForAll = true)
        repository.onSmsReceived(sms(CARD.replace("40", "70")))
        assertEquals(List(3) { Triple("Milk", "NEW SHOP", Category.MISC) }, expenses().map { Triple(it.name, it.merchant, it.category) })
        setCategory(expenses().first(), Category.HEALTH, forWholeMerchant = true)
        repository.onSmsReceived(sms(CARD.replace("40", "80")))
        assertEquals(List(4) { "Milk" to Category.HEALTH }, expenses().map { it.name to it.category })
        assertEquals(Category.HEALTH, repository.suggestCategory("milk"))
    }

    @Test
    fun `a payment with a changed amount is still recognised`() = runBlocking {
        receive(notification("You paid ₹250 to Swiggy"))
        repository.change(expenses().single().withAmount(100_00), categoryForAll = false)
        receive(sms(UPI, NOON + 5_000))
        assertEquals(100_00L to 250_00L, expenses().single().run { amountPaise to reportedPaise })
        repository.change(expenses().single().withAmount(250_00), categoryForAll = false)
        assertEquals(250_00L to null, expenses().single().run { amountPaise to reportedPaise })
    }

    @Test
    fun `changing or deleting an own category changes its expenses`() = runBlocking {
        val pets = Category("Pets", "🐶")
        val animals = Category("Animals", "🌍")
        repository.addCategory(pets)
        repository.onSmsReceived(sms(CARD))
        setCategory(expenses().single(), pets, forWholeMerchant = true)
        repository.setBudget(pets, 500_00)
        repository.changeCategory(pets, animals)
        assertEquals(listOf(Budget(animals, 500_00)), repository.budgets.first())
        repository.onSmsReceived(sms(CARD.replace("40", "55"), NOON + 60_000))
        assertEquals(listOf(animals, animals), expenses().map { it.category })
        assertEquals(listOf(animals), repository.categories.first().filter { it.isOwn })

        repository.deleteCategory(animals)
        repository.onSmsReceived(sms(CARD.replace("40", "70"), NOON + 120_000))
        assertEquals(List(3) { Category.MISC }, expenses().map { it.category })
        assertEquals(emptyList<Category>(), repository.categories.first().filter { it.isOwn })
        assertEquals(emptyList<Budget>(), repository.budgets.first())
    }

    @Test
    fun `search looks at names, categories, references and amounts`() = runBlocking {
        receive(sms(UPI), sms(CARD, NOON + 60_000))
        repository.save(byHand(55_00, "100% juice", Category.FOOD))
        repository.change(expenses().first { it.merchant == "NEW SHOP" }.withAmount(20_00).copy(name = "Milk"), categoryForAll = false)
        suspend fun found(text: String, paise: Long? = null) = repository.search(text, paise).first().map { it.merchant }
        assertEquals(listOf("SWIGGY"), found("swig"))
        assertEquals(listOf("NEW SHOP"), found("milk"))
        assertEquals(listOf("100% juice", "SWIGGY"), found("food"))
        assertEquals(listOf("SWIGGY"), found("612345678901"))
        assertEquals(listOf("100% juice"), found("0%"))
        assertEquals(emptyList<String>(), found("_"))
        assertEquals(listOf("NEW SHOP"), found("20", 20_00))
        assertEquals(listOf("NEW SHOP"), found("40", 40_00))
        repository.delete(expenses().first { it.merchant == "SWIGGY" })
        assertEquals(emptyList<String>(), found("swig"))
    }

    @Test
    fun `a payment that uses up a budget is reported once`() = runBlocking {
        repository.setBudget(Category.FOOD, 300_00)
        repository.setBudget(Category.TOTAL, 1_000_00)
        val now = System.currentTimeMillis()
        fun warnings(uses: List<BudgetUse>) = uses.map { it.category to it.warning }
        // Last month's payments and those of other categories don't count.
        repository.onSmsReceived(sms(UPI.replace("612345678901", "612345678900"), now - 40 * 86_400_000L))
        assertEquals(emptyList<Any>(), warnings(repository.onSmsReceived(sms(CARD, now - 60_000))))
        assertEquals(listOf(Category.FOOD to 80), warnings(repository.onNotification(notification("You paid ₹250 to Swiggy", now - 5_000))))
        assertEquals(emptyList<Any>(), warnings(repository.onSmsReceived(sms(UPI, now))))
        assertEquals(listOf(Category.FOOD to 100), warnings(repository.onSmsReceived(sms(CARD.replace("40.00", "50.00").replace("NEW SHOP", "ZOMATO"), now))))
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

        setCategory(expenses().single(), Category.HEALTH, forWholeMerchant = true)
        assertEquals(Category.HEALTH, repository.suggestCategory("maid"))
    }

    @Test
    fun `transfers are never suggested for an expense added by hand`() = runBlocking {
        assertEquals(Category.MISC, repository.suggestCategory("Zerodha"))
    }

    @Test
    fun `a payment reported in several ways is one expense, in any order`() = runBlocking {
        val reports = listOf(
            notification("You paid ₹250 to Swiggy"),
            sms(BARE, NOON + 5_000),
            sms(UPI.replace("SWIGGY", "swiggy@icici"), NOON + 8_000),
            notification(EMAIL, NOON + 60_000, PaymentApps.GMAIL),
        )
        for (order in reports.permutations()) {
            database.clearAllTables()
            receive(*order.toTypedArray())
            val expense = expenses().single()
            assertEquals(listOf(Category.FOOD, NOON, "1234", "612345678901"), expense.run { listOf(category, time, account, reference) })
            assertEquals("Swiggy", expense.merchant?.lowercase()?.replaceFirstChar(Char::uppercase))
            reports.forEach { assertEquals(true, it.text in expense.message) }
        }
    }

    @Test
    fun `two payments of the same amount stay two, in any order`() = runBlocking {
        val later = NOON + 180_000
        val reports = listOf(
            notification("You paid ₹250 to Swiggy"),
            sms(UPI, NOON + 5_000),
            notification("You paid ₹250 to Swiggy", later),
            sms(UPI.replace("612345678901", "612345678902"), later + 5_000),
        )
        receive(*reports.toTypedArray())
        assertEquals(
            listOf(later to "612345678902", NOON to "612345678901").map { it to setOf(GOOGLE_PAY, PaymentReport.SMS) },
            expenses().map { (it.time to it.reference) to it.reportedBy },
        )
        for (order in reports.permutations()) {
            database.clearAllTables()
            receive(*order.toTypedArray())
            assertEquals(2, expenses().size)
        }
    }

    @Test
    fun `equal payments with two payment apps are both kept, unless they name the same shop`() = runBlocking {
        receive(notification("You paid ₹20 to Ramesh Tea Stall"), notification("Paid ₹20 to City Parking", NOON + 60_000, PHONE_PE))
        assertEquals(2, expenses().size)
        receive(notification("You paid ₹299 to Jio"), notification("Recharge of ₹299 successful for Jio Mobile", NOON + 5_000, PHONE_PE))
        assertEquals(3, expenses().size)
    }

    @Test
    fun `an SMS that was held up for lack of signal still finds its notification`() = runBlocking {
        receive(notification("You paid ₹250 to Swiggy"), sms(UPI, time = NOON + 3_600_000, sentAt = NOON + 5_000))
        assertEquals(listOf(NOON), expenses().map { it.time })
        // Without that, reports an hour apart are about different payments.
        receive(notification("You paid ₹250 to Swiggy", NOON + 7_200_000), sms(CARD.replace("40", "250"), NOON + 10_800_000))
        assertEquals(3, expenses().size)
    }

    @Test
    fun `cash from an ATM is not merged with a payment of the same amount`() = runBlocking {
        receive(sms("Rs.250 withdrawn from A/c X1234 at SBI ATM ANDHERI on 21Dec26."), notification("You paid ₹250 to Swiggy", NOON + 60_000))
        assertEquals(2, expenses().size)
    }

    @Test
    fun `a notification shown again is not another payment, the same text later is`() = runBlocking {
        receive(notification("You paid ₹20 to Ramesh"), notification("You paid ₹20 to Ramesh"))
        receive(notification("You paid ₹20 to Ramesh! You won a scratch card", NOON + 10_000))
        assertEquals(listOf("Google Pay\nYou paid ₹20 to Ramesh"), expenses().map { it.message })
        receive(notification("You paid ₹20 to Ramesh", NOON + 3_600_000))
        assertEquals(2, expenses().size)
    }

    @Test
    fun `deleted payment stays deleted when something else reports it too`() = runBlocking {
        receive(notification("You paid ₹250 to Swiggy"))
        val deleted = expenses().single()
        repository.delete(deleted)
        receive(sms(BARE, NOON + 3_000), sms(UPI, NOON + 5_000))
        assertEquals(0, repository.addMissedFrom(listOf(sms(UPI, NOON + 5_000))))
        assertEquals(emptyList<Expense>(), expenses())
        assertEquals(false, repository.hasExpenses.first())

        repository.save(deleted)
        assertEquals(listOf(deleted), expenses())
    }

    @Test
    fun `reading SMS after a while adds only payments the notifications missed`() = runBlocking {
        receive(notification("You paid ₹250 to Swiggy"), notification("You paid ₹40 to New Shop", NOON + 86_400_000))
        val inbox = listOf(sms(UPI, NOON + 5_000), sms(CARD.replace("40", "99"), NOON + 60_000), sms(CARD, NOON + 86_405_000))
        assertEquals(1, repository.addMissedFrom(inbox))
        assertEquals(listOf(40_00L, 99_00L, 250_00L), expenses().map { it.amountPaise })
    }

    @Test
    fun `the user's category survives a second report`() = runBlocking {
        receive(notification("You paid ₹250 to Swiggy"))
        setCategory(expenses().single(), Category.ENTERTAINMENT, forWholeMerchant = false)
        receive(sms(UPI, NOON + 5_000))
        assertEquals(listOf(Category.ENTERTAINMENT), expenses().map { it.category })
    }

    @Test
    fun `expenses from version 1 are kept and still recognised`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val file = context.getDatabasePath("expenses.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            old.execSQL("CREATE TABLE expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountPaise INTEGER NOT NULL, merchant TEXT COLLATE NOCASE, category TEXT NOT NULL, time INTEGER NOT NULL, account TEXT, reference TEXT, message TEXT NOT NULL)")
            old.execSQL("CREATE INDEX index_expenses_time ON expenses (time)")
            old.execSQL("CREATE INDEX index_expenses_reference ON expenses (reference)")
            old.execSQL("CREATE TABLE merchant_rules (merchant TEXT NOT NULL COLLATE NOCASE, category TEXT NOT NULL, PRIMARY KEY(merchant))")
            old.execSQL("CREATE TABLE seen_sms (fingerprint TEXT NOT NULL, live INTEGER NOT NULL, inbox INTEGER NOT NULL, PRIMARY KEY(fingerprint))")
            old.execSQL("INSERT INTO expenses VALUES (1, 25000, 'SWIGGY', 'FOOD', $NOON, '1234', NULL, 'the SMS'), (2, 25000, 'Lunch', 'FOOD', $NOON, NULL, NULL, '')")
            old.version = 1
        }
        val upgraded = ExpenseDatabase.create(context)
        val repository = ExpenseRepository(upgraded)
        assertEquals(listOf("Lunch" to true, "SWIGGY" to false), repository.observe(0, Long.MAX_VALUE).first().map { it.merchant to it.isManual })
        repository.onNotification(notification("You paid ₹250 to Swiggy", NOON + 5_000))
        assertEquals(2, repository.observe(0, Long.MAX_VALUE).first().size)

        val swiggy = repository.observe(0, Long.MAX_VALUE).first().last()
        repository.change(swiggy.copy(name = "Dinner", category = Category.HEALTH), categoryForAll = false)
        assertEquals(Category.HEALTH, repository.suggestCategory("dinner"))
        upgraded.close()
    }

    @Test
    fun `everything comes back on a new phone, whether the file or the inbox is read first`() = runBlocking {
        fun inbox(delay: Long) = listOf(
            sms(CARD, NOON + 60_000 + delay),
            sms(CARD, NOON + 120_000 + delay),
            sms(UPI, NOON + 180_000 + delay),
            sms(BARE.replace("250.00", "99.00"), NOON + 240_000 + delay),
        )
        repository.addMissedFrom(inbox(delay = 0))
        receive(notification("You paid ₹20 to Ramesh", NOON + 300_000))
        repeat(2) { repository.save(byHand(50_00, "Auto")) }
        val kids = Category("Kids", "👶")
        repository.addCategory(kids)
        repository.setBudget(kids, 500_00)
        repository.change(expenses().first { it.merchant == "NEW SHOP" }.copy(name = "School", category = kids), categoryForAll = true, nameForAll = true)
        repository.change(expenses().first { it.merchant == "SWIGGY" }.withAmount(120_00), categoryForAll = false)
        repository.delete(expenses().first { it.amountPaise == 99_00L })
        val file = exportedFile()

        for (fileFirst in listOf(true, false)) {
            val newPhone = ExpenseRepository(newDatabase())
            if (fileFirst) assertEquals(6 to 0, newPhone.import(file))
            // The message app of the new phone has slightly different times.
            newPhone.addMissedFrom(inbox(delay = 2_000))
            if (!fileFirst) assertEquals(3 to 3, newPhone.import(file))
            assertEquals(0 to 6, newPhone.import(file))
            assertEquals(expenses().map { it.copy(id = 0) }, expenses(newPhone).map { it.copy(id = 0) })

            newPhone.onSmsReceived(sms(CARD.replace("40", "70"), NOON + 86_400_000))
            assertEquals(kids to "School", expenses(newPhone).first().run { category to name })
            assertEquals(repository.categories.first(), newPhone.categories.first())
            assertEquals(listOf(Budget(kids, 500_00)), newPhone.budgets.first())
        }
    }

    @Test
    fun `files from version 1_5 can still be imported`() = runBlocking {
        val file = """
            {"app": "expense-tracker", "version": 1, "expenses": [{"amountPaise": 4000, "merchant": "NEW SHOP", "category": "HEALTH",
            "time": $NOON, "account": "1234", "message": "the SMS", "reportedBy": ["sms"], "isDeleted": false}],
            "categoryRules": {"NEW SHOP": "HEALTH"}, "seenMessages": {"abc": 1}}
        """
        assertEquals(1 to 0, repository.import(file.toByteArray()))
        assertEquals("NEW SHOP" to Category.HEALTH, expenses().single().run { merchant to category })
        assertEquals(Category.HEALTH, repository.suggestCategory("new shop"))
    }

    @Test
    fun `an import changes nothing that isn't in the file`() = runBlocking {
        receive(sms(UPI))
        val file = exportedFile()
        repository.save(byHand(50_00, "Auto"))
        receive(sms(CARD, NOON + 3_600_000))
        setCategory(expenses().first(), Category.HEALTH, forWholeMerchant = true)
        val before = expenses()
        assertEquals(0 to 1, repository.import(file))
        assertEquals(before, expenses())
    }

    @Test
    fun `an import completes what this phone knows about a shop`() = runBlocking {
        receive(sms(UPI))
        repository.change(expenses().single().copy(name = "Dinner"), categoryForAll = false, nameForAll = true)
        val newPhone = ExpenseRepository(newDatabase())
        newPhone.onSmsReceived(sms(UPI))
        newPhone.change(expenses(newPhone).single().copy(category = Category.HEALTH), categoryForAll = true)
        newPhone.import(exportedFile())
        newPhone.onSmsReceived(sms(UPI.replace("8901", "8902"), NOON + 86_400_000))
        assertEquals("Dinner" to Category.HEALTH, expenses(newPhone).first().run { name to category })
    }

    @Test
    fun `an exported notification and an SMS on the new phone about the same payment are one expense`() = runBlocking {
        receive(notification("You paid ₹250 to Swiggy"))
        setCategory(expenses().single(), Category.ENTERTAINMENT, forWholeMerchant = false)
        val file = exportedFile()
        val newPhone = ExpenseRepository(newDatabase())
        newPhone.addMissedFrom(listOf(sms(UPI, NOON + 5_000)))
        repeat(2) { newPhone.import(file) }
        val expense = expenses(newPhone).single()
        assertEquals(Category.ENTERTAINMENT to "612345678901", expense.category to expense.reference)
        assertEquals("Google Pay\nYou paid ₹250 to Swiggy\n\n$UPI", expense.message)
    }

    @Test
    fun `payments with identical messages stay separate in an import`() = runBlocking {
        repository.addMissedFrom(listOf(sms(CARD), sms(CARD, NOON + 60_000)))
        val newPhone = ExpenseRepository(newDatabase())
        // The inbox of the new phone has only one of them.
        newPhone.addMissedFrom(listOf(sms(CARD, NOON + 60_000)))
        assertEquals(1 to 1, newPhone.import(exportedFile()))
        newPhone.onSmsReceived(sms(CARD, NOON + 3_600_000))
        assertEquals(3, expenses(newPhone).size)
    }

    @Test
    fun `only complete files from this version of the app or an older one can be imported`() = runBlocking {
        receive(sms(UPI))
        val file = exportedFile().decodeToString()
        val wrong = listOf(
            "", "a photo", "[]", "{}", """{"app": "another", "version": 1}""",
            file.replace("\"version\": 2", "\"version\": 3"), file.replace("25000", "\"a lot\""), file.dropLast(5),
        )
        for (text in wrong) assertThrows(text, Exception::class.java) { Backup.read(text.byteInputStream()) }
    }

    private fun byHand(amountPaise: Long, name: String, category: Category = Category.MISC) = Expense(
        amountPaise = amountPaise, merchant = name, category = category, time = NOON, account = null, reference = null, message = "",
    )

    private companion object {
        const val NOON = 1_797_834_600_000L
        const val GOOGLE_PAY = "com.google.android.apps.nbu.paisa.user"
        const val PHONE_PE = "com.phonepe.app"
        const val EMAIL = "Dear Customer, Rs.250.00 is debited from your account ending 1234 towards VPA swiggy@icici (SWIGGY) on 21-12-26. UPI transaction reference no.: 612345678901."
        const val UPI = "Dear UPI user A/C X1234 debited by 250.0 on date 21Dec26 trf to SWIGGY Refno 612345678901. If not u? call 1800111109. -SBI"
        const val BARE = "Dear Customer, Your A/C XXXXX1234 has a debit by transfer of Rs 250.00 on 21/12/26. Avl Bal Rs 5,000.00.-SBI"
        const val CARD = "Rs.40.00 spent on your SBI Credit Card ending 1234 at NEW SHOP on 21/12/26. Trxn. not done by you?"
    }
}
