package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.domain.RepeatRule
import dev.matt.purrsonalfinance.domain.RepeatUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.LocalDate

class RepeatRuleTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test fun everyThreeDays() {
        val rule = RepeatRule(RepeatUnit.DAY, interval = 3)
        assertEquals(
            listOf(d(2026, 1, 1), d(2026, 1, 4), d(2026, 1, 7), d(2026, 1, 10)),
            rule.occurrences(d(2026, 1, 1), d(2026, 1, 1), d(2026, 1, 10)),
        )
        // Starting the window mid-series lands on the series' own dates.
        assertEquals(listOf(d(2026, 1, 7), d(2026, 1, 10)), rule.occurrences(d(2026, 1, 1), d(2026, 1, 5), d(2026, 1, 10)))
    }

    @Test fun weeklyDefaultsToStartWeekday() {
        val start = d(2026, 12, 11) // Friday
        val dates = RepeatRule(RepeatUnit.WEEK).occurrences(start, start, d(2026, 12, 31))
        assertEquals(listOf(d(2026, 12, 11), d(2026, 12, 18), d(2026, 12, 25)), dates)
    }

    @Test fun everyTwoWeeksOnChosenDaysSkipsDaysBeforeStart() {
        val start = d(2026, 12, 9) // Wednesday; Monday 7th is before the start
        val rule = RepeatRule(RepeatUnit.WEEK, interval = 2, weekdays = setOf(MONDAY, THURSDAY))
        assertEquals(
            listOf(d(2026, 12, 10), d(2026, 12, 21), d(2026, 12, 24), d(2027, 1, 4)),
            rule.occurrences(start, start, d(2027, 1, 5)),
        )
        assertEquals(listOf(d(2026, 12, 24), d(2027, 1, 4)), rule.occurrences(start, d(2026, 12, 22), d(2027, 1, 5)))
    }

    @Test fun monthlyOnThe31stUsesMonthEndAndRecovers() {
        val start = d(2026, 1, 31)
        assertEquals(
            listOf(d(2026, 1, 31), d(2026, 2, 28), d(2026, 3, 31), d(2026, 4, 30)),
            RepeatRule(RepeatUnit.MONTH).occurrences(start, start, d(2026, 4, 30)),
        )
    }

    @Test fun everyThreeMonthsFromLaterWindow() {
        val start = d(2026, 1, 15)
        assertEquals(
            listOf(d(2026, 10, 15), d(2027, 1, 15)),
            RepeatRule(RepeatUnit.MONTH, interval = 3).occurrences(start, d(2026, 8, 1), d(2027, 2, 1)),
        )
    }

    @Test fun endDateIsInclusiveAndWindowsBeforeStartAreEmpty() {
        val rule = RepeatRule(RepeatUnit.WEEK, weekdays = setOf(FRIDAY), end = d(2026, 12, 18))
        assertEquals(listOf(d(2026, 12, 11), d(2026, 12, 18)), rule.occurrences(d(2026, 12, 11), d(2026, 1, 1), d(2027, 1, 1)))
        assertTrue(rule.occurrences(d(2026, 12, 11), d(2026, 1, 1), d(2026, 12, 10)).isEmpty())
    }
}
