package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CounterMode
import com.example.model.SparePart
import com.example.model.UiState
import com.example.ui.components.RefCodeChip
import com.example.ui.formatAriary
import com.example.ui.formatCompactNumber
import com.example.ui.theme.LocalWorkshopColors
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle

@Composable
fun CounterScreen(
    partsState: UiState<List<SparePart>>,
    mode: CounterMode,
    cart: Map<String, Long>,
    isBusy: Boolean,
    onModeChange: (CounterMode) -> Unit,
    onUpdateQuantity: (String, Long) -> Unit,
    onClearCart: () -> Unit,
    onCommit: (note: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val workshop = LocalWorkshopColors.current

    val allParts = (partsState as? UiState.Success)?.data ?: emptyList()
    val filtered = remember(allParts, query, cart) {
        val q = query.trim()
        val matching = if (q.isEmpty()) {
            allParts
        } else {
            allParts.filter {
                it.name.contains(q, ignoreCase = true) || it.refCode.contains(q, ignoreCase = true)
            }
        }
        // Keep selected cart items pinned at top for easy review
        matching.sortedByDescending { (cart[it.id] ?: 0L) > 0L }
    }

    val cartEntries = remember(allParts, cart) {
        val byId = allParts.associateBy { it.id }
        cart.mapNotNull { (id, qty) ->
            val part = byId[id]
            if (part != null && qty > 0L) part to qty else null
        }
    }

    val totalUnits = cartEntries.sumOf { it.second }
    val totalValue = cartEntries.sumOf { (part, qty) ->
        val unit = if (mode == CounterMode.SALE) part.sellingPrice else part.purchasePrice
        qty * unit
    }
    val estimatedProfit = if (mode == CounterMode.SALE) {
        cartEntries.sumOf { (part, qty) -> qty * (part.sellingPrice - part.purchasePrice) }
    } else 0L

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == CounterMode.SALE,
                        onClick = { onModeChange(CounterMode.SALE) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("counter_mode_sale"),
                    ) {
                        Text(stringResource(R.string.counter_mode_sale))
                    }
                    SegmentedButton(
                        selected = mode == CounterMode.RESTOCK,
                        onClick = { onModeChange(CounterMode.RESTOCK) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("counter_mode_restock"),
                    ) {
                        Text(stringResource(R.string.counter_mode_restock))
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.counter_search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Fafao ny fikarohana")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("counter_search_input"),
                )
            }

            when (partsState) {
                UiState.Loading -> {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(partsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.id }) { part ->
                            val qtyInCart = cart[part.id] ?: 0L
                            val unitPrice = if (mode == CounterMode.SALE) part.sellingPrice else part.purchasePrice

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (qtyInCart > 0L) {
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RefCodeChip(part.refCode)
                                            Text(
                                                text = "Tahiry: ${formatCompactNumber(part.quantity)}",
                                                style = MonoSmallStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = part.name,
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = formatAriary(unitPrice),
                                            style = MonoMediumStyle,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (qtyInCart > 0L) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
                                                IconButton(
                                                    onClick = { onUpdateQuantity(part.id, -1L) },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .size(40.dp)
                                                        .testTag("counter_minus_${part.id}"),
                                                ) {
                                                    Icon(Icons.Outlined.Remove, contentDescription = "Ahena ny isany")
                                                }
                                            }
                                            Text(
                                                text = qtyInCart.toString(),
                                                style = MonoMediumStyle,
                                                modifier = Modifier.padding(horizontal = 6.dp),
                                            )
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondary,
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            IconButton(
                                                onClick = { onUpdateQuantity(part.id, 1L) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(40.dp)
                                                    .testTag("counter_plus_${part.id}"),
                                            ) {
                                                Icon(
                                                    Icons.Filled.Add,
                                                    contentDescription = "Ampidiro ${part.name}",
                                                    tint = MaterialTheme.colorScheme.onSecondary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sticky Checkout Footer when cart has items
            if (cartEntries.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Karazana ${cartEntries.size} • Isa $totalUnits",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = formatAriary(totalValue),
                                    style = MonoLargeStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (mode == CounterMode.SALE) {
                                    Text(
                                        text = "Tombony vinavinaina: +${formatAriary(estimatedProfit)}",
                                        style = MonoSmallStyle,
                                        color = workshop.healthy,
                                    )
                                }
                            }
                            TextButton(onClick = onClearCart) {
                                Text(stringResource(R.string.counter_clear))
                            }
                        }

                        OutlinedTextField(
                            value = note,
                            onValueChange = { if (it.length <= 200) note = it },
                            placeholder = { Text(stringResource(R.string.counter_note_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Button(
                            enabled = !isBusy,
                            onClick = {
                                onCommit(note)
                                note = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (mode == CounterMode.SALE) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("commit_counter_button"),
                        ) {
                            Icon(Icons.Outlined.PointOfSale, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (mode == CounterMode.SALE) {
                                    stringResource(R.string.counter_complete_sale)
                                } else {
                                    stringResource(R.string.counter_confirm_restock)
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
