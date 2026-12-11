package dev.matt.purrsonalfinance.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import dev.matt.purrsonalfinance.data.DataTransfer
import dev.matt.purrsonalfinance.data.NotABackupException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.matt.purrsonalfinance.R
import dev.matt.purrsonalfinance.data.SettingsRepository
import dev.matt.purrsonalfinance.data.SupportedCurrencies
import java.util.Currency
import java.util.Locale
import javax.inject.Inject

/** Outcome of a backup, restore or export, shown in a snackbar. */
sealed interface TransferResult {
    data object Exported : TransferResult
    data object BackedUp : TransferResult
    data class Restored(val count: Int) : TransferResult
    data class Failed(val reason: String) : TransferResult
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val transfer: DataTransfer,
) : ViewModel() {
    val currency = settings.currency
    fun setCurrency(currency: Currency) = settings.setCurrency(currency)
    val catMode = settings.catMode
    fun setCatMode(on: Boolean) = settings.setCatMode(on)

    private val _result = MutableStateFlow<TransferResult?>(null)
    val result: StateFlow<TransferResult?> = _result.asStateFlow()
    fun clearResult() {
        _result.value = null
    }

    private fun run(block: suspend () -> TransferResult) {
        viewModelScope.launch {
            _result.value = try {
                block()
            } catch (e: NotABackupException) {
                TransferResult.Failed(e.message ?: "")
            } catch (e: Exception) {
                TransferResult.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun exportCsv(uri: Uri) = run { transfer.exportCsv(uri, settings.currency.value); TransferResult.Exported }
    fun backUp(uri: Uri) = run { transfer.backUp(uri); TransferResult.BackedUp }
    fun restore(uri: Uri) = run { TransferResult.Restored(transfer.restore(uri)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val selected by viewModel.currency.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val catMode by viewModel.catMode.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmRestore by remember { mutableStateOf<Uri?>(null) }
    val today = remember { LocalDate.now().toString() }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(viewModel::exportCsv)
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::backUp)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        confirmRestore = uri
    }

    val messages = mapOf(
        TransferResult.Exported to stringResource(R.string.export_done),
        TransferResult.BackedUp to stringResource(R.string.backup_done),
    )
    val resources = LocalContext.current.resources
    LaunchedEffect(result) {
        val r = result ?: return@LaunchedEffect
        snackbar.showSnackbar(
            when (r) {
                is TransferResult.Restored -> resources.getQuantityString(R.plurals.restore_done, r.count, r.count)
                is TransferResult.Failed -> r.reason
                else -> messages.getValue(r)
            },
        )
        viewModel.clearResult()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(R.string.currency))
            Column(Modifier.selectableGroup()) {
                SupportedCurrencies.all.forEach { c ->
                    ListItem(
                        headlineContent = {
                            Text(c.getDisplayName(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) })
                        },
                        supportingContent = { Text("${c.currencyCode} · ${c.getSymbol(Locale.getDefault())}") },
                        leadingContent = { RadioButton(selected = c == selected, onClick = null) },
                        modifier = Modifier.selectable(
                            selected = c == selected,
                            role = Role.RadioButton,
                            onClick = { viewModel.setCurrency(c) },
                        ),
                    )
                }
            }
            SectionTitle(stringResource(R.string.appearance))
            ListItem(
                headlineContent = { Text(stringResource(R.string.cat_mode)) },
                leadingContent = { Icon(painterResource(R.drawable.ic_paw), contentDescription = null) },
                trailingContent = { Switch(checked = catMode, onCheckedChange = null) },
                modifier = Modifier.toggleable(value = catMode, role = Role.Switch, onValueChange = viewModel::setCatMode),
            )
            SectionTitle(stringResource(R.string.data))
            ListItem(
                headlineContent = { Text(stringResource(R.string.export_csv)) },
                leadingContent = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                modifier = Modifier.clickable { csvLauncher.launch("purrsonal-finance-$today.csv") },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.back_up)) },
                leadingContent = { Icon(Icons.Outlined.Backup, contentDescription = null) },
                modifier = Modifier.clickable { backupLauncher.launch("purrsonal-finance-backup-$today.json") },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.restore)) },
                leadingContent = { Icon(Icons.Outlined.Restore, contentDescription = null) },
                modifier = Modifier.clickable { restoreLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
            )
        }
    }

    confirmRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text(stringResource(R.string.restore_title)) },
            text = { Text(stringResource(R.string.restore_text)) },
            confirmButton = {
                TextButton(onClick = { viewModel.restore(uri); confirmRestore = null }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}
