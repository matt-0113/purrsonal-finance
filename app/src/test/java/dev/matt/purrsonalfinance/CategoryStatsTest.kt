package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.data.TransactionType.EXPENSE
import dev.matt.purrsonalfinance.data.TransactionType.INCOME
import dev.matt.purrsonalfinance.domain.ConfirmFilter
import dev.matt.purrsonalfinance.domain.LabelGroup
import dev.matt.purrsonalfinance.domain.categoryStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CategoryStatsTest {
    private val food = Category(1, "Food")
    private val rent = Category(2, "Rent")
    private val dec = YearMonth.of(2026, 12)
    private var nextId = 1L

    private fun t(
        amount: Long, date: LocalDate, category: Category?, label: String = "",
        type: TransactionType = EXPENSE, confirmed: Boolean = true, inReports: Boolean = true,
    ) = Transaction(nextId++, type, amount, category, date, label, confirmed, inReports)

    private val data = listOf(
        // Two earlier months with data: October and November.
        t(300, LocalDate.of(2026, 10, 5), food),
        t(100, LocalDate.of(2026, 11, 5), food),
        t(900, LocalDate.of(2026, 11, 1), rent),
        // December.
        t(50, LocalDate.of(2026, 12, 2), food, "Bakery"),
        t(70, LocalDate.of(2026, 12, 3), food, "Market"),
        t(30, LocalDate.of(2026, 12, 9), food, "Bakery"),
        t(1000, LocalDate.of(2026, 12, 1), rent, "Flat"),
        // Ignored for confirmed expense stats.
        t(5000, LocalDate.of(2026, 12, 4), food, confirmed = false),
        t(5000, LocalDate.of(2026, 12, 4), food, inReports = false),
        t(5000, LocalDate.of(2026, 12, 4), food, type = INCOME),
    )

    @Test fun thisMonthPastAverageAndDifference() {
        val stats = categoryStats(data, EXPENSE, dec, ConfirmFilter.CONFIRMED)
        assertEquals(listOf(rent, food), stats.map { it.category })
        val r = stats[0]
        assertEquals(1000L, r.thisMonthMinor)
        assertEquals(450L, r.pastAverageMinor) // 900 over two months; October counts as zero
        assertEquals(-550L, r.differenceMinor) // exceeded
        val f = stats[1]
        assertEquals(150L, f.thisMonthMinor)
        assertEquals(3, f.count)
        assertEquals(200L, f.pastAverageMinor)
        assertEquals(50L, f.differenceMinor) // saved
    }

    @Test fun groupsByLabelLargestFirst() {
        val f = categoryStats(data, EXPENSE, dec, ConfirmFilter.CONFIRMED).first { it.category == food }
        assertEquals(listOf(LabelGroup("Bakery", 2, 80), LabelGroup("Market", 1, 70)), f.groups)
    }

    @Test fun filtersByConfirmedState() {
        val unconfirmed = categoryStats(data, EXPENSE, dec, ConfirmFilter.UNCONFIRMED)
        assertEquals(listOf(5000L), unconfirmed.map { it.thisMonthMinor })
        val all = categoryStats(data, EXPENSE, dec, ConfirmFilter.ALL).first { it.category == food }
        assertEquals(5150L, all.thisMonthMinor)
    }

    @Test fun categoryWithOnlyPastSpendingShowsAsFullySaved() {
        val stats = categoryStats(data, EXPENSE, YearMonth.of(2027, 1), ConfirmFilter.CONFIRMED)
        val r = stats.first { it.category == rent }
        assertEquals(0L, r.thisMonthMinor)
        assertEquals(633L, r.pastAverageMinor) // (900 + 1000) / 3, rounded
        assertTrue(r.groups.isEmpty())
    }

    @Test fun noEarlierMonthsMeansZeroAverage() {
        val stats = categoryStats(data, EXPENSE, YearMonth.of(2026, 10), ConfirmFilter.CONFIRMED)
        assertEquals(0L, stats.single().pastAverageMinor)
    }
}
