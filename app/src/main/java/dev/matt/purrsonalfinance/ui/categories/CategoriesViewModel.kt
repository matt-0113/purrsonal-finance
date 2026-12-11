package dev.matt.purrsonalfinance.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.CategoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val repository: CategoryRepository,
) : ViewModel() {
    /** In the user's chosen order. */
    val categories: StateFlow<List<Category>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Adds when [Category.id] is 0, otherwise updates. [onResult] gets false if the name is blank or taken. */
    fun save(category: Category, onResult: (Boolean) -> Unit) {
        if (category.name.isBlank()) return onResult(false)
        viewModelScope.launch {
            val ok = if (category.id == 0L) {
                repository.add(category.name, category.color, category.icon)
            } else {
                repository.update(category)
            }
            onResult(ok)
        }
    }

    /** Moves [category] by [delta] places (-1 up, +1 down); ignored at either end. */
    fun move(category: Category, delta: Int) {
        val ids = categories.value.map { it.id }.toMutableList()
        val from = ids.indexOf(category.id)
        val to = from + delta
        if (from < 0 || to !in ids.indices) return
        ids.add(to, ids.removeAt(from))
        viewModelScope.launch { repository.reorder(ids) }
    }

    /** Saves [orderedIds] as the new order, e.g. after a drag. */
    fun reorder(orderedIds: List<Long>) {
        viewModelScope.launch { repository.reorder(orderedIds) }
    }

    fun delete(category: Category) {
        viewModelScope.launch { repository.delete(category) }
    }
}
