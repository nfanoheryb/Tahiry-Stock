package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ProductionQuantityLimits
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MovementType
import com.example.model.SparePart
import com.example.model.StockMovement
import com.example.model.UiState
import com.example.model.categoryDisplayLabel
import com.example.ui.formatAriary
import com.example.ui.formatCompactNumber
import com.example.ui.formatSignedDelta
import com.example.ui.formatTimestamp
import com.example.ui.theme.LocalWorkshopColors
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import com.example.viewmodel.InventoryOverviewStats
import com.example.viewmodel.StockFilter

@Composable
fun OverviewScreen(
    shopName: String,
    isOnline: Boolean,
    isSyncing: Boolean,
    partsState: UiState<List<SparePart>>,
    stats: InventoryOverviewStats?,
    movementsState: UiState<List<StockMovement>>,
    totalExpenses: Long,
    onAlertClick: (StockFilter) -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenQrShare: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLedger: () -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val workshop = LocalWorkshopColors.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (partsState) {
            UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = partsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            is UiState.Success -> {
                val recentMovements = (movementsState as? UiState.Success)?.data?.take(5).orEmpty()
                LazyColumn(
                    modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = shopName.ifBlank { stringResource(R.string.overview_title) },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Surface(
                                    color = if (isOnline) workshop.healthyContainer else workshop.warningContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .clickable(enabled = !isSyncing, onClick = onSyncNow)
                                        .testTag("overview_sync_badge"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                            contentDescription = "Sync Gmail izao",
                                            tint = if (isOnline) workshop.healthy else workshop.warning,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = when {
                                                isSyncing -> "SYNC..."
                                                isOnline -> "ONLINE • GMAIL SYNC"
                                                else -> "OFFLINE • AN-FINDAY"
                                            },
                                            style = MonoSmallStyle,
                                            color = if (isOnline) workshop.healthy else workshop.warning,
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    IconButton(
                                        onClick = onOpenQrShare,
                                        modifier = Modifier.testTag("overview_qr_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.QrCode2,
                                            contentDescription = stringResource(R.string.ledger_show_qr),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    IconButton(
                                        onClick = onOpenSettings,
                                        modifier = Modifier.testTag("overview_settings_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Settings,
                                            contentDescription = "Paramètres",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (stats != null) {
                        item {
                            HeroValuationCard(stats = stats)
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenExpenses)
                                    .testTag("overview_expenses_card"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        color = workshop.warningContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Payments,
                                                contentDescription = null,
                                                tint = workshop.warning,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.overview_expenses_total),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = formatAriary(totalExpenses),
                                            style = MonoMediumStyle,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        val netProfit = stats.realizedSalesProfit - totalExpenses
                                        Text(
                                            text = "Tombony madio (- Fandaniana): ${formatAriary(netProfit)}",
                                            style = MonoSmallStyle,
                                            color = if (netProfit >= 0L) workshop.healthy else workshop.danger,
                                        )
                                        Text(
                                            text = if (stats.salesCapitalReturned > 0L) {
                                                "Capitale voatahiry: ${formatAriary(stats.salesCapitalReturned)} (tsy nanalana)"
                                            } else {
                                                "Tsy misorina amin'ny capitale"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = stringResource(R.string.nav_expenses),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                text = stringResource(R.string.overview_alerts_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AlertStatTile(
                                        title = stringResource(R.string.overview_alert_negative),
                                        count = stats.negativeCount,
                                        icon = Icons.Outlined.ErrorOutline,
                                        tint = workshop.danger,
                                        container = workshop.dangerContainer,
                                        onClick = { onAlertClick(StockFilter.NEGATIVE) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("alert_negative_tile"),
                                    )
                                    AlertStatTile(
                                        title = stringResource(R.string.overview_alert_out),
                                        count = stats.outOfStockCount,
                                        icon = Icons.Outlined.ProductionQuantityLimits,
                                        tint = workshop.danger,
                                        container = workshop.dangerContainer,
                                        onClick = { onAlertClick(StockFilter.LOW_OR_OUT) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("alert_out_tile"),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AlertStatTile(
                                        title = stringResource(R.string.overview_alert_low),
                                        count = stats.lowStockCount,
                                        icon = Icons.Outlined.Inventory2,
                                        tint = workshop.warning,
                                        container = workshop.warningContainer,
                                        onClick = { onAlertClick(StockFilter.LOW_OR_OUT) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("alert_low_tile"),
                                    )
                                    AlertStatTile(
                                        title = stringResource(R.string.overview_alert_margin),
                                        count = stats.pricingAlertCount,
                                        icon = Icons.Outlined.WarningAmber,
                                        tint = workshop.warning,
                                        container = workshop.warningContainer,
                                        onClick = { onAlertClick(StockFilter.MARGIN_ALERT) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("alert_margin_tile"),
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.overview_categories_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    stats.categoryTotals.forEach { cat ->
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = "${categoryDisplayLabel(cat.category)} (${cat.skuCount})",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = formatAriary(cat.totalCostValue),
                                                    style = MonoSmallStyle,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { cat.fractionOfTotal },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(4.dp)),
                                                color = MaterialTheme.colorScheme.secondary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.overview_recent_activity),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            TextButton(onClick = onOpenLedger) {
                                Text(stringResource(R.string.overview_view_all))
                            }
                        }
                    }

                    if (recentMovements.isEmpty()) {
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
                        items(recentMovements, key = { it.id }) { mov ->
                            MovementRowCard(mov)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroValuationCard(stats: InventoryOverviewStats) {
    val workshop = LocalWorkshopColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(workshop.heroStart, workshop.heroEnd)
                    )
                )
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.overview_hero_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = workshop.onHeroMuted,
                    )
                    Text(
                        text = formatAriary(stats.totalCostValue),
                        style = MonoLargeStyle,
                        color = workshop.onHero,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HeroMiniStat(
                        label = stringResource(R.string.overview_retail_value),
                        value = formatAriary(stats.totalRetailValue),
                        modifier = Modifier.weight(1f),
                    )
                    HeroMiniStat(
                        label = stringResource(R.string.overview_projected_profit),
                        value = "+${formatAriary(stats.projectedProfit)}",
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HeroMiniStat(
                        label = stringResource(R.string.overview_total_skus),
                        value = formatCompactNumber(stats.totalSkus.toLong()),
                        modifier = Modifier.weight(1f),
                    )
                    HeroMiniStat(
                        label = stringResource(R.string.overview_total_units),
                        value = formatCompactNumber(stats.totalUnits),
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HeroMiniStat(
                        label = "Tombony (%)",
                        value = String.format(java.util.Locale.US, "+%.1f%%", stats.profitMarginPercent),
                        modifier = Modifier.weight(1f),
                    )
                    HeroMiniStat(
                        label = "Mitombo mitaha lafo",
                        value = String.format(java.util.Locale.US, "%.1f%%", stats.soldGrowthPercent),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val workshop = LocalWorkshopColors.current
    Surface(
        color = Color.White.copy(alpha = 0.11f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = workshop.onHeroMuted,
            )
            Text(
                text = value,
                style = MonoMediumStyle,
                color = workshop.onHero,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun AlertStatTile(
    title: String,
    count: Int,
    icon: ImageVector,
    tint: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = container,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column {
                Text(
                    text = count.toString(),
                    style = MonoLargeStyle.copy(fontSize = MonoMediumStyle.fontSize * 1.35f),
                    color = if (count > 0) tint else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun MovementRowCard(
    movement: StockMovement,
    canVoidWithin24h: Boolean = false,
    onVoidMovement: (() -> Unit)? = null,
    onReprintReceipt: (() -> Unit)? = null,
) {
    val workshop = LocalWorkshopColors.current
    val isSale = movement.movementType == MovementType.SALE
    val badgeBg = if (isSale) workshop.healthyContainer else MaterialTheme.colorScheme.primaryContainer
    val badgeFg = if (isSale) workshop.healthy else MaterialTheme.colorScheme.onPrimaryContainer

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSale) Icons.Outlined.Sell else Icons.AutoMirrored.Outlined.TrendingUp,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = movement.partName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val subtitle = buildString {
                        append(movement.movementType.label)
                        append(" • ")
                        append(formatTimestamp(movement.createdAt))
                        if (movement.note.isNotBlank()) {
                            append(" • ")
                            append(movement.note)
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${formatSignedDelta(movement.quantityDelta)} ${movement.displayUnit}",
                        style = MonoMediumStyle,
                        color = if (movement.quantityDelta < 0L) workshop.danger else workshop.healthy,
                    )
                    Text(
                        text = formatAriary(movement.totalAmount),
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (onReprintReceipt != null || onVoidMovement != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isSale && onReprintReceipt != null) {
                        TextButton(onClick = onReprintReceipt) {
                            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Resia 57mm")
                        }
                    }
                    if (onVoidMovement != null) {
                        if (canVoidWithin24h) {
                            TextButton(onClick = onVoidMovement) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = workshop.danger,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.size(4.dp))
                                Text("Fafao (<24h)", color = workshop.danger)
                            }
                        } else {
                            Text(
                                text = "Tsy azo fafana (>24h)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
