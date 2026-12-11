package dev.matt.purrsonalfinance.domain

import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import java.time.LocalDate

/** Spending in one category; [category] null means uncategorised. */
data class CategorySpend(val category: Category?, val amountMinor: Long)

/**
 * Real spending per category, largest first: confirmed expenses that show in reports
 * (requirements questions 1 and 9). Projected occurrences are unconfirmed, so never count.
 */
fun spendingByCategory(transactions: List<Transaction>): List<CategorySpend> =
    transactions
        .filter { it.type == TransactionType.EXPENSE && it.confirmed && it.showInReports }
        .groupBy { it.category?.id }
        .map { (_, items) -> CategorySpend(items.first().category, items.sumOf { it.amountMinor }) }
        .sortedByDescending { it.amountMinor }

/**
 * The balance at the end of each day from [from] to [to], and the income and spending expected in
 * that range: every income and expense dated in it, confirmed or not, in reports or not, since the
 * forecast covers all money movement (requirements question 9).
 */
data class CashFlow(
    val from: LocalDate,
    val to: LocalDate,
    val balances: List<Long>,
    val expectedIncome: Long,
    val expectedSpend: Long,
)

fun cashFlow(ledger: Ledger, from: LocalDate, to: LocalDate): CashFlow {
    val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.toList()
    val inRange = ledger.transactionsBetween(from, to)
    return CashFlow(
        from = from,
        to = to,
        balances = days.map(ledger::balanceAt),
        expectedIncome = inRange.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor },
        expectedSpend = inRange.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor },
    )
}
