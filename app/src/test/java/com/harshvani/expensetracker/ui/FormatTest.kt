package com.harshvani.expensetracker.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatTest {

    @Test
    fun `typed amounts are read exactly`() {
        assertEquals(150_00L, parseRupees("150"))
        assertEquals(1_250_50L, parseRupees("1,250.5"))
        assertEquals(19_99L, parseRupees("19.99"))
        assertEquals(150_00L, parseRupees("150."))
    }

    @Test
    fun `incomplete or impossible amounts are refused`() {
        listOf("", ".", "0", "0.00", "-5", "12.345", "1.2.3", "abc", "9999999999").forEach { assertNull(it, parseRupees(it)) }
    }
}