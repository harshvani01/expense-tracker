package com.harshvani.expensetracker.ui

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val INDIA = Locale.forLanguageTag("en-IN")
private val WITH_PAISE = NumberFormat.getCurrencyInstance(INDIA)
private val WHOLE_RUPEES = NumberFormat.getCurrencyInstance(INDIA).apply { maximumFractionDigits = 0 }
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy")
private val MONTH_WITHOUT_YEAR = DateTimeFormatter.ofPattern("MMM")
private val DAY = DateTimeFormatter.ofPattern("EEE, d MMM")
private val DAY_IN_OTHER_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy")
private val AMOUNT = Regex("""\d{1,9}(\.\d{0,2})?""")

fun formatRupees(paise: Long): String =
    (if (paise % 100 == 0L) WHOLE_RUPEES else WITH_PAISE).format(BigDecimal.valueOf(paise, 2))

/** The percentage that [part] is of [whole]. Says "0%" and "100%" only when that is exactly right. */
fun formatShare(part: Long, whole: Long): String {
    val percent = (part * 100.0 / whole).roundToInt()
    return when {
        percent == 0 && part > 0 -> "<1%"
        percent == 100 && part < whole -> ">99%"
        else -> "$percent%"
    }
}

/** The amount without currency or separators, the way it's typed. */
fun amountInput(paise: Long): String = BigDecimal.valueOf(paise, 2).stripTrailingZeros().toPlainString()

fun countExpenses(count: Int): String = if (count == 1) "1 expense" else "$count expenses"

/** Reads a typed amount. Returns null unless it is above zero, with at most two decimals. */
fun parseRupees(text: String): Long? =
    text.replace(",", "").trim()
        .takeIf(AMOUNT::matches)
        ?.toBigDecimal()?.movePointRight(2)?.toLong()
        ?.takeIf { it > 0 }

fun YearMonth.label(): String = format(MONTH)

fun YearMonth.shortLabel(): String = format(MONTH_WITHOUT_YEAR)

fun LocalDate.label(today: LocalDate = LocalDate.now()): String = when (this) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> format(if (year == today.year) DAY else DAY_IN_OTHER_YEAR)
}

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun YearMonth.startMillis(): Long = atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
