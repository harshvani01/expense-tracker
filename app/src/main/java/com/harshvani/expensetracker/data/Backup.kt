package com.harshvani.expensetracker.data

import android.util.JsonReader
import android.util.JsonWriter
import java.io.InputStream
import java.io.OutputStream

/** What an exported file holds: everything the app has saved, except its settings. */
class Backup(
    val expenses: List<Expense>,
    val rules: List<MerchantRule>,
    /** How often each message was seen, by fingerprint. Without this, the inbox would bring back deleted payments. */
    val seen: Map<String, Int>,
    /** The categories that the user made. */
    val categories: List<Category>,
    val budgets: List<Budget>,
) {
    val visibleCount get() = expenses.count { !it.isDeleted }

    fun write(output: OutputStream) {
        JsonWriter(output.bufferedWriter()).use { json ->
            json.setIndent(" ")
            json.beginObject()
            json.name("app").value(APP)
            json.name("version").value(VERSION)
            json.name("expenses").beginArray()
            expenses.forEach { json.write(it) }
            json.endArray()
            json.name("categoryRules").beginObject()
            rules.forEach { rule -> rule.category?.let { json.name(rule.merchant).value(it.stored) } }
            json.endObject()
            json.name("shopNames").beginObject()
            rules.forEach { rule -> rule.name?.let { json.name(rule.merchant).value(it) } }
            json.endObject()
            json.name("categories").beginArray()
            categories.forEach { json.value(it.stored) }
            json.endArray()
            json.name("budgets").beginObject()
            budgets.forEach { json.name(it.category.stored).value(it.amountPaise) }
            json.endObject()
            json.name("seenMessages").beginObject()
            seen.forEach { (fingerprint, count) -> json.name(fingerprint).value(count) }
            json.endObject()
            json.endObject()
        }
    }

    private fun JsonWriter.write(expense: Expense) {
        beginObject()
        name("amountPaise").value(expense.amountPaise)
        expense.reportedPaise?.let { name("reportedPaise").value(it) }
        expense.merchant?.let { name("merchant").value(it) }
        expense.name?.let { name("name").value(it) }
        name("category").value(expense.category.stored)
        name("time").value(expense.time)
        expense.account?.let { name("account").value(it) }
        expense.reference?.let { name("reference").value(it) }
        name("message").value(expense.message)
        name("reportedBy").beginArray()
        expense.reportedBy.forEach { value(it) }
        endArray()
        name("isDeleted").value(expense.isDeleted)
        endObject()
    }

    companion object {
        private const val APP = "expense-tracker"

        /** Has to go up with any change that would make an older version of the app misread the file. */
        private const val VERSION = 2

        /** Throws an exception if the file is damaged, isn't from this app, or is from a newer version of it. */
        fun read(input: InputStream): Backup = JsonReader(input.bufferedReader()).use { json ->
            json.beginObject()
            // Checked before anything else is read, because the user can pick any file, even a long video.
            require(json.nextName() == "app" && json.nextString() == APP)
            require(json.nextName() == "version" && json.nextInt() <= VERSION)
            val expenses = mutableListOf<Expense>()
            val shopCategories = mutableMapOf<String, Category>()
            val shopNames = mutableMapOf<String, String>()
            val seen = mutableMapOf<String, Int>()
            val categories = mutableListOf<Category>()
            val budgets = mutableListOf<Budget>()
            while (json.hasNext()) {
                when (json.nextName()) {
                    "expenses" -> json.readArray { expenses += json.readExpense() }
                    "categoryRules" -> json.readObject { shopCategories[it] = Category.fromStored(json.nextString()) }
                    "shopNames" -> json.readObject { shopNames[it] = json.nextString() }
                    "seenMessages" -> json.readObject { seen[it] = json.nextInt() }
                    "categories" -> json.readArray { categories += Category.fromStored(json.nextString()) }
                    "budgets" -> json.readObject { budgets += Budget(Category.fromStored(it), json.nextLong()) }
                    else -> json.skipValue()
                }
            }
            json.endObject()
            val rules = (shopCategories.keys + shopNames.keys).map { MerchantRule(it, shopCategories[it], shopNames[it]) }
            Backup(expenses, rules, seen, categories, budgets)
        }

        private fun JsonReader.readExpense(): Expense {
            var amountPaise: Long? = null
            var reportedPaise: Long? = null
            var merchant: String? = null
            var ownName: String? = null
            var category: Category? = null
            var time: Long? = null
            var account: String? = null
            var reference: String? = null
            var message = ""
            val reportedBy = mutableSetOf<String>()
            var isDeleted = false
            readObject { name ->
                when (name) {
                    "amountPaise" -> amountPaise = nextLong()
                    "reportedPaise" -> reportedPaise = nextLong()
                    "merchant" -> merchant = nextString()
                    "name" -> ownName = nextString()
                    "category" -> category = Category.fromStored(nextString())
                    "time" -> time = nextLong()
                    "account" -> account = nextString()
                    "reference" -> reference = nextString()
                    "message" -> message = nextString()
                    "reportedBy" -> readArray { reportedBy += nextString() }
                    "isDeleted" -> isDeleted = nextBoolean()
                    else -> skipValue()
                }
            }
            return Expense(
                amountPaise = requireNotNull(amountPaise),
                merchant = merchant,
                category = requireNotNull(category),
                time = requireNotNull(time),
                account = account,
                reference = reference,
                message = message,
                reportedBy = reportedBy,
                isDeleted = isDeleted,
                name = ownName,
                reportedPaise = reportedPaise,
            )
        }

        private inline fun JsonReader.readObject(readValue: (name: String) -> Unit) {
            beginObject()
            while (hasNext()) readValue(nextName())
            endObject()
        }

        private inline fun JsonReader.readArray(readItem: () -> Unit) {
            beginArray()
            while (hasNext()) readItem()
            endArray()
        }
    }
}
