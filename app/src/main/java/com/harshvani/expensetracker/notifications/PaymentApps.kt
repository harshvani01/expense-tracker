package com.harshvani.expensetracker.notifications

/**
 * The apps whose notifications are read, by package name. Checked against Google Play in December 2026.
 *
 * The user can turn them off and add others, see [AppChoice].
 */
object PaymentApps {

    const val GMAIL = "com.google.android.gm"

    /** They show the emails that banks send about every payment, however small. */
    private val MAIL_APPS = mapOf(
        GMAIL to "Gmail",
        "com.microsoft.office.outlook" to "Outlook",
        "com.yahoo.mobile.client.android.mail" to "Yahoo Mail",
        "com.samsung.android.email.provider" to "Samsung Email",
        "com.zoho.mail" to "Zoho Mail",
        "com.rediff.mail.and" to "Rediffmail",
        "ch.protonmail.android" to "Proton Mail",
    )

    private val PAYMENT_APPS = mapOf(
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.phonepe.app" to "PhonePe",
        "net.one97.paytm" to "Paytm",
        "in.org.npci.upiapp" to "BHIM",
        "com.dreamplug.androidapp" to "CRED",
        "in.amazon.mShop.android.shopping" to "Amazon Pay",
        "com.naviapp" to "Navi",
        "money.super.payments" to "super.money",
        "com.mobikwik_new" to "MobiKwik",
        "com.freecharge.android" to "Freecharge",
        "com.hdfcbank.payzapp" to "PayZapp",
        "com.sbi.upi" to "BHIM SBI Pay",
        "com.bankofbaroda.upi" to "bob e Pay",
        "com.myairtelapp" to "Airtel",
        "com.tatadigital.tcp" to "Tata Neu",
        "in.gokiwi.kiwitpap" to "Kiwi",
        "com.popclub.android" to "POP",
        "indwin.c3.shareapp" to "slice",
        "money.jupiter" to "Jupiter",
        "com.fampay.in" to "FamApp",
        "com.samsung.android.spay" to "Samsung Wallet",
    )

    private val BANK_APPS = mapOf(
        "com.hdfcbank.android.now" to "HDFC Bank",
        // The older HDFC app has left Google Play but is still on many phones.
        "com.snapwork.hdfc" to "HDFC Bank",
        "com.csam.icici.bank.imobile" to "iMobile",
        "com.sbi.lotusintouch" to "YONO SBI",
        "com.axis.mobile" to "Axis Bank",
        "com.kotak811mobilebankingapp.instantsavingsupiscanandpayrecharge" to "Kotak Bank",
        "com.msf.kbank.mobile" to "Kotak Bank",
        "com.canarabank.mobility" to "Canara Bank",
        "com.bankofbaroda.bobworlddmb" to "bob World",
        "com.infrasoft.uboi" to "Union Bank",
        "com.Version1" to "PNB ONE",
        "com.boi.ua.android" to "BOI Mobile",
        "com.iexceed.ib.digitalbankingprod" to "Indian Bank",
        "com.iob.iobconnect" to "IOB Connect",
        "com.lcode.ucomobilebanking" to "UCO Bank",
        "com.centralbank.retail.omni" to "Cent eeZ",
        "com.indusind.indie" to "IndusInd Bank",
        "com.idfcfirstbank.optimus" to "IDFC FIRST Bank",
        "in.irisbyyes.app" to "YES BANK",
        "com.fedmobile" to "Federal Bank",
        "com.rblbank.mobank" to "RBL Bank",
        "com.ausmallfinancebank.amb" to "AU Bank",
        "com.bandhan.mBandhan" to "Bandhan Bank",
        "com.bandhan.mBandhanN" to "Bandhan Bank",
        "com.snapwork.IDBI" to "IDBI Bank",
        "com.SIBMobile" to "South Indian Bank",
        "com.kvb.mobilebanking" to "Karur Vysya Bank",
        "com.dbs.in.digitalbank" to "DBS Bank",
        "in.hsbc.hsbcindia" to "HSBC",
        "air.app.scb.breeze.android.main.in.prod" to "Standard Chartered",
        "com.iexceed.appzillon.ippbMB" to "India Post Payments Bank",
        "com.ge.capital.konysbiapp" to "SBI Card",
        "com.creditcard.onecard" to "OneCard",
        "com.americanexpress.android.acctsvcs.in" to "American Express",
    )

    private val NAMES = PAYMENT_APPS + BANK_APPS + MAIL_APPS

    /** Null if it isn't one of these apps. */
    fun nameOf(packageName: String): String? = NAMES[packageName]

    fun isKnown(packageName: String): Boolean = packageName in NAMES

    fun isMailApp(packageName: String): Boolean = packageName in MAIL_APPS

    /** Whether people pay with this app. Banks also report payments made with other apps. */
    fun isPaymentApp(packageName: String): Boolean = packageName in PAYMENT_APPS
}
