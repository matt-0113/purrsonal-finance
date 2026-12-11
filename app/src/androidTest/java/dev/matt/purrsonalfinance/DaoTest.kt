package dev.matt.purrsonalfinance

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.matt.purrsonalfinance.data.AppDatabase
import dev.matt.purrsonalfinance.data.CategoryEntity
import dev.matt.purrsonalfinance.data.Occurrence
import dev.matt.purrsonalfinance.data.Recurring
import dev.matt.purrsonalfinance.data.RoomRecurringRepository
import dev.matt.purrsonalfinance.data.TransactionEntity
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.RepeatRule
import dev.matt.purrsonalfinance.domain.RepeatUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate

/** Runs on a device against an in-memory database with invented data. */
@RunWith(AndroidJUnit4::class)
class DaoTest {
    private lateinit var db: AppDatabase

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After fun close() = db.close()

    @Test fun categoriesFollowSortOrderAndReorder() = runBlocking {
        val dao = db.categoryDao()
        val a = dao.insert(CategoryEntity(name = "Food", sortOrder = 2))
        val b = dao.insert(CategoryEntity(name = "Travel", sortOrder = 1))
        val c = dao.insert(CategoryEntity(name = "Fun", sortOrder = 3))
        assertEquals(listOf(b, a, c), dao.observeAll().first().map { it.id })
        dao.reorder(listOf(c, b, a))
        assertEquals(listOf(c, b, a), dao.observeAll().first().map { it.id })
    }

    @Test(expected = SQLiteConstraintException::class)
    fun categoryNamesAreUnique(): Unit = runBlocking {
        db.categoryDao().insert(CategoryEntity(name = "Food"))
        db.categoryDao().insert(CategoryEntity(name = "Food"))
    }

    @Test fun transactionsNewestFirstAndCategoryDeleteUncategorises() = runBlocking {
        val cat = db.categoryDao().insert(CategoryEntity(name = "Food"))
        val dao = db.transactionDao()
        val older = dao.insert(TransactionEntity(amountMinor = 100, categoryId = cat, epochDay = 20000))
        val newer = dao.insert(TransactionEntity(amountMinor = 200, categoryId = cat, epochDay = 20001))
        val sameDayLater = dao.insert(TransactionEntity(amountMinor = 300, categoryId = null, epochDay = 20001))
        assertEquals(listOf(sameDayLater, newer, older), dao.observeAll().first().map { it.transaction.id })

        db.categoryDao().deleteById(cat)
        assertNull(dao.getById(older)!!.transaction.categoryId)
    }

    @Test fun seriesRoundTripAndDeleteKeepsSavedOccurrences() = runBlocking {
        val repo = RoomRecurringRepository(db.recurringDao())
        val start = LocalDate.of(2026, 12, 7)
        val rule = RepeatRule(RepeatUnit.WEEK, interval = 2, weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), end = start.plusMonths(3))
        val id = repo.save(Recurring(0, TransactionType.INCOME, 5000, null, "Invented", true, start, rule))
        assertEquals(rule, repo.getRecurring(id)!!.rule)

        val saved = db.transactionDao().insert(
            TransactionEntity(amountMinor = 5000, categoryId = null, epochDay = start.toEpochDay(), recurringId = id, occurrenceEpochDay = start.toEpochDay()),
        )
        repo.skip(Occurrence(id, start.plusDays(4)))
        assertEquals(setOf(Occurrence(id, start.plusDays(4))), repo.observeSkips().first())

        repo.delete(id)
        assertNull(db.transactionDao().getById(saved)!!.transaction.recurringId)
        assertTrue(repo.observeSkips().first().isEmpty())
    }
}
