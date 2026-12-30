package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InitialCatalog
import com.example.data.ShareLinkHelper
import java.util.UUID
import com.example.model.MovementType
import com.example.model.PartCategory
import com.example.model.ProductUnit
import com.example.model.ShopType
import com.example.model.SparePart
import com.example.model.StockStatus
import com.example.model.categoryDisplayLabel
import com.example.ui.formatAriary
import com.example.ui.formatCompactNumber
import com.example.ui.theme.LocalWorkshopColors
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle

@Composable
fun StockStatusBadge(part: SparePart, modifier: Modifier = Modifier) {
    val workshop = LocalWorkshopColors.current
    val unitSuffix = part.displayUnit
    val (bg, fg, label) = when (part.stockStatus) {
        StockStatus.NEGATIVE -> Triple(
            workshop.dangerContainer,
            workshop.danger,
            "${formatCompactNumber(part.quantity)} $unitSuffix tsy ampy"
        )
        StockStatus.OUT_OF_STOCK -> Triple(
            workshop.dangerContainer,
            workshop.danger,
            "Lany stock"
        )
        StockStatus.LOW_STOCK -> Triple(
            workshop.warningContainer,
            workshop.warning,
            "${formatCompactNumber(part.quantity)} $unitSuffix sisa"
        )
        StockStatus.HEALTHY -> Triple(
            workshop.healthyContainer,
            workshop.healthy,
            "${formatCompactNumber(part.quantity)} $unitSuffix"
        )
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MonoSmallStyle,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun RefCodeChip(refCode: String, modifier: Modifier = Modifier) {
    if (refCode.isBlank()) return
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
    ) {
        Text(
            text = "n° $refCode",
            style = MonoSmallStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun PartDetailContent(
    part: SparePart,
    onQuickAdjust: (Long, MovementType) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddToCart: (() -> Unit)? = null,
    onShareQr: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val workshop = LocalWorkshopColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRestockDialog by remember { mutableStateOf(false) }
    var restockQtyText by remember { mutableStateOf("10") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RefCodeChip(part.refCode)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = categoryDisplayLabel(part.category),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = part.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(8.dp))
            StockStatusBadge(part = part)
        }

        if (part.hasPricingAlert) {
            Surface(
                color = workshop.warningContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = workshop.warning,
                    )
                    Text(
                        text = if (part.sellingPrice <= 0L) {
                            "Tsy mbola misy vidiny ivarotana (0 Ar). Apetraho aloha ny vidiny alohan'ny hivarotana."
                        } else {
                            "Ny vidiny ivarotana (${formatAriary(part.sellingPrice)}) dia ambany noho ny vidiny ividianana (${formatAriary(part.purchasePrice)})."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = workshop.warning,
                    )
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricRow(
                    label = stringResource(R.string.part_detail_stock),
                    value = "${formatCompactNumber(part.quantity)} ${part.displayUnit}",
                    highlight = true,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                MetricRow(
                    label = stringResource(R.string.part_detail_buy_price),
                    value = "${formatAriary(part.purchasePrice)}/${part.displayUnit}",
                )
                MetricRow(
                    label = stringResource(R.string.part_detail_sell_price),
                    value = "${formatAriary(part.sellingPrice)}/${part.displayUnit}",
                )
                MetricRow(
                    label = stringResource(R.string.part_detail_unit_margin),
                    value = if (part.sellingPrice > 0L) {
                        val prefix = if (part.unitMargin >= 0L) "+" else ""
                        "$prefix${formatAriary(part.unitMargin)}"
                    } else "—",
                    valueColor = when {
                        part.sellingPrice <= 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                        part.unitMargin > 0L -> workshop.healthy
                        else -> workshop.danger
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                MetricRow(
                    label = stringResource(R.string.part_detail_total_cost),
                    value = formatAriary(part.totalCostValue),
                    highlight = true,
                )
            }
        }

        Text(
            text = stringResource(R.string.part_detail_quick_actions),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { onQuickAdjust(-1L, MovementType.SALE) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("detail_sell_one_button"),
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.part_action_sell_one), maxLines = 1)
            }

            OutlinedButton(
                onClick = { onQuickAdjust(1L, MovementType.RESTOCK) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("detail_restock_one_button"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.part_action_restock_one), maxLines = 1)
            }

            OutlinedButton(
                onClick = { onQuickAdjust(5L, MovementType.RESTOCK) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("detail_restock_five_button"),
            ) {
                Text(stringResource(R.string.part_action_restock_five), maxLines = 1)
            }
        }

        if (onAddToCart != null) {
            Button(
                onClick = onAddToCart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("detail_add_to_cart_button"),
            ) {
                Icon(Icons.Outlined.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ampidiro anaty Harona (Varotra)")
            }
        }

        OutlinedButton(
            onClick = { showRestockDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("detail_custom_restock_button"),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Ampiana stock (entana tonga)")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onEdit,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("detail_edit_button"),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.part_action_edit))
            }

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("detail_delete_button"),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.part_action_delete))
            }
        }

        if (onShareQr != null) {
            OutlinedButton(
                onClick = onShareQr,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("detail_share_qr_button"),
            ) {
                Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.part_action_share_qr))
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.part_delete_confirm_title)) },
            text = { Text("${part.name}: ${stringResource(R.string.part_delete_confirm_body)}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("confirm_delete_part_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_confirm_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showRestockDialog) {
        AlertDialog(
            onDismissRequest = { showRestockDialog = false },
            title = { Text("Entana tonga (+ Stock)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${part.name} (Stock izao: ${formatCompactNumber(part.quantity)} ${part.displayUnit})",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = restockQtyText,
                        onValueChange = { restockQtyText = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Isan'ny entana tonga (${part.displayUnit})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_restock_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = (restockQtyText.toLongOrNull() ?: 0L) > 0L,
                    onClick = {
                        val qty = restockQtyText.toLongOrNull() ?: 0L
                        if (qty > 0L) {
                            onQuickAdjust(qty, MovementType.RESTOCK)
                        }
                        showRestockDialog = false
                    },
                    modifier = Modifier.testTag("confirm_custom_restock_button"),
                ) {
                    Text("Ampidirina")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestockDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun MetricRow(
    label: String,
    value: String,
    highlight: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = if (highlight) MonoLargeStyle.copy(fontSize = MonoMediumStyle.fontSize * 1.2f) else MonoMediumStyle,
            color = valueColor,
            fontWeight = FontWeight.Bold,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PartEditorSheet(
    existingPart: SparePart?,
    shopType: ShopType = ShopType.GENERAL,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        refCode: String,
        name: String,
        category: String,
        quantity: Long,
        purchasePrice: Long,
        sellingPrice: Long,
        lowStockThreshold: Long,
        unit: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun randomPartQrCode(): String =
        "TS-${UUID.randomUUID().toString().replace("-", "").take(6).uppercase()}"

    var refCode by remember(existingPart) {
        mutableStateOf(
            if (existingPart != null) existingPart.refCode
            else randomPartQrCode()
        )
    }
    var showQrScanner by remember { mutableStateOf(false) }
    var name by remember(existingPart) { mutableStateOf(existingPart?.name ?: "") }
    val defaultCategory = remember(shopType) {
        when (shopType) {
            ShopType.EPICERIE -> PartCategory.GROCERY_STAPLE
            ShopType.SPARE_PARTS -> PartCategory.OTHER
            ShopType.GENERAL -> PartCategory.GENERAL_GOODS
        }
    }
    var selectedCategory by remember(existingPart, defaultCategory) {
        mutableStateOf(
            if (existingPart != null) PartCategory.fromLabel(existingPart.category)
            else defaultCategory
        )
    }
    var selectedUnit by remember(existingPart) {
        mutableStateOf(
            ProductUnit.normalize(existingPart?.unit ?: ProductUnit.PIECE.code)
        )
    }
    val categoryOptions = remember(shopType, selectedCategory) {
        val base = PartCategory.categoriesFor(shopType)
        if (selectedCategory in base) base else base + selectedCategory
    }
    var qtyText by remember(existingPart) { mutableStateOf((existingPart?.quantity ?: 0L).toString()) }
    var buyText by remember(existingPart) { mutableStateOf((existingPart?.purchasePrice ?: 0L).toString()) }
    var sellText by remember(existingPart) { mutableStateOf((existingPart?.sellingPrice ?: 0L).toString()) }
    var thresholdText by remember(existingPart) { mutableStateOf((existingPart?.lowStockThreshold ?: 5L).toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val liveQrValue = remember(refCode, name, existingPart) {
        refCode.trim().ifBlank { existingPart?.id ?: name.trim() }
    }
    val liveQrBitmap = remember(liveQrValue) {
        if (liveQrValue.isNotBlank()) ShareLinkHelper.generateQrBitmap(liveQrValue, sizePx = 360) else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (existingPart == null) {
                    stringResource(R.string.editor_title_new)
                } else {
                    stringResource(R.string.editor_title_edit)
                },
                style = MaterialTheme.typography.headlineSmall,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = refCode,
                    onValueChange = { if (it.length <= 40) refCode = it },
                    label = { Text("QR / n°") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.42f)
                        .testTag("editor_ref_input"),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 120) name = it },
                    label = { Text(stringResource(R.string.field_part_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.58f)
                        .testTag("editor_name_input"),
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (liveQrBitmap != null) {
                        Image(
                            bitmap = liveQrBitmap.asImageBitmap(),
                            contentDescription = "QR Code entana",
                            modifier = Modifier
                                .size(76.dp)
                                .background(Color.White, RoundedCornerShape(8.dp))
                                .padding(4.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .background(Color.White, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "QR Code entana (mandeha ho azy)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = liveQrValue.ifBlank { "Tsy mbola misy kaody" },
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { refCode = randomPartQrCode() },
                                modifier = Modifier.testTag("editor_regenerate_qr_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Hamorona QR vaovao",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { showQrScanner = true },
                                modifier = Modifier.testTag("editor_scan_qr_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCodeScanner,
                                    contentDescription = "Scan QR/Code-barres",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.field_category),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categoryOptions.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.displayNameMg, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            Text(
                text = stringResource(R.string.field_unit),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ProductUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = selectedUnit == unit.code,
                        onClick = { selectedUnit = unit.code },
                        label = { Text(unit.labelMg, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Stock ($selectedUnit)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_qty_input"),
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text(stringResource(R.string.field_threshold)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_threshold_input"),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = buyText,
                    onValueChange = { buyText = it },
                    label = { Text("Vidiny ivid. (Ar/$selectedUnit)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_buy_input"),
                )
                OutlinedTextField(
                    value = sellText,
                    onValueChange = { sellText = it },
                    label = { Text("Vidiny ivar. (Ar/$selectedUnit)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_sell_input"),
                )
            }

            validationError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(50.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    enabled = !isBusy,
                    onClick = {
                        val cleanName = name.trim()
                        val qty = qtyText.trim().toLongOrNull()
                        val buy = buyText.trim().toLongOrNull()
                        val sell = sellText.trim().toLongOrNull()
                        val threshold = thresholdText.trim().toLongOrNull()
                        when {
                            cleanName.isEmpty() -> validationError = "Tsy maintsy asiana anarana ny entana."
                            qty == null || qty < -100000L || qty > 10000000L ->
                                validationError = "Ampidiro ny isany marina (-100,000 hatramin'ny 10,000,000)."
                            buy == null || buy < 0L ->
                                validationError = "Ny vidiny ividianana dia tsy maintsy 0 na mihoatra."
                            sell == null || sell < 0L ->
                                validationError = "Ny vidiny ivarotana dia tsy maintsy 0 na mihoatra."
                            threshold == null || threshold < 0L || threshold > 10000L ->
                                validationError = "Ny fetra dia 0 hatramin'ny 10,000."
                            else -> {
                                validationError = null
                                val finalRef = refCode.trim().ifBlank { randomPartQrCode() }
                                onSave(finalRef, cleanName, selectedCategory.label, qty, buy, sell, threshold, selectedUnit)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_part_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            title = "Scan QR / Code-barres entana",
            onCodeScanned = { scanned ->
                val cleaned = scanned.trim().take(40)
                if (cleaned.isNotBlank()) {
                    refCode = cleaned
                }
                showQrScanner = false
            },
            onDismiss = { showQrScanner = false },
        )
    }
}

@Composable
fun CsvImportDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    var csvText by remember { mutableStateOf("") }
    val previewCount = remember(csvText) { InitialCatalog.parseCsv(csvText).size }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.csv_import_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.csv_import_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = csvText,
                    onValueChange = { csvText = it },
                    minLines = 5,
                    maxLines = 9,
                    placeholder = { Text(",AX TSOTRA,24,1800,43200,1800") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("csv_import_input"),
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Andalana $previewCount voamarina",
                        style = MonoSmallStyle,
                        color = if (previewCount > 0) {
                            LocalWorkshopColors.current.healthy
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && previewCount > 0,
                onClick = { onImport(csvText) },
                modifier = Modifier.testTag("confirm_csv_import_button"),
            ) {
                Text(stringResource(R.string.csv_import_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
