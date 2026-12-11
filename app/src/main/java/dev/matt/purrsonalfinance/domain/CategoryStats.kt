package dev.matt.purrsonalfinance.domain

import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth

/** Which transactions the stats count, by the confirmed flag. */
enum class ConfirmFilter { CONFIRMED, UNCONFIRMED, ALL }

/** Transactions in one category with the same label; [label] is blank when they have none. */
data class LabelGroup(val label: String, val count: Int, val totalMinor: Long)

/**
 * One category's figures for a month. [pastAverageMinor] is the average per month over every
 * earlier month that has any transaction of the same type passing the filter; months where this
 * category had none count as zero (requirements question 3).
 */
data class CategoryStat(
    val category: Category?,
    val thisMonthMinor: Long,
    val count: Int,
    val pastAverageMinor: Long,
    val groups: List<LabelGroup>,
) {
    /** Past average minus this month: positive is "Saved" for expenses. */
    val differenceMinor: Long get() = pastAverageMinor - thisMonthMinor
}

/**
 * Per-category stats of [type] for [month], from transactions that show in reports and pass
 * [filter]. Categories appear if they have activity this month or a past average above zero,
 * largest this-month amount first. Balance entries never count.
 */
fun categoryStats(
    transactions: List<Transaction>,
    type: TransactionType,
    month: YearMonth,
    filter: ConfirmFilter,
): List<CategoryStat> {
    val counted = transactions.filter {
        it.type == type && it.showInReports && when (filter) {
            ConfirmFilter.CONFIRMED -> it.confirmed
            ConfirmFilter.UNCONFIRMED -> !it.confirmed
            ConfirmFilter.ALL -> true
        }
    }
    val current = counted.filter { YearMonth.from(it.date) == month }
    val earlier = counted.filter { YearMonth.from(it.date) < month }
    val earlierMonths = earlier.map { YearMonth.from(it.date) }.distinct().size

    val categories = (current + earlier).map { it.category?.id }.distinct()
    val byId = (current + earlier).associate { it.category?.id to it.category }

    return categories.map { id ->
        val mine = current.filter { it.category?.id == id }
        val pastTotal = earlier.filter { it.category?.id == id }.sumOf { it.amountMinor }
        CategoryStat(
            category = byId[id],
            thisMonthMinor = mine.sumOf { it.amountMinor },
            count = mine.size,
            pastAverageMinor = if (earlierMonths == 0) 0 else divideRounded(pastTotal, earlierMonths),
            groups = mine.groupBy { it.note.trim() }
                .map { (label, items) -> LabelGroup(label, items.size, items.sumOf { it.amountMinor }) }
                .sortedByDescending { it.totalMinor },
        )
    }
        .filter { it.thisMonthMinor > 0 || it.pastAverageMinor > 0 }
        .sortedWith(compareByDescending<CategoryStat> { it.thisMonthMinor }.thenByDescending { it.pastAverageMinor })
}

private fun divideRounded(total: Long, by: Int): Long =
    BigDecimal(total).divide(BigDecimal(by), 0, RoundingMode.HALF_UP).toLong()
