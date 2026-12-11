package dev.matt.purrsonalfinance.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Stored by name; never rename the constants. */
enum class RepeatUnit { DAY, WEEK, MONTH }

/**
 * "Every [interval] [unit]", optionally on chosen [weekdays] (weekly only), until [end] (inclusive)
 * or forever. Agreed in docs/requirements.md, open question 4.
 *
 * - Weekly with no weekdays chosen repeats on the start date's weekday.
 * - Monthly keeps the start date's day of month; in shorter months it falls on the last day
 *   (a series starting on the 31st gives 28 Feb, then 31 Mar).
 */
data class RepeatRule(
    val unit: RepeatUnit,
    val interval: Int = 1,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val end: LocalDate? = null,
) {
    init {
        require(interval >= 1) { "interval must be at least 1" }
    }

    companion object {
        /** Largest "every N" the repeat dialog offers. */
        const val MAX_INTERVAL = 999
    }

    /** Occurrence dates of a series starting on [start], from [from] to [to] inclusive, in order. */
    fun occurrences(start: LocalDate, from: LocalDate, to: LocalDate): List<LocalDate> {
        val last = if (end != null && end < to) end else to
        if (last < start || last < from) return emptyList()
        val result = ArrayList<LocalDate>()
        when (unit) {
            RepeatUnit.DAY -> {
                // Jump straight to the first occurrence on or after [from].
                val skip = if (from > start) ceilDiv(ChronoUnit.DAYS.between(start, from), interval.toLong()) else 0
                var date = start.plusDays(skip * interval)
                while (date <= last) {
                    result += date
                    date = date.plusDays(interval.toLong())
                }
            }
            RepeatUnit.WEEK -> {
                val days = weekdays.ifEmpty { setOf(start.dayOfWeek) }.sorted()
                val firstMonday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val skipWeeks = if (from > start) {
                    ChronoUnit.WEEKS.between(firstMonday, from) / interval
                } else {
                    0
                }
                var monday = firstMonday.plusWeeks(skipWeeks * interval)
                while (monday <= last) {
                    for (day in days) {
                        val date = monday.plusDays((day.value - 1).toLong())
                        if (date >= start && date >= from && date <= last) result += date
                    }
                    monday = monday.plusWeeks(interval.toLong())
                }
            }
            RepeatUnit.MONTH -> {
                // Always count from [start] so a short month does not pull later dates earlier.
                var k = if (from > start) ChronoUnit.MONTHS.between(start, from) / interval else 0
                while (true) {
                    val date = start.plusMonths(k * interval)
                    if (date > last) break
                    if (date >= from) result += date
                    k++
                }
            }
        }
        return result
    }

    private fun ceilDiv(a: Long, b: Long) = (a + b - 1) / b
}
