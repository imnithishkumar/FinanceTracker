package com.nerdants.financetracker.domain.finance

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverdraftTest {
    @Test fun noWarningBeforeAnAmountIsTyped() = assertFalse(willOverdraw(null, isIncome = false, balanceAfter = -2300.0, isCredit = false))
    @Test fun warnsWhenAnExpenseGoesBelowZero() = assertTrue(willOverdraw(500.0, isIncome = false, balanceAfter = -1.0, isCredit = false))
    @Test fun noWarningWhenEnoughMoneyIsLeft() = assertFalse(willOverdraw(500.0, isIncome = false, balanceAfter = 0.0, isCredit = false))
    @Test fun incomeNeverOverdraws() = assertFalse(willOverdraw(100.0, isIncome = true, balanceAfter = -2200.0, isCredit = false))
    @Test fun creditCardsMayGoBelowZero() = assertFalse(willOverdraw(500.0, isIncome = false, balanceAfter = -500.0, isCredit = true))
}
