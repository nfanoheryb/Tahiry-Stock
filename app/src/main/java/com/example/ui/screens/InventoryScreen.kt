package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ShareLinkHelper
import com.example.model.MovementType
import com.example.model.PartCategory
import com.example.model.ShopType
import com.example.model.SparePart
import com.example.model.UiState
import com.example.model.categoryDisplayLabel
import com.example.ui.components.PartDetailContent
import com.example.ui.components.PartEditorSheet
import com.example.ui.components.QrShareDialog
import com.example.ui.components.RefCodeChip
import com.example.ui.components.StockStatusBadge
import com.example.ui.formatAriary
import com.example.ui.theme.LocalWorkshopColors
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import com.example.viewmodel.SortOption
import com.example.viewmodel.StockFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    partsState: UiState<List<SparePart>>,
    filteredParts: List<SparePart>,
    searchQuery: String,
    selectedFilter: StockFilter,
    selectedCategory: PartCategory?,
    sortOption: SortOption,
    shopType: ShopType = ShopType.GENERAL,
    isBusy: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (StockFilter) -> Unit,
    onSelectCategory: (PartCategory?) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onQuickAdjust: (SparePart, Long, MovementType) -> Unit,
    onSavePart: (
        existingId: String?,
        refCode: String,
        name: String,
        category: String,
        quantity: Long,
        purchasePrice: Long,
        sellingPrice: Long,
        threshold: Long,
        unit: String,
        onComplete: () -> Unit,
    ) -> Unit,
    onDeletePart: (SparePart, onComplete: () -> Unit) -> Unit,
    onAddToCart: (SparePart) -> Unit,
    onLoadEpicerieStarter: () -> Unit = {},
    onLoadSparePartsStarter: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var inspectedPartId by remember { mutableStateOf<String?>(null) }
    var editingPart by remember { mutableStateOf<SparePart?>(null) }
    var qrSharePart by remember { mutableStateOf<SparePart?>(null) }
    var showNewPartEditor by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val allParts = (partsState as? UiState.Success)?.data ?: emptyList()
    val categoryChips = remember(shopType, allParts) {
        val base = PartCategory.categoriesFor(shopType)
        val present = allParts.map { PartCategory.fromLabel(it.category) }.distinct()
        (base + present).distinct()
    }
    val inspectedPart = remember(allParts, inspectedPartId) {
        allParts.firstOrNull { it.id == inspectedPartId }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    // Search + Sort Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text(stringResource(R.string.inventory_search_hint)) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Outlined.Clear, contentDescription = "Fafao ny fikarohana")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("inventory_search_input"),
                        )

                        Box {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                tonalElevation = 1.dp,
                            ) {
                                IconButton(
                                    onClick = { sortMenuExpanded = true },
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("inventory_sort_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Sort,
                                        contentDescription = "Alaharo ny tahiry",
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                            ) {
                                SortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                color = if (option == sortOption) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        },
                                        onClick = {
                                            onSelectSort(option)
                                            sortMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Filter & Category Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StockFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter && selectedCategory == null,
                                onClick = {
                                    onSelectFilter(filter)
                                    if (filter == StockFilter.ALL) onSelectCategory(null)
                                },
                                label = { Text(filter.label) },
                            )
                        }
                        categoryChips.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    if (selectedCategory == cat) {
                                        onSelectCategory(null)
                                    } else {
                                        onSelectCategory(cat)
                                    }
                                },
                                label = { Text(cat.displayNameMg) },
                            )
                        }
                    }

                    // Result Count Bar
                    Text(
                        text = "Entana ${filteredParts.size} miseho",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                    )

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
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (filteredParts.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(28.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(56.dp),
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    if (allParts.isEmpty()) {
                                        Text(
                                            text = "Mbola foana ny tahirinao",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Mety amin'ny karazam-pivarotana rehetra: Épicerie (siramamy, menaka, savony), kojakoja, akanjo, sns. Azonao ampidirina ny entanao voalohany na misafidy ohatra.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(16.dp))
                                        Button(
                                            enabled = !isBusy,
                                            onClick = { showNewPartEditor = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("empty_add_part_button"),
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Manampy Entana Vaovao")
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        OutlinedButton(
                                            enabled = !isBusy,
                                            onClick = onLoadEpicerieStarter,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("load_epicerie_starter_button"),
                                        ) {
                                            Text("Ohatra Épicerie (Siramamy, Menaka, Savony...)")
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        TextButton(
                                            enabled = !isBusy,
                                            onClick = onLoadSparePartsStarter,
                                            modifier = Modifier.testTag("load_spare_parts_starter_button"),
                                        ) {
                                            Text("Ohatra Kojakoja (Velo/Moto)")
                                        }
                                    } else {
                                        Text(
                                            text = stringResource(R.string.inventory_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.inventory_empty_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        TextButton(
                                            onClick = {
                                                onSearchChange("")
                                                onSelectFilter(StockFilter.ALL)
                                                onSelectCategory(null)
                                            }
                                        ) {
                                            Text(stringResource(R.string.inventory_reset_filters))
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = 96.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(filteredParts, key = { it.id }) { part ->
                                        SparePartCard(
                                            part = part,
                                            isSelected = isExpanded && part.id == inspectedPart?.id,
                                            onClick = { inspectedPartId = part.id },
                                            onQuickSell = { onQuickAdjust(part, -1L, MovementType.SALE) },
                                            onQuickRestock = { onQuickAdjust(part, 1L, MovementType.RESTOCK) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Expanded Side-by-Side Detail Pane on Tablets/Foldables
                if (isExpanded && inspectedPart != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .width(380.dp)
                            .fillMaxHeight(),
                    ) {
                        PartDetailContent(
                            part = inspectedPart,
                            onQuickAdjust = { delta, type -> onQuickAdjust(inspectedPart, delta, type) },
                            onEdit = { editingPart = inspectedPart },
                            onDelete = {
                                onDeletePart(inspectedPart) {
                                    inspectedPartId = null
                                }
                            },
                            onAddToCart = { onAddToCart(inspectedPart) },
                            onShareQr = { qrSharePart = inspectedPart },
                        )
                    }
                }
            }

            FloatingActionButton(
                onClick = { showNewPartEditor = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_part_fab"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(stringResource(R.string.inventory_add_part))
                }
            }
        }

        // Compact/Medium Modal Detail Sheet
        if (!isExpanded && inspectedPart != null) {
            val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { inspectedPartId = null },
                sheetState = detailSheetState,
            ) {
                PartDetailContent(
                    part = inspectedPart,
                    onQuickAdjust = { delta, type -> onQuickAdjust(inspectedPart, delta, type) },
                    onEdit = {
                        val target = inspectedPart
                        inspectedPartId = null
                        editingPart = target
                    },
                    onDelete = {
                        onDeletePart(inspectedPart) {
                            inspectedPartId = null
                        }
                    },
                    onAddToCart = {
                        val target = inspectedPart
                        inspectedPartId = null
                        onAddToCart(target)
                    },
                    onShareQr = {
                        val target = inspectedPart
                        inspectedPartId = null
                        qrSharePart = target
                    },
                )
            }
        }
    }

    if (showNewPartEditor || editingPart != null) {
        val current = editingPart
        PartEditorSheet(
            existingPart = current,
            shopType = shopType,
            isBusy = isBusy,
            onDismiss = {
                showNewPartEditor = false
                editingPart = null
            },
            onSave = { ref, name, cat, qty, buy, sell, threshold, unit ->
                onSavePart(current?.id, ref, name, cat, qty, buy, sell, threshold, unit) {
                    showNewPartEditor = false
                    editingPart = null
                }
            },
        )
    }

    qrSharePart?.let { part ->
        val shareLink = remember(part) { ShareLinkHelper.buildSinglePartLink(part) }
        val qrContent = remember(part) { ShareLinkHelper.generatePartShareQrText(part) }
        val isSummary = !qrContent.startsWith("${ShareLinkHelper.SCHEME}://", ignoreCase = true)
        val subtitle = buildString {
            if (part.refCode.isNotBlank()) {
                append("n° ${part.refCode} • ")
            }
            append("Stock: ${part.quantity} ${part.displayUnit} • ${formatAriary(part.sellingPrice)}/${part.displayUnit}")
        }
        QrShareDialog(
            title = part.name,
            subtitle = subtitle,
            qrContent = qrContent,
            shareLink = shareLink,
            isSummaryQr = isSummary,
            onDismiss = { qrSharePart = null },
        )
    }
}

@Composable
private fun SparePartCard(
    part: SparePart,
    isSelected: Boolean,
    onClick: () -> Unit,
    onQuickSell: () -> Unit,
    onQuickRestock: () -> Unit,
) {
    val workshop = LocalWorkshopColors.current
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("part_card_${part.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RefCodeChip(part.refCode)
                        Text(
                            text = categoryDisplayLabel(part.category),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (part.hasPricingAlert) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Fampitandremana vidiny",
                                tint = workshop.warning,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = part.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                StockStatusBadge(part = part)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    PriceColumn(
                        label = stringResource(R.string.label_buy_short),
                        value = formatAriary(part.purchasePrice),
                    )
                    PriceColumn(
                        label = stringResource(R.string.label_sell_short),
                        value = formatAriary(part.sellingPrice),
                        highlight = true,
                    )
                    PriceColumn(
                        label = stringResource(R.string.label_total_short),
                        value = formatAriary(part.totalCostValue),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        IconButton(
                            onClick = onQuickSell,
                            modifier = Modifier.testTag("quick_sell_${part.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "Varotra haingana 1 ${part.name}",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        IconButton(
                            onClick = onQuickRestock,
                            modifier = Modifier.testTag("quick_restock_${part.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Ampiana haingana 1 ${part.name}",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceColumn(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoMediumStyle.copy(fontSize = MonoSmallStyle.fontSize),
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
