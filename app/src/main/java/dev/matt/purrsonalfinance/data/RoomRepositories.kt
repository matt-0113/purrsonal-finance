package dev.matt.purrsonalfinance.data

import android.database.sqlite.SQLiteConstraintException
import dev.matt.purrsonalfinance.domain.RepeatRule
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private fun CategoryEntity.toModel() = Category(id, name, color, icon)

private fun TransactionWithCategory.toModel() = Transaction(
    id = transaction.id,
    type = transaction.type,
    amountMinor = transaction.amountMinor,
    category = category?.toModel(),
    date = LocalDate.ofEpochDay(transaction.epochDay),
    note = transaction.note,
    confirmed = transaction.confirmed,
    showInReports = transaction.showInReports,
    recurringId = transaction.recurringId,
    occurrence = transaction.occurrenceEpochDay?.let(LocalDate::ofEpochDay),
)

/** Monday = bit 0 ... Sunday = bit 6. */
internal fun Set<DayOfWeek>.toMask(): Int = fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

internal fun Int.toWeekdays(): Set<DayOfWeek> = DayOfWeek.entries.filter { this and (1 shl (it.value - 1)) != 0 }.toSet()

private fun RecurringWithCategory.toModel() = Recurring(
    id = recurring.id,
    type = recurring.type,
    amountMinor = recurring.amountMinor,
    category = category?.toModel(),
    note = recurring.note,
    showInReports = recurring.showInReports,
    start = LocalDate.ofEpochDay(recurring.startEpochDay),
    rule = RepeatRule(
        unit = recurring.unit,
        interval = recurring.interval,
        weekdays = recurring.weekdays.toWeekdays(),
        end = recurring.endEpochDay?.let(LocalDate::ofEpochDay),
    ),
)

@Singleton
class RoomRecurringRepository @Inject constructor(
    private val dao: RecurringDao,
) : RecurringRepository {
    override fun observeRecurring(): Flow<List<Recurring>> =
        dao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observeSkips(): Flow<Set<Occurrence>> =
        dao.observeSkips().map { list -> list.map { Occurrence(it.recurringId, LocalDate.ofEpochDay(it.epochDay)) }.toSet() }

    override suspend fun getRecurring(id: Long): Recurring? = dao.getById(id)?.toModel()

    override suspend fun save(recurring: Recurring): Long {
        val entity = RecurringEntity(
            id = recurring.id,
            type = recurring.type,
            amountMinor = recurring.amountMinor,
            categoryId = recurring.category?.id,
            note = recurring.note,
            showInReports = recurring.showInReports,
            startEpochDay = recurring.start.toEpochDay(),
            unit = recurring.rule.unit,
            interval = recurring.rule.interval,
            weekdays = recurring.rule.weekdays.toMask(),
            endEpochDay = recurring.rule.end?.toEpochDay(),
        )
        return if (recurring.id == 0L) dao.insert(entity) else recurring.id.also { dao.update(entity) }
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun skip(occurrence: Occurrence) =
        dao.insertSkip(RecurringSkipEntity(occurrence.recurringId, occurrence.date.toEpochDay()))
}

@Singleton
class RoomTransactionRepository @Inject constructor(
    private val dao: TransactionDao,
) : TransactionRepository {
    override fun observeTransactions(): Flow<List<Transaction>> =
        dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun getTransaction(id: Long): Transaction? = dao.getById(id)?.toModel()

    override suspend fun save(transaction: Transaction) {
        val entity = TransactionEntity(
            id = transaction.id,
            type = transaction.type,
            amountMinor = transaction.amountMinor,
            // A balance entry never has a category.
            categoryId = transaction.category?.id.takeIf { transaction.type != TransactionType.BALANCE },
            epochDay = transaction.date.toEpochDay(),
            note = transaction.note,
            confirmed = transaction.confirmed,
            showInReports = transaction.showInReports,
            recurringId = transaction.recurringId,
            occurrenceEpochDay = transaction.occurrence?.toEpochDay(),
        )
        if (transaction.id == 0L) dao.insert(entity) else dao.update(entity)
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)
}

@Singleton
class RoomCategoryRepository @Inject constructor(
    private val dao: CategoryDao,
) : CategoryRepository {
    override fun observeCategories(): Flow<List<Category>> =
        dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun add(name: String, color: Int, icon: String): Boolean = try {
        val next = dao.maxSortOrder() + 1
        dao.insert(CategoryEntity(name = name.trim(), color = color, icon = icon, sortOrder = next))
        true
    } catch (e: SQLiteConstraintException) {
        false
    }

    override suspend fun update(category: Category): Boolean = try {
        dao.updateDetails(category.id, category.name.trim(), category.color, category.icon)
        true
    } catch (e: SQLiteConstraintException) {
        false
    }

    override suspend fun reorder(orderedIds: List<Long>) = dao.reorder(orderedIds)

    override suspend fun delete(category: Category) = dao.deleteById(category.id)
}
