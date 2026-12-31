// app/src/main/java/com/nerdants/financetracker/domain/finance/Overdraft.kt   (pure Kotlin)
package com.nerdants.financetracker.domain.finance

/** Warn only about an expense the user has actually typed. Credit cards are meant to go below zero. */
fun willOverdraw(amount: Double?, isIncome: Boolean, balanceAfter: Double?, isCredit: Boolean): Boolean =
    amount != null && !isIncome && !isCredit && balanceAfter != null && balanceAfter < 0
