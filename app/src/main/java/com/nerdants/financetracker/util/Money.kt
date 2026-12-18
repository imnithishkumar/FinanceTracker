// app/src/main/java/com/example/financetracker/util/Money.kt
package com.nerdants.financetracker.util

import java.text.NumberFormat
import java.util.Locale

/** Change this single constant to switch currency formatting (e.g. Locale.US for $). */
private val CURRENCY_LOCALE: Locale = Locale("en", "IN")

object Money {
    fun format(value: Double): String = NumberFormat.getCurrencyInstance(CURRENCY_LOCALE).format(value)

    fun formatWhole(value: Double): String = NumberFormat.getCurrencyInstance(CURRENCY_LOCALE)
        .apply { maximumFractionDigits = 0 }.format(value)
}
