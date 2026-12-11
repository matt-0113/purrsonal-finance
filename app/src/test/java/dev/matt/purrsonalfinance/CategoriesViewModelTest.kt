package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.CategoryRepository
import dev.matt.purrsonalfinance.ui.categories.CategoriesViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeCategoryRepository(initial: List<Category>) : CategoryRepository {
    val items = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeCategories(): Flow<List<Category>> = items

    override suspend fun add(name: String, color: Int, icon: String): Boolean {
        if (items.value.any { it.name.equals(name.trim(), ignoreCase = true) }) return false
        items.value = items.value + Category(nextId++, name.trim(), color, icon)
        return true
    }

    override suspend fun update(category: Category): Boolean {
        if (items.value.any { it.id != category.id && it.name == category.name }) return false
        items.value = items.value.map { if (it.id == category.id) category else it }
        return true
    }

    override suspend fun reorder(orderedIds: List<Long>) {
        val byId = items.value.associateBy { it.id }
        items.value = orderedIds.mapNotNull { byId[it] }
    }

    override suspend fun delete(category: Category) {
        items.value = items.value.filter { it.id != category.id }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {
    private val a = Category(1, "Food")
    private val b = Category(2, "Travel")
    private val c = Category(3, "Fun")

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(repo: FakeCategoryRepository): CategoriesViewModel {
        val vm = CategoriesViewModel(repo)
        // Subscribe so the WhileSubscribed state flow is active.
        CoroutineScope(Dispatchers.Main).launch { vm.categories.collect { } }
        return vm
    }

    @Test fun moveDownSwapsWithNext() = runTest {
        val repo = FakeCategoryRepository(listOf(a, b, c))
        vm(repo).move(a, 1)
        assertEquals(listOf(b, a, c), repo.items.value)
    }

    @Test fun moveUpAtTopIsIgnored() = runTest {
        val repo = FakeCategoryRepository(listOf(a, b, c))
        vm(repo).move(a, -1)
        assertEquals(listOf(a, b, c), repo.items.value)
    }

    @Test fun moveDownAtBottomIsIgnored() = runTest {
        val repo = FakeCategoryRepository(listOf(a, b, c))
        vm(repo).move(c, 1)
        assertEquals(listOf(a, b, c), repo.items.value)
    }

    @Test fun reorderSavesTheDraggedOrder() = runTest {
        val repo = FakeCategoryRepository(listOf(a, b, c))
        vm(repo).reorder(listOf(c.id, a.id, b.id))
        assertEquals(listOf(c, a, b), repo.items.value)
    }

    @Test fun savingNewCategoryAppendsAtEnd() = runTest {
        val repo = FakeCategoryRepository(listOf(a, b))
        var ok = false
        vm(repo).save(Category(0, "Gifts", 1, "gift")) { ok = it }
        assertTrue(ok)
        assertEquals("Gifts", repo.items.value.last().name)
    }

    @Test fun rejectsBlankAndDuplicateNames() = runTest {
        val repo = FakeCategoryRepository(listOf(a))
        val vm = vm(repo)
        var blank = true
        var dup = true
        vm.save(Category(0, "  ")) { blank = it }
        vm.save(Category(0, "food")) { dup = it }
        assertFalse(blank)
        assertFalse(dup)
        assertEquals(1, repo.items.value.size)
    }
}
