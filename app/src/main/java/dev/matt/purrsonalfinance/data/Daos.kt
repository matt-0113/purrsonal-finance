package dev.matt.purrsonalfinance.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Transaction
    @Query("SELECT * FROM transactions ORDER BY epochDay DESC, id DESC")
    fun observeAll(): Flow<List<TransactionWithCategory>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionWithCategory?

    @Insert
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM categories")
    suspend fun maxSortOrder(): Long

    @Query("UPDATE categories SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: Long, sortOrder: Long)

    /** Rewrites sort order so [orderedIds] appear in exactly this order. */
    @Transaction
    suspend fun reorder(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id -> setSortOrder(id, index.toLong()) }
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Query("UPDATE categories SET name = :name, color = :color, icon = :icon WHERE id = :id")
    suspend fun updateDetails(id: Long, name: String, color: Int, icon: String)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RecurringDao {
    @Transaction
    @Query("SELECT * FROM recurring ORDER BY id")
    fun observeAll(): Flow<List<RecurringWithCategory>>

    @Transaction
    @Query("SELECT * FROM recurring WHERE id = :id")
    suspend fun getById(id: Long): RecurringWithCategory?

    @Query("SELECT * FROM recurring_skips")
    fun observeSkips(): Flow<List<RecurringSkipEntity>>

    @Insert
    suspend fun insert(recurring: RecurringEntity): Long

    @Update
    suspend fun update(recurring: RecurringEntity)

    @Query("DELETE FROM recurring WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSkip(skip: RecurringSkipEntity)
}

/** Whole-database reads and a one-transaction replace, for backup and restore. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM categories") suspend fun categories(): List<CategoryEntity>
    @Query("SELECT * FROM recurring") suspend fun recurring(): List<RecurringEntity>
    @Query("SELECT * FROM recurring_skips") suspend fun skips(): List<RecurringSkipEntity>
    @Query("SELECT * FROM transactions") suspend fun transactions(): List<TransactionEntity>

    @Insert suspend fun insertCategories(items: List<CategoryEntity>)
    @Insert suspend fun insertRecurring(items: List<RecurringEntity>)
    @Insert suspend fun insertSkips(items: List<RecurringSkipEntity>)
    @Insert suspend fun insertTransactions(items: List<TransactionEntity>)

    @Query("DELETE FROM recurring_skips") suspend fun clearSkips()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM recurring") suspend fun clearRecurring()
    @Query("DELETE FROM categories") suspend fun clearCategories()

    /** Replaces everything with [snapshot], keeping ids; all or nothing. */
    @Transaction
    suspend fun replaceAll(snapshot: BackupSnapshot) {
        clearSkips()
        clearTransactions()
        clearRecurring()
        clearCategories()
        insertCategories(snapshot.categories)
        insertRecurring(snapshot.recurring)
        insertSkips(snapshot.skips)
        insertTransactions(snapshot.transactions)
    }
}
