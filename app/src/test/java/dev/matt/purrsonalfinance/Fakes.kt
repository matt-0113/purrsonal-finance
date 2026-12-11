package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.CategoryRepository
import dev.matt.purrsonalfinance.data.Occurrence
import dev.matt.purrsonalfinance.data.Recurring
import dev.matt.purrsonalfinance.data.RecurringRepository
import dev.matt.purrsonalfinance.data.SettingsRepository
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Currency

/** In-memory fakes shared by the unit tests. */
fun fixedClock(today: LocalDate): Clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

/** A clock whose date a test can move on, e.g. to pass midnight with the app still open. */
class MutableClock(var today: LocalDate) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = today.atStartOfDay().toInstant(ZoneOffset.UTC)
}

class FakeTransactionRepository(initial: List<Transaction> = emptyList()) : TransactionRepository {
    val items = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeTransactions(): Flow<List<Transaction>> = items
    override suspend fun getTransaction(id: Long) = items.value.find { it.id == id }

    override suspend fun save(transaction: Transaction) {
        items.value = if (transaction.id == 0L) {
            items.value + transaction.copy(id = nextId++)
        } else {
            items.value.map { if (it.id == transaction.id) transaction else it }
        }
    }

    override suspend fun delete(id: Long) {
        items.value = items.value.filter { it.id != id }
    }
}

object NoCategories : CategoryRepository {
    override fun observeCategories(): Flow<List<Category>> = flowOf(emptyList())
    override suspend fun add(name: String, color: Int, icon: String) = true
    override suspend fun update(category: Category) = true
    override suspend fun reorder(orderedIds: List<Long>) = Unit
    override suspend fun delete(category: Category) = Unit
}

class FakeRecurringRepository(initial: List<Recurring> = emptyList()) : RecurringRepository {
    val items = MutableStateFlow(initial)
    val skips = MutableStateFlow(emptySet<Occurrence>())
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeRecurring(): Flow<List<Recurring>> = items
    override fun observeSkips(): Flow<Set<Occurrence>> = skips
    override suspend fun getRecurring(id: Long) = items.value.find { it.id == id }

    override suspend fun save(recurring: Recurring): Long {
        if (recurring.id == 0L) {
            val saved = recurring.copy(id = nextId++)
            items.value = items.value + saved
            return saved.id
        }
        items.value = items.value.map { if (it.id == recurring.id) recurring else it }
        return recurring.id
    }

    override suspend fun delete(id: Long) {
        items.value = items.value.filter { it.id != id }
        skips.value = skips.value.filter { it.recurringId != id }.toSet()
    }

    override suspend fun skip(occurrence: Occurrence) {
        skips.value = skips.value + occurrence
    }
}

class FakeSettings(code: String = "USD") : SettingsRepository {
    private val _currency = MutableStateFlow(Currency.getInstance(code))
    override val currency: StateFlow<Currency> = _currency
    override fun setCurrency(currency: Currency) {
        _currency.value = currency
    }

    private val _catMode = MutableStateFlow(false)
    override val catMode: StateFlow<Boolean> = _catMode
    override fun setCatMode(on: Boolean) {
        _catMode.value = on
    }
}
