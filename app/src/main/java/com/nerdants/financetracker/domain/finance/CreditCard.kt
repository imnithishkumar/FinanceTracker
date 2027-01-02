// app/src/main/java/com/nerdants/financetracker/domain/finance/CreditCard.kt   (pure Kotlin)
package com.nerdants.financetracker.domain.finance

/**
 * A card's balance is money you OWE, so it is zero or negative: limit 50,000 with 13,649.61 left = -36,350.39.
 * What is left of the limit is the bank's money and never counts towards your total balance.
 */
object CreditCard {
    fun owed(limit: Double, available: Double): Double = round(limit - available)

    /** What can still be spent. Null while the limit is unknown. */
    fun available(limit: Double?, balance: Double): Double? = limit?.let { round(it + balance) }

    /** Opening balance that makes the card owe [owedNow] today; [movement] = what its entries already changed. */
    fun openingBalance(owedNow: Double, movement: Double): Double = round(-owedNow - movement)

    /** Cards saved before limits existed: a positive balance is almost always the available limit typed by mistake. */
    fun needsLimit(limit: Double?, balance: Double): Boolean = limit == null && balance > 0.005

    private fun round(v: Double) = Math.round(v * 100) / 100.0
}
