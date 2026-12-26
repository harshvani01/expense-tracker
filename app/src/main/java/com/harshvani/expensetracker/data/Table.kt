package com.harshvani.expensetracker.data

import com.harshvani.expensetracker.payments.PaymentReport
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val COLUMNS = listOf("Date", "Time", "Name", "Category", "Amount", "Paid to", "Account", "Reference", "Source")

/** The expenses as a CSV file, which Excel and Google Sheets can open. */
fun List<Expense>.toTable(): String {
    val rows = filterNot { it.isDeleted }.sortedBy { it.time }.map { it.toRow() }
    // Excel only recognises the encoding by the mark at the start.
    return (listOf(COLUMNS) + rows).joinToString(separator = "", prefix = "\uFEFF") { row -> row.joinToString(",", postfix = "\r\n", transform = ::cell) }
}

private fun Expense.toRow(): List<String?> {
    val time = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val source = when {
        isManual -> "By hand"
        PaymentReport.SMS in reportedBy -> "SMS"
        else -> "Notification"
    }
    return listOf(
        time.toLocalDate().toString(),
        // The time of an expense added by hand isn't when the money was spent.
        if (isManual) null else time.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString(),
        name ?: merchant,
        category.label,
        BigDecimal.valueOf(amountPaise, 2).toPlainString(),
        merchant.takeUnless { isManual },
        account,
        reference,
        source,
    )
}

private fun cell(text: String?): String {
    // A spreadsheet would run a name that starts like this as a formula.
    val safe = if (!text.isNullOrEmpty() && text[0] in "=+-@\t") "'$text" else text.orEmpty()
    return if (safe.any { it in ",\"\r\n" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
}
