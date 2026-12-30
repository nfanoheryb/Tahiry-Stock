package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.MovementType
import com.example.model.StockMovement
import com.example.model.UiState
import com.example.ui.formatAriary
import com.example.ui.formatDate
import com.example.ui.theme.LocalWorkshopColors
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import com.example.viewmodel.InventoryOverviewStats

@Composable
fun ExpensesScreen(
    expensesState: UiState<List<Expense>>,
    filteredExpenses: List<Expense>,
    movementsState: UiState<List<StockMovement>>,
    selectedCategory: ExpenseCategory?,
    isBusy: Boolean,
    onSelectCategory: (ExpenseCategory?) -> Unit,
    onSaveExpense: (
        existingId: String?,
        title: String,
        category: String,
        amount: Long,
        note: String,
        onComplete: () -> Unit,
    ) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    stats: InventoryOverviewStats? = null,
    modifier: Modifier = Modifier,
) {
    val workshop = LocalWorkshopColors.current
    var showEditor by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var deletingExpense by remember { mutableStateOf<Expense?>(null) }

    val allExpenses = (expensesState as? UiState.Success)?.data ?: emptyList()
    val totalExpenses = remember(allExpenses) { allExpenses.sumOf { it.amount } }
    val totalSales = stats?.totalSalesRevenue ?: remember(movementsState) {
        ((movementsState as? UiState.Success)?.data ?: emptyList())
            .filter { it.movementType == MovementType.SALE }
            .sumOf { it.totalAmount }
    }
    val salesCapital = stats?.salesCapitalReturned ?: 0L
    val grossProfit = stats?.realizedSalesProfit ?: (totalSales - salesCapital)
    val netProfit = grossProfit - totalExpenses

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = stringResource(R.string.expenses_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFF5D2E1A), Color(0xFF8C4422))
                                    )
                                )
                                .padding(20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.expenses_hero_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f),
                                    )
                                    Text(
                                        text = formatAriary(totalExpenses),
                                        style = MonoLargeStyle,
                                        color = Color.White,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text(
                                                text = stringResource(R.string.expenses_sales_label),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.8f),
                                            )
                                            Text(
                                                text = formatAriary(grossProfit),
                                                style = MonoMediumStyle,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text(
                                                text = stringResource(R.string.expenses_balance_label),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.8f),
                                            )
                                            Text(
                                                text = formatAriary(netProfit),
                                                style = MonoMediumStyle,
                                                color = if (netProfit >= 0L) Color.White else Color(0xFFFFCDD2),
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    color = Color.White.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "Capitale voatahiry (tsy miala fandaniana): ${formatAriary(salesCapital)}",
                                            style = MonoSmallStyle,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "Totalin'ny varotra (Capitale + Tombony): ${formatAriary(totalSales)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("Rehetra") },
                        )
                        ExpenseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    onSelectCategory(if (selectedCategory == cat) null else cat)
                                },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                }

                when (expensesState) {
                    UiState.Loading -> {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(expensesState.message, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    is UiState.Success -> {
                        if (filteredExpenses.isEmpty()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(44.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.expenses_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = stringResource(R.string.expenses_empty_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filteredExpenses, key = { it.id }) { expense ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingExpense = expense }
                                        .testTag("expense_card_${expense.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            color = workshop.warningContainer,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.size(42.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Payments,
                                                    contentDescription = null,
                                                    tint = workshop.warning,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = expense.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            val meta = buildString {
                                                append(expense.category)
                                                append(" • ")
                                                append(formatDate(expense.createdAt))
                                                if (expense.note.isNotBlank()) {
                                                    append(" • ")
                                                    append(expense.note)
                                                }
                                            }
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "-${formatAriary(expense.amount)}",
                                                style = MonoMediumStyle,
                                                color = workshop.danger,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            IconButton(
                                                onClick = { deletingExpense = expense },
                                                modifier = Modifier.testTag("delete_expense_${expense.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = "Hamafa fandaniana",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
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
        }

        FloatingActionButton(
            onClick = { showEditor = true },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_expense_fab"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.expenses_add))
            }
        }
    }

    if (showEditor || editingExpense != null) {
        val current = editingExpense
        ExpenseEditorSheet(
            existing = current,
            isBusy = isBusy,
            onDismiss = {
                showEditor = false
                editingExpense = null
            },
            onSave = { title, category, amount, note ->
                onSaveExpense(current?.id, title, category, amount, note) {
                    showEditor = false
                    editingExpense = null
                }
            },
        )
    }

    deletingExpense?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text(stringResource(R.string.expense_delete_title)) },
            text = { Text("${target.title} (${formatAriary(target.amount)})") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteExpense(target)
                        deletingExpense = null
                    }
                ) {
                    Text(
                        stringResource(R.string.action_confirm_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingExpense = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExpenseEditorSheet(
    existing: Expense?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, category: String, amount: Long, note: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var amountText by remember(existing) { mutableStateOf(existing?.amount?.toString() ?: "") }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var category by remember(existing) {
        mutableStateOf(
            if (existing != null) ExpenseCategory.fromRaw(existing.category)
            else ExpenseCategory.OTHER
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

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
                text = if (existing == null) stringResource(R.string.expense_editor_new)
                else stringResource(R.string.expense_editor_edit),
                style = MaterialTheme.typography.headlineSmall,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 120) title = it },
                label = { Text(stringResource(R.string.expense_field_title)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("expense_title_input"),
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(stringResource(R.string.expense_field_amount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
            )

            Text(
                text = stringResource(R.string.field_category),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                label = { Text(stringResource(R.string.expense_field_note)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("expense_note_input"),
            )

            validationError?.let { err ->
                Text(
                    text = err,
                    style = MonoSmallStyle,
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
                        val cleanTitle = title.trim()
                        val amount = amountText.trim().toLongOrNull()
                        when {
                            cleanTitle.isEmpty() -> validationError = "Tsy maintsy asiana antony na anarana."
                            amount == null || amount <= 0L -> validationError = "Ampidiro ny lelavola mihoatra ny 0 Ar."
                            else -> {
                                validationError = null
                                onSave(cleanTitle, category.label, amount, note.trim())
                            }
                        }
                    },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("save_expense_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}
