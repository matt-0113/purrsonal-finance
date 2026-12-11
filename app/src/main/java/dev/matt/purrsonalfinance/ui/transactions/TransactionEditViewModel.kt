package dev.matt.purrsonalfinance.ui.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.CategoryRepository
import dev.matt.purrsonalfinance.data.Money
import dev.matt.purrsonalfinance.data.Occurrence
import dev.matt.purrsonalfinance.data.Recurring
import dev.matt.purrsonalfinance.data.RecurringRepository
import dev.matt.purrsonalfinance.data.SettingsRepository
import dev.matt.purrsonalfinance.data.Transaction
import dev.matt.purrsonalfinance.data.TransactionRepository
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.domain.RepeatRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.util.Currency
import javax.inject.Inject

/** What the form edits; chosen by the navigation arguments (see [TransactionEditViewModel.Args]). */
sealed interface EditMode {
    /** A new transaction, or a new series if a repeat rule is set. */
    data object New : EditMode

    /** A saved transaction, possibly one saved from a series. */
    data class Existing(val id: Long) : EditMode

    /** One projected occurrence of a series; saving it stores it as a transaction. */
    data class OneOccurrence(val occurrence: Occurrence) : EditMode

    /** The series itself; changes apply to every occurrence not saved or deleted yet. */
    data class Series(val recurringId: Long) : EditMode
}

/**
 * The category is kept while switching to Balance so switching back restores it; it is not saved
 * for Balance. [repeat] is the rule being set (new transaction or series) or shown (an occurrence);
 * [seriesId] links to the series when the transaction belongs to one.
 */
data class TransactionForm(
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    val note: String = "",
    val date: LocalDate = LocalDate.now(),
    val category: Category? = null,
    val confirmed: Boolean = true,
    val showInReports: Boolean = true,
    val repeat: RepeatRule? = null,
    val seriesId: Long? = null,
    val amountError: Boolean = false,
    val loaded: Boolean = false,
)

@HiltViewModel
class TransactionEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val transactions: TransactionRepository,
    private val recurring: RecurringRepository,
    categories: CategoryRepository,
    settings: SettingsRepository,
    clock: Clock,
) : ViewModel() {
    object Args {
        const val ID = "id"
        const val DATE = "date"
        const val RECURRING_ID = "rid"
        const val OCCURRENCE = "occ"
    }

    private fun SavedStateHandle.date(key: String): LocalDate? =
        get<Long>(key)?.takeIf { it != NO_DATE }?.let(LocalDate::ofEpochDay)

    val mode: EditMode = run {
        val id = savedStateHandle.get<Long>(Args.ID) ?: 0L
        val rid = savedStateHandle.get<Long>(Args.RECURRING_ID) ?: 0L
        val occurrence = savedStateHandle.date(Args.OCCURRENCE)
        when {
            id != 0L -> EditMode.Existing(id)
            rid != 0L && occurrence != null -> EditMode.OneOccurrence(Occurrence(rid, occurrence))
            rid != 0L -> EditMode.Series(rid)
            else -> EditMode.New
        }
    }

    /** Read once: a currency change in Settings cannot happen while this screen is open. */
    val currency: Currency = settings.currency.value

    /** The repeat rule can be chosen or changed here (not for a single occurrence or a saved one from a series). */
    val canEditRepeat: Boolean
        get() = when (mode) {
            EditMode.New, is EditMode.Series -> true
            is EditMode.Existing -> _form.value.seriesId == null
            is EditMode.OneOccurrence -> false
        }

    private val _form = MutableStateFlow(
        TransactionForm(
            date = savedStateHandle.date(Args.DATE) ?: LocalDate.now(clock),
            loaded = mode == EditMode.New,
        ),
    )
    val form: StateFlow<TransactionForm> = _form.asStateFlow()

    val categories: StateFlow<List<Category>> = categories.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val loaded: TransactionForm? = when (val m = mode) {
            EditMode.New -> return
            is EditMode.Existing -> transactions.getTransaction(m.id)?.let { t ->
                TransactionForm(
                    type = t.type,
                    amountText = Money.toInputText(t.amountMinor, currency),
                    note = t.note,
                    date = t.date,
                    category = t.category,
                    confirmed = t.confirmed,
                    showInReports = t.showInReports,
                    repeat = t.recurringId?.let { recurring.getRecurring(it) }?.rule,
                    seriesId = t.recurringId?.takeIf { recurring.getRecurring(it) != null },
                )
            }
            is EditMode.OneOccurrence -> recurring.getRecurring(m.occurrence.recurringId)?.let {
                fromSeries(it).copy(date = m.occurrence.date, confirmed = false)
            }
            is EditMode.Series -> recurring.getRecurring(m.recurringId)?.let { fromSeries(it) }
        }
        _form.update { (loaded ?: it).copy(loaded = true) }
    }

    private fun fromSeries(s: Recurring) = TransactionForm(
        type = s.type,
        amountText = Money.toInputText(s.amountMinor, currency),
        note = s.note,
        date = s.start,
        category = s.category,
        confirmed = false,
        showInReports = s.showInReports,
        repeat = s.rule,
        seriesId = s.id,
    )

    /** Choosing Balance drops any repeat rule: balance entries never repeat. */
    fun setType(type: TransactionType) = _form.update {
        it.copy(type = type, amountError = false, repeat = if (type == TransactionType.BALANCE) null else it.repeat)
    }
    fun setAmount(text: String) = _form.update { it.copy(amountText = text, amountError = false) }
    fun setNote(text: String) = _form.update { it.copy(note = text) }
    fun setDate(date: LocalDate) = _form.update { it.copy(date = date) }
    fun setCategory(category: Category?) = _form.update { it.copy(category = category) }
    fun setConfirmed(confirmed: Boolean) = _form.update { it.copy(confirmed = confirmed) }
    fun setShowInReports(show: Boolean) = _form.update { it.copy(showInReports = show) }

    /** Null means "does not repeat"; a series always keeps a rule. */
    fun setRepeat(rule: RepeatRule?) {
        if (rule == null && mode is EditMode.Series) return
        _form.update { it.copy(repeat = rule) }
    }

    /**
     * Set once a save or delete is under way. The screen closes when it finishes, so a second tap
     * (e.g. during the exit animation) must not store a duplicate or close the screen twice.
     */
    private var closing = false

    /** Validates and saves; calls [onSaved] on success. Ignored while a save or delete is under way. */
    fun save(onSaved: () -> Unit) {
        if (closing) return
        val f = _form.value
        val isBalance = f.type == TransactionType.BALANCE
        val minor = Money.parseToMinor(f.amountText, currency, allowZeroOrNegative = isBalance)
        if (minor == null) {
            _form.update { it.copy(amountError = true) }
            return
        }
        val transaction = Transaction(
            id = (mode as? EditMode.Existing)?.id ?: 0L,
            type = f.type,
            amountMinor = minor,
            category = if (isBalance) null else f.category,
            date = f.date,
            note = f.note.trim(),
            // A balance entry is a statement of fact, and is never part of reports.
            confirmed = isBalance || f.confirmed,
            showInReports = !isBalance && f.showInReports,
        )
        closing = true
        viewModelScope.launch {
            when (val m = mode) {
                is EditMode.Series -> recurring.save(seriesFrom(m.recurringId, transaction, f.repeat!!))
                is EditMode.OneOccurrence -> transactions.save(
                    transaction.copy(recurringId = m.occurrence.recurringId, occurrence = m.occurrence.date),
                )
                is EditMode.Existing -> if (f.seriesId != null || f.repeat == null) {
                    val old = transactions.getTransaction(m.id)
                    transactions.save(transaction.copy(recurringId = old?.recurringId, occurrence = old?.occurrence))
                } else {
                    startSeries(transaction, f.repeat)
                }
                EditMode.New -> if (f.repeat == null) transactions.save(transaction) else startSeries(transaction, f.repeat)
            }
            onSaved()
        }
    }

    /**
     * Makes [transaction] the start of a new series. If it is confirmed it is saved as the first
     * occurrence; otherwise every occurrence is projected, so a saved unconfirmed one is removed.
     */
    private suspend fun startSeries(transaction: Transaction, rule: RepeatRule) {
        val seriesId = recurring.save(seriesFrom(0, transaction, rule))
        if (transaction.confirmed) {
            transactions.save(transaction.copy(recurringId = seriesId, occurrence = transaction.date))
        } else if (transaction.id != 0L) {
            transactions.delete(transaction.id)
        }
    }

    private fun seriesFrom(id: Long, t: Transaction, rule: RepeatRule) = Recurring(
        id = id,
        type = t.type,
        amountMinor = t.amountMinor,
        category = t.category,
        note = t.note,
        showInReports = t.showInReports,
        start = t.date,
        rule = rule,
    )

    /**
     * Deletes what the form edits. A single occurrence, saved or not, is skipped so the series does
     * not project it again; deleting a series keeps transactions already saved from it.
     * Ignored while a save or delete is under way.
     */
    fun delete(onDeleted: () -> Unit) {
        if (closing) return
        closing = true
        viewModelScope.launch {
            when (val m = mode) {
                EditMode.New -> Unit
                is EditMode.Series -> recurring.delete(m.recurringId)
                is EditMode.OneOccurrence -> recurring.skip(m.occurrence)
                is EditMode.Existing -> {
                    val t = transactions.getTransaction(m.id)
                    transactions.delete(m.id)
                    val rid = t?.recurringId
                    val occurrence = t?.occurrence
                    if (rid != null && occurrence != null && _form.value.seriesId != null) {
                        recurring.skip(Occurrence(rid, occurrence))
                    }
                }
            }
            onDeleted()
        }
    }

    companion object {
        const val NO_DATE = Long.MIN_VALUE
    }
}
