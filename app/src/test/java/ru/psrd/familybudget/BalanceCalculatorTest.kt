package ru.psrd.familybudget

import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceCalculatorTest {
    @Test fun incomeIncreasesBalance() {
        assertEquals(12500L, calculateBalance(10000L, listOf(LedgerEntry(2500L, true))))
    }
    @Test fun expenseDecreasesBalance() {
        assertEquals(7500L, calculateBalance(10000L, listOf(LedgerEntry(2500L, false))))
    }
    @Test fun emptyLedgerKeepsBalance() {
        assertEquals(10000L, calculateBalance(10000L, emptyList()))
    }
    @Test(expected = IllegalArgumentException::class)
    fun negativeAmountIsRejected() {
        calculateBalance(0L, listOf(LedgerEntry(-1L, false)))
    }
}

data class LedgerEntry(val amountMinor: Long, val isIncome: Boolean)

fun calculateBalance(openingBalanceMinor: Long, entries: List<LedgerEntry>): Long =
    entries.fold(openingBalanceMinor) { balance, entry ->
        require(entry.amountMinor >= 0) { "Amount cannot be negative" }
        if (entry.isIncome) balance + entry.amountMinor else balance - entry.amountMinor
    }
