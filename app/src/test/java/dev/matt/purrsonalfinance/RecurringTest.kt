package dev.matt.purrsonalfinance

import androidx.lifecycle.SavedStateHandle
import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.Occurrence
import dev.matt.purrsonalfinance.data.Recurring
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.RepeatRule
import dev.matt.purrsonalfinance.domain.RepeatUnit
import dev.matt.purrsonalfinance.domain.projectOccurrences
import dev.matt.purrsonalfinance.ui.calendar.CalendarViewModel
import dev.matt.purrsonalfinance.ui.transactions.EditMode
import dev.matt.purrsonalfinance.ui.transactions.TransactionEditViewModel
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class RecurringTest {
    private val today = LocalDate.of(2026, 12, 11)
    private val rent = Category(1, "Rent")
    private val monthly = Recurring(
        id = 1, type = TransactionType.EXPENSE, amountMinor = 50000, category = rent, note = "Invented rent",
        showInReports = true, start = LocalDate.of(2026, 11, 1), rule = RepeatRule(RepeatUnit.MONTH),
    )

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun saved(id: Long, occurrence: LocalDate, date: LocalDate = occurrence) = Transaction(
        id, TransactionType.EXPENSE, 50000, rent, date, "Invented rent", confirmed = true,
        recurringId = 1, occurrence = occurrence,
    )

    // Projection

    @Test fun projectsUnconfirmedOccurrencesIncludingPast() {
        val projected = projectOccurrences(listOf(monthly), emptySet(), emptyList(), LocalDate.of(2027, 1, 31))
        assertEquals(listOf(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)), projected.map { it.date })
        assertTrue(projected.all { it.isProjected && !it.confirmed && it.recurringId == 1L })
    }

    @Test fun savedAndSkippedOccurrencesAreNotProjected() {
        // The November occurrence was saved but moved to 3 Nov; December was deleted.
        val projected = projectOccurrences(
            listOf(monthly),
            setOf(Occurrence(1, LocalDate.of(2026, 12, 1))),
            listOf(saved(10, LocalDate.of(2026, 11, 1), date = LocalDate.of(2026, 11, 3))),
            LocalDate.of(2027, 1, 31),
        )
        assertEquals(listOf(LocalDate.of(2027, 1, 1)), projected.map { it.date })
    }

    // Form

    private val transactions = FakeTransactionRepository()
    private val recurring = FakeRecurringRepository()

    private fun vm(vararg args: Pair<String, Long>) = TransactionEditViewModel(
        SavedStateHandle(mapOf(*args)), transactions, recurring, NoCategories, FakeSettings(), fixedClock(today),
    )

    @Test fun newConfirmedRepeatingSavesSeriesAndFirstOccurrence() = runTest {
        val vm = vm()
        vm.setAmount("500")
        vm.setRepeat(RepeatRule(RepeatUnit.MONTH))
        vm.save { }
        val series = recurring.items.value.single()
        assertEquals(today, series.start)
        val first = transactions.items.value.single()
        assertEquals(series.id, first.recurringId)
        assertEquals(today, first.occurrence)
        assertTrue(first.confirmed)
    }

    @Test fun newUnconfirmedRepeatingSavesSeriesOnly() = runTest {
        val vm = vm()
        vm.setAmount("500")
        vm.setConfirmed(false)
        vm.setRepeat(RepeatRule(RepeatUnit.WEEK))
        vm.save { }
        assertEquals(1, recurring.items.value.size)
        assertTrue(transactions.items.value.isEmpty())
    }

    @Test fun choosingBalanceDropsRepeat() = runTest {
        val vm = vm()
        vm.setRepeat(RepeatRule(RepeatUnit.MONTH))
        vm.setType(TransactionType.BALANCE)
        assertEquals(null, vm.form.value.repeat)
    }

    @Test fun savingOneOccurrenceStoresALinkedTransaction() = runTest {
        recurring.save(monthly.copy(id = 0))
        val dec1 = LocalDate.of(2026, 12, 1)
        val vm = vm("rid" to 1L, "occ" to dec1.toEpochDay())
        assertTrue(vm.mode is EditMode.OneOccurrence)
        assertFalse(vm.canEditRepeat)
        assertFalse(vm.form.value.confirmed)
        assertEquals(dec1, vm.form.value.date)
        vm.setConfirmed(true)
        vm.setDate(LocalDate.of(2026, 12, 2))
        vm.save { }
        val t = transactions.items.value.single()
        assertEquals(Occurrence(1, dec1), Occurrence(t.recurringId!!, t.occurrence!!))
        assertEquals(LocalDate.of(2026, 12, 2), t.date)
        assertEquals(monthly.rule, recurring.items.value.single().rule) // series untouched
    }

    @Test fun deletingOneOccurrenceSkipsIt() = runTest {
        recurring.save(monthly.copy(id = 0))
        val dec1 = LocalDate.of(2026, 12, 1)
        vm("rid" to 1L, "occ" to dec1.toEpochDay()).delete { }
        assertEquals(setOf(Occurrence(1, dec1)), recurring.skips.value)
    }

    @Test fun deletingASavedOccurrenceSkipsItSoItDoesNotReappear() = runTest {
        recurring.save(monthly.copy(id = 0))
        transactions.save(saved(0, LocalDate.of(2026, 11, 1)))
        val vm = vm("id" to 1L)
        assertEquals(1L, vm.form.value.seriesId)
        vm.delete { }
        assertTrue(transactions.items.value.isEmpty())
        assertEquals(setOf(Occurrence(1, LocalDate.of(2026, 11, 1))), recurring.skips.value)
    }

    @Test fun editingSeriesUpdatesRuleAndAmount() = runTest {
        recurring.save(monthly.copy(id = 0))
        val vm = vm("rid" to 1L)
        assertTrue(vm.canEditRepeat)
        vm.setRepeat(null) // a series must keep a rule
        vm.setAmount("525")
        vm.setRepeat(RepeatRule(RepeatUnit.MONTH, interval = 2))
        vm.save { }
        val s = recurring.items.value.single()
        assertEquals(52500L, s.amountMinor)
        assertEquals(2, s.rule.interval)
        assertTrue(transactions.items.value.isEmpty())
    }

    // Calendar

    @Test fun confirmingAProjectedOccurrenceSavesItLinkedAndConfirmed() = runTest {
        recurring.save(monthly.copy(id = 0))
        val vm = CalendarViewModel(transactions, recurring, fixedClock(today))
        CoroutineScope(Dispatchers.Main).launch { vm.ledger.collect { } }
        val dec1 = LocalDate.of(2026, 12, 1)
        vm.confirm(vm.ledger.value!!.transactionsOn(dec1).single())
        val saved = transactions.items.value.single()
        assertTrue(saved.confirmed)
        assertEquals(Occurrence(1, dec1), Occurrence(saved.recurringId!!, saved.occurrence!!))
        // Now a saved transaction, no longer projected.
        assertFalse(vm.ledger.value!!.transactionsOn(dec1).single().isProjected)
    }

    @Test fun confirmingTheSameProjectedOccurrenceTwiceSavesItOnce() = runTest {
        recurring.save(monthly.copy(id = 0))
        val vm = CalendarViewModel(transactions, recurring, fixedClock(today))
        CoroutineScope(Dispatchers.Main).launch { vm.ledger.collect { } }
        // A double tap: both taps come from the card drawn before the first save landed.
        val projected = vm.ledger.value!!.transactionsOn(LocalDate.of(2026, 12, 1)).single()
        vm.confirm(projected)
        vm.confirm(projected)
        assertEquals(1, transactions.items.value.size)
    }

    @Test fun calendarProjectsFurtherWhenSwipingAhead() = runTest {
        recurring.save(monthly.copy(id = 0))
        val vm = CalendarViewModel(transactions, recurring, fixedClock(today))
        CoroutineScope(Dispatchers.Main).launch { vm.ledger.collect { } }
        val june = LocalDate.of(2027, 6, 1)
        assertTrue(vm.ledger.value!!.transactionsOn(june).isEmpty())
        vm.showMonth(YearMonth.of(2027, 6))
        assertEquals(1, vm.ledger.value!!.transactionsOn(june).size)
        // Eight unpaid expected payments of 500 by then (Nov to Jun).
        assertEquals(-400000L, vm.ledger.value!!.balanceAt(june))
    }
}
