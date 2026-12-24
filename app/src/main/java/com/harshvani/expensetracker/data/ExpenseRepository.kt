package com.harshvani.expensetracker.data

import androidx.room.withTransaction
import com.harshvani.expensetracker.notifications.PaymentApps
import com.harshvani.expensetracker.notifications.PaymentNotification
import com.harshvani.expensetracker.payments.Categorizer
import com.harshvani.expensetracker.payments.Payment
import com.harshvani.expensetracker.payments.PaymentReport
import com.harshvani.expensetracker.sms.PaymentSms
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs
import kotlin.time.Duration.Companion.minutes

class ExpenseRepository(private val database: ExpenseDatabase) {

    private val dao = database.dao()

    val hasExpenses: Flow<Boolean> = dao.hasExpenses()

    fun observe(from: Long, to: Long): Flow<List<Expense>> = dao.observe(from, to)

    /** Records a payment the moment its message arrives. */
    suspend fun onSmsReceived(sms: PaymentSms) {
        database.withTransaction {
            val before = dao.seen(sms.fingerprint) ?: SeenMessage(sms.fingerprint)
            val after = before.copy(live = before.live + 1)
            dao.saveSeen(after)
            if (after.count > before.count) add(sms)
        }
    }

    /** Records a payment that an app showed a notification about. */
    suspend fun onNotification(notification: PaymentNotification) {
        database.withTransaction {
            // Android hands over all notifications that are still showing again each time it restarts the app.
            if (dao.seen(notification.fingerprint) == null) {
                dao.saveSeen(SeenMessage(notification.fingerprint, live = 1))
                add(notification)
            }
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
            val before = seen[fingerprint] ?: SeenMessage(fingerprint)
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

    suspend fun delete(expense: Expense) {
        if (expense.isManual) dao.delete(expense) else dao.save(expense.copy(message = "", isDeleted = true))
    }

    /** Suggests a category for an expense that is being added by hand. */
    suspend fun suggestCategory(name: String): Category =
        (dao.categoryFor(name) ?: dao.lastCategoryFor(name) ?: Categorizer.fromName(name))
            ?.takeIf { it.isSpending }
            ?: Category.MISC

    /** Returns false if the payment was listed already. */
    private suspend fun add(report: PaymentReport): Boolean {
        val payment = report.payment
        val chosen = payment.merchant?.let { dao.categoryFor(it) }
        val category = chosen ?: Categorizer.categorize(payment, report.text)
        val listed = findListed(report)
        val isUpdate = listed != null && report.reporter != PaymentReport.SMS && report.reporter in listed.reportedBy
        dao.save(
            when {
                listed == null -> Expense(
                    amountPaise = payment.amountPaise,
                    merchant = payment.merchant,
                    category = category,
                    time = report.time,
                    account = payment.account,
                    reference = payment.reference,
                    message = report.text,
                    reportedBy = setOf(report.reporter),
                )
                listed.isDeleted -> listed.copy(reportedBy = listed.reportedBy + report.reporter)
                else -> listed.copy(
                    // A name says more than a UPI ID.
                    merchant = listOfNotNull(listed.merchant, payment.merchant)
                        .let { names -> names.find { '@' !in it } ?: names.firstOrNull() },
                    category = chosen ?: listed.category.takeIf { it != Category.MISC } ?: category,
                    time = minOf(listed.time, report.time),
                    account = listed.account ?: payment.account,
                    reference = listed.reference ?: payment.reference,
                    message = if (isUpdate) listed.message else "${listed.message}\n\n${report.text}",
                    reportedBy = listed.reportedBy + report.reporter,
                )
            },
        )
        return listed == null
    }

    /**
     * Finds the expense a report is about, if the payment was reported before.
     *
     * An SMS and a notification about the same payment often share nothing but the amount, so the
     * time has to decide. Two payments of the same amount still stay apart, because each reporter
     * counts once per payment: a second SMS can only be about the second payment.
     */
    private suspend fun findListed(report: PaymentReport): Expense? {
        val payment = report.payment
        payment.reference?.let { reference -> dao.findByReference(reference)?.let { return it } }
        val delay = 10.minutes.inWholeMilliseconds
        return dao.findByAmount(payment.amountPaise, report.sentAt - delay, report.time + delay)
            .filter { it.canBe(report) }
            .minWithOrNull(
                compareBy(
                    { it.merchant == null || payment.merchant == null || !canBeSameShop(it.merchant, payment.merchant) },
                    { abs(it.time - report.sentAt) },
                ),
            )
    }

    private fun Expense.canBe(report: PaymentReport): Boolean {
        val payment = report.payment
        return when {
            isManual || (category == Category.CASH) != payment.isCashWithdrawal -> false
            // Different payments have different references. The same one would have been found already.
            reference != null && payment.reference != null -> false
            !canBeSameAccount(account, payment.account) -> false
            report.reporter == PaymentReport.SMS && report.reporter in reportedBy -> isInTwoMessages(payment)
            // Apps sometimes update a notification, for example to add a reward.
            report.reporter in reportedBy ->
                canBeSameShop(merchant, payment.merchant) && abs(time - report.time) < 2.minutes.inWholeMilliseconds
            // One payment app rarely reports a payment made with another.
            PaymentApps.isPaymentApp(report.reporter) && reportedBy.any(PaymentApps::isPaymentApp) ->
                canBeSameShop(merchant, payment.merchant)
            else -> true
        }
    }

    /**
     * Some banks send two messages for one payment: one with the shop and UPI reference, and one
     * that only says the account was debited.
     */
    private fun Expense.isInTwoMessages(payment: Payment): Boolean {
        if (account == null || payment.account == null || payment.isCashWithdrawal) return false
        if (payment.reference == null) return payment.merchant == null && reference != null
        // If something else reported the payment too, the shop may be known from there.
        return reference == null && (merchant == null || reportedBy.size > 1)
    }

    /** Banks show three or four digits of an account number. */
    private fun canBeSameAccount(one: String?, other: String?): Boolean =
        one == null || other == null || one.endsWith(other) || other.endsWith(one)

    /** Treats "SWIGGY", "Swiggy Limited" and "swiggy@icici" as the same shop. */
    private fun canBeSameShop(one: String?, other: String?): Boolean {
        val (a, b) = listOf(one, other).map { it.orEmpty().substringBefore('@').filter(Char::isLetterOrDigit).lowercase() }
        return a.startsWith(b) || b.startsWith(a)
    }
}
