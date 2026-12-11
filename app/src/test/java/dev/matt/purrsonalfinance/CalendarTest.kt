package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.Ledger
import dev.matt.purrsonalfinance.ui.calendar.CalendarViewModel
import dev.matt.purrsonalfinance.ui.calendar.monthGrid
import dev.matt.purrsonalfinance.ui.calendar.showsBalance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarTest {
    private val today = LocalDate.of(2026, 12, 11)
    private val clock = fixedClock(today)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun gridIsSixWeeksStartingMonday() {
        val days = monthGrid(YearMonth.of(2026, 12)) // 1 Dec 2026 is a Tuesday
        assertEquals(42, days.size)
        assertEquals(LocalDate.of(2026, 11, 30), days.first())
        assertEquals(DayOfWeek.MONDAY, days.first().dayOfWeek)
        assertEquals(LocalDate.of(2027, 1, 10), days.last())
    }

    @Test fun gridForMonthStartingMondayStartsOnThe1st() {
        assertEquals(LocalDate.of(2027, 2, 1), monthGrid(YearMonth.of(2027, 2)).first())
    }

    @Test fun balanceShownOnTodayMonthEndAndBalanceEntryDays() {
        val entryDay = LocalDate.of(2026, 12, 3)
        val ledger = Ledger(listOf(Transaction(1, TransactionType.BALANCE, 0, null, entryDay, "")))
        assertTrue(showsBalance(today, today, ledger))
        assertTrue(showsBalance(entryDay, today, ledger))
        assertFalse(showsBalance(LocalDate.of(2026, 12, 12), today, ledger))
        // Nothing before the first transaction, even on a month end.
        assertFalse(showsBalance(LocalDate.of(2026, 11, 30), today, ledger))
        assertFalse(showsBalance(today, today, Ledger(emptyList())))
    }

    @Test fun swipingMonthsMovesSelection() {
        val vm = CalendarViewModel(FakeTransactionRepository(), FakeRecurringRepository(), clock)
        assertEquals(today, vm.selected.value)
        vm.showMonth(YearMonth.of(2027, 1))
        assertEquals(LocalDate.of(2027, 1, 1), vm.selected.value)
        vm.select(LocalDate.of(2027, 1, 20))
        vm.showMonth(YearMonth.of(2027, 1))
        assertEquals(LocalDate.of(2027, 1, 20), vm.selected.value)
        vm.showMonth(YearMonth.of(2026, 12))
        assertEquals(today, vm.selected.value)
    }

    @Test fun todayMovesOnWhenTheScreenResumesNextDay() {
        val clock = MutableClock(today)
        val vm = CalendarViewModel(FakeTransactionRepository(), FakeRecurringRepository(), clock)
        clock.today = today.plusDays(1)
        assertEquals(today, vm.today.value)
        vm.refreshToday()
        assertEquals(today.plusDays(1), vm.today.value)
        // The selection was on today, so it follows.
        assertEquals(today.plusDays(1), vm.selected.value)
    }

    @Test fun aChosenDayStaysSelectedWhenTodayMovesOn() {
        val clock = MutableClock(today)
        val vm = CalendarViewModel(FakeTransactionRepository(), FakeRecurringRepository(), clock)
        vm.select(LocalDate.of(2026, 12, 3))
        clock.today = today.plusDays(1)
        vm.refreshToday()
        assertEquals(LocalDate.of(2026, 12, 3), vm.selected.value)
    }

    @Test fun selectionStaysInTheShownMonthWhenTodayCrossesIntoTheNext() {
        val clock = MutableClock(LocalDate.of(2026, 12, 31))
        val vm = CalendarViewModel(FakeTransactionRepository(), FakeRecurringRepository(), clock)
        clock.today = LocalDate.of(2027, 1, 1)
        vm.refreshToday()
        assertEquals(LocalDate.of(2027, 1, 1), vm.today.value)
        assertEquals(LocalDate.of(2026, 12, 31), vm.selected.value)
        assertEquals(YearMonth.of(2026, 12), vm.anchorMonth)
    }
}
