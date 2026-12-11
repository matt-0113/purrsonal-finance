package dev.matt.purrsonalfinance.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.matt.purrsonalfinance.R
import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.ui.theme.EmptyState
import dev.matt.purrsonalfinance.ui.theme.pawBackground

/**
 * Categories in the user's order. Drag a row by its handle to move it; the order is saved when
 * the drag ends. Move up / move down are offered as accessibility actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel(),
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    // Non-null while editing an existing category; `creating` covers the new-category dialog.
    var editing by remember { mutableStateOf<Category?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    var draggingId by remember { mutableStateOf<Long?>(null) }
    // The order shown while dragging, synced from the stored order between drags. Keep one holder
    // for the screen's life: a handle's gesture keeps the state it first captured (pointerInput is
    // keyed on the category), so a new holder per stored order left later drags editing a stale list.
    var order by remember { mutableStateOf(categories) }
    LaunchedEffect(categories) {
        if (draggingId == null) order = categories
    }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val listState = rememberLazyListState()
    val moveUp = stringResource(R.string.move_up)
    val moveDown = stringResource(R.string.move_down)

    /** Swaps the dragged row with the one under its centre, keeping it under the finger. */
    fun swapIfOver() {
        val items = listState.layoutInfo.visibleItemsInfo
        val dragged = items.find { it.key == draggingId } ?: return
        val centre = dragged.offset + dragged.size / 2 + dragOffset
        val target = items.find { it.key != draggingId && centre.toInt() in it.offset..(it.offset + it.size) } ?: return
        val from = order.indexOfFirst { it.id == draggingId }
        val to = order.indexOfFirst { it.id == target.key }
        if (from < 0 || to < 0) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        dragOffset -= target.offset - dragged.offset
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.categories)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_category))
            }
        },
    ) { padding ->
        if (order.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().pawBackground(), contentAlignment = Alignment.Center) {
                EmptyState(stringResource(R.string.no_categories))
            }
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize().pawBackground(), state = listState) {
            itemsIndexed(order, key = { _, c -> c.id }) { index, category ->
                val isDragging = category.id == draggingId
                Box(
                    Modifier
                        .then(if (isDragging) Modifier.zIndex(1f) else Modifier.animateItem())
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffset else 0f
                            shadowElevation = if (isDragging) 8.dp.toPx() else 0f
                        }
                        .semantics {
                            customActions = buildList {
                                if (index > 0) add(CustomAccessibilityAction(moveUp) { viewModel.move(category, -1); true })
                                if (index < order.lastIndex) {
                                    add(CustomAccessibilityAction(moveDown) { viewModel.move(category, 1); true })
                                }
                            }
                        },
                ) {
                    ListItem(
                        modifier = Modifier.clickable { editing = category },
                        colors = ListItemDefaults.colors(
                            containerColor = if (isDragging) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ),
                        leadingContent = { CategoryBadge(category) },
                        headlineContent = { Text(category.name) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { deleting = category }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete))
                                }
                                Icon(
                                    Icons.Filled.DragHandle,
                                    contentDescription = stringResource(R.string.reorder),
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .pointerInput(category.id) {
                                            detectDragGestures(
                                                onDragStart = { draggingId = category.id; dragOffset = 0f },
                                                onDrag = { change, amount ->
                                                    change.consume()
                                                    dragOffset += amount.y
                                                    swapIfOver()
                                                },
                                                onDragEnd = {
                                                    if (order.map { it.id } != categories.map { it.id }) {
                                                        viewModel.reorder(order.map { it.id })
                                                    }
                                                    draggingId = null
                                                    dragOffset = 0f
                                                },
                                                onDragCancel = {
                                                    order = categories
                                                    draggingId = null
                                                    dragOffset = 0f
                                                },
                                            )
                                        },
                                )
                            }
                        },
                    )
                }
                HorizontalDivider()
            }
        }
    }

    if (creating) {
        CategoryEditDialog(initial = null, onSave = viewModel::save, onDismiss = { creating = false })
    }
    editing?.let { category ->
        CategoryEditDialog(initial = category, onSave = viewModel::save, onDismiss = { editing = null })
    }
    deleting?.let { category ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_category_title, category.name)) },
            text = { Text(stringResource(R.string.delete_category_text)) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(category); deleting = null }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
