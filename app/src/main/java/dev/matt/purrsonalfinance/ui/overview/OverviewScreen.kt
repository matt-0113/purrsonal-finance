package dev.matt.purrsonalfinance.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.matt.purrsonalfinance.R
import dev.matt.purrsonalfinance.data.CategoryDefaults
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.domain.CategorySpend
import dev.matt.purrsonalfinance.ui.components.SegmentedBar
import dev.matt.purrsonalfinance.ui.theme.IncomeContainer
import dev.matt.purrsonalfinance.ui.theme.EmptyState
import dev.matt.purrsonalfinance.ui.theme.LocalCurrency
import dev.matt.purrsonalfinance.ui.theme.pawBackground
import dev.matt.purrsonalfinance.ui.theme.SpendingContainer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale

/** Most categories named in the legend; the rest are grouped as "Other". */
private const val LEGEND_MAX = 4

/** Layout follows the reference overview screenshot; see docs/ui-preferences.md. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    onClose: () -> Unit,
    onCategoryStats: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val currency = LocalCurrency.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.overview)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close))
                    }
                },
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().pawBackground().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val monthName = s.month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
            SpentCard(stringResource(R.string.total_spent_in, monthName), s.totalSpent, s.spending, currency, onCategoryStats)

            Text(stringResource(R.string.cash_flow), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DateButton(range.from.format(dateFormat), stringResource(R.string.start_date)) { picking = true }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                DateButton(range.to.format(dateFormat), stringResource(R.string.end_date)) { picking = false }
            }

            val flow = s.cashFlow
            BalanceChart(
                from = flow.from,
                balances = flow.balances,
                today = s.today,
                currency = currency,
                description = stringResource(
                    R.string.chart_description,
                    flow.from.format(dateFormat),
                    Money.format(flow.balances.first(), currency),
                    flow.to.format(dateFormat),
                    Money.format(flow.balances.last(), currency),
                    Money.format(flow.balances.min(), currency),
                ),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ExpectedBox(
                    stringResource(R.string.expected_earn),
                    Money.format(flow.expectedIncome, currency),
                    IncomeContainer,
                    Color.White,
                    Modifier.weight(1f),
                )
                ExpectedBox(
                    stringResource(R.string.expected_spend),
                    Money.format(flow.expectedSpend, currency),
                    SpendingContainer,
                    Color.White,
                    Modifier.weight(1f),
                )
            }
        }
    }

    picking?.let { isStart ->
        val initial = if (isStart) range.from else range.to
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        val date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (isStart) viewModel.setFrom(date) else viewModel.setTo(date)
                    }
                    picking = null
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = pickerState) }
    }
}

/** Hero total, a thin segmented bar of category shares, and a legend naming the parts. */
@Composable
private fun SpentCard(title: String, total: Long, spending: List<CategorySpend>, currency: Currency, onOpen: () -> Unit) {
    val uncategorised = stringResource(R.string.uncategorised)
    val other = stringResource(R.string.other)
    // Legend and bar share one list so their order matches; the tail folds into "Other".
    val parts: List<Triple<String, Color, Long>> = run {
        val named = spending.take(LEGEND_MAX).map {
            Triple(it.category?.name ?: uncategorised, Color(it.category?.color ?: CategoryDefaults.COLOR), it.amountMinor)
        }
        val rest = spending.drop(LEGEND_MAX).sumOf { it.amountMinor }
        if (rest > 0) named + Triple(other, MaterialTheme.colorScheme.outline, rest) else named
    }
    Card(onClick = onOpen, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Money.format(total, currency), style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = stringResource(R.string.category_stats))
            }
            if (total > 0) {
                SegmentedBar(parts.map { it.second to it.third })
                parts.forEach { (name, color, amount) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(color, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(Money.format(amount, currency), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                EmptyState(stringResource(R.string.no_spending), Modifier.fillMaxWidth(), compact = true)
            }
        }
    }
}

@Composable
private fun DateButton(text: String, label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(Icons.Outlined.CalendarMonth, contentDescription = label)
        Spacer(Modifier.width(8.dp))
        Text(text)
    }
}

@Composable
private fun ExpectedBox(label: String, amount: String, container: Color, content: Color, modifier: Modifier) {
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(amount, style = MaterialTheme.typography.titleLarge)
        }
    }
}
