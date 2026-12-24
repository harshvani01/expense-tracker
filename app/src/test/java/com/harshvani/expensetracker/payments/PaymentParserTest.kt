package com.harshvani.expensetracker.payments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentParserTest {

    private fun check(message: String, rupees: String, merchant: String?, account: String?, reference: String? = null) =
        checkPayment(PaymentParser.parseMessage("VM-MYBANK-S", message), message, rupees, merchant, account, reference)

    private fun checkInApp(text: String, rupees: String, merchant: String?, account: String? = null, reference: String? = null) =
        checkPayment(PaymentParser.parseNotification(text), text, rupees, merchant, account, reference)

    private fun checkPayment(payment: Payment?, text: String, rupees: String, merchant: String?, account: String?, reference: String?) =
        assertEquals(
            text,
            listOf(rupees, merchant, account, reference),
            payment?.let { listOf(it.amountPaise.toBigDecimal().movePointLeft(2).toString(), it.merchant, it.account, it.reference) },
        )

    private fun ignored(message: String, sender: String = "VM-MYBANK-S") = assertNull(message, PaymentParser.parseMessage(sender, message))

    private fun ignoredInApp(text: String) = assertNull(text, PaymentParser.parseNotification(text))

    @Test
    fun `UPI payments`() {
        check(
            "Sent Rs.250.00\nFrom HDFC Bank A/C *1234\nTo SWIGGY\nOn 21/12/26\nRef 612345678901\nNot You?\nCall 18002586161/SMS BLOCK UPI to 7308080808",
            "250.00", "SWIGGY", "1234", "612345678901",
        )
        check(
            "Rs.500.00 debited from a/c **1234 on 21-12-26 to VPA ramesh.tea@ybl(UPI Ref No 612345678901). Not you? Call on 18002586161 to report",
            "500.00", "ramesh.tea@ybl", "1234", "612345678901",
        )
        check(
            "Dear UPI user A/C X1234 debited by 250.0 on date 21Dec26 trf to SWIGGY Refno 612345678901. If not u? call 1800111109. -SBI",
            "250.00", "SWIGGY", "1234", "612345678901",
        )
        check(
            "ICICI Bank Acct XX123 debited for Rs 1,250.50 on 21-Dec-26; BLINKIT credited. UPI:612345678901. Call 18002662 for dispute. SMS BLOCK 123 to 9215676766.",
            "1250.50", "BLINKIT", "123", "612345678901",
        )
        check(
            "INR 250.00 debited\nA/c no. XX1234\n21-12-26, 14:33:22\nUPI/P2M/612345678901/ZOMATO\nNot you? SMS BLOCKUPI Cust ID to 919951860002\nAxis Bank",
            "250.00", "ZOMATO", "1234", "612345678901",
        )
        check(
            "Sent Rs.250.00 from Kotak Bank AC X1234 to swiggy@icici on 21-12-26.UPI Ref 612345678901. Not you, https://kotak.com/KBANKT/Fraud",
            "250.00", "swiggy@icici", "1234", "612345678901",
        )
        check(
            "Rs.250.00 Dr. from A/C XXXXXX1234 and Cr. to netflix@okaxis. Ref:612345678901. AvlBal:Rs5000.00(2026:12:21 14:33:22). Not you? Call 18005700/5000-BOB",
            "250.00", "netflix@okaxis", "1234", "612345678901",
        )
        check(
            "Rs.250.00 paid thru A/C XX1234 on 21-12-26 14:33:22 to UBER INDIA, UPI Ref 612345678901. If not done, SMS BLOCKUPI to 9901771222.-Canara Bank",
            "250.00", "UBER INDIA", "1234", "612345678901",
        )
        check(
            "Rs 250.00 debited via UPI on 21-12-2026 14:33:22 to VPA bigbasket@ybl.Ref No 612345678901.Small txns?Use UPI Lite!-Federal Bank",
            "250.00", "bigbasket@ybl", null, "612345678901",
        )
        check(
            "A/C *XX1234 debited by Rs 250.00 towards irctc@sbi. RRN:612345678901. Avl Bal:5000.00. Not you? Call 18602677777 - IndusInd Bank.",
            "250.00", "irctc@sbi", "1234", "612345678901",
        )
        check(
            "A/c X1234 debited INR 250.00 Dt 21-12-26 14:33 thru UPI:612345678901.Bal INR 5000.00 Not u?Fwd this SMS to 9264092640 to block UPI. Download PNB ONE-PNB",
            "250.00", null, "1234", "612345678901",
        )
    }

    @Test
    fun `card payments`() {
        check(
            "Spent Rs.1299 On HDFC Bank Card 1234 At AMAZON On 2026-12-21:14:33:22 Not You? To Block+Reissue Call 18002586161/SMS BLOCK CC 1234 to 7308080808",
            "1299.00", "AMAZON", "1234",
        )
        check(
            "INR 1,299.00 spent using ICICI Bank Card XX1234 on 21-Dec-26 on AMAZON PAY IN. Avl Limit: INR 1,23,456.00. If not you, call 1800 2662/SMS BLOCK 1234 to 9215676766.",
            "1299.00", "AMAZON PAY IN", "1234",
        )
        check(
            "INR 1,299.00 spent on ICICI Bank Card XX1234 on 21-Dec-26 at MYNTRA. Avl Lmt: INR 1,23,456.00. To dispute,call 18002662",
            "1299.00", "MYNTRA", "1234",
        )
        check(
            "Rs.12,34,567.00 spent on your SBI Credit Card ending 1234 at TANISHQ on 21/12/26. Trxn. not done by you? Report at https://sbicard.com/Dispute",
            "1234567.00", "TANISHQ", "1234",
        )
        check(
            "Spent INR 1299\nAxis Bank Card no. XX1234\n21-12-26 14:33:22 IST\nDECATHLON\nAvl Limit: INR 123456\nNot you? SMS BLOCK 1234 to 919951860002",
            "1299.00", "DECATHLON", "1234",
        )
        check(
            "Alert: You've spent INR 1,299.00 on your AMEX card ** 12345 at PVR CINEMAS on 21 December 2026 at 02:33 PM IST. Call 18004190691 if this was not made by you.",
            "1299.00", "PVR CINEMAS", "2345",
        )
        check(
            "INR 1,299.00 spent on YES BANK Card X1234 @UPI_STARBUCKS 21-12-2026 02:33:22 pm. Avl Lmt INR 1,23,456.00. SMS BLKCC 1234 to 9840909000 if not you",
            "1299.00", "STARBUCKS", "1234",
        )
        check(
            "Dear Customer, transaction number 612345678901 for Rs.500.00 by SBI Debit Card X1234 at APOLLO PHARMACY on 21Dec26 at 14:33:22. If not done, forward this SMS to 7400165218",
            "500.00", "APOLLO PHARMACY", "1234", "612345678901",
        )
        check(
            "Thank you for using your HSBC Credit card ending with 1234 for INR 500.00 at 7-ELEVEN on 21-12-26. The available limit on your card is INR 45,000.00",
            "500.00", "7-ELEVEN", "1234",
        )
        check(
            "Txn Rs.250.00\nOn HDFC Bank Card 1234\nAt zepto@ybl\nby UPI 612345678901\nOn 21-12\nNot You?\nCall 18002586161/SMS BLOCK CC 1234 to 7308080808",
            "250.00", "zepto@ybl", "1234", "612345678901",
        )
        check(
            "Rs 250.00 spent on ICICI Bank Card XX1234 on 21-Dec-26 at UPI-612345678901-CHAAYOS. Avl Lmt: Rs 45,000.00.",
            "250.00", "CHAAYOS", "1234", "612345678901",
        )
        check(
            "You've spent Rs. 899.00 on your OneCard ending 1234 at BOOKING.COM on 21 Dec 2026.",
            "899.00", "BOOKING.COM", "1234",
        )
        check(
            "Dear Customer, your account ending 1234 has been debited with INR 500.00 on 21-12-2026 at 14:33:22 for purchase at THE COFFEE HOUSE. Available balance INR 100.00",
            "500.00", "THE COFFEE HOUSE", "1234",
        )
    }

    @Test
    fun `other debits`() {
        check(
            "UPDATE: INR 5,000.00 debited from HDFC Bank XX1234 on 05-DEC-26. Info: ACH D- BAJAJ FINANCE LTD. Avl bal:INR 10,000.00",
            "5000.00", "BAJAJ FINANCE LTD", "1234",
        )
        check(
            "PAYMENT ALERT! INR 1500.00 deducted from HDFC Bank A/C No 1234 towards TATA POWER UMRN: HDFC7000012345",
            "1500.00", "TATA POWER", "1234",
        )
        check(
            "Rs.65.00 is paid from FASTag a/c of vehicle no KA01AB1234 at HOSUR ROAD TOLL PLAZA on 21-12-2026 14:33. Avl Bal: Rs.500",
            "65.00", "HOSUR ROAD TOLL PLAZA", null,
        )
        check(
            "An amount of INR 250.00 has been DEBITED to your account XXX1234 on 21/12/2026. Total Avail.bal INR 5,000.00. - Canara Bank",
            "250.00", null, "1234",
        )
        check(
            "Dear Customer, Your A/C XXXXX1234 has a debit by transfer of Rs 250.00 on 21/12/26. Avl Bal Rs 5,000.00.-SBI",
            "250.00", null, "1234",
        )
        check(
            "A/c *1234 Debited for Rs:250.00 on 21-12-2026 14:33:22 by Mob Bk ref no 612345678901 Avl Bal Rs:5000.00.If not you, Call 1800222243 -Union Bank of India",
            "250.00", null, "1234", "612345678901",
        )
        check(
            "UPI debit:Rs.250.00. A/c X1234.21-12-26 14:33:22.RRN:612345678901. Bal:Rs.5000.00. Not you? Call 18004251809 SIB",
            "250.00", null, "1234", "612345678901",
        )
        check(
            "IDBI Bank A/c NN1234 debited for Rs 250.00; det:UPI/612345678901/SWIGGY. Bal Rs 5000.00",
            "250.00", "SWIGGY", "1234", "612345678901",
        )
        check(
            "Your account has been successfully debited with Rs 199.00 on 21-Dec-26 towards NETFLIX for AutoPay, RRN 612345678901-ICICI Bank.",
            "199.00", "NETFLIX", null, "612345678901",
        )
    }

    @Test
    fun `cash withdrawal is recognised and keeps the ATM location`() {
        val payment = PaymentParser.parseMessage(
            "VM-SBIINB-S",
            "Dear Customer, Rs.2000 withdrawn at SBI ATM ANDHERI EAST from A/cX1234 on 21Dec26. Available Balance Rs.9000.50. If not withdrawn by you, call 1800111109",
        )
        assertEquals(Payment(2000_00, "SBI ATM ANDHERI EAST", "1234", reference = null, isCashWithdrawal = true), payment)
    }

    @Test
    fun `security advice about OTPs does not hide a payment`() {
        check(
            "Rs.99.00 debited from A/c XX1234 on 21-12-26 to SPOTIFY. Never share OTP or PIN with anyone.",
            "99.00", "SPOTIFY", "1234",
        )
    }

    @Test
    fun `messages about money that was not spent are ignored`() {
        ignored("123456 is the OTP for transaction of INR 1299.00 at AMAZON on HDFC Bank card ending 1234. Valid for 5 min. Do not share.")
        ignored("OTP for payment of Rs 500 to be debited from your A/c XX1234 is 123456.")
        ignored("Rs.5000.00 credited to HDFC Bank A/c xx1234 on 21-12-26 from VPA friend@okaxis (UPI 612345678901)")
        ignored("Received Rs.500.00 in your Kotak Bank AC X1234 from friend@okicici on 21-12-26.UPI Ref:612345678901.")
        ignored("Dear Customer, Acct XX123 is credited with Rs 500.00 on 21-Dec-26 from RAHUL. UPI:612345678901-ICICI Bank")
        ignored("Refund of Rs.499.00 from MYNTRA has been credited to your Card ending 1234, earlier debited on 01-12-26.")
        ignored("Payment of Rs 12,345.00 received towards your SBI Credit Card ending 1234 on 21/12/26.")
        ignored("E-Mandate! Rs.199.00 will be deducted on 25/12/26 For NETFLIX mandate from A/c XX1234. Maintain balance -HDFC Bank")
        ignored("SWIGGY has requested Rs.250.00 on UPI. On approving, the amount will be debited from your A/c XX1234.")
        ignored("Your txn of Rs 1299 on Card XX1234 at AMAZON was declined due to insufficient balance.")
        ignored("Rs.250.00 debited from A/c XX1234 on 21-12-26 has been reversed.")
        ignored("Your HDFC Bank Credit Card XX1234 statement is ready. Total due Rs.12,345.00, minimum due Rs.620.00. Pay by 05-01-27. Ignore if paid.")
        ignored("Available balance in A/c XX1234 is Rs 5,000.00 as on 21-12-26.")
        ignored("Congratulations! Pre-approved loan of Rs.5,00,000 on your A/c. Get it credited in 10 seconds.")
        ignored("Your Airtel bill of Rs 599 is due on 25-12-26. Pay now to avoid late fee.")
        ignored("Convert your purchase of Rs.5,000.00 at CROMA on Card XX1234 into easy EMIs.")
        ignored("Your transaction of Rs.5,000.00 at CROMA on Card XX1234 has been converted to 6 EMIs.")
        ignored("Transaction limit on your Card XX1234 has been changed to Rs 50,000.")
        ignored("Your payment of Rs 500 to SWIGGY has failed. If your A/c XX1234 was debited, it will be refunded in 3 days.")
    }

    @Test
    fun `foreign currency payment is not mistaken for the rupee card limit`() {
        ignored("USD 20.00 spent using ICICI Bank Card XX1234 on 21-Dec-26 on OPENAI. Avl Limit: INR 1,23,456.00. If not you, call 1800 2662")
        ignored("USD 20.00 spent on your HSBC Card ending 1234 at OPENAI. The available limit on your card is INR 45,000.00")
    }

    @Test
    fun `people and advertisers are ignored`() {
        val message = "Rs.500 debited from A/c XX1234 to SWIGGY"
        ignored(message, sender = "+919876543210")
        ignored(message, sender = "AD-OFFERS-P")
    }

    @Test
    fun `shop receipts are ignored because the bank also reports the payment`() {
        ignored("Thank you for shopping at DMART. Bill amount Rs.1,234.00 paid by card. Visit again!")
    }

    @Test
    fun `bank emails`() {
        check(
            "❗ You have done a UPI txn. Check details!\nDear Customer,\nGreetings from HDFC Bank!\nRs.20.00 is debited from your account ending 1234 " +
                "towards VPA *********hpmi@pty (RAMESH TEA STALL) on 02-01-27.\nUPI transaction reference no.: 700212345678.\n" +
                "If you did not authorize this transaction, please report it immediately by calling 18002586161 Or SMS BLOCK UPI to 7308080808.",
            "20.00", "RAMESH TEA STALL", "1234", "700212345678",
        )
        check(
            "Dear Customer, Rs.40.00 has been debited from account 1234 to VPA ramesh.tea@ybl RAMESH TEA STALL on 02-01-27. " +
                "Your UPI transaction reference number is 700212345678. Warm Regards, HDFC Bank",
            "40.00", "RAMESH TEA STALL", "1234", "700212345678",
        )
        check(
            "Rs.500.00 has been debited from your HDFC Bank RuPay Credit Card XX1234 to merchant@upi Sample Store on 02-01-27.",
            "500.00", "Sample Store", "1234",
        )
        check(
            "INR 20.00 was debited from your A/c no. XX1234.\nDear Customer,\nAmount Debited: INR 20.00\nAccount Number: XX1234\n" +
                "Date & Time: 02-01-27, 19:12:55 IST\nTransaction Info: UPI/P2M/700212345678/RAMESH TEA\nPlease do not share your OTP with anyone.",
            "20.00", "RAMESH TEA", "1234", "700212345678",
        )
        check(
            "You have successfully made a UPI payment of ₹120 using the iMobile app to RAMESH KUMAR. The payment was initiated from your " +
                "ICICI bank account XXXXXXXX1234 through transaction ID 700212345678 on Jan 02, 2027 at 09:44 PM.",
            "120.00", "RAMESH KUMAR", "1234", "700212345678",
        )
        check(
            "An amount of INR 160.00 has been DEBITED on 02/01/27 from your account XXXXX21234 to RAMESH KUMAR with UPI Ref No.:700212345678. " +
                "Total Available Balance INR 908.89.",
            "160.00", "RAMESH KUMAR", "1234", "700212345678",
        )
        check(
            "Your ICICI Bank Credit Card XX1234 has been used for a transaction of INR 127.00 on Jan 02, 2027 at 12:40:41. " +
                "Info: FRESH VEGETABLES. The Available Credit Limit on your card is INR 1,50,321.18",
            "127.00", "FRESH VEGETABLES", "1234",
        )
    }

    @Test
    fun `payments in app notifications`() {
        checkInApp("Google Pay\nYou paid ₹250 to Swiggy", "250.00", "Swiggy")
        checkInApp("You paid ₹1,200.50 to Uber India\nTap to view", "1200.50", "Uber India")
        checkInApp("You paid Ravi Kumar ₹250\nTap to view", "250.00", "Ravi Kumar")
        checkInApp("You sent Rs. 500 to Amit", "500.00", "Amit")
        checkInApp("Payment successful\n₹250 paid to Ravi Kumar", "250.00", "Ravi Kumar")
        checkInApp("Payment successful!\n₹1,000 sent to Dr Arjun Rao", "1000.00", "Dr Arjun Rao")
        checkInApp("Payment successful\n₹250 to Ravi Kumar", "250.00", "Ravi Kumar")
        checkInApp("Paid ₹250\nto Ravi Kumar", "250.00", "Ravi Kumar")
        checkInApp("Paid to Ravi Kumar\n₹250 debited from HDFC Bank XX1234", "250.00", "Ravi Kumar", "1234")
        checkInApp("₹250 paid to Swiggy • HDFC Bank ••1234", "250.00", "Swiggy", "1234")
        checkInApp("Paid Rs.45 to Meena Stores from Paytm UPI", "45.00", "Meena Stores")
        checkInApp("₹75 paid successfully to Reliance Fresh", "75.00", "Reliance Fresh")
        checkInApp("Money sent to Ravi ₹500", "500.00", "Ravi")
        checkInApp("Payment of ₹99 to irctc@sbi is successful", "99.00", "irctc@sbi")
        checkInApp("Payment of ₹500 to Swiggy successful", "500.00", "Swiggy")
        checkInApp("₹349 paid to Apollo Pharmacy using Amazon Pay UPI", "349.00", "Apollo Pharmacy")
        checkInApp("AutoPay\n₹199 paid to Netflix via AutoPay", "199.00", "Netflix")
        checkInApp("Recharge of Rs. 299 successful for Jio Mobile", "299.00", "Jio Mobile")
        checkInApp("₹20 debited from your Paytm Wallet for payment to Ramesh Tea", "20.00", "Ramesh Tea")
        checkInApp("You've paid ₹60 to Zomato! You won a scratch card", "60.00", "Zomato")
        checkInApp("₹650 paid at Shoppers Stop", "650.00", "Shoppers Stop")
        checkInApp("₹1,299 spent at Amazon on your SBI Card ending 1234", "1299.00", "Amazon", "1234")
        checkInApp("Money sent!\n₹500 to Ravi", "500.00", "Ravi")
        checkInApp("Payment done! Your bill of ₹599 is paid", "599.00", null)
        checkInApp("Credit card bill paid\n₹5,000 paid towards your HDFC Bank Credit Card", "5000.00", "HDFC Bank Credit Card")
        checkInApp(
            "ICICI Bank Acct XX123 debited for Rs 250.00 on 02-Jan-27; SWIGGY credited. UPI:700212345678. Call 18002662 for dispute.",
            "250.00", "SWIGGY", "123", "700212345678",
        )
    }

    @Test
    fun `other notifications of payment apps are ignored`() {
        // Money coming in
        ignoredInApp("RAJU KUMAR paid you ₹10.00\nPayment from PhonePe")
        ignoredInApp("asha@ybl sent you ₹500")
        ignoredInApp("Rahul sent ₹500\nTap to view")
        ignoredInApp("₹500 sent to your bank account by Rahul")
        ignoredInApp("Payment of Rs. 500 received from Amit Kumar")
        ignoredInApp("₹10 received")
        ignoredInApp("₹500 credited to your A/c XX1234")
        ignoredInApp("₹500 added to your wallet. Transaction successful")
        ignoredInApp("Refund of ₹250 from Swiggy is successful")
        // Not paid, or not yet
        ignoredInApp("Payment failed\n₹250 to Ravi Kumar could not be paid")
        ignoredInApp("Payment of ₹250 to Ravi Kumar is pending")
        ignoredInApp("Your payment of ₹250 to Swiggy wasn't successful")
        ignoredInApp("Rahul has requested ₹500 from you")
        ignoredInApp("Complete your payment of ₹500 to Swiggy")
        ignoredInApp("AutoPay set up for Netflix. ₹199 will be debited on 5 Jan")
        ignoredInApp("Reminder: your Airtel bill of ₹599 is due tomorrow")
        ignoredInApp("123456 is your OTP to pay ₹500")
        ignoredInApp("Rahul paid ₹900 for Dinner. You owe ₹300")
        // Offers and summaries
        ignoredInApp("You've won ₹50 cashback!\nScratch your card now")
        ignoredInApp("₹21 cashback for the ₹500 you paid to Swiggy")
        ignoredInApp("You saved ₹50 on your payment of ₹200 to Zomato. Payment successful")
        ignoredInApp("₹2,000 loan approved! Transaction completed in 2 minutes")
        ignoredInApp("Get up to ₹200 back on your next payment")
        ignoredInApp("Pay any bill of ₹100+ on BHIM")
        ignoredInApp("Get the Retro Watch at only ₹299")
        ignoredInApp("You spent ₹12,000 last month. See where it went")
    }
}
