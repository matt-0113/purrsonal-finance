package dev.matt.purrsonalfinance

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.matt.purrsonalfinance.data.AppDatabase
import dev.matt.purrsonalfinance.data.BackupCodec
import dev.matt.purrsonalfinance.data.BackupSnapshot
import dev.matt.purrsonalfinance.data.CategoryEntity
import dev.matt.purrsonalfinance.data.NotABackupException
import dev.matt.purrsonalfinance.data.RecurringEntity
import dev.matt.purrsonalfinance.data.RecurringSkipEntity
import dev.matt.purrsonalfinance.data.TransactionEntity
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.RepeatUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a device (org.json is part of Android). Invented data only. */
@RunWith(AndroidJUnit4::class)
class BackupTest {
    private lateinit var source: AppDatabase
    private lateinit var target: AppDatabase

    private fun db() = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java)
        .allowMainThreadQueries().build()

    @Before fun open() {
        source = db()
        target = db()
    }

    @After fun close() {
        source.close()
        target.close()
    }

    private fun snapshot(db: AppDatabase) = runBlocking {
        val d = db.backupDao()
        BackupSnapshot(d.categories(), d.recurring(), d.skips(), d.transactions(), null)
    }

    @Test fun roundTripRestoresEveryRowWithIds() = runBlocking {
        val d = source.backupDao()
        d.insertCategories(listOf(CategoryEntity(5, "Food, \"fresh\"", -1, "cart", 2)))
        d.insertRecurring(listOf(RecurringEntity(7, TransactionType.INCOME, 150000, null, "Invented pay", true, 20000, RepeatUnit.WEEK, 2, 0b10001, null)))
        d.insertSkips(listOf(RecurringSkipEntity(7, 20014)))
        d.insertTransactions(
            listOf(
                TransactionEntity(11, TransactionType.EXPENSE, 1250, 5, 20001, "Café ☕", confirmed = false, showInReports = false),
                TransactionEntity(12, TransactionType.INCOME, 150000, null, 20000, "Invented pay", recurringId = 7, occurrenceEpochDay = 20000),
                TransactionEntity(13, TransactionType.BALANCE, -500, null, 19999, ""),
            ),
        )
        val json = BackupCodec.encode(snapshot(source).copy(currencyCode = "EUR"))

        // The target already has data, which must be replaced, not merged.
        target.backupDao().insertTransactions(listOf(TransactionEntity(99, TransactionType.EXPENSE, 1, null, 1, "old")))
        val decoded = BackupCodec.decode(json)
        assertEquals("EUR", decoded.currencyCode)
        target.backupDao().replaceAll(decoded)
        assertEquals(snapshot(source), snapshot(target))
    }

    @Test fun rejectsOtherFilesWithoutTouchingData() = runBlocking {
        target.backupDao().insertTransactions(listOf(TransactionEntity(1, TransactionType.EXPENSE, 1, null, 1, "keep")))
        for (bad in listOf("not json", "{\"app\":\"other\"}", "{\"app\":\"purrsonal-finance\",\"format\":99}", "{\"app\":\"purrsonal-finance\",\"format\":1}")) {
            try {
                BackupCodec.decode(bad)
                fail("Accepted: $bad")
            } catch (e: NotABackupException) {
                // expected
            }
        }
        assertEquals(1, target.backupDao().transactions().size)
    }

    @Test fun rejectsAWellFormedFileWithValuesTheAppCannotUse() {
        // A series repeating every 0 months would crash the calendar on every launch.
        val broken = BackupSnapshot(
            categories = emptyList(),
            recurring = listOf(RecurringEntity(7, TransactionType.INCOME, 150000, null, "Invented pay", true, 20000, RepeatUnit.MONTH, 0, 0, null)),
            skips = emptyList(),
            transactions = emptyList(),
            currencyCode = null,
        )
        try {
            BackupCodec.decode(BackupCodec.encode(broken))
            fail("Accepted a series with interval 0")
        } catch (e: NotABackupException) {
            // expected
        }
    }
}
