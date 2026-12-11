package dev.matt.purrsonalfinance

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.matt.purrsonalfinance.data.AppDatabase
import dev.matt.purrsonalfinance.data.CategoryEntity
import dev.matt.purrsonalfinance.data.RoomCategoryRepository
import dev.matt.purrsonalfinance.ui.categories.CategoriesScreen
import dev.matt.purrsonalfinance.ui.categories.CategoriesViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drags category handles on the real screen, against an in-memory database with invented names. */
@RunWith(AndroidJUnit4::class)
class CategoryReorderTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var db: AppDatabase
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After fun close() = db.close()

    private fun storedNames(): List<String> = runBlocking { db.categoryDao().observeAll().first().map { it.name } }

    /** Drags row [index]'s handle by [rows] rows (negative is up), then waits for the order to be saved. */
    private fun drag(index: Int, rows: Int, expected: List<String>) {
        val handles = compose.onAllNodesWithContentDescription(context.getString(R.string.reorder))
        val pitch = handles[1].fetchSemanticsNode().boundsInRoot.top - handles[0].fetchSemanticsNode().boundsInRoot.top
        handles[index].performTouchInput {
            down(center)
            // Past the touch slop first, then one row at a time in small steps.
            moveBy(Offset(0f, viewConfiguration.touchSlop * Integer.signum(rows)))
            repeat(10 * kotlin.math.abs(rows)) { moveBy(Offset(0f, pitch / 10 * Integer.signum(rows))) }
            up()
        }
        compose.waitUntil(5_000) { storedNames() == expected }
    }

    @Test fun draggingTheSameRowAgainKeepsMovesMadeInBetween() {
        runBlocking {
            listOf("Alpha", "Bravo", "Charlie").forEachIndexed { i, name ->
                db.categoryDao().insert(CategoryEntity(name = name, sortOrder = i.toLong()))
            }
        }
        val viewModel = CategoriesViewModel(RoomCategoryRepository(db.categoryDao()))
        compose.setContent { CategoriesScreen(onBack = {}, viewModel = viewModel) }
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription(context.getString(R.string.reorder)).fetchSemanticsNodes().size == 3 }

        drag(index = 0, rows = 1, expected = listOf("Bravo", "Alpha", "Charlie"))
        drag(index = 2, rows = -1, expected = listOf("Bravo", "Charlie", "Alpha"))
        // Alpha's handle again: its drag must start from the order saved since, not its first one.
        drag(index = 2, rows = -2, expected = listOf("Alpha", "Bravo", "Charlie"))
        assertEquals(listOf("Alpha", "Bravo", "Charlie"), storedNames())
    }
}
