package dev.matt.purrsonalfinance.data

import dev.matt.purrsonalfinance.domain.RepeatRule
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** [color] is an ARGB int from the fixed palette; [icon] is a key from the fixed icon set. */
data class Category(
    val id: Long,
    val name: String,
    val color: Int = CategoryDefaults.COLOR,
    val icon: String = CategoryDefaults.ICON,
)

/**
 * See [TransactionEntity] for the meaning of [amountMinor] per [type]. A balance entry has no category.
 * [recurringId] and [occurrence] link it to a series occurrence. A projected occurrence (not saved
 * yet) has [id] 0, is unconfirmed, and has both set.
 */
data class Transaction(
    val id: Long,
    val type: TransactionType,
    val amountMinor: Long,
    val category: Category?,
    val date: LocalDate,
    val note: String,
    val confirmed: Boolean = true,
    val showInReports: Boolean = true,
    val recurringId: Long? = null,
    val occurrence: LocalDate? = null,
) {
    val isProjected: Boolean get() = id == 0L && recurringId != null

    /** Unique across saved and projected transactions, for list keys. */
    val key: String get() = if (isProjected) "r$recurringId@$occurrence" else "t$id"
}

/** A repeating expense or income; [start] is the first possible occurrence. Never a balance entry. */
data class Recurring(
    val id: Long,
    val type: TransactionType,
    val amountMinor: Long,
    val category: Category?,
    val note: String,
    val showInReports: Boolean,
    val start: LocalDate,
    val rule: RepeatRule,
)

/** A scheduled date of a series. */
data class Occurrence(val recurringId: Long, val date: LocalDate)

/** The UI depends on these interfaces only, so storage can change (e.g. add sync) later. */
interface TransactionRepository {
    /** Newest date first. */
    fun observeTransactions(): Flow<List<Transaction>>
    suspend fun getTransaction(id: Long): Transaction?

    /** Inserts when [Transaction.id] is 0, otherwise updates. */
    suspend fun save(transaction: Transaction)
    suspend fun delete(id: Long)
}

interface RecurringRepository {
    fun observeRecurring(): Flow<List<Recurring>>

    /** Occurrences the user deleted. */
    fun observeSkips(): Flow<Set<Occurrence>>
    suspend fun getRecurring(id: Long): Recurring?

    /** Inserts when [Recurring.id] is 0, otherwise updates. Returns the id. */
    suspend fun save(recurring: Recurring): Long

    /** Deletes the series; transactions already saved from it are kept. */
    suspend fun delete(id: Long)
    suspend fun skip(occurrence: Occurrence)
}

interface CategoryRepository {
    /** Observed in the user's chosen order. */
    fun observeCategories(): Flow<List<Category>>

    /** Adds at the end of the order. Returns false if the name already exists. */
    suspend fun add(name: String, color: Int, icon: String): Boolean

    /** Updates name, color and icon. Returns false if the name is taken by another category. */
    suspend fun update(category: Category): Boolean

    /** Persists [orderedIds] as the new order. */
    suspend fun reorder(orderedIds: List<Long>)
    suspend fun delete(category: Category)
}
