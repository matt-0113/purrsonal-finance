package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.ui.transactions.TransactionListViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionListViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun nullUntilSubscribedThenShowsSavedTransactionsOnly() = runTest {
        val t = Transaction(1, TransactionType.EXPENSE, 100, null, LocalDate.of(2026, 12, 1), "Invented")
        val repo = FakeTransactionRepository(listOf(t))
        val vm = TransactionListViewModel(repo)
        assertNull(vm.transactions.value)
        CoroutineScope(Dispatchers.Main).launch { vm.transactions.collect { } }
        assertEquals(listOf(t), vm.transactions.value)

        val added = t.copy(id = 2, amountMinor = 200)
        repo.save(added.copy(id = 0))
        assertEquals(2, vm.transactions.value!!.size)
    }
}
