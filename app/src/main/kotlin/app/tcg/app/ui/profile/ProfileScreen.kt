package app.tcg.app.ui.profile

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tcg.app.R
import app.tcg.app.data.backup.BackupStatus
import app.tcg.app.data.backup.BackupEncryption
import app.tcg.app.ui.card.LigaBatchPriceDialog
import app.tcg.app.ui.components.BreakdownRow
import app.tcg.app.ui.components.CollectionKeyNumbers
import app.tcg.app.ui.components.EmptyState
import app.tcg.app.ui.components.LoadingState
import app.tcg.app.ui.components.SectionHeader
import app.tcg.app.ui.components.TotalValueHero
import app.tcg.app.ui.components.conditionLabel
import app.tcg.app.ui.components.formatMoney
import app.tcg.app.ui.components.variantLabel
import app.tcg.core.domain.model.Money
import app.tcg.core.domain.stats.CollectionStats
import app.tcg.core.domain.stats.ProfitResult
import app.tcg.core.domain.stats.ProfitUnavailableReason
import app.tcg.core.domain.stats.StatBucket

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
    onScanClick: () -> Unit = {},
    onAccountClick: () -> Unit = {},
    onUpdatesClick: () -> Unit = {},
    syncAvailable: Boolean = true,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showEncryptionDialog by remember { mutableStateOf(false) }
    var showDisableEncryptionDialog by remember { mutableStateOf(false) }
    var newPassphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var importPassphrase by remember { mutableStateOf("") }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.onSuccess {
                viewModel.chooseBackupFolder(uri)
            }.onFailure {
                viewModel.reportBackupError("Não foi possível manter acesso à pasta escolhida. Selecione outra pasta.")
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { BackupEncryption.readBounded(it) }
                if (bytes != null) viewModel.previewImport(bytes)
            } catch (error: Exception) {
                viewModel.reportBackupError(error.message ?: "Não foi possível ler este arquivo.")
            }
        }
    }

    if (state.activePreview != null) {
        val summary = state.activePreview!!.summary
        AlertDialog(
            onDismissRequest = { viewModel.cancelPreview() },
            title = { Text(stringResource(R.string.profile_import_preview_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profile_import_preview_added, summary.added))
                    Text(stringResource(R.string.profile_import_preview_merged, summary.merged))
                    Text(stringResource(R.string.profile_import_preview_unchanged, summary.unchanged))
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmImport() }) {
                    Text(stringResource(R.string.profile_import_confirm))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewModel.cancelPreview() }) {
                    Text(stringResource(R.string.profile_import_cancel))
                }
            },
        )
    }

    if (state.importPasswordRequired) {
        AlertDialog(
            onDismissRequest = { importPassphrase = ""; viewModel.cancelEncryptedImport() },
            title = { Text(stringResource(R.string.profile_import_password_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profile_import_password_help))
                    OutlinedTextField(
                        value = importPassphrase,
                        onValueChange = { importPassphrase = it },
                        label = { Text(stringResource(R.string.profile_backup_password)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    state.previewError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.previewEncryptedImport(importPassphrase)
                    importPassphrase = ""
                }) { Text(stringResource(R.string.profile_import_password_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { importPassphrase = ""; viewModel.cancelEncryptedImport() }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (showEncryptionDialog) {
        AlertDialog(
            onDismissRequest = { showEncryptionDialog = false; newPassphrase = ""; confirmPassphrase = "" },
            title = { Text(stringResource(R.string.profile_backup_password_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profile_backup_password_help))
                    OutlinedTextField(
                        value = newPassphrase,
                        onValueChange = { newPassphrase = it },
                        label = { Text(stringResource(R.string.profile_backup_password)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        label = { Text(stringResource(R.string.profile_backup_password_confirm)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    if (confirmPassphrase.isNotEmpty() && newPassphrase != confirmPassphrase) {
                        Text(stringResource(R.string.profile_backup_password_mismatch), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newPassphrase.length >= 12 && newPassphrase == confirmPassphrase) {
                        viewModel.setBackupEncryptionPassphrase(newPassphrase)
                        newPassphrase = ""
                        confirmPassphrase = ""
                        showEncryptionDialog = false
                    }
                }, enabled = newPassphrase.length >= 12 && newPassphrase == confirmPassphrase) {
                    Text(stringResource(R.string.profile_backup_password_enable))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptionDialog = false; newPassphrase = ""; confirmPassphrase = "" }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (showDisableEncryptionDialog) {
        AlertDialog(
            onDismissRequest = { showDisableEncryptionDialog = false },
            title = { Text(stringResource(R.string.profile_backup_disable_title)) },
            text = { Text(stringResource(R.string.profile_backup_disable_help)) },
            confirmButton = {
                Button(onClick = {
                    viewModel.setBackupEncryptionPassphrase(null)
                    showDisableEncryptionDialog = false
                }) { Text(stringResource(R.string.profile_backup_encryption_disable)) }
            },
            dismissButton = {
                TextButton(onClick = { showDisableEncryptionDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    state.ligaBatchTargets?.let { targets ->
        LigaBatchPriceDialog(
            targets = targets,
            onQuoteFound = viewModel::saveLigaBatchQuote,
            onComplete = viewModel::finishLigaBatchRefresh,
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.profile_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (syncAvailable) {
                    OutlinedButton(
                        onClick = onAccountClick,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.account_title))
                    }
                }
                OutlinedButton(
                    onClick = onUpdatesClick,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.update_title))
                }
            }
        }
        item {
            BackupCard(
                status = state.backupStatus,
                encryptionEnabled = state.encryptionEnabled,
                importMessage = state.importMessage,
                previewError = state.previewError,
                onChooseFolder = { folderLauncher.launch(null) },
                onImportClick = { fileLauncher.launch(arrayOf("application/json", "*/*")) },
                onSetEncryption = { showEncryptionDialog = true },
                onDisableEncryption = { showDisableEncryptionDialog = true },
                onDismissMessages = { viewModel.dismissMessages() },
            )
        }
        item {
            CurrencyPreferenceCard(
                currentSource = state.priceSource,
                onSelectSource = viewModel::onPriceSourceSelected,
                refreshingPrices = state.refreshingPrices,
                refreshPricesMessage = state.refreshPricesMessage,
                onRefreshPrices = viewModel::refreshPrices,
            )
        }
        when {
            state.loading -> item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingState(stringResource(R.string.profile_loading))
                }
            }
            state.stats.totalCards == 0 -> item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Outlined.QrCodeScanner,
                        title = stringResource(R.string.profile_empty_title),
                        body = stringResource(R.string.profile_empty_body),
                        action = {
                            Button(onClick = onScanClick) {
                                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.profile_empty_action))
                            }
                        },
                    )
                }
            }
            else -> profileStatsItems(state.stats)
        }
    }
}

@Composable
private fun BackupCard(
    status: BackupStatus,
    encryptionEnabled: Boolean,
    importMessage: String?,
    previewError: String?,
    onChooseFolder: () -> Unit,
    onImportClick: () -> Unit,
    onSetEncryption: () -> Unit,
    onDisableEncryption: () -> Unit,
    onDismissMessages: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.profile_backup_section_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Text(
                text = stringResource(if (encryptionEnabled) R.string.profile_backup_encryption_on else R.string.profile_backup_encryption_off),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSetEncryption, modifier = Modifier.weight(1f)) {
                    Text(stringResource(if (encryptionEnabled) R.string.profile_backup_password_change else R.string.profile_backup_password_enable))
                }
                if (encryptionEnabled) {
                    TextButton(onClick = onDisableEncryption, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.profile_backup_encryption_disable))
                    }
                }
            }

            val statusText = when (status) {
                is BackupStatus.Unset -> stringResource(R.string.profile_backup_status_unset)
                is BackupStatus.Pending -> stringResource(R.string.profile_backup_status_pending)
                is BackupStatus.Current -> stringResource(R.string.profile_backup_status_current) + (status.warning?.let { " ($it)" } ?: "")
                is BackupStatus.Failed -> stringResource(R.string.profile_backup_status_failed, status.reason)
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (status is BackupStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onChooseFolder,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (status is BackupStatus.Unset) R.string.profile_backup_folder_choose else R.string.profile_backup_folder_change
                        ),
                    )
                }
                OutlinedButton(
                    onClick = onImportClick,
                    shape = MaterialTheme.shapes.small,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.profile_import_button))
                }
            }

            if (importMessage != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = importMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onDismissMessages) {
                            Text("OK")
                        }
                    }
                }
            }

            if (previewError != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.profile_import_error, previewError),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onDismissMessages) {
                            Text("OK")
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.profileStatsItems(stats: CollectionStats) {
        item {
            TotalValueHero(
                label = stringResource(R.string.profile_total_value),
                total = stats.totalValue,
                unpricedCards = stats.unpricedCards,
                totalCards = stats.totalCards,
            )
        }
        item { CollectionKeyNumbers(stats) }
        stats.investment?.let { investment ->
            item { InvestmentCard(investment.investedByCurrency, investment.profit) }
        }
        if (stats.byCondition.isNotEmpty()) {
            item {
                BreakdownSection(
                    title = stringResource(R.string.profile_breakdown_condition),
                    buckets = stats.byCondition,
                    totalCards = stats.totalCards,
                ) { conditionLabel(it) }
            }
        }
        if (stats.byVariant.isNotEmpty()) {
            item {
                BreakdownSection(
                    title = stringResource(R.string.profile_breakdown_variant),
                    buckets = stats.byVariant,
                    totalCards = stats.totalCards,
                ) { variantLabel(it) }
            }
        }
        if (stats.byRarity.isNotEmpty()) {
            item {
                BreakdownSection(
                    title = stringResource(R.string.profile_breakdown_rarity),
                    buckets = stats.byRarity,
                    totalCards = stats.totalCards,
                ) { rarity -> rarity ?: stringResource(R.string.profile_rarity_unknown) }
            }
        }
}

@Composable
private fun InvestmentCard(invested: List<Money>, profit: ProfitResult) {
    val availableProfit = (profit as? ProfitResult.Available)?.amount
    val isProfit = (availableProfit?.amount ?: 0.0) >= 0.0
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            invested.forEach { amount ->
                MoneyRow(
                    label = stringResource(R.string.profile_invested_currency, amount.currency.name),
                    value = amount,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                )
            }
            when (profit) {
                is ProfitResult.Available -> MoneyRow(
                    label = stringResource(if (isProfit) R.string.profile_profit else R.string.profile_loss),
                    value = availableProfit,
                    valueColor = if (isProfit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                )
                is ProfitResult.Unavailable -> Text(
                    text = stringResource(profit.reason.toStringResource()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun ProfitUnavailableReason.toStringResource(): Int = when (this) {
    ProfitUnavailableReason.INCOMPLETE_PURCHASE_RECORDS -> R.string.profile_profit_incomplete
    ProfitUnavailableReason.MIXED_PURCHASE_CURRENCIES -> R.string.profile_profit_mixed_currencies
    ProfitUnavailableReason.PURCHASE_CURRENCY_DIFFERS_FROM_MARKET -> R.string.profile_profit_currency_mismatch
    ProfitUnavailableReason.MISSING_MARKET_QUOTES -> R.string.profile_profit_missing_quotes
}

@Composable
private fun MoneyRow(label: String, value: Money?, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = formatMoney(value) ?: stringResource(R.string.common_no_price),
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
        )
    }
}

@Composable
private fun <K> BreakdownSection(
    title: String,
    buckets: List<StatBucket<K>>,
    totalCards: Int,
    label: @Composable (K) -> String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                buckets.forEach { bucket ->
                    BreakdownRow(
                        label = label(bucket.key),
                        count = bucket.count,
                        share = if (totalCards > 0) bucket.count.toFloat() / totalCards else 0f,
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CurrencyPreferenceCard(
    currentSource: app.tcg.core.domain.model.PriceSource,
    onSelectSource: (app.tcg.core.domain.model.PriceSource) -> Unit,
    refreshingPrices: Boolean = false,
    refreshPricesMessage: String? = null,
    onRefreshPrices: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.currency_preference_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.currency_preference_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.FilterChip(
                    selected = currentSource == app.tcg.core.domain.model.PriceSource.LIGAPOKEMON,
                    onClick = { onSelectSource(app.tcg.core.domain.model.PriceSource.LIGAPOKEMON) },
                    label = { Text("R$ (Liga)") },
                )
                androidx.compose.material3.FilterChip(
                    selected = currentSource == app.tcg.core.domain.model.PriceSource.JORANDA,
                    onClick = { onSelectSource(app.tcg.core.domain.model.PriceSource.JORANDA) },
                    label = { Text("R$ (Jornada)") },
                )
                androidx.compose.material3.FilterChip(
                    selected = currentSource == app.tcg.core.domain.model.PriceSource.TCGPLAYER,
                    onClick = { onSelectSource(app.tcg.core.domain.model.PriceSource.TCGPLAYER) },
                    label = { Text("US$") },
                )
                androidx.compose.material3.FilterChip(
                    selected = currentSource == app.tcg.core.domain.model.PriceSource.CARDMARKET,
                    onClick = { onSelectSource(app.tcg.core.domain.model.PriceSource.CARDMARKET) },
                    label = { Text("€") },
                )
            }
            androidx.compose.material3.OutlinedButton(
                onClick = onRefreshPrices,
                enabled = !refreshingPrices,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (refreshingPrices) "Atualizando preços…" else "Atualizar preços agora")
            }
            refreshPricesMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

