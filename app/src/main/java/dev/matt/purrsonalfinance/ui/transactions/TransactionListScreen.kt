package dev.matt.purrsonalfinance.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.matt.purrsonalfinance.R
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.ui.categories.CategoryBadge
import dev.matt.purrsonalfinance.ui.theme.incomeColor
import dev.matt.purrsonalfinance.ui.theme.EmptyState
import dev.matt.purrsonalfinance.ui.theme.LocalCurrency
import dev.matt.purrsonalfinance.ui.theme.pawBackground
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: TransactionListViewModel = hiltViewModel(),
) {
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val currency = LocalCurrency.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.all_transactions)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_transaction))
            }
        },
    ) { padding ->
        val list = transactions
        when {
            list == null -> Box(Modifier.fillMaxSize().padding(padding)) {}
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding).pawBackground(), contentAlignment = Alignment.Center) {
                EmptyState(stringResource(R.string.no_transactions))
            }
            else -> LazyColumn(Modifier.padding(padding).fillMaxSize().pawBackground()) {
                items(list, key = { it.id }) { transaction ->
                    TransactionRow(transaction, currency, onClick = { onEdit(transaction.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

/** Unconfirmed rows are dimmed and labelled. */
@Composable
private fun TransactionRow(t: Transaction, currency: Currency, onClick: () -> Unit) {
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val unconfirmed = stringResource(R.string.unconfirmed)
    ListItem(
        modifier = Modifier.clickable(onClick = onClick).alpha(if (t.confirmed) 1f else 0.6f),
        leadingContent = {
            if (t.type == TransactionType.BALANCE) BalanceBadge() else CategoryBadge(t.category)
        },
        headlineContent = {
            Text(
                when {
                    t.type == TransactionType.BALANCE -> stringResource(R.string.balance)
                    else -> t.category?.name ?: stringResource(R.string.uncategorised)
                },
            )
        },
        supportingContent = {
            Text(
                buildString {
                    append(t.date.format(dateFormat))
                    if (!t.confirmed) append(" · ").append(unconfirmed)
                    if (t.note.isNotBlank()) append(" · ").append(t.note)
                },
            )
        },
        trailingContent = {
            val amount = Money.format(t.amountMinor, currency)
            when (t.type) {
                TransactionType.EXPENSE -> Text("−$amount")
                TransactionType.INCOME -> Text("+$amount", color = incomeColor())
                TransactionType.BALANCE -> Text(amount, style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}

@Composable
private fun BalanceBadge() {
    Box(
        Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.AccountBalanceWallet,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(22.dp),
        )
    }
}
