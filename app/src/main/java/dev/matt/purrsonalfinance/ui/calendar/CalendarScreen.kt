package dev.matt.purrsonalfinance.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.matt.purrsonalfinance.R
import dev.matt.purrsonalfinance.data.CategoryDefaults
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.Ledger
import dev.matt.purrsonalfinance.ui.theme.EmptyState
import dev.matt.purrsonalfinance.ui.theme.LocalCatMode
import dev.matt.purrsonalfinance.ui.theme.LocalCurrency
import dev.matt.purrsonalfinance.ui.theme.PawStamp
import dev.matt.purrsonalfinance.ui.theme.pawBackground
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale

/** Months either side of the current one that can be swiped to. */
private const val MONTH_RANGE = 600

/** Home screen; layout follows the reference calendar screenshot (see docs/ui-preferences.md). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    onAdd: (LocalDate) -> Unit,
    onEdit: (Long) -> Unit,
    onEditOccurrence: (recurringId: Long, date: LocalDate) -> Unit,
    onAllTransactions: () -> Unit,
    onCategories: () -> Unit,
    onOverview: () -> Unit,
    onSettings: () -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val currency = LocalCurrency.current
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val thisMonth = YearMonth.from(today)
    // Pages count from a fixed month, so a new month starting while the app is open does not shift them.
    val anchor = viewModel.anchorMonth
    val pager = rememberPagerState(initialPage = MONTH_RANGE) { MONTH_RANGE * 2 + 1 }
    val shownMonth = anchor.plusMonths((pager.currentPage - MONTH_RANGE).toLong())
    val drawer = rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect {
            viewModel.showMonth(anchor.plusMonths((it - MONTH_RANGE).toLong()))
        }
    }

    // The app may have been left on this screen since yesterday.
    LifecycleResumeEffect(Unit) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(24.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.all_transactions)) },
                    icon = { Icon(Icons.AutoMirrored.Outlined.List, contentDescription = null) },
                    selected = false,
                    onClick = { scope.launch { drawer.close() }; onAllTransactions() },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.categories)) },
                    icon = { Icon(Icons.Outlined.Category, contentDescription = null) },
                    selected = false,
                    onClick = { scope.launch { drawer.close() }; onCategories() },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.settings)) },
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                    selected = false,
                    onClick = { scope.launch { drawer.close() }; onSettings() },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawer.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.menu))
                        }
                    },
                    title = {
                        Column {
                            Text(monthTitle(shownMonth, thisMonth))
                            ledger?.let {
                                Text(
                                    stringResource(
                                        R.string.balance_now,
                                        Money.format(it.balanceAt(today), currency),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = onOverview) {
                            Icon(Icons.Outlined.BarChart, contentDescription = stringResource(R.string.overview))
                        }
                    },
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { onAdd(selected) }, shape = RoundedCornerShape(50)) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_transaction))
                }
            },
        ) { padding ->
            val l = ledger ?: return@Scaffold
            Column(Modifier.padding(padding).fillMaxSize().pawBackground()) {
                WeekdayHeader()
                HorizontalPager(state = pager, verticalAlignment = Alignment.Top) { page ->
                    val month = anchor.plusMonths((page - MONTH_RANGE).toLong())
                    MonthGrid(month, l, today, selected, currency, viewModel::select)
                }
                DayDetails(
                    date = selected,
                    ledger = l,
                    currency = currency,
                    onConfirm = viewModel::confirm,
                    onOpen = { t ->
                        if (t.isProjected) onEditOccurrence(t.recurringId!!, t.occurrence!!) else onEdit(t.id)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun monthTitle(month: YearMonth, thisMonth: YearMonth): String {
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    return if (month.year == thisMonth.year) name else "$name ${month.year}"
}

@Composable
private fun WeekdayHeader() {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        DayOfWeek.entries.forEach { day ->
            Text(
                day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    ledger: Ledger,
    today: LocalDate,
    selected: LocalDate,
    currency: Currency,
    onSelect: (LocalDate) -> Unit,
) {
    Column {
        monthGrid(month).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    DayCell(
                        date = date,
                        inMonth = YearMonth.from(date) == month,
                        ledger = ledger,
                        today = today,
                        isSelected = date == selected,
                        currency = currency,
                        onClick = { onSelect(date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Day number, net amount, and the balance on the days that show one; today is blue with a bar. */
@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    ledger: Ledger,
    today: LocalDate,
    isSelected: Boolean,
    currency: Currency,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isToday = date == today
    val summary = ledger.summary(date)
    val accent = MaterialTheme.colorScheme.primary
    val small = MaterialTheme.typography.labelSmall
    Box(
        modifier
            .height(68.dp)
            .padding(2.dp)
            .background(
                if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .alpha(if (inMonth) 1f else 0.45f),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isToday) FontWeight.Bold else null,
                color = if (isToday) accent else MaterialTheme.colorScheme.onSurface,
            )
            if (summary != null && summary.hasIncomeOrExpense) {
                Text(Money.formatWhole(summary.netMinor, currency, signed = true), style = small, maxLines = 1)
            }
            if (showsBalance(date, today, ledger)) {
                Text(
                    Money.formatWhole(ledger.balanceAt(date), currency),
                    style = small,
                    maxLines = 1,
                    color = when {
                        isToday -> accent
                        date.isAfter(today) -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
        if (isToday && LocalCatMode.current) {
            // Cat mode: a paw stamp instead of the bar.
            PawStamp(accent, Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 6.dp))
        } else if (isToday) {
            Box(
                Modifier.align(Alignment.CenterEnd).width(2.dp).fillMaxHeight().padding(vertical = 8.dp)
                    .background(accent),
            )
        }
    }
}

/** "Spent on <date>" with the day's net, then one card per transaction in its category colour. */
@Composable
private fun DayDetails(
    date: LocalDate,
    ledger: Ledger,
    currency: Currency,
    onOpen: (Transaction) -> Unit,
    onConfirm: (Transaction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val transactions = ledger.transactionsOn(date)
    val net = ledger.summary(date)?.netMinor ?: 0L
    val catMode = LocalCatMode.current
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.spent_on, date.format(dateFormat)),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    signedAmount(net, currency),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (transactions.isEmpty() && catMode) {
            item(key = "empty") {
                EmptyState(stringResource(R.string.nothing_this_day), Modifier.fillMaxWidth().padding(top = 16.dp), compact = true)
            }
        }
        items(transactions, key = { it.key }) { t -> TransactionCard(t, currency, onConfirm = { onConfirm(t) }) { onOpen(t) } }
    }
}

/** Unconfirmed transactions are dimmed. */
@Composable
private fun TransactionCard(t: Transaction, currency: Currency, onConfirm: () -> Unit, onClick: () -> Unit) {
    val isBalance = t.type == TransactionType.BALANCE
    val container = if (isBalance) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color(t.category?.color ?: CategoryDefaults.COLOR)
    }
    val solidContent = if (isBalance) MaterialTheme.colorScheme.onSecondaryContainer else Color.White
    // Unconfirmed cards fade towards the background but stay opaque, so nothing shows through.
    val background = MaterialTheme.colorScheme.background
    val fade = if (t.confirmed) 0f else 0.45f
    val uncategorised = stringResource(R.string.uncategorised)
    Surface(
        onClick = onClick,
        color = lerp(container, background, fade),
        contentColor = lerp(solidContent, background, fade * 0.6f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isBalance) Icons.Outlined.AccountBalanceWallet else Icons.AutoMirrored.Outlined.Label,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            val amount = when (t.type) {
                TransactionType.EXPENSE -> "−" + Money.format(t.amountMinor, currency)
                TransactionType.INCOME -> "+" + Money.format(t.amountMinor, currency)
                TransactionType.BALANCE -> Money.format(t.amountMinor, currency)
            }
            Text(
                listOf(amount, t.note).filter { it.isNotBlank() }.joinToString(" "),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (t.recurringId != null) {
                Icon(
                    Icons.Outlined.Repeat,
                    contentDescription = stringResource(R.string.repeats),
                    modifier = Modifier.padding(start = 8.dp).size(16.dp),
                )
            }
            Text(
                if (isBalance) stringResource(R.string.balance) else t.category?.name ?: uncategorised,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp),
            )
            // One tap to record that an expected item happened.
            if (!t.confirmed && !isBalance) {
                IconButton(onClick = onConfirm, modifier = Modifier.padding(start = 4.dp).size(32.dp)) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = stringResource(R.string.mark_confirmed))
                }
            }
        }
    }
}

private fun signedAmount(minor: Long, currency: Currency): String = when {
    minor > 0 -> "+" + Money.format(minor, currency)
    minor < 0 -> "−" + Money.format(-minor, currency)
    else -> Money.format(0, currency)
}
