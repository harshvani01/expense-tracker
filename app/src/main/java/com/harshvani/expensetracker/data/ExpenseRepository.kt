package com.harshvani.expensetracker.data

import androidx.room.withTransaction
import com.harshvani.expensetracker.sms.Categorizer
import com.harshvani.expensetracker.sms.PaymentSms
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration.Companion.minutes

class ExpenseRepository(private val database: ExpenseDatabase) {

    private val dao = database.dao()

    val hasExpenses: Flow<Boolean> = dao.hasExpenses()

    fun observe(from: Long, to: Long): Flow<List<Expense>> = dao.observe(from, to)

    /** Records a payment the moment its message arrives. */
    suspend fun onSmsReceived(sms: PaymentSms) {
        database.withTransaction {
            val before = dao.seen(sms.fingerprint) ?: SeenSms(sms.fingerprint)
            val after = before.copy(live = before.live + 1)
            dao.saveSeen(after)
            if (after.count > before.count) add(sms)
        }
    }

    /**
     * Adds payments that were missed on arrival, for example because the phone's battery saver
     * had stopped the app. Safe to run at any time. Returns the number of expenses added.
     */
    suspend fun addMissedFrom(inbox: List<PaymentSms>): Int = database.withTransaction {
        val seen = dao.allSeen().associateBy { it.fingerprint }
        var added = 0
        for ((fingerprint, copies) in inbox.groupBy { it.fingerprint }) {
            val before = seen[fingerprint] ?: SeenSms(fingerprint)
            if (copies.size <= before.inbox) continue
            dao.saveSeen(before.copy(inbox = copies.size))
            added += copies.drop(before.count).count { add(it) }
        }
        added
    }

    suspend fun setCategory(expense: Expense, category: Category, forWholeMerchant: Boolean) {
        database.withTransaction {
            dao.setCategory(expense.id, category)
            if (forWholeMerchant && expense.merchant != null) {
                dao.saveRule(MerchantRule(expense.merchant, category))
                dao.setCategoryForAll(expense.merchant, category)
            }
        }
    }

    suspend fun save(expense: Expense) = dao.save(expense)

    suspend fun delete(expense: Expense) = dao.delete(expense)

    /** Suggests a category for an expense that is being added by hand. */
    suspend fun suggestCategory(name: String): Category =
        (dao.categoryFor(name) ?: dao.lastCategoryFor(name) ?: Categorizer.fromName(name))
            ?.takeIf { it.isSpending }
            ?: Category.MISC

    private suspend fun add(sms: PaymentSms): Boolean {
        val payment = sms.payment
        val category = payment.merchant?.let { dao.categoryFor(it) } ?: Categorizer.categorize(payment, sms.body)
        val expense = Expense(
            amountPaise = payment.amountPaise,
            merchant = payment.merchant,
            category = category,
            time = sms.time,
            account = payment.account,
            reference = payment.reference,
            message = sms.body,
        )
        val existing = findSamePayment(expense) ?: run {
            dao.save(expense)
            return true
        }
        if (existing.isBare && !expense.isBare) dao.save(expense.copy(id = existing.id))
        return false
    }

    /**
     * Some banks send two messages for one payment: one with the shop and UPI reference, and one
     * that only says the account was debited.
     */
    private suspend fun findSamePayment(expense: Expense): Expense? {
        expense.reference?.let { reference -> dao.findByReference(reference)?.let { return it } }
        val account = expense.account ?: return null
        val window = 5.minutes.inWholeMilliseconds
        return dao.findSimilar(expense.amountPaise, account, expense.time - window, expense.time + window)
            .firstOrNull { if (expense.isBare) it.reference != null else expense.reference != null && it.isBare }
    }

    private val Expense.isBare get() = reference == null && merchant == null && category != Category.CASH
}
