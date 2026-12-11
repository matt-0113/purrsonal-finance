package dev.matt.purrsonalfinance.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.matt.purrsonalfinance.R
import dev.matt.purrsonalfinance.domain.RepeatRule
import dev.matt.purrsonalfinance.domain.RepeatUnit
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** "Does not repeat", "Every month", "Every 2 weeks on Mon, Thu until 1 Mar 2027". */
@Composable
fun repeatSummary(rule: RepeatRule?): String {
    if (rule == null) return stringResource(R.string.does_not_repeat)
    val every = when (rule.unit) {
        RepeatUnit.DAY -> pluralStringResource(R.plurals.every_n_days, rule.interval, rule.interval)
        RepeatUnit.WEEK -> pluralStringResource(R.plurals.every_n_weeks, rule.interval, rule.interval)
        RepeatUnit.MONTH -> pluralStringResource(R.plurals.every_n_months, rule.interval, rule.interval)
    }
    val days = if (rule.unit == RepeatUnit.WEEK && rule.weekdays.isNotEmpty()) {
        " " + stringResource(
            R.string.on_days,
            rule.weekdays.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) },
        )
    } else {
        ""
    }
    val until = rule.end?.let {
        " " + stringResource(R.string.until_date, it.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
    } ?: ""
    return every + days + until
}

/**
 * Picks "every N days / weeks / months", weekdays for weekly, and an optional end date.
 * [allowNone] offers "Don't repeat" (not for a series). [start] gives the default weekday.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepeatDialog(
    initial: RepeatRule?,
    start: LocalDate,
    allowNone: Boolean,
    onDone: (RepeatRule?) -> Unit,
    onDismiss: () -> Unit,
) {
    var unit by remember { mutableStateOf(initial?.unit ?: RepeatUnit.MONTH) }
    var intervalText by remember { mutableStateOf((initial?.interval ?: 1).toString()) }
    var weekdays by remember { mutableStateOf(initial?.weekdays?.ifEmpty { null } ?: setOf(start.dayOfWeek)) }
    var end by remember { mutableStateOf(initial?.end) }
    var pickEnd by remember { mutableStateOf(false) }
    val interval = intervalText.toIntOrNull()?.takeIf { it in 1..RepeatRule.MAX_INTERVAL }
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.repeat)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.every))
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { intervalText = it.filter(Char::isDigit).take(3) },
                        isError = interval == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(72.dp),
                    )
                }
                val units = RepeatUnit.entries
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    units.forEachIndexed { i, u ->
                        SegmentedButton(
                            selected = unit == u,
                            onClick = { unit = u },
                            shape = SegmentedButtonDefaults.itemShape(i, units.size),
                        ) {
                            Text(
                                stringResource(
                                    when (u) {
                                        RepeatUnit.DAY -> R.string.days
                                        RepeatUnit.WEEK -> R.string.weeks
                                        RepeatUnit.MONTH -> R.string.months
                                    },
                                ),
                            )
                        }
                    }
                }
                if (unit == RepeatUnit.WEEK) {
                    WeekdayPicker(weekdays) { day ->
                        val next = if (day in weekdays) weekdays - day else weekdays + day
                        if (next.isNotEmpty()) weekdays = next
                    }
                }
                Column(Modifier.selectableGroup()) {
                    EndOption(stringResource(R.string.forever), selected = end == null) { end = null }
                    EndOption(
                        end?.let {
                            stringResource(R.string.until_date, it.format(dateFormat))
                                .replaceFirstChar { c -> c.titlecase(Locale.getDefault()) }
                        }
                            ?: stringResource(R.string.until_a_date),
                        selected = end != null,
                    ) { pickEnd = true }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = interval != null,
                onClick = {
                    onDone(
                        RepeatRule(
                            unit = unit,
                            interval = interval!!,
                            // The start's own weekday alone is stored as "none chosen", so it follows the start date.
                            weekdays = if (unit == RepeatUnit.WEEK && weekdays != setOf(start.dayOfWeek)) weekdays else emptySet(),
                            end = end,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            Row {
                if (allowNone) TextButton(onClick = { onDone(null) }) { Text(stringResource(R.string.dont_repeat)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )

    if (pickEnd) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (end ?: start.plusMonths(6)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val picked = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        end = if (picked < start) start else picked
                    }
                    pickEnd = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickEnd = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun WeekdayPicker(selected: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        DayOfWeek.entries.forEach { day ->
            val on = day in selected
            Surface(
                shape = CircleShape,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                border = if (on) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(34.dp).toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(day) }),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun EndOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}
