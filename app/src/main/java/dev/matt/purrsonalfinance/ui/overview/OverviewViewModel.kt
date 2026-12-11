package dev.matt.purrsonalfinance.ui.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.RecurringRepository
import dev.matt.purrsonalfinance.data.TransactionRepository
import dev.matt.purrsonalfinance.domain.CashFlow
import dev.matt.purrsonalfinance.domain.CategorySpend
import dev.matt.purrsonalfinance.domain.cashFlow
import dev.matt.purrsonalfinance.domain.ledgerFlow
import dev.matt.purrsonalfinance.domain.spendingByCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency
import javax.inject.Inject

data class DateRange(val from: LocalDate, val to: LocalDate)

/** [spending] is for the current calendar month; [cashFlow] for the chosen range. */
data class OverviewState(
    val month: YearMonth,
    val spending: List<CategorySpend>,
    val cashFlow: CashFlow,
    val today: LocalDate,
) {
    val totalSpent: Long get() = spending.sumOf { it.amountMinor }
}

@HiltViewModel
class OverviewViewModel @Inject constructor(
    transactions: TransactionRepository,
    recurring: RecurringRepository,
    clock: Clock,
) : ViewModel() {
    private val today = LocalDate.now(clock)
    private val month = YearMonth.from(today)

    /** Defaults to the current month, as in the reference. */
    private val _range = MutableStateFlow(DateRange(month.atDay(1), month.atEndOfMonth()))
    val range: StateFlow<DateRange> = _range.asStateFlow()

    /** Null while the first load is in progress. */
    val state: StateFlow<OverviewState?> = combine(
        // Project far enough for both the month and the chosen range.
        ledgerFlow(transactions, recurring, _range.map { maxOf(it.to, month.atEndOfMonth()) }),
        _range,
    ) { ledger, r ->
        OverviewState(
            month = month,
            spending = spendingByCategory(ledger.transactionsBetween(month.atDay(1), month.atEndOfMonth())),
            cashFlow = cashFlow(ledger, r.from, r.to),
            today = today,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Moves the end too if it would fall before [date]. */
    fun setFrom(date: LocalDate) = _range.update { DateRange(date, maxOf(it.to, date).coerceAtMost(date.plusYears(MAX_YEARS))) }

    /** Moves the start too if it would fall after [date]. */
    fun setTo(date: LocalDate) = _range.update { DateRange(minOf(it.from, date).coerceAtLeast(date.minusYears(MAX_YEARS)), date) }

    private companion object {
        /** Longest range; keeps the chart to a few thousand points. */
        const val MAX_YEARS = 5L
    }
}
