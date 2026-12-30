package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InitialCatalog
import com.example.data.InventoryRepository
import com.example.data.ReceiptLineItem
import com.example.data.SaleReceipt
import com.example.model.MovementType
import com.example.model.SparePart
import com.example.model.StockMovement
import com.example.model.UiState
import com.example.ui.components.CsvImportDialog
import com.example.ui.formatAriary
import com.example.ui.theme.LocalWorkshopColors
import com.example.ui.theme.MonoMediumStyle

@Composable
fun LedgerScreen(
    partsState: UiState<List<SparePart>>,
    movementsState: UiState<List<StockMovement>>,
    isBusy: Boolean,
    onImportCsv: (String, onComplete: () -> Unit) -> Unit,
    onShowFullQr: () -> Unit,
    onOpenLinkImport: () -> Unit,
    onVoidMovement: (StockMovement) -> Unit,
    onReprintReceipt: (SaleReceipt) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val workshop = LocalWorkshopColors.current
    var showImportDialog by remember { mutableStateOf(false) }
    var movementToVoid by remember { mutableStateOf<StockMovement?>(null) }

    val movements = (movementsState as? UiState.Success)?.data ?: emptyList()
    val parts = (partsState as? UiState.Success)?.data ?: emptyList()

    val totalSalesRevenue = remember(movements) {
        movements.filter { it.movementType == MovementType.SALE }.sumOf { it.totalAmount }
    }
    val totalRestockSpend = remember(movements) {
        movements.filter { it.movementType == MovementType.RESTOCK }.sumOf { it.totalAmount }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ledger_title),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("ledger_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Paramètres",
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ledger_sales_total),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatAriary(totalSalesRevenue),
                                style = MonoMediumStyle,
                                color = workshop.healthy,
                            )
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ledger_restock_total),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatAriary(totalRestockSpend),
                                style = MonoMediumStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Spreadsheet CSV Import / Export Tools
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.ledger_csv_tools),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showImportDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_csv_import_button"),
                            ) {
                                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.ledger_import_csv), maxLines = 1)
                            }
                            Button(
                                enabled = parts.isNotEmpty(),
                                onClick = {
                                    val csv = InitialCatalog.exportCsv(parts)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_SUBJECT, "Tahiry Stock - Lisitry ny Entana CSV")
                                        putExtra(Intent.EXTRA_TEXT, csv)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Hizara ny lisitra CSV"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_csv_button"),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.ledger_export_csv), maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Share Link & QR Code Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.ledger_share_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.ledger_share_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                enabled = parts.isNotEmpty(),
                                onClick = onShowFullQr,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ledger_show_qr_button"),
                            ) {
                                Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.ledger_show_qr), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenLinkImport,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ledger_import_link_button"),
                            ) {
                                Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.ledger_import_link), maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Offline Storage Status Card
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = workshop.healthyContainer.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Storage,
                            contentDescription = null,
                            tint = workshop.healthy,
                            modifier = Modifier.size(32.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ledger_offline_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = workshop.healthy,
                            )
                            Text(
                                text = stringResource(R.string.ledger_offline_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.ledger_history_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            when (movementsState) {
                UiState.Loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = movementsState.message,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                is UiState.Success -> {
                    if (movements.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.ledger_empty_history),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    } else {
                        items(movements, key = { it.id }) { mov ->
                            val canVoid = (System.currentTimeMillis() - mov.createdAt) <= InventoryRepository.TWENTY_FOUR_HOURS_MILLIS
                            MovementRowCard(
                                movement = mov,
                                canVoidWithin24h = canVoid,
                                onVoidMovement = { movementToVoid = mov },
                                onReprintReceipt = {
                                    val qty = kotlin.math.abs(mov.quantityDelta).coerceAtLeast(1L)
                                    onReprintReceipt(
                                        SaleReceipt(
                                            receiptId = mov.id,
                                            createdAtMillis = mov.createdAt,
                                            items = listOf(
                                                ReceiptLineItem(
                                                    name = mov.partName,
                                                    quantity = qty,
                                                    unitPrice = mov.unitPrice,
                                                    unit = mov.unit,
                                                )
                                            ),
                                            note = mov.note,
                                        )
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        CsvImportDialog(
            isBusy = isBusy,
            onDismiss = { showImportDialog = false },
            onImport = { csv ->
                onImportCsv(csv) {
                    showImportDialog = false
                }
            },
        )
    }

    movementToVoid?.let { mov ->
        AlertDialog(
            onDismissRequest = { movementToVoid = null },
            title = { Text("Hamafa ity hetsika ity?") },
            text = {
                Text("Ho voafafa ny \"${mov.partName}\" (${mov.movementType.label}) ary haverina ho azy ny stock tao an-tahiry.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = workshop.danger,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    onClick = {
                        onVoidMovement(mov)
                        movementToVoid = null
                    },
                ) {
                    Text("Hamafa & Avereno Stock")
                }
            },
            dismissButton = {
                TextButton(onClick = { movementToVoid = null }) {
                    Text("Aoka ihany")
                }
            },
        )
    }
}
