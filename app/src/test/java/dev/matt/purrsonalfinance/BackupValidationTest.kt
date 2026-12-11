package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.BackupSnapshot
import dev.matt.purrsonalfinance.data.CategoryEntity
import dev.matt.purrsonalfinance.data.NotABackupException
import dev.matt.purrsonalfinance.data.RecurringEntity
import dev.matt.purrsonalfinance.data.RecurringSkipEntity
import dev.matt.purrsonalfinance.data.TransactionEntity
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.data.checkValues
import dev.matt.purrsonalfinance.data.readTextUpTo
import dev.matt.purrsonalfinance.domain.RepeatUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.LocalDate

/** Values a restore must refuse before replacing anything; invented data. */
class BackupValidationTest {
    private val day = LocalDate.of(2026, 12, 1).toEpochDay()
    private val food = CategoryEntity(1, "Food", -1, "cart", 0)
    private val pay = RecurringEntity(2, TransactionType.INCOME, 150000, 1, "Invented pay", true, day, RepeatUnit.MONTH, 1, 0, null)
    private val lunch = TransactionEntity(3, TransactionType.EXPENSE, 1250, 1, day, "Invented lunch", recurringId = 2, occurrenceEpochDay = day)
    private val balance = TransactionEntity(4, TransactionType.BALANCE, -500, null, day, "")
    private val valid = BackupSnapshot(listOf(food), listOf(pay), listOf(RecurringSkipEntity(2, day)), listOf(lunch, balance), "GBP")

    private fun assertRejected(snapshot: BackupSnapshot) {
        try {
            snapshot.checkValues()
            fail("Accepted: $snapshot")
        } catch (e: NotABackupException) {
            // expected
        }
    }

    @Test fun acceptsAValidSnapshot() = valid.checkValues()

    @Test fun rejectsSeriesTheAppCannotProject() {
        assertRejected(valid.copy(recurring = listOf(pay.copy(interval = 0))))
        assertRejected(valid.copy(recurring = listOf(pay.copy(interval = 1000))))
        assertRejected(valid.copy(recurring = listOf(pay.copy(weekdays = 128))))
        assertRejected(valid.copy(recurring = listOf(pay.copy(type = TransactionType.BALANCE))))
        assertRejected(valid.copy(recurring = listOf(pay.copy(amountMinor = 0))))
        assertRejected(valid.copy(recurring = listOf(pay.copy(endEpochDay = Long.MAX_VALUE))))
    }

    @Test fun rejectsImpossibleTransactions() {
        assertRejected(valid.copy(transactions = listOf(lunch.copy(amountMinor = -1))))
        assertRejected(valid.copy(transactions = listOf(balance.copy(categoryId = 1))))
        assertRejected(valid.copy(transactions = listOf(lunch.copy(epochDay = LocalDate.of(1899, 12, 31).toEpochDay()))))
        assertRejected(valid.copy(transactions = listOf(lunch.copy(occurrenceEpochDay = Long.MIN_VALUE))))
    }

    @Test fun rejectsLinksToRowsThatAreNotThere() {
        assertRejected(valid.copy(transactions = listOf(lunch.copy(categoryId = 9))))
        assertRejected(valid.copy(transactions = listOf(lunch.copy(recurringId = 9))))
        assertRejected(valid.copy(recurring = listOf(pay.copy(categoryId = 9))))
        assertRejected(valid.copy(skips = listOf(RecurringSkipEntity(9, day))))
    }

    @Test fun rejectsDuplicateIdsAndNames() {
        assertRejected(valid.copy(categories = listOf(food, food.copy(name = "Travel"))))
        assertRejected(valid.copy(categories = listOf(food, food.copy(id = 5))))
        assertRejected(valid.copy(categories = listOf(food.copy(name = " "))))
        assertRejected(valid.copy(transactions = listOf(lunch, balance.copy(id = 3))))
    }

    @Test fun readsUpToTheLimitAndRefusesMore() {
        assertEquals("abc", ByteArrayInputStream("abc".toByteArray()).readTextUpTo(3))
        try {
            ByteArrayInputStream("abcd".toByteArray()).readTextUpTo(3)
            fail("Read past the limit")
        } catch (e: NotABackupException) {
            // expected
        }
    }
}
