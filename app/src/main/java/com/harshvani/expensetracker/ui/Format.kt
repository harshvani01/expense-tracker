package com.harshvani.expensetracker.ui

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val INDIA = Locale.forLanguageTag("en-IN")
private val WITH_PAISE = NumberFormat.getCurrencyInstance(INDIA)
private val WHOLE_RUPEES = NumberFormat.getCurrencyInstance(INDIA).apply { maximumFractionDigits = 0 }
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy")
private val DAY = DateTimeFormatter.ofPattern("EEE, d MMM")

fun formatRupees(paise: Long): String =
    (if (paise % 100 == 0L) WHOLE_RUPEES else WITH_PAISE).format(BigDecimal.valueOf(paise, 2))

fun YearMonth.label(): String = format(MONTH)

fun LocalDate.label(today: LocalDate = LocalDate.now()): String = when (this) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> format(DAY)
}

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun YearMonth.startMillis(): Long = atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
