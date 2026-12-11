package dev.matt.purrsonalfinance.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.RecurringRepository
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionRepository
import dev.matt.purrsonalfinance.domain.Ledger
import dev.matt.purrsonalfinance.domain.ledgerFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.util.Currency
import javax.inject.Inject

/** The 42 days (six weeks, Monday first) shown for [month], including days of the months either side. */
fun monthGrid(month: YearMonth): List<LocalDate> {
    val start = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return List(42) { start.plusDays(it.toLong()) }
}

/**
 * Which days show a balance in their cell: today, the last day of a month, and days with a
 * balance entry (see docs/decisions.md); never before the first transaction.
 */
fun showsBalance(date: LocalDate, today: LocalDate, ledger: Ledger): Boolean =
    ledger.hasHistory(date) && (
        date == today ||
            date == YearMonth.from(date).atEndOfMonth() ||
            ledger.summary(date)?.hasBalanceEntry == true
        )

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val transactions: TransactionRepository,
    recurring: RecurringRepository,
    private val clock: Clock,
) : ViewModel() {

    private val _today = MutableStateFlow(LocalDate.now(clock))

    /** Refreshed by [refreshToday] when the screen resumes, so an app left open overnight moves on. */
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    /** The month the pager's pages count from; fixed for the life of the screen. */
    val anchorMonth: YearMonth = YearMonth.from(_today.value)

    /**
     * Recurring occurrences are projected up to here: past the grid of the furthest month shown,
     * plus a margin so the neighbouring page is complete while swiping. Only grows.
     */
    private val horizon = MutableStateFlow(horizonFor(anchorMonth))

    /** Saved transactions plus projected occurrences. Null while the first load is in progress. */
    val ledger: StateFlow<Ledger?> = ledgerFlow(transactions, recurring, horizon)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun horizonFor(month: YearMonth): LocalDate = monthGrid(month.plusMonths(1)).last()

    private val _selected = MutableStateFlow(_today.value)
    val selected: StateFlow<LocalDate> = _selected.asStateFlow()

    /**
     * Rereads the date. A selection left on the old today follows it, unless that would move it
     * out of the month on screen.
     */
    fun refreshToday() {
        val old = _today.value
        val now = LocalDate.now(clock)
        if (now == old) return
        _today.value = now
        if (_selected.value == old && YearMonth.from(now) == YearMonth.from(old)) _selected.value = now
    }

    fun select(date: LocalDate) {
        _selected.value = date
    }

    /** Keys of projected occurrences already confirmed here; a saved occurrence is never projected again. */
    private val confirmedOccurrences = mutableSetOf<String>()

    /**
     * Marks [t] as having happened. A projected occurrence is saved as a confirmed transaction
     * linked to its series date, once only: a double tap can arrive before the card is redrawn.
     * A saved one just gets the flag (repeating that is harmless).
     */
    fun confirm(t: Transaction) {
        if (t.isProjected && !confirmedOccurrences.add(t.key)) return
        viewModelScope.launch { transactions.save(t.copy(confirmed = true)) }
    }

    /** After swiping to [month]: keep the selection if it is in that month, else pick today or the 1st. */
    fun showMonth(month: YearMonth) {
        horizonFor(month).let { if (it > horizon.value) horizon.value = it }
        if (YearMonth.from(_selected.value) == month) return
        val today = _today.value
        _selected.value = if (YearMonth.from(today) == month) today else month.atDay(1)
    }
}
