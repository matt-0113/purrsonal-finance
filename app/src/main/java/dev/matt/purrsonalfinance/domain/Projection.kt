package dev.matt.purrsonalfinance.domain

import dev.matt.purrsonalfinance.data.Occurrence
import dev.matt.purrsonalfinance.data.Recurring
import dev.matt.purrsonalfinance.data.Transaction

/**
 * Occurrences of [series] up to [until] that are neither saved (a transaction in [saved] links to
 * them) nor skipped, as unconfirmed transactions with id 0. Past occurrences are included: they stay
 * expected until confirmed or deleted. See docs/requirements.md, open question 10.
 */
fun projectOccurrences(
    series: List<Recurring>,
    skips: Set<Occurrence>,
    saved: List<Transaction>,
    until: java.time.LocalDate,
): List<Transaction> {
    val taken = saved.mapNotNullTo(HashSet()) { t ->
        val id = t.recurringId ?: return@mapNotNullTo null
        t.occurrence?.let { Occurrence(id, it) }
    }
    return series.flatMap { s ->
        s.rule.occurrences(s.start, s.start, until)
            .filter { date -> Occurrence(s.id, date).let { it !in taken && it !in skips } }
            .map { date ->
                Transaction(
                    id = 0,
                    type = s.type,
                    amountMinor = s.amountMinor,
                    category = s.category,
                    date = date,
                    note = s.note,
                    confirmed = false,
                    showInReports = s.showInReports,
                    recurringId = s.id,
                    occurrence = date,
                )
            }
    }
}
