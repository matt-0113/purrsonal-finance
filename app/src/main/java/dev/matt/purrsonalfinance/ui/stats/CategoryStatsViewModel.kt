package dev.matt.purrsonalfinance.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.RecurringRepository
import dev.matt.purrsonalfinance.data.TransactionRepository
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.CategoryStat
import dev.matt.purrsonalfinance.domain.ConfirmFilter
import dev.matt.purrsonalfinance.domain.categoryStats
import dev.matt.purrsonalfinance.domain.ledgerFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.YearMonth
import java.util.Currency
import javax.inject.Inject

data class CategoryStatsState(
    val type: TransactionType,
    val month: YearMonth,
    val filter: ConfirmFilter,
    /** Tabs: from the earliest month with data (or a year back) to a year ahead. */
    val months: List<YearMonth>,
    val stats: List<CategoryStat>,
) {
    val totalMinor: Long get() = stats.sumOf { it.thisMonthMinor }
}

@HiltViewModel
class CategoryStatsViewModel @Inject constructor(
    transactions: TransactionRepository,
    recurring: RecurringRepository,
    clock: Clock,
) : ViewModel() {
    private val thisMonth = YearMonth.now(clock)
    private val lastMonth = thisMonth.plusMonths(MONTHS_AHEAD)

    private val type = MutableStateFlow(TransactionType.EXPENSE)
    private val month = MutableStateFlow(thisMonth)

    /** Defaults to confirmed, as in the reference. */
    private val filter = MutableStateFlow(ConfirmFilter.CONFIRMED)

    /** Null while the first load is in progress. */
    val state: StateFlow<CategoryStatsState?> = combine(
        ledgerFlow(transactions, recurring, flowOf(lastMonth.atEndOfMonth())),
        type,
        month,
        filter,
    ) { ledger, t, m, f ->
        val all = ledger.transactionsBetween(java.time.LocalDate.MIN, lastMonth.atEndOfMonth())
        val first = all.minOfOrNull { YearMonth.from(it.date) }?.coerceAtMost(thisMonth.minusMonths(MONTHS_BACK))
            ?: thisMonth.minusMonths(MONTHS_BACK)
        CategoryStatsState(
            type = t,
            month = m,
            filter = f,
            months = generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= lastMonth }.toList(),
            stats = categoryStats(all, t, m, f),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setType(value: TransactionType) {
        type.value = value
    }

    fun setMonth(value: YearMonth) {
        month.value = value
    }

    fun setFilter(value: ConfirmFilter) {
        filter.value = value
    }

    private companion object {
        const val MONTHS_AHEAD = 12L
        const val MONTHS_BACK = 12L
    }
}
