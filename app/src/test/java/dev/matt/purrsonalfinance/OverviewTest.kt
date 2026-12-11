package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.Recurring
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType.BALANCE
import dev.matt.purrsonalfinance.data.TransactionType.EXPENSE
import dev.matt.purrsonalfinance.data.TransactionType.INCOME
import dev.matt.purrsonalfinance.domain.Ledger
import dev.matt.purrsonalfinance.domain.RepeatRule
import dev.matt.purrsonalfinance.domain.RepeatUnit
import dev.matt.purrsonalfinance.domain.cashFlow
import dev.matt.purrsonalfinance.domain.spendingByCategory
import dev.matt.purrsonalfinance.ui.overview.OverviewViewModel
import dev.matt.purrsonalfinance.ui.overview.niceTicks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class OverviewTest {
    private val food = Category(1, "Food")
    private val fun_ = Category(2, "Fun")
    private val d1 = LocalDate.of(2026, 12, 1)
    private var nextId = 1L

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun t(
        type: dev.matt.purrsonalfinance.data.TransactionType, amount: Long, date: LocalDate, category: Category? = null,
        confirmed: Boolean = true, inReports: Boolean = true,
    ) = Transaction(nextId++, type, amount, category, date, "", confirmed, inReports)

    @Test fun spendingCountsOnlyConfirmedReportedExpensesLargestFirst() {
        val spend = spendingByCategory(
            listOf(
                t(EXPENSE, 100, d1, food),
                t(EXPENSE, 300, d1, fun_),
                t(EXPENSE, 50, d1, food),
                t(EXPENSE, 999, d1, food, confirmed = false),
                t(EXPENSE, 999, d1, food, inReports = false),
                t(INCOME, 999, d1, food),
                t(EXPENSE, 20, d1, null),
            ),
        )
        assertEquals(listOf(fun_ to 300L, food to 150L, null to 20L), spend.map { it.category to it.amountMinor })
    }

    @Test fun cashFlowHasADailyBalanceAndCountsEverythingExpected() {
        val ledger = Ledger(
            listOf(
                t(BALANCE, 1000, d1),
                t(EXPENSE, 200, d1.plusDays(1), confirmed = false, inReports = false),
                t(INCOME, 500, d1.plusDays(3)),
                t(EXPENSE, 50, d1.plusDays(10)), // outside the range
            ),
        )
        val flow = cashFlow(ledger, d1, d1.plusDays(4))
        assertEquals(listOf(1000L, 800L, 800L, 1300L, 1300L), flow.balances)
        assertEquals(500L, flow.expectedIncome)
        assertEquals(200L, flow.expectedSpend)
    }

    @Test fun ticksAreRoundAndCoverTheData() {
        val ticks = niceTicks(240_000, 512_000, 100.0) // 2,400.00 to 5,120.00
        assertEquals(listOf(2000.0, 3000.0, 4000.0, 5000.0, 6000.0), ticks)
        val flat = niceTicks(0, 0, 100.0)
        assertTrue(flat.first() < 0 && flat.last() > 0)
    }

    @Test fun overviewDefaultsToThisMonthAndIncludesProjectedRent() = runTest {
        val recurring = FakeRecurringRepository(
            listOf(Recurring(1, EXPENSE, 50000, null, "Invented rent", true, d1.plusDays(14), RepeatRule(RepeatUnit.MONTH))),
        )
        val vm = OverviewViewModel(FakeTransactionRepository(), recurring, fixedClock(LocalDate.of(2026, 12, 11)))
        CoroutineScope(Dispatchers.Main).launch { vm.state.collect { } }
        val s = vm.state.value!!
        assertEquals(d1, s.cashFlow.from)
        assertEquals(LocalDate.of(2026, 12, 31), s.cashFlow.to)
        assertEquals(50000L, s.cashFlow.expectedSpend)
        assertEquals(0L, s.totalSpent) // projected, so not real spending

        vm.setFrom(LocalDate.of(2027, 2, 1)) // after the end: end follows
        assertEquals(LocalDate.of(2027, 2, 1), vm.range.value.to)
        vm.setTo(LocalDate.of(2027, 3, 31))
        assertEquals(50000L * 2, vm.state.value!!.cashFlow.expectedSpend)
    }
}
