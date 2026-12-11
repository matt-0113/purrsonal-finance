package dev.matt.purrsonalfinance.domain

import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import java.util.Currency

/**
 * Saved transactions as CSV (RFC 4180, comma separated, CRLF line ends), oldest first.
 * Amount is signed: expenses negative, income positive, a balance entry as the balance itself.
 * Text that a spreadsheet would run as a formula is prefixed with an apostrophe.
 */
fun transactionsCsv(transactions: List<Transaction>, currency: Currency): String {
    val header = listOf("Date", "Type", "Amount", "Currency", "Category", "Label", "Confirmed", "In reports", "Repeats")
    val rows = transactions.sortedWith(compareBy({ it.date }, { it.id })).map { t ->
        val signed = if (t.type == TransactionType.EXPENSE) -t.amountMinor else t.amountMinor
        listOf(
            t.date.toString(),
            t.type.name.lowercase(),
            Money.toInputText(signed, currency),
            currency.currencyCode,
            safeText(t.category?.name.orEmpty()),
            safeText(t.note),
            yesNo(t.confirmed),
            yesNo(t.showInReports),
            yesNo(t.recurringId != null),
        )
    }
    return (listOf(header) + rows).joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(",") { field(it) } }
}

private fun yesNo(b: Boolean) = if (b) "yes" else "no"

/** Stops spreadsheets running a label as a formula. */
private fun safeText(s: String): String = if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'$s" else s

private fun field(s: String): String =
    if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
