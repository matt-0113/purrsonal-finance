package dev.matt.purrsonalfinance.ui.stats

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.matt.purrsonalfinance.R
import dev.matt.purrsonalfinance.data.CategoryDefaults
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.CategoryStat
import dev.matt.purrsonalfinance.domain.ConfirmFilter
import dev.matt.purrsonalfinance.ui.categories.CategoryBadge
import dev.matt.purrsonalfinance.ui.components.Pills
import dev.matt.purrsonalfinance.ui.components.SegmentedBar
import dev.matt.purrsonalfinance.ui.theme.EmptyState
import dev.matt.purrsonalfinance.ui.theme.LocalCurrency
import dev.matt.purrsonalfinance.ui.theme.pawBackground
import dev.matt.purrsonalfinance.ui.theme.spendingColor
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale

/** Layout follows the reference category stats and drill-down screenshots; see docs/ui-preferences.md. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryStatsScreen(
    onBack: () -> Unit,
    viewModel: CategoryStatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currency = LocalCurrency.current

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = {
                    state?.let { s ->
                        Pills(
                            listOf(TransactionType.INCOME, TransactionType.EXPENSE),
                            s.type,
                            { stringResource(if (it == TransactionType.INCOME) R.string.income else R.string.expense) },
                            viewModel::setType,
                        )
                    }
                },
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        // Per category: expanded to show its transactions. Keyed by category id (-1 = uncategorised).
        var expanded by rememberSaveable { mutableStateOf(setOf<Long>()) }
        Column(Modifier.padding(padding).fillMaxSize().pawBackground()) {
            ScrollableTabRow(selectedTabIndex = s.months.indexOf(s.month).coerceAtLeast(0), edgePadding = 8.dp) {
                s.months.forEach { m ->
                    Tab(selected = m == s.month, onClick = { viewModel.setMonth(m) }, text = { Text(monthLabel(m)) })
                }
            }
            Pills(
                ConfirmFilter.entries,
                s.filter,
                {
                    stringResource(
                        when (it) {
                            ConfirmFilter.CONFIRMED -> R.string.confirmed
                            ConfirmFilter.UNCONFIRMED -> R.string.unconfirmed
                            ConfirmFilter.ALL -> R.string.all
                        },
                    )
                },
                viewModel::setFilter,
                Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            )
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "total") { TotalHeader(s, currency) }
                if (s.stats.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(stringResource(R.string.nothing_this_month), Modifier.fillMaxWidth().padding(24.dp))
                    }
                }
                items(s.stats, key = { it.category?.id ?: -1L }) { stat ->
                    val key = stat.category?.id ?: -1L
                    StatCard(
                        stat = stat,
                        type = s.type,
                        currency = currency,
                        isExpanded = key in expanded,
                        onToggle = { expanded = if (key in expanded) expanded - key else expanded + key },
                    )
                }
            }
        }
    }
}

@Composable
private fun monthLabel(m: YearMonth): String =
    m.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()) + " " + m.year

/** "Total spent in <month>" (or earned), the total, and the share bar; the cards below act as its legend. */
@Composable
private fun TotalHeader(s: CategoryStatsState, currency: Currency) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(
                if (s.type == TransactionType.INCOME) R.string.total_earned_in else R.string.total_spent_in,
                monthLabel(s.month),
            ),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(Money.format(s.totalMinor, currency), style = MaterialTheme.typography.displaySmall)
        if (s.totalMinor > 0) {
            SegmentedBar(
                s.stats.map { Color(it.category?.color ?: CategoryDefaults.COLOR) to it.thisMonthMinor },
                height = 12,
            )
        }
    }
}

/**
 * Coloured icon circle, name and count with an expand arrow; then This month / Past average /
 * Saved or Exceeded by (red). For income the last column is Above / Below average (red when below).
 */
@Composable
private fun StatCard(
    stat: CategoryStat,
    type: TransactionType,
    currency: Currency,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val uncategorised = stringResource(R.string.uncategorised)
    val noLabel = stringResource(R.string.no_label)
    val isIncome = type == TransactionType.INCOME
    // Positive = good: spent less than usual, or earned more.
    val goodBy = if (isIncome) -stat.differenceMinor else stat.differenceMinor
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(enabled = stat.count > 0, onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryBadge(stat.category, size = 48.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(stat.category?.name ?: uncategorised, style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pluralStringResource(R.plurals.n_transactions, stat.count, stat.count),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (stat.count > 0) {
                            Icon(
                                if (isExpanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                                contentDescription = stringResource(if (isExpanded) R.string.collapse else R.string.expand),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.size(12.dp))
            Row(Modifier.fillMaxWidth()) {
                Figure(stringResource(R.string.this_month), Money.format(stat.thisMonthMinor, currency), Modifier.weight(1f))
                Figure(
                    stringResource(R.string.past_average),
                    Money.format(stat.pastAverageMinor, currency),
                    Modifier.weight(1f),
                    TextAlign.Center,
                )
                Figure(
                    stringResource(
                        when {
                            isIncome && goodBy >= 0 -> R.string.above_average
                            isIncome -> R.string.below_average
                            goodBy >= 0 -> R.string.saved
                            else -> R.string.exceeded_by
                        },
                    ),
                    Money.format(kotlin.math.abs(stat.differenceMinor), currency),
                    Modifier.weight(1f),
                    TextAlign.End,
                    valueColor = if (goodBy < 0) spendingColor() else MaterialTheme.colorScheme.onSurface,
                )
            }
            if (isExpanded) {
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                stat.groups.forEach { g ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(28.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Text(g.count.toString(), style = MaterialTheme.typography.labelMedium) }
                        Spacer(Modifier.width(16.dp))
                        Text(
                            g.label.ifBlank { noLabel },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(Money.format(g.totalMinor, currency))
                    }
                }
            }
        }
    }
}

@Composable
private fun Figure(
    label: String,
    value: String,
    modifier: Modifier,
    align: TextAlign = TextAlign.Start,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
