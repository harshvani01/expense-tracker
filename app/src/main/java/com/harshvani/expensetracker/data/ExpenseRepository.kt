package com.harshvani.expensetracker.data

import androidx.room.withTransaction
import com.harshvani.expensetracker.notifications.PaymentApps
import com.harshvani.expensetracker.notifications.PaymentNotification
import com.harshvani.expensetracker.payments.Categorizer
import com.harshvani.expensetracker.payments.Payment
import com.harshvani.expensetracker.payments.PaymentReport
import com.harshvani.expensetracker.sms.PaymentSms
import com.harshvani.expensetracker.startMillis
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import kotlin.math.abs
import kotlin.time.Duration.Companion.minutes

/** What an import led to: how many expenses it added, and how many were on this phone already. */
class ImportResult(val added: Int, val alreadyHere: Int)

class ExpenseRepository(private val database: ExpenseDatabase) {

    private val dao = database.dao()

    val hasExpenses: Flow<Boolean> = dao.hasExpenses()

    /** The app's own categories and those that the user made. */
    val categories: Flow<List<Category>> = dao.ownCategories().map(Category::allWith)

    val budgets: Flow<List<Budget>> = dao.observeBudgets()

    fun observe(from: Long, to: Long): Flow<List<Expense>> = dao.observe(from, to)

    /** Null once the expense is deleted. */
    fun observe(id: Long): Flow<Expense?> = dao.observe(id)

    /** Finds expenses by name, category or reference, or by amount if [paise] is given. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun search(text: String, paise: Long?): Flow<List<Expense>> = categories.flatMapLatest { all ->
        val pattern = "%${text.replace(Regex("""[\\%_]"""), """\\$0""")}%"
        dao.search(pattern, all.filter { it.label.contains(text, ignoreCase = true) }, paise)
    }

    fun observeSpending(from: Long, to: Long): Flow<List<Spending>> = dao.observeSpending(from, to)

    /** Records a payment the moment its message arrives. Returns the budgets that it took past a warning. */
    suspend fun onSmsReceived(sms: PaymentSms): List<BudgetUse> = warningsOf {
        val before = dao.seen(sms.fingerprint) ?: SeenMessage(sms.fingerprint)
        val after = before.copy(live = before.live + 1)
        dao.saveSeen(after)
        if (after.count > before.count) add(sms)
    }

    /** Records a payment that an app showed a notification about. Returns the budgets that it took past a warning. */
    suspend fun onNotification(notification: PaymentNotification): List<BudgetUse> = warningsOf {
        // Android hands over all notifications that are still showing again each time it restarts the app.
        if (dao.seen(notification.fingerprint) == null) {
            dao.saveSeen(SeenMessage(notification.fingerprint, live = 1))
            add(notification)
        }
    }

    private suspend fun warningsOf(record: suspend () -> Unit): List<BudgetUse> = database.withTransaction {
        val before = budgetsThisMonth().associateBy { it.category }
        record()
        budgetsThisMonth().filter { it.warning > (before[it.category]?.warning ?: 0) }
    }

    private suspend fun budgetsThisMonth(): List<BudgetUse> {
        val budgets = dao.allBudgets().ifEmpty { return emptyList() }
        val spent = dao.spendingSince(YearMonth.now().startMillis()).groupBy({ it.category }, { it.amountPaise })
        return BudgetUse.of(budgets, spent.mapValues { it.value.sum() })
    }

    /** A budget of null means no limit. */
    suspend fun setBudget(category: Category, amountPaise: Long?) =
        if (amountPaise == null) dao.deleteBudget(category) else dao.saveBudget(Budget(category, amountPaise))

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

    suspend fun save(expense: Expense) = dao.save(expense)

    /**
     * Saves the amount, name and category of a payment. The category or name can be used for all payments to the
     * same shop, including future ones.
     */
    suspend fun change(expense: Expense, categoryForAll: Boolean, nameForAll: Boolean = false) {
        database.withTransaction {
            dao.change(expense.id, expense.amountPaise, expense.reportedPaise, expense.name, expense.category)
            val merchant = expense.merchant ?: return@withTransaction
            var rule = dao.ruleFor(merchant) ?: MerchantRule(merchant)
            if (categoryForAll) {
                rule = rule.copy(category = expense.category)
                dao.setCategoryForAll(merchant, expense.category)
            }
            if (nameForAll) {
                rule = rule.copy(name = expense.name)
                dao.setNameForAll(merchant, expense.name)
            }
            if (categoryForAll || nameForAll) dao.saveRule(rule)
        }
    }

    suspend fun delete(expense: Expense) {
        if (expense.isManual) dao.delete(expense) else dao.save(expense.copy(message = "", isDeleted = true))
    }

    /** Suggests a category for an expense that is being added by hand. */
    suspend fun suggestCategory(name: String): Category =
        (dao.categoryFor(name) ?: dao.lastCategoryFor(name) ?: Categorizer.fromName(name))
            ?.takeIf { it.isSpending }
            ?: Category.MISC

    suspend fun addCategory(category: Category) = dao.addCategories(listOf(OwnCategory(category)))

    /** Replaces a category that the user made, also in the expenses that have it. */
    suspend fun changeCategory(old: Category, new: Category) = database.withTransaction {
        dao.replaceCategory(old, new)
        dao.replaceInExpenses(old, new)
        dao.replaceInRules(old, new)
        dao.replaceInBudgets(old, new)
    }

    /** Deletes a category that the user made. Its expenses move to Misc. */
    suspend fun deleteCategory(category: Category) = database.withTransaction {
        dao.deleteCategory(category)
        dao.replaceInExpenses(category, Category.MISC)
        dao.replaceInRules(category, Category.MISC)
        dao.deleteBudget(category)
    }

    suspend fun export(): Backup = database.withTransaction {
        Backup(
            expenses = dao.all(),
            rules = dao.allRules(),
            seen = dao.allSeen().associate { it.fingerprint to it.count },
            categories = dao.allOwnCategories().map { it.category },
            budgets = dao.allBudgets(),
        )
    }

    /**
     * Adds what was exported, on this phone or another one. If an expense is here already, the exported one replaces
     * it, because the user may have changed its category or deleted it. Everything else stays.
     */
    suspend fun import(backup: Backup): ImportResult = database.withTransaction {
        val listed = findListed(backup.expenses)
        dao.updateAll(listed.map { (index, expense) -> backup.expenses[index].inPlaceOf(expense) })
        dao.addAll(backup.expenses.filterIndexed { index, _ -> index !in listed })
        for (rule in backup.rules) {
            val here = dao.ruleFor(rule.merchant) ?: MerchantRule(rule.merchant)
            dao.saveRule(here.copy(category = here.category ?: rule.category, name = here.name ?: rule.name))
        }
        dao.addCategories(backup.categories.map(::OwnCategory))
        dao.addBudgets(backup.budgets)
        val seen = dao.allSeen().associateBy { it.fingerprint }
        dao.saveAllSeen(
            backup.seen.map { (fingerprint, count) ->
                // The other number is about the inbox of this phone, which may not have the same messages.
                (seen[fingerprint] ?: SeenMessage(fingerprint)).let { it.copy(live = maxOf(it.live, count)) }
            },
        )
        val visible = backup.expenses.indices.filterNot { backup.expenses[it].isDeleted }
        val alreadyHere = visible.count { listed[it]?.isDeleted == false }
        ImportResult(added = visible.size - alreadyHere, alreadyHere)
    }

    /**
     * Finds the listed expense that each imported one is about, by its position. Those closest in time belong together,
     * and each listed expense counts once, so two payments of the same amount stay two.
     */
    private suspend fun findListed(imported: List<Expense>): Map<Int, Expense> {
        val byAmount = dao.all().groupBy { it.originalPaise }
        val found = mutableMapOf<Int, Expense>()
        val used = mutableSetOf<Long>()
        imported
            .flatMapIndexed { index, expense ->
                byAmount[expense.originalPaise].orEmpty()
                    .mapNotNull { listed -> expense.distanceTo(listed)?.let { Triple(index, listed, it) } }
            }
            .sortedBy { (_, _, distance) -> distance }
            .forEach { (index, listed) -> if (index !in found && used.add(listed.id)) found[index] = listed }
        return found
    }

    /** How far apart two expenses of the same amount are in time, or null if they can't be the same one. */
    private fun Expense.distanceTo(other: Expense): Long? {
        val distance = abs(time - other.time)
        return when {
            isManual || other.isManual ->
                distance.takeIf { it == 0L && isManual && other.isManual && merchant.equals(other.merchant, ignoreCase = true) }
            reference != null && other.reference != null -> 0L.takeIf { reference == other.reference }
            else -> distance.takeIf { it <= MAX_DELAY && canBeSameAccount(account, other.account) }
        }
    }

    /** Also keeps what only the [listed] expense knows, for example because just one of the phones got the SMS. */
    private fun Expense.inPlaceOf(listed: Expense): Expense {
        // Both can have the same text, but with different spacing.
        val texts = "$message\n\n${listed.message}".split("\n\n").distinctBy { it.filterNot(Char::isWhitespace) }
        val withAmount = if (reportedPaise == null) listed else this
        return copy(
            id = listed.id,
            amountPaise = withAmount.amountPaise,
            reportedPaise = withAmount.reportedPaise,
            name = name ?: listed.name,
            merchant = merchant ?: listed.merchant,
            account = account ?: listed.account,
            reference = reference ?: listed.reference,
            message = if (isDeleted) "" else texts.joinToString("\n\n").trim(),
            reportedBy = reportedBy + listed.reportedBy,
        )
    }

    /** Returns false if the payment was listed already. */
    private suspend fun add(report: PaymentReport): Boolean {
        val payment = report.payment
        val rule = payment.merchant?.let { dao.ruleFor(it) }
        val category = rule?.category ?: Categorizer.categorize(payment, report.text)
        val listed = findListed(report)
        if (listed == null) {
            dao.save(
                Expense(
                    amountPaise = payment.amountPaise,
                    merchant = payment.merchant,
                    category = category,
                    time = report.time,
                    account = payment.account,
                    reference = payment.reference,
                    message = report.text,
                    reportedBy = setOf(report.reporter),
                    name = rule?.name,
                ),
            )
            return true
        }
        // Deleted payments learn this too, so that they recognise the next report.
        val updated = listed.copy(
            account = listed.account ?: payment.account,
            reference = listed.reference ?: payment.reference,
            reportedBy = listed.reportedBy + report.reporter,
        )
        val isUpdate = report.reporter != PaymentReport.SMS && report.reporter in listed.reportedBy
        dao.save(
            if (listed.isDeleted) {
                updated
            } else {
                updated.copy(
                    // A name says more than a UPI ID.
                    merchant = listOfNotNull(listed.merchant, payment.merchant)
                        .let { names -> names.find { '@' !in it } ?: names.firstOrNull() },
                    name = listed.name ?: rule?.name,
                    category = rule?.category ?: listed.category.takeIf { it != Category.MISC } ?: category,
                    time = minOf(listed.time, report.time),
                    message = if (isUpdate) listed.message else "${listed.message}\n\n${report.text}",
                )
            },
        )
        return false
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
        return dao.findByAmount(payment.amountPaise, report.sentAt - MAX_DELAY, report.time + MAX_DELAY)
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

    private companion object {
        /** How far apart two reports about the same payment can be, if they share nothing but the amount. */
        val MAX_DELAY = 10.minutes.inWholeMilliseconds
    }
}
