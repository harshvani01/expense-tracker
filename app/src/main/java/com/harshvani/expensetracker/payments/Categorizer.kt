package com.harshvani.expensetracker.payments

import com.harshvani.expensetracker.data.Category

/** Guesses a category from the shop name. The longest matching keyword wins, so "Swiggy Instamart" is groceries. */
object Categorizer {

    private val KEYWORDS: List<Pair<String, Category>> = mapOf(
        Category.FOOD to """
            swiggy, zomato, eatclub, eatsure, faasos, bundl tech, domino, pizza, burger, mcdonald, kfc, subway, starbucks,
            chaayos, chai, tea, cafe, cafeteria, coffee, restaurant, restro, hospitality, kitchen, biryani, bakery, bakers,
            sweets, dhaba, food, foods, tiffin, canteen, eatery, haldiram, barbeque, ice cream, icecream, juice, dosa, momo,
            momos, caterers, darshini, udupi, breakfast, lunch, dinner, snack
        """,
        Category.GROCERIES to """
            instamart, blinkit, grofers, zepto, bigbasket, innovative retail, jiomart, dmart, avenue supermart, amazon fresh,
            reliance fresh, reliance smart, smart bazaar, big bazaar, star bazaar, more retail, spencer, natures basket,
            supermarket, super market, hypermarket, kirana, grocery, groceries, provision, general store, vegetable, fruit, sabzi,
            dairy, milk, milkbasket, country delight, licious, freshtohome, metro cash, ratnadeep
        """,
        Category.SHOPPING to """
            amazon, flipkart, myntra, ajio, meesho, nykaa, tatacliq, tata cliq, snapdeal, croma, reliance digital,
            reliance trends, reliance retail, vijay sales, decathlon, ikea, hennes, zara, westside, pantaloon, max fashion,
            lifestyle, shoppers stop, lenskart, titan, tanishq, bata, metro shoes, metro brands, nike, adidas, puma, uniqlo,
            fashion, garment, textile, boutique, jewel, electronics, furniture, pepperfry, firstcry, mall, bazaar, apple india
        """,
        Category.ENTERTAINMENT to """
            netflix, hotstar, jiocinema, prime video, primevideo, spotify, youtube, bookmyshow, bigtree, pvr, inox, cinepolis,
            cinema, sonyliv, zee5, gaana, audible, steamgames, playstation, xbox, nintendo, dream11, gaming, game, concert,
            theatre, multiplex, movie, google play, apple services, apple media, itunes, entertainment
        """,
        Category.TRANSPORT to """
            uber, uberindia, uberrides, ola, olacabs, ani technologies, rapido, roppen, namma yatri, nammayatri, blusmart,
            metro, dmrc, bmrcl, bmtc, fastag, toll, parking, petrol, petroleum, fuel, fuels, filling station, service station,
            indian oil, indianoil, iocl, bpcl, hpcl, shell, nayara, taxi, cab, cabs, auto, rickshaw, bus
        """,
        Category.TRAVEL to """
            irctc, makemytrip, goibibo, cleartrip, ixigo, easemytrip, yatra, redbus, abhibus, indigo, interglobe, air india,
            airindia, akasa, spicejet, airline, airways, airport, oyo, oyorooms, airbnb, booking.com, agoda, hotel, resort,
            railway, train ticket, flight, travels, zoomcar, ksrtc, msrtc, tsrtc, apsrtc, gsrtc
        """,
        Category.BILLS to """
            airtel, jio, jio prepaid, jio postpaid, reliance jio, vodafone, vi prepaid, vi postpaid, bsnl, act fibernet, actcorp,
            atria convergence, hathway, tata play, tataplay, tata sky, dish tv, dishtv, electric, bescom, msedcl, mahavitaran,
            tneb, tangedco, bses, tata power, adani, torrent power, uppcl, bwssb, water board, gas, indane, igl, mgl, broadband, wifi,
            recharge, postpaid, prepaid, billdesk, bbps, insurance, lic, policybazaar, hdfc life, hdfclife, sbi life, sbilife,
            icici pru, star health, emi, loan, bajaj fin, bajajfin, rent, nobroker, society, maintenance, mygate, municipal,
            school, college, university, tuition, fees
        """,
        Category.HEALTH to """
            apollo, pharma, medplus, netmeds, 1mg, tata1mg, practo, hospital, clinic, medical, medicos, medicine, diagnostic,
            pathlab, thyrocare, dental, dentist, doctor, health, chemist, druggist, gym, fitness, cultfit, cult.fit, curefit,
            optical, wellness
        """,
        Category.TRANSFERS to """
            cred club, cred.club, credclub, credit card, creditcard, card payment, cc payment, zerodha, groww, upstox, angel one,
            angelone, kuvera, smallcase, indmoney, etmoney, mutual fund, indian clearing, nps trust
        """,
    ).flatMap { (category, words) -> words.split(',').map { it.trim() to category } }
        .sortedByDescending { it.first.length }

    fun categorize(payment: Payment, message: String): Category {
        if (payment.isCashWithdrawal) return Category.CASH
        return payment.merchant?.let(::fromName) ?: when {
            message.contains("fastag", ignoreCase = true) -> Category.TRANSPORT
            message.contains("credit card bill", ignoreCase = true) -> Category.TRANSFERS
            else -> Category.MISC
        }
    }

    /** Returns null if the name contains no known keyword. */
    fun fromName(name: String): Category? {
        // The part after "@" in a UPI ID names a payment app, not the shop.
        val shop = name.substringBefore('@').lowercase()
        return KEYWORDS.firstOrNull { (keyword, _) -> shop.mentions(keyword) }?.second
    }

    /** Short words must stand alone, otherwise "ola" would match "chocolate". */
    private fun String.mentions(keyword: String): Boolean {
        if (keyword.length > 4) return contains(keyword)
        var start = indexOf(keyword)
        while (start >= 0) {
            val end = start + keyword.length
            val standsAlone = getOrNull(start - 1)?.isLetterOrDigit() != true && getOrNull(end)?.isLetterOrDigit() != true
            if (standsAlone) return true
            start = indexOf(keyword, start + 1)
        }
        return false
    }
}
