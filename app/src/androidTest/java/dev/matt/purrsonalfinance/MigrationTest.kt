package dev.matt.purrsonalfinance

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.matt.purrsonalfinance.data.AppDatabase
import dev.matt.purrsonalfinance.data.MIGRATION_1_2
import dev.matt.purrsonalfinance.data.MIGRATION_2_3
import dev.matt.purrsonalfinance.data.MIGRATION_3_4
import dev.matt.purrsonalfinance.data.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a device. Uses a throwaway database file; invented data only. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    private companion object {
        val ALL = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
    }

    @Test
    fun migrate3To4KeepsTypesAndFlags() {
        helper.createDatabase("migration-test-3.db", 3).apply {
            execSQL("INSERT INTO transactions (id, type, amountMinor, categoryId, epochDay, note, confirmed, showInReports) VALUES (5, 'INCOME', 900, NULL, 20100, 'Invented', 0, 0)")
            close()
        }
        helper.runMigrationsAndValidate("migration-test-3.db", 4, true, MIGRATION_3_4).apply {
            query("SELECT type, amountMinor, confirmed, showInReports, recurringId FROM transactions WHERE id = 5").use {
                assertTrue(it.moveToFirst())
                assertEquals("INCOME", it.getString(0))
                assertEquals(900L, it.getLong(1))
                assertEquals(0, it.getInt(2))
                assertEquals(0, it.getInt(3))
                assertTrue(it.isNull(4))
            }
            close()
        }
    }

    @Test
    fun migrate1To4KeepsExpensesAndCategoryOrder() {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Food'), (2, 'Travel')")
            execSQL("INSERT INTO expenses (id, amountMinor, categoryId, epochDay, note) VALUES (10, 1250, 2, 20000, 'Invented')")
            execSQL("INSERT INTO expenses (id, amountMinor, categoryId, epochDay, note) VALUES (11, 300, NULL, 20001, '')")
            close()
        }
        // Validates the result against the exported version 4 schema.
        helper.runMigrationsAndValidate(dbName, 4, true, *ALL).close()

        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java,
            dbName,
        ).addMigrations(*ALL).build()
        try {
            val rows = runBlocking { db.transactionDao().getById(10) }!!
            assertEquals(TransactionType.EXPENSE, rows.transaction.type)
            assertEquals(1250L, rows.transaction.amountMinor)
            assertEquals("Travel", rows.category?.name)
            assertTrue(rows.transaction.confirmed)
            assertTrue(rows.transaction.showInReports)
            assertNull(runBlocking { db.transactionDao().getById(11) }!!.category)
            assertNull(rows.transaction.recurringId)
        } finally {
            db.close()
        }
    }
}
