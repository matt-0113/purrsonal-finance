package dev.matt.purrsonalfinance.domain

import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import java.time.LocalDate
import java.util.TreeMap

/** One day's activity. [netMinor] is income minus expenses; balance entries do not count. */
data class DaySummary(
    val netMinor: Long,
    val hasIncomeOrExpense: Boolean,
    val hasBalanceEntry: Boolean,
)

/**
 * Daily totals and the running balance for the single wallet.
 *
 * A balance entry is a start-of-day checkpoint: it sets the balance before that day's income and
 * expenses apply (the last one wins if a day has several). Before the first balance entry the
 * balance starts at zero. Confirmed and unconfirmed transactions both count; the show-in-reports
 * flag does not affect the balance. See docs/requirements.md, open questions 1, 2, 9 and 11.
 */
class Ledger(transactions: List<Transaction>) {
    private val byDate: Map<LocalDate, List<Transaction>> =
        transactions.sortedBy { it.id }.groupBy { it.date }

    private val summaries: Map<LocalDate, DaySummary>

    /** End-of-day balance on each date that has any transaction. */
    private val endBalances = TreeMap<LocalDate, Long>()

    init {
        val result = HashMap<LocalDate, DaySummary>()
        var balance = 0L
        for (date in byDate.keys.sorted()) {
            val day = byDate.getValue(date)
            var net = 0L
            var checkpoint: Long? = null
            for (t in day) {
                when (t.type) {
                    TransactionType.EXPENSE -> net -= t.amountMinor
                    TransactionType.INCOME -> net += t.amountMinor
                    TransactionType.BALANCE -> checkpoint = t.amountMinor
                }
            }
            balance = (checkpoint ?: balance) + net
            endBalances[date] = balance
            result[date] = DaySummary(
                netMinor = net,
                hasIncomeOrExpense = day.any { it.type != TransactionType.BALANCE },
                hasBalanceEntry = checkpoint != null,
            )
        }
        summaries = result
    }

    /** In the order they were entered. */
    fun transactionsOn(date: LocalDate): List<Transaction> = byDate[date].orEmpty()

    /** All transactions dated [from] to [to] inclusive, by date. */
    fun transactionsBetween(from: LocalDate, to: LocalDate): List<Transaction> =
        byDate.keys.filter { it in from..to }.sorted().flatMap { byDate.getValue(it) }

    fun summary(date: LocalDate): DaySummary? = summaries[date]

    /** True if any transaction is on or before [date], so a balance exists to show. */
    fun hasHistory(date: LocalDate): Boolean = endBalances.floorKey(date) != null

    /** Balance at the end of [date], carried forward from the last day with activity. */
    fun balanceAt(date: LocalDate): Long = endBalances.floorEntry(date)?.value ?: 0L
}
