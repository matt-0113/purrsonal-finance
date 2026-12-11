package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.transactionsCsv
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Currency

class CsvTest {
    private val gbp = Currency.getInstance("GBP")

    @Test fun writesSignedAmountsOldestFirstAndEscapes() {
        val csv = transactionsCsv(
            listOf(
                Transaction(2, TransactionType.EXPENSE, 1250, Category(1, "Food, drink"), LocalDate.of(2026, 12, 3), "Say \"hi\""),
                Transaction(1, TransactionType.INCOME, 50000, null, LocalDate.of(2026, 12, 1), "=SUM(A1)", confirmed = false, recurringId = 4),
                Transaction(3, TransactionType.BALANCE, -2000, null, LocalDate.of(2026, 12, 3), ""),
            ),
            gbp,
        )
        val lines = csv.split("\r\n")
        assertEquals("Date,Type,Amount,Currency,Category,Label,Confirmed,In reports,Repeats", lines[0])
        assertEquals("2026-12-01,income,500.00,GBP,,'=SUM(A1),no,yes,yes", lines[1])
        assertEquals("2026-12-03,expense,-12.50,GBP,\"Food, drink\",\"Say \"\"hi\"\"\",yes,yes,no", lines[2])
        assertEquals("2026-12-03,balance,-20.00,GBP,,,yes,yes,no", lines[3])
        assertEquals("", lines[4])
    }
}
