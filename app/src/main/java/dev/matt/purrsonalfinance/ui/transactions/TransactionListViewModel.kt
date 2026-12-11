package dev.matt.purrsonalfinance.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class TransactionListViewModel @Inject constructor(
    repository: TransactionRepository,
) : ViewModel() {
    /** Newest first; null while the first load is in progress. */
    val transactions: StateFlow<List<Transaction>?> = repository.observeTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
