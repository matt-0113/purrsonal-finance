package dev.matt.purrsonalfinance

import androidx.lifecycle.SavedStateHandle
import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.ui.transactions.TransactionEditViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionEditViewModelTest {
    private val food = Category(1, "Food")

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val today = LocalDate.of(2026, 12, 11)
    private val recurring = FakeRecurringRepository()

    private fun vm(repo: FakeTransactionRepository, vararg args: Pair<String, Long>) =
        TransactionEditViewModel(SavedStateHandle(mapOf(*args)), repo, recurring, NoCategories, FakeSettings(), fixedClock(today))

    private fun vm(repo: FakeTransactionRepository, id: Long) = vm(repo, "id" to id)

    @Test fun savesIncomeWithFlags() = runTest {
        val repo = FakeTransactionRepository()
        val vm = vm(repo)
        vm.setType(TransactionType.INCOME)
        vm.setAmount("12.50")
        vm.setCategory(food)
        vm.setConfirmed(false)
        vm.setShowInReports(false)
        var done = false
        vm.save { done = true }

        assertTrue(done)
        val saved = repo.items.value.single()
        assertEquals(TransactionType.INCOME, saved.type)
        assertEquals(1250L, saved.amountMinor)
        assertEquals(food, saved.category)
        assertFalse(saved.confirmed)
        assertFalse(saved.showInReports)
    }

    @Test fun newTransactionUsesPresetDate() = runTest {
        val date = LocalDate.of(2027, 1, 20)
        val vm = vm(FakeTransactionRepository(), "date" to date.toEpochDay())
        assertEquals(date, vm.form.value.date)
    }

    @Test fun usesTheCurrencyChosenInSettings() = runTest {
        val vm = TransactionEditViewModel(
            SavedStateHandle(), FakeTransactionRepository(), recurring, NoCategories, FakeSettings("EUR"), fixedClock(today),
        )
        assertEquals("EUR", vm.currency.currencyCode)
    }

    @Test fun expenseRejectsZero() = runTest {
        val repo = FakeTransactionRepository()
        val vm = vm(repo)
        vm.setAmount("0")
        vm.save { }
        assertTrue(vm.form.value.amountError)
        assertTrue(repo.items.value.isEmpty())
    }

    @Test fun balanceAcceptsNegativeAndDropsCategoryAndFlags() = runTest {
        val repo = FakeTransactionRepository()
        val vm = vm(repo)
        vm.setCategory(food)
        vm.setConfirmed(false)
        vm.setType(TransactionType.BALANCE)
        vm.setAmount("-40")
        vm.save { }

        val saved = repo.items.value.single()
        assertEquals(TransactionType.BALANCE, saved.type)
        assertEquals(-4000L, saved.amountMinor)
        assertNull(saved.category)
        assertTrue(saved.confirmed)
        assertFalse(saved.showInReports)
    }

    @Test fun switchingToBalanceAndBackKeepsCategory() = runTest {
        val vm = vm(FakeTransactionRepository())
        vm.setCategory(food)
        vm.setType(TransactionType.BALANCE)
        vm.setType(TransactionType.EXPENSE)
        assertEquals(food, vm.form.value.category)
    }

    @Test fun editLoadsAndUpdatesExisting() = runTest {
        val existing = Transaction(
            id = 7, type = TransactionType.INCOME, amountMinor = 500, category = food,
            date = LocalDate.of(2026, 1, 2), note = "Invented", confirmed = false, showInReports = true,
        )
        val repo = FakeTransactionRepository(listOf(existing))
        val vm = vm(repo, id = 7)
        val form = vm.form.value
        assertTrue(form.loaded)
        assertEquals(TransactionType.INCOME, form.type)
        assertEquals(Money.toInputText(500, vm.currency), form.amountText)
        assertFalse(form.confirmed)

        vm.setConfirmed(true)
        vm.save { }
        assertEquals(existing.copy(confirmed = true), repo.items.value.single())
    }

    @Test fun doubleTapOnSaveStoresOnceAndClosesOnce() = runTest {
        val repo = FakeTransactionRepository()
        val vm = vm(repo)
        vm.setAmount("12")
        var closed = 0
        vm.save { closed++ }
        vm.save { closed++ }
        assertEquals(1, repo.items.value.size)
        assertEquals(1, closed)
    }

    @Test fun saveCanBeRetriedAfterAnInvalidAmount() = runTest {
        val repo = FakeTransactionRepository()
        val vm = vm(repo)
        vm.save { }
        vm.setAmount("12")
        vm.save { }
        assertEquals(1, repo.items.value.size)
    }

    @Test fun doubleTapOnDeleteClosesOnce() = runTest {
        val existing = Transaction(7, TransactionType.EXPENSE, 500, food, LocalDate.of(2026, 1, 2), "Invented")
        val repo = FakeTransactionRepository(listOf(existing))
        val vm = vm(repo, id = 7)
        var closed = 0
        vm.delete { closed++ }
        vm.delete { closed++ }
        assertTrue(repo.items.value.isEmpty())
        assertEquals(1, closed)
    }
}
