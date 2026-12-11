package dev.matt.purrsonalfinance.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.matt.purrsonalfinance.ui.calendar.CalendarScreen
import dev.matt.purrsonalfinance.ui.categories.CategoriesScreen
import dev.matt.purrsonalfinance.ui.overview.OverviewScreen
import dev.matt.purrsonalfinance.ui.settings.SettingsScreen
import dev.matt.purrsonalfinance.ui.stats.CategoryStatsScreen
import dev.matt.purrsonalfinance.ui.transactions.TransactionEditScreen
import dev.matt.purrsonalfinance.ui.transactions.TransactionEditViewModel
import dev.matt.purrsonalfinance.ui.transactions.TransactionListScreen
import java.time.LocalDate

object Routes {
    const val CALENDAR = "calendar"
    const val LIST = "transactions"
    const val CATEGORIES = "categories"
    const val OVERVIEW = "overview"
    const val CATEGORY_STATS = "category-stats"
    const val SETTINGS = "settings"
    private val A = TransactionEditViewModel.Args
    private const val NONE = TransactionEditViewModel.NO_DATE
    val EDIT = "transaction?${A.ID}={${A.ID}}&${A.DATE}={${A.DATE}}&${A.RECURRING_ID}={${A.RECURRING_ID}}&${A.OCCURRENCE}={${A.OCCURRENCE}}"

    private fun edit(id: Long = 0, date: LocalDate? = null, recurringId: Long = 0, occurrence: LocalDate? = null) =
        "transaction?${A.ID}=$id&${A.DATE}=${date?.toEpochDay() ?: NONE}" +
            "&${A.RECURRING_ID}=$recurringId&${A.OCCURRENCE}=${occurrence?.toEpochDay() ?: NONE}"

    /** [date] presets the date of a new transaction. */
    fun newTransaction(date: LocalDate? = null) = edit(date = date)
    fun transaction(id: Long) = edit(id = id)
    fun occurrence(recurringId: Long, date: LocalDate) = edit(recurringId = recurringId, occurrence = date)
    fun series(recurringId: Long) = edit(recurringId = recurringId)
}

/**
 * Runs [action] only while this destination is resumed. During the exit animation the screen still
 * takes taps; a second one would navigate twice, or pop the calendar too and leave a blank screen.
 */
private fun NavBackStackEntry.ifResumed(action: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) action()
}

@Composable
fun PurrsonalFinanceNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.CALENDAR) {
        composable(Routes.CALENDAR) { entry ->
            CalendarScreen(
                onAdd = { date -> entry.ifResumed { nav.navigate(Routes.newTransaction(date)) } },
                onEdit = { id -> entry.ifResumed { nav.navigate(Routes.transaction(id)) } },
                onEditOccurrence = { rid, date -> entry.ifResumed { nav.navigate(Routes.occurrence(rid, date)) } },
                onAllTransactions = { entry.ifResumed { nav.navigate(Routes.LIST) } },
                onCategories = { entry.ifResumed { nav.navigate(Routes.CATEGORIES) } },
                onOverview = { entry.ifResumed { nav.navigate(Routes.OVERVIEW) } },
                onSettings = { entry.ifResumed { nav.navigate(Routes.SETTINGS) } },
            )
        }
        composable(Routes.OVERVIEW) { entry ->
            OverviewScreen(
                onClose = { entry.ifResumed { nav.popBackStack() } },
                onCategoryStats = { entry.ifResumed { nav.navigate(Routes.CATEGORY_STATS) } },
            )
        }
        composable(Routes.SETTINGS) { entry ->
            SettingsScreen(onBack = { entry.ifResumed { nav.popBackStack() } })
        }
        composable(Routes.CATEGORY_STATS) { entry ->
            CategoryStatsScreen(onBack = { entry.ifResumed { nav.popBackStack() } })
        }
        composable(Routes.LIST) { entry ->
            TransactionListScreen(
                onAdd = { entry.ifResumed { nav.navigate(Routes.newTransaction()) } },
                onEdit = { id -> entry.ifResumed { nav.navigate(Routes.transaction(id)) } },
                onBack = { entry.ifResumed { nav.popBackStack() } },
            )
        }
        composable(
            Routes.EDIT,
            arguments = with(TransactionEditViewModel.Args) {
                listOf(
                    navArgument(ID) { type = NavType.LongType; defaultValue = 0L },
                    navArgument(DATE) { type = NavType.LongType; defaultValue = TransactionEditViewModel.NO_DATE },
                    navArgument(RECURRING_ID) { type = NavType.LongType; defaultValue = 0L },
                    navArgument(OCCURRENCE) { type = NavType.LongType; defaultValue = TransactionEditViewModel.NO_DATE },
                )
            },
        ) { entry ->
            TransactionEditScreen(
                onDone = { entry.ifResumed { nav.popBackStack() } },
                onManageCategories = { entry.ifResumed { nav.navigate(Routes.CATEGORIES) } },
                // Replace this screen: after editing the series the occurrence shown here is stale.
                onEditSeries = { id -> entry.ifResumed { nav.popBackStack(); nav.navigate(Routes.series(id)) } },
            )
        }
        composable(Routes.CATEGORIES) { entry ->
            CategoriesScreen(onBack = { entry.ifResumed { nav.popBackStack() } })
        }
    }
}
