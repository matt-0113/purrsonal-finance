package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.data.TransactionType.BALANCE
import dev.matt.purrsonalfinance.data.TransactionType.EXPENSE
import dev.matt.purrsonalfinance.data.TransactionType.INCOME
import dev.matt.purrsonalfinance.domain.Ledger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LedgerTest {
    private val d1 = LocalDate.of(2026, 3, 1)
    private val d2 = d1.plusDays(1)
    private val d3 = d1.plusDays(2)
    private var nextId = 1L

    private fun t(type: TransactionType, amount: Long, date: LocalDate, confirmed: Boolean = true, inReports: Boolean = true) =
        Transaction(nextId++, type, amount, null, date, "", confirmed, inReports)

    @Test fun startsAtZeroAndAccumulates() {
        val ledger = Ledger(listOf(t(INCOME, 1000, d1), t(EXPENSE, 300, d1), t(EXPENSE, 200, d3)))
        assertEquals(0L, ledger.balanceAt(d1.minusDays(1)))
        assertEquals(700L, ledger.balanceAt(d1))
        assertEquals(700L, ledger.balanceAt(d2))
        assertEquals(500L, ledger.balanceAt(d3))
        assertEquals(500L, ledger.balanceAt(d3.plusYears(1)))
        assertEquals(700L, ledger.summary(d1)!!.netMinor)
        assertNull(ledger.summary(d2))
    }

    @Test fun balanceEntryResetsBeforeThatDaysActivity() {
        val ledger = Ledger(
            listOf(
                t(INCOME, 1000, d1),
                t(EXPENSE, 50, d2),
                t(BALANCE, 400, d2), // entered after the expense, still applies first
            ),
        )
        assertEquals(350L, ledger.balanceAt(d2))
        val day = ledger.summary(d2)!!
        assertEquals(-50L, day.netMinor)
        assertTrue(day.hasBalanceEntry)
        assertTrue(day.hasIncomeOrExpense)
    }

    @Test fun lastBalanceEntryOfADayWinsAndMayBeNegative() {
        val ledger = Ledger(listOf(t(BALANCE, 100, d1), t(BALANCE, -2500, d1)))
        assertEquals(-2500L, ledger.balanceAt(d1))
        assertFalse(ledger.summary(d1)!!.hasIncomeOrExpense)
        assertEquals(0L, ledger.summary(d1)!!.netMinor)
    }

    @Test fun unconfirmedAndHiddenFromReportsStillCountTowardBalance() {
        val ledger = Ledger(listOf(t(EXPENSE, 100, d1, confirmed = false), t(EXPENSE, 20, d1, inReports = false)))
        assertEquals(-120L, ledger.balanceAt(d1))
    }

    @Test fun transactionsOnKeepEntryOrder() {
        val a = t(EXPENSE, 1, d1)
        val b = t(INCOME, 2, d1)
        assertEquals(listOf(a, b), Ledger(listOf(b, a)).transactionsOn(d1))
        assertTrue(Ledger(emptyList()).transactionsOn(d1).isEmpty())
    }
}
