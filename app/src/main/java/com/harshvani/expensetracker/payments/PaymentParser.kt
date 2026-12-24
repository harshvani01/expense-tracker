package com.harshvani.expensetracker.payments

import java.math.BigDecimal

data class Payment(
    val amountPaise: Long,
    /** Shop or person paid, or their UPI ID when the bank gives no name. */
    val merchant: String?,
    /** Last digits of the account or card. */
    val account: String?,
    /** 12-digit UPI/IMPS reference, unique to one payment. */
    val reference: String?,
    val isCashWithdrawal: Boolean,
)

/**
 * Finds completed payments in the texts that Indian banks and payment apps send.
 *
 * It looks for the wording they share instead of one template per sender, so an unfamiliar one
 * usually works too. Anything that isn't clearly money already spent returns null.
 */
object PaymentParser {

    private fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

    private const val RUPEES = """(?:\b(?:rs|inr)|₹)[\s.:]*"""
    private const val NUMBER = """(\d[\d,]*(?:\.\d{1,2})?)"""

    /** Advice that follows the payment details. Its phone numbers and conditions confuse the other patterns. */
    private val ADVICE = regex(
        """\b(?:if|in case|ignore|not (?:you|u|done by you)|to (?:dispute|report|block)|call (?:us|on|at|\+?\d)|""" +
            """sms\s+["']?bl(?:oc)?k|fwd|forward|(?:do not|don'?t|never) share)\b""",
    )

    private val NOT_A_PAYMENT = regex(
        """\b(?:otp|one[- ]time pass\w*|declined|failed|unsuccessful|rejected|reversed|requested|converted|eligible|""" +
            """overdue|(?:is|are) due|due (?:on|by|date)|not (?:been )?(?:processed|completed?|successful|debited)|""" +
            """(?:will|shall|would|to|may|can) be (?:\w+ )?(?:debited|deducted|charged|paid|withdrawn))\b""",
    )

    /** Wording that only banks use for money leaving an account. */
    private val DEBITED = regex(
        """\b(?:debited|spent|withdrawn|withdrawal (?:of|from|at)|deducted|(?:was|been) charged|debit (?:by|of|for)\b|debit:|""" +
            """dr\.? from|used for $RUPEES|thank you for using .{0,60}? for $RUPEES|made a (?:\w+ ){0,3}(?:purchase|payment))""",
    )

    /** Wording that shops and friends use too. It counts only next to an account number or wallet. */
    private val PAID = regex(
        """\b(?:sent|paid|purchase|transferred (?:$RUPEES[\d,.]+ )?from)\b|""" +
            """\b(?:txn|trxn|transaction)(?: (?:number|no\.?|id) \w+)?(?: of| for)? $RUPEES\d""",
    )

    /** Wording of payment apps, which often leave out the account. */
    private val PAID_IN_APP = regex(
        """\byou(?:['’]ve| have)? (?:successfully )?(?:paid|sent)\b|""" +
            """$RUPEES[\d,.]+ (?:(?:is|was|has been|successfully) )*(?:paid|sent|transferred)\b|""" +
            // Only at the start, because "Rahul sent ₹500" is money coming in.
            """(?:^|[\n.!:]) *(?:successfully )?(?:money |payment )?(?:paid|sent|transferred)(?: successfully)?[!.]?\s+(?:to\b|$RUPEES\d)|""" +
            """\b(?:payment|recharge|transaction|transfer|purchase|autopay)\b[^\n]{0,80}?\b(?:successful|completed?|done)\b""",
    )

    /** What else payment apps write about: unfinished payments, money coming in, reminders and monthly summaries. */
    private val NOT_PAID_IN_APP = regex(
        """\b(?:pending|processing|in progress|on hold|cancel\w*|unable|\w+n['’]t|could not|request\w*|remind\w*|upcoming|""" +
            """scheduled|expir\w*|refund\w*|approved|set ?up|topp?(?:ed)?[ -]?up|added to|(?:paid|sent) you|to you|to your (?:\w+ ){0,3}(?:account|a/c|wallet)|""" +
            """(?:this|last|past) (?:week|month|year)|so far)\b""",
    )
    private val BUTTON_TEXT = regex("""\b(?:tap|click|swipe)\b[^\n]*""")

    /** Any of these in front of the wording above means the message is about something else. */
    private val NOT_SPENT = regex("""\b(?:credited|received|refund\w*|deposited|reversal|cashback|cr|convert)\b""")
    private val OFFER = regex("""\b(?:won|win|earn\w*|saved?|rewards?|offers?|get|coupons?|vouchers?|discount)\b|%""")

    private const val ACCOUNT_WORD = """(?:\b(?:a/?c|acct?|account)|card)(?![a-wyz])"""
    private val BANK_WORDS = regex("""$ACCOUNT_WORD|\b(?:upi|vpa|bank|wallet|fastag)\b""")
    private val WALLET = regex("""\b(?:wallet|(?:paytm|pay) balance|fastag|upi lite)\b""")
    private val CASH = regex("""\bwithdraw(?:n|al)\b|\bcash wdl\b""")

    private val AMOUNT = regex(RUPEES + NUMBER)
    private val AMOUNT_WITHOUT_CURRENCY = regex("""\bdebited (?:by|for|with) $NUMBER""")
    private val BEFORE_BALANCE = regex("""(?:bal(?:ance)?|lmt|limit|outstanding|due)\b\.?[^\d.!;\n]{0,40}$""")

    private val ACCOUNT = regex(
        """(?:$ACCOUNT_WORD[\s.:#(-]*(?:(?:no|number|ending|with|in)\b[\s.:#(-]*)*|\bbank (?=[x*•]))""" +
            """[xn*•.\d]*?\s*(\d{3,18})(?![\dx*/:-])""",
    )
    private val REFERENCE = Regex("""(?<!\d)\d{12}(?!\d)""")

    private const val UPI_ID = """([a-z0-9][\w.-]*@[a-z]\w+)\b(?!\.(?:com|in|co|net|org|bank)\b)"""
    private const val NAME = """([^\n;,(]+?)"""
    private const val NAME_END =
        """(?=\s+(?:on\s+(?:(?:date\s+)?\d|your\b)|a/c\b|for\b|from\b|via\b|thru\b|through\b|using\b|dated\b|dt\b|ref|upi\b|rrn\b|umrn\b|""" +
            """avl|avbl|avail|bal\b|info\b|is credited|\d{1,2}[-/]|with (?:upi|ref)|₹|(?:rs|inr)[\s.]*\d|""" +
            """(?:(?:is|was|has been) )?(?:successful|completed?|done)\b)|\s*[\n;,(!•·|]|""" +
            """\s*\.(?:\s|$|(?:upi|ref|rrn|avl|avail|bal|info|txn|small|your)\b)|\s*$)"""

    /** Words after "to" or "at" that start something other than a shop name. */
    private const val NOT_A_NAME =
        """(?!(?:your|(?:the )?(?:a/?c|acct?|account|card|beneficiary|merchant)|rs|inr|₹|vpa|upi(?![-/])|txn|transaction|""" +
            """purchase|payment|avl|avail|\d{1,2}:\d{2}|\d{1,2}[-/]\w{2,3}[-/])(?![a-z]))"""

    /** Ordered from the most to the least specific. */
    private val MERCHANT = listOf(
        """\b(?:to|towards|for) your ([^\n;,(.]*?credit card)\b""",
        """\b(?:to|towards) (?:vpa )?[\w.*-]+@\w+ \(?(?!(?:on|via|from|for|by|with|is|ref\w*|rrn|using|through|thru|dated|dt)\b)""" +
            """$NOT_A_NAME$NAME(?:\)|$NAME_END)""",
        """\bupi/(?:[a-z]\w*/)?\d+/$NAME(?:/|$NAME_END)""",
        """\binfo\s*[:.]\s*$NAME$NAME_END""",
        """\b(?:to|towards) (?:vpa )?$UPI_ID""",
        """;\s*$NOT_A_NAME$NAME (?:is )?credited""",
        """\bto $NOT_A_NAME$NAME$NAME_END""",
        """\bat $NOT_A_NAME$NAME$NAME_END""",
        """\btowards $NOT_A_NAME$NAME$NAME_END""",
        """\s@\s*(?:upi_)?$NAME$NAME_END""",
        """\bon \d[\w/-]* on $NOT_A_NAME$NAME$NAME_END""",
        """\n\d{2}-\d{2}-\d{2,4}[ ,]+[\d:]+(?: ist)?\n$NOT_A_NAME([^\n]+)""",
        """(?<!from )(?<!from vpa )\b$UPI_ID""",
        """\bfor $NOT_A_NAME$NAME$NAME_END""",
        """\byou(?:['’]ve| have)? (?:paid|sent) $NOT_A_NAME$NAME$NAME_END""",
    ).map(::regex)

    /** Codes that payment gateways put in front of the shop name, such as "PYU*" or "UPI-612345678901-". */
    private val GATEWAY_PREFIX = regex("""^(?:[a-z]{2,6}\*|\d+\*|upi[-/_]|\d{6,}[-/]|ach d-\s*|www\.?|m/s\.? |[+.]+)+""")
    private val WHITESPACE = Regex("""\s+""")

    /** Reads an SMS, or an email from a bank. */
    fun parseMessage(sender: String, body: String): Payment? {
        // Banks send from names such as "VM-HDFCBK-S". A plain number is a person, and "-P" marks advertising.
        if (sender.none(Char::isLetter) || sender.endsWith("-P", ignoreCase = true)) return null

        val details = withoutAdvice(body)
        if (NOT_A_PAYMENT.containsMatchIn(details)) return null
        val spent = DEBITED.find(details)?.takeIf { BANK_WORDS.containsMatchIn(details) }
            ?: PAID.find(details)?.takeIf { ACCOUNT.containsMatchIn(details) || WALLET.containsMatchIn(details) }
            ?: return null
        return if (NOT_SPENT.isBefore(spent, details)) null else describe(details)
    }

    /** Reads a notification of a payment or bank app. Unlike an SMS, it can be trusted to come from there. */
    fun parseNotification(text: String): Payment? {
        val details = withoutAdvice(text.replace(BUTTON_TEXT, ""))
        if (NOT_A_PAYMENT.containsMatchIn(details) || NOT_PAID_IN_APP.containsMatchIn(details)) return null
        val spent = DEBITED.find(details) ?: PAID_IN_APP.find(details) ?: return null
        return if (NOT_SPENT.isBefore(spent, details) || OFFER.isBefore(spent, details)) null else describe(details)
    }

    private fun withoutAdvice(message: String): String {
        val text = message.replace('\u00A0', ' ').replace("\r\n", "\n").trim()
        return ADVICE.find(text, startIndex = minOf(15, text.length))?.let { text.substring(0, it.range.first) } ?: text
    }

    private fun Regex.isBefore(other: MatchResult, text: String): Boolean =
        find(text)?.let { it.range.first < other.range.first } == true

    private fun describe(details: String): Payment? = Payment(
        amountPaise = findAmount(details) ?: return null,
        merchant = findMerchant(details),
        account = ACCOUNT.find(details)?.groupValues?.get(1)?.takeLast(4),
        reference = REFERENCE.find(details)?.value,
        isCashWithdrawal = CASH.containsMatchIn(details),
    )

    private fun findAmount(text: String): Long? {
        val amount = AMOUNT.findAll(text).firstOrNull { !BEFORE_BALANCE.containsMatchIn(text.substring(0, it.range.first)) }
            ?: AMOUNT_WITHOUT_CURRENCY.find(text)
            ?: return null
        return BigDecimal(amount.groupValues[1].replace(",", ""))
            .movePointRight(2)
            .takeIf { it.signum() > 0 && it.precision() <= 15 }
            ?.toLong()
    }

    private fun findMerchant(text: String): String? =
        MERCHANT.firstNotNullOfOrNull { pattern -> pattern.findAll(text).firstNotNullOfOrNull { cleanMerchant(it.groupValues[1]) } }

    private fun cleanMerchant(raw: String): String? =
        raw.trim()
            .replace(GATEWAY_PREFIX, "")
            .replace(WHITESPACE, " ")
            .trim(' ', '.', '-', '*', ':', '_')
            .takeIf { it.length >= 2 && it.any(Char::isLetter) }
            ?.take(40)
}