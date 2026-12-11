package dev.matt.purrsonalfinance.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.matt.purrsonalfinance.R
import dev.matt.purrsonalfinance.data.TransactionType
import dev.matt.purrsonalfinance.ui.categories.CategoryBadge
import dev.matt.purrsonalfinance.ui.categories.CategoryPickerSheet
import dev.matt.purrsonalfinance.ui.components.Pills
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Layout follows the reference "add transaction" screenshot; see docs/ui-preferences.md. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditScreen(
    onDone: () -> Unit,
    onManageCategories: () -> Unit,
    onEditSeries: (Long) -> Unit,
    viewModel: TransactionEditViewModel = hiltViewModel(),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var repeatDialog by remember { mutableStateOf(false) }
    var confirmDeleteSeries by remember { mutableStateOf(false) }
    val isSeries = viewModel.mode is EditMode.Series
    val isBalance = form.type == TransactionType.BALANCE
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val amountFocus = remember { FocusRequester() }
    val headerColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Scaffold(
        containerColor = headerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = headerColor),
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                    }
                },
                title = {
                    // Series and their occurrences are never balance entries.
                    val types = if (form.seriesId != null && viewModel.mode !is EditMode.Existing) {
                        listOf(TransactionType.EXPENSE, TransactionType.INCOME)
                    } else {
                        TransactionType.entries
                    }
                    Pills(types, form.type, { stringResource(it.labelRes()) }, viewModel::setType)
                },
                actions = {
                    if (viewModel.mode != EditMode.New) {
                        IconButton(onClick = { if (isSeries) confirmDeleteSeries = true else viewModel.delete(onDone) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (!form.loaded) return@Scaffold
        Column(Modifier.padding(padding).fillMaxSize()) {
            // Header: amount and label on one line.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                val underline = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    errorContainerColor = Color.Transparent,
                )
                TextField(
                    value = form.amountText,
                    onValueChange = viewModel::setAmount,
                    placeholder = { Text(viewModel.currency.symbol) },
                    prefix = when (form.type) {
                        TransactionType.EXPENSE -> ({ Text("−") })
                        TransactionType.INCOME -> ({ Text("+") })
                        TransactionType.BALANCE -> null
                    },
                    isError = form.amountError,
                    supportingText = {
                        when {
                            form.amountError && isBalance -> Text(stringResource(R.string.balance_invalid))
                            form.amountError -> Text(stringResource(R.string.amount_invalid))
                        }
                    },
                    textStyle = MaterialTheme.typography.titleLarge,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true,
                    colors = underline,
                    modifier = Modifier.weight(0.45f).focusRequester(amountFocus),
                )
                TextField(
                    value = form.note,
                    onValueChange = viewModel::setNote,
                    placeholder = { Text(stringResource(R.string.label)) },
                    textStyle = MaterialTheme.typography.titleLarge,
                    singleLine = true,
                    colors = underline,
                    modifier = Modifier.weight(0.55f),
                )
            }

            // Sheet of option rows, with the save button on its top edge.
            Box(Modifier.fillMaxSize()) {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // imePadding here, not on the screen, so the sheet runs down behind the keyboard.
                    Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(top = 32.dp)) {
                        if (isBalance) {
                            OptionRow(icon = Icons.Outlined.Info, label = stringResource(R.string.balance_hint))
                        } else if (!isSeries) {
                            ToggleRow(
                                label = stringResource(R.string.confirmed),
                                checked = form.confirmed,
                                onChange = viewModel::setConfirmed,
                                role = Role.Checkbox,
                                leading = { Checkbox(checked = form.confirmed, onCheckedChange = null) },
                            )
                        }
                        if (!isBalance) {
                            OptionRow(
                                leading = { CategoryBadge(form.category, size = 28.dp) },
                                label = form.category?.name ?: stringResource(R.string.uncategorised),
                                onClick = { categoryMenu = true },
                            )
                        }
                        OptionRow(
                            icon = Icons.Outlined.Schedule,
                            label = if (isSeries) {
                                stringResource(R.string.starts_on, form.date.format(dateFormat))
                            } else {
                                form.date.format(dateFormat)
                            },
                            onClick = { showDatePicker = true },
                        )
                        if (!isBalance) {
                            val seriesId = form.seriesId
                            OptionRow(
                                icon = Icons.Outlined.Repeat,
                                label = repeatSummary(form.repeat),
                                onClick = if (viewModel.canEditRepeat) ({ repeatDialog = true }) else null,
                                trailing = if (!viewModel.canEditRepeat && seriesId != null) {
                                    { TextButton(onClick = { onEditSeries(seriesId) }) { Text(stringResource(R.string.edit_series)) } }
                                } else {
                                    null
                                },
                            )
                        }
                        if (!isBalance) {
                            ToggleRow(
                                label = stringResource(R.string.show_in_reports),
                                checked = form.showInReports,
                                onChange = viewModel::setShowInReports,
                                role = Role.Switch,
                                leading = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                                trailing = { Switch(checked = form.showInReports, onCheckedChange = null) },
                            )
                        }
                    }
                }
                FloatingActionButton(
                    onClick = { viewModel.save(onDone) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.align(Alignment.TopEnd).offset(y = (-28).dp).padding(end = 16.dp),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.save))
                }
            }
        }
    }

    // New transactions start typing the amount, as in the reference.
    LaunchedEffect(form.loaded) {
        if (form.loaded && viewModel.mode == EditMode.New) amountFocus.requestFocus()
    }

    if (repeatDialog) {
        RepeatDialog(
            initial = form.repeat,
            start = form.date,
            allowNone = !isSeries,
            onDone = { viewModel.setRepeat(it); repeatDialog = false },
            onDismiss = { repeatDialog = false },
        )
    }

    if (confirmDeleteSeries) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSeries = false },
            title = { Text(stringResource(R.string.delete_series_title)) },
            text = { Text(stringResource(R.string.delete_series_text)) },
            confirmButton = {
                TextButton(onClick = { confirmDeleteSeries = false; viewModel.delete(onDone) }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSeries = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (categoryMenu) {
        CategoryPickerSheet(
            categories = categories,
            selected = form.category,
            onSelect = { viewModel.setCategory(it); categoryMenu = false },
            onManage = { categoryMenu = false; onManageCategories() },
            onDismiss = { categoryMenu = false },
        )
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = form.date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        viewModel.setDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun OptionRow(
    label: String,
    icon: ImageVector? = null,
    leading: @Composable () -> Unit = { icon?.let { Icon(it, contentDescription = null) } },
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = leading,
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    )
}

/** A full-width row that toggles [checked] when tapped anywhere. */
@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    role: Role,
    leading: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = leading,
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.toggleable(value = checked, role = role, onValueChange = onChange),
    )
}

fun TransactionType.labelRes(): Int = when (this) {
    TransactionType.EXPENSE -> R.string.expense
    TransactionType.INCOME -> R.string.income
    TransactionType.BALANCE -> R.string.balance
}
