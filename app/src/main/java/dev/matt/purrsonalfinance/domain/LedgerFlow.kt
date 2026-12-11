package dev.matt.purrsonalfinance.domain

import dev.matt.purrsonalfinance.data.RecurringRepository
import dev.matt.purrsonalfinance.data.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/** Saved transactions plus recurring occurrences projected up to [until], as a [Ledger]. */
fun ledgerFlow(
    transactions: TransactionRepository,
    recurring: RecurringRepository,
    until: Flow<LocalDate>,
): Flow<Ledger> = combine(
    transactions.observeTransactions(),
    recurring.observeRecurring(),
    recurring.observeSkips(),
    until,
) { saved, series, skips, horizon ->
    Ledger(saved + projectOccurrences(series, skips, saved, horizon))
}
