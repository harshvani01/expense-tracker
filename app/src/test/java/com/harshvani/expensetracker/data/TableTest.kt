package com.harshvani.expensetracker.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TableTest {

    private fun expense(day: Int, merchant: String?, isManual: Boolean = false, name: String? = null, isDeleted: Boolean = false) = Expense(
        amountPaise = 25_050, merchant = merchant, category = Category.FOOD,
        time = LocalDateTime.of(2026, 12, day, 9, 5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        account = "1234", reference = null, message = "", reportedBy = if (isManual) emptySet() else setOf("sms"), isDeleted = isDeleted, name = name,
    )

    @Test
    fun `the table has a row for each expense, oldest first`() {
        val table = listOf(
            expense(26, "Tea, \"special\"", isManual = true),
            expense(25, "paytmqr@paytm", name = "Chai stall"),
            expense(24, "=HYPERLINK(1)"),
            expense(23, "deleted", isDeleted = true),
            expense(22, null),
        ).toTable()
        val rows = listOf(
            "\uFEFFDate,Time,Name,Category,Amount,Paid to,Account,Reference,Source",
            "2026-12-22,09:05,,Food,250.50,,1234,,SMS",
            "2026-12-24,09:05,'=HYPERLINK(1),Food,250.50,'=HYPERLINK(1),1234,,SMS",
            "2026-12-25,09:05,Chai stall,Food,250.50,paytmqr@paytm,1234,,SMS",
            "2026-12-26,,\"Tea, \"\"special\"\"\",Food,250.50,,1234,,By hand",
            "",
        )
        assertEquals(rows.joinToString("\r\n"), table)
    }
}
