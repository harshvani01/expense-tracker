package com.harshvani.expensetracker.payments

import com.harshvani.expensetracker.data.Category
import org.junit.Assert.assertEquals
import org.junit.Test

class CategorizerTest {

    private fun check(merchant: String?, expected: Category, cash: Boolean = false, message: String = "") {
        val payment = Payment(100_00, merchant, account = null, reference = null, isCashWithdrawal = cash)
        assertEquals("$merchant", expected, Categorizer.categorize(payment, message))
    }

    @Test
    fun `known shops`() {
        check("SWIGGY", Category.FOOD)
        check("payzomato@hdfcbank", Category.FOOD)
        check("DOMINO'S PIZZA", Category.FOOD)
        check("RAMESH TEA STALL", Category.FOOD)
        check("DMART AVENUE", Category.GROCERIES)
        check("AMAZON PAY IN", Category.SHOPPING)
        check("NETFLIX COM", Category.ENTERTAINMENT)
        check("PVR CINEMAS", Category.ENTERTAINMENT)
        check("UBER INDIA", Category.TRANSPORT)
        check("IRCTCWEB", Category.TRAVEL)
        check("AIRTEL PREPAID", Category.BILLS)
        check("APOLLO PHARMACY", Category.HEALTH)
        check("CRED Club", Category.TRANSFERS)
    }

    @Test
    fun `the more specific keyword wins`() {
        check("SWIGGY INSTAMART", Category.GROCERIES)
        check("AMAZON PRIME VIDEO", Category.ENTERTAINMENT)
        check("BARBECUE HOSPITALITY PVT LTD", Category.FOOD)
        check("JIO CINEMA", Category.ENTERTAINMENT)
    }

    @Test
    fun `short keywords match whole words only`() {
        check("CHOCOLATE ROOM", Category.MISC)
        check("OLA", Category.TRANSPORT)
        check("PUBLIC LIBRARY", Category.MISC)
        check("AUTOMATION WORLD", Category.MISC)
    }

    @Test
    fun `words people type by hand`() {
        check("Auto to office", Category.TRANSPORT)
        check("Bus", Category.TRANSPORT)
        check("Movie tickets", Category.ENTERTAINMENT)
        check("Train ticket", Category.TRAVEL)
    }

    @Test
    fun `payment app in a UPI ID is not the shop`() {
        check("rahul.sharma@airtel", Category.MISC)
    }

    @Test
    fun `cash and tolls are known from the message`() {
        check("PHOENIX MALL", Category.CASH, cash = true)
        check(null, Category.TRANSPORT, message = "Rs.65 debited from your FASTag account")
        check(null, Category.MISC, message = "Rs.65 debited from your account")
    }

    @Test
    fun `paying a card bill is a transfer`() {
        check("HDFC Bank Credit Card", Category.TRANSFERS)
        check(null, Category.TRANSFERS, message = "Your credit card bill payment of ₹5,000 is successful")
    }
}
