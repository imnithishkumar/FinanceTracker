// app/src/main/java/com/example/financetracker/util/Money.kt
package com.nerdants.financetracker.util

import java.text.NumberFormat
import java.util.Locale

/** Change this single constant to switch currency formatting (e.g. Locale.US for $). */
private val CURRENCY_LOCALE: Locale = Locale("en", "IN")

object Money {
    /** Exact amount. Paise are shown only when there are any: ₹12,000 but ₹36,350.39. */
    fun format(value: Double): String {
        val paise = Math.round(value * 100)
        val digits = if (paise % 100 == 0L) 0 else 2
        return NumberFormat.getCurrencyInstance(CURRENCY_LOCALE)
            .apply { minimumFractionDigits = digits; maximumFractionDigits = digits }.format(paise / 100.0)
    }

    /** Rounded to whole rupees, for totals and charts. */
    fun formatWhole(value: Double): String = NumberFormat.getCurrencyInstance(CURRENCY_LOCALE)
        .apply { maximumFractionDigits = 0 }.format(Math.rint(value) + 0.0)
}
